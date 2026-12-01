import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.image.BufferedImage;

import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

public class CampusWorld {

    // =========================================================
    // World dimensions
    // =========================================================

    static final int LEGACY_COLS = 77;
    public static final int WIDTH = 2190;
    public static final int HEIGHT = 1410;

    public static final int TILE = 24;

    private static final double ACADEMIC_AVENUE_Y = 700;
    private static final Line2D ACADEMIC_AVENUE_LAWN_SECTION =
            new Line2D.Double(987, ACADEMIC_AVENUE_Y, 1219, ACADEMIC_AVENUE_Y);

    private static final Shape CONFERENCE_CENTER_PASSAGE = rect(320, 641, 96, 10);
    private static final Shape ACADEMIC_PASSAGE_ROUTE = rect(638, 641, 180, 10);
    private static final Rectangle2D LAKE_VIEWING_DECK = rect(432,535,83,63);

    private static final List<Shape> BOARDWALK_ENTRANCES = List.of(
            rect(407, 639, 10, 14),
            rect(637, 639, 7, 14),
            rect(466, 511, 14, 6),
            rect(466, 650, 14, 6)
    );

    private static final double WATER_PAVILION_X = 473;
    private static final double WATER_PAVILION_Y = 672;

    private static final Shape WATER_PAVILION_ROOF = polygon(
            -27, -12, -17, -18, 17, -18, 27, -12,
            27, 12, 17, 18, -17, 18, -27, 12
    );

    private static final Shape SOCCER_FIELD_GROUND = new RoundRectangle2D.Double(
            1475, 219, 174, 347, 174, 174);
    // Two existing corner lamp heads project white beams across the playing surface.
    private static final double[][] SOCCER_FLOODLIGHTS = {
            {1468, 280.9, 1580, 426},
            {1657, 505.9, 1540, 360}
    };
    private static final int FLOODLIGHT_REACH = 250;
    private static final int FLOODLIGHT_HALF_WIDTH = 76;
    private static final int FLOODLIGHT_RESOLUTION = 3;
    private static final BufferedImage SOCCER_FLOODLIGHT_BEAM = soccerFloodlightBeam();

    private static final double LANDMARK_TOWER_X = CampusMapDetails.TOWER_X;
    private static final double LANDMARK_TOWER_Y = CampusMapDetails.TOWER_Y;
    private static final Shape LANDMARK_TOWER_METAL = landmarkTowerMetal();
    // DKU documents the tower's height. Use its drawn height to calibrate every human sprite.
    private static final double LANDMARK_TOWER_HEIGHT_METERS = 28.24;
    private static final double REFERENCE_PERSON_HEIGHT_METERS = 1.70;
    public static final double CHARACTER_SCALE = LANDMARK_TOWER_METAL.getBounds2D().getHeight()
            / LANDMARK_TOWER_HEIGHT_METERS * REFERENCE_PERSON_HEIGHT_METERS
            / CharacterArt.STANDING_HEIGHT;
    private static final Shape LANDMARK_TOWER_OCCLUSION = AffineTransform
            .getTranslateInstance(LANDMARK_TOWER_X, LANDMARK_TOWER_Y)
            .createTransformedShape(LANDMARK_TOWER_METAL);
    private static final Color[] TOWER_LIGHT_COLORS = {
            new Color(96, 230, 244), new Color(111, 147, 255),
            new Color(181, 131, 255), new Color(248, 140, 186),
            new Color(255, 201, 117), new Color(116, 231, 171)
    };

    private static final double DELIVERY_LOCKER_X = 1187;
    private static final double DELIVERY_LOCKER_Y = 226;

    private static final double OBSERVATORY_X = 310;
    private static final double OBSERVATORY_Y = 966;
    private static final String OBSERVATORY_NAME = "Duke Kunshan Observatory";
    private static final Shape OBSERVATORY_WALL = observatoryWall();
    private static final Shape OBSERVATORY_DOME = observatoryDome();
    private static final Shape OBSERVATORY_PLATFORM = new Ellipse2D.Double(-19, -4, 38, 13);
    private static final Shape OBSERVATORY_OCCLUSION = observatoryOcclusion();
    private static final Shape OBSERVATORY_FOOTPRINT = new Ellipse2D.Double(
            OBSERVATORY_X - 18, OBSERVATORY_Y - 7, 36, 16);
    private static final Shape OBSERVATORY_CLEARING = new Ellipse2D.Double(
            OBSERVATORY_X - 33, OBSERVATORY_Y - 37, 66, 65);
    private static final Shape OBSERVATORY_APRON = new Ellipse2D.Double(
            OBSERVATORY_X - 22, OBSERVATORY_Y - 9, 44, 25);

    public static final int COLS =
            (WIDTH + TILE - 1) / TILE;

    public static final int ROWS =
            (HEIGHT + TILE - 1) / TILE;

    // =========================================================
    // Public world data
    // =========================================================

    public final List<Building> buildings = new ArrayList<>();
    public final List<Place> places = new ArrayList<>();
    public final List<Facility> facilities = new ArrayList<>();
    private final List<Facility> facilitiesByDepth;
    public final List<NPC> npcs = new ArrayList<>();
    public final List<CampusCat> cats = new ArrayList<>();
    final List<ClubRepresentative> clubRepresentatives;
    final List<CampusDoors.Door> doors;

    public final boolean[][] explored =
            new boolean[COLS][ROWS];

    // =========================================================
    // Internal map data
    // =========================================================

    private final List<Shape> solids = new ArrayList<>();
    private final Area playable;
    private final Area perimeterFence;
    private final List<CampusRail> perimeterRails;

    private final List<Shape> roads = new ArrayList<>();
    private final List<Shape> motorRoads = new ArrayList<>();

    // Cache road surfaces to avoid recalculating strokes when placing trees.
    private final List<Shape> roadSurfaces = new ArrayList<>();

    private final List<Shape> bridges = new ArrayList<>();

    private final Area lake = new Area();
    private final Area lawns = new Area();
    private final List<ResidenceCourtyard> residenceCourtyards = new ArrayList<>();
    private final Area conferencePassage = new Area();
    private final Area academicPassage = new Area();
    private final List<Point2D.Double> boardwalkLights = new ArrayList<>();
    private final Area boardwalkLightingClip = new Area();

    private final List<Point2D.Double> lamps =
            new ArrayList<>();

    private final Area water = new Area();

    private final Shape campus;


    // =========================================================
    // Data types
    // =========================================================

    public static class Building {

        public final String name;
        public final Shape shape;
        public final Color color;

        public Building(
                String name,
                Shape shape,
                Color color
        ) {
            this.name = name;
            this.shape = shape;
            this.color = color;
        }
    }

    public static class Place {

        public final String name;
        public final String description;
        public final String displayTitle;
        public final String imagePath;
        final List<String> imagePaths;
        final boolean promotionalImages;

        public final double x;
        public final double y;

        public boolean discovered;
        private final List<Shape> interactionAreas = new ArrayList<>();
        private final List<Line2D.Double> interactionEdges = new ArrayList<>();

        private void addInteractionArea(Shape shape) {
            interactionAreas.add(shape);
            PathIterator outline = shape.getPathIterator(null, 0.1);
            double[] point = new double[6];
            double startX = 0, startY = 0, previousX = 0, previousY = 0;
            while (!outline.isDone()) {
                int kind = outline.currentSegment(point);
                if (kind == PathIterator.SEG_MOVETO) {
                    startX = previousX = point[0];
                    startY = previousY = point[1];
                } else if (kind == PathIterator.SEG_LINETO || kind == PathIterator.SEG_CLOSE) {
                    double nextX = kind == PathIterator.SEG_CLOSE ? startX : point[0];
                    double nextY = kind == PathIterator.SEG_CLOSE ? startY : point[1];
                    interactionEdges.add(new Line2D.Double(previousX, previousY, nextX, nextY));
                    previousX = nextX;
                    previousY = nextY;
                }
                outline.next();
            }
        }

        /** Distance from the player's feet to this place's real footprint or its marker. */
        public double interactionDistance(double playerX, double playerY) {
            if (!Double.isFinite(playerX) || !Double.isFinite(playerY)) return Double.POSITIVE_INFINITY;
            for (Shape area : interactionAreas) {
                if (area.contains(playerX, playerY)) return 0;
            }
            double squared = Point2D.distanceSq(playerX, playerY, x, y);
            for (Line2D.Double edge : interactionEdges) {
                squared = Math.min(squared, edge.ptSegDistSq(playerX, playerY));
            }
            return Math.sqrt(squared);
        }

        public Place(
                String name,
                String description,
                double x,
                double y
        ) {
            this(name, description, x, y, name, null);
        }

        public Place(String name, String description, double x, double y,
                     String displayTitle, String imagePath) {
            this(name, description, x, y, displayTitle,
                    imagePath == null ? List.of() : List.of(imagePath), false);
        }

        Place(String name, String description, double x, double y,
              String displayTitle, List<String> imagePaths, boolean promotionalImages) {
            this.name = name;
            this.description = description;
            this.displayTitle = displayTitle;
            this.imagePaths = List.copyOf(imagePaths);
            this.imagePath = imagePaths.isEmpty() ? null : imagePaths.get(0);
            this.promotionalImages = promotionalImages;
            this.x = x;
            this.y = y;
        }
    }

    public static class Facility {

        public final String type;

        public final double x;
        public final double y;
        public final double angle;

        public Facility(
                String type,
                double x,
                double y,
                double angle
        ) {
            this.type = type;
            this.x = x;
            this.y = y;
            this.angle = angle;
        }
    }

    private static class ResidenceCourtyard {
        final Rectangle2D bounds;
        final Area floor;
        final Color color;
        boolean revealed;
        double fade;

        ResidenceCourtyard(Rectangle2D bounds, Area floor, Color color) {
            this.bounds = bounds;
            this.floor = floor;
            this.color = color;
        }
    }

    // =========================================================
    // Initialization
    // =========================================================

    public CampusWorld() {
        /*
         * Campus boundary:
         * Shared by the perimeter wall, movement, ground rendering, and exploration.
         */
        campus = polygon(
                120, 375,
                240, 348,
                380, 300,
                460, 278,
                560, 285,
                645, 262,
                780, 241,
                900, 230,
                980, 210,
                1130, 185,
                1280, 170,
                1440, 150,
                1600, 150,
                1700, 165,
                1760, 185,
                1760, 730,
                1740, 860,
                1720, 990,
                1720, 1040,
                1600, 1044,
                1535, 1076,
                1460, 1084,
                1380, 1067,
                1265, 1043,
                1160, 1051,
                1040, 1074,
                945, 1064,
                805, 1076,
                675, 1102,
                565, 1097,
                480, 1103,
                405, 1134,
                370, 1158,
                220, 1172,
                211, 1082,
                184, 961,
                159, 848,
                138, 732,
                136, 520,
                130, 447
        );

        playable = CampusPerimeter.playable(campus);
        perimeterFence = CampusPerimeter.fence(campus);
        perimeterRails = CampusPerimeter.rails(campus,perimeterFence);
        solids.add(perimeterFence);

        buildTerrain();
        buildBuildings();
        alignLakeShore();
        buildLawns();
        buildResidenceCourtyards();
        buildBoardwalkLights();
        buildPlaces();
        buildLandmarks();
        bindPlaceInteractionAreas();

        /*
         * Create NPCs before facilities
         * to prevent trees and other objects from overlapping them.
         */
        CampusFurnishings.addSolids(solids);
        buildNPCs();
        buildFacilities();
        facilitiesByDepth = facilities.stream().sorted(Comparator.comparingDouble(item -> item.y)).toList();
        buildCats();
        Shape pavilion = AffineTransform.getTranslateInstance(WATER_PAVILION_X, WATER_PAVILION_Y)
                .createTransformedShape(WATER_PAVILION_ROOF);
        doors = CampusDoors.build(this, new Building("Water Pavilion", pavilion, new Color(156, 114, 85)));
        clubRepresentatives = buildClubRepresentatives();
    }

    List<String> applyContent(CampusContent content) {
        List<String> invalid = new ArrayList<>();
        for (NPC npc : npcs) {
            CampusContent.Edit edit = content.edit(CampusContent.npc(npc.id));
            if (edit == null) continue;
            boolean move = edit.position() == null || canPlaceActor(edit.position(), npc.collisionShape()) && !blocksSpawn(edit.position(), content);
            if (!move) invalid.add(npc.name);
            npc.applyContent(edit, move);
        }
        for (ClubRepresentative rep : clubRepresentatives) {
            CampusContent.Edit edit = content.edit(CampusContent.club(rep.profile.id()));
            if (edit == null) continue;
            boolean move = edit.position() == null || canPlaceActor(edit.position(), rep.collision) && !blocksSpawn(edit.position(), content);
            if (!move) invalid.add(rep.profile.name());
            rep.applyContent(edit, move);
        }
        return invalid;
    }

    private static boolean blocksSpawn(CampusContent.Position target, CampusContent content) {
        var player = content.edit(CampusContent.PLAYER_ID);
        var custom = player == null ? null : player.position();
        return Point2D.distance(target.x(), target.y(), Player.SPAWN_X, Player.SPAWN_Y) < 5
                || (custom != null && Point2D.distance(target.x(), target.y(), custom.x(), custom.y()) < 5);
    }

    boolean canPlaceActor(CampusContent.Position pos, Shape previous) {
        if (blocked(pos.x(), pos.y(), 2.4, previous)) return false;
        for (CampusDoors.Door door : doors) {
            if (Point2D.distance(pos.x(), pos.y(), door.outsideX(), door.outsideY()) < 7) return false;
        }
        for (var gate : CampusPerimeter.GATES) {
            if (Point2D.distance(pos.x(), pos.y(), gate.x(), gate.y()) < 8) return false;
        }
        return true;
    }

    private List<ClubRepresentative> buildClubRepresentatives() {
        List<ClubRepresentative> representatives = new ArrayList<>();
        ClubStands stands = new ClubStands(roads, LAKE_VIEWING_DECK);
        for (var profile : ClubRepresentative.loadProfiles()) {
            String anchorName = ClubRepresentative.CCTE_ENTRANCE.equals(profile.location()) ? "Community Center E" : profile.location();
            Place anchor = places.stream().filter(place -> place.name.equals(anchorName)).findFirst()
                    .orElseThrow(() -> new IllegalStateException("Unknown club location: " + anchorName));
            Point2D.Double position = findClubStand(stands, anchor, representatives);
            var representative = new ClubRepresentative(profile, position.x, position.y);
            representatives.add(representative);
            solids.add(representative.collision);
        }
        return List.copyOf(representatives);
    }

    private Point2D.Double findClubStand(ClubStands stands, Place anchor, List<ClubRepresentative> placed) {
        for (Point2D.Double point : stands.around(anchor.x, anchor.y)) {
            if (blocked(point.x, point.y, 4) || point.distance(Player.SPAWN_X, Player.SPAWN_Y) < 20) continue;
            // A stand and its visitors fit on the platform, but would pinch the narrow approach bridge.
            if (bridges.stream().anyMatch(deck -> deck.contains(point))
                    && water.intersects(point.x-6, point.y-6, 12, 12)) continue;
            if (doors.stream().anyMatch(door -> point.distance(door.outsideX(), door.outsideY()) < 10)) continue;
            if (placed.stream().anyMatch(rep -> point.distance(rep.x, rep.y) < ClubStands.SPACING)) continue;
            if (places.stream().anyMatch(place -> point.distance(place.x, place.y + 9) < 12)) continue;
            if (npcs.stream().anyMatch(npc -> npc.distanceToRoute(point.x, point.y) < 14)) continue;
            if (cats.stream().anyMatch(cat -> point.distance(cat.x, cat.y) < 11)) continue;
            if (!hasClubApproach(point)) continue;
            return point;
        }
        throw new IllegalStateException("No walkable roadside stand near " + anchor.name);
    }

    private boolean hasClubApproach(Point2D.Double point) {
        for (int i = 0; i < 8; i++) {
            double angle = i * Math.PI / 4;
            double x = point.x + 9 * Math.cos(angle);
            double y = point.y + 9 * Math.sin(angle);
            if (!blocked(x, y, Player.RADIUS) && clearInteractionApproach(x, y, point.x, point.y, null)) {
                return true;
            }
        }
        return false;
    }

    ClubRepresentative nearestClubRepresentative(double x, double y, double range) {
        ClubRepresentative nearest = null;
        double bestDistance = range * range;
        for (ClubRepresentative representative : clubRepresentatives) {
            double distance = Point2D.distanceSq(x, y, representative.x, representative.y);
            if (distance > bestDistance || (nearest != null && distance == bestDistance)) continue;
            if (clearInteractionApproach(x, y, representative.x, representative.y, representative.collision)) {
                nearest = representative;
                bestDistance = distance;
            }
        }
        return nearest;
    }

