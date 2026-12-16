extends SceneTree

func _init():
    var data=JSON.parse_string(FileAccess.get_file_as_string("res://pack/campus.json"))
    var grids={}
    for id in data.scenes:
        grids[id]=FileAccess.get_file_as_bytes("res://pack/"+id+".stand")
    var motion=preload("res://motion.gd").new(data,grids)
    assert(data.moments.size()==12)
    var cells={}
    for id in data.moments:
        var m=data.moments[id]
        assert(motion.clear(m.x,m.y,"campus"),id)
        var cell=str(m.x)+","+str(m.y)
        assert(not cells.has(cell),id)
        cells[cell]=true
        motion.scene="campus"
        motion.x=m.x
        motion.y=m.y
        assert(motion.nearest()==id,id)
    print("PASS 12 Godot campus views")
    quit()
