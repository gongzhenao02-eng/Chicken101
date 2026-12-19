import java.awt.*;
import java.awt.event.*;
import javax.swing.*;
import javax.swing.border.AbstractBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.ColorUIResource;
import javax.swing.plaf.FontUIResource;
import javax.swing.plaf.basic.*;

/** DKU-inspired colors and shared Swing components for 校园植物手记. */
public final class CampusTheme {
    static final Color NAVY = new Color(0x003A70);
    static final Color GREEN = new Color(0x246B52);
    static final Color CREAM = new Color(0xFFF9ED);
    static final Color LEAF = new Color(0xE8F1DF);
    static final Color SKY = new Color(0xEAF2FA);
    static final Color PINK = new Color(0xDFA5B2);
    static final Color GOLD = new Color(0xC89A50);
    static final Color INK = new Color(0x102E42);
    static final Color QUIET = new Color(0x455D63);
    static final Color LINE = new Color(0xC9D8D1);
    static final Color SURFACE = new Color(0xFFFEF8);
    static final Color RED = new Color(0xA93637);
    static final Color ROSE_WASH = new Color(0xFAE9EC);
    static final Color GOLD_WASH = new Color(0xFBF0D3);
    static final Color OVERLAY = new Color(16, 29, 46, 158);
    static final int RADIUS = 26;
    static final int SPACE = 10;
    static final int CONTROL_HEIGHT = 32;
    private static final String PLANT = "campus.plant";
    private static final String ACTION = "campus.buttonStyle";
    private static boolean installed;

    enum Action { PRIMARY, SECONDARY, DANGER, SELECTED }

    private CampusTheme() { }

    static Font font(int weight, int size) { return new Font(Font.DIALOG, weight, size); }
    static Font titleFont(int size) { return new Font(Font.SERIF, Font.BOLD, size); }

    static void install() {
        if (installed) return;
        installed = true;
        var defaults = UIManager.getDefaults();
        for (String kind : new String[]{"Button","ToggleButton","CheckBox","RadioButton","Label","TextField",
                "TextArea","PasswordField","ComboBox","List","TabbedPane","OptionPane","TitledBorder","ToolTip"}) {
            defaults.put(kind + ".font", new FontUIResource(font(Font.PLAIN, 14)));
            defaults.put(kind + ".foreground", new ColorUIResource(INK));
        }
        defaults.put("ButtonUI", RoundButtonUI.class.getName());
        defaults.put("TextFieldUI", RoundTextUI.class.getName());
        defaults.put("PasswordFieldUI", RoundPasswordUI.class.getName());
        defaults.put("ComboBoxUI", RoundComboUI.class.getName());
        defaults.put("ScrollBarUI", RoundScrollUI.class.getName());
        defaults.put("TabbedPaneUI", NotebookTabsUI.class.getName());
        defaults.put("Panel.background", new ColorUIResource(CREAM));
        defaults.put("OptionPane.background", new ColorUIResource(CREAM));
        defaults.put("ScrollPane.background", new ColorUIResource(CREAM));
        defaults.put("TabbedPane.background", new ColorUIResource(CREAM));
        defaults.put("TabbedPane.contentAreaColor", new ColorUIResource(CREAM));
        defaults.put("SplitPane.background", new ColorUIResource(CREAM));
        defaults.put("CheckBox.background", new ColorUIResource(CREAM));
        defaults.put("RadioButton.background", new ColorUIResource(CREAM));
        defaults.put("ComboBox.background", new ColorUIResource(SURFACE));
        defaults.put("List.background", new ColorUIResource(SURFACE));
        defaults.put("List.selectionBackground", new ColorUIResource(SKY));
        defaults.put("List.selectionForeground", new ColorUIResource(NAVY));
        for (String kind : new String[]{"TextField","TextArea","PasswordField","TextPane","EditorPane"}) {
            defaults.put(kind + ".background", new ColorUIResource(SURFACE));
            defaults.put(kind + ".foreground", new ColorUIResource(INK));
            defaults.put(kind + ".selectionBackground", new ColorUIResource(SKY));
            defaults.put(kind + ".selectionForeground", new ColorUIResource(NAVY));
        }
        defaults.put("ScrollBar.width", 12);
    }

