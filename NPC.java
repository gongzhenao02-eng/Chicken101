import java.awt.*;
import java.awt.geom.*;

public class NPC {

    private static final double FOOT_RADIUS = 1.6;
    private static final double READING_FOOTPRINT_WIDTH = 23.2;
    private static final double READING_FOOTPRINT_DEPTH = 6.4;
    private static final double PACING_DISTANCE = 12;
    private static final double PACING_SPEED = 5.5;
    private static final double SKATING_DISTANCE = 70;
    private static final double SKATING_SPEED = 18;
    private static final double PATROL_SPEED = 8;
    private static final double JOGGING_SPEED = 16;
    private static final double APPROACH_DISTANCE = 18;

    public String name;
    private final String originalName;
    public final boolean female;
    public final CharacterDesign design;
    public double x;
    public double y;

    public final String id;
    public final String role;
    public final java.util.List<DialogueNode> dialogue;
    final String originalGreeting;

    private final double homeX;
    private final double homeY;
    private CampusContent.Position editedPosition;
    private final boolean pacing;
    private final boolean skateboarding;
    private final boolean securityGuard;
    private final double movementDistance;
    private final double movementSpeed;
    private final Ellipse2D.Double footprint = new Ellipse2D.Double();
    private java.util.List<Point2D.Double> patrolRoute = java.util.List.of();
    private boolean loopingRoute;
    private boolean jogging;
    private boolean reading;
    private int targetWaypoint;
    private int routeDirection;
    private int direction = 1;
    private double pauseTime;
    private double animation;
    private double idleAnimation;
    private double facingX;
    private double facingY = 1;
    private boolean walking;

    public NPC(DialogueLibrary.Profile profile, boolean female, double x, double y) {
        this.id = profile.id;
        this.name = profile.name;
        this.originalName = profile.name;
        this.role = profile.role;
        this.dialogue = new java.util.ArrayList<>(DialogueLibrary.dialogue(profile));
        this.originalGreeting = profile.greeting;
        this.female = female;
        this.design = CharacterDesign.forNPC(id, female);
        this.homeX = x;
        this.homeY = y;
        this.skateboarding = "lake_1".equals(id);
        this.securityGuard = id.startsWith("security_");
        this.pacing = "conference_1".equals(id) || "landmark_1".equals(id) || skateboarding;
        this.movementDistance = skateboarding ? SKATING_DISTANCE : PACING_DISTANCE;
        this.movementSpeed = skateboarding ? SKATING_SPEED : PACING_SPEED;
        reset();
    }

    /** Configure an out-and-back route, starting at the NPC's home position. */
    void setPatrolRoute(double... waypoints) {
        setRoute(false, false, waypoints);
    }

    /** Walk continuously around a closed route at the ordinary patrol speed. */
    void setWalkingLoop(double... waypoints) {
        setRoute(false, true, waypoints);
    }

    /** Jog continuously around a closed route, including the last-to-first segment. */
    void setJoggingRoute(double... waypoints) {
        setRoute(true, true, waypoints);
    }

    void setReadingOnGrass() {
        reading = true;
        updateFootprint();
    }

    private void setRoute(boolean jogging, boolean looping, double... waypoints) {
        if (waypoints.length < 2 || waypoints.length % 2 != 0) {
            throw new IllegalArgumentException("Patrol waypoints must be coordinate pairs");
        }
        java.util.List<Point2D.Double> route = new java.util.ArrayList<>();
        route.add(new Point2D.Double(homeX, homeY));
        for (int i = 0; i < waypoints.length; i += 2) {
            if (!Double.isFinite(waypoints[i]) || !Double.isFinite(waypoints[i + 1])) {
                throw new IllegalArgumentException("Patrol coordinates must be finite");
            }
            route.add(new Point2D.Double(waypoints[i], waypoints[i + 1]));
        }
        patrolRoute = java.util.List.copyOf(route);
        this.jogging = jogging;
        this.loopingRoute = looping;
        reset();
    }

    String originalName() { return originalName; }

    CampusContent.Position homePosition() { return new CampusContent.Position(homeX, homeY); }

    void applyContent(CampusContent.Edit edit, boolean allowMove) {
        if (edit.name() != null) name = edit.name();
        if (edit.text() != null) dialogue.replaceAll(node -> node.id.equals("start")
                ? new DialogueNode(node.id, edit.text(), node.options.toArray(DialogueOption[]::new)) : node);
        if (allowMove && edit.position() != null) {
            editedPosition = edit.position();
            reading = false;
            reset();
        }
    }

