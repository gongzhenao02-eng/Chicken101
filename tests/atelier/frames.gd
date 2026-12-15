extends SceneTree
# Timing is from successive draws, never computed from synthetic animation time.
func _initialize(): run.call_deferred()
func run():
    var game=load('res://campus.tscn').instantiate()
    root.add_child(game)
    await process_frame
    game.chooser.find_child("Chinese",true,false).pressed.emit()
    await process_frame
    game.set_process(false)
    game.set_physics_process(false)
    game.resume()
    game.hud.sync(1)
    game.s.stroll=true
    game.j.quiet=true
    game.j.zoom=1
    game.s.prefs.mode="neutral"
    root.scaling_3d_scale=1.0
    var result=[]
    for view in [1,0]:
        game.j.view=view
        for run_id in 3:
            var samples=[]
            var counts=[]
            var last=Time.get_ticks_usec()
            for n in range(-15,72):
                game.s.x=1269.5
                game.s.y=1188.73-max(0,n)*.64
                game.world.draw_world(.033333,n>0)
                await process_frame
                await RenderingServer.frame_post_draw
                var now=Time.get_ticks_usec()
                if n>=0:
                    samples.append((now-last)/1000.0)
                    counts.append([RenderingServer.get_rendering_info(RenderingServer.RENDERING_INFO_TOTAL_DRAW_CALLS_IN_FRAME),RenderingServer.get_rendering_info(RenderingServer.RENDERING_INFO_TOTAL_PRIMITIVES_IN_FRAME)])
                last=now
            result.append({"view":view,"dt":samples,"cost":counts,"width":root.size.x,"height":root.size.y})
            var ordered=samples.duplicate()
            ordered.sort()
            print("Godot lens ",view," pass ",run_id," P50 ",ordered[36]," P95 ",ordered[68])
    var output=FileAccess.open(OS.get_environment("IRIS_LOG"),FileAccess.WRITE)
    output.store_string(JSON.stringify(result))
    output.close()
    quit()
