import java.awt.BasicStroke;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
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
    private static final double WEST = 36.8, EAST = 127.2, SOUTH = -83.7, NORTH = -23.7;
    private static final int PIXELS_PER_METRE = 8;
    private static final Color DARK = new Color(112, 119, 123);
    private static final Color LIGHT = new Color(177, 183, 182);
    private static final Color BAR = new Color(132, 139, 143);
    private static final Color JOINT = new Color(65, 76, 80, 110);
    private static final double MARGIN = 2.5;
    private final Rectangle2D bounds;
    private final BufferedImage image;

    LibraryPaving() {
        Properties settings = load();
        int rows = count(settings, "rows");
        double width = measure(settings, "tile.width.m");
        double length = measure(settings, "tile.length.m");
        double band = rows * width;
        if (rows > 20 || band > 8) throw new IllegalArgumentException("Library paving band is too wide");

        // Model measurements follow the registered library footprint in plans.tsv.
        // The north closing stones and west return absorb survey uncertainty.
        double west = WEST - band, east = EAST + band;
        double south = SOUTH - band, north = NORTH + band;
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
        band(painter, WEST, EAST, SOUTH, SOUTH - band, southCount, rows, DARK, false);
        southDetails(painter, settings, band, southCount);
        // East: southeast -> northeast. Dark blocks precede the lighter blocks.
        int dark = count(settings,"east.dark.count"), light = count(settings,"east.light.count");
        double middle = SOUTH + (NORTH - SOUTH) * dark / (dark + light);
        band(painter, SOUTH, middle, EAST, EAST + band, dark, rows, DARK, true);
        band(painter, middle, NORTH, EAST, EAST + band, light, rows, LIGHT, true);

        // North: northeast -> northwest, with distinct crossbars and two short/long groups.
        double x = EAST;
        x = northSegment(painter, x, count(settings,"north.regular.count"),length,NORTH,north,rows,DARK);
        x = northBars(painter, x, count(settings,"north.bars.count"),
                measure(settings,"north.bar.length.m"),NORTH,north);
        x = northSegment(painter, x, count(settings,"north.firstShort.count"),
                measure(settings,"north.short.length.m"),NORTH,north,rows,LIGHT);
        x = northSegment(painter, x, count(settings,"north.firstLong.count"),
                measure(settings,"north.long.length.m"),NORTH,north,rows,DARK);
        x = northSegment(painter, x, count(settings,"north.secondShort.count"),
                measure(settings,"north.short.length.m"),NORTH,north,rows,LIGHT);
        x = northSegment(painter, x, count(settings,"north.secondLong.count"),
                measure(settings,"north.long.length.m"),NORTH,north,rows,DARK);
        int closing = count(settings,"north.closure.count");
        if (x - WEST < 0.5) throw new IllegalArgumentException("North library paving exceeds its available length");
        band(painter, WEST, x, NORTH, north, closing, rows, LIGHT, false);

        // West: northwest -> southwest, distributed between the registered corners.
        band(painter, SOUTH, NORTH, WEST, west, count(settings,"west.count"), rows, DARK, true);
        painter.dispose();
    }

    private static double northSegment(Graphics2D g, double end, int pieces,
                                       double length, double inner, double outer, int rows, Color colour) {
        double start = end - pieces * length;
        if (start < WEST) throw new IllegalArgumentException("North library paving exceeds its available length");
        band(g, start, end, inner, outer, pieces, rows, colour, false);
        return start;
    }

    /** The north crossbars span the full band rather than repeat six row seams. */
    private static double northBars(Graphics2D g, double end, int pieces, double length,
                                    double inner, double outer) {
        double start = end - pieces * length;
        if (start < WEST) throw new IllegalArgumentException("North crossbars exceed available length");
        band(g, start, end, inner, outer, pieces, 1, BAR, false);
        return start;
    }

    /** The pale stop, its iron posts, and the path entering at the 52nd stone. */
    private static void southDetails(Graphics2D g, Properties settings, double bandWidth, int pieces) {
        int stopStart = count(settings,"south.stop.start"), stopEnd = count(settings,"south.stop.end");
        int pathIndex = count(settings,"south.path.index");
        if (stopStart >= stopEnd || stopEnd >= pieces || pathIndex >= pieces)
            throw new IllegalArgumentException("South landmark lies beyond the counted stones");
        double unit = (EAST - WEST) / pieces;
        double stopX = WEST + stopStart * unit, stopWidth = (stopEnd - stopStart) * unit;
        var platform = new Rectangle2D.Double(stopX, SOUTH, stopWidth, 1.15);
        g.setColor(new Color(173,180,182)); g.fill(platform);
        g.setColor(new Color(99,111,115));
        g.setStroke(new BasicStroke(.055f)); g.draw(platform);
        g.draw(new java.awt.geom.Line2D.Double(stopX,SOUTH+.32,stopX+stopWidth,SOUTH+.32));
        for (double x = stopX + unit; x < stopX + stopWidth; x += unit * 2) {
            g.setColor(new Color(123,134,139,90));
            g.draw(new java.awt.geom.Line2D.Double(x,SOUTH,x,SOUTH+1.15));
        }
        for (double x = stopX + unit; x < stopX + stopWidth; x += unit * 2.1) {
            g.setColor(new Color(84,92,95,120));
            g.fill(new java.awt.geom.Ellipse2D.Double(x-.13,SOUTH+.54,.26,.26));
            g.setColor(new Color(203,150,79));
            g.fill(new java.awt.geom.Ellipse2D.Double(x-.08,SOUTH+.59,.16,.16));
        }

        double pathX = WEST + pathIndex * unit;
        band(g, SOUTH, SOUTH+2.35, pathX-unit*.30, pathX+unit*2.20,
                6, 3, LIGHT, true);
        // Leave the narrow open seam beside the spur visible through the paving.
        g.setComposite(AlphaComposite.Clear);
        g.fill(new Rectangle2D.Double(pathX+unit*2.25,SOUTH-bandWidth,
                unit*1.20,bandWidth+1.55));
        g.setComposite(AlphaComposite.SrcOver);
    }

    /** Draw along a line, dividing the measured span evenly into the requested count. */
    private static void band(Graphics2D g, double from, double to, double inner, double outer,
                             int count, int rows, Color colour, boolean vertical) {
        double step = (to - from) / count;
        double cross = (outer - inner) / rows;
        for (int row = 0; row < rows; row++) for (int index = 0; index < count; index++) {
            double a = from + index * step, b = inner + row * cross;
            double x = vertical ? b : a, y = vertical ? a : b;
            double w = vertical ? cross : step, h = vertical ? step : cross;
            var cell = new Rectangle2D.Double(Math.min(x,x+w), Math.min(y,y+h), Math.abs(w), Math.abs(h));
            g.setColor(tone(colour, (index * 7 + row * 11) % 13 - 6));
            g.fill(cell);
            g.setColor(JOINT);
            g.setStroke(new BasicStroke(.015f));
            g.draw(cell);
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
        double value = Double.parseDouble(p.getProperty(key));
        if (!Double.isFinite(value) || value <= 0 || value > 10) throw new IllegalArgumentException("Invalid paving size: " + key);
        return value;
    }
}