    public void reset() {
        x = editedPosition == null ? homeX : editedPosition.x();
        y = editedPosition == null ? homeY : editedPosition.y();
        direction = 1;
        targetWaypoint = 1;
        routeDirection = 1;
        pauseTime = loopingRoute ? 0 : 0.8;
        animation = 0;
        idleAnimation = 0;
        facingX = 0;
        facingY = 1;
        walking = false;
        updateFootprint();
    }

    public void update(double dt, CampusWorld world, double playerX, double playerY,
                       boolean paused) {
        walking = false;
        if (!paused && Double.isFinite(dt) && dt > 0) {
            idleAnimation += Math.min(dt, 0.05) * 2;
            double distance = Point2D.distance(x, y, playerX, playerY);
            if (distance > 0.1 && distance <= 20 && Double.isFinite(distance)) {
                facingX = (playerX - x) / distance;
                facingY = (playerY - y) / distance;
            }
        }
        if (editedPosition != null || (!pacing && patrolRoute.isEmpty()) || !Double.isFinite(dt) || dt <= 0 || paused
                || Point2D.distance(x, y, playerX, playerY) <= APPROACH_DISTANCE) {
            return;
        }
        dt = Math.min(dt, 0.05);
        if (pauseTime > 0) {
            pauseTime = Math.max(0, pauseTime - dt);
            return;
        }

        if (!patrolRoute.isEmpty()) {
            updatePatrol(dt, world, playerX, playerY);
            return;
        }

        double endpoint = homeX + direction * movementDistance;
        double nextX = x + direction * Math.min(movementSpeed * dt, Math.abs(endpoint - x));
        if (Point2D.distance(nextX, y, playerX, playerY) <= APPROACH_DISTANCE) {
            return;
        }
        if (world.blockedForNPC(this, nextX, y, FOOT_RADIUS)) {
            direction = -direction;
            pauseTime = 0.9;
            return;
        }

        animation += Math.abs(nextX - x) * CharacterArt.WALK_PHASE_PER_UNIT;
        facingX = Math.signum(nextX - x);
        facingY = 0;
        x = nextX;
        walking = true;
        updateFootprint();
        if (Math.abs(x - endpoint) < 0.001) {
            direction = -direction;
            pauseTime = 1.1;
        }
    }

    private void updatePatrol(double dt, CampusWorld world, double playerX, double playerY) {
        Point2D.Double target = patrolRoute.get(targetWaypoint);
        double dx = target.x - x;
        double dy = target.y - y;
        double distance = Math.hypot(dx, dy);
        if (distance < 0.001) {
            advancePatrol();
            return;
        }
        double step = Math.min((jogging ? JOGGING_SPEED : PATROL_SPEED) * dt, distance);
        double nextX = x + dx / distance * step;
        double nextY = y + dy / distance * step;
        if (Point2D.distance(nextX, nextY, playerX, playerY) <= APPROACH_DISTANCE) {
            return;
        }
        if (world.blockedForNPC(this, nextX, nextY, FOOT_RADIUS)) {
            // Wait for a temporary obstruction to clear without cutting through the building.
            pauseTime = 0.3;
            return;
        }
        facingX = dx / distance;
        facingY = dy / distance;
        x = nextX;
        y = nextY;
        if (Math.abs(dx) > 0.01) direction = dx < 0 ? -1 : 1;
        animation += step * (jogging ? 1.375 : 1) * CharacterArt.WALK_PHASE_PER_UNIT;
        walking = true;
        updateFootprint();
        if (distance <= step + 0.001) {
            advancePatrol();
        }
    }

    private void advancePatrol() {
        if (loopingRoute) {
            targetWaypoint = (targetWaypoint + 1) % patrolRoute.size();
            return;
        }
        boolean endpoint = targetWaypoint == 0 || targetWaypoint == patrolRoute.size() - 1;
        if (endpoint) routeDirection = -routeDirection;
        targetWaypoint += routeDirection;
        pauseTime = endpoint ? 1.4 : 0.25;
    }

    Shape collisionShape() {
        return footprint;
    }

    double patrolSpeed() {
        return patrolRoute.isEmpty() ? movementSpeed : jogging ? JOGGING_SPEED : PATROL_SPEED;
    }

