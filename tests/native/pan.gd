extends SceneTree
# Run with a fresh user data directory and a fixed resolution for both builds.
# godot --resolution 720x450 --path build/native/app -s /absolute/path/to/pan.gd
# Headless measures CPU update times only. The windowed variant also waits for
# completed frames and optionally writes one capture per site to VISTA_OUT.
func _initialize():
    run.call_deferred()

func run():
    var gfx=DisplayServer.get_name()!="headless"
    var g=load("res://campus.tscn").instantiate()
    root.add_child(g)
    await process_frame
    if g.chooser:g.select_language("zh",false)
    g.resume()
    g.set_process(false)
    g.set_physics_process(false)
    g.hide_hud=true
    g.ui.hide()
    g.hud.hide()
    g.j.view=4
    g.j.zoom=1.
    g.j.quiet=false
    g.s.prefs.quality="dynamic"
    g.s.prefs.mode="neutral"
    g.s.prefs.season="spring"
    g.s.prefs.weather="clear"
    root.scaling_3d_scale=1.
    var w=g.world
    var s=g.s
    var loops=32 if gfx else 200
    for site in [["gate",1269.5,1188.73,0.],["AB",698.16,727.58,1.25],["library",1088.88,848.14,-.52],["IB",612.5,917.91,.23]]:
        s.travel.reset()
        s.x=site[1]
        s.y=site[2]
        w.focus=s.world(s.x,s.y)+Vector3.UP*1.42
        w.orbit.yaw=site[3]
        var costs=[]
        var totals=[]
        var draws=[]
        var tris=[]
        var sizes=[]
        var prev=0
        for i in loops+4:
            var u=maxi(0,i-4)/float(loops-1)
            var t=Time.get_ticks_usec()
            w.orbit.yaw=site[3]+sin(TAU*u)*.96
            s.travel.tick(s,0,-1,true,0,true)
            w.draw_world(1./60.,true)
            var cpu=Time.get_ticks_usec()-t
            if gfx:
                await process_frame
                await RenderingServer.frame_post_draw
            var end=Time.get_ticks_usec()
            if i>=4:
                costs.append(cpu*.001)
                totals.append((end-prev)*.001)
                draws.append(RenderingServer.get_rendering_info(RenderingServer.RENDERING_INFO_TOTAL_DRAW_CALLS_IN_FRAME))
                tris.append(RenderingServer.get_rendering_info(RenderingServer.RENDERING_INFO_TOTAL_PRIMITIVES_IN_FRAME))
                var n=0
                for count in w.flowers.count.values():n+=count
                sizes.append(n)
            prev=end
            if gfx and i==11 and OS.get_environment("VISTA_OUT"):
                root.get_texture().get_image().save_png(OS.get_environment("VISTA_OUT")+"/"+site[0]+".png")
                prev=Time.get_ticks_usec()
        costs.sort()
        totals.sort()
        draws.sort()
        tris.sort()
        print("BENCH ",site[0]," CPU median/p95 %.3f %.3f | frame %.2f %.2f | draws %d tri %d | items %d hash %d" % [costs[loops/2],costs[ceili(.95*loops)-1],totals[loops/2],totals[ceili(.95*loops)-1],draws[loops/2],tris[loops/2],sizes.reduce(func(a,b):return a+b),hash(sizes)])
    g.queue_free()
    await process_frame
    quit()
