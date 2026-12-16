extends RefCounted
class Graph extends AStar2D:
    var threshold={}
    func _compute_cost(a:int,b:int)->float:
        if threshold.get(a)==b:return 12.0
        return get_point_position(a).distance_to(get_point_position(b))
    func _estimate_cost(_a:int,_b:int)->float:
        return 0.0

var graph=Graph.new()
var data
var gate={}
var transfer={}
var doors={}
func _init(d):
    data=d
    graph.reserve_space(d.nav.coords.size())
    for i in range(d.nav.coords.size()):
        var p=d.nav.coords[i]
        graph.add_point(i,Vector2(p[0],p[1]))
    for pair in d.nav.arcs:graph.connect_points(int(pair[0]),int(pair[1]))
    for t in d.doors:doors[t.id]=t
    for pair in d.nav.ports:
        var a=int(pair[0])
        var b=int(pair[1])
        graph.threshold[a]=b
        graph.threshold[b]=a
        transfer[a]=pair[2]
        transfer[b]=pair[2]
        gate[pair[2]]=a

func tile(scene,x,y):
    var span=data.scenes[scene].slice
    var best=INF
    var at=-1
    var point=Vector2.ZERO
    var q=Vector2(x,y)
    for i in range(int(span[0]),int(span[1])):
        var r=data.nav.tiles[i]
        var p=Vector2(clampf(x,r[0],r[2]),clampf(y,r[1],r[3]))
        var cost=q.distance_squared_to(p)
        if cost<best:
            best=cost
            point=p
            at=i
            if cost==0:break
    return {"at":at,"point":point,"best":best}

func plan(s,id):
    var t=id if id is Dictionary else (data.get("startLine") if id=="track" else data.targets.get(id,data.get("moments",{}).get(id)))
    if not t:return {}
    if t.get("anchor",""):t=data.targets[t.anchor]
    if t.get("retired",false):t=data.targets[doors[t.id].replacement]
    var ends={}
    if t.kind in ["PLACE","GATE"]:
        for k in t.doors:
            if not gate.has(k):continue
            if doors[k].scene==s.scene and (t.kind=="PLACE" or k==s.last):
                return {"points":[],"via":s.last,"cost":0,"inside":true,"goal":k}
            ends[gate[k]]=k
    var to=t.get("scene","campus")
    var start=tile(s.scene,s.x,s.y)
    if start.best>100:return {}
    var dest={}
    if not ends:
        if not t.has("x"):return {}
        dest=tile(to,t.x,t.y)
        if dest.best>400:return {}
        ends[dest.at]=""
    for pair in data.nav.ports:
        var a=int(pair[0])
        var b=int(pair[1])
        var scene=doors[pair[2]].scene
        if graph.are_points_connected(a,b):graph.disconnect_points(a,b)
        if scene=="water-pavilion" or (scene==s.scene and scene==to):graph.connect_points(a,b)
        elif scene==s.scene:graph.connect_points(b,a,false)
        elif scene==to:graph.connect_points(a,b,false)
    var best=INF
    var path=[]
    var goal=""
    for node in ends:
        var trial=graph.get_id_path(start.at,node)
        if trial.is_empty():continue
        var cost=0.0
        for i in range(1,trial.size()):cost+=graph._compute_cost(trial[i-1],trial[i])
        if cost<best:
            best=cost
            goal=ends[node]
            path=Array(trial)
    if not path:return {}
    var points=[Vector2(s.x,s.y),start.point]
    var via=goal
    for i in range(path.size()):
        if i>0 and graph.threshold.get(path[i-1])==path[i]:
            via=transfer[path[i]]
            break
        points.append(graph.get_point_position(path[i]))
    if dest and not via:points.append(dest.point)
    return {"points":points,"via":via,"cost":best,"goal":goal,"inside":false}
