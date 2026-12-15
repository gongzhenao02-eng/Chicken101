extends Node3D

const Tasks=preload("res://tasks.gd")
const Motion=preload("res://motion.gd")
const World=preload("res://world.gd")
const Store=preload("res://store.gd")
const Fieldbook=preload("res://fieldbook.gd")
var store=Store.new()
var world=World.new()
var hud=Fieldbook.new()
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
    if not initialized:
        # The language gate can close before setup() parents these child nodes.
        for n in [world.furniture,world.camera,world.sun,world.actor,hud.dock,world,hud,ui,panel,list,caption,audio]:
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
    audio.volume_db=-14
    audio.finished.connect(func(): audio.play())
    add_child(hud)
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
    s.x=j.x
    s.y=j.y
    s.scene=j.scene
    s.last=j.last
    s.lock=j.last
    s.portal=false

func save():
    if s and j and not store.commit(s,j):
        error="error"

func text(k):
    return language.message(("ui.copy." if data.copy.has(k) else "ui.action.")+k)

func title(id):
    return language.message("target."+id+".title")

func retain():
    if present=="":return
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
    b.pressed.connect(cb)
    list.add_child(b)
    return b

func line(value,size=17):
    var label=Label.new()
    label.auto_translate_mode=Node.AUTO_TRANSLATE_MODE_DISABLED
    label.text=value
    label.autowrap_mode=TextServer.AUTOWRAP_WORD_SMART
    label.add_theme_font_size_override("font_size",size)
    list.add_child(label)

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

func listing(k):
    var input=LineEdit.new()
    input.placeholder_text=text("search")
    input.custom_minimum_size.y=46
    list.add_child(input)
    var rows={}
    for t in data.targets.values():
        if matches(k,t):
            var entry=button(title(t.id),show_page.bind(t.id))
            entry.set_meta("action",t.id)
            rows[entry]=t.search
    if not rows:
        line(text("empty"))
    input.text_changed.connect(func(q):
        for b in rows:
            b.visible=rows[b].contains(q.strip_edges().to_lower()))

    restore_field(input,k)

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
    list.add_child(rect)
    var target=destination()
    rect.draw.connect(func():
        var scale2=rect.size/Vector2(w,h)
        for id in info.doors:
            var d=s.doors[id]
            var p=d.outside if s.scene=="campus" else d.inside
            rect.draw_circle(Vector2(p.x,p.y)*scale2,2,Color("ffb43c"))
        if target:
            rect.draw_circle(Vector2(target.x,target.y)*scale2,6,Color("b1403d"))
        rect.draw_circle(Vector2(s.x,s.y)*scale2,5,Color("04215f")))
    if j.marker:
        button(text("remove"),mark.bind(""))

func mark(id):
    Tasks.progress(data,j,"mark:"+id)
    j.marker=id
    resume()

func destination():
    if not j.marker:
        return null
    var t=data.targets[j.marker]
    if t.get("scene")==s.scene:
        return t
    if s.scene!="campus":
        return s.doors[s.last].inside
    for d in data.doors:
        if d.scene==t.get("scene"):
            return d.outside
    return null

func detail(t):
    if not refreshing and near==t.id:Tasks.progress(data,j,"talk:"+t.id)
    if not refreshing and t.kind=="RESOURCE":Tasks.progress(data,j,"read:mail" if t.id in ["resource:mail-center","resource:dining"] else "read:"+t.id)
    if t.id=="facility:library-booking":button(title("resource:room-booking"),show_page.bind("resource:room-booking"))
    if not j.seen.has(t.id):
        j.seen.append(t.id)
    if t.kind=="NPC" and near==t.id and s.scene=="library" and not j.stamps.has("library-visitor"):
        j.stamps.append("library-visitor")
    if data.missing.has(t.id):
        line("〔 "+t.profile.label.left(3).to_upper()+" 〕 "+text("poster"))
    var rec=t.get("resource",{})
    var body_key="target."+t.id+".body"
    if data.words.has(body_key):line(language.message(body_key))
    if t.kind=="GATE":line(language.message("ui.state.unverified"))
    var url=rec.get("url",t.get("source_url",""))
    if url.begins_with("https://"):
        button(language.message("ui.action.booking") if t.id.begins_with("study:") or t.id=="resource:room-booking" else text("visit"),func():OS.shell_open(url))
    if rec.get("email"):
        line(rec.email)
    if t.has("x"):
        button(text("set"),mark.bind(t.id))
    button(text("unstar" if t.id in j.saved else "star"),func():
        if t.id in j.saved:
            j.saved.erase(t.id)
        else:
            j.saved.append(t.id)
        Tasks.progress(data,j,"bookmarks")
        save()
        show_page(t.id,true))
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
                notice=title(t.id)+" ♡"
                resume())
        if t.id=="point:tower":
            button(text("record"),func():
                Tasks.progress(data,j,"observe:"+t.id)
                resume())
        if t.id=="point:lake":
            button(text("record"),func():
                Tasks.progress(data,j,"observe:"+t.id)
                var key="night-walk" if j.sky==2 else "lake-observer"
                if not j.stamps.has(key):
                    j.stamps.append(key)
                resume())
    for id in t.get("doors",[]):
        if id!=t.id:
            button(title(id),show_page.bind(id))
    if t.kind=="NPC":
        for a in data.targets.values():
            for key in a.get("resource",{}).get("npcs","").split("|",false):
                if data.aliases.get("npc:"+key,"npc:"+key)==t.id:
                    button(title(a.id),show_page.bind(a.id))
                    break
        menu("resources")

