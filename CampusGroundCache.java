import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import javax.swing.SwingUtilities;

/** Bounded, world-aligned terrain chunks at the camera's native device-pixel scale. */
final class CampusGroundCache {
    static final int SIDE = 384;
    private static final int MAX_CHUNKS = 80; // 45 MiB of RGB pixels plus one in-flight chunk.
    private static final long MAX_VIEW_PIXELS = 8_500_000;
    private static final double CULL_MARGIN = 4;
    private static final Rectangle2D CAMPUS = new Rectangle2D.Double(
            1, 1, CampusWorld.WIDTH - 2, CampusWorld.HEIGHT - 2);
    private static final Executor WORKER = Executors.newSingleThreadExecutor(job -> {
        var thread = new Thread(job, "dku-ground-cache");
        thread.setDaemon(true);
        thread.setPriority(Thread.NORM_PRIORITY - 1);
        return thread;
    });

    private record Cell(int column, int row) {
        int x() { return column * SIDE; }
        int y() { return row * SIDE; }
    }

    private record Raster(double xScale, double yScale, double worldScale, boolean sunset, RenderingHints hints) {
        Rectangle2D area(Cell cell) {
            return new Rectangle2D.Double(cell.x() / xScale - CULL_MARGIN, cell.y() / yScale - CULL_MARGIN,
                    SIDE / xScale + 2 * CULL_MARGIN, SIDE / yScale + 2 * CULL_MARGIN);
        }
    }

    private record Frame(Raster raster, Rectangle viewport) {}
    private record Chunk(Raster raster, Cell cell) {}

    private final CampusWorld world;
    private final Executor worker;
    // Only the latest request is queued. The worker never holds the monitor while rasterizing.
    private final Map<Chunk, BufferedImage> ready = new LinkedHashMap<>(16, .75f, true);
    private List<Cell> wanted = List.of();
    private Raster active;
    private boolean running, failed;
    // Camera tracking is confined to the Swing thread.
    private Frame previous;

    CampusGroundCache(CampusWorld world) {
        // Let the first direct paint complete before starting the new raster on the worker.
        this(world, job -> SwingUtilities.invokeLater(() -> WORKER.execute(job)));
    }

    CampusGroundCache(CampusWorld world, Executor worker) {
        this.world = world;
        this.worker = worker;
    }

    /**
     * Prepares the resting zoom in the background, even while the current zoom is animating.
     * Returns false when the caller should paint the whole terrain with its regular projection.
     */
    boolean draw(Graphics2D screen, CampusProjection camera, CampusProjection target, Rectangle2D view,
                 int width, int height, double time, boolean sunset) {
        var device = screen.getTransform();
        if (device.getShearX() != 0 || device.getShearY() != 0
                || device.getScaleX() <= 0 || device.getScaleY() <= 0 || width <= 0 || height <= 0) {
            pause();
            return false;
        }
        var component = new Rectangle(width, height);
        var pixels = device.createTransformedShape(component).getBounds();
        var targetView = target == camera ? view : target.view(component);
        if ((long) pixels.width * pixels.height > MAX_VIEW_PIXELS
                || !CAMPUS.contains(targetView) || world.waterInView(targetView)) {
            pause();
            return false;
        }
        var raster = new Raster(target.scale() * device.getScaleX(), target.scale() * device.getScaleY(),
                target.scale(), sunset, screen.getRenderingHints());
        int x = (int) Math.round(target.originX() * device.getScaleX() + device.getTranslateX());
        int y = (int) Math.round(target.originY() * device.getScaleY() + device.getTranslateY());
        var frame = new Frame(raster, new Rectangle(pixels.x - x, pixels.y - y, pixels.width, pixels.height));
        var last = previous;
        previous = frame;

        // At the south approach the camera's scale changes as the player walks. Wait for a
        // repeated scale before scheduling it, so transient scales cannot fill the queue.
        if ((last == null || !raster.equals(last.raster)) && !retained(raster)) {
            cancelRequests();
            return false;
        }

        var visible = cells(frame.viewport);
        if (visible.size() > MAX_CHUNKS) {
            pause();
            return false;
        }
        var images = request(frame, last == null ? frame : last, visible, target == camera);
        if (images.isEmpty()) return false;

        var paint = (Graphics2D) screen.create();
        try {
            // Both paths land on the same device pixels. Swing's repaint clip is preserved.
            paint.setTransform(new AffineTransform());
            paint.clip(pixels);
            if (images.size() < visible.size()) {
                // A rectangular clip keeps Java2D's image scaling on its fast path. Any
                // cached chunks inside this rectangle are still drawn over the fallback.
                var missing = new Rectangle(0, 0, -1, -1);
                for (var cell : visible) {
                    if (!images.containsKey(cell)) missing.add(new Rectangle(x + cell.x(), y + cell.y(), SIDE, SIDE));
                }
                var ground = (Graphics2D) paint.create();
                try {
                    var dirty = missing.intersection(pixels);
                    ground.clip(dirty);
                    ground.setTransform(new AffineTransform(raster.xScale, 0, 0, raster.yScale, x, y));
                    // Cover the fractional strip introduced by snapping the ground origin.
                    var area = new Rectangle2D.Double((dirty.x - x) / raster.xScale - CULL_MARGIN,
                            (dirty.y - y) / raster.yScale - CULL_MARGIN, dirty.width / raster.xScale + 2 * CULL_MARGIN,
                            dirty.height / raster.yScale + 2 * CULL_MARGIN);
                    world.drawTerrain(ground, view, area, time,
                            new Point2D.Double(view.getCenterX(), view.getCenterY()), raster.worldScale, raster.sunset);
                } finally {
                    ground.dispose();
                }
            }
            for (var entry : images.entrySet()) {
                var cell = entry.getKey();
                paint.drawImage(entry.getValue(), x + cell.x(), y + cell.y(), null);
            }
        } finally {
            paint.dispose();
        }
        return true;
    }

