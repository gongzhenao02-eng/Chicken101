extends SceneTree
var game
var out=OS.get_environment("CAST_SHOTS")
func _initialize():
    run.call_deferred()

func snap(id):
    await process_frame
    await RenderingServer.frame_post_draw
    if root.get_texture().get_image().save_png(out+"/"+id+".png")!=OK:
        push_error("Could not capture "+id)
        quit(1)

func run():
    game=load("res://campus.tscn").instantiate()
    root.add_child(game)
    await process_frame
    game.chooser.find_child("Chinese",true,false).pressed.emit()
    await process_frame
    game.set_process(false)
    game.set_physics_process(false)
    var w=game.world
    var group=w.actor
    var s=game.s
    var j=game.j
    game.show_page("choose")
    await snap("godot-pick-zh")
    game.action("language")
    game.show_page("studio")
    await snap("godot-studio-en")
    game.resume()
    game.hud.visible=false
    game.caption.hide()
    root.content_scale_size=Vector2i(0,0)
    root.size=Vector2i(960,640)
    w.closeup=true
    j.quiet=true
    j.view=2
    s.stroll=true
    w.draw_world(.2,false)
    await snap("godot-close")
    var dirs=[[0,1],[1,1],[1,0],[1,-1],[0,-1],[-1,-1],[-1,0],[-1,1]]
    var index=0
    for speed in [false,true]:
        for dir in dirs:
            for i in range(12):
                for n in range(5):s.step(dir[0],dir[1],speed)
                w.draw_world(1.0/12,true)
                await snap("G%04d"%index)
                index+=1
            print("direction ",dir," run ",speed," frames ",index)
    for i in range(6):
        w.draw_world(1.0/12,false)
        await snap("G%04d"%index)
        index+=1
    print("footsteps ",group.contacts)
    assert(group.contacts>20)
    for k in ["photo","wave","glasses","page","skate","stretch","tail"]:
        j.avatar={"photo":"02-moning","wave":"04-xingran","glasses":"05-linyue","page":"03-zhenshu"}.get(k,"01-qinghe")
        game.preview_motion(k)
        game.hud.visible=false
        w.draw_world(.2,false)
        w.draw_world(.7 if k in game.data.cast.catClips else .9,false)
        await snap("godot-"+k)
    game.preview_motion("")
    game.hud.visible=false
    var t=game.data.targets["npc:ccte_1"]
    s.x=t.x
    s.y=t.y+6
    j.view=0
    j.zoom=1.25
    w.draw_world(.2,false)
    await snap("godot-crowd")
    print("visible ",group.people.size())
    var times=[]
    for i in range(15):
        var start=Time.get_ticks_usec()
        w.draw_world(1.0/30,false)
        await process_frame
        await RenderingServer.frame_post_draw
        times.append((Time.get_ticks_usec()-start)*.001)
    print("frame times ms ",times)
    j.sky=2
    w.draw_world(.2,false)
    await snap("godot-night")
    game.show_page("npc:ccte_1")
    await snap("godot-npc")
    game.queue_free()
    await process_frame
    print("PASS Godot cast, portraits, eight directions, cats and crowd")
    quit()
