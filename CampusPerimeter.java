import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.List;

/** The four streets shown around the playable campus and its three public gate approaches. */
final class CampusPerimeter {
    record Gate(String name, String chinese, double x, double y, double pinX, double pinY,
                double boothX, double boothY, double rotation, double guardX, double guardY,
                String guardId, Shape approach) { }

    static final Gate NORTH = new Gate("North Gate", "北门", 1693, 164, 1693, 205,
            1727, 196, 0, 1716, 213, "security_1", path(1693, 224, 1693, 116));
    static final Gate SOUTH = new Gate("South Gate", "南门", 1269, 1044, 1269, 1033,
            1234, 1040, 0, 1256, 1032, "security_south", path(1269, 1013, 1269, 1165));
    static final Gate WEST = new Gate("West Gate", "西门", 137, 699, 149, 699,
            165, 674, Math.PI / 2, 160, 711, "security_west", path(183, 690, 137, 700, 108, 708));
    static final List<Gate> GATES = List.of(NORTH, SOUTH, WEST);

    private record Street(String chinese, String english, Shape line, double labelX, double labelY, double angle) { }

    private static final List<Street> STREETS = List.of(
            new Street("传是路", "Chuanshi Road", path(66, 350, 565, 242, 850, 196, 1280, 127, 1595, 112, 1835, 118, 2052, 127), 1185, 142, -.15),
            new Street("虹祺路", "Hongqi Road", path(2052, 127, 2052, 425, 2050, 755, 2047, 1096), 2050, 660, -Math.PI / 2),
            new Street("杜克大道", "Duke Avenue", path(2047, 1096, 1840, 1116, 1625, 1140, 1200, 1142, 665, 1184, 191, 1228), 1100, 1150, -.08),
            new Street("武汉大学路", "Wuhan University Road", path(191, 1228, 154, 1000, 109, 704, 66, 350), 141, 910, 1.42));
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
        for (Gate gate : GATES) g.draw(gate.approach);
        for (Gate gate : GATES) {
            Graphics2D d = (Graphics2D) g.create();
            d.translate(gate.x, gate.y);
            if (gate == WEST) d.rotate(Math.PI / 2);
            for (int x : new int[]{-9, 9}) {
                d.setColor(new Color(93, 118, 113));
                d.fill(new Rectangle2D.Double(x - 1.8, -2.5, 3.6, 5));
                d.setColor(new Color(247, 231, 185));
                d.fill(new Rectangle2D.Double(x - 1, -2.6, 2, 1.1));
            }
            d.dispose();
        }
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
