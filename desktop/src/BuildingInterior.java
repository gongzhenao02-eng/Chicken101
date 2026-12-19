import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** A walkable, furnished first floor, using a larger coordinate scale than its campus footprint. */
final class BuildingInterior {
    static final double FLOOR_SCALE = 1.4;
    final CampusDoors.Door entry;
    final Player player = new Player();
    final Area floor;
    final List<InteriorRooms.Room> rooms;
    private final AffineTransform floorTransform;
    private final List<Exit> exits;
    final List<AutomaticDoors.Doorway> doorways;
    private final List<Shape> obstacles;
    private final BuildingUse.Plan plan;
    private final Rectangle2D sharedArea;
    private final List<Ellipse2D> diningFurniture;
    final List<NPC> people;
    final List<IndoorActivities.Spot> activities;
    private final Color accent;

    private record Exit(CampusDoors.Door door, Point2D pad) { }

    BuildingInterior(CampusDoors.Door entry, List<CampusDoors.Door> doors) {
        this.entry = entry;
        Rectangle2D footprint = entry.building().legacyShape.getBounds2D();
        floorTransform = AffineTransform.getScaleInstance(FLOOR_SCALE, FLOOR_SCALE);
        floorTransform.translate(-footprint.getMinX(), -footprint.getMinY());
        floor = new Area(floorTransform.createTransformedShape(entry.building().legacyShape));
        exits = doors.stream().filter(door -> door.building() == entry.building())
                .map(door -> new Exit(door, landing(door))).toList();
        doorways = exits.stream().map(exit -> {
            var door = exit.door();
            var center = floorTransform.transform(new Point2D.Double(door.planX(), door.planY()), null);
            return AutomaticDoors.Doorway.inside(door, center, exit.pad());
        }).toList();
        plan = BuildingUse.forBuilding(entry.building().name);
        sharedArea = sharedArea();
        rooms = InteriorRooms.create(plan, floor, exits.stream().map(Exit::pad).toList(), sharedArea);
        diningFurniture = diningFurniture();
        obstacles = java.util.stream.Stream.concat(rooms.stream().flatMap(room -> room.solids().stream()),
                diningFurniture.stream()).toList();
        people = placePeople();
        activities = IndoorActivities.forRoom(this, diningFurniture);
        Point2D pad = landing(entry);
        player.x = pad.getX();
        player.y = pad.getY();
        player.face(-entry.side().dx, -entry.side().dy);
        accent = switch (entry.building().name) {
            case "Library" -> new Color(132, 169, 172);
            case "Administration Building", "Visitor Center" -> new Color(208, 194, 163);
            case "Community Center W", "Community Center E" -> new Color(153, 179, 169);
            default -> entry.building().color;
        };
    }

    List<String> applyContent(CampusContent content) {
        List<String> invalid = new ArrayList<>();
        for (NPC npc : people) {
            var edit = content.edit(CampusContent.npc(npc.id));
            if (edit == null) continue;
            boolean move = edit.position() == null || canPlace(npc, edit.position());
            if (!move) invalid.add(npc.name);
            npc.applyContent(edit, move);
        }
        return invalid;
    }

    private boolean canPlace(NPC npc, CampusContent.Position target) {
        double x = target.x(), y = target.y();
        if (blockedTerrain(x, y, 2.55)) return false;
        if (exits.stream().anyMatch(exit -> exit.pad.distance(x, y) < 7)) return false;
        if (rooms.stream().anyMatch(room -> room.enclosed() && room.approach().contains(x, y))) return false;
        return people.stream().noneMatch(other -> other != npc && Point2D.distance(x, y, other.x, other.y) < 5.5);
    }

    Point2D primaryLanding() { return exits.get(0).pad(); }

    Point2D landing(CampusDoors.Door door) {
        return floorTransform.transform(new Point2D.Double(door.insideX(), door.insideY()), null);
    }

    String roomName() {
        for (var room : rooms) {
            if (room.bounds().contains(player.x, player.y)) return room.name();
        }
        if (sharedArea.contains(player.x, player.y) && entry.building().name.equals("Sports Complex")) {
            return "场馆热身区";
        }
        return plan.hall();
    }

