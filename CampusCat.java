import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.Random;

public class CampusCat {
    public static final double RADIUS = 1.4;
    private static final double SPEED = 7.0;
    private static final double ROAM_RADIUS = 55;
    // The raised ears are about 0.37 m above the feet in the walking view.
    private static final double BODY_SCALE = CharacterArt.STANDING_HEIGHT * CampusWorld.CHARACTER_SCALE
            * (.37 / 1.70) / 7.8;

    public final String name;
    public double x;
    public double y;

    private final double homeX;
    private final double homeY;
    private final Color coat;
    private final boolean whitePatches;
    private final long seed;
    private final Random random;

    private double directionX;
    private double directionY;
    private double actionTime;
    private double animation;
    private double petTime;
    private boolean walking;
    private boolean facesRight = true;

    public CampusCat(String name, double x, double y, Color coat,
                    boolean whitePatches, long seed) {
        this.name = name;
        this.homeX = x;
        this.homeY = y;
        this.coat = coat;
        this.whitePatches = whitePatches;
        this.seed = seed;
        this.random = new Random(seed);
        reset();
    }

    public void reset() {
        x = homeX;
        y = homeY;
        random.setSeed(seed);
        directionX = 0;
        directionY = 0;
        actionTime = 1 + random.nextDouble() * 3;
        animation = 0;
        petTime = 0;
        walking = false;
        facesRight = true;
    }

    public void update(double dt, CampusWorld world, double playerX, double playerY,
                       boolean paused) {
        if (!Double.isFinite(dt) || dt <= 0) {
            return;
        }
        // Keep movement and reaction timing stable after a delayed frame.
        dt = Math.min(dt, 0.05);
        animation += dt;
        petTime = Math.max(0, petTime - dt);
        if (paused || petTime > 0 || Math.hypot(x - playerX, y - playerY) < 18) {
            walking = false;
            if (Math.abs(playerX - x) > 1 && Math.hypot(x - playerX, y - playerY) < 18) {
                facesRight = playerX > x;
            }
            return;
        }

        actionTime -= dt;
        if (actionTime <= 0) {
            chooseAction(world);
        }
        if (!walking) {
            return;
        }

        double nextX = x + directionX * SPEED * dt;
        double nextY = y + directionY * SPEED * dt;
        if (Math.hypot(nextX - homeX, nextY - homeY) > ROAM_RADIUS
                || Math.hypot(nextX - playerX, nextY - playerY) < 5
                || world.blocked(nextX, nextY, RADIUS)) {
            walking = false;
            actionTime = 0.4 + random.nextDouble();
            return;
        }
        x = nextX;
        y = nextY;
        if (Math.abs(directionX) > 0.1) {
            facesRight = directionX > 0;
        }
    }

    private void chooseAction(CampusWorld world) {
        walking = false;
        actionTime = 1.5 + random.nextDouble() * 3;
        if (random.nextDouble() < 0.3) {
            return;
        }
        for (int attempt = 0; attempt < 10; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double dx = Math.cos(angle);
            double dy = Math.sin(angle);
            double probeX = x + dx * 4;
            double probeY = y + dy * 4;
            if (Math.hypot(probeX - homeX, probeY - homeY) <= ROAM_RADIUS
                    && !world.blocked(probeX, probeY, RADIUS)) {
                directionX = dx;
                directionY = dy;
                walking = true;
                return;
            }
        }
    }

    public void pet() {
        petTime = 3;
        walking = false;
        actionTime = 2;
    }

    public boolean isBeingPetted() {
        return petTime > 0;
    }

    public Rectangle2D bounds() {
        double top = isBeingPetted() ? 18 : 8.3;
        return new Rectangle2D.Double(x-7*BODY_SCALE,y-top*BODY_SCALE,14*BODY_SCALE,(top+2.5)*BODY_SCALE);
    }

