extends RefCounted
var game
var socket
var room=""
var epoch=""
var seq=0
var wave=false
var point=""
var pending=[]
var generation=0
var elapsed=0.0
var last=0
var blur=0.0
var synced=0

func _init(g):
    game=g

func t(k):
    return game.language.message("pond."+k)

func leave(notify=false):
    generation+=1
    if socket:socket.close()
    socket=null
    pending.clear()
    seq=0
    wave=false
    room=""
    epoch=""
    point=""
    elapsed=0.0
    if game.s:
        game.s.peers.clear()
        game.s.travel.reset()
    if notify:game.notice=t("lost")

func join(channel,code):
    leave()
    var token=generation
    var params={"worldRevision":game.data.contentRevision,"protocolVersion":1,"channel":channel,"invite":code}
    var result=await game.identity.request("/api/pond/ticket",params,HTTPClient.METHOD_POST)
    if token!=generation:return
    if not result:
        game.line(t("unavailable"))
        return
    var url=game.endpoint
    if not (url.begins_with("https://") or url.begins_with("http://127.0.0.1:")):
        game.line(t("unavailable"))
        return
    room=result.roomId
    var ws=WebSocketPeer.new()
    socket=ws
    ws.handshake_headers=PackedStringArray(["Origin: "+url])
    if ws.connect_to_url(url.replace("https://","wss://").replace("http://","ws://")+"/api/pond/ws")!=OK:
        leave(true)
        return
    last=Time.get_ticks_msec()
    while socket==ws and ws.get_ready_state()==WebSocketPeer.STATE_CONNECTING:
        ws.poll()
        await game.get_tree().process_frame
    if socket==ws and ws.get_ready_state()==WebSocketPeer.STATE_OPEN:
        ws.send_text(JSON.stringify({"ticket":result.ticket}))

func predict(f):
    for n in range(3):
        if game.s.travel.tick(game.s,f.x,f.y,f.run,f.act if n==0 else 0,f.stroll,true):break

func snapshot(m):
    if not epoch:
        if m.get("worldRevision")!=game.data.contentRevision or m.get("protocolVersion")!=1 or m.get("roomId")!=room:
            leave(true)
            return
        epoch=m.epoch
        game.resume()
        game.notice=t("live")
    if epoch!=m.epoch:return
    synced+=1
    last=Time.get_ticks_msec()
    var s=game.s
    var was=s.scene
    s.scene=m.self.sceneId
    s.x=m.self.x
    s.y=m.self.y
    s.lock=m.self.lock
    if s.scene=="campus":s.last=""
    elif m.self.lastDoor:s.last=m.self.lastDoor
    s.travel.restore(m.self.travel)
    pending=pending.filter(func(f):return f.seq>m.seq)
    for f in pending:predict(f)
    if was!=s.scene:game.on_arrival()
    for id in m.gone:s.peers.erase(id)
    for p in m.upsert:
        var old=s.peers.get(p.id,{})
        if old.get("sceneId")!=p.sceneId:old={}
        p.yaw=old.get("yaw",0.)
        p.lift=old.get("lift",p.travel[2])
        p.a=old.get("a",p.x)
        p.b=old.get("b",p.y)
        s.peers[p.id]=p

func tick(dt,x,y,run,halt=false):
    if not socket:return false
    blur=0.0 if game.active else blur+dt
    socket.poll()
    if not game.identity.account or blur>2.2 or Time.get_ticks_msec()-last>4000 or pending.size()>38 or socket.get_ready_state()==WebSocketPeer.STATE_CLOSED:
        leave(true)
        return false
    while socket and socket.get_available_packet_count():
        var m=JSON.parse_string(socket.get_packet().get_string_from_utf8())
        if m is Dictionary:snapshot(m)
    if not epoch:return false
    for p in game.s.peers.values():
        var v=Vector2(p.x-p.a,p.y-p.b)
        p.lift+=(p.travel[2]-p.lift)*(1-exp(-dt/.06))
        p.walk=v.length()>.15
        if p.walk:p.yaw=atan2(v.x,v.y)
        p.a+=v.x*(1-exp(-dt/.12))
        p.b+=v.y*(1-exp(-dt/.12))
    elapsed+=dt
    while elapsed>=.04999:
        elapsed-=.05
        seq+=1
        var f={"act":4 if halt else game.s.travel.take(),"epoch":epoch,"seq":seq,"x":x,"y":y,"run":run,"stroll":game.s.stroll,"wave":wave,"point":point}
        wave=false
        point=""
        socket.send_text(JSON.stringify(f))
        pending.append(f)
        var scene=game.s.scene
        predict(f)
        if scene!=game.s.scene:
            game.on_arrival()
            elapsed=0.
            break
    return true

func menu():
    game.line(t("privacy"))
    if epoch:
        game.line(t("invite")+" · "+room)
        game.button(t("wave"),func():wave=true;game.resume())
        if game.data.targets.has(game.j.marker) and game.data.targets[game.j.marker].kind in ["PLACE","POINT","DOOR"]:
            game.button(t("share"),func():point=game.j.marker;game.resume())
        for p in game.s.peers.values():
            if p.point:game.button(t("go")+" · "+game.title(p.point),game.show_page.bind(p.point))
        game.button(("✓ " if game.s.hide_peers else "")+t("hide"),func():game.s.hide_peers=not game.s.hide_peers;game.show_page("pond",true))
        game.button(t("leave"),func():leave();game.resume())
        game.button(t("block"),func():OS.shell_open(game.endpoint+"/#reports"))
        return
    if not game.identity.account:
        game.button(t("unavailable"),game.show_page.bind("mine"))
        return
    var rooms=await game.identity.request("/api/rooms")
    if game.present!="pond" or not rooms is Array:return
    var seen=[]
    for r in rooms:
        if r.joined and r.channel_id not in seen:
            seen.append(r.channel_id)
            game.button(t("create")+" · "+r.channel_name,join.bind(int(r.channel_id),""))
    var code=LineEdit.new()
    code.placeholder_text=t("invite")
    code.accessibility_name=t("invite")
    code.max_length=12
    code.custom_minimum_size.y=46
    game.list.add_child(code)
    game.button(t("join"),func():
        if code.text.strip_edges():join(0,code.text.strip_edges()))
