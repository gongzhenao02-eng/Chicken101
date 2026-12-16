extends Node3D
# Immutable positions and shared prototypes. Refill only the visible portion
# of each buffer when changing lens, room or crossing a half-metre cell.
var groups={}
var bounds={}
var count={}
var dye=ShaderMaterial.new()
var blades=ShaderMaterial.new()
var lights=ShaderMaterial.new()
var drops
var rain
var pets={}
var current_leaves=-1
const PALETTES=[["ffd5c9","f9ada6","efbec0","fff6e6"],["9db852","e1e99b","b3cf7d","f5edaa"],["f4c339","bf5e28","e49333","f7ca65"],["ffffff","d6ecff","fffafa","f2faff"]]
const FAUNA={"butterfly":1.,"bird":2.,"duck":3.}
var mark=[]
var phase=0.0
var season=""
const WIDTHS={"posters":1.05,"vending":.67,"parcel":1.32,"rack":1.18,"bicycle":.8,"bicycleOchre":.8,"pennant":1.64,"lantern":.55,"shelf":1.58,"planter":.53}
var tints={"neutral":"ffffff","mist":"ddeefa","gold":"ffd29b","night":"8096d0","noon":"fffaed"}

func batch(key,mesh,capacity):
    var node=MultiMeshInstance3D.new()
    var mm=MultiMesh.new()
    mm.transform_format=MultiMesh.TRANSFORM_3D
    mm.mesh=mesh
    mm.instance_count=capacity
    mm.visible_instance_count=0
    node.multimesh=mm
    # scan() already compacts visible transforms. Avoid one-frame-old GPU bounds
    # dropping entire batches when jumping between distant lookout shots.
    node.custom_aabb=AABB(Vector3(-480,-20,-340),Vector3(960,138,680))
    if FAUNA.has(key):node.extra_cull_margin=18.
    add_child(node)
    groups[key]=mm
    count[key]=0

func init(data,bytes,grain,branches):
    var doc=GLTFDocument.new()
    var state=GLTFState.new()
    if doc.append_from_buffer(bytes,"",state)!=OK:return false
    var source=doc.generate_scene(state)
    if source==null:return false
    var capacity={}
    var total=0
    for room in data.iris.values():
        for key in room:
            capacity[key]=maxi(capacity.get(key,0),room[key].size())
    for n in capacity.values():total+=n
    capacity.blossom=capacity.canopy2
    capacity.bare=capacity.canopy1+capacity.canopy2+capacity.canopy3
    dye.shader=preload("res://lacquer.gdshader")
    blades.shader=dye.shader
    blades.set_shader_parameter("branch_field",branches)
    blades.set_shader_parameter("botanical",true)
    blades.set_shader_parameter("botanical_grain",grain)
    lights.shader=dye.shader
    lights.set_shader_parameter("bulb",1.)
    for key in FAUNA:
        var mat=ShaderMaterial.new()
        mat.shader=dye.shader
        mat.set_shader_parameter("species",FAUNA[key])
        pets[key]=mat
    for node in source.find_children("*","MeshInstance3D",true,false):
        var key=String(node.name)
        var mesh=node.mesh
        var foliage=key.begins_with("canopy") or key.begins_with("distant") or key.begins_with("horizon") or key in ["skyblossom","farshoreIris"] or key.trim_prefix("far").begins_with("bed") or key in ["grass","rushes","shoreIris","blossom","farblossom"]
        var lit=key.ends_with("lantern") or key=="cord"
        mesh.surface_set_material(0,pets.get(key,blades if foliage else (lights if lit or key=="teaHall" else dye)))
        var box=mesh.get_aabb()
        bounds[key]=Vector2(box.get_center().y,box.size.length()*.5)
        batch(key,mesh,capacity.get(key.replace("horizon","canopy").replace("distant","canopy").trim_prefix("far").trim_prefix("sky"),1))
    source.free()
    var curtain=QuadMesh.new()
    curtain.material=ShaderMaterial.new()
    curtain.material.shader=preload("res://rain.gdshader")
    rain=MultiMeshInstance3D.new()
    var shower=MultiMesh.new()
    shower.transform_format=MultiMesh.TRANSFORM_3D
    shower.mesh=curtain
    shower.instance_count=1430
    shower.visible_instance_count=0
    for i in 1430:shower.set_instance_transform(i,Transform3D.IDENTITY)
    rain.multimesh=shower
    rain.custom_aabb=AABB(Vector3(-500,-10,-500),Vector3(1000,64,1000))
    rain.cast_shadow=GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
    add_child(rain)
    var plane=PlaneMesh.new()
    plane.size=Vector2(2,2)
    var mat=ShaderMaterial.new()
    mat.shader=preload("res://contact.gdshader")
    mat.set_shader_parameter("density",.275)
    plane.material=mat
    batch("shade",plane,total)
    var glow=QuadMesh.new()
    glow.size=Vector2(2,2)
    glow.material=ShaderMaterial.new()
    glow.material.shader=preload("res://glow.gdshader")
    batch("glow",glow,capacity.lantern)
    var petal=SphereMesh.new()
    petal.radial_segments=5
    petal.rings=3
    var milk=StandardMaterial3D.new()
    milk.shading_mode=BaseMaterial3D.SHADING_MODE_UNSHADED
    milk.vertex_color_use_as_albedo=true
    petal.material=milk
    drops=MultiMeshInstance3D.new()
    var mm=MultiMesh.new()
    mm.transform_format=MultiMesh.TRANSFORM_3D
    mm.use_colors=true
    mm.mesh=petal
    mm.instance_count=64

    drops.multimesh=mm
    add_child(drops)
    return true

