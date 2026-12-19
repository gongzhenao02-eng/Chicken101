import java.awt.*;

import javax.swing.*;

/** A compact cover above a detail pane, with wrapping independent of the body scroll. */
final class NotebookHeading extends JPanel {
    private final JTextArea title = line();
    private final JTextArea detail = line();
    private final Color accent;

    NotebookHeading(Color accent) {
        this.accent = accent;
        setOpaque(false);
        setLayout(new BorderLayout(0, 3));
        setBorder(BorderFactory.createEmptyBorder(8, 15, 8, 13));
        title.setFont(CampusTheme.titleFont(20));
        title.setForeground(CampusTheme.NAVY);
        detail.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        detail.setForeground(CampusTheme.INK);
        add(title, BorderLayout.CENTER);
        add(detail, BorderLayout.SOUTH);
    }

    void update(String heading, String meta) {
        title.setText(heading);
        detail.setText(meta);
        detail.setVisible(!meta.isEmpty());
        getAccessibleContext().setAccessibleName(heading + " " + meta);
        revalidate();
        repaint();
    }

    private static JTextArea line() {
        var area = new JTextArea(1, 1);
        area.setEditable(false);
        area.setFocusable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setOpaque(false);
        return area;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        var g = CampusTheme.graphics(graphics);
        g.setPaint(
                new GradientPaint(0, 0, accent, getWidth(), getHeight(), new Color(255, 249, 237)));
        g.fillRoundRect(0, 0, getWidth(), getHeight(), 24, 24);
        g.setColor(accent.darker());
        g.fillRoundRect(3, 8, 3, Math.max(1, getHeight() - 16), 3, 3);
        g.dispose();
    }
}
