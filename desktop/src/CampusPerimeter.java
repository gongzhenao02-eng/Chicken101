import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Line2D;
import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.List;
import java.util.ArrayList;

/** The four streets shown around the playable campus and its three public gate approaches. */
final class CampusPerimeter {
    record Gate(String name, String chinese, double x, double y, double pinX, double pinY,
                double boothX, double boothY, double rotation, double guardX, double guardY,
                String guardId, Shape approach) { }

    // The model gives the site edge and southern forecourt. Gatehouse positions are game anchors.
    static final Gate NORTH = new Gate("North Gate", "北门", 1693,146.0,1693,146.0,
            1727,178,0,1717,181,"security_1",path(1693,225,1693,112));
    static final Gate SOUTH = new Gate("South Gate", "南门",1269.5,1163.73,1269.5,1163.73,
            1234.5,1159.73,0,1244.5,1156.73,"security_south",path(1269.5,1068,1269.5,1227));
    static final Gate WEST = new Gate("West Gate", "西门",138.75,694.47,138.75,694.47,
            166.75,669.47,Math.PI/2,160.75,676.47,"security_west",path(183,686,138.75,694.47,108,704));
    static final List<Gate> GATES = List.of(NORTH, SOUTH, WEST);

    private record Street(String chinese, String english, Shape line, double labelX, double labelY, double angle) { }

    private static final List<Street> STREETS = List.of(
            new Street("传是路", "Chuanshi Road", path(66, 350, 565, 242, 850, 196, 1280, 127, 1595, 112, 1835, 118, 2052, 127), 1185, 142, -.15),
            new Street("虹祺路", "Hongqi Road", path(2052, 127, 2052, 425, 2050, 755, 2047, 1096), 2050, 660, -Math.PI / 2),
            new Street("杜克大道", "Duke Avenue", path(2047,1096,1840,1178,1625,1203,1200,1222,665,1252,191,1280),1100,1228,-.06),
            new Street("武汉大学路", "Wuhan University Road", path(191,1280,154,1000,109,704,66,350),141,910,1.42));
    private static final Area GATE_CLEARANCE = gateClearance();
    private static final Shape EAST_BUFFER = path(1768, 245, 1961, 209, 1990, 987, 1928, 1073,
            1743, 1060, 1767, 708);

    private CampusPerimeter() { }

    static Area playable(Shape campus) {
        Area land = new Area(campus);
        for (Street street : STREETS) land.add(new Area(stroke(61).createStrokedShape(street.line)));
        for (Gate gate : GATES) land.add(new Area(stroke(22).createStrokedShape(gate.approach)));
        return land;
    }

    static Area fence(Shape campus) {
        Area edge = new Area(stroke(1.8f).createStrokedShape(campus));
        for (Gate gate : GATES) edge.subtract(new Area(stroke(16).createStrokedShape(gate.approach)));
        return edge;
    }

    static List<CampusRail> rails(Shape campus, Area solidFence) {
        var rails = new ArrayList<CampusRail>();
        var start = new Point2D.Double();
        var previous = new Point2D.Double();
        double[] point = new double[6];
        for (var it=campus.getPathIterator(null,.25); !it.isDone(); it.next()) {
            int kind=it.currentSegment(point);
            if (kind==PathIterator.SEG_MOVETO) {
                start.setLocation(point[0],point[1]);
                previous.setLocation(start);
                continue;
            }
            double endX=kind==PathIterator.SEG_CLOSE ? start.x : point[0];
            double endY=kind==PathIterator.SEG_CLOSE ? start.y : point[1];
            // Sample once at construction to split the straight runs at the actual collision openings.
            int steps=Math.max(1,(int)Math.ceil(previous.distance(endX,endY)));
            int begin=-1;
            for (int i=0;i<=steps;i++) {
                double t=(i+.5)/steps;
                boolean solid=i<steps && solidFence.contains(previous.x+(endX-previous.x)*t,
                        previous.y+(endY-previous.y)*t);
                if (solid && begin<0) begin=i;
                if (!solid && begin>=0) {
                    double a=(double)begin/steps, b=(double)i/steps;
                    rails.add(new CampusRail(previous.x+(endX-previous.x)*a,previous.y+(endY-previous.y)*a,
                            previous.x+(endX-previous.x)*b,previous.y+(endY-previous.y)*b,CampusRail.Material.PERIMETER));
                    begin=-1;
                }
            }
            previous.setLocation(endX,endY);
        }
        return List.copyOf(rails);
    }

