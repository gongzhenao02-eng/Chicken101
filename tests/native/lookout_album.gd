# Render the gallery from a blank local profile with a real display.
# Copy this script into build/native/app after verification, then run
# XDG_DATA_HOME=$(mktemp -d) godot --path build/native/app --resolution 1440x900 -s lookout_album.gd -- /absolute/output/folder
extends SceneTree
var g
func _initialize():
    run.call_deferred()
func run():
    if OS.get_cmdline_user_args().size()!=1:
        push_error("Provide a new output directory after --")
        quit(1)
        return
    var folder=OS.get_cmdline_user_args()[0]
    DirAccess.make_dir_recursive_absolute(folder)
    g=load("res://campus.tscn").instantiate()
    root.add_child(g)
    await process_frame
    if g.chooser:g.select_language("zh",false)
    await process_frame
    if g.j.lang!="zh":g.action("language")
    g.j.lang="zh"
    g.resume()
    g.hide_hud=true
    g.set_physics_process(false)
    g.set_process(false)
    g.ui.hide()
    g.hud.hide()
    g.s.prefs.quality="high"
    g.s.prefs.mode="neutral"
    g.s.prefs.weather="clear"
    g.s.prefs.season="summer"
    g.world.phase=3.
    g.climate.mix(0.)
    g.lookout.open()
    var lights=[1,1,2,1,1,3,1,2,1,2,1,1,2,2,1,3]
    g.lookout.toggle_clean()
    for i in g.data.lookouts.size()+4:
        var comparison=i>=g.data.lookouts.size()
        g.lookout.go(12 if comparison else i)
        g.lookout.season=i-g.data.lookouts.size() if comparison else -1
        g.lookout.light=1 if comparison else lights[i]
        g.lookout.update_view(0.)
        g.world.draw_world(.03,false)
        await process_frame
        await RenderingServer.frame_post_draw
        var frame=root.get_texture().get_image()
        var name="court%d"%g.lookout.season if comparison else "%02d"%(i+1)
        var path=folder.path_join(name+".webp")
        if FileAccess.file_exists(path) or frame.save_webp(path,true,.91)!=OK:
            push_error(path)
            quit(1)
            return
        print("SHOT ",i+1," ",frame.get_size())
    g.lookout.leave()
    quit()
