import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GradientPaint;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.List;

/** Map-based paths and facilities, drawn in the existing campus coordinate system. */
final class CampusMapDetails {
    static final double SQUARE_WEST = 1219;
    static final double SQUARE_EAST = 1320;
    static final double TOWER_X = (SQUARE_EAST + SQUARE_WEST) / 2;
    static final double TOWER_Y = 985;
    static final String BASKETBALL_NAME = "Outdoor Basketball Court";
    static final double COURT_MARKER_X = 346;
    static final double COURT_MARKER_Y = 918;

    private static final Rectangle2D SQUARE = box(1230, 725, 79, 279);
    private static final Rectangle2D WEST_GARDEN = box(995, 880, 213, 117);
    private static final Rectangle2D COURT = box(327, 891, 38, 62);
    private static final Shape GARDEN_WALK = gardenWalk();
    private static final Shape WEST_ROUNDABOUT = new Ellipse2D.Double(397, 1023, 40, 40);

    // The coloured strokes on the supplied plan are treated as an optional in-game overlay.
    private static final Shape LOOP_TRACE = route(145,699, 210,671, 187,579, 153,493, 156,430,
            178,389, 235,369, 810,368, 810,274, 987,227, 1200,201, 1460,190,
            1693,190, 1721,211, 1721,547);
    private static final Shape NORTHBOUND_TRACE = route(1320,1045, 1320,1009, 1320,548);
    private static final Color LOOP_INK = new Color(163, 58, 76);
    private static final Color GUIDE_INK = new Color(56, 96, 132);

    private enum Kind {
        PARKING("P", 0x445968), BICYCLE("B", 0x326f80),
        AMBULANCE_BAY("M", 0xa94c4e), ASSEMBLY("A", 0x597b4b);

        final String letter;
        final Color color;

        Kind(String letter, int rgb) {
            this.letter = letter;
            color = new Color(rgb);
        }
    }

    private record Point(Kind kind, double x, double y) { }

    // Symbols copied by campus block from the official map and the supplied annotation.
    // These are map symbols; they do not add barriers or imply current access or services.
    private static final List<Point> POINTS = List.of(
            new Point(Kind.PARKING, 278, 784),
            new Point(Kind.PARKING, 452, 343),
            new Point(Kind.PARKING, 1727, 246),
            new Point(Kind.PARKING, 1686, 551),
            new Point(Kind.PARKING, 1698, 872),
            new Point(Kind.BICYCLE, 1012, 583),
            new Point(Kind.BICYCLE, 1062, 583),
            new Point(Kind.BICYCLE, 1433, 565),
            new Point(Kind.BICYCLE, 1487, 811),
            new Point(Kind.BICYCLE, 1698, 827),
            new Point(Kind.BICYCLE, 1657, 510),
            new Point(Kind.AMBULANCE_BAY, 1210, 562),
            new Point(Kind.ASSEMBLY, 302, 513),
            new Point(Kind.ASSEMBLY, 333, 875),
            new Point(Kind.ASSEMBLY, 808, 401),
            new Point(Kind.ASSEMBLY, 1269, 756),
            new Point(Kind.ASSEMBLY, 1515, 511),
            new Point(Kind.ASSEMBLY, 1701, 926)
    );

    private CampusMapDetails() { }

    static void drawGround(Graphics2D g, Rectangle2D view, double scale) {
        if (view.intersects(SQUARE)) drawSquare(g, scale);
        if (view.intersects(WEST_GARDEN)) drawWestGarden(g, scale);
        if (view.intersects(COURT)) drawBasketball(g);
        if (view.intersects(WEST_ROUNDABOUT.getBounds2D())) drawRoundabout(g);
    }

    private static void drawSquare(Graphics2D g, double scale) {
        CampusInk.slab(g, SQUARE, false, false);
        Rectangle2D lawn = box(1238, 748, 63, 203);
        g.setPaint(new GradientPaint(1238, 748, new Color(185, 204, 151),
                1301, 951, new Color(157, 186, 143)));
        g.fill(lawn);
        if (scale >= 2.5) CampusInk.texture(g, lawn);
        g.setColor(new Color(122, 150, 124, 126));
        g.setStroke(new BasicStroke(.6f));
        g.draw(lawn);

        // Southern tower terrace; a lighter, continuous walking surface joins the Campus Loop.
        CampusInk.slab(g, box(1233, 956, 73, 54), scale >= 4, false);
        g.setColor(new Color(138, 157, 144, 123));
        g.draw(new Line2D.Double(1233, 956, 1306, 956));
        if (scale >= 3) {
            g.setColor(new Color(145, 163, 147, 88));
            g.setStroke(new BasicStroke(.22f));
            g.draw(new Line2D.Double(1235, 748, 1235, 950));
            g.draw(new Line2D.Double(1304, 748, 1304, 950));
        }
    }

