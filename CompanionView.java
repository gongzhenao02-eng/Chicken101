import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;

final class CompanionView extends JPanel {
    static final Color INK = new Color(24,50,74);
    static final Color TEAL = new Color(43,117,113);
    static final Color PAPER = new Color(245,240,230);
    static final Color GOLD = new Color(196,155,80);
    private final JPanel card = new JPanel(new BorderLayout(0,12));
    private final JLabel heading = new JLabel();
    private final JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT,8,0));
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
        heading.setText(title);
        footer.removeAll();
        for (JButton action : actions) footer.add(action);
        footer.add(button("返回", close));
        if (scroll != null) card.remove(scroll);
        scroll = new JScrollPane(body);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(20);
        scroll.getViewport().setBackground(PAPER);
        card.add(scroll,BorderLayout.CENTER);
        scaleFonts(card);
        heading.setFont(new Font(Font.SANS_SERIF,Font.BOLD, Math.round(23*scale/100f)));
        heading.setForeground(INK);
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
        g.setColor(new Color(13,29,43,178));
        g.fillRect(0,0,getWidth(),getHeight());
    }

    static JButton button(String text, Runnable action) {
        var button = new JButton(text);
        button.setFont(new Font(Font.SANS_SERIF,Font.BOLD,14));
        button.setForeground(Color.WHITE);
        button.setBackground(TEAL);
        button.setMargin(new Insets(7,16,7,16));
        button.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(INK),
                BorderFactory.createEmptyBorder(9,12,9,12)));
        button.setMinimumSize(new Dimension(68,36));
        button.addActionListener(event -> action.run());
        return button;
    }

    static JPanel stack() {
        JPanel panel = new JPanel();
        panel.setBackground(PAPER);
        panel.setLayout(new BoxLayout(panel,BoxLayout.Y_AXIS));
        return panel;
    }

    static JPanel row() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT,8,5)) {
            @Override public Dimension getMaximumSize() {
                return new Dimension(Integer.MAX_VALUE,getPreferredSize().height);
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
