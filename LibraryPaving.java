import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.GradientPaint;
import java.awt.geom.Path2D;
import javax.imageio.ImageIO;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Six rows of library-side stones, counted counterclockwise from the southwest corner. */
final class LibraryPaving {
    private static final String CONFIG = "data/campus-model/library-paving.properties";
    // The surveyed ring stands away from the registered building footprint.
    private final double innerWest, innerEast, innerSouth, innerNorth;
    private static final int PIXELS_PER_METRE = 32;
    private static final Color DARK = new Color(112, 119, 123);
    private static final Color LIGHT = new Color(177, 183, 182);
    private static final Color BAR = new Color(132, 139, 143);
    private static final Color JOINT = new Color(54, 60, 64);
    private static final double MARGIN = 2.5;
    private final Rectangle2D bounds;
    private final BufferedImage image;
    private final float joint;
    private final int veinAlpha;
    private final double length;
    private final double width;

    LibraryPaving() {
        Properties settings = load();
        double clearance = setback(settings, "ring.setback.m", "3.0");
        innerWest = 36.8 - clearance;
        innerEast = 127.2 + clearance;
        innerSouth = -83.7 - clearance;
        innerNorth = -23.7 + clearance;
        joint = (float) measure(settings, "joint.width.m", "0.035");
        veinAlpha = Math.min(255, Integer.parseInt(settings.getProperty("marble.vein.alpha", "52")));
        if (veinAlpha < 0) throw new IllegalArgumentException("Invalid marble opacity");
        int rows = count(settings, "rows");
        width = measure(settings, "tile.width.m");
        length = measure(settings, "tile.length.m");
        double band = rows * width;
        if (rows > 20 || band > 8) throw new IllegalArgumentException("Library paving band is too wide");

        // Model measurements follow the registered library footprint in plans.tsv.
        // The north closing stones and west return absorb survey uncertainty.
        double west = innerWest - band, east = innerEast + band;
        double south = innerSouth - band, north = innerNorth + band;
        var southWest = ModelCoordinateMapper.point(west - MARGIN, south - MARGIN);
        var northEast = ModelCoordinateMapper.point(east + MARGIN, north + MARGIN);
        bounds = new Rectangle2D.Double(southWest.x, northEast.y,
                northEast.x - southWest.x, southWest.y - northEast.y);
        image = new BufferedImage((int) Math.ceil(bounds.getWidth() * PIXELS_PER_METRE / ModelCoordinateMapper.SCALE),
                (int) Math.ceil(bounds.getHeight() * PIXELS_PER_METRE / ModelCoordinateMapper.SCALE),
                BufferedImage.TYPE_INT_ARGB_PRE);
        var painter = image.createGraphics();
        painter.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        painter.scale(image.getWidth() / bounds.getWidth(), image.getHeight() / bounds.getHeight());
        painter.translate(-bounds.getX(), -bounds.getY());
        painter.transform(ModelCoordinateMapper.modelToWorld());

        // South: southwest -> southeast; place six rows outside the library footprint.
        int southCount = count(settings,"south.count");
        band(painter, innerWest, innerEast, innerSouth, innerSouth - band, southCount, rows, DARK, false);
        southDetails(painter, settings, southCount);
        // East: southeast -> northeast. Dark blocks precede the lighter blocks.
        int dark = count(settings,"east.dark.count"), light = count(settings,"east.light.count");
        double middle = innerSouth + (innerNorth - innerSouth) * dark / (dark + light);
        crosswise(painter, innerSouth, middle, innerEast, innerEast + band, dark, rows, DARK, true);
        crosswise(painter, middle, innerNorth, innerEast, innerEast + band, light, rows, LIGHT, true);

        // North: northeast -> northwest, with distinct crossbars and two short/long groups.
        double x = innerEast;
        x = northSegment(painter, x, count(settings,"north.regular.count"),length,innerNorth,north,rows,DARK);
        x = northBars(painter, x, count(settings,"north.bars.count"),
                measure(settings,"north.bar.length.m"),innerNorth,north);
        x = northSegment(painter, x, count(settings,"north.firstShort.count"),
                measure(settings,"north.short.length.m"),innerNorth,north,rows,LIGHT);
        x = northSegment(painter, x, count(settings,"north.firstLong.count"),
                measure(settings,"north.long.length.m"),innerNorth,north,rows,DARK);
        x = northSegment(painter, x, count(settings,"north.secondShort.count"),
                measure(settings,"north.short.length.m"),innerNorth,north,rows,LIGHT);
        x = northSegment(painter, x, count(settings,"north.secondLong.count"),
                measure(settings,"north.long.length.m"),innerNorth,north,rows,DARK);
        int closing = count(settings,"north.closure.count")
                + (int) Math.round(2 * clearance / length);
        if (x - innerWest < 0.5) throw new IllegalArgumentException("North library paving exceeds its available length");
        band(painter, innerWest, x, innerNorth, north, closing, rows, LIGHT, false);

        // West: northwest -> southwest, distributed between the registered corners.
        crosswise(painter, innerNorth, innerSouth, innerWest, west, count(settings,"west.count"), rows, DARK, true);
        for (double cornerX : new double[]{innerWest, innerEast}) {
            double edgeX = cornerX == innerWest ? west : east;
            band(painter, cornerX, edgeX, innerSouth, south, Math.max(1, (int) Math.round(band / length)),
                    rows, DARK, false);
            band(painter, cornerX, edgeX, innerNorth, north, Math.max(1, (int) Math.round(band / length)),
                    rows, LIGHT, false);
        }
        painter.dispose();
    }

