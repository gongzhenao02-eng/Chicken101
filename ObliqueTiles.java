import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import javax.imageio.ImageIO;

/** Raster levels share the seven-texels/metre registration of the original campus sprites. */
final class ObliqueTiles {
    static final String ROOT = "data/campus-model/oblique-hd/";
    private static final int TILE = 384;
    private static final int GUTTER = 2;
    private static final long BYTE_BUDGET = 48L * 1024 * 1024;
    private static final Map<String, ObliqueTiles> BUILDINGS = load();
    // Only used by the Swing paint thread. Track expanded pixel bytes, not compressed PNG bytes.
    private static final Map<String, BufferedImage> CACHE = new LinkedHashMap<>(128, .75f, true);
    private static long cacheBytes;
    private static final ThreadLocal<Frame> CURRENT = new ThreadLocal<>();

    static final class ViewCache implements AutoCloseable {
        private final TileLoadQueue queue = new TileLoadQueue(64L * 1024 * 1024, ObliqueTiles::decode);
        private int factor;
        private double lastX = Double.NaN, lastY;

        Frame begin(Rectangle2D view) {
            double x = view.getCenterX(), y = view.getCenterY();
            double dx = Double.isNaN(lastX) ? 0 : x - lastX;
            double dy = Double.isNaN(lastX) ? 0 : y - lastY;
            lastX = x;
            lastY = y;
            var frame = new Frame(this, Math.signum(dx), Math.signum(dy));
            CURRENT.set(frame);
            return frame;
        }

        int level(double pixels) {
            if (factor == 0) factor = pixels <= 6 ? 6 : pixels <= 19 ? 2 : 1;
            else if (factor == 6 && pixels > 6.45) factor = pixels > 20 ? 1 : 2;
            else if (factor == 2 && pixels < 5.55) factor = 6;
            else if (factor == 2 && pixels > 20) factor = 1;
            else if (factor == 1 && pixels < 18) factor = pixels < 5.55 ? 6 : 2;
            return factor;
        }

        TileLoadQueue.Metrics metrics() { return queue.metrics(); }

        void idle() {
            queue.submit(java.util.Set.of(), java.util.Set.of(), java.util.Set.of());
        }

        @Override public void close() { queue.close(); }
    }

    static final class Frame implements AutoCloseable {
        private final ViewCache cache;
        private final double dx, dy;
        private final LinkedHashSet<String> fallback = new LinkedHashSet<>();
        private final LinkedHashSet<String> detail = new LinkedHashSet<>();
        private final LinkedHashSet<String> nearby = new LinkedHashSet<>();

        private Frame(ViewCache cache, double dx, double dy) {
            this.cache = cache;
            this.dx = dx;
            this.dy = dy;
        }

        private BufferedImage request(String path, boolean coarse) {
            (coarse ? fallback : detail).add(path);
            return cache.queue.get(path);
        }

        @Override public void close() {
            CURRENT.remove();
            cache.queue.submit(fallback, detail, nearby);
        }
    }

    private final String id;
    private final int width;
    private final int height;

    private ObliqueTiles(String id, int width, int height) {
        this.id = id;
        this.width = width;
        this.height = height;
    }

    static ObliqueTiles forId(String id) {
        return BUILDINGS.get(id);
    }

