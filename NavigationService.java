import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import javax.swing.SwingUtilities;

import static java.lang.Math.*;
import static java.lang.Double.POSITIVE_INFINITY;

/** Collision-tested paths. All searches run on one worker; the EDT owns the displayed snapshot. */
final class NavigationService implements AutoCloseable {
    record Leg(String scene, List<CampusTargets.Point> points, CampusDoors.Door door, boolean entering) {
        double length() {
            double result = 0;
            for (int i = 1; i < points.size(); i++) result += points.get(i-1).distance(points.get(i));
            return result;
        }
    }

    record Route(CampusTargets.Target target, List<Leg> legs, double length, String problem) {
        Leg first() { return legs.isEmpty() ? null : legs.get(0); }
    }

    private final CampusTargets targets;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(job -> {
        Thread thread = new Thread(job, "campus-navigation");
        thread.setDaemon(true);
        return thread;
    });
    private java.util.concurrent.Future<?> pending;
    private java.util.concurrent.Future<?> pendingRank;
    private long sequence;
    private long rankSequence;

    NavigationService(CampusTargets targets) { this.targets = targets; }

    void request(CampusTargets.Point from, BuildingInterior room, CampusTargets.Target target, Consumer<Route> done) {
        long request = ++sequence;
        if (pending != null) pending.cancel(true);
        Player.Collision outdoor = targets.world.navigationCollision();
        pending = worker.submit(() -> {
            Route route;
            try { route = plan(from, room, target, outdoor); }
            catch (RuntimeException error) {
                if (Thread.currentThread().isInterrupted()) return;
                System.err.println("Navigation: " + error.getMessage());
                route = failure(target, "暂时无法规划路径");
            }
            Route result = route;
            SwingUtilities.invokeLater(() -> { if (request == sequence) done.accept(result); });
        });
    }

    void rank(CampusTargets.Point from, BuildingInterior room, List<CampusTargets.Target> choices,
              Consumer<List<Route>> done) {
        long request = ++rankSequence;
        if (pendingRank != null) pendingRank.cancel(true);
        Player.Collision outdoor = targets.world.navigationCollision();
        pendingRank = worker.submit(() -> {
            var results = new ArrayList<Route>();
            for (var choice : choices) {
                if (Thread.currentThread().isInterrupted()) return;
                results.add(plan(from, room, choice, outdoor));
            }
            results.sort(Comparator.comparingDouble(Route::length));
            List<Route> snapshot = List.copyOf(results);
            SwingUtilities.invokeLater(() -> { if (request == rankSequence) done.accept(snapshot); });
        });
    }

    void cancel() {
        sequence++; rankSequence++;
        if (pending != null) pending.cancel(true);
        if (pendingRank != null) pendingRank.cancel(true);
    }
    @Override public void close() { cancel(); worker.shutdownNow(); }

    Route plan(CampusTargets.Point from, BuildingInterior room, CampusTargets.Target target, Player.Collision outdoor) {
        if (target.point() == null) return failure(target, "目标未配置位置");
        String scene = room == null ? CampusTargets.OUTSIDE : CampusTargets.sceneId(room.entry.building());
        if (scene.equals(target.scene()) && room != null) {
            Grid grid = inside(room);
            List<CampusTargets.Point> path = grid.find(from, goals(target, grid.collision));
            if (path != null) return route(target, List.of(new Leg(scene, path, null, false)));
        }
        Grid exterior = new Grid(CampusWorld.WIDTH, CampusWorld.HEIGHT, 4, outdoor);
        BuildingInterior destination = targets.sample(target.scene());
        if (!target.scene().equals(CampusTargets.OUTSIDE) && destination == null) {
            return failure(target, "目标场景未开放导航");
        }
        var starts = new ArrayList<Leg>();
        var finishes = new ArrayList<Leg>();
        if (room == null) {
            starts.add(new Leg(scene, List.of(from), null, false));
        } else {
            Grid grid = inside(room);
            for (CampusDoors.Door exit : doors(room)) {
                var path = grid.find(from, List.of(CampusTargets.Point.of(room.landing(exit))));
                if (path != null) starts.add(new Leg(scene, path, exit, false));
            }
        }
        if (destination != null) {
            Grid grid = inside(destination);
            List<CampusTargets.Point> goals = goals(target, grid.collision);
            for (CampusDoors.Door entrance : doors(destination)) {
                var path = grid.find(CampusTargets.Point.of(destination.landing(entrance)), goals);
                if (path != null) finishes.add(new Leg(target.scene(), path, entrance, true));
            }
        } else if (!target.doors().isEmpty()) {
            for (var entrance : target.doors()) {
                finishes.add(new Leg(CampusTargets.OUTSIDE, List.of(outside(entrance)), entrance, true));
            }
        } else {
            finishes.add(new Leg(CampusTargets.OUTSIDE, goals(target, outdoor), null, false));
        }
        Route best = failure(target, "当前无可达路线");
        for (Leg start : starts) {
            CampusTargets.Point outdoorStart = start.door == null ? from : outside(start.door);
            // Try the smallest geometric lower bounds first and skip longer impossible contenders.
            finishes.sort(Comparator.comparingDouble(f -> lowerBound(outdoorStart, f)));
            for (Leg finish : finishes) {
                double bound = start.length() + lowerBound(outdoorStart, finish);
                if (bound >= best.length || Thread.currentThread().isInterrupted()) continue;
                List<CampusTargets.Point> outdoorGoals = finish.door == null ? finish.points : List.of(outside(finish.door));
                var path = exterior.find(outdoorStart, outdoorGoals);
                if (path == null) continue;
                var legs = new ArrayList<Leg>();
                if (room != null) legs.add(start);
                legs.add(new Leg(CampusTargets.OUTSIDE, path, finish.door, true));
                if (destination != null) legs.add(new Leg(finish.scene, finish.points, null, false));
                Route candidate = route(target, legs);
                if (candidate.length < best.length) best = candidate;
            }
        }
        return best;
    }

