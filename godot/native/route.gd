extends RefCounted
class Graph extends AStar2D:
    var threshold={}
    var sink=-1
    func _compute_cost(a:int,b:int)->float:
        if b==sink:return 0.0
        if threshold.get(a)==b:return 12.0
        return get_point_position(a).distance_to(get_point_position(b))
    func _estimate_cost(_a:int,_b:int)->float:
        return 0.0

var graph=Graph.new()
var data
var gate={}
var transfer={}
var doors={}
var cells={}
var cached_key=[]
var cached_path=PackedInt64Array()
var connections=[]
var searches=0
const CELL=20

# The compiler splits stand rectangles on 20-unit borders. Every valid snap
# (at most 20 units) lies in the point's cell or one of its eight neighbours.
func index_tiles():
    for scene in data.scenes:
        var span=data.scenes[scene].slice
        var grid={}
        for i in range(int(span[0]),int(span[1])):
            var r=data.nav.tiles[i]
            var key=Vector2i(floori(r[0]/CELL),floori(r[1]/CELL))
            if not grid.has(key):grid[key]=[]
            grid[key].append(i)
        cells[scene]=grid

func _init(d):
    data=d
    index_tiles()
    graph.sink=d.nav.coords.size()
    graph.reserve_space(graph.sink+1)
    graph.add_point(graph.sink,Vector2.ZERO)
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
    var base=Vector2i(floori(x/CELL),floori(y/CELL))
    var best=INF
    var at=-1
    var point=Vector2.ZERO
    var q=Vector2(x,y)
    var grid=cells[scene]
    for dy in range(-1,2):
        for dx in range(-1,2):
            for i in grid.get(base+Vector2i(dx,dy),[]):
                var r=data.nav.tiles[i]
                var p=Vector2(clampf(x,r[0],r[2]),clampf(y,r[1],r[3]))
                var cost=q.distance_squared_to(p)
                if cost<best or (cost==best and i<at):
                    best=cost
                    point=p
                    at=i
    return {"at":at,"point":point,"best":best}

# Every suffix of a shortest path is itself shortest. Only reuse it for
# an exact tile on this path and the same directed door rules and endpoints.
func shortest(start,source,to,ends):
    var key=[source,to,ends.keys()]
    if key==cached_key:
        var offset=cached_path.find(start)
        if offset>=0:return cached_path.slice(offset)
    if connections!=[source,to]:
        connections=[source,to]
        for pair in data.nav.ports:
            var a=int(pair[0])
            var b=int(pair[1])
            var scene=doors[pair[2]].scene
            if graph.are_points_connected(a,b):graph.disconnect_points(a,b)
            if scene=="water-pavilion" or (scene==source and scene==to):graph.connect_points(a,b)
            elif scene==source:graph.connect_points(b,a,false)
            elif scene==to:graph.connect_points(a,b,false)
    searches+=1
    # Zero-cost edges into a temporary sink make one search choose the
    # nearest reachable entrance, including for the 16-door residence.
    if ends.size()>1:
        for node in ends:graph.connect_points(node,graph.sink,false)
        cached_path=graph.get_id_path(start,graph.sink)
        for node in ends:graph.disconnect_points(node,graph.sink,false)
        if not cached_path.is_empty():cached_path.resize(cached_path.size()-1)
    else:
        cached_path=graph.get_id_path(start,ends.keys()[0])
    cached_key=key
    return cached_path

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
    var path=shortest(start.at,s.scene,to,ends)
    if path.is_empty():return {}
    var goal=ends[path[-1]]
    var best=0.
    for i in range(1,path.size()):best+=graph._compute_cost(path[i-1],path[i])
    var points=[Vector2(s.x,s.y),start.point]
    var via=goal
    for i in range(path.size()):
        if i>0 and graph.threshold.get(path[i-1])==path[i]:
            via=transfer[path[i]]
            break
        points.append(graph.get_point_position(path[i]))
    if dest and not via:points.append(dest.point)
    return {"points":points,"via":via,"cost":best,"goal":goal,"inside":false}
