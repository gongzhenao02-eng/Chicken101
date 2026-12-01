"""Compile the Blender extraction and compare it with the previous game's live solids.

python tools/compile_campus_plans.py geometry.json docs/model-calibration/previous-footprints.tsv
Requires shapely 2.x offline. The compiled game only reads the generated TSV.
"""
import csv
import json
import math
import sys
from pathlib import Path

from shapely import affinity, make_valid
from shapely.geometry import GeometryCollection, Polygon
from shapely.ops import unary_union

ROOT = Path(__file__).resolve().parents[1]
DATA = ROOT / "data" / "campus-model"
DOCS = ROOT / "docs" / "model-calibration"
SCALE = 2.0902826968889388
X0, Y0 = 1269.5 - 166.111 * SCALE, 985 - 144.992 * SCALE
GROUPS = {
    "01": "Academic Building", "02": "Conference Center", "03": "Innovation Building",
    "04": "Faculty Residence Quad", "04N": "Faculty Residence Quad", "05": "Residence Hall",
    "06": "Service Building I", "07ABC": "Employee Center Courtyard I", "07DEF": "Employee Center Courtyard II",
    "08": "Visitor Center", "09": "WHU-DUKE Research Institute", "10": "Administration Building",
    "11": "Library", "12": "Sports Complex", "13E": "Community Center E", "13W": "Community Center W",
    "14": "Graduate Student Center", "15AB": "Undergraduate Student Residence Courtyard I",
    "15CD": "Undergraduate Student Residence Courtyard II", "15EF": "Undergraduate Student Residence Courtyard III",
    "15GH": "Undergraduate Student Residence Courtyard IV", "16": "Service Building II",
    "DKO": "Duke Kunshan Observatory", "WP": "Water Pavilion", "Tower": "DKU Landmark Tower",
}


def polygons(shape):
    if shape.geom_type == "Polygon":
        if not shape.is_empty:
            yield shape
    elif hasattr(shape, "geoms"):
        for geom in shape.geoms:
            yield from polygons(geom)


def from_rings(rings):
    result = GeometryCollection()
    for ring in rings:
        poly = make_valid(Polygon(ring))
        result = result.symmetric_difference(unary_union(list(polygons(poly))))
    return result


def encoded(shape):
    return "|".join(" ".join(f"{x:.3f},{y:.3f}" for x, y in list(ring.coords)[:-1])
                    for poly in polygons(shape) for ring in (poly.exterior, *poly.interiors))


def angle(shape):
    coords = list(shape.minimum_rotated_rectangle.exterior.coords)
    edges = [(math.dist(a,b), math.degrees(math.atan2(b[1]-a[1], b[0]-a[0])) % 180)
             for a,b in zip(coords, coords[1:])]
    return max(edges)[1]


def source_ids(key):
    if key == "04N":
        return ["04"]
    if key[:2] in ("07", "15"):
        return [key[:2] + letter for letter in key[2:]]
    return [key]


def old_records(path):
    with open(path, encoding="utf-8-sig") as stream:
        for row in csv.DictReader(stream, delimiter="\t"):
            rings = [[[float(v) for v in pt.split(",")] for pt in ring.split()]
                     for ring in row["rings_xy"].split("|")]
            yield row["name"], from_rings(rings)


