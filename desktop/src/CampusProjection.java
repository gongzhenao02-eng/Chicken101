import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

/** One isotropic transform for world painting, component pixels, and map picking. */
record CampusProjection(double originX, double originY, double scale) {
    CampusProjection {
        if (!(scale > 0) || !Double.isFinite(scale)) throw new IllegalArgumentException("invalid scale");
    }

    static CampusProjection map(int x, int y, int width, int height) {
        double scale = Math.min(width / (double) CampusWorld.WIDTH, height / (double) CampusWorld.HEIGHT);
        return new CampusProjection(x + (width - CampusWorld.WIDTH * scale) / 2,
                y + (height - CampusWorld.HEIGHT * scale) / 2, scale);
    }

    static CampusProjection campus(double feetX, double feetY, double zoom, int width, int height,
                                   int leftInset, int rightInset) {
        // Frame both the tower crown and the walk up from Duke Avenue. Ease into a
        // pedestrian view as the player leaves the approach. Wheel zoom stays proportional.
        double t = Math.max(0, 1 - Point2D.distance(feetX, feetY, Player.SPAWN_X, Player.SPAWN_Y) / 118);
        double weight = t * t * (3 - 2 * t);
        double approachHeight = Player.SPAWN_Y - (CampusMapDetails.TOWER_Y - 80) + 30;
        double openingScale = Math.min(6, height / approachHeight);
        double scale = zoom * (6 + weight * (openingScale - 6));
        double anchorX = (leftInset + width - rightInset) * .5;
        double lead = Math.min((approachHeight / 2 - 17) * scale, height * .40) * weight;
        return new CampusProjection(anchorX - feetX * scale, height * .5 + lead - feetY * scale, scale);
    }

    Point2D.Double pixel(double x, double y) {
        return new Point2D.Double(originX + x * scale, originY + y * scale);
    }

    Point2D.Double world(double x, double y) {
        return new Point2D.Double((x - originX) / scale, (y - originY) / scale);
    }

    Rectangle2D view(Rectangle component) {
        Point2D p = world(component.x, component.y);
        return new Rectangle2D.Double(p.getX(), p.getY(), component.width / scale, component.height / scale);
    }

    void apply(Graphics2D g) {
        g.translate(originX, originY);
        g.scale(scale, scale);
    }
}
