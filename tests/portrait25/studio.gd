extends SceneTree
var game
var output=OS.get_environment("CAST_SHOTS")
func _initialize():run.call_deferred()

func snap(name):
    await process_frame
    await RenderingServer.frame_post_draw
    var image=root.get_texture().get_image()
    if image.save_png(output+"/"+name+".png")!=OK:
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
    game.hud.hide()
    game.caption.hide()
    var stage=game.world
    var old_zoom=game.j.zoom
    game.select_avatar("01-qinghe")
    game.preview_motion("idle")
    stage.draw_world(.32,false)
    assert(stage.camera.cull_mask==2 and stage.garden.visible)
    await snap("godot-f7")
    assert(stage.sun.layers==3 and stage.fill.layers==3)
    var drag=InputEventMouseMotion.new()
    drag.button_mask=MOUSE_BUTTON_MASK_LEFT
    drag.relative=Vector2(68,0)
    game._unhandled_input(drag)
    assert(abs(stage.actor.portrait_yaw-.816)<.001)
    var zoom=InputEventMouseButton.new()
    zoom.button_index=MOUSE_BUTTON_WHEEL_UP
    zoom.pressed=true
    for i in range(9):game._unhandled_input(zoom)
    stage.draw_world(.12,false)
    assert(stage.portrait_zoom>2.7 and game.j.zoom==old_zoom)
    await snap("godot-rotation")
    game.toggle_backdrop()
    stage.draw_world(.13,false)
    assert(stage.camera.cull_mask==1 and not stage.garden.visible)
    await snap("godot-campus-detail")
    game.toggle_backdrop()
    game.preview_motion("tail")
    stage.draw_world(.16,false)
    assert(stage.actor.people["cat-0"].mesh.layers==3)
    await snap("godot-cat")
    for id in game.data.avatars:
        game.select_avatar(id)
        game.preview_motion("wave")
        stage.draw_world(.22,false)
        assert(stage.actor.people[id].mesh.layers==3 and stage.actor.people[id].pivot.visible)
        assert(stage.actor.portrait_yaw==0 and stage.portrait_zoom==1)
    game.active=true
    game.keys[KEY_D]=true
    game._physics_process(.016)
    stage.draw_world(.016,true)
    assert(stage.camera.cull_mask==1 and not stage.closeup and not stage.actor.demo and game.j.zoom==old_zoom)
    print("PASS seven identities, independent zoom and drag, backdrop toggle, cat preview and resume")
    quit()
