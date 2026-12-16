extends Node3D

const Tasks=preload("res://tasks.gd")
const Motion=preload("res://motion.gd")
const World=preload("res://world.gd")
const Store=preload("res://store.gd")
const Fieldbook=preload("res://fieldbook.gd")
var store=Store.new()
var lap=preload("res://lap.gd").new()
var climate=preload("res://climate.gd").new()
var pond=preload("res://pond.gd").new(self)
var identity=preload("res://identity.gd").new(self)
var world=World.new()
var hud=Fieldbook.new()
var passage=preload("res://passage.gd").new()
var lookout=preload("res://lookouts.gd").new()
var atelier=preload("res://atelier.gd").new()
var deck=preload("res://travel_pad.gd").new()
var overview=0
var ui=CanvasLayer.new()
var panel=PanelContainer.new()
var list=VBoxContainer.new()
var caption=Label.new()
var audio=AudioStreamPlayer.new()
var history=[]
var data
var s
var j
var near=""
var moving=false
var last_step=-1
var visual_delta=0.0
var hide_hud=false
var elapsed=0.0
var active=true
var songs={}
var error=""
var notice=""
var keys={}
var language=preload("res://language.gd").new()
var chooser
var fields={}
var present=""
var refreshing=false
var current_focus=""
var initialized=false
var stamp_count=-1

func _ready():
    data=JSON.parse_string(FileAccess.get_file_as_string("res://pack/campus.json"))
    if not data or data.schemaVersion!=2:
        fail("Campus pack unavailable")
        return
    language.install(data)
    var previous=language.preference()
    if previous=="":
        set_process(false)
        set_physics_process(false)
        set_process_unhandled_input(false)
        chooser=language.gate(self,select_language)
        print("LANGUAGE GATE ",data.contentRevision)
        return
    select_language(previous,false)

func _exit_tree():
    language.release()
    if initialized:
        for player in [audio]+climate.loops.values():
            player.stop()
            player.stream=null
        climate.loops.clear()
        songs.clear()
    if not initialized:
        # The language gate can close before setup() parents these child nodes.
        for n in [passage,lookout.pane,lookout,atelier.pane,atelier.bubble,atelier,world.furniture,world.camera,world.sun,world.fill,world.aura,world.actor,world.flowers,hud.dock,hud.pace,world,hud,ui,panel,list,caption,audio,ribbon]:
            if is_instance_valid(n) and not n.get_parent():n.free()

func select_language(choice,remember=true):
    if initialized or choice not in ["en","zh"]:return
    if not language.select(choice,remember):error="error"
    if chooser:
        chooser.hide()
        chooser.queue_free()
        chooser=null
    DisplayServer.window_set_title(language.message("ui.title"))
    var grids={}
    for id in data.scenes:
        var path="res://pack/"+id+".stand"
        if FileAccess.get_sha256(path)!=data.scenes[id].sha256:
            fail(language.message("ui.state.packError"))
            return
        grids[id]=FileAccess.get_file_as_bytes(path)
    s=Motion.new(data,grids)
    s.stroll=true
    j=store.restore(s)
    j.lang=language.lang
    apply()
    if store.blocked:
        error="error"
    add_child(world)
    if not world.setup(s,j):
        fail(language.message("ui.state.packError"))
        return
    add_child(audio)
    climate.init(self)
    audio.finished.connect(func(): audio.play())
    add_child(hud)
    world.orbit.install(hud,reset_camera)
    deck.install(hud,travel_action)
    get_viewport().size_changed.connect(world.orbit.clear)
    hud.pace.pressed.connect(toggle_speed)
    hud.selected.connect(func(i): action(data.actions[i-1].key))
    add_child(ui)
    ui.layer=5
    ui.add_child(caption)
    caption.theme=preload("res://journal.tres")
    caption.set_anchors_preset(Control.PRESET_CENTER_TOP)
    caption.grow_horizontal=Control.GROW_DIRECTION_BOTH
    caption.horizontal_alignment=HORIZONTAL_ALIGNMENT_CENTER
    caption.offset_top=28
    caption.add_theme_stylebox_override("normal",hud.surface(Color("123e45"),16,Color("cfb071")))
    ui.add_child(ribbon)
    ribbon.set_anchors_and_offsets_preset(Control.PRESET_CENTER_TOP)
    ribbon.grow_horizontal=Control.GROW_DIRECTION_BOTH
    ribbon.offset_top=86
    ribbon.visible=false
    ui.add_child(panel)
    panel.set_anchors_and_offsets_preset(Control.PRESET_CENTER)
    panel.offset_left=-302
    panel.offset_right=302
    panel.offset_top=-296
    panel.offset_bottom=296
    panel.theme=preload("res://journal.tres")
    var surface=hud.surface(Color("123e45"),30,Color("ffd59b"))
    surface.set_content_margin_all(24)
    panel.add_theme_stylebox_override("panel",surface)
    var scroll=ScrollContainer.new()
    scroll.horizontal_scroll_mode=ScrollContainer.SCROLL_MODE_DISABLED
    scroll.follow_focus=true
    panel.add_child(scroll)
    scroll.add_child(list)
    list.size_flags_horizontal=Control.SIZE_EXPAND_FILL
    list.add_theme_constant_override("separation",9)
    add_child(atelier)
    atelier.setup(self)
    add_child(lookout)
    lookout.setup(self)
    passage.install(self)
    initialized=true
    set_process(true)
    set_physics_process(true)
    set_process_unhandled_input(true)
    show_page("boot")
    print("READY ",data.contentRevision," ",s.scene)

func fail(message):
    push_error(message)
    caption.text=message
    add_child(caption)
    set_process(false)
    set_physics_process(false)
    set_process_unhandled_input(false)

func apply():
    lap=preload("res://lap.gd").new()
    s.travel.reset()
    s.x=j.x
    s.y=j.y
    s.scene=j.scene
    s.travel.floor_height=s.travel.platform(s.x,s.y,s.scene)
    s.travel.height=s.travel.floor_height
    s.last=j.last
    s.lock=j.last
    s.portal=false

func save():
    if s and j and not store.commit(s,j):
        error="error"

func text(k):
    return language.message(("ui.copy." if data.copy.has(k) else "ui.action.")+k)

func title(id):
    if id=="track":return text("track")
    if data.get("moments",{}).has(id):
        return data.moments[id].title[0 if j.lang=="zh" else 1]
    return language.message("target."+id+".title")

func local(value):
    return value[0 if j.lang=="zh" else 1]

func retain():
    if present=="" or present=="mine":return
    for child in list.get_children():
        if child is LineEdit:
            fields[present]=[child.text,child.caret_column]
        elif child is Button and child.has_focus():
            current_focus=child.get_meta("action","")

func restore_field(edit,key):
    if fields.has(key):
        edit.text=fields[key][0]
        edit.caret_column=fields[key][1]
        edit.text_changed.emit(edit.text)

func button(title,cb):
    var b=Button.new()
    b.text=title
    b.custom_minimum_size=Vector2(0,46)
    b.autowrap_mode=TextServer.AUTOWRAP_WORD_SMART
    b.accessibility_name=title
    b.auto_translate_mode=Node.AUTO_TRANSLATE_MODE_DISABLED
    b.tooltip_text=title
    b.add_theme_stylebox_override("normal",hud.surface(Color("1c5254"),19,Color("699e91")))
    b.add_theme_stylebox_override("hover",hud.surface(Color("276762"),19,Color("ffd59b")))
    if climate.p.get("large",false):b.add_theme_font_size_override("font_size",23)
    if climate.p.get("contrast",false):b.add_theme_stylebox_override("normal",hud.surface(Color("001822"),19,Color("ffffff")))
    b.pressed.connect(func():climate.effect("key",climate.p.ui))
    b.pressed.connect(cb)
    list.add_child(b)
    return b

