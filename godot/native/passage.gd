extends Control
# The route is transient. It never crosses a door, records a visit by preview,
# or sets a player's coordinates directly.
var g
var route={}
var cursor=0
var stalled=0
var start_pos=null
var double=false
var expanded=true
var fold
var halt
var previous=[]

func install(game):
    g=game
    g.hud.add_child(self)
    position=Vector2(1043,159)
    size=Vector2(132,132)
    clip_contents=true
    mouse_default_cursor_shape=Control.CURSOR_POINTING_HAND
    gui_input.connect(func(e):
        if e is InputEventMouseButton and e.button_index==MOUSE_BUTTON_LEFT and e.pressed:
            g.show_page("map"))
    fold=g.lookout.control(g.hud,"−",Vector2(1142,157),37,collapse,false,35)
    halt=g.lookout.control(g.hud,"Stop",Vector2(1043,299),132,cancel,true,39)
    fold.hide()
    halt.hide()
    hide()

func collapse():
    expanded=not expanded
    previous=[]

func sync():
    var show_map=g.s.scene=="campus" and not g.world.closeup and not g.atelier.showing and not g.hide_hud
    visible=show_map and expanded
    fold.visible=show_map
    halt.visible=show_map and not route.is_empty()
    var state=[g.j.lang,expanded,round(g.s.x),round(g.s.y),snappedf(g.world.orbit.yaw,.03),g.j.marker,route.is_empty(),cursor]
    if state==previous:return
    previous=state
    fold.text="−" if expanded else "+"
    fold.tooltip_text=g.local(["收起或展开地图","Fold or expand map"])
    halt.text=g.local(["停止步行","Stop walk"])
    halt.position.y=299 if expanded else 204
    if visible:queue_redraw()

func _draw():
    if not g or not visible:return
    if not g.lookout.atlas_image:
        var img=Image.new()
        if img.load_png_from_buffer(g.world.asset("atlas.png"))!=OK:return
        g.lookout.atlas_image=ImageTexture.create_from_image(img)
    var screen=Rect2(Vector2.ZERO,size)
    var a=g.s.world(g.s.x,g.s.y)
    var center=Vector2(a.x,a.z)*2.+Vector2(850,560)
    draw_rect(screen,Color("0f4146"))
    draw_texture_rect_region(g.lookout.atlas_image,screen,Rect2(center-size,size*2.))
    var points=PackedVector2Array([size*.5])
    var path=route.points if route else g.trip.get("points",[]) if g.trip else []
    for i in range(cursor if route else 0,path.size()):
        var b=g.s.world(path[i].x,path[i].y)
        points.append(size*.5+Vector2(b.x-a.x,b.z-a.z))
    if points.size()>1:
        draw_polyline(points,Color("fff2cd"),6.,true)
        draw_polyline(points,Color("bc502f"),3.,true)
    draw_rect(Rect2(Vector2.ONE,size-Vector2.ONE*2.),Color("ffe8be"),false,2.)
    draw_set_transform(size*.5,-g.world.orbit.yaw)
    draw_circle(Vector2.ZERO,11.,Color.WHITE)
    draw_colored_polygon(PackedVector2Array([Vector2(0,-15),Vector2(-8,9),Vector2(0,5),Vector2(8,9)]),Color("0e4148"))

func cancel():
    if route:g.s.travel.stop()
    route={}
    cursor=0
    stalled=0
    start_pos=null

func walk(id):
    if g.s.scene!="campus" or g.lap.active or g.pond.room!="" or g.world.closeup or g.atelier.showing or g.s.travel.vertical!=0.:
        g.notice=g.text("shoreBusy")
        return
    if not g.graph:g.graph=preload("res://route.gd").new(g.data)
    var plan=g.graph.plan(g.s,id)
    if not plan or not plan.points:
        g.notice=g.f("none")
        return
    cancel()
    if id is String:g.mark(id)
    else:g.resume()
    g.s.travel.stop()
    g.world.sitting=false
    route=plan

