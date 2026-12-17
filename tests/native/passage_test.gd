extends SceneTree
const Navigator=preload("res://passage.gd")
const Finder=preload("res://finder.gd")
func _initialize():
    run.call_deferred()

func run():
    var g=load("res://campus.tscn").instantiate()
    root.add_child(g)
    await process_frame
    if g.chooser:g.select_language("zh",false)
    await process_frame
    g.resume()
    g.set_physics_process(false)
    g.set_process(false)
    var data=g.data
    var s=g.s
    var v=g.lookout
    var p=g.passage
    var pref=s.prefs.season
    var index=data.finder+data.footways
    for q in ["学术广场","博学大道","二期本科生公寓","SPC","VCT","ADB","CCT","LIB1124","LIB2008"]:
        assert(Finder.find(index,q))
    var ids=[]
    for t in data.lookouts:
        for q in t.title:assert(Finder.find(index,q))
        ids.append(t.to)
    for t in data.footways:
        ids.append(t[0])
        for label in data.words['target.'+t[0]+'.title']:
            var found=false
            for match_row in Finder.find(index,label):
                if match_row.id==t[0]:found=true
            assert(found,label)
    ids.append_array(["place:library","place:innovation-building","place:community-center-e"])
    for i in [0,2,3,4,5,9,10,11,12,15]:
        var shot=data.lookouts[i]
        var eye=v.vec(shot.eye)
        var hit=Navigator.address(data,eye,(v.vec(shot.at)-eye).normalized())
        assert(hit.place==shot.place)
    assert(Navigator.address(data,Vector3(372,18,0),Vector3.DOWN).jet)
    assert(Navigator.address(data,Vector3(-221,18,0),Vector3.DOWN).water)
    var before=[s.x,s.y,s.scene,g.j.marker,g.j.progress.duplicate()]
    v.open(4)
    for i in 4:
        v.key(KEY_C)
        assert(g.world.sight.season==i and s.prefs.season==pref)
    v.key(KEY_A)
    g.world.draw_world(.001,false)
    assert(g.world.camera.projection==Camera3D.PROJECTION_ORTHOGONAL)
    v.key(KEY_R)
    assert(v.orbit and not v.overview)
    v.leave()
    assert(before==[s.x,s.y,s.scene,g.j.marker,g.j.progress])
    assert(ids.size()==34)
    for id in ids:
        s.x=data.spawn.x
        s.y=data.spawn.y
        p.walk(id)
        assert(p.route and s.scene=="campus")
        var goal=p.route.points[-1]
        for step in 20000:
            if not p.route:break
            var start=Vector2(s.x,s.y)
            p.tick()
            assert(s.scene=="campus" and start.distance_to(Vector2(s.x,s.y))<.131)
        assert(not p.route and goal.distance_to(Vector2(s.x,s.y))<.02,id)
    p.walk("place:library")
    p.tick()
    g.keys[KEY_D]=true
    g._physics_process(.01667)
    assert(not p.route)
    g.keys.clear()
    g.show_page("path:academic-quad")
    assert(g.panel.visible)
    g.show_page("place:library")
    g.resume()
    print("PASS Godot 34 assisted walks, four seasons, semantic taps, orbit, campus overview and interruption")
    quit()
