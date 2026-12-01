"""Blender authoring tool. Usage: blender -b --disable-autoexec campus.blend -P this.py -- geometry.json output python_libs

Requires Pillow, NumPy and Shapely only on the authoring machine. All image pixels have
the same XY registration as Ground v2 | Aerial. Source photographs are never composited.
"""
import io
import json
import math
from pathlib import Path
import sys

import bpy
import numpy as np

source, destination, modules = sys.argv[sys.argv.index("--") + 1:]
sys.path.insert(0, modules)
from PIL import Image, ImageChops, ImageDraw, ImageFilter
from shapely.geometry import MultiPoint

folder = Path(destination)
folder.mkdir(exist_ok=True, parents=True)
geo = json.loads(Path(source).read_text(encoding="utf8"))
material = bpy.data.materials["Ground v2 | Aerial"].node_tree
uv = material.nodes["Vector Math.002"]
ux, vy, _ = uv.inputs[1].default_value
u0, v0, _ = uv.inputs[2].default_value
width = 2560
height = round(width * ux / vy)


def xy(point, size):
    x, y = point[:2]
    return ((ux*x+u0)*size[0], (1-vy*y-v0)*size[1])


def mesh(ob):
    evaluated = ob.evaluated_get(bpy.context.evaluated_depsgraph_get())
    data = evaluated.to_mesh()
    try:
        v = np.empty(len(data.vertices)*3, dtype=np.float32)
        data.vertices.foreach_get("co", v)
        matrix = np.asarray(evaluated.matrix_world)
        xyz = v.reshape(-1,3) @ matrix[:3,:3].T + matrix[:3,3]
        return xyz, [(tuple(p.vertices), p.material_index) for p in data.polygons]
    finally:
        evaluated.to_mesh_clear()


# Photographic material labels include shadows and crowns. The traced, continuous
# site plan follows the center of the roads under them.
sys.path.insert(0,str(Path(__file__).resolve().parent))
from illustrate_campus_ground import bake
ortho = Image.open(io.BytesIO(bpy.data.images["campus-surfaces"].packed_file.data))
terrain = bake(geo,xy,(width,height),folder,ortho)
# Supersample mesh markings and seams independently of the ground texture.
terrain = terrain.resize((width*2,height*2),Image.Resampling.BICUBIC)
width,height = terrain.size
draw = ImageDraw.Draw(terrain)

# Choose only modeled ground finishes. Building, tree and shadow meshes are separate.
# Colors follow the named diffuse materials, with brighter paint for sub-pixel sports lines.
layers = [
    ("Athletics | running track and infield", (174,116,104)), ("Athletics | full-size football pitch", (111,149,110)),
    ("ATH | 07", (136,162,117)), ("ATH | 05", (119,155,108)), ("ATH | 02",(122,127,121)),
    ("ATH | 06",(242,241,211)), ("ATH | 01",(233,220,202)), ("ATH | 03",(230,218,199)), ("ATH | 04",(220,184,117)),
    ("NT | Green acrylic",(121,153,135)), ("NT | Blue acrylic",(94,130,156)), ("NT | ITF markings",(245,241,218)),
    ("SouthCourt | 01",(121,153,135)), ("SouthCourt | 02",(92,131,158)), ("SouthCourt | 03",(245,241,218)),
    ("Phase1Court | 01",(117,161,179)), ("Phase1Court | 02",(104,115,123)), ("Phase1Court | 03",(180,123,103)),
    ("Phase1Court | 04",(238,235,211)), ("Phase1Court | 05",(238,202,122)),
    ("00 Grove |",(155,174,132)), ("01 Ellipse |",(181,180,166)), ("02 Ellipse |",(184,186,175)),
    ("03 Ellipse |",(216,217,198)), ("04 Ellipse |",(212,215,198)), ("05 Ellipse |",(152,174,123)),
    ("06 Diagonal |",(179,184,174)), ("07 Diagonal |",(207,208,193)), ("08 Diagonal |",(163,183,184)),
    ("South tree court | 01",(176,182,171)), ("South tree court | 02",(206,207,187)),
    ("South tree court | 03",(182,182,164)), ("South tree court | 04",(151,149,126)),
    ("AC QUAD | 02 Walk joint",(183,185,174)), ("AC QUAD | 02 Staggered",(211,211,193)),
    ("AC QUAD | 02 Flush",(225,224,203)), ("North Quad Court | 02",(204,204,183)),
    ("DKO | 11",(183,184,167)), ("DKO | 12",(203,203,191)), ("DKO | 13",(133,151,143)), ("DKO | 14",(215,213,194)),
    ("VC apron | flush",(209,210,197)), ("VC apron | Individual",(204,206,195)),
    ("SC Apron | Mortared",(197,199,184)), ("AA library edge | 01",(183,186,178)),
    ("AA library edge | 03",(112,119,96)), ("AA library edge | 04",(154,126,96)),
    ("AB | Plaza | shadow-gap granite paving",(209,212,200)), ("AB | Plaza | entry landings",(193,196,182)),
]
visible = [o for o in bpy.context.scene.objects if o.type=="MESH" and not o.hide_render and o.visible_get()]
for prefix, color in layers:
    for obj in visible:
        if not obj.name.startswith(prefix): continue
        verts, faces = mesh(obj)
        pixels = np.column_stack(((ux*verts[:,0]+u0)*width, (1-vy*verts[:,1]-v0)*height))
        for indices, mi in faces:
            coords = [tuple(pixels[i]) for i in indices]
            if len(coords)<3: continue
            mat = obj.material_slots[mi].name if mi < len(obj.material_slots) else ""
            offset = 7 if prefix=="ATH | 05" and "light" in mat else 0
            draw.polygon(coords,fill=tuple(min(255,c+offset) for c in color))