    public void draw(Graphics2D graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.translate(x, y);
        g.scale(BODY_SCALE,BODY_SCALE);
        g.setColor(new Color(0, 0, 0, 45));
        g.fill(new Ellipse2D.Double(-5.5, -0.4, 11, 2.5));
        g.scale(facesRight ? 1 : -1, 1);
        double stride = walking ? Math.sin(animation * 15) * 0.65 : 0;
        double bob = walking ? Math.abs(Math.sin(animation * 15)) * 0.2 : 0;
        g.translate(0, -bob);

        // Upright curved tail, a rounded body, and four small paws.
        g.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(coat.darker());
        Path2D tail = new Path2D.Double();
        tail.moveTo(-3, -2.6);
        tail.curveTo(-6, -3.5, -5.7, -7, -4.7, -7.2);
        g.draw(tail);
        g.fill(new Ellipse2D.Double(-3.8, -4.2, 6.8, 3.6));
        g.setColor(coat);
        g.fill(new Ellipse2D.Double(-3.5, -4.8, 6.8, 3.9));
        g.setStroke(new BasicStroke(0.85f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int paw = 0; paw < 4; paw++) {
            double px = -2.7 + paw * 1.55;
            g.setColor(whitePatches ? new Color(244, 240, 226) : coat);
            g.draw(new Line2D.Double(px, -1.8, px + (paw % 2 == 0 ? stride : -stride), 0));
        }
        if (whitePatches) {
            g.setColor(new Color(244, 240, 226));
            g.fill(new Ellipse2D.Double(1.0, -3.9, 1.8, 2.4));
        }

        // Triangular ears and a wide face keep the cat recognizable at normal zoom.
        g.setColor(coat);
        Path2D ears = new Path2D.Double();
        ears.moveTo(0.7, -4.9);
        ears.lineTo(0.6, -7.8);
        ears.lineTo(2.5, -6.4);
        ears.lineTo(4.2, -7.7);
        ears.lineTo(4.5, -4.7);
        ears.closePath();
        g.fill(ears);
        g.fill(new Ellipse2D.Double(0.5, -6.4, 4.1, 3.5));
        g.setColor(new Color(205, 144, 139));
        g.fill(new Ellipse2D.Double(1.0, -7.2, 0.6, 1.0));
        g.fill(new Ellipse2D.Double(3.5, -7.1, 0.5, 0.9));
        g.setColor(new Color(248, 241, 219));
        g.fill(new Ellipse2D.Double(1.6, -4.7, 2.6, 1.6));
        g.setColor(new Color(41, 51, 46));
        g.setStroke(new BasicStroke(0.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        if (isBeingPetted()) {
            g.draw(new Line2D.Double(1.3, -5.3, 2, -5.1));
            g.draw(new Line2D.Double(3.1, -5.1, 3.8, -5.3));
        } else {
            g.fill(new Ellipse2D.Double(1.5, -5.6, 0.4, 0.6));
            g.fill(new Ellipse2D.Double(3.3, -5.6, 0.4, 0.6));
        }
        g.setColor(new Color(184, 117, 121));
        g.fill(new Ellipse2D.Double(2.6, -4.4, 0.55, 0.4));
        g.setColor(new Color(98, 98, 88));
        g.draw(new Line2D.Double(1.8, -4, 0, -4.2));
        g.draw(new Line2D.Double(3.7, -4, 5.4, -4.2));
        g.dispose();

        if (isBeingPetted()) {
            Graphics2D hearts = (Graphics2D) graphics.create();
            hearts.translate(x,y);
            hearts.scale(BODY_SCALE,BODY_SCALE);
            hearts.setColor(new Color(232, 119, 151, (int) (225 * Math.min(1, petTime))));
            double rise = (3 - petTime) * 1.4;
            drawHeart(hearts, -3, -11-rise, 1.7);
            drawHeart(hearts, 3, -12-rise, 1.3);
            hearts.dispose();
        }
    }

    private void drawHeart(Graphics2D g, double hx, double hy, double size) {
        Path2D heart = new Path2D.Double();
        heart.moveTo(hx, hy + size);
        heart.curveTo(hx - size * 2, hy - size * 0.4, hx - size, hy - size, hx, hy);
        heart.curveTo(hx + size, hy - size, hx + size * 2, hy - size * 0.4, hx, hy + size);
        g.fill(heart);
    }
}