    boolean blocked(double x, double y, double radius) {
        if (blockedTerrain(x, y, radius)) return true;
        for (NPC npc : people) {
            if (npc.collisionShape().intersects(x - radius, y - radius, radius * 2, radius * 2)) return true;
        }
        return false;
    }

    private boolean blockedTerrain(double x, double y, double radius) {
        if (!CampusDoors.inside(floor, x, y, radius)) return true;
        for (Shape obstacle : obstacles) {
            if (obstacle.intersects(x - radius, y - radius, 2 * radius, 2 * radius)) return true;
        }
        return false;
    }

    NPC nearbyPerson() {
        NPC nearest = null;
        double closest = 16;
        for (NPC npc : people) {
            double distance = Point2D.distance(player.x, player.y, npc.x, npc.y);
            if (distance >= closest || !clearPath(player.x, player.y, npc.x, npc.y, .8)) continue;
            nearest = npc;
            closest = distance;
        }
        return nearest;
    }

    private List<NPC> placePeople() {
        List<NPC> assigned = new ArrayList<>();
        List<Point2D> pads = exits.stream().map(Exit::pad).toList();
        Rectangle2D b = entry.building().legacyShape.getBounds2D();
        for (var role : plan.people()) {
            int ordinal = assigned.size();
            Point2D point = staffPosition(role, assigned, pads);
            if (point == null) throw new IllegalStateException("No public stand in " + entry.building().name);
            String id = "indoor_" + entry.building().name.replace(' ', '_') + "_" + (int)b.getMinX() + "_" + ordinal;
            DialogueLibrary.Profile profile = new DialogueLibrary.Profile(id, role.role(), "一层 · " + plan.hall(),
                    "你好，我在" + plan.hall() + "。有什么想了解的？", "好，祝你逛得愉快。", "谢谢，再见",
                    new DialogueLibrary.Topic(role.question(), role.reply()),
                    new DialogueLibrary.Topic("怎么回到室外？", "沿走廊走向出口，门会自动打开，走过门槛就能回到校园。"));
            assigned.add(new NPC(profile, (Math.floorMod(id.hashCode(), 2) == 0), point.getX(), point.getY()));
        }
        return List.copyOf(assigned);
    }

    private Point2D staffPosition(BuildingUse.Person role, List<NPC> assigned, List<Point2D> pads) {
        List<Exit> ordered = exits.stream().sorted(Comparator.comparingDouble(exit -> {
            double priority = BuildingUse.priority(role.zone(), exit.pad, pads);
            if (role.zone() == BuildingUse.Zone.QUIET) {
                return -assigned.stream().mapToDouble(npc -> exit.pad.distanceSq(npc.x, npc.y)).min().orElse(0);
            }
            return priority;
        })).toList();
        for (Exit exit : ordered) {
            int sx = exit.door.side().dx, sy = exit.door.side().dy;
            for (int depth : new int[]{8, 12, 5, 17, 2}) {
                for (int side : new int[]{9, -9, 6, -6, 13, -13}) {
                    double x = exit.pad.getX() - sx * depth + sy * side;
                    double y = exit.pad.getY() - sy * depth - sx * side;
                    if (pads.stream().anyMatch(p -> p.distance(x, y) < 7.5)) continue;
                    if (assigned.stream().anyMatch(npc -> Point2D.distance(npc.x, npc.y, x, y) < 15)) continue;
                    if (rooms.stream().anyMatch(room -> room.enclosed() && (room.bounds().contains(x, y) || room.approach().contains(x, y)))) continue;
                    if (blockedTerrain(x, y, 2.65) || !clearPath(exit.pad.getX(), exit.pad.getY(), x, y, Player.RADIUS)) continue;
                    return new Point2D.Double(x, y);
                }
            }
        }
        return null;
    }

