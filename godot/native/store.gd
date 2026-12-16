extends RefCounted

var owner="guest"
var PATH:
    get:return "user://visitor-v2.json" if owner=="guest" else "user://player-"+owner+".json"
var blocked=false

func blank(s):
    return {"version":2,"owner":owner,"scene":"campus","x":s.data.spawn.x,"y":s.data.spawn.y,
        "last":"","avatar":"01-qinghe","lang":"zh","sky":0,"zoom":1,"view":4,"quiet":false,
        "music":false,"marker":"","progress":[],"saved":[],"seen":[],"plans":[],"stamps":[]}

func valid(s,v) -> bool:
    if not v is Dictionary:
        return false
    var schema=blank(s)
    if schema.size()!=v.size():
        return false
    for k in schema:
        if not v.has(k):
            return false
        if typeof(schema[k]) in [TYPE_INT,TYPE_FLOAT]:
            if not typeof(v[k]) in [TYPE_FLOAT,TYPE_INT] or not is_finite(v[k]):
                return false
        elif typeof(schema[k])!=typeof(v[k]):
            return false
    if v.version!=2 or v.owner!=owner or not s.data.avatars.has(v.avatar) or v.lang not in ["zh","en"]:
        return false
    if v.zoom<.5 or v.zoom>4 or not s.clear(v.x,v.y,v.scene):
        return false
    if v.last=="" and v.scene!="campus":
        return false
    if v.last and (not s.doors.has(v.last) or v.scene not in ["campus",s.doors[v.last].scene]):
        return false
    if v.marker and v.marker!="track" and not s.data.targets.has(v.marker) and not s.data.get("moments",{}).has(v.marker):
        return false
    if v.sky!=int(v.sky) or v.sky<0 or v.sky>3 or v.view!=int(v.view) or v.view<0 or v.view>4:
        return false
    for k in ["progress","saved","seen","plans","stamps"]:
        if v[k].size()>500:
            return false
        for id in v[k]:
            if not id is String or id.length()>512:
                return false
            if k in ["saved","seen"] and not s.data.targets.has(id):
                return false
    return true

func read(path):
    var f=FileAccess.open(path,FileAccess.READ)
    if not f or f.get_length()>2000000:
        return null
    var parser=JSON.new()
    if parser.parse(f.get_as_text())!=OK:
        return null
    return parser.data

func recover_doors(s,value):
    if not value is Dictionary or value.get("version")!=2 or value.get("owner")!=owner:return value
    var v=value.duplicate(true)
    var aliases=s.data.doorAliases
    for k in ["last","marker"]:
        if v.get(k) is String:v[k]=aliases.get(v[k],v[k])
    for k in ["saved","seen"]:
        if v.get(k) is Array:
            for i in range(v[k].size()):
                var id=v[k][i]
                if id is String:v[k][i]=aliases.get(id,id)
    if not valid(s,v):return v
    if v.last and s.doors[v.last].replacement:
        v.last=s.doors[v.last].replacement
        if v.scene!="campus":
            v.x=s.doors[v.last].inside.x
            v.y=s.doors[v.last].inside.y
    if s.doors.has(v.marker) and s.doors[v.marker].replacement:v.marker=s.doors[v.marker].replacement
    return v

func restore(s):
    for path in [PATH,PATH+".bak"]:
        if not FileAccess.file_exists(path):
            continue
        var value=recover_doors(s,read(path))
        if valid(s,value):
            return value
        blocked=true
        if value is Dictionary and typeof(value.get("version")) in [TYPE_INT,TYPE_FLOAT] and value.version>2:
            break
    return blank(s)

func commit(s,j):
    if blocked:
        return false
    j.x=s.x
    j.y=s.y
    j.scene=s.scene
    j.last=s.last
    if not valid(s,j):
        return false
    var f=FileAccess.open(PATH+".tmp",FileAccess.WRITE)
    if not f:
        return false
    f.store_string(JSON.stringify(j,"",true,true))
    f.close()
    if not valid(s,read(PATH+".tmp")):
        return false
    var dir=DirAccess.open("user://")
    if FileAccess.file_exists(PATH):
        if not valid(s,recover_doors(s,read(PATH))) or dir.copy(PATH,PATH+".bak.tmp")!=OK or dir.rename(PATH+".bak.tmp",PATH+".bak")!=OK:
            return false
    return dir.rename(PATH+".tmp",PATH)==OK
