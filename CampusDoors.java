import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.GradientPaint;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Line2D;
import java.awt.geom.PathIterator;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Comparator;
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

    // The outside threshold follows the model. Plan coordinates belong to the authored interior.
    record Door(CampusWorld.Building building, String buildingLabel, Side side, double x, double y,
                double planX, double planY) {
        String label() { return buildingLabel + side.label; }
        double outsideX() { return x + 7 * side.dx; }
        double outsideY() { return y + 7 * side.dy; }
        double insideX() { return planX - 6 * side.dx; }
        double insideY() { return planY - 6 * side.dy; }

        Point2D.Double exitLanding(CampusWorld world) {
            // The permanent approach is clear. Use its side if a moving character is on the center.
            for (int shift : new int[]{0, -3, 3, -5, 5}) {
                double px = outsideX() + shift * side.dy;
                double py = outsideY() - shift * side.dx;
                if (!world.blocked(px, py, Player.RADIUS)) return new Point2D.Double(px, py);
            }
            return null;
        }

        void drawSouthEntrance(Graphics2D target,double openness) {
            var g=(Graphics2D)target.create();g.translate(x,y);
            // 2.2 m clear head height and paired pulls at 1.0 m above the same sill.
            double rise=CampusDepthMode.OBLIQUE.elevation;
            double h=2.2*rise, handle=1.0*rise;
            g.setColor(new Color(50,66,67));g.fill(new Rectangle2D.Double(-3.7,-h-.5,7.4,h+.5));
            g.clip(new Rectangle2D.Double(-3.4,-h,6.8,h));
            for(int side:new int[]{-1,1}){
                double left=(side<0?-3.4:0)+side*openness*2.9;
                g.setPaint(new GradientPaint(0,(float)-h,new Color(143,168,168),0,0,new Color(74,100,101)));
                g.fill(new Rectangle2D.Double(left,-h,3.35,h));
                g.setColor(new Color(205,202,175));
                g.fill(new Rectangle2D.Double(left+(side<0?2.95:.25),-handle-.2,.18,.79));
            }
            g.dispose();
        }
        void draw(Graphics2D graphics, boolean inside, double openness) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.translate(inside ? planX : x, inside ? planY : y);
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

    private record Site(String label, Side side, double x, double y, Point2D measuredApproach) { }

    private CampusDoors() { }

    static List<Door> build(CampusWorld world, CampusWorld.Building pavilion) {
        List<CampusWorld.Building> buildings = new ArrayList<>(world.buildings);
        buildings.add(pavilion);
        List<Door> result = new ArrayList<>();
        for (var building : buildings) {
            for (Site site : sites(building)) result.add(place(world, building, site, result));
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
            case "Academic Building" -> List.of(site("学术楼", Side.WEST, 681.5, 711),
                    site("学术楼", Side.EAST, 770, 614), site("学术楼", Side.NORTH, 675, 545),
                    site("学术楼", Side.SOUTH, 723, 803));
            case "Innovation Building" -> List.of(site("创新楼", Side.SOUTH, 596, 987),
                    // The north lobby looks down the central walk between the two reflecting pools.
                    new Site("创新楼", Side.NORTH, 630, 906, ModelCoordinateMapper.point(-148.2, -116.246)),
                    site("创新楼", Side.WEST, 424, 951));
            case "WHU-DUKE Research Institute" -> List.of(site("武大–杜克研究院", Side.SOUTH, 883, 994),
                    site("武大–杜克研究院", Side.EAST, 977, 938), site("武大–杜克研究院", Side.WEST, 859, 877));
            case "Library" -> List.of(site("图书馆", Side.EAST, 1172, 773),
                    site("图书馆", Side.SOUTH, 1080, 811));
            case "Service Building I" -> List.of(site("一期服务楼", Side.SOUTH, 710, 340),
                    site("一期服务楼", Side.NORTH, 763, 266));
            case "Service Building II" -> List.of(site("二期服务楼", Side.SOUTH, 920, 354),
                    site("二期服务楼", Side.WEST, 858, 324));
            case "Faculty Residence Quad" -> building.legacyShape.getBounds2D().getMinX() < 180
                    ? List.of(site("教师公寓西翼", Side.SOUTH, 185, 493), site("教师公寓西翼", Side.NORTH, 177, 411),
                    site("教师公寓东翼", Side.EAST, 280, 435), site("教师公寓东翼", Side.NORTH, 257, 411),
                    site("教师公寓南翼", Side.SOUTH, 253, 493), site("教师公寓南翼", Side.EAST, 276, 481))
                    : List.of(site("教师公寓北翼", Side.NORTH, 216, 378), site("教师公寓北翼", Side.EAST, 243, 392));
            case "Residence Hall" -> List.of(site("学生公寓", Side.NORTH, 466, 388),
                    site("学生公寓", Side.SOUTH, 561, 493), site("学生公寓", Side.WEST, 315, 474));
            case "Graduate Student Center" -> List.of(site("研究生中心", Side.SOUTH, 918, 552),
                    site("研究生中心", Side.WEST, 860, 531));
            case "Undergraduate Student Residence Courtyard IV" -> List.of(
                    site("本科生宿舍四院", Side.NORTH, 1099, 257), site("本科生宿舍四院", Side.SOUTH, 1112, 399),
                    site("本科生宿舍四院北翼", Side.WEST, 1013, 279), site("本科生宿舍四院南翼", Side.EAST, 1197, 367));
            case "Undergraduate Student Residence Courtyard II" -> List.of(
                    site("本科生宿舍二院", Side.NORTH, 1315, 241), site("本科生宿舍二院", Side.SOUTH, 1315, 370),
                    site("本科生宿舍二院北翼", Side.WEST, 1240, 263), site("本科生宿舍二院南翼", Side.EAST, 1410, 343));
            case "Undergraduate Student Residence Courtyard III" -> List.of(
                    site("本科生宿舍三院", Side.NORTH, 1087, 421), site("本科生宿舍三院", Side.SOUTH, 1104, 553),
                    site("本科生宿舍三院北翼", Side.WEST, 990, 451), site("本科生宿舍三院南翼", Side.EAST, 1197, 523));
            case "Undergraduate Student Residence Courtyard I" -> List.of(
                    site("本科生宿舍一院", Side.NORTH, 1318, 409), site("本科生宿舍一院", Side.SOUTH, 1322, 538),
                    site("本科生宿舍一院北翼", Side.EAST, 1410, 431), site("本科生宿舍一院南翼", Side.WEST, 1246, 519));
            case "Community Center W" -> List.of(site("社区中心西楼", Side.SOUTH, 1088, 660),
                    site("社区中心西楼", Side.NORTH, 1102, 609), site("社区中心西楼", Side.WEST, 1008, 631));
            case "Community Center E" -> List.of(site("社区中心东楼", Side.SOUTH, 1254, 661),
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
        return new Site(label, side, x, y, null);
    }

    private static Door place(CampusWorld world, CampusWorld.Building building, Site site, List<Door> assigned) {
        Rectangle2D old = building.legacyShape.getBounds2D(), now = building.shape.getBounds2D();
        Point2D target = site.measuredApproach != null ? site.measuredApproach : new Point2D.Double(
                now.getMinX() + (site.x - old.getMinX()) * now.getWidth() / old.getWidth(),
                now.getMinY() + (site.y - old.getMinY()) * now.getHeight() / old.getHeight());
        double tx = target.getX(), ty = target.getY();
        Door initial = new Door(building, site.label, site.side, tx, ty, site.x, site.y);
        if (building.shape == building.legacyShape && valid(world, initial, assigned)) return initial;

        // Project the old wing's relative location onto the surveyed exterior. Include nearby
        // points along each edge so a column, tree, or adjoining wing cannot seal the landing.
        var points = new ArrayList<Point2D.Double>();
        double x = 0, y = 0, startX = 0, startY = 0;
        double[] coords = new double[6];
        for (var path = building.shape.getPathIterator(null, .15); !path.isDone(); path.next()) {
            int type = path.currentSegment(coords);
            if (type == PathIterator.SEG_MOVETO) {
                x = startX = coords[0];
                y = startY = coords[1];
                continue;
            }
            double endX = type == PathIterator.SEG_CLOSE ? startX : coords[0];
            double endY = type == PathIterator.SEG_CLOSE ? startY : coords[1];
            double dx = endX - x, dy = endY - y, length = Math.hypot(dx, dy);
            if (length > .01 && Math.abs(dx * site.side.dx + dy * site.side.dy) < length * .8) {
                double t = Math.max(0, Math.min(1, ((tx - x) * dx + (ty - y) * dy) / (length * length)));
                points.add(new Point2D.Double(x + t * dx, y + t * dy));
                int count = (int)Math.ceil(length / 1.5);
                for (int i = 0; i < count; i++) {
                    double fraction = (i + .5) / count;
                    points.add(new Point2D.Double(x + fraction * dx, y + fraction * dy));
                }
            }
            x = endX;
            y = endY;
        }
        points.sort(Comparator.comparingDouble(point -> point.distanceSq(tx, ty)));
        for (var point : points) {
            Door candidate = new Door(building, site.label, site.side, point.x, point.y, site.x, site.y);
            if (valid(world, candidate, assigned)) return candidate;
        }
        throw new IllegalStateException("No clear threshold near " + site.label + site.side.label);
    }

    private static boolean valid(CampusWorld world, Door door, List<Door> assigned) {
        Shape shape = door.building.shape;
        Side side = door.side;
        double x = door.x, y = door.y;
        if (!shape.contains(x - .4 * side.dx, y - .4 * side.dy)
                || shape.contains(x + .4 * side.dx, y + .4 * side.dy)
                || !inside(shape, x - 6 * side.dx, y - 6 * side.dy, Player.RADIUS + .75)) return false;
        for (Door other : assigned) {
            if (Point2D.distanceSq(x, y, other.x, other.y) < 8 * 8) return false;
        }
        for (int d = 3; d <= 9; d++) {
            if (world.blocked(x + side.dx * d, y + side.dy * d, Player.RADIUS)) return false;
        }
        return true;
    }

    static boolean inside(Shape shape, double x, double y, double radius) {
        return shape.contains(x - radius, y - radius, radius * 2, radius * 2);
    }

}
