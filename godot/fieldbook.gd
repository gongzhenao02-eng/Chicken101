extends CanvasLayer
## Living Campus HUD. Fixed controls share the journal action IDs.
const Journal = preload("res://journal_data.gd")
var buttons: Array[Button] = []
var dock := HBoxContainer.new()
var pace:=Button.new()
var started := 0
var previous := -1
signal selected(id: int)

func surface(fill: Color, radius: int, edge: Color) -> StyleBoxFlat:
    var box := StyleBoxFlat.new()
    box.bg_color = fill
    box.set_corner_radius_all(radius)
    box.set_border_width_all(1)
    box.border_color = edge
    return box

func _ready():
    visible = false
    layer = 3
    var cover := PanelContainer.new()
    add_child(cover)
    var rim=surface(Color("fff9e9f2"),34,Color("fffdf4"))
    rim.set_content_margin_all(6)
    rim.shadow_color=Color("25455145")
    rim.shadow_size=7
    rim.shadow_offset=Vector2(0,6)
    cover.add_theme_stylebox_override("panel",rim)
    cover.add_child(dock)
    dock.add_theme_constant_override("separation",0)
    cover.position = Vector2(350,760-Journal.SIZES.margin-Journal.SIZES.height)
    cover.size = Vector2(500,Journal.SIZES.height)
    var corners := [Vector2(24,24),Vector2(1122,24),Vector2(1040,672)]
    add_child(pace)
    pace.position=Vector2(1009,26)
    pace.custom_minimum_size=Vector2(101,50)
    pace.mouse_default_cursor_shape=Control.CURSOR_POINTING_HAND
    pace.theme=preload("res://journal.tres")
    pace.add_theme_stylebox_override("normal",surface(Color("175655"),28,Color("ffe7ad")))
    pace.add_theme_stylebox_override("hover",surface(Color("246e69"),28,Color("fff4dc")))
    for i in range(8):
        var b := Button.new()
        buttons.append(b)
        b.name = Journal.ACTIONS[i].key
        if i < 5:
            dock.add_child(b)
            b.size_flags_horizontal = Control.SIZE_EXPAND_FILL
            b.icon_alignment = HORIZONTAL_ALIGNMENT_CENTER
            b.vertical_icon_alignment = VERTICAL_ALIGNMENT_TOP
        else:
            add_child(b)
            b.position = corners[i-5]
            b.custom_minimum_size = Vector2(54 if i == 6 else 136,54)
            b.theme = preload("res://journal.tres")
        b.add_theme_font_size_override("font_size",14)
        if i<5:
            b.add_theme_stylebox_override("normal",surface(Color("fff9e9"),26,Color("fff4dc")))
            b.add_theme_color_override("font_color",Color("114654"))
        else:
            b.add_theme_stylebox_override("normal",surface(Color("0f4d58e8"),29,Color("ffe7ad")))
            b.add_theme_constant_override("icon_max_width",46)
            if i==5:b.custom_minimum_size=Vector2(162,54)
        for state in ["hover","focus","pressed","hover_pressed"]:
            b.add_theme_stylebox_override(state,surface(Color("e9bd70"),22,Color("fff4dc")))
            b.add_theme_color_override("font_"+state+"_color",Color("153f45"))
        var image := Image.new()
        image.load_svg_from_string(Journal.ICONS[i],0.46)
        if i<5:
            var hue=Color(["c2612f","18675c","355d94","158179","a64768"][i])
            for x in image.get_width():
                for y in image.get_height():
                    hue.a=image.get_pixel(x,y).a
                    image.set_pixel(x,y,hue)
        b.icon = ImageTexture.create_from_image(image)
        b.mouse_default_cursor_shape = Control.CURSOR_POINTING_HAND
        b.pressed.connect(activate.bind(i+1))
    dock.theme = preload("res://journal.tres")

func badge(picture,walking,lang):
    if buttons[5].icon!=picture:buttons[5].icon=picture
    var mode=("步行" if walking else "滑板") if lang=="zh" else ("Walk" if walking else "Board")
    if pace.text!="F  ·  "+mode:pace.text="F  ·  "+mode

func activate(id: int):
    buttons[id-1].release_focus()
    selected.emit(id)

func focus_controls():
    if visible:
        buttons[0].grab_focus()

func sync(flags: int):
    if not (flags & 16):
        started = 0
    elif started == 0:
        started = Time.get_ticks_msec()
    var compact := started > 0 and Time.get_ticks_msec()-started >= 2000
    var next := flags | (64 if compact else 0)
    if previous == next:
        return
    previous = next
    visible = bool(flags & 1)
    buttons[7].visible = bool(flags & 4)
    for i in range(buttons.size()):
        var b := buttons[i]
        var title: String = Journal.ACTIONS[i].en if flags & 8 else Journal.ACTIONS[i].zh
        b.tooltip_text = title
        b.text = "" if i == 6 or (compact and i < 5) else title
