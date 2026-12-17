extends Node3D
const Elements=preload("res://elements.gd")
var s
var j
var stage
var furniture=Node3D.new()
var camera=Camera3D.new()
var orbit=preload("res://orbit.gd").new()
var sun=DirectionalLight3D.new()
var fill=DirectionalLight3D.new()
var env=Environment.new()
var dome:MeshInstance3D
var daylight=ShaderMaterial.new()
var actor=preload("res://cast.gd").new()
var flowers=preload("res://iris.gd").new()
var closeup=false
var portrait_zoom=1.0
var portrait_backdrop=true
var garden:MeshInstance3D
var garden_ratio=0.0
var avatars={}
var active=""
var light=""
var focus=Vector3.ZERO
var pull=0.
var distance=5.35
var elapsed=0.0
var sitting=false
var model_count=0
var pools=[]
var finishes=preload("res://surface.gd").new()
var windows=[]
var phase=0.0
var rainfall=0.0
var locator:MeshInstance3D
var aura=MeshInstance3D.new()
var sight=null
var touch33=Vector4(0.,0.,100.,0.)
var shore_nodes=[]
var retired=0
var facade_details=[]
var range_mode=-1

# Godot applies these static ranges in its own frustum traversal. The
# overhead camera sits 500 m away, so only use them with the walking lens.
func register_detail(node):
    var label=String(node.name).to_lower().replace("_"," ")
    for band in s.data.get("detailBands",[]):
        for phrase in band[1]:
            if label.contains(phrase):
                var radius=(node.global_basis.get_scale()*node.get_aabb().size).length()*.5
                facade_details.append([node,radius,band[0]])
                return

func detail_range(tier):
    if range_mode==tier:return
    range_mode=tier
    for entry in facade_details:
        entry[0].visibility_range_end_margin=5. if tier else 0.
        entry[0].visibility_range_end=entry[1]+entry[2]*(.76 if tier==2 else 1.) if tier else 0.

# Import this optional layer separately. A failed import leaves the base
# pavilion intact, including when the client is running an older pack.
func add_shore():
    if not s.data.has("shore"):return
    var raw=asset("shore.bin").decompress(int(s.data.shore.raw),FileAccess.COMPRESSION_GZIP)
    if raw.size()!=int(s.data.shore.raw):return
    var doc=GLTFDocument.new()
    var extra=GLTFState.new()
    if doc.append_from_buffer(raw,"",extra)!=OK:return
    var root=doc.generate_scene(extra)
    if not root:return
    var replacements=[]
    for node in stage.find_children("*","MeshInstance3D",true,false):
        if str(node.name).replace("_"," ") in s.data.shore.replace:
            replacements.append(node)
    if replacements.size()!=s.data.shore.replace.size():
        root.free()
        push_warning("Pavilion names did not match. Retaining campus shell.")
        return
    for o in replacements:o.visible=false
    retired=replacements.size()
    stage.add_child(root)
    for node in root.find_children("*","MeshInstance3D",true,false):
        var box=node.get_aabb()
        var name32=str(node.name)
        if name32=="Canopy":
            var eave=ShaderMaterial.new()
            eave.shader=preload("res://eave.gdshader")
            node.material_override=eave
        if name32=="PavilionGlass" or name32=="Spray":
            var mat=ShaderMaterial.new()
            mat.shader=preload("res://glass.gdshader") if name32=="PavilionGlass" else preload("res://jet.gdshader")
            node.material_override=mat
            node.extra_cull_margin=3.
        if name32=="Pool":node.material_override=finishes.material(21,null,null,[21,0.,0.,0.,.2,.3,.4])
        if name32.begins_with("Lotus_"):
            node.visible=false
        var limit=135.
        if name32 in ["Canopy","PavilionGlass","Zinc"]:limit=1000.
        elif name32.begins_with("Lotus") or name32.begins_with("Marigold") or name32=="Seams":limit=58.
        shore_nodes.append([node,box.get_center(),box.size.length()*.5,limit])
    print("Shore groups ",shore_nodes.size()," retired ",retired)

