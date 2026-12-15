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
    game.resume()
    for place in ["point:tower","place:library","place:innovation-building","point:lake","place:community-center-e","place:soccer-field","place:residence-hall"]:
        var a=game.data.targets[place]
        game.s.x=a.x
        game.s.y=a.y
        game.j.zoom=.8
        game.j.view=2
        game.j.quiet=true
        for mode in ["neutral","mist","noon","gold","night"]:
            game.s.prefs.mode=mode
            game.world.draw_world(1.0,false)
            await snap("godot-"+place.get_slice(":",1)+"-"+mode)
    game.show_page("climate")
    await snap("godot-sound-zh")
    game.action("language")
    root.size=Vector2i(390,844)
    game.show_page("climate",true)
    await snap("godot-sound-en")
    game.show_page("tasks")
    await snap("godot-tasks-en")
    print("PASS Godot landscapes and controls")
    quit()
