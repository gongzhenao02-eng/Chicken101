import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.io.IOException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import java.util.List;
import java.util.function.Function;

final class CampusCommunityPanel extends JPanel {
    private static final DateTimeFormatter POST_TIME = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss");

    private final JTabbedPane tabs = new JTabbedPane();
    private final JLabel feedback = CampusTheme.label(" ", 13, CampusTheme.GREEN, true);
    private final CampusCalendarPanel calendar;
    private final CampusForumPanel forum;

    CampusCommunityPanel(CampusCommunityService service, Runnable close) {
        super(new BorderLayout(0, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        setBackground(CampusTheme.CREAM);
        CampusTheme.plant(this, BotanicalArt.Plant.GARDEN);
        calendar = new CampusCalendarPanel(service, this::showPost);
        forum = new CampusForumPanel(service, this::showSchedule);
        tabs.setName("community-tabs");
        tabs.setUI(new CampusTheme.NotebookTabsUI());
        tabs.setTabLayoutPolicy(JTabbedPane.SCROLL_TAB_LAYOUT);
        tabs.addTab(service.privateCalendar() ? "私人日历" : "日历", BotanicalArt.icon(BotanicalArt.Plant.BAMBOO, 23), calendar);
        tabs.addTab("本地论坛", BotanicalArt.icon(BotanicalArt.Plant.CHRYSANTHEMUM, 23), forum);
        tabs.addChangeListener(event -> {
            if (tabs.getSelectedComponent() == calendar) calendar.refresh();
            else forum.refresh();
        });
        add(tabs, BorderLayout.CENTER);

        var closeButton = CampusTheme.button("关闭", CampusTheme.Action.SECONDARY, close);
        var footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        footer.add(feedback, BorderLayout.CENTER);
        footer.add(CampusTheme.flow(FlowLayout.TRAILING, closeButton), BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);

        if (service.loadError() != null) {
            var warning = text();
            warning.setRows(2);
            warning.setForeground(CampusTheme.RED);
            warning.setBackground(CampusTheme.ROSE_WASH);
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
        return CampusTheme.row(components);
    }

    static JTextArea text() {
        var text = new JTextArea();
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setEditable(false);
        text.setFont(CampusTheme.font(Font.PLAIN, 15));
        text.setBackground(CampusTheme.SURFACE);
        text.setForeground(CampusTheme.INK);
        text.setBorder(BorderFactory.createEmptyBorder(10, 12, 12, 12));
        return text;
    }

    static JTextArea input(String value, int rows) {
        var field = new JTextArea(value, rows, 30);
        field.setLineWrap(true);
        field.setWrapStyleWord(true);
        CampusTheme.field(field);
        return field;
    }

    record Row(String title, String summary, String meta, String tag, Color tone, BotanicalArt.Plant plant) { }

    static <T> JList<T> list(Function<T, Row> display, int rows, int height) {
        var list = new JList<T>();
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setVisibleRowCount(rows);
        list.setBackground(CampusTheme.SURFACE);
        list.setFixedCellHeight(height);
        list.setCellRenderer(new ListCellRenderer<>() {
            private final CardCell cell = new CardCell();
            @Override public Component getListCellRendererComponent(JList<? extends T> source, T value,
                    int index, boolean selected, boolean focus) {
                cell.row = value == null ? null : display.apply(value);
                cell.selected = selected;
                cell.focus = focus;
                if (cell.row != null) cell.getAccessibleContext().setAccessibleName(
                        cell.row.title + " " + cell.row.meta + " " + cell.row.tag);
                return cell;
            }
        });
        return list;
    }

    private static final class CardCell extends JPanel {
        Row row;
        boolean selected, focus;
        @Override protected void paintComponent(Graphics graphics) {
            if (row == null) return;
            var g = CampusTheme.graphics(graphics);
            int w = getWidth(), h = getHeight();
            if (w < 8 || h < 10) { g.dispose(); return; }
            CampusTheme.card(g, 1, 2, w - 4, h - 5, selected ? CampusTheme.SKY : CampusTheme.SURFACE);
            g.setColor(selected ? CampusTheme.NAVY : row.tone);
            g.fillRoundRect(4, 9, 3, h - 18, 3, 3);
            int x = 13, space = Math.max(0, w - 28);
            if (row.plant != null) {
                BotanicalArt.draw(g, row.plant, w - 32, 5, 25, 26);
                space = Math.max(0, space - 24);
            }
            g.setFont(CampusTheme.font(Font.BOLD, 14));
            g.setColor(CampusTheme.NAVY);
            g.drawString(CampusTheme.fit(row.title, g.getFontMetrics(), space), x, 21);
            int baseline = 38;
            g.setFont(CampusTheme.font(Font.PLAIN, 12));
            g.setColor(CampusTheme.QUIET);
            if (!row.summary.isBlank()) {
                g.drawString(CampusTheme.fit(row.summary, g.getFontMetrics(), w - 27), x, baseline);
                baseline += 16;
            }
            if (!row.meta.isBlank()) g.drawString(CampusTheme.fit(row.meta, g.getFontMetrics(), w - 27), x, baseline);
            if (!row.tag.isBlank()) CampusTheme.chip(g, row.tag, x, h - 23, w - 29, row.tone, CampusTheme.INK);
            if (focus) {
                g.setColor(CampusTheme.NAVY);
                g.drawRoundRect(2, 3, w-6, h-7, 12, 12);
            }
            g.dispose();
        }
    }

    static BotanicalArt.Plant sectionPlant(CampusCommunityData.Section section) {
        if (section == null) return BotanicalArt.Plant.CHRYSANTHEMUM;
        return switch(section) {
            case DISCUSSION -> BotanicalArt.Plant.CHRYSANTHEMUM;
            case STUDY -> BotanicalArt.Plant.BAMBOO;
            case EVENTS -> BotanicalArt.Plant.MAGNOLIA;
            case TEAM -> BotanicalArt.Plant.CLOVER;
            case LIFE -> BotanicalArt.Plant.GINKGO;
        };
    }

    static Color categoryTone(CampusCommunityData.Category category) {
        return switch(category) {
            case STUDY -> CampusTheme.LEAF;
            case CAMPUS -> CampusTheme.SKY;
            case PERSONAL -> CampusTheme.ROSE_WASH;
        };
    }

    static ListCellRenderer<Object> sectionRenderer() {
        return new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list, Object value,
                    int index, boolean selected, boolean focus) {
                super.getListCellRendererComponent(list, value, index, selected, focus);
                setIcon(BotanicalArt.icon(sectionPlant(value instanceof CampusCommunityData.Section section ? section : null), 21));
                setIconTextGap(5);
                setBorder(BorderFactory.createEmptyBorder(2, 5, 2, 5));
                putClientProperty("html.disable", Boolean.TRUE);
                return this;
            }
        };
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
        split.setDividerSize(8);
        split.setOpaque(false);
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
        error(parent, message, CampusTheme.plantOf(parent));
    }

    static void error(Component parent, String message, BotanicalArt.Plant plant) {
        CampusDialogs.message(parent, "DKU Online", message, CampusDialogs.Tone.ERROR, plant);
    }

    static boolean confirm(Component parent, String message, String title) {
        var plant = title.contains("日程") ? BotanicalArt.Plant.PLUM : title.contains("评论")
                ? BotanicalArt.Plant.GINKGO : CampusTheme.plantOf(parent);
        String action = title.startsWith("删除") ? title : "仍然保存";
        return CampusDialogs.confirm(parent, title, message, action, plant);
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
            CampusDialogs.saving(parent, () -> { operation.run(); return null; });
            saved(parent, "修改已保存在本机。", CampusTheme.plantOf(parent));
            return true;
        } catch (IOException | SecurityException failure) {
            saveError(parent);
        } catch (IllegalArgumentException invalid) {
            error(parent, invalid.getMessage());
        }
        return false;
    }

