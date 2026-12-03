import java.awt.*;
import java.awt.geom.*;

/** The front edge overhangs the second tread. This same profile clips a walker below it. */
final class LibraryCanopy {
    private static final Shape ROOF=CampusInk.path(-14.6,-7.2,10.8,-7.2,14.7,-2.2,14.7,-1.05,-11.2,-1.05);
    static boolean at(CampusDoors.Door d){
        return d.side()==CampusDoors.Side.SOUTH && d.building().name.equals("Library");
    }
    static void steps(Graphics2D target,CampusDoors.Door d){
        Graphics2D g=(Graphics2D)target.create();g.translate(d.x(),d.y());
        for(int i=0;i<3;i++){
            double w=10.6+i*.45,y=1.4+i*1.45;
            g.setColor(new Color(211+i*3,207+i*3,186+i*3));g.fill(new Rectangle2D.Double(-w,y,w*2,1.45));
            g.setColor(new Color(133,142,132));g.fill(new Rectangle2D.Double(-w,y+1.13,w*2,.32));
        }
        g.setColor(new Color(51,65,64,87));g.fill(CampusInk.path(-11,.3,13.5,.3,17,4.8,-8.1,4.8));
        g.dispose();
    }
    static void draw(Graphics2D target,CampusDoors.Door d){
        Graphics2D g=(Graphics2D)target.create();g.translate(d.x(),d.y());
        for(double x:new double[]{-10.8,14.1}){
            g.setColor(new Color(50,65,59,76));g.fill(new Ellipse2D.Double(x-.40,4.5,1.8,.59));
            g.setColor(new Color(95,107,104));g.fill(new Rectangle2D.Double(x-.28,-1.7,.68,6.5));
            g.setColor(new Color(220,214,190));g.fill(new Rectangle2D.Double(x-.28,-1.6,.24,6.3));
        }
        g.setColor(new Color(74,86,84));g.fill(ROOF);
        g.setPaint(new GradientPaint(0,-7,new Color(164,185,183),0,-2,new Color(198,206,190)));
        g.fill(CampusInk.path(-14.6,-7.2,10.8,-7.2,14.7,-2.3,-11.2,-2.3));
        g.setStroke(new BasicStroke(.17f));g.setColor(new Color(109,136,138));
        for(double x=-11;x<11;x+=4.1)g.draw(new Line2D.Double(x,-7,x+3.5,-2.4));
        g.setColor(new Color(236,223,191));g.fill(new Rectangle2D.Double(-11.2,-2.32,25.9,.28));
        g.dispose();
    }
    static Shape cover(CampusDoors.Door door,Rectangle2D bounds,double feet){
        if(feet>=door.y()+4.8 || !bounds.intersects(door.x()-15,door.y()-8,30,8))return null;
        return AffineTransform.getTranslateInstance(door.x(),door.y()).createTransformedShape(ROOF);
    }
}
