import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;

final class CompanionView extends JPanel {
    static final Color INK = CampusTheme.INK;
    static final Color PAPER = CampusTheme.CREAM;
    static final Color GOLD = CampusTheme.GOLD;
    private final JPanel card = CampusTheme.panel(new BorderLayout(0, 10), PAPER);
    private final CampusTheme.Header heading = new CampusTheme.Header("", "", BotanicalArt.Plant.LOTUS, true);
    private final JPanel footer = CampusTheme.flow(FlowLayout.TRAILING);
    private JScrollPane scroll;
    private Runnable closeAction = () -> {};
    private int scale = 100;

    CompanionView() {
        setLayout(null);
        setOpaque(false);
        addMouseListener(new java.awt.event.MouseAdapter() {});
        card.setBorder(new EmptyBorder(20,24,18,24));
        card.setBackground(PAPER);
        card.add(heading, BorderLayout.NORTH);
        footer.setOpaque(false);
        card.add(footer, BorderLayout.SOUTH);
        add(card);
        setVisible(false);
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE,0), "back");
        getActionMap().put("back", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { closeAction.run(); }
        });
    }

    void scale(int scale) { this.scale = scale; }

    void show(String title, JComponent body, Runnable close, JButton... actions) {
        closeAction = close;
        var plant = specimen(title);
        CampusTheme.plant(this, plant);
        heading.update(title, "", plant);
        footer.removeAll();
        for (JButton action : actions) footer.add(action);
        footer.add(button("返回", close));
        if (scroll != null) card.remove(scroll);
        scroll = CampusTheme.scroll(body);
        scroll.getVerticalScrollBar().setUnitIncrement(20);
        scroll.getViewport().setBackground(PAPER);
        card.add(scroll,BorderLayout.CENTER);
        scaleFonts(card);
        footer.getComponent(footer.getComponentCount()-1).setPreferredSize(new Dimension(90,37));
        setVisible(true);
        revalidate();
        doLayout();
        repaint();
    }

    private void scaleFonts(Component node) {
        if (!(node instanceof JScrollBar)) {
            Font base = node.getFont();
            if (base != null) {
                Float original = node instanceof JComponent c ? (Float)c.getClientProperty("companion.baseFont") : null;
                if (original == null) {
                    original = base.getSize2D();
                    if (node instanceof JComponent c) c.putClientProperty("companion.baseFont", original);
                }
                node.setFont(base.deriveFont(original * scale / 100f));
            }
        }
        if (node instanceof Container parent) for (Component child : parent.getComponents()) scaleFonts(child);
    }

    void close() { closeAction.run(); }

    @Override public void doLayout() {
        int width = Math.max(1, Math.min(getWidth()-36, 920));
        int height = Math.max(1, Math.min(getHeight()-42, 720));
        card.setBounds((getWidth()-width)/2,(getHeight()-height)/2,width,height);
        card.doLayout();
    }

    @Override protected void paintComponent(Graphics g) {
        g.setColor(CampusTheme.OVERLAY);
        g.fillRect(0,0,getWidth(),getHeight());
    }

    static JButton button(String text, Runnable action) {
        var style = text.startsWith("清空") || text.startsWith("删除") ? CampusTheme.Action.DANGER
                : text.startsWith("保存") || text.startsWith("开始") ? CampusTheme.Action.PRIMARY : CampusTheme.Action.SECONDARY;
        return CampusTheme.button(text, style, action);
    }

    private static BotanicalArt.Plant specimen(String title) {
        if (title.contains("自习空间")) return BotanicalArt.Plant.BAMBOO;
        if (title.contains("收藏")) return BotanicalArt.Plant.OSMANTHUS;
        if (title.contains("计划")) return title.contains("编辑") ? BotanicalArt.Plant.PLUM : BotanicalArt.Plant.ORCHID;
        if (title.contains("全图") || title.contains("地点")) return BotanicalArt.Plant.MAPLE;
        if (title.contains("明信片")) return BotanicalArt.Plant.MAGNOLIA;
        if (title.contains("任务") || title.contains("学习角落")) return BotanicalArt.Plant.CLOVER;
        if (title.contains("数据") || title.contains("确认")) return BotanicalArt.Plant.FERN;
        if (title.contains("护照") || title.contains("我的校园") || title.contains("Footsteps")) return BotanicalArt.Plant.LOTUS;
        if (title.contains("观察") || title.contains("湖")) return BotanicalArt.Plant.WILLOW;
        return BotanicalArt.Plant.IVY;
    }

    static JPanel stack() {
        JPanel panel = new JPanel();
        panel.setBackground(PAPER);
        panel.setLayout(new BoxLayout(panel,BoxLayout.Y_AXIS));
        return panel;
    }

    static JPanel row() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 5)) {
            @Override public Dimension getMaximumSize() {
                return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
            }
        };
        panel.setOpaque(false);
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);
        return panel;
    }

    static JTextArea text(String text) {
        var area = new JTextArea(text) {
            @Override public Dimension getPreferredSize() {
                int width = getWidth() > 20 ? getWidth() : 750;
                FontMetrics metrics = getFontMetrics(getFont());
                int lines = 1, used = 0;
                String value = getText();
                for (int i = 0; i < value.length(); i++) {
                    char c = value.charAt(i);
                    int next = metrics.charWidth(c);
                    if (c == '\n' || used + next > width - 22) { lines++; used=0; }
                    if(c != '\n') used += next;
                }
                return new Dimension(width,lines*metrics.getHeight()+18);
            }

            @Override public Dimension getMaximumSize() {
                return new Dimension(Integer.MAX_VALUE,getPreferredSize().height);
            }
        };
        area.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,16));
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setForeground(INK);
        area.setOpaque(false);
        area.setBorder(new EmptyBorder(4,2,10,6));
        area.setAlignmentX(Component.LEFT_ALIGNMENT);
        return area;
    }
}
