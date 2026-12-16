extends CanvasLayer
# Camera-only visits to the existing campus. Navigation still goes through Campus.mark.
const LIGHTS=["","neutral","gold","night"]
const GOLD="ffe4a6"
var g
var pane=Control.new()
var showing=false
var clean=false
var sheet=false
var playing=false
var air=false
var index=0
var light=0
var pan=0.
var pitch=0.
var zoom=1.
var clock=0.
var drag=null
var atlas_image
var timer_bar
var capturing=false
var views
var itineraries={}

func setup(game):
    g=game
    views=g.data.lookouts
    layer=10
    add_child(pane)
    pane.theme=preload("res://journal.tres")
    pane.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
    pane.hide()
    pane.gui_input.connect(gesture)
    pane.resized.connect(layout)

func tr2(zh,en):
    return zh if g.j.lang=="zh" else en

func local(pair):
    return tr2(pair[0],pair[1])

func open(i=0):
    if showing:return
    if g.s.scene!="campus" or g.lap.active or g.pond.room!="" or g.world.closeup or g.atelier.showing:
        g.notice=g.text("shoreBusy")
        if g.panel.visible:g.line(g.notice)
        return
    g.resume()
    g.s.travel.stop()
    itineraries.clear()
    g.moving=false
    g.ui.hide()
    g.hud.hide()
    showing=true
    light=0
    air=false
    clean=false
    playing=false
    pane.show()
    go(i)

func leave(walk=false):
    if not showing:return
    showing=false
    playing=false
    sheet=false
    drag=null
    pane.hide()
    g.world.sight=null
    g.hud.previous=-1
    g.ui.show()
    if walk:g.mark(views[index].to)
    else:g.resume()
    g.world.draw_world(0.,false)

func go(i):
    index=posmod(i,views.size())
    sheet=false
    clock=0.
    pan=0.
    pitch=0.
    zoom=1.
    drag=null
    layout()
    update_view(0.)

func jump(i):
    playing=false
    clean=false
    go(i)

func atlas():
    sheet=not sheet
    playing=false
    clean=false
    drag=null
    layout()
    update_view(0.)

func aerial():
    air=not air
    go(index)

func next_light():
    light=(light+1)%LIGHTS.size()
    layout()
    update_view(0.)

func play():
    playing=not playing
    clock=0.
    if playing and index==views.size()-1:go(0)
    else:layout()

func toggle_clean():
    clean=not clean
    layout()

func key(k):
    match k:
        KEY_ESCAPE,KEY_O:
            if sheet:atlas()
            elif clean:toggle_clean()
            else:leave()
        KEY_M:atlas()
        _:
            if sheet:return
            match k:
                KEY_RIGHT:jump(index+1)
                KEY_LEFT:jump(index-1)
                KEY_SPACE:play()
                KEY_T:aerial()
                KEY_H:toggle_clean()
                KEY_HOME:go(index)
                KEY_P,KEY_F2:photo()

func photo():
    if capturing:return
    capturing=true
    pane.hide()
    await RenderingServer.frame_post_draw
    var file="user://DKU-Water-Court-"+str(Time.get_unix_time_from_system())+".png"
    var ok=get_viewport().get_texture().get_image().save_png(file)==OK
    capturing=false
    if not showing:return
    pane.show()
    if clean and ok:return
    var tip=label(tr2("照片已保存","Saved")+"   "+file if ok else g.text("error"),Vector2(48,102),16,GOLD)
    await get_tree().create_timer(3.).timeout
    if is_instance_valid(tip):tip.queue_free()

func gesture(e):
    if sheet:return
    if e is InputEventMouseButton:
        if e.pressed and clean:
            toggle_clean()
            return
        if e.button_index in [MOUSE_BUTTON_WHEEL_UP,MOUSE_BUTTON_WHEEL_DOWN] and e.pressed:
            zoom=clampf(zoom*(1.11 if e.button_index==MOUSE_BUTTON_WHEEL_UP else 1./1.11),.78,1.6)
        if e.button_index==MOUSE_BUTTON_LEFT:
            if e.pressed and playing:play()
            drag=[e.position,pan,pitch] if e.pressed else null
    if e is InputEventMouseMotion and drag:
        var delta=(e.position-drag[0])/pane.size
        var limit=PI if air else .29
        pan=clampf(drag[1]-delta.x*(5.2 if air else .65),-limit,limit)
        pitch=drag[2]+delta.y*(1. if air else .52)

func vec(a):
    return Vector3(a[0],a[1],a[2])

