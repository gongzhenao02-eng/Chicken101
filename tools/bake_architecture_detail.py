"""Bake the supplied campus .blend's architectural detail layers for the Swing projections.

Run with Blender in background mode, then '-- OUTPUT_DIR [PILLOW_SITE_PACKAGES]'.
The authoring machine needs Pillow and Workbench. The game only reads the PNGs.
The original scene is never saved.
"""
import re
import sys
import tempfile
from pathlib import Path

import bpy
import numpy as np
from mathutils import Matrix

args = sys.argv[sys.argv.index("--") + 1:]
target = Path(args[0])
if len(args) > 1:
    sys.path.insert(0, args[1])
from PIL import Image


def architecture(collection):
    return (re.match(r"^(0[1-9]|1[0-6])[A-H]? ", collection)
            or collection.startswith(("AB | Reference", "AD | Reference", "Administration | West entry",
                "CC |", "DKO | Five-meter", "GSC | Rebuilt", "IB |", "Library | Exterior", "SC | Reference",
                "WDR | Exterior detail", "WDR | North gable", "WP | Roof", "Visitor Center | Pergola"))
            or collection == "Water Pavilion")


def color(mat):
    # Original packed aerial texture is sampled independently from each roof UV.
    # A matte on those faces preserves depth testing of glazing, fins and parapets.
    name = mat.name.lower()
    if name == "aerial":
        return (1, 0, 1, 1)
    if any(word in name for word in ("glass", "glaz", "curtain", "window")):
        rgb = (105, 144, 156)
    elif any(word in name for word in ("scarlet", "red enamel")):
        rgb = (166, 65, 48)
    elif "wood" in name or "timber" in name:
        rgb = (153, 125, 91)
    else:
        base = mat.diffuse_color
        shader = next((n for n in mat.node_tree.nodes if n.type == "BSDF_PRINCIPLED"), None) if mat.node_tree else None
        if shader and not shader.inputs["Base Color"].is_linked:
            base = shader.inputs["Base Color"].default_value
        # Compress the photographic range to the game's architectural ink palette.
        rgb = tuple(int(54 + 181 * min(1, max(0, x)) ** .45) for x in base[:3])
    return tuple(((x/255+.055)/1.055)**2.4 for x in rgb) + (1,)


graph = bpy.context.evaluated_depsgraph_get()
source = bpy.context.scene
baked = bpy.data.scenes.new("Swing orthographic architectural details")
meshes = []
materials = set()
for obj in source.objects:
    if obj.type != "MESH" or obj.hide_render or not any(architecture(c.name) for c in obj.users_collection):
        continue
    ev = obj.evaluated_get(graph)
    mesh = bpy.data.meshes.new_from_object(ev, depsgraph=graph)
    mesh.transform(ev.matrix_world)
    # Flatten evaluated buildings into world XY so every source part uses one camera.
    copy = bpy.data.objects.new("Bake " + obj.name, mesh)
    baked.collection.objects.link(copy)
    meshes.append(mesh)
    materials.update(m for m in mesh.materials if m)
colors = {material: color(material) for material in materials}

