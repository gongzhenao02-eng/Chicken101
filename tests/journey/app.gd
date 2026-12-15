extends SceneTree
func _initialize():
    run.call_deferred()

func check(ok,step):
    if not ok:
        print("FAIL ",step)
        quit(1)
        assert(false,step)

func run():
    var app=load("res://campus.tscn").instantiate()
    root.add_child(app)
    app.endpoint=OS.get_environment("TEST_ORIGIN")
    await process_frame
    app.chooser.find_child("English",true,false).pressed.emit()
    await process_frame
    app.set_process(false)
    app.set_physics_process(false)
    app.show_page("mine")
    var a=app.identity
    var n=LineEdit.new()
    var p=LineEdit.new()
    n.text="local-fixture"
    p.text=OS.get_environment("TEST_PASS")
    a.open_player(n,p,true)
    check(a.user and a.user.id==app.j.owner,"local player")
    app.j.saved.append("club:heart")
    app.save()
    n.text="demo-reader"
    p.text=OS.get_environment("TEST_PASS")
    await a.login(n,p)
    check(a.account and a.account.id>0,"app login")
    var status=await a.request("/api/player")
    check(status and status.account==a.account.id,"summary")
    var l={"target":int(status.account),"player":a.user.id,"proof":a.secret}
    var r=await a.request("/api/player/bind",l,HTTPClient.METHOD_POST)
    check(r!=null,"app bind")
    var b=l.duplicate()
    b.merge({"batch":a.uuid(),"sourceVersion":2,"revision":int(status.revision),"items":[{"key":"mark:club:heart","value":"","choice":"keep"}]})
    var preview=await a.request("/api/player/preview",b,HTTPClient.METHOD_POST)
    check(preview and preview.count==1,"app preview")
    var applied=await a.request("/api/player/apply",b,HTTPClient.METHOD_POST)
    check(applied and applied.count==1,"app apply")
    a.logout()
    await create_timer(.7).timeout
    check(not a.cookie and not a.account and app.j.owner=="guest" and not app.j.saved.has("club:heart"),"app logout")
    n.text="local-fixture"
    p.text=OS.get_environment("TEST_PASS")
    a.open_player(n,p,false)
    check(app.j.saved.has("club:heart"),"offline owner")
    n.free()
    p.free()
    print("PASS Godot local lock, project login, protected CSRF transfer, logout and offline recovery")
    quit()