var plate_texture
func letters(k):
    if k=="news":
        line(language.message("letters.offline"))
        for guide in data.letters.guides:
            button(language.message(guide.slug+".title"),show_page.bind(guide.slug))
        menu("notices channels")
        return
    for guide in data.letters.guides:
        if guide.slug!=k:continue
        if not plate_texture:
            var image=Image.new()
            if image.load_png_from_buffer(world.asset("letters.png"))==OK:
                plate_texture=ImageTexture.create_from_image(image)
        if plate_texture:
            var index=data.letters.art.find(guide.art)
            var tile=AtlasTexture.new()
            tile.atlas=plate_texture
            tile.region=Rect2(4+(index%2)*768,4+floori(index/2.0)*341,760,332)
            var picture=TextureRect.new()
            picture.texture=tile
            picture.accessibility_name=language.message(k+".alt")
            picture.expand_mode=TextureRect.EXPAND_IGNORE_SIZE
            picture.stretch_mode=TextureRect.STRETCH_KEEP_ASPECT_COVERED
            picture.custom_minimum_size.y=168
            list.add_child(picture)
        line(language.message("letters.team")+" · "+language.message(k+".tag"),15)
        line(language.message(k+".title"),24)
        line(language.message(k+".summary"),18)
        line(language.message(k+".body"))
        for a in guide.actions:
            button(language.message(a.label),letter_action.bind(a.id))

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
    retain()
    present=k
    keys.clear()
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
    var mail=k=="news" or k.begins_with("guide.")
    line(language.message("letters.title") if mail else (title(t.id) if t else text(k)),25)
    var close=button(text("back" if history.size()>1 else "close"),back)
    close.grab_focus()
    if k not in ["boot","me","settings","import"]:
        button(text("language"),action.bind("language")).set_meta("action","language")
    if mail:
        letters(k)
        return
    if t:
        detail(t)
        return
    match k:
        "boot":
            line(text("help"))
            menu("start language choose map resources community")
        "today":
            line(text("help"))
            menu("go news sky scene picture diary settings")
        "map":
            map()
            listing(k)
        "journal":menu("saved diary passport tasks choose")
        "resources":
            menu("study clubs")
            listing(k)
        "saved","study","clubs":listing(k)
        "community":
            line(text("online"))
            menu("space forum channels profile clubs ask events")
        "me","settings":menu("choose language sky scene music quiet reset profile import")
        "choose":
            for id in data.avatars:
                var b=button(language.message("ui.avatar."+id),select_avatar.bind(id))
                b.icon=world.avatars[id]
                b.add_theme_constant_override("icon_max_width",60)
        "passport":
            if not j.stamps:
                line(text("empty"))
            for id in j.stamps:
                line(language.message("stamp."+id) if data.stamps.has(id) else text("passport"))
        "tasks":
            for task in data.tasks:
                line(task[j.lang])
                if task.id not in j.progress:
                    button(text("accept"),accept_task.bind(task.id))
                elif task.reward in j.stamps:
                    line(text("done"))
                else:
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
                    j.plans.append(note.text.strip_edges())
                    note.clear()
                    save()
                    show_page("diary",true))
            for i in range(j.plans.size()):
                button(j.plans[i],toggle_plan.bind(i))
        "import":
            var picker=FileDialog.new()
            picker.file_mode=FileDialog.FILE_MODE_OPEN_FILE
            picker.access=FileDialog.ACCESS_FILESYSTEM
            picker.add_filter("*.json")
            list.add_child(picker)
            picker.file_selected.connect(preview)
            button(text("import"),func():picker.popup_centered_ratio(.7))
        _:
            if k in data.links or k in data.services:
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
    save()
    show_page("tasks",true)

