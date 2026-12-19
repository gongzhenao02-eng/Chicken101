import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A WSW sun at 26 degrees. Map coordinates increase to the east and south. */
final class CampusSunset {
    static final double EAST_PER_HEIGHT = .84 / .438;
    static final double NORTH_PER_HEIGHT = .32 / .438;
    private static final Color UMBRA = new Color(48, 65, 79, 44);
    private static final Color PENUMBRA = new Color(56, 76, 88, 16);
    private static final BasicStroke EDGE = new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    private record Shadow(Shape core, Shape edge, Rectangle2D bounds) {}

    private static class StaticShadows {
        private static final int CHUNK = 128;
        static final List<Shadow> CAST = build();
        static final Map<Long, long[]> CHUNKS = index();

        private static Map<Long, long[]> index() {
            var chunks = new HashMap<Long, long[]>();
            for (int i = 0; i < CAST.size(); i++) {
                var bounds = CAST.get(i).bounds;
                for (int y = cell(bounds.getMinY()); y <= cell(bounds.getMaxY()); y++) {
                    for (int x = cell(bounds.getMinX()); x <= cell(bounds.getMaxX()); x++) {
                        var members = chunks.computeIfAbsent(key(x, y), k -> new long[(CAST.size() + 63) / 64]);
                        members[i / 64] |= 1L << (i % 64);
                    }
                }
            }
            return Map.copyOf(chunks);
        }

        static int cell(double coordinate) { return (int) Math.floor(coordinate / CHUNK); }
        static long key(int x, int y) { return ((long) x << 32) | (y & 0xffffffffL); }

        private static List<Shadow> build() {
            var shadows = new ArrayList<Shadow>();
            for (var building : CampusGeometryData.entries()) {
                // Include the measured silhouette as well as every wall connecting it
                // to its ground projection. Use the plan's maximum height as the cast proxy.
                double h = building.height() * ModelCoordinateMapper.SCALE;
                var shadow = sweep(building.outline(), h * EAST_PER_HEIGHT, -h * NORTH_PER_HEIGHT);
                var edge = EDGE.createStrokedShape(shadow);
                shadows.add(new Shadow(shadow, edge, edge.getBounds2D()));
            }
            return List.copyOf(shadows);
        }
    }

    private static Area sweep(Shape outline, double dx, double dy) {
        var result = new Area(outline);
        result.add(new Area(AffineTransform.getTranslateInstance(dx, dy).createTransformedShape(outline)));
        var walls = new Path2D.Double(Path2D.WIND_NON_ZERO);
        var path = outline.getPathIterator(null, .4);
        double[] point = new double[2];
        double x = 0, y = 0, firstX = 0, firstY = 0;
        while (!path.isDone()) {
            int type = path.currentSegment(point);
            if (type == PathIterator.SEG_MOVETO) {
                x = firstX = point[0];
                y = firstY = point[1];
            } else {
                double xx = type == PathIterator.SEG_CLOSE ? firstX : point[0];
                double yy = type == PathIterator.SEG_CLOSE ? firstY : point[1];
                if ((xx - x) * dy - (yy - y) * dx < 0) {
                    walls.moveTo(xx, yy);
                    walls.lineTo(x, y);
                    walls.lineTo(x + dx, y + dy);
                    walls.lineTo(xx + dx, yy + dy);
                } else {
                    walls.moveTo(x, y);
                    walls.lineTo(xx, yy);
                    walls.lineTo(xx + dx, yy + dy);
                    walls.lineTo(x + dx, y + dy);
                }
                walls.closePath();
                x = xx;
                y = yy;
            }
            path.next();
        }
        result.add(new Area(walls));
        return result;
    }

    static void castBuildings(Graphics2D ground, Rectangle2D view) {
        long[] members = new long[(StaticShadows.CAST.size() + 63) / 64];
        for (int y = StaticShadows.cell(view.getMinY()); y <= StaticShadows.cell(view.getMaxY()); y++) {
            for (int x = StaticShadows.cell(view.getMinX()); x <= StaticShadows.cell(view.getMaxX()); x++) {
                var chunk = StaticShadows.CHUNKS.get(StaticShadows.key(x, y));
                if (chunk == null) continue;
                for (int word = 0; word < members.length; word++) members[word] |= chunk[word];
            }
        }
        // Composite each intersecting shadow once, in original order, including across chunk boundaries.
        for (int word = 0; word < members.length; word++) {
            for (long mask = members[word]; mask != 0; mask &= mask - 1) {
                var shadow = StaticShadows.CAST.get(word * 64 + Long.numberOfTrailingZeros(mask));
                if (!shadow.bounds.intersects(view)) continue;
                ground.setColor(PENUMBRA);
                ground.fill(shadow.edge);
                ground.setColor(UMBRA);
                ground.fill(shadow.core);
            }
        }
    }

    static void castPerson(Graphics2D ground, double x, double y, double height) {
        var ink = (Graphics2D) ground.create();
        ink.translate(x, y);
        ink.rotate(-Math.atan2(NORTH_PER_HEIGHT, EAST_PER_HEIGHT));
        ink.setColor(new Color(50, 67, 71, 38));
        ink.fill(new Ellipse2D.Double(-.3, -.52, height * 1.9, 1.04));
        ink.dispose();
    }

    private CampusSunset() {}
}
