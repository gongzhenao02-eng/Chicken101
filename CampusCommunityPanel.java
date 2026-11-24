import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.io.IOException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import java.util.function.Function;

final class CampusCommunityPanel extends JPanel {
    static final Color ACCENT = new Color(31, 100, 88);
    static final Color SELECTED_DAY = new Color(219, 238, 230);
    private static final DateTimeFormatter POST_TIME = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss");

    private final JTabbedPane tabs = new JTabbedPane();
    private final CampusCalendarPanel calendar;
    private final CampusForumPanel forum;

    CampusCommunityPanel(CampusCommunityService service, Runnable close) {
        super(new BorderLayout(0, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        calendar = new CampusCalendarPanel(service, this::showPost);
        forum = new CampusForumPanel(service, this::showSchedule);
        tabs.setName("community-tabs");
        tabs.addTab("日历", calendar);
        tabs.addTab("本地论坛", forum);
        tabs.addChangeListener(event -> {
            if (tabs.getSelectedComponent() == calendar) calendar.refresh();
            else forum.refresh();
        });
        add(tabs, BorderLayout.CENTER);

        var closeButton = new JButton("关闭");
        closeButton.addActionListener(event -> close.run());
        add(row(closeButton), BorderLayout.SOUTH);

        if (service.loadError() != null) {
            var warning = text();
            warning.setRows(2);
            warning.setForeground(new Color(147, 48, 41));
            warning.setText(service.loadError());
            add(warning, BorderLayout.NORTH);
        }
    }

    private void showSchedule(UUID id) {
        tabs.setSelectedComponent(calendar);
        calendar.showSchedule(id);
    }

    private void showPost(UUID id) {
        tabs.setSelectedComponent(forum);
        forum.showPost(id);
    }

    static JPanel row(Component... components) {
        var row = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 2));
        for (Component component : components) row.add(component);
        return row;
    }

    static JTextArea text() {
        var text = new JTextArea();
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setEditable(false);
        text.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        return text;
    }

    static JTextArea input(String value, int rows) {
        var field = new JTextArea(value, rows, 30);
        field.setLineWrap(true);
        field.setWrapStyleWord(true);
        return field;
    }

    static <T> JList<T> list(Function<T, String> display, int rows) {
        var list = new JList<T>();
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setVisibleRowCount(rows);
        list.setCellRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> source, Object value, int index,
                    boolean selected, boolean focus) {
                @SuppressWarnings("unchecked") T item = (T) value;
                putClientProperty("html.disable", Boolean.TRUE);
                return super.getListCellRendererComponent(source, item == null ? "" : display.apply(item),
                        index, selected, focus);
            }
        });
        return list;
    }

    static <T> void replaceRows(JList<T> list, java.util.List<T> values) {
        var model = new DefaultListModel<T>();
        model.addAll(values);
        list.setModel(model);
    }

    static JSplitPane split(int orientation, Component first, Component second, double ratio) {
        var split = new JSplitPane(orientation, first, second);
        split.setResizeWeight(ratio);
        split.setContinuousLayout(true);
        split.setBorder(null);
        return split;
    }

    static void onTextChange(JTextField field, Runnable action) {
        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent event) { action.run(); }
            @Override public void removeUpdate(DocumentEvent event) { action.run(); }
            @Override public void changedUpdate(DocumentEvent event) { action.run(); }
        });
    }

    static void error(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "DKU Online", JOptionPane.ERROR_MESSAGE);
    }

    static boolean confirm(Component parent, String message, String title) {
        return JOptionPane.showConfirmDialog(parent, message, title, JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION;
    }

    static String publishedAt(Instant instant) {
        return POST_TIME.format(instant.atZone(ZoneId.systemDefault()));
    }

    static void showText(JTextArea area, String text) {
        area.setText(text);
        area.setCaretPosition(0);
    }

    @FunctionalInterface
    interface Mutation { void run() throws IOException; }

    static boolean save(Component parent, Mutation operation) {
        try {
            operation.run();
            return true;
        } catch (IOException | SecurityException failure) {
            saveError(parent);
        } catch (IllegalArgumentException invalid) {
            error(parent, invalid.getMessage());
        }
        return false;
    }

    static void saveError(Component parent) {
        error(parent, "保存失败，本次修改未应用。请检查数据目录权限或可用空间。若另一个窗口修改过数据，请重启后重试。");
    }

    static final class Form extends JPanel {
        private int nextRow;

        Form() { super(new GridBagLayout()); }

        void field(String title, JComponent input) {
            var label = new JLabel(title);
            label.setLabelFor(input);
            var position = new GridBagConstraints();
            position.gridx = 0;
            position.gridy = nextRow++;
            position.anchor = GridBagConstraints.NORTHWEST;
            position.insets = new Insets(4, 5, 4, 8);
            add(label, position);
            position.gridx = 1;
            position.weightx = 1;
            position.fill = GridBagConstraints.HORIZONTAL;
            add(input, position);
        }

        boolean submit(Component parent, String title) {
            return JOptionPane.showConfirmDialog(parent, this, title, JOptionPane.OK_CANCEL_OPTION,
                    JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION;
        }
    }
}
