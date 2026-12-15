extends SceneTree
func _initialize():
    run.call_deferred()
func snap(id):
    await process_frame
    await RenderingServer.frame_post_draw
    var shot=root.get_texture().get_image()
    if shot.save_png(OS.get_environment("LETTER_SHOTS")+"/"+id+".png")!=OK:
        push_error("Snapshot failed")
        quit(1)
func run():
    var game=load("res://campus.tscn").instantiate()
    root.add_child(game)
    await process_frame
    game.chooser.find_child("Chinese",true,false).pressed.emit()
    await process_frame
    game.show_page("news")
    await snap("godot-inbox")
    game.show_page("guide.south")
    await snap("godot-guide")
    game.action("language")
    await snap("godot-en")
    game.letter_action("door:library-east-1ujcrvu")
    assert(game.j.marker=="door:library-east-1ujcrvu")
    await snap("godot-map")
    game.queue_free()
    await process_frame
    quit()
