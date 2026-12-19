import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/** Furnished rooms set against each building's exterior walls, leaving shared circulation open. */
final class InteriorRooms {
    private static final double WALL = 1.25;
    private static final double ROOM_DEPTH = 26;
    private static final double ROOM_WIDTH = 33;
    private static final double WINDOW = 9;
    private static final double ENTRY_WIDTH = 8.5;
    private static final Color GLASS = new Color(141, 194, 197);
    private static final Color WOOD = new Color(171, 133, 95);
    private static final Color INK = new Color(73, 92, 92);

    private enum Fixture { SHELVES, BOARD, BENCH, KITCHEN, LAUNDRY, COUNTER, WORKBENCH }

    private record Bay(AffineTransform at, double width, Rectangle2D bounds, Rectangle2D approach) {
        Point2D center() { return new Point2D.Double(bounds.getCenterX(), bounds.getCenterY()); }
    }

    private record Edge(double x, double y, double vx, double vy, double length) { }

    record Room(String name, Rectangle2D bounds, Rectangle2D approach, AffineTransform position,
                double width, double depth, boolean enclosed, List<Shape> solids) {
        Point2D center() { return new Point2D.Double(bounds.getCenterX(), bounds.getCenterY()); }
        Point2D walkingPoint() {
            return position.transform(new Point2D.Double(width / 2, enclosed ? depth - 3 : 13.55), null);
        }
    }

    private InteriorRooms() { }

    static List<Room> create(BuildingUse.Plan plan, Area floor, List<Point2D> doorLandings, Shape sharedArea) {
        List<Room> rooms = new ArrayList<>();
        double clearance = Player.RADIUS + .38;
        Area walkingFloor = new Area(floor);
        walkingFloor.subtract(new Area(new BasicStroke((float) (2 * clearance)).createStrokedShape(floor)));
        List<Bay> bays = bays(floor, doorLandings, sharedArea);
        for (BuildingUse.Space use : plan.spaces()) {
            var ranked = bays.stream().sorted(Comparator.comparingDouble(bay ->
                    BuildingUse.priority(use.zone(), bay.center(), doorLandings))).toList();
            for (Bay bay : ranked) {
                if (rooms.stream().anyMatch(room -> inflated(room.bounds, 2).intersects(bay.bounds)
                        || room.bounds.intersects(bay.approach) || room.approach.intersects(bay.bounds))) continue;
                rooms.add(room(use.name(), bay.at, bay.width, ROOM_DEPTH, true, bay.bounds, bay.approach));
                if (roomsReachable(walkingFloor, rooms, doorLandings, clearance)) break;
                rooms.remove(rooms.size() - 1);
            }
        }
        // A detached wing has its own common room, while its circulation stays outdoors.
        for (Shape outline : outlines(floor)) {
            Area wing = new Area(outline);
            wing.intersect(floor);
            if (wing.isEmpty() || rooms.stream().anyMatch(room -> wing.contains(room.center()))) continue;
            List<Point2D> entrances = doorLandings.stream().filter(wing::contains).toList();
            if (entrances.isEmpty()) continue;
            Room small = compactRoom(plan.smallWing(), wing, entrances, candidate -> {
                List<Room> proposed = new ArrayList<>(rooms);
                proposed.add(candidate);
                return roomsReachable(walkingFloor, proposed, doorLandings, clearance);
            });
            if (small != null) rooms.add(small);
        }
        return List.copyOf(rooms);
    }

