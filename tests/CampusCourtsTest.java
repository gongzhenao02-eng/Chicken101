/** Checks registered reflective water, materials and the Innovation Building approach. */
public class CampusCourtsTest {
    public static void main(String[] args) {
        var world = new CampusWorld();
        for (String name : new String[]{"CC PLAZA | 04 Water | continuous rippled rectangle",
                "AA West basin | 02 Rippled water surface", "Fountain | Reflective water and expanding ripples"}) {
            var shape=CampusGeometryData.ground(name);
            if(shape==null) throw new AssertionError("Missing model basin "+name);
            var b=shape.getBounds2D();
            if(!shape.contains(b.getCenterX(),b.getCenterY()) || !world.blocked(b.getCenterX(),b.getCenterY(),Player.RADIUS))
                throw new AssertionError("Visible water must block the player at "+name);
        }
        for (var pool : CampusTerrain.innovationPools()) {
            var bounds=pool.getBounds2D();
            if (!world.blocked(bounds.getCenterX(),bounds.getCenterY(),Player.RADIUS))
                throw new AssertionError("A photographed Innovation forecourt pool is walkable");
        }
        DistrictCalibrationTest.walk(world,-148.3,-90,-148.3,-113);
        var north=world.doors.stream().filter(d->d.building().name.equals("Innovation Building")
                && d.side()==CampusDoors.Side.NORTH).findFirst().orElseThrow();
        var outside=ModelCoordinateMapper.metres(north.outsideX(),north.outsideY());
        DistrictCalibrationTest.walk(world,outside.x,outside.y+5,outside.x,outside.y);
        if(CampusTerrain.isPaved(ModelCoordinateMapper.point(166,-75)))
            throw new AssertionError("Duke Kunshan Square grass lost its registered ground material");
        if(!CampusTerrain.isPaved(ModelCoordinateMapper.point(166,-89.5)))
            throw new AssertionError("Walk between the civic lawns lost its paving");
        System.out.println("PASS measured pools, courtyard paving and innovation approach");
    }
}