    private boolean clearPath(double x, double y, double endX, double endY, double radius) {
        double dx = endX - x, dy = endY - y;
        int steps = Math.max(1, (int)Math.ceil(Math.hypot(dx, dy)));
        for (int i = 1; i <= steps; i++) {
            if (blockedTerrain(x + dx * i / steps, y + dy * i / steps, radius)) return false;
        }
        return true;
    }

    private Rectangle2D sharedArea() {
        Rectangle2D b = floor.getBounds2D();
        boolean sports = entry.building().name.equals("Sports Complex");
        boolean dining = entry.building().name.equals("Community Center W");
        if (!sports && !dining) return new Rectangle2D.Double();
        double w = sports ? 128 : 80, h = sports ? 46 : 22;
        Rectangle2D area = new Rectangle2D.Double(b.getCenterX() - w / 2, b.getCenterY() - h / 2, w, h);
        return floor.contains(area) ? area : new Rectangle2D.Double();
    }

    private List<Ellipse2D> diningFurniture() {
        if (sharedArea.isEmpty() || !entry.building().name.equals("Community Center W")) return List.of();
        List<Ellipse2D> furniture = new ArrayList<>();
        double cy = sharedArea.getCenterY();
        for (int dx : new int[]{-24, 0, 24}) {
            double cx = sharedArea.getCenterX() + dx;
            var island = new Rectangle2D.Double(cx - 9, cy - 6, 18, 12);
            if (rooms.stream().anyMatch(room -> room.approach().intersects(island))
                    || exits.stream().anyMatch(exit -> exit.pad.distance(cx, cy) < 15)) continue;
            furniture.add(new Ellipse2D.Double(cx - 4, cy - 4, 8, 8));
            furniture.add(new Ellipse2D.Double(cx - 7.6, cy - 1.3, 2.6, 2.6));
            furniture.add(new Ellipse2D.Double(cx + 5, cy - 1.3, 2.6, 2.6));
        }
        return List.copyOf(furniture);
    }

    void drawMiniMap(Graphics2D graphics, int x, int y, int width, int height, NavigationService.Leg route) {
        var g=(Graphics2D)graphics.create();
        g.setColor(new Color(21,44,60,225));
        g.fillRoundRect(x,y,width,height,12,12);
        Rectangle2D bounds=floor.getBounds2D();
        double scale=Math.min((width-18)/bounds.getWidth(),(height-18)/bounds.getHeight());
        g.translate(x+(width-bounds.getWidth()*scale)/2,y+(height-bounds.getHeight()*scale)/2);
        g.scale(scale,scale);
        g.translate(-bounds.getX(),-bounds.getY());
        g.setColor(new Color(224,220,189));
        g.fill(floor);
        g.setColor(new Color(143,156,144));
        for(var obstacle:obstacles) g.fill(obstacle);
        NavigationService.draw(g,route,1.3/scale,0);
        double radius=2.8/scale;
        g.setColor(new Color(37,82,113));
        g.fill(new Ellipse2D.Double(player.x-radius,player.y-radius,radius*2,radius*2));
        g.dispose();
    }

    void draw(Graphics2D screen, int width, int height) { draw(screen,width,height,null,0,null,false); }

    void draw(Graphics2D screen, int width, int height, NavigationService.Leg route, float phase,
              IndoorActivities.Spot seated, boolean debug) {
        draw(screen,width,height,route,phase,seated,debug,true,door -> 0);
    }

