extends Node3D
# GLB meshes share immutable vertex buffers. Each visible identity owns its skeleton and phase.
var spec
var looks={}
var dressing=false
var panel_shift=0.
var mood=0
var shutter=false
var paired=false
var vaulting=false
var lift_off=0.
var templates={}
var shapes={}
var people={}
# A short LRU of off-screen lane extras avoids rebuilding rigs on every pan.
# Never pool peers, interactive NPCs, the player or a studio partner.
var parked={}
const MAX_PARKED=10
var shadow_mesh
var shadow_material
var ink=ShaderMaterial.new()
var local_ink=ShaderMaterial.new()
var phase=0.0
var yaw=0.0
var portrait_yaw=0.0
var prev=Vector3.ZERO
var last_scene=""
var playing="idle"
var elapsed=0.0
var action_time=0.0
var requested=""
var demo=""
var focus_id=""
var resting=false
var walk_mode=false
var run_mode=false
var last_speed=0.0
var actor_id=""
var contacts=0
var clock=0.0
var bank=0.0
var layers
var last_contact=""
var heights={}
signal footstep(side)

func load_cast(data,reader):
    spec=data
    for r in spec.get("ground",[]):
        for key in range(int(r[0]),int(r[0])+int(r[1])):heights[key]=r[2]*.001
    ink.shader=preload("res://pigment.gdshader")
    local_ink.shader=ink.shader
    local_ink.set_shader_parameter("local_lift",.62)
    for bank_name in ["people05","cats05","atelier29"]:
        var doc=GLTFDocument.new()
        var state=GLTFState.new()
        var bytes=reader.call(bank_name+".bin")
        if doc.append_from_buffer(bytes,"",state)!=OK:return false
        var src=doc.generate_scene(state)
        if not src:return false
        var template=src.find_children("*","Skeleton3D",true,false)[0]
        for child in template.get_children():
            if child is MeshInstance3D:
                child.mesh.surface_set_material(0,ink)
                shapes[child.name]=[child.mesh,child.skin]
                child.free()
        template.get_parent().remove_child(template)
        if bank_name=="atelier29":template.free()
        else:templates[bank_name=="cats05"]=template
        src.free()
    shadow_mesh=PlaneMesh.new()
    shadow_mesh.size=Vector2(1.18,1.18)
    shadow_material=ShaderMaterial.new()
    shadow_material.shader=preload("res://contact.gdshader")
    shadow_mesh.material=shadow_material
    return true

func _notification(what):
    if what==NOTIFICATION_PREDELETE:
        for template in templates.values():
            if is_instance_valid(template):template.free()

func spawn(id,alias=""):
    var recipe=spec.people[id]
    var cat=recipe.kind=="cat"
    var pivot=Node3D.new()
    pivot.scale=Vector3.ONE*recipe.get("heightScale",1.0)
    add_child(pivot)
    var rig=templates[cat].duplicate()
    pivot.add_child(rig)
    var mesh=MeshInstance3D.new()
    rig.add_child(mesh)
    mesh.skeleton=NodePath("..")
    if alias=="" and id==actor_id:mesh.material_override=local_ink
    var shadow=MeshInstance3D.new()
    shadow.mesh=shadow_mesh
    shadow.scale=Vector3(.77,1,1.38) if cat else Vector3(.82,1,.52)
    shadow.position.y=.032
    pivot.add_child(shadow)
    var obj={"pivot":pivot,"rig":rig,"mesh":mesh,"shadow":shadow,"id":id,"tier":-1,"cat":cat,"previous":{},"last":"","age":0.0,"mix":{},"seed":float(recipe.code.substr(1).to_int())*.137}
    people[alias if alias else id]=obj
    lod(obj,240)
    return obj

func lod(obj,pixels):
    var top=spec.people[obj.id].triangles.size()-1
    var tier=2 if pixels>(105 if obj.tier==2 else 131) else (1 if pixels>(24 if obj.tier>0 else 32) else 0)
    tier=mini(top,tier)
    if obj.tier!=tier:
        var part=shapes[spec.people[obj.id].code+str(tier)]
        obj.mesh.mesh=part[0]
        obj.mesh.skin=part[1]
        obj.tier=tier

