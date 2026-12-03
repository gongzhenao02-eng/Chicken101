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

    private static final Shape CONFERENCE_CENTER_PASSAGE = rect(320, 641, 96, 10);
    private static final Shape ACADEMIC_PASSAGE_ROUTE = rect(638, 641, 180, 10);
    private static final double WATER_PAVILION_X = 473;
    private static final double WATER_PAVILION_Y = 672;

    private static final Shape WATER_PAVILION_ROOF = polygon(
            -27, -12, -17, -18, 17, -18, 27, -12,
            27, 12, 17, 18, -17, 18, -27, 12
    );

    private static final Shape SOCCER_FIELD_GROUND = new RoundRectangle2D.Double(
            1475, 219, 174, 347, 174, 174);
    private static final double FIELD_LAMP_HEAD_HEIGHT = 9.1;
    private record FieldLight(double x, double y, double direction) {}
    private final Area fieldIllumination = CampusGeometryData.groundKind("track");
    private final List<FieldLight> fieldLights = new ArrayList<>();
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
    private static final Shape OBSERVATORY_FOOTPRINT = new Ellipse2D.Double(
            OBSERVATORY_X - 18, OBSERVATORY_Y - 7, 36, 16);
    public static final int COLS =
            (WIDTH + TILE - 1) / TILE;

    public static final int ROWS =
            (HEIGHT + TILE - 1) / TILE;

    // =========================================================
    // Public world data
    // =========================================================

    public final List<Building> buildings = new ArrayList<>();
    final Building pavilion;
    private final ModelRoofRenderer roofRenderer = new ModelRoofRenderer();
    private CampusDepthMode actorProjection = CampusDepthMode.SUBTLE;
    public final List<Place> places = new ArrayList<>();
    public final List<Facility> facilities = new ArrayList<>();
    private final List<Facility> facilitiesByDepth;
    private final CampusGardens gardens;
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

    private final List<Shape> bridges = new ArrayList<>();

    private final Area lake = new Area();
    private final Area lawns = new Area();
    private final List<ResidenceCourtyard> residenceCourtyards = new ArrayList<>();
    private final Area conferencePassage = new Area();
    private final Area academicPassage = new Area();
    private final Area passageApproaches = new Area();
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
        /** Reference plan used by existing interior scenes, doors and saved identifiers. */
        public final Shape legacyShape;
        public final Color color;

        public Building(
                String name,
                Shape shape,
                Color color
        ) {
            this(name, shape, color, shape);
        }

        Building(String name, Shape shape, Color color, Shape legacyShape) {
            this.name = name;
            this.shape = shape;
            this.legacyShape = legacyShape;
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
        List<Shape> calibrationAreas() { return java.util.Collections.unmodifiableList(interactionAreas); }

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
        campus = CampusGeometryData.ground("Campus | plinth");
        playable = CampusPerimeter.playable(campus);
        perimeterFence = CampusPerimeter.fence(campus);
        perimeterRails = CampusPerimeter.rails(campus,perimeterFence);
        solids.add(perimeterFence);

        Shape originalPavilion = AffineTransform.getTranslateInstance(473, 672)
                .createTransformedShape(WATER_PAVILION_ROOF);
        pavilion = measuredBuilding("Water Pavilion", originalPavilion, new Color(156, 114, 85));
        buildTerrain();
        buildBuildings();
        solids.add(pavilion.shape);
        alignLakeShore();
        buildLawns();
        buildResidenceCourtyards();
        buildBoardwalkLights();
        buildPlaces();
        buildLandmarks();
        registerPlaces();
        bindPlaceInteractionAreas();

        /*
         * Create NPCs before facilities
         * to prevent trees and other objects from overlapping them.
         */
        CampusTerrain.addFurnitureSolids(solids);
        buildNPCs();
        buildFacilities();
        buildCats();
        doors = CampusDoors.build(this, pavilion);
        clubRepresentatives = buildClubRepresentatives();
        gardens = new CampusGardens(this,solids);
        facilitiesByDepth = facilities.stream().sorted(Comparator.comparingDouble(item -> item.y)).toList();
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
        ClubStands stands = new ClubStands(campus.getBounds2D(),bridges);
        var profiles = ClubRepresentative.loadProfiles();
        // Reserve contiguous space by the shared CCTE entrance before other roadside clubs.
        var assignment = profiles.stream().sorted(Comparator.comparing(
                p -> !ClubRepresentative.CCTE_ENTRANCE.equals(p.location()))).toList();
        for (var profile : assignment) {
            String anchorName = ClubRepresentative.CCTE_ENTRANCE.equals(profile.location()) ? "Community Center E" : profile.location();
            Place anchor = places.stream().filter(place -> place.name.equals(anchorName)).findFirst()
                    .orElseThrow(() -> new IllegalStateException("Unknown club location: " + anchorName));
            Point2D.Double position = findClubStand(stands, anchor, representatives);
            var representative = new ClubRepresentative(profile, position.x, position.y);
            representatives.add(representative);
            solids.add(representative.collision);
        }
        representatives.sort(Comparator.comparingInt(r->profiles.indexOf(r.profile)));
        return List.copyOf(representatives);
    }

    private Point2D.Double findClubStand(ClubStands stands, Place anchor, List<ClubRepresentative> placed) {
        for (Point2D.Double point : stands.around(anchor.x, anchor.y)) {
            if (passageApproaches.intersects(point.x-4,point.y-4,8,8)) continue;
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
        lake.add(new Area(CampusGeometryData.ground("Water | north reflecting pond")));
        lake.add(new Area(CampusGeometryData.ground("Water | south planted pond")));
        water.add(CampusGeometryData.groundKind("water"));
        for (Shape pool : CampusTerrain.innovationPools()) water.add(new Area(pool));
        for (var ground : CampusGeometryData.grounds()) {
            if (ground.kind().equals("boardwalk") || ground.kind().equals("pavilion_deck")) {
                bridges.add(ground.shape());
            }
        }
        // The measured slot in the north basin is a narrow, continuous pedestrian causeway.
        bridges.add(CampusTerrain.modelPath(3.16, -211.45, 20.9, -211.45, 86.35));
        bridges.add(CampusTerrain.modelPath(4.6, -238.2, 21.9, -154.8, 21.9));
        // The west gameplay threshold needs a turning landing between its narrow eave and the stone causeway.
        bridges.add(CampusTerrain.modelPath(4.4, -211.3, 15.7, -216.6, 15.7, -216.6, 21.9));
        bridges.add(CampusTerrain.modelPath(5.0, -196.2, 21.8, -196.2, 28.1));
        solids.add(water);
    }

    private void alignLakeShore() {
        for (Shape bridge : bridges) water.subtract(new Area(bridge));
    }

    private void buildLawns() {
        lawns.add(CampusGeometryData.groundKind("lawn"));
    }

    private void buildBoardwalkLights() {
        Area deck = new Area();
        for (Shape bridge : bridges) {
            deck.add(new Area(bridge));
        }
        Shape pavilionShape = pavilion.shape;
        // Keep ground lights on the connected boardwalk, clear of the pavilion corners.
        deck.subtract(new Area(pavilionShape));

        boardwalkLights.addAll(CampusTerrain.deckLights());
        boardwalkLightingClip.add(new Area(deck));
        boardwalkLightingClip.add(new Area(new BasicStroke(
                7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND
        ).createStrokedShape(deck)));
        for (Building building : buildings) {
            boardwalkLightingClip.subtract(new Area(building.shape));
        }
        boardwalkLightingClip.subtract(new Area(conferencePassage));
        boardwalkLightingClip.subtract(new Area(academicPassage));
        boardwalkLightingClip.subtract(new Area(pavilionShape));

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
        conferenceCenter.subtract(new Area(CONFERENCE_CENTER_PASSAGE));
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
        Building building = measuredBuilding(name, shape, color);
        buildings.add(building);
        Area passage = switch(name) {
            case "Conference Center" -> conferencePassage;
            case "Academic Building" -> academicPassage;
            default -> null;
        };
        if (passage == null) {
            solids.add(building.shape);
        } else {
            // The existing game's covered public crossing follows the registered east-west causeway.
            // The source envelope remains available for roof rendering and survey measurements.
            passage.add(new Area(CampusTerrain.modelPath(4.6,-322,21.9,-60,21.9)));
            passage.intersect(new Area(building.shape));
            Rectangle2D extent=passage.getBounds2D();
            passageApproaches.add(new Area(rect(extent.getX()-9,extent.getY()-2,extent.getWidth()+18,extent.getHeight()+4)));
            Area solid = new Area(building.shape);
            solid.subtract(passage);
            solids.add(solid);
        }
    }

    Shape coveredPassage(Building building) {
        return switch (building.name) {
            case "Conference Center" -> conferencePassage;
            case "Academic Building" -> academicPassage;
            default -> EMPTY_PASSAGE;
        };
    }

    private static final Shape EMPTY_PASSAGE = new Path2D.Double();

    private static Building measuredBuilding(String name, Shape legacy, Color color) {
        var plan = CampusGeometryData.layer(name, legacy);
        if (plan == null) throw new IllegalStateException("Missing campus survey for " + name);
        return new Building(name, plan.footprint(), color, legacy);
    }

    private static Point2D.Double registerPoint(double x, double y, Rectangle2D old, Rectangle2D current) {
        return new Point2D.Double(
                current.getCenterX() + (x-old.getCenterX()) * current.getWidth()/old.getWidth(),
                current.getCenterY() + (y-old.getCenterY()) * current.getHeight()/old.getHeight());
    }

    private void registerPlaces() {
        for (int i = 0; i < places.size(); i++) {
            Place old = places.get(i);
            Point2D.Double point = null;
            Building closest = null;
            for (Building b : buildings) {
                if (!b.name.equals(old.name) && !b.name.startsWith(old.name + " ")) continue;
                if (closest == null || distanceToBounds(old.x, old.y, b.legacyShape) <
                        distanceToBounds(old.x, old.y, closest.legacyShape)) closest = b;
            }
            if (closest != null) point = registerPoint(old.x, old.y, closest.legacyShape.getBounds2D(), closest.shape.getBounds2D());
            String type = switch (old.name) {
                case "Water Pavilion" -> "pavilion_deck";
                case "Soccer Field" -> "pitch";
                case "Tennis Courts" -> "tennis_north";
                case "Outdoor Basketball Court" -> "basketball";
                default -> null;
            };
            if (type != null) {
                Rectangle2D ground = CampusGeometryData.groundKind(type).getBounds2D();
                point = new Point2D.Double(ground.getCenterX(),ground.getCenterY());
            }
            if (point != null) {
                point = freeFooting(point.x,point.y,Player.RADIUS + 1);
                places.set(i, new Place(old.name,old.description,point.x,point.y,old.displayTitle,
                        old.imagePaths,old.promotionalImages));
            }
        }
    }

    private static double distanceToBounds(double x, double y, Shape shape) {
        var b = shape.getBounds2D();
        return Math.hypot(Math.max(0,Math.max(b.getMinX()-x,x-b.getMaxX())),
                Math.max(0,Math.max(b.getMinY()-y,y-b.getMaxY())));
    }

    private Point2D.Double freeFooting(double x,double y,double radius) {
        if (!blocked(x,y,radius)) return new Point2D.Double(x,y);
        for (int distance=2; distance <= 240; distance+=2) {
            int samples = Math.max(12, distance*2);
            for (int i=0;i<samples;i++) {
                double angle = 2*Math.PI*i/samples;
                double px=x+distance*Math.cos(angle), py=y+distance*Math.sin(angle);
                if (!blocked(px,py,radius)) return new Point2D.Double(px,py);
            }
        }
        throw new IllegalStateException("No exterior footing near " + x + ", " + y);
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
        solids.add(CampusGeometryData.entry("Tower").footprint());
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
                case "Soccer Field" -> place.addInteractionArea(CampusGeometryData.groundKind("track"));
                case "Tennis Courts" -> {
                    place.addInteractionArea(CampusGeometryData.groundKind("tennis_north"));
                    place.addInteractionArea(CampusGeometryData.groundKind("tennis_south"));
                }
                case "Outdoor Basketball Court" -> place.addInteractionArea(CampusGeometryData.groundKind("basketball"));
                case "Water Pavilion" -> place.addInteractionArea(pavilion.shape);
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
        String anchor = switch (profile.id) {
            case "conference_1" -> "02";
            case "library_1","library_2" -> "11";
            case "wdr_1" -> "09";
            case "innovation_1","innovation_2" -> "03";
            case "academic_1" -> "01";
            case "ccte_1" -> "13E";
            case "community_west_1" -> "13W";
            case "sports_1" -> "12";
            case "employee_1" -> "07ABC";
            default -> null;
        };
        var position = actorPosition(anchor,x,y);
        if (profile.id.equals("field_1")) position = trackPosition(x,y);
        position = freeFooting(position.x,position.y,2.8);
        x=position.x;
        y=position.y;

        NPC npc = new NPC(profile, female, x, y);

        if ("community_west_1".equals(npc.id)) {
            // Follow the south apron, round the west side, and return from the north apron.
            // Define the route before landscaping so trees and facilities leave it clear.
            npc.setPatrolRoute(actorRoute(npc,anchor,false,1000,681,990,671,990,602,1000,592,1160,592));
        } else if ("wdr_1".equals(npc.id)) {
            // Walk from the south entrance around the west, north, and east sides.
            // Reserve the full loop before landscaping, including the return to her start.
            npc.setWalkingLoop(actorRoute(npc,anchor,true,833,1018,833,824,984,824,984,1018));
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
            for (int i=0;i<route.length;i+=2) {
                var point = trackPosition(route[i],route[i+1]);
                route[i]=point.x;
                route[i+1]=point.y;
            }
            npc.setJoggingRoute(route);
        }

        npcs.add(npc);

        // The shared footprint follows the NPC's feet as they move.
        solids.add(npc.collisionShape());
    }

    private Point2D.Double actorPosition(String anchor,double x,double y) {
        if (anchor != null) {
            for (Building b : buildings) if (CampusGeometryData.layer(b).id().equals(anchor)) {
                return registerPoint(x,y,b.legacyShape.getBounds2D(),b.shape.getBounds2D());
            }
        }
        return new Point2D.Double(x,y);
    }

    private static Point2D.Double trackPosition(double x,double y) {
        return registerPoint(x,y,SOCCER_FIELD_GROUND.getBounds2D(),CampusGeometryData.groundKind("track").getBounds2D());
    }

    private double[] actorRoute(NPC npc,String anchor,boolean loop,double... stops) {
        var grid=new NavigationService.Grid(WIDTH,HEIGHT,4,navigationCollision());
        var home=new CampusTargets.Point(npc.x,npc.y);
        var from=home;
        var vertices=new ArrayList<CampusTargets.Point>();
        for (int i=0;i<stops.length+(loop ? 2 : 0);i+=2) {
            boolean closing=i==stops.length;
            var to=home;
            if (!closing) {
                var site=actorPosition(anchor,stops[i],stops[i+1]);
                to=CampusTargets.Point.of(freeFooting(site.x,site.y,2.8));
            }
            var leg=grid.find(from,List.of(to));
            if (leg==null) throw new IllegalStateException("No walkable patrol leg for "+npc.name+" to "+to);
            // The NPC already owns its home waypoint, including the closing edge on loops.
            vertices.addAll(leg.subList(1,leg.size()-(closing ? 1 : 0)));
            from=to;
        }
        double[] coordinates=new double[vertices.size()*2];
        for(int i=0;i<vertices.size();i++) {
            coordinates[2*i]=vertices.get(i).x();
            coordinates[2*i+1]=vertices.get(i).y();
        }
        return coordinates;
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
        var point = freeFooting(x,y,CampusCat.RADIUS);
        cats.add(new CampusCat(name, point.x, point.y, coat, whitePatches, 20261002L + cats.size()));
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
            CampusTerrain.drawFurnitureFront(body, character.feetY, character.bounds);

            if (perimeterFence.intersects(character.bounds.getX() - 1, character.bounds.getY(),
                    character.bounds.getWidth() + 2, character.bounds.getHeight() + 4)) {
                for (CampusRail rail : perimeterRails) rail.paint(body, character.feetY, character.bounds);
            }
            body.dispose();
        }

    }

    void drawWalkShadows(Graphics2D ground, Rectangle2D view, Player player) {
        for (NPC npc : npcs) {
            if (view.contains(npc.x,npc.y)) CampusSunset.castPerson(ground,npc.x,npc.y,3.3);
        }
        for (ClubRepresentative representative : clubRepresentatives) {
            if (view.contains(representative.x,representative.y))
                CampusSunset.castPerson(ground,representative.x,representative.y,3.3);
        }
        CampusSunset.castPerson(ground,player.x,player.y,3.5);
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
        if (y < LANDMARK_TOWER_Y+2.3 && bounds.intersects(LANDMARK_TOWER_X-22,LANDMARK_TOWER_Y-58,44,75)) {
            var metal = LandmarkTower.metal(actorProjection);
            if (metal.intersects(bounds)) {
                visible = new Area(bounds);
                visible.subtract(new Area(metal));
            }
        }
        if (y < OrbitPortal.Y && OrbitPortal.silhouette().intersects(bounds)) {
            if (visible == null) visible = new Area(bounds);
            visible.subtract(new Area(OrbitPortal.silhouette()));
        }

        for (Facility facility : facilitiesInView(bounds)) {
            if (facility instanceof CampusGardens.Prop p && y<p.y && p.bounds.intersects(bounds)) {
                if (visible==null) visible=new Area(bounds);
                visible.subtract(new Area(p.mask));
            }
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

        // Keep contact at the registered ground edge, including courtyard holes and elevated eaves.
        for (Building building : buildings) {
            visible = clipBuilding(visible, building, y, bounds);
        }
        visible = clipBuilding(visible, pavilion, y, bounds);
        if(actorProjection==CampusDepthMode.OBLIQUE) {
            for (CampusDoors.Door door:doors) if(LibraryCanopy.at(door)){
                Shape cover=LibraryCanopy.cover(door,bounds,y);
                if(cover!=null){
                    if(visible==null)visible=new Area(bounds);
                    visible.subtract(new Area(cover));
                }
            }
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
        // Track floodlight masts are not separately named in this model. Preserve
        // the existing diagonal pair at the same relative points around the measured track.
        fieldIllumination.add(CampusGeometryData.groundKind("pitch"));
        registerFieldLight(1468,290,1580,426);
        registerFieldLight(1657,515,1540,360);
        for (var fixture : CampusTerrain.fixtures()) {
            var p = fixture.point();
            if (fixture.type().equals("tree")) {
                if (!campus.contains(p) || (!lawns.contains(p) && CampusTerrain.isPaved(p)) || nearRoad(p.x,p.y,2)) continue;
                tryFacility("tree", p.x, p.y, 0, 1.15);
            } else {
                // Surveyed court poles share their footline with perimeter fences.
                // Keep the lamp in that location even when the fence already supplies collision.
                addFacility(fixture.type(), p.x, p.y, 0, .24);
            }
        }
    }

    private void registerFieldLight(double x,double y,double targetX,double targetY) {
        Rectangle2D old=SOCCER_FIELD_GROUND.getBounds2D(), measured=fieldIllumination.getBounds2D();
        var foot=registerPoint(x,y,old,measured);
        var target=registerPoint(targetX,targetY,old,measured);
        double direction=Math.atan2(target.y-foot.y+FIELD_LAMP_HEAD_HEIGHT,target.x-foot.x);
        fieldLights.add(new FieldLight(foot.x,foot.y,direction));
        addFacility("fieldLamp",foot.x,foot.y,0,.48);
    }

    private void tryFacility(
            String type,
            double x,
            double y,
            double angle,
            double radius
    ) {
        if (nearPlace(x, y, 5) || CampusPerimeter.nearGateWalk(x, y)
                || passageApproaches.intersects(x-2,y-2,4,4)) {
            return;
        }

        if (nearNPC(x, y, 7)) {
            return;
        }

        if (pavilion.shape.contains(x, y)) return;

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

    List<CampusRail> streetRails() { return java.util.Collections.unmodifiableList(perimeterRails); }

    boolean waterInView(Rectangle2D view) { return water.intersects(view); }

    void streetGround(Graphics2D g) {
        var all=new Rectangle2D.Double(0,0,WIDTH,HEIGHT);
        g.setColor(new Color(219,227,194));g.fill(all);
        CampusPerimeter.drawStreets(g);
        CampusTerrain.draw(g,campus);CampusTerrain.drawLawns(g,lawns,all,1);
        CampusPlanting.beds(g,all);CampusPerimeter.drawApproaches(g);
        drawWater(g,all,0);drawBridges(g,all);gardens.paving(g,all);
        drawTreeShadows(g,all,0);
    }

    void drawTerrain(Graphics2D g, Rectangle2D view, double time, Point2D viewer, double scale) {
        drawTerrain(g, view, time, viewer, scale, false);
    }

    void drawTerrain(Graphics2D g, Rectangle2D view, double time, Point2D viewer, double scale, boolean sunset) {
        drawTerrain(g,view,time,viewer,scale,sunset,view);
    }

    void drawTerrain(Graphics2D g, Rectangle2D view, double time, Point2D viewer, double scale, boolean sunset,
                     Rectangle2D repaintArea) {
        drawTerrain(g, view, view, time, viewer, scale, sunset);
    }

    void drawTerrain(Graphics2D g, Rectangle2D view, Rectangle2D repaintArea,
                     double time, Point2D viewer, double scale, boolean sunset) {
        g.setColor(new Color(219, 227, 194));
        g.fill(repaintArea);

        CampusPerimeter.drawStreets(g);

        CampusTerrain.draw(g, campus, sunset, repaintArea);
        CampusTerrain.drawLawns(g, lawns, view, scale);
        CampusPlanting.beds(g, view);
        CampusPerimeter.drawApproaches(g);
        drawWater(g, view, time, sunset);
        drawBridges(g, view);
        if(viewer!=null) gardens.paving(g,view);
        CampusTerrain.drawFurnitureFront(g, Double.NEGATIVE_INFINITY, view);
        for (CampusDoors.Door door : doors) {
            if (!view.intersects(door.x()-14, door.y()-14, 28,28)) continue;
            var kind=LobbyArt.kind(door);
            if (kind!=null) LobbyArt.approach(g,door,kind);
            if (LibraryCanopy.at(door)) LibraryCanopy.steps(g,door);
        }

        g.setColor(new Color(112, 126, 119));
        g.fill(perimeterFence);
        for (CampusRail rail : perimeterRails) rail.paint(g,Double.NEGATIVE_INFINITY,view);

        if (viewer == null) drawGroundLabels(g);
    }

    void drawTreeShadows(Graphics2D graphics, Rectangle2D view, double time) {
        drawTreeShadows(graphics, view, time, false);
    }

    void drawTreeShadows(Graphics2D graphics, Rectangle2D view, double time, boolean sunset) {
        for (Facility facility : facilitiesInView(view)) {
            if(facility instanceof CampusGardens.Prop p && view.intersects(p.x-16,p.y-12,42,34)) {
                if (sunset) {
                    double height = Math.min(10, Math.max(1,p.bounds.getHeight() * .68));
                    CampusSunset.castPerson(graphics,p.x,p.y,height);
                } else p.sprite.paint(graphics,p.x,p.y,true);
                graphics.setColor(new Color(57,66,55,57));
                double width=Math.min(6,p.bounds.getWidth()*.55);
                graphics.fill(new Ellipse2D.Double(p.x-width*.5,p.y-.28,width,.74));
            }
            if ("tree".equals(facility.type)
                    && view.intersects(facility.x - 10, facility.y - 15, 36, 32)) {
                CampusInk.treeShadow(graphics, facility.x, facility.y,
                        CampusInk.sway(facility.x, facility.y, time), sunset);
                CampusPlanting.treeFloor(graphics,facility.x,facility.y);
            }
        }
    }

    private void drawWater(
            Graphics2D g,
            Rectangle2D view,
            double time
    ) {
        drawWater(g, view, time, false);
    }

    private void drawWater(Graphics2D g, Rectangle2D view, double time, boolean sunset) {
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
        // Sample only the visible cells. Quiet water has longer gaps than the broken light near a pier.
        int top=(int)Math.floor(view.getMinY()/9)*9, left=(int)Math.floor(view.getMinX()/28)*28;
        waves.setStroke(new BasicStroke(.29f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        for(int y=top;y<view.getMaxY();y+=9) {
            for(int col=left-28;col<view.getMaxX();col+=28) {
                int seed=Math.floorMod(Integer.rotateLeft(col*7381+y*1091,11),127);
                if(seed>48) continue;
                double x=col+seed*.49, yy=y+seed%5, drift=Math.sin(time*.58+seed)*.72;
                if (!water.contains(x,yy)) continue;
                double distance = Math.abs(yy - (658 - (x-455)*.38));
                if (sunset && distance < 28 && seed % 3 != 0) {
                    waves.setColor(new Color(245,205,136,(int)(120*(1-distance/30))));
                } else waves.setColor(seed%5==0 ? new Color(227,221,177,106) : new Color(206,224,214,68));
                waves.draw(new java.awt.geom.QuadCurve2D.Double(x+drift,yy,x+3+drift,yy-.27,x+4+seed%9+drift,yy));
            }
        }
        CampusTerrain.drawPondPlants(waves,view);
        waves.dispose();
    }

    private void drawBridges(Graphics2D g, Rectangle2D view) {
        for (Shape bridge : bridges) {
            if (!bridge.intersects(view)) continue;
            boolean timber=bridge==CampusGeometryData.ground("West | timber landing and two linked approaches")
                    || bridge==CampusGeometryData.ground("East | timber landing and two linked approaches");
            g.setPaint(timber ? new Color(156,133,107) : CampusSurfaces.GRANITE);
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
                     x += timber ? 1.7 : 11) {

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

    private void drawGroundLabels(Graphics2D g) {
        g.setColor(new Color(65, 78, 71));
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 7));
        CampusTerrain.label(g, "Duke Kunshan Square", "Duke Kunshan Square | south lawn");
        CampusTerrain.label(g, "Soccer Field", "Athletics | full-size football pitch");
        CampusTerrain.label(g, "Academic Avenue", "Academic Avenue | community plaza");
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
        drawBuildings(g, view, viewer, scale, labels,
                labels ? CampusDepthMode.FLAT : CampusDepthMode.SUBTLE, false);
    }

    private Area clipBuilding(Area visible, Building building, double y, Rectangle2D bounds) {
        var model = CampusGeometryData.layer(building);
        Shape outline = model == null ? building.shape : model.outline();
        Rectangle2D extent = outline.getBounds2D();
        if (y >= extent.getMaxY()) return visible;
        var oblique = ObliqueBuildings.forModel(model,actorProjection);
        Rectangle2D projected = oblique == null ? extent : oblique.bounds;
        if (!bounds.intersects(projected.getX()-12,projected.getY()-12,
                projected.getWidth()+24,projected.getHeight()+24)) return visible;
        CampusDepthMode fallback = actorProjection==CampusDepthMode.OBLIQUE ? CampusDepthMode.ENHANCED : actorProjection;
        Shape cover = oblique!=null ? oblique.inFrontOf(bounds,y) : model == null ? building.shape : roofRenderer.silhouette(model,fallback);
        if (cover==null || !cover.intersects(bounds)) return visible;
        double feetX=bounds.getCenterX();
        if (coveredPassage(building).contains(feetX,y)) return visible;
        for (var door : doors) {
            if (door.building()!=building) continue;
            // A named threshold can sit beneath a measured cantilever. The active
            // side uses the same seven-unit exit landing as the automatic door.
            double dx=feetX-door.x(), dy=y-door.y();
            double depth=dx*door.side().dx+dy*door.side().dy;
            double across=dx*door.side().dy-dy*door.side().dx;
            if (depth>=-.5 && depth<=12 && Math.abs(across)<=6.2) return visible;
        }
        if (visible == null) visible = new Area(bounds);
        visible.subtract(new Area(cover));
        return visible;
    }

    void drawBuildings(Graphics2D g, Rectangle2D view, Point2D viewer, double scale, boolean labels,
                       CampusDepthMode mode, boolean night) {
        drawBuildings(g,view,viewer,scale,labels,mode,night,false);
    }

    void drawBuildings(Graphics2D g, Rectangle2D view, Point2D viewer, double scale, boolean labels,
                       CampusDepthMode mode, boolean night, boolean sunset) {
        if (!labels) actorProjection = mode;
        for (Building building : buildings) {
            drawBuilding(g,view,viewer,scale,labels,mode,night,sunset,building);
        }
        drawBuilding(g,view,viewer,scale,labels,mode,night,sunset,pavilion);
        LandmarkTower.draw(g,view,mode);
        for (CampusDoors.Door door : doors) {
            if (labels || mode==CampusDepthMode.FLAT || scale<2.25
                    || !view.intersects(door.x()-18,door.y()-18,36,36)) continue;
            var kind=LobbyArt.kind(door);
            if(kind!=null && mode!=CampusDepthMode.OBLIQUE) LobbyArt.exterior(g,door,kind,mode.elevation*1.6);
        }
    }

    private void drawBuilding(Graphics2D g, Rectangle2D view, Point2D viewer, double scale, boolean labels,
                              CampusDepthMode mode, boolean night, boolean sunset, Building building) {
        var model = CampusGeometryData.layer(building);
        Rectangle2D bounds = (model == null ? building.shape : model.outline()).getBounds2D();

        var oblique = ObliqueBuildings.forModel(model,mode);
        if (oblique != null) {
            Rectangle2D projected = oblique.bounds;
            double pad = model.height()*.3;
            if (!view.intersects(projected.getX()-pad,projected.getY()-pad,
                    projected.getWidth()+2*pad,projected.getHeight()+2*pad)) return;
            Shape crossing=coveredPassage(building);
            oblique.draw(g,model,night,viewer!=null && crossing.contains(viewer)?crossing:null,view,labels,sunset);
            if(labels) drawBuildingLabel(g,building,bounds);
            return;
        }
        if(mode==CampusDepthMode.OBLIQUE) mode=CampusDepthMode.ENHANCED;

        if (!view.intersects(
                bounds.getX() - 14, bounds.getY() - 14,
                bounds.getWidth() + 28, bounds.getHeight() + 28
        )) {
            return;
        }

        if (model != null) {
            Shape crossing=coveredPassage(building);
            roofRenderer.draw(g,model,mode,scale,night,
                    viewer!=null && crossing.contains(viewer) ? crossing : null);
        } else {
            CampusInk.roof(g, building.shape, bounds, building.color, scale >= 3);
            g.setStroke(new BasicStroke(.42f));
            g.setColor(new Color(67, 102, 108, 175));
            g.draw(building.shape);
        }
        if (labels) drawBuildingLabel(g, building, bounds);
    }

    private void drawBuildingLabel(Graphics2D g, Building building, Rectangle2D bounds) {
        var model = CampusGeometryData.layer(building);
        if (model != null && "04N".equals(model.id())) return;
        Shape shape = model == null ? building.shape : model.outline();
        // Find a continuous stretch of roof, including the separate wings of courtyard buildings.
        double bestScore = -1, centerX = bounds.getCenterX(), centerY = bounds.getCenterY(), width = 1;
        double step = Math.max(.5, bounds.getWidth()/90);
        for (int row=1; row<15; row++) {
            double y = bounds.getMinY()+bounds.getHeight()*row/15;
            double start = Double.NaN;
            for (double x=bounds.getMinX(); x<=bounds.getMaxX()+step; x+=step) {
                boolean inside = shape.contains(x,y);
                if (inside && Double.isNaN(start)) start=x;
                if (!inside && !Double.isNaN(start)) {
                    double span=x-start;
                    double score=span-Math.abs(y-bounds.getCenterY())*.13;
                    if (score>bestScore) {
                        bestScore=score; width=span; centerX=(start+x)*.5; centerY=y;
                    }
                    start=Double.NaN;
                }
            }
        }
        String label = building.name;
        g.setFont(new Font(Font.SANS_SERIF,Font.BOLD,5));
        while (g.getFontMetrics().stringWidth(label)>width-3 && g.getFont().getSize2D()>3.25f) {
            g.setFont(g.getFont().deriveFont(g.getFont().getSize2D()-.25f));
        }
        int textWidth=g.getFontMetrics().stringWidth(label);
        float size=g.getFont().getSize2D(), x=(float)(centerX-textWidth*.5), y=(float)(centerY+size*.35);
        g.setColor(new Color(245,245,230,172));
        g.fill(new RoundRectangle2D.Double(x-1.4,y-size,textWidth+2.8,size+1.3,1.4,1.4));
        g.setColor(new Color(42,54,54));
        g.drawString(label,x,y);
    }

    public void drawFacilities(
            Graphics2D g,
            Rectangle2D view
    ) {
        drawFacilities(g, view, 0, 1);
    }

    void drawFacilities(Graphics2D g, Rectangle2D view, double time, double scale) {
        drawFacilities(g,view,time,scale,CampusDepthMode.FLAT);
    }

    // Facility footings are stationary. Reuse their visibility masks as the camera pans.
    private final java.util.Map<Facility, Shape> obliqueFacilityClips = new java.util.IdentityHashMap<>();

    void drawFacilities(Graphics2D g, Rectangle2D view, double time, double scale, CampusDepthMode mode) {
        drawFacilities(g,view,time,scale,mode,false);
    }

    void drawFacilities(Graphics2D g, Rectangle2D view, double time, double scale, CampusDepthMode mode, boolean sunset) {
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
            if(mode==CampusDepthMode.OBLIQUE) {
                if(!obliqueFacilityClips.containsKey(facility)) {
                    var box=new Rectangle2D.Double(facility.x-halfWidth,facility.y-top,halfWidth*2,top+12);
                    Area visible=null;
                    for(Building b:buildings) {
                        var art=ObliqueBuildings.forModel(CampusGeometryData.layer(b),mode);
                        var cover=art==null?null:art.inFrontOf(box,facility.y);
                        if(cover==null) continue;
                        if(visible==null) visible=new Area(box);
                        visible.subtract(new Area(cover));
                    }
                    obliqueFacilityClips.put(facility,visible);
                }
                Shape visible=obliqueFacilityClips.get(facility);
                if(visible!=null) d.clip(visible);
            }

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
                    CampusInk.tree(d, CampusInk.sway(facility.x, facility.y, time), facility.x, facility.y, sunset);
                    break;
                case "garden":
                    ((CampusGardens.Prop)facility).sprite.paint(d,0,0,false);
                    break;

                case "lamp":
                    drawLamp(d);
                    break;
                case "fieldLamp":
                    d.setColor(new Color(98,109,111));
                    d.fill(new Ellipse2D.Double(-1.25,-.48,2.5,1.28));
                    d.fill(rect(-.36,-FIELD_LAMP_HEAD_HEIGHT,.72,FIELD_LAMP_HEAD_HEIGHT+.2));
                    d.setColor(new Color(72,86,91));
                    d.fill(new RoundRectangle2D.Double(-2.3,-FIELD_LAMP_HEAD_HEIGHT-.85,4.6,1.7,.5,.5));
                    d.setColor(new Color(217,224,219));
                    d.fill(rect(-1.87,-FIELD_LAMP_HEAD_HEIGHT-.45,3.74,.9));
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
        boolean seesTrack = fieldIllumination.intersects(view);
        for (FieldLight fixture : fieldLights) {
            double y=fixture.y-FIELD_LAMP_HEAD_HEIGHT;
            if (!seesTrack && !view.intersects(fixture.x-12,y-12,24,24)) continue;
            Graphics2D beam = (Graphics2D) graphics.create();
            // Keep the illumination on the field and track, clear of buildings and paths.
            beam.clip(fieldIllumination);
            beam.translate(fixture.x,y);
            beam.rotate(fixture.direction);
            // A cached alpha gradient feathers both the cone's sides and its distant end.
            beam.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            AffineTransform imageTransform = AffineTransform.getTranslateInstance(0, -FLOODLIGHT_HALF_WIDTH);
            imageTransform.scale(1.0 / FLOODLIGHT_RESOLUTION, 1.0 / FLOODLIGHT_RESOLUTION);
            beam.drawImage(SOCCER_FLOODLIGHT_BEAM, imageTransform, null);
            beam.dispose();

            Graphics2D head = (Graphics2D) graphics.create();
            head.translate(fixture.x,y);
            head.setPaint(new RadialGradientPaint(0, 0, 12,
                    new float[]{0, 0.2f, 1},
                    new Color[]{new Color(255, 255, 255, 180), new Color(255, 255, 255, 65),
                            new Color(255, 255, 255, 0)}));
            head.fill(new Ellipse2D.Double(-12, -12, 24, 24));
            head.setColor(new Color(255, 255, 255, 250));
            head.fill(new RoundRectangle2D.Double(-1.87,-.45,3.74,.9,.45,.45));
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
        if (!view.intersects(LANDMARK_TOWER_X - 17, LANDMARK_TOWER_Y - 57, 34, 66)) return;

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
        var metal = LandmarkTower.metal(actorProjection);
        light.clip(metal);
        var bounds = metal.getBounds2D();
        Shape strip = new Line2D.Double(LANDMARK_TOWER_X, bounds.getMinY(),
                LANDMARK_TOWER_X, bounds.getMaxY());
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