    // =========================================================
    // Terrain: lakes, bridges, and roads
    // =========================================================

    private void buildTerrain() {
        // Lake in the central-west area
        lake.add(new Area(polygon(
                319, 503,
                641, 503,
                641, 674,
                594, 767,
                594, 860,
                549, 860,
                549, 795,
                431, 795,
                409, 674,
                386, 575,
                319, 575
        )));

        // Western waterways
        water.add(new Area(polygon(
                151, 577,
                174, 581,
                185, 652,
                212, 723,
                237, 885,
                259, 1020,
                313, 1138,
                285, 1150,
                254, 1143,
                224, 1045,
                204, 904,
                182, 763,
                162, 656
        )));

        // Bridges and platforms over the lake
        // Start at the lake edge, leaving the northern white walkway uncovered.
        bridges.add(rect(468, 513, 10, 177));
        bridges.add(LAKE_VIEWING_DECK);
        bridges.add(rect(WATER_PAVILION_X - 27, WATER_PAVILION_Y - 18, 54, 36));
        // A short return deck joins the modeled west threshold to the existing approach.
        Area pavilionReturn = new Area(rect(431, 643, 40, 14));
        pavilionReturn.add(new Area(rect(431, 651, 16, 31)));
        bridges.add(pavilionReturn);

        // Cross just below the Academic Building's short western wing.
        bridges.add(new Area(rect(408, 641, 234, 10)));

        // This shared area is completed after the neighboring buildings are constructed.
        solids.add(water);

        // Block the pavilion's full footprint while keeping its approach boardwalk open.
        solids.add(AffineTransform.getTranslateInstance(WATER_PAVILION_X, WATER_PAVILION_Y)
                .createTransformedShape(WATER_PAVILION_ROOF));
        TennisCourt.addObstacles(solids);
        SurveyWalks.addDeckRails(solids);

        // Western and southwestern roads
        addRoad(
                140, 700,
                188, 687,
                255, 670,
                302, 665,
                351, 691,
                405, 1040
        );

        addRoad(
                320, 378,
                319, 520,
                370, 867,
                411, 1050,
                540, 1029,
                994, 1029,
                1070, 1009,
                1390, 1009,
                1470, 1030,
                1688, 1030
        );

        // Main east-west walkway
        addRoad(
                180, 503,
                806, 503,
                1689, 570
        );

        // Main north-south walkway
        addRoad(
                290, 368,
                810, 368,
                810, 1027
        );

        addRoad(833, 259, 833, 1014);
        addRoad(987, 245, 984, 1020);
        addRoad(1219, 231, 1219, 1027);
        addRoad(1460, 227, 1460, 1016);
        addRoad(1693, 226, 1693, 1020);

        // Local roads
        addRoad(833, 402, 1453, 402);
        addRoad(833, 566, 1690, 566);
        addRoad(816, ACADEMIC_AVENUE_Y, 1690, ACADEMIC_AVENUE_Y);
        // Both sides of the civic square connect to the Campus Loop; the lawn has no through road.
        addRoad(806, 869, 1219, 869);
        addRoad(1320, 869, 1689, 869);
        addRoad(385, 875, 809, 875);

        // Lakeside roads
        addRoad(638, 646, 638, 704);

        // Southeastern area
        addRoad(1320, 700, 1320, 1028);

        // Survey-map connections along the north boundary and around the faculty residence bend.
        motorRoads.add(addRoad(183, 503, 155, 459, 159, 422, 193, 383, 230, 368, 290, 368));
        motorRoads.add(path(290, 368, 810, 368));
        motorRoads.add(addRoad(810, 368, 809, 300, 987, 246, 1200, 216, 1460, 194, 1693, 194, 1693, 226));
        motorRoads.add(path(140,700,188,687,255,670,302,665,351,691));

        addRoad(
                1452, 863,
                1636, 863,
                1636, 1015
        );

        // Access path to the courtyards west of the athletic field
        addRoad(1219, 303, 1278, 303);
        addRoad(1219, 470, 1283, 470);

        // Access path to the south entrance of the Sports Complex
        addRoad(1518, 700, 1518, 665);

        // Walkway in front of the Innovation Building
        addRoad(448, 1018, 764, 1018);
    }

    private Shape addRoad(double... points) {
        Shape road = path(points);

        roads.add(road);

        Shape surface = new BasicStroke(
                20f,
                BasicStroke.CAP_ROUND,
                BasicStroke.JOIN_ROUND
        ).createStrokedShape(road);

        roadSurfaces.add(surface);
        return road;
    }

    private void alignLakeShore() {
        // The lake shares the actual walkway and building outlines rather than guessed corners.
        for (Shape surface : roadSurfaces) {
            lake.subtract(new Area(surface));
        }
        BasicStroke quay = new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        for (Building building : buildings) {
            if ("Conference Center".equals(building.name) || "Academic Building".equals(building.name)) {
                Area shoreline = new Area(building.shape);
                if ("Academic Building".equals(building.name)) shoreline.add(new Area(academicPassage));
                if ("Conference Center".equals(building.name)) shoreline.add(new Area(conferencePassage));
                lake.subtract(shoreline);
                lake.subtract(new Area(quay.createStrokedShape(shoreline)));
            }
        }
        water.add(new Area(lake));
        for (Rectangle2D basin : CampusCourts.BASINS) water.add(new Area(basin));
        // Paved roads cross the western canal continuously in both drawing and collision.
        for (Shape surface : roadSurfaces) {
            water.subtract(new Area(surface));
        }
        // Both drawing and collision leave the bridge decks clear of water.
        for (Shape bridge : bridges) {
            water.subtract(new Area(bridge));
        }
    }

    private void buildLawns() {
        // Two open blocks east of the Academic Building and the landmark square.
        lawns.add(new Area(rect(833, 566, 151, 134)));
        lawns.add(new Area(rect(833, 700, 151, 169)));
        lawns.add(new Area(OBSERVATORY_CLEARING));
        lawns.intersect(new Area(campus));

        // Match the existing path shoulders and leave a narrow apron beside buildings.
        for (Shape surface : roadSurfaces) {
            lawns.subtract(new Area(surface));
        }
        BasicStroke apron = new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        for (Building building : buildings) {
            lawns.subtract(new Area(building.shape));
            lawns.subtract(new Area(apron.createStrokedShape(building.shape)));
        }
        lawns.subtract(new Area(OBSERVATORY_APRON));
        lawns.subtract(water);
    }

    private void buildBoardwalkLights() {
        Area deck = new Area();
        for (Shape bridge : bridges) {
            deck.add(new Area(bridge));
        }
        Shape pavilion = AffineTransform.getTranslateInstance(WATER_PAVILION_X, WATER_PAVILION_Y)
                .createTransformedShape(WATER_PAVILION_ROOF);
        // Keep ground lights on the connected boardwalk, clear of the pavilion corners.
        deck.subtract(new Area(rect(WATER_PAVILION_X - 27, WATER_PAVILION_Y - 18, 54, 36)));

        // Sample the inset perimeter for separate lights, leaving every entrance open.
        Area inset = new Area(deck);
        inset.subtract(new Area(new BasicStroke(
                1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND
        ).createStrokedShape(deck)));
        PathIterator perimeter = inset.getPathIterator(null, 0.2);
        double[] point = new double[6];
        double startX = 0, startY = 0, previousX = 0, previousY = 0;
        while (!perimeter.isDone()) {
            int segment = perimeter.currentSegment(point);
            if (segment == PathIterator.SEG_MOVETO) {
                startX = previousX = point[0];
                startY = previousY = point[1];
            } else if (segment == PathIterator.SEG_LINETO || segment == PathIterator.SEG_CLOSE) {
                double x = segment == PathIterator.SEG_CLOSE ? startX : point[0];
                double y = segment == PathIterator.SEG_CLOSE ? startY : point[1];
                addBoardwalkLights(previousX, previousY, x, y);
                previousX = x;
                previousY = y;
            }
            perimeter.next();
        }

        boardwalkLightingClip.add(new Area(deck));
        boardwalkLightingClip.add(new Area(new BasicStroke(
                7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND
        ).createStrokedShape(deck)));
        for (Building building : buildings) {
            boardwalkLightingClip.subtract(new Area(building.shape));
        }
        boardwalkLightingClip.subtract(new Area(conferencePassage));
        boardwalkLightingClip.subtract(new Area(academicPassage));
        boardwalkLightingClip.subtract(new Area(pavilion));
        for (Shape entrance : BOARDWALK_ENTRANCES) {
            boardwalkLightingClip.subtract(new Area(entrance));
        }
    }

    private void addBoardwalkLights(double x1, double y1, double x2, double y2) {
        double length = Point2D.distance(x1, y1, x2, y2);
        for (double distance = 4.5; distance < length; distance += 9) {
            double x = x1 + (x2 - x1) * distance / length;
            double y = y1 + (y2 - y1) * distance / length;
            if (BOARDWALK_ENTRANCES.stream().anyMatch(entrance -> entrance.contains(x, y))) continue;
            if (boardwalkLights.stream().anyMatch(light -> light.distance(x, y) < 6)) continue;
            boardwalkLights.add(new Point2D.Double(x, y));
        }
    }

    // =========================================================
    // Buildings
    // =========================================================