func put(key,at):
    groups[key].set_instance_transform(count[key],at)
    count[key]+=1

func scan(s,aim,rx,ry,angle,dt,mode,quiet,yaw=0.,player=null,reach=0.,air=null):
    if player==null:player=aim
    var foliage_index=air.season if air else 0
    var rainfall=air.sky.y if air else 0.
    var breeze=air.wind if air else 0.
    var enable_rain=rainfall>.015 and breeze>.1 and ry<24. and not quiet
    rain.visible=enable_rain
    if enable_rain:
        rain.multimesh.visible_instance_count=roundi(1430*rainfall)
        rain.multimesh.mesh.material.set_shader_parameter("center28",Vector4(aim.x,aim.y,aim.z,1.))
    if current_leaves!=foliage_index:
        current_leaves=foliage_index
        for i in 64:drops.multimesh.set_instance_color(i,Color(PALETTES[current_leaves][i%4]))
    if mode!=season:
        for mat in pets.values():mat.set_shader_parameter("season",Color(tints[mode]))
        dye.set_shader_parameter("season",Color(tints[mode]))
        blades.set_shader_parameter("season",Color(tints[mode]))
        lights.set_shader_parameter("season",Color(tints[mode]))
        lights.set_shader_parameter("evening",1. if mode=="night" else (.48 if mode=="gold" else .0))
        season=mode
    var eco=get_viewport().scaling_3d_scale<.8
    drops.visible=not quiet and not eco and s.scene=="campus" and ry<35 and rainfall<.2
    if not quiet:phase+=minf(dt,.08)
    if drops.visible:
        var eye=aim+Vector3(sin(yaw)*cos(angle),sin(angle),cos(yaw)*cos(angle))*reach
        for i in 64:
            var u=phase+i*17.32
            var size=.034+.043*(i%6)/5
            var pos=Vector3(aim.x+fmod(i*3.79,19)-9.5+sin(u*.62)*1.5,7-fmod(.68*phase+5.41*i,7),aim.z+fmod(i*6.633,20)-10+cos(.6*u))
            # Keep near-camera petals from becoming oversized polygons.
            if reach>0.:size*=smoothstep(1.25,3.82,eye.distance_to(pos))
            var weight=Vector3(.754,.72,.75) if current_leaves==3 else Vector3(1.56,.469,.84)
            var basis=Basis.from_euler(Vector3(u*.93,sin(u),u*.83))*Basis.from_scale(weight*size)
            drops.multimesh.set_instance_transform(i,Transform3D(basis,pos))
    blades.set_shader_parameter("breeze",Vector2(phase,breeze if ry<35 else 0.))
    var full=s.prefs.get("quality","dynamic")=="high"
    var key=[full,s.scene,(aim*2).round(),rx,ry,angle,yaw,(player*2).round(),reach,eco,mode,current_leaves,rainfall>.24]
    if key==mark:return
    mark=key
    for k in count:count[k]=0
    var sn=sin(yaw)
    var cs=cos(yaw)
    var a=sin(angle)
    var b=cos(angle)
    var room=s.data.iris.get(s.scene,{})
    for kind in room:
        if (kind.begins_with("waterRose") or kind=="shoreIris") and current_leaves==3:continue
        if kind=="ginkgo" and current_leaves!=2:continue
        if kind=="petals" and current_leaves!=0:continue
        if kind=="butterfly" and (mode=="night" or current_leaves==3 or rainfall>.24):continue
        if kind=="bird" and (mode=="night" or rainfall>.24):continue
        var bound=bounds[kind]
        var tree=kind.begins_with("canopy")
        var shore=kind.begins_with("waterRose") or kind=="shoreIris"
        var alt=kind.replace("canopy","distant") if tree else "far"+kind
        var alternate=groups.has(alt)
        for p in room[kind]:
            var dx=p[0]-aim.x
            var dz=p[2]-aim.z
            var k=p[3]
            var r=bound.y*k+(16. if kind=="bird" else 1.8)
            var depth=dx*sn+dz*cs
            var dy=p[1]+bound.x*k-aim.y
            var ahead=reach-dy*a-depth*b
            if reach and (ahead< -r or ahead>210+r):continue
            var spread=maxf(0.,(ahead+r)/reach) if reach else 1.
            if absf(dx*cs-dz*sn)>rx*spread+r:continue
            if absf(dy*b-depth*a)>ry*spread+r:continue
            var x=(p[0]-player.x)*cs-(p[2]-player.z)*sn
            var z=(p[0]-player.x)*sn+(p[2]-player.z)*cs
            if tree and absf(x)<2.46*k+.48 and z>0 and z*a<b*(5.75*k-player.y)+1.9*k:continue
            if z>-.38 and WIDTHS.has(kind) and absf(x)<WIDTHS[kind]*k+.85 and z*a<(bound.x+bound.y)*k*b+.5:continue
            if kind=="cord" and z>0 and (4.08*k-2.93)*b<z*a:continue
            var far=ry>(15 if eco else 21) or x*x+z*z>(184 if eco else 286)
            if tree:far=ry>(17 if eco else 29) or x*x+z*z>(200 if eco else (824 if full else 441))
            if kind in ["grass","butterfly","petals","ginkgo"] and (far or eco):continue
            var pos=Vector3(p[0],p[1],p[2])
            if shore and (ry>44 or x*x+z*z>4096.):continue
            var depth_lod=0.
            if (tree or shore) and not full:depth_lod=ahead if reach else sqrt(dx*dx+dz*dz)
            var skyline=tree and not full and (ry>(33 if eco else 52) or depth_lod>(39 if eco else 66))
            if shore:far=not full and (ry>14 or depth_lod>(9 if eco else 16))
            var kind_id=alt if far and alternate else kind
            if skyline:kind_id=kind.replace("canopy","horizon")
            if current_leaves==0 and kind=="canopy2":kind_id="skyblossom" if skyline else ("farblossom" if far else "blossom")
            if current_leaves==3 and tree and kind!="canopy0":kind_id="farbare" if far else "bare"
            put(kind_id,Transform3D(Basis(Vector3.UP,p[4]).scaled(Vector3.ONE*k),pos))
            if kind=="lantern" and mode in ["gold","night"]:
                var bulb=pos+Vector3(.275*k*sn,3.02*k,.275*k*cs)
                put("glow",Transform3D(Basis(Vector3.UP,yaw)*Basis(Vector3.RIGHT,-angle).scaled(Vector3.ONE*(1.16*k)),bulb))
            if kind not in ["teaHall","atriumTrim","shoreIris"] and not kind.begins_with("waterRose") and kind not in ["seal","cord","grass","bird","butterfly","duck","rushes","petals","ginkgo"]:
                var w=k*(2.61 if tree else 1.62 if kind.begins_with("bed") else 1.06)
                put("shade",Transform3D(Basis.from_scale(Vector3(w,1,w*.84)),pos+Vector3(.19*w,.031,.11*w)))
    for k in count:groups[k].visible_instance_count=count[k]