    static <T extends JComponent> T plant(T component, BotanicalArt.Plant plant) {
        component.putClientProperty(PLANT, plant);
        return component;
    }

    static BotanicalArt.Plant plantOf(Component component) {
        for (Component current = component; current != null; current = current.getParent()) {
            if (current instanceof JComponent c && c.getClientProperty(PLANT) instanceof BotanicalArt.Plant plant) return plant;
        }
        return BotanicalArt.Plant.GARDEN;
    }

    static Graphics2D graphics(Graphics g) {
        var p = (Graphics2D) g.create();
        p.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        p.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return p;
    }

    static Color mix(Color a, Color b, double amount) {
        return new Color((int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * amount),
                (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * amount),
                (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * amount));
    }

    static Color wash(BotanicalArt.Plant plant) {
        return switch (plant) {
            case GINKGO, CHRYSANTHEMUM, OSMANTHUS, MAPLE -> GOLD_WASH;
            case CAMELLIA, PLUM, MAGNOLIA, ORCHID -> ROSE_WASH;
            case LOTUS, WILLOW -> SKY;
            default -> LEAF;
        };
    }

    static void card(Graphics2D g, int x, int y, int w, int h, Color fill) {
        if (w <= 0 || h <= 0) return;
        g.setColor(fill);
        g.fillRoundRect(x, y, w, h, RADIUS, RADIUS);
        g.setColor(LINE);
        g.drawRoundRect(x, y, w, h, RADIUS, RADIUS);
    }

    static void overlay(Graphics2D g, int width, int height, int x, int y, int w, int h,
                        BotanicalArt.Plant plant) {
        g.setColor(OVERLAY);
        g.fillRect(0, 0, width, height);
        g.setColor(new Color(22, 35, 48, 69));
        g.fillRoundRect(x + 5, y + 8, w, h, RADIUS, RADIUS);
        card(g, x, y, w, h, CREAM);
        BotanicalArt.draw(g, plant, x + w - 110, y + 3, 95, 68);
    }

    static void paper(Graphics2D g, int x, int y, int w, int h, Color base) {
        g.setColor(base);
        g.fillRect(x, y, w, h);
        g.setColor(new Color(88, 103, 83, 17));
        for (int row = y + 8; row < y + h; row += 9) {
            for (int col = x + 6 + (row % 5); col < x + w; col += 13) g.fillRect(col, row, 1, 1);
        }
    }

    static PaperCard panel(LayoutManager layout, Color fill) { return new PaperCard(layout, fill); }

    static final class PaperCard extends JPanel {
        PaperCard(LayoutManager layout, Color fill) {
            super(layout);
            setOpaque(false);
            setBackground(fill);
        }
        @Override protected void paintComponent(Graphics graphics) {
            var g = CampusTheme.graphics(graphics);
            card(g, 0, 0, getWidth() - 1, getHeight() - 1, getBackground());
            g.dispose();
        }
    }

    static void inset(JComponent c, int amount) { c.setBorder(new EmptyBorder(amount, amount, amount, amount)); }

    static JPanel stack() {
        var panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        return panel;
    }

    static JLabel label(String value, int size, Color color, boolean bold) {
        var label = new JLabel(value);
        label.putClientProperty("html.disable", Boolean.TRUE);
        label.setFont(font(bold ? Font.BOLD : Font.PLAIN, size));
        label.setForeground(color);
        return label;
    }

    static JLabel section(String value, BotanicalArt.Plant specimen) {
        var label = label(value, 15, NAVY, true);
        label.setIcon(BotanicalArt.icon(specimen, 24));
        label.setIconTextGap(5);
        label.setBorder(new EmptyBorder(0, 0, 4, 0));
        return label;
    }

    static final class Header extends JPanel {
        private final JLabel title = label("", 26, NAVY, true);
        private final JLabel detail = label("", 13, QUIET, false);
        private BotanicalArt.Plant specimen;

