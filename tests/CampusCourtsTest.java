/** The reflecting pools and north lobby share the same walkable approach as the door system. */
public class CampusCourtsTest {
    public static void main(String[] args) {
        CampusWorld world = new CampusWorld();
        for (var basin : CampusCourts.BASINS) {
            if (!world.blocked(basin.getCenterX(),basin.getCenterY(),Player.RADIUS)) {
                throw new AssertionError("A visible reflecting pool must block walking");
            }
        }
        var north = world.doors.stream().filter(d -> d.building().name.equals("Innovation Building")
                && d.side()==CampusDoors.Side.NORTH).findFirst().orElseThrow();
        for (double y=875; y<=north.outsideY(); y+=.5) {
            if (world.blocked(north.outsideX(),y,Player.RADIUS)) {
                throw new AssertionError("North lobby path is obstructed at " + y);
            }
        }
        System.out.println("PASS: both pools block walking and the central approach reaches the north door");
    }
}
