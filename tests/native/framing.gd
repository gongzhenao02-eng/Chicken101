extends SceneTree
func _initialize():run.call_deferred()
func run():
    var g=load("res://campus.tscn").instantiate()
    root.add_child(g)
    await process_frame
    if g.chooser:g.select_language("zh",false)
    g.resume()
    g.set_process(false)
    g.set_physics_process(false)
    g.j.quiet=true
    g.j.view=4
    var total=0
    var missed=0
    var compressed=0
    # Probe actual camera projection at each active door. This measures the
    # frame bounds, separate from the rendered occlusion masks in clear26.
    var extent=root.get_visible_rect().size
    var lo=9999.
    var hi=0.
    for d in g.data.doors:
        if not d.active:continue
        g.s.x=d.outside.x
        g.s.y=d.outside.y
        for step in 8:
            g.world.orbit.yaw=step*TAU/8.
            for pitch in [-.18,0.,1.]:
                g.world.orbit.tilt=pitch
                g.world.draw_world(1./60.,false)
                var camera=g.world.camera
                var foot=g.world.actor.people[g.j.avatar].pivot.position
                var a=camera.unproject_position(foot)
                var b=camera.unproject_position(foot+Vector3.UP*1.85)
                lo=minf(lo,b.y/extent.y)
                hi=maxf(hi,a.y/extent.y)
                total+=1
                if g.world.distance<5.34:compressed+=1
                if not root.get_visible_rect().has_point(a) or not root.get_visible_rect().has_point(b) or camera.is_position_behind(foot):missed+=1
    print("Godot framing replays ",total," outside ",missed," compressed ",compressed," min ",lo," max ",hi)
    g.queue_free()
    await process_frame
    quit(1 if missed or total<1584 or hi>.86 or compressed<1 else 0)
