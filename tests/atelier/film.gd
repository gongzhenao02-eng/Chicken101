extends SceneTree
var game
var out=OS.get_environment("CAST_SHOTS")
func _initialize():run.call_deferred()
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
    game.hud.badge(game.world.avatars[game.j.avatar],true,"zh")
    game.hud.sync(1)
    game.j.zoom=1
    game.j.view=0
    game.j.quiet=true
    game.world.draw_world(.35,false)
    await snap("godot-arrival-23")
    game.world.closeup=true
    game.world.actor.yaw=-.25
    game.world.draw_world(.15,false)
    await snap("godot-close-23")
    game.world.closeup=false
    game.j.view=3
    game.s.prefs.mode="gold"
    game.world.draw_world(.16,false)
    await snap("godot-sunset-23")
    print("PASS Godot garden views")
    quit()