    private static double lowerBound(CampusTargets.Point start, Leg finish) {
        if (finish.door == null) return finish.points.stream().mapToDouble(start::distance).min().orElse(POSITIVE_INFINITY);
        return start.distance(outside(finish.door)) + (finish.scene.equals(CampusTargets.OUTSIDE) ? 0 : finish.length());
    }

    private List<CampusDoors.Door> doors(BuildingInterior room) {
        return targets.world.doors.stream().filter(d -> d.building() == room.entry.building()).toList();
    }

    private static Grid inside(BuildingInterior room) {
        Rectangle2D bounds = room.floor.getBounds2D();
        return new Grid((int) ceil(bounds.getMaxX()), (int) ceil(bounds.getMaxY()), 2, room::blocked);
    }

    static CampusTargets.Point outside(CampusDoors.Door door) { return new CampusTargets.Point(door.outsideX(), door.outsideY()); }

    private static Route route(CampusTargets.Target target, List<Leg> legs) {
        return new Route(target, List.copyOf(legs), legs.stream().mapToDouble(Leg::length).sum(), "");
    }

    private static Route failure(CampusTargets.Target target, String problem) {
        return new Route(target, List.of(), POSITIVE_INFINITY, problem);
    }

    private static List<CampusTargets.Point> goals(CampusTargets.Target target, Player.Collision collision) {
        var result = new ArrayList<CampusTargets.Point>();
        var at = target.point();
        boolean object = target.kind() == CampusTargets.Kind.NPC || target.kind() == CampusTargets.Kind.CLUB;
        if (!object && !collision.blocked(at.x(), at.y(), Player.RADIUS)) return List.of(at);
        int[] radii = object ? new int[]{5, 8, 11} : new int[]{4, 8, 12, 16, 22, 30};
        for (int radius : radii) {
            for (int angle = 0; angle < 360; angle += 45) {
                double x = at.x() + radius * cos(toRadians(angle));
                double y = at.y() + radius * sin(toRadians(angle));
                if (collision.blocked(x, y, Player.RADIUS)) continue;
                // Stop before the target's own obstacle. The last few steps cannot cross room walls.
                if (object && !clear(new CampusTargets.Point(x,y), new CampusTargets.Point(
                        at.x() + 3 * cos(toRadians(angle)), at.y() + 3 * sin(toRadians(angle))), collision, .75)) continue;
                result.add(new CampusTargets.Point(x, y));
            }
        }
        return List.copyOf(result);
    }

    static CampusTargets.Point closest(CampusTargets.Point at, Player.Collision collision, int limit) {
        if (!collision.blocked(at.x(), at.y(), Player.RADIUS)) return at;
        for (int radius = 1; radius <= limit; radius++) {
            for (int angle = 0; angle < 360; angle += 30) {
                double x = at.x() + radius * cos(toRadians(angle));
                double y = at.y() + radius * sin(toRadians(angle));
                if (!collision.blocked(x, y, Player.RADIUS)) return new CampusTargets.Point(x, y);
            }
        }
        return null;
    }

    static boolean clear(CampusTargets.Point from, CampusTargets.Point to, Player.Collision collision, double radius) {
        int steps = max(1, (int) ceil(from.distance(to) / .65));
        for (int i = 1; i <= steps; i++) {
            double t = (double)i / steps;
            if (collision.blocked(from.x() + (to.x() - from.x()) * t, from.y() + (to.y() - from.y()) * t, radius)) return false;
        }
        return true;
    }

    private static final class Grid {
        record Node(int index, double distance, double score) { }
        private static final double CLEARANCE = Player.RADIUS + .36;
        private final int cols, rows, step;
        private final Player.Collision collision;
        private final byte[] open;

        Grid(int width, int height, int step, Player.Collision collision) {
            cols = width / step + 1;
            rows = height / step + 1;
            this.step = step;
            this.collision = collision;
            open = new byte[cols * rows];
        }

        private CampusTargets.Point point(int index) {
            return new CampusTargets.Point(index % cols * step, index / cols * step);
        }