        Header(String text, String subtitle, BotanicalArt.Plant specimen, boolean compact) {
            super(new BorderLayout());
            setOpaque(false);
            int artWidth = compact ? 94 : 151;
            setBorder(new EmptyBorder(compact ? 8 : 10, 16, compact ? 8 : 10, artWidth));
            var copy = new JPanel(new GridLayout(subtitle.isEmpty() ? 1 : 2, 1, 0, 0));
            copy.setOpaque(false);
            title.setFont(titleFont(compact ? 22 : 31));
            copy.add(title);
            if (!subtitle.isEmpty()) copy.add(detail);
            add(copy, BorderLayout.CENTER);
            setPreferredSize(new Dimension(300, compact ? 54 : 84));
            update(text, subtitle, specimen);
        }

        void update(String text, String subtitle, BotanicalArt.Plant specimen) {
            this.specimen = specimen;
            title.setText(text);
            detail.setText(subtitle);
            plant(this, specimen);
            repaint();
        }

        @Override protected void paintComponent(Graphics graphics) {
            var g = CampusTheme.graphics(graphics);
            int w = getWidth(), h = getHeight();
            if (w > 0 && h > 0) {
                g.clip(new java.awt.geom.RoundRectangle2D.Double(0, 0, w - 1, h - 1, RADIUS, RADIUS));
                g.setPaint(new GradientPaint(0, 0, wash(specimen), w, h, mix(wash(specimen), CREAM, .48)));
                g.fillRect(0, 0, w, h);
                g.setColor(new Color(66, 100, 78, 41));
                for (int i = 0; i < 6; i++) g.drawLine(w - 144, 11 + i * 11, w - 12, 11 + i * 11);
                BotanicalArt.draw(g, specimen, w - Math.min(152, h * 1.55), -3, Math.min(152, h * 1.55), h + 6);
                g.setClip(0, 0, w, h);
                g.setColor(LINE);
                g.drawRoundRect(0, 0, w - 1, h - 1, RADIUS, RADIUS);
            }
            g.dispose();
        }
    }

    static JPanel empty(String title, String detail, BotanicalArt.Plant specimen) {
        var content = stack();
        inset(content, 10);
        var art = new JLabel(BotanicalArt.icon(specimen, 82));
        art.setAlignmentX(Component.CENTER_ALIGNMENT);
        var heading = label(title, 15, NAVY, true);
        heading.setAlignmentX(Component.CENTER_ALIGNMENT);
        var caption = label(detail, 12, QUIET, false);
        caption.setAlignmentX(Component.CENTER_ALIGNMENT);
        content.add(Box.createVerticalGlue()); content.add(art); content.add(heading);
        content.add(Box.createVerticalStrut(4)); content.add(caption); content.add(Box.createVerticalGlue());
        return plant(content, specimen);
    }

    static JScrollPane scroll(Component content) {
        var view = new JScrollPane(content);
        return styleScroll(view);
    }

    static JScrollPane styleScroll(JScrollPane scroll) {
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(new EmptyBorder(0, 0, 0, 0));
        scroll.setOpaque(false);
        scroll.getViewport().setBackground(SURFACE);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        scroll.getVerticalScrollBar().setUI(new RoundScrollUI());
        return scroll;
    }

    static <T extends AbstractButton> T button(T b, Action action) {
        b.putClientProperty(ACTION, action);
        b.putClientProperty("html.disable", Boolean.TRUE);
        b.setFont(font(Font.BOLD, 13));
        b.setMargin(new Insets(5, 12, 5, 12));
        b.setBorder(new EmptyBorder(5, 11, 5, 11));
        b.setOpaque(false);
        b.setRolloverEnabled(true);
        if (b instanceof JButton) b.setUI(new RoundButtonUI());
        return b;
    }

    static JButton button(String text, Action action, Runnable task) {
        var button = button(new JButton(text), action);
        button.addActionListener(event -> task.run());
        return button;
    }

    static void field(JComponent c) {
        c.setFont(font(Font.PLAIN, 14));
        if (c instanceof JTextField t) {
            t.setUI(t instanceof JPasswordField ? new RoundPasswordUI() : new RoundTextUI());
        }
        if (c instanceof JComboBox<?> combo) combo.setUI(new RoundComboUI());
        c.setBorder(new FieldBorder());
        c.setForeground(INK);
        c.setBackground(SURFACE);
    }

