extends RefCounted
const FILE="user://pond.cfg"
var p={}
var loops={}
const BEDS=["water","indoor","grass","path","sports","pages","court","rain"]
var zone=""
var game
var elapsed=0.0
var slow:=0.
var fast:=0.
var hold:=0.
var level:=3
const SCALES=[.70,.79,.92,1.,1.18]
var quiet_time=0.0
func init(g):
    game=g
    p=g.data.pond.prefs.duplicate()
    var cfg=ConfigFile.new()
    if cfg.load(FILE)==OK:
        for k in p:
            var v=cfg.get_value("local",k,p[k])
            if typeof(v)==typeof(p[k]):p[k]=v
    if p.get("track","auto") not in ["auto","carefree","dream"]:p.track="auto"
    if p.rain and p.weather=="clear":p.weather="drizzle"
    p.rain=false
    if p.weather!="cycle" and not g.data.pond.weather.has(p.weather):p.weather="clear"
    if p.season!="calendar" and not g.data.pond.seasons.has(p.season):p.season="spring"
    if p.mode not in g.data.pond.modes and p.mode not in ["legacy","auto"]:p.mode="legacy"
    if p.bind not in ["Q","E","G","J","K","L"]:p.bind="Q"
    g.s.prefs=p
    for k in BEDS+["stone","wood","turf","hall","key"]:
        var node=AudioStreamPlayer.new()
        node.stream=AudioStreamWAV.load_from_buffer(g.world.asset("pond-"+k+".wav"))
        if k in BEDS:
            node.stream.loop_mode=AudioStreamWAV.LOOP_FORWARD
            node.stream.loop_end=int(node.stream.get_length()*node.stream.mix_rate)
        node.volume_db=-80
        g.add_child(node)
        loops[k]=node
    g.world.actor.footstep.connect(foot)
    mix(0)
func foot(side):
    effect({"grass":"turf","water":"wood","indoor":"hall","pages":"hall","court":"hall"}.get(zone,"stone"),p.steps,1.04 if side=="R" else .96)
func effect(k,vol,rate=1.0):
    if p.mute or not game.active or vol<=0:return
    var a=loops[k]
    a.pitch_scale=rate
    a.volume_db=linear_to_db(clampf(vol,.0001,1))
    a.play()
# Mirror frameBudget() in climate.ts. This runs independently of the audio
# tick; a hidden window and modal UI cannot promote an idle scene to 1.18x.
func budget(dt:float,quality:String,active:bool):
    if quality!="dynamic" or not active or dt<=0. or dt>1.:
        slow=0.
        fast=0.
        hold=0.
        return 1.5 if quality=="high" else (.68 if quality=="low" else SCALES[level])
    var ms=minf(dt*1000.,100.)
    if hold>0.:
        hold-=ms
        return SCALES[level]
    slow=slow+ms if ms>24. else maxf(0.,slow-ms*1.4)
    fast=fast+ms if ms<19. else maxf(0.,fast-ms*6.)
    if (level>0 and slow>=350.) or (level<4 and fast>=3500.):
        level+=-1 if slow>=350. else 1
        slow=0.
        fast=0.
        hold=450.
    return SCALES[level]

func mix(dt):
    if p.is_empty():return
    var scale=budget(dt,p.quality,game.active and not game.panel.visible)
    elapsed+=dt
    if elapsed<.1 and dt>0:return
    elapsed=0
    var vp=game.get_viewport()
    # The canvas is stretched. Cap samples against the physical render target.
    var area=game.get_window().size
    var next=minf(scale,sqrt((8294400.0 if p.quality=="high" else 5760000.0*minf(1.,scale*scale))/maxf(1.,area.x*area.y)))
    if not is_equal_approx(vp.scaling_3d_scale,next):vp.scaling_3d_scale=next
    # Reserve multisampling for explicit high quality at modest physical sizes.
    var samples=Viewport.MSAA_2X if p.quality=="high" and area.x*area.y*next*next<=4800000. else Viewport.MSAA_DISABLED
    if vp.msaa_3d!=samples:vp.msaa_3d=samples
    var s=game.s
    var name="path"
    var best=0.0
    if s.scene!="campus":
        name={"library":"pages","sports-complex":"court"}.get(s.scene,"indoor")
        best=1
    else:
        for v in game.data.pond.zones:
            var a=s.data.targets[v[1]]
            var w=minf(1.0,(v[2]-Vector2(s.x,s.y).distance_to(Vector2(a.x,a.y)))/24.0)
            if w>best:
                best=w
                name=v[0]
    if game.world.sight:
        name=game.world.sight.bed
        best=0. if name=="path" else 1.
    if not game.world.sight and zone!=name and p.captions:game.notice="♫ "+(game.text(name) if name in ["pages","court"] else game.pond.t(name))
    zone=name
    var gain=0.0 if p.mute or not game.active else (.3 if game.panel.visible else 1.0)
    game.audio.volume_db=linear_to_db(clampf(p.music*gain,.00001,1))
    for k in BEDS:
        var a=loops[k]
        var weight=1-best if k=="path" else (best if k==zone else 0.0)
        if k=="rain":weight=sqrt(game.world.rainfall) if s.scene=="campus" else 0.
        var target=gain*p.ambience*weight
        var v=lerpf(db_to_linear(a.volume_db),target,.3) if gain>0 else 0
        if v<.001:
            if a.playing:a.stop()
            a.volume_db=-80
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
    if k=="track":game.j.music=true
    if k in ["track","restore"]:game.sound()
    game.show_page("climate",true)
    game.list.get_child(index).grab_focus()
func choice(name,k,value,on=false,extra=""):
    game.button(("✓ " if on else "")+game.pond.t(name)+extra,choose.bind(k,value,game.list.get_child_count()))
func cycle(k,choices):
    var v=choices[(choices.find(p[k])+1)%choices.size()]
    game.button(game.pond.t(k)+" · "+game.pond.t(p[k])+"  ›",choose.bind(k,v,game.list.get_child_count()))
func menu():
    game.button(("✓  " if p.crowds else "")+game.text("crowds"),choose.bind("crowds",not p.crowds,game.list.get_child_count()))
    cycle("weather",["cycle"]+game.data.pond.weather.keys())
    cycle("season",["calendar"]+game.data.pond.seasons)
    for k in ["auto","neutral","mist","noon","gold","night"]:
        choice(k,"mode",k,k==p.mode or (p.mode=="legacy" and game.data.pond.legacy[int(game.j.sky)]==k))
    var tracks=["auto","carefree","dream"]
    var n=tracks.find(p.get("track","auto"))
    var song=[game.pond.t("auto"),"Carefree","Dream Culture"][n]
    game.button(game.pond.t("music")+" · "+song+"   ›",choose.bind("track",tracks[(n+1)%3],game.list.get_child_count()))
    for k in ["dynamic","low","high"]:choice(k,"quality",k,k==p.quality)
    for k in ["mute","captions","left","large","contrast"]:choice(k,k,not p[k],p[k])
    choice("quiet","quiet",false,game.j.quiet)
    for k in ["music","ambience","steps","ui"]:
        choice(k,k,fmod(floor(p[k]*5)+1,6)/5.0,false," · "+str(roundi(p[k]*100))+"%")
    var keys=["Q","E","G","J","K","L"]
    choice("bind","bind",keys[(keys.find(p.bind)+1)%6],false," · "+p.bind)
    choice("restore","restore",false)
