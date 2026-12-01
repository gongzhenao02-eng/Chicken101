"""Read the supplied campus .blend with Blender --disable-autoexec. No scene is saved.
Usage: blender -b --disable-autoexec campus.blend -P extract_campus_model.py -- OUTPUT [PYTHON_LIBS]
Shapely 2 (offline authoring only) unions orthogonal mesh projections, preserving courtyards.
"""
from collections import Counter, defaultdict
import csv
import io
import json
import math
from pathlib import Path
import re
import sys

import bpy
import numpy as np
from mathutils import Vector

args = sys.argv[sys.argv.index("--") + 1:]
output = Path(args[0])
output.mkdir(parents=True, exist_ok=True)
if len(args) > 1:
    sys.path.insert(0, args[1])
from shapely import make_valid, union_all
from shapely.geometry import LineString, Polygon
from shapely.ops import polygonize
from PIL import Image, ImageFilter

scene = bpy.context.scene
graph = bpy.context.evaluated_depsgraph_get()
groups = defaultdict(list)
ground_names = {
    "Campus | plinth": "boundary", "Academic Avenue | community plaza": "plaza",
    "Duke Kunshan Square | north lawn": "lawn", "Duke Kunshan Square | south lawn": "lawn",
    "Library | elliptical garden": "garden", "South entrance | fountain and forecourt": "forecourt",
    "Water | north reflecting pond": "water", "Water | south planted pond": "water",
    "Athletics | running track and infield": "track", "Athletics | full-size football pitch": "pitch",
    "NT | Green acrylic runoff": "tennis_north", "SouthCourt | 01 Acrylic runoff": "tennis_south",
    "Phase1Court | 01 Blue modular tile deck": "basketball", "Deck above the water": "pavilion_deck",
    "West | timber landing and two linked approaches": "boardwalk", "East | timber landing and two linked approaches": "boardwalk",
    "DKO | 10 | Circular lawn": "lawn", "DKO | 12 | Shallow curved paving runs": "path",
    "DKO | 14 | Rectangular approach pavers": "path", "AC QUAD | 02 Walk joint base": "path",
    "AC QUAD | North lawn | flush short turf": "lawn", "AC QUAD | Middle lawn | flush short turf": "lawn",
    "AC QUAD | South lawn | flush short turf": "lawn", "AA West basin | 02 Rippled water surface": "water",
    "VC apron | flush joint bed": "plaza", "SC Apron | Mortared set and flush edges": "plaza",
}
def field_id(obj, coll):
    name=obj.name
    m = re.match(r"^(\d\d[A-H]?) [^|]", coll)
    if m and obj.type=="MESH":
        code=m[1]
        if code=="13":
            return "13W" if any(k in name for k in ("Dining wing","867-545")) else "13E"
        if code=="08" and not re.search("Glazed visitor pavilion|Solid .* return|Rounded perimeter arcade",name):
            return None
        return code
    if coll=="Library | Exterior and visible reading-room details" and name in {
            "LIB | Podium | tall glazing","LIB | Podium | horizontal cap","LIB | Terrace | stone floor",
            "LIB | Upper volume | folded soffit","LIB | Roof | membrane and parapet","LIB | Entry | canopies and vestibules"}: return "11"
    if coll=="GSC | Rebuilt exterior" and any(w in name for w in ("Retained","Basalt circulation spine","Exposed east piers")): return "14"
    if coll in {"15A | Articulated courtyard envelope","15B | Articulated courtyard envelope"} and any(w in name for w in ("Original footprint","Ground-floor retained envelope","Scarlet full-depth side cheeks","Scarlet head and base beams")): return coll[:3]
    if coll=="South entrance monument": return "Tower"
    if coll=="DKO | Five-meter dome" and any(w in name for w in ("Six curved","ring footing","Cream circular base")): return "DKO"
    if coll=="WP | Roof, branching structure, and curtain wall" and any(w in name for w in ("Off-white soffit shell","Continuous standing-seam roof sheets","Curved white architectural blades","Recessed tinted glazing","End screen glazing","Anchored blade bases")): return "WP"
    if coll=="Water Pavilion": return "WP"
    return None

def polygons(g):
    if g.geom_type=="Polygon": return [g]
    return [p for item in getattr(g,"geoms",[]) for p in polygons(item)]

def merge(items):
    return union_all(items,grid_size=.002)