func sample(channels,p):
    var frame=clampf(p,0,1)*channels.frames
    var i=mini(floori(frame),int(channels.frames)-1)
    var result={}
    for k in channels["keys"]:
        var row=channels["keys"][k]
        var a=row[i]
        var b=row[i+1]
        result[k]=Vector3(a[0],a[1],a[2]).lerp(Vector3(b[0],b[1],b[2]),frame-i)
    return result

func paint(obj,name,p,dt=1.0):
    var rig=obj.rig
    var clips=spec.catClips if obj.cat else spec.clips
    var keys=sample(clips[name],p)
    if name=="idle":
        var pose=spec.people[obj.id].get("idlePose",{})
        for k in pose:
            keys[k]+=Vector3(pose[k][0],pose[k][1],pose[k][2])
    var prop="" if obj.cat else obj.get("carry",spec.people[obj.id].style[7])
    if not obj.cat and name in ["walk","run","idle","diagonal","slope","stairs","glide","skate","listen","wave","ask","point","door","finish"]:
        var hold="holdCamera" if prop=="CAMERA" else ("holdBook" if prop in ["BOOK","PORTFOLIO","NOTES","TABLET","LAPTOP"] else "")
        if hold:
            var overlay=sample(clips[hold],p)
            var two_hands=hold=="holdCamera" and name not in ["wave","ask","point","door","finish"]
            for k in ["ArmL","ForearmL","ArmR","ForearmR"]:
                if two_hands or k.ends_with("L"):keys[k]=overlay[k]
            if overlay.has("HandL"):keys["HandL"]=overlay["HandL"]
    if obj.get("ride",false):keys.merge(sample(obj.ride,p),true)
    if obj.get("rain",false):
        keys.ShoulderR=Vector3.ZERO
        keys.ArmR=Vector3(-.08,0,0)
        keys.ForearmR=Vector3(-1.54,0,0)
        keys.HandR=Vector3.ZERO
    if obj.get("local",false) and prop in ["BOOK","PORTFOLIO"]:
        obj.layers29.gear.visible=name in ["idle","page","walk","run","diagonal","stairs","slope","wave","read","listen","ask","holdBook"]
    if obj.id==actor_id and not demo and (requested.begins_with("left") or requested.begins_with("right")):
        var twist=sample(clips[requested],action_time/clips[requested].seconds)
        keys["Head"]=twist["Head"]
        keys["Chest"]=twist["Chest"]
    if obj.get("travel"):
        obj.travel.overlay(keys,layers,sample,obj.get("board",false))
        if obj.id==actor_id and obj.get("local",false) and keys.has("Spine"):
            keys["Spine"].z+=bank
    if obj.get("local",false) and not demo:
        if vaulting:keys=sample(clips.vault,clampf((1.-obj.travel.vertical/obj.travel.config.launch)*.5,0.,1.))
        elif name in ["walk","diagonal","run","slope","stairs","idle"] and walk_mode and not obj.travel.vertical:
            if name!="idle" and clock-lift_off<.12:
                var start=sample(clips.start,(clock-lift_off)/.12)
                for k in ["Chest","Spine","ArmL","ArmR"]:
                    if start.has(k):keys[k]=start[k].lerp(keys.get(k,Vector3.ZERO),(clock-lift_off)/.12)
            ankles(keys,obj)
    if obj.last!=name:
        obj.mix=obj.previous
        obj.last=name
        obj.age=0
    obj.age+=dt
    var fade=minf(1,obj.age/(.18 if name=="run" else (.12 if name=="walk" else .15)))
    fade=fade*fade*(3-2*fade)
    var combined=keys.duplicate()
    for k in obj.mix:
        if not combined.has(k) and fade<1:combined[k]=Vector3.ONE if k.ends_with("#") else Vector3.ZERO
    rig.reset_bone_poses()
    for k in combined:
        var i=rig.find_bone(k.trim_suffix("@").trim_suffix("#"))
        var v=combined[k]
        if fade<1:
            v=obj.mix.get(k,Vector3.ONE if k.ends_with("#") else Vector3.ZERO).lerp(v,fade)
            combined[k]=v
        if k.ends_with("@"):rig.set_bone_pose_position(i,rig.get_bone_rest(i).origin+v)
        elif k.ends_with("#"):rig.set_bone_pose_scale(i,v)
        else:rig.set_bone_pose_rotation(i,Quaternion(Vector3.RIGHT,v.x)*Quaternion(Vector3.UP,v.y)*Quaternion(Vector3.BACK,v.z))
    obj.previous=combined
    rig.force_update_all_bone_transforms()