func line(value,size=17):
    var label=Label.new()
    label.auto_translate_mode=Node.AUTO_TRANSLATE_MODE_DISABLED
    if climate.p.get("large",false):size+=5
    label.text=value
    label.autowrap_mode=TextServer.AUTOWRAP_WORD_SMART
    label.add_theme_font_size_override("font_size",size)
    list.add_child(label)

func meter(value,total):
    var bar=ProgressBar.new()
    bar.max_value=maxi(1,total)
    bar.value=value
    bar.show_percentage=false
    bar.custom_minimum_size=Vector2(0,8)
    bar.add_theme_stylebox_override("background",hud.surface(Color("ffffff42"),8,Color("ffffff55")))
    bar.add_theme_stylebox_override("fill",hud.surface(Color("e8b45d"),8,Color("ffe5a4")))
    list.add_child(bar)
    return bar

func task_done(task):
    var count=0
    for step in task.steps:
        if task.id+"/"+step[0] in j.progress:count+=1
    return count

func menu(ids):
    for k in ids.split(" "):
        button(text(k),action.bind(k)).set_meta("action",k)

func matches(k,t):
    match k:
        "map":return t.has("x")
        "resources":return t.kind in ["RESOURCE","PLACE"]
        "clubs":return t.kind=="CLUB"
        "study":return t.id.begins_with("study:")
        "saved":return j.saved.has(t.id)
    return false

const Finder=preload("res://finder.gd")
var graph
var trip={}
var trip_key=""
var foot=Vector2.ZERO
var renew=0
var origin_event={}
var changed_event={}
var ribbon=HBoxContainer.new()
var folded=false
var banner_key=""
func f(k):
    return language.message("find."+k)

func recent_path():
    return "user://queries-"+store.owner+".json"

func result(k,q,id):
    var old=store.read(recent_path())
    var items=old if old is Array else []
    items.erase(q)
    items.push_front(q)
    var file=FileAccess.open(recent_path(),FileAccess.WRITE)
    if file:
        file.store_string(JSON.stringify(items.slice(0,6)))
        file.close()
    if id=="events":follow_dialogue("today")
    else:show_page(id)

func listing(k):
    var input=LineEdit.new()
    input.placeholder_text=text("search")+("   ·   AB1087 / IB1046" if k in ["boot","resources","map"] else "")
    input.max_length=120
    input.custom_minimum_size.y=46
    list.add_child(input)
    input.text_changed.connect(render_search.bind(input,k))
    render_search("",input,k)
    restore_field(input,k)

func reuse(edit,q):
    edit.text=q
    edit.text_changed.emit(q)

func clear_history(edit):
    DirAccess.remove_absolute(recent_path())
    reuse(edit,"")

func render_search(query,edit,k,expanded=false):
    while list.get_child_count()>edit.get_index()+1:
        var item=list.get_child(-1)
        list.remove_child(item)
        item.queue_free()
    var q=query.strip_edges()
    var global_search=k in ["boot","map","resources"]
    if not q:
        if global_search:
            var old=store.read(recent_path())
            if old is Array and old:
                for item in old:button("↺ "+item,reuse.bind(edit,item))
                button(f("clear"),clear_history.bind(edit))
        if k=="boot":return
        for t in data.targets.values():
            if (k=="saved" or not t.get("retired",false) and t.get("duty")!="ambient") and matches(k,t):
                button(title(t.id),show_page.bind(t.id)).set_meta("action",t.id)
        if list.get_child_count()==edit.get_index()+1:line(text("empty"))
        return
    var room=""
    if global_search:
        var code=RegEx.create_from_string("^([A-Z]{2,4})[ -]*([0-9]{3,4})$").search(q.to_upper())
        if code:room=data.roomCodes.get(code.get_string(1),"")
        if room:
            line(code.get_string(1)+code.get_string(2)+"   ·   "+title(room),21)
            line(text("roomNote"))
            var study="study:lib-"+code.get_string(2)
            if room=="place:library" and data.targets.has(study):button(title(study),show_page.bind(study)).set_meta("action",study)
            button(text("walkHere"),mark.bind(room)).set_meta("action","room")
            var guide="resource:floor-plan" if room=="place:library" else "resource:official-campus-map"
            button(title(guide),show_page.bind(guide)).set_meta("action",guide)
            button(title(room),show_page.bind(room)).set_meta("action",room)
            return
    var rows=Finder.find(data.finder+data.footways,q)
    if not feed:line(f("offline"))
    if global_search and feed:
        for e in feed.events:
            if Finder.fold(e.title+" "+e.organizer).contains(Finder.fold(q)) and Finder.fold(q):
                rows.push_front({"id":"events","label":e.title+" · "+e.organizer,"reason":"event","kind":"event"})
    var count=0
    for row in rows:
        if not global_search and (row.id=="events" or not matches(k,data.targets[row.id])):continue
        count+=1
        if count>2 and not expanded:
            button(f("all"),render_search.bind(q,edit,k,true))
            break
        var label=row.get("label",language.message("talk.today")) if row.id=="events" else title(row.id)
        var source=f("event") if row.id=="events" else (f("door") if row.kind=="GATE" else f("catalog"))
        button(label+"  ·  "+f(row.reason)+"  /  "+source,result.bind(k,q,row.id)).set_meta("action",row.id)
    if not count:line(text("empty"))

func follow_route():
    var key=store.owner+"|"+s.scene+"|"+j.marker+"|"+s.last
    var now=Time.get_ticks_msec()
    var pos=Vector2(s.x,s.y)
    if key==trip_key and (not j.marker or now<renew or pos.distance_to(foot)<=7):return
    trip_key=key
    renew=now+450
    foot=pos
    if j.marker and not graph:graph=preload("res://route.gd").new(data)
    trip=graph.plan(s,j.marker) if j.marker else {}
    world.set_trail(trip.get("points",[]))

func ribbon_button(label,callback):
    var b=Button.new()
    b.custom_minimum_size.y=46
    b.text=label
    b.add_theme_stylebox_override("normal",hud.surface(Color("154b4f"),19,Color("dab978")))
    b.pressed.connect(callback)
    ribbon.add_child(b)

func guide():
    ribbon.visible=not panel.visible and not hide_hud and not atelier.showing and j.marker!=""
    if not ribbon.visible:return
    var msg=f("none")
    if trip:
        var dir="arrive"
        for p in trip.points:
            var v=p-Vector2(s.x,s.y)
            if v.length()>7:
                dir=("east" if v.x>0 else "west") if abs(v.x)>abs(v.y) else ("south" if v.y>0 else "north")
                break
        msg=(f("inside") if trip.inside else f(dir)+" · "+str(ceili(trip.cost/data.meterScale))+" m")+" / "+title(trip.via if trip.via else j.marker)
    var key=msg+str(folded)+str(changed_event)+str(origin_event)+j.marker
    if key==banner_key:return
    banner_key=key
    for b in ribbon.get_children():
        ribbon.remove_child(b)
        b.queue_free()
    ribbon_button(("⌖ "+title(j.marker)) if folded else (f("route")+" · "+msg),func():folded=not folded)
    if not folded:
        ribbon_button(text("map"),show_page.bind("map"))
        if origin_event:ribbon_button(f("back"),show_page.bind("events"))
        if changed_event:ribbon_button(f("switch"),track_event.bind(changed_event))
        ribbon_button(text("remove"),mark.bind(""))

func track_event(event):
    mark(event.gate_id if event.gate_id else event.place_id,event)