def rings(geom, min_area=.08):
    rings=[]
    for poly in sorted(polygons(geom.simplify(.065,preserve_topology=True)),key=lambda p:-p.area):
        if poly.area<min_area: continue
        for ring in [poly.exterior,*poly.interiors]:
            pts=[[round(x,3),round(y,3)] for x,y in list(ring.coords)[:-1]]
            if len(pts)>2 and Polygon(pts).area>=min_area: rings.append(pts)
    return rings

def coordinates(obj):
    ev=obj.evaluated_get(graph); mesh=ev.to_mesh()
    try:
        verts=np.empty(len(mesh.vertices)*3,dtype='f'); mesh.vertices.foreach_get('co',verts)
        mat=np.asarray(ev.matrix_world)
        world=verts.reshape(-1,3)@mat[:3,:3].T+mat[:3,3]
        faces=[(list(f.vertices), f.material_index) for f in mesh.polygons]
        materials=[s.name for s in ev.material_slots]
        return world,faces,materials
    finally: ev.to_mesh_clear()

def project(obj, slice_z=None):
    vertices,faces,materials=coordinates(obj)
    lo,hi=float(vertices[:,2].min()),float(vertices[:,2].max())
    skin=[]; slabs=[]; material_area=Counter(); crest=[]; cut=[]
    for idx,mi in faces:
        xyz=vertices[idx]; xy=xyz[:,:2]; zs=xyz[:,2]
        signed=.5*np.sum(xy[:,0]*np.roll(xy[:,1],-1)-xy[:,1]*np.roll(xy[:,0],-1))
        if abs(signed)>.00005:
            poly=Polygon(xy)
            valid=[poly] if poly.is_valid else polygons(make_valid(poly))
            skin.extend(valid)
            if signed>0:
                for pl in valid: material_area[materials[mi] if mi<len(materials) else ""]+=pl.area
            if zs.max()<=.9: slabs.extend(valid)
            if mi<len(materials) and signed>0 and zs.min()>=hi-.9:
                crest.extend(valid)
        if slice_z is not None and zs.min()<slice_z<zs.max():
            points=[]
            for i in range(len(xyz)):
                a,b=xyz[i-1],xyz[i]
                if (a[2]<slice_z)!=(b[2]<slice_z):
                    t=(slice_z-a[2])/(b[2]-a[2]); points.append(np.round(a[:2]+t*(b[:2]-a[:2]),4))
            for j in range(0,len(points)-1,2):
                if np.linalg.norm(points[j]-points[j+1])>.0001: cut.append(LineString(points[j:j+2]))
    if cut:
        closed=list(polygonize(merge(cut)))
        slabs.extend(closed)
    full=merge(skin); base=merge(slabs)
    return full,base,lo,hi,material_area.most_common(1)[0][0] if material_area else "",merge(crest)

# Detailed decks meet the central pavilion in the source slab and panel meshes.
ground_names.update({
    "SC | East plaza | modeled water surface": "water",
    "Fountain | Reflective water and expanding ripples": "water",
    "PT | West terrace | joint bed": "boardwalk", "PT | East terrace | joint bed": "boardwalk",
    "PT | Straight bridge apron | joint bed": "boardwalk", "PT | Clear apron approach ramps": "boardwalk",
    "AC QUAD | Middle lawn | traced three-part turf motif": "lawn",
    "DKU | South Lawn v5 PBR surface": "lawn",
    "NT | White net tape": "net", "SouthCourt | 11 Curved net headband": "net",
    "NT | Perimeter tube uprights": "court_posts", "SouthCourt | 04 Fence framing": "court_posts",
})
grounds=[]; trees=[]; inventory=[]
for obj in scene.objects:
    coll=obj.users_collection[0].name if obj.users_collection else ""
    vis=obj.type=="MESH" and not obj.hide_render and obj.visible_get()
    inventory.append([obj.name,coll,obj.type,int(vis),len(obj.data.vertices) if obj.type=="MESH" else 0])
    if not vis:continue
    code=field_id(obj,coll)
    if code: groups[code].append(obj)
    kind=ground_names.get(obj.name)
    if not kind and obj.name.startswith("CC PLAZA |") and "water" in obj.name.lower():kind="water"
    if kind:
        poly,_,lo,hi,_,_=project(obj)
        if kind=="boardwalk":
            # Close sub-decimetre joints between a landing's timber planks, leaving all platforms disconnected from other landings.
            poly=poly.buffer(.08,join_style='mitre').buffer(-.08,join_style='mitre')
        if poly.is_empty: continue
        grounds.append(dict(object=obj.name,kind=kind,rings=rings(poly),bounds=list(poly.bounds),center=[poly.centroid.x,poly.centroid.y]))
    if re.fullmatch(r"Sapling DKU Tree \d+",obj.name):
        # These named trunk objects have their origin at soil level; leaf objects have independent meshes.
        point=obj.matrix_world.translation
        if abs(point.z)<.25:
            trees.append([round(point.x,3),round(point.y,3),round(max((obj.matrix_world@Vector(v)).z for v in obj.bound_box)-point.z,2)])
