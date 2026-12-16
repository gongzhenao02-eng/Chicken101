extends RefCounted
const FILE="user://pond.cfg"
var p={}
var loops={}
var zone=""
var game
var elapsed=0.0
var slow=0
var fast=0
var level=2
var quiet_time=0.0
func init(g):
    game=g
    p=g.data.pond.prefs.duplicate()
    var cfg=ConfigFile.new()
    if cfg.load(FILE)==OK:
        for k in p:
            var v=cfg.get_value("local",k,p[k])
            if typeof(v)==typeof(p[k]):p[k]=v
    if p.mode not in g.data.pond.modes and p.mode not in ["legacy","auto"]:p.mode="legacy"
    if p.bind not in ["Q","E","G","J","K","L"]:p.bind="Q"
    g.s.prefs=p
    for k in ["water","indoor","grass","path","sports","stone","wood","turf","hall","key"]:
        var node=AudioStreamPlayer.new()
        node.stream=AudioStreamWAV.load_from_buffer(g.world.asset("pond-"+k+".wav"))
        if k in ["water","indoor","grass","path","sports"]:
            node.stream.loop_mode=AudioStreamWAV.LOOP_FORWARD
            node.stream.loop_end=int(node.stream.get_length()*node.stream.mix_rate)
        node.volume_db=-80
        g.add_child(node)
        loops[k]=node
    g.world.actor.footstep.connect(foot)
    mix(0)
func foot(side):
    effect({"grass":"turf","water":"wood","indoor":"hall"}.get(zone,"stone"),p.steps,1.04 if side=="R" else .96)
func effect(k,vol,rate=1.0):
    if p.mute or not game.active or vol<=0:return
    var a=loops[k]
    a.pitch_scale=rate
    a.volume_db=linear_to_db(clampf(vol,.0001,1))
    a.play()
func mix(dt):
    if p.is_empty():return
    if dt>.035 and dt<.32:
        slow+=1
        fast=0
    elif dt>0 and dt<.021:
        fast+=1
        slow=maxi(0,slow-1)
    else:
        slow=maxi(0,slow-1)
        fast=maxi(0,fast-3)
    if slow>=10:
        level=maxi(0,level-1)
        slow=0
    if fast>=160:
        level=mini(3,level+1)
        fast=0
    elapsed+=dt
    if elapsed<.1 and dt>0:return
    elapsed=0
    var vp=game.get_viewport()
    var scale=.68 if p.quality=="low" else (1.5 if p.quality=="high" else [.70,.86,1.,1.16][level])
    # The canvas is stretched. Cap samples against the physical render target.
    var area=game.get_window().size
    var next=minf(scale,sqrt((8294400.0 if p.quality=="high" else 5760000.0)/maxf(1.,area.x*area.y)))
    if not is_equal_approx(vp.scaling_3d_scale,next):vp.scaling_3d_scale=next
    var s=game.s
    var name="path"
    var best=0.0
    if s.scene!="campus":
        name="indoor"
        best=1
    else:
        for v in game.data.pond.zones:
            var a=s.data.targets[v[1]]
            var w=minf(1.0,(v[2]-Vector2(s.x,s.y).distance_to(Vector2(a.x,a.y)))/24.0)
            if w>best:
                best=w
                name=v[0]
    if zone!=name and p.captions:game.notice="♫ "+game.pond.t(name)
    zone=name
    var gain=0.0 if p.mute or not game.active else (.3 if game.panel.visible else 1.0)
    game.audio.volume_db=linear_to_db(clampf(p.music*gain,.00001,1))
    for k in ["water","indoor","grass","path","sports"]:
        var a=loops[k]
        var target=gain*p.ambience*(1-best if k=="path" else (best if k==zone else 0.0))
        var v=lerpf(db_to_linear(a.volume_db),target,.3) if gain>0 else 0
        if v<.001:a.stop()
        else:
            a.volume_db=linear_to_db(clampf(v,.0001,1))
            if not a.playing:a.play()
func persist():
    var cfg=ConfigFile.new()
    for k in p:cfg.set_value("local",k,p[k])
    cfg.save(FILE)
    mix(0)
func choose(k,v,index):
    if k=="restore":p.merge(game.data.pond.prefs,true)
    elif k=="quiet":game.j.quiet=not game.j.quiet
    else:p[k]=v
    persist()
    game.show_page("climate",true)
    game.list.get_child(index).grab_focus()
func choice(name,k,value,on=false,extra=""):
    game.button(("✓ " if on else "")+game.pond.t(name)+extra,choose.bind(k,value,game.list.get_child_count()))
func menu():
    for k in ["auto","neutral","mist","noon","gold","night"]:
        choice(k,"mode",k,k==p.mode or (p.mode=="legacy" and game.data.pond.legacy[int(game.j.sky)]==k))
    for k in ["dynamic","low","high"]:choice(k,"quality",k,k==p.quality)
    for k in ["rain","mute","captions","left","large","contrast"]:choice(k,k,not p[k],p[k])
    choice("quiet","quiet",false,game.j.quiet)
    for k in ["music","ambience","steps","ui"]:
        choice(k,k,fmod(floor(p[k]*5)+1,6)/5.0,false," · "+str(roundi(p[k]*100))+"%")
    var keys=["Q","E","G","J","K","L"]
    choice("bind","bind",keys[(keys.find(p.bind)+1)%6],false," · "+p.bind)
    choice("restore","restore",false)