func map():
    var info=data.scenes[s.scene]
    var w=int(info.w)
    var h=int(info.h)
    var img=Image.create_empty(w,h,false,Image.FORMAT_L8)
    var bytes=PackedByteArray()
    bytes.resize(w*h)
    var mask=s.grids[s.scene]
    for i in range(w*h):
        bytes[i]=218 if mask[i>>3] & (1<<(i&7)) else 73
    img.set_data(w,h,false,Image.FORMAT_L8,bytes)
    var rect=TextureRect.new()
    rect.expand_mode=TextureRect.EXPAND_IGNORE_SIZE
    rect.stretch_mode=TextureRect.STRETCH_SCALE
    rect.custom_minimum_size.y=minf(330,525.0*h/w)
    rect.texture=ImageTexture.create_from_image(img)
    rect.modulate=Color("bdeedb")
    if s.scene=="campus":
        rect.mouse_default_cursor_shape=Control.CURSOR_POINTING_HAND
        rect.gui_input.connect(func(e):
            if e is InputEventMouseButton and e.pressed and e.button_index==MOUSE_BUTTON_LEFT:
                var best=15.
                var hit=""
                for m in data.moments.values():
                    var dist=e.position.distance_to(Vector2(m.x,m.y)*rect.size/Vector2(w,h))
                    if dist<best:
                        best=dist
                        hit=m.id
                if hit:show_page(hit))
    list.add_child(rect)
    var target=destination()
    rect.draw.connect(func():
        var scale2=rect.size/Vector2(w,h)
        for id in info.doors:
            var d=s.doors[id]
            var p=d.outside if s.scene=="campus" else d.inside
            rect.draw_circle(Vector2(p.x,p.y)*scale2,2,Color("ffb43c"))
        if s.scene=="campus":
            for m in data.moments.values():
                var collected="moment/"+m.id in j.progress
                var center=Vector2(m.x,m.y)*scale2
                rect.draw_circle(center,6.2,Color("123b40"))
                rect.draw_circle(center,4.6,Color("66dbb6") if collected else Color("fff4af"))
        if trip and trip.points.size()>1:
            var trail=PackedVector2Array()
            for p in trip.points:trail.append(p*scale2)
            rect.draw_polyline(trail,Color("0b4145"),5,true)
            rect.draw_polyline(trail,Color("ffc361"),2.6,true)
        if target:
            rect.draw_circle(Vector2(target.x,target.y)*scale2,6,Color("b1403d"))
        rect.draw_circle(Vector2(s.x,s.y)*scale2,5,Color("04215f")))
    if s.scene=="campus":
        for gate in data.perimeter:
            if gate.mapPoint:line(language.message(gate.label))
    if j.marker:
        line(f("route" if trip else "none")+" · "+f("unknown"))
        button(text("remove"),mark.bind(""))

func mark(id,event={}):
    origin_event=event
    changed_event={}
    trip_key=""
    if id==data.doors[14].id:Tasks.progress(data,j,"mark:place:library")
    Tasks.progress(data,j,"mark:"+id)
    j.marker=id
    resume()

func destination():
    follow_route()
    if not trip or not trip.points:return null
    var p=trip.points.back()
    return {"x":p.x,"y":p.y}

var feed={}
var fetching=false
var countdown=0.0
var endpoint="http://127.0.0.1:8080"
func refresh_events():
    if fetching:return
    fetching=true
    var req=HTTPRequest.new()
    req.timeout=5
    add_child(req)
    var result=[]
    if req.request(endpoint+"/api/hosts")==OK:
        result=await req.request_completed
    req.queue_free()
    fetching=false
    feed={}
    if result and result[1]==200:
        var v=JSON.parse_string(result[3].get_string_from_utf8())
        if v is Dictionary and v.get("hosts") is Array and v.get("events") is Array:feed=v
    if origin_event and feed:
        var updated=feed.events.filter(func(item):return item.id==origin_event.id)
        if not updated:
            origin_event={}
            changed_event={}
            j.marker=""
            notice=f("expired")
            save()
        else:
            var e=updated[0]
            var key=e.gate_id if e.gate_id else e.place_id
            changed_event=e if key and key!=j.marker and data.targets.has(key) else {}
    refresh_hosts()
    if present in ["daily","events"]:show_page(present,true)

func refresh_hosts():
    for t in data.targets.values():
        if t.has("live") and present!=t.id:t.erase("live")
    for h in feed.get("hosts",[]):
        var door=s.doors.get(h.gate)
        var target=data.targets.get(h.club)
        if door and target and target.get("directory") and door.active and int(h.slot)>=0 and h.slot<door.slots.size():
            target.live=door.slots[int(h.slot)]

func events_for(id=""):
    if not feed:
        line(language.message("talk.offline"))
        button(language.message("talk.refresh"),refresh_events)
        return
    var count=0
    for event in feed.events:
        if id and id!=event.club_id:continue
        if present=="daily" and event.starts_at.left(10)>=feed.today.left(10):continue
        count+=1
        line(event.title+" · "+event.organizer+" · "+event.starts_at.left(16))
        if event.participation:line(language.message("talk.ongoing")+" · "+event.participation)
        if not id and event.club_id and data.targets.has(event.club_id):button(title(event.club_id),show_page.bind(event.club_id))
        var k=event.gate_id if event.gate_id else event.place_id
        if k and data.targets.has(k):
            button(title(k),show_page.bind(k))
            button(f("walk"),track_event.bind(event))
    if not count and not id:line(language.message("talk.empty"))

func follow_dialogue(a):
    if a in ["events","today"]:
        show_page("events" if a=="events" else "daily")
        refresh_events()
    else:action(a)

