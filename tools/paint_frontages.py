"""Paint the surveyed south-facing planes on the registered seven-pixels/metre GLB bake.
Called after bake_oblique.mjs. All coordinates refer to that bake, including the door centres.
The original alpha and height map remain the silhouette and the depth authority.
"""
import math
from pathlib import Path
from PIL import Image, ImageDraw, ImageChops


def glass(width, height, bays, *, interior=False, fins=False):
    """One lighting composition across the entire facade, then the structural framing."""
    wall = Image.new("RGB", (width, height))
    d = ImageDraw.Draw(wall)
    for y in range(height):
        t = y / height
        if interior:
            col = tuple(round(v + t * shift) for v, shift in zip((47, 64, 70), (34, 29, 17)))
        else:
            col = tuple(round(v - t * shift) for v, shift in zip((176, 202, 209), (82, 59, 60)))
        d.line((0, y, width, y), fill=col)
    if interior:
        for bay in range(bays):
            x = round((bay + .12) * width / bays)
            if bay % 5 in (1, 2):
                d.rectangle((x, height*.32, x+width/bays*.53, height*.78), fill="#9d8e78")
                d.rectangle((x+1, height*.43, x+width/bays*.47, height*.67), fill="#536361")
            if bay % 3 == 1:
                d.line((x, height*.21, x+width/bays*.51, height*.21), fill="#edd6aa", width=2)
    else:
        # Pale sky and the distant tree line are reflected by neighbouring panes together.
        d.polygon([(0,height*.56),(width*.17,height*.39),(width*.30,height*.48),
                   (width*.54,height*.12),(width*.75,height*.24),(width,height*.04),
                   (width,height*.22),(width*.73,height*.38),(width*.55,height*.27),
                   (width*.32,height*.62),(width*.16,height*.54),(0,height*.72)], fill="#bbced0")
        horizon = [(x,height*(.77+.07*math.sin(x/26)+.045*math.sin(x/8))) for x in range(0,width+9,8)]
        d.polygon([*horizon,(width,height),(0,height)],fill="#708b89")
    for i in range(1,bays):
        x=round(i*width/bays)
        d.line((x,0,x,height),fill="#526973",width=2 if fins and i%3==0 else 1)
        if fins and i%3==0:
            d.rectangle((x-3,0,x-1,height),fill="#d1d1bf")
            d.line((x+2,0,x+2,height),fill="#849494")
    if height>27:
        for pos in ([.68] if interior else [.52,.82]):
            y=round(height*pos)
            d.line((0,y,width,y),fill="#798c91")
            d.line((0,y+1,width,y+1),fill="#bac4bc")
    return wall


def plane(im, image, left, top, shear=.23, slope=0):
    # Inverse of the model's elevation shear, with a measured baseline slope on the library wing.
    width,height=image.size
    det=1-shear*slope
    x0=(left-shear*top)/det
    y0=(top-slope*left)/det
    layer=image.convert("RGBA").transform(im.size, Image.Transform.AFFINE,
        (1/det,-shear/det,-x0,-slope/det,1/det,-y0),Image.Resampling.BILINEAR)
    im.alpha_composite(layer)


def portal(im,x,y,width,height,red=False):
    d=ImageDraw.Draw(im)
    a,b=x-width//2,x+width//2
    stone,face,under=("#98504a","#b46452","#653c3a") if red else ("#c3bba4","#e2d8bc","#474c49")
    d.polygon([(a-6,y-height-4),(b-6,y-height-4),(b+2,y-height),(a,y-height)],fill=face)
    d.polygon([(a,y-height),(b+2,y-height),(b+2,y-height+5),(a,y-height+5)],fill=stone)
    d.polygon([(a,y-height+5),(b+2,y-height+5),(b-1,y-height+9),(a+3,y-height+9)],fill=under)
    for j in (a,b-3):
        d.polygon([(j,y-height+5),(j+4,y-height+5),(j+5,y),(j+1,y)],fill=stone)
        d.line((j+4,y-height+6,j+5,y),fill=under,width=1)


def library(im):
    plane(im,glass(491,52,23,fins=True),119,393,slope=-.010)
    plane(im,glass(573,48,25,interior=True,fins=True),40,455,slope=-.026)
    # Shadow line of upper gallery, end fins and the shallow reading-room canopy.
    d=ImageDraw.Draw(im)
    d.polygon([(37,451),(618,436),(621,441),(39,457)],fill="#ced0bd")
    d.polygon([(39,457),(621,441),(620,445),(40,461)],fill="#54676b")
    portal(im,315,498,126,23)
    d.polygon([(245,478),(369,474),(378,478),(252,484)],fill="#9dafac")
    d.line((253,484,378,478),fill="#e3debe",width=2)
    d.polygon([(253,485),(378,480),(375,484),(254,489)],fill="#43575b")