    private static List<Bay> bays(Area floor, List<Point2D> doorLandings, Shape sharedArea) {
        List<Bay> result = new ArrayList<>();
        for (Edge edge : edges(floor)) {
            if (edge.length < ROOM_WIDTH + 6) continue;
            double nx = -edge.vy, ny = edge.vx;
            double middle = edge.length / 2;
            if (!floor.contains(edge.x + edge.vx * middle + nx * 2, edge.y + edge.vy * middle + ny * 2)) {
                nx = -nx;
                ny = -ny;
            }
            int sections = (int) (edge.length / (ROOM_WIDTH + 6));
            double step = edge.length / sections;
            double width = Math.min(43, step - 5);
            for (int i = 0; i < sections; i++) {
                double start = step * (i + .5) - width / 2;
                AffineTransform at = new AffineTransform(edge.vx, edge.vy, nx, ny,
                        edge.x + edge.vx * start + nx, edge.y + edge.vy * start + ny);
                Rectangle2D bounds = transform(at, rect(0, 0, width, ROOM_DEPTH));
                Rectangle2D apron = transform(at, rect(width / 2 - 6, ROOM_DEPTH, 12, 11));
                if (!floor.contains(bounds) || !floor.contains(apron) || sharedArea.intersects(bounds)) continue;
                if (doorLandings.stream().anyMatch(p -> inflated(bounds, 12).contains(p))) continue;
                result.add(new Bay(at, width, bounds, apron));
            }
        }
        return result;
    }

    private static boolean roomsReachable(Area floor, List<Room> rooms, List<Point2D> landings, double clearance) {
        Area walk = new Area(floor);
        for (Room room : rooms) {
            for (Shape obstacle : room.solids) walk.subtract(new Area(inflated(obstacle.getBounds2D(), clearance)));
        }
        List<Shape> accessible = outlines(walk).stream()
                .filter(shape -> landings.stream().anyMatch(p -> walk.contains(p) && shape.contains(p))).toList();
        for (Room room : rooms) {
            Point2D target = room.walkingPoint();
            if (!walk.contains(target) || accessible.stream().noneMatch(path -> path.contains(target))) return false;
        }
        return true;
    }

    private static Room compactRoom(String label, Area wing, List<Point2D> landings, Predicate<Room> reachable) {
        // Use the longest good exterior frontage first. For curved footprints use a short bay.
        for (Edge edge : edges(wing)) {
            if (edge.length < 11) continue;
            Point2D middle = new Point2D.Double(edge.x + edge.vx * edge.length / 2,
                    edge.y + edge.vy * edge.length / 2);
            double nx = -edge.vy, ny = edge.vx;
            if (!wing.contains(middle.getX() + nx * 3, middle.getY() + ny * 3)) { nx = -nx; ny = -ny; }
            AffineTransform at = new AffineTransform(edge.vx, edge.vy, nx, ny,
                    middle.getX() - edge.vx * 8 + nx, middle.getY() - edge.vy * 8 + ny);
            Rectangle2D furniture = transform(at, rect(2, 3, 12, 12));
            if (wing.contains(furniture) && landings.stream().noneMatch(inflated(furniture, 5)::contains)) {
                Room candidate = room(label, at, 16, 17, false, transform(at, rect(0, 0, 16, 17)), rect(0, 0, 0, 0));
                if (reachable.test(candidate)) return candidate;
            }
        }
        // A shallow curved frontage is represented by a glazed bay just inside the wall.
        Rectangle2D b = wing.getBounds2D();
        for (double x : new double[]{b.getCenterX() - 12, b.getCenterX() + 12, b.getCenterX() - 10, b.getCenterX() + 10, b.getCenterX()}) {
            for (double y : new double[]{b.getMinY() + 2, b.getMinY() + 3, b.getMinY() + 4, b.getMinY() + 5, b.getMinY() + 6}) {
                Rectangle2D furniture = rect(x - 6, y + 3, 12, 12);
                if (wing.contains(furniture) && landings.stream().noneMatch(inflated(furniture, 4)::contains)) {
                    Room candidate = room(label, AffineTransform.getTranslateInstance(x - 8, y), 16, 17,
                            false, rect(x - 8, y, 16, 17), rect(0, 0, 0, 0));
                    if (reachable.test(candidate)) return candidate;
                }
            }
        }
        return null;
    }

