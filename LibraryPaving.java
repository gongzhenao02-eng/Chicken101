import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Library perimeter paving shared by the overhead and street renderers. */
final class LibraryPaving {
    private static final Properties SETTINGS = loadSettings();
    private static final double TILE = setting("tile.length.m", .60, .15, 1.20) * ModelCoordinateMapper.SCALE;
    private static final double WIDTH_RATIO = setting("tile.width.m", .30, .08, .80)
            * ModelCoordinateMapper.SCALE / TILE;
    private static final int ROWS = count("rows", 6, 12);
    private static final int SOUTH = count("south.count", 145, 240);
    private static final int EAST_DARK = count("east.dark.count", count("west.dark.count", 56, 120), 120);
    private static final int EAST_LIGHT = count("east.light.count", count("west.light.count", 36, 120), 120);
    private static final int RESOLUTION = 8;
    private static final Point2D.Double START = ModelCoordinateMapper.point(125, -85);
    private static final Point2D.Double CORNER = new Point2D.Double(START.x - (SOUTH - .5) * TILE, START.y);
    private static final double NORTH_Y = Math.min(START.y - (EAST_DARK + EAST_LIGHT) * TILE,
            ModelCoordinateMapper.point(125, -24).y);
    private static final double PATH_WIDTH = ROWS * WIDTH_RATIO * TILE;
    // Reflect the survey's local grid into its counterclockwise world placement.
    private static final double REFLECTION = 2 * ModelCoordinateMapper.point(81.65, -85).x;
    private static final int LEFT = (int) Math.floor(CORNER.x - PATH_WIDTH - TILE);
    private static final int TOP = (int) Math.floor(NORTH_Y - PATH_WIDTH - TILE);
    private static final int RIGHT = (int) Math.ceil(START.x + PATH_WIDTH + TILE);
    private static final int BOTTOM = (int) Math.ceil(START.y + PATH_WIDTH + TILE);
    private static final Rectangle2D BOUNDS = new Rectangle2D.Double(REFLECTION - RIGHT, TOP, RIGHT - LEFT, BOTTOM - TOP);
    private static final int DARK = 0x777e87, LIGHT = 0xb8bfc6, INSERT = 0x67727d;
    private static final List<Point2D.Double> POSTS = posts();
    private static final BufferedImage STONE = makeStone();
    private static final int[] PIXELS = ((DataBufferInt) STONE.getRaster().getDataBuffer()).getData();

    private LibraryPaving() { }

    private static Properties loadSettings() {
        var settings = new Properties();
        Path override = Path.of("data", "library-paving.properties");
        try (var source = Files.isRegularFile(override) ? Files.newInputStream(override)
                : LibraryPaving.class.getResourceAsStream("/data/library-paving.properties")) {
            if (source != null) settings.load(new InputStreamReader(source, StandardCharsets.UTF_8));
        } catch (IOException | IllegalArgumentException error) {
            System.err.println("Library paving settings: " + error.getMessage());
        }
        return settings;
    }

    private static double setting(String key, double fallback, double min, double max) {
        try {
            double value = Double.parseDouble(SETTINGS.getProperty(key, Double.toString(fallback)).trim());
            if (value >= min && value <= max) return value;
        } catch (NumberFormatException ignored) {
            // An incomplete edit can use the surveyed default.
        }
        return fallback;
    }

    private static int count(String key, int fallback, int max) {
        try {
            int value = Integer.parseInt(SETTINGS.getProperty(key, Integer.toString(fallback)).trim());
            if (value >= 1 && value <= max) return value;
        } catch (NumberFormatException ignored) {
            // Counts must be whole numbers.
        }
        return fallback;
    }

    private static List<Point2D.Double> posts() {
        var points = new ArrayList<Point2D.Double>();
        for (int tile = 6; tile <= Math.min(44, SOUTH); tile += 2) {
            points.add(new Point2D.Double(REFLECTION - START.x + (tile - .5) * TILE, START.y - TILE));
        }
        return List.copyOf(points);
    }

    static List<Point2D.Double> postsOnParkingEdge() { return POSTS; }

