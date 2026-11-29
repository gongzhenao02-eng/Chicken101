import java.awt.*;
import java.awt.geom.*;
import java.util.List;

/** Public outdoor spaces drawn relative to the existing doors, paths and parking symbols. */
final class CampusCourts {
    static final List<Rectangle2D> BASINS = List.of(
            new Rectangle2D.Double(546,889,76,15), new Rectangle2D.Double(638,889,92,15));
    private static final Color EDGE = new Color(0xe1e0ce), STEEL = new Color(0x526766);
    private CampusCourts() { }

    static void draw(Graphics2D g, Rectangle2D view) {
        if (view.intersects(540,882,196,26)) {
            box(g, CampusSurfaces.GRANITE, 541,884,194,22);
        }
        if (view.intersects(642,673,40,110)) {
            box(g, CampusSurfaces.GRANITE, 642,673,40,110);
            for (int y = 682; y <= 766; y += 21) {
                planter(g, 647,y,6,6);
                bistroSet(g, 666,y+1);
            }
        }
        if (view.intersects(318,552,76,27)) {
            box(g, CampusSurfaces.GRANITE, 318,552,76,25);
            planter(g, 322,555,21,4);
            planter(g, 362,555,25,4);
            for (int x=320;x<390;x+=12) box(g, EDGE,x,565,.7,12);
        }
        if (view.intersects(442,424,65,71)) {
            box(g, CampusSurfaces.GRANITE, 450,424,16,69);
            planter(g, 443,430,5.5,23);
            planter(g, 469,435,5.5,23);
            bikeShelter(g, 479,433);
        }
        if (view.intersects(400,328,109,27)) parkingGarden(g);
        if (view.intersects(132,683,48,34)) {
            box(g, CampusSurfaces.GRANITE, 140,689,32,17);
            // Low rail and hedge flank the gate, leaving the path open.
            planter(g, 145,684,25,3);
            for (int x=145; x<=170; x+=5) box(g, STEEL,x,682,.46,4.6);
            box(g, EDGE,145,682,25,.55);
            box(g, EDGE,145,684,25,.4);
        }
    }

    static void drawBasins(Graphics2D g, Rectangle2D view) {
        for (Rectangle2D r : BASINS) {
            if (view.intersects(r.getX()-2,r.getY()-2,r.getWidth()+4,r.getHeight()+4)) basin(g,r);
        }
    }

    private static void basin(Graphics2D g, Rectangle2D r) {
        double x=r.getX(), y=r.getY(), w=r.getWidth(), h=r.getHeight();
        box(g, EDGE,x-1.3,y-1.2,w+2.6,h+2.4);
        box(g, new GradientPaint(0,(float)y,new Color(0x415651),0,(float)(y+h),new Color(0x879d98)),x,y,w,h);
        Graphics2D reflected=(Graphics2D)g.create();
        reflected.clip(r);
        for (double px=x+2; px<x+w; px+=7.5) {
            reflected.setColor(new Color(224,227,205,102));
            reflected.fill(CampusInk.path(px,y+h,px+1,y+h,px+2,y+1,px+1.6,y+1));
        }
        for (double py=y+3;py<y+h;py+=4.1) {
            box(reflected,new Color(220,230,213,72),x,py,w,.19);
        }
        for (double px=x+4;px<x+w;px+=20) {
            box(reflected,new Color(55,68,62,112),px+1,y+6,1.7,8);
            box(reflected,STEEL,px,y,.95,6.5);
            box(reflected,EDGE,px-.4,y,.54,6.5);
        }
        reflected.dispose();
    }

    private static void planter(Graphics2D g,double x,double y,double w,double h) {
        box(g, new Color(86,100,86,62), x+.7,y+.9,w+.7,h+.7);
        box(g, EDGE,x-.45,y-.45,w+.9,h+.9);
        box(g, CampusSurfaces.HEDGE,x,y,w,h);
        box(g, new Color(49,72,60,100),x,y+h-.8,w,.8);
    }

    private static void bistroSet(Graphics2D g, double x, double y) {
        Graphics2D d=(Graphics2D)g.create();
        d.translate(x,y);
        Color enamel=new Color(0x697e70);
        d.setStroke(new BasicStroke(.24f));
        for (int side : new int[]{-1,1}) {
            double cx=side*3.2;
            d.setColor(STEEL);
            d.draw(new Line2D.Double(cx-.8,1,cx+.8,3.2));
            d.draw(new Line2D.Double(cx+.8,1,cx-.8,3.2));
            box(d,enamel,cx-1,0,2,1.2);
            box(d,enamel,cx-1,-1.1,2,.55);
        }
        box(d,STEEL,-.21,0,.42,2.1);
        d.setColor(enamel);
        d.fill(new Ellipse2D.Double(-1.8,-1.3,3.6,2.3));
        d.dispose();
    }

    private static void bikeShelter(Graphics2D g,double x,double y) {
        box(g,new Color(65,84,82,68),x+2,y+2,21,8);
        for (double px=x+2;px<x+20;px+=3.5) {
            g.setColor(STEEL);
            g.setStroke(new BasicStroke(.35f));
            g.draw(new Ellipse2D.Double(px,y+5,1.5,3));
            g.draw(new Line2D.Double(px,y+7,px+2,y+4));
        }
        box(g,new Color(0x749693),x,y,21,5.5);
        for (int i=0;i<21;i+=4) box(g,EDGE,x+i,y,.34,5.5);
        box(g,STEEL,x,y+5.5,21,.6);
    }

    private static void parkingGarden(Graphics2D g) {
        box(g,CampusSurfaces.ASPHALT,402,329,105,25);
        for (int bay=0;bay<15;bay++) {
            double x=404+bay*6.8;
            box(g,EDGE,x,330,.34,8.5);
            box(g,EDGE,x,345,.34,8.5);
            if (bay%4==1 || bay%5==0) {
                box(g,new Color(0x445457),x+1,330.7,4.4,7.5);
                box(g,bay%2==0 ? new Color(0xd3d9d2) : new Color(0x839395),x+1.25,330.8,3.9,7);
                box(g,STEEL,x+1.6,332,3.2,1.4);
            }
        }
        planter(g,406,351,29,2.5);
        planter(g,460,351,36,2.5);
    }

    static void lamp(Graphics2D g) {
        box(g,STEEL,-.45,-9,.9,10);
        box(g,EDGE,-.4,-9,.28,9);
        box(g,STEEL,-.4,-9.7,3.7,.45);
        box(g,new Color(0xd1c897),2.4,-10,1.7,.65);
    }

    private static void box(Graphics2D g, Paint paint,double x,double y,double w,double h) {
        FieldArchitecture.box(g,paint,x,y,w,h);
    }
}
