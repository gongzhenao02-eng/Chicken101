import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.NoninvertibleTransformException;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;

/** Scroll reuse of the opaque terrain pass in device pixels, at the active zoom. */
final class CampusGroundCache {
    private static final long MAX_PIXELS = 8_500_000;
    private final CampusWorld world;
    private BufferedImage front, back;
    private double previousScaleX, previousScaleY;
    private double observedScaleX, observedScaleY;
    private int previousX, previousY;
    private boolean previousSunset, valid;

    CampusGroundCache(CampusWorld world) { this.world = world; }

    void draw(Graphics2D screen, CampusProjection camera, Rectangle2D view,
              int width, int height, double time, boolean sunset) {
        var device = screen.getTransform();
        // The cache stores an opaque, complete terrain pass. Water must continue
        // to render at its normal animation phase and order.
        if (device.getShearX() != 0 || device.getShearY() != 0
                || device.getScaleX() <= 0 || device.getScaleY() <= 0 || world.waterInView(view)) {
            direct(screen, camera, view, time, sunset);
            valid = false;
            return;
        }
        var pixels = device.createTransformedShape(new Rectangle(0, 0, width, height)).getBounds();
        if (pixels.width <= 0 || pixels.height <= 0 || (long) pixels.width * pixels.height > MAX_PIXELS) {
            direct(screen, camera, view, time, sunset);
            valid = false;
            return;
        }
        double scaleX = camera.scale() * device.getScaleX();
        double scaleY = camera.scale() * device.getScaleY();
        boolean stable = observedScaleX == scaleX && observedScaleY == scaleY;
        observedScaleX = scaleX;
        observedScaleY = scaleY;
        if (!stable) {
            direct(screen,camera,view,time,sunset);
            valid=false;
            return;
        }
        int x = (int) Math.round(camera.originX() * device.getScaleX() + device.getTranslateX()) - pixels.x;
        int y = (int) Math.round(camera.originY() * device.getScaleY() + device.getTranslateY()) - pixels.y;
        if (front == null || front.getWidth() != pixels.width || front.getHeight() != pixels.height) {
            front = new BufferedImage(pixels.width, pixels.height, BufferedImage.TYPE_INT_RGB);
            back = new BufferedImage(pixels.width, pixels.height, BufferedImage.TYPE_INT_RGB);
            valid = false;
        }
        boolean same = valid && scaleX == previousScaleX && scaleY == previousScaleY && sunset == previousSunset;
        int dx = x - previousX, dy = y - previousY;
        if (!same || dx != 0 || dy != 0) {
            var paint = back.createGraphics();
            try {
                paint.setRenderingHints(screen.getRenderingHints());
                Rectangle whole = new Rectangle(0, 0, pixels.width, pixels.height);
                Rectangle reused = same ? whole.intersection(new Rectangle(dx, dy, pixels.width, pixels.height))
                        : new Rectangle();
                if (!reused.isEmpty()) {
                    paint.setComposite(AlphaComposite.Src);
                    paint.drawImage(front, dx, dy, null);
                    paint.setComposite(AlphaComposite.SrcOver);
                    redraw(paint, new Rectangle(0, 0, pixels.width, reused.y), view, x, y, scaleX, scaleY, camera.scale(), sunset);
                    int bottom = reused.y + reused.height, right = reused.x + reused.width;
                    redraw(paint, new Rectangle(0, bottom, pixels.width, pixels.height - bottom), view,
                            x, y, scaleX, scaleY, camera.scale(), sunset);
                    redraw(paint, new Rectangle(0, reused.y, reused.x, reused.height), view,
                            x, y, scaleX, scaleY, camera.scale(), sunset);
                    redraw(paint, new Rectangle(right, reused.y, pixels.width - right, reused.height), view,
                            x, y, scaleX, scaleY, camera.scale(), sunset);
                } else {
                    redraw(paint, whole, view, x, y, scaleX, scaleY, camera.scale(), sunset);
                }
            } finally { paint.dispose(); }
            var swap = front;
            front = back;
            back = swap;
        }
        previousScaleX = scaleX;
        previousScaleY = scaleY;
        previousX = x;
        previousY = y;
        previousSunset = sunset;
        valid = true;
        var blit = (Graphics2D) screen.create();
        try {
            // Cancel the device transform for a one-to-one copy. The Swing clip stays in device space.
            var destination = device.createInverse();
            destination.translate(pixels.x, pixels.y);
            blit.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            blit.drawImage(front, destination, null);
        } catch (NoninvertibleTransformException impossible) {
            direct(screen, camera, view, time, sunset);
        } finally { blit.dispose(); }
    }

    private void redraw(Graphics2D target, Rectangle strip, Rectangle2D view, int x, int y,
                        double scaleX, double scaleY, double scale, boolean sunset) {
        if (strip.isEmpty()) return;
        var ground = (Graphics2D) target.create();
        try {
            ground.clip(strip);
            ground.setTransform(new AffineTransform(scaleX, 0, 0, scaleY, x, y));
            // Include antialiasing and strokes just outside the dirty strip. Clip only in device space.
            var area = new Rectangle2D.Double((strip.x - x) / scaleX - 2,
                    (strip.y - y) / scaleY - 2, strip.width / scaleX + 4, strip.height / scaleY + 4);
            world.drawTerrain(ground, view, 0, new Point2D.Double(view.getCenterX(), view.getCenterY()), scale, sunset, area);
        } finally { ground.dispose(); }
    }

    private void direct(Graphics2D screen, CampusProjection camera, Rectangle2D view, double time, boolean sunset) {
        var ground = (Graphics2D) screen.create();
        try {
            camera.apply(ground);
            world.drawTerrain(ground, view, time, new Point2D.Double(view.getCenterX(), view.getCenterY()), camera.scale(), sunset);
        } finally { ground.dispose(); }
    }
}