buildings={}
raw_footprints={}
for code,objects in sorted(groups.items()):
    parts=[]; grounded=[]; outlines=[]; maxz=-100; minz=1000
    for obj in objects:
        full, base, lo, hi, material,crest=project(obj,1.211 if code=="Tower" and "shell" in obj.name else None)
        if (code=="11" and obj.name=="LIB | Podium | tall glazing") or (code=="WP" and "Recessed tinted glazing" in obj.name):
            from shapely import MultiPoint
            points,_,_=coordinates(obj)
            grounded.append(MultiPoint(points[:,:2]).convex_hull)
        if full.is_empty or full.area<.03: continue
        maxz=max(hi,maxz); minz=min(lo,minz); outlines.append(full)
        if (code=="Tower" and "plinth" in obj.name) or (code=="WP" and obj.name=="Deck above the water"): continue
        if not base.is_empty: grounded.append(base)
        if lo<=.15 and base.is_empty:grounded.append(full)
        r=rings(full,.12)
        if r:
            parts.append(dict(object=obj.name,material=material,height=round(hi,3),base=round(lo,3),rings=r))
    outline=merge(outlines); ground=merge(grounded)
    if ground.is_empty: raise ValueError(code+" lacks ground support")
    raw_footprints[code]=[list(ring.coords)[:-1] for poly in polygons(ground)
                          for ring in [poly.exterior, *poly.interiors]]
    box=outline.bounds; mrr=list(outline.minimum_rotated_rectangle.exterior.coords)
    edge=max(zip(mrr,mrr[1:]),key=lambda ab:math.dist(*ab))
    axis=math.degrees(math.atan2(edge[1][1]-edge[0][1],edge[1][0]-edge[0][0]))%180
    buildings[code]=dict(name=objects[0].users_collection[0].name,footprint=rings(ground),outline=rings(outline),
        roofs=sorted(parts,key=lambda row:row['height']),height=round(maxz,3),base=round(minz,3),
        bounds=[round(c,3) for c in box],center=[round((box[0]+box[2])*.5,3),round((box[1]+box[3])*.5,3)],
        centroid=[round(ground.centroid.x,3),round(ground.centroid.y,3)],area=round(ground.area,2),longAxisDegrees=round(axis,2))
    print("EXTRACT",code,buildings[code]['center'],round(ground.area),round(outline.area),len(parts),flush=True)
data=dict(units="metres",axes=["east","north","up"],basis=scene.get("Basis",""),buildings=buildings,grounds=grounds,trees=trees)
(output/'geometry.json').write_text(json.dumps(data,ensure_ascii=False,separators=(',',':')),encoding='utf8')
(output/'reference-raw.json').write_text(json.dumps(raw_footprints,separators=(',',':')),encoding='utf8')
with (output/'objects.tsv').open('w',newline='',encoding='utf8') as f:
    writer=csv.writer(f,delimiter='\t');writer.writerow(["object","collection","type","visible_mesh","vertices"]);writer.writerows(inventory)

# Keep the author's four-class coverage as independent evidence alongside the game plan.
cover=Image.open(io.BytesIO(bpy.data.images["Ground coverage.png"].packed_file.data)).convert("RGB")
rgb=np.asarray(cover.resize((1280,1006),Image.Resampling.BOX))
indices=np.where(rgb.max(axis=2)>115,rgb.argmax(axis=2)+1,0).astype("uint8")
mask=Image.fromarray(indices).filter(ImageFilter.MedianFilter(3)).convert("P")
mask.putpalette([0,0,0,255,0,0,0,255,0,0,0,255]+[0]*756)
mask.save(output/'model-landcover.png',optimize=True)
