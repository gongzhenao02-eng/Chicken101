import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.geom.*;

public class Player {

    public static final String NAME = "Agnes Demille";

    private String name = NAME;
    private PlayableAvatar avatar;

    public static final double SPAWN_X = CampusPerimeter.SOUTH.x();
    public static final double SPAWN_Y = CampusPerimeter.SOUTH.y() + 25;

    public double x = SPAWN_X;
    public double y = SPAWN_Y;

    // Radius at the player’s feet, in map units.
    public static final double RADIUS = 1.65;

    private static final double WALK_SPEED = 90.0;
    private static final double RUN_SPEED = 135;

    private double facingX = 0;
    private double facingY = -1;

    private double animation;
    private double idleAnimation;
    private boolean moving;
    private boolean running;

    String name() { return name; }

    void setName(String name) { this.name = name == null ? NAME : name; }
    void setAvatar(PlayableAvatar avatar) { this.avatar = avatar; }
    CharacterDesign design() { return avatar == null ? CharacterDesign.AGNES : avatar.design; }

    public void reset() {
        x = SPAWN_X;
        y = SPAWN_Y;
        facingX = 0;
        facingY = -1;
        animation = 0;
        idleAnimation = 0;
        moving = false;
        running = false;
    }

    public void update(double dt, Input input, CampusWorld world) {
        update(dt, input, world::blocked);
    }

    @FunctionalInterface
    interface Collision {
        boolean blocked(double x, double y, double radius);
    }

    void face(double x, double y) {
        facingX = x;
        facingY = y;
        moving = false;
        running = false;
    }

    void update(double dt, Input input, Collision collision) {
        update(dt,input,collision,0);
    }

    void update(double dt, Input input, Collision collision,double yaw) {
        if (!Double.isFinite(dt) || dt <= 0) { moving = false; return; }
        idleAnimation += dt * 2.0;
        double dx = 0;
        double dy = 0;

        if (input.down(KeyEvent.VK_A) || input.down(KeyEvent.VK_LEFT)) dx--;
        if (input.down(KeyEvent.VK_D) || input.down(KeyEvent.VK_RIGHT)) dx++;
        if (input.down(KeyEvent.VK_W) || input.down(KeyEvent.VK_UP)) dy--;
        if (input.down(KeyEvent.VK_S) || input.down(KeyEvent.VK_DOWN)) dy++;

        moving = dx != 0 || dy != 0;

        if (!moving) {
            running = false;
            return;
        }

        double length = Math.hypot(dx, dy);
        dx /= length;
        dy /= length;
        double localX=dx;
        dx=dx*Math.cos(yaw)-dy*Math.sin(yaw);
        dy=localX*Math.sin(yaw)+dy*Math.cos(yaw);

        facingX = dx;
        facingY = dy;

        running = input.down(KeyEvent.VK_SHIFT);
        double speed = running ? RUN_SPEED : WALK_SPEED;

        double moveX = dx * speed * dt;
        double moveY = dy * speed * dt;

        int steps = Math.max(
                1,
                (int) Math.ceil(Math.hypot(moveX, moveY) / 0.7)
        );

        double startX = x, startY = y;
        for (int i = 0; i < steps; i++) {
            moveStep(moveX / steps, moveY / steps, collision);
        }

        double walked = Math.hypot(x - startX, y - startY);
        if (walked > 0.0001) {
            facingX = (x - startX) / walked;
            facingY = (y - startY) / walked;
        }
        moving = walked > 0.0001;
        running &= moving;
        animation += walked * CharacterArt.WALK_PHASE_PER_UNIT;
    }

    private void moveStep(double dx, double dy, Collision collision) {
        if (tryStep(dx, dy, collision)) return;

        // Keep the closest clear direction and only its share of the intended speed.
        for (int degrees = 15; degrees <= 75; degrees += 15) {
            double angle = Math.toRadians(degrees);
            double forward = Math.cos(angle);
            double sideways = Math.sin(angle);
            double alongX = dx * forward, alongY = dy * forward;
            double sideX = -dy * sideways, sideY = dx * sideways;
            if (tryStep((alongX + sideX) * forward, (alongY + sideY) * forward, collision)
                    || tryStep((alongX - sideX) * forward, (alongY - sideY) * forward, collision)) return;
        }
    }

    private boolean tryStep(double dx, double dy, Collision collision) {
        double nx = x + dx, ny = y + dy;
        if (collision.blocked(nx, ny, RADIUS)) return false;
        x = nx;
        y = ny;
        return true;
    }

    public Rectangle2D bodyBounds() {
        Rectangle2D local = CharacterArt.bounds();
        double scale = CampusWorld.CHARACTER_SCALE;
        return new Rectangle2D.Double(x + local.getX() * scale, y + local.getY() * scale,
                local.getWidth() * scale, local.getHeight() * scale);
    }

    void drawSeated(Graphics2D graphics) {
        var g = (Graphics2D) graphics.create();
        g.translate(x,y);
        g.scale(1,.73);
        g.translate(-x,-y);
        draw(g);
        g.dispose();
    }

    public void draw(Graphics2D graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.translate(x, y);
        g.scale(CampusWorld.CHARACTER_SCALE, CampusWorld.CHARACTER_SCALE);
        CharacterArt.draw(g, design(), facingX, facingY,
                moving ? animation : idleAnimation, moving, running, false);
        g.dispose();
    }

    public void drawName(Graphics2D graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 3));
        double width = g.getFontMetrics().stringWidth(name) + 4;
        double top = y - 10 * CampusWorld.CHARACTER_SCALE - 7;
        g.setColor(new Color(17, 63, 82, 235));
        g.fill(new RoundRectangle2D.Double(x - width / 2, top, width, 5.5, 1.6, 1.6));
        g.setColor(new Color(249, 228, 170));
        g.drawString(name, (float) (x - (width - 4) / 2), (float) (top + 4));
        g.dispose();
    }
}