func shore_cull(eye):
    var quality=.64 if s.prefs.get("quality")=="low" else 1.
    for row in shore_nodes:
        if str(row[0].name).begins_with("Lotus_"):continue
        var delta=eye-row[1]
        row[0].visible=delta.length_squared()<pow(row[2]+row[3]*quality,2)

func landscape(state):
    var lookup=finishes.templates.duplicate()
    for mat in state.get_materials():
        if not mat is StandardMaterial3D:continue
        var key=mat.resource_name.to_lower()
        if key.contains("glass 1") or key.contains("glass 3") or key.contains("pavilion glass"):
            windows.append(mat)
        if mat in lookup and (key.ends_with("water") or key.ends_with("pool surface")):
            pools.append(lookup[mat])
    for n in stage.find_children("*","MeshInstance3D",true,false):
        if not String(n.name).begins_with("instance_"):register_detail(n)
        for i in n.mesh.get_surface_count():
            var material=n.mesh.surface_get_material(i)
            if material and material.resource_name.to_lower().begins_with("canopy"):
                n.visible=false
                break
            if material in lookup:n.set_surface_override_material(i,lookup[material])
    print("Landscape pools ",pools.size()," window groups ",windows.size())

func setup(sim,journal):
    s=sim
    j=journal
    var doc=GLTFDocument.new()
    var state=GLTFState.new()
    if doc.append_from_buffer(FileAccess.get_file_as_bytes("res://campus.bin"),"",state)!=OK:
        return false
    stage=doc.generate_scene(state)
    if not stage:
        return false
    add_child(stage)
    if not finishes.init(s.data,asset,state):return false
    paving_overrides(state)
    landscape(state)
    model_count=stage.find_children("*","MeshInstance3D",true,false).size()
    add_shore()
    print("Campus ",model_count," mesh nodes, ",state.get_materials().size()," materials")
    add_child(camera)
    locator=MeshInstance3D.new()
    locator.mesh=QuadMesh.new()
    locator.mesh.material=ShaderMaterial.new()
    locator.mesh.material.shader=preload("res://locator.gdshader")
    locator.mesh.material.render_priority=120
    locator.cast_shadow=GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
    add_child(locator)
    add_child(sun)
    add_child(fill)
    sun.layers=3
    fill.layers=3
    add_child(furniture)
    sun.rotation_degrees=Vector3(-52,-32,0)
    fill.rotation_degrees=Vector3(-38,142,0)
    camera.projection=Camera3D.PROJECTION_ORTHOGONAL
    camera.far=1500
    camera.current=true
    var atmosphere=WorldEnvironment.new()
    atmosphere.environment=env
    env.background_mode=Environment.BG_COLOR
    env.ambient_light_source=Environment.AMBIENT_SOURCE_COLOR
    env.tonemap_mode=Environment.TONE_MAPPER_FILMIC
    add_child(atmosphere)
    daylight.shader=preload("res://horizon.gdshader")
    daylight.set_shader_parameter("vapour28",finishes.vapour)
    dome=MeshInstance3D.new()
    dome.mesh=SphereMesh.new()
    dome.mesh.radius=336.
    dome.mesh.height=672.
    dome.mesh.radial_segments=24
    dome.mesh.rings=12
    dome.mesh.material=daylight
    dome.cast_shadow=GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
    add_child(dome)
    var halo=QuadMesh.new()
    halo.size=Vector2(2.6,2.6)
    var halo_mat=ShaderMaterial.new()
    halo_mat.shader=preload("res://aura.gdshader")
    halo.material=halo_mat
    aura.mesh=halo
    aura.rotation_degrees.x=-90
    aura.cast_shadow=GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
    add_child(aura)
    garden=MeshInstance3D.new()
    camera.add_child(garden)
    var painted=Image.new()
    if painted.load_png_from_buffer(asset("magnolia.png"))==OK:
        garden_ratio=float(painted.get_width())/painted.get_height()
        painted.generate_mipmaps()
        var material=StandardMaterial3D.new()
        material.shading_mode=BaseMaterial3D.SHADING_MODE_UNSHADED
        material.albedo_texture=ImageTexture.create_from_image(painted)
        garden.mesh=QuadMesh.new()
        garden.mesh.material=material
        garden.layers=2
        garden.cast_shadow=GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
    for id in s.data.avatars:
        var img=Image.new()
        if img.load_png_from_buffer(asset(id+".png"))!=OK:
            return false
        avatars[id]=ImageTexture.create_from_image(img)
    if not actor.load_cast(s.data.cast,asset):return false
    add_child(actor)
    add_child(flowers)
    if not flowers.init(s.data,asset("iris.bin"),finishes.grain,finishes.texture_field(asset("branches.png"))):return false
    # The adaptive resolution controller supersamples the whole 3D surface
    # on fast hardware. Avoid also multisampling its depth and colour buffers.
    get_viewport().msaa_3d=Viewport.MSAA_DISABLED
    draw_world(0,false)
    return true

