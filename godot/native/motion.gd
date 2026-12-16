extends RefCounted

var data: Dictionary
var interactables={}
var views=[]
var grids: Dictionary
var travel
var doors := {}
var scene := "campus"
var x: float
var y: float
var lock := ""
var last := ""
var portal := false
var peers={}
var prefs={}
var hide_peers=false
var stroll=false
var running=false
var facing := Vector2.DOWN

func _init(pack: Dictionary, masks: Dictionary):
    data = pack
    travel=preload("res://travel.gd").new(pack)
    grids = masks
    views=data.get("moments",{}).values()
    for t in data.targets.values():
        if t.kind in ["NPC","CAT","POINT","SEAT","CLUB","FACILITY"] and t.has("scene"):
            if not interactables.has(t.scene):interactables[t.scene]=[]
            interactables[t.scene].append(t)
    x = data.spawn.x
    y = data.spawn.y
    for door in data.doors:
        doors[door.id] = door

func world(px: float, py: float, area := scene) -> Vector3:
    var a = data.anchor
    var k = data.meterScale
    if area == "campus":
        return Vector3((px-a[0])/k+a[2],0,(py-a[1])/k+a[3])
    return Vector3(px/k,0,py/k)

func clear(px: float, py: float, area := scene) -> bool:
    if not data.scenes.has(area) or not is_finite(px+py):
        return false
    var m = data.scenes[area]
    if px<0 or py<0 or px>m.w-1 or py>m.h-1:
        return false
    if area=="campus" and (px>data.bounds[0] or py>data.bounds[1]):
        return false
    var i := int(floor(py+0.5))*int(m.w)+int(floor(px+0.5))
    return bool(grids[area][i>>3] & (1<<(i&7)))

func nearest() -> String:
    var best := ""
    var distance := INF
    for t in interactables.get(scene,[]):
        if t.get("silent",false) and not t.has("live"):
            continue
        var p=t.get("live",t)
        var r:float=(p.x-x)*(p.x-x)+(p.y-y)*(p.y-y)
        var limit=data.motion.cat if t.kind=="CAT" else data.motion.reach
        if r<distance and r<=limit*limit:
            distance=r
            best=t.id
    for m in views:
        if m.scene!=scene:
            continue
        var r:float=(m.x-x)*(m.x-x)+(m.y-y)*(m.y-y)
        if r<distance and r<=m.radius*m.radius:
            distance=r
            best=m.id
    return best

func step(ax: float, ay: float, run := false, rate:=0., network:=false, assist:=false) -> String:
    var c = data.motion
    var length := sqrt(ax*ax+ay*ay)
    if length==0:
        return ""
    facing=Vector2(ax/length,ay/length)
    running=run
    var speed = (data.meterScale*data.cast.gaits["run" if run else "walk"] if stroll else (c.run if run else c.walk))/c.hz
    if rate:speed=rate/c.hz
    var n := ceili(speed/c.substep)
    var dx = ax*speed/maxf(1,length)/n
    var dy = ay*speed/maxf(1,length)/n
    var outside := scene=="campus"
    for i in range(n):
        for id in data.scenes[scene].doors:
            var door=doors[id]
            var p=door.trigger if outside else door.inside
            var u=x-p.x
            var v=y-p.y
            if id==lock:
                if u*u+v*v>=c.release*c.release:
                    lock=""
                else:
                    continue
            if absf(u)>5 or absf(v)>5:
                continue
            var side=1 if outside else -1
            var a=(u*door.dx+v*door.dy)*side
            var b=(dx*door.dx+dy*door.dy)*side
            if a<=-c.plane or a+b> -c.plane or b>=0:
                continue
            var f=(-c.plane-a)/b
            var cx=u+dx*f
            var cy=v+dy*f
            if absf(cx*door.dy-cy*door.dx)>door.width/2 or not clear(p.x+cx,p.y+cy):
                continue
            var dest=door.inside if outside else door.outside
            var to=door.scene if outside else "campus"
            if not clear(dest.x,dest.y,to):
                continue
            if assist:return ""
            x=dest.x
            y=dest.y
            scene=to
            lock=id
            last=id
            return id
        if clear(x+dx,y) and (not rate or travel.can_step(x+dx,y,scene)):
            x+=dx
        if clear(x,y+dy) and (not rate or travel.can_step(x,y+dy,scene)):
            y+=dy
        if outside and not network:
            var p=data.targets["point:south-gate-space"]
            var radii=data.portal
            var margin=c.radius+(radii[2] if portal else 0)
            var inside=((x-p.x)/(radii[0]+margin))**2+((y-p.y)/(radii[1]+margin))**2<=1
            var trigger=inside and not portal
            portal=inside
            if trigger:
                return p.id
    return ""
