extends SceneTree
func _initialize():run.call_deferred()
func run():
    var g=load("res://campus.tscn").instantiate()
    root.add_child(g)
    await process_frame
    if g.chooser:g.select_language("zh",false)
    g.resume()
    g.set_process(false)
    g.set_physics_process(false)
    g.j.avatar="01-qinghe"
    var a=g.world.actor
    var st=g.atelier
    g.world.draw_world(0.,false)
    assert(not a.valid_look(null))
    assert(not a.valid_look([9]))
    for id in st.data.defaults:
        assert(a.valid_look(st.data.defaults[id]))
        g.j.avatar=id
        for mood in range(7):
            a.mood=mood
            g.world.draw_world(0.,false)
            var player=a.people[id]
            assert(player.layers29.face.mesh==a.shapes["face%dm%d"%[int(a.spec.people[id].code.substr(1)),mood]][0])
    g.j.avatar="01-qinghe"
    st.open()
    for i in range(4):st.tab(i)
    st.choose(1)
    g.world.draw_world(0.,false)
    var user=a.people[g.j.avatar]
    assert(user.layers29.hat.visible)
    st.finish()
    assert(a.looks[g.j.avatar]==st.data.defaults[g.j.avatar])
    st.open()
    st.choose(2)
    st.finish(true)
    st.saved_owner=""
    st.sync_owner()
    assert(a.looks[g.j.avatar]==st.data.sets[2].look.map(func(n):return int(n)))
    st.open()
    for i in st.draft.size():
        for j in st.data.fields[i].names.size():
            st.cycle(i,1)
            g.world.draw_world(.016,false)
    st.finish()
    st.open(true)
    st.perform(2)
    st.tick(.1)
    assert(a.mood==3 and st.bubble.visible)
    st.tick(3.)
    assert(a.mood==0 and not st.bubble.visible)
    for key in st.data.props:
        g.preview_motion(key)
        g.world.draw_world(.16,false)
        assert(user.layers29.stage.visible)
    for i in range(3):
        st.open(true)
        st.tab(2)
        st.perform(i)
        g.world.draw_world(.16,false)
        assert(a.people.has("studio-partner") and not user.layers29.stage.visible)
    g.preview_motion("")
    g.world.draw_world(0.,false)
    assert(not a.people.has("studio-partner"))
    # The support foot and the elevated foot must receive different corrections.
    var s=g.s
    s.x=s.data.spawn.x-2.42*s.data.meterScale
    s.y=s.data.spawn.y-2.40*s.data.meterScale
    a.yaw=PI
    g.world.draw_world(0.,false)
    a.yaw=PI
    var pose={"ThighL":Vector3(-.4,0,0),"ShinL":Vector3.ZERO}
    a.ankles(pose,user)
    assert(pose.ShinL.x>.35)
    print("READY atelier, 49 faces, try-on, cancel, save, every slot, wheel, pair, props and step")
    g.queue_free()
    await process_frame
    quit()