func furnish():
    for node in furniture.get_children():
        node.queue_free()
    var boxes=s.data.scenes[s.scene].boxes
    for hex in boxes:
        var cube=BoxMesh.new()
        cube.material=finishes.furnishing(hex,active!="campus")
        var batch=MultiMesh.new()
        batch.transform_format=MultiMesh.TRANSFORM_3D
        batch.mesh=cube
        batch.instance_count=boxes[hex].size()
        for i in range(batch.instance_count):
            var b=boxes[hex][i]
            batch.set_instance_transform(i,Transform3D(Basis.from_scale(Vector3(b[3],b[4],b[5])),Vector3(b[0],b[1],b[2])))
        var node=MultiMeshInstance3D.new()
        node.multimesh=batch
        furniture.add_child(node)

# Render only the local character, its shadow and the fixed illustration.
func studio_layers(enabled):
    camera.cull_mask=2 if enabled else 1
    garden.visible=enabled
    if not enabled:return
    var size=get_viewport().get_visible_rect().size
    var height=maxf(camera.size,camera.size*size.x/size.y/garden_ratio)
    garden.scale=Vector3(height*garden_ratio,height,1)
    garden.position=Vector3(0,(height-camera.size)*.5,-503)

func draw_world(dt,moving):
    var pos=s.world(s.x,s.y)
    var changed=active!=s.scene
    if changed:
        active=s.scene
        stage.visible=active=="campus"
        furnish()
        focus=pos
    var d=s.data.pond
    var mode=s.prefs.get("mode","legacy")
    if mode=="legacy":mode=d.legacy[int(j.sky)]
    if mode=="auto":mode=d.hours[(Time.get_time_dict_from_system(true).hour+8)%24]
    var studio=closeup and portrait_backdrop and garden_ratio>0
    if sight and sight.light:mode=sight.light
    if studio:mode="neutral"
    if light!=mode:
        light=mode
        for pigment in [actor.ink,actor.local_ink]:
            pigment.set_shader_parameter("fill",.47 if mode=="night" else .196)
        for mat in windows:
            mat.emission_enabled=mode=="night"
            mat.emission=Color("885932") if mode=="night" else Color.BLACK
        var theme=d.modes[mode]
        sun.rotation_degrees=Vector3(-52,-32,0) if mode=="neutral" else Vector3(-rad_to_deg(atan2(180.0,Vector2(theme[3],theme[4]).length())),rad_to_deg(atan2(theme[3],theme[4])),0)
        env.background_color=Color(theme[0])
        var top=Color(theme[5])
        var low=Color(theme[6])
        daylight.set_shader_parameter("zenith",Vector3(top.r,top.g,top.b))
        daylight.set_shader_parameter("horizon",Vector3(low.r,low.g,low.b))
        daylight.set_shader_parameter("sun_axis",Vector3(theme[3],68.,theme[4]))
        env.ambient_light_color=Color(theme[0])
        env.ambient_light_energy=theme[2]*.93
        sun.light_color=Color(theme[1])
        sun.light_energy=theme[2]*1.1
        fill.light_color=Color("8198e7") if mode=="night" else Color("ffb886") if mode=="gold" else Color("9ad8c6")
        fill.light_energy=.31 if mode=="night" else .22
    if not j.quiet:phase+=minf(dt,.08)
    var air=Elements.resolve_air(d,s.prefs,mode,phase,Time.get_unix_time_from_system(),active!="campus" or closeup,get_viewport().scaling_3d_scale<.8,j.quiet)
    if sight and sight.get("season",-1)>=0:air.season=sight.season
    sun.rotation=Vector3(-atan2(air.sun.y,Vector2(air.sun.x,air.sun.z).length()),atan2(air.sun.x,air.sun.z),0.)
    sun.light_energy=d.modes[mode][2]*1.1*(1.-.61*air.sky.x)
    touch33.z=minf(touch33.z+dt,100.)
    RenderingServer.global_shader_parameter_set("touch33",touch33)
    elapsed+=dt
    var cat_show=actor.spec.catClips.has(actor.demo)
    var portrait_height=(.92+.85*(1.-1./portrait_zoom))*actor.spec.people[j.avatar].get("heightScale",1.0)
    var board33=sight!=null and sight.get("overview",false)
    var third=not closeup and not board33 and (j.view==4 or sight!=null)
    var swapped=third!=(camera.projection==Camera3D.PROJECTION_PERSPECTIVE)
    var travel=s.travel
    var speed=Vector2(travel.vx,travel.vz).length()
    var rush=0. if j.quiet else clampf((speed-1.45)/2.1,0.,1.18)
    pull=lerpf(pull,rush,1. if j.quiet or swapped else 1.-exp(-dt*5))
    var aim_height=(1.42 if third else (0. if j.view==1 else 1.18))+travel.height*.33
    var target=pos+Vector3.UP*((.45 if cat_show else portrait_height) if closeup else aim_height)
    target.y+=actor.ground(pos.x,pos.z)
    focus=target if j.quiet or closeup or swapped or changed else focus.lerp(target,1-exp(-dt*(52 if speed>10 else 16)))
    if third:
        focus.x=lerpf(focus.x,target.x,.26)
        focus.z=lerpf(focus.z,target.z,.26)
    var angle=.14 if closeup else orbit.elevation(int(j.view))
    var yaw=0. if closeup else orbit.yaw
    var heights=[11.8 if s.stroll else 42.,84.0,38.0,11.6] if stage.visible else [11.6 if s.stroll else 32.,52.0,26.0,11.0]
    var aim=focus
    var reach=500.
    var span=0.
    var snap=j.quiet or dt==0 or changed or closeup or swapped
    if sight:
        aim=sight.aim
        yaw=sight.yaw
        angle=sight.angle
        reach=sight.reach
        if board33:
            span=sight.span
            camera.set_orthogonal(span,.05,2400)
        else:
            camera.set_perspective(sight.fov,.1,360.)
            span=2.*reach*tan(deg_to_rad(camera.fov)*.5)
    elif third:
        var wanted=clampf((5.35+pull*1.26)/pow(j.zoom,.72),3.55,10.)
        var limit=orbit.boom(s,wanted,angle)
        distance=limit if snap else minf(limit,lerpf(distance,limit,1.-exp(-dt*6.)))
        reach=distance
        aim.y-=.36*clampf((5.2-distance)/1.72,0.,1.)
        camera.set_perspective(48.+pull*3.4,.09,360.)
        span=2.*distance*tan(deg_to_rad(camera.fov)*.5)
    else:
        if swapped or camera.size>100.:camera.set_orthogonal(11.8,.05,1500)
        var lens=(1.7 if cat_show else 2.24/portrait_zoom) if closeup else maxf(4.96,heights[int(j.view)]*(1. if j.view==1 else 1.+.09*pull)/j.zoom)
        camera.size=lens if snap or absf(camera.size-lens)<.002 else lerpf(camera.size,lens,1-exp(-dt*12))
        span=camera.size
    var visible_size=get_viewport().get_visible_rect().size
    var quality=s.prefs.get("quality","dynamic")
    detail_range((2 if quality=="low" else 1) if third and not sight and quality!="high" else 0)
    if not studio:flowers.scan(s,aim,span*.5*visible_size.x/visible_size.y,span*.5,angle,dt,mode,j.quiet or closeup,yaw,aim if sight else target,reach if third else 0.,air,sight!=null)
    actor.walk_mode=s.stroll
    actor.run_mode=s.running
    camera.position=aim+Vector3(sin(yaw)*cos(angle),sin(angle),cos(yaw)*cos(angle))*reach
    camera.look_at(aim)
    if stage.visible:shore_cull(camera.position if third else aim)
    actor.update(s,j,pos,dt,moving,sitting,visible_size.y*1.92*maxf(.4,cos(angle))/span,air,mode,flowers.groups,camera,closeup)
    if sight and actor.people.has(j.avatar):actor.people[j.avatar].pivot.visible=false
    aura.visible=stage.visible and not closeup and not sight
    aura.position=Vector3(pos.x,actor.ground(pos.x,pos.z)+travel.floor_height+.047,pos.z)
    var impact=.38*sin(PI*travel.land/travel.config.landTicks)+.22*sin(PI*travel.dash/travel.config.dashTicks)
    aura.scale=Vector3.ONE*(1. if j.quiet else 1.+impact)
    aura.rotation.y=elapsed*.12
    aura.mesh.material.set_shader_parameter("phase",elapsed)
    draw_thresholds(dt)
    thresholds.visible=not sight
    if trail:trail.visible=not sight
    if actor.dressing and closeup:
        camera.position+=camera.basis.x*span*actor.panel_shift/visible_size.y
    dome.visible=third and stage.visible
    if dome.visible:dome.position=camera.position
    var base=Vector3(pos.x,actor.ground(pos.x,pos.z),pos.z)
    if not closeup:base.y+=travel.height
    rainfall=air.sky.y
    Elements.update(air,camera,actor,travel,moving)
    finishes.update(Vector3(0,-1000,0) if sight else base,mode,span,studio)
    var units=span/visible_size.y
    locator.visible=not closeup and not third and units>1./32.
    if locator.visible:
        locator.basis=camera.basis.scaled(Vector3.ONE*32.*units)
        locator.position=base+Vector3.UP*1.96+camera.basis.y*14.*units
    studio_layers(studio)

