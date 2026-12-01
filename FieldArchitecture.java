import java.awt.*;
import java.awt.geom.*;

/** Elevations folded into the walking map, based on the November campus photo set. */
final class FieldArchitecture {
    private static final Color IVORY = new Color(0xf0e3c9), REVEAL = new Color(0x526168);
    private static final Color BRONZE = new Color(0x877966), METAL = new Color(0xc2cbc7);
    private static final Color GLINT = new Color(241, 246, 235, 134);

    private FieldArchitecture() { }

    static void innovation(Graphics2D g, double w, double h) {
        stone(g, 0, 0, w, h);
        // The north-facing lobby at world x=630 joins the existing door and pool walk.
        double lobby = 206;
        glass(g, 0, 12, w, 26, 6, false);
        box(g, REVEAL, 0, 38, w, 5);
        for (double x = 5; x < w; x += 13) {
            box(g, METAL, x, 38, 1.6, 5);
        }
        stone(g, lobby - 22, 8, 44, 46);
        glass(g, lobby - 17, 10, 34, 36, 5.5, true);
        // Foreshortened ceiling beams are visible through the top of the atrium glazing.
        g.setColor(new Color(47,65,64,155));
        g.setStroke(new BasicStroke(.65f));
        for (int offset=-14;offset<=14;offset+=7) {
            g.draw(new Line2D.Double(lobby+offset,10,lobby+offset*.68,16.5));
        }
        box(g, new Color(0x695c51), lobby - 21, 9, 42, 2.8);
        box(g, IVORY, lobby - 18, 44, 36, 1);
        box(g, CampusSurfaces.ROOF, 1, 54, w - 2, h - 62);
        clerestory(g, 17, 60, 49);
        clerestory(g, w - 76, 58, 51);
        glass(g, 1, h - 23, w - 2, 16, 7, false);
    }

    static void academic(Graphics2D g, double w, double h) {
        stone(g, 0, 0, w, h);
        // West-facing stone fins alternate with deep glazed reveals on each wing.
        for (double y = 7; y < h; y += 25) {
            double left = y < h * .36 ? 0 : w * .55;
            glass(g, left + 2, y, 22, 19, 7, false);
            box(g, IVORY, left, y - 2, 26, 2.1);
            box(g, BRONZE, left + 23, y, 1.2, 19);
        }
        glass(g, w * .21, 7, w * .53, 16, 7, false);
        for (double px=w*.24;px<w*.82;px+=9) {
            box(g, BRONZE, px+.7, 25, 1.2, h*.36-28);
            box(g, IVORY, px, 25, 1, h*.36-28);
        }
        glass(g, 23, h * .36 - 25, 54, 22, 7.2, true);
        glass(g, w * .57, h - 28, w * .37, 23, 6.8, true);
        clerestory(g, w * .72, h * .49, 17);
        box(g, CampusSurfaces.ROOF, w * .40, 26, w * .43, 17);
    }

    static void conference(Graphics2D g, double w, double h) {
        stone(g, 0, 0, w, h);
        // The pale frames continue around the long, stepped lakeside wing.
        for (double y = 9; y < h; y += 22) {
            glass(g, 1, y, w - 2, 13.5, 8, false);
            box(g, IVORY, 0, y - 1.2, w, 1.8);
            for (double x = 8; x < w; x += 18) {
                box(g, IVORY, x, y, 2.8, 14);
                box(g, BRONZE, x + 2.8, y, .7, 14);
            }
        }
        glass(g, 18, 20, 57, 28, 6.4, true);
        glass(g, w - 59, h - 36, 48, 29, 6.4, true);
    }

    static void service(Graphics2D g, double w, double h) {
        stone(g, 0, 0, w, h);
        box(g, CampusSurfaces.ROOF, 4, 3, w - 8, h * .40);
        glass(g, 1.7, h * .48, w - 3.4, h * .39, 8.4, false);
        box(g, REVEAL, 1, h * .87, w - 2, h * .13);
        box(g, IVORY, 0, h * .47, w, 1.4);
        for (double x = 8; x < w; x += 28) {
            box(g, METAL, x, h * .87, 1.5, h * .13);
        }
    }

    static void residence(Graphics2D g, double w, double h) {
        stone(g, 0, 0, w, h);
        for (double y : new double[]{9, h - 29}) {
            for (double x = 4; x < w; x += 12.5) {
                glass(g, x, y, 8.3, 12.4, 4.15, false);
                box(g, IVORY, x - .5, y + 12.4, 9.4, 1);
            }
        }
        // Tall glazed entrance set between narrow wings and a pale projecting surround.
        double entry = 561 - 315;
        stone(g, entry - 13, h - 34, 26, 34);
        glass(g, entry - 10.4, h - 32, 20.8, 26.5, 5, true);
        box(g, REVEAL, entry - 7, h - 5, 14, 5);
    }

