extends SceneTree
var g
var a
var st
func _initialize():run.call_deferred()
func snap(key,t=.45):
    a.elapsed=t
    a.playing=a.demo
    a.clock=1.
    if not a.people.has(g.j.avatar):g.world.draw_world(0.,false)
    a.people[g.j.avatar].last=a.demo
    a.people[g.j.avatar].age=1.
    g.world.draw_world(0.,false)
    st.tick(0.)
    await process_frame
    await RenderingServer.frame_post_draw
    root.get_texture().get_image().save_png(OS.get_environment("VISTA_OUT")+"/"+key+".png")
    print("FRAME ",key)
func run():
    g=load("res://campus.tscn").instantiate()
    root.add_child(g)
    await process_frame
    if g.chooser:g.select_language("zh",false)
    g.resume()
    g.set_process(false)
    g.set_physics_process(false)
    g.s.prefs.quality="high"
    g.s.prefs.mode="neutral"
    g.climate.mix(0.)
    g.j.avatar="01-qinghe"
    g.hud.hide()
    g.caption.hide()
    g.world.draw_world(.016,false)
    st=g.atelier
    a=g.world.actor
    st.open()
    st.choose(1)
    await snap("Atelier")
    st.tab(3)
    st.choose(0)
    await snap("Sets")
    st.finish(true)
    g.preview_motion("wave")
    g.world.portrait_zoom=2.93
    a.mood=2
    a.portrait_yaw=.137
    await snap("Wink",1.32)
    st.open(true)
    await snap("Wheel")
    st.tab(2)
    st.perform(0)
    await snap("Five",1.1)
    await st.postcard()
    for name in DirAccess.get_files_at("user://"):
        if name.begins_with("DKU-Card-"):
            DirAccess.copy_absolute("user://"+name,OS.get_environment("VISTA_OUT")+"/Card.png")
            print("FRAME Card")
    g.j.avatar="05-linyue"
    a.looks[g.j.avatar]=st.data.sets[3].look.duplicate()
    g.preview_motion("listen")
    a.portrait_yaw=-.283
    g.world.portrait_zoom=2.22
    await snap("Camera",1.1)
    g.j.avatar="03-zhenshu"
    a.looks[g.j.avatar]=st.data.sets[4].look.duplicate()
    g.preview_motion("read")
    a.portrait_yaw=.47
    await snap("Read",1.1)
    g.preview_motion("leanWall")
    a.portrait_yaw=.35
    await snap("Brick",2.)
    g.j.avatar="02-moning"
    a.looks[g.j.avatar]=st.data.sets[1].look.duplicate()
    g.preview_motion("rail")
    a.portrait_yaw=-.44
    await snap("Rail",2.)
    g.preview_motion("listen")
    g.world.portrait_zoom=1.68
    st.open(true)
    st.perform(0)
    await snap("Smile",1.73)
    st.tick(3.)
    g.j.avatar="01-qinghe"
    a.looks[g.j.avatar]=st.data.sets[2].look.duplicate()
    g.preview_motion("run")
    a.portrait_yaw=-.91
    await snap("Relay",.195)
    g.preview_motion("")
    g.hide_hud=true
    g.j.view=4
    g.j.zoom=1.14
    g.s.x=1269.5
    g.s.y=1188.73
    g.s.prefs.mode="gold"
    g.s.prefs.weather="clear"
    g.s.prefs.season="spring"
    g.world.orbit.yaw=0.
    g.world.orbit.goal=0.
    g.world.orbit.tilt=-.126
    g.world.orbit.pitch=-.126
    g.world.draw_world(.016,false)
    a.yaw=PI
    st.open(true)
    st.perform(5)
    g.hide_hud=false
    a.action_time=.88
    await snap("Spring")
    g.queue_free()
    await process_frame
    quit()