func detail(t):
    for i in data.lookouts.size():
        var view=data.lookouts[i]
        if t.id!=view.place and t.id!=view.to:continue
        line(local(view.note))
        button(local(["原景环绕","Orbit view"]),lookout.open.bind(i,true))
        button(local(["去取景点","Viewpoint route"]),mark.bind(view.to))
        if t.id=="place:library":button(text("study"),show_page.bind("study"))
        break
    if s.scene=="campus" and t.get("scene","")=="campus" and t.has("x") and not t.get("retired") and t.kind in ["LANDMARK","PLACE","POINT","GATE"] and pond.room=="" and not lap.active:
        if not graph:graph=preload("res://route.gd").new(data)
        var plan=graph.plan(s,t.id)
        if plan and plan.points:
            var dest=title(plan.goal if plan.goal else t.id)
            button(local(["辅助步行 · ","Auto walk · "])+dest+"   "+str(ceili(plan.cost/data.meterScale))+" m",passage.walk.bind(t.id)).set_meta("action","pilot")
    var again=t.id in j.seen
    if data.cast.people.has(t.id) and t.kind!="CLUB":
        var picture=TextureRect.new()
        var face=Image.new()
        if face.load_png_from_buffer(world.asset(data.cast.people[t.id].code+".png"))==OK:
            picture.texture=ImageTexture.create_from_image(face)
            picture.expand_mode=TextureRect.EXPAND_IGNORE_SIZE
            picture.stretch_mode=TextureRect.STRETCH_KEEP_ASPECT_CENTERED
            picture.custom_minimum_size=Vector2(142,142)
            picture.accessibility_name=title(t.id)
            list.add_child(picture)
        else:picture.free()
    if not refreshing and near==t.id:Tasks.progress(data,j,"talk:"+t.id)
    if t.kind=="RESOURCE":
        button(pond.t("read"),func():
            Tasks.progress(data,j,"read:mail" if t.id in ["resource:mail-center","resource:dining"] else "read:"+t.id)
            save()
            show_page("tasks"))
    if t.id=="npc:south-guard":
        line(pond.t("choices"))
        line(pond.t("help"))
        button(pond.t("short"),show_page.bind("resource:library"))
    if t.id=="facility:library-booking":button(title("resource:room-booking"),show_page.bind("resource:room-booking"))
    if not j.seen.has(t.id):
        j.seen.append(t.id)
    if t.kind=="NPC" and near==t.id and s.scene=="library" and not j.stamps.has("library-visitor"):
        j.stamps.append("library-visitor")
    if t.has("dialogue"):
        if j.progress.any(func(x):return x.ends_with("/talk:"+t.id)):line(language.message("talk.done"))
        elif again:line(language.message("talk.again"))
        line(language.message("talk."+t.script),21)
        if not feed:line(language.message("talk.offline"))
        for node in t.dialogue:
            var a=node.actionRef
            var label=title(a) if data.targets.has(a) else (language.message("talk."+("space" if a=="map" else a)) if a in ["today","group","map"] else text(a))
            button(label,follow_dialogue.bind(a)).set_meta("action",node.nodeId)
        button(language.message("talk.leave"),resume)
        button(text("set"),mark.bind(t.id))
        button(text("unstar" if t.id in j.saved else "star"),func():
            if t.id in j.saved:j.saved.erase(t.id)
            else:j.saved.append(t.id)
            save()
            show_page(t.id,true))
        return
    if t.get("anchor",""):
        button(f("walk")+" · "+title(t.anchor),mark.bind(t.id))
    if t.id in ["point:clubs","place:community-center-e"]:menu("clubs events")
    if t.kind=="CLUB":
        if not refreshing:Tasks.progress(data,j,"talk:"+t.id)
        line("❦   "+t.profile.label.left(3).to_upper(),30)
        line(language.message("talk.query"))
        events_for(t.id)
        var question=LineEdit.new()
        question.max_length=240
        question.text=language.message("talk.draft")
        list.add_child(question)
        restore_field(question,t.id)
        button(language.message("talk.keep"),func():
            var draft=("✉ "+t.profile.label+" · "+question.text.strip_edges()).left(240)
            if question.text.strip_edges() and j.plans.size()<500:
                if not j.plans.has(draft):j.plans.append(draft)
                save()
                line(language.message("talk.kept")))
    if t.kind!="CLUB" and data.missing.has(t.id):
        line("〔 "+t.profile.label.left(3).to_upper()+" 〕 "+text("poster"))
    if t.has("guide"):
        var g=t.guide
        for step in g.steps[1 if j.lang=="en" else 0]:line("• "+step)
        line(language.message("life.sourceDate")+" "+g.checked+" · "+language.message("life."+g.status)+" · "+g.url.get_slice("/",2))
        line(language.message("life.unknown"))
        if feed:button(language.message("life.visit"),func():OS.shell_open(endpoint+"/#services/"+t.id))
    if t.get("directory") and feed:button(language.message("life.link"),func():OS.shell_open(endpoint+"/#place/"+t.id))
    if t.id.begins_with("study:"):
        line(t.resource.url.get_slice("/",2))
        button(language.message("life.private"),func():
            if not j.plans.has(title(t.id)) and j.plans.size()<500:
                j.plans.append(title(t.id))
                Tasks.progress(data,j,"plan:study")
                save()
                show_page("diary"))
    var rec=t.get("resource",{})
    var body_key="target."+t.id+".body"
    if data.words.has(body_key):line(language.message(body_key))
    if t.kind=="GATE":
        line(language.message("door.retired" if t.retired else "door.game"))
        if t.hint and not t.retired:line(language.message(t.hint))
    var url=rec.get("url",t.get("source_url",""))
    if url.begins_with("https://"):
        button(language.message("ui.action.booking") if t.id.begins_with("study:") or t.id=="resource:room-booking" else text("visit"),func():OS.shell_open(url))
    if rec.get("email"):
        line(rec.email)
    if t.has("x") and not t.get("retired",false):
        button(text("set"),mark.bind(t.id))
    button(text("unstar" if t.id in j.saved else "star"),func():
        if t.id in j.saved:
            j.saved.erase(t.id)
        else:
            j.saved.append(t.id)
        Tasks.progress(data,j,"bookmarks")
        save()
        show_page(t.id,true))
    if t.id=="place:soccer-field":menu("track")
    if t.id=="point:south-gate-space":
        menu("space forum")
    if t.kind=="CLUB":
        menu("clubs")
    if t.id==near:
        if t.kind=="SEAT":
            button(text("sit"),func():
                Tasks.progress(data,j,"sit:"+s.scene)
                world.sitting=true
                resume())
        if t.kind=="CAT":
            button(text("pet"),func():
                world.actor.play("pet")
                notice=title(t.id)+" ♡"
                resume())
        if t.id=="point:tower":
            button(text("record"),func():
                Tasks.progress(data,j,"observe:"+t.id)
                resume())
        if t.id=="point:lake":
            button(text("record"),show_page.bind("diary"))
            button(pond.t("skip"),func():
                Tasks.progress(data,j,"observe:"+t.id)
                var key="night-walk" if j.sky==2 else "lake-observer"
                if not j.stamps.has(key):
                    j.stamps.append(key)
                resume())
    for id in t.get("doors",[]):
        if id!=t.id:
            button(title(id),show_page.bind(id))

func lap_page():
    line(text("trackGuide"),17)
    var best=lap.best_time(j)
    if best:line(text("trackBest")+"    "+lap.time_label(best),23)
    if lap.result:line(text("trackFinish")+"    "+lap.time_label(lap.result),20)
    if lap.active:
        button(text("go"),resume)
        button(text("trackEnd"),func():
            lap.active=false
            resume())
    elif pond.room:line(text("trackSolo"))
    elif lap.near(s):
        button(text("trackStart"),func():
            if not pond.room and lap.arm(s):
                if j.marker=="track":
                    j.marker=""
                    trip_key=""
                notice=""
                resume()).set_meta("action","trackStart")
    else:button(text("walkHere"),mark.bind("track")).set_meta("action","trackGo")
    button(title("place:soccer-field"),show_page.bind("place:soccer-field"))
    button(title("resource:sports-hours"),show_page.bind("resource:sports-hours"))

func collected(id):
    return "moment/"+id in j.progress

func next_view(route,start=""):
    var ids=route.ids
    for step in range(1,ids.size()+1):
        var id=ids[(ids.find(start)+step)%ids.size()]
        if not collected(id):return id
    return ""

func observe_view(m):
    if s.nearest()!=m.id or collected(m.id):return
    if store.blocked or j.progress.size()>=500 or j.stamps.size()>=500:
        letter_label(list,text("walkFull"),17,"97442a")
        return
    j.progress.append("moment/"+m.id)
    if data.moments.keys().all(collected) and "campus-observer" not in j.stamps:
        j.stamps.append("campus-observer")
    if j.marker==m.id:
        j.marker=""
        trip_key=""
    save()
    show_page(m.id,true)

func walk_column(row,route):
    var column=VBoxContainer.new()
    column.size_flags_horizontal=Control.SIZE_EXPAND_FILL
    column.add_theme_constant_override("separation",7)
    row.add_child(column)
    if route:
        var picture=TextureRect.new()
        picture.texture=letter_tile(route)
        picture.expand_mode=TextureRect.EXPAND_IGNORE_SIZE
        picture.stretch_mode=TextureRect.STRETCH_KEEP_ASPECT_COVERED
        picture.custom_minimum_size.y=144 if row.name=="Index" else 218
        column.add_child(picture)
    return column

