import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.RadialGradientPaint;
import java.awt.TexturePaint;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.Random;

/** Shared afternoon light and a small repeating paper texture for the existing campus geometry. */
final class CampusInk {
    static final Color PAPER = new Color(242, 234, 214);
    static final Color STONE = new Color(226, 222, 206);
    static final Color PAVING = new Color(241, 235, 217);
    static final Color CURB = new Color(168, 183, 172);
    static final Color INK = new Color(65, 96, 101);
    static final int LIGHT_X = 8;
    static final int LIGHT_Y = 6;

    private static final Color SHADOW_OUTER = new Color(52, 85, 102, 20);
    private static final Color SHADOW_INNER = new Color(49, 78, 98, 36);
    private static final TexturePaint PAPER_GRAIN = grain();
    private static final RadialGradientPaint TREE_SHADE = new RadialGradientPaint(0, 0, 1,
            new float[]{0, .48f, .76f, 1}, new Color[]{new Color(47, 82, 91, 68),
            new Color(47, 82, 91, 55), new Color(58, 88, 95, 25), new Color(58, 88, 95, 0)});
    private static final Shape CANOPY = smoothCrown(-5.9,-5.1, -5.3,-7.8, -4.5,-9.5, -2.8,-9.7,
            -1.9,-11.0, 0.0,-11.4, 1.6,-10.8, 3.6,-10.6, 4.0,-9.1, 5.5,-8.6,
            5.8,-6.4, 6.3,-4.6, 5.0,-3.3, 4.5,-1.8, 2.4,-1.1, 1.1,0.0,
            -0.9,-0.4, -2.8,-1.3, -4.5,-1.5, -5.2,-3.2);
    private static final Shape LEAF_LIGHT = smoothCrown(-5.2,-5.8, -4.5,-8.6, -3.0,-9.4, -1.4,-10.7,
            1.1,-10.5, 3.5,-9.4, 3.6,-7.6, 2.4,-6.8, 0.7,-6.4, -0.4,-4.9, -3.1,-4.5);
    private static final Shape LEAF_SHADE = smoothCrown(-0.5,-5.3, 1.4,-6.0, 2.3,-7.2, 4.9,-7.5,
            5.4,-5.5, 5.7,-4.3, 4.1,-2.5, 2.0,-1.5, 0.2,-0.9, -1.2,-2.4);
    private static final Shape TRUNK = path(-0.8,1, -0.8,-5.4, -2.9,-7.7,
            -2.4,-8, 0.1,-6.3, 1.9,-8.0, 2.3,-7.4, 0.6,-5.2, 0.8,1.0);

    private CampusInk() { }

    static void texture(Graphics2D g, Shape area) {
        g.setPaint(PAPER_GRAIN);
        g.fill(area);
    }

    private static TexturePaint grain() {
        int side = 192;
        BufferedImage image = new BufferedImage(side, side, BufferedImage.TYPE_INT_ARGB);
        Random random = new Random(918031);
        for (int y = 0; y < side; y++) {
            for (int x = 0; x < side; x++) {
                int weight = random.nextInt(18);
                if (weight < 6) continue;
                double wash = 0.5 + Math.sin(x * Math.PI / 48.0) * Math.cos(y * Math.PI / 32.0) * 0.25;
                int alpha = (int) (weight * wash);
                image.setRGB(x, y, alpha << 24 | (random.nextBoolean() ? 0xffffee : 0x496775));
            }
        }
        return new TexturePaint(image, new Rectangle2D.Double(0, 0, 48, 48));
    }

    static void buildingShadow(Graphics2D g, Shape footprint) {
        g.translate(LIGHT_X, LIGHT_Y);
        g.setColor(SHADOW_OUTER);
        g.fill(footprint);
        g.translate(-3, -2);
        g.setColor(SHADOW_INNER);
        g.fill(footprint);
        g.translate(3 - LIGHT_X, 2 - LIGHT_Y);
    }

    static void roof(Graphics2D target, Shape footprint, Rectangle2D bounds, Color type, boolean close) {
        Graphics2D g = (Graphics2D) target.create();
        g.clip(footprint);
        float x = (float) bounds.getX(), y = (float) bounds.getY();
        float right = (float) bounds.getMaxX(), south = (float) bounds.getMaxY();
        g.setPaint(new GradientPaint(x, y, mix(type, PAPER, .66), right, south, mix(type, INK, .23)));
        g.fill(footprint);
        g.setColor(new Color(62, 91, 107, 50));
        g.setStroke(new BasicStroke(6));
        g.draw(AffineTransform.getTranslateInstance(3.0, 2.4).createTransformedShape(footprint));
        g.setColor(new Color(255, 248, 225, 195));
        g.setStroke(new BasicStroke(2.2f));
        g.draw(AffineTransform.getTranslateInstance(-0.55, -0.65).createTransformedShape(footprint));
        if (close) texture(g, footprint);
        g.dispose();
    }

