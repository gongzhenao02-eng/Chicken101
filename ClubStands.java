import java.awt.Shape;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Keep the through walk clear by sampling its measured land-cover boundary. */
final class ClubStands {
    static final double SPACING = 25;
    private final List<Point2D.Double> sites = new ArrayList<>();

    ClubStands(Rectangle2D campus,List<Shape> decks) {
        for (double y=campus.getMinY()+4;y<campus.getMaxY();y+=6) {
            for (double x=campus.getMinX()+4;x<campus.getMaxX();x+=6) {
                var p=new Point2D.Double(x,y);
                boolean paved=CampusTerrain.isPaved(p);
                boolean edge=CampusTerrain.isPaved(new Point2D.Double(x+6,y))!=paved
                        || CampusTerrain.isPaved(new Point2D.Double(x-6,y))!=paved
                        || CampusTerrain.isPaved(new Point2D.Double(x,y+6))!=paved
                        || CampusTerrain.isPaved(new Point2D.Double(x,y-6))!=paved;
                if (edge) sites.add(p);
            }
        }
        var gatheringAreas = new ArrayList<>(decks);
        gatheringAreas.add(CampusGeometryData.ground("Academic Avenue | community plaza"));
        for (var deck:gatheringAreas) {
            var b=deck.getBounds2D();
            for (double y=b.getMinY()+4;y<b.getMaxY();y+=6) {
                for (double x=b.getMinX()+4;x<b.getMaxX();x+=6)
                    if (deck.contains(x-3,y-3,6,6)) sites.add(new Point2D.Double(x,y));
            }
        }
    }

    List<Point2D.Double> around(double x,double y) {
        return sites.stream().filter(p->p.distanceSq(x,y)<=230*230)
                .sorted(Comparator.comparingDouble(p->p.distanceSq(x,y))).toList();
    }
}
