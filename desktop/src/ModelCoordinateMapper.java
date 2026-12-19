import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;

/** Fixed north-up similarity from Blender metres to the existing Swing world. */
final class ModelCoordinateMapper {
    static final double SCALE = 2.0902826968889388;
    private static final double ORIGIN_X = 1269.5 - 166.111 * SCALE;
    private static final double ORIGIN_Y = 985 - 144.992 * SCALE;

    private ModelCoordinateMapper() { }

    static AffineTransform modelToWorld() {
        return new AffineTransform(SCALE, 0, 0, -SCALE, ORIGIN_X, ORIGIN_Y);
    }

    static Point2D.Double point(double x, double y) {
        return new Point2D.Double(ORIGIN_X + x * SCALE, ORIGIN_Y - y * SCALE);
    }

    static Point2D.Double metres(double x, double y) {
        return new Point2D.Double((x - ORIGIN_X) / SCALE, (ORIGIN_Y - y) / SCALE);
    }
}
