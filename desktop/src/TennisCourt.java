import java.awt.*;
import java.awt.geom.*;
import java.util.ArrayList;
import java.util.List;

/** The two mapped courts west of the track. The gate faces the existing eastern walk. */
final class TennisCourt {
    static final List<Rectangle2D> FLOORS = List.of(new Rectangle2D.Double(1420,216,37,74),
            new Rectangle2D.Double(1419,489,36,69));
    private static final List<CampusRail> RAILS = buildRails();
    private static final Color LINE = new Color(239, 236, 215);

    private TennisCourt() { }

    private static List<CampusRail> buildRails() {
        List<CampusRail> rails = new ArrayList<>();
        for (Rectangle2D r : FLOORS) {
            double x=r.getMinX(), y=r.getMinY(), right=r.getMaxX(), far=r.getMaxY();
            double gateY = r.getCenterY()+r.getHeight()*.26;
            rails.add(new CampusRail(x,y,right,y,CampusRail.Material.FENCE));
            rails.add(new CampusRail(x,y,x,far,CampusRail.Material.FENCE));
            rails.add(new CampusRail(x,far,right,far,CampusRail.Material.FENCE));
            rails.add(new CampusRail(right,y,right,gateY-4.8,CampusRail.Material.FENCE));
            rails.add(new CampusRail(right,gateY+4.8,right,far,CampusRail.Material.FENCE));
            rails.add(new CampusRail(x+5.5,r.getCenterY(),right-5.5,r.getCenterY(),CampusRail.Material.NET));
        }
        return List.copyOf(rails);
    }

    static void addObstacles(List<Shape> solids) {
        RAILS.forEach(rail -> solids.add(rail.footprint()));
    }

    static void draw(Graphics2D g, Rectangle2D view) {
        for (Rectangle2D r : FLOORS) {
            if (!view.intersects(r.getMinX()-1,r.getMinY()-6,r.getWidth()+2,r.getHeight()+7)) continue;
            double center=r.getCenterX(), netY=r.getCenterY();
            double width=r.getWidth()*.65, length=width*2.16;
            double x=center-width/2, y=netY-length/2;
            g.setColor(new Color(111,143,122));
            g.fill(r);
            Rectangle2D playing=new Rectangle2D.Double(x,y,width,length);
            g.setColor(new Color(94,132,138));
            g.fill(playing);
            g.setColor(LINE);
            g.setStroke(new BasicStroke(.45f));
            g.draw(playing);
            double alley=width/8, service=length*.269;
            for(double side : new double[]{x+alley,x+width-alley})
                g.draw(new Line2D.Double(side,y,side,y+length));
            for(double end : new double[]{netY-service,netY+service})
                g.draw(new Line2D.Double(x+alley,end,x+width-alley,end));
            g.draw(new Line2D.Double(center,netY-service,center,netY+service));
        }
        drawNetInFrontOf(g,Double.NEGATIVE_INFINITY,view);
    }

    static void drawNetInFrontOf(Graphics2D g,double feetY,Rectangle2D view) {
        for(CampusRail rail : RAILS) rail.paint(g,feetY,view);
    }
}