    private void buildBuildings() {
        Color academic = new Color(164, 162, 198);
        Color publicBuilding = new Color(224, 177, 78);
        Color residence = new Color(190, 207, 121);

        // -----------------------------------------------------
        // 1. Conference Center
        // -----------------------------------------------------

        Area conferenceCenter = new Area(footprint(
                        251, 577, 273, 273,

                        0, 0,
                        50, 0,
                        54, 19,
                        58, 19,
                        60, 35,
                        64, 35,
                        68, 81,
                        100, 81,
                        100, 100,
                        65, 100,
                        64, 94,
                        48, 94,
                        38, 31,
                        32, 31,
                        31, 20,
                        0, 20
                ));
        conferencePassage.add(new Area(conferenceCenter));
        conferencePassage.intersect(new Area(CONFERENCE_CENTER_PASSAGE));
        conferenceCenter.subtract(new Area(CONFERENCE_CENTER_PASSAGE));
        // The wooden deck meets the exterior wall; the building contains its own passage floor.
        for (int i = 0; i < bridges.size(); i++) {
            Area deck = new Area(bridges.get(i));
            deck.subtract(new Area(conferencePassage));
            bridges.set(i, deck);
        }

        addBuilding(
                "Conference Center",
                conferenceCenter,

                publicBuilding,
                301, 642,

                """
                **More than a meeting place: a welcome for visiting guests.**

                The Conference Center brings together academic conferences, university events, meetings, and executive education. Its facilities include an auditorium seating **up to 300 people**, a ballroom, meeting rooms, dining spaces, and a lakeside gym.

                **Staying on campus**
                With **more than 200 guest rooms**, the center also welcomes visiting scholars, conference participants, families, and other guests. Contact the reservations team to ask about availability, applicable rates, and any student-related offers.

                **Phone:** 0512-3669-6688
                **Email:** [reservations@dukekunshan.edu.cn](mailto:reservations@dukekunshan.edu.cn)

                **Did You Know?**
                The ballroom can be divided into two separate spaces, allowing the center to host events of different sizes.

                [Facilities and reservations](https://www.dukekunshan.edu.cn/conference-center/)
                """,
                "CONFERENCE CENTER (CC)",
                "images/conference-center.png"
        );

        // -----------------------------------------------------
        // 2. Academic Building
        // -----------------------------------------------------

        Area academicFootprint = new Area(footprint(
                        565, 545, 212, 258,

                        15, 0,
                        83, 0,
                        83, 9,
                        100, 9,
                        97, 26,
                        94, 43,
                        94, 100,
                        55, 100,
                        55, 49,
                        42, 49,
                        42, 36,
                        0, 36,
                        0, 14,
                        15, 14
                ));
        academicPassage.add(new Area(academicFootprint));
        academicPassage.intersect(new Area(ACADEMIC_PASSAGE_ROUTE));
        academicFootprint.subtract(new Area(ACADEMIC_PASSAGE_ROUTE));

        addBuilding(
                "Academic Building",
                academicFootprint,

                academic,
                637, 685,

                """
                **A place to learn, find support, and discover art.**

                Part of DKU's original Phase 1 campus, the Academic Building contains classrooms and faculty offices. It also houses the **Language and Culture Center (LCC)**, which supports language learning and intercultural communication.

                **Writing & Language Studio — AB 2101**
                WLS coaches help with academic writing, language learning, and communication skills. You can bring an early idea, a draft, or a piece you are revising. Check the appointment listing for your coach's meeting location.

                [Coaching and appointment information](https://lcc.dukekunshan.edu.cn/writing-coaching/)
                **Email:** [DKU_WLS@dukekunshan.edu.cn](mailto:DKU_WLS@dukekunshan.edu.cn)

                **Did You Know? 🎨**
                Artworks have been donated to DKU since its early years. On the first floor, **The Life of Blooming** incorporates the university's blue and green colors and its commitment to knowledge in the service of society.

                [Explore the Academic Building's art](https://news.dukekunshan.edu.cn/campus-news/discovering-masterpieces-inside-dkus-academic-building/)
                """,
                "ACADEMIC BUILDING (AB)",
                "images/academic-building.png"
        );

        // -----------------------------------------------------
        // 3. Innovation Building
        // -----------------------------------------------------

        addBuilding(
                "Innovation Building",

                footprint(
                        424, 897, 361, 102,

                        0, 0,
                        21, 0,
                        21, 19,
                        31, 19,
                        31, 9,
                        100, 9,
                        100, 88,
                        46, 88,
                        46, 100,
                        0, 100
                ),

                academic,
                601, 1018,

                """
                **Where ideas become experiments and working prototypes.**

                The Innovation Building brings together classrooms, laboratories, faculty offices, and student project spaces. It is also home to part of DKU's **Innovation Hub**, which supports practical, experimental learning.

                **Digital Studio — IB 2049**
                The studio supports projects involving 3D modeling, game engines, AR/VR, motion capture, generative AI, and software or website development. Consult the Hub's current reservation guidance before using its workspaces.

                **Did You Know?**
                The Innovation Hub extends into the Library, with additional spaces for fabrication and prototyping. Workshops and project support help students develop ideas through hands-on practice.

                [Explore the Innovation Hub](https://ine.dukekunshan.edu.cn/innovation-lab/overview/)
                """,
                "INNOVATION BUILDING (IB)",
                "images/innovation-building.png"
        );

        // -----------------------------------------------------
        // 4. WHU-DUKE Research Institute
        // -----------------------------------------------------

        addBuilding(
                "WHU-DUKE Research Institute",
                irregularSouthCourtyard(),

                academic,
                918, 1014,

                """
                **Research grows through collaboration.**

                The WHU-Duke Research Institute brings together classrooms, faculty offices, laboratories, and meeting rooms. These spaces support teaching, seminars, research discussions, and collaboration across disciplines.

                **A shared academic platform**
                Inaugurated in **November 2014**, the institute reflects the partnership between **Wuhan University and Duke University**. It connects researchers and students from the partner universities and other institutions through joint academic work.

                [About the WHU-Duke Research Institute](https://www.dukekunshan.edu.cn/whu-duke-research-institute-at-duke-kunshan-university/)
                """,
                "WHU-DUKE RESEARCH INSTITUTE (WDR)",
                "images/whu-duke-research-institute.png"
        );

        // -----------------------------------------------------
        // 5. Library
        // -----------------------------------------------------

        addBuilding(
                "Library",

                footprint(
                        993, 735, 179, 79,

                        0, 0,
                        98, 0,
                        98, 5,
                        100, 5,
                        100, 96,
                        10, 96,
                        10, 100,
                        0, 100
                ),

                academic,
                1080, 831,

                """
                **More than a place for books.**

                DKU Library brings together spaces for study, research, collaboration, and creative exploration. Check the [official library hours](https://library.dukekunshan.edu.cn/locations-hours/) for regular hours and exceptions.

                **📚 Borrowing Books**
                Use your **DKU Card** to borrow materials. Undergraduate and graduate students can normally borrow regular books for **eight weeks**, with renewals subject to Library policy. The Information Desk also lends laptops, calculators, projectors, chargers, and other equipment.

                **🎮 Game Studio**
                Explore game development, VR, AI, and interactive experiences in the **Game Studio**. Its high-performance computers, gaming equipment, curated games, and tools such as **Unity, Unreal Engine, and Godot** support creative projects by students and faculty. [Reserve a session before visiting](https://library.dukekunshan.edu.cn/game-studio/).

                **🛠️ Innovation Hub**
                Check the Innovation Hub’s booking page for its **Co-Work & Prototyping** location (**LIB 1030**) and equipment services. Some activities require reservations, safety training, and staff supervision. [Explore Innovation Hub](https://ine.dukekunshan.edu.cn/innovation-lab/overview/).

                **Did You Know? 💡**
                The Library also hosts exhibitions and workshops—come for a book, and you might leave with an idea for your next project!

                [DKU Library website](https://library.dukekunshan.edu.cn/)
                """,
                "LIBRARY (LIB)",
                "images/library.png"
        );

        // -----------------------------------------------------
        // 6. Service Building I
        // -----------------------------------------------------

        addBuildingStructure(
                "Service Building I",

                footprint(
                        621, 266, 171, 74,

                        0, 35,
                        65, 35,
                        65, 0,
                        96, 0,
                        96, 44,
                        100, 44,
                        100, 100,
                        0, 100
                ),

                publicBuilding
        );

        places.add(new Place(
                "Service Building",
                """
                **Supporting the work behind everyday campus life.**

                The Service Buildings provide office space supporting university operations.

                **Did You Know?**
                In **2016**, DKU's original Service Building, Student Residence, and Faculty Residence received **LEED Silver certification**, recognizing their sustainable design. This distinction refers to these Phase 1 buildings.

                [DKU's original campus and sustainable design](https://news.dukekunshan.edu.cn/campus-news/duke-kunshan-campus-buildings-certified-leed/)
                """,
                825, 354,
                "SERVICE BUILDING",
                null
        ));

        // -----------------------------------------------------
        // 7. Service Building II
        // -----------------------------------------------------

        addBuildingStructure(
                "Service Building II",

                footprint(
                        858, 278, 117, 76,

                        64, 0,
                        100, 0,
                        100, 100,
                        0, 100,
                        0, 32,
                        64, 32
                ),

                publicBuilding
        );

        // -----------------------------------------------------
        // 8. Faculty Residence Quad
        // -----------------------------------------------------

        addBuildingStructure(
                "Faculty Residence Quad",
                smallWestResidence(),
                residence
        );

        // -----------------------------------------------------
        // 9. Residence Hall
        // -----------------------------------------------------

        addBuilding(
                "Residence Hall",
                longWestResidence(),

                residence,
                475, 445,

                """
                **Graduate student housing beside the original campus ponds.**

                The Residence Hall is part of DKU's original campus housing. DKU's **2023 housing guide** describes it as accommodation for graduate students, with space for **up to around 175 residents**, depending on how rooms are used.

                The guide describes suites shared by four students, with two bathrooms. Current room assignments and availability are managed by Residence Life.
                """,
                "RESIDENCE HALL",
                "images/residence-hall.png"
        );

        // -----------------------------------------------------
        // 10. Faculty Residence Quad: north wing
        // -----------------------------------------------------

        addBuilding(
                "Faculty Residence Quad",

                footprint(
                        193, 378, 50, 28,

                        0, 0,
                        96, 0,
                        100, 8,
                        100, 100,
                        0, 100
                ),

                residence,
                250, 389,

                """
                **A residential corner of DKU's original campus.**

                The Faculty Residence Quad provides on-campus housing for DKU faculty and their families, keeping home close to the university's teaching and academic spaces.

                """
        );

        // -----------------------------------------------------
        // 11. Graduate Student Center
        // -----------------------------------------------------

        addBuilding(
                "Graduate Student Center",

                footprint(
                        860, 509, 118, 43,

                        0, 0,
                        95, 0,
                        95, 20,
                        100, 20,
                        100, 44,
                        95, 44,
                        95, 100,
                        0, 100
                ),

                residence,
                916, 565,

                """
                **Apartment living connected to the campus community.**

                The Graduate Student Center offers apartment-style housing for graduate students.

                **Residence Life — Graduate Apartments, Suite 1110**
                The Residence Life Office supports students with housing and residential life. Contact the team for current assignments and availability.
                **Phone:** 0512-3665-7020
                **Email:** [residencelife@dukekunshan.edu.cn](mailto:residencelife@dukekunshan.edu.cn)

                [Housing applications and Residence Life](https://campus-life.dukekunshan.edu.cn/residence-life/room-assignments/)
                """,
                "GRADUATE STUDENT CENTER",
                "images/graduate-student-center.png"
        );

        // -----------------------------------------------------
        // 12. Undergraduate Student Residence Courtyard IV
        // -----------------------------------------------------

        addBuildingStructure(
                "Undergraduate Student Residence Courtyard IV",

                northWestResidence(
                        1013, 257, 184, 142
                ),

                residence
        );

        places.add(new Place(
                "Undergraduate Student Residence Courtyard",
                """
                **A place to live, learn, and find your community.**

                DKU's four undergraduate residential courtyards bring students together beyond the classroom. **Resident Assistants (RAs)** organize community activities and help residents settle in, connect with neighbors, and find support.

                **Shared Spaces & Quiet Hours**
                Residence halls provide shared kitchens, lounges, laundry facilities, and study spaces. Keep common areas tidy and respect others' rest. Regular quiet hours are **23:00–08:00 on Sunday–Thursday nights** and **01:00–10:00 on Saturday and Sunday mornings**. From the last day of classes until the session ends, quiet hours apply all day.

                **Need Help?**
                Contact Residence Life at **0512-3665-7020** or **residencelife@dukekunshan.edu.cn** for residential life questions. Contact **DKU Housing** or submit a request through the **DKU Services WeChat Official Account** for routine housing repairs; for urgent issues after hours, call **0512-3665-7110**.

                **Did You Know?**
                Each courtyard has its own community color: **I — green, II — red, III — orange, IV — blue**.

                [Residence Life information](https://campus-life.dukekunshan.edu.cn/residence-life/amenities-policies/)
                """,
                1219, 402,
                "UNDERGRADUATE STUDENT RESIDENCE COURTYARDS",
                "images/undergraduate-residences.png"
        ));

        // -----------------------------------------------------
        // 13. Undergraduate Student Residence Courtyard II
        // -----------------------------------------------------

        addBuildingStructure(
                "Undergraduate Student Residence Courtyard II",

                // Keep the eastern boundary clear of the upper tennis court at x = 1420.
                opposedCourtyard(1240, 241, 170, 135),
                residence
        );

        addBuildingStructure(
                "Undergraduate Student Residence Courtyard III",

                northWestResidence(
                        990, 421, 207, 132
                ),

                residence
        );

        // -----------------------------------------------------
        // 15. Undergraduate Student Residence Courtyard I
        // -----------------------------------------------------

        addBuildingStructure(
                "Undergraduate Student Residence Courtyard I",

                // Keep the eastern boundary clear of the lower tennis court at x = 1419.
                opposedCourtyard(1246, 409, 164, 135),
                residence
        );
        addBuilding(
                "Community Center W",

                footprint(
                        1008, 609, 180, 51,

                        0, 0,
                        86, 0,
                        86, 13,
                        93, 13,
                        93, 47,
                        100, 47,
                        100, 77,
                        88, 77,
                        88, 100,
                        0, 100
                ),

                publicBuilding,
                1088, 680,

                """
                **Meals, mail, and everyday campus connections.**

                Community Center West's **three-floor cafeteria** offers a range of cuisines and space to eat together.

                **Campus Mail Center — CCTW 1031, 1F**
                Student mail and parcels are handled here. There are also **24/7 intelligent parcel lockers** outside the Mail Center.

                **Did You Know?**
                The Community Center's east and west wings are connected by a bridge on the third floor.

                [Mail Center and campus amenities](https://campus-life.dukekunshan.edu.cn/residence-life/amenities-policies/)
                """,
                "COMMUNITY CENTER WEST (CCTW)",
                "images/community-center-west.png"
        );

        // -----------------------------------------------------
        // 17. Community Center E
        // -----------------------------------------------------

        addBuilding(
                "Community Center E",

                footprint(
                        1170, 587, 149, 74,

                        12, 0,
                        52, 0,
                        52, 11,
                        100, 11,
                        100, 100,
                        23, 100,
                        23, 85,
                        0, 85,
                        0, 58,
                        12, 58
                ),

                publicBuilding,
                1254, 681,

                """
                **One place to find many kinds of student support.**

                Community Center East brings together health and wellness services, international student support, career guidance, and other student offices.

                **🏥 Campus Clinic — E4200, 4F**
                The Campus Clinic provides basic medical care and helps students with hospital referrals when needed.
                **Phone:** 0512-3665-7228
                **Email:** [campushealth@dukekunshan.edu.cn](mailto:campushealth@dukekunshan.edu.cn)

                **💚 Counseling & Wellness Services (CAWS) — E4300, 4F**
                CAWS supports enrolled students through counseling, crisis support, and wellness programs. Contact the team to arrange an appointment.
                **Phone:** 0512-3665-7829
                **Email:** [caws@dukekunshan.edu.cn](mailto:caws@dukekunshan.edu.cn)

                **🚨 Need urgent help?**
                For urgent support on campus, including after-hours medical or mental-health concerns, call **0512-3665-7110**.

                **Did You Know? 🎓**
                International Student Services is in **E4111/E4121**, while Career Services is in **E1019**. You can find help with residence permits, internships, and planning your next step.

                [Student services and current contacts](https://campus-life.dukekunshan.edu.cn/international-student/life-and-community-overview-and-campus-resources/)
                [Campus Clinic](https://clinic.dukekunshan.edu.cn/)
                [Counseling appointments and hours](https://campus-life.dukekunshan.edu.cn/caps/caps-hours/)
                """,
                "COMMUNITY CENTER EAST (CCTE)",
                "images/community-center-east.png"
        );

        // -----------------------------------------------------
        // 18. Administration Building
        // -----------------------------------------------------

        addBuilding(
                "Administration Building",

                footprint(
                        1336, 731, 85, 121,

                        0, 0,
                        100, 0,
                        100, 100,
                        81, 100,
                        81, 95,
                        0, 95
                ),

                publicBuilding,
                1377, 867,

                """
                **The offices that help university life run smoothly.**

                The Administration Building houses offices supporting university operations and students' academic administration.

                **Useful places to know**
                The **Registrar's Office, Room 1107**, handles registration, transcripts, and enrollment verification. **Academic Services** is on the first floor, and financial aid offices are also based in the building.

                Need a particular service? Consult the university's office directory for the appropriate contact before visiting.

                [Office locations and contacts](https://campus-life.dukekunshan.edu.cn/international-student/life-and-community-overview-and-campus-resources/)
                """,
                "ADMINISTRATION BUILDING (ADB)",
                "images/administration-building.png"
        );

        // -----------------------------------------------------
        // 19. Visitor Center
        // -----------------------------------------------------

        addBuilding(
                "Visitor Center",

                rect(1335, 922, 98, 56),

                publicBuilding,
                1379, 991,

                """
                **A welcome to campus, with room for ideas and events.**

                The Visitor Center welcomes guests to DKU and provides adaptable spaces for displays, exhibitions, and university events. Its uses extend beyond a reception area, with both indoor and outdoor settings for campus activities.

                """,
                "VISITOR CENTER (VCT)",
                "images/visitor-center.png"
        );

        // -----------------------------------------------------
        // 20. Employee Center Courtyard II
        // -----------------------------------------------------

        addBuildingStructure(
                "Employee Center Courtyard II",

                steppedCourtyard(
                        1462, 739, 209, 108, false
                ),

                residence
        );

        places.add(new Place(
                "Employee Center Courtyard",
                """
                **A campus home for the people who teach and work here.**

                The Employee Center provides housing for DKU faculty and staff. Its two courtyard groups form a residential part of the expanded campus, close to academic buildings and everyday campus facilities.

                As you explore the surrounding paths, remember that these buildings are people's homes.

                """,
                1566, 870,
                "EMPLOYEE CENTER COURTYARD",
                null
        ));

        // -----------------------------------------------------
        // 21. Employee Center Courtyard I
        // -----------------------------------------------------

        addBuildingStructure(
                "Employee Center Courtyard I",

                steppedCourtyard(
                        1461, 893, 209, 112, true
                ),

                residence
        );

        // -----------------------------------------------------
        // 22. Sports Complex
        // -----------------------------------------------------

        addBuilding(
                "Sports Complex",

                footprint(
                        1364, 581, 318, 82,

                        0, 0,
                        100, 0,
                        100, 94,
                        59, 94,
                        59, 100,
                        42, 100,
                        42, 94,
                        0, 94
                ),

                new Color(134, 164, 185),
                1518, 681,

                """
                **Stay active, try something new, and find your team.**

                The Sports Complex offers a gym for strength and cardio training, an **eight-lane, 25-meter swimming pool**, an indoor running track, a climbing wall, and courts for sports such as basketball and badminton.

                Fitness classes, swimming lessons, and student-led sports clubs offer ways to build skills and meet people, whether you're a beginner or already play regularly.

                **Opening hours**
                Check the [current Athletics schedule](https://athletics.dukekunshan.edu.cn/sport-complex/hours/) for the Sports Complex and the pool. Their schedules can differ.
                Check Athletics for holiday changes, climbing access, and activity schedules.

                **Did You Know? 💪**
                Students can work with Athletics in roles supporting Sports Complex facilities, sports events, and media.

                [DKU Athletics](https://athletics.dukekunshan.edu.cn/) · [Sport Clubs](https://athletics.dukekunshan.edu.cn/sport-clubs-hub/) · [Facilities](https://athletics.dukekunshan.edu.cn/sport-complex/facilities/) · [Opening Hours](https://athletics.dukekunshan.edu.cn/sport-complex/hours/)
                """,
                "SPORTS COMPLEX (SPC)",
                "images/sports-complex.png"
        );

        // Add the structure separately so the new marker can be appended without shifting old saves.
        addBuildingStructure(OBSERVATORY_NAME, OBSERVATORY_FOOTPRINT, new Color(239, 240, 230));
    }

    private void addBuilding(
            String name,
            Shape shape,
            Color color,
            double entranceX,
            double entranceY,
            String description
    ) {
        addBuilding(name, shape, color, entranceX, entranceY, description, name, null);
    }

    private void addBuilding(String name, Shape shape, Color color,
                             double entranceX, double entranceY, String description,
                             String displayTitle, String imagePath) {
        addBuildingStructure(name, shape, color);

        places.add(new Place(
                name,
                description,
                entranceX,
                entranceY,
                displayTitle,
                imagePath
        ));
    }

    private void addBuildingStructure(String name, Shape shape, Color color) {
        buildings.add(new Building(
                name, shape, color
        ));

        // Rendering and collision detection always use the same building shape.
        solids.add(shape);
    }

    // =========================================================
    // Building shape helpers
    // =========================================================

    private static Shape footprint(
            double x,
            double y,
            double width,
            double height,
            double... coordinates
    ) {
        /*
         * Coordinates are expressed as percentages:
         * (0, 0) is the top-left corner of the building's bounding box;
         * (100, 100) is the bottom-right corner.
         */
        Shape shape = polygon(coordinates);

        AffineTransform transform =
                new AffineTransform();

        transform.translate(x, y);
        transform.scale(
                width / 100.0,
                height / 100.0
        );

        return transform.createTransformedShape(shape);
    }

    private static Shape irregularSouthCourtyard() {
        Area result = new Area(polygon(
                859, 839,
                912, 839,
                912, 870,
                963, 870,
                963, 885,
                977, 885,
                977, 1000,
                923, 1000,
                923, 994,
                859, 994
        ));

        // Central courtyard
        result.subtract(new Area(rect(
                914, 883, 29, 73
        )));

        // Northern passage
        result.subtract(new Area(rect(
                924, 866, 15, 30
        )));

        // Southern passage
        result.subtract(new Area(rect(
                909, 950, 17, 54
        )));

        return result;
    }

    private static Shape smallWestResidence() {
        Area result = new Area();

        // West wing
        result.add(new Area(footprint(
                155, 411, 125, 82,

                0, 0,
                26, 0,
                26, 69,
                11, 69,
                11, 58,
                0, 58
        )));

        // East wing
        result.add(new Area(footprint(
                155, 411, 125, 82,

                69, 0,
                100, 0,
                100, 63,
                75, 63,
                75, 24,
                69, 24
        )));

        // South wing
        result.add(new Area(rect(
                167, 466, 109, 27
        )));

        // Southern entrance
        result.subtract(new Area(rect(
                211, 463, 16, 33
        )));

        return result;
    }

