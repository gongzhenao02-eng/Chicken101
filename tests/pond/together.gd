extends SceneTree
var game
var started=0
var done=false
func _initialize():
    start.call_deferred()
func start():
    game=load("res://campus.tscn").instantiate()
    game.endpoint=OS.get_environment("TEST_ORIGIN")
    root.add_child(game)
    await process_frame
    game.chooser.find_child("English",true,false).pressed.emit()
    await process_frame
    game.s.stroll=false # path.mjs replays commute-speed inputs
    var n=LineEdit.new()
    var p=LineEdit.new()
    n.text="demo-owner"
    p.text=OS.get_environment("TEST_PASS")
    await game.identity.login(n,p)
    n.free()
    p.free()
    if not game.identity.account:
        quit(2)
        return
    await game.pond.join(int(OS.get_environment("TEST_CHANNEL")),"")
    started=Time.get_ticks_msec()
    var inputs=JSON.parse_string(FileAccess.get_file_as_string(OS.get_environment("TEST_ROUTE")))
    var walking=false
    var met=0
    var next=0
    var separated=false
    for i in range(3600):
        await process_frame
        if game.pond.epoch and not done:
            done=true
            var file=FileAccess.open(OS.get_environment("TEST_CODE"),FileAccess.WRITE)
            file.store_string(game.pond.room)
            file.close()
        if not walking and game.s.peers.size()>0:
            game.pond.wave=true
            if game.s.peers.values()[0].wave:
                print("PASS Godot received web wave, peer count ",game.s.peers.size())
                game.set_physics_process(false)
                walking=true
                next=Time.get_ticks_msec()
        if walking and Time.get_ticks_msec()>=next:
            next+=50
            var dir=inputs.pop_front() if inputs.size()>0 else [0,0]
            game.pond.tick(.05,dir[0],dir[1],false)
            if not game.pond.epoch:
                print("FAIL connection lost")
                quit(3)
                return
            if i%48<2:print("route ",inputs.size()," ",game.s.scene," peers ",game.s.peers.size()," separated ",separated," met ",met," seq ",game.pond.seq)
            if game.s.scene=="library":
                if game.s.peers.size()==0:separated=true
                elif game.s.peers.values()[0].sceneId=="library" and separated:
                    met+=1
                    if met>=96:
                        print("PASS Godot library, out of range then reunited")
                        game.pond.leave()
                        quit(0)
                        return
        if Time.get_ticks_msec()-started>65000:break
    print("FAIL Godot sync ",game.pond.synced)
    quit(1)