    private static void drawWestGarden(Graphics2D graphics, double scale) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.clip(WEST_GARDEN);
        g.setPaint(new GradientPaint(995, 880, new Color(201, 213, 162),
                1208, 997, new Color(168, 191, 154)));
        g.fill(WEST_GARDEN);
        if (scale >= 2.5) CampusInk.texture(g, WEST_GARDEN);
        g.setColor(new Color(151, 166, 147));
        g.setStroke(new BasicStroke(6.9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(GARDEN_WALK);
        g.setColor(CampusInk.PAVING);
        g.setStroke(new BasicStroke(5.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(GARDEN_WALK);
        g.dispose();
    }

    private static Shape gardenWalk() {
        Path2D path = new Path2D.Double();
        path.moveTo(1029, 879);
        path.curveTo(1084, 900, 1167, 977, 1211, 986);
        path.moveTo(1041, 944);
        path.curveTo(1019, 929, 1050, 894, 1094, 897);
        path.curveTo(1159, 903, 1148, 940, 1103, 953);
        path.curveTo(1078, 962, 1052, 959, 1041, 944);
        return path;
    }

    private static void drawBasketball(Graphics2D g) {
        Rectangle2D apron = box(324, 888, 44, 68);
        g.setColor(new Color(183, 195, 181));
        g.fill(apron);
        g.setPaint(new GradientPaint(327, 891, new Color(185, 132, 108),
                365, 953, new Color(166, 115, 103)));
        g.fill(COURT);
        g.setColor(new Color(248, 229, 201));
        g.setStroke(new BasicStroke(.62f));
        g.draw(box(329, 893, 34, 58));
        g.draw(new Line2D.Double(329, 922, 363, 922));
        g.draw(new Ellipse2D.Double(342, 918, 8, 8));
        g.draw(box(341, 893, 10, 12));
        g.draw(box(341, 939, 10, 12));
        g.setStroke(new BasicStroke(.43f));
        g.draw(new java.awt.geom.Arc2D.Double(335, 899, 22, 15, 0, -180, java.awt.geom.Arc2D.OPEN));
        g.draw(new java.awt.geom.Arc2D.Double(335, 930, 22, 15, 0, 180, java.awt.geom.Arc2D.OPEN));
    }

    private static void drawRoundabout(Graphics2D g) {
        g.setColor(CampusInk.CURB);
        g.fill(WEST_ROUNDABOUT);
        g.setColor(CampusInk.PAVING);
        g.fill(new Ellipse2D.Double(399, 1025, 36, 36));
        g.setColor(new Color(176, 192, 153));
        g.fill(new Ellipse2D.Double(406, 1032, 22, 22));
        g.setColor(new Color(202, 215, 170));
        g.fill(new Ellipse2D.Double(408, 1033, 14, 12));
    }

    static void drawFacilities(Graphics2D g, double screenScale) {
        double radius = 6.5 / screenScale;
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 1).deriveFont((float) (9 / screenScale)));
        g.setStroke(new BasicStroke((float) (1 / screenScale)));
        for (Point point : POINTS) {
            var marker = new Ellipse2D.Double(point.x - radius, point.y - radius, radius * 2, radius * 2);
            g.setColor(point.kind.color);
            g.fill(marker);
            g.setColor(new Color(252, 247, 219));
            g.draw(marker);
            var metrics = g.getFontMetrics();
            g.drawString(point.kind.letter,
                    (float) (point.x - metrics.stringWidth(point.kind.letter) / 2.0),
                    (float) (point.y + (metrics.getAscent() - metrics.getDescent()) / 2.0));
        }
    }

    static void drawRouteStudy(Graphics2D g, double scale) {
        g.setStroke(new BasicStroke((float) (4.0 / scale), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(253, 246, 225, 170));
        g.draw(LOOP_TRACE);
        g.draw(NORTHBOUND_TRACE);
        float width = (float) (1.8 / scale);
        g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                10, new float[]{width * 3, width * 2}, 0));
        g.setColor(LOOP_INK);
        g.draw(LOOP_TRACE);
        g.setColor(GUIDE_INK);
        g.draw(NORTHBOUND_TRACE);
        double wing = 5.5 / scale;
        g.fill(CampusInk.path(1320, 548, 1320 - wing, 548 + 2 * wing, 1320 + wing, 548 + 2 * wing));
    }

    private static Shape route(double... xy) {
        Path2D path = new Path2D.Double();
        path.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) path.lineTo(xy[i], xy[i + 1]);
        return path;
    }

    private static Rectangle2D box(double x, double y, double w, double h) {
        return new Rectangle2D.Double(x, y, w, h);
    }
}
