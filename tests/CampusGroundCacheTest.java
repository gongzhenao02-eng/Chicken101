import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.concurrent.Executor;

/** Compares the direct, mixed and fully prepared terrain at native device resolution. */
public class CampusGroundCacheTest {
    private static final int WIDTH = 800, HEIGHT = 520;

    private static final class Jobs implements Executor {
        private final ArrayDeque<Runnable> queued = new ArrayDeque<>();
        @Override public void execute(Runnable work) { queued.add(work); }
        void finish() {
            if (queued.size() != 1) throw new AssertionError("Expected one queued worker");
            queued.remove().run();
        }
    }

    public static void main(String[] args) {
        var world = new CampusWorld();
        for (int device : new int[]{1, 2}) {
            var jobs = new Jobs();
            var cache = new CampusGroundCache(world, jobs);
            var initial = camera(1499, 680, 6);
            check(world, cache, device, true, initial, initial, false);
            check(world, cache, device, true, initial, initial, false);
            jobs.finish();
            check(world, cache, device, true, initial, initial, true);
            var walked = camera(1501, 681, 6);
            check(world, cache, device, true, walked, walked, true);

            // The jump leaves some previously visible chunks on screen and reveals new ones.
            var shifted = camera(1380, 679, 6);
            check(world, cache, device, true, shifted, shifted, true);
            jobs.finish();
            check(world, cache, device, true, shifted, shifted, true);

            var zoomed = camera(1467, 680, 9);
            check(world, cache, device, true, shifted, zoomed, false);
            check(world, cache, device, true, shifted, zoomed, false);
            jobs.finish();
            check(world, cache, device, true, zoomed, zoomed, true);

            check(world, cache, device, false, zoomed, zoomed, false);
            check(world, cache, device, false, zoomed, zoomed, false);
            jobs.finish();
            check(world, cache, device, false, zoomed, zoomed, true);

            var water = camera(475, 676, 6);
            if (!world.waterInView(water.view(new Rectangle(WIDTH, HEIGHT))))
                throw new AssertionError("Water fixture has moved");
            check(world, cache, device, false, water, water, false);
            check(world, cache, device, false, water, water, false);
            if (!jobs.queued.isEmpty()) throw new AssertionError("Animated water queued for caching");
            check(world, cache, device, false, zoomed, zoomed, true);
        }
        System.out.println("PASS: native 1×/2× terrain, mixed chunks, zoom prefetch, light changes and animated water");
    }

    private static CampusProjection camera(int x, int y, int scale) {
        return new CampusProjection(WIDTH / 2. - x * scale, HEIGHT / 2. - y * scale, scale);
    }

    private static void check(CampusWorld world, CampusGroundCache cache, int device, boolean sunset,
                              CampusProjection camera, CampusProjection target, boolean expectedCached) {
        var view = camera.view(new Rectangle(WIDTH, HEIGHT));
        var regular = new BufferedImage(WIDTH * device, HEIGHT * device, BufferedImage.TYPE_INT_RGB);
        var reused = new BufferedImage(WIDTH * device, HEIGHT * device, BufferedImage.TYPE_INT_RGB);
        var a = graphics(regular, device);
        direct(world, a, camera, sunset);
        a.dispose();
        var b = graphics(reused, device);
        boolean cached = cache.draw(b, camera, target, view, WIDTH, HEIGHT, 2.2, sunset);
        if (cached != expectedCached) throw new AssertionError("Unexpected cache state for " + camera + " at " + device + "×");
        if (!cached) direct(world, b, camera, sunset);
        b.dispose();
        long sum = 0;
        int large = 0;
        // Include internal chunk edges. Ignore only the outermost pixels of the component.
        for (int y = 2; y < regular.getHeight() - 2; y++) {
            for (int x = 2; x < regular.getWidth() - 2; x++) {
                int aa = regular.getRGB(x, y), bb = reused.getRGB(x, y), delta = 0;
                for (int shift = 0; shift <= 16; shift += 8)
                    delta += Math.abs((aa >> shift & 255) - (bb >> shift & 255));
                sum += delta;
                if (delta > 18) large++;
            }
        }
        long n = (regular.getHeight() - 4L) * (regular.getWidth() - 4L);
        if (sum / (double) n > .4 || large > n * .002)
            throw new AssertionError("Terrain changed for " + camera + " at " + device + "×: "
                    + sum / (double) n + " / " + large);
    }

    private static void direct(CampusWorld world, Graphics2D g, CampusProjection camera, boolean sunset) {
        var view = camera.view(new Rectangle(WIDTH, HEIGHT));
        camera.apply(g);
        world.drawTerrain(g, view, 2.2, new Point2D.Double(view.getCenterX(), view.getCenterY()), camera.scale(), sunset);
    }

    private static Graphics2D graphics(BufferedImage image, int scale) {
        var out = image.createGraphics();
        out.scale(scale, scale);
        out.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        out.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        return out;
    }
}