func play(name):
    requested=name
    action_time=0.0

func ground(x,z):
    if last_scene!="campus":return 0.0
    var a=floori(x*4)
    var b=floori(z*4)
    var i=a*8192+b
    var f=x*4-a
    var g=z*4-b
    return lerpf(lerpf(heights.get(i,.004),heights.get(i+8192,.004),f),lerpf(heights.get(i+1,.004),heights.get(i+8193,.004),f),g)

func update(s,j,pos,dt,wants,sitting,pixels,air=null,mode="",props=null,cam=null,closeup=false):
    var changed=last_scene!=s.scene or actor_id!=j.avatar
    if changed:
        for obj in people.values():obj.pivot.queue_free()
        people.clear()
        for obj in parked.values():obj.pivot.queue_free()
        parked.clear()
        actor_id=j.avatar
        prev=pos
        if last_scene!="" and last_scene!=s.scene:play("door")
        last_scene=s.scene
        spawn(actor_id)
        phase=0
        last_speed=0
    clock+=dt
    pos.y=ground(pos.x,pos.z)
    var delta=pos-prev
    prev=pos
    var dist=Vector2(delta.x,delta.z).length()
    var player=people[actor_id]
    layers=s.data.travelClips
    var old_yaw=yaw
    var flight=0. if demo else s.travel.height
    player.travel=null if demo else s.travel
    player.local=true
    player.state=s
    if dist>.000001 and last_speed<=.001:lift_off=clock
    if not flight or demo or not walk_mode:vaulting=false
    elif s.travel.vertical>0:
        var ux=s.travel.vx*.12*s.data.meterScale
        var uz=s.travel.vz*.12*s.data.meterScale
        if s.travel.platform(s.x+ux,s.y+uz,s.scene)>.28:vaulting=true
    if not s.travel.vertical:vaulting=false
    player.board=not walk_mode
    player.shadow.position.y=.032+(0. if demo else s.travel.floor_height-flight)/player.pivot.scale.y
    player.pivot.position=pos+Vector3.UP*flight
    lod(player,pixels)
    var grade=ground(pos.x+sin(yaw)*.24,pos.z+cos(yaw)*.24)-ground(pos.x-sin(yaw)*.24,pos.z-cos(yaw)*.24)
    player.pivot.rotation.x=0. if demo else clampf(-grade/.95,-.09,.09)
    var name="idle"
    var velocity=dist/maxf(dt,.001)
    if sitting!=resting:
        play("sitDown" if sitting else "standUp")
        resting=sitting
    if dist>.000001 and not changed:
        var goal=atan2(delta.x,delta.z)
        var angle=wrapf(goal-yaw,-PI,PI)
        if abs(angle)>.65 and abs(angle)<3.15 and not requested.begins_with("left") and not requested.begins_with("right"):
            play(("right" if angle>0 else "left")+("180" if abs(angle)>2.35 else ("90" if abs(angle)>1.16 else "45")))
        yaw=rotate_toward(yaw,goal,dt*(9.0 if abs(angle)>2.35 else 15.0))
        name=("run" if run_mode else "walk") if walk_mode else ("skate" if run_mode else "glide")
        if walk_mode:
            if abs(delta.x*delta.z)>.000001 and not run_mode:name="diagonal"
            if not run_mode and abs(grade)>.025:name="stairs" if abs(grade)>.115 else "slope"
            var stride=spec.clips[name].stride*player.pivot.scale.y
            var a=phase
            phase=fposmod(phase+dist/stride,1)
            for event in spec.clips[name].events:
                var k=event[1]
                if (a<k and phase>=k) or (phase<a and (k>a or k<=phase)):
                    contacts+=1
                    if not s.travel.vertical and not s.travel.dash:footstep.emit(event[0])
        else:phase=fposmod(phase+dt/spec.clips[name].seconds,1)
        if requested not in ["door"] and not requested.begins_with("left") and not requested.begins_with("right"):requested=""
    elif wants and dt>0 and not changed:
        name="blocked"
        requested=""
    elif sitting:name="seated"
    elif focus_id in spec.people:name="listen"
    elif last_speed>.001 and not changed and not requested:play("brake")
    if requested:
        action_time+=dt
        if action_time>=spec.clips[requested].seconds:requested=""
        elif dist==0 or requested=="door":name=requested
    if name=="idle" and not j.quiet and fmod(clock,14.0)>11.55:
        name={"01-qinghe":"strap","03-zhenshu":"page","05-linyue":"glasses"}.get(actor_id,"idle")
    if demo and demo in spec.clips:name=demo
    if name!=playing:elapsed=0
    elapsed+=dt
    var p=fposmod(elapsed/spec.clips[name].seconds,1)
    if not demo and name in ["run","walk","diagonal","slope","stairs","skate","glide"]:p=phase
    if requested==name:p=action_time/spec.clips[name].seconds
    if shutter and demo:p=.5
    playing=name
    last_speed=velocity
    var lean=0. if j.quiet or demo or not wants else clampf(-wrapf(yaw-old_yaw,-PI,PI)/maxf(.001,dt)*.022,-.21,.21)
    bank=lerpf(bank,lean,1.-exp(-dt*14))
    player.pivot.rotation.y=yaw+portrait_yaw
    dress(player,looks.get(actor_id,spec.atelier.defaults[actor_id]),mood,j.quiet,dist>.000001)
    paint(player,name,p,dt if not changed and not shutter else 1.0)
    var keep={}
    keep[actor_id]=true
    if paired and demo in spec.atelier.pairs:
        var other=people.get("studio-partner")
        if not other:
            other=spawn("04-xingran" if actor_id!="04-xingran" else "05-linyue","studio-partner")
            other.mesh.layers=3
            other.shadow.layers=3
            other.pivot.scale=player.pivot.scale
        keep["studio-partner"]=true
        var gap=(.575 if demo=="five" else (.367 if demo=="wave" else .251))*player.pivot.scale.x
        var offset=Vector3(gap,0,0).rotated(Vector3.UP,portrait_yaw)
        player.pivot.position=pos+offset
        other.pivot.position=pos-offset
        other.pivot.rotation.y=portrait_yaw
        var second="fiveL" if demo=="five" else ("salute" if demo=="duo" else "wave")
        paint(other,second,p,dt if other.last and not shutter else 1.)

    var index=0
    for r in s.peers.values():
        if r.sceneId!=s.scene:continue
        var k="peer-"+r.id
        var remote=people.get(k)
        if not remote:
            remote=spawn("01-qinghe",k)
            var tag=Label3D.new()
            tag.billboard=BaseMaterial3D.BILLBOARD_ENABLED
            tag.pixel_size=.032
            tag.font_size=42
            tag.modulate=Color("b6ffe1")
            remote.pivot.add_child(tag)
            remote.tag=tag
        keep[k]=true
        var v=s.world(r.a,r.b)
        v.y=ground(v.x,v.z)
        if v.distance_to(pos)<.75:v.x+=.88 if index%2==0 else -.88
        if not remote.has("travel"):remote.travel=preload("res://travel.gd").new(s.data)
        remote.travel.restore(r.travel)
        remote.shadow.position.y=.032+(r.travel[8]-r.lift)/remote.pivot.scale.y
        v.y+=r.lift
        remote.pivot.position=v
        remote.pivot.rotation.y=r.get("yaw",0.0)
        remote.tag.position.y=2.24+(index%4)*1.8
        remote.tag.text="❧ "+("" if s.hide_peers else r.name)
        var act="wave" if r.wave and not s.hide_peers else ("run" if Vector2(r.travel[0],r.travel[1]).length()>2 else ("walk" if r.get("walk",false) else "idle"))
        lod(remote,pixels)
        paint(remote,act,fposmod(clock/spec.clips[act].seconds,1),dt)
        index+=1
    var cat_show=spec.catClips.has(demo)
    player.mesh.layers=3
    player.shadow.layers=3
    player.pivot.visible=not cat_show
    if not cat_show and people.has("cat-0"):
        people["cat-0"].mesh.layers=1
        people["cat-0"].shadow.layers=1
    if cat_show:
        var preview=people.get("cat-0")
        if not preview:preview=spawn("cat-0")
        preview.mesh.layers=3
        preview.shadow.layers=3
        preview.pivot.position=pos
        preview.pivot.rotation.y=.51+portrait_yaw
        paint(preview,demo,fposmod(clock/spec.catClips[demo].seconds,1),dt)
        keep["cat-0"]=true
    for id in spec.people:
        if cat_show and id=="cat-0":continue
        var point=s.data.targets.get(id)
        if not point or point.get("scene")!=s.scene:continue
        if point.get("directory",false) and not point.has("live"):continue
        var live=point.get("live",point)
        var anchor=s.world(live.x,live.y)
        var d=anchor.distance_to(pos)
        if d>clampf(760.0/maxf(pixels,1)*3.4,25,115):continue
        keep[id]=true
        var obj=people.get(id)
        if not obj:obj=spawn(id)
        lod(obj,pixels)
        var t=clock+obj.seed*7.0
        var active=focus_id==id
        var act="ask" if active else "idle"
        var turn=atan2(pos.x-anchor.x,pos.z-anchor.z) if d<10 or active else sin(obj.seed)*1.22
        if obj.cat:
            act="interact" if requested=="pet" and d<8 else ("tail" if j.quiet else ["pace","turn","sit","stretch","tail","leave"][floori(t/3)%6])

            # Leave and pace are adjacent at the cycle boundary. Join them
            # into one six-second circuit and keep the server anchor fixed.
            var offset=obj.get("wander",Vector2.ZERO)
            var dest=Vector2.ZERO
            var roaming=not active and act in ["pace","leave"] and not j.quiet
            if roaming:
                var arc=fmod(t+3.,18.)*TAU/6.
                dest=Vector2(1.56*sin(arc),.816*(1.-cos(arc)))
            var next=offset.move_toward(dest,minf(dt,.08)*2.42)
            var displacement=next-offset
            if s.clear(live.x+next.x*s.data.meterScale,live.y+next.y*s.data.meterScale):
                if displacement.length_squared()>.000001:turn=atan2(displacement.x,displacement.y)
                offset=next
            obj.wander=offset
            anchor.x+=offset.x
            anchor.z+=offset.y
        elif point.has("idle"):act=point.idle
        elif spec.people[id].role=="skater":act="skate"
        elif obj.last=="ask" and not active:act="finish"
        elif obj.last=="finish" and obj.age<1.2:act="finish"
        anchor.y=ground(anchor.x,anchor.z)
        obj.pivot.position=anchor
        obj.pivot.rotation.y=rotate_toward(obj.pivot.rotation.y,turn,4*dt)
        var clip=spec.catClips[act] if obj.cat else spec.clips[act]
        paint(obj,act,fposmod(t/clip.seconds,1),dt)
    if air and not closeup and not j.quiet and s.prefs.get("crowds",true) and s.scene=="campus":
        promenade(s,pos,dt,pixels,air,mode,props,cam,keep)
    for id in people.keys():
        if keep.has(id):continue
        var obj=people[id]
        people.erase(id)
        if id.begins_with("ambient/"):
            obj.pivot.hide()
            parked[id]=obj
            if parked.size()>MAX_PARKED:
                var oldest=parked.keys()[0]
                parked[oldest].pivot.queue_free()
                parked.erase(oldest)
        else:obj.pivot.queue_free()

