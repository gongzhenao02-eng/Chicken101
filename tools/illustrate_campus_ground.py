"""Bake continuous ground finishes from hand-traced paths on the registered model orthophoto.

Trace coordinates correspond to a 750 x 589 view of the complete packed campus-surfaces
image. They use its UVs. Metric building, court and garden polygons retain their own XYs.
"""
import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFilter
from shapely import union_all
from shapely.geometry import GeometryCollection, LineString, Polygon


def sampled(points, smooth):
    pts = list(zip(points[::2], points[1::2]))
    if not smooth:
        return pts
    # Corner cutting retains the end tie-ins and rounds long curved planting margins.
    for _ in range(3):
        mid = []
        for (ax, ay), (bx, by) in zip(pts, pts[1:]):
            mid.extend([(.78*ax+.22*bx,.78*ay+.22*by),(.22*ax+.78*bx,.22*ay+.78*by)])
        pts = [pts[0], *mid, pts[-1]]
    return pts


def lane(width, *coordinates, smooth=False):
    return LineString(sampled(coordinates,smooth)).buffer(width/2,quad_segs=10,join_style="round")


def plot(*coordinates):
    return Polygon(list(zip(coordinates[::2],coordinates[1::2])))


def compound(rings, uv):
    s = GeometryCollection()
    for ring in rings:
        s = s.symmetric_difference(Polygon([uv(p) for p in ring]).buffer(0))
    return s


def merged(shapes):
    return union_all([s for s in shapes if not s.is_empty])


def coverage(shape,size):
    out=Image.new("L",size)
    draw=ImageDraw.Draw(out)
    def vertices(ring):
        return [(x*size[0]/750,y*size[1]/589) for x,y in ring.coords]
    def add(s):
        if s.geom_type=="Polygon":
            draw.polygon(vertices(s.exterior),fill=255)
            for hole in s.interiors: draw.polygon(vertices(hole),fill=0)
        elif hasattr(s,"geoms"):
            for part in s.geoms: add(part)
    add(shape)
    return out


