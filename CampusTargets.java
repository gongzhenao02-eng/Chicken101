import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Stable references used by the map, diary, and story steps. */
final class CampusTargets {
    static final String OUTSIDE = "campus";
    static final String LIBRARY = "place:library";
    static final String SPACE = "point:south-gate-space";
    static final String TOWER = "point:tower";
    static final String LAKE = "point:lake";
    static final String SOUTH_GUARD = "npc:south-guard";
    static final String IT = "npc:library-it";
    static final String LIBRARIAN = "npc:library-librarian";
    static final String PROJECT = "npc:innovation-project";
    static final String RECEPTION = "npc:ccte-reception";
    static final String DINING = "npc:cctw-services";
    static final String STUDY = "seat:library-1";
    static final String GROUP = "facility:library-booking";
    static final String CLUBS = "point:clubs";
    static final String CCTW = "place:community-center-w";
    private static final java.util.Set<String> ONLINE_ONLY = java.util.Set.of("dkuhub","canvas","calendar","it-start",
            "mercury","network-vpn","academic-policies","majors","official-campus-map","photo-gallery");

    record Point(double x, double y) {
        double distance(Point p) { return Point2D.distance(x, y, p.x, p.y); }
        static Point of(Point2D p) { return new Point(p.getX(), p.getY()); }
    }

    enum Kind {
        PLACE("地点"), GATE("入口"), NPC("人物"), FACILITY("设施"), SEAT("座位"),
        POINT("观察点"), CLUB("社团"), RESOURCE("资源");
        final String label;
        Kind(String label) { this.label = label; }
    }

    record Target(String id, Kind kind, String title, String scene, Point point,
                  List<CampusDoors.Door> doors, String keywords) {
        Target(String id, Kind kind, String title, String scene, Point point, String keywords) {
            this(id, kind, title, scene, point, List.of(), keywords);
        }
        @Override public String toString() { return title + " · " + kind.label; }
    }

    private final Map<String, Target> targets = new LinkedHashMap<>();
    private final Map<String, String> placeIds = new HashMap<>();
    private final Map<String, String> people = new HashMap<>();
    private final Map<String, BuildingInterior> samples = new HashMap<>();
    final CampusWorld world;

    CampusTargets(CampusWorld world, CampusContent content) {
        this.world = world;
        for (CampusWorld.Place place : world.places) {
            String id = "place:" + slug(place.name);
            placeIds.put(place.name, id);
            var doors = world.doors.stream().filter(d -> d.building().name.equals(place.name)
                    || d.building().name.startsWith(place.name + " ")).toList();
            put(new Target(id, Kind.PLACE, place.name, OUTSIDE, new Point(place.x, place.y), doors, aliases(place.name)));
        }
        for (CampusDoors.Door door : world.doors) {
            put(new Target("door:" + doorId(door), Kind.GATE, door.label(), OUTSIDE,
                    new Point(door.outsideX(), door.outsideY()), List.of(door), aliases(door.building().name)));
        }
        for (NPC npc : world.npcs) {
            String id = npc.id.equals(CampusPerimeter.SOUTH.guardId()) ? SOUTH_GUARD : "npc:" + npc.id;
            addPerson(id, OUTSIDE, npc);
        }
        var registeredScenes = new java.util.HashSet<String>();
        for (var door : world.doors) {
            String building = door.building().name;
            String scene = sceneId(door.building());
            if (!registeredScenes.add(scene)) continue;
                var room = new BuildingInterior(door, world.doors);
                room.applyContent(content);
                samples.put(sceneId(door.building()), room);
                for (int i = 0; i < room.people.size(); i++) {
                    NPC npc = room.people.get(i);
                    String id = switch (building + "/" + i) {
                        case "Library/0" -> IT;
                        case "Library/1" -> LIBRARIAN;
                        case "Innovation Building/0" -> PROJECT;
                        case "Community Center E/0" -> RECEPTION;
                        case "Community Center W/1" -> DINING;
                        default -> "npc:" + npc.id;
                    };
                    addPerson(id, sceneId(door.building()), npc);
                }
                for (IndoorActivities.Spot spot : room.activities) {
                    put(new Target(spot.id(), spot.seat() == null ? Kind.FACILITY : Kind.SEAT,
                            spot.title(), sceneId(door.building()), spot.approach(), "游戏中的学习空间"));
                }
        }
        for (ClubRepresentative club : world.clubRepresentatives) {
            put(new Target("club:" + club.profile.id(), Kind.CLUB, club.profile.name(), OUTSIDE,
                    new Point(club.x, club.y), club.profile.label()));
        }
        for (SchoolResources.Entry entry : SchoolResources.all()) {
            put(new Target("resource:" + entry.id(), Kind.RESOURCE, entry.title(), "", null, entry.keywords()));
        }
        put(new Target(SPACE, Kind.POINT, "南门星轨 · Space", OUTSIDE,
                new Point(OrbitPortal.X, OrbitPortal.Y), "Social Space 传送门 星球讨论区"));
        point(TOWER, "地标塔观察点", 1292, 960);
        point(LAKE, "湖边观察点", 617, 793);
        point(CLUBS, "社团代表步道", 1254, 675);
    }

