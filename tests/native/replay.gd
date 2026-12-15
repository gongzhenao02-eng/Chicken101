extends SceneTree
const Motion=preload("res://motion.gd")

func _initialize():
    var d=JSON.parse_string(FileAccess.get_file_as_string("res://pack/campus.json"))
    var grids={}
    for key in d.scenes:
        grids[key]=FileAccess.get_file_as_bytes("res://pack/"+key+".stand")
    var fixtures=JSON.parse_string(FileAccess.get_file_as_string("res://replay.json"))
    var errors=0
    var sim=Motion.new(d,grids)
    for door in d.doors:
        for key in ["sill","outside","inside"]:
            var p=door[key]
            var v=sim.world(p.x,p.y,door.scene if key=="inside" else "campus")
            if Vector2(v.x-p.east,v.z+p.north).length()*d.meterScale>0.05:
                errors+=1
    for f in fixtures:
        var s=Motion.new(d,grids)
        var events=[]
        for m in f.moves:
            for i in range(int(m[2])):
                var event=s.step(m[0]/1.5,m[1]/1.5)
                if not event.is_empty():
                    events.append(event)
                if not s.clear(s.x,s.y):
                    errors+=1
        if f.scene!=s.scene or f.events!=events or absf(f.x-s.x)+absf(f.y-s.y)>.001:
            errors+=1
            print("FAIL ",f.id," ",s.scene," ",events," ",s.x," ",s.y)
    print("Godot ",fixtures.size()," replays, ",errors," errors")
    quit(1 if errors else 0)
