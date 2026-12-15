extends SceneTree
func _initialize():
    run.call_deferred()

func check(condition,label):
    if not condition:
        push_error(label)
        quit(1)

func run():
    var game=load("res://campus.tscn").instantiate()
    root.add_child(game)
    await process_frame
    check(game.world.model_count==2904,"missing model")
    for k in ["map","resources","community","clubs","choose","tasks","diary","settings","passport","news","npc:south-guard","resource:library","point:south-gate-space"]:
        game.show_page(k)
        check(game.list.get_child_count()>2,k)
        game.back()
    game.action("language")
    check(game.j.lang=="en","language")
    game.resume()
    game.action("music")
    check(game.audio.stream!=null,"audio")
    game.action("music")
    game.j.saved.append("resource:it-help")
    game.j.plans.append("test")
    game.save()
    var store=game.store
    var s=game.s
    var d=s.doors["door:library-east-1ujcrvu"]
    s.x=d.inside.x
    s.y=d.inside.y
    s.scene=d.scene
    s.last=d.id
    game.world.draw_world(0,false)
    game.save()
    var v=store.restore(s)
    check(v.scene=="library" and v.saved==game.j.saved and v.plans==game.j.plans,"save")
    v.owner="PLAYER"
    check(not store.valid(s,v),"owner")
    var f=FileAccess.open(store.PATH,FileAccess.WRITE)
    f.store_string("{")
    f.close()
    check(store.restore(s).scene=="campus" and store.blocked,"backup")
    check(not store.commit(s,game.j),"preserve corrupt save")
    game.queue_free()
    await process_frame
    print("Godot UI, audio, scene, journal and recovery OK")
    quit()
