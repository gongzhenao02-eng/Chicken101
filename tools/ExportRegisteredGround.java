import java.awt.Shape;
import java.awt.geom.Area;
import java.awt.geom.PathIterator;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/** Run against a built desktop JAR to measure the same ground polygons the player collides with. */
public class ExportRegisteredGround {
    public static void main(String[] args) throws Exception {
        var world = new CampusWorld();
        var result = new StringBuilder("id\tworld_rings\n");
        for (var b : world.buildings) add(result,CampusGeometryData.layer(b).id(),b.shape);
        add(result,"WP",world.pavilion.shape);
        add(result,"Tower",CampusGeometryData.entry("Tower").footprint());
        Path output=Path.of(args[0]);
        Files.writeString(output,result,StandardCharsets.UTF_8);
        var doors=new StringBuilder("id\tbuilding\tside\tlegacy_x\tlegacy_y\tworld_x\tworld_y\toutside_x\toutside_y\n");
        for(var door:world.doors) {
            doors.append(String.format(Locale.ROOT,"%s\t%s\t%s\t%.3f\t%.3f\t%.3f\t%.3f\t%.3f\t%.3f%n",
                    CampusGeometryData.layer(door.building()).id(),door.building().name,door.side(),
                    door.planX(),door.planY(),door.x(),door.y(),door.outsideX(),door.outsideY()));
        }
        Files.writeString(output.resolveSibling("registered-doors.tsv"),doors,StandardCharsets.UTF_8);
    }

    private static void add(StringBuilder result,String id,Shape shape) {
        var it=new Area(shape).getPathIterator(null,.005);
        var rings=new StringBuilder();
        double[] xy=new double[6];
        for (;!it.isDone();it.next()) {
            int type=it.currentSegment(xy);
            if(type==PathIterator.SEG_CLOSE) continue;
            if(!rings.isEmpty()) rings.append(type==PathIterator.SEG_MOVETO?'|':' ');
            rings.append(String.format(Locale.ROOT,"%.7f,%.7f",xy[0],xy[1]));
        }
        result.append(id).append('\t').append(rings).append('\n');
    }
}
