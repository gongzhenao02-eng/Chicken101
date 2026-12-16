extends RefCounted
# Mirror orbit.ts. The network and collision code receive world-space axes.
const PRESETS=[.532,1.53,.79,.307,.255]
const MOUSE=-1
const FREE=-2
var yaw:=0.0
var goal:=0.0
var tilt:=0.0
var pitch:=0.0
var pointers:={}
var owner:=FREE
var axis:=Vector2.ZERO
var running:=false
var pad:Control
var compass:Button
var knob:=Vector2.ZERO

func drag(delta:Vector2,size:Vector2,view:int):
    goal=wrapf(goal-PI*delta.x/maxf(1.,minf(size.x,size.y*1.65)),-PI,PI)
    var base:float=PRESETS[view]
    pitch=clampf(pitch-delta.y*1.25/maxf(1.,size.y),(.075 if view==4 else .24)-base,(1.26 if view==4 else 1.53)-base)

func advance(dt:float,quiet:bool):
    var weight:=1. if quiet else 1.-exp(-32.*dt)
    var delta:=wrapf(goal-yaw,-PI,PI)
    yaw=goal if quiet or absf(delta)<.0002 else wrapf(yaw+delta*weight,-PI,PI)
    tilt=pitch if quiet or absf(pitch-tilt)<.0002 else lerpf(tilt,pitch,weight)

func elevation(view:int):
    return clampf(PRESETS[view]+tilt,.075 if view==4 else .24,1.26 if view==4 else 1.53)

func boom(s,wanted,angle):
    var step=s.data.meterScale*cos(angle)
    var dx=step*sin(yaw)
    var dy=step*cos(yaw)
    var d=.35
    while d<wanted:
        if not s.clear(s.x+dx*d,s.y+dy*d):return maxf(3.48,d-.25)
        d+=.2
    return wanted

func intent(input:Vector2)->Vector2:
    return input.limit_length().rotated(-yaw).clamp(Vector2(-1,-1),Vector2.ONE)

func stick(v:Vector2):
    var r:=v.length()
    axis=v.normalized()*clampf((r-.14)/.53,0.,1.)
    running=r>=(.90 if running else 1.05)
    knob=v.limit_length()*48.
    if pad:pad.queue_redraw()

func clear():
    pointers.clear()
    owner=FREE
    stick(Vector2.ZERO)

func reset():
    clear()
    goal=0.
    pitch=0.

func begin(id:int,pos:Vector2):
    if owner==id or pointers.has(id):return
    if pad and pad.is_visible_in_tree() and pos.distance_to(pad.get_global_rect().get_center())<=72.:
        if owner==FREE:
            owner=id
            stick((pos-pad.get_global_rect().get_center())/63.)
    elif pointers.size()<2:
        pointers[id]={"pos":pos,"started":false}

func release(id:int):
    if id==owner:
        owner=FREE
        stick(Vector2.ZERO)
    if pointers.erase(id):
        for p in pointers.values():p.started=false

func zoom(factor,world,j):
    if world.closeup:world.portrait_zoom=clampf(world.portrait_zoom*factor,1.,3.2)
    else:j.zoom=clampf(j.zoom*factor,.5,4.)

func move(id:int,pos:Vector2,size:Vector2,world,j):
    if id==owner:
        stick((pos-pad.get_global_rect().get_center())/63.)
        return
    if not pointers.has(id):return
    var p=pointers[id]
    var delta:Vector2=pos-p.pos
    if pointers.size()==2:
        for key in pointers:
            if key==id:continue
            var other:Vector2=pointers[key].pos
            var old:=other.distance_to(p.pos)
            var now:=other.distance_to(pos)
            if old>4. and now>4.:zoom(now/old,world,j)
    else:
        if not p.started and delta.length_squared()<(9. if id==MOUSE else 25.):return
        p.started=true
        if world.closeup:world.actor.portrait_yaw+=delta.x*.012
        else:drag(delta,size,int(j.view))
    p.pos=pos

