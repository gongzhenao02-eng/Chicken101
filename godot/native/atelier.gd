extends CanvasLayer
# A modal try-on session. Keep preview state out of the travel save and network account.
var g
var a
var data
var showing=false
var wheel=false
var page=0
var selected=-1
var draft=[]
var previous=[]
var saved_owner=""
var snapshot={}
var pane=Control.new()
var bubble=Label.new()
var remaining=0.
var dragging=false
var scope=""
var paper="fffbee"
var deep="133d43"
var jade="176658"
var accent="f7cb80"

func setup(game):
    g=game
    a=g.world.actor
    data=a.spec.atelier
    layer=9
    add_child(pane)
    pane.theme=preload("res://journal.tres")
    pane.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
    pane.hide()
    add_child(bubble)
    bubble.theme=pane.theme
    bubble.add_theme_stylebox_override("normal",box(paper,19,"dfbe81",11))
    bubble.add_theme_font_size_override("font_size",19)
    bubble.add_theme_color_override("font_color",Color(deep))
    bubble.add_theme_color_override("font_shadow_color",Color.TRANSPARENT)
    bubble.mouse_filter=Control.MOUSE_FILTER_IGNORE
    bubble.hide()
    get_viewport().size_changed.connect(reflow)
    sync_owner()

func sync_owner():
    if saved_owner==g.store.owner:return
    if showing:finish(false)
    saved_owner=g.store.owner
    scope="user://atelier29-"+saved_owner.sha256_text()+".json"
    var obj=g.store.read(scope)
    a.looks={}
    if obj is Dictionary:
        for id in data.defaults:
            if a.valid_look(obj.get(id)):a.looks[id]=obj[id].map(func(x):return int(x))
    a.mood=0
    a.paired=false
    remaining=0.
    bubble.hide()

func msg(k):
    return g.language.message("atelier."+k)
func lang():
    return 1 if g.j.lang=="en" else 0
func box(fill,r,edge,pad=0):
    var style=StyleBoxFlat.new()
    style.bg_color=Color(fill)
    style.border_color=Color(edge)
    style.set_border_width_all(1)
    style.set_corner_radius_all(r)
    style.corner_detail=32 if r>80 else 10
    style.set_content_margin_all(pad)
    return style

func place(parent,node,x,y,w,h):
    parent.add_child(node)
    node.position=Vector2(x,y)
    node.size=Vector2(w,h)
    return node

func tile(parent,x,y,w,h,fill,r,edge):
    var panel=Panel.new()
    panel.add_theme_stylebox_override("panel",box(fill,r,edge))
    return place(parent,panel,x,y,w,h)

func label(parent,title,x,y,w,h,col,px,center=false):
    var l=Label.new()
    l.text=title
    l.add_theme_font_size_override("font_size",px)
    l.add_theme_color_override("font_color",Color(col))
    l.add_theme_color_override("font_shadow_color",Color.TRANSPARENT)
    l.vertical_alignment=VERTICAL_ALIGNMENT_CENTER
    if center:l.horizontal_alignment=HORIZONTAL_ALIGNMENT_CENTER
    l.mouse_filter=Control.MOUSE_FILTER_IGNORE
    return place(parent,l,x,y,w,h)

func button(parent,title,x,y,w,h,cb,tone=0,px=17):
    var b=Button.new()
    b.text=title
    b.accessibility_name=title
    b.mouse_default_cursor_shape=Control.CURSOR_POINTING_HAND
    b.add_theme_font_size_override("font_size",px)
    for state in ["normal","pressed","hover","focus"]:
        var c=[paper,jade,accent,"ebf1e8",deep][tone]
        var ink="ffffff" if tone==1 or tone==4 else deep
        if state=="hover" or state=="pressed":
            c="277d6c" if ink=="ffffff" else "ffe2a8"
        if state=="focus":c="ffffff00"
        var style=box(c,mini(23,int(h/2.)),"c6d8ca" if tone==0 else (c if state!="focus" else "d39645"))
        if state=="focus":style.set_border_width_all(2)
        b.add_theme_stylebox_override(state,style)
        b.add_theme_color_override("font_color" if state=="normal" else "font_"+state+"_color",Color(ink))
    b.pressed.connect(cb)
    return place(parent,b,x,y,w,h)

func open(is_wheel=false):
    if showing:return
    sync_owner()
    g.resume()
    snapshot={"zoom":g.world.portrait_zoom,"bg":g.world.portrait_backdrop,"close":g.world.closeup,
        "demo":a.demo,"yaw":a.yaw,"turn":a.portrait_yaw,"paired":a.paired}
    selected=-1
    page=0
    showing=true
    wheel=is_wheel
    g.keys.clear()
    a.dressing=not wheel
    a.mood=0
    remaining=0.
    bubble.hide()
    if not wheel:
        previous=a.looks.get(g.j.avatar,data.defaults[g.j.avatar]).duplicate()
        draft=previous.duplicate()
        a.looks[g.j.avatar]=draft
        g.world.portrait_backdrop=true
        g.preview_motion("listen")
        g.world.portrait_zoom=2.38
        a.portrait_yaw=.11
    pane.show()
    reflow()