func tick():
    var s=g.s
    while cursor<route.points.size():
        var origin=Vector2(s.x,s.y)
        var delta=route.points[cursor]-origin
        if delta.length()<.018:
            cursor+=1
            continue
        var speed=minf(g.data.meterScale*3.65,delta.length()*g.data.motion.hz)
        var vec=delta.normalized()
        s.travel.vx=vec.x*speed/g.data.meterScale
        s.travel.vz=vec.y*speed/g.data.meterScale
        s.step(vec.x,vec.y,false,speed,true,true)
        s.travel.floor_height=s.travel.platform(s.x,s.y,s.scene)
        s.travel.height=s.travel.floor_height
        s.travel.cooldown=maxi(0,s.travel.cooldown-1)
        s.travel.land=maxi(0,s.travel.land-1)
        stalled=stalled+1 if origin.distance_to(Vector2(s.x,s.y))<.0001 else 0
        if stalled<5:return
        cancel()
        g.notice=g.local(["前方有阻挡，已停下","Path interrupted · stopped"])
        return
    cancel()
    g.notice=g.local(["已到达 · 自由探索","Arrived · explore freely"])

func begin(e):
    if e is InputEventMouseButton and e.button_index==MOUSE_BUTTON_LEFT and e.pressed and e.device!=InputEvent.DEVICE_ID_EMULATION:
        start_pos=e.position
        double=e.double_click
    if e is InputEventScreenTouch and e.pressed:
        start_pos=e.position if e.index==0 else null
        double=e.double_tap

func release(e):
    if start_pos==null:return
    if e is InputEventMouse and e.device==InputEvent.DEVICE_ID_EMULATION:return
    if e is InputEventMouseMotion or e is InputEventScreenDrag:
        if start_pos.distance_to(e.position)>6:start_pos=null
    elif (e is InputEventMouseButton and e.button_index==MOUSE_BUTTON_LEFT or e is InputEventScreenTouch) and not e.pressed:
        if start_pos.distance_to(e.position)<=6 and not (e is InputEventScreenTouch and e.canceled):
            pick(e.position,double)
        start_pos=null

func pick(pos,twice=false):
    if g.s.scene!="campus" or g.lap.active or g.pond.room!="" or g.world.closeup or g.panel.visible:return
    var cam=g.world.camera
    var hit=address(g.data,cam.project_ray_origin(pos),cam.project_ray_normal(pos))
    if hit.has("place"):
        if g.lookout.showing:g.lookout.leave()
        g.show_page(hit.place)
    elif hit.has("water"):
        if not g.j.quiet:g.world.touch33=Vector4(hit.x,hit.z,0.,1. if hit.jet else 0.)
    elif twice and hit and not g.lookout.showing and g.s.clear(hit.x,hit.y):walk(hit)

static func address(data,o,v):
    var limit=(.14-o.y)/v.y if v.y<-.00001 else INF
    var ground=limit
    var place=""
    for p in data.plans:
        var tr=p.transform
        var x=(o.x-tr[0])/tr[2]
        var y=(tr[1]-o.z)/tr[2]
        var u=v.x/tr[2]
        var w=-v.z/tr[2]
        var roof=(p.height-o.y)/v.y if absf(v.y)>1e-6 else INF
        var rx=x+u*roof
        var ry=y+w*roof
        var inside=false
        for ring in p.rings:
            var a=ring[-1][0]
            var b=ring[-1][1]
            for point in ring:
                var c=point[0]
                var d=point[1]
                var dx=c-a
                var dy=d-b
                var den=u*dy-w*dx
                if absf(den)>1e-9:
                    var t=((a-x)*dy-(b-y)*dx)/den
                    var edge=((a-x)*w-(b-y)*u)/den
                    var h=o.y+t*v.y
                    if t>.01 and t<limit and edge>=0 and edge<=1 and h>=0 and h<=p.height:
                        place=p.place
                        limit=t
                if (b>ry)!=(d>ry) and rx<a+(ry-b)*dx/dy:inside=not inside
                a=c
                b=d
        if inside and roof>.01 and roof<limit:
            limit=roof
            place=p.place
    if place:return {"place":place}
    if not (ground>0 and ground<1600):return {}
    var px=o.x+ground*v.x
    var pz=o.z+ground*v.z
    var water=false
    for edge in data.banks.get(str(floori(pz+.5)),[]):
        if px>=edge-.5:water=not water
    var jet=px>=364 and px<=380 and pz>=-4.2 and pz<=3.5
    if jet or water:return {"water":true,"x":px,"z":pz,"jet":jet}
    var a=data.anchor
    return {"kind":"LANDMARK","scene":"campus","x":a[0]+(px-a[2])*data.meterScale,"y":a[1]+(pz-a[3])*data.meterScale}
