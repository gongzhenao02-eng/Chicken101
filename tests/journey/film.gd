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
    game.show_page("npc:south-guard")
    await snap("godot-guard-zh")
    game.show_page("mine")
    await snap("godot-mine-zh")
    game.show_page("boot")
    var field=game.list.find_children("*","LineEdit",false,false)[0]
    game.reuse(field,"CCTE")
    await process_frame
    await process_frame
    game.list.get_parent().scroll_vertical=9999
    await snap("godot-search-zh")
    game.action("language")
    game.show_page("npc:ccte_1")
    await snap("godot-zack-en")
    game.mark(game.data.doors[14].id)
    game.follow_route()
    game.guide()
    game.world.draw_world(0.2,false)
    await snap("godot-path-en")
    game.show_page("map")
    await snap("godot-map-en")
    var person=game.data.targets["club:heart"]
    game.feed={"hosts":[{"club":"club:heart","gate":"door:community-center-e-south-2mh8w3","slot":0}],"events":[]}
    game.show_page("club:heart")
    assert(person.has("live"))
    game.feed={}
    game.refresh_hosts()
    assert(person.has("live"))
    game.resume()
    assert(not person.has("live"))
    print("PASS Godot withdrawal on close")
    print("PASS Godot captured six views")
    quit()
