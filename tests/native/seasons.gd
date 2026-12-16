extends SceneTree
# In-engine viewpoints, saved from the running camera, with no compositing.
var game
var out=OS.get_environment("VISTA_OUT")
var requested=OS.get_environment("SHOTS").split(",",false)
var total=0
func _initialize():run.call_deferred()

func shot(label,x,y,yaw,angle,zoom,mode,weather,season,hud=false,view=4):
    if requested.size() and not label in requested:return
    var s=game.s
    var world=game.world
    game.j.view=view
    game.j.zoom=zoom
    game.j.quiet=false
    game.hide_hud=not hud
    s.scene="campus"
    s.x=x
    s.y=y
    s.travel.reset()
    s.prefs.mode=mode
    s.prefs.season=season
    s.prefs.weather=weather
    var o=world.orbit
    o.yaw=yaw
    o.goal=yaw
    o.tilt=angle-.255
    o.pitch=o.tilt
    game._process(.015)
    if not hud:
        game.hud.hide()
        game.caption.hide()
    world.phase=12.57
    world.focus=s.world(x,y)+Vector3.UP*(world.actor.ground(s.world(x,y).x,s.world(x,y).z)+1.42)
    world.actor.yaw=yaw+PI if not hud else 0.
    world.draw_world(0.,false)
    if label=="controls":game.show_page("climate")
    await process_frame
    await RenderingServer.frame_post_draw
    var img=root.get_texture().get_image()
    if img.save_png(out+"/"+label+".png")!=OK:
        push_error("Could not save "+label)
        quit(1)
    print("FRAME ",label," clear=",s.clear(x,y)," ",img.get_size())
    total+=1

func run():
    game=load("res://campus.tscn").instantiate()
    root.add_child(game)
    await process_frame
    if game.chooser:game.select_language("zh",false)
    game.resume()
    game.set_process(false)
    game.set_physics_process(false)
    game.s.prefs.quality="high"
    game.climate.mix(0.)
    game.j.avatar="01-qinghe"
    await shot("arrival",1269.5,1188.73,0.,.255,1.,"neutral","clear","spring",true)
    await shot("spring",1269.5,1188.73,0.,.13,.83,"neutral","clear","spring")
    await shot("summer",1269.5,1188.73,0.,.13,.83,"noon","clear","summer")
    await shot("autumn",1269.5,1188.73,0.,.13,.83,"gold","clear","autumn")
    await shot("winter",1269.5,1188.73,0.,.13,.83,"mist","fog","winter")
    await shot("rain",1269.5,1188.73,0.,.243,1.,"neutral","downpour","summer")
    await shot("wet",1269.5,1188.73,.22,.288,.91,"gold","clearing","autumn")
    await shot("evening",1269.5,1188.73,-.27,.079,.74,"night","clear","summer")
    await shot("lake",617.,793.,1.51,.15,.77,"neutral","clear","summer")
    await shot("sunset",617.,793.,1.73,.095,.76,"gold","clear","autumn")
    await shot("docks",504.,563.,.5,.198,.81,"neutral","clear","spring")
    await shot("pier",490.,572.,2.52,.15,.82,"gold","clearing","summer")
    await shot("pavilion",480.,592.,-2.16,.193,.92,"neutral","cloudy","summer")
    await shot("campus",1269.,1104.,0.,.092,.62,"neutral","clear","summer")
    await shot("court",1269.,1093.,0.,.32,.81,"gold","clearing","summer")
    await shot("windows",1088.88,848.14,-.86,.10,.7,"night","drizzle","autumn")
    await shot("library",1182.37,790.38,1.278,.142,.72,"gold","clear","spring")
    await shot("cat",1109.,845.,1.16,.31,1.19,"noon","clear","summer")
    await shot("hall",682.06,529.8,-.18,.119,.65,"mist","fog","winter")
    await shot("flight",1269.5,1187.,.04,.066,.59,"neutral","clear","spring")
    await shot("walk",1268.5,1163.,-.15,.16,.74,"neutral","clear","spring")
    await shot("lane",1266.,1183.,.88,.28,1.14,"neutral","clear","spring")
    await shot("notice",1272.,1185.,-.92,.2,1.18,"noon","clear","summer")
    await shot("north",513.,634.,0.,.18,.68,"neutral","clear","summer")
    await shot("bridge",544.,638.,3.,.18,.8,"neutral","clear","summer")
    await shot("pond",514.,626.,.2,.11,.68,"gold","clear","autumn")
    await shot("gulls",550.,632.,.14,.194,.92,"neutral","clear","summer")
    await shot("plaza",1258.,1108.,0.,.209,1.,"gold","clear","summer")
    await shot("reading",1182.,794.,-.63,.14,.76,"night","drizzle","summer")
    await shot("path",513.,627.,.195,.294,.943,"neutral","clear","spring")
    await shot("canal",504.,575.,-1.4,.126,.72,"neutral","clear","summer")
    await shot("ducks",514.,626.,.28,.265,1.055,"neutral","clear","spring")
    await shot("light",514.,626.,-.819,.11,.66,"gold","clear","autumn")
    await shot("dusk",1269.5,1188.73,0.,.18,.83,"gold","clear","autumn")
    await shot("market",1269.5,1188.73,-.37,.14,.91,"night","drizzle","summer")
    await shot("east",606.,704.,1.572,.13,.805,"gold","clear","autumn")
    await shot("pondnight",606.,704.,1.572,.13,.805,"night","clear","summer")
    await shot("west",437.,701.,-1.575,.104,.66,"neutral","clear","spring")
    await shot("south",506.,783.,-.332,.094,.81,"neutral","clear","spring")
    await shot("trees",504.,552.,-1.07,.2,.71,"neutral","clear","spring")
    await shot("tower",1269.5,1117.,0.,.08,.67,"neutral","clear","spring")
    await shot("sunfall",617.,790.,1.709,.078,.59,"gold","clear","autumn")
    await shot("campanile",1269.,1050.,.16,.074,.71,"neutral","clear","summer")
    await shot("blue",606.,704.,1.847,.14,.785,"night","clear","summer")
    await shot("after",606.,704.,1.687,.102,.67,"gold","clearing","summer")
    await shot("orange",606.,704.,1.73,.079,.68,"gold","clear","autumn")
    await shot("blossoms",1269.,1188.73,.015,.116,.735,"neutral","clear","spring")
    await shot("pines",1269.,1180.,-.346,.156,.746,"neutral","clear","summer")
    await shot("copper",1269.,1188.73,.019,.192,.753,"gold","clear","autumn")
    await shot("nightwalk",514.,626.,-.24,.18,.82,"night","clear","summer")
    await shot("lanterns",1269.,1188.73,-.293,.091,.712,"night","drizzle","summer")
    await shot("backlight",490.,572.,1.761,.138,.756,"gold","clear","summer")
    await shot("morning",514.,626.,.145,.20,.877,"neutral","clear","spring")
    await shot("shade",1269.,1183.,.0,.22,.88,"mist","fog","winter")
    await shot("rainfall",1269.,1188.,.135,.19,.83,"neutral","downpour","summer")
    await shot("controls",1269.5,1188.73,0.,.255,1.,"neutral","clear","spring",true)
    print("PASS ",total," in-game shots")
    game.queue_free()
    await process_frame
    quit()
