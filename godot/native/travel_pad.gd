extends RefCounted
# Keep the thumb on the travel stick when another finger taps an action.
var controls: Array[Button]=[]
var last_state=""
var remaining=-1
var ready_fraction:=1.
var airborne:=false

func install(hud,action):
    for i in 3:
        var b=Button.new()
        b.name=["Jump","Dash","Lens"][i]
        b.auto_translate_mode=Node.AUTO_TRANSLATE_MODE_DISABLED
        b.theme=preload("res://journal.tres")
        b.focus_mode=Control.FOCUS_NONE
        b.mouse_default_cursor_shape=Control.CURSOR_POINTING_HAND
        b.size=Vector2.ONE*[78,68,54][i]
        for state in ["normal","hover","pressed"]:
            var base=Color("ffcd7e") if i==0 else Color("134853ed")
            var box=hud.surface(base if state=="normal" else base.lightened(.18),int(b.size.x/2),Color("ffebb6"))
            box.content_margin_top=22 if i!=2 else 0
            box.shadow_size=5
            box.shadow_offset=Vector2(0,3)
            box.shadow_color=Color("082d4260")
            b.add_theme_stylebox_override(state,box)
        for state in ["font_color","font_hover_color","font_pressed_color"]:
            b.add_theme_color_override(state,Color("533b21" if i==0 else "ffeec4"))
        b.add_theme_font_size_override("font_size",13 if i!=2 else 12)
        hud.add_child(b)
        controls.append(b)
        b.draw.connect(draw.bind(i))
        # Actual touches use hit() before GUI dispatch, so synthesized mouse
        # presses must not fire a second action.
        b.gui_input.connect(mouse.bind(i,action))

func mouse(e,i,action):
    if e is InputEventMouseButton and e.device!=InputEvent.DEVICE_ID_EMULATION and e.pressed and e.button_index==MOUSE_BUTTON_LEFT:
        action.call(i)

func hit(e):
    if e is InputEventScreenTouch and e.pressed and not e.canceled:
        for i in controls.size():
            var b=controls[i]
            if b.is_visible_in_tree() and b.get_global_rect().has_point(e.position):return i
    return -1

func sync(world,j,t,left):
    var key=j.lang+str(j.view)
    var size=controls[0].get_viewport_rect().size
    var labels=["跳跃","冲刺","俯视" if j.view==4 else "跟随"] if j.lang=="zh" else ["Jump","Dash","Above" if j.view==4 else "Follow"]
    for i in controls.size():
        var b=controls[i]
        b.visible=not world.closeup
        if last_state!=key:
            b.text=labels[i]
            b.tooltip_text=b.text+" · "+["Space","C","T"][i]
            b.accessibility_name=b.tooltip_text
    last_state=key
    controls[0].position=Vector2(26 if left else size.x-104,size.y-203)
    controls[1].position=Vector2(119 if left else size.x-187,size.y-180)
    controls[2].position=world.orbit.compass.position+Vector2(0,65)
    if remaining!=t.cooldown:
        remaining=t.cooldown
        ready_fraction=1.-float(remaining)/t.config.cooldown
        controls[1].queue_redraw()
    if airborne!=(t.vertical!=0):
        airborne=t.vertical!=0
        controls[0].queue_redraw()

func draw(i):
    if i==2:return
    var b=controls[i]
    var center=b.size*.5
    if i==1:
        b.draw_arc(center,36.,-PI*.5,-PI*.5+TAU*ready_fraction,64,Color("92f5d9"),3.,true)
    elif airborne:b.draw_circle(center,40.,Color("ffdf9c"),false,3.,true)
    b.draw_set_transform(center+Vector2(0,-9))
    if i==0:
        for y in [-7,1]:
            b.draw_polyline(PackedVector2Array([Vector2(-9,y+8),Vector2(0,y),Vector2(9,y+8)]),Color("533b21"),2.6,true)
    else:
        for y in [-5,0,5]:
            b.draw_line(Vector2(-14,y),Vector2(-5,y),Color("ffeec4"),2.,true)
        b.draw_polyline(PackedVector2Array([Vector2(0,-9),Vector2(11,0),Vector2(0,9),Vector2(4,0),Vector2(0,-9)]),Color("ffeec4"),2.,true)
    b.draw_set_transform(Vector2.ZERO)