func asset(file):
    var path="res://pack/"+file
    return FileAccess.get_file_as_bytes(path+".bytes" if FileAccess.file_exists(path+".bytes") else path)

# StandardMaterial3D falls back to UV0 for the aggregate. Keep the road
# paint atlas on UV0 but sample ground detail on the authored second UVs.
func paving_overrides(state):
    var materials={}
    for m in state.get_materials():
        if not m.resource_name.begins_with("DKU Ground | Campus streets") and not m.resource_name.begins_with("DKU Ground | South Gate drive"):
            continue
        materials[m]=finishes.templates[m]
    var count=0
    for node in stage.find_children("*","MeshInstance3D",true,false):
        for i in node.mesh.get_surface_count():
            var mat=node.mesh.surface_get_material(i)
            if materials.has(mat):
                if not node.mesh.surface_get_format(i)&Mesh.ARRAY_FORMAT_TEX_UV2:
                    push_error("Missing ground UV2")
                    continue
                node.set_surface_override_material(i,materials[mat])
                count+=1
    print("Ground UV2 overrides ",count)
    return count

var thresholds:MultiMeshInstance3D
var openings={}
var door_scene=""
var panels=[]
func draw_thresholds(dt):
    if thresholds==null:
        thresholds=MultiMeshInstance3D.new()
        var mesh=BoxMesh.new()
        mesh.size=Vector3(1,.045,.135)
        var mat=StandardMaterial3D.new()
        mat.albedo_color=Color("e4bc74")
        mat.roughness=.74
        mesh.material=mat
        var group=MultiMesh.new()
        group.transform_format=MultiMesh.TRANSFORM_3D
        group.mesh=mesh
        group.instance_count=s.data.doors.size()*2
        thresholds.multimesh=group
        add_child(thresholds)
    if sight:return
    # Trigger coordinates are immutable. Regenerate the pairs only on a
    # room change and when the opening animation actually moves a panel.
    var rebuild=door_scene!=s.scene
    if rebuild:
        door_scene=s.scene
        panels.clear()
        for id in s.data.scenes[door_scene].doors:
            var door=s.doors[id]
            var outside=door_scene=="campus"
            var p=door.trigger if outside else door.inside
            var center=s.world(p.x,p.y)
            center.y=(actor.ground(center.x,center.z) if outside else 0)+.064
            var u=door.width/s.data.meterScale/2
            var rot=Basis(Vector3.UP,atan2(door.dx,door.dy))*Basis.from_scale(Vector3(u*.95,1,1))
            panels.append([id,Vector2(p.x,p.y),center,Vector3(door.dy,0,-door.dx)*u,rot])
        thresholds.multimesh.visible_instance_count=panels.size()*2
    var player=Vector2(s.x,s.y)
    var weight=1-exp(-dt*14)
    for i in panels.size():
        var row=panels[i]
        var dist2=player.distance_squared_to(row[1])
        var level=openings.get(row[0],0.)
        if not rebuild and level==0. and dist2>=100.:continue
        var target=0. if dist2>=100. else minf(1.,(10.-sqrt(dist2))/6.)
        var v=target if absf(target-level)<.0001 else lerpf(level,target,weight)
        if not rebuild and v==level:continue
        openings[row[0]]=v
        var offset=row[3]*(.5+.94*v)
        thresholds.multimesh.set_instance_transform(2*i,Transform3D(row[4],row[2]-offset))
        thresholds.multimesh.set_instance_transform(2*i+1,Transform3D(row[4],row[2]+offset))

