extends SceneTree
var path=OS.get_environment("ART05")
func _initialize():run.call_deferred()
func read(file):
    return FileAccess.get_file_as_bytes(path+"/"+file)
func shot(id):
    await process_frame
    await RenderingServer.frame_post_draw
    var img=root.get_texture().get_image()
    if img.save_png(path+"/"+id+".png")!=OK:quit(1)
func run():
    var lib=load("res://cast.gd").new()
    root.add_child(lib)
    var data=JSON.parse_string(FileAccess.get_file_as_string(path+"/test.json"))
    if not lib.load_cast(data,read):quit(1);return
    root.transparent_bg=true
    root.msaa_3d=Viewport.MSAA_4X
    root.content_scale_size=Vector2i(0,0)
    root.size=Vector2i(512,512)
    var camera=Camera3D.new()
    root.add_child(camera)
    camera.projection=Camera3D.PROJECTION_ORTHOGONAL
    camera.size=.58
    camera.position=Vector3(0,1.56,4)
    var env=Environment.new()
    env.background_mode=Environment.BG_COLOR
    env.ambient_light_source=Environment.AMBIENT_SOURCE_COLOR
    env.ambient_light_color=Color("ebf5ff")
    env.ambient_light_energy=.64
    camera.environment=env
    for i in [0,1]:
        var light=DirectionalLight3D.new()
        light.light_energy=1.15 if i==0 else .9
        light.light_color=Color("fff1d8" if i==0 else "ffd99b")
        light.rotation_degrees=Vector3(-32,-32 if i==0 else 152,0)
        root.add_child(light)
    for id in data.people:
        var item=lib.spawn(id)
        item.pivot.scale=Vector3.ONE
        lib.paint(item,"tail" if item.cat else "idle",.12)
        item.pivot.rotation.y=-.26
        item.shadow.visible=false
        camera.position.y=.452 if item.cat else 1.49
        camera.size=.72 if item.cat else .521
        if not item.cat:camera.position.y=1.579
        await shot(data.people[id].code)
        item.pivot.visible=false
    root.transparent_bg=false
    env.background_color=Color("e3ede3")
    root.size=Vector2i(1872,864)
    camera.position.y=.96
    camera.size=2.12
    var i=0
    for id in lib.people:
        if i>=6:break
        var o=lib.people[id]
        o.pivot.scale=Vector3.ONE*data.people[id].get("heightScale",1.0)
        o.pivot.visible=true
        o.pivot.position.x=(i-2.5)*.735
        o.pivot.rotation.y=0
        o.shadow.visible=true
        i+=1
    for k in ["front","side","back","walk","wave","run","campus"]:
        for id in lib.people:
            var o=lib.people[id]
            if not o.pivot.visible:continue
            o.pivot.rotation.y={"front":0.0,"side":PI/2,"back":PI,"campus":-.4,"walk":.7,"run":1.25,"wave":-.18}[k]
            if k in ["walk","wave","run"]:
                lib.paint(o,k,.366 if k=="wave" else .025+int(data.people[id].code.substr(1))*.181)
            elif k=="campus":
                lib.paint(o,"idle",.12)
        if k=="campus":
            camera.position=Vector3(0,4.22,2.4)
            camera.look_at(Vector3(0,1.35,0))
        await shot(k)
    print("PASS portraits ",lib.people.size())
    quit()
