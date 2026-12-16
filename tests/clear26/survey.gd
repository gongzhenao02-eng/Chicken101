extends SceneTree
var game
var out=OS.get_environment("VISTA_OUT")
var edition=OS.get_environment("EDITION")
var rows=[]
func _initialize():run.call_deferred()

func capture():
    await process_frame
    await RenderingServer.frame_post_draw
    return root.get_texture().get_image()

func snap(label,x,y,view,zoom,area="campus",mode="neutral"):
    var s=game.s
    s.scene=area
    s.x=x
    s.y=y
    game.j.view=view
    game.j.zoom=zoom
    s.prefs.mode=mode
    var stage=game.world
    stage.draw_world(0.,false)
    stage.actor.playing="idle"
    stage.actor.requested=""
    stage.actor.yaw=-.29
    stage.draw_world(.01,false)
    var actor=stage.actor.people[game.j.avatar]
    stage.actor.paint(actor,"idle",.19)
    var center=stage.camera.unproject_position(actor.pivot.position+Vector3.UP*.89)
    var img=await capture()
    var width=root.size.x
    var height=root.size.y
    var mult=Vector2(root.size)/root.get_visible_rect().size
    var pixel=center*mult
    var pp=height/stage.camera.size
    var corner=Vector2i(pixel-Vector2(.66*pp,1.24*pp))
    var crop=Rect2i(corner,Vector2i(1.32*pp,2.48*pp)).intersection(Rect2i(Vector2i.ZERO,root.size))
    var base=out+"/"+label+"-"+edition
    if OS.get_environment("ALL")!="1" and img.save_png(base+".png")!=OK:quit(1)
    var row=[label,s.clear(x,y,area),x,y,view,zoom,pixel.x,pixel.y,pp]
    if OS.get_environment("MASKS")=="1":
        # The wardrobe hides the original mesh and parents the visible parts
        # to the skeleton. Measure that same outfit in both passes. Toggling
        # the base mesh alone changes nothing, then adds a second body.
        assert(actor.rig.is_visible_in_tree())
        var mask=stage.camera.cull_mask
        var shadow=actor.shadow.visible
        var a=img.get_region(crop)
        actor.rig.hide()
        var b=(await capture()).get_region(crop)
        actor.rig.show()
        stage.camera.cull_mask=2
        actor.shadow.hide()
        var c=(await capture()).get_region(crop)
        actor.rig.hide()
        var d=(await capture()).get_region(crop)
        actor.rig.show()
        actor.shadow.visible=shadow
        stage.camera.cull_mask=mask
        var total=0
        var shown=0
        for j in range(c.get_height()):
            for i in range(c.get_width()):
                if c.get_pixel(i,j)!=d.get_pixel(i,j):
                    total+=1
                    if a.get_pixel(i,j)!=b.get_pixel(i,j):shown+=1
        row.append_array([shown,total])
    rows.append(row)
    print("SURVEY ",JSON.stringify(row))

func run():
    game=load("res://campus.tscn").instantiate()
    root.add_child(game)
    await process_frame
    game.chooser.find_child("Chinese",true,false).pressed.emit()
    await process_frame
    game.set_process(false)
    game.set_physics_process(false)
    game.resume()
    game.hud.hide()
    game.caption.hide()
    game.s.stroll=true
    game.j.quiet=true
    game.s.prefs.quality="high"
    if OS.get_environment("HIGH")=="1":
        game.climate.mix(0.)
        print("High render scale ",root.scaling_3d_scale," at ",root.size)
    else:root.scaling_3d_scale=1.0
    var spots=JSON.parse_string(FileAccess.get_file_as_string("res://survey.json"))
    if OS.get_environment("ALL")=="1":
        spots.clear()
        for door in game.s.data.doors:
            if not door.active:continue
            for angle in [0,3]:
                spots.append([door.id+"-"+str(angle),door.outside.x,door.outside.y,angle,1.])
    var selected=OS.get_environment("SHOTS").split(",",false)
    for item in spots:
        if selected.size()>0 and not item[0] in selected:continue
        if item.size()==5:await snap(item[0],item[1],item[2],item[3],item[4])
        else:await snap(item[0],item[1],item[2],item[3],item[4],item[5],item[6])
    var log=FileAccess.open(out+"/visibility-"+edition+".json",FileAccess.WRITE)
    log.store_string(JSON.stringify(rows))
    log.close()
    print("PASS ",rows.size()," scenes")
    quit()