    void draw(Graphics2D screen, int width, int height, NavigationService.Leg route, float phase,
              IndoorActivities.Spot seated, boolean debug, boolean showName,
              java.util.function.ToDoubleFunction<CampusDoors.Door> doorOpenness) {
        if (width <= 0 || height <= 0) return;
        Rectangle2D b = floor.getBounds2D();
        Color ink = CampusInk.mix(accent, new Color(38, 58, 59), .72);
        Color tile = CampusInk.mix(accent, new Color(253, 246, 221), .67);
        drawBackdrop(screen,width,height);

        double scale = Math.max(4.65, Math.min(6.5, (width - 130) / Math.max(b.getWidth(), 1)));
        double halfW = (width - 65.0) / (2 * scale), halfH = (height - 170.0) / (2 * scale);
        double cx = focus(player.x, b.getMinX(), b.getMaxX(), halfW);
        double cy = focus(player.y, b.getMinY(), b.getMaxY(), halfH);
        Graphics2D g = (Graphics2D) screen.create();
        g.translate(width / 2.0, height / 2.0 + 10);
        g.scale(scale, scale);
        g.translate(-cx, -cy);
        drawLayout(g, b, ink, tile, doorOpenness);
        NavigationService.draw(g,route,.52,phase);
        if (debug) {
            g.setColor(new Color(36,127,125,155));
            for (int y=0;y<b.getMaxY();y+=2) for(int x=0;x<b.getMaxX();x+=2) {
                if(floor.contains(x,y)) g.fill(new Ellipse2D.Double(x-.10,y-.10,.20,.20));
            }
            g.setColor(new Color(211,76,72,170));
            g.setStroke(new BasicStroke(.25f));
            for (var obstacle : obstacles) g.draw(obstacle);
            for (var exit : exits) g.draw(new Ellipse2D.Double(exit.pad.getX()-2,exit.pad.getY()-2,4,4));
        }
        for (NPC npc : people) if (npc.y <= player.y) npc.drawBody(g);
        if (seated == null) player.draw(g);
        else player.drawSeated(g);
        for (NPC npc : people) if (npc.y > player.y) npc.drawBody(g);
        if (showName && !Player.NAME.equals(player.name())) player.drawName(g);
        g.dispose();
    }

    static void drawBackdrop(Graphics2D g,int width,int height) {
        g.setPaint(new GradientPaint(0,0,new Color(39,60,65),0,height,new Color(27,42,46)));
        g.fillRect(0,0,width,height);
    }

    void drawLayout(Graphics2D g) {
        drawLayout(g, floor.getBounds2D(), CampusInk.mix(accent, new Color(38, 58, 59), .72),
                CampusInk.mix(accent, new Color(253, 246, 221), .67), null);
    }

    private void drawLayout(Graphics2D g, Rectangle2D b, Color ink, Color tile,
                            java.util.function.ToDoubleFunction<CampusDoors.Door> doorOpenness) {
        g.setColor(new Color(18, 32, 35, 176));
        g.translate(2.2, 2.5);
        g.fill(floor);
        g.translate(-2.2, -2.5);
        g.setPaint(new GradientPaint(0, 0, CampusInk.mix(tile, Color.WHITE, .26),
                (float) b.getMaxX(), (float) b.getMaxY(), tile));
        g.fill(floor);
        drawFloor(g, b, tile);
        Graphics2D reveal=(Graphics2D)g.create();
        reveal.clip(floor);
        reveal.setStroke(new BasicStroke(5.0f));
        reveal.setColor(new Color(81,98,100,112));
        reveal.draw(floor);
        reveal.setStroke(new BasicStroke(2.3f));
        reveal.setColor(new Color(228,223,201));
        reveal.draw(floor);
        reveal.dispose();
        g.setColor(ink);
        g.setStroke(new BasicStroke(1.35f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(floor);
        boolean library = entry.building().name.equals("Library");
        for (var room : rooms) {
            InteriorRooms.draw(room, g, accent, library);
            if (room.enclosed()) drawRoomSign(g, room);
        }
        if (doorOpenness != null) {
            Graphics2D thresholds = (Graphics2D) g.create();
            thresholds.transform(floorTransform);
            for (Exit exit : exits) exit.door.draw(thresholds, true, doorOpenness.applyAsDouble(exit.door));
            thresholds.dispose();
        }
        IndoorActivities.draw(g, activities);
    }

    private void drawRoomSign(Graphics2D g, InteriorRooms.Room room) {
        Point2D position = room.position().transform(new Point2D.Double(room.width() / 2, room.depth() - 5.0), null);
        if (position.distance(player.x, player.y) > 67) return;
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 1).deriveFont(2.65f));
        double width = g.getFontMetrics().stringWidth(room.name());
        double x = position.getX() - width / 2, y = position.getY();
        g.setColor(new Color(247, 240, 210, 228));
        g.fill(new java.awt.geom.RoundRectangle2D.Double(x - 1.3, y - 2.8, width + 2.6, 3.8, .9, .9));
        g.setColor(new Color(39, 72, 72));
        g.drawString(room.name(), (float)x, (float)y);
    }

