extends SceneTree
# Photo session. The poses come directly from the current client, with the
# six primary avatars set together for a cast portrait. Not a network session.
var game
var output=OS.get_environment("CAST_SHOTS")
var party=[]
var shift=[-2.35,-1.41,-.47,.47,1.41,2.35]
var identities=["05-linyue","03-zhenshu","01-qinghe","04-xingran","02-moning","06-wenche"]

func _initialize():run.call_deferred()

func snap(name):
    await process_frame
    await RenderingServer.frame_post_draw
    assert(root.get_texture().get_image().save_png(output+"/"+name+".png")==OK)

func run():
    game=load("res://campus.tscn").instantiate()
    root.add_child(game)
    await process_frame
    game.chooser.find_child("Chinese",true,false).pressed.emit()
    await process_frame
    game.set_process(false)
    game.set_physics_process(false)
    game.resume()
    game.hud.hide()
    game.caption.hide()
    game.s.stroll=true
    game.j.view=3
    game.j.zoom=2.282
    game.j.quiet=false
    game.s.prefs.mode="neutral"
    var stage=game.world
    var cast=stage.actor
    var origin=game.s.world(game.s.x,game.s.y)
    stage.draw_world(1.0,false)
    cast.people[game.j.avatar].pivot.visible=false
    for id in identities:
        var key="pose-"+id
        var o=cast.spawn(id,key)
        cast.people.erase(key)
        party.append(o)
    var kitty=cast.spawn("cat-0","kitten")
    cast.people.erase("kitten")
    kitty.pivot.position=origin+Vector3(-.021,.022,1.16)
    kitty.pivot.rotation.y=-.5
    root.msaa_3d=Viewport.MSAA_2X
    for pose in ["class","lantern","daybreak"]:
        game.s.prefs.mode={"class":"neutral","lantern":"night","daybreak":"gold"}[pose]
        stage.draw_world(.23,false)
        cast.people[game.j.avatar].pivot.visible=false
        var angle=.208
        var point=origin+Vector3(0,.99,0)
        stage.camera.size=3.82
        stage.camera.position=point+Vector3(0,sin(angle)*500,cos(angle)*500)
        stage.camera.look_at(point)
        stage.flowers.scan(game.s,point,4.4,1.91,angle,1,game.s.prefs.mode,false)
        for i in range(6):
            var actor=party[i]
            actor.pivot.position=origin+Vector3(shift[i],.018,-.098*shift[i]*shift[i])
            actor.pivot.rotation.y=-.064*shift[i]
            cast.paint(actor,"wave" if i==2 or i==5 else "idle",[.01,.074,.315,.91,.171,.57][i])
        cast.paint(kitty,"tail",.215)
        await snap("atelier-"+pose+"-23")
    print("PASS six students and one campus cat")
    quit()
