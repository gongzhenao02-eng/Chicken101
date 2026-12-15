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
    var img=root.get_texture().get_image()
    var path=output+"/"+name
    var failed=img.save_jpg(path+".jpg",.985) if name.begins_with("../frames/") else img.save_png(path+".png")
    if failed!=OK:quit(1)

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
    var edition=OS.get_environment("EDITION")
    var angle=.161
    var point=origin+Vector3(0,.963,0)
    var poses=[.07,.13,.315,.91,.171,.57]
    for pose in ["neutral","gold","night"]:
        game.s.prefs.mode=pose
        stage.draw_world(.23,false)
        cast.people[game.j.avatar].pivot.visible=false
        stage.camera.size=3.43
        stage.camera.position=point+Vector3(0,sin(angle)*500,cos(angle)*500)
        stage.camera.look_at(point)
        stage.flowers.scan(game.s,point,4.4,1.91,angle,1,game.s.prefs.mode,false)
        for i in range(6):
            var actor=party[i]
            actor.pivot.position=origin+Vector3(shift[i],.018,-.063*shift[i]*shift[i])
            actor.pivot.rotation.y=[.27,.16,.09,-.23,-.14,-.32][i]
            cast.paint(actor,"wave" if i==2 else "idle",poses[i])
        cast.paint(kitty,"tail",.215)
        await snap(pose+"-"+edition)
    game.s.prefs.mode="neutral"
    stage.draw_world(.23,false)
    cast.people[game.j.avatar].pivot.visible=false
    kitty.pivot.visible=false
    for actor in party:
        actor.pivot.visible=false
    for i in range(6):
        var a=party[i]
        a.pivot.visible=true
        a.pivot.position=origin+Vector3(0,.018,.1)
        a.pivot.rotation.y=[.38,-.12,-.22,.26,.21,-.31][i]
        cast.paint(a,"idle",poses[i])
        point=origin+Vector3(.0,1.422*a.pivot.scale.y,.128)
        stage.camera.size=.975
        stage.camera.position=point+Vector3(0,sin(.10)*500,cos(.10)*500)
        stage.camera.look_at(point)
        await snap(identities[i]+"-"+edition)
        a.pivot.visible=false
    if edition=="24":
        print("PASS baseline")
        quit()
        return
    # Use the same light, art direction and mesh layers as the F7 studio.
    assert(stage.garden_ratio>1.0)
    var team=[.01,.125,.316,.692,.141,.57]
    for i in range(6):
        var a=party[i]
        a.mesh.layers=3
        a.shadow.layers=3
        a.pivot.position=origin+Vector3(0,.018,.1)
        a.pivot.visible=true
        a.pivot.rotation.y=[.22,-.265,-.24,.08,.30,-.18][i]
        cast.paint(a,"idle",poses[i])
        frame_camera(stage,origin+Vector3(0,1.321*a.pivot.scale.y,.11),1.17,.10)
        await snap("studio-"+identities[i])
        a.pivot.visible=false
    kitty.mesh.layers=3
    kitty.shadow.layers=3
    kitty.pivot.position=origin+Vector3(-.04,.021,.93)
    var dt=1.0/30
    var frames=510 if OS.get_environment("FILM")=="1" else 0
    for f in range(-1,frames):
        var n=0 if f<90 else (1 if f<150 else (2 if f<210 else (3 if f<288 else (4 if f<366 else (5 if f<426 else 6)))))
        if f<0:n=6
        var t=(f-[0,90,150,210,288,366,426][n])*dt
        var dolly=smoothstep(0,[3.,2.,2.,2.6,2.6,2.,2.8][n],t)
        var index=[2,4,1,3,0,5,0][n]
        var actor=party[index]
        for i in range(6):party[i].pivot.visible=(i==index or n==6)
        kitty.pivot.visible=n==6
        if n==6:
            if f<0:t=.757
            for i in range(6):
                var a=party[i]
                a.pivot.position=origin+Vector3(shift[i]*.83,.018,-.039*shift[i]*shift[i])
                a.pivot.rotation.y=[.22,-.087,.13,-.22,-.11,-.29][i]
                var hello=i==2 and t<2.45
                var p=t/2.45 if hello else fmod(team[i]+t/4,1.0)
                cast.paint(a,"wave" if hello else "idle",p,1. if f<0 or f==426 else dt)
            cast.paint(kitty,"tail",t/3.3)
            point=origin+Vector3(0,1.104,0)
            frame_camera(stage,point,2.817 if f<0 else 2.984-.19*dolly,.14)
        else:
            var mode=["wave" if t<2.45 else "idle","idle","idle","run","walk","idle"][n]
            var phase=fmod((t if n!=0 or t<2.45 else t-2.45)/cast.spec.clips[mode].seconds,1.0)
            actor.pivot.position=origin+Vector3(0,.018,0)
            actor.pivot.rotation.y=[-.34+.56*dolly,.51-.76*dolly,-.42+.58*dolly,-1.39+.72*dolly,1.39-.99*dolly,-.62+.73*dolly][n]
            cast.paint(actor,mode,phase,1.0 if t==0 else dt)
            var lift=[1.32-.31*dolly,1.31,1.25+.11*dolly,.936,.94,1.28][n]
            var field=[1.21+.95*dolly,1.18-.13*dolly,1.29-.23*dolly,2.215-.082*dolly,2.33-.16*dolly,1.28-.173*dolly][n]
            point=actor.pivot.position+Vector3(0,lift*actor.pivot.scale.y,0)
            frame_camera(stage,point,field,.135)
        if f<0:await snap("South-Gate-25")
        else:await snap("../frames/f%04d"%f)
    print("PASS six students, one campus cat and Water Court studio ",edition)
    quit()

func frame_camera(stage,point,size,angle):
    stage.camera.size=size
    stage.camera.position=point+Vector3(0,sin(angle)*500,cos(angle)*500)
    stage.camera.look_at(point)
    stage.studio_layers(true)