    private static Shape longWestResidence() {
        Area result = new Area();

        // Long north wing
        result.add(new Area(footprint(
                342, 391, 263, 33,

                0, 0,
                45, 0,
                45, -9,
                50, -9,
                50, 0,
                97, 0,
                100, 10,
                100, 100,
                0, 100
        )));

        // Two connecting wings
        result.add(new Area(rect(
                388, 420, 12, 43
        )));

        result.add(new Area(rect(
                550, 420, 12, 43
        )));

        // Southwestern wing
        result.add(new Area(footprint(
                315, 458, 127, 35,

                0, 0,
                100, 0,
                100, 85,
                91, 100,
                0, 100
        )));

        // Southeastern wing
        result.add(new Area(rect(
                507, 458, 128, 35
        )));

        return result;
    }

    private static Shape northWestResidence(
            double x,
            double y,
            double width,
            double height
    ) {
        Area result = new Area();

        // North wing: opening toward the south
        result.add(new Area(footprint(
                x, y, width, height,

                0, 0,
                100, 0,
                100, 36,
                85, 36,
                85, 22,
                35, 22,
                35, 29,
                18, 29,
                18, 43,
                0, 43
        )));

        // South wing: opening toward the north
        result.add(new Area(footprint(
                x, y, width, height,

                0, 63,
                17, 63,
                17, 76,
                38, 76,
                38, 70,
                81, 70,
                81, 55,
                100, 55,
                100, 95,
                81, 95,
                81, 100,
                20, 100,
                20, 93,
                0, 93
        )));

        // Keep the southern wing continuous; access the courtyard from either side.

        return result;
    }

    private static Shape opposedCourtyard(
            double x,
            double y,
            double width,
            double height
    ) {
        /*
         * Two building groups west of the athletic field:
         * the upper and lower sections face each other,
         * and the central courtyard is reached through passages on either side.
         */
        Area result = new Area();

        // Upper group
        result.add(new Area(polygon(
                0, 0,
                181, 0,
                181, 9,
                208, 9,
                208, 48,
                184, 48,
                184, 28,
                155, 28,
                155, 22,
                30, 22,
                30, 47,
                0, 47
        )));

        // Lower group
        result.add(new Area(polygon(
                0, 77,
                29, 77,
                29, 108,
                76, 108,
                76, 117,
                140, 117,
                140, 103,
                181, 103,
                181, 83,
                208, 83,
                208, 120,
                183, 120,
                183, 135,
                145, 135,
                145, 129,
                0, 129
        )));

        AffineTransform transform =
                new AffineTransform();

        transform.translate(x, y);
        transform.scale(
                width / 208.0,
                height / 135.0
        );

        return transform.createTransformedShape(result);
    }

    private static Shape steppedCourtyard(
            double x,
            double y,
            double width,
            double height,
            boolean lowerGroup
    ) {
        Area result = new Area(footprint(
                x, y, width, height,

                5, 0,
                83, 0,
                83, 7,
                96, 7,
                96, 17,
                100, 17,
                100, 91,
                90, 91,
                90, 100,
                20, 100,
                20, 94,
                0, 94,
                0, 17,
                5, 17
        ));

        // Inner courtyard
        result.subtract(new Area(rect(
                x + width * 0.17,
                y + height * 0.28,
                width * 0.65,
                height * 0.43
        )));

        // Southern entrance
        result.subtract(new Area(rect(
                x + width * 0.455,
                y + height * 0.65,
                width * 0.09,
                height * 0.38
        )));

        if (lowerGroup) {
            // Add a northern passage to the southern group.
            result.subtract(new Area(rect(
                    x + width * 0.49,
                    y - 1,
                    width * 0.08,
                    height * 0.32
            )));
        }

        return result;
    }

    // =========================================================
    // Additional places to explore
    // =========================================================

    private void buildPlaces() {
        places.add(new Place(
                "Soccer Field",

                """
                **A major space for outdoor sport at DKU.**
                
                The outdoor athletic area features a **full-size soccer field surrounded by an eight-lane athletics track**, with supporting facilities and spectator seating.
                
                The field hosts **PE classes, varsity sports, intramural activities, and student club events**, bringing the DKU community together for training, competition, and recreation.
                
                **Before You Go**
                Schedules and field lighting may change with the season, weather, and planned activities. Check [DKU Athletics](https://athletics.dukekunshan.edu.cn/sport-complex/hours/) before heading out for a game or training session.
                
                **Did You Know? 🏟️**
                The seating area accommodates **1,865 spectators**, giving DKU a venue for larger games and sporting events.
                
                [Explore DKU's outdoor sports facilities](https://athletics.dukekunshan.edu.cn/sport-complex/facilities/)
                """,

                1558, 395,
                "ATHLETIC FIELD & OUTDOOR TRACK ⚽🏃",
                "images/soccer-field.png"
        ));

        places.add(new Place(
                "Duke Kunshan Square",

                """
                **A symbol of DKU's global partnership.**

                Standing **28.24 meters tall** near the south entrance, the Landmark Tower marks the meeting of **Duke University, Wuhan University, and Kunshan** in DKU's Phase 2 campus design.

                Its height carries a special meaning: **28** refers to **1928**, when Wuhan University was officially named National Wuhan University, while **24** refers to **1924**, when Duke University was established under its current name. The tower's design brings together elements of **Duke University, Wuhan University, and Kunshan**, symbolizing the international partnership behind DKU.

                **Did You Know? 🌏**
                At the base, a water feature takes inspiration from a world map, extending the tower's theme of global connections into the surrounding landscape.

                """,
                LANDMARK_TOWER_X, LANDMARK_TOWER_Y + 4,
                "LANDMARK TOWER",
                "images/landmark-tower.png"
        ));

        places.add(new Place(
                "Food Pickup Locker",

                "Pick up food deliveries from the lockers beside the undergraduate residences.",

                1198, 219
        ));

        places.add(new Place(
                "Water Pavilion",

                """
                **A landmark where campus life meets the water.**

                At the heart of DKU's original Phase 1 campus, the Water Pavilion overlooks ponds inspired by the water-town landscapes of **Jiangnan**. The setting connects the university with the natural and cultural surroundings of the Suzhou region.

                The pavilion has also hosted university activities, workshops, and events, giving this scenic landmark a role in everyday campus life.

                **Did You Know? 🐦**
                In **2017**, environmental scientist **Binbin Li** found a Yellow Bittern that had died after striking glass at the Water Pavilion corridor. The discovery helped inspire DKU's bird-collision monitoring. A campus citizen-science project began in **2018**, later contributing to a wider effort to understand and prevent bird-window collisions.

                [DKU's original campus story](https://10years.dukekunshan.edu.cn/)
                [How the bird-collision project began](https://library.dukekunshan.edu.cn/events_news/see-learn-act-dku-library-presents-bird-collision-science-exhibition/)
                """,
                WATER_PAVILION_X, WATER_PAVILION_Y,
                "WATER PAVILION",
                "images/water-pavilion.png"
        ));

        for (var gate : List.of(CampusPerimeter.SOUTH, CampusPerimeter.NORTH, CampusPerimeter.WEST)) {
            places.add(new Place(gate.name(), gate.chinese() + " · Campus entrance / exit.", gate.pinX(), gate.pinY()));
        }

        places.add(new Place(
                OBSERVATORY_NAME,
                """
                **A small dome with a big view of the universe.**

                On the lawn southwest of the Innovation Building, the Duke Kunshan Observatory opened on **October 29, 2025**. It gives students and faculty a place to study astronomy, take part in observing activities, and develop research projects. It also supports astronomy outreach in Kunshan.

                **Inside the dome**
                A **16-inch Meade LX600 Schmidt-Cassegrain telescope** and a high-sensitivity digital camera sit inside a **five-meter all-sky dome**, supporting observations and hands-on learning.

                **Did You Know? 🔭**
                The dome's design avoids the need for rotation and helps the equipment reach outdoor temperature quickly. The facility also creates opportunities for **Signature Work** projects involving astronomy.

                [Learn more on DKU's official website](https://news.dukekunshan.edu.cn/campus-news/dku-opens-its-first-observatory/)
                """,
                OBSERVATORY_X, OBSERVATORY_Y + 24,
                "DUKE KUNSHAN OBSERVATORY (DKO)",
                "images/duke-kunshan-observatory.png"
        ));

        // Both courts share a marker on the accessible ground below the upper court.
        // Append it to preserve the indices of all existing places in saved progress.
        Rectangle2D upperTennisCourt = TennisCourt.FLOORS.get(0);
        places.add(new Place(
                "Tennis Courts",
                "These courts host tennis classes and club training, and are also open for recreational use.",
                upperTennisCourt.getCenterX(), upperTennisCourt.getMaxY() + 12
        ));

        places.add(new Place(
                CampusMapDetails.BASKETBALL_NAME,
                "创新楼西侧的室外篮球场。这里的球场线和配色是游戏绘制。",
                CampusMapDetails.COURT_MARKER_X, CampusMapDetails.COURT_MARKER_Y
        ));

    }

    // =========================================================
    // Landmarks and NPCs
    // =========================================================

    private void buildLandmarks() {
        // The tower's two feet are solid; its central opening and paved steps remain walkable.
        solids.add(rect(LANDMARK_TOWER_X - 17, LANDMARK_TOWER_Y - 3, 9, 7));
        solids.add(rect(LANDMARK_TOWER_X + 8, LANDMARK_TOWER_Y - 3, 9, 7));
        addFacility("deliveryLocker", DELIVERY_LOCKER_X, DELIVERY_LOCKER_Y, 0, 1);
        for (var gate : CampusPerimeter.GATES) {
            addFacility("securityBooth", gate.boothX(), gate.boothY(), gate.rotation(), 1);
            solids.addAll(CampusPerimeter.postBases(gate));
        }
    }

    private void bindPlaceInteractionAreas() {
        for (Place place : places) {
            for (Building building : buildings) {
                // Grouped residences and service buildings share one information page.
                if (building.name.equals(place.name) || building.name.startsWith(place.name + " ")) {
                    place.addInteractionArea(building.shape);
                }
            }
            switch (place.name) {
                case "Soccer Field" -> place.addInteractionArea(SOCCER_FIELD_GROUND);
                case "Tennis Courts" -> TennisCourt.FLOORS.forEach(place::addInteractionArea);
                case "Water Pavilion" -> place.addInteractionArea(AffineTransform
                        .getTranslateInstance(WATER_PAVILION_X, WATER_PAVILION_Y)
                        .createTransformedShape(WATER_PAVILION_ROOF));
                default -> { }
            }
        }
    }

    private void buildNPCs() {
        /*
         * Alex paces north of the Conference Center, and Leo skates along the lake.
         * Wang wanders around the western half of Community Center West.
         * Ashley walks a complete loop around WDR.
         * Lee reads on the lawn west of the Library; Tina stands on its eastern lawn.
         * Jason jogs around the track.
         * Ethan paces beside the Landmark Tower while waiting for a friend.
         * Other NPCs stand near building entrances and campus landmarks.
         */
        double[][] npcPositions = {
                {300, 554},  // Alex north of the Conference Center.
                {DELIVERY_LOCKER_X, DELIVERY_LOCKER_Y + 17},  // Jiang at the delivery lockers.

                {510, 503},  // Leo on the white walkway north of the lake.
                {916, 787},  // Lee lies reading on the Library's western lawn.

                {CampusPerimeter.NORTH.guardX(), CampusPerimeter.NORTH.guardY()},  // Officer Chen beside the security booth.
                {1194, 785},  // Tina on the lawn east of the Library.

                {1035, 681},  // Wang beside Community Center West.
                {890, 1018}  // Ashley outside WDR's south entrance.
        };

        for (double[] position : npcPositions) {
            addNPC(position[0], position[1]);
        }

        // In front of the Innovation Building: two male NPCs, spaced apart.
        addNPC(490, 1018);   // 9: male
        addNPC(710, 1018, false);   // 10: Gong

        // Zack stands beside the southern approach to Community Center East.
        addNPC(1274, 694, false);   // 11: Zack

        // Ryan takes a break on the path in front of the Academic Building's east side.
        addNPC(833, 611, false);   // 12: Ryan

        // Jason starts in a middle running-track lane.
        addNPC(1496.5, 306.5);   // 13: male

        // Ethan paces beside the landmark tower in Duke Kunshan Square.
        addNPC(LANDMARK_TOWER_X + 32, LANDMARK_TOWER_Y + 7, false);   // 14: Ethan

        // Ms. Yang is in the open courtyard of the southeastern Employee Center.
        addNPC(1566, 950, true);   // 15: Ms. Yang

        // Maya welcomes residents on the central path between the four undergraduate courtyards.
        addNPC(1219, 448, true);   // 16: Maya

        // Alicia has just finished her workout and stands beside the Sports Complex entrance.
        addNPC(1556, 681, true);   // 17: Alicia

        for (var gate : List.of(CampusPerimeter.SOUTH, CampusPerimeter.WEST)) {
            addNPC(gate.guardX(), gate.guardY(), false, DialogueLibrary.gateGuard(gate));
        }
    }

    private void addNPC(double x, double y) {
        String profileId = DialogueLibrary.profile(npcs.size()).id;
        boolean female = "conference_1".equals(profileId)
                || "community_west_1".equals(profileId)
                || (npcs.size() + 1) % 2 == 0;
        addNPC(x, y, female);
    }

    private void addNPC(double x, double y, boolean female) {
        addNPC(x, y, female, DialogueLibrary.profile(npcs.size()));
    }

    private void addNPC(double x, double y, boolean female, DialogueLibrary.Profile profile) {
        if (blocked(x, y, 2.2)) {
            throw new IllegalStateException(
                    "NPC position overlaps a building, water, or fence: "
                            + x + ", " + y
            );
        }

        NPC npc = new NPC(profile, female, x, y);

        if ("community_west_1".equals(npc.id)) {
            // Follow the south apron, round the west side, and return from the north apron.
            // Define the route before landscaping so trees and facilities leave it clear.
            npc.setPatrolRoute(1000, 681, 990, 671, 990, 602, 1000, 592, 1160, 592);
        } else if ("wdr_1".equals(npc.id)) {
            // Walk from the south entrance around the west, north, and east sides.
            // Reserve the full loop before landscaping, including the return to her start.
            npc.setWalkingLoop(833, 1018, 833, 824, 984, 824, 984, 1018);
        } else if ("library_2".equals(npc.id)) {
            npc.setReadingOnGrass();
        } else if ("field_1".equals(npc.id)) {
            // Sample the track's two semicircular bends, joined by its straight sides.
            // The closing segment returns along the left straight without an endpoint pause.
            int arcSteps = 48;
            double[] route = new double[arcSteps * 4 + 2];
            int coordinate = 0;
            for (int i = 1; i <= arcSteps; i++) {
                double angle = Math.PI + Math.PI * i / arcSteps;
                route[coordinate++] = 1561.5 + 65 * Math.cos(angle);
                route[coordinate++] = 306.5 + 65 * Math.sin(angle);
            }
            route[coordinate++] = 1626.5;
            route[coordinate++] = 477.5;
            for (int i = 1; i <= arcSteps; i++) {
                double angle = Math.PI * i / arcSteps;
                route[coordinate++] = 1561.5 + 65 * Math.cos(angle);
                route[coordinate++] = 477.5 + 65 * Math.sin(angle);
            }
            npc.setJoggingRoute(route);
        }

        npcs.add(npc);

        // The shared footprint follows the NPC's feet as they move.
        solids.add(npc.collisionShape());
    }

    public void updateNPCs(double dt, double playerX, double playerY, boolean paused) {
        for (NPC npc : npcs) {
            npc.update(dt, this, playerX, playerY, paused);
        }
    }

    public void resetNPCs() {
        for (NPC npc : npcs) {
            npc.reset();
        }
    }

    public NPC nearestNPC(
            double x,
            double y,
            double limit
    ) {
        NPC nearest = null;
        double bestDistance = limit;

        for (NPC npc : npcs) {
            double distance = Point2D.distance(
                    x, y,
                    npc.x, npc.y
            );

            if (distance <= bestDistance) {
                bestDistance = distance;
                nearest = npc;
            }
        }

        return nearest;
    }

    private void buildCats() {
        addCat("Mochi", 688, 1035, new Color(205, 143, 73), false);
        addCat("Pepper", 1101, 840, new Color(112, 121, 129), false);
        addCat("Snow", 1219, 275, new Color(232, 228, 212), false);
        addCat("Socks", 1480, 710, new Color(54, 61, 67), true);
    }

    private void addCat(String name, double x, double y, Color coat, boolean whitePatches) {
        if (blocked(x, y, CampusCat.RADIUS)) {
            throw new IllegalStateException("Cat position is blocked: " + name);
        }
        cats.add(new CampusCat(name, x, y, coat, whitePatches, 20261002L + cats.size()));
    }