# Independent scenic extras have no interaction IDs, network or collision.
func promenade(s,pos,dt,pixels,air,mode,props,cam,keep):
    var eco=air.outdoors==1
    var radius=29 if eco else 56
    var rain=air.sky.y>.18
    var time=air.clock
    var scale_px=s.data.meterScale
    var screen=cam.get_viewport().get_visible_rect().size
    var count=0
    for i in s.data.lanes.size():
        var lane=s.data.lanes[i]
        if mode not in lane.modes or (rain and lane.role!="w"):continue
        var duration=lane.length/(scale_px*lane.speed)
        var leg
        var at:Vector3
        var direction
        if lane.has("loop"):
            var path=lane.loop
            leg=fmod(time+duration*lane.phase,duration)
            var u=leg/duration*path.size()
            var n=floori(u)
            var a=path[n]
            var b=path[(n+1)%path.size()]
            at=s.world(lerpf(a[0],b[0],u-n),lerpf(a[1],b[1],u-n))
            direction=atan2(b[0]-a[0],b[1]-a[1])
        else:
            var half=lane.length*.5
            if absf(lane.x+lane.dx*half-s.x)>radius*scale_px+lane.dx*half or absf(lane.y+lane.dy*half-s.y)>radius*scale_px+lane.dy*half:continue
            var period=duration+1.8
            var u=fmod(time+2*period*lane.phase,2*period)
            leg=fmod(u,period)
            var q=minf(1,leg/duration)
            var walk=lane.length*(1-q if u>=period else q)
            at=s.world(lane.x+lane.dx*walk,lane.y+lane.dy*walk)
            direction=atan2(lane.dx,lane.dy)+PI*((1 if u>=period else 0)+smoothstep(.15,1.65,leg-duration))
        var d=at.distance_to(pos)
        if d>radius or d<.95:continue
        at.y=ground(at.x,at.z)
        var head=at+Vector3.UP
        if cam.is_position_behind(head):continue
        var v=(cam.unproject_position(head)/screen-Vector2(.5,.5)).abs()
        if v.x>.68 or v.y>.8:continue
        if d<5 and v.x<.125 and v.y<.32 and cam.position.distance_squared_to(head)<cam.position.distance_squared_to(pos+Vector3.UP):continue
        var key="ambient/"+str(i)
        var o=people.get(key)
        if not o and parked.has(key):
            o=parked[key]
            parked.erase(key)
            people[key]=o
            o.pivot.show()
            o.last=""
        if not o:o=spawn(lane.look,key)
        keep[key]=true
        o.pivot.position=at
        o.pivot.rotation.y=direction
        o.ride=s.data.cyclePose if lane.role=="b" else null
        o.rain=rain
        var prop="bicycle" if o.ride else (("parasol" if i%2 else "saffron") if rain else "")
        if prop:
            if not o.has("extra"):
                o.extra=MeshInstance3D.new()
                o.pivot.add_child(o.extra)
                if o.ride:
                    o.extra.rotation.y=-PI/2
                    o.extra.position.z=.176
            o.extra.mesh=props[prop].mesh
            o.extra.visible=true
        elif o.has("extra"):o.extra.visible=false
        var act=("stretchUp" if lane.role=="r" else "idle") if leg>=duration else ("run" if lane.role=="r" else "walk")
        var p=minf(leg,duration)*1.34 if o.ride else ((leg-duration)/1.8 if leg>=duration else leg/spec.clips[act].seconds)
        if lane.has("loop"):p=time*lane.speed/(spec.clips.run.seconds*3.54)
        if o.last!=act or o.wet!=rain or d<12 or time-o.stepped>(.135 if eco else .069):
            lod(o,minf(pixels,20 if eco else 550/d))
            paint(o,act,fmod(p,1),maxf(dt,time-o.stepped) if o.last else 1.)
            o.stepped=time
            o.wet=rain
        count+=1
        if count>=(4 if eco else 10):break