def main():
    source = json.loads(Path(sys.argv[1]).read_text(encoding="utf-8"))
    old = list(old_records(sys.argv[2]))
    DATA.mkdir(exist_ok=True, parents=True)
    DOCS.mkdir(exist_ok=True, parents=True)
    plans, registered, records = [], {}, []
    for key, name in GROUPS.items():
        models = [source["buildings"][i] for i in source_ids(key)]
        ground, outline = [unary_union([from_rings(b[attr]) for b in models]) for attr in ("footprint","outline")]
        parts = [(r, from_rings(r["rings"])) for b in models for r in b["roofs"]]
        if key in ("04","04N"):
            north = next(s for r,s in parts if r["object"] == "North residence")
            ground, outline = [(s.intersection(north) if key == "04N" else s.difference(north))
                               for s in (ground,outline)]
            parts = [(r,s) for r,s in parts if (r["object"] == "North residence") == (key == "04N")]
        height = max(b["height"] for b in models)
        plans.append(("B",key,name,height,encoded(ground),encoded(outline),
                      ground.centroid.x,ground.centroid.y,angle(ground)))
        for part,shape in sorted(parts,key=lambda pair:pair[0]["height"]):
            plans.append(("R",key,part["object"],part["material"],part["height"],encoded(shape)))
        world = affinity.affine_transform(ground, [SCALE,0,0,-SCALE,X0,Y0])
        registered[key] = world
        candidates = [s for n,s in old if n == name]
        prior = None if not candidates else (min if key == "04N" else max)(candidates,key=lambda s:s.area)
        # Compare the serialized runtime ground against the independently retained source projection.
        runtime = from_rings([[[float(v) for v in pt.split(",")] for pt in ring.split()]
                              for ring in encoded(ground).split("|")])
        overlap = runtime.intersection(ground).area / runtime.union(ground).area
        old_vals = [""] * 7
        if prior is not None:
            old_vals = [prior.centroid.x,prior.centroid.y,prior.area,angle(prior),prior.centroid.distance(world.centroid),
                        100*prior.intersection(world).area/prior.union(world).area,100*(world.area/prior.area-1)]
        records.append([key,name,",".join(source_ids(key)),*old_vals,ground.centroid.x,ground.centroid.y,
                        world.centroid.x,world.centroid.y,world.bounds[2]-world.bounds[0],world.bounds[3]-world.bounds[1],
                        angle(world),ground.area,height,len(parts),100*overlap,ground.centroid.distance(runtime.centroid),
                        abs(runtime.area-ground.area),min(abs(angle(runtime)-angle(ground)),180-abs(angle(runtime)-angle(ground)))])
    for item in source["grounds"]:
        rings = encoded(from_rings(item["rings"]))
        if rings:
            plans.append(("G",item["object"],item["kind"],rings))
    with (DATA/"plans.tsv").open("w",encoding="utf-8",newline="") as f:
        f.write("# Ground and roof vertices in Blender XY metres; all rings use even-odd fill.\n")
        csv.writer(f,delimiter="\t",quoting=csv.QUOTE_NONE,lineterminator="\n").writerows(plans)
    with (DOCS/"building-audit.csv").open("w",encoding="utf-8-sig",newline="") as f:
        writer = csv.writer(f)
        writer.writerow(("id","name","model_collections","old_cx","old_cy","old_area_world2","old_angle_cw",
            "center_shift_world","old_new_IoU_pct","area_change_pct","model_cx_m","model_cy_m","world_cx","world_cy",
            "width_world","depth_world","new_angle_cw","area_m2","model_height_m","roof_parts","serialized_model_IoU_pct",
            "model_center_error_m","model_area_error_m2","model_axis_error_deg","nearest_id","nearest_gap_m","old_gap_to_same_m","gap_change_m",
            "source","verification","visual_rebuild"))
        prior_map = {row[0]:next((s for n,s in old if n==row[1] and abs(s.area-(row[5] or 0))<.01),None) for row in records}
        for row in records:
            k=row[0]
            gap, nearest = min((registered[k].distance(s)/SCALE,j) for j,s in registered.items() if k!=j)
            old_gap = None if prior_map[k] is None or prior_map[nearest] is None else prior_map[k].distance(prior_map[nearest])/SCALE
            verification = {"11":"glass podium boundary reconstructed","WP":"glazed enclosure, deck separate",
                "DKO":"circular base with estimated elevation","04N":"north wing of shared physical quad",
                "04":"shared quad less north wing","Tower":"two measured contact supports"}.get(k,"projected model mesh")
            writer.writerow([round(v,5) if isinstance(v,float) else v for v in
                             (*row,nearest,gap,old_gap,None if old_gap is None else gap-old_gap,
                              "DKU Campus - Full Model 2026-12-01.blend",verification,"model roof layers rendered")])


if __name__ == "__main__":
    main()