    private static BufferedImage makeStone() {
        var image = new BufferedImage((RIGHT - LEFT) * RESOLUTION, (BOTTOM - TOP) * RESOLUTION,
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.scale(RESOLUTION, RESOLUTION);
        g.translate(-LEFT, -TOP);
        var side = (Graphics2D) g.create();
        side.translate(START.x, START.y);
        side.scale(-TILE, TILE);
        for (int n = 1; n <= SOUTH; n++) {
            double length = switch (n) {
                case 49 -> .8;
                case 53 -> .5;
                case 54 -> .7;
                default -> n == SOUTH ? .5 : 1;
            };
            for (int row = 0; row < ROWS; row++) {
                boolean accent = n >= 120 && row == 1 && n % 4 == 0;
                brick(side, n - 1, row * WIDTH_RATIO, length, WIDTH_RATIO, accent ? INSERT : DARK);
            }
        }
        for (int n = 6; n <= Math.min(44, SOUTH); n++) {
            for (int row = 1; row <= 4; row++) brick(side, n - 1, -row * .5, 1, .5, LIGHT);
        }
        // Side path meets the main paving at the 52–54 transition.
        for (int row = 0; SOUTH >= 54 && row < 8; row++) {
            for (int col = 0; col < 5; col++) {
                int color = (col == 1 || col == 3) && row % 2 == col / 2 ? INSERT : LIGHT;
                brick(side, 51.5 + col * .5, -.5 - row * .5, .5, .5, color);
            }
        }
        side.dispose();

        var returnWalk = (Graphics2D) g.create();
        returnWalk.translate(CORNER.x, CORNER.y);
        returnWalk.rotate(-Math.PI / 2);
        returnWalk.scale(TILE, -TILE);
        for (int n = 0; n < EAST_DARK + EAST_LIGHT; n++) {
            double length = n == EAST_DARK - 1 ? .8 : 1;
            column(returnWalk, n, length, n < EAST_DARK ? DARK : LIGHT, false);
        }
        double eastEnd = (START.y - NORTH_Y) / TILE;
        for (double x = EAST_DARK + EAST_LIGHT; x < eastEnd - .001; x++) {
            column(returnWalk, x, Math.min(1, eastEnd - x), LIGHT, false);
        }
        returnWalk.dispose();
        drawNorth(g);
        drawWest(g);
        // Square corner pads link the four strips outside the survey reference lines.
        double w = ROWS * WIDTH_RATIO;
        var corners = (Graphics2D) g.create();
        for (double x : new double[]{CORNER.x, START.x}) {
            for (double y : new double[]{NORTH_Y, START.y}) {
                corners.setTransform(g.getTransform());
                corners.translate(x, y);
                corners.scale(x == CORNER.x ? -TILE : TILE, y == NORTH_Y ? -TILE : TILE);
                for (int col = 0; col < ROWS; col++) column(corners, col * w / ROWS, w / ROWS, DARK, false);
            }
        }
        corners.dispose();
        g.dispose();
        return image;
    }

    private record Run(int count, double length, int color) { }

    private static void drawNorth(Graphics2D target) {
        double toTiles = ModelCoordinateMapper.SCALE / TILE;
        double shortTile = setting("north.short.length.m", .30, .08, 1.2) * toTiles;
        double longTile = setting("north.long.length.m", .60, .08, 1.2) * toTiles;
        var runs = List.of(
                new Run(count("north.regular.count", 85, 240), 1, DARK),
                new Run(count("north.bars.count", 25, 120),
                        setting("north.bar.length.m", .24, .08, 1.2) * toTiles, INSERT),
                new Run(count("north.firstShort.count", 2, 120), shortTile, DARK),
                new Run(count("north.firstLong.count", 13, 120), longTile, DARK),
                new Run(count("north.secondShort.count", 1, 120), shortTile, DARK),
                new Run(count("north.secondLong.count", 6, 120), longTile, DARK));
        var g = (Graphics2D) target.create();
        g.translate(CORNER.x, NORTH_Y);
        g.scale(TILE, -TILE);
        double limit = (START.x - CORNER.x) / TILE, x = 0;
        for (Run run : runs) {
            for (int n = 0; n < run.count && x < limit; n++) {
                double length = Math.min(run.length, limit - x);
                column(g, x, length, run.color, x < 1);
                x += length;
            }
        }
        int fill = count("north.closure.count", 29, 120);
        double rest = (limit - x) / fill;
        for (int n = 0; n < fill && rest > .001; n++) column(g, x + n * rest, rest, LIGHT, false);
        g.dispose();
    }

    private static void drawWest(Graphics2D target) {
        var g = (Graphics2D) target.create();
        g.translate(START.x, NORTH_Y);
        g.rotate(Math.PI / 2);
        g.scale(TILE, -TILE);
        int tiles = count("west.count", count("east.count", 72, 240), 240);
        double length = (START.y - NORTH_Y) / (tiles * TILE);
        for (int n = 0; n < tiles; n++) {
            column(g, n * length, length, n == tiles - 1 ? LIGHT : DARK, n < 8);
        }
        g.dispose();
    }

    private static void column(Graphics2D g, double x, double length, int color, boolean edge) {
        for (int row = 0; row < ROWS; row++) {
            brick(g, x, row * WIDTH_RATIO, length, WIDTH_RATIO, edge && row == 0 ? INSERT : color);
        }
    }

    private static void brick(Graphics2D g, double x, double y, double length, double width, int color) {
        int shade = Math.floorMod((int) (x * 127 + y * 83), 7) - 3;
        g.setColor(new Color(0x626972));
        g.fill(new Rectangle2D.Double(x, y, length, width));
        g.setColor(new Color(color + shade * 0x010101));
        double seam = Math.min(.026, Math.min(length, width) / 5);
        g.fill(new Rectangle2D.Double(x + seam, y + seam, length - 2 * seam, width - 2 * seam));
    }

    static void draw(Graphics2D target, Rectangle2D view) {
        if (!view.intersects(BOUNDS)) return;
        var g = (Graphics2D) target.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        var at = AffineTransform.getTranslateInstance(REFLECTION - LEFT, TOP);
        at.scale(-1.0 / RESOLUTION, 1.0 / RESOLUTION);
        g.drawImage(STONE, at, null);
        g.dispose();
    }

    static int sample(double x, double y, int ground) {
        if (!BOUNDS.contains(x, y)) return ground;
        int px = STONE.getWidth() - 1 - (int) ((x - BOUNDS.getMinX()) * RESOLUTION);
        int py = (int) ((y - TOP) * RESOLUTION);
        int stone = PIXELS[px + py * STONE.getWidth()];
        return stone == 0 ? ground : stone;
    }
}