    static void slab(Graphics2D target, Rectangle2D bounds, boolean near, boolean geometry) {
        Graphics2D g = (Graphics2D) target.create();
        g.clip(bounds);
        double x = bounds.getMinX(), y = bounds.getMinY();
        g.setPaint(new GradientPaint((float) x, (float) y, PAVING,
                (float) bounds.getMaxX(), (float) bounds.getMaxY(), new Color(219, 220, 210)));
        g.fill(bounds);
        if (geometry) {
            g.setColor(new Color(104, 140, 144, 23));
            for (double px = x - 14; px < bounds.getMaxX() + 12; px += 23) {
                g.fill(path(px,y, px+17,y+13, px+7,y+22, px-10,y+9));
                g.fill(path(px+20,y+13, px+32,y+24, px+27,y+32, px+14,y+22));
            }
        }
        if (near) {
            g.setStroke(new BasicStroke(.19f));
            g.setColor(new Color(88, 118, 126, 41));
            for (double py = y + 3.8; py < bounds.getMaxY(); py += 3.8) {
                g.draw(new Line2D.Double(x, py, bounds.getMaxX(), py));
                double offset = Math.round((py-y)/3.8) % 2 == 0 ? 0 : 3;
                for (double px = x + offset; px < bounds.getMaxX(); px += 6) {
                    g.draw(new Line2D.Double(px, py - 3.8, px, py));
                }
            }
        }
        g.dispose();
    }

    static double sway(double x, double y, double time) {
        return Math.sin(time * .82 + x * .025 + y * .011) * .52;
    }

    static void treeShadow(Graphics2D g, double x, double y, double motion) {
        Graphics2D shadow = (Graphics2D) g.create();
        shadow.translate(x + 5.8 + motion, y + 3.4);
        shadow.scale(8.8, 5.2);
        shadow.setPaint(TREE_SHADE);
        shadow.fill(new Ellipse2D.Double(-1, -1, 2, 2));
        shadow.dispose();
    }

    static void tree(Graphics2D g, double motion, boolean close) {
        g.setColor(new Color(130, 101, 76));
        g.fill(TRUNK);
        g.translate(motion, 0);
        g.setPaint(new GradientPaint(-6, -10, new Color(146, 175, 115), 5, -2, new Color(71, 124, 100)));
        g.fill(CANOPY);
        g.setColor(new Color(196, 205, 133, 115));
        g.fill(LEAF_LIGHT);
        g.setColor(new Color(57, 104, 97, 79));
        g.fill(LEAF_SHADE);
        g.setColor(new Color(72, 122, 99, 135));
        g.setStroke(new BasicStroke(.28f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(CANOPY);
        if (close) {
            g.setColor(new Color(243, 225, 157, 120));
            g.draw(new Line2D.Double(-4,-7.6,-2.4,-8.5));
            g.draw(new Line2D.Double(-1,-9.1,.5,-9.5));
            g.draw(new Line2D.Double(-3.8,-5.8,-3,-6.4));
            texture(g, CANOPY);
        }
        g.translate(-motion, 0);
    }

    static Shape canopyAt(double x, double y, double motion) {
        return AffineTransform.getTranslateInstance(x + motion, y).createTransformedShape(CANOPY);
    }

    static Shape trunkAt(double x, double y) {
        return AffineTransform.getTranslateInstance(x, y).createTransformedShape(TRUNK);
    }

    static Color mix(Color a, Color b, double bWeight) {
        double aWeight = 1-bWeight;
        return new Color((int) Math.round(a.getRed()*aWeight+b.getRed()*bWeight),
                (int) Math.round(a.getGreen()*aWeight+b.getGreen()*bWeight),
                (int) Math.round(a.getBlue()*aWeight+b.getBlue()*bWeight));
    }

    private static Shape smoothCrown(double... points) {
        Path2D shape = new Path2D.Double();
        int n = points.length;
        shape.moveTo((points[n-2] + points[0]) / 2, (points[n-1] + points[1]) / 2);
        for (int i = 0; i < n; i += 2) {
            int next = (i + 2) % n;
            shape.quadTo(points[i], points[i+1],
                    (points[i] + points[next]) / 2, (points[i+1] + points[next+1]) / 2);
        }
        shape.closePath();
        return shape;
    }

    static Shape path(double... points) {
        Path2D polygon = new Path2D.Double();
        polygon.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) polygon.lineTo(points[i], points[i + 1]);
        polygon.closePath();
        return polygon;
    }
}