# Begin only after GUI dispatch. Track captured drags/releases even over HUD buttons.
func capture(e,size,world,j):
    if e is InputEventMouse and e.device==InputEvent.DEVICE_ID_EMULATION:return
    if e is InputEventMouseButton and e.button_index==MOUSE_BUTTON_LEFT and not e.pressed:
        release(MOUSE)
    elif e is InputEventScreenTouch and (not e.pressed or e.canceled):
        release(e.index)
    elif e is InputEventScreenDrag:
        move(e.index,e.position,size,world,j)
    elif e is InputEventMouseMotion:
        if e.button_mask & MOUSE_BUTTON_MASK_LEFT:move(MOUSE,e.position,size,world,j)
        else:release(MOUSE)

func press(e,world,j):
    if e is InputEventScreenTouch and e.pressed and not e.canceled:
        begin(e.index,e.position)
    elif e is InputEventMouseButton and e.pressed and e.device!=InputEvent.DEVICE_ID_EMULATION:
        if e.button_index==MOUSE_BUTTON_LEFT:begin(MOUSE,e.position)
        elif e.button_index in [MOUSE_BUTTON_WHEEL_UP,MOUSE_BUTTON_WHEEL_DOWN]:
            zoom(1.12 if e.button_index==MOUSE_BUTTON_WHEEL_UP else 1./1.12,world,j)
    elif e is InputEventMagnifyGesture and pointers.size()<2:
        zoom(e.factor,world,j)

func install(hud,center:Callable):
    compass=Button.new()
    compass.name="North"
    compass.size=Vector2(54,54)
    compass.position=Vector2(1122,92)
    compass.mouse_default_cursor_shape=Control.CURSOR_POINTING_HAND
    for state in ["normal","pressed","hover"]:
        compass.add_theme_stylebox_override(state,hud.surface(Color("104953ed" if state=="normal" else "24746d"),27,Color("ffe4a9")))
    hud.add_child(compass)
    compass.pressed.connect(center)
    compass.draw.connect(draw_compass)
    pad=Control.new()
    pad.name="TravelStick"
    pad.size=Vector2(144,144)
    pad.mouse_filter=Control.MOUSE_FILTER_IGNORE
    hud.add_child(pad)
    pad.draw.connect(draw_pad)
    pad.visible=DisplayServer.is_touchscreen_available()

func sync(world,j,left):
    compass.visible=not world.closeup
    compass.tooltip_text="拖动画面转向 · 点此朝北复位 (Home)" if j.lang=="zh" else "Drag to look around · Reset north (Home)"
    compass.accessibility_name=compass.tooltip_text
    if compass.get_meta("heading",INF)!=yaw:
        compass.set_meta("heading",yaw)
        compass.queue_redraw()
    var size=pad.get_viewport_rect().size
    pad.position=Vector2(size.x-170 if left else 26,size.y-246)

func draw_compass():
    compass.draw_set_transform(Vector2(27,27),yaw)
    compass.draw_string(ThemeDB.fallback_font,Vector2(-5,-9),"N",HORIZONTAL_ALIGNMENT_LEFT,-1,13,Color("ffe9b8"))
    compass.draw_colored_polygon(PackedVector2Array([Vector2(0,-7),Vector2(7,5),Vector2(0,2),Vector2(-7,5)]),Color("ffbf68"))
    compass.draw_colored_polygon(PackedVector2Array([Vector2(0,17),Vector2(7,5),Vector2(0,8),Vector2(-7,5)]),Color("94e7d2"))
    compass.draw_set_transform(Vector2.ZERO)

func draw_pad():
    var center:=Vector2(72,72)
    pad.draw_circle(center,71,Color("1449529a"),true,-1,true)
    pad.draw_circle(center,70,Color("ffe5adcf"),false,2,true)
    pad.draw_circle(center,43,Color("ffe5ad66"),false,2,true)
    pad.draw_circle(center+knob,26,Color("ffc363" if running else "f6e7c2"),true,-1,true)
    pad.draw_circle(center+knob,26,Color("fff7db"),false,2,true)
