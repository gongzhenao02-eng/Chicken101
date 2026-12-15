extends RefCounted

# Only the active process owns a login cookie. No browser token or URI exchange.
var game
var user={}
var account={}
var cookie=""
var epoch=0
var busy=false
var csrf=""
var checks=[]
var batch={}
var response={}
var checked={}
var queue_file=""
var secret=""
var session_time=0
var desktop=true

func _init(app):
    game=app

func t(k):
    return game.language.message("mine."+k)

func uuid():
    var raw=Crypto.new().generate_random_bytes(16)
    raw[6]=(raw[6]&15)|64
    raw[8]=(raw[8]&63)|128
    var h=raw.hex_encode()
    return h.left(8)+"-"+h.substr(8,4)+"-"+h.substr(12,4)+"-"+h.substr(16,4)+"-"+h.substr(20,12)

func field(key,password=false):
    var e=LineEdit.new()
    e.placeholder_text=t(key)
    e.secret=password
    e.custom_minimum_size.y=46
    e.max_length=72 if password else 42
    game.list.add_child(e)
    return e

func button(key,fn):
    return game.button(t(key),fn)

func fail():
    if game.present=="mine":game.line(t("failed"))

func switch_player(u,proof):
    game.save()
    user=u
    secret=proof
    game.store.owner=user.get("id","guest")
    game.store.blocked=false
    var journal=game.store.restore(game.s)
    game.j.clear()
    game.j.merge(journal)
    game.j.lang=game.language.lang
    game.apply()
    game.error="error" if game.store.blocked else ""
    game.history.clear()
    game.fields.clear()
    game.near=""
    game.origin_event={}
    game.changed_event={}
    game.trip_key=""
    batch={}
    checked={}
    response={}
    queue_file=""
    game.show_page("mine")

func open_player(name_edit,password,create):
    var nick=name_edit.text.strip_edges()
    if not nick or password.text.length()<10:
        fail()
        return
    var path="user://local-"+nick.sha256_text()+".json"
    if FileAccess.file_exists(path)==create:
        fail()
        return
    var u={"id":uuid(),"name":nick} if create else game.store.read(path)
    if not u is Dictionary or u.get("name")!=nick or not u.has("id"):
        fail()
        return
    var proof=u.id+password.text
    password.clear()
    for i in range(60000):proof=proof.sha256_text()
    if create:
        u.check=proof.sha256_text()
        var file=FileAccess.open(path,FileAccess.WRITE)
        if not file:
            fail()
            return
        file.store_string(JSON.stringify(u))
        file.close()
    if u.get("check")!=proof.sha256_text():
        fail()
        return
    switch_player(u,proof)

func clear_session():
    epoch+=1
    cookie=""
    csrf=""
    account={}
    checked={}
    batch={}
    response={}
    queue_file=""
    game.fields.clear()

func request(path,body=null,method=HTTPClient.METHOD_GET):
    var stamp=epoch
    var req=HTTPRequest.new()
    req.max_redirects=0
    req.timeout=6
    game.add_child(req)
    var headers=PackedStringArray(["X-Campus-Client: Godot","Cache-Control: no-store"])
    if cookie:headers.append("Cookie: "+cookie)
    if method!=HTTPClient.METHOD_GET:
        headers.append("X-CSRF-TOKEN: "+csrf)
        headers.append("Content-Type: "+("application/x-www-form-urlencoded" if body is String else "application/json"))
    var payload="" if body==null else (body if body is String else JSON.stringify(body))
    var ret=[]
    if req.request(game.endpoint+path,headers,method,payload)==OK:ret=await req.request_completed
    req.queue_free()
    if stamp!=epoch or not ret:return null
    for h in ret[2]:
        if h.to_lower().begins_with("set-cookie: jsessionid="):
            cookie=h.substr(12).strip_edges().get_slice(";",0)
    if ret[1]==401:
        clear_session()
        return null
    if ret[1]<200 or ret[1]>=300:return null
    var result=JSON.parse_string(ret[3].get_string_from_utf8()) if ret[3].size() else {}
    if path=="/api/me" and result is Dictionary:csrf=result.csrf
    return result

func login(name_input,password):
    if busy:return
    busy=true
    var form="username="+name_input.text.uri_encode()+"&password="+password.text.uri_encode()
    password.clear()
    clear_session()
    var token=await request("/api/me")
    if token!=null and await request("/login",form,HTTPClient.METHOD_POST)!=null:
        var info=await request("/api/me")
        if info and info.id:
            account=info
            session_time=Time.get_ticks_msec()
    busy=false
    if game.present=="mine":
        if account:game.show_page("mine",true)
        else:fail()

func logout():
    request_logout()
    clear_session()
    switch_player({},"")

func request_logout():
    await request("/logout",{},HTTPClient.METHOD_POST)

func leave():
    epoch+=1
    checks.clear()
    response={}
    batch={}
    checked={}
    busy=false