    private static double focus(double target, double min, double max, double half) {
        return max - min < half * 2 ? (min + max) / 2 : Math.max(min + half, Math.min(target, max - half));
    }

    private void drawFloor(Graphics2D graphics, Rectangle2D bounds, Color tile) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.clip(floor);
        g.setComposite(java.awt.AlphaComposite.SrcOver.derive(.38f));
        var kind=LobbyArt.kind(entry);
        g.setPaint(kind==null ? CampusSurfaces.LIMESTONE : CampusSurfaces.LOBBY_STONE);
        g.fill(floor);
        g.setComposite(java.awt.AlphaComposite.SrcOver);
        g.setColor(CampusInk.mix(tile, accent, .61));
        if (entry.building().name.equals("Library")) {
            // The public hall links the east threshold to existing service and reading rooms.
            double y=bounds.getCenterY();
            g.setColor(new Color(126,152,153));
            g.fill(new Rectangle2D.Double(0,y-4,bounds.getWidth(),8));
            g.setColor(new Color(205,200,174));
            g.fill(new Rectangle2D.Double(0,y-4.6,bounds.getWidth(),.6));
            g.fill(new Rectangle2D.Double(0,y+4,bounds.getWidth(),.6));
            for(double x=0;x<bounds.getMaxX();x+=12.5) {
                g.setColor(new Color(87,113,119,100));
                g.fill(new Rectangle2D.Double(x,y-4,.24,8));
            }
            // The reflected ceiling strips share the hall axis and finish before the doors.
            for(double x=14;x<bounds.getMaxX()-19;x+=26) {
                g.setPaint(new GradientPaint(0,(float)y-11,new Color(250,239,200,0),
                        0,(float)y-8,new Color(246,233,189,104)));
                g.fill(new Rectangle2D.Double(x,y-11,16,3));
                g.setColor(new Color(244,233,197,156));
                g.fill(new Rectangle2D.Double(x,y-8.2,16,.24));
            }
        }
        if (!sharedArea.isEmpty()) {
            boolean sports = entry.building().name.equals("Sports Complex");
            g.setColor(sports ? new Color(178, 190, 155) : new Color(221, 202, 166));
            g.fill(sharedArea);
            g.setStroke(new BasicStroke(.65f));
            g.setColor(new Color(245, 233, 186));
            g.draw(sharedArea);
            if (sports) {
                double x = sharedArea.getCenterX(), y = sharedArea.getCenterY();
                g.draw(new Line2D.Double(x, sharedArea.getMinY(), x, sharedArea.getMaxY()));
                g.draw(new java.awt.geom.Ellipse2D.Double(x - 7, y - 7, 14, 14));
            }
            for (Ellipse2D furniture : diningFurniture) {
                g.setColor(furniture.getWidth() > 4 ? new Color(169, 131, 88) : new Color(91, 123, 109));
                g.fill(furniture);
                g.setColor(new Color(61, 87, 76));
                g.setStroke(new BasicStroke(.32f));
                g.draw(furniture);
            }
            g.setColor(CampusInk.mix(tile, accent, .61));
        }
        for (Exit exit : exits) {
            var exitKind=LobbyArt.kind(exit.door);
            if (exitKind==null) {
                g.fill(new Rectangle2D.Double(exit.pad.getX()-5.5,exit.pad.getY()-5.5,11,11));
            } else {
                Graphics2D vestibule=(Graphics2D)g.create();
                vestibule.transform(floorTransform);
                LobbyArt.interior(vestibule,exit.door,exitKind);
                vestibule.dispose();
            }
        }
        g.dispose();
    }
}
