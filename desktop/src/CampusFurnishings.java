import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;

/** Seats and the west court mesh. Only their supports occupy walkable ground. */
final class CampusFurnishings {
    private record Piece(double baseY, Shape base, Shape ink, Shape highlights) { }
    private static final List<Piece> PIECES = build();
    private static final Color WOOD = new Color(131, 96, 74);
    private static final Color STEEL = new Color(68, 88, 84);
    private static final Color RIM = new Color(202, 180, 146);
    private CampusFurnishings() { }

    private static List<Piece> build() {
        var pieces = new ArrayList<Piece>();
        for (double[] site : new double[][]{{1048,681},{1132,714},{1077,390},{1287,390},{310,929}}) {
            double x = site[0], y = site[1] + 3.3;
            var seat = new Area();
            var edges = new Area();
            for (double dy : new double[]{-2.6, -1.95, -1.3}) {
                seat.add(new Area(new Rectangle2D.Double(x, y + dy, 7.6, .55)));
                edges.add(new Area(new Rectangle2D.Double(x, y + dy, 7.6, .13)));
            }
            for (double dx : new double[]{.7, 6.25}) {
                seat.add(new Area(new Rectangle2D.Double(x + dx, y - 2.6, .39, 2.6)));
            }
            pieces.add(new Piece(y, new Rectangle2D.Double(x + .4, y - .65, 6.8, 1.05), seat, edges));
        }
        // The existing west sideline, with a nine-unit walk-through opposite mid-court.
        addFence(pieces, 894, 914);
        addFence(pieces, 923, 942);
        return List.copyOf(pieces);
    }

    private static void addFence(List<Piece> pieces, double start, double end) {
        final double x = 326;
        for (double y = start; y < end; y += 5) {
            double bottom = Math.min(y + 5, end);
            Path2D mesh = new Path2D.Double();
            for (double knot = y - 3; knot < bottom + 2; knot += 1.3) {
                mesh.moveTo(x, knot); mesh.lineTo(x - 1.7, knot - 2.3);
                mesh.moveTo(x, knot); mesh.lineTo(x - 1.7, knot + 2.3);
            }
            var sheet = CampusInk.path(x, y, x, bottom, x - 1.7, bottom - 3.2, x - 1.7, y - 3.2);
            Area wire = new Area(new BasicStroke(.12f).createStrokedShape(mesh));
            wire.intersect(new Area(sheet));
            Path2D frame = new Path2D.Double();
            frame.moveTo(x, y); frame.lineTo(x - 1.7, y - 3.2); frame.lineTo(x - 1.7, bottom - 3.2);
            if (bottom == end) frame.lineTo(x, bottom);
            var trim = new BasicStroke(.28f).createStrokedShape(frame);
            wire.add(new Area(trim));
            pieces.add(new Piece(bottom, new Rectangle2D.Double(x - .22, y, .44, bottom - y), wire, trim));
        }
    }

    static void addSolids(List<Shape> solids) {
        for (Piece item : PIECES) solids.add(item.base);
    }

    static void draw(Graphics2D g, Rectangle2D view) {
        for (Piece item : PIECES) {
            if (!item.ink.intersects(view)) continue;
            boolean seat = item.base.getBounds2D().getWidth() > 1;
            if (seat) {
                Rectangle2D b = item.base.getBounds2D();
                g.setColor(new Color(63, 70, 68, 60));
                g.fill(CampusInk.path(b.getMinX(), item.baseY, b.getMaxX(), item.baseY,
                        b.getMaxX() + 2.2, item.baseY + 1.1, b.getMinX() + 2.2, item.baseY + 1.1));
            }
            g.setColor(seat ? WOOD : STEEL);
            g.fill(item.ink);
            g.setColor(RIM);
            g.fill(item.highlights);
        }
    }

    static Area clipBehind(Area visible, double feetY, Rectangle2D body) {
        for (Piece item : PIECES) {
            if (feetY >= item.baseY || !item.ink.intersects(body)) continue;
            if (visible == null) visible = new Area(body);
            visible.subtract(new Area(item.ink));
        }
        return visible;
    }
}