    private static Map<String, ObliqueTiles> load() {
        if (!GameAssets.isAvailable(ROOT + "tiles.tsv")) return Map.of();
        Map<String, ObliqueTiles> tiles = new HashMap<>();
        try (var reader = new BufferedReader(new InputStreamReader(
                GameAssets.open(ROOT + "tiles.tsv"), StandardCharsets.UTF_8))) {
            for (String line; (line = reader.readLine()) != null;) {
                String[] item = line.split("\t");
                tiles.put(item[0], new ObliqueTiles(item[0], Integer.parseInt(item[1]), Integer.parseInt(item[2])));
            }
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        return Map.copyOf(tiles);
    }

    BufferedImage heights() {
        return read(ROOT + id + "-height.png");
    }

    private static BufferedImage read(String path) {
        try (var input = GameAssets.open(path)) {
            var image = ImageIO.read(input);
            if (image == null) throw new IOException("Unreadable building tile: " + path);
            return image;
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private static BufferedImage tile(String path) {
        BufferedImage image = CACHE.get(path);
        if (image != null) return image;
        image = decode(path);
        long bytes = image.getWidth() * image.getHeight() * 4L;
        while (cacheBytes + bytes > BYTE_BUDGET && !CACHE.isEmpty()) {
            var entries = CACHE.values().iterator();
            var oldest = entries.next();
            cacheBytes -= oldest.getWidth() * oldest.getHeight() * 4L;
            entries.remove();
        }
        CACHE.put(path, image);
        cacheBytes += bytes;
        return image;
    }

    private static BufferedImage decode(String path) {
        var source = read(path);
        var image = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB_PRE);
        var graphics = image.createGraphics();
        graphics.drawImage(source, 0, 0, null);
        graphics.dispose();
        return image;
    }

    void draw(Graphics2D graphics, Rectangle2D bounds, Rectangle2D view, boolean sunset) {
        draw(graphics, bounds, view, sunset, null, null);
    }

    void draw(Graphics2D graphics, Rectangle2D bounds, Rectangle2D view, boolean sunset,
              BufferedImage preview, AffineTransform previewPlacement) {
        var overlap = bounds.createIntersection(view);
        if (overlap.isEmpty()) return;
        var device = graphics.getTransform();
        double pixelsPerMetre = ModelCoordinateMapper.SCALE *
                Math.max(Math.hypot(device.getScaleX(), device.getShearY()),
                         Math.hypot(device.getShearX(), device.getScaleY()));
        Frame frame = CURRENT.get();
        int factor = frame == null ? (pixelsPerMetre <= 6 ? 6 : pixelsPerMetre <= 19 ? 2 : 1)
                : frame.cache.level(pixelsPerMetre);
        // The atlas is baked before placement. All levels must fit the placed sprite,
        // including the library's uniform scale around its campus anchor.
        double texel = bounds.getWidth() / width;
        double unit = texel * factor;
        double span = TILE * unit;
        int widthAtLevel = width / factor, heightAtLevel = height / factor;
        int left = (int) Math.floor((overlap.getMinX() - bounds.getX()) / span);
        int top = (int) Math.floor((overlap.getMinY() - bounds.getY()) / span);
        int right = Math.min((widthAtLevel - 1) / TILE,
                (int) Math.floor((overlap.getMaxX() - bounds.getX()) / span));
        int bottom = Math.min((heightAtLevel - 1) / TILE,
                (int) Math.floor((overlap.getMaxY() - bounds.getY()) / span));
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        String prefix = ROOT + id + "/" + (sunset ? "sunset" : "day") + "/" + factor + "/";
        for (int row = top; row <= bottom; row++) {
            for (int col = left; col <= right; col++) {
                double x = bounds.getX() + col * span, y = bounds.getY() + row * span;
                String key = prefix + col + "-" + row + ".png";
                BufferedImage image = frame == null ? tile(key) : frame.request(key, factor == 6);
                var clipped = (Graphics2D) graphics.create();
                // Each tile owns its core, including when a lower level supplies its pixels.
                clipped.clip(new Rectangle2D.Double(x, y, Math.min(TILE, widthAtLevel - col * TILE) * unit,
                        Math.min(TILE, heightAtLevel - row * TILE) * unit));
                if (image != null) {
                    paintTile(clipped, image, x, y, unit);
                } else {
                    int coarseCol = col * factor / 6, coarseRow = row * factor / 6;
                    double coarseUnit = texel * 6;
                    var coarse = factor == 6 ? null
                            : frame.request(path(sunset, 6, coarseCol, coarseRow), true);
                    if (coarse != null) {
                        paintTile(clipped, coarse, bounds.getX() + coarseCol * TILE * coarseUnit,
                                bounds.getY() + coarseRow * TILE * coarseUnit, coarseUnit);
                    } else if (preview != null) {
                        clipped.drawImage(preview, previewPlacement, null);
                    }
                }
                clipped.dispose();
            }
        }
        if (frame != null) {
            int nextCol = frame.dx < 0 ? left - 1 : right + 1;
            int nextRow = frame.dy < 0 ? top - 1 : bottom + 1;
            if (frame.dx != 0 && nextCol >= 0 && nextCol * TILE < widthAtLevel) {
                for (int row = top; row <= bottom; row++) frame.nearby.add(path(sunset, factor, nextCol, row));
            }
            if (frame.dy != 0 && nextRow >= 0 && nextRow * TILE < heightAtLevel) {
                for (int col = left; col <= right; col++) frame.nearby.add(path(sunset, factor, col, nextRow));
            }
        }
    }

    private String path(boolean sunset, int factor, int column, int row) {
        return ROOT + id + "/" + (sunset ? "sunset" : "day") + "/" + factor + "/" + column + "-" + row + ".png";
    }

    private static void paintTile(Graphics2D graphics, BufferedImage image, double x, double y, double unit) {
        var transform = AffineTransform.getTranslateInstance(x - GUTTER * unit, y - GUTTER * unit);
        transform.scale(unit, unit);
        graphics.drawImage(image, transform, null);
    }
}
