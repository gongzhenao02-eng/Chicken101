extends SceneTree

func _initialize():
    run.call_deferred()

func find_action(root_node,key):
    for b in root_node.find_children("*","Button",true,false):
        if b.get_meta("action","")==key:return b
    return null

func run():
    var g=load("res://campus.tscn").instantiate()
    root.add_child(g)
    await process_frame
    if g.chooser:g.select_language("zh",false)
    await process_frame
    var s=g.s
    g.resume()
    g.s.prefs.mode="noon"
    g.s.prefs.weather="drizzle"
    g.world.draw_world(.05,false)
    assert(g.world.actor.people.has("ambient/0"))
    assert(g.world.actor.people["ambient/0"].extra.visible)
    var rider=g.world.actor.people["ambient/0"].rig
    g.s.prefs.crowds=false
    g.world.draw_world(.05,false)
    assert(not g.world.actor.people.has("ambient/0"))
    assert(not rider.is_visible_in_tree())
    g.s.prefs.crowds=true
    g.world.draw_world(.05,false)
    assert(g.world.actor.people["ambient/0"].rig==rider and rider.is_visible_in_tree())
    assert(g.world.facade_details.size()>0 and g.world.range_mode==1)
    g.s.prefs.quality="high"
    g.world.draw_world(.05,false)
    assert(g.world.range_mode==0 and g.world.facade_details[0][0].visibility_range_end==0.)
    g.s.prefs.quality="dynamic"
    g.s.prefs.crowds=false
    g.show_page("resources")
    var search=g.list.find_children("*","LineEdit",true,false)[0]
    g.reuse(search,"LIB 1001")
    assert(find_action(g.list,"resource:floor-plan"))
    g.reuse(search,"ab-1087")
    assert(find_action(g.list,"resource:official-campus-map"))
    assert(not find_action(g.list,"resource:floor-plan"))
    find_action(g.list,"room").pressed.emit()
    assert(g.j.marker=="place:academic-building")
    g.follow_route()
    assert(g.trip.points.size()>0)
    g.show_page("moments")
    var first=g.data.walks[0].ids[0]
    find_action(g.list,first).pressed.emit()
    assert(not find_action(g.list,"observe"))
    g.observe_view(g.data.moments[first])
    assert(not g.collected(first))
    find_action(g.list,"walkHere").pressed.emit()
    assert(g.store.read(g.store.PATH).marker==first)
    for route in g.data.walks:
        for id in route.ids:
            var m=g.data.moments[id]
            g.mark(id)
            g.follow_route()
            assert(g.trip and g.trip.points.size()>0,id)
            s.x=m.x
            s.y=m.y
            g.show_page(id)
            find_action(g.list,"observe").pressed.emit()
            assert(g.collected(id) and not g.j.marker)
            assert(not find_action(g.list,"observe"))
            g.observe_view(m)
            assert(g.j.progress.count("moment/"+id)==1)
            if id!=route.ids.back():
                find_action(g.list,"nextView").pressed.emit()
                assert(g.j.marker==route.ids[route.ids.find(id)+1])
    g.resume()
    var journal=g.store.read(g.store.PATH)
    assert(journal.stamps.count("campus-observer")==1)
    assert(g.store.valid(s,journal))
    g.show_page("moments")
    g.action("language")
    assert(g.j.lang=="en")
    g.show_page("track")
    find_action(g.list,"trackGo").pressed.emit()
    g.follow_route()
    assert(g.trip and g.store.read(g.store.PATH).marker=="track")
    var path=g.data.startLine.path
    for direction in [1,-1]:
        s.x=path[0][0]
        s.y=path[0][1]
        g.show_page("track")
        find_action(g.list,"trackStart").pressed.emit()
        assert(g.lap.active and not g.j.marker)
        for i in range(1,path.size()+1):
            var p=path[posmod(i*direction,path.size())]
            s.x=p[0]
            s.y=p[1]
            var event=g.lap.tick(s,g.j,i*(300 if direction==1 else 250))
            assert(event==("trackFinish" if i==path.size() else ""))
    assert(g.lap.time_label(g.lap.best_time(g.j))=="1:39.75")
    g.save()
    assert(g.lap.best_time(g.store.read(g.store.PATH))==99750)
    g.lap.arm(s)
    s.x=path[120][0]
    s.y=path[120][1]
    assert(g.lap.tick(s,g.j,1000)=="trackFailed")
    print("PASS 12 Godot route cards, on-site awards, readback, rooms, rain, opt-out and language")
    for direction in [1,-1]:
        var runner=preload("res://motion.gd").new(g.data,s.grids)
        var timer=preload("res://lap.gd").new()
        var notebook=g.store.blank(runner)
        runner.x=path[0][0]
        runner.y=path[0][1]
        assert(timer.arm(runner))
        var outcome=""
        for frame in 9500:
            var p=path[posmod(timer.at+5*direction,path.size())]
            var aim=Vector2(p[0]-runner.x,p[1]-runner.y).normalized()
            var door=runner.travel.tick(runner,aim.x,aim.y,true,0,runner.stroll)
            assert(not door and runner.clear(runner.x,runner.y))
            outcome=timer.tick(runner,notebook,frame*1000./60)
            if outcome:break
        assert(outcome=="trackFinish")
        print("PASS Godot running under travel physics ",direction," ",timer.time_label(timer.result))
    print("PASS Godot lap directions, timing, rerun, best time and rejected shortcut")
    g.queue_free()
    await process_frame
    quit()
