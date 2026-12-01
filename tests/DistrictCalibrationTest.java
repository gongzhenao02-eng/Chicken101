import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

/** Protects the routes that formerly looked open but were occupied by a full-court solid or a stand. */
public class DistrictCalibrationTest {
    public static void main(String[] args) {
        CampusWorld world = new CampusWorld();
        for (Rectangle2D court : TennisCourt.FLOORS) {
            double gateY = court.getCenterY() + court.getHeight() * .26;
            walk(world, 1460, gateY, court.getCenterX(), gateY);
            requireBlocked(world, court.getMinX(), gateY, "outer mesh");
            requireBlocked(world, court.getCenterX(), court.getCenterY(), "playing net");
            walk(world, court.getCenterX(), court.getMinY() + 10,
                    court.getCenterX(), court.getCenterY() - 3);
        }

        walk(world, 249, 898, 259, 946);
        walk(world, 259, 946, 279, 1009);
        requireBlocked(world, 250.5, 922.8, "west timber rail");
        walk(world, 415, 646, 639, 646);
        walk(world, 473, 646, 473, 516);
        walk(world, 1219, 945, 1219, 840);

        for (CampusDoors.Door door : world.doors) {
            if (LobbyArt.kind(door) == null) continue;
            if (world.blocked(door.outsideX(), door.outsideY(), Player.RADIUS))
                throw new AssertionError("Blocked lobby apron at " + door.label());
        }
        System.out.println("PASS tennis gates, net, boardwalk rails, stone bridge, civic axis and lobby landings");
    }

    private static void walk(CampusWorld world, double x, double y, double endX, double endY) {
        int steps = (int)Math.ceil(Point2D.distance(x,y,endX,endY)*2);
        for (int i=0; i<=steps; i++) {
            double px=x+(endX-x)*i/steps, py=y+(endY-y)*i/steps;
            if (world.blocked(px,py,Player.RADIUS)) throw new AssertionError("Path blocked at " + px + ", " + py);
        }
    }

    private static void requireBlocked(CampusWorld world, double x, double y, String feature) {
        if (!world.blocked(x,y,Player.RADIUS)) throw new AssertionError("Walked through " + feature);
    }
}