    private double northSegment(Graphics2D g, double end, int pieces,
                                       double length, double inner, double outer, int rows, Color colour) {
        double start = end - pieces * length;
        if (start < innerWest) throw new IllegalArgumentException("North library paving exceeds its available length");
        band(g, start, end, inner, outer, pieces, rows, colour, false);
        return start;
    }

    /** Keep individual crossbars within each course of the walkway. */
    private double northBars(Graphics2D g, double end, int pieces, double length,
                                    double inner, double outer) {
        double start = end - pieces * length;
        if (start < innerWest) throw new IllegalArgumentException("North crossbars exceed available length");
        band(g, start, end, inner, outer, pieces, Math.max(1, (int) Math.round((outer - inner) / this.length)), BAR, false);
        return start;
    }

    /** The pale stop, its iron posts, and the path entering at the 52nd stone. */
    private void southDetails(Graphics2D g, Properties settings, int pieces) {
        int stopStart = count(settings,"south.stop.start"), stopEnd = count(settings,"south.stop.end");
        int pathIndex = count(settings,"south.path.index");
        if (stopStart >= stopEnd || stopEnd >= pieces || pathIndex >= pieces)
            throw new IllegalArgumentException("South landmark lies beyond the counted stones");
        double unit = (innerEast - innerWest) / pieces;
        double stopX = innerWest + (stopStart - 1) * unit, stopWidth = (stopEnd - stopStart + 1) * unit;
        double parkingWidth = measure(settings, "south.stop.width.m", "1.20");
        band(g, stopX, stopX + stopWidth, innerSouth, innerSouth + parkingWidth,
                stopEnd - stopStart + 1, Math.max(1, (int) Math.round(parkingWidth / length)), LIGHT, false);
        for (int index = stopStart; index <= stopEnd; index += 2) {
            double x = innerWest + (index - .5) * unit;
            double y = innerSouth + parkingWidth / 2;
            g.setColor(new Color(68, 73, 76));
            g.fill(new java.awt.geom.Ellipse2D.Double(x - .07, y - .07, .14, .14));
            g.setColor(new Color(196, 200, 202));
            g.fill(new java.awt.geom.Ellipse2D.Double(x - .04, y - .02, .065, .065));
        }

        double pathX = innerWest + (pathIndex - 1) * unit;
        double square = measure(settings, "south.path.square.m", "0.30");
        int columns = 6;
        int depth = 8;
        for (int row = 0; row < depth; row++) {
            for (int col = 0; col < columns; col++) {
                double x = pathX + col * square, y = innerSouth + row * square;
                Color colour = (col == 1 || col == columns - 2) && row % 2 == 0 ? DARK : LIGHT;
                band(g, x, x + square, y, y + square, 1, 1, colour, false);
            }
        }
    }

    private void crosswise(Graphics2D g, double from, double to, double inner, double outer,
                           int count, int rows, Color colour, boolean vertical) {
        int courses = Math.max(1, (int) Math.round(rows * width / length));
        int columns = Math.max(1, (int) Math.round(Math.abs(to - from) / (count * width)));
        band(g, from, to, inner, outer, count * columns, courses, colour, vertical);
    }

