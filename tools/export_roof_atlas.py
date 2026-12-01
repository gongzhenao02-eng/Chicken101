"""Run in Blender with the campus model open and '-- /path/to/model-roofs.png'.

Rasterize only upward elevated faces assigned the packed campus-surfaces image.
Sample each face's own UVs, including remapped UV islands. Atlas XY is in model
meters, west=-405, north=318, 3 pixels/meter, rows running south.
"""
import struct
import sys
import zlib
from pathlib import Path

import bpy
import numpy as np


def png_chunk(tag, data):
    return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data))


def save_indexed(path, indices):
    # Four restrained ink washes preserve warm roofing, blue glazing and green roofs.
    colors = [(0, 0, 0)]
    tones = [
        [(69, 82, 87), (155, 165, 166), (230, 230, 216)],
        [(80, 75, 68), (172, 159, 140), (239, 231, 204)],
        [(53, 78, 90), (126, 155, 169), (216, 226, 226)],
        [(64, 81, 69), (142, 161, 135), (218, 224, 202)],
    ]
    for ramp in tones:
        for k in range(60):
            t = k / 59 * 2
            i = min(1, int(t))
            colors.append(tuple(round(a + (b-a)*(t-i)) for a, b in zip(ramp[i], ramp[i+1])))
    height, width = indices.shape
    rows = np.pad(indices, ((0, 0), (1, 0))).tobytes()
    header = struct.pack(">IIBBBBB", width, height, 8, 3, 0, 0, 0)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + png_chunk(b"IHDR", header)
                     + png_chunk(b"PLTE", bytes(c for entry in colors for c in entry))
                     + png_chunk(b"tRNS", b"\0") + png_chunk(b"IDAT", zlib.compress(rows, 9))
                     + png_chunk(b"IEND", b""))


def main():
    image = bpy.data.images["campus-surfaces"]
    iw, ih = image.size
    linear = np.empty(iw * ih * image.channels, np.float32)
    image.pixels.foreach_get(linear)
    source = linear.reshape(ih, iw, image.channels)[:, :, :3]
    # This packed byte image's buffer stores the source-channel values (sRGB).
    source = np.uint8(np.clip(source, 0, 1) * 255)
    ppm = 3
    atlas = np.zeros((636*ppm, 810*ppm), np.uint8)
    depth = np.full(atlas.shape, -np.inf, np.float32)
    faces = 0
    for obj in bpy.context.scene.objects:
        if obj.type != "MESH" or not any(c.name[:2].isdigit() for c in obj.users_collection):
            continue
        mesh = obj.data
        if not mesh.uv_layers.active:
            continue
        slots = {i for i, slot in enumerate(obj.material_slots) if slot.name.startswith("Aerial")}
        if not slots:
            continue
        mesh.calc_loop_triangles()
        uv_layer = mesh.uv_layers.active.data
        for tri in mesh.loop_triangles:
            if tri.material_index not in slots or (obj.matrix_world.to_3x3() @ tri.normal).normalized().z < .65:
                continue
            world = np.array([list(obj.matrix_world @ mesh.vertices[k].co) for k in tri.vertices])
            if world[:, 2].min() < 2:
                continue
            px, py = (world[:, 0]+405)*ppm, (318-world[:, 1])*ppm
            x0, x1 = max(0, int(px.min())), min(atlas.shape[1], int(px.max())+1)
            y0, y1 = max(0, int(py.min())), min(atlas.shape[0], int(py.max())+1)
            if x1 <= x0 or y1 <= y0:
                continue
            x, y = np.meshgrid(np.arange(x0, x1)+.5, np.arange(y0, y1)+.5)
            det = (py[1]-py[2])*(px[0]-px[2]) + (px[2]-px[1])*(py[0]-py[2])
            if abs(det) < 1e-6:
                continue
            a = ((py[1]-py[2])*(x-px[2]) + (px[2]-px[1])*(y-py[2]))/det
            b = ((py[2]-py[0])*(x-px[2]) + (px[0]-px[2])*(y-py[2]))/det
            c = 1-a-b
            z = a*world[0, 2] + b*world[1, 2] + c*world[2, 2]
            zbuf = depth[y0:y1, x0:x1]
            valid = (a >= -1e-8) & (b >= -1e-8) & (c >= -1e-8) & (z >= zbuf)
            if not np.any(valid):
                continue
            zbuf[valid] = z[valid]
            uv = np.array([list(uv_layer[k].uv) for k in tri.loops])
            tex = np.column_stack((a[valid], b[valid], c[valid])) @ uv
            u = np.clip((tex[:, 0]*iw).astype(int), 0, iw-1)
            v = np.clip((tex[:, 1]*ih).astype(int), 0, ih-1)
            r, g, blue = source[v, u].astype(float).T
            lum = np.clip((.24*r + .63*g + .13*blue - 13)/227, 0, 1)
            ramp = np.select([r-blue > 11, blue-r > 10, (g-r > 6) & (g-blue > 4)], [1, 2, 3], default=0)
            atlas[y0:y1, x0:x1][valid] = 1 + ramp*60 + np.rint(lum*59).astype(int)
            faces += 1
    if not faces:
        raise RuntimeError("No elevated textured faces found")
    target = Path(sys.argv[sys.argv.index("--")+1])
    save_indexed(target, atlas)
    print(f"Roof atlas: {faces} faces, {np.count_nonzero(atlas)} opaque pixels, {target.stat().st_size} bytes")


main()
