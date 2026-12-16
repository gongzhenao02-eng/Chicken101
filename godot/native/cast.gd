extends Node3D
# GLB meshes share immutable vertex buffers. Each visible identity owns its skeleton and phase.
var spec
var templates={}
var shapes={}
var people={}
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
    for is_cat in [false,true]:
        var doc=GLTFDocument.new()
        var state=GLTFState.new()
        var bytes=reader.call("cats05.bin" if is_cat else "people05.bin")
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
        templates[is_cat]=template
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
    var style=spec.people[obj.id].style
    if not obj.cat and name in ["walk","run","idle","diagonal","slope","stairs","glide","skate","listen","wave","ask","point","door","finish"]:
        var hold="holdCamera" if style[7]=="CAMERA" else ("holdBook" if style[7] in ["BOOK","PORTFOLIO","NOTES","TABLET","LAPTOP"] else "")
        if hold:
            var overlay=sample(clips[hold],p)
            var two_hands=hold=="holdCamera" and name not in ["wave","ask","point","door","finish"]
            for k in ["ArmL","ForearmL","ArmR","ForearmR"]:
                if two_hands or k.ends_with("L"):keys[k]=overlay[k]
            if overlay.has("HandL"):keys["HandL"]=overlay["HandL"]
    if obj.id==actor_id and not demo and (requested.begins_with("left") or requested.begins_with("right")):
        var twist=sample(clips[requested],action_time/clips[requested].seconds)
        keys["Head"]=twist["Head"]
        keys["Chest"]=twist["Chest"]
    if obj.get("travel"):
        obj.travel.overlay(keys,layers,sample,obj.get("board",false))
        if obj.id==actor_id and obj.get("local",false) and keys.has("Spine"):
            keys["Spine"].z+=bank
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

func update(s,j,pos,dt,wants,sitting,pixels):
    var changed=last_scene!=s.scene or actor_id!=j.avatar
    if changed:
        for obj in people.values():obj.pivot.queue_free()
        people.clear()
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
    player.board=not walk_mode
    player.shadow.position.y=.032+(0. if demo else s.travel.floor_height-flight)/player.pivot.scale.y
    player.pivot.position=pos+Vector3.UP*flight
    lod(player,pixels)
    var grade=ground(pos.x+sin(yaw)*.24,pos.z+cos(yaw)*.24)-ground(pos.x-sin(yaw)*.24,pos.z-cos(yaw)*.24)
    player.pivot.rotation.x=clampf(-grade/.48,-.14,.14)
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
    playing=name
    last_speed=velocity
    var lean=0. if j.quiet or demo or not wants else clampf(-wrapf(yaw-old_yaw,-PI,PI)/maxf(.001,dt)*.022,-.21,.21)
    bank=lerpf(bank,lean,1.-exp(-dt*14))
    player.pivot.rotation.y=yaw+portrait_yaw
    paint(player,name,p,dt if not changed else 1.0)
    var keep={}
    keep[actor_id]=true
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

            if act in ["pace","leave"] and not j.quiet:
                var f=fmod(t,3)/3
                var dx=sin(f*TAU)*.52
                if s.clear(point.x+dx*s.data.meterScale,point.y):
                    anchor.x+=dx
                    turn=PI*.5 if cos(f*TAU)>0 else -PI*.5
        elif point.has("idle"):act=point.idle
        elif spec.people[id].role=="skater":act="skate"
        elif obj.last=="ask" and not active:act="finish"
        elif obj.last=="finish" and obj.age<1.2:act="finish"
        anchor.y=ground(anchor.x,anchor.z)
        obj.pivot.position=anchor
        obj.pivot.rotation.y=rotate_toward(obj.pivot.rotation.y,turn,4*dt)
        var clip=spec.catClips[act] if obj.cat else spec.clips[act]
        paint(obj,act,fposmod(t/clip.seconds,1),dt)
    for id in people.keys():
        if not keep.has(id):
            people[id].pivot.queue_free()
            people.erase(id)