func walking_book(m):
    load_plates()
    var header=HBoxContainer.new()
    header.add_theme_constant_override("separation",12)
    list.add_child(header)
    var n=data.moments.keys().filter(collected).size()
    var heading=title(m.id) if m else text("walks")+"   ·   "+text("moments")
    letter_label(header,heading+"     %02d / 12"%n,26).vertical_alignment=VERTICAL_ALIGNMENT_CENTER
    var lang=letter_button(header,text("language"),action.bind("language"))
    lang.custom_minimum_size.x=160
    lang.set_meta("action","language")
    var close=letter_button(header,text("back" if history.size()>1 else "close"),back)
    close.custom_minimum_size.x=110
    close.grab_focus()
    list.add_child(HSeparator.new())
    var row=HBoxContainer.new()
    row.add_theme_constant_override("separation",22)
    list.add_child(row)
    if not m:
        row.name="Index"
        for route in data.walks:
            var col=walk_column(row,route)
            var count=route.ids.filter(collected).size()
            letter_label(col,local(route.name),20).custom_minimum_size.y=30 if j.lang=="zh" else 50
            letter_label(col,local(route.intro),15,"48665d").custom_minimum_size.y=48
            var first=next_view(route)
            var status="%d / %d   "%[count,route.ids.size()]
            var go=letter_button(col,status+(text("nextView") if first else text("observed")),mark.bind(first) if first else show_page.bind(route.ids[0]),true)
            go.custom_minimum_size.y=40
            for id in route.ids:
                var number="✓" if collected(id) else "%02d"%(route.ids.find(id)+1)
                var b=letter_button(col,number+"    "+title(id),show_page.bind(id))
                b.custom_minimum_size.y=38
                b.alignment=HORIZONTAL_ALIGNMENT_LEFT
                b.set_meta("action",id)
        return
    var tour=data.walks[m.tour]
    var left=walk_column(row,tour)
    var right=walk_column(row,null)
    var here=s.nearest()==m.id
    var found=collected(m.id)
    letter_label(left,local(tour.name)+"    ·    %02d / %02d"%[tour.ids.find(m.id)+1,tour.ids.size()],17,"866436")
    letter_label(left,local(m.story) if found or here else local(m.subtitle),22)
    letter_label(left,local(m.body),17,"48665d")
    letter_label(right,("✓   "+text("observed")) if found else (text("walkField") if here else text("walkNear")),21)
    for note in m.details:letter_label(right,"•   "+local(note),16,"48665d")
    if here and not found:
        letter_button(right,text("observe"),observe_view.bind(m),true).set_meta("action","observe")
    elif found:
        var next=next_view(tour,m.id)
        if next:
            letter_button(right,text("nextView")+"   ·   "+title(next),mark.bind(next),true).set_meta("action","nextView")
        else:
            letter_label(right,text("walkComplete"),18,"866436")
    if not here:
        letter_button(right,text("walkHere"),mark.bind(m.id),not found).set_meta("action","walkHere")
    else:letter_button(right,"P    "+language.message("atelier.card"),atelier.postcard)
    for id in [m.service,m.place]:letter_button(right,title(id),show_page.bind(id))
    for i in data.lookouts.size():
        if data.lookouts[i].to==m.id:letter_button(right,text("lookouts"),lookout.open.bind(i))
    if history.size()<2 or history[-2]!="moments":
        letter_button(right,text("walks"),show_page.bind("moments",true))

var plate_texture
func letter_label(parent,value,size=17,ink="153e41"):
    var label=Label.new()
    label.text=value
    label.autowrap_mode=TextServer.AUTOWRAP_WORD_SMART
    label.auto_translate_mode=Node.AUTO_TRANSLATE_MODE_DISABLED
    label.add_theme_font_size_override("font_size",size)
    label.add_theme_color_override("font_color",Color(ink))
    label.add_theme_color_override("font_shadow_color",Color.TRANSPARENT)
    label.size_flags_horizontal=Control.SIZE_EXPAND_FILL
    parent.add_child(label)
    return label

func letter_button(parent,value,cb,primary=false):
    var b=Button.new()
    b.text=value
    b.accessibility_name=value
    b.custom_minimum_size=Vector2(0,46)
    b.autowrap_mode=TextServer.AUTOWRAP_WORD_SMART
    b.add_theme_font_size_override("font_size",16)
    var surface=hud.surface(Color("166250") if primary else Color("fffdf5"),20,Color("125749") if primary else Color("cadacb"))
    surface.corner_radius_bottom_left=6
    surface.content_margin_left=10
    surface.content_margin_right=10
    for state in ["normal","hover","pressed","focus"]:
        var style=surface.duplicate()
        if state=="hover":style.bg_color=Color("114839") if primary else Color("f6edce")
        if state=="focus":
            style.border_color=Color("a97738")
            style.set_border_width_all(2)
        b.add_theme_stylebox_override(state,style)
    for state in ["font_color","font_hover_color","font_pressed_color","font_focus_color"]:
        b.add_theme_color_override(state,Color("fffef6") if primary else Color("145449"))
    b.pressed.connect(cb)
    parent.add_child(b)
    return b

func letter_tile(guide):
    var index=data.letters.art.find(guide.art)
    var tile=AtlasTexture.new()
    tile.atlas=plate_texture
    tile.region=Rect2(4+(index%2)*768,4+floori(index/2.0)*341,760,332)
    return tile

func paper_panel(enabled):
    var half=Vector2(548,338) if enabled else Vector2(302,296)
    panel.offset_left=-half.x
    panel.offset_right=half.x
    panel.offset_top=-half.y
    panel.offset_bottom=half.y
    var paper=hud.surface(Color("edf3e9") if enabled else Color("123e45"),30,Color("ffd59b"))
    paper.set_content_margin_all(24)
    panel.add_theme_stylebox_override("panel",paper)

func load_plates():
    if not plate_texture:
        var image=Image.new()
        if image.load_png_from_buffer(world.asset("letters.png"))==OK:
            plate_texture=ImageTexture.create_from_image(image)

func letters(k):
    load_plates()
    var heading=HBoxContainer.new()
    list.add_child(heading)
    heading.add_theme_constant_override("separation",12)
    var nameplate=letter_label(heading,language.message("letters.title"),30)
    nameplate.vertical_alignment=VERTICAL_ALIGNMENT_CENTER
    var lang=letter_button(heading,text("language"),action.bind("language"))
    lang.custom_minimum_size.x=184
    lang.set_meta("action","language")
    var close=letter_button(heading,text("back" if history.size()>1 else "close"),back)
    close.custom_minimum_size.x=112
    close.grab_focus()
    list.add_child(HSeparator.new())
    var columns=HBoxContainer.new()
    columns.add_theme_constant_override("separation",24)
    list.add_child(columns)
    var sidebar=VBoxContainer.new()
    sidebar.custom_minimum_size.x=310
    sidebar.add_theme_constant_override("separation",14)
    columns.add_child(sidebar)
    letter_label(sidebar,language.message("letters.index"),21)
    letter_label(sidebar,language.message("letters.offline"),16,"47655e")
    letter_label(sidebar,language.message("letters.guides"),20)
    var selected=data.letters.guides[0]
    for guide in data.letters.guides:
        var active=guide.slug==k or (k=="news" and guide==selected)
        if active:selected=guide
        var b=letter_button(sidebar,language.message(guide.slug+".title"),show_page.bind(guide.slug,k!="news"),active)
        b.custom_minimum_size.y=84
        b.alignment=HORIZONTAL_ALIGNMENT_LEFT
        if plate_texture:
            b.icon=letter_tile(guide)
            b.add_theme_constant_override("icon_max_width",83)
            b.add_theme_constant_override("h_separation",10)
    letter_button(sidebar,language.message("letters.open"),show_page.bind("notices"))
    var paper=PanelContainer.new()
    paper.size_flags_horizontal=Control.SIZE_EXPAND_FILL
    var surface=hud.surface(Color("fffdf6"),22,Color("d4dcc7"))
    surface.set_content_margin_all(19)
    paper.add_theme_stylebox_override("panel",surface)
    columns.add_child(paper)
    var content=VBoxContainer.new()
    content.add_theme_constant_override("separation",11)
    paper.add_child(content)
    if plate_texture:
        var picture=TextureRect.new()
        picture.texture=letter_tile(selected)
        picture.accessibility_name=language.message(selected.slug+".alt")
        picture.expand_mode=TextureRect.EXPAND_IGNORE_SIZE
        picture.stretch_mode=TextureRect.STRETCH_KEEP_ASPECT_COVERED
        picture.custom_minimum_size.y=175
        content.add_child(picture)
    var id=selected.slug
    letter_label(content,selected.code+"     /     "+language.message("letters.team")+"     ·     "+language.message(id+".tag"),15,"45685e")
    letter_label(content,language.message(id+".title"),26)
    letter_label(content,language.message(id+".summary"),17,"1e6556")
    letter_label(content,language.message(id+".body"),17)
    var actions=HBoxContainer.new()
    content.add_child(actions)
    actions.add_theme_constant_override("separation",14)
    for a in selected.actions:
        var b=letter_button(actions,language.message(a.label),letter_action.bind(a.id),a==selected.actions[0])
        b.size_flags_horizontal=Control.SIZE_EXPAND_FILL