func update_view(dt):
    if not showing:return
    if playing and not sheet:
        clock+=dt
        if clock>=10.:
            if index==views.size()-1:play()
            else:go(index+1)
        if timer_bar:timer_bar.size.x=pane.size.x*clock*.1
    var drift=sin(clock*TAU/10.)*(.19 if air else .048) if playing and not g.j.quiet else 0.
    var shot=views[index]
    var aim=vec(shot.at)
    var d=vec(shot.eye)-aim
    var reach=d.length()
    var angle=asin(d.y/reach)
    var yaw=atan2(d.x,d.z)+pan+drift
    if air:
        angle=clampf(.83+pitch,.61,1.27)
        reach=clampf(reach*1.48,79.,147.)
        aim.y=3.
    else:
        angle=clampf(angle+pitch,minf(angle,asin((1.08-aim.y)/reach)),.98)
    var aspect=pane.size.aspect()
    var fov=clampf((48. if air else shot.fov)*clampf(1.37/aspect,1.,1.54)/zoom,24.,78.)
    g.world.sight={"aim":aim,"angle":angle,"yaw":yaw,"reach":reach,"fov":fov,"light":LIGHTS[light],"bed":shot.bed}

func label(value,at,sz,ink="fffaf0"):
    var l=Label.new()
    l.text=value
    l.position=at
    l.add_theme_font_size_override("font_size",sz)
    l.add_theme_color_override("font_color",Color(ink))
    l.add_theme_color_override("font_shadow_color",Color("082c3e9a"))
    l.add_theme_constant_override("shadow_offset_y",2)
    l.add_theme_constant_override("shadow_outline_size",2)
    l.mouse_filter=Control.MOUSE_FILTER_IGNORE
    pane.add_child(l)
    return l

func control(parent,value,at,width,callback,lit=false,height=46):
    var b=Button.new()
    b.text=value
    b.add_theme_font_size_override("font_size",14 if height<40 else 16)
    for state in ["normal","pressed","hover","focus"]:
        var bg="ffe4a6" if lit else ("24685b" if state=="hover" else "092f41e0")
        var box=g.hud.surface(Color(bg),ceil(height*.5),Color("ffefc693"))
        box.set_content_margin_all(0)
        if state=="focus":
            box.draw_center=false
            box.set_border_width_all(2)
            box.border_color=Color(GOLD)
        b.add_theme_stylebox_override(state,box)
        b.add_theme_color_override("font_color" if state=="normal" else "font_"+state+"_color",Color("103c41" if lit else "fff9e8"))
    parent.add_child(b)
    b.position=at
    b.custom_minimum_size=Vector2(width,height)
    b.size=b.custom_minimum_size
    b.pressed.connect(callback)
    return b

func layout():
    if not showing:return
    for n in pane.get_children():
        pane.remove_child(n)
        n.queue_free()
    timer_bar=null
    if clean:return
    var w=pane.size.x
    var h=pane.size.y
    var mx=round(w*.042)
    var my=round(minf(h*.05,54.))
    var backdrop=TextureRect.new()
    var texture=GradientTexture2D.new()
    var grad=Gradient.new()
    grad.offsets=PackedFloat32Array([0.,.2,.51,.88,1.])
    grad.colors=PackedColorArray([Color("052a3d9f"),Color("04233300"),Color("04233300"),Color("031e2dd0"),Color("052436eb")])
    if sheet:grad.colors=PackedColorArray([Color("062e3dea"),Color("052436f9")])
    texture.gradient=grad
    texture.fill_to=Vector2(0,1)
    texture.width=8
    texture.height=512
    backdrop.texture=texture
    backdrop.size=pane.size
    backdrop.mouse_filter=Control.MOUSE_FILTER_IGNORE
    pane.add_child(backdrop)
    label(tr2("水 庭 手 记","DKU ONLINE"),Vector2(mx,my-6),24)
    label("W A T E R   C O U R T     /     16",Vector2(mx,my+29),11,GOLD)
    control(pane,tr2("回到镜头","Close atlas") if sheet else tr2("十六景图","Atlas"),Vector2(w-mx-250,my),120,atlas)
    control(pane,tr2("返回校园","Return"),Vector2(w-mx-120,my),120,leave)
    if not itineraries.has(index):
        if not g.graph:g.graph=preload("res://route.gd").new(g.data)
        itineraries[index]=g.graph.plan(g.s,views[index].to)
    var trip=itineraries[index]
    var meters=str(ceili(trip.cost/g.data.meterScale))+" m" if trip else ""
    if sheet:
        chart(mx,my+78.,w-2.*mx,h-2.*my-78.,trip,meters)
        return
    var y=h-my-46.
    var shot=views[index]
    label("%02d  /  16      ───      "%(index+1)+tr2(shot.title[1].to_upper(),shot.title[0])+("    ·    "+meters if trip else ""),Vector2(mx,y-166),15,GOLD)
    label(local(shot.title),Vector2(mx-2,y-142),48)
    label(local(shot.note),Vector2(mx,y-57),19)
    control(pane,"‹",Vector2(mx,y),46,jump.bind(index-1))
    control(pane,"›",Vector2(mx+55,y),46,jump.bind(index+1))
    control(pane,tr2("暂停","Pause") if playing else tr2("自动导览","Auto tour"),Vector2(mx+110,y),118,play,playing)
    control(pane,tr2("步行去这里","Walk here"),Vector2(mx+238,y),140,leave.bind(true),true)
    control(pane,tr2("原景","Original") if air else tr2("鸟瞰","Aerial"),Vector2(w-mx-448,y),100,aerial)
    control(pane,tr2(["随校园","日光","夕照","月夜"],["Campus light","Day","Dusk","Night"])[light],Vector2(w-mx-338,y),138,next_light)
    control(pane,tr2("留影","Save PNG"),Vector2(w-mx-190,y),100,photo)
    control(pane,tr2("净屏","Hide UI"),Vector2(w-mx-80,y),80,toggle_clean)
    if playing:
        timer_bar=ColorRect.new()
        timer_bar.color=Color(GOLD)
        timer_bar.position.y=h-3
        timer_bar.size.y=3
        pane.add_child(timer_bar)

