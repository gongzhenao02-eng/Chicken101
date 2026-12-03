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
    static final int LIGHT_X = 11;
    static final int LIGHT_Y = 7;

    private static final Color SHADOW_OUTER = new Color(52, 85, 102, 20);
    private static final Color SHADOW_INNER = new Color(49, 78, 98, 36);
    private static final TexturePaint PAPER_GRAIN = grain();
    private static final RadialGradientPaint TREE_SHADE = new RadialGradientPaint(0, 0, 1,
            new float[]{0, .48f, .76f, 1}, new Color[]{new Color(47, 82, 91, 68),
            new Color(47, 82, 91, 55), new Color(58, 88, 95, 25), new Color(58, 88, 95, 0)});
    private static final GradientPaint CANOPY_SUN = new GradientPaint(-6, -4, new Color(242, 198, 111, 100),
            2, -8, new Color(242, 198, 111, 0));
    private static final Shape CANOPY = smoothCrown(-5.9,-5.1, -5.3,-7.8, -4.5,-9.5, -2.8,-9.7,
            -1.9,-11.0, 0.0,-11.4, 1.6,-10.8, 3.6,-10.6, 4.0,-9.1, 5.5,-8.6,
            5.8,-6.4, 6.3,-4.6, 5.0,-3.3, 4.5,-1.8, 2.4,-1.1, 1.1,0.0,
            -0.9,-0.4, -2.8,-1.3, -4.5,-1.5, -5.2,-3.2);
    private static final Shape TRUNK = path(-0.8,1, -0.8,-5.4, -2.9,-7.7,
            -2.4,-8, 0.1,-6.3, 1.9,-8.0, 2.3,-7.4, 0.6,-5.2, 0.8,1.0);
    private static final BufferedImage[] CROWNS = paintedCrowns();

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
        Graphics2D cladding = (Graphics2D) g.create();
        cladding.setComposite(java.awt.AlphaComposite.SrcOver.derive(.48f));
        cladding.setPaint(CampusSurfaces.ROOF);
        cladding.fill(footprint);
        cladding.dispose();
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
        int seed=(int)Math.round(x*7+y*13);
        return Math.floorMod(seed,13)==0 ? Math.sin(time*.5+x*.025)*.22 : 0;
    }

    static void treeShadow(Graphics2D g, double x, double y, double motion) {
        treeShadow(g,x,y,motion,false);
    }

    static void treeShadow(Graphics2D g, double x, double y, double motion, boolean sunset) {
        Graphics2D shadow = (Graphics2D) g.create();
        double dx = sunset ? 9.2 * CampusSunset.EAST_PER_HEIGHT : 11.8;
        double dy = sunset ? -9.2 * CampusSunset.NORTH_PER_HEIGHT : 7;
        shadow.setColor(new Color(62,77,69,74));
        shadow.setStroke(new BasicStroke(.54f));
        shadow.draw(new Line2D.Double(x,y+.7,x+dx+motion,y+dy));
        shadow.translate(x + dx * .9 + motion, y + dy * .9);
        shadow.rotate(Math.atan2(dy,dx));
        shadow.scale(sunset ? 14 : 12.7, 4.2);
        shadow.setPaint(TREE_SHADE);
        shadow.fill(new Ellipse2D.Double(-1, -1, 2, 2));
        shadow.dispose();
    }

    static void tree(Graphics2D g, double motion, double x, double y) {
        tree(g,motion,x,y,false);
    }

    static void tree(Graphics2D g, double motion, double x, double y, boolean sunset) {
        g.setColor(new Color(53,70,62,118));
        g.fill(new Ellipse2D.Double(-1.6,.1,3.8,1.3));
        g.setColor(new Color(106, 92, 72));
        g.fill(TRUNK);
        g.setColor(new Color(231,228,204));
        g.fill(new Rectangle2D.Double(-.67,-1.8,1.35,2.8));
        long specimen=Double.doubleToLongBits(Math.rint(x*2)/2+Math.rint(y*3)*1747);
        int variety=Math.floorMod(Long.hashCode(specimen^(specimen>>>23))*0x45d9f3b >>> 15,CROWNS.length);
        AffineTransform transform=crownTransform(x,y,motion);
        if (sunset) {
            var rim=(Graphics2D)g.create();
            rim.transform(transform);
            rim.setPaint(CANOPY_SUN);
            rim.setStroke(new BasicStroke(.24f));
            rim.draw(CANOPY);
            rim.dispose();
        }
        transform.translate(-7,-12);
        transform.scale(1.0/8,1.0/8);
        g.drawImage(CROWNS[variety],transform,null);
    }

    private static BufferedImage[] paintedCrowns() {
        BufferedImage[] crowns = new BufferedImage[12];
        for (int k=0; k<crowns.length;k++) {
            BufferedImage crown = new BufferedImage(112,104,BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D g = crown.createGraphics();
            g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            g.scale(8,8);
            g.translate(7,12);
            g.clip(CANOPY);
            Color shade = k<8 ? new Color(k%3==0 ? 0x345746 : k%3==1 ? 0x475d46 : 0x405f50)
                    : new Color(k%2==0 ? 0x75664c : 0x596346);
            Color light = k<8 ? new Color(k%3==0 ? 0x94aa75 : k%3==1 ? 0xa9b783 : 0x89a878)
                    : new Color(k%2==0 ? 0xc39c66 : 0xaeb177);
            g.setPaint(new GradientPaint(-4,-11,light,4,-1,shade));
            g.fill(CANOPY);
            Random rng = new Random(7793+k);
            for (int j=0;j<125;j++) {
                double x=rng.nextDouble()*13-6.5, y=rng.nextDouble()*12-11.8;
                double size=.35+rng.nextDouble()*1.65;
                double sun=Math.max(.06,Math.min(.96,.52-(x+y+6)*.049+rng.nextDouble()*.46-.15));
                g.setColor(mix(shade,light,sun*.62));
                g.fill(new Ellipse2D.Double(x,y,size*1.25,size));
                g.setColor(mix(shade,light,sun));
                g.fill(new Ellipse2D.Double(x-.09,y-.10,size*1.04,size*.69));
            }
            // A few translucent openings keep mature crowns from reading as
            // identical solid blobs while preserving a dense campus canopy.
            g.setComposite(java.awt.AlphaComposite.Clear);
            for (int j=0;j<7;j++) {
                double x=rng.nextDouble()*8-4,y=rng.nextDouble()*6-9;
                g.fill(new Ellipse2D.Double(x,y,.25+rng.nextDouble()*.45,.18+rng.nextDouble()*.32));
            }
            g.setComposite(java.awt.AlphaComposite.SrcOver);
            // Broken twig lines and separate sunlit leaves read at walking scale.
            g.setStroke(new BasicStroke(.10f));
            g.setColor(new Color(70,76,62,113));
            for (int i=0;i<8;i++) {
                double side = i%2==0 ? 1 : -1;
                double tx = side*(1.3+rng.nextDouble()*3.4), ty = -3-rng.nextDouble()*6;
                g.draw(new java.awt.geom.QuadCurve2D.Double(0,-1.1,tx*.24,ty+1.6,tx,ty));
            }
            for (int i=0;i<155;i++) {
                double x=rng.nextDouble()*12-6, y=rng.nextDouble()*10.9-11.3;
                g.setColor(i%3==0 ? new Color(244,226,165,119) : new Color(52,79,63,101));
                g.draw(new Line2D.Double(x,y,x+.17+rng.nextDouble()*.30,y-.14));
            }
            g.dispose();
            crowns[k]=crown;
        }
        return crowns;
    }

    private static AffineTransform crownTransform(double x,double y,double motion) {
        int form=Math.floorMod((int)Math.round(x*.65+y*1.33),4);
        var at=AffineTransform.getTranslateInstance(motion,0);
        at.scale(form==0 ? .80 : form==1 ? 1.14 : 1, form==0 ? 1.18 : form==2 ? .86 : 1);
        return at;
    }

    static Shape canopyAt(double x, double y, double motion) {
        AffineTransform at=AffineTransform.getTranslateInstance(x,y);
        at.concatenate(crownTransform(x,y,motion));
        return at.createTransformedShape(CANOPY);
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
