extends SceneTree
var game
var s
var cast
var dt=1.0/60.0
func _initialize():
    run.call_deferred()

func run():
    game=load("res://campus.tscn").instantiate()
    root.add_child(game)
    await process_frame
    game.chooser.find_child("Chinese",true,false).pressed.emit()
    await process_frame
    game.set_process(false)
    game.set_physics_process(false)
    game.resume()
    s=game.s
    cast=game.world.actor
    s.stroll=true
    game.preview_motion("wave")
    game.keys[KEY_D]=true
    game._physics_process(dt)
    assert(cast.demo=="" and game.moving)
    var before=cast.clock
    var start=s.x
    game._notification(Node.NOTIFICATION_WM_WINDOW_FOCUS_OUT)
    game._physics_process(dt)
    game._process(.4)
    assert(game.keys.is_empty() and cast.clock==before and s.x==start)
    game._notification(Node.NOTIFICATION_WM_WINDOW_FOCUS_IN)
    print("PASS gesture cancel, focus pause, release keys")
    s.x=1589
    s.y=464
    var seen={}
    for dir in [[0,1],[0,-1],[1,0],[1,1],[-1,-1],[-1,0],[0,1]]:
        for i in range(34):
            s.step(dir[0],dir[1],false)
            game.world.draw_world(dt,true)
            if cast.requested:seen[cast.requested]=true
            assert(cast.people[game.j.avatar].pivot.global_transform.is_finite())
    assert(seen.has("left180") or seen.has("right180"))
    game.world.draw_world(dt,false)
    assert(cast.playing=="brake")
    for i in range(42):game.world.draw_world(dt,false)
    assert(cast.playing=="idle")
    print("PASS turns, brake, idle ",seen.keys())
    for row in [[781.70954,621.30753,"slope"],[478.09598,633.32666,"stairs"]]:
        s.x=row[0]
        s.y=row[1]-.05
        cast.yaw=0
        cast.prev=s.world(s.x,s.y)
        s.step(0,1,false)
        game.world.draw_world(dt,true)
        var p=cast.people[game.j.avatar].pivot.position
        assert(cast.playing==row[2] and absf(p.y-cast.ground(p.x,p.z))<.001)
        print("PASS paving edge ",cast.playing," at ",p)
    var door=s.doors["door:conference-center-west-1lva3mb"]
    s.x=door.outside.x
    s.y=door.outside.y
    for i in range(110):
        s.step(1,0,false)
        game.world.draw_world(dt,true)
        if s.scene==door.scene:break
    assert(s.scene==door.scene and cast.playing=="door")
    # Walk into the room far enough to clear the existing same-door latch.
    for i in range(80):
        s.step(1,0,false)
        game.world.draw_world(dt,true)
    assert(s.lock=="")
    for i in range(180):
        s.step(-1,0,false)
        game.world.draw_world(dt,true)
        if s.scene=="campus":break
    assert(s.scene=="campus" and cast.playing=="door")
    print("PASS return through same door")
    game.queue_free()
    # Give the audio server time to retire its pending playback references.
    await create_timer(.36).timeout
    await process_frame
    quit()