func finish(apply=false):
    if not showing:return
    if not wheel:
        if apply:
            var tmp=FileAccess.open(scope+".tmp",FileAccess.WRITE)
            if not tmp:
                g.error="error"
            else:
                tmp.store_string(JSON.stringify(a.looks))
                tmp.close()
                if DirAccess.rename_absolute(scope+".tmp",scope)!=OK:g.error="error"
        else:a.looks[g.j.avatar]=previous
        g.world.closeup=snapshot.close
        g.world.portrait_backdrop=snapshot.bg
        g.world.portrait_zoom=snapshot.zoom
        a.demo=snapshot.demo
        a.yaw=snapshot.yaw
        a.portrait_yaw=snapshot.turn
        a.paired=snapshot.paired
        a.mood=0
    a.dressing=false
    dragging=false
    showing=false
    pane.hide()
    g.keys.clear()
    g.world.orbit.clear()

func tab(n):
    page=n
    if not wheel:
        a.portrait_yaw=.11
        g.world.portrait_zoom=2.38 if n==0 else (1.94 if n==2 else 1.06)
    reflow()

func spin(d):
    a.portrait_yaw+=d
func zoom():
    g.world.portrait_zoom=1.06 if g.world.portrait_zoom>1.35 else 2.65
    reflow()

func cycle(i,d):
    draft[i]=posmod(int(draft[i])+d,data.fields[i].names.size())
    selected=-1
    reflow()
func choose(n):
    selected=n
    if n==-1:draft=data.defaults[g.j.avatar].duplicate()
    elif n==-2:
        for i in draft.size():draft[i]=randi_range(0,data.fields[i].names.size()-1)
    else:draft=data.sets[n].look.duplicate()
    a.looks[g.j.avatar]=draft
    reflow()

func reflow():
    if not showing:return
    for c in pane.get_children():
        pane.remove_child(c)
        c.queue_free()
    var sz=get_viewport().get_visible_rect().size
    if wheel:
        draw_wheel(sz)
        return
    var W=424
    var ox=sz.x-W-38
    a.panel_shift=(W+54.)*.5
    var p=tile(pane,ox,(sz.y-656)*.5,W,656,paper,36,"f3d2a0")
    var head=tile(p,12,12,400,105,deep,26,deep)
    label(head,"D K U     /     S T U D I O      0 2",22,13,292,24,accent,13)
    label(head,msg("title"),20,38,347,54,paper,26 if lang() else 32)
    button(head,"×",338,26,42,42,finish,2,25)
    for i in 4:button(p,msg(["base","wear","gear","sets"][i]),22+i*96,135,92,44,tab.bind(i),1 if i==page else 3,16)
    if page==3:
        for i in data.sets.size():
            var set_data=data.sets[i]
            var b=button(p,"0"+str(i+1)+"     "+set_data.name[lang()].strip_edges(),25,194+i*56,374,49,choose.bind(i),1 if i==selected else 0)
            b.add_theme_constant_override("outline_size",0)
            var c=tile(b,18,15,18,18,["234980","99304c","e97341","dbbd87","3a9083"][i],9,"e5d7a7")
            c.mouse_filter=Control.MOUSE_FILTER_IGNORE
        button(p,msg("shuffle"),25,481,374,47,choose.bind(-2),2)
    else:
        var indices=[[0,1,2],[3,4,5],[6,7,8,9]][page]
        for row in indices.size():
            var i=indices[row]
            var f=data.fields[i]
            var n=int(draft[i])
            var y=198+row*(85 if page==2 else 109)
            label(p,f.label[lang()],32,y,200,26,jade,16)
            label(p,"%02d  /  %02d"%[n+1,f.names.size()],318,y,70,26,"88713e",14,true)
            var h=48 if page==2 else 56
            tile(p,25,y+30,374,h,"edf2ea",18,"dae5d9")
            button(p,"‹",31,y+35,h-10,h-10,cycle.bind(i,-1),0,25)
            button(p,"›",393-h+10,y+35,h-10,h-10,cycle.bind(i,1),0,25)
            if f.has("colors"):
                tile(p,111,y+45,25,25,f.colors[n],14,paper)
            label(p,f.names[n][lang()],82,y+30,260,h,deep,20,true)
    label(p,msg("hint"),18,536,388,32,"537565",15,true)
    button(p,msg("reset"),25,580,94,53,choose.bind(-1))
    button(p,msg("cancel"),126,580,104,53,finish)
    button(p,msg("save"),237,580,162,53,finish.bind(true),1,19)
    var ctrl=tile(pane,39,sz.y-86,275,57,deep,29,"bcd8c5")
    button(ctrl,"‹",8,7,43,43,spin.bind(-.62),0,24)
    button(ctrl,msg("near" if g.world.portrait_zoom<1.35 else "far"),58,7,157,43,zoom,2,17)
    button(ctrl,"›",222,7,43,43,spin.bind(.62),0,24)

