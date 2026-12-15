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
    camera.position=Vector3(0,1.542,4)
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
    root.transparent_bg=false
    root.msaa_3d=Viewport.MSAA_2X
    env.background_color=Color("e3ede3")
    root.size=Vector2i(1440,1440)
    camera.position=Vector3(0,0,6)
    camera.size=14.4
    var ids=data.people.keys()
    assert(ids.size()==112)
    for pg in range(16):
        var layer=CanvasLayer.new()
        root.add_child(layer)
        var batch=[]
        for row in range(7):
            var id=ids[7*pg+row]
            var code=data.people[id].code
            var cy=120+row*200
            var badge=Label.new()
            badge.text=code
            badge.position=Vector2(40,cy-14)
            badge.add_theme_color_override("font_color",Color("17433b"))
            badge.add_theme_font_size_override("font_size",21)
            layer.add_child(badge)
            var photo=TextureRect.new()
            var im=Image.load_from_file(path+"/"+code+".png")
            assert(im.get_size()==Vector2i(512,512))
            photo.texture=ImageTexture.create_from_image(im)
            photo.expand_mode=TextureRect.EXPAND_IGNORE_SIZE
            photo.size=Vector2(170,170)
            photo.position=Vector2(1170,cy-85)
            layer.add_child(photo)
            for col in range(4):
                var obj=lib.spawn(id)
                lib.paint(obj,"tail" if obj.cat else "idle",.12)
                obj.shadow.visible=false
                var basis05=Basis(Vector3.RIGHT,.91 if col==3 else 0)*Basis(Vector3.UP,[0,PI/2,PI,-.4][col])
                if obj.cat:basis05=basis05.scaled(Vector3.ONE*1.4)
                var at=Vector3(-4.8+col*2.45,(720-cy)*.01,0)
                obj.pivot.transform=Transform3D(basis05,at-basis05*Vector3(0,.32 if obj.cat else .92,0))
                batch.append(obj.pivot)
        await shot("shots/review-%02d"%(pg+1))
        for pivot in batch:pivot.queue_free()
        layer.queue_free()
        await process_frame
    print("PASS four views and portrait for ",ids.size()," IDs")
    quit()
