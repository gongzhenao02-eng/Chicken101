import java.awt.*;
import java.awt.geom.*;
import java.util.List;

import javax.swing.*;

/** The markers use the same compass and coordinates as the playable doors. */
final class DoorSketch extends JComponent {
    private List<CampusDoors.Door> doors = List.of();
    private int selected;

    void showDoors(List<CampusDoors.Door> doors, int selected) {
        this.doors = doors;
        this.selected = selected;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        if (doors.isEmpty() || getWidth() < 65 || getHeight() < 48) return;
        var g = CampusTheme.graphics(graphics);
        g.setColor(new Color(223, 238, 242));
        g.fillRoundRect(0, 0, getWidth(), getHeight(), 24, 24);
        var bounds = new Rectangle2D.Double();
        bounds.setRect(doors.get(0).building().shape.getBounds2D());
        for (var door : doors) {
            bounds.add(door.building().shape.getBounds2D());
            bounds.add(door.outsideX(), door.outsideY());
        }
        double scale =
                Math.min(
                        (getWidth() - 54) / Math.max(1, bounds.width),
                        (getHeight() - 38) / Math.max(1, bounds.height));
        var transform = AffineTransform.getTranslateInstance(getWidth() * .5, getHeight() * .5);
        transform.scale(scale, scale);
        transform.translate(-bounds.getCenterX(), -bounds.getCenterY());
        g.setColor(new Color(151, 195, 209));
        for (var door : doors) g.fill(transform.createTransformedShape(door.building().shape));
        for (int i = 0; i < doors.size(); i++) {
            var door = doors.get(i);
            var p = transform.transform(new Point2D.Double(door.outsideX(), door.outsideY()), null);
            int r = i == selected ? 8 : 4;
            g.setColor(i == selected ? CampusTheme.NAVY : CampusTheme.GREEN);
            g.fill(new Ellipse2D.Double(p.getX() - r, p.getY() - r, r * 2, r * 2));
        }
        g.setColor(CampusTheme.NAVY);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        g.drawString("↑ N", 12, 18);
        g.dispose();
    }
}