func valid_look(value):
    if not value is Array or value.size()!=spec.atelier.fields.size():return false
    for i in value.size():
        var x=value[i]
        if typeof(x) not in [TYPE_INT,TYPE_FLOAT] or x!=int(x) or x<0 or x>=spec.atelier.fields[i].names.size():return false
    return true

func dye(rgb):
    var c=Color(rgb).srgb_to_linear()
    return Vector3(c.r,c.g,c.b)

func dress(obj,v,expression,quiet,moving):
    if not obj.has("fabric"):
        obj.fabric=local_ink.duplicate()
        obj.fabric.set_shader_parameter("tailored",true)
        obj.layers29={}
        obj.mesh.hide()
    var mat=obj.fabric
    mat.set_shader_parameter("fill",local_ink.get_shader_parameter("fill"))
    mat.set_shader_parameter("flutter",0. if quiet else (.021 if moving else .004)*sin(clock*(14 if moving else 3)))
    var prop=spec.atelier.props.get(demo,"")
    if obj.get("prop29")==prop and obj.get("expression")==expression and obj.get("pattern")==v:return
    obj.prop29=prop
    obj.pattern=v.duplicate()
    obj.expression=expression
    obj.carry=["","SATCHEL","CAMERA","BOOK","SATCHEL","BACKPACK","PORTFOLIO"][int(v[8])]
    var fields=spec.atelier.fields
    mat.set_shader_parameter("complexion",dye(fields[2].colors[int(v[2])]))
    mat.set_shader_parameter("hair_dye",dye(fields[1].colors[int(v[1])]))
    var names={"face":"face%dm%d"%[int(spec.people[obj.id].code.substr(1)),expression]}
    for i in [0,3,4,5,6,7,8,9]:
        names[fields[i].key]=fields[i].key+str(int(v[i]))
    if v[7]:names.hair="capHair"+str(int(v[0]))
    names.stage=prop
    for key in names:
        var part=obj.layers29.get(key)
        if not shapes.has(names[key]):
            if part:part.hide()
            continue
        if not part:
            part=MeshInstance3D.new()
            obj.rig.add_child(part)
            obj.layers29[key]=part
            part.skeleton=NodePath("..")
            part.layers=3
            part.material_override=mat
        part.show()
        var shape=shapes[names[key]]
        part.mesh=shape[0]
        part.skin=shape[1]

