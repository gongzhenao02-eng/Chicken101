extends RefCounted

const PATH="user://language-v1.txt"
var messages={}
var resources=[]
var lang="en"

func install(data):
    # Bundle the authored labels even on machines without system CJK fonts.
    # This shared theme also covers the pre-login language gate and fieldbook.
    var theme=preload("res://journal.tres")
    if theme.default_font==null:
        var font=FontFile.new()
        font.data=FileAccess.get_file_as_bytes("res://pack/CampusUI.otf.bytes")
        font.allow_system_fallback=true
        theme.default_font=font
    messages=data.words
    for i in range(2):
        var t=Translation.new()
        t.locale=["zh_CN","en"][i]
        for k in messages:
            t.add_message("dku."+k,messages[k][i])
        TranslationServer.add_translation(t)
        resources.append(t)

func release():
    for t in resources:
        TranslationServer.remove_translation(t)
    resources.clear()

func preference():
    if FileAccess.file_exists(PATH):
        var choice=FileAccess.get_file_as_string(PATH).strip_edges()
        if choice in ["zh","en"]:return choice
    return ""

func select(value,remember=true):
    if value not in ["zh","en"]:return false
    lang=value
    TranslationServer.set_locale("zh_CN" if lang=="zh" else "en")
    if not remember:return true
    var f=FileAccess.open(PATH+".tmp",FileAccess.WRITE)
    if not f:return false
    f.store_string(lang)
    f.close()
    return DirAccess.open("user://").rename(PATH+".tmp",PATH)==OK

func message(k,args={}):
    if not messages.has(k):
        push_error("Missing locale key "+k)
        return messages["language.original"][int(lang=="en")]
    var phrase=String(TranslationServer.translate("dku."+k))
    return phrase.format(args) if args else phrase

func unread(n):
    return message("notice.unread."+("zero" if n==0 else "one" if n==1 else "other"),{"count":n})

func campus_time(unix_seconds):
    var date=Time.get_datetime_string_from_unix_time(int(unix_seconds)+28800,true).left(16)
    return message("clock.campus",{"time":date})

func gate(owner,confirm):
    var layer=CanvasLayer.new()
    layer.layer=20
    owner.add_child(layer)
    var bg=TextureRect.new()
    bg.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
    bg.expand_mode=TextureRect.EXPAND_IGNORE_SIZE
    bg.stretch_mode=TextureRect.STRETCH_KEEP_ASPECT_COVERED
    var image=Image.new()
    if image.load_png_from_buffer(owner.world.asset("watercourt.png"))==OK:
        bg.texture=ImageTexture.create_from_image(image)
    layer.add_child(bg)
    var box=VBoxContainer.new()
    layer.add_child(box)
    box.theme=preload("res://journal.tres")
    box.set_anchors_and_offsets_preset(Control.PRESET_CENTER_BOTTOM)
    box.offset_left=-288
    box.offset_right=288
    box.offset_top=-230
    box.offset_bottom=-42
    box.add_theme_constant_override("separation",24)
    var row=HBoxContainer.new()
    row.add_theme_constant_override("separation",24)
    box.add_child(row)
    var choices=[]
    for l in ["zh","en"]:
        var b=Button.new()
        b.name="Chinese" if l=="zh" else "English"
        b.text="简体中文" if l=="zh" else "English"
        b.accessibility_name=b.text
        b.custom_minimum_size=Vector2(270,98)
        b.add_theme_font_size_override("font_size",26)
        for style in ["normal","hover","pressed","focus"]:
            var surface=owner.hud.surface(Color("123e45") if style=="normal" else Color("246b60"),30,Color("ffda96"))
            surface.corner_radius_bottom_right=10
            surface.set_border_width_all(4 if style=="focus" else 1)
            b.add_theme_stylebox_override(style,surface)
        row.add_child(b)
        choices.append(b)
        b.pressed.connect(confirm.bind(l))
    for i in range(2):
        var path=choices[i].get_path_to(choices[1-i])
        choices[i].focus_neighbor_left=path
        choices[i].focus_neighbor_right=path
        choices[i].focus_neighbor_bottom=path
        choices[i].focus_neighbor_top=path
    var note=Label.new()
    note.text="\n".join(messages["language.hint"])
    note.horizontal_alignment=HORIZONTAL_ALIGNMENT_CENTER
    note.add_theme_stylebox_override("normal",owner.hud.surface(Color("133f45e6"),20,Color.TRANSPARENT))
    box.add_child(note)
    choices[0 if OS.get_locale_language()=="zh" else 1].grab_focus()
    return layer
