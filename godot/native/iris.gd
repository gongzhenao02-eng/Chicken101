extends Node3D
# Immutable positions and shared prototypes. Refill only the visible portion
# of each buffer when changing lens, room or crossing a half-metre cell.
var groups={}
var bounds={}
var count={}
var dye=ShaderMaterial.new()
var drops
var mark=[]
var phase=0.0
var season=""
const WIDTHS={"pennant":1.64,"lantern":.55,"shelf":1.58,"planter":.53}
var tints={"neutral":"ffffff","mist":"ddeefa","gold":"ffd29b","night":"8096d0","noon":"fffaed"}

func batch(key,mesh,capacity):
    var node=MultiMeshInstance3D.new()
    var mm=MultiMesh.new()
    mm.transform_format=MultiMesh.TRANSFORM_3D
    mm.mesh=mesh
    mm.instance_count=capacity
    mm.visible_instance_count=0
    node.multimesh=mm
    add_child(node)
    groups[key]=mm
    count[key]=0

func init(data,bytes):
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
    dye.shader=preload("res://lacquer.gdshader")
    for node in source.find_children("*","MeshInstance3D",true,false):
        var key=String(node.name)
        var mesh=node.mesh
        mesh.surface_set_material(0,dye)
        var box=mesh.get_aabb()
        bounds[key]=Vector2(box.get_center().y,box.size.length()*.5)
        batch(key,mesh,capacity.get(key.replace("distant","canopy").trim_prefix("far"),1))
    source.free()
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
    for i in 64:mm.set_instance_color(i,Color(["fff3b4","ffe6d3","ffabc0","fffce9"][i%4]))
    drops.multimesh=mm
    add_child(drops)
    return true

func put(key,at):
    groups[key].set_instance_transform(count[key],at)
    count[key]+=1

func scan(s,aim,rx,ry,angle,dt,mode,quiet,yaw=0.,player=null,reach=0.):
    if player==null:player=aim
    if mode!=season:
        dye.set_shader_parameter("season",Color(tints[mode]))
        season=mode
    var eco=get_viewport().scaling_3d_scale<.8
    drops.visible=not quiet and not eco and s.scene=="campus" and ry<35
    if drops.visible:
        phase+=minf(dt,.08)
        for i in 64:
            var u=phase+i*17.32
            var size=.054+.052*(i%6)/5
            var pos=Vector3(aim.x+fmod(i*3.79,19)-9.5+sin(u*.62)*1.5,7-fmod(.68*phase+5.41*i,7),aim.z+fmod(i*6.633,20)-10+cos(.6*u))
            var basis=Basis.from_euler(Vector3(u*.93,sin(u),u*.83))*Basis.from_scale(Vector3(1.56,.469,.84)*size)
            drops.multimesh.set_instance_transform(i,Transform3D(basis,pos))
    var key=[s.scene,(aim*2).round(),rx,ry,angle,yaw,(player*2).round(),reach,eco,mode]
    if key==mark:return
    mark=key
    for k in count:count[k]=0
    var sn=sin(yaw)
    var cs=cos(yaw)
    var a=sin(angle)
    var b=cos(angle)
    var room=s.data.iris.get(s.scene,{})
    for kind in room:
        var bound=bounds[kind]
        var tree=kind.begins_with("canopy")
        var alt=kind.replace("canopy","distant") if tree else "far"+kind
        var alternate=groups.has(alt)
        for p in room[kind]:
            var dx=p[0]-aim.x
            var dz=p[2]-aim.z
            var k=p[3]
            var r=bound.y*k+1
            var depth=dx*sn+dz*cs
            var dy=p[1]+bound.x*k-aim.y
            var ahead=reach-dy*a-depth*b
            if reach and (ahead< -r or ahead>210+r):continue
            var spread=maxf(0.,(ahead+r)/reach) if reach else 1.
            if absf(dx*cs-dz*sn)>rx*spread+r:continue
            if absf(dy*b-depth*a)>ry*spread+r:continue
            var x=(p[0]-player.x)*cs-(p[2]-player.z)*sn
            var z=(p[0]-player.x)*sn+(p[2]-player.z)*cs
            if tree and absf(x)<2.12*k+.48 and z>0 and z*a<b*(5.75*k-player.y)+1.9*k:continue
            if z>-.38 and WIDTHS.has(kind) and absf(x)<WIDTHS[kind]*k+.85 and z*a<(bound.x+bound.y)*k*b+.5:continue
            if kind=="cord" and z>0 and (4.08*k-2.93)*b<z*a:continue
            var far=ry>(15 if eco else 21) or x*x+z*z>(184 if eco else 286)
            if tree:far=ry>(17 if eco else 29) or x*x+z*z>(242 if eco else 470)
            var pos=Vector3(p[0],p[1],p[2])
            var kind_id=alt if far and alternate else kind
            put(kind_id,Transform3D(Basis(Vector3.UP,p[4]).scaled(Vector3.ONE*k),pos))
            if kind=="lantern" and mode in ["gold","night"]:
                var bulb=pos+Vector3(0,3.02*k,.32*k)
                put("glow",Transform3D(Basis(Vector3.UP,yaw)*Basis(Vector3.RIGHT,-angle).scaled(Vector3.ONE*(1.47*k)),bulb))
            if kind not in ["seal","cord"]:
                var w=k*(2.61 if tree else 1.62 if kind.begins_with("bed") else 1.06)
                put("shade",Transform3D(Basis.from_scale(Vector3(w,1,w*.84)),pos+Vector3(.19*w,.031,.11*w)))
    for k in count:groups[k].visible_instance_count=count[k]