    private static Room room(String label, AffineTransform at, double width, double depth,
                             boolean enclosed, Rectangle2D bounds, Rectangle2D apron) {
        List<Shape> solids = new ArrayList<>();
        double middle = width / 2;
        if (enclosed) {
            addSolid(solids, at, rect(-WALL / 2, 0, WALL, depth));
            addSolid(solids, at, rect(width - WALL / 2, 0, WALL, depth));
            addSolid(solids, at, rect(0, 0, width, WALL));
            addSolid(solids, at, rect(0, depth - WALL / 2, middle - ENTRY_WIDTH / 2, WALL));
            addSolid(solids, at, rect(middle + ENTRY_WIDTH / 2, depth - WALL / 2, middle - ENTRY_WIDTH / 2, WALL));
        }
        Fixture style = fixture(label);
        for (Rectangle2D table : tables(width, enclosed, style)) addSolid(solids, at, table);
        for (Rectangle2D chair : chairs(width, enclosed, style)) addSolid(solids, at, chair);
        if (enclosed && style != Fixture.BOARD) addSolid(solids, at, cabinet(depth));
        return new Room(label, bounds, apron, at, width, depth, enclosed, List.copyOf(solids));
    }

    private static List<Rectangle2D> tables(double width, boolean enclosed, Fixture style) {
        double middle = width / 2;
        if (!enclosed) return List.of(rect(middle - 3.8, 6, 7.6, 4.8));
        return switch (style) {
            case BOARD -> List.of(rect(middle - 8, 10.3, 6, 4.6), rect(middle + 2, 10.3, 6, 4.6));
            case SHELVES, WORKBENCH -> List.of(rect(middle - 5.7, 8.6, 11.4, 6.4));
            case KITCHEN, LAUNDRY, COUNTER -> List.of(rect(middle - 4, 8.6, 8, 6.4));
            case BENCH -> List.of(rect(middle - 4.4, 7.6, 8.8, 8.8));
        };
    }

    private static List<Rectangle2D> chairs(double width, boolean enclosed, Fixture style) {
        double middle = width / 2;
        if (!enclosed) return List.of(rect(middle - 5.5, 12, 2.45, 3.1), rect(middle + 3.05, 12, 2.45, 3.1));
        return switch (style) {
            case BOARD -> List.of(rect(middle - 6.5, 6.3, 3, 2.8), rect(middle + 3.5, 6.3, 3, 2.8),
                    rect(middle - 6.5, 16.3, 3, 2.8), rect(middle + 3.5, 16.3, 3, 2.8));
            case SHELVES, WORKBENCH -> List.of(rect(middle - 4.2, 4.8, 2.8, 2.55), rect(middle + 1.4, 4.8, 2.8, 2.55),
                    rect(middle - 4.2, 16.5, 2.8, 2.55), rect(middle + 1.4, 16.5, 2.8, 2.55));
            case KITCHEN, LAUNDRY, COUNTER -> List.of(rect(middle - 1.45, 4.8, 2.9, 2.6), rect(middle - 1.45, 17.7, 2.9, 2.6));
            case BENCH -> List.of(rect(middle - 1.45, 3.95, 2.9, 2.6), rect(middle - 1.45, 17.7, 2.9, 2.6),
                    rect(middle - 8.1, 10.4, 2.7, 3), rect(middle + 5.4, 10.4, 2.7, 3));
        };
    }

    static List<IndoorActivities.Chair> seats(Room room) {
        var points = new ArrayList<IndoorActivities.Chair>();
        for (Rectangle2D chair : chairs(room.width, room.enclosed, fixture(room.name))) {
            var at = new Point2D.Double(chair.getCenterX(), chair.getCenterY());
            var direction = new Point2D.Double(0, at.y < 11 ? 1 : -1);
            points.add(new IndoorActivities.Chair(CampusTargets.Point.of(room.position.transform(at, null)),
                    CampusTargets.Point.of(room.position.deltaTransform(direction, null)), false));
        }
        return List.copyOf(points);
    }

