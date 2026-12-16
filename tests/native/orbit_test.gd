extends SceneTree
var game
var failed:=false
func _initialize():run.call_deferred()

func check(ok,label):
    if not ok:
        failed=true
        push_error(label)

func touch(id,pos,down):
    var e=InputEventScreenTouch.new()
    e.index=id
    e.position=pos
    e.pressed=down
    root.push_input(e,true)

func drag(id,pos):
    var e=InputEventScreenDrag.new()
    e.index=id
    e.position=pos
    root.push_input(e,true)

func run():
    game=load("res://campus.tscn").instantiate()
    root.add_child(game)
    await process_frame
    if game.chooser:game.select_language("zh",false)
    game.resume()
    var font=game.deck.controls[0].get_theme_font("font")
    for glyph in "简体中文我的校园跳跃冲刺俯视跟随":check(font.has_char(glyph.unicode_at(0)),"CJK face "+glyph)
    await process_frame
    game.set_physics_process(false)
    game.set_process(false)
    game.j.quiet=true
    var orbit=game.world.orbit
    var size=root.get_visible_rect().size
    var mid=size*.5
    var half=Vector2(minf(size.x,size.y*1.65)*.5,0)
    var start=Vector2(game.s.x,game.s.y)
    var a=mid-half*.5
    var b=mid+half*.5
    var down=InputEventMouseButton.new()
    down.button_index=MOUSE_BUTTON_LEFT
    down.position=a
    down.pressed=true
    root.push_input(down,true)
    var motion=InputEventMouseMotion.new()
    motion.position=b
    motion.button_mask=MOUSE_BUTTON_MASK_LEFT
    root.push_input(motion,true)
    down.pressed=false
    down.position=b
    root.push_input(down,true)
    game._physics_process(1./60.)
    game.world.draw_world(.016,false)
    check(orbit.pointers.is_empty() and absf(orbit.yaw+PI/2)<.001,"mouse yaw")
    check(Vector2(game.s.x,game.s.y)==start,"looking moved the player")
    check(game.world.camera.basis.x.is_equal_approx(Vector3.BACK),"east camera basis")
    game.keys[KEY_W]=true
    game._physics_process(1./60.)
    check(game.s.x>start.x and absf(game.s.y-start.y)<.001,"forward follows camera")
    game.keys.clear()
    game.reset_camera()
    game._physics_process(1./60.)
    orbit.pad.show()
    var center=orbit.pad.get_global_rect().get_center()
    touch(0,center,true)
    drag(0,center+Vector2(0,-71))
    touch(1,a,true)
    drag(1,b)
    game._physics_process(1./60.)
    check(orbit.running and game.s.running and game.s.facing.distance_to(Vector2.RIGHT)<.001,"two-thumb sprint + steer")
    touch(1,b,false)
    check(orbit.running,"lifting camera cancels movement")
    drag(0,center+Vector2(0,-60))
    check(orbit.running,"sprint hysteresis")
    drag(0,center+Vector2(0,-48))
    check(not orbit.running and orbit.axis!=Vector2.ZERO,"return to walk")
    touch(0,center,false)
    check(orbit.axis==Vector2.ZERO and not orbit.running,"stick release")
    var yaw=orbit.goal
    touch(2,mid,true)
    touch(3,mid+Vector2(50,0),true)
    drag(3,mid+Vector2(100,0))
    touch(3,mid,false)
    touch(2,mid,false)
    check(orbit.goal==yaw and is_equal_approx(game.j.zoom,2.),"pinch alters yaw")
    game.preview_motion("idle")
    touch(4,a,true)
    drag(4,b)
    touch(4,b,false)
    check(orbit.goal==yaw and game.world.actor.portrait_yaw!=0,"portrait isolation")
    game.toggle_close()
    touch(5,mid,true)
    game.show_page("map")
    drag(5,b)
    check(orbit.pointers.is_empty() and orbit.goal==yaw,"menu keeps stale input")
    game.resume()
    game.reset_camera()
    orbit.advance(.016,true)
    check(orbit.yaw==0 and game.j.zoom==1.,"north")
    game._process(.016)
    check(game.world.camera.projection==Camera3D.PROJECTION_PERSPECTIVE,"default chase lens")
    var jump=game.deck.controls[0].get_global_rect().get_center()
    var dash=game.deck.controls[1].get_global_rect().get_center()
    touch(6,center,true)
    drag(6,center+Vector2(0,-64))
    touch(7,jump,true)
    touch(7,jump,false)
    touch(8,dash,true)
    touch(8,dash,false)
    game._physics_process(1./60.)
    check(orbit.owner==6 and orbit.pointers.is_empty() and game.s.travel.height>0 and game.s.travel.dash>0,"independent action fingers")
    touch(6,center,false)
    for n in 40:
        game._physics_process(1./60.)
        game.world.draw_world(1./60.,game.moving)
    check(game.s.travel.vertical==0 and game.s.travel.land>0,"grounded")
    game.toggle_lens()
    game.world.draw_world(.016,false)
    check(game.world.camera.projection==Camera3D.PROJECTION_ORTHOGONAL,"orthographic switch")
    game.toggle_lens()
    game.world.draw_world(.016,false)
    check(game.world.camera.projection==Camera3D.PROJECTION_PERSPECTIVE,"resume follow lens")
    for i in 32:
        orbit.yaw=i*TAU/32
        var v=orbit.intent(Vector2.ONE)
        check(absf(v.length()-1)<.00001 and v.abs().x<=1 and v.abs().y<=1,"axis range")
    game.audio.stream=null
    await create_timer(.12).timeout
    game.queue_free()
    await create_timer(.36).timeout
    await process_frame
    if not failed:print("PASS orbit mouse, thumbstick, camera basis, pinch, modal, portrait, 32 directions")
    quit(1 if failed else 0)