    static boolean nearGateWalk(double x, double y) {
        return GATE_CLEARANCE.contains(x, y);
    }

    private static Area gateClearance() {
        Area clearance = new Area();
        for (Gate gate : GATES) clearance.add(new Area(stroke(31).createStrokedShape(gate.approach)));
        return clearance;
    }

    static void drawStreets(Graphics2D g) {
        g.setColor(new Color(177, 195, 160));
        g.fill(EAST_BUFFER);
        strokeStreets(g, 73, new Color(164, 182, 148));
        strokeStreets(g, 61, CampusSurfaces.GRANITE);
        strokeStreets(g, 42, new Color(131, 151, 148));
        strokeStreets(g, 37, CampusSurfaces.ASPHALT);
        g.setColor(new Color(224, 219, 178, 210));
        g.setStroke(new BasicStroke(.82f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1, new float[]{9, 7}, 0));
        for (Street street : STREETS) g.draw(street.line);
    }

    static void drawApproaches(Graphics2D g) {
        g.setPaint(CampusSurfaces.GRANITE);
        g.setStroke(stroke(17));
        for (Gate gate : GATES) {
            if (gate == SOUTH) {
                double lip=ModelCoordinateMapper.point(166,-208.8).y;
                g.draw(path(gate.x,lip,gate.x,1227));
            } else {
                g.draw(gate.approach);
            }
        }
        // A paved shoulder links the booth and the orbital bay; the granite through walk stays clear.
        double x=SOUTH.x(), y=SOUTH.y();
        g.setPaint(CampusSurfaces.GRANITE);
        g.fill(new Rectangle2D.Double(SOUTH.boothX()-7,y-13, x-SOUTH.boothX()+7,10));
        g.fill(new Rectangle2D.Double(x+7,OrbitPortal.Y-5,13,12));
        g.setStroke(new BasicStroke(.32f));
        g.setColor(new Color(226,220,195));
        g.draw(new Line2D.Double(x+7,OrbitPortal.Y-5,x+20,OrbitPortal.Y-5));
        for (Gate gate : GATES) {
            for (Shape base : postBases(gate)) {
                Rectangle2D b=base.getBounds2D();
                g.setColor(new Color(82,95,94));
                g.fill(b);
                g.setColor(new Color(190,193,180));
                g.fill(new Rectangle2D.Double(b.getX()+.3,b.getY()-.9,b.getWidth()-.6,b.getHeight()-.5));
                g.setColor(new Color(238,221,183));
                g.draw(new Line2D.Double(b.getMinX()+.3,b.getY()-.9,b.getMaxX()-.3,b.getY()-.9));
            }
        }
    }

    static List<Shape> postBases(Gate gate) {
        AffineTransform placement=AffineTransform.getTranslateInstance(gate.x,gate.y);
        placement.rotate(gate.rotation);
        return List.of(placement.createTransformedShape(new Rectangle2D.Double(-10.8,-1.6,3.6,3.2)),
                placement.createTransformedShape(new Rectangle2D.Double(7.2,-1.6,3.6,3.2)));
    }

    static void drawMapLabels(Graphics2D graphics, double scale) {
        for (Street street : STREETS) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.translate(street.labelX, street.labelY);
            g.rotate(street.angle);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 1).deriveFont((float) (12 / scale)));
            String label = street.chinese + "  " + street.english;
            double textWidth = g.getFontMetrics().getStringBounds(label, g).getWidth();
            g.setColor(new Color(237, 233, 209, 245));
            g.fill(new Rectangle2D.Double(-textWidth / 2 - 11, -17 / scale, textWidth + 22, 22 / scale));
            g.setColor(new Color(47, 78, 79));
            g.drawString(label, (float) (-textWidth / 2), (float) (-2 / scale));
            g.dispose();
        }
    }

    private static void strokeStreets(Graphics2D g, float width, java.awt.Paint surface) {
        g.setStroke(stroke(width));
        g.setPaint(surface);
        for (Street street : STREETS) g.draw(street.line);
    }

    private static BasicStroke stroke(float width) {
        return new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    }

    private static Path2D path(double... points) {
        Path2D line = new Path2D.Double();
        line.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) line.lineTo(points[i], points[i + 1]);
        return line;
    }
}