    java.util.List<Point2D.Double> patrolPath(CampusWorld world) {
        if (editedPosition != null) return java.util.List.of();
        if (!patrolRoute.isEmpty()) {
            var path = new java.util.ArrayList<>(patrolRoute);
            if (loopingRoute) path.add(path.get(0));
            else for (int i = patrolRoute.size() - 2; i >= 0; i--) path.add(patrolRoute.get(i));
            return java.util.List.copyOf(path);
        }
        if (!pacing) return java.util.List.of();
        double[] ends = {homeX, homeX};
        for (int i = 0; i < ends.length; i++) {
            int sign = i == 0 ? 1 : -1;
            for (double step = .5; step <= movementDistance; step += .5) {
                double candidate = homeX + sign * step;
                if (world.blockedForNPC(this, candidate, homeY, FOOT_RADIUS)) break;
                ends[i] = candidate;
            }
        }
        var start = new Point2D.Double(homeX, homeY);
        return java.util.List.of(start, new Point2D.Double(ends[0], homeY), new Point2D.Double(ends[1], homeY), start);
    }

    double distanceToRoute(double otherX, double otherY) {
        if (!patrolRoute.isEmpty()) {
            double nearest = Double.POSITIVE_INFINITY;
            for (int i = 1; i < patrolRoute.size(); i++) {
                Point2D.Double start = patrolRoute.get(i - 1);
                Point2D.Double end = patrolRoute.get(i);
                nearest = Math.min(nearest, Line2D.ptSegDist(start.x, start.y, end.x, end.y,
                        otherX, otherY));
            }
            if (loopingRoute) {
                Point2D.Double start = patrolRoute.get(patrolRoute.size() - 1);
                Point2D.Double end = patrolRoute.get(0);
                nearest = Math.min(nearest, Line2D.ptSegDist(start.x, start.y, end.x, end.y,
                        otherX, otherY));
            }
            return nearest;
        }
        return pacing
                ? Line2D.ptSegDist(homeX - movementDistance, homeY,
                        homeX + movementDistance, homeY, otherX, otherY)
                : Point2D.distance(x, y, otherX, otherY);
    }

    private void updateFootprint() {
        if (reading) {
            footprint.setFrame(x - READING_FOOTPRINT_WIDTH / 2, y - READING_FOOTPRINT_DEPTH / 2,
                    READING_FOOTPRINT_WIDTH, READING_FOOTPRINT_DEPTH);
            return;
        }
        footprint.setFrame(x - FOOT_RADIUS, y - FOOT_RADIUS,
                FOOT_RADIUS * 2, FOOT_RADIUS * 2);
    }

    public Rectangle2D bodyBounds() {
        if (reading) {
            return new Rectangle2D.Double(x - 6.5 * CampusWorld.CHARACTER_SCALE,
                    y - 3.8 * CampusWorld.CHARACTER_SCALE,
                    13 * CampusWorld.CHARACTER_SCALE, 7 * CampusWorld.CHARACTER_SCALE);
        }
        Rectangle2D local = CharacterArt.bounds();
        double scale = CampusWorld.CHARACTER_SCALE;
        return new Rectangle2D.Double(x + local.getX() * scale, y + local.getY() * scale,
                local.getWidth() * scale, local.getHeight() * scale);
    }

    public void draw(Graphics2D g) {
        drawBody(g);
        drawName(g);
    }

    public void drawBody(Graphics2D graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.translate(x, y);
        g.scale(CampusWorld.CHARACTER_SCALE, CampusWorld.CHARACTER_SCALE);
        if (reading) {
            drawReading(g);
        } else {
            CharacterArt.draw(g, design, facingX, facingY, walking ? animation : idleAnimation,
                    walking, jogging, skateboarding);
        }
        g.dispose();
    }

    private void drawReading(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(0, 0, 0, 45));
        g.fill(new Ellipse2D.Double(-6.3, -0.1, 12.6, 3.1));