func letter_action(id):
    if id.begins_with("door:"):
        j.marker=id
        Tasks.progress(data,j,"mark:"+id)
        save()
        show_page("map")
    elif id=="events":
        show_page("clubs")
        line(language.message("letters.localClubs"))
        list.move_child(list.get_child(-1),3)
    else:
        show_page(id)

func show_page(k,replace=false):
    passage.cancel()
    if present=="mine":identity.leave()
    retain()
    present=k
    refresh_hosts()
    keys.clear()
    world.orbit.clear()
    s.travel.stop()
    moving=false
    panel.visible=true
    hud.visible=false
    if not replace:
        history.append(k)
    for c in list.get_children():
        list.remove_child(c)
        c.queue_free()
    list.get_parent().scroll_vertical=0
    var t=data.targets.get(k)
    var moment=data.get("moments",{}).get(k)
    var mail=k=="news" or k.begins_with("guide.")
    var book=k=="moments" or moment!=null
    paper_panel(mail or book)
    if book:
        walking_book(moment)
        return
    if mail:
        letters(k)
        return
    if k=="climate":line(pond.t("scene"),25)
    elif k=="pond":line(pond.t("play"),25)
    elif k=="mine":line(language.message("mine.title"),26)
    else:line(title(t.id) if t else title(moment.id) if moment else (language.message("talk."+("today" if k=="daily" else k)) if k in ["daily","group"] else text(k)),25)
    var close=button(text("back" if history.size()>1 else "close"),back)
    close.grab_focus()
    if k in ["boot","me","journal","settings"]:button(language.message("mine.title"),show_page.bind("mine"))
    if k not in ["boot","me","settings","import"]:
        button(text("language"),action.bind("language")).set_meta("action","language")
    if t:
        detail(t)
        return
    match k:
        "mine":identity.draw()
        "boot":
            line("LIVING CAMPUS  ·  31",13)
            line("把校园变成一场可以行走的信息体验" if j.lang=="zh" else "A campus guide you can actually walk through",18)
            var garden=HBoxContainer.new()
            garden.alignment=BoxContainer.ALIGNMENT_CENTER
            for id in ["05-linyue" if j.avatar=="03-zhenshu" else "03-zhenshu",j.avatar,"02-moning" if j.avatar=="04-xingran" else "04-xingran"]:
                var portrait=TextureRect.new()
                portrait.texture=world.avatars[id]
                portrait.expand_mode=TextureRect.EXPAND_IGNORE_SIZE
                portrait.stretch_mode=TextureRect.STRETCH_KEEP_ASPECT_CENTERED
                portrait.custom_minimum_size=Vector2(112,112)
                garden.add_child(portrait)
            list.add_child(garden)
            menu("start lookouts today map moments community language choose resources")
            line(text("help"))
            line("拖动转向，双指缩放，罗盘回正。摇杆推到底或按 Shift 奔跑。空格跳跃，C 冲刺，T 切换视角。试试南门左侧的台阶和矮栏。" if j.lang=="zh" else "Drag to look, pinch to zoom, tap the compass to reset. Run with the outer stick or Shift. Space jumps, C dashes, T switches views. Try the low hurdles left of South Gate.")
            button(pond.t("play"),show_page.bind("pond"))
            listing(k)
        "today":
            var task=data.tasks.filter(func(q):return q.reward not in j.stamps)[0] if data.tasks.any(func(q):return q.reward not in j.stamps) else null
            if task:
                var done=task_done(task)
                line(task[j.lang],24)
                line(("已完成 " if j.lang=="zh" else "Completed ")+str(done)+" / "+str(task.steps.size()))
                meter(done,task.steps.size())
                for step in task.steps:
                    if task.id+"/"+step[0] not in j.progress:
                        line(step[1 if j.lang=="zh" else 2],19)
                        break
            menu("go lookouts moments track tasks news map community picture diary studio settings")
        "track":lap_page()
        "events","daily":events_for()
        "group":
            line(language.message("talk.confirm" if data.groupStudy else "talk.offline"))
            for id in data.groupStudy:button(title(id),show_page.bind(id))
            button(title("resource:room-booking"),show_page.bind("resource:room-booking"))
        "map":
            map()
            menu("lookouts moments track space")
            listing(k)
        "journal":menu("moments saved diary passport tasks choose")
        "resources":
            menu("study clubs")
            listing(k)
        "saved","study","clubs":listing(k)
        "community":
            line("校园脉搏已连接" if feed and j.lang=="zh" else "Campus pulse connected" if feed else "离线社区入口" if j.lang=="zh" else "Community in solo mode",24)
            line("活动、社团值班与同行空间正在同步" if feed and j.lang=="zh" else "Events, club desks and co-presence are syncing" if feed else text("online"))
            if feed:button(language.message("life.online"),func():OS.shell_open(endpoint+"/social.html"))
            button(pond.t("play"),show_page.bind("pond"))
            menu("space forum channels profile clubs ask events")
        "me","settings":
            button(pond.t("scene"),show_page.bind("climate"))
            button(pond.t("play"),show_page.bind("pond"))
            menu("choose language sky scene music quiet reset profile import")
        "studio":
            button("U    "+language.message("atelier.title"),atelier.open)
            button("Y    "+language.message("atelier.wheel"),atelier.open.bind(true))
            button("P    "+language.message("atelier.card"),atelier.postcard)
            line(language.message("atelier.photoHint"))
            line(language.message("portrait.controls"))
            line(language.message("ui.copy.movetip"))
            line(language.message("ui.copy.modeWalk" if s.stroll else "ui.copy.modeFast"))
            button(text("commute" if s.stroll else "stroll"),toggle_speed)
            button(text("returnView" if world.closeup else "closeup"),toggle_close)
            button(language.message("portrait.real" if world.portrait_backdrop else "portrait.court"),toggle_backdrop)
            button(text("cancelPose"),preview_motion.bind(""))
            for key in data.cast.clips:button(language.message("cast."+key),preview_motion.bind(key))
            line(language.message("ui.copy.catMotion"))
            for key in data.cast.catClips:button(language.message("cast."+key),preview_motion.bind(key))
        "choose":
            button("U    "+language.message("atelier.title"),atelier.open)
            for id in data.avatars:
                var b=button(language.message("ui.avatar."+id)+"\n"+language.message("portrait."+id),select_avatar.bind(id))
                b.icon=world.avatars[id]
                b.add_theme_constant_override("icon_max_width",94)
                b.custom_minimum_size.y=102
                if id==j.avatar:b.add_theme_stylebox_override("normal",hud.surface(Color("246e69"),24,Color("ffe89b")))
        "passport":
            button(text("walks"),show_page.bind("moments"))
            button(text("tasks"),show_page.bind("tasks"))
            if not j.stamps:
                line(text("empty"))
            for id in j.stamps:
                line(language.message("stamp."+id) if data.stamps.has(id) else text("passport"))
        "climate":climate.menu()
        "pond":
            caption.text=pond.t("play")
            pond.menu()
        "tasks":
            var all_steps=0
            var completed=0
            for task in data.tasks:
                all_steps+=task.steps.size()
                completed+=task_done(task)
            line(("探索进度" if j.lang=="zh" else "Journey progress")+"  ·  "+str(completed)+" / "+str(all_steps),25)
            meter(completed,all_steps)
            button(pond.t("short"),show_page.bind("resource:library"))
            for task in data.tasks:
                var done=task_done(task)
                line(task[j.lang]+"  ·  "+str(done)+" / "+str(task.steps.size()),22)
                meter(done,task.steps.size())
                if task.id not in j.progress:
                    button(text("accept"),accept_task.bind(task.id))
                elif task.reward in j.stamps:
                    line(text("done"))
                else:
                    var pause_key="pause/"+task.id
                    var paused=pause_key in j.progress
                    button(pond.t("continue" if paused else "pause"),func():
                        if paused:j.progress.erase(pause_key)
                        else:j.progress.append(pause_key)
                        accept_task(task.id))
                    if paused:continue
                    for step in task.steps:
                        if task.id+"/"+step[0] not in j.progress:
                            line(step[1 if j.lang=="zh" else 2])
                            break
                for id in task.ids:
                    button(title(id),show_page.bind(id))
        "diary":
            var note=LineEdit.new()
            note.placeholder_text=text("note")
            note.max_length=240
            note.custom_minimum_size.y=44
            list.add_child(note)
            restore_field(note,k)
            button(text("plan"),func():
                if note.text.strip_edges() and j.plans.size()<500:
                    if near.begins_with("seat:library-") or near in ["facility:library-booking","npc:innovation-project"]:
                        Tasks.progress(data,j,"plan:study")
                    if near=="point:lake":
                        Tasks.progress(data,j,"observe:point:lake")
                        var seal="night-walk" if j.sky==2 else "lake-observer"
                        if seal not in j.stamps:j.stamps.append(seal)
                    j.plans.append(note.text.strip_edges())
                    note.clear()
                    save()
                    show_page("diary",true))
            for i in range(j.plans.size()):
                button(j.plans[i],toggle_plan.bind(i))
        "import":
            if identity.user:
                line(language.message("mine.private"))
                return
            var picker=FileDialog.new()
            picker.file_mode=FileDialog.FILE_MODE_OPEN_FILE
            picker.access=FileDialog.ACCESS_FILESYSTEM
            picker.add_filter("*.json")
            list.add_child(picker)
            picker.file_selected.connect(preview)
            button(text("import"),func():picker.popup_centered_ratio(.7))
        _:
            if feed and k in ["space","forum","channels","profile","world","ask","events","notices"]:
                var routes={"space":"/social.html","forum":"/social.html?tab=posts","channels":"/#channels","profile":"/#profile","world":"/#map","events":"/#events","ask":"/#ask","notices":"/#notices"}
                button(text(k),func():
                    save()
                    OS.shell_open(endpoint+routes[k]))
            elif k in data.links or k in data.services:
                var address=LineEdit.new()
                address.placeholder_text=text("base")
                address.text=ProjectSettings.get_setting("campus/web_base","")
                list.add_child(address)
                restore_field(address,k)
                button(text(k),func():
                    var url=address.text.strip_edges()
                    if url.begins_with("https://") and not ("@" in url or "?" in url or "#" in url):
                        save()
                        var base=url.trim_suffix("/")
                        if k in data.services:
                            base="https://"+base.substr(8).get_slice("/",0)
                            OS.shell_open(base+data.services[k])
                        else:
                            OS.shell_open(base+"/"+data.links[k])
                    else:
                        line(text("base")))
            else:
                line(text("locked"))