        private boolean open(int index) {
            if (open[index] == 0) {
                var point = point(index);
                open[index] = (byte)(collision.blocked(point.x(), point.y(), CLEARANCE) ? 2 : 1);
            }
            return open[index] == 1;
        }

        private static double heuristic(CampusTargets.Point at, List<CampusTargets.Point> goals) {
            double minimum = POSITIVE_INFINITY;
            for (var goal : goals) minimum = min(minimum, at.distance(goal));
            return minimum;
        }

        List<CampusTargets.Point> find(CampusTargets.Point from, List<CampusTargets.Point> goals) {
            if (Thread.currentThread().isInterrupted() || collision.blocked(from.x(),from.y(),Player.RADIUS)) return null;
            goals=goals.stream().filter(to -> !collision.blocked(to.x(),to.y(),Player.RADIUS)).toList();
            if (goals.isEmpty()) return null;
            var directGoals = new ArrayList<>(goals);
            directGoals.sort(Comparator.comparingDouble(from::distance));
            if (clear(from, directGoals.get(0), collision, CLEARANCE)) return List.of(from, directGoals.get(0));
            double[] distance = new double[open.length];
            Arrays.fill(distance, POSITIVE_INFINITY);
            int[] previous = new int[open.length];
            var queue = new PriorityQueue<Node>(Comparator.comparingDouble(Node::score)
                    .thenComparing(Comparator.comparingDouble(Node::distance).reversed()));
            int col = (int)round(from.x() / step), row = (int)round(from.y() / step);
            for (int y = max(0, row - 2); y <= min(rows - 1, row + 2); y++) {
                for (int x = max(0, col - 2); x <= min(cols - 1, col + 2); x++) {
                    int index = y * cols + x;
                    if (!open(index)) continue;
                    var point = point(index);
                    if (!clear(from, point, collision, Player.RADIUS)) continue;
                    distance[index] = from.distance(point);
                    previous[index] = -1;
                    queue.add(new Node(index, distance[index], distance[index] + heuristic(point, goals)));
                }
            }

            int last = -1;
            CampusTargets.Point end = null;
            double best = POSITIVE_INFINITY;
            while (!queue.isEmpty() && !Thread.currentThread().isInterrupted()) {
                Node next = queue.remove();
                if (next.score >= best) break;
                int index = next.index;
                if (distance[index] != next.distance) continue;
                var at = point(index);
                for (var goal : goals) {
                    double gap = at.distance(goal);
                    if (gap > step * 2.7 || next.distance + gap >= best) continue;
                    if (clear(at, goal, collision, Player.RADIUS)) {
                        best = next.distance + gap;
                        last = index;
                        end = goal;
                    }
                }
                int x = index % cols, y = index / cols;
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        if (dx == 0 && dy == 0 || x + dx < 0 || x + dx >= cols || y + dy < 0 || y + dy >= rows) continue;
                        int neighbor = index + dy * cols + dx;
                        double cost = next.distance + (dx == 0 || dy == 0 ? step : step * sqrt(2));
                        if (cost >= distance[neighbor] || !open(neighbor)) continue;
                        if (dx != 0 && dy != 0 && (!open(index + dx) || !open(index + dy * cols))) continue;
                        var to = point(neighbor);
                        if (!clear(at, to, collision, CLEARANCE)) continue;
                        distance[neighbor] = cost;
                        previous[neighbor] = index;
                        queue.add(new Node(neighbor, cost, cost + heuristic(to, goals)));
                    }
                }
            }
            if (end == null) return null;
            var reverse = new ArrayList<CampusTargets.Point>();
            reverse.add(end);
            for (int i = last; i >= 0; i = previous[i]) reverse.add(point(i));
            reverse.add(from);
            Collections.reverse(reverse);
            var simplified = new ArrayList<CampusTargets.Point>();
            int i = 0;
            simplified.add(reverse.get(0));
            while (i < reverse.size() - 1) {
                int j = min(reverse.size() - 1, i + 18);
                while (j > i + 1 && !clear(reverse.get(i), reverse.get(j), collision, CLEARANCE)) j--;
                simplified.add(reverse.get(j));
                i = j;
            }
            return List.copyOf(simplified);
        }
    }

    static void draw(Graphics2D graphics, Leg leg, double stroke, float phase) {
        if (leg == null || leg.points().isEmpty()) return;
        var g = (Graphics2D) graphics.create();
        var path = new Path2D.Double();
        var first = leg.points().get(0);
        path.moveTo(first.x(), first.y());
        for (int i = 1; i < leg.points().size(); i++) {
            var p = leg.points().get(i);
            path.lineTo(p.x(), p.y());
        }
        g.setColor(new Color(28, 101, 93, 222));
        float s = (float) stroke;
        g.setStroke(new BasicStroke(s, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1, new float[]{s * 3, s * 3}, phase % (s * 6)));
        g.draw(path);
        var last = leg.points().get(leg.points().size()-1);
        g.fill(new java.awt.geom.Ellipse2D.Double(last.x() - stroke*2.3, last.y() - stroke*2.3, stroke*4.6, stroke*4.6));
        g.dispose();
    }
}