def innovation(im):
    # The inset between the west stair core and the longer glazed south wing.
    plane(im,glass(144,49,6,interior=True),130,331)
    plane(im,glass(554,51,23,fins=True),392,302)
    plane(im,glass(652,26,23,interior=True),313,352)
    d=ImageDraw.Draw(im)
    d.polygon([(386,295),(946,295),(952,301),(391,301)],fill="#eee6ce")
    d.polygon([(391,301),(952,301),(950,308),(393,308)],fill="#798784")
    d.polygon([(312,350),(969,350),(969,354),(314,357)],fill="#646456")
    for x in [339,391,555,689,823,949]:
        d.polygon([(x,352),(x+5,352),(x+7,378),(x+2,378)],fill="#d2c6ad")
    # The recessed stair core turns away from the pool wing; split the lit cheek
    # from the dark soffit so the step still reads at the walking zoom.
    d.polygon([(302,289),(318,287),(337,346),(321,352)],fill="#978f80")
    for j in range(5):
        x=150+j*19
        d.polygon([(x,320),(x+4,320),(x+13,360),(x+9,360)],fill="#cec7b3")
    portal(im,483,378,76,27)


def sports(im):
    # The two uninterrupted dark apertures sit inside the pale long-span frame.
    plane(im,glass(639,24,21),30,305)
    plane(im,glass(608,21,19,interior=True),53,345)
    plane(im,glass(307,32,12),720,324)
    plane(im,glass(977,21,36,interior=True),42,380)
    d=ImageDraw.Draw(im)
    d.polygon([(15,370),(1027,370),(1040,376),(25,376)],fill="#e9e6d5")
    d.polygon([(25,376),(1040,376),(1034,383),(28,385)],fill="#53676c")
    for x in range(48,1010,62):
        d.polygon([(x,382),(x+4,382),(x+7,401),(x+2,401)],fill="#c2bdac")
        d.line((x+6,401,x+10,403),fill="#798780",width=2)
    # Photo "体育馆朝南2": white blade walls interrupt the horizontal ribbon, with
    # narrow blue-grey louvres recessed between their warm side reveals.
    for x,w in [(186,50),(443,63),(769,37)]:
        d.polygon([(x,299),(x+w,299),(x+w+16,369),(x+16,369)],fill="#d8d8cd")
        d.polygon([(x+w,299),(x+w+4,297),(x+w+20,366),(x+w+16,369)],fill="#929e9d")
    for x1,x2 in [(57,180),(288,429),(545,657)]:
        for y in [311,318,325,345,352]:
            dx=(y-305)*.22
            d.line((x1+dx,y,x2+dx,y),fill="#84969c",width=2)
    portal(im,580,405,81,22)


def residence(im):
    d=ImageDraw.Draw(im)
    for x,base in [(70,560),(249,560),(403,560)]:
        width=150 if x<400 else 266
        plane(im,glass(width,22,max(5,width//20),interior=True),x,base-23)
    # Glazed stair landing and floor slabs interrupt the small repeating windows.
    plane(im,glass(25,97,2,interior=True),218,441)
    d=ImageDraw.Draw(im)
    for floor in range(4):
        y=454+floor*22;x=220+floor*5
        d.line((x,y+10,x+20,y-1),fill="#c8c5af",width=3)
        d.line((x+1,y+14,x+21,y+3),fill="#779498",width=1)
    portal(im,391,551,48,42,red=True)
    for x in (172,506,607):
        portal(im,x,560,31,19)


PAINTERS={"11":library,"03":innovation,"12":sports,"15AB":residence}


def paint(directory):
    for group,painter in PAINTERS.items():
        path=directory/(group+".png")
        original=Image.open(path).convert("RGBA")
        alpha=original.getchannel("A")
        painter(original)
        original.putalpha(alpha)
        # Reserve a transparent palette entry for ObliqueBuildings' shared day/night raster.
        indexed=original.convert("RGB").quantize(255,dither=Image.Dither.NONE)
        palette=indexed.getpalette()
        indexed.putpalette(palette+[0]*(768-len(palette)))
        indexed.paste(255, mask=alpha.point(lambda a: 255 if a==0 else 0))
        indexed.save(path,transparency=255,optimize=True)
        with Image.open(path) as saved:
            silhouette=alpha.point(lambda a: 255 if a else 0)
            if ImageChops.difference(silhouette,saved.convert("RGBA").getchannel("A")).getbbox():
                raise ValueError(f"Palette encoding changed the silhouette of {group}")


if __name__=="__main__":
    paint(Path(__file__).resolve().parents[1]/"data/campus-model/oblique")
