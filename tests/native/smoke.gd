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
    check(game.chooser!=null and game.s==null,"first choice before scene")
    var first=game.chooser.find_child("Chinese",true,false)
    check(first!=null and first.accessibility_name=="简体中文","accessible language buttons")
    first.pressed.emit()
    await process_frame
    check(game.title("door:library-east-1ujcrvu")=="图书馆东门","zh door")
    check(game.world.model_count==2904,"missing model")
    for k in ["map","resources","community","clubs","choose","studio","tasks","diary","settings","passport","news","guide.south","guide.study","guide.organizer","npc:south-guard","resource:library","point:south-gate-space"]:
        game.show_page(k)
        check(game.list.get_child_count()>2,k)
        game.back()
    var cast=game.world.actor
    var original=game.j.avatar
    for id in game.data.avatars:
        game.j.avatar=id
        game.world.draw_world(.1,false)
        var model=cast.people[id]
        check(model.rig.get_bone_count()==29 and model.mesh.mesh!=null,"skinned "+id)
        check(game.world.avatars[id].get_width()==512,"portrait "+id)
    game.j.avatar=original
    game.world.draw_world(.1,false)
    var visitor=cast.people[original]
    check(visitor.rig!=cast.people["npc:south-guard"].rig,"independent rig")
    for key in game.data.cast.clips:
        cast.paint(visitor,key,.38)
        check(visitor.rig.get_bone_global_pose(visitor.rig.find_bone("AnkleL")).origin.is_finite(),key)
    for key in game.data.cast.catClips:
        cast.demo=key
        game.world.draw_world(.1,false)
        check(cast.people["cat-0"].last==key,"preview "+key)
    cast.demo=""
    game.world.draw_world(.1,false)
    check(visitor.pivot.visible,"return from cat preview")
    game.j.avatar=original
    var fixture=JSON.parse_string(FileAccess.get_file_as_string("res://tasks-test.json"))
    var test=game.store.blank(game.s)
    test.progress=game.data.tasks.map(func(q):return q.id)
    test.saved=["resource:library","club:heart"]
    for e in fixture.events:game.Tasks.progress(game.data,test,e)
    check(test.stamps==fixture.stamps and test.progress==fixture.progress,"tasks")
    game.action("language")
    check(game.j.lang=="en","language")
    check(game.title("door:library-east-1ujcrvu")=="Library east entrance","en door")
    check(game.language.preference()=="en","language persistence")
    check(game.language.unread(0)=="You have no unread notifications.","zero")
    check(game.language.unread(1)=="You have one unread notification.","one")
    check(game.language.unread(9)=="You have 9 unread notifications.","many")
    game.show_page("map")
    var search=game.list.find_children("*","LineEdit",false,false)[0]
    search.text="图书馆"
    var pos=Vector2(game.s.x,game.s.y)
    game.action("language")
    check(game.list.find_children("*","LineEdit",false,false)[0].text=="图书馆","retain query")
    game.action("language")
    check(Vector2(game.s.x,game.s.y)==pos,"retain position")
    game.show_page("diary")
    game.list.find_children("*","LineEdit",false,false)[0].text="Meet at 图书馆"
    game.action("language")
    check(game.list.find_children("*","LineEdit",false,false)[0].text=="Meet at 图书馆","private draft")
    game.action("language")
    game.resume()
    game.action("music")
    check(game.audio.stream!=null,"audio")
    await create_timer(.25).timeout
    check(game.audio.playing,"audio playing")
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
    game.audio.stream=null
    await create_timer(.12).timeout
    game.queue_free()
    await process_frame
    print("Godot UI, audio, scene, journal and recovery OK")
    quit()
