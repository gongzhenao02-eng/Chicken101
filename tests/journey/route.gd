extends SceneTree
func _initialize():
    var d=JSON.parse_string(FileAccess.get_file_as_string("res://pack/campus.json"))
    var gold=JSON.parse_string(FileAccess.get_file_as_string("res://gold.json"))
    var finder=load("res://finder.gd")
    var bench=[]
    for k in range(10):bench.append_array(d.finder)
    var times=[]
    var good=0
    for pair in gold:
        var rows=finder.find(d.finder,pair[0])
        if not rows or rows[0].id!=pair[1]:print("MISS ",pair)
        else:good+=1
        var start=Time.get_ticks_usec()
        finder.find(bench,pair[0])
        times.append(Time.get_ticks_usec()-start)
    times.sort()
    print("Godot Top1 ",good,"/",gold.size()," P95 ",times[ceil(0.95*times.size())-1]/1000.0,"ms for ",bench.size())
    var graph=load("res://route.gd").new(d)
    var pass_count=0
    var pos={"scene":"campus","last":"","x":d.spawn.x,"y":d.spawn.y}
    for door in d.doors:
        var id=door.id if door.active else door.replacement
        var plan=graph.plan(pos,door.id)
        if plan and plan.goal==id:pass_count+=1
        var p=graph.doors[id].outside
        if graph.plan({"scene":"campus","x":p.x,"y":p.y,"last":""},"place:south-gate"):pass_count+=1
    print("Godot outbound and return ",pass_count)
    if good!=gold.size() or pass_count!=144:quit(1)
    else:quit()