    static void pavilion(Graphics2D g) {
        box(g,CampusSurfaces.GRANITE,-26,-15,52,32);
        box(g,REVEAL,-20,-7,40,21);
        glass(g,-18.8,-6,37.6,19.4,6.2,false);
        // Recess the glass behind the low, wide fascia visible from the west approach.
        box(g,new Color(65,77,76),-19.1,-5.4,38.2,2.3);
        box(g,new Color(230,207,163),-19,-3.2,38,.32);
        for(double x:new double[]{-21,-8,8,20}) {
            box(g,new Color(98,109,109),x+.35,-3.5,1.05,18.4);
            box(g,new Color(228,219,191),x-.35,-3.5,.7,18.8);
            box(g,new Color(151,157,146),x-.75,15,2.3,.62);
        }
        var roof=CampusInk.path(-27,-14,-18,-17,18,-17,27,-14,25,-5.4,-24,-5.4);
        g.setPaint(new GradientPaint(-17,-17,new Color(156,167,159),14,-5,new Color(101,118,123)));
        g.fill(roof);
        Graphics2D seams=(Graphics2D)g.create();
        seams.clip(roof);
        seams.setStroke(new BasicStroke(.17f));
        seams.setColor(new Color(211,214,197,120));
        for (int x=-30;x<31;x+=4) seams.draw(new Line2D.Double(x,-18,x-1.7,-5));
        seams.dispose();
        g.setColor(new Color(48,64,73));
        g.fill(CampusInk.path(-26,-6,26,-6,22,-2.6,-22,-2.6));
        box(g,new Color(225,219,194),-26,-6.3,52,.55);
        box(g,new Color(116,132,133),-26,-5.75,52,.55);
        box(g,IVORY,-22,15.8,44,.75);
    }

    private static void stone(Graphics2D g, double x, double y, double w, double h) {
        box(g, CampusSurfaces.LIMESTONE, x, y, w, h);
        box(g, IVORY, x, y, w, 1.1);
    }

    private static void clerestory(Graphics2D g, double x, double y, double w) {
        box(g, new Color(90, 107, 105, 85), x+1.4, y+1.8, w, 7);
        glass(g, x, y, w, 6, 4.7, false);
        box(g, IVORY, x, y-.5, w, .8);
    }

    static void glass(Graphics2D target, double x, double y, double w, double h, double bay, boolean framed) {
        if (!target.hitClip((int)Math.floor(x)-2,(int)Math.floor(y)-2,(int)Math.ceil(w)+4,(int)Math.ceil(h)+4)) return;
        if (framed) box(target, IVORY, x-1.3, y-1.3, w+2.6, h+2.6);
        Graphics2D g = (Graphics2D)target.create();
        Rectangle2D face = new Rectangle2D.Double(x,y,w,h);
        g.clip(face);
        g.translate(x,y);
        g.setPaint(new LinearGradientPaint(0,0,0,(float)h,new float[]{0,.48f,.72f,1},
                new Color[]{new Color(0x6f8f9d),new Color(0xbbced0),new Color(0xcdd6c5),new Color(0x647b76)}));
        g.fill(new Rectangle2D.Double(0,0,w,h));
        // Reflected rooflines, soft tree silhouettes, and narrow sky stripes span several panes.
        for (double left = -6; left < w; left += 34) {
            g.setColor(new Color(239,242,222,63));
            g.fill(CampusInk.path(left,0,left+3.4,0,left+12,h,left+5,h));
            double horizon = h * (.78+.08*Math.sin(x*.31+y*.17+left));
            g.setColor(new Color(78,95,97,72));
            g.fill(new Rectangle2D.Double(left,horizon,19,h-horizon));
            g.setColor(new Color(225,220,192,95));
            g.fill(new Rectangle2D.Double(left,horizon,19,.52));
            g.setColor(new Color(57,81,71,88));
            for (int i=0;i<7;i++) {
                double rise = h * (.14 + .083*Math.sin(left*.81+i*2.3+y));
                g.fill(new Ellipse2D.Double(left+15+i*2.5,h-rise,5.5,rise*1.5));
            }
        }
        for (double px=0; px<w; px+=bay) {
            box(g, REVEAL, px, 0, .48, h);
            box(g, GLINT, px+.5, 0, .24, h);
        }
        box(g, REVEAL, 0, h*.51, w, .43);
        box(g, GLINT, 0, h*.51+.45, w, .24);
        box(g, REVEAL, 0, h-.75, w, .75);
        g.dispose();
    }

    static void box(Graphics2D g, Paint paint, double x, double y, double w, double h) {
        g.setPaint(paint);
        g.fill(new Rectangle2D.Double(x,y,w,h));
    }
}
