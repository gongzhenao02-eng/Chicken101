extends RefCounted
# All state is shared across material instances. Only the hero and daylight
# vectors change when the camera moves. No per-building alpha or ray queries.
const FACET=preload("res://surface.gdshader")
const PALETTE={
    "neutral":Vector4(1.,1.,1.,0.),
    "noon":Vector4(1.04,1.026,1.,0.),
    "mist":Vector4(.82,.919,.965,0.),
    "gold":Vector4(1.065,.822,.626,0.),
    "night":Vector4(.394,.519,.732,1.)
}
var vapour
var paving
var terrain
var grain
var shade
var templates={}
var current=""

func texture_field(data):
    var img=Image.new()
    if img.load_png_from_buffer(data)!=OK:return null
    img.generate_mipmaps()
    return ImageTexture.create_from_image(img)

func material(kind,albedo,normals,fields):
    var mat=ShaderMaterial.new()
    mat.shader=FACET
    mat.set_shader_parameter("profile26",Vector4(kind,fields[1],fields[2],fields[3]))
    mat.set_shader_parameter("pigment26",Vector3(fields[4],fields[5],fields[6]))
    mat.set_shader_parameter("weave26",grain)
    mat.set_shader_parameter("sun26",shade)
    mat.set_shader_parameter("terrain28",terrain)
    mat.set_shader_parameter("paving35",paving)
    mat.set_shader_parameter("vapour28",vapour)
    if albedo:mat.set_shader_parameter("painted26",albedo)
    if normals:mat.set_shader_parameter("aggregate26",normals)
    return mat

func init(data,read,state):
    grain=texture_field(read.call("weave.png"))
    shade=texture_field(read.call("sunprint.png"))
    terrain=texture_field(read.call("estuary.png"))
    vapour=texture_field(read.call("vapour.png"))
    paving=texture_field(read.call("paving35.png"))
    if not grain or not paving or not shade or not terrain or not vapour:return false
    var sources=state.get_materials()
    if data.finishes.size()!=sources.size():return false
    for i in range(sources.size()):
        var src=sources[i]
        var row=data.finishes[i]
        if row[1]<0:
            var key=row[0].to_lower()
            if key.ends_with("water") or key.ends_with("pool surface"):
                templates[src]=material(21,null,null,[21,0.,0.,0.,row[5],row[6],row[7]])
            continue
        templates[src]=material(row[1],src.albedo_texture,src.normal_texture,row.slice(1))
    print("Campus finishes ",templates.size())
    return true

func furnishing(color,interior):
    var tone=Color(color)
    var style=12 if color=="ebdabc" else (13 if color=="bdc3ae" else (6 if color=="ad684b" else 0))
    if color=="ffcb7b":style=8
    if color=="638c89":style=15
    if color=="c5c1af":style=16
    if color=="526e6a":style=17
    if color=="d4cebc":style=18
    if color=="966648":style=19
    if color=="879f92":style=2
    if color=="264947":style=20
    if interior and style==0:style=14
    return material(style,null,null,[style,0.,0.,0.,tone.r,tone.g,tone.b])

func update(pos,mode,lens,studio):
    var r=0.0 if studio else clampf(1.22+lens*.113,1.42,7.5)
    RenderingServer.global_shader_parameter_set("campus_eye26",Vector4(pos.x,pos.y+.94,pos.z,r))
    if current!=mode:
        current=mode
        RenderingServer.global_shader_parameter_set("campus_light26",PALETTE.get(mode,PALETTE.neutral))