# Use existing contact motion, solving only the vertical correction. Never move the collision body.
func floor_at(s,x,z):
    return ground(prev.x+x,prev.z+z)+s.travel.platform(s.x+x*s.data.meterScale,s.y+z*s.data.meterScale,s.scene)

func ankles(keys,obj):
    var state=obj.state
    if state.scene!="campus":return
    var size=obj.pivot.scale.y
    var base=floor_at(state,0.,0.)
    var forward=Vector2(sin(yaw),cos(yaw))
    for side in ["L","R"]:
        var hip=keys.get("Thigh"+side,Vector3.ZERO)
        var knee=keys.get("Shin"+side,Vector3.ZERO)
        var ankle=keys.get("Ankle"+side,Vector3.ZERO)
        var along=-.418*(sin(hip.x)+sin(hip.x+knee.x))
        var down=.418*(cos(hip.x)+cos(hip.x+knee.x))
        var foot=(forward*along+Vector2(forward.y,-forward.x)*(.091 if side=="L" else -.091))*size
        var dh=clampf((floor_at(state,foot.x,foot.y)-base)/size,-.12,.145)
        var toe=foot+forward*.16
        var slope=clampf((floor_at(state,toe.x,toe.y)-base)/size-dh,-.044,.044)
        if absf(dh)<.002 and absf(slope)<.002:continue
        var bend=acos(clampf(Vector2(down-dh,along).length()/.836,0.,1.))
        hip.x=-atan2(along,down-dh)-bend
        knee.x=2*bend
        ankle.x=-hip.x-knee.x-atan2(slope,.16)
        keys["Thigh"+side]=hip
        keys["Shin"+side]=knee
        keys["Ankle"+side]=ankle
