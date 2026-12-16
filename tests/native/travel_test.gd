extends SceneTree
func _initialize():
    var d=JSON.parse_string(FileAccess.get_file_as_string("res://pack/campus.json"))
    var grids={}
    for key in d.scenes:grids[key]=FileAccess.get_file_as_bytes("res://pack/"+key+".stand")
    var rows=JSON.parse_string(FileAccess.get_file_as_string("res://stride-test.json"))
    var s=preload("res://motion.gd").new(d,grids)
    var t=s.travel
    var frame=0
    for row in rows:
        if not row[0] is Array:
            s.x=row[0]
            s.y=row[1]
            t.reset()
            continue
        var a=row[0]
        s.stroll=a[4]
        t.tick(s,a[0],a[1],a[2],int(a[3]),s.stroll)
        var state=[s.x,s.y,t.vx,t.vz,t.height,t.vertical,t.dash,t.cooldown,t.land,t.buffer,t.floor_height]
        for i in state.size():
            if absf(state[i]-row[1][i])>.0001:
                push_error("travel mismatch %d at %d "%[i,frame]+str([state,row[1]]))
                quit(1)
                return
        frame+=1
    print("PASS travel replays ",frame," cross-engine ticks")
    quit()
