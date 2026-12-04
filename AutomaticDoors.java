import java.awt.geom.Point2D;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Door sensors share the same geometry for rendering and scene transitions. */
final class AutomaticDoors {
    private static final double SENSOR_RADIUS = 16;
    private static final double SENSOR_HOLD_RADIUS = 18;
    private static final double THRESHOLD_DEPTH = 3;
    private static final double HALF_WIDTH = 3.1;

    record Doorway(CampusDoors.Door door, double x, double y, int dx, int dy,
                   double scale, CampusTargets.Point landing) {
        static Doorway outside(CampusDoors.Door door) {
            return new Doorway(door, door.x(), door.y(), door.side().dx, door.side().dy, 1,
                    NavigationService.outside(door));
        }

        static Doorway inside(CampusDoors.Door door, Point2D center, Point2D landing) {
            return new Doorway(door, center.getX(), center.getY(), -door.side().dx, -door.side().dy,
                    BuildingInterior.FLOOR_SCALE, CampusTargets.Point.of(landing));
        }

        private double depth(double px, double py) {
            return (px - x) * dx + (py - y) * dy;
        }

        private double offset(double px, double py) {
            return (px - x) * dy - (py - y) * dx;
        }

        private boolean senses(double px, double py, boolean wasOpen, Player.Collision collision) {
            double radius = scale * (wasOpen ? SENSOR_HOLD_RADIUS : SENSOR_RADIUS);
            return Point2D.distanceSq(px, py, x, y) <= radius * radius && depth(px, py) >= 0
                    && clearApproach(px, py, collision);
        }

        private boolean clearApproach(double px, double py, Player.Collision collision) {
            return NavigationService.clear(new CampusTargets.Point(px, py), landing, collision, Player.RADIUS);
        }

        boolean touches(double fromX, double fromY, double toX, double toY) {
            double previous = depth(fromX, fromY);
            double next = depth(toX, toY);
            double threshold = THRESHOLD_DEPTH * scale;
            if (next < 0 || next > threshold || previous <= next) return false;

            // For a diagonal sprint, use the actual crossing of the doorway plane.
            double progress = previous > threshold ? (previous - threshold) / (previous - next) : 1;
            double lateral = offset(fromX + (toX - fromX) * progress, fromY + (toY - fromY) * progress);
            // The player's feet may overlap the opening before their center reaches it.
            return Math.abs(lateral) <= HALF_WIDTH * scale + Player.RADIUS;
        }
    }

    private final Map<CampusDoors.Door, Double> openness = new HashMap<>();
    private List<Doorway> doorways;
    private Doorway nearest;

    AutomaticDoors(List<Doorway> doorways) {
        setScene(doorways, null);
    }

    void setScene(List<Doorway> doorways, CampusDoors.Door arrival) {
        this.doorways = doorways;
        nearest = null;
        openness.clear();
        if (arrival != null) openness.put(arrival, 1.0);
    }

    double openness(CampusDoors.Door door) {
        return openness.getOrDefault(door, 0.0);
    }

    CampusDoors.Door nearest() {
        return nearest == null ? null : nearest.door();
    }

    CampusDoors.Door update(double fromX, double fromY, double x, double y, double dt,
                            Player.Collision collision, boolean reduceMotion) {
        nearest = null;
        double closest = Double.POSITIVE_INFINITY;
        Doorway hit = null;
        double nearestHit = Double.POSITIVE_INFINITY;
        for (Doorway doorway : doorways) {
            double before = openness(doorway.door());
            boolean sensed = doorway.senses(x, y, before > 0, collision);
            double after = reduceMotion ? (sensed ? 1 : 0)
                    : sensed ? Math.min(1, before + dt / .09) : Math.max(0, before - dt / .17);
            if (after > 0) openness.put(doorway.door(), after);
            else if (before > 0) openness.remove(doorway.door());

            if (!sensed) continue;
            double distance = Point2D.distanceSq(x, y, doorway.x(), doorway.y());
            if (distance < closest) {
                nearest = doorway;
                closest = distance;
            }
            if (distance < nearestHit && doorway.touches(fromX, fromY, x, y)) {
                hit = doorway;
                nearestHit = distance;
            }
        }
        return hit == null ? null : hit.door();
    }
}