    public void updateCats(double dt, double playerX, double playerY, boolean paused) {
        for (CampusCat cat : cats) {
            cat.update(dt, this, playerX, playerY, paused);
        }
    }

    public void resetCats() {
        for (CampusCat cat : cats) {
            cat.reset();
        }
    }

    public CampusCat nearestCat(double x, double y, double limit) {
        CampusCat nearest = null;
        double bestDistance = limit;
        for (CampusCat cat : cats) {
            double distance = Point2D.distance(x, y, cat.x, cat.y);
            if (distance < bestDistance && clearInteractionApproach(x, y, cat.x, cat.y, null)) {
                nearest = cat;
                bestDistance = distance;
            }
        }
        return nearest;
    }

    boolean reachesClub(ClubRepresentative representative, double x, double y) {
        return Point2D.distance(x,y,representative.x,representative.y) < 20 &&
                clearInteractionApproach(x,y,representative.x,representative.y,representative.collision);
    }

    private boolean clearInteractionApproach(double x, double y, double targetX, double targetY, Shape targetSolid) {
        // Nearby characters on the other side of a wall or water cannot be interacted with remotely.
        int steps = Math.max(1, (int) Math.ceil(Point2D.distance(x, y, targetX, targetY) / 0.7));
        for (int step = 0; step <= steps; step++) {
            double fraction = (double) step / steps;
            if (blocked(x + (targetX - x) * fraction, y + (targetY - y) * fraction, 0.35, targetSolid)) {
                return false;
            }
        }
        return true;
    }

    public void drawCats(Graphics2D graphics, Rectangle2D view) {
        for (CampusCat cat : cats) {
            Rectangle2D bounds = cat.bounds();
            if (view.intersects(bounds)) {
                Graphics2D g = characterGraphics(graphics, cat.y, bounds);
                cat.draw(g);
                g.dispose();
            }
        }
    }

    private static final class CharacterSprite {
        final double feetY;
        final Rectangle2D bounds;
        final Consumer<Graphics2D> drawBody;

        CharacterSprite(double feetY, Rectangle2D bounds, Consumer<Graphics2D> drawBody) {
            this.feetY = feetY;
            this.bounds = bounds;
            this.drawBody = drawBody;
        }
    }

    public void drawCharacters(Graphics2D graphics, Rectangle2D view, Player player) {
        drawCharacters(graphics, view, player, 0);
    }

    void drawCharacters(Graphics2D graphics, Rectangle2D view, Player player, double time) {
        List<CharacterSprite> characters = new ArrayList<>(npcs.size() + cats.size() + clubRepresentatives.size() + 1);
        for (NPC npc : npcs) {
            Rectangle2D bounds = npcBodyBounds(npc);
            if (view.intersects(bounds)) characters.add(new CharacterSprite(npc.y, bounds, npc::drawBody));
        }
        for (CampusCat cat : cats) {
            Rectangle2D bounds = cat.bounds();
            if (view.intersects(bounds)) characters.add(new CharacterSprite(cat.y, bounds, cat::draw));
        }
        for (ClubRepresentative representative : clubRepresentatives) {
            Rectangle2D bounds = representative.bodyBounds();
            if (view.intersects(bounds)) {
                characters.add(new CharacterSprite(representative.y, bounds, representative::drawBody));
            }
        }
        characters.add(new CharacterSprite(player.y, playerBounds(player),
                g -> drawPlayerBody(g, player)));

        // Draw north-to-south by the feet, so opaque parts of a closer actor hide those behind it.
        // Stable sorting keeps actors at equal depth from flickering between frames.
        characters.sort(Comparator.comparingDouble(character -> character.feetY));
        for (CharacterSprite character : characters) {
            if (!view.intersects(character.bounds)) {
                continue;
            }
            Graphics2D body = characterGraphics(graphics, character.feetY, character.bounds, time);
            character.drawBody.accept(body);
            body.clip(character.bounds);
            SurveyWalks.drawRailInFrontOf(body, character.feetY, character.bounds);
            TennisCourt.drawNetInFrontOf(body, character.feetY, character.bounds);
            if (perimeterFence.intersects(character.bounds.getX() - 1, character.bounds.getY(),
                    character.bounds.getWidth() + 2, character.bounds.getHeight() + 4)) {
                for (CampusRail rail : perimeterRails) rail.paint(body, character.feetY, character.bounds);
            }
            body.dispose();
        }

    }

    private Rectangle2D npcBodyBounds(NPC npc) {
        return npc.bodyBounds();
    }

    private Rectangle2D npcNameBounds(NPC npc) {
        return rect(npc.x - 16, npc.nameY(), 32, 5.6);
    }

    private Rectangle2D playerBounds(Player player) {
        return player.bodyBounds();
    }

    public void drawNPCs(
            Graphics2D g,
            Rectangle2D view
    ) {
        for (NPC npc : npcs) {
            if (view.intersects(npcBodyBounds(npc))) {
                Graphics2D body = characterGraphics(g, npc.y, npcBodyBounds(npc));
                npc.drawBody(body);
                body.dispose();
            }
            if (view.intersects(npcNameBounds(npc))) {
                // Keep names readable even when a character stands behind a tree.
                npc.drawName(g);
            }
        }
    }

    public void drawPlayer(Graphics2D graphics, Player player) {
        Graphics2D g = characterGraphics(graphics, player.y, playerBounds(player));
        drawPlayerBody(g, player);
        g.dispose();
        player.drawName(graphics);
    }

    private void drawPlayerBody(Graphics2D g, Player player) {
        g.setColor(new Color(245, 232, 184, 195));
        g.setStroke(new BasicStroke(.28f));
        g.draw(new Ellipse2D.Double(player.x - 2.5, player.y - .8, 5.0, 2.4));
        player.draw(g);
    }

    private Graphics2D characterGraphics(Graphics2D graphics, double y,
                                          Rectangle2D bounds) {
        return characterGraphics(graphics, y, bounds, 0);
    }

    private Graphics2D characterGraphics(Graphics2D graphics, double y,
                                          Rectangle2D bounds, double time) {
        Area visible = null;
        // Only the tower's solid metal hides actors behind its base; the central arch stays open.
        if (y < LANDMARK_TOWER_Y && LANDMARK_TOWER_OCCLUSION.intersects(bounds)) {
            visible = new Area(bounds);
            visible.subtract(new Area(LANDMARK_TOWER_OCCLUSION));
        }
        // The observatory's dome, walls and platform hide actors north of its front edge.
        if (y < OBSERVATORY_Y + 5 && OBSERVATORY_OCCLUSION.intersects(bounds)) {
            if (visible == null) {
                visible = new Area(bounds);
            }
            visible.subtract(new Area(OBSERVATORY_OCCLUSION));
        }
        if (y < OrbitPortal.Y && OrbitPortal.silhouette().intersects(bounds)) {
            if (visible == null) visible = new Area(bounds);
            visible.subtract(new Area(OrbitPortal.silhouette()));
        }
        visible = CampusFurnishings.clipBehind(visible, y, bounds);
        for (Facility facility : facilitiesInView(bounds)) {
            if ("securityBooth".equals(facility.type) && y < facility.y + 1.6
                    && bounds.intersects(facility.x - 32, facility.y - 32, 64, 52)) {
                Shape booth = SouthGateArt.boothSilhouette(facility.x, facility.y, facility.angle);
                if (booth.intersects(bounds)) {
                    if (visible == null) visible = new Area(bounds);
                    visible.subtract(new Area(booth));
                }
            }
            // Screen y increases southward. The taller tapered crowns extend above the footline.
            if (!"tree".equals(facility.type) || facility.y <= y
                    || !bounds.intersects(facility.x - 8, facility.y - 15, 16, 16)) continue;
            double motion = CampusInk.sway(facility.x, facility.y, time);
            Shape canopy = CampusInk.canopyAt(facility.x, facility.y, motion);
            Shape trunk = CampusInk.trunkAt(facility.x, facility.y);
            if (!canopy.intersects(bounds) && !trunk.intersects(bounds)) continue;
            if (visible == null) visible = new Area(bounds);
            visible.subtract(new Area(canopy));
            visible.subtract(new Area(trunk));
        }

        // An actor north of a painted eave can be partially covered, without expanding collisions.
        for (Building building : buildings) {
            Rectangle2D roof = building.shape.getBounds2D();
            if (y < roof.getMinY() || y >= roof.getMaxY() || !building.shape.intersects(bounds)) continue;
            if (visible == null) visible = new Area(bounds);
            visible.subtract(new Area(building.shape));
        }

        Graphics2D g = (Graphics2D) graphics.create();
        if (visible != null) {
            // Preserve scene pixels, including night lighting and exploration fog, in front of the actor.
            g.clip(visible);
        }
        return g;
    }

    /*
     * Compatibility method for older versions of GamePanel.
     * The current GamePanel calls updateNPCs() with the player's position and pause state.
     */
    public void update(double dt) {
        updateNPCs(dt, Player.SPAWN_X, Player.SPAWN_Y, false);
    }

    /*
     * Compatibility method for the older rendering interface.
     * The current GamePanel uses drawCharacters() to include player and cat depth ordering.
     * Do not call both methods, as that would render NPCs twice.
     */
    public void drawWalkers(
            Graphics2D g,
            Rectangle2D view
    ) {
        drawNPCs(g, view);
    }

    // =========================================================
    // Scene facilities
    // =========================================================

    /** Search by footline, leaving space for the tallest cabinet and cast shadows. */
    private List<Facility> facilitiesInView(Rectangle2D view) {
        return facilitiesByDepth.subList(firstFacilityAt(view.getMinY() - 32),
                firstFacilityAt(view.getMaxY() + 32));
    }

    private int firstFacilityAt(double y) {
        int low = 0, high = facilitiesByDepth.size();
        while (low < high) {
            int mid = (low + high) >>> 1;
            if (facilitiesByDepth.get(mid).y < y) low = mid + 1;
            else high = mid;
        }
        return low;
    }

    private void buildFacilities() {
        CampusLandscaping.placeTrees((x, y) -> {
            if (!nearRoad(x, y, 2.5) && !nearNPC(x, y, 6) && !blocked(x, y, 3.2)) {
                tryFacility("tree", x, y, 0, 1.7);
            }
        });

        // Single-arm street lights beside the north loop, as seen in the outdoor reference set.
        for (int x : new int[]{312, 444, 579, 716}) tryFacility("streetLamp",x,379,0,.5);
        // Lamps around the athletic field.
        tryFacility("lamp", 1468, 290, 0, 0.7);
        tryFacility("lamp", 1657, 290, 0, 0.7);
        tryFacility("lamp", 1468, 515, 0, 0.7);
        tryFacility("lamp", 1657, 515, 0, 0.7);
    }

    private void tryFacility(
            String type,
            double x,
            double y,
            double angle,
            double radius
    ) {
        if (nearPlace(x, y, 5) || CampusPerimeter.nearGateWalk(x, y)) {
            return;
        }

        if (nearNPC(x, y, 7)) {
            return;
        }

        if (Point2D.distance(x, y, 660, 1035) < 7) {
            return;
        }

        if (!blocked(x, y, radius + 1.8)) {
            addFacility(
                    type, x, y, angle, radius
            );
        }
    }

    private void addFacility(
            String type,
            double x,
            double y,
            double angle,
            double radius
    ) {
        facilities.add(new Facility(
                type, x, y, angle
        ));

        Shape collision;

        switch (type) {
            case "securityBooth":
                collision = SouthGateArt.boothFootprint(angle);
                break;

            case "deliveryLocker":
                collision = rect(-18, -4, 36, 8);
                break;

            case "bin":
                collision = new Rectangle2D.Double(
                        -1.1, -1.1,
                        2.2, 2.2
                );
                break;

            default:
                // Only tree trunks have collision areas; canopies do not block the entire path.
                collision = new Ellipse2D.Double(
                        -radius,
                        -radius,
                        radius * 2,
                        radius * 2
                );
                break;
        }

        AffineTransform transform =
                new AffineTransform();

        transform.translate(x, y);
        if (!"securityBooth".equals(type)) transform.rotate(angle);

        solids.add(
                transform.createTransformedShape(collision)
        );

        if ("lamp".equals(type)) {
            lamps.add(new Point2D.Double(x, y));
        }
    }

    private boolean nearRoad(
            double x,
            double y,
            double distance
    ) {
        Rectangle2D area = rect(
                x - distance,
                y - distance,
                distance * 2,
                distance * 2
        );

        // Keep both interior passages and their approaches clear of landscaping.
        if (ACADEMIC_PASSAGE_ROUTE.intersects(area) || ACADEMIC_PASSAGE_ROUTE.contains(x, y)
                || CONFERENCE_CENTER_PASSAGE.intersects(area) || CONFERENCE_CENTER_PASSAGE.contains(x, y)) {
            return true;
        }

        for (Shape surface : roadSurfaces) {
            if (surface.intersects(area)
                    || surface.contains(x, y)) {
                return true;
            }
        }

        // Keep trees clear of the boardwalks and the pavilion deck.
        for (Shape bridge : bridges) {
            if (bridge.intersects(area) || bridge.contains(x, y)) {
                return true;
            }
        }

        return false;
    }

    private boolean nearPlace(
            double x,
            double y,
            double distance
    ) {
        for (Place place : places) {
            if (Point2D.distance(
                    x, y,
                    place.x, place.y
            ) < distance) {
                return true;
            }
        }

        return false;
    }

    private boolean nearNPC(
            double x,
            double y,
            double distance
    ) {
        for (NPC npc : npcs) {
            // Reserve the entire pacing route when placing trees and other facilities.
            if (npc.distanceToRoute(x, y) < distance) {
                return true;
            }
        }

        return false;
    }

    // =========================================================
    // Collision detection
    // =========================================================

    public boolean isInsideCampus(double x, double y) {
        return Double.isFinite(x) && Double.isFinite(y) && campus.contains(x, y);
    }

    public boolean blocked(
            double x,
            double y,
            double radius
    ) {
        return blocked(x, y, radius, null);
    }

