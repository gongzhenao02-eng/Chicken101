extends SceneTree
# Identical 60 Hz motion inputs on both releases. Draw every second step so
# that recorded playback is independent of capture and PNG encoding speed.
func _initialize():run.call_deferred()

func run():
    var game=load("res://campus.tscn").instantiate()
    root.add_child(game)
    await process_frame
    game.chooser.find_child("Chinese",true,false).pressed.emit()
    await process_frame
    game.set_process(false)
    game.set_physics_process(false)
    game.resume()
    game.hud.hide()
    game.caption.hide()
    var s=game.s
    s.stroll=true
    s.scene="campus"
    s.x=612.501155
    s.y=856.
    game.j.quiet=false
    game.j.view=2
    game.j.zoom=3.34
    s.prefs.mode="neutral"
    s.prefs.quality="high"
    root.scaling_3d_scale=1.
    var world=game.world
    world.focus=s.world(s.x,s.y)+Vector3.UP*1.18
    world.draw_world(0.,false)
    world.actor.yaw=0
    world.actor.requested=""
    var sample=OS.get_environment("SAMPLE")=="1"
    var dir=OS.get_environment("VISTA_OUT")+"/walk-"+OS.get_environment("EDITION")
    DirAccess.make_dir_recursive_absolute(dir)
    var progress=[]
    for frame in 330:
        var moving=frame<310
        for tick in 2:
            if moving:
                var prev=s.y
                var contact=s.step(0.,1.,frame<210)
                if contact or s.y<=prev or not s.clear(s.x,s.y):
                    push_error("Blocked approach "+str(frame))
                    quit(1)
                    return
        world.draw_world(1./30.,moving)
        progress.append([frame,s.x,s.y,s.scene,world.actor.playing])
        if sample and frame%30!=0 and frame!=329:continue
        await process_frame
        await RenderingServer.frame_post_draw
        var img=root.get_texture().get_image()
        if img.save_png(dir+"/%04d.png"%frame)!=OK:
            quit(1)
            return
    FileAccess.open(dir+"/route.json",FileAccess.WRITE).store_string(JSON.stringify(progress))
    print("PASS 330 frames, 620 motion ticks ",progress[-1])
    quit()
