extends SceneTree
var game
var out=OS.get_environment("VISTA_OUT")
func _initialize():run.call_deferred()

func shot(label):
    await process_frame
    await RenderingServer.frame_post_draw
    var img=root.get_texture().get_image()
    if img.save_png(out+"/"+label+".png")!=OK:
        push_error("Could not save "+label)
        quit(1)
    print("FRAME ",label," ",game.s.travel.height)

func run():
    game=load("res://campus.tscn").instantiate()
    root.add_child(game)
    await process_frame
    if game.chooser:game.select_language("zh",false)
    game.resume()
    game.set_process(false)
    game.set_physics_process(false)
    game.s.prefs.quality="high"
    game.j.view=4
    root.scaling_3d_scale=1.
    game._process(.02)
    game.world.draw_world(.02,false)
    await shot("01-south-gate")
    var s=game.s
    var o=game.world.orbit
    s.x=s.data.spawn.x-2.42*s.data.meterScale
    s.y=s.data.spawn.y-4.98*s.data.meterScale
    game.hide_hud=true
    game._process(.02)
    for frame in 42:
        s.travel.tick(s,0,-1,true,1 if frame==10 else 0,true)
        o.yaw=.91
        game.world.draw_world(1./60.,true)
        if frame==28:await shot("02-arc")
    game.hide_hud=false
    game.toggle_lens()
    game._process(.02)
    game.world.draw_world(.015,true)
    await shot("03-overlook")
    # Repeat with unchanged simulation coordinates and no overlays, to
    # compare the stone detail, warm lamps and sky across the whole day.
    game.hide_hud=true
    game.j.view=4
    game.j.zoom=1.
    game.j.quiet=true
    s.travel.reset()
    s.x=s.data.spawn.x
    s.y=s.data.spawn.y
    o.yaw=0.
    o.tilt=0.
    o.goal=0.
    o.pitch=0.
    game._process(.02)
    for mode in ["neutral","gold","night"]:
        s.prefs.mode=mode
        game.world.draw_world(0.,false)
        await shot("court-"+mode)
    s.prefs.mode="neutral"
    o.tilt=.516
    o.yaw=.38
    game.j.zoom=1.5
    game.world.draw_world(0.,false)
    await shot("court-detail")
    game.queue_free()
    await process_frame
    quit()
