import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;

/** Entrances indexed by campus building, with a clear approach on both sides. */
final class CampusDoors {
    enum Side {
        NORTH("北门", 0, -1), EAST("东门", 1, 0), SOUTH("南门", 0, 1), WEST("西门", -1, 0);

        final String label;
        final int dx, dy;

        Side(String label, int dx, int dy) {
            this.label = label;
            this.dx = dx;
            this.dy = dy;
        }
    }

    record Door(CampusWorld.Building building, String buildingLabel, Side side, double x, double y) {
        String label() { return buildingLabel + side.label; }
        double outsideX() { return x + 7 * side.dx; }
        double outsideY() { return y + 7 * side.dy; }
        double insideX() { return x - 6 * side.dx; }
        double insideY() { return y - 6 * side.dy; }

        Point2D.Double exitLanding(CampusWorld world) {
            // The permanent approach is clear. Use its side if a moving character is on the center.
            for (int shift : new int[]{0, -3, 3, -5, 5}) {
                double px = outsideX() + shift * side.dy;
                double py = outsideY() - shift * side.dx;
                if (!world.blocked(px, py, Player.RADIUS)) return new Point2D.Double(px, py);
            }
            return null;
        }

        void draw(Graphics2D graphics, boolean inside, double openness) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.translate(x, y);
            g.transform(new AffineTransform(side.dy, -side.dx, side.dx, side.dy, 0, 0));
            double sign = inside ? -1 : 1;
            g.scale(1, sign);
            g.setColor(new Color(222, 215, 187, 228));
            g.fill(new Rectangle2D.Double(-3.7, -.55, 7.4, 4.1));
            g.setColor(new Color(39, 61, 65));
            g.fill(new Rectangle2D.Double(-3.45, -1.75, 6.9, 2.8));
            g.setColor(new Color(225, 225, 191));
            g.fill(new Rectangle2D.Double(-3.05, -1.36, 6.1, 2.24));
            var panels = (Graphics2D) g.create();
            panels.clip(new Rectangle2D.Double(-3.3, -1.7, 6.6, 2.65));
            double shift = openness * 2.9;
            for (int panel = 0; panel < 2; panel++) {
                double left = panel == 0 ? -3.3 - shift : shift;
                panels.setColor(new Color(48, 81, 85));
                panels.fill(new Rectangle2D.Double(left, -1.7, 3.26, 2.65));
                panels.setColor(new Color(190, 221, 209));
                panels.setStroke(new BasicStroke(.30f));
                panels.draw(new Line2D.Double(left + .28, -.93, left + 3, -.93));
            }
            panels.dispose();
            g.setColor(new Color(255, 241, 174));
            g.setStroke(new BasicStroke(.40f));
            g.draw(new Line2D.Double(-3.35, 1.02, 3.35, 1.02));
            g.dispose();
        }
    }

    private record Site(String label, Side side, double x, double y) { }

    private CampusDoors() { }

    static List<Door> build(CampusWorld world, CampusWorld.Building pavilion) {
        List<CampusWorld.Building> buildings = new ArrayList<>(world.buildings);
        buildings.add(pavilion);
        List<Door> result = new ArrayList<>();
        for (var building : buildings) {
            for (Site site : sites(building)) result.add(place(world, building, site));
        }
        return List.copyOf(result);
    }

    // Published guides confirm the Academic Building's west lobby and the Library's east door.
    // Other thresholds are modeled where a facade meets an accessible outdoor approach.
    private static List<Site> sites(CampusWorld.Building building) {
        return switch (building.name) {
            case "Conference Center" -> List.of(site("会议中心", Side.WEST, 251, 613),
                    site("会议中心", Side.SOUTH, 467, 850), site("会议中心", Side.NORTH, 305, 577),
                    site("会议中心", Side.EAST, 524, 823));
            case "Academic Building" -> List.of(site("学术楼", Side.WEST, 682, 711),
                    site("学术楼", Side.EAST, 765, 614), site("学术楼", Side.NORTH, 675, 545),
                    site("学术楼", Side.SOUTH, 723, 803));
            case "Innovation Building" -> List.of(site("创新楼", Side.SOUTH, 596, 987),
                    site("创新楼", Side.NORTH, 630, 906), site("创新楼", Side.WEST, 424, 951));
            case "WHU-DUKE Research Institute" -> List.of(site("武大–杜克研究院", Side.SOUTH, 883, 994),
                    site("武大–杜克研究院", Side.EAST, 977, 938), site("武大–杜克研究院", Side.WEST, 859, 877));
            case "Library" -> List.of(site("图书馆", Side.EAST, 1172, 773),
                    site("图书馆", Side.SOUTH, 1080, 811));
            case "Service Building I" -> List.of(site("一期服务楼", Side.SOUTH, 710, 340),
                    site("一期服务楼", Side.NORTH, 763, 266));
            case "Service Building II" -> List.of(site("二期服务楼", Side.SOUTH, 920, 354),
                    site("二期服务楼", Side.WEST, 858, 324));
            case "Faculty Residence Quad" -> building.shape.getBounds2D().getMinX() < 180
                    ? List.of(site("教师公寓西翼", Side.SOUTH, 185, 493), site("教师公寓西翼", Side.NORTH, 177, 411),
                    site("教师公寓东翼", Side.EAST, 280, 435), site("教师公寓东翼", Side.NORTH, 257, 411),
                    site("教师公寓南翼", Side.SOUTH, 253, 493), site("教师公寓南翼", Side.EAST, 276, 481))
                    : List.of(site("教师公寓北翼", Side.NORTH, 216, 378), site("教师公寓北翼", Side.EAST, 243, 392));
            case "Residence Hall" -> List.of(site("学生公寓", Side.NORTH, 466, 391),
                    site("学生公寓", Side.SOUTH, 561, 493), site("学生公寓", Side.WEST, 315, 474));
            case "Graduate Student Center" -> List.of(site("研究生中心", Side.SOUTH, 918, 552),
                    site("研究生中心", Side.WEST, 860, 531));
            case "Undergraduate Student Residence Courtyard IV" -> List.of(
                    site("本科生宿舍四院", Side.NORTH, 1099, 257), site("本科生宿舍四院", Side.SOUTH, 1112, 399),
                    site("本科生宿舍四院北翼", Side.WEST, 1013, 279), site("本科生宿舍四院南翼", Side.EAST, 1197, 367));
            case "Undergraduate Student Residence Courtyard II" -> List.of(
                    site("本科生宿舍二院", Side.NORTH, 1315, 241), site("本科生宿舍二院", Side.SOUTH, 1315, 376),
                    site("本科生宿舍二院北翼", Side.WEST, 1240, 263), site("本科生宿舍二院南翼", Side.EAST, 1410, 343));
            case "Undergraduate Student Residence Courtyard III" -> List.of(
                    site("本科生宿舍三院", Side.NORTH, 1087, 421), site("本科生宿舍三院", Side.SOUTH, 1104, 553),
                    site("本科生宿舍三院北翼", Side.WEST, 990, 451), site("本科生宿舍三院南翼", Side.EAST, 1197, 523));
            case "Undergraduate Student Residence Courtyard I" -> List.of(
                    site("本科生宿舍一院", Side.NORTH, 1318, 409), site("本科生宿舍一院", Side.SOUTH, 1322, 544),
                    site("本科生宿舍一院北翼", Side.EAST, 1410, 431), site("本科生宿舍一院南翼", Side.WEST, 1246, 519));
            case "Community Center W" -> List.of(site("社区中心西楼", Side.SOUTH, 1088, 660),
                    site("社区中心西楼", Side.NORTH, 1102, 609), site("社区中心西楼", Side.WEST, 1008, 631));
            case "Community Center E" -> List.of(site("社区中心东楼", Side.SOUTH,
                    CampusArchitecture.CCTE_ENTRY_X, CampusArchitecture.CCTE_THRESHOLD_Y),
                    site("社区中心东楼", Side.NORTH, 1232, 587), site("社区中心东楼", Side.EAST, 1319, 633));
            case "Administration Building" -> List.of(site("行政楼", Side.SOUTH, 1376, 846),
                    site("行政楼", Side.WEST, 1336, 793));
            case "Visitor Center" -> List.of(site("访客中心", Side.SOUTH, 1379, 978),
                    site("访客中心", Side.NORTH, 1381, 922));
            case "Employee Center Courtyard II" -> List.of(site("员工中心二院", Side.SOUTH, 1552, 847),
                    site("员工中心二院", Side.NORTH, 1564, 739));
            case "Employee Center Courtyard I" -> List.of(site("员工中心一院", Side.WEST, 1461, 963),
                    site("员工中心一院", Side.EAST, 1670, 963), site("员工中心一院西翼", Side.NORTH, 1523, 893),
                    site("员工中心一院东翼", Side.NORTH, 1603, 893));
            case "Sports Complex" -> List.of(site("综合体育馆", Side.SOUTH, 1518, 663),
                    site("综合体育馆", Side.WEST, 1364, 619), site("综合体育馆", Side.EAST, 1682, 619));
            case "Duke Kunshan Observatory" -> List.of(site("昆山杜克天文台", Side.SOUTH, 310, 975),
                    site("昆山杜克天文台", Side.NORTH, 310, 959));
            case "Water Pavilion" -> List.of(site("湖心亭", Side.NORTH, 473, 654), site("湖心亭", Side.WEST, 446, 672));
            default -> throw new IllegalStateException("Missing entrance: " + building.name);
        };
    }

    private static Site site(String label, Side side, double x, double y) {
        return new Site(label, side, x, y);
    }

    private static Door place(CampusWorld world, CampusWorld.Building building, Site s) {
        Side side = s.side;
        Shape shape = building.shape;
        for (int i = 0; i <= 32; i++) {
            int shift = (i % 2 == 0 ? -i : i + 1) / 2;
            double x = s.x + side.dy * shift, y = s.y - side.dx * shift;
            for (int j = 0; j <= 32; j++) {
                double gap = (j % 2 == 0 ? -j : j + 1) / 4.0;
                double bx = x + side.dx * gap, by = y + side.dy * gap;
                if (!shape.contains(bx - .4 * side.dx, by - .4 * side.dy)
                        || shape.contains(bx + .4 * side.dx, by + .4 * side.dy)) continue;
                Door door = new Door(building, s.label, side, bx, by);
                if (valid(world, door)) return door;
            }
        }
        throw new IllegalStateException("No clear threshold near " + s.label + s.side.label);
    }

    private static boolean valid(CampusWorld world, Door door) {
        Shape shape = door.building.shape;
        if (!inside(shape, door.insideX(), door.insideY(), Player.RADIUS + .75)) return false;
        Side side = door.side;
        for (int d = 3; d <= 9; d++) {
            if (world.blocked(door.x + side.dx * d, door.y + side.dy * d, Player.RADIUS)) return false;
        }
        return true;
    }

    static boolean inside(Shape shape, double x, double y, double radius) {
        return shape.contains(x - radius, y - radius, radius * 2, radius * 2);
    }

}
