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
        var source = read(path);
        image = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB_PRE);
        var graphics = image.createGraphics();
        graphics.drawImage(source, 0, 0, null);
        graphics.dispose();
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

    void draw(Graphics2D graphics, Rectangle2D bounds, Rectangle2D view, boolean sunset) {
        var overlap = bounds.createIntersection(view);
        if (overlap.isEmpty()) return;
        var device = graphics.getTransform();
        double pixelsPerMetre = ModelCoordinateMapper.SCALE *
                Math.max(Math.hypot(device.getScaleX(), device.getShearY()),
                         Math.hypot(device.getShearX(), device.getScaleY()));
        int factor = pixelsPerMetre <= 6 ? 6 : pixelsPerMetre <= 19 ? 2 : 1;
        double unit = ModelCoordinateMapper.SCALE * factor / 42;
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
                var image = tile(prefix + col + "-" + row + ".png");
                // Gutter texels feed interpolation on both sides of the shared edge.
                // Each tile owns only its core rectangle.
                var clipped = (Graphics2D) graphics.create();
                clipped.clip(new Rectangle2D.Double(x, y, (image.getWidth() - 2 * GUTTER) * unit,
                        (image.getHeight() - 2 * GUTTER) * unit));
                var transform = AffineTransform.getTranslateInstance(x - GUTTER * unit, y - GUTTER * unit);
                transform.scale(unit, unit);
                clipped.drawImage(image, transform, null);
                clipped.dispose();
            }
        }
    }
}