terrain.resize((width//2,height//2),Image.Resampling.LANCZOS).save(
    folder/"ground.jpg",quality=92,subsampling=0,optimize=True)


def components(verts, faces):
    # Join polygon islands sharing mesh vertices. Slatted benches may have several islands.
    parent=list(range(len(verts)))
    def find(i):
        while parent[i]!=i:
            parent[i]=parent[parent[i]]
            i=parent[i]
        return i
    for face,_ in faces:
        for i in face[1:]: parent[find(i)] = find(face[0])
    groups={}
    for i,point in enumerate(verts): groups.setdefault(find(i),[]).append(point[:2])
    return [MultiPoint(points).convex_hull for points in groups.values()]


from shapely import union_all

selection = {
    "AC QUAD | 04 Recessed anchor plates":"lamp", "AB East Plaza | 01 | Flush mounting collars":"streetLamp",
    "Phase1Court | 20 Outdoor floodlight masts":"lamp", "NT | Floodlight masts":"lamp",
    "SouthCourt | 16 Court light poles":"lamp", "CC PLAZA | 09 Lights | dark short bollard":"lamp",
    "AC QUAD | 03 Warm inset slatted seats":"bench", "SouthCourt | 14 Aluminum sideline benches":"bench",
    "NT | White net tape":"net", "SouthCourt | 11 Curved net headband":"net",
    "Phase1Court | 15 Net head tape":"net",
    "02 | Recessed warm white diffuser":"deckLight",
    "NT | Fence top and base rails":"fence", "SouthCourt | 04 Fence framing":"fence",
}
rows = []
for obj in visible:
    kind=selection.get(obj.name)
    if not kind: continue
    points,faces=mesh(obj)
    items=components(points,faces)
    if kind=="fence":
        # Registered rail footprint. Cut the modeled gate positions wide enough for a
        # 1.65-world-unit player radius, including at the south court's closed gate leaves.
        from shapely.geometry import box
        gate_sites = [(263.30,186.45)] if obj.name.startswith("NT") else [(258.53,64.27),(258.53,94.59)]
        gaps = union_all([box(x-1.55,y-.8,x+1.55,y+.8) for x,y in gate_sites])
        items=[]
        # Separate north/south rails from east/west ones before unioning the steel segments.
        for vertical in (True,False):
            aligned=[g for g in components(points,faces) if (g.bounds[3]-g.bounds[1]>g.bounds[2]-g.bounds[0])==vertical
                     and max(g.bounds[3]-g.bounds[1],g.bounds[2]-g.bounds[0])>1]
            merged=union_all([g.buffer(.045) for g in aligned]).difference(gaps)
            parts=list(merged.geoms) if hasattr(merged,"geoms") else [merged]
            items.extend([p.minimum_rotated_rectangle for p in parts if not p.is_empty])
    if kind in ("net","deckLight","bench"):
        # Close the fine segmentation within individual benches, light strips and nets.
        joined=union_all([g.buffer(.14) for g in items])
        items=list(joined.geoms) if hasattr(joined,"geoms") else [joined]
        items=[g.minimum_rotated_rectangle for g in items]
    for g in items:
        if g.is_empty: continue
        if kind in ("lamp","streetLamp"):
            p=g.centroid
            if any(k==kind and math.dist((p.x,p.y),ring[0])<1.5 for k,ring in rows): continue
            coords=[(p.x,p.y)]
        else:
            coords=list(g.exterior.coords)[:-1]
        rows.append((kind,coords))
# Deterministic thinning keeps the real tree locations while leaving room for individually rendered crowns.
selected=[]
for tx,ty,h in sorted(geo["trees"],key=lambda p:(-p[2],p[0],p[1])):
    if min((math.hypot(tx-x,ty-y) for x,y in selected),default=999)>9:
        selected.append((tx,ty))
        rows.append(("tree",[(tx,ty)]))
with (folder/"furniture.tsv").open("w",encoding="utf8",newline="") as f:
    for kind,coords in rows:
        f.write(kind+"\t"+" ".join(f"{x:.3f},{y:.3f}" for x,y in coords)+"\n")
print("Terrain XY-to-UV",ux,vy,u0,v0,"ground",terrain.size,"furniture",len(rows))

# Keep shoreline plants independent of water animation. Crop tightly to the two surveyed ponds.
lake_bounds=(-276,-85,-130,87)
lake_scale=11
water_layer=Image.new("RGBA",(int((lake_bounds[2]-lake_bounds[0])*lake_scale),
                              int((lake_bounds[3]-lake_bounds[1])*lake_scale)))
water_draw=ImageDraw.Draw(water_layer)
water_inks={
    "North pond | Low aquatic leaf mats":(114,146,115),
    "WF | Lotus | cupped leaves":(122,154,114),
    "WF | Reeds | irregular shoreline clusters":(130,153,108),
    "WF | Lotus | pink layered petals":(205,156,148),
    "WF | Lotus | seed hearts":(191,168,107),
}
for object_name,tint in water_inks.items():
    obj=bpy.data.objects.get(object_name)
    if obj is None or obj.hide_render: continue
    xyz,faces=mesh(obj)
    planar=np.column_stack(((xyz[:,0]-lake_bounds[0])*lake_scale,(lake_bounds[3]-xyz[:,1])*lake_scale))
    for i,(indices,material_index) in enumerate(faces):
        points=[tuple(planar[j]) for j in indices]
        variation=(material_index*9+i//7)%15-7
        water_draw.polygon(points,fill=tuple(c+variation for c in tint)+(218,))
water_layer.resize((803,946),Image.Resampling.LANCZOS).save(folder/"pond-plants.png",optimize=True)