        // Reclined body, with one knee bent and the other leg resting on the grass.
        g.setColor(design.bottom());
        g.setStroke(new BasicStroke(0.95f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D legs = new Path2D.Double();
        legs.moveTo(0.5, -0.5);
        legs.lineTo(3, -1.9);
        legs.lineTo(5.1, -0.65);
        legs.moveTo(0.5, 0.7);
        legs.lineTo(3.3, 0.85);
        legs.lineTo(5.3, 1.65);
        g.draw(legs);
        g.setColor(new Color(40, 43, 51));
        g.draw(new Line2D.Double(5.05, -0.65, 5.8, -0.55));
        g.draw(new Line2D.Double(5.25, 1.65, 5.9, 1.35));

        if (female) {
            g.setColor(design.hair());
            g.fill(new Ellipse2D.Double(-5.8, -1.55, 3.3, 3.6));
            g.fill(new Ellipse2D.Double(-5.6, 0.9, 1.5, 1.9));
        }
        g.setColor(design.top());
        g.fill(new RoundRectangle2D.Double(-2.8, -1.35, 3.7, 2.7, 1.2, 1.2));

        Color skin = design.skin();
        g.setColor(skin);
        g.fill(new Ellipse2D.Double(-5.4, -1.2, 2.9, 2.65));
        g.setColor(design.hair());
        g.fill(new Arc2D.Double(-5.6, -1.4, 2.5, 2.9, 65, 220, Arc2D.CHORD));
        g.setColor(new Color(40, 34, 32));
        g.fill(new Ellipse2D.Double(-3.45, -0.7, 0.23, 0.23));
        g.fill(new Ellipse2D.Double(-3.2, 0.25, 0.23, 0.23));

        if (design.glasses()) {
            g.setStroke(new BasicStroke(0.12f));
            g.draw(new Ellipse2D.Double(-3.85, -1.0, 0.65, 0.7));
            g.draw(new Ellipse2D.Double(-3.65, 0.0, 0.65, 0.7));
            g.draw(new Line2D.Double(-3.5, -0.3, -3.4, 0.05));
        }
        g.setColor(design.accent());
        g.draw(new Line2D.Double(-2.25, -1.05, -0.2, -0.5));

        // Both arms lift an open book above the chest.
        g.setColor(skin);
        g.setStroke(new BasicStroke(0.65f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D arms = new Path2D.Double();
        arms.moveTo(-1.9, -1.1);
        arms.lineTo(-1.3, -2.15);
        arms.lineTo(-0.3, -2.65);
        arms.moveTo(-1.9, 1.1);
        arms.lineTo(0.35, 1.55);
        arms.lineTo(1.8, -1.4);
        g.draw(arms);

        Path2D pages = new Path2D.Double();
        pages.moveTo(-0.7, -3.1);
        pages.lineTo(0.9, -2.85);
        pages.lineTo(2.5, -3.1);
        pages.lineTo(2.5, -0.8);
        pages.lineTo(0.9, -0.55);
        pages.lineTo(-0.7, -0.8);
        pages.closePath();
        g.setColor(new Color(238, 229, 199));
        g.fill(pages);
        g.setColor(new Color(90, 121, 103));
        g.setStroke(new BasicStroke(0.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(pages);
        g.draw(new Line2D.Double(0.9, -2.85, 0.9, -0.55));
        g.setColor(new Color(153, 149, 128));
        for (double lineY : new double[]{-2.4, -1.9, -1.4}) {
            g.draw(new Line2D.Double(-0.3, lineY, 0.5, lineY + 0.1));
            g.draw(new Line2D.Double(1.3, lineY + 0.1, 2.1, lineY));
        }
        g.setColor(skin);
        g.fill(new Ellipse2D.Double(-0.95, -1.8, 0.5, 0.65));
        g.fill(new Ellipse2D.Double(2.25, -1.55, 0.5, 0.65));
    }

    double nameY() {
        return reading ? y - 3.8 * CampusWorld.CHARACTER_SCALE - 7.6
                : y - 10 * CampusWorld.CHARACTER_SCALE - 7.6;
    }

    private static Rectangle2D rectangle(double x, double y, double width, double height) {
        return new Rectangle2D.Double(x, y, width, height);
    }

    public void drawName(Graphics2D g) {
        // Keep the name above the standing or reclining pose.
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 4));

        FontMetrics metrics = g.getFontMetrics();
        double textWidth = metrics.stringWidth(name);

        double boxWidth = Math.max(6, textWidth + 3);
        double boxX = x - boxWidth / 2;
        double boxY = nameY();

        g.setColor(new Color(19, 33, 46, 225));
        g.fill(new RoundRectangle2D.Double(
                boxX, boxY,
                boxWidth, 5.6,
                2, 2
        ));

        g.setColor(design.accent());

        g.drawString(
                name,
                (float) (x - textWidth / 2),
                (float) (boxY + 4.2)
        );
    }
}