    /** Draw along a line, dividing the measured span evenly into the requested count. */
    private void band(Graphics2D g, double from, double to, double inner, double outer,
                             int count, int rows, Color colour, boolean vertical) {
        double step = (to - from) / count;
        double cross = (outer - inner) / rows;
        for (int row = 0; row < rows; row++) for (int index = 0; index < count; index++) {
            double a = from + index * step, b = inner + row * cross;
            double x = vertical ? b : a, y = vertical ? a : b;
            double w = vertical ? cross : step, h = vertical ? step : cross;
            var cell = new Rectangle2D.Double(Math.min(x,x+w), Math.min(y,y+h), Math.abs(w), Math.abs(h));
            double inset = Math.min(joint / 2, Math.min(cell.width, cell.height) * .2);
            g.setColor(JOINT);
            g.fill(cell);
            var face = new Rectangle2D.Double(cell.x + inset, cell.y + inset,
                    cell.width - 2 * inset, cell.height - 2 * inset);
            int tint = (index * 7 + row * 11) % 15 - 7;
            g.setPaint(new GradientPaint((float) face.x, (float) face.y, tone(colour, tint + 12),
                    (float) face.getMaxX(), (float) face.getMaxY(), tone(colour, tint - 8)));
            g.fill(face);

            var stone = (Graphics2D) g.create();
            stone.clip(face);
            stone.setColor(new Color(230, 236, 235, veinAlpha));
            double phase = ((index * 13 + row * 5) % 19) / 19.0;
            for (int vein = 0; vein < 2; vein++) {
                double v = face.y + face.height * (phase - .45 + vein * .42);
                var line = new Path2D.Double();
                line.moveTo(face.x, v);
                line.curveTo(face.x + face.width * .27, v + face.height * .63,
                        face.x + face.width * .58, v - face.height * .24,
                        face.getMaxX(), v + face.height * .55);
                stone.setStroke(new BasicStroke(vein == 0 ? .032f : .017f));
                stone.draw(line);
            }
            stone.dispose();
        }
    }

    private static Color tone(Color base, int amount) {
        return new Color(base.getRed()+amount,base.getGreen()+amount,base.getBlue()+amount);
    }

    void paint(Graphics2D graphics, Rectangle2D view) {
        if (!bounds.intersects(view)) return;
        AffineTransform at = AffineTransform.getTranslateInstance(bounds.getX(),bounds.getY());
        at.scale(bounds.getWidth()/image.getWidth(), bounds.getHeight()/image.getHeight());
        graphics.drawImage(image,at,null);
    }

    static double gardenSetback() {
        return setback(load(), "garden.setback.m", "3.0");
    }

    private static double setback(Properties settings, String key, String fallback) {
        double value = Double.parseDouble(settings.getProperty(key, fallback));
        if (!Double.isFinite(value) || value < 0 || value > 10)
            throw new IllegalArgumentException("Invalid paving setback (0–10 metres): " + key);
        return value;
    }

    /** Export the same stones that the game renders, with north at the top. */
    public static void main(String[] args) throws IOException {
        var paving = new LibraryPaving();
        var garden = CampusGeometryData.ground("Library | elliptical garden");
        var building = CampusGeometryData.entry("11").outline();
        var view = paving.bounds.createUnion(garden.getBounds2D());
        double scale = PIXELS_PER_METRE / ModelCoordinateMapper.SCALE;
        int margin = 48;
        var plan = new BufferedImage((int) Math.ceil(view.getWidth() * scale) + margin * 2,
                (int) Math.ceil(view.getHeight() * scale) + margin * 2, BufferedImage.TYPE_INT_RGB);
        var g = plan.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(233, 235, 226));
        g.fillRect(0, 0, plan.getWidth(), plan.getHeight());
        g.translate(margin, margin);
        g.scale(scale, scale);
        g.translate(-view.getX(), -view.getY());
        g.setColor(new Color(173, 195, 157));
        g.fill(garden);
        g.setColor(new Color(184, 199, 207));
        g.fill(building);
        paving.paint(g, view);
        g.dispose();
        ImageIO.write(plan, "png", Path.of(args.length == 0 ? "library-paving-plan.png" : args[0]).toFile());
    }

    private static Properties load() {
        var p = new Properties();
        try (InputStream source = configSource()) { p.load(source); }
        catch (IOException e) { throw new UncheckedIOException(e); }
        return p;
    }

    private static InputStream configSource() throws IOException {
        Path editable = Path.of(CONFIG);
        if (Files.isRegularFile(editable)) return Files.newInputStream(editable);
        try {
            Path executable = Path.of(LibraryPaving.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            Path besideJar = executable.getParent().resolve(CONFIG);
            if (Files.isRegularFile(besideJar)) return Files.newInputStream(besideJar);
        } catch (java.net.URISyntaxException ignored) { }
        return GameAssets.open(CONFIG);
    }

    private static int count(Properties p, String key) {
        int value = Integer.parseInt(p.getProperty(key));
        if (value < 1 || value > 1000) throw new IllegalArgumentException("Invalid paving count: " + key);
        return value;
    }
    private static double measure(Properties p, String key) {
        return measure(p, key, null);
    }

    private static double measure(Properties p, String key, String fallback) {
        double value = Double.parseDouble(p.getProperty(key, fallback));
        if (!Double.isFinite(value) || value <= 0 || value > 10) throw new IllegalArgumentException("Invalid paving size: " + key);
        return value;
    }
}