func draw():
    var stamp=epoch
    var icon=game.button(t("device")+"   ·   "+user.get("name",t("guest")),game.show_page.bind("choose"))
    icon.icon=game.world.avatars[game.j.avatar]
    icon.expand_icon=true
    game.line(t("failed" if game.store.blocked else "ready"))
    if user:
        button("lock",func():switch_player({},""))
    else:
        game.line(t("private"))
        var n=field("nickname")
        var p=field("password",true)
        button("create",open_player.bind(n,p,true))
        button("unlock",open_player.bind(n,p,false))
    game.line(t("online"),23)
    if not account:
        var n=field("user")
        var p=field("pass",true)
        button("login",login.bind(n,p))
        return
    var info=await request("/api/player")
    if stamp!=epoch or game.present!="mine":return
    if not info or info.account!=account.id:
        game.line(t("offline"))
        button("logout",logout)
        return
    game.line(account.profile.nickname+" · #"+str(int(account.id)))
    button("public",public_profile)
    button("open",func():OS.shell_open(game.endpoint+"/#settings"))
    button("logout",logout)
    game.line(t("sessions")+" · "+str(info.sessions.size()))
    button("other",send.bind("other-sessions",{}))
    if not user:return
    var link={"player":user.id,"target":int(info.account),"proof":secret}
    if not info.bindings.any(func(v):return v.player==user.id):
        button("bind",send.bind("bind",link))
        return
    queue_file="user://pending-"+user.id+"-"+str(int(info.account))+".json"
    game.line(user.name+" → "+account.profile.nickname,22)
    game.line(t("note"))
    checks.clear()
    for kind in ["marks","plans","progress"]:
        game.line(t(kind),20)
        var rows=game.j.saved if kind=="marks" else (game.j.plans if kind=="plans" else game.j.seen)
        for k in rows:
            if kind=="plans":
                if not k.begins_with("✉ "):
                    var h=(user.id+k.trim_prefix("✓ ")).sha256_text()
                    option("plan:"+h.left(8)+"-"+h.substr(8,4)+"-"+h.substr(12,4)+"-"+h.substr(16,4)+"-"+h.substr(20,12),k,k.left(240))
            elif game.data.targets[k].kind in ["RESOURCE","GATE","PLACE","NPC","CLUB","POINT"]:
                option(("mark:" if kind=="marks" else "seen:")+k,game.title(k),"")
    button("preview",preview.bind(info,false))
    if FileAccess.file_exists(queue_file):button("resume",preview.bind(info,true))
    button("cancel",cancel)
    for item in info.batches:
        if not item.undone and item.player==user.id:
            var b=button("undo",send.bind("undo",{"target":int(account.id),"batch":item.batch}))
            b.text+=" · "+item.batch.left(8)
    button("unlink",send.bind("unlink",{"target":int(account.id),"player":user.id}))

func public_profile():
    var profile=await request("/api/accounts/"+str(int(account.id)))
    if profile and game.present=="mine":game.line(profile.nickname+"  "+profile.bio)

func option(key,label,value):
    var box=CheckBox.new()
    box.text=label
    box.clip_text=true
    box.custom_minimum_size.y=46
    game.list.add_child(box)
    checks.append([box,{"key":key,"value":value,"choice":"keep"}])

func cancel():
    if queue_file:DirAccess.remove_absolute(queue_file)
    game.show_page("mine",true)

func persist_batch():
    var file=FileAccess.open(queue_file,FileAccess.WRITE)
    if not file:return false
    file.store_string(JSON.stringify(batch))
    file.close()
    return true

func preview(info,retry):
    if busy:return
    if retry:
        var old=game.store.read(queue_file)
        if not old is Dictionary or old.player!=user.id or old.target!=account.id:
            fail()
            return
        batch=old
    else:
        var items=[]
        for row in checks:
            if row[0].button_pressed:items.append(row[1])
        if not items:
            fail()
            return
        batch={"target":int(account.id),"player":user.id,"sourceVersion":2,"revision":int(info.revision),"batch":uuid(),"items":items}
    await send("preview",batch)

func send(path,body):
    if busy:return
    if path in ["preview","apply"]:
        if not persist_batch():
            fail()
            return
        body=body.duplicate(true)
        body.proof=secret
    busy=true
    var stamp=epoch
    var result=await request("/api/player/"+path,body,HTTPClient.METHOD_POST)
    busy=false
    if stamp!=epoch or game.present!="mine":return
    if result==null:
        game.line(t("pending" if path in ["preview","apply"] else "failed"))
        return
    if path=="preview" and not result.get("replayed"):
        for child in game.list.get_children():
            game.list.remove_child(child)
            child.queue_free()
        game.line(user.name+" → "+account.profile.nickname,22)
        for i in range(result.items.size()):
            var x=result.items[i]
            var item=batch.items[i]
            game.line(t(x.status)+" · "+(item.value if item.value else game.title(item.key.substr(5)))+"  "+x.online)
            if x.status=="conflict":
                var select=OptionButton.new()
                for k in ["keep","replace","both"]:select.add_item(t(k))
                select.selected=["keep","replace","both"].find(item.choice)
                select.item_selected.connect(func(index):item.choice=["keep","replace","both"][index])
                game.list.add_child(select)
        button("confirm",send.bind("apply",batch))
        button("cancel",cancel)
        return
    if path in ["apply","unlink","preview"] and queue_file:DirAccess.remove_absolute(queue_file)
    game.show_page("mine",true)