var trail:MultiMeshInstance3D
func set_trail(points):
    if not trail:
        trail=MultiMeshInstance3D.new()
        var shape=SphereMesh.new()
        shape.radius=.15
        shape.height=.3
        shape.radial_segments=4
        shape.rings=2
        var mat=StandardMaterial3D.new()
        mat.shading_mode=BaseMaterial3D.SHADING_MODE_UNSHADED
        mat.vertex_color_use_as_albedo=true
        shape.material=mat
        trail.multimesh=MultiMesh.new()
        trail.multimesh.transform_format=MultiMesh.TRANSFORM_3D
        trail.multimesh.use_colors=true
        trail.multimesh.mesh=shape
        trail.multimesh.instance_count=2400
        add_child(trail)
    var count=0
    for i in range(1,points.size()):
        var a=points[i-1]
        var b=points[i]
        var length=a.distance_to(b)
        var t=0.0
        while t<length and count<2400:
            var p=a.lerp(b,t/length)
            var v=s.world(p.x,p.y)
            v.y=(actor.ground(v.x,v.z) if s.scene=="campus" else 0.0)+.17
            trail.multimesh.set_instance_transform(count,Transform3D(Basis.IDENTITY,v))
            trail.multimesh.set_instance_color(count,Color(["ffc65c","8fe0c4","ffe7a3"][count%3]))
            count+=1
            t+=2.3
    trail.multimesh.visible_instance_count=count
