"""Compare the built JAR's ground rings with unsimplified Blender projections.

python tools/measure_campus_registration.py reference-raw.json geometry.json runtime-ground.tsv
"""
import csv
import json
import math
import sys
from pathlib import Path

from shapely import affinity
from shapely.ops import unary_union
from compile_campus_plans import DOCS, GROUPS, SCALE, X0, Y0, angle, from_rings, source_ids

raw, scene = [json.loads(Path(p).read_bytes()) for p in sys.argv[1:3]]
reference = {}
for key in GROUPS:
    poly = unary_union([from_rings(raw[id_]) for id_ in source_ids(key)])
    if key in ("04","04N"):
        north = next(r for r in scene["buildings"]["04"]["roofs"] if r["object"]=="North residence")
        wing = from_rings(north["rings"])
        poly = poly.intersection(wing) if key == "04N" else poly.difference(wing)
    reference[key] = poly
with open(sys.argv[3],encoding="utf-8-sig") as f:
    runtime = {}
    for row in csv.DictReader(f,delimiter="\t"):
        shape = from_rings([[[float(c) for c in p.split(",")] for p in ring.split()]
                            for ring in row["world_rings"].split("|")])
        runtime[row["id"]] = affinity.affine_transform(shape,[1/SCALE,0,0,-1/SCALE,-X0/SCALE,Y0/SCALE])
if set(reference) != set(runtime):
    raise ValueError(f"Expected {set(reference)}; got {set(runtime)}")
with (DOCS/"runtime-vs-model.csv").open("w",encoding="utf-8-sig",newline="") as f:
    w=csv.writer(f)
    w.writerow(["id","building","reference_area_m2","runtime_area_m2","centroid_error_m",
                "dominant_axis_error_deg","abs_area_error_pct","IoU_pct","max_boundary_distance_m",
                "nearest_reference_id","reference_gap_m","runtime_gap_m","abs_gap_error_m","evidence"])
    for k,s in reference.items():
        r=runtime[k]
        gap,j=min((s.distance(other),j) for j,other in reference.items() if j!=k)
        measured_gap=r.distance(runtime[j])
        err=abs(angle(s)-angle(r))%180
        evidence={"11":"open podium reconstructed from surveyed glazing",
                  "WP":"enclosure from glazing; deck excluded",
                  "04":"north wing assigned to persistent second scene",
                  "04N":"north wing assigned to persistent second scene",
                  "DKO":"near-circular base; principal axis is unstable",
                  "Tower":"two ground-contact supports"}.get(k,"ground-contact mesh or closed section")
        row=[k,GROUPS[k],s.area,r.area,s.centroid.distance(r.centroid),min(err,180-err),
             100*abs(r.area-s.area)/s.area,100*s.intersection(r).area/s.union(r).area,
             s.boundary.hausdorff_distance(r.boundary),j,gap,measured_gap,abs(gap-measured_gap),evidence]
        w.writerow([round(v,6) if isinstance(v,float) else v for v in row])

# Fixed tower origin, north-up axes, scale fitted by least squares to the five control displacements.
controls=[("fixed","Tower",166.111,-144.992,1269.5,985),
    ("scale","Service Building I",-101.518,187.519,706.5,303),
    ("scale","Innovation Building",-129.002,-133.394,604.5,948),
    ("scale","Northern tennis",257.477,204.088,1438.5,253),
    ("scale","Southern tennis",258.529,79.426,1437,523.5),
    ("scale","Athletics track",318.531,141.336,1562,392.5),
    ("held out","Water Pavilion",-200.091,15.754,473,672),
    ("held out","Observatory",-237,-170.8,310,967),
    ("held out","Library",81.564,-53.286,1082.5,774.5),
    ("held out","Administration",229.599,-56.282,1378.5,791.5)]
with (DOCS/"registration.csv").open("w",encoding="utf-8-sig",newline="") as f:
    w=csv.writer(f)
    w.writerow(["role","landmark","model_x_m","model_y_m","old_x","old_y","registered_x","registered_y","shift_world","shift_m"])
    for role,name,x,y,ox,oy in controls:
        wx,wy=X0+SCALE*x,Y0-SCALE*y
        distance=math.hypot(wx-ox,wy-oy)
        w.writerow([role,name,x,y,ox,oy,round(wx,4),round(wy,4),round(distance,4),round(distance/SCALE,4)])