camera_data = bpy.data.cameras.new("Plan camera")
camera_data.type = "ORTHO"
camera_data.ortho_scale = 810
camera_data.clip_end = 2000
camera = bpy.data.objects.new("Plan camera", camera_data)
baked.collection.objects.link(camera)
camera.location = (0, 0, 600)
baked.camera = camera
baked.render.engine = "BLENDER_WORKBENCH"
baked.render.resolution_percentage = 100
baked.render.resolution_x = 810 * 4
baked.render.resolution_y = 636 * 4
baked.render.film_transparent = True
baked.render.image_settings.color_mode = "RGBA"
baked.view_settings.view_transform = "Standard"
baked.display.render_aa = "5"
shading = baked.display.shading
shading.light = "STUDIO"
shading.color_type = "MATERIAL"
shading.show_shadows = False
shading.show_specular_highlight = False
shading.show_cavity = True
shading.cavity_type = "WORLD"
shading.cavity_ridge_factor = .72
shading.cavity_valley_factor = .85
previous = 0
with tempfile.TemporaryDirectory() as work:
    for mode, elevation in (("flat", 0), ("subtle", .18), ("enhanced", .32)):
        # X/Y are metres in the model. Elevation settings are in Swing world units per metre.
        delta = (elevation-previous)/2.0902826968889388
        shear = Matrix.Identity(4)
        shear[0][2] = -.28 * delta
        shear[1][2] = delta
        if delta:
            for mesh in meshes:
                mesh.transform(shear)
                mesh.update()
        previous = elevation
        for material, rgba in colors.items():
            material.diffuse_color = rgba
        baked.render.filepath = str(Path(work) / (mode + ".png"))
        bpy.ops.render.render(write_still=True, scene=baked.name)
        pixels = np.array(Image.open(baked.render.filepath).convert("RGBA"))
        r, g, b, alpha = pixels.astype(np.int16).transpose(2, 0, 1)
        # Discard antialiased matte fringes as well as fully covered aerial faces.
        keep = (alpha >= 128) & ~((r-g > 12) & (b-g > 12))
        pixels[:, :, :3] = np.clip(64 + 1.05*pixels[:, :, :3], 0, 250).astype(np.uint8)
        pixels[~keep] = 0
        # Reserve index 255 for transparent pixels. The three files contain building surfaces only.
        img = Image.fromarray(pixels[:, :, :3]).quantize(colors=240, method=Image.Quantize.MEDIANCUT)
        indices = np.array(img)
        indices[~keep] = 255
        result = Image.frombytes("P", img.size, indices.tobytes())
        palette = img.getpalette()
        result.putpalette(palette + [0] * (768-len(palette)))
        dest = target / ("detail-" + mode + ".png")
        result.save(dest, transparency=255, optimize=True)
        print(f"{dest}: {np.count_nonzero(keep)} painted pixels, {dest.stat().st_size} bytes", flush=True)

        for material in materials:
            name = material.name.lower()
            glass = any(word in name for word in ("glaz", "glass", "window", "downlight", "emissive"))
            material.diffuse_color = (1, 1, 1, 1) if glass else (1, 0, 1, 1)
        bpy.ops.render.render(write_still=True, scene=baked.name)
        light = np.array(Image.open(baked.render.filepath).convert("RGBA")).astype(np.int16)
        r, g, b, alpha = light.transpose(2, 0, 1)
        glazing = (alpha > 192) & (g > 40) & (r-g < 10) & (b-g < 10)
        y, x = np.nonzero(glazing)
        block = (x//24 + 3*(y//31)) % 7
        lights = np.zeros(glazing.shape, np.uint8)
        lights[y, x] = np.select([block < 2, block < 4], [1, 2], default=0)
        night = Image.frombytes("P", result.size, lights.tobytes())
        night.putpalette([0,0,0, 243,205,142, 209,217,195])
        night.save(target / ("windows-" + mode + ".png"), transparency=bytes([0,195,137]), optimize=True)

    # The landmark has two freestanding shells. A separate, tighter frame preserves
    # their open arch, narrow feet and continuous fluting at pedestrian zoom.
    for obj in baked.objects:
        if obj != camera:
            obj.hide_render = True
    shells = []
    for name in ("East fluted shell", "West fluted shell"):
        ev = source.objects[name].evaluated_get(graph)
        mesh = bpy.data.meshes.new_from_object(ev, depsgraph=graph)
        mesh.transform(ev.matrix_world)
        for mat in mesh.materials:
            if mat:
                mat.diffuse_color = (.44,.52,.54,1)
        baked.collection.objects.link(bpy.data.objects.new("Tower " + name, mesh))
        shells.append(mesh)
    camera.location = (166.111, -135, 600)
    camera_data.ortho_scale = 52
    baked.render.resolution_x = 36*18
    baked.render.resolution_y = 52*18
    previous = 0
    for mode, elevation in (("flat", 0), ("subtle", .98), ("enhanced", 1.46)):
        delta = (elevation-previous)/2.0902826968889388
        shear = Matrix.Identity(4)
        shear[1][2] = delta
        for mesh in shells:
            mesh.transform(shear)
            mesh.update()
        previous = elevation
        baked.render.filepath = str(Path(work) / ("tower-" + mode + ".png"))
        bpy.ops.render.render(write_still=True, scene=baked.name)
        tower = Image.open(baked.render.filepath).convert("RGBA")
        bounds = tower.getbbox()
        if not bounds:
            raise RuntimeError("Landmark shells missing")
        values = np.array(tower)
        values[:, :, :3] = np.clip(42 + 1.27*values[:, :, :3],0,250).astype(np.uint8)
        values[values[:,:,3] == 0] = 0
        Image.fromarray(values).save(target / ("tower-" + mode + ".png"),optimize=True)