func accept_task(id):
    if id not in j.progress:j.progress.append(id)
    Tasks.progress(data,j,"accept")
    save()
    show_page("tasks",true)

func preview(path):
    var v=store.recover_doors(s,store.read(path))
    if store.blocked or not store.valid(s,v):
        line(text("error"))
        return
    line(language.message("ui.import.preview",{"scene":text("map") if v.scene=="campus" else title(v.last),"avatar":language.message("ui.avatar."+v.avatar),"saved":v.saved.size(),"plans":v.plans.size()}))
    button(text("import"),func():
        j.merge(v,true)
        j.lang=language.lang
        apply()
        resume())

func toggle_plan(i):
    var value=j.plans[i]
    j.plans[i]=value.substr(2) if value.begins_with("✓ ") else "✓ "+value
    save()
    show_page("diary",true)

func toggle_speed():
    s.travel.stop()
    s.stroll=not s.stroll
    notice=language.message("ui.copy.modeWalk" if s.stroll else "ui.copy.modeFast")
    resume()

func reset_portrait():
    world.actor.paired=false
    world.actor.mood=0
    atelier.remaining=0.
    atelier.bubble.hide()
    world.actor.portrait_yaw=0.0
    world.portrait_zoom=1.0

func toggle_close():
    reset_portrait()
    world.closeup=not world.closeup
    if not world.closeup:world.actor.demo=""
    resume()

func toggle_backdrop():
    world.portrait_backdrop=not world.portrait_backdrop
    if not world.closeup:preview_motion("idle")
    else:resume()

func preview_motion(key):
    reset_portrait()
    world.actor.demo=key
    world.actor.elapsed=0
    world.actor.yaw=0
    world.actor.requested=""
    world.closeup=not key.is_empty()
    resume()

func select_avatar(id):
    reset_portrait()
    j.avatar=id
    resume()

func resume():
    passage.cancel()
    if present=="mine":identity.leave()
    retain()
    present=""
    refresh_hosts()
    history.clear()
    panel.hide()
    keys.clear()
    world.orbit.clear()
    sound()
    save()

func back():
    history.pop_back()
    if history.is_empty():
        resume()
    else:
        show_page(history.pop_back())

func sound():
    if not j.music:
        audio.stop()
        return
    var track=s.prefs.get("track","auto")
    var path=data.audio[int(s.scene!="campus") if track=="auto" else int(track=="dream")]
    if not songs.has(path):
        songs[path]=AudioStreamWAV.load_from_buffer(world.asset(path))
    if audio.stream!=songs[path] or not audio.playing:
        audio.stream=songs[path]
        audio.play()

func action(k):
    match k:
        "lookouts":lookout.open()
        "events":
            show_page("events")
            refresh_events()
        "language":
            if DisplayServer.has_feature(DisplayServer.FEATURE_IME) and DisplayServer.ime_get_text()!="":return
            j.lang="en" if j.lang=="zh" else "zh"
            if not language.select(j.lang):error="error"
            DisplayServer.window_set_title(language.message("ui.title"))
            if history.is_empty():
                save()
                return
            refreshing=true
            show_page(history.back(),true)
            refreshing=false
            for child in list.get_children():
                if current_focus and child.get_meta("action","")==current_focus and child.visible:
                    child.grab_focus()
                    break
            save()
        "studio":show_page("studio")
        "go","start":resume()
        "interact":
            if near:
                show_page(near)
        "music","quiet":
            j[k]=not j[k]
            resume()
        "sky","scene":
            if k=="sky":
                climate.p.mode="legacy"
                climate.persist()
            if k=="scene":
                world.orbit.tilt=0.
                world.orbit.pitch=0.
            var key="view" if k=="scene" else "sky"
            j[key]=(int(j[key])+1)%(5 if k=="scene" else 4)
            resume()
        "picture":
            resume()
            hud.hide()
            caption.hide()
            await RenderingServer.frame_post_draw
            var img=get_viewport().get_texture().get_image()
            if img and img.save_png("user://DKU-%d.png"%Time.get_unix_time_from_system())==OK:
                notice=text("savedPhoto")
        "reset":
            s.travel.reset()
            reset_camera()
            s.x=data.spawn.x
            s.y=data.spawn.y
            s.last=""
            s.lock=""
            s.portal=false
            s.scene="campus"
            resume()
        _:show_page(k)