func preview(path):
    var v=store.read(path)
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

func select_avatar(id):
    j.avatar=id
    resume()

func resume():
    retain()
    present=""
    history.clear()
    panel.hide()
    keys.clear()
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
    var path=data.audio[0 if s.scene=="campus" else 1]
    if not songs.has(path):
        songs[path]=AudioStreamWAV.load_from_buffer(world.asset(path))
    if audio.stream!=songs[path] or not audio.playing:
        audio.stream=songs[path]
        audio.play()

func action(k):
    match k:
        "language":
            if DisplayServer.has_feature(DisplayServer.FEATURE_IME) and DisplayServer.ime_get_text()!="":return
            j.lang="en" if j.lang=="zh" else "zh"
            if not language.select(j.lang):error="error"
            DisplayServer.window_set_title(language.message("ui.title"))
            refreshing=true
            show_page(history.back(),true)
            refreshing=false
            for child in list.get_children():
                if current_focus and child.get_meta("action","")==current_focus and child.visible:
                    child.grab_focus()
                    break
            save()
        "go","start":resume()
        "interact":
            if near:
                show_page(near)
        "music","quiet":
            j[k]=not j[k]
            resume()
        "sky","scene":
            var key="view" if k=="scene" else "sky"
            j[key]=(int(j[key])+1)%4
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
        save()
    if what==NOTIFICATION_WM_WINDOW_FOCUS_IN:
        active=true
    if what==NOTIFICATION_WM_CLOSE_REQUEST:
        save()

func _input(e):
    if e is InputEventKey and not e.pressed:
        keys.erase(e.keycode)

func _unhandled_input(e):
    if e is InputEventKey and e.pressed and not e.echo:
        var k=e.keycode
        if k==KEY_ESCAPE:
            if panel.visible:back()
            else:show_page("today")
            return
        if panel.visible:return
        var shortcuts={KEY_Q:"interact",KEY_TAB:"map",KEY_N:"sky",KEY_B:"music",KEY_R:"resources",KEY_F8:"scene",KEY_F2:"picture"}
        if k in shortcuts:action(shortcuts[k])
        elif k==KEY_H:hide_hud=not hide_hud
        elif k==KEY_F6:hud.focus_controls()
        elif k==KEY_F11:DisplayServer.window_set_mode(DisplayServer.WINDOW_MODE_WINDOWED if DisplayServer.window_get_mode()==DisplayServer.WINDOW_MODE_FULLSCREEN else DisplayServer.WINDOW_MODE_FULLSCREEN)
        else:keys[k]=true
    if not panel.visible and e is InputEventMouseButton and e.pressed:
        if e.button_index in [MOUSE_BUTTON_WHEEL_UP,MOUSE_BUTTON_WHEEL_DOWN]:
            j.zoom=clampf(j.zoom*(1.12 if e.button_index==MOUSE_BUTTON_WHEEL_UP else 1/1.12),.5,4)

func _physics_process(_dt):
    moving=false
    if not active or panel.visible:return
    var x=int(KEY_D in keys or KEY_RIGHT in keys)-int(KEY_A in keys or KEY_LEFT in keys)
    var y=int(KEY_S in keys or KEY_DOWN in keys)-int(KEY_W in keys or KEY_UP in keys)
    moving=x!=0 or y!=0
    if moving:
        world.sitting=false
        notice=""
        var event=s.step(x,y,KEY_SHIFT in keys)
        if event:
            Tasks.progress(data,j,"enter:"+s.scene)
            save()
            if event.begins_with("point:"):show_page("community")
            else:sound()

func _process(dt):
    elapsed+=dt
    if elapsed>=5:
        elapsed=0
        save()
    world.draw_world(dt,moving)
    near=s.nearest()
    var flags=(0 if panel.visible or hide_hud else 1)|(2 if j.sky==2 else 0)|(4 if near else 0)|(8 if j.lang=="en" else 0)|(16 if moving else 0)|(32 if j.quiet else 0)
    hud.sync(flags)
    var lines=[]
    if error:lines.append(text(error))
    if notice:lines.append(notice)
    if s.scene!="campus":lines.append(text("indoor"))
    if near:lines.append("Q · "+title(near))
    var dest=destination()
    if dest:lines.append(language.message("ui.location.distance",{"place":title(j.marker),"meters":roundi(Vector2(s.x-dest.x,s.y-dest.y).length()/data.meterScale)}))
    caption.visible=not lines.is_empty() and not panel.visible and not hide_hud
    caption.text="\n".join(lines)
