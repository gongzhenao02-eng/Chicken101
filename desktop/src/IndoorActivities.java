import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

final class IndoorActivities {
    record Chair(CampusTargets.Point position, CampusTargets.Point direction, boolean newFurniture) { }
    record Spot(String id, String title, CampusTargets.Point approach, Chair seat, List<String> resources) { }

    static List<Spot> forRoom(BuildingInterior room, List<Ellipse2D> dining) {
        String name = room.entry.building().name;
        String key = switch (name) {
            case "Library" -> "library";
            case "Community Center W" -> "cctw";
            case "Innovation Building" -> "innovation";
            default -> "";
        };
        if (key.isEmpty()) return List.of();

        var seats = new ArrayList<Spot>();
        if (key.equals("cctw")) {
            for (Ellipse2D chair : dining) {
                if (chair.getWidth() > 4) continue;
                double x = chair.getCenterX(), y = chair.getCenterY();
                double facing = dining.stream().filter(p -> p.getWidth() > 4)
                        .min(java.util.Comparator.comparingDouble(p -> Math.abs(p.getCenterX() - x)))
                        .map(p -> Math.signum(p.getCenterX() - x)).orElse(1.0);
                addSeat(room, key, seats, new Chair(new CampusTargets.Point(x,y), new CampusTargets.Point(facing,0), false));
            }
        }
        var candidateRooms = room.rooms.stream().sorted(java.util.Comparator.comparingInt(r ->
                r.name().contains("自习") || r.name().contains("项目讨论") ? 0 : 1)).toList();
        int quota = key.equals("innovation") ? 2 : 4;
        for (var item : candidateRooms) {
            if (seats.size() >= quota) break;
            for (Chair chair : InteriorRooms.seats(item)) {
                if (seats.size() >= quota) break;
                addSeat(room, key, seats, chair);
            }
        }

        if (seats.size() < quota) {
            var bounds = room.floor.getBounds2D();
            for (double y = bounds.getMinY() + 10; y < bounds.getMaxY() && seats.size() < quota; y += 9) {
                for (double x = bounds.getMinX() + 10; x < bounds.getMaxX() && seats.size() < quota; x += 10) {
                    if (room.blocked(x, y, 4)) continue;
                    var at = new CampusTargets.Point(x,y);
                    if (seats.stream().anyMatch(s -> s.approach.distance(at) < 10)) continue;
                    if (room.primaryLanding().distance(x,y) < 10) continue;
                    addSeat(room, key, seats, new Chair(at, new CampusTargets.Point(0,-1), true));
                }
            }
        }

        switch (key) {
            case "library" -> {
                facility(room, seats, "facility:library-it", "图书馆服务台", "IT 服务台", List.of("it-help", "library", "library-hours"));
                facility(room, seats, CampusTargets.GROUP, "小组学习区 · 游戏中的学习空间", "小组预约室", List.of("room-booking"));
            }
            case "cctw" -> facility(room, seats, "facility:cctw", "生活服务点", "邮件领取处", List.of("dining", "mail-center"));
            case "innovation" -> facility(room, seats, "facility:innovation", "项目信息板", "项目讨论区", List.of("innovation-hub", "student-research"));
            default -> throw new IllegalStateException(key);
        }
        return List.copyOf(seats);
    }

    private static void addSeat(BuildingInterior room, String key, ArrayList<Spot> seats, Chair chair) {
        var at = chair.position;
        if (room.people.stream().anyMatch(npc -> at.distance(new CampusTargets.Point(npc.x, npc.y)) < 4)) return;
        var facing = chair.direction;
        for (int shift : new int[]{0, 2, -2, 4, -4}) {
            var approach = new CampusTargets.Point(at.x() - facing.x()*4 - facing.y()*shift,
                    at.y() - facing.y()*4 + facing.x()*shift);
            if (room.blocked(approach.x(), approach.y(), Player.RADIUS)) continue;
            if (!NavigationService.clear(approach, new CampusTargets.Point(at.x() - facing.x()*2.8,
                    at.y() - facing.y()*2.8), room::blocked, .55)) continue;
            int index = seats.size() + 1;
            seats.add(new Spot("seat:" + key + "-" + index, "座位 " + index, approach, chair, List.of()));
            return;
        }
    }

    private static void facility(BuildingInterior room, ArrayList<Spot> spots, String id, String title,
                                 String roomName, List<String> links) {
        Point2D preferred = room.rooms.stream().filter(r -> r.name().equals(roomName)).findFirst()
                .map(InteriorRooms.Room::walkingPoint).orElse(room.primaryLanding());
        var clear = NavigationService.closest(CampusTargets.Point.of(preferred), room::blocked, 20);
        if (clear != null) spots.add(new Spot(id, title, clear, null, links));
    }

    static void draw(Graphics2D g, List<Spot> spots) {
        for (var spot : spots) {
            if (spot.seat != null && !spot.seat.newFurniture) continue;
            var at = spot.seat == null ? spot.approach : spot.seat.position;
            double r = spot.seat == null ? 1.2 : 1.5;
            g.setColor(new Color(39, 64, 58, 62));
            g.fill(new Ellipse2D.Double(at.x() - r, at.y() - r + .4, r*2.3, r*2.1));
            g.setColor(new Color(58, 119, 111));
            g.fill(new Ellipse2D.Double(at.x() - r, at.y() - r, r*2, r*2));
            g.setColor(new Color(240, 223, 174));
            g.fill(new Ellipse2D.Double(at.x() - .47, at.y() - .48, .94, .94));
        }
    }
}