func plot(board,trip,meters):
    var points=PackedVector2Array()
    for node in trip.points:
        var at=g.s.world(node.x,node.y)
        points.append(board.size*Vector2(.5+at.x/850.,.5+at.z/560.))
    if points.is_empty():return
    for edge in [true,false]:
        var path=Line2D.new()
        path.points=points
        path.default_color=Color("fffaf0" if edge else "c54e32")
        path.width=7 if edge else 4
        path.joint_mode=Line2D.LINE_JOINT_ROUND
        path.antialiased=true
        board.add_child(path)
    var dot=Panel.new()
    dot.mouse_filter=Control.MOUSE_FILTER_IGNORE
    dot.position=points[0]-Vector2.ONE*7
    dot.size=Vector2(14,14)
    dot.z_index=2
    var skin=g.hud.surface(Color("f36a43"),7,Color.WHITE)
    skin.set_border_width_all(2)
    dot.add_theme_stylebox_override("panel",skin)
    board.add_child(dot)
    var legend=label("   ●   "+tr2("你在这里  ·  预计步行 ","You are here  ·  Walk ")+meters+"   ",board.position+Vector2(12,board.size.y-37),14,"fff1cd")
    legend.add_theme_stylebox_override("normal",g.hud.surface(Color("0a3643ea"),12,Color("0a3643ea")))

func chart(x,y,w,h,trip,meters):
    if not atlas_image:
        var image=Image.new()
        if image.load_png_from_buffer(g.world.asset("atlas.png"))==OK:
            atlas_image=ImageTexture.create_from_image(image)
    var board=TextureRect.new()
    board.texture=atlas_image
    board.expand_mode=TextureRect.EXPAND_IGNORE_SIZE
    var width=minf(w-332.,h*1700./1120.)
    board.size=Vector2(width,width*1120./1700.)
    board.position=Vector2(x+(w-332.-width)*.5,y+(h-board.size.y)*.5)
    pane.add_child(board)
    if trip:plot(board,trip,meters)
    var scroller=ScrollContainer.new()
    scroller.position=Vector2(x+w-300,y)
    scroller.size=Vector2(300,h)
    scroller.horizontal_scroll_mode=ScrollContainer.SCROLL_MODE_DISABLED
    scroller.follow_focus=true
    pane.add_child(scroller)
    var items=VBoxContainer.new()
    items.add_theme_constant_override("separation",7)
    scroller.add_child(items)
    var size=clampf(width*.036,26.,38.)
    for i in views.size():
        var shot=views[i]
        var point=Vector2(shot.pin[0],shot.pin[1])*board.size
        var num="%02d"%(i+1)
        var title=local(shot.title)
        var pin=control(board,num,point-Vector2.ONE*size*.5,size,jump.bind(i),i==index,size)
        pin.tooltip_text=title
        var seen="    ✓" if "moment/"+shot.to in g.j.progress else ""
        var entry=control(items,"     "+num+"      "+title+seen,Vector2.ZERO,279,jump.bind(i),i==index,47)
        entry.alignment=HORIZONTAL_ALIGNMENT_LEFT
        if i==index:scroller.call_deferred("ensure_control_visible",entry)