    private void addPerson(String id, String scene, NPC person) {
        people.put(person.id, id);
        put(new Target(id, Kind.NPC, person.name, scene, new Point(person.x, person.y), person.role));
    }

    private void point(String id, String title, double x, double y) {
        Point start = new Point(x, y);
        Point clear = NavigationService.closest(start, world::blocked, 35);
        if (clear != null) put(new Target(id, Kind.POINT, title, OUTSIDE, clear, ""));
    }

    private void put(Target target) {
        if (targets.putIfAbsent(target.id, target) != null) throw new IllegalArgumentException("重复地点 ID " + target.id);
    }

    Target get(String id) { return targets.get(id); }
    Target place(String name) { return get(placeIds.get(name)); }
    Target person(NPC person) { return get(people.get(person.id)); }
    List<Target> all() { return List.copyOf(targets.values()); }
    Target addPoint(Target point) { return targets.put(point.id(), point); }
    BuildingInterior sample(String scene) { return samples.get(scene); }

    List<Target> locations(SchoolResources.Entry resource) {
        if (resource == null || ONLINE_ONLY.contains(resource.id())) return List.of();
        if (resource.id().equals("it-help")) return List.of(get(IT));
        var locations = new ArrayList<Target>();
        for (String name : resource.places()) {
            Target place = place(name);
            if (place != null) locations.add(place);
        }
        if (resource.id().equals("transport")) locations.add(get(SPACE));
        return List.copyOf(locations);
    }

    List<Target> search(String query) {
        var result = new ArrayList<Target>();
        String[] terms = query.toLowerCase(Locale.ROOT).strip().split("\\s+");
        for (Target target : targets.values()) {
            if (target.kind == Kind.RESOURCE) continue;
            String haystack = (target.title + " " + target.keywords + " " + target.scene + " " + target.kind.label)
                    .toLowerCase(Locale.ROOT);
            if (java.util.Arrays.stream(terms).allMatch(haystack::contains)) result.add(target);
        }
        return List.copyOf(result);
    }

    static String sceneId(CampusWorld.Building building) {
        return slug(building.name) + (building.name.equals("Faculty Residence Quad")
                ? building.legacyShape.getBounds2D().getMinX() < 180 ? "-west" : "-north" : "");
    }

    static String doorId(CampusDoors.Door door) {
        return sceneId(door.building()) + "-" + door.side().name().toLowerCase(Locale.ROOT)
                + "-" + Integer.toUnsignedString(door.label().hashCode(),36);
    }

    static SchoolResources.Entry resource(String id) {
        String key = id.startsWith("resource:") ? id.substring(9) : id;
        return SchoolResources.all().stream().filter(e -> e.id().equals(key)).findFirst().orElse(null);
    }

    private static String slug(String text) {
        return text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
    }

    private static String aliases(String name) {
        return switch (name) {
            case "Library" -> "LIB 图书馆";
            case "Academic Building" -> "AB 学术楼";
            case "Innovation Building" -> "IB 创新楼";
            case "Community Center E" -> "CCTE 社区中心东楼";
            case "Community Center W" -> "CCTW 社区中心西楼";
            case "South Gate" -> "南门 杜克大道";
            case "North Gate" -> "北门 传是路";
            case "West Gate" -> "西门 武汉大学路";
            case "Duke Kunshan Square" -> "昆杜广场 地标塔";
            default -> name;
        };
    }
}
