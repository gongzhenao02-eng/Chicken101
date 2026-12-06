import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;

/** Original vector character art, drawn in local coordinates with the feet at (0, 0). */
public final class CharacterArt {
    static final double STANDING_HEIGHT = 9.0;
    static final double WALK_PHASE_PER_UNIT = 0.32;
    private CharacterArt() { }
    public static Rectangle2D bounds() { return new Rectangle2D.Double(-4.6, -10, 9.2, 12); }

    public static void draw(Graphics2D target, CharacterDesign look, double facingX, double facingY,
                            double phase, boolean moving, boolean running, boolean skateboard) {
        Graphics2D g = (Graphics2D) target.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setStroke(new BasicStroke(0.16f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        boolean back = facingY < -0.45;
        boolean side = Math.abs(facingX) > 0.65;
        double direction = facingX < 0 ? -1 : 1;
        double stride = moving ? Math.sin(phase) * (running ? 0.9 : 0.6) : 0;
        g.setColor(new Color(56, 79, 88, 57));
        g.fill(new Ellipse2D.Double(skateboard ? -1.0 : -.65, -.30, skateboard ? 6.0 : 4.6, 1.75));
        g.setColor(new Color(37, 64, 70, 115));
        g.fill(new Ellipse2D.Double(-1.7, -.39, 3.6, 1.04));
        if (skateboard) board(g, phase, direction);
        double bob = moving ? Math.abs(Math.sin(phase)) * (running ? 0.22 : 0.10) : Math.sin(phase) * 0.045;
        if (skateboard) g.translate(0, -.25);
        legs(g, look, stride, direction, skateboard);
        g.translate(0, -bob);

        // Rear hair and bag are layered behind the body, with distinct front/back silhouettes.
        rearHair(g, look, back, direction, stride);
        if (look.prop() == CharacterDesign.Prop.SATCHEL && back) bag(g, look, true);
        if (look.prop() == CharacterDesign.Prop.BACKPACK && !back) backpack(g, false);

        arms(g, look, stride, running, true);
        torso(g, look, back);
        arms(g, look, stride, running, false);
        head(g, look, facingX, back, side);
        if (!back) accessories(g, look, stride);
        else if (look.prop() == CharacterDesign.Prop.BACKPACK) backpack(g, true);
        else if (look.prop() == CharacterDesign.Prop.LAPTOP) {
            g.setColor(look.accent().darker());
            g.fill(new RoundRectangle2D.Double(-1.3, -5.0, 2.6, 2.9, 0.6, 0.6));
            g.setColor(look.accent());
            g.draw(new Line2D.Double(-0.85, -4.4, 0.85, -4.4));
        }
        g.dispose();
    }

    private static void legs(Graphics2D g, CharacterDesign look, double step, double direction, boolean skate) {
        for (int side : new int[]{-1, 1}) {
            double swing = side * step;
            double footX = side * 0.85 + (skate ? side * 0.35 : swing * 0.25);
            double footY = skate ? Math.max(0, -side * step) * 0.7 : swing * 0.48;
            g.setStroke(new BasicStroke(0.78f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(look.outfit() == CharacterDesign.Outfit.SKIRT ? look.skin() : look.bottom());
            g.draw(new Line2D.Double(side * 0.75, -2.1, footX, footY - 0.35));
            g.setColor(look.outfit() == CharacterDesign.Outfit.RUNNER ? look.accent() : new Color(53, 44, 43));
            g.fill(new RoundRectangle2D.Double(footX - 0.46, footY - 0.52, 1.12, 0.64, 0.35, 0.35));
            g.setStroke(new BasicStroke(0.13f));
            g.setColor(look.accent());
            g.draw(new Line2D.Double(footX - 0.30, footY - 0.08, footX + 0.45, footY - 0.08));
        }
        g.setStroke(new BasicStroke(0.16f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    }

    private static void torso(Graphics2D g, CharacterDesign look, boolean back) {
        g.setColor(look.skin().darker());
        g.fill(new RoundRectangle2D.Double(-0.43, -5.9, 0.86, 1.0, 0.3, 0.3));
        g.setPaint(new GradientPaint(-1.8f, -5.5f, look.top().brighter(), 1.6f, -2.2f, look.top()));
        g.fill(new RoundRectangle2D.Double(-1.75, -5.45, 3.5, 3.65, 0.85, 0.85));
        if (look.outfit() == CharacterDesign.Outfit.SKIRT) {
            g.setColor(look.accent());
            g.fill(new RoundRectangle2D.Double(-0.58, -5.35, 1.16, 3.2, 0.3, 0.3));
            g.setColor(look.bottom());
            g.fill(path(-1.55,-2.65, 1.55,-2.65, 2.05,-0.85, -2.05,-0.85));
            g.setColor(look.bottom().brighter());
            for (double x : new double[]{-1.1,-0.4,0.4,1.1}) g.draw(new Line2D.Double(x,-2.4,x*1.25,-1.05));
        }
        if (back) {
            if (look.outfit() == CharacterDesign.Outfit.HOODIE) {
                g.setColor(look.accent());
                g.fill(new Arc2D.Double(-1.15,-5.4,2.3,1.7,180,180,Arc2D.CHORD));
            }
            return;
        }
        switch (look.outfit()) {
            case BLAZER, COAT, VEST, CARDIGAN -> {
                g.setColor(look.accent());
                g.fill(path(-0.6,-5.3,0.6,-5.3,0.5,-2.1,-0.5,-2.1));
                g.setColor(look.top().darker());
                g.fill(path(-1.1,-5.35,-0.2,-4.05,-0.65,-3.8,-1.3,-5.1));
                g.fill(path(1.1,-5.35,0.2,-4.05,0.65,-3.8,1.3,-5.1));
                for (double y : new double[]{-3.75,-3.0,-2.35}) circle(g,0.62,y,0.12,look.accent());
                if (look.outfit() == CharacterDesign.Outfit.COAT) {
                    g.setColor(look.accent());
                    g.fill(new RoundRectangle2D.Double(-1.0,-5.6,2.1,0.65,0.3,0.3));
                    g.fill(new RoundRectangle2D.Double(0.6,-5.3,0.5,1.5,0.2,0.2));
                }
            }
            case HOODIE -> {
                g.setColor(look.accent());
                g.draw(new Arc2D.Double(-1.0,-5.4,2.0,1.2,180,180,Arc2D.OPEN));
                g.draw(new Line2D.Double(-0.45,-4.85,-0.45,-4.15));
                g.draw(new Line2D.Double(0.45,-4.85,0.45,-4.15));
                g.draw(new RoundRectangle2D.Double(-0.95,-3.1,1.9,0.8,0.3,0.3));
            }
            case OVERALLS -> {
                g.setColor(look.accent());
                g.fill(new RoundRectangle2D.Double(-1.15,-4.55,2.3,2.55,0.35,0.35));
                for (double x : new double[]{-1.0,0.7}) {
                    g.fill(new Rectangle2D.Double(x,-5.3,0.32,1.5));
                    circle(g,x+0.16,-4.1,0.13,look.top());
                }
                g.setColor(look.top());
                g.draw(new RoundRectangle2D.Double(-0.6,-3.8,1.2,0.7,0.2,0.2));
            }
            case VARSITY -> {
                g.setColor(look.accent());
                g.fill(new Rectangle2D.Double(-0.12,-5.3,0.24,3.45));
                g.draw(new Line2D.Double(-1.45,-2.2,1.45,-2.2));
                g.setFont(new Font(Font.SANS_SERIF,Font.BOLD,1));
                g.drawString("D",0.55f,-3.65f);
            }
            case RUNNER -> {
                g.setColor(look.accent());
                g.fill(path(-1.5,-5.4,-0.9,-5.4,-0.9,-3.8,-1.5,-4.3));
                g.fill(path(1.5,-5.4,0.9,-5.4,0.9,-3.8,1.5,-4.3));
                if (look.hairstyle() == CharacterDesign.Hair.HEADBAND) {
                    g.fill(new RoundRectangle2D.Double(-0.72,-3.85,1.44,1.0,0.16,0.16));
                    g.setColor(look.top().darker());
                    g.draw(new Line2D.Double(-0.35,-3.6,0.3,-3.6));
                    g.draw(new Line2D.Double(0.2,-3.6,-0.15,-3.05));
                } else {
                    g.draw(new Arc2D.Double(-0.65,-5.35,1.3,0.9,180,180,Arc2D.OPEN));
                    g.fill(path(-0.4,-3.7,0.4,-3.7,0,-3.15));
                }
            }
            case UNIFORM -> {
                g.setColor(look.accent());
                g.fill(new Rectangle2D.Double(-1.55,-5.35,0.65,0.25));
                g.fill(new Rectangle2D.Double(0.9,-5.35,0.65,0.25));
                g.fill(path(0.55,-4.8,1.15,-4.8,1.05,-4.1,0.85,-3.95,0.6,-4.1));
                g.draw(new Line2D.Double(0,-5.2,0,-2.1));
                g.setColor(new Color(26,32,40));
                g.fill(new Rectangle2D.Double(-1.7,-2.35,3.4,0.4));
                g.setColor(look.accent());
                g.fill(new Rectangle2D.Double(-0.3,-2.35,0.6,0.4));
            }
            default -> { }
        }
    }

    private static void arms(Graphics2D g, CharacterDesign look, double step, boolean running, boolean rear) {
        int side = rear ? -1 : 1;
        double handY = -2.4 + side * step * 0.55;
        g.setStroke(new BasicStroke(0.65f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(look.top());
        g.draw(new Line2D.Double(side*1.7,-4.9,side*2.05,-3.7+side*step*0.3));
        g.setColor(look.skin());
        if (running) g.draw(new Line2D.Double(side*2.05,-3.7+side*step*0.3,side*1.45,-4.05+side*step*0.5));
        else g.draw(new Line2D.Double(side*2.05,-3.7+side*step*0.3,side*2.12,handY));
        g.setStroke(new BasicStroke(0.16f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    }

    private static void rearHair(Graphics2D g, CharacterDesign look, boolean back, double direction, double step) {
        g.setColor(look.hair());
        switch (look.hairstyle()) {
            case LONG -> g.fill(new RoundRectangle2D.Double(-2.15,-8.5,4.3,5.8,1.9,1.9));
            case BOB -> g.fill(new RoundRectangle2D.Double(-1.85,-8.6,3.7,4.1,1.8,1.8));
            case PONYTAIL -> {
                g.fill(new Ellipse2D.Double(direction*1.1-0.2,-7.75,1.65,3.15+step*0.15));
                circle(g,direction*1.35,-7.6,0.26,look.accent());
            }
            case BUN -> {
                g.fill(new Ellipse2D.Double(0.85,-9.35,1.5,1.5));
                g.setColor(look.accent());
                g.draw(new Line2D.Double(0.95,-8.85,2.15,-8.8));
            }
            case BRAID -> {
                double x = direction < 0 ? -1.75 : 1.5;
                for (int i = 0; i < 5; i++) {
                    g.setColor(i % 2 == 0 ? look.hair().brighter() : look.hair());
                    g.fill(new Ellipse2D.Double(x + i * step * .08, -6.9 + i * .55, .95 - i * .10, .73));
                }
                circle(g, x + .22 + step * .33, -4.55, .18, look.accent());
            }
            case CURL_BUN -> {
                for (int i = 0; i < 5; i++) {
                    circle(g, -.9 + i * .46, -8.85 - Math.sin(i * .75) * .54, .53, look.hair());
                }
                circle(g, .89, -8.55, .21, look.accent());
            }
            case HALF_BUN -> {
                g.fill(new RoundRectangle2D.Double(-2.05,-8.3,4.1,4.5,1.8,1.8));
                circle(g, .84, -9.22, .71, look.hair());
                g.setColor(look.hair().brighter());
                g.draw(new Arc2D.Double(.36,-9.72,1.0,1.0,45,130,Arc2D.OPEN));
            }
            default -> { }
        }
    }

    private static void head(Graphics2D g, CharacterDesign look, double facingX, boolean back, boolean side) {
        g.setColor(look.skin());
        g.fill(new Ellipse2D.Double(-1.58,-8.65,3.16,3.35));
        circle(g,-1.6,-6.7,0.28,look.skin());
        circle(g,1.6,-6.7,0.28,look.skin());
        g.setColor(look.hair());
        if (back) {
            g.fill(new RoundRectangle2D.Double(-1.7,-8.85,3.4,3.55,1.6,1.6));
            g.setColor(look.hair().brighter());
            g.draw(new Arc2D.Double(-1.2,-8.5,2.4,2.1,45,85,Arc2D.OPEN));
        } else {
            g.fill(new Arc2D.Double(-1.72,-8.95,3.44,3.2,0,180,Arc2D.CHORD));
            if (look.hairstyle() == CharacterDesign.Hair.CURLS || look.hairstyle() == CharacterDesign.Hair.CURL_BUN) {
                for (double[] p : new double[][]{{-1.25,-8.1},{-0.55,-8.65},{0.25,-8.7},{1.05,-8.35}})
                    circle(g,p[0],p[1],0.63,look.hair());
            } else if (look.hairstyle() == CharacterDesign.Hair.SIDE_PART) {
                g.fill(path(-1.67,-7.6,-1.5,-8.55,-.25,-8.91,1.56,-8.58,1.72,-7.62,.9,-8.17,.15,-8.38,-.48,-7.86));
            } else {
                g.fill(path(-1.5,-7.8,-0.7,-8.35,0.9,-8.25,1.5,-7.2,0.9,-7.7,0.2,-7.55,-0.3,-7.9,-1.2,-7.1));
            }
            double shift = side ? Math.signum(facingX)*0.38 : facingX*0.1;
            g.setColor(new Color(44,35,35));
            if (!side || facingX < 0) g.fill(new Ellipse2D.Double(-0.75+shift,-6.95,0.27,0.36));
            if (!side || facingX > 0) g.fill(new Ellipse2D.Double(0.49+shift,-6.95,0.27,0.36));
            g.setColor(new Color(186,116,103,130));
            g.fill(new Ellipse2D.Double(-1.0+shift,-6.4,0.45,0.21));
            g.fill(new Ellipse2D.Double(0.65+shift,-6.4,0.45,0.21));
            g.setColor(new Color(123,74,64));
            g.draw(new Arc2D.Double(-0.35+shift,-6.4,0.7,0.45,205,125,Arc2D.OPEN));
            if (look.glasses()) {
                g.setColor(new Color(59,57,61));
                if (look.prop() == CharacterDesign.Prop.BACKPACK) {
                    g.draw(new RoundRectangle2D.Double(-1.15+shift,-7.15,1.0,.86,.24,.24));
                    g.draw(new RoundRectangle2D.Double(.14+shift,-7.15,1.0,.86,.24,.24));
                } else {
                    g.draw(new Ellipse2D.Double(-1.15+shift,-7.15,1.0,0.86));
                    g.draw(new Ellipse2D.Double(0.14+shift,-7.15,1.0,0.86));
                }
                g.draw(new Line2D.Double(-0.15+shift,-6.8,0.14+shift,-6.8));
            }
        }
        if (look == CharacterDesign.AGNES) {
            g.setColor(new Color(47,134,138));
            g.draw(new Arc2D.Double(-1.7,-8.8,3.4,2.0,20,140,Arc2D.OPEN));
            g.fill(path(1.2,-8.6,1.95,-8.95,1.8,-8.35,2.25,-8.0,1.4,-8.2));
        }
        if (look == PlayableAvatar.QINGHE.design && !back) {
            g.setColor(new Color(111, 191, 157));
            g.fill(path(1.23,-8.42,1.88,-8.7,1.66,-8.19,1.25,-8.08));
        }
        if (look.hairstyle() == CharacterDesign.Hair.CAP || look.hairstyle() == CharacterDesign.Hair.UNIFORM_CAP) {
            Color cap = look.hairstyle() == CharacterDesign.Hair.CAP ? new Color(159,83,62) : look.top();
            g.setColor(cap);
            g.fill(new RoundRectangle2D.Double(-1.8,-9.1,3.6,1.35,1.0,1.0));
            g.setColor(cap.darker());
            g.fill(new RoundRectangle2D.Double(-1.95,-8.0,4.15,0.4,0.4,0.4));
            circle(g,0,-8.55,0.25,look.accent());
        } else if (look.hairstyle() == CharacterDesign.Hair.HEADBAND) {
            g.setColor(look.accent());
            g.fill(new RoundRectangle2D.Double(-1.62,-7.75,3.24,0.4,0.2,0.2));
        }
    }

    private static void accessories(Graphics2D g, CharacterDesign look, double step) {
        switch (look.prop()) {
            case SATCHEL -> bag(g,look,false);
            case BACKPACK -> {
                g.setColor(new Color(49, 105, 105));
                g.setStroke(new BasicStroke(.29f));
                g.draw(new Line2D.Double(-1.25,-5.37,-.95,-2.9));
                g.draw(new Line2D.Double(1.25,-5.37,.97,-2.9));
                g.setStroke(new BasicStroke(.16f));
            }
            case PORTFOLIO -> {
                g.setColor(new Color(131,65,49));
                g.fill(new RoundRectangle2D.Double(1.05,-3.5,1.58,2.15,.25,.25));
                g.setColor(new Color(200,118,76));
                g.fill(new RoundRectangle2D.Double(1.2,-3.48,1.36,.85,.22,.22));
            }
            case BOOK, NOTES -> {
                Color cover = look.prop() == CharacterDesign.Prop.NOTES ? new Color(198,165,107) : look.accent();
                g.setColor(cover.darker());
                g.fill(new RoundRectangle2D.Double(1.2,-3.8,1.5,2.1,0.2,0.2));
                g.setColor(cover);
                g.fill(new RoundRectangle2D.Double(1.3,-3.75,1.3,1.85,0.2,0.2));
                g.setColor(new Color(245,238,219));
                for (double y : new double[]{-3.25,-2.85,-2.45}) g.draw(new Line2D.Double(1.55,y,2.3,y));
                if (look.prop() == CharacterDesign.Prop.NOTES) {
                    g.setColor(new Color(94,109,115));
                    g.fill(new RoundRectangle2D.Double(1.62,-3.9,0.7,0.3,0.1,0.1));
                }
            }
            case LAPTOP -> {
                g.setColor(new Color(118,140,151));
                g.fill(new RoundRectangle2D.Double(1.2,-3.8,1.8,2.05,0.25,0.25));
                g.setColor(new Color(198,211,214));
                g.fill(new RoundRectangle2D.Double(1.3,-3.7,1.6,1.8,0.2,0.2));
                circle(g,2.1,-2.85,0.23,look.top());
                g.setColor(new Color(118,140,151));
                g.draw(new Line2D.Double(1.4,-2.05,2.8,-2.05));
            }
            case TABLET -> {
                g.setColor(new Color(43,59,71));
                g.fill(new RoundRectangle2D.Double(1.2,-3.8,1.7,2.15,0.25,0.25));
                g.setColor(new Color(164,201,198));
                g.fill(new RoundRectangle2D.Double(1.38,-3.55,1.34,1.5,0.12,0.12));
                g.setColor(look.top());
                g.draw(new Line2D.Double(1.55,-2.5,1.85,-3.0));
                g.draw(new Line2D.Double(1.85,-3.0,2.45,-2.75));
                g.setColor(look.accent());
                g.draw(new Line2D.Double(2.8,-3.65,3.05,-1.7));
            }
            case CAMERA -> {
                g.setColor(look.bottom());
                g.draw(new Line2D.Double(-0.65,-5.3,-0.75,-3.6));
                g.draw(new Line2D.Double(0.65,-5.3,0.75,-3.6));
                g.fill(new RoundRectangle2D.Double(-1.1,-3.7,2.2,1.35,0.3,0.3));
                circle(g,0,-3.05,0.47,look.accent());
                circle(g,0,-3.05,0.29,new Color(59,92,110));
            }
            case TAKEOUT -> {
                g.setColor(new Color(196,154,101));
                g.fill(new RoundRectangle2D.Double(1.5,-2.3,1.5,1.7,0.2,0.2));
                g.draw(new Arc2D.Double(1.75,-2.9,1.0,1.15,0,180,Arc2D.OPEN));
                circle(g,2.25,-1.6,0.27,look.accent());
                phone(g,-2.65,-3.3,look.accent());
            }
            case RADIO -> {
                g.setColor(new Color(23,30,41));
                g.fill(new RoundRectangle2D.Double(-1.45,-4.65,0.72,1.3,0.15,0.15));
                g.draw(new Line2D.Double(-1.2,-4.65,-1.2,-5.2));
                g.setColor(look.accent());
                g.draw(new Line2D.Double(-1.3,-4.0,-0.9,-4.0));
            }
            case COFFEE -> {
                g.setColor(look.accent());
                g.fill(path(1.6,-3.15,2.65,-3.15,2.45,-1.7,1.8,-1.7));
                g.setColor(look.top().darker());
                g.fill(new RoundRectangle2D.Double(1.5,-3.3,1.25,0.3,0.15,0.15));
                g.draw(new Line2D.Double(2.1,-3.8,2.25,-4.2));
            }
            case HEADPHONES -> {
                g.setColor(look.accent());
                g.setStroke(new BasicStroke(0.35f));
                g.draw(new Arc2D.Double(-1.8,-8.95,3.6,3.6,0,180,Arc2D.OPEN));
                g.setColor(look.bottom());
                g.fill(new RoundRectangle2D.Double(-2.0,-7.4,0.62,1.25,0.3,0.3));
                g.fill(new RoundRectangle2D.Double(1.4,-7.4,0.62,1.25,0.3,0.3));
            }
            case PHONE -> phone(g,1.65,-3.4,look.accent());
            case WATCH -> {
                g.setColor(new Color(35,46,58));
                g.fill(new RoundRectangle2D.Double(-2.28,-3.0,0.65,0.5,0.15,0.15));
                circle(g,-1.95,-2.75,0.18,look.accent());
            }
            case TOTE -> {
                g.setColor(look.accent());
                g.draw(new Arc2D.Double(1.45,-4.2,1.3,1.8,0,180,Arc2D.OPEN));
                g.fill(new RoundRectangle2D.Double(1.1,-3.35,2.2,2.2,0.25,0.25));
                g.setColor(look.top());
                g.draw(new Line2D.Double(1.7,-2.8,2.7,-2.8));
            }
            case KEYS -> {
                g.setColor(look.accent());
                g.draw(new Line2D.Double(-0.65,-5.1,0,-3.5));
                g.draw(new Line2D.Double(0.65,-5.1,0,-3.5));
                g.fill(new RoundRectangle2D.Double(-0.5,-3.6,1.0,0.9,0.15,0.15));
                g.setColor(new Color(199,183,123));
                g.draw(new Ellipse2D.Double(1.65,-2.4,0.65,0.65));
                g.draw(new Line2D.Double(2.0,-1.9,2.0,-1.2));
                g.draw(new Line2D.Double(2.0,-1.4,2.35,-1.4));
            }
            case BOTTLE -> {
                g.setColor(new Color(154,203,202));
                g.fill(new RoundRectangle2D.Double(1.8,-3.2,0.9,1.9,0.3,0.3));
                g.setColor(look.accent());
                g.fill(new Rectangle2D.Double(2.0,-3.4,0.5,0.35));
                g.draw(new Line2D.Double(2.0,-2.2,2.5,-2.2));
            }
        }
    }

    private static void backpack(Graphics2D g, boolean back) {
        g.setColor(new Color(37, 82, 89));
        g.fill(new RoundRectangle2D.Double(back ? -1.45 : -2.1, -4.92, back ? 2.9 : 4.2, 2.9, .9, .9));
        if (back) {
            g.setColor(new Color(91, 148, 143));
            g.fill(new RoundRectangle2D.Double(-1.08,-3.44,2.16,1.06,.38,.38));
        }
    }

    private static void bag(Graphics2D g, CharacterDesign look, boolean back) {
        g.setStroke(new BasicStroke(0.26f));
        g.setColor(new Color(160,111,69));
        g.draw(new Line2D.Double(-1.0,-5.25,1.8,-1.65));
        g.fill(new RoundRectangle2D.Double(1.05,-2.65,1.9,1.9,0.4,0.4));
        g.setColor(new Color(207,165,103));
        g.draw(new RoundRectangle2D.Double(1.2,-2.5,1.6,0.9,0.25,0.25));
        circle(g,2.0,-1.85,0.12,look.accent());
    }

    private static void phone(Graphics2D g, double x, double y, Color accent) {
        g.setColor(new Color(38,47,57));
        g.fill(new RoundRectangle2D.Double(x,y,0.75,1.2,0.16,0.16));
        g.setColor(accent);
        g.fill(new Rectangle2D.Double(x+0.12,y+0.15,0.51,0.75));
    }

    private static void board(Graphics2D g, double phase, double direction) {
        for (double x : new double[]{-2.6,2.6}) {
            circle(g,x,0.85,0.46,new Color(41,49,60));
            circle(g,x,0.85,0.20,new Color(220,198,145));
        }
        g.setColor(new Color(181,107,66));
        g.fill(new RoundRectangle2D.Double(-3.7,-0.05,7.4,0.85,0.8,0.8));
        g.setColor(new Color(55,89,81));
        g.fill(new RoundRectangle2D.Double(-2.4,0.05,4.8,0.45,0.3,0.3));
        g.setColor(new Color(226,199,137));
        g.draw(new Line2D.Double(-0.8,0.08,0.0,0.45));
        g.draw(new Line2D.Double(0.2,0.08,1.0,0.45));
    }

    private static Path2D path(double... points) {
        Path2D p = new Path2D.Double(); p.moveTo(points[0],points[1]);
        for (int i=2;i<points.length;i+=2) p.lineTo(points[i],points[i+1]);
        p.closePath(); return p;
    }

    private static void circle(Graphics2D g,double x,double y,double radius,Color color) {
        g.setColor(color); g.fill(new Ellipse2D.Double(x-radius,y-radius,radius*2,radius*2));
    }

    public static BufferedImage portrait(CharacterDesign look, int size) {
        BufferedImage image = new BufferedImage(size,size,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setClip(new RoundRectangle2D.Double(0,0,size,size,size*0.22,size*0.22));
        g.setPaint(new GradientPaint(0,0,new Color(238,241,232),size,size,look.accent()));
        g.fillRect(0,0,size,size);
        g.translate(size/2.0,size*1.5);
        g.scale(size/6.3,size/6.3);
        draw(g,look,0,1,0,false,false,false);
        g.dispose(); return image;
    }
}