    /** Snapshot the moving solids and index actual game geometry for background path searches. */
    Player.Collision navigationCollision() {
        final int cell = 32;
        final int columns = WIDTH / cell + 1;
        final int rows = HEIGHT / cell + 1;
        var buckets = new ArrayList<List<Shape>>(columns * rows);
        for (int i = 0; i < columns * rows; i++) buckets.add(new ArrayList<>());
        var moving = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<Shape, Boolean>());
        for (NPC npc : npcs) moving.add(npc.collisionShape());
        for (Shape shape : solids) {
            Shape solid = moving.contains(shape) ? new java.awt.geom.Path2D.Double(shape) : shape;
            Rectangle2D bounds = solid.getBounds2D();
            int minX = Math.max(0, (int) Math.floor((bounds.getMinX() - 3) / cell));
            int maxX = Math.min(columns - 1, (int) Math.floor((bounds.getMaxX() + 3) / cell));
            int minY = Math.max(0, (int) Math.floor((bounds.getMinY() - 3) / cell));
            int maxY = Math.min(rows - 1, (int) Math.floor((bounds.getMaxY() + 3) / cell));
            for (int y = minY; y <= maxY; y++) {
                for (int x = minX; x <= maxX; x++) buckets.get(y * columns + x).add(solid);
            }
        }
        return (x, y, radius) -> {
            if (x < radius || y < radius || x > WIDTH - radius || y > HEIGHT - radius) return true;
            Rectangle2D box = rect(x-radius, y-radius, radius*2, radius*2);
            if (!campus.contains(box) && (!playable.contains(x,y) || !playable.contains(box))) return true;
            for (Shape solid : buckets.get((int)y / cell * columns + (int)x / cell)) {
                if (solid.intersects(box) || solid.contains(x,y)) return true;
            }
            return false;
        };
    }

    boolean blockedForNPC(NPC npc, double x, double y, double radius) {
        return blocked(x, y, radius, npc.collisionShape());
    }

    private boolean blocked(double x, double y, double radius, Shape ignoredSolid) {
        if (!Double.isFinite(x)
                || !Double.isFinite(y)
                || !Double.isFinite(radius)
                || radius < 0) {
            return true;
        }

        if (x < radius
                || y < radius
                || x > WIDTH - radius
                || y > HEIGHT - radius) {
            return true;
        }

        /*
         * Use a small axis-aligned collision box at the player's feet.
         * Building collisions use the actual polygon or Area,
         * rather than the bounding rectangle of the entire building.
         */
        Rectangle2D box = rect(
                x - radius,
                y - radius,
                radius * 2,
                radius * 2
        );

        // Campus and the public street loop are both walkable. The fence bars other crossings.
        if (!campus.contains(box) && (!playable.contains(x, y) || (radius > 0 && !playable.contains(box)))) {
            return true;
        }

        for (Shape solid : solids) {
            if (solid != ignoredSolid && (solid.intersects(box)
                    || solid.contains(x, y))) {
                return true;
            }
        }

        return false;
    }

    // =========================================================
    // Exploration system
    // =========================================================

    private void buildResidenceCourtyards() {
        String[] numbers = {"I", "II", "III", "IV"};
        Color[] colors = {
                new Color(128, 157, 119), // Sage green
                new Color(186, 121, 116), // Muted rose
                new Color(215, 157, 100), // Soft ochre
                new Color(113, 150, 183)  // Dusty blue
        };
        for (int i = 0; i < numbers.length; i++) {
            String name = "Undergraduate Student Residence Courtyard " + numbers[i];
            Building building = buildings.stream().filter(b -> name.equals(b.name))
                    .findFirst().orElseThrow();
            Rectangle2D bounds = building.shape.getBounds2D();
            // Follow the inner edges of the facing wings, keeping the tint within the courtyard.
            Shape floorShape;
            if (i < 2) {
                AffineTransform transform = new AffineTransform();
                transform.translate(bounds.getX(), bounds.getY());
                transform.scale(bounds.getWidth() / 208.0, bounds.getHeight() / 135.0);
                floorShape = transform.createTransformedShape(polygon(
                        0, 47, 30, 47, 30, 22, 155, 22, 155, 28, 184, 28,
                        184, 48, 208, 48, 208, 83, 181, 83, 181, 103, 140, 103,
                        140, 117, 76, 117, 76, 108, 29, 108, 29, 77, 0, 77));
            } else {
                floorShape = footprint(bounds.getX(), bounds.getY(), bounds.getWidth(), bounds.getHeight(),
                        0, 43, 18, 43, 18, 29, 35, 29, 35, 22, 85, 22,
                        85, 36, 100, 36, 100, 55, 81, 55, 81, 70,
                        38, 70, 38, 76, 17, 76, 17, 63, 0, 63);
            }
            Area floor = new Area(floorShape);
            floor.intersect(new Area(campus));
            floor.subtract(water);
            for (Building other : buildings) floor.subtract(new Area(other.shape));
            for (Shape road : roadSurfaces) floor.subtract(new Area(road));
            residenceCourtyards.add(new ResidenceCourtyard(bounds, floor, colors[i]));
        }
    }

    public void updateResidenceCourtyardColors(double dt) {
        for (ResidenceCourtyard courtyard : residenceCourtyards) {
            if (courtyard.revealed) courtyard.fade = Math.min(1, courtyard.fade + Math.max(0, dt) / 1.1);
        }
    }

    public String residenceCourtyardFlags() {
        StringBuilder flags = new StringBuilder();
        for (ResidenceCourtyard courtyard : residenceCourtyards) flags.append(courtyard.revealed ? '1' : '0');
        return flags.toString();
    }

    public void restoreResidenceCourtyardColors(String flags) {
        for (int i = 0; i < residenceCourtyards.size(); i++) {
            ResidenceCourtyard courtyard = residenceCourtyards.get(i);
            courtyard.revealed = i < flags.length() && flags.charAt(i) == '1';
            courtyard.fade = courtyard.revealed ? 1 : 0;
        }
    }

    public void resetExploration() {
        for (boolean[] column : explored) {
            java.util.Arrays.fill(column, false);
        }
        for (Place place : places) {
            place.discovered = false;
        }
        restoreResidenceCourtyardColors("");
    }

    public String discover(double x, double y) {
        String newest = null;

        // Reveal each courtyard only when the player's feet enter its central open ground.
        if (Double.isFinite(x) && Double.isFinite(y)) {
            for (ResidenceCourtyard courtyard : residenceCourtyards) {
                if (courtyard.floor.contains(x, y)) courtyard.revealed = true;
            }
        }

        for (Place place : places) {
            if (!place.discovered && (Point2D.distance(x, y, place.x, place.y) < 30
                    || place.interactionDistance(x, y) <= 20)) {
                place.discovered = true;
                newest = place.name;
            }
        }

        visitExplorableTiles(x, y, (tileX, tileY) -> explored[tileX][tileY] = true);
        return newest;
    }

    void visitExplorableTiles(double x, double y, java.util.function.BiConsumer<Integer, Integer> reveal) {
        int centerX = (int) (x / TILE);
        int centerY = (int) (y / TILE);

        for (int tileX = centerX - 5;
             tileX <= centerX + 5;
             tileX++) {

            for (int tileY = centerY - 5;
                 tileY <= centerY + 5;
                 tileY++) {

                if (tileX < 0
                        || tileY < 0
                        || tileX >= COLS
                        || tileY >= ROWS) {
                    continue;
                }

                double mapX = (tileX + 0.5) * TILE;
                double mapY = (tileY + 0.5) * TILE;

                if (isInsideCampus(mapX, mapY) && Point2D.distance(
                        x, y,
                        mapX, mapY
                ) <= 108) {
                    reveal.accept(tileX, tileY);
                }
            }
        }
    }

    public Place nearestPlace(
            double x,
            double y,
            double limit
    ) {
        Place nearest = null;
        double bestDistance = limit;

        for (Place place : places) {
            double distance = place.interactionDistance(x, y);

            if (distance <= bestDistance) {
                bestDistance = distance;
                nearest = place;
            }
        }

        return nearest;
    }

    public int discoveredCount() {
        int count = 0;

        for (Place place : places) {
            if (place.discovered) {
                count++;
            }
        }

        return count;
    }

    public double exploredPercent() {
        int total = 0;
        int found = 0;

        for (int x = 0; x < COLS; x++) {
            for (int y = 0; y < ROWS; y++) {
                double centerX = (x + 0.5) * TILE;
                double centerY = (y + 0.5) * TILE;

                if (!campus.contains(centerX, centerY)) {
                    continue;
                }

                total++;

                if (explored[x][y]) {
                    found++;
                }
            }
        }

        return total == 0
                ? 0
                : found * 100.0 / total;
    }

    // =========================================================
    // Rendering: terrain
    // =========================================================

    public void drawResidenceCourtyardColors(Graphics2D g, Rectangle2D view) {
        for (ResidenceCourtyard courtyard : residenceCourtyards) {
            if (courtyard.fade <= 0 || !courtyard.floor.intersects(view)) continue;
            double smoothFade = courtyard.fade * courtyard.fade * (3 - 2 * courtyard.fade);
            Color color = courtyard.color;
            g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(),
                    (int) Math.round(92 * smoothFade)));
            g.fill(courtyard.floor);
        }
    }

    public void drawTerrain(
            Graphics2D g,
            Rectangle2D view,
            double time
    ) {
        drawTerrain(g, view, time, null, 1.0);
    }

    void drawTerrain(Graphics2D g, Rectangle2D view, double time, Point2D viewer, double scale) {
        g.setColor(new Color(219, 227, 194));
        g.fill(view);

        CampusPerimeter.drawStreets(g);

        // Campus ground color
        g.setPaint(CampusSurfaces.GROUND);
        g.fill(campus);

        if (scale > 2.25) CampusInk.texture(g, view);

        // Paved surfaces
        g.setColor(new Color(214, 220, 202));
        g.fill(new RoundRectangle2D.Double(
                DELIVERY_LOCKER_X - 23, DELIVERY_LOCKER_Y - 6, 46, 25, 3, 3));


        // Paving in front of the Innovation Building
        g.setColor(new Color(216, 219, 211));
        g.fill(rect(445, 1007, 324, 21));

        // Paving in front of the Sports Complex
        g.fill(rect(1380, 665, 285, 29));

        drawLawns(g, view);
        g.setColor(new Color(212, 218, 206));
        g.fill(OBSERVATORY_APRON);
        drawRoads(g);
        CampusPerimeter.drawApproaches(g);
        CampusArchitecture.drawCcteApproach(g, view, viewer, scale);
        CampusMapDetails.drawGround(g, view, scale);
        CampusCourts.draw(g, view);
        SurveyWalks.ground(g,view);
        drawWater(g, view, time);
        CampusCourts.drawBasins(g, view);
        drawBridges(g, view);
        SurveyWalks.drawWoodWalk(g,view);
        drawWaterPavilion(g);
        drawSports(g, view);
        drawParking(g);
        for (CampusDoors.Door door : doors) {
            if (!view.intersects(door.x()-14, door.y()-14, 28,28)) continue;
            var kind=LobbyArt.kind(door);
            if (kind!=null) LobbyArt.approach(g,door,kind);
        }

        g.setColor(new Color(112, 126, 119));
        g.fill(perimeterFence);
        for (CampusRail rail : perimeterRails) rail.paint(g,Double.NEGATIVE_INFINITY,view);

        if (viewer == null) drawGroundLabels(g);
    }

    void drawTreeShadows(Graphics2D graphics, Rectangle2D view, double time) {
        for (Facility facility : facilitiesInView(view)) {
            if ("tree".equals(facility.type)
                    && view.intersects(facility.x - 10, facility.y - 15, 36, 32)) {
                CampusInk.treeShadow(graphics, facility.x, facility.y,
                        CampusInk.sway(facility.x, facility.y, time));
                CampusPlanting.treeFloor(graphics,facility.x,facility.y);
            }
        }
    }

    private void drawLawns(Graphics2D graphics, Rectangle2D view) {
        if (!lawns.intersects(view)) {
            return;
        }
        Graphics2D g = (Graphics2D) graphics.create();
        g.clip(lawns);
        g.setPaint(new java.awt.GradientPaint(880, 600, new Color(195, 212, 152),
                1270, 985, new Color(155, 185, 147)));
        g.fill(lawns);

        Rectangle2D bounds = lawns.getBounds2D().createIntersection(view);
        CampusInk.texture(g, bounds);
        if (bounds.getWidth() < 450) {
            int startX = (int) Math.floor(bounds.getMinX() / 21) * 21;
            int startY = (int) Math.floor(bounds.getMinY() / 20) * 20;
            g.setStroke(new BasicStroke(.22f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (int y = startY; y < bounds.getMaxY(); y += 20) {
                for (int x = startX; x < bounds.getMaxX(); x += 21) {
                    int pigment = Math.floorMod(x * 23 + y * 17, 79);
                    if (pigment < 25) continue;
                    double px = x + pigment % 19;
                    double py = y + Math.floorMod((x-y) * 13, 18);
                    g.setColor(pigment < 48 ? new Color(79, 119, 96, 49) : new Color(244, 236, 184, 80));
                    g.draw(new Line2D.Double(px, py, px + .95, py - 1.1));
                    g.draw(new Line2D.Double(px + .95, py - .1, px + 1.4, py - .87));
                }
            }
        }
        g.dispose();
    }

    private void drawRoads(Graphics2D g) {
        // Road shoulders
        g.setStroke(new BasicStroke(
                20,
                BasicStroke.CAP_ROUND,
                BasicStroke.JOIN_ROUND
        ));

        g.setColor(CampusInk.CURB);

        for (Shape road : roads) {
            g.draw(road);
        }

        // Walkway surfaces
        g.setStroke(new BasicStroke(
                15,
                BasicStroke.CAP_ROUND,
                BasicStroke.JOIN_ROUND
        ));

        g.setPaint(CampusSurfaces.GRANITE);

        for (Shape road : roads) {
            g.draw(road);
        }
        for (Shape road : motorRoads) {
            g.setStroke(new BasicStroke(13f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
            g.setPaint(CampusSurfaces.ASPHALT);
            g.draw(road);
            g.setStroke(new BasicStroke(.44f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1, new float[]{7,8}, 0));
            g.setColor(new Color(227, 198, 123));
            g.draw(road);
        }
        CampusArchitecture.drawAcademicAvenue(g, ACADEMIC_AVENUE_LAWN_SECTION);
    }

    private void drawWater(
            Graphics2D g,
            Rectangle2D view,
            double time
    ) {
        if (!water.intersects(view)) return;
        g.setColor(new Color(191,193,177));
        g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(lake);
        Graphics2D waves=(Graphics2D)g.create();
        waves.clip(water);
        waves.setPaint(new LinearGradientPaint(355,504,620,832,
                new float[]{0,.36f,.64f,1},new Color[]{new Color(108,150,154),new Color(115,159,165),
                new Color(140,169,157),new Color(76,116,116)}));
        waves.fill(view);
        // Skylight near the edge is followed by the narrow dark face of the stone coping.
        waves.setColor(new Color(193,195,158,73));
        waves.setStroke(new BasicStroke(11f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        waves.draw(water);
        waves.setColor(new Color(53,78,81,117));
        waves.setStroke(new BasicStroke(2.6f));
        waves.draw(water);
        for (Shape deck : bridges) {
            Rectangle2D bounds=deck.getBounds2D();
            if(!view.intersects(bounds.getX()-1,bounds.getY()-1,bounds.getWidth()+15,bounds.getHeight()+12)) continue;
            waves.translate(5.8,6.3);
            waves.setColor(new Color(55,86,94,69));
            waves.fill(deck);
            waves.translate(-5.8,-6.3);
        }
        double px=WATER_PAVILION_X, py=WATER_PAVILION_Y;
        if (view.intersects(px-28,py+17,67,39)) {
            Graphics2D mirror=(Graphics2D)waves.create();
            mirror.translate(px+2.2,py+32);
            mirror.scale(1.02,-.87);
            mirror.setComposite(java.awt.AlphaComposite.SrcOver.derive(.43f));
            FieldArchitecture.pavilion(mirror);
            mirror.dispose();
            waves.setStroke(new BasicStroke(.45f));
            for(int i=0;i<13;i++) {
                double y=py+18+i*2.3, x=px-23+(i*7)%11, drift=Math.sin(time*.55+i)*.65;
                waves.setColor(i%4==0 ? new Color(222,203,163,135) : new Color(134,171,167,190));
                waves.draw(new Line2D.Double(x+drift,y,x+10+i%8+drift,y));
                waves.draw(new Line2D.Double(x+20,y+.21,x+33+i%5,y+.21));
            }
        }
        // Sample only the visible cells. Quiet water has longer gaps than the broken light near a pier.
        int top=(int)Math.floor(view.getMinY()/9)*9, left=(int)Math.floor(view.getMinX()/28)*28;
        waves.setStroke(new BasicStroke(.29f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        for(int y=top;y<view.getMaxY();y+=9) {
            for(int col=left-28;col<view.getMaxX();col+=28) {
                int seed=Math.floorMod(Integer.rotateLeft(col*7381+y*1091,11),127);
                if(seed>48) continue;
                double x=col+seed*.49, yy=y+seed%5, drift=Math.sin(time*.58+seed)*.72;
                if (!water.contains(x,yy)) continue;
                waves.setColor(seed%5==0 ? new Color(227,221,177,106) : new Color(206,224,214,68));
                waves.draw(new java.awt.geom.QuadCurve2D.Double(x+drift,yy,x+3+drift,yy-.27,x+4+seed%9+drift,yy));
            }
        }
        waves.dispose();
    }

    private void drawBridges(Graphics2D g, Rectangle2D view) {
        for (Shape bridge : bridges) {
            if (!bridge.intersects(view)) continue;
            g.setPaint(CampusSurfaces.GRANITE);
            g.fill(bridge);

            Graphics2D border = (Graphics2D) g.create();
            border.clip(boardwalkLightingClip);
            border.setColor(new Color(220,222,208));
            border.setStroke(new BasicStroke(1.2f));
            border.draw(bridge);
            border.dispose();

            // Pale coping with slim support joints along the photographed stone walk.
            Graphics2D detail = (Graphics2D) g.create();
            detail.clip(bridge);

            Rectangle2D bounds = bridge.getBounds2D();

            detail.setColor(new Color(93, 106, 106, 92));
            detail.setStroke(new BasicStroke(0.35f));

            if (bounds.getWidth() > bounds.getHeight()) {
                for (double x = bounds.getMinX();
                     x < bounds.getMaxX();
                     x += 11) {

                    detail.draw(new Line2D.Double(
                            x, bounds.getMinY(),
                            x, bounds.getMaxY()
                    ));
                }
            } else {
                for (double y = bounds.getMinY();
                     y < bounds.getMaxY();
                     y += 11) {

                    detail.draw(new Line2D.Double(
                            bounds.getMinX(), y,
                            bounds.getMaxX(), y
                    ));
                }
            }

            detail.dispose();
        }

        // Small flush housings remain visible by day, without connecting strips or end caps.
        g.setColor(new Color(155, 141, 110));
        for (Point2D.Double light : boardwalkLights) {
            g.fill(new Ellipse2D.Double(light.x - 0.7, light.y - 0.7, 1.4, 1.4));
        }
    }

    private void drawWaterPavilion(Graphics2D graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.translate(WATER_PAVILION_X, WATER_PAVILION_Y);

        Shape roof = WATER_PAVILION_ROOF;

        g.setColor(new Color(55, 64, 57, 75));
        g.fill(AffineTransform.getTranslateInstance(2, 3).createTransformedShape(roof));
        g.clip(roof);
        FieldArchitecture.pavilion(g);
        g.dispose();
    }

    private void drawSports(Graphics2D g, Rectangle2D view) {
        TennisCourt.draw(g,view);
        if (!SOCCER_FIELD_GROUND.intersects(view)) return;
        // Green space around the athletic field
        g.setColor(new Color(123, 157, 77));

        g.fill(SOCCER_FIELD_GROUND);

        // Running track
        g.setColor(new Color(183, 116, 92));

        g.fill(new RoundRectangle2D.Double(
                1485, 230,
                153, 324,
                153, 153
        ));

        // Central lawn
        g.setColor(new Color(139, 183, 88));

        g.fill(new RoundRectangle2D.Double(
                1507, 252,
                109, 280,
                109, 109
        ));

        Graphics2D pitch=(Graphics2D)g.create();
        pitch.clip(rect(1514,303,95,180));
        for(int stripe=0;stripe<10;stripe+=2) {
            pitch.setColor(new Color(67,111,77,38));
            pitch.fill(rect(1514,303+stripe*18,95,18));
        }
        pitch.dispose();

        // Eight lanes around the existing oval.
        g.setStroke(new BasicStroke(0.65f));
        g.setColor(new Color(245, 230, 204));

        for (int i = 0; i <= 8; i++) {
            double inset = i * 2.55;
            g.draw(new RoundRectangle2D.Double(
                    1486 + inset,
                    231 + inset,
                    151 - 2*inset,
                    322 - 2*inset,
                    151 - 2*inset,
                    151 - 2*inset
            ));
        }

        // Central soccer field markings
        g.setColor(new Color(238, 242, 211));
        g.draw(rect(1514, 303, 95, 180));

        g.draw(new Line2D.Double(
                1514, 393,
                1609, 393
        ));

        g.draw(new Ellipse2D.Double(
                1545, 377, 32, 32
        ));

        // Penalty areas
        g.draw(rect(1530, 303, 63, 26));
        g.draw(rect(1530, 457, 63, 26));

        // Goals are drawn only as field markers.
        g.draw(rect(1555, 300, 13, 3));
        g.draw(rect(1546, 303, 31, 9));
        g.draw(rect(1555, 483, 13, 3));
        g.draw(rect(1546, 474, 31, 9));

    }

    private void drawParking(Graphics2D g) {
        g.setStroke(new BasicStroke(0.7f));
        g.setColor(new Color(247, 247, 235));

        for (int i = 0; i < 15; i++) {
            double y = 752 + i * 7;
            g.draw(rect(275, y, 13, 6));
        }
    }

    private void drawGroundLabels(Graphics2D g) {
        g.setFont(new Font(
                Font.SANS_SERIF,
                Font.PLAIN,
                8
        ));

        g.setColor(new Color(95, 109, 108));

        g.drawString("Duke Kunshan Square", 1234, 920);
        g.drawString("Soccer Field", 1547, 396);

        g.setFont(new Font(
                Font.SANS_SERIF,
                Font.PLAIN,
                5
        ));

        g.drawString("Academic Avenue", 1081, (float) ACADEMIC_AVENUE_Y + 2);
        g.drawString("Community Avenue", 1290, 569);
        g.drawString("Innovation Road", 558, 878);
        g.drawString("Campus Loop", 678, 1031);
        g.drawString("Water Pavilion", (float) WATER_PAVILION_X - 17,
                (float) WATER_PAVILION_Y + 26);
        g.drawString("Innovation Building Walkway", 570, 1024);
        g.drawString("Sports Complex Entrance", 1478, 696);
    }

    // =========================================================
    // Rendering: buildings
    // =========================================================

    public void drawBuildings(
            Graphics2D g,
            Rectangle2D view
    ) {
        drawBuildings(g, view, null, 1, true);
    }

    void drawBuildings(Graphics2D g, Rectangle2D view, Point2D viewer, double scale, boolean labels) {
        for (Building building : buildings) {
            if (OBSERVATORY_NAME.equals(building.name)) {
                if (view.intersects(OBSERVATORY_X - 40, OBSERVATORY_Y - 31, 80, 54)) {
                    drawObservatory(g, labels);
                }
                continue;
            }
            Rectangle2D bounds =
                    building.shape.getBounds2D();

            if (!view.intersects(
                    bounds.getX() - 5,
                    bounds.getY() - 5,
                    bounds.getWidth() + 15,
                    bounds.getHeight() + 15
            )) {
                continue;
            }

            CampusInk.buildingShadow(g, building.shape);
            boolean photoBased = CampusArchitecture.draw(g, building.name, building.shape, bounds, viewer, scale);
            if (!photoBased) {
                CampusInk.roof(g, building.shape, bounds, building.color, scale >= 3);
            }
            g.setStroke(new BasicStroke(photoBased ? .52f : .42f));
            g.setColor(new Color(67, 102, 108, 175));
            g.draw(building.shape);
            if ("Academic Building".equals(building.name)) drawBuildingPassage(g, building, academicPassage);
            if ("Conference Center".equals(building.name)) drawBuildingPassage(g, building, conferencePassage);
            if (labels) drawBuildingLabel(g, building, bounds);
        }
        for (CampusDoors.Door door : doors) {
            if (!view.intersects(door.x()-18,door.y()-18,36,36)) continue;
            var kind=LobbyArt.kind(door);
            if(kind!=null) LobbyArt.exterior(g,door,kind);
        }
    }

    private static Shape observatoryWall() {
        Path2D wall = new Path2D.Double();
        wall.moveTo(-18, -10);
        wall.lineTo(-18, 2);
        wall.curveTo(-10, 7, 10, 7, 18, 2);
        wall.lineTo(18, -10);
        wall.closePath();
        return wall;
    }

    private static Shape observatoryDome() {
        Path2D dome = new Path2D.Double();
        dome.moveTo(-18, -9);
        dome.curveTo(-18, -32, 18, -32, 18, -9);
        dome.curveTo(9, -5, -9, -5, -18, -9);
        dome.closePath();
        return dome;
    }

    private static Shape observatoryOcclusion() {
        Area solid = new Area(OBSERVATORY_PLATFORM);
        for (Shape surface : new Shape[]{OBSERVATORY_WALL, OBSERVATORY_DOME}) {
            solid.add(new Area(surface));
            solid.add(new Area(new BasicStroke(0.55f).createStrokedShape(surface)));
        }
        solid.transform(AffineTransform.getTranslateInstance(OBSERVATORY_X, OBSERVATORY_Y));
        return solid;
    }

    private void drawObservatory(Graphics2D graphics, boolean labels) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.translate(OBSERVATORY_X, OBSERVATORY_Y);

        g.setColor(new Color(41, 52, 47, 45));
        g.fill(new Ellipse2D.Double(-17, -3, 39, 16));
        g.setColor(new Color(163, 177, 166));
        g.fill(OBSERVATORY_PLATFORM);

        // Short cylindrical base beneath a broad white, overlapping all-sky dome.
        g.setPaint(new LinearGradientPaint(-18, 0, 18, 0, new float[]{0, 0.4f, 1},
                new Color[]{new Color(216, 222, 213), new Color(246, 245, 232), new Color(210, 217, 207)}));
        g.fill(OBSERVATORY_WALL);
        g.setStroke(new BasicStroke(0.55f));
        g.setColor(new Color(144, 159, 150));
        g.draw(OBSERVATORY_WALL);

        g.setPaint(new LinearGradientPaint(-13, -25, 15, -7, new float[]{0, 0.45f, 1},
                new Color[]{new Color(253, 253, 246), new Color(236, 240, 233), new Color(192, 207, 203)}));
        g.fill(OBSERVATORY_DOME);
        g.setColor(new Color(143, 161, 154));
        g.draw(OBSERVATORY_DOME);

        Path2D upperRail = new Path2D.Double();
        upperRail.moveTo(-16.5, -8.5);
        upperRail.curveTo(-15, -20, -2, -27, 9, -22);
        Path2D lowerRail = new Path2D.Double();
        lowerRail.moveTo(-16.5, -8.5);
        lowerRail.curveTo(-9, -17, 8, -20, 17, -11);
        for (Shape rail : new Shape[]{upperRail, lowerRail}) {
            g.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(112, 132, 126, 160));
            g.draw(rail);
            g.setStroke(new BasicStroke(0.45f));
            g.setColor(new Color(250, 252, 239));
            g.draw(AffineTransform.getTranslateInstance(-0.3, -0.4).createTransformedShape(rail));
        }
        g.setColor(new Color(105, 124, 120));
        g.fill(new RoundRectangle2D.Double(-18, -1, 3, 4, 0.5, 0.5));
        g.fill(new RoundRectangle2D.Double(14, -1, 3, 4, 0.5, 0.5));

        if (labels) {
            String label = "Duke Kunshan Observatory";
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 4));
            int width = g.getFontMetrics().stringWidth(label);
            g.setColor(new Color(245, 245, 230, 190));
            g.fill(new RoundRectangle2D.Double(-width / 2.0 - 2, 11, width + 4, 7, 2, 2));
            g.setColor(new Color(39, 45, 53));
            g.drawString(label, -width / 2.0f, 16);
        }
        g.dispose();
    }

    private void drawBuildingPassage(Graphics2D graphics, Building building, Area floor) {
        Graphics2D passage = (Graphics2D) graphics.create();
        passage.clip(floor);
        // The passage floor stays within the original building footprint and matches its color.
        passage.setPaint(CampusSurfaces.GRANITE);
        passage.fill(floor);
        Rectangle2D bounds = floor.getBounds2D();
        passage.setColor(building.color.darker());
        passage.setStroke(new BasicStroke(0.6f));
        passage.draw(new Line2D.Double(bounds.getMinX(), bounds.getMinY() + 0.3,
                bounds.getMaxX(), bounds.getMinY() + 0.3));
        passage.draw(new Line2D.Double(bounds.getMinX(), bounds.getMaxY() - 0.3,
                bounds.getMaxX(), bounds.getMaxY() - 0.3));
        passage.dispose();
    }

    private void drawBuildingLabel(
            Graphics2D g,
            Building building,
            Rectangle2D bounds
    ) {
        String label = building.name;

        // The main courtyard label also identifies its small northern wing.
        if ("Faculty Residence Quad".equals(label) && bounds.getHeight() < 40) return;

        if ("WHU-DUKE Research Institute".equals(label)) {
            drawResearchInstituteLabel(g, bounds);
            return;
        }

        g.setFont(new Font(
                Font.SANS_SERIF,
                Font.BOLD,
                5
        ));

        // Keep longer English names within the building's label area.
        float labelSize = 5.0f;
        while (g.getFontMetrics().stringWidth(label) > bounds.getWidth() - 8
                && labelSize > 3.0f) {
            labelSize -= 0.25f;
            g.setFont(g.getFont().deriveFont(labelSize));
        }

        float textX = (float) (
                bounds.getCenterX()
                        - g.getFontMetrics()
                        .stringWidth(label) / 2.0
        );

        float textY = "Innovation Building".equals(building.name)
                ? (float) bounds.getCenterY() + 1.7f
                : (float) bounds.getMinY() + 10;

        // Place this name on the broad northern roof section.
        if ("Conference Center".equals(label)) {
            textX = (float) (bounds.getMinX() + bounds.getWidth() * 0.25
                    - g.getFontMetrics().stringWidth(label) / 2.0);
            textY = (float) (bounds.getMinY() + bounds.getHeight() * 0.10 + 1.7);
        }

        // The service buildings have narrow upper wings; center their names on the broad lower roofs.
        if ("Service Building I".equals(label) || "Service Building II".equals(label)) {
            textY = (float) (bounds.getMinY() + bounds.getHeight() * 0.67 + 1.7);
        }

        // Light backing improves label readability over the roof texture.
        int textWidth =
                g.getFontMetrics().stringWidth(label);

        g.setColor(new Color(245, 245, 230, 165));

        g.fill(new RoundRectangle2D.Double(
                textX - 2,
                textY - 5.2,
                textWidth + 4,
                7,
                2, 2
        ));

        g.setColor(new Color(39, 45, 53));
        g.drawString(label, textX, textY);
    }

    private void drawResearchInstituteLabel(Graphics2D g, Rectangle2D bounds) {
        String[] lines = {"WHU-DUKE", "Research Institute"};
        float fontSize = 5.0f;
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 5));
        for (String line : lines) {
            while (g.getFontMetrics().stringWidth(line) > 45 && fontSize > 3.0f) {
                fontSize -= 0.25f;
                g.setFont(g.getFont().deriveFont(fontSize));
            }
        }
        int textWidth = 0;
        for (String line : lines) textWidth = Math.max(textWidth, g.getFontMetrics().stringWidth(line));

        // Center the two-line name inside the solid west wing, clear of the courtyard.
        double centerX = bounds.getMinX() + 26.5;
        float firstBaseline = (float) bounds.getCenterY() - 1.8f;
        g.setColor(new Color(245, 245, 230, 165));
        g.fill(new RoundRectangle2D.Double(centerX - textWidth / 2.0 - 2,
                firstBaseline - 5.2, textWidth + 4, 14, 2, 2));
        g.setColor(new Color(39, 45, 53));
        for (int index = 0; index < lines.length; index++) {
            float textX = (float) (centerX - g.getFontMetrics().stringWidth(lines[index]) / 2.0);
            g.drawString(lines[index], textX, firstBaseline + index * 7);
        }
    }

    // =========================================================
    // Rendering: facilities
    // =========================================================

    public void drawFacilities(
            Graphics2D g,
            Rectangle2D view
    ) {
        drawFacilities(g, view, 0, 1);
    }

    void drawFacilities(Graphics2D g, Rectangle2D view, double time, double scale) {
        for (Facility facility : facilitiesInView(view)) {
            boolean deliveryLocker = "deliveryLocker".equals(facility.type);
            boolean securityBooth = "securityBooth".equals(facility.type);
            double halfWidth = deliveryLocker || securityBooth ? 23 : 12;
            double top = deliveryLocker || securityBooth ? 30 : 15;
            if (!view.intersects(
                    facility.x - halfWidth,
                    facility.y - top,
                    halfWidth * 2,
                    top + 12
            )) {
                continue;
            }

            Graphics2D d = (Graphics2D) g.create();

            d.translate(facility.x, facility.y);
            if (!securityBooth) d.rotate(facility.angle);

            d.setStroke(new BasicStroke(0.7f));

            switch (facility.type) {
                case "securityBooth":
                    SouthGateArt.booth(d, facility.angle);
                    break;

                case "deliveryLocker":
                    drawDeliveryLocker(d);
                    break;

                case "tree":
                    CampusInk.tree(d, CampusInk.sway(facility.x, facility.y, time), facility.x, facility.y);
                    break;

                case "lamp":
                    drawLamp(d);
                    break;
                case "streetLamp":
                    CampusCourts.lamp(d);
                    break;

                case "sign":
                    drawSign(d);
                    break;

                case "flower":
                    drawFlower(d);
                    break;

                case "bin":
                    drawBin(d);
                    break;

                default:
                    break;
            }

            d.dispose();
        }

        if (view.intersects(LANDMARK_TOWER_X - 25, LANDMARK_TOWER_Y - 80, 77, 104)) {
            drawLandmarkTower(g);
        }
    }

    private void drawDeliveryLocker(Graphics2D g) {
        // A compact bank of pickup compartments with a touchscreen at the right.
        g.setColor(new Color(35, 43, 47, 55));
        g.fill(new RoundRectangle2D.Double(-17, -2, 39, 8, 2, 2));

        g.setColor(new Color(118, 128, 132));
        g.fill(rect(-18, -2, 36, 5));
        g.setColor(new Color(105, 117, 123));
        g.fill(polygon(17, -24, 21, -27, 21, -3, 17, 1));

        g.setColor(new Color(233, 177, 56));
        g.fill(new RoundRectangle2D.Double(-18, -24, 36, 25, 1.3, 1.3));
        g.setColor(new Color(255, 218, 108));
        g.fill(polygon(-18, -24, -14, -27, 21, -27, 17, -24));
        g.setColor(new Color(82, 102, 112));
        g.fill(rect(-19, -25, 38, 2.2));

        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 3));
        g.setColor(new Color(64, 70, 69));
        String label = "FOOD PICKUP";
        g.drawString(label, -g.getFontMetrics().stringWidth(label) / 2.0f, -19.1f);

        for (int row = 0; row < 4; row++) {
            for (int col = 0; col < 4; col++) {
                double x = -16.2 + col * 5.8;
                double y = -17 + row * 4.1;
                g.setColor(new Color(242, 245, 239));
                g.fill(new RoundRectangle2D.Double(x, y, 5.2, 3.6, 0.4, 0.4));
                g.setStroke(new BasicStroke(0.25f));
                g.setColor(new Color(131, 147, 149));
                g.draw(new RoundRectangle2D.Double(x, y, 5.2, 3.6, 0.4, 0.4));
                g.setColor(new Color(93, 110, 116));
                g.fill(rect(x + 4.15, y + 1.15, 0.4, 1.2));
            }
        }

        // Pickup screen, status indicator, and scanner.
        g.setColor(new Color(49, 65, 75));
        g.fill(new RoundRectangle2D.Double(8.5, -16.8, 7.3, 9.1, 0.8, 0.8));
        g.setColor(new Color(160, 218, 224));
        g.fill(rect(9.4, -15.9, 5.5, 5.8));
        g.setColor(new Color(242, 251, 250));
        g.fill(rect(10.2, -14.8, 3.9, 0.5));
        g.fill(rect(10.2, -13.4, 2.5, 0.5));
        g.setColor(new Color(78, 166, 125));
        g.fill(new Ellipse2D.Double(11.5, -9.4, 1.1, 1.1));
        g.setColor(new Color(68, 81, 86));
        g.fill(new RoundRectangle2D.Double(10, -5.6, 4.3, 2.4, 0.5, 0.5));
        g.setColor(new Color(184, 204, 207));
        g.fill(rect(10.8, -4.9, 2.7, 0.7));

        g.setStroke(new BasicStroke(0.5f));
        g.setColor(new Color(143, 114, 55));
        g.draw(new RoundRectangle2D.Double(-18, -24, 36, 25, 1.3, 1.3));
    }

    private void drawLandmarkTower(Graphics2D graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.translate(LANDMARK_TOWER_X, LANDMARK_TOWER_Y);
        SouthGateArt.tower(g, LANDMARK_TOWER_METAL);
        g.dispose();
    }

    private static Shape landmarkTowerMetal() {
        // Rounded narrow tip, flared sides, and an open arch match the reference silhouette.
        Path2D silhouette = new Path2D.Double();
        silhouette.moveTo(-17, 0);
        silhouette.curveTo(-11, -25, -6, -59, -4, -74);
        silhouette.curveTo(-3.8, -77.8, -2.5, -79.3, -.65, -78.35);
        silhouette.lineTo(-.22,-73.2);
        silhouette.lineTo(.44,-78.35);
        silhouette.curveTo(2.35,-79.0,3.75,-77.6,4,-74);
        silhouette.curveTo(6, -59, 11, -25, 17, 0);
        silhouette.closePath();

        Path2D opening = new Path2D.Double();
        opening.moveTo(-8, 1);
        opening.curveTo(-6, -7, -3, -10, 0, -11);
        opening.curveTo(3, -10, 6, -7, 8, 1);
        opening.closePath();

        Area metal = new Area(silhouette);
        metal.subtract(new Area(opening));
        return metal;
    }

    private void drawLamp(Graphics2D g) {
        g.setColor(new Color(77, 83, 88));
        g.fill(rect(-0.4, -9, 0.8, 10));

        g.setColor(new Color(242, 222, 148));
        g.fill(new Ellipse2D.Double(
                -1.4, -10.5, 2.8, 2.8
        ));
    }

    private void drawSign(Graphics2D g) {
        g.setColor(new Color(90, 92, 88));
        g.fill(rect(-0.4, -2, 0.8, 5));

        g.setColor(new Color(34, 92, 132));

        g.fill(new RoundRectangle2D.Double(
                -3.5, -5.5,
                7, 4,
                1, 1
        ));

        g.setColor(Color.WHITE);

        g.draw(new Line2D.Double(
                -2, -3.5,
                2, -3.5
        ));
    }

    private void drawFlower(Graphics2D g) {
        g.setColor(new Color(147, 137, 109));

        g.fill(new Ellipse2D.Double(
                -3.5, -3.5, 7, 7
        ));

        g.setColor(new Color(91, 144, 76));

        g.fill(new Ellipse2D.Double(
                -2.8, -2.8, 5.6, 5.6
        ));

        for (int i = 0; i < 6; i++) {
            double angle = i * Math.PI / 3;

            g.setColor(
                    i % 2 == 0
                            ? new Color(235, 168, 177)
                            : new Color(245, 217, 111)
            );

            g.fill(new Ellipse2D.Double(
                    Math.cos(angle) * 1.7 - 0.65,
                    Math.sin(angle) * 1.7 - 0.65,
                    1.3, 1.3
            ));
        }
    }

    private void drawBin(Graphics2D g) {
        g.setColor(new Color(59, 116, 109));

        g.fill(new RoundRectangle2D.Double(
                -1.1, -2.3,
                2.2, 3.2,
                0.5, 0.5
        ));

        g.setColor(new Color(41, 66, 67));
        g.fill(rect(-1.3, -2.5, 2.6, 0.7));
    }

    // =========================================================
    // Rendering: exploration fog
    // =========================================================

    public void drawFog(
            Graphics2D g,
            Rectangle2D view,
            boolean overview
    ) {
        int minX = Math.max(
                0,
                (int) Math.floor(
                        view.getMinX() / TILE
                )
        );

        int minY = Math.max(
                0,
                (int) Math.floor(
                        view.getMinY() / TILE
                )
        );

        int maxX = Math.min(
                COLS - 1,
                (int) Math.floor(
                        view.getMaxX() / TILE
                )
        );

        int maxY = Math.min(
                ROWS - 1,
                (int) Math.floor(
                        view.getMaxY() / TILE
                )
        );

        Graphics2D mapFog = (Graphics2D) g.create();
        mapFog.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        mapFog.setColor(new Color(29, 64, 72, overview ? 101 : 35));
        for (int y = minY; y <= maxY; y++) {
            int x = minX;
            while (x <= maxX) {
                int start = x;
                while (x <= maxX && !explored[x][y]) x++;
                if (x > start) mapFog.fillRect(start * TILE, y * TILE, (x - start) * TILE, TILE);
                x++;
            }
        }
        mapFog.dispose();
    }

    // =========================================================
    // Rendering: night lighting
    // =========================================================

    public void drawNight(
            Graphics2D g,
            Rectangle2D view
    ) {
        drawNight(g, view, 0);
    }

    private static final Color NIGHT_SHADE = new Color(15, 27, 65, 135);
    private static final Rectangle2D SPACE_LIGHT_POOL =
            new Rectangle2D.Double(OrbitPortal.X - 13, OrbitPortal.Y - 17, 26, 26);
    private static final RadialGradientPaint SPACE_AMBIENT = new RadialGradientPaint(
            (float) OrbitPortal.X, (float)(OrbitPortal.Y - 4), 13,
            new float[]{0, .45f, 1}, new Color[]{new Color(15,27,65,0), new Color(15,27,65,10), NIGHT_SHADE});

    public void drawNight(Graphics2D g, Rectangle2D view, double time) {
        Graphics2D night = (Graphics2D) g.create();

        night.setColor(NIGHT_SHADE);
        if (view.intersects(SPACE_LIGHT_POOL)) {
            Area ambient = new Area(view);
            ambient.subtract(new Area(SPACE_LIGHT_POOL));
            night.fill(ambient);
            night.setPaint(SPACE_AMBIENT);
            night.fill(SPACE_LIGHT_POOL);
        } else night.fill(view);

        for (Point2D.Double lamp : lamps) {
            if (!view.intersects(
                    lamp.x - 20,
                    lamp.y - 28,
                    40,
                    40
            )) {
                continue;
            }

            float radius = 19;

            Point2D center = new Point2D.Double(
                    lamp.x,
                    lamp.y - 8
            );

            night.setPaint(new RadialGradientPaint(
                    center,
                    radius,

                    new float[]{
                            0,
                            0.4f,
                            1
                    },

                    new Color[]{
                            new Color(255, 225, 137, 105),
                            new Color(255, 215, 120, 45),
                            new Color(255, 215, 120, 0)
                    }
            ));

            night.fill(new Ellipse2D.Double(
                    lamp.x - radius,
                    lamp.y - 8 - radius,
                    radius * 2,
                    radius * 2
            ));
        }

        for (CampusDoors.Door door : doors) {
            if (!view.intersects(door.x()-14,door.y()-14,28,28)) continue;
            var kind=LobbyArt.kind(door);
            if(kind!=null) LobbyArt.glow(night,door,kind);
        }
        drawBoardwalkLighting(night, view);
        drawSoccerFloodlights(night, view);
        drawTowerLighting(night, view, time);

        night.dispose();
    }

    private void drawSoccerFloodlights(Graphics2D graphics, Rectangle2D view) {
        if (!view.intersects(1454, 219, 217, 347)) return;

        for (double[] fixture : SOCCER_FLOODLIGHTS) {
            double direction = Math.atan2(fixture[3] - fixture[1], fixture[2] - fixture[0]);
            Graphics2D beam = (Graphics2D) graphics.create();
            // Keep the illumination on the field and track, clear of buildings and paths.
            beam.clip(SOCCER_FIELD_GROUND);
            beam.translate(fixture[0], fixture[1]);
            beam.rotate(direction);
            // A cached alpha gradient feathers both the cone's sides and its distant end.
            beam.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            AffineTransform imageTransform = AffineTransform.getTranslateInstance(0, -FLOODLIGHT_HALF_WIDTH);
            imageTransform.scale(1.0 / FLOODLIGHT_RESOLUTION, 1.0 / FLOODLIGHT_RESOLUTION);
            beam.drawImage(SOCCER_FLOODLIGHT_BEAM, imageTransform, null);
            beam.dispose();

            Graphics2D head = (Graphics2D) graphics.create();
            head.translate(fixture[0], fixture[1]);
            head.setPaint(new RadialGradientPaint(0, 0, 12,
                    new float[]{0, 0.2f, 1},
                    new Color[]{new Color(255, 255, 255, 180), new Color(255, 255, 255, 65),
                            new Color(255, 255, 255, 0)}));
            head.fill(new Ellipse2D.Double(-12, -12, 24, 24));
            head.rotate(direction);
            head.setColor(new Color(255, 255, 255, 250));
            head.fill(new RoundRectangle2D.Double(-1.4, -3.2, 2.8, 6.4, 0.8, 0.8));
            head.dispose();
        }
    }

    private static BufferedImage soccerFloodlightBeam() {
        BufferedImage image = new BufferedImage(FLOODLIGHT_REACH * FLOODLIGHT_RESOLUTION,
                FLOODLIGHT_HALF_WIDTH * 2 * FLOODLIGHT_RESOLUTION, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < image.getWidth(); x++) {
            double progress = (x + 0.5) / image.getWidth();
            double halfWidth = 1.6 + (FLOODLIGHT_HALF_WIDTH - 1.6) * progress;
            double intensity = progress < 0.16 ? 0.7 + 0.3 * progress / 0.16
                    : progress < 0.55 ? 1 - 0.35 * (progress - 0.16) / 0.39
                    : 0.65 * (1 - progress) / 0.45;
            for (int y = 0; y < image.getHeight(); y++) {
                double offset = Math.abs((y + 0.5) / FLOODLIGHT_RESOLUTION - FLOODLIGHT_HALF_WIDTH);
                double edge = Math.max(0, Math.min(1, (halfWidth - offset) / Math.max(1, halfWidth * 0.4)));
                edge = edge * edge * (3 - 2 * edge);
                int alpha = (int) Math.round(80 * intensity * edge);
                image.setRGB(x, y, (alpha << 24) | 0x00ffffff);
            }
        }
        return image;
    }

    private void drawTowerLighting(Graphics2D graphics, Rectangle2D view, double time) {
        if (!view.intersects(LANDMARK_TOWER_X - 5, LANDMARK_TOWER_Y - 80, 10, 70)) return;

        // Slowly crossfade the center strip through six colors, with a gentle pulse in brightness.
        double phase = Math.max(0, time) / 2.8;
        int index = (int) (phase % TOWER_LIGHT_COLORS.length);
        double blend = phase - Math.floor(phase);
        blend = blend * blend * (3 - 2 * blend);
        Color from = TOWER_LIGHT_COLORS[index];
        Color to = TOWER_LIGHT_COLORS[(index + 1) % TOWER_LIGHT_COLORS.length];
        int red = (int) Math.round(from.getRed() + (to.getRed() - from.getRed()) * blend);
        int green = (int) Math.round(from.getGreen() + (to.getGreen() - from.getGreen()) * blend);
        int blue = (int) Math.round(from.getBlue() + (to.getBlue() - from.getBlue()) * blend);
        double pulse = 0.55 + 0.45 * (0.5 + 0.5 * Math.sin(time * Math.PI * 2 / 2.4));

        Graphics2D light = (Graphics2D) graphics.create();
        light.translate(LANDMARK_TOWER_X, LANDMARK_TOWER_Y);
        light.clip(LANDMARK_TOWER_METAL);
        Shape strip = new Line2D.Double(0, -76.5, 0, -12);
        float[] widths = {7, 4, 2, 1};
        int[] alphas = {22, 60, 135, 250};
        for (int i = 0; i < widths.length; i++) {
            light.setStroke(new BasicStroke(widths[i], BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            light.setColor(new Color(red, green, blue, (int) Math.round(alphas[i] * pulse)));
            light.draw(strip);
        }
        light.dispose();
    }

    private void drawBoardwalkLighting(Graphics2D graphics, Rectangle2D view) {
        if (!boardwalkLightingClip.intersects(view)) {
            return;
        }
        Graphics2D glow = (Graphics2D) graphics.create();
        glow.clip(boardwalkLightingClip);
        for (Point2D.Double light : boardwalkLights) {
            float radius = 2.7f;
            if (!view.intersects(light.x - radius, light.y - radius, radius * 2, radius * 2)) continue;
            glow.setPaint(new RadialGradientPaint(light, radius, new float[]{0, 0.3f, 1}, new Color[]{
                    new Color(255, 225, 149, 155), new Color(255, 218, 123, 65), new Color(255, 218, 123, 0)
            }));
            glow.fill(new Ellipse2D.Double(light.x - radius, light.y - radius, radius * 2, radius * 2));
            glow.setColor(new Color(255, 242, 193, 250));
            glow.fill(new Ellipse2D.Double(light.x - 0.5, light.y - 0.5, 1, 1));
        }
        glow.dispose();
        Graphics2D reflections=(Graphics2D)graphics.create();
        reflections.clip(water);
        // A handful of upright glints below deck fixtures, broken by unlit water.
        for(int i=0;i<boardwalkLights.size();i+=5) {
            Point2D.Double lamp=boardwalkLights.get(i);
            if(!view.intersects(lamp.x-1.5,lamp.y,3,12)) continue;
            for(int k=0;k<5;k++) {
                double w=1.15-k*.12;
                reflections.setColor(new Color(251,206,134,134-k*20));
                reflections.fill(new Ellipse2D.Double(lamp.x-w/2+Math.sin(i+k)*.34,lamp.y+1.6+k*1.9,w,1.25));
            }
        }
        reflections.dispose();
    }

    // =========================================================
    // Rendering: collision debug boxes
    // =========================================================

    public void drawCollision(
            Graphics2D g,
            Rectangle2D view
    ) {
        Graphics2D debug = (Graphics2D) g.create();

        debug.setStroke(new BasicStroke(0.5f));
        debug.setColor(new Color(255, 20, 65, 180));

        for (Shape shape : solids) {
            Rectangle2D bounds = shape.getBounds2D();

            if (bounds.intersects(view)) {
                debug.draw(shape);
            }
        }

        debug.dispose();
    }

    // =========================================================
    // Basic shape helpers
    // =========================================================

    private static Rectangle2D rect(
            double x,
            double y,
            double width,
            double height
    ) {
        return new Rectangle2D.Double(
                x, y,
                width, height
        );
    }

    private static Path2D polygon(double... points) {
        Path2D result = path(points);
        result.closePath();
        return result;
    }

    private static Path2D path(double... points) {
        if (points.length < 4 || points.length % 2 != 0) {
            throw new IllegalArgumentException(
                    "Path coordinates must contain at least two points "
                            + "and must be supplied as x, y pairs."
            );
        }

        Path2D result = new Path2D.Double();

        result.moveTo(
                points[0],
                points[1]
        );

        for (int i = 2; i < points.length; i += 2) {
            result.lineTo(
                    points[i],
                    points[i + 1]
            );
        }

        return result;
    }
}

