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

/** First perimeter survey, in tile counts. The surveyed runs can be adjusted independently. */
final class LibraryPaving {
    private static final double TILE = .60 * ModelCoordinateMapper.SCALE;
    private static final int RESOLUTION = 8;
    private static final Point2D.Double START = ModelCoordinateMapper.point(125, -85);
    private static final Point2D.Double CORNER = new Point2D.Double(START.x - 144.5 * TILE, START.y);
    private static final int LEFT = (int) Math.floor(CORNER.x - 6 * TILE);
    private static final int TOP = (int) Math.floor(CORNER.y - 94 * TILE);
    private static final int RIGHT = (int) Math.ceil(START.x + 2 * TILE);
    private static final int BOTTOM = (int) Math.ceil(START.y + 5 * TILE);
    private static final Rectangle2D BOUNDS = new Rectangle2D.Double(LEFT, TOP, RIGHT - LEFT, BOTTOM - TOP);
    private static final int DARK = 0x777e87, LIGHT = 0xb8bfc6, INSERT = 0x67727d;
    private static final List<Point2D.Double> POSTS = posts();
    private static final BufferedImage STONE = makeStone();
    private static final int[] PIXELS = ((DataBufferInt) STONE.getRaster().getDataBuffer()).getData();

    private LibraryPaving() { }

    private static List<Point2D.Double> posts() {
        var points = new ArrayList<Point2D.Double>();
        for (int tile = 6; tile <= 44; tile += 2) {
            points.add(new Point2D.Double(START.x - (tile - .5) * TILE, START.y - TILE));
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
        for (int n = 1; n <= 145; n++) {
            double length = switch (n) {
                case 49 -> .8;
                case 53, 145 -> .5;
                case 54 -> .7;
                default -> 1;
            };
            for (int row = 0; row < 6; row++) {
                boolean accent = n >= 120 && row == 1 && n % 4 == 0;
                brick(side, n - 1, row * .5, length, .5, accent ? INSERT : DARK);
            }
        }
        for (int n = 6; n <= 44; n++) {
            for (int row = 1; row <= 4; row++) brick(side, n - 1, -row * .5, 1, .5, LIGHT);
        }
        // Side path meets the main paving at the 52–54 transition.
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 5; col++) {
                int color = (col == 1 || col == 3) && row % 2 == col / 2 ? INSERT : LIGHT;
                brick(side, 51.5 + col * .5, -2 - row * .5, .5, .5, color);
            }
        }
        side.dispose();

        var returnWalk = (Graphics2D) g.create();
        returnWalk.translate(CORNER.x, CORNER.y);
        returnWalk.rotate(-Math.PI / 2);
        returnWalk.scale(TILE, -TILE);
        for (int n = 0; n < 92; n++) {
            double length = n == 55 ? .8 : 1;
            for (int row = 0; row < 6; row++) {
                int color = n < 56 ? DARK : LIGHT;
                brick(returnWalk, n, row * .5, length, .5, color);
            }
        }
        returnWalk.dispose();
        g.dispose();
        return image;
    }

    private static void brick(Graphics2D g, double x, double y, double length, double width, int color) {
        int shade = Math.floorMod((int) (x * 127 + y * 83), 7) - 3;
        g.setColor(new Color(0x626972));
        g.fill(new Rectangle2D.Double(x, y, length, width));
        g.setColor(new Color(color + shade * 0x010101));
        g.fill(new Rectangle2D.Double(x + .026, y + .026, length - .052, width - .052));
    }

    static void draw(Graphics2D target, Rectangle2D view) {
        if (!view.intersects(BOUNDS)) return;
        var g = (Graphics2D) target.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        var at = AffineTransform.getTranslateInstance(LEFT, TOP);
        at.scale(1.0 / RESOLUTION, 1.0 / RESOLUTION);
        g.drawImage(STONE, at, null);
        g.dispose();
    }

    static int sample(double x, double y, int ground) {
        if (!BOUNDS.contains(x, y)) return ground;
        int px = (int) ((x - LEFT) * RESOLUTION), py = (int) ((y - TOP) * RESOLUTION);
        int stone = PIXELS[px + py * STONE.getWidth()];
        return stone == 0 ? ground : stone;
    }
}
