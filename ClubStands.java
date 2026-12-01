import java.awt.Shape;
import java.awt.geom.Line2D;
import java.awt.geom.PathIterator;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Candidate stands distributed along both shoulders of the mapped pedestrian routes. */
final class ClubStands {
    static final double SPACING = 25;
    private static final double SHOULDER = 13.5;
    private static final double MAX_WALK_FROM_LANDMARK = 230;

    private final List<Line2D.Double> segments = new ArrayList<>();

    ClubStands(List<Shape> roads, Rectangle2D viewingDeck) {
        for (Shape road : roads) {
            PathIterator path = road.getPathIterator(null);
            double[] point = new double[6];
            double x = 0, y = 0;
            while (!path.isDone()) {
                int command = path.currentSegment(point);
                if (command == PathIterator.SEG_LINETO) {
                    segments.add(new Line2D.Double(x, y, point[0], point[1]));
                }
                x = point[0];
                y = point[1];
                path.next();
            }
        }
        // Short verified pedestrian connection on the lakeside deck.
        segments.add(new Line2D.Double(426, 646, 625, 646));
        // The broad north platform has two shoulders beside the through route to the pavilion.
        segments.add(new Line2D.Double(viewingDeck.getCenterX(),viewingDeck.getMinY(),
                viewingDeck.getCenterX(),viewingDeck.getMaxY()));
    }

    List<Point2D.Double> around(double anchorX, double anchorY) {
        List<Point2D.Double> candidates = new ArrayList<>();
        for (Line2D.Double road : segments) {
            if (road.ptSegDist(anchorX, anchorY) > MAX_WALK_FROM_LANDMARK) continue;
            double dx = road.x2 - road.x1;
            double dy = road.y2 - road.y1;
            double length = Math.hypot(dx, dy);
            for (double along = 8; along <= length - 8; along += 8) {
                double t = along / length;
                double x = road.x1 + t * dx;
                double y = road.y1 + t * dy;
                for (int side : new int[]{1, -1}) {
                    Point2D.Double point = new Point2D.Double(x - side * dy / length * SHOULDER,
                            y + side * dx / length * SHOULDER);
                    if (point.distance(anchorX, anchorY) <= MAX_WALK_FROM_LANDMARK
                            && distanceToRoad(point.x, point.y) >= 11) {
                        candidates.add(point);
                    }
                }
            }
        }
        candidates.sort(Comparator.comparingDouble(candidate -> candidate.distanceSq(anchorX, anchorY)));
        return candidates;
    }

    private double distanceToRoad(double x, double y) {
        double best = Double.POSITIVE_INFINITY;
        for (Line2D.Double segment : segments) {
            best = Math.min(best, segment.ptSegDistSq(x, y));
        }
        return Math.sqrt(best);
    }
}
