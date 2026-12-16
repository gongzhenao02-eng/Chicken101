extends RefCounted
# Fixed ticks and the state vector match travel.ts and campus/Travel.java.
const JUMP=1
const DASH=2
const HALT=4
var vx:=0.
var vz:=0.
var height:=0.
var vertical:=0.
var dash:=0
var cooldown:=0
var land:=0
var buffer:=0
var floor_height:=0.
var queued:=0
var config
var origin
var scale:float
var moving:bool:
    get:return vx!=0 or vz!=0

func _init(data):
    config=data.get("travel",{})
    origin=data.spawn
    scale=data.meterScale

func restore(a):
    vx=a[0]
    vz=a[1]
    height=a[2]
    vertical=a[3]
    dash=int(a[4])
    cooldown=int(a[5])
    land=int(a[6])
    buffer=int(a[7])
    floor_height=a[8]

func request(bit:int):
    queued|=bit

func take():
    var bits=queued
    queued=0
    return bits

func stop():
    queued=0
    buffer=0
    vx=0
    vz=0
    dash=0

func reset():
    stop()
    restore([0,0,0,0,0,0,0,0,0])

func platform(x,y,scene):
    if scene!="campus":return 0.
    var a=(x-origin.x)/scale
    var b=(y-origin.y)/scale
    if a>0 or a< -5 or b>0 or b< -12:return 0.
    var top=0.
    for item in config.platforms:
        if absf(a-item[0])<=item[2]/2. and absf(b-item[1])<=item[3]/2.:
            top=maxf(top,item[4])
    return top

func can_step(x,y,scene):
    return platform(x,y,scene)<=height+(config.step if vertical==0 else .001)

func tick(s,x,z,run,bits,stroll,network=false):
    var c=config
    var hz=s.data.motion.hz
    if bits&HALT:
        stop()
        x=0.
        z=0.
        bits=0
    if cooldown>0:cooldown-=1
    if land>0:land-=1
    if bits&JUMP:buffer=int(c.jumpBuffer)
    var grounded=vertical==0.
    if grounded and buffer:
        vertical=c.launch
        land=0
        buffer=0
    elif buffer:buffer-=1
    var length=sqrt(x*x+z*z)
    if (bits&DASH) and not cooldown and length>0:
        var burst=c.dashSpeed if stroll else s.data.motion.run/scale
        dash=int(c.dashTicks)
        cooldown=int(c.cooldown)
        vx=x*burst/length
        vz=z*burst/length
    if not dash:
        var cap=s.data.cast.gaits.run
        var current=sqrt(vx*vx+vz*vz)
        if stroll and current>cap:
            vx*=cap/current
            vz*=cap/current
        var pace="run" if run else "walk"
        var target=(s.data.cast.gaits[pace] if stroll else s.data.motion[pace]/scale)/maxf(1,length)
        var dx=x*target-vx
        var dz=z*target-vz
        var rate=c.airControl if not grounded else (c.stop if not length else (c.turn if vx*x+vz*z<0 else c.accel))
        var weight=minf(1,rate/hz/maxf(1e-9,sqrt(dx*dx+dz*dz))) if stroll else 1.
        vx+=dx*weight
        vz+=dz*weight
    if vertical!=0:
        height+=(vertical-.5*c.gravity/hz)/hz
        vertical-=c.gravity/hz
    var old_x=s.x
    var old_y=s.y
    var speed=sqrt(vx*vx+vz*vz)
    var event=s.step(vx/speed,vz/speed,run or dash>0,speed*scale,network) if speed else ""
    if event:
        reset()
        return event
    if dash:dash-=1
    if absf(s.x-old_x)<1e-9:vx=0
    if absf(s.y-old_y)<1e-9:vz=0
    if not moving:dash=0
    floor_height=platform(s.x,s.y,s.scene)
    if height<=floor_height:
        if vertical< -2.2:land=int(c.landTicks)
        height=floor_height
        vertical=0
    elif not vertical:vertical=-c.gravity/hz
    return ""

func overlay(keys,clips,sample_pose:Callable,board):
    var pose=""
    var p=0.
    var weight=0.
    if vertical:
        pose="jump"
        p=clampf((1.-vertical/config.launch)*.5,0.,1.)
        weight=minf(1,minf((p+.04)*8,maxf(.4,(1.-p)*8)))
    elif land:
        pose="land"
        p=1.-land/config.landTicks
        weight=sin(p*PI)
    elif dash:
        pose="dash"
        p=1.-dash/config.dashTicks
        weight=minf(1,sin(p*PI)*1.55)
    if pose=="" :return
    var overlay_pose=sample_pose.call(clips[pose],p)
    for bone in overlay_pose:
        if board and (bone.begins_with("Thigh") or bone.begins_with("Shin") or bone.begins_with("Ankle") or bone=="Hips@"):continue
        keys[bone]=keys.get(bone,Vector3.ZERO).lerp(overlay_pose[bone],weight)
