extends SceneTree
var game
var out=OS.get_environment("CAST_SHOTS")
func _initialize():
    run.call_deferred()

func snap(id):
    await process_frame
    await RenderingServer.frame_post_draw
    if root.get_texture().get_image().save_png(out+"/"+id+".png")!=OK:
        push_error("Could not capture "+id)
        quit(1)

func run():
    game=load("res://campus.tscn").instantiate()
    root.add_child(game)
    await process_frame
    game.chooser.find_child("Chinese",true,false).pressed.emit()
    await process_frame
    game.set_process(false)
    game.set_physics_process(false)
    var w=game.world
    var s=game.s
    game.show_page("map")
    await snap("godot-map-zh")
    game.action("language")
    game.show_page(s.data.doors[15].id)
    await snap("godot-retired-en")
    game.resume()
    game.hud.visible=false
    game.caption.hide()
    root.content_scale_size=Vector2i(0,0)
    root.size=Vector2i(960,640)
    game.j.quiet=true
    game.j.view=2
    game.j.zoom=3.1
    s.stroll=true
    for no in [66,53,50,58,57,6,5,9,10,15,14,4]:
        var d=s.data.doors[no-1]
        s.scene="campus"
        s.lock=""
        s.last=""
        s.portal=false
        s.x=d.outside.x+d.dx*5
        s.y=d.outside.y+d.dy*5
        w.draw_world(.2,false)
        w.actor.yaw=atan2(-d.dx,-d.dy)
        w.draw_world(.2,false)
        var at=s.world(d.sill.x,d.sill.y)+Vector3.UP*3.9
        w.camera.near=476
        w.camera.position=at+Vector3(d.dx*470,130,d.dy*470)
        w.camera.look_at(at)
        await snap("godot-%d-front"%no)
        at.y=0
        w.camera.near=486
        w.camera.position=at+Vector3(0,500,.01)
        w.camera.look_at(at)
        await snap("godot-%d-plan"%no)
        var event=""
        for i in range(105):
            event=s.step(-d.dx,-d.dy,true)
            if event!="":break
        print(no," ",event)
        if event!=d.id:
            quit(1)
            return
    print("PASS Godot facade pairs and 12 entries")
    quit()