func _notification(what):
    if what==NOTIFICATION_WM_WINDOW_FOCUS_OUT:
        active=false
        keys.clear()
        world.orbit.clear()
        if s:s.travel.stop()
        save()
    if what==NOTIFICATION_WM_WINDOW_FOCUS_IN:
        active=true
    if what==NOTIFICATION_WM_CLOSE_REQUEST:
        save()

func toggle_lens():
    if world.closeup or panel.visible:return
    if j.view==4:j.view=overview
    else:
        overview=j.view
        j.view=4
    world.orbit.pitch=0.
    world.orbit.tilt=0.
    j.zoom=1.
    save()

func travel_action(index):
    if not active or panel.visible or world.closeup or hide_hud:return
    if index==2:toggle_lens()
    else:s.travel.request(1 if index==0 else 2)

func reset_camera():
    if world.closeup:return
    world.orbit.reset()
    j.zoom=1.
    world.orbit.compass.release_focus()

func _input(e):
    if lookout.showing:
        if e is InputEventKey:
            if e.pressed and not e.echo:lookout.key(e.keycode)
            if e.keycode!=KEY_TAB and e.keycode!=KEY_ENTER:get_viewport().set_input_as_handled()
        return
    if atelier.showing:
        atelier.capture(e)
        return
    if initialized and active and not panel.visible:
        var hit=deck.hit(e)
        if hit>=0 and not hide_hud and not world.closeup:
            travel_action(hit)
            get_viewport().set_input_as_handled()
            return
        world.orbit.capture(e,get_viewport().get_visible_rect().size,world,j)
        passage.release(e)
    if e is InputEventKey and not e.pressed:
        keys.erase(e.keycode)

func _unhandled_input(e):
    if atelier.showing or lookout.showing:return
    if e is InputEventKey and e.pressed and not e.echo:
        var k=e.keycode
        if passage.route:
            passage.cancel()
            if k==KEY_ESCAPE:return
        if k==KEY_ESCAPE:
            if panel.visible:back()
            else:show_page("today")
            return
        if panel.visible:return
        var shortcuts={KEY_O:"lookouts",KEY_F7:"studio",OS.find_keycode_from_string(climate.p.bind):"interact",KEY_M:"map",KEY_I:"moments",KEY_Z:"track",KEY_TAB:"map",KEY_N:"sky",KEY_B:"music",KEY_R:"resources",KEY_F8:"scene",KEY_F2:"picture"}
        if k in shortcuts:action(shortcuts[k])
        elif k in [KEY_U,KEY_Y]:atelier.open(k==KEY_Y)
        elif k==KEY_P:atelier.postcard()
        elif k==KEY_T:toggle_lens()
        elif k in [KEY_SPACE,KEY_C] and not world.closeup:
            s.travel.request(1 if k==KEY_SPACE else 2)
        elif k==KEY_HOME:reset_camera()
        elif k==KEY_F:toggle_speed()
        elif k==KEY_H:
            hide_hud=not hide_hud
            world.orbit.clear()
        elif k==KEY_F6:hud.focus_controls()
        elif k==KEY_F11:DisplayServer.window_set_mode(DisplayServer.WINDOW_MODE_WINDOWED if DisplayServer.window_get_mode()==DisplayServer.WINDOW_MODE_FULLSCREEN else DisplayServer.WINDOW_MODE_FULLSCREEN)
        else:keys[k]=true
    if active and not panel.visible:
        passage.begin(e)
        world.orbit.press(e,world,j)

func _physics_process(_dt):
    moving=false
    if lookout.showing:return
    var can_move=active and not panel.visible and not atelier.showing
    var x=int(KEY_D in keys or KEY_RIGHT in keys)-int(KEY_A in keys or KEY_LEFT in keys)
    var y=int(KEY_S in keys or KEY_DOWN in keys)-int(KEY_W in keys or KEY_UP in keys)
    var orbit=world.orbit
    if can_move and not world.closeup:orbit.advance(_dt,j.quiet)
    var keyboard=x!=0 or y!=0
    var direction=orbit.intent(Vector2(x,y) if keyboard else orbit.axis) if can_move else Vector2.ZERO
    var running=KEY_SHIFT in keys or (not keyboard and orbit.running)
    if can_move and direction==Vector2.ZERO and (s.travel.queued&2) and not s.travel.cooldown:
        direction=orbit.intent(Vector2.UP)
    moving=can_move and (direction!=Vector2.ZERO or s.travel.moving)
    if moving and world.closeup:
        world.closeup=false
        reset_portrait()
        world.actor.demo=""
    if moving or s.travel.queued:
        world.actor.demo=""
        world.sitting=false
        notice=""
    if passage.route and (not can_move or direction!=Vector2.ZERO or s.travel.queued or lap.active or pond.room!="" or world.closeup):passage.cancel()
    if pond.tick(_dt,direction.x,direction.y,running,not can_move):return
    if passage.route:
        passage.tick()
        moving=s.travel.moving
        return
    if can_move:
        var event=s.travel.tick(s,direction.x,direction.y,running,s.travel.take(),s.stroll)
        moving=direction!=Vector2.ZERO or s.travel.moving
        if event:
            Tasks.progress(data,j,"enter:"+s.scene)
            save()
            if event.begins_with("point:"):show_page("community")
            else:sound()

func on_arrival():
    Tasks.progress(data,j,"enter:"+s.scene)
    save()
    sound()

func _process(dt):
    climate.mix(dt)
    if identity.account and Time.get_ticks_msec()-identity.session_time>900000:identity.logout()
    if lookout.showing:
        if active:
            lookout.update_view(minf(dt,.12))
            world.draw_world(minf(dt,.12),false)
        return
    if stamp_count>=0 and stamp_count<j.stamps.size():
        notice="❧ "+pond.t("earned")+" · "+language.message("stamp."+j.stamps.back())
    stamp_count=j.stamps.size()
    countdown-=dt
    if countdown<=0:
        countdown=30
        refresh_events()
    elapsed+=dt
    if elapsed>=5:
        elapsed=0
        save()
    follow_route()
    guide()
    world.actor.focus_id=present if panel.visible and present==near else ""
    var frozen=not active or (panel.visible and world.actor.focus_id=="")
    visual_delta=0 if frozen else minf(.12,visual_delta+dt)
    if not frozen and moving and Engine.get_physics_frames()==last_step:return
    last_step=Engine.get_physics_frames()
    if not frozen:world.draw_world(visual_delta,moving)
    visual_delta=0.0
    var lap_event=lap.tick(s,j,Time.get_ticks_msec(),pond.room!="")
    if lap_event:
        notice=text(lap_event)
        if lap.result:
            notice+="   "+lap.time_label(lap.result)
            save()
    near=s.nearest()
    if not near and not lap.active and lap.near(s):near="track"
    atelier.tick(dt)
    var flags=(0 if panel.visible or hide_hud or atelier.showing else 1)|(2 if j.sky==2 else 0)|(4 if near else 0)|(8 if j.lang=="en" else 0)|(16 if moving else 0)|(32 if j.quiet else 0)
    hud.badge(world.avatars[j.avatar],s.stroll,j.lang)
    hud.sync(flags)
    world.orbit.sync(world,j,climate.p.left)
    deck.sync(world,j,s.travel,climate.p.left)
    passage.sync()
    var lines=[]
    if lap.active:lines.append(lap.status(s,text("trackReady"),Time.get_ticks_msec()))
    if error:lines.append(text(error))
    if notice:lines.append(notice)
    if s.scene!="campus":lines.append(text("indoor"))
    if near:lines.append(climate.p.bind+" · "+title(near))
    caption.visible=not atelier.showing and not lines.is_empty() and not panel.visible and not hide_hud
    caption.text="\n".join(lines)
