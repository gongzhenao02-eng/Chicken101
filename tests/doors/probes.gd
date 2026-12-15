extends SceneTree
func _initialize():
    var d=JSON.parse_string(FileAccess.get_file_as_string("res://pack/campus.json"))
    var masks={}
    for k in d.scenes:masks[k]=FileAccess.get_file_as_bytes("res://pack/"+k+".stand")
    var motion=preload("res://motion.gd")
    var store=preload("res://store.gd").new()
    var probes=JSON.parse_string(FileAccess.get_file_as_string("res://doors-test.json"))
    assert(probes.size()==504)
    for row in probes:
        var s=motion.new(d,masks)
        s.x=row.x
        s.y=row.y
        var event=s.step(row.ax,row.ay,row.run)
        if event!=row.expected:
            print("FAIL ",row.id," ",row.tag)
            quit(1)
            return
    for door in d.doors:
        var s=motion.new(d,masks)
        var j=store.blank(s)
        j.scene=door.scene
        j.last=door.title
        j.saved=[door.title]
        j.marker=door.id
        j.x=door.inside.x
        j.y=door.inside.y
        var migrated=store.recover_doors(s,j)
        var expected=door.id if door.active else door.replacement
        assert(migrated.last==expected and migrated.marker==expected and migrated.saved==[door.id])
        assert(store.valid(s,migrated) and migrated==store.recover_doors(s,migrated))
    print("PASS 504 Godot directional probes and 72 old saves")
    quit()
