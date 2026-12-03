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
import java.util.List;

/** A WSW sun at 26 degrees. Map coordinates increase to the east and south. */
final class CampusSunset {
    static final double EAST_PER_HEIGHT = .84 / .438;
    static final double NORTH_PER_HEIGHT = .32 / .438;
    private static final Color UMBRA = new Color(48, 65, 79, 44);
    private static final Color PENUMBRA = new Color(56, 76, 88, 16);
    private static final BasicStroke EDGE = new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    private record Shadow(Shape core, Shape edge, Rectangle2D bounds) {}

    private static class StaticShadows {
        static final List<Shadow> CAST = build();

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
        for (var shadow : StaticShadows.CAST) {
            if (!shadow.bounds.intersects(view)) continue;
            ground.setColor(PENUMBRA);
            ground.fill(shadow.edge);
            ground.setColor(UMBRA);
            ground.fill(shadow.core);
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