    static void chip(Graphics2D g, String text, int x, int y, int available, Color background, Color ink) {
        if (available < 8) return;
        g.setFont(font(Font.BOLD, 11));
        String display = fit(text, g.getFontMetrics(), available - 10);
        if (display.isEmpty()) return;
        int width = Math.min(available, g.getFontMetrics().stringWidth(display) + 10);
        g.setColor(background);
        g.fillRoundRect(x, y, width, 17, 8, 8);
        g.setColor(ink);
        g.drawString(display, x + 5, y + 12);
    }

    static String fit(String value, FontMetrics metrics, int width) {
        if (width <= 0 || value.isEmpty()) return "";
        if (metrics.stringWidth(value) <= width) return value;
        int room = width - metrics.stringWidth("…");
        if (room < 0) return "";
        int start = 0, end = value.length();
        while (start < end) {
            int middle = start + (end - start + 1) / 2;
            if (metrics.stringWidth(value.substring(0, middle)) <= room) start = middle;
            else end = middle - 1;
        }
        if (start > 0 && Character.isHighSurrogate(value.charAt(start - 1))) start--;
        return value.substring(0, start) + "…";
    }

    static JPanel row(Component... items) { return flow(FlowLayout.LEADING, items); }

    static JPanel flow(int position, Component... items) {
        var layout = new FlowLayout(position, 7, 4) {
            @Override public Dimension preferredLayoutSize(Container parent) {
                Dimension natural = super.preferredLayoutSize(parent);
                int width = parent.getWidth();
                if (parent.getParent() != null && parent.getParent().getWidth() > 0) {
                    width = width > 0 ? Math.min(width, parent.getParent().getWidth()) : parent.getParent().getWidth();
                }
                if (width <= 0 || natural.width <= width) return natural;
                var insets = parent.getInsets();
                int limit = width - insets.left - insets.right - 2 * getHgap();
                int used = 0, height = 0, rowHeight = 0;
                for (Component c : parent.getComponents()) {
                    if (!c.isVisible()) continue;
                    var size = c.getPreferredSize();
                    if (used > 0 && used + size.width > limit) {
                        height += rowHeight + getVgap(); used = 0; rowHeight = 0;
                    }
                    used += size.width + getHgap();
                    rowHeight = Math.max(rowHeight, size.height);
                }
                return new Dimension(width, height + rowHeight + 2*getVgap() + insets.top + insets.bottom);
            }
        };
        var row = new JPanel(layout);
        row.setOpaque(false);
        row.addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) { row.revalidate(); }
        });
        for (Component c : items) row.add(c);
        return row;
    }

    static class FieldBorder extends AbstractBorder {
        @Override public Insets getBorderInsets(Component c, Insets i) {
            i.set(7, 10, 7, 10); return i;
        }
        @Override public void paintBorder(Component c, Graphics graphics, int x, int y, int w, int h) {
            var g = CampusTheme.graphics(graphics);
            boolean focus = c.isFocusOwner() || c instanceof JComboBox<?> b && b.isPopupVisible();
            g.setColor(focus ? NAVY : LINE);
            g.setStroke(new BasicStroke(focus ? 1.6f : 1));
            g.drawRoundRect(x + 1, y + 1, w - 3, h - 3, 10, 10);
            g.dispose();
        }
    }

    public static class RoundTextUI extends BasicTextFieldUI {
        public static ComponentUI createUI(JComponent c) { return new RoundTextUI(); }
        @Override protected void installDefaults() {
            super.installDefaults();
            if (getComponent().getBorder() == null || getComponent().getBorder() instanceof javax.swing.plaf.UIResource)
                getComponent().setBorder(new FieldBorder());
        }
        @Override protected void paintBackground(Graphics g) { fillField(g, getComponent()); }
    }

    public static class RoundPasswordUI extends BasicPasswordFieldUI {
        public static ComponentUI createUI(JComponent c) { return new RoundPasswordUI(); }
        @Override protected void paintBackground(Graphics g) { fillField(g, getComponent()); }
    }

    private static void fillField(Graphics graphics, JComponent c) {
        var g = CampusTheme.graphics(graphics);
        g.setColor(c.isEnabled() ? c.getBackground() : mix(CREAM, LINE, .2));
        g.fillRoundRect(1, 1, c.getWidth() - 2, c.getHeight() - 2, 10, 10);
        g.dispose();
    }

    public static class RoundComboUI extends BasicComboBoxUI {
        public static ComponentUI createUI(JComponent c) { return new RoundComboUI(); }
        @Override protected void installDefaults() {
            super.installDefaults();
            if (comboBox.getBorder() == null || comboBox.getBorder() instanceof javax.swing.plaf.UIResource)
                comboBox.setBorder(new FieldBorder());
            comboBox.setOpaque(false);
        }
        @Override public void paint(Graphics g, JComponent c) {
            fillField(g, c);
            super.paint(g, c);
        }
        @Override protected JButton createArrowButton() {
            var arrow = new JButton() {
                @Override protected void paintComponent(Graphics graphics) {
                    var g = CampusTheme.graphics(graphics);
                    int x = getWidth() / 2, y = getHeight() / 2;
                    g.setColor(isEnabled() ? NAVY : QUIET);
                    g.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g.drawPolyline(new int[]{x-4,x,x+4}, new int[]{y-2,y+2,y-2}, 3);
                    g.dispose();
                }
            };
            arrow.setBorder(new EmptyBorder(0, 0, 0, 0));
            arrow.setOpaque(false);
            arrow.setContentAreaFilled(false);
            arrow.setPreferredSize(new Dimension(23, CONTROL_HEIGHT));
            arrow.setFocusable(false);
            return arrow;
        }
        @Override public void paintCurrentValueBackground(Graphics g, Rectangle bounds, boolean focus) { }
    }

    public static class RoundButtonUI extends BasicButtonUI {
        public static ComponentUI createUI(JComponent c) { return new RoundButtonUI(); }
        @Override protected void installDefaults(AbstractButton button) {
            super.installDefaults(button);
            button.setRolloverEnabled(true);
            if (button.getBorder() == null || button.getBorder() instanceof javax.swing.plaf.UIResource)
                button.setBorder(new EmptyBorder(5, 11, 5, 11));
            button.setOpaque(false);
        }
        private Action variant(AbstractButton b) {
            return b.getClientProperty(ACTION) instanceof Action action ? action : null;
        }
        @Override public void paint(Graphics graphics, JComponent c) {
            var b = (AbstractButton)c;
            var g = CampusTheme.graphics(graphics);
            Action action = variant(b);
            Color base = action == null ? b.getBackground() : switch (action) {
                case PRIMARY -> GREEN;
                case SECONDARY -> SURFACE;
                case DANGER -> ROSE_WASH;
                case SELECTED -> LEAF;
            };
            if (base == null) base = SURFACE;
            var model = b.getModel();
            if (!b.isEnabled()) base = mix(CREAM, LINE, .25);
            else if (model.isPressed()) base = mix(base, INK, .12);
            else if (model.isRollover() || model.isSelected()) base = mix(base, action == Action.PRIMARY ? SKY : LEAF, .21);
            int w = b.getWidth(), h = b.getHeight();
            if (b.isContentAreaFilled() && w > 3 && h > 3) {
                g.setColor(base);
                if(action==Action.PRIMARY)
                    g.setPaint(new GradientPaint(0,0,mix(base,SKY,.06),0,h,mix(base,INK,.26)));
                g.fillRoundRect(1, 1, w - 2, h - 2, 24, 24);
                g.setColor(action == Action.PRIMARY ? NAVY : action == Action.DANGER ? mix(PINK, RED, .2) : LINE);
                g.drawRoundRect(1, 1, w - 3, h - 3, 24, 24);
            }
            super.paint(g, c);
            g.dispose();
        }
        @Override protected void paintText(Graphics g, AbstractButton button, Rectangle text, String value) {
            Action action = variant(button);
            if (!button.isEnabled()) g.setColor(QUIET);
            else if (action == null) g.setColor(button.getForeground());
            else g.setColor(switch (action) {
                case PRIMARY -> Color.WHITE;
                case DANGER -> RED;
                case SELECTED -> GREEN;
                case SECONDARY -> NAVY;
            });
            javax.swing.plaf.basic.BasicGraphicsUtils.drawStringUnderlineCharAt(g, value,
                    button.getDisplayedMnemonicIndex(), text.x, text.y + g.getFontMetrics().getAscent());
        }
        @Override protected void paintFocus(Graphics g, AbstractButton b, Rectangle v, Rectangle t, Rectangle i) {
            var p = CampusTheme.graphics(g);
            p.setColor(variant(b) == Action.PRIMARY ? CREAM : NAVY);
            p.setStroke(new BasicStroke(1.7f));
            p.drawRoundRect(3, 3, b.getWidth() - 7, b.getHeight() - 7, 8, 8);
            p.dispose();
        }
    }

    public static class RoundScrollUI extends BasicScrollBarUI {
        public static ComponentUI createUI(JComponent c) { return new RoundScrollUI(); }
        @Override protected JButton createDecreaseButton(int orientation) { return arrow(); }
        @Override protected JButton createIncreaseButton(int orientation) { return arrow(); }
        private JButton arrow() {
            var b = new JButton();
            b.setPreferredSize(new Dimension(0, 0));
            b.setFocusable(false);
            return b;
        }
        @Override protected void paintTrack(Graphics graphics, JComponent c, Rectangle r) {
            var g = CampusTheme.graphics(graphics);
            g.setColor(CREAM);
            g.fillRoundRect(r.x, r.y, r.width, r.height, 8, 8);
            g.dispose();
        }
        @Override protected void paintThumb(Graphics graphics, JComponent c, Rectangle r) {
            if (r.isEmpty()) return;
            var g = CampusTheme.graphics(graphics);
            g.setColor(isDragging || isThumbRollover() ? GREEN : mix(LINE, GREEN, .28));
            g.fillRoundRect(r.x + 2, r.y + 2, Math.max(1, r.width - 4), Math.max(1, r.height - 4), 8, 8);
            g.dispose();
        }
        @Override protected Dimension getMinimumThumbSize() { return new Dimension(11, 28); }
    }

    public static class NotebookTabsUI extends BasicTabbedPaneUI {
        public static ComponentUI createUI(JComponent c) { return new NotebookTabsUI(); }
        @Override protected void installDefaults() {
            super.installDefaults();
            tabInsets = new Insets(6, 15, 6, 15);
            selectedTabPadInsets = new Insets(0, 0, 0, 0);
            contentBorderInsets = new Insets(4, 0, 0, 0);
        }
        @Override protected void paintTabBackground(Graphics graphics, int placement, int index,
                                                     int x, int y, int w, int h, boolean selected) {
            var g = CampusTheme.graphics(graphics);
            g.setColor(selected ? SKY : index == getRolloverTab() ? LEAF : SURFACE);
            g.fillRoundRect(x + 1, y + 1, w - 3, h - 2, 11, 11);
            if (selected) {
                g.setColor(NAVY);
                g.fillRoundRect(x + 13, y + h - 4, Math.max(6, w - 27), 3, 3, 3);
            }
            g.dispose();
        }
        @Override protected void paintTabBorder(Graphics g, int placement, int index,
                                                 int x, int y, int w, int h, boolean selected) { }
        @Override protected void paintContentBorder(Graphics g, int placement, int selected) { }
        @Override protected void paintFocusIndicator(Graphics g, int placement, Rectangle[] rectangles,
                int index, Rectangle icon, Rectangle text, boolean selected) {
            if (selected && tabPane.hasFocus()) {
                var r = rectangles[index];
                g.setColor(NAVY);
                g.drawRoundRect(r.x+3,r.y+3,r.width-7,r.height-7,8,8);
            }
        }
    }

    /** Shows a full-height plant illustration in the same view used by a scrollable list. */
    static final class ListPage extends JPanel {
        private final CardLayout cards = new CardLayout();
        ListPage(Component list, JPanel empty) {
            setLayout(cards);
            setOpaque(false);
            add(list, "entries");
            add(empty, "empty");
            setMinimumSize(new Dimension(125, 75));
        }
        void showEntries(boolean show) { cards.show(this, show ? "entries" : "empty"); }
    }
}