def bake(geo,xy,size,folder,orthophoto):
    w,h=size
    uv=lambda point: xy(point,(750,589))
    bld=[compound(b["footprint"],uv) for b in geo["buildings"].values()]
    grounds={g["object"]:compound(g["rings"],uv) for g in geo["grounds"]}
    # Roads follow their center in the overhead, including where the crown hides a margin.
    roads=merged([
        lane(6.4, 9,148, 110,124, 228,102, 340,82, 458,68, 530,62, 740,60,smooth=True),
        lane(5.2, 13,150, 20,204, 30,262, 43,321, 52,380, 65,452, 79,528,smooth=True),
        lane(5.3, 77,526, 165,517, 288,506, 405,496, 489,490, 608,490, 745,484,smooth=True),
        lane(6.1, 736,65, 739,121, 738,198, 736,250, 738,326, 739,398, 741,485,smooth=True),
        lane(5.6, 31,276, 62,272, 95,269, 119,266,smooth=True),
        lane(5.6, 77,302, 91,299, 109,294, 124,289,smooth=True),
        lane(5.6, 90,296, 94,339, 102,393, 109,437, 120,465, 145,483, 165,484, 190,466,
             213,453, 267,456, 314,456, 344,451, 401,453, 432,440, 466,437, 494,438,smooth=True),
        lane(5.6, 558,440, 591,438, 622,450, 663,449, 711,454, 739,453,smooth=True),
        # The south forecourt has a continuous vehicle loop around the stone map inset.
        lane(5.9, 488,440, 510,440, 548,440, 565,440),
        lane(5.7, 488,440, 494,440, 497.8,444, 497.8,451, 497.8,479, 497.8,486,
             494,490, 486,490,smooth=True),
        lane(5.7, 568,440, 561,440, 558.1,445, 558.1,451, 558.1,479, 558.1,485,
             562,489, 570,489,smooth=True),
        lane(5.4, 20,273, 40,274, 68,267, 66,247, 60,231, 43,208, 39,189, 43,171, 57,156,
             83,153, 144,154, 190,154, 233,153, 258,151, 261,126, 260,116,smooth=True),
        lane(5.8, 229,151, 236,147, 237,120, 240,112, 310,99, 374,91, 446,85, 495,83,
             575,82, 654,82, 704,81, 718,81, 723,86, 724,94,smooth=True),
        lane(4.6, 258,151, 260,186, 258,211, 251,219, 220,219,smooth=True),
        lane(4.9, 722,83, 724,126, 724,180, 726,231, 730,241,smooth=True),
        lane(5.4, 619,241, 657,243, 697,242, 733,242,smooth=True),
    ])
    paved=[s.buffer(2.6,quad_segs=8,join_style="round") for s in bld]
    paved.extend(s for g in geo["grounds"] if g["kind"] in
                 ("plaza","forecourt","path","apron","garden","boardwalk","pavilion_deck","track","tennis_north",
                  "tennis_south","basketball") for s in [grounds[g["object"]]])
    # Shared axial walks and plazas. Original clear openings in the greens stay visible.
    paved.extend([
        lane(7.6, 329,145, 331,213, 333,272, 332,332, 333,381, 333,450,smooth=True),
        lane(5.2, 406,98, 405,155, 405,223, 405,291, 405,375, 404,445,smooth=True),
        lane(5.7, 514,83, 515,125, 514,165, 515,207, 511,240,smooth=True),
        lane(5.5, 620,83, 621,128, 620,175, 621,225, 620,244,smooth=True),
        lane(5.6, 570,241, 569,284, 563,318, 563,379, 562,436,smooth=True),
        lane(5.9, 493,284, 493,337, 493,381, 493,437),
        lane(5.0, 618,290, 619,325, 619,370, 618,405, 619,445),
        lane(5.5, 729,289, 730,330, 731,385, 730,449),
        lane(7, 340,241, 403,241, 467,242, 512,241, 570,241, 617,241, 638,241),
        lane(5.5, 336,284, 394,284, 407,284, 449,285, 491,285, 563,285, 621,291, 731,291),
        lane(4.5, 336,317, 406,317, 435,317),
        lane(4.5, 336,360, 406,360),
        lane(6, 334,378, 366,378, 408,378, 491,378, 562,378, 619,378, 729,380),
        lane(5, 492,437, 563,437),
        lane(3.5, 405,122, 454,122, 498,121, 513,121, 553,121, 619,120),
        lane(4.7, 405,165, 441,165, 496,165, 515,165, 555,165, 620,163),
        lane(4.6, 402,207, 445,208, 493,209, 515,207, 550,207, 619,206),
        lane(3.0, 457,121, 457,137), lane(3.0, 567,122, 567,143),
        lane(3.0, 448,166, 449,180), lane(3.0, 566,165, 566,183),
        lane(4.6, 329,155, 368,155, 404,155),lane(4.2, 331,204, 397,204, 407,202),
        lane(5, 57,212, 103,212, 148,213, 184,214, 211,213, 251,212),
        lane(3.5, 109,155, 109,180, 108,211),lane(3.5, 173,155, 173,187, 174,212),
        lane(4.0, 44,203, 65,206, 88,206, 91,185, 98,180, 112,181,smooth=True),
        lane(3.5, 69,226, 103,225, 135,225, 179,225, 209,225, 255,223),
        lane(4, 37,275, 88,275, 121,275, 147,274, 186,274, 222,273, 254,274),
        lane(3.4, 122,269, 134,296, 141,334, 151,372, 156,397),
        lane(3.4, 240,273, 246,306, 248,352, 249,382),
        # The game's academic west threshold connects to the measured lake-edge walk.
        lane(3.2, 278.85,314.74, 261,314.74, 246.45,314.74),
        # North lobby axis separates the two water basins in the model orthophoto.
        lane(4.2, 237.78,380.15, 237.78,402.11),
        lane(4.4, 155,381, 193,380, 230,380, 272,379, 330,379),
        lane(4.1, 151,432, 178,435, 212,436, 272,437, 324,439),
        lane(5.5, 230,436, 226,455, 231,481, 238,512,smooth=True),
        lane(3.8, 157,453, 157,473, 173,480, 193,467,smooth=True),
        lane(3.0, 85,302, 92,333, 99,365, 104,392, 115,400,smooth=True),
        lane(3.5, 625,342, 652,341, 692,342, 723,340),
        lane(3.7, 622,409, 651,407, 689,408, 724,412),
        lane(5.5, 528.65,426, 528.65,444),lane(5.5,528.65,484,528.65,511),
        plot(492,244,568,244,568,324,493,324),plot(563,381,611,382,614,434,563,434),
        plot(239,242,322,241,323,275,246,275),plot(403,229,490,228,496,250,403,250),
        plot(146,388,190,388,190,435,150,434),
    ])
    paving=merged(paved)
    # Preserve open lawn polygons explicitly modeled by the architect.
    lawns=merged([grounds[g["object"]] for g in geo["grounds"] if g["kind"]=="lawn"])
    paving=paving.difference(lawns)
    # Gentle grass colour over the entire site. Avoid periodic tile seams and disconnected classes.
    rng=np.random.default_rng(20261201)
    def noise(cols, amplitude):
        field=Image.fromarray(rng.integers(0,256,(max(2,round(cols*h/w)),cols),dtype=np.uint8))
        return (np.asarray(field.resize(size,Image.Resampling.BICUBIC),dtype=np.float32)-127.5)*(amplitude/127.5)
    broad=noise(13,3.4)+noise(51,1.6)
    grain=rng.normal(0,.8,(h,w)).astype(np.float32)
    yy,xx=np.ogrid[:h,:w]
    # Low-contrast mowing direction follows the same surface through the entire lawn.
    turf=broad+grain+.83*np.sin((xx*.82+yy*.29)/(w/750*6.4))
    base=np.array([148,170,127])[None,None,:]+turf[:,:,None]
    im=Image.fromarray(np.uint8(np.clip(base,0,255)))
    # Render each union once. Continuous kerbs taper around junctions with no internal seams.
    def mask(shape):
        hi=(int(w*1.5),int(h*1.5))
        return coverage(shape,hi).resize(size,Image.Resampling.LANCZOS)
    def material(color,detail,band):
        pixels=np.array(color)[None,None,:]+detail[:,:,None]
        im.paste(Image.fromarray(np.uint8(np.clip(pixels,0,255))),mask=band)
    pave_mask=mask(paving)
    asphalt_mask=mask(roads)
    material([119,145,112],broad*.5,mask(paving.buffer(.53)))
    material([190,193,176],broad*.4,mask(paving.buffer(.32)))
    module=w/750
    joint=((yy/(module*3.1))%1 < .065)|(((xx/(module*6.2)+(yy//(module*3.1)%2)*.5)%1)<.038)
    material([214,212,198],broad*.48+grain*.65-joint*3.2,pave_mask)
    material([159,171,153],broad*.3,mask(roads.buffer(1.17)))
    material([203,203,185],broad*.27,mask(roads.buffer(.65)))
    material([127,136,133],broad*.38+grain*.95,asphalt_mask)
    # Flat, measured forecourt finish. Only the central stone mosaic samples the model's image.
    # All adjacent turf and traffic surfaces come from continuous shapes.
    inset=plot(509.4,457.1,548.4,457.1,548.4,474.7,509.4,474.7)
    material([178,182,167],broad*.35+grain*.5,mask(inset))
    material([140,157,120],broad*.50,mask(inset.buffer(-1.15,join_style="mitre")))
    face=plot(511.7,461.0,546.0,461.0,546.0,469.2,511.7,469.2)
    mosaic=orthophoto.convert("RGB").resize(size,Image.Resampling.LANCZOS)
    mosaic=Image.blend(mosaic,Image.new("RGB",size,(192,190,174)),.35)
    im.paste(mosaic,mask=mask(face))
    # Use the identical finished surfaces for tree/club placement and the map road overlay.
    mask_map=Image.new("P",size,1)
    mask_map.putpalette([0,0,0,255,0,0,0,255,0]+[0]*759)
    mask_map.paste(0,mask=pave_mask.point(lambda v:255 if v>=128 else 0))
    mask_map.paste(2,mask=asphalt_mask.point(lambda v:255 if v>=128 else 0))
    mask_map.resize((1280,round(1280*h/w)),Image.Resampling.NEAREST).save(folder/"landcover.png",optimize=True)
    edge=ImageChops.subtract(asphalt_mask,asphalt_mask.filter(ImageFilter.MinFilter(5)))
    overlay=Image.new("RGBA",size,(58,88,81,0))
    overlay.putalpha(edge.point(lambda v:v*2//3))
    overlay.resize((1280,round(1280*h/w)),Image.Resampling.LANCZOS).save(folder/"road-edges.png",optimize=True)
    return im
