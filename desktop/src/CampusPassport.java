import javax.swing.Icon;
import java.awt.*;
import java.awt.geom.*;

final class CampusPassport {
    private CampusPassport() { }

    static Icon icon(String id, boolean unlocked, int size) {
        return new Icon() {
            @Override public int getIconWidth() { return size; }
            @Override public int getIconHeight() { return size; }
            @Override public void paintIcon(Component owner, Graphics graphics, int x, int y) {
                Graphics2D g = (Graphics2D)graphics.create();
                g.translate(x,y);
                draw(g,id,unlocked,size);
                g.dispose();
            }
        };
    }

    static void draw(Graphics2D graphics, String id, boolean unlocked, double size) {
        var g = (Graphics2D)graphics.create();
        g.scale(size/48,size/48);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        Color ink = unlocked ? new Color(109,79,40) : new Color(91,106,113);
        g.setColor(unlocked ? new Color(239,211,145) : new Color(228,231,227));
        g.fill(new Ellipse2D.Double(1,1,46,46));
        g.setStroke(new BasicStroke(1.7f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.setColor(ink);
        g.draw(new Ellipse2D.Double(3,3,42,42));
        g.draw(new Ellipse2D.Double(6.5,6.5,35,35));
        switch(id) {
            case "first-footsteps" -> {
                line(g,14,35,21,27,24,11,27,27,34,35,14,35);
                line(g,20,35,24,29,28,35); line(g,21,27,27,27);
            }
            case "study-explorer" -> {
                line(g,16,33,31,33); line(g,23,32,23,23,30,16);
                line(g,23,13,32,13,36,19,25,23,23,13);
                line(g,21,22,16,26); line(g,24,24,20,28);
            }
            case "beyond-classroom" -> {
                line(g,15,36,15,12,30,12,36,18,30,24,15,24);
                line(g,22,19,26,15,30,19,26,21,22,19);
            }
            case "library-visitor" -> {
                line(g,24,33,19,29,11,29,11,15,19,15,24,18,29,15,37,15,37,29,29,29,24,33,24,18);
                line(g,14,20,19,20,21,22); line(g,27,22,29,20,34,20);
            }
            case "lake-observer" -> {
                for (int y : new int[]{19,24,29}) {
                    var wave = new Path2D.Double(); wave.moveTo(11,y);
                    wave.quadTo(15,y-4,20,y); wave.quadTo(24,y+4,28,y);
                    wave.quadTo(32,y-4,37,y); g.draw(wave);
                }
            }
            case "night-walk" -> {
                var moon = new Path2D.Double(); moon.moveTo(24,11);
                moon.curveTo(11,13,10,29,21,34); moon.curveTo(30,38,35,31,36,26);
                moon.curveTo(28,30,21,21,24,11); g.draw(moon);
                line(g,31,14,31,20); line(g,28,17,34,17);
            }
            default -> { }
        }
        g.dispose();
    }

    private static void line(Graphics2D g, int... points) {
        var shape = new Path2D.Double();
        shape.moveTo(points[0],points[1]);
        for(int i=2;i<points.length;i+=2) shape.lineTo(points[i],points[i+1]);
        g.draw(shape);
    }
}
