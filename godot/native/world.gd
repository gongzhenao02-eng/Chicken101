extends Node3D
var s
var j
var stage
var furniture=Node3D.new()
var camera=Camera3D.new()
var sun=DirectionalLight3D.new()
var env=Environment.new()
var actor=preload("res://cast.gd").new()
var closeup=false
var avatars={}
var active=""
var light=-1
var focus=Vector3.ZERO
var elapsed=0.0
var sitting=false
var model_count=0

func setup(sim,journal):
    s=sim
    j=journal
    var doc=GLTFDocument.new()
    var state=GLTFState.new()
    if doc.append_from_buffer(FileAccess.get_file_as_bytes("res://campus.bin"),"",state)!=OK:
        return false
    stage=doc.generate_scene(state)
    if not stage:
        return false
    add_child(stage)
    paving_overrides(state)
    model_count=stage.find_children("*","MeshInstance3D",true,false).size()
    print("Campus ",model_count," mesh nodes, ",state.get_materials().size()," materials")
    add_child(camera)
    add_child(sun)
    add_child(furniture)
    sun.rotation_degrees=Vector3(-52,-32,0)
    camera.projection=Camera3D.PROJECTION_ORTHOGONAL
    camera.far=1500
    camera.current=true
    var atmosphere=WorldEnvironment.new()
    atmosphere.environment=env
    env.background_mode=Environment.BG_COLOR
    env.ambient_light_source=Environment.AMBIENT_SOURCE_COLOR
    add_child(atmosphere)
    for id in s.data.avatars:
        var img=Image.new()
        if img.load_png_from_buffer(asset(id+".png"))!=OK:
            return false
        avatars[id]=ImageTexture.create_from_image(img)
    if not actor.load_cast(s.data.cast,asset):return false
    add_child(actor)
    get_viewport().msaa_3d=Viewport.MSAA_2X
    draw_world(0,false)
    return true

func furnish():
    for node in furniture.get_children():
        node.queue_free()
    var boxes=s.data.scenes[s.scene].boxes
    for hex in boxes:
        var mat=StandardMaterial3D.new()
        mat.albedo_color=Color(hex)
        if hex=="ffcb7b":
            mat.emission_enabled=true
            mat.emission=Color("945a22")
        var cube=BoxMesh.new()
        cube.material=mat
        var batch=MultiMesh.new()
        batch.transform_format=MultiMesh.TRANSFORM_3D
        batch.mesh=cube
        batch.instance_count=boxes[hex].size()
        for i in range(batch.instance_count):
            var b=boxes[hex][i]
            batch.set_instance_transform(i,Transform3D(Basis.from_scale(Vector3(b[3],b[4],b[5])),Vector3(b[0],b[1],b[2])))
        var node=MultiMeshInstance3D.new()
        node.multimesh=batch
        furniture.add_child(node)

func draw_world(dt,moving):
    var pos=s.world(s.x,s.y)
    if active!=s.scene:
        active=s.scene
        stage.visible=active=="campus"
        furnish()
        focus=pos
    if light!=j.sky:
        light=j.sky
        var theme=s.data.skies[int(light)]
        env.background_color=Color(theme[0])
        env.ambient_light_color=Color(theme[0])
        env.ambient_light_energy=theme[2]*.84
        sun.light_color=Color(theme[1])
        sun.light_energy=theme[2]*1.1
    elapsed+=dt
    var cat_show=actor.spec.catClips.has(actor.demo)
    var target=pos+Vector3.UP*(.42 if cat_show else .95) if closeup else pos
    target.y+=actor.ground(pos.x,pos.z)
    focus=target if j.quiet or closeup else focus.lerp(target,1-exp(-dt*16))
    var angle=.24 if closeup else [.94,1.53,.64,.39][int(j.view)]
    camera.size=(1.7 if cat_show else 3.34) if closeup else (84.0 if stage.visible else 52.0)/j.zoom
    actor.walk_mode=s.stroll
    actor.run_mode=s.running
    actor.update(s,j,pos,dt,moving,sitting,get_viewport().get_visible_rect().size.y*1.8*cos(angle)/camera.size)
    camera.position=focus+Vector3(0,sin(angle)*500,cos(angle)*500)
    camera.look_at(focus)

func asset(file):
    var path="res://pack/"+file
    return FileAccess.get_file_as_bytes(path+".bytes" if FileAccess.file_exists(path+".bytes") else path)

# StandardMaterial3D falls back to UV0 for the aggregate. Keep the road
# paint atlas on UV0 but sample ground detail on the authored second UVs.
func paving_overrides(state):
    var materials={}
    for m in state.get_materials():
        if not m.resource_name.begins_with("DKU Ground | Campus streets") and not m.resource_name.begins_with("DKU Ground | South Gate drive"):
            continue
        var replacement=ShaderMaterial.new()
        replacement.shader=preload("res://paving.gdshader")
        replacement.set_shader_parameter("painted",m.albedo_texture)
        replacement.set_shader_parameter("aggregate",m.normal_texture)
        replacement.set_shader_parameter("rough",m.roughness_texture)
        replacement.set_shader_parameter("relief",m.normal_scale)
        materials[m]=replacement
    var count=0
    for node in stage.find_children("*","MeshInstance3D",true,false):
        for i in node.mesh.get_surface_count():
            var mat=node.mesh.surface_get_material(i)
            if materials.has(mat):
                if not node.mesh.surface_get_format(i)&Mesh.ARRAY_FORMAT_TEX_UV2:
                    push_error("Missing ground UV2")
                    continue
                node.set_surface_override_material(i,materials[mat])
                count+=1
    print("Ground UV2 overrides ",count)
    return count