    static void draw(Room room, Graphics2D graphics, Color accent, boolean library) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.transform(room.position);
        double w = room.width, d = room.depth, middle = w / 2;
        if (room.enclosed) {
            g.setColor(CampusInk.mix(accent, new Color(244, 235, 208), .73));
            g.fill(rect(0, 0, w, d));
            g.setColor(CampusInk.mix(accent, Color.WHITE, .58));
            g.fill(new RoundRectangle2D.Double(middle - 9, 3.5, 18, 17.3, 2.1, 2.1));
            g.setColor(INK);
            g.setStroke(new BasicStroke((float) WALL));
            g.draw(new Line2D.Double(0, 0, w, 0));
            g.draw(new Line2D.Double(0, 0, 0, d));
            g.draw(new Line2D.Double(w, 0, w, d));
            g.draw(new Line2D.Double(0, d, middle - ENTRY_WIDTH / 2, d));
            g.draw(new Line2D.Double(middle + ENTRY_WIDTH / 2, d, w, d));
            g.setColor(new Color(193, 161, 112));
            g.fill(rect(middle - ENTRY_WIDTH / 2, d - .55, ENTRY_WIDTH, 1.1));
        }
        Fixture style = fixture(room.name);
        boolean libraryReading = library && style == Fixture.SHELVES;
        if (room.enclosed) drawFixture(g, style, w, d, accent, libraryReading);
        g.setPaint(new GradientPaint((float) middle, 0, new Color(255, 248, 179, 134),
                (float) middle, 11, new Color(255, 248, 179, 0)));
        g.fill(CampusInk.path(middle - WINDOW / 2, 0, middle + WINDOW / 2, 0, middle + 8.7, 11, middle - 6.7, 11));
        g.setStroke(new BasicStroke(.21f));
        g.setColor(new Color(119,131,115,72));
        for (int pane=-1;pane<=1;pane++) {
            double x=middle+pane*2.6;
            g.draw(new Line2D.Double(x,.7,x+1.5+pane*1.15,10.5));
        }
        g.setColor(INK);
        g.fill(rect(middle - WINDOW / 2, -.75, WINDOW, 1.65));
        g.setColor(GLASS);
        g.fill(rect(middle - WINDOW / 2 + .4, -.48, WINDOW - .8, 1.08));
        g.setStroke(new BasicStroke(.22f));
        g.setColor(Color.WHITE);
        for (double dx : new double[]{-2.6, 0, 2.6}) g.draw(new Line2D.Double(middle + dx, -.45, middle + dx, .55));
        for (Rectangle2D chair : chairs(w, room.enclosed, style)) {
            g.setColor(new Color(76, 82, 71, 56));
            g.fill(new RoundRectangle2D.Double(chair.getX() + .38, chair.getY() + .52, chair.getWidth(), chair.getHeight(), .7, .7));
            g.setColor(CampusInk.mix(accent, INK, .32));
            g.fill(new RoundRectangle2D.Double(chair.getX(), chair.getY(), chair.getWidth(), chair.getHeight(), .55, .55));
            g.setColor(INK);
            g.fill(rect(chair.getX() + .18, chair.getY(), chair.getWidth() - .36, .54));
        }
        for (Rectangle2D desk : tables(w, room.enclosed, style)) {
            double round = room.enclosed && style == Fixture.BENCH ? desk.getHeight() : .65;
            g.setColor(new Color(53, 64, 62, 59));
            g.fill(new RoundRectangle2D.Double(desk.getX() + .55, desk.getY() + .77, desk.getWidth(), desk.getHeight(), round, round));
            g.setColor(WOOD);
            g.fill(new RoundRectangle2D.Double(desk.getX(), desk.getY(), desk.getWidth(), desk.getHeight(), round, round));
            Graphics2D grain=(Graphics2D)g.create();
            grain.clip(new RoundRectangle2D.Double(desk.getX(), desk.getY(), desk.getWidth(), desk.getHeight(), round, round));
            grain.setColor(new Color(111,83,60,80));
            grain.setStroke(new BasicStroke(.12f));
            for (double y=desk.getY()+.5; y<desk.getMaxY(); y+=.83) {
                grain.draw(new java.awt.geom.QuadCurve2D.Double(desk.getX(),y,desk.getCenterX(),y+.6,desk.getMaxX(),y-.2));
            }
            grain.dispose();
            g.setColor(new Color(253, 242, 206));
            double bookX = desk.getCenterX() - 1.6, bookY = desk.getMinY() + 1.3;
            g.fill(rect(bookX, bookY, 2.25, 1.6));
            if (libraryReading) {
                g.setColor(new Color(141, 123, 97));
                g.fill(rect(bookX + 1.05, bookY, .13, 1.6));
                g.fill(rect(bookX + .23, bookY + .55, .61, .1));
                g.fill(rect(bookX + 1.37, bookY + .55, .61, .1));
                g.fill(rect(bookX + .23, bookY + .91, .61, .1));
                g.fill(rect(bookX + 1.37, bookY + .91, .61, .1));
            }
            g.setColor(CampusInk.mix(accent, INK, .3));
            g.fill(new Ellipse2D.Double(desk.getCenterX() + .75, desk.getMaxY() - 2.4, 1.25, 1.25));
        }
        g.dispose();
    }

    private static Rectangle2D cabinet(double depth) {
        return rect(.9, depth * .23, 2.6, depth * .44);
    }

    private static Fixture fixture(String name) {
        if (name.contains("厨房")) return Fixture.KITCHEN;
        if (name.contains("洗衣")) return Fixture.LAUNDRY;
        if (name.contains("服务台") || name.contains("领取") || name.contains("档口") || name.contains("咨询台") || name.contains("求助台")) return Fixture.COUNTER;
        if (name.contains("打印") || name.contains("制作")) return Fixture.WORKBENCH;
        if (name.contains("阅") || name.contains("自习") || name.contains("阅读")) return Fixture.SHELVES;
        if (name.contains("教室") || name.contains("会议") || name.contains("研讨") || name.contains("工作室")) return Fixture.BOARD;
        return Fixture.BENCH;
    }

    private static void drawFixture(Graphics2D g, Fixture fixture, double width, double depth, Color accent, boolean libraryReading) {
        if (fixture == Fixture.BOARD) {
            g.setColor(new Color(99, 123, 118));
            g.fill(rect(width - 1.05, 5, .75, 11));
            g.setColor(new Color(239, 246, 225));
            g.fill(rect(width - 1.6, 5.4, .62, 10.2));
            return;
        }
        Rectangle2D fixtureBounds = cabinet(depth);
        g.setColor(new Color(64, 80, 72, 55));
        g.fill(rect(fixtureBounds.getX()+.53, fixtureBounds.getY()+.6, fixtureBounds.getWidth(), fixtureBounds.getHeight()));
        g.setColor(switch (fixture) {
            case SHELVES -> libraryReading ? new Color(241, 238, 224) : WOOD;
            case COUNTER -> WOOD;
            case LAUNDRY, KITCHEN -> new Color(185, 199, 192);
            default -> CampusInk.mix(accent, INK, .26);
        });
        g.fill(new RoundRectangle2D.Double(fixtureBounds.getX(), fixtureBounds.getY(), fixtureBounds.getWidth(),
                fixtureBounds.getHeight(), .65, .65));
        if (fixture == Fixture.KITCHEN || fixture == Fixture.LAUNDRY) {
            g.setColor(new Color(75, 115, 119));
            for (int i = 0; i < 3; i++) {
                double y = fixtureBounds.getMinY() + .9 + i * 3.35;
                if (fixture == Fixture.LAUNDRY) g.fill(new Ellipse2D.Double(1.3, y, 1.7, 1.7));
                else g.fill(rect(1.3, y, 1.7, 1.7));
            }
            return;
        }
        if (fixture == Fixture.COUNTER || fixture == Fixture.WORKBENCH) {
            g.setColor(new Color(72, 98, 103));
            g.fill(rect(1.3, fixtureBounds.getMinY() + 1, 1.6, 2.1));
            g.setColor(new Color(199, 221, 213));
            g.fill(rect(1.37, fixtureBounds.getMinY() + 1.17, 1.36, 1.3));
            g.setColor(new Color(238, 219, 168));
            g.fill(rect(1.3, fixtureBounds.getMinY() + 6, 1.6, 1.9));
            return;
        }
        if (fixture == Fixture.SHELVES) {
            Color[] books = {new Color(151, 89, 73), new Color(229, 207, 141), new Color(117, 156, 149)};
            for (int i = 0; i < 7; i++) {
                g.setColor(books[i % books.length]);
                g.fill(rect(1.25, fixtureBounds.getMinY() + 1.1 + i * 1.26, 1.7, .72));
            }
        } else {
            g.setColor(CampusInk.mix(accent, Color.WHITE, .39));
            for (int i = 0; i < 3; i++) g.fill(rect(1.6, fixtureBounds.getMinY() + .75 + i * 3.32, 1.4, 2.62));
        }
    }

    private static List<Edge> edges(Area floor) {
        List<Edge> result = new ArrayList<>();
        for (Shape shape : outlines(floor)) {
            var it = shape.getPathIterator(null);
            double[] p = new double[6];
            double startX = 0, startY = 0, x = 0, y = 0;
            while (!it.isDone()) {
                int type = it.currentSegment(p);
                if (type == java.awt.geom.PathIterator.SEG_MOVETO) { x = startX = p[0]; y = startY = p[1]; }
                else {
                    double ex = type == java.awt.geom.PathIterator.SEG_CLOSE ? startX : p[0];
                    double ey = type == java.awt.geom.PathIterator.SEG_CLOSE ? startY : p[1];
                    double len = Math.hypot(ex - x, ey - y);
                    if (len >= 10 && (Math.abs(x-ex) < .01 || Math.abs(y-ey) < .01)) {
                        result.add(new Edge(x, y, (ex - x) / len, (ey - y) / len, len));
                    }
                    x = ex; y = ey;
                }
                it.next();
            }
        }
        result.sort(Comparator.comparingDouble(Edge::length).reversed());
        return result;
    }

    private static List<Shape> outlines(Area floor) {
        var iterator = floor.getPathIterator(null, .2);
        List<Shape> paths = new ArrayList<>();
        var coordinates = new double[6];
        Path2D shape = null;
        while (!iterator.isDone()) {
            switch (iterator.currentSegment(coordinates)) {
                case java.awt.geom.PathIterator.SEG_MOVETO -> {
                    shape = new Path2D.Double();
                    shape.moveTo(coordinates[0], coordinates[1]);
                }
                case java.awt.geom.PathIterator.SEG_LINETO -> shape.lineTo(coordinates[0], coordinates[1]);
                case java.awt.geom.PathIterator.SEG_CLOSE -> {
                    shape.closePath();
                    paths.add(shape);
                }
                default -> throw new IllegalStateException("Expected a flattened outline");
            }
            iterator.next();
        }
        return paths;
    }

    private static void addSolid(List<Shape> solids, AffineTransform at, Rectangle2D bounds) {
        solids.add(transform(at, bounds));
    }

    private static Rectangle2D transform(AffineTransform at, Rectangle2D bounds) {
        return at.createTransformedShape(bounds).getBounds2D();
    }

    private static Rectangle2D inflated(Rectangle2D b, double padding) {
        return rect(b.getX()-padding, b.getY()-padding, b.getWidth()+padding*2, b.getHeight()+padding*2);
    }

    private static Rectangle2D rect(double x, double y, double w, double h) {
        return new Rectangle2D.Double(x, y, w, h);
    }
}
