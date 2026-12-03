import java.awt.*;
import java.awt.geom.*;

/** The civic tower is on the plaza; the security cabins and gateposts are at the fence. */
final class SouthGateArt {
    private SouthGateArt() { }

    // Only the short plinth occupies the ground. Even the west cabin's walls rise vertically.
    static Shape boothFootprint(double angle) {
        double halfWidth = angle == 0 ? 6.1 : 4.8;
        return new Rectangle2D.Double(-halfWidth, -3.7, 2*halfWidth, 5.3);
    }

    static Shape boothSilhouette(double x, double y, double angle) {
        double w = boothFootprint(angle).getBounds2D().getWidth()/2;
        return AffineTransform.getTranslateInstance(x,y).createTransformedShape(
                panel(-w-.5,-8.4,-w+1.4,-10.8,w+.6,-10.8,w+.6,-1.5,w-1.1,1.6,-w,1.6));
    }

    static void booth(Graphics2D g, double angle) {
        double w = boothFootprint(angle).getBounds2D().getWidth()/2;
        g.setColor(new Color(50,66,80,64));
        g.fill(panel(-w,1.4,w,-1,w+6,2.5,w+3,4.4,-w+2,3.8));
        g.setColor(new Color(93,103,108));
        g.fill(panel(-w,-1,w,-3.7,w,-.6,w-1.1,1.6,-w,1.6));
        g.setColor(new Color(225,222,204));
        g.fill(new Rectangle2D.Double(-w,-8,2*w-1.2,8.8));
        g.setColor(new Color(105,123,131));
        g.fill(panel(w-1.2,-8,w,-10,w,-1,w-1.2,.8));
        g.setPaint(new GradientPaint(0,-7,new Color(64,86,99),0,-2,new Color(151,171,169)));
        g.fill(new Rectangle2D.Double(-w+.6,-6.9,w*.94,3.6));
        g.fill(new Rectangle2D.Double(.5,-6.4,w-2.2,6.8));
        // Counter, a recessed interior and one broad reflection survive the opening screen's smaller scale.
        g.setColor(new Color(46,63,66));g.fill(new Rectangle2D.Double(-w+.64,-6.7,w*.93,2.86));
        g.setColor(new Color(139,168,170));g.fill(panel(-w+.64,-6.7,-w*.33,-6.7,-w*.65,-5.15,-w+.64,-5.02));
        g.setColor(new Color(201,176,136));g.fill(new Rectangle2D.Double(-w+.5,-3.95,w+.18,.63));
        g.setColor(new Color(54,73,76));g.fill(new Rectangle2D.Double(.76,-3.3,w-2.75,3.38));
        g.setColor(new Color(221,217,189));
        g.setStroke(new BasicStroke(.18f));
        g.draw(new Line2D.Double(-w*.48,-6.9,-w*.48,-3.3));
        g.draw(new Line2D.Double(.8,-3.5,w-1.9,-3.5));
        g.draw(new Line2D.Double(w-2.2,-2.8,w-2.2,-2));
        g.setColor(new Color(125,150,154));
        g.fill(panel(-w-.5,-8.4,-w+1.4,-10.8,w+.6,-10.8,w-1,-8.4));
        g.setColor(new Color(46,67,83));
        g.fill(new Rectangle2D.Double(-w-.5,-8.5,2*w-.5,1.1));
        g.setColor(new Color(238,221,181));
        g.draw(new Line2D.Double(-w-.45,-8.55,w-1,-8.55));
    }

    static void tower(Graphics2D g, Shape shell) {
        // Low sun from the upper left. Keep the projected shadow attached to both feet.
        g.setColor(new Color(52,68,84,54));
        g.fill(new AffineTransform(1,0,-.54,-.23,0,0).createTransformedShape(shell));
        for (int i=2; i>=0; i--) {
            double rx=19.2+i*.95, ry=4.4+i*.68, y=i*.45;
            g.setColor(i==0 ? new Color(195,192,180) : new Color(139,149,148));
            g.fill(new Ellipse2D.Double(-rx,y-ry,2*rx,2*ry));
            g.setColor(i==0 ? new Color(220,216,200) : new Color(211,210,198));
            g.fill(new Ellipse2D.Double(-rx,y-ry-.48,2*rx,2*ry));
        }
        Graphics2D skin=(Graphics2D)g.create();
        skin.clip(shell);
        // Two curved, separately clad shells meet at the pronounced vertical channel in the photograph.
        skin.setPaint(new LinearGradientPaint(-17,0,17,0,new float[]{0,.26f,.42f,.495f,.53f,.77f,1},
                new Color[]{new Color(139,152,159),new Color(230,217,194),new Color(207,201,187),
                        new Color(96,108,115),new Color(106,122,135),new Color(184,194,197),new Color(111,132,144)}));
        skin.fill(shell);
        // The crown reflects the open sky. The ribs fan out towards the independent stone shoes.
        for (int i=-6;i<=6;i++) {
            double t=i/6.0;
            Path2D rib=new Path2D.Double();
            rib.moveTo(t*3.4,-78);
            rib.curveTo(t*4.1,-58,t*8.1,-25,t*16.7,.5);
            skin.setStroke(new BasicStroke(i==0 ? .92f : .23f));
            skin.setColor(i==0 ? new Color(53,67,79) : new Color(83,100,111,132));
            skin.draw(rib);
            skin.translate(-.28,0);
            skin.setColor(new Color(255,241,211,153));
            skin.setStroke(new BasicStroke(.20f));
            skin.draw(rib);
            skin.translate(.28,0);
        }
        for (int y=-67; y<0; y+=10) {
            skin.setColor(new Color(86,102,112,120));
            skin.setStroke(new BasicStroke(.16f));
            skin.draw(new QuadCurve2D.Double(-17,y-1.1,0,y+1.4,17,y-.7));
        }
        Path2D reveal=new Path2D.Double();
        reveal.moveTo(-9.65,1);
        reveal.curveTo(-7.2,-8.2,-3.1,-12.2,.1,-12.65);
        reveal.curveTo(4.3,-11.4,8.1,-6.1,9.2,1);
        reveal.closePath();
        skin.setColor(new Color(66,82,94));
        skin.fill(reveal);
        skin.dispose();
        g.setColor(new Color(84,99,109));
        g.setStroke(new BasicStroke(.31f));
        g.draw(shell);
        for (int sign : new int[]{-1,1}) {
            double foot=sign*12.5;
            g.setColor(new Color(70,82,90,137));
            g.fill(new Ellipse2D.Double(foot-4.65,-.55,9.3,1.95));
            g.setColor(new Color(191,190,178));
            g.draw(new Line2D.Double(foot-4,-.25,foot+3.7,-.25));
        }
    }

    private static Path2D panel(double... points) {
        Path2D p=new Path2D.Double();
        p.moveTo(points[0],points[1]);
        for(int i=2;i<points.length;i+=2) p.lineTo(points[i],points[i+1]);
        p.closePath();
        return p;
    }
}
