import javax.swing.*;
import java.awt.*;
import java.net.URI;
import java.util.function.Consumer;

/** Keeps the selected room and search filters when the user opens the browser or map. */
final class StudySpacesPanel extends JPanel implements Scrollable {
    private final JTextField search = new JTextField(24);
    private final JComboBox<Object> use = new JComboBox<>(new Object[]{"全部用途", StudySpaces.Use.QUIET, StudySpaces.Use.GROUP});
    private final DefaultListModel<StudySpaces.Space> entries = new DefaultListModel<>();
    private final JList<StudySpaces.Space> rooms = new JList<>(entries);
    private final JTextArea details = CampusCommunityPanel.text();
    private final CampusTheme.ListPage roomList;
    private final JButton official;
    private final JButton tutorial;
    private final JButton rules;
    private final JButton record;
    private final JButton navigate;

    StudySpacesPanel(Consumer<URI> browser, Consumer<StudySpaces.Space> addRecord, Runnable map) {
        super(new BorderLayout(0, 9));
        setName("study-spaces-panel");
        setBackground(CampusTheme.CREAM);
        CampusTheme.plant(this, BotanicalArt.Plant.BAMBOO);
        search.setName("study-search");
        use.setName("study-use");
        rooms.setName("study-rooms");
        details.setName("study-details");
        CampusTheme.field(search);
        CampusTheme.field(use);
        var searchLabel = CampusTheme.label("搜索空间或房号", 13, CampusTheme.NAVY, true);
        searchLabel.setLabelFor(search);
        var useLabel = CampusTheme.label("适合用途", 13, CampusTheme.NAVY, true);
        useLabel.setLabelFor(use);
        add(CampusTheme.row(searchLabel, search, useLabel, use), BorderLayout.NORTH);

        rooms.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        rooms.setFixedCellHeight(52);
        rooms.setCellRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected, boolean focus) {
                var label = (JLabel) super.getListCellRendererComponent(list, value, index, selected, focus);
                var space = (StudySpaces.Space) value;
                label.setText(space.title() + " · " + space.access());
                label.setIcon(BotanicalArt.icon(space.use() == StudySpaces.Use.QUIET ? BotanicalArt.Plant.BAMBOO : BotanicalArt.Plant.ORCHID, 24));
                label.setBorder(BorderFactory.createEmptyBorder(6, 7, 6, 7));
                return label;
            }
        });
        roomList = new CampusTheme.ListPage(CampusTheme.scroll(rooms),
                CampusTheme.empty("没有符合条件的空间", "换一个房号、名称或用途试试。", BotanicalArt.Plant.SPROUT));
        roomList.setPreferredSize(new Dimension(265, 275));
        roomList.setMinimumSize(new Dimension(220, 150));
        var detailScroll = CampusTheme.scroll(details);
        detailScroll.setPreferredSize(new Dimension(492, 308));
        var reading = CampusCommunityPanel.split(JSplitPane.HORIZONTAL_SPLIT, roomList, detailScroll, 0.25);
        add(reading, BorderLayout.CENTER);

        official = button("打开官方预约", "study-official", CampusTheme.Action.PRIMARY, () -> browser.accept(StudySpaces.EMS));
        tutorial = button("查看官方预约说明", "study-guide", CampusTheme.Action.SECONDARY, () -> browser.accept(StudySpaces.GUIDE));
        rules = button("查看校方来源", "study-source", CampusTheme.Action.SECONDARY, () -> {
            var selected = rooms.getSelectedValue();
            if (selected != null) browser.accept(selected.source());
        });
        record = button("我已在学校系统完成预约", "study-record", CampusTheme.Action.SECONDARY, () -> {
            var selected = rooms.getSelectedValue();
            if (selected != null && selected.access() == StudySpaces.Access.EMS) addRecord.accept(selected);
        });
        navigate = button("地图导航 · 到图书馆", "study-map", CampusTheme.Action.SECONDARY, map);
        JPanel actions = CampusTheme.stack();
        actions.add(CampusTheme.row(official, tutorial, rules));
        actions.add(CampusTheme.row(record, navigate));
        add(actions, BorderLayout.SOUTH);
        rooms.addListSelectionListener(event -> { if (!event.getValueIsAdjusting()) updateDetail(); });
        use.addActionListener(event -> refresh());
        CampusCommunityPanel.onTextChange(search, this::refresh);
        refresh();
    }

    private static JButton button(String text, String name, CampusTheme.Action style, Runnable action) {
        var button = CampusTheme.button(text, style, action);
        button.setName(name);
        return button;
    }

    private void refresh() {
        var selected = rooms.getSelectedValue();
        var found = StudySpaces.find(search.getText(), use.getSelectedItem() instanceof StudySpaces.Use kind ? kind : null);
        entries.clear();
        entries.addAll(found);
        roomList.showEntries(!found.isEmpty());
        if (!found.isEmpty()) rooms.setSelectedIndex(Math.max(0, found.indexOf(selected)));
        else updateDetail();
    }

    private void updateDetail() {
        var selected = rooms.getSelectedValue();
        boolean bookable = selected != null && selected.access() == StudySpaces.Access.EMS;
        official.setVisible(bookable);
        tutorial.setVisible(bookable || selected != null && selected.access() == StudySpaces.Access.GUIDE);
        record.setVisible(bookable);
        rules.setVisible(selected != null);
        navigate.setVisible(selected != null);
        String description = selected == null ? "选中一个空间查看位置和使用方式。" :
                selected.title() + "\n" + selected.english() + "\n\n" + selected.detail()
                        + (bookable ? "\n\n预约对象：DKU 学生、教职工。用 NetID 在浏览器登录，从 Library Study Space 模板查找房间。"
                        + "\n图书馆说明：可预约未来 7 天内的时段，每次最长 3 小时，最多 5 个有效预约。"
                        + "\n余位与预约结果请在学校系统查看。" : "")
                        + "\n\n地图导航至图书馆楼栋。\n资料核对日期　" + StudySpaces.REVIEWED;
        CampusCommunityPanel.showText(details, description);
        revalidate();
    }

    void focusSearch() { search.requestFocusInWindow(); }
    @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
    @Override public boolean getScrollableTracksViewportWidth() { return true; }
    @Override public boolean getScrollableTracksViewportHeight() { return false; }
    @Override public int getScrollableUnitIncrement(Rectangle view, int orientation, int direction) { return 18; }
    @Override public int getScrollableBlockIncrement(Rectangle view, int orientation, int direction) { return Math.max(18, view.height - 18); }
}