func draw_wheel(sz):
    var center=sz*.5
    tile(pane,0,0,sz.x,sz.y,"09263579",0,"09263500")
    var p=tile(pane,center.x-315,center.y-315,630,630,"103b3cdb",315,"d6be8b")
    tile(p,81,81,468,468,"215754bc",234,"85a993")
    tile(p,174,174,282,282,paper,141,accent)
    label(p,"D K U     /     0 2",195,208,240,30,"946628",15,true)
    label(p,msg(["mood","act","pair"][page]),194,237,242,55,deep,32,true)
    for i in 3:button(p,msg(["mood","act","pair"][i]),190+i*85,307,80,41,tab.bind(i),1 if i==page else 3,15)
    button(p,msg("close"),260,368,110,40,finish,2)
    var items=[data.moods.slice(1),data.actions,data.pairs][page]
    for i in items.size():
        var theta=TAU*i/items.size()-PI*.5
        var title=(data.faces[i+1]+"  "+items[i][lang()]) if page==0 else g.language.message("cast."+items[i])
        var pos=Vector2(315,315)+Vector2(cos(theta),sin(theta))*222.
        button(p,title,pos.x-67,pos.y-35,134,70,perform.bind(i),0 if i else 2,16 if lang() else 19)
    if page==2:label(p,msg("guest"),175,497,280,39,paper,17,true)

func perform(i):
    finish()
    a.mood=0
    remaining=0.
    bubble.hide()
    if page==2:
        g.preview_motion(data.pairs[i])
        a.paired=true
        a.mood=2 if i==2 else 0
        g.notice=msg("returnHint")
        return
    var pose=data.reactions[i+1] if page==0 else data.actions[i]
    if pose in data.props:
        g.preview_motion(pose)
        a.portrait_yaw=-.39 if pose=="rail" else .29
        return
    if g.world.closeup:
        var z=g.world.portrait_zoom
        var turn=a.portrait_yaw
        g.preview_motion(pose)
        g.world.portrait_zoom=z
        a.portrait_yaw=turn
    else:a.play(pose)
    if page==0:
        a.mood=i+1
        remaining=2.6
        bubble.text=data.faces[i+1]+"   "+data.moods[i+1][lang()]
        bubble.reset_size()

func tick(dt):
    sync_owner()
    if remaining<=0:return
    remaining-=dt
    if remaining<=0:
        a.mood=0
        bubble.hide()
        return
    if not a.people.has(g.j.avatar):return
    var actor=a.people[g.j.avatar].pivot
    var at=actor.position+Vector3.UP*(actor.scale.y*1.86)
    var pos=g.world.camera.unproject_position(at)
    var sz=get_viewport().get_visible_rect().size
    bubble.visible=not g.hide_hud and not showing and not g.panel.visible and not g.world.camera.is_position_behind(at)
    bubble.position=Vector2(clampf(pos.x-bubble.size.x*.5,8.,sz.x-bubble.size.x-8.),clampf(pos.y-bubble.size.y-6.,8.,sz.y-64.))
    bubble.modulate.a=minf(1.,remaining*4.)

func capture(e):
    if e is InputEventKey:
        if e.pressed and not e.echo:
            if e.keycode==KEY_ESCAPE or e.keycode==(KEY_Y if wheel else KEY_U):finish()
            elif not wheel and e.keycode in [KEY_LEFT,KEY_RIGHT]:spin(.28 if e.keycode==KEY_RIGHT else -.28)
            elif wheel and e.keycode>=KEY_1 and e.keycode<=KEY_8 and e.keycode-KEY_1<[6,8,3][page]:perform(e.keycode-KEY_1)
            else:return
        else:return
        get_viewport().set_input_as_handled()
    elif not wheel:
        var limit=get_viewport().get_visible_rect().size.x-465
        if e is InputEventMouseButton or e is InputEventScreenTouch:
            dragging=e.pressed and e.position.x<limit
        elif dragging and (e is InputEventScreenDrag or e is InputEventMouseMotion):
            spin(e.relative.x*.009)

var printing=false
func postcard():
    if printing:return
    if showing:finish(false)
    g.resume()
    printing=true
    var was_hidden=g.hide_hud
    g.hide_hud=true
    g.hud.hide()
    g.caption.hide()
    g.ribbon.hide()
    bubble.hide()
    a.shutter=true
    var card=preload("res://postcard.gd").new()
    card.theme=pane.theme
    card.mouse_filter=Control.MOUSE_FILTER_IGNORE
    card.stamp=Time.get_date_string_from_system().replace("-",".")
    var action=("cast."+a.demo) if a.demo else "atelier.note"
    card.title=g.language.message("ui.avatar."+g.j.avatar)+"    /    "+g.language.message(action)
    add_child(card)
    card.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
    g.world.draw_world(0.,false)
    await RenderingServer.frame_post_draw
    var img=get_viewport().get_texture().get_image()
    var file="user://DKU-Card-%d.png"%int(Time.get_unix_time_from_system()*1000)
    if img and img.save_png(file)==OK:g.notice=g.text("savedPhoto")
    else:g.error="error"
    a.shutter=false
    g.hide_hud=was_hidden
    card.queue_free()
    g.hud.previous=-1
    printing=false