    void pause() {
        if (previous == null) return;
        previous = null;
        cancelRequests();
    }

    private synchronized boolean retained(Raster raster) {
        return raster.equals(active);
    }

    private synchronized void cancelRequests() {
        wanted = List.of();
    }

    private Map<Cell, BufferedImage> request(Frame frame, Frame last, List<Cell> visible, boolean draw) {
        var viewport = frame.viewport;
        int dx = viewport.x - last.viewport.x, dy = viewport.y - last.viewport.y;
        var ahead = new Rectangle(viewport);
        ahead.grow(SIDE / 2, SIDE / 2);
        if (Math.abs(dx) < viewport.width && Math.abs(dy) < viewport.height)
            ahead.translate(Integer.signum(dx) * SIDE / 2, Integer.signum(dy) * SIDE / 2);
        double leadX = ahead.getCenterX(), leadY = ahead.getCenterY();
        var priority = cells(ahead.union(viewport));
        priority.sort(Comparator.<Cell, Boolean>comparing(cell ->
                        !viewport.intersects(cell.x(), cell.y(), SIDE, SIDE))
                .thenComparingDouble(cell -> Point2D.distanceSq(
                        cell.x() + SIDE / 2., cell.y() + SIDE / 2., leadX, leadY)));
        var images = new HashMap<Cell, BufferedImage>();
        boolean start;
        synchronized (this) {
            if (!frame.raster.equals(active)) {
                active = frame.raster;
                failed = false;
            }
            if (draw) {
                for (var cell : visible) {
                    var image = ready.get(new Chunk(active, cell));
                    if (image != null) images.put(cell, image);
                }
            }
            wanted = priority.size() <= MAX_CHUNKS ? priority : priority.subList(0, MAX_CHUNKS);
            start = !running && !failed && wanted.stream()
                    .anyMatch(cell -> !ready.containsKey(new Chunk(active, cell)));
            if (start) running = true;
        }
        if (start) worker.execute(this::prepare);
        return images;
    }

    private void prepare() {
        while (true) {
            Raster raster;
            Cell cell;
            synchronized (this) {
                raster = active;
                cell = wanted.stream().filter(candidate -> !ready.containsKey(new Chunk(raster, candidate)))
                        .findFirst().orElse(null);
                if (cell == null) {
                    running = false;
                    return;
                }
            }
            BufferedImage image;
            try {
                var area = raster.area(cell);
                // A dry viewport can border water. Keep those chunks on the live path, since
                // the pond and its coping are drawn together and animated by the terrain pass.
                image = CAMPUS.intersects(area) && !world.waterInView(area) ? bake(raster, cell, area) : null;
            } catch (RuntimeException error) {
                synchronized (this) {
                    if (active == raster) failed = true;
                    running = false;
                }
                System.getLogger(CampusGroundCache.class.getName())
                        .log(System.Logger.Level.WARNING, "Could not prepare campus terrain", error);
                return;
            }
            synchronized (this) {
                if (active == raster && wanted.contains(cell)) {
                    ready.put(new Chunk(raster, cell), image);
                    if (ready.size() > MAX_CHUNKS) ready.remove(ready.keySet().iterator().next());
                }
            }
        }
    }

    private BufferedImage bake(Raster raster, Cell cell, Rectangle2D area) {
        var image = new BufferedImage(SIDE, SIDE, BufferedImage.TYPE_INT_RGB);
        var ground = image.createGraphics();
        try {
            ground.setRenderingHints(raster.hints);
            ground.setTransform(new AffineTransform(
                    raster.xScale, 0, 0, raster.yScale, -cell.x(), -cell.y()));
            paintTerrain(ground, area, 0, raster);
        } finally {
            ground.dispose();
        }
        return image;
    }

    private void paintTerrain(Graphics2D ground, Rectangle2D view, double time, Raster raster) {
        world.drawTerrain(ground, view, time, new Point2D.Double(view.getCenterX(), view.getCenterY()),
                raster.worldScale, raster.sunset);
    }

    private static ArrayList<Cell> cells(Rectangle area) {
        var cells = new ArrayList<Cell>();
        for (int row = Math.floorDiv(area.y, SIDE); row <= Math.floorDiv(area.y + area.height - 1, SIDE); row++) {
            for (int column = Math.floorDiv(area.x, SIDE);
                 column <= Math.floorDiv(area.x + area.width - 1, SIDE); column++) {
                cells.add(new Cell(column, row));
            }
        }
        return cells;
    }
}