    static void saved(Component parent, String message, BotanicalArt.Plant plant) {
        if (SwingUtilities.getAncestorOfClass(CampusCommunityPanel.class, parent) instanceof CampusCommunityPanel community) {
            community.feedback.setText(message);
            community.feedback.setIcon(BotanicalArt.icon(plant, 23));
        }
    }

    static void saveError(Component parent) {
        error(parent, "保存失败，本次修改未应用。请检查数据目录权限或可用空间。若另一个窗口修改过数据，请重启后重试。");
    }

    static final class Form extends JPanel implements Scrollable {
        private int nextRow;

        private final BotanicalArt.Plant plant;

        Form(BotanicalArt.Plant plant) {
            super(new GridBagLayout());
            this.plant = plant;
            setBackground(CampusTheme.CREAM);
            CampusTheme.plant(this, plant);
            CampusTheme.inset(this, CampusTheme.SPACE);
        }

        void section(String title) {
            var label = CampusTheme.section(title, plant);
            var position = new GridBagConstraints();
            position.gridx = 0;
            position.gridy = nextRow++;
            position.gridwidth = 2;
            position.anchor = GridBagConstraints.NORTHWEST;
            position.fill = GridBagConstraints.HORIZONTAL;
            position.insets = new Insets(8, 0, 0, 0);
            add(label, position);
        }

        void field(String title, JComponent input) {
            var label = CampusTheme.label(title, 13, CampusTheme.INK, true);
            label.setLabelFor(input);
            if (input instanceof JScrollPane scroll) {
                CampusTheme.styleScroll(scroll);
                scroll.setMinimumSize(new Dimension(0, scroll.getPreferredSize().height));
            } else CampusTheme.field(input);
            var position = new GridBagConstraints();
            position.gridx = 0;
            position.gridy = nextRow++;
            position.anchor = GridBagConstraints.NORTHWEST;
            position.insets = new Insets(4, 4, 4, 10);
            add(label, position);
            position.gridx = 1;
            position.weightx = 1;
            position.fill = GridBagConstraints.HORIZONTAL;
            add(input, position);
        }

        boolean submit(Component parent, String title) {
            return CampusDialogs.form(parent, title, this, plant, title.equals("发布帖子") ? "发布"
                    : title.equals("发表评论") ? "发表" : "保存");
        }

        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) { return 18; }
        @Override public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
            return Math.max(18, visible.height - 18);
        }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }
}
