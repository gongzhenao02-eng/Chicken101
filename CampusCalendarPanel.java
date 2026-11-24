import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;

final class CampusCalendarPanel extends JPanel {
    private final CampusCommunityService service;
    private final Consumer<UUID> openPost;
    private final JPanel days = new JPanel(new GridLayout(7, 7, 4, 4));
    private final JTextField monthInput = new JTextField(8);
    private final JTextField search = new JTextField(15);
    private final JLabel listTitle = new JLabel();
    private final JList<CampusCommunityData.Schedule> schedules = CampusCommunityPanel.list(
            schedule -> schedule.date() + "  " + schedule.timeRange() + "  " + schedule.title(), 6);
    private final JTextArea details = CampusCommunityPanel.text();
    private final JList<CampusCommunityData.Post> linkedPosts = CampusCommunityPanel.list(
            CampusCommunityData.Post::title, 2);
    private final JButton edit = new JButton("编辑");
    private final JButton delete = new JButton("删除");
    private final JButton openLinked = new JButton("查看活动帖子");
    private final JButton goToDate = new JButton("转到该日期");
    private LocalDate selected = LocalDate.now();
    private YearMonth month = YearMonth.from(selected);

    CampusCalendarPanel(CampusCommunityService service, Consumer<UUID> openPost) {
        super(new BorderLayout(8, 8));
        this.service = service;
        this.openPost = openPost;

        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        days.setPreferredSize(new Dimension(400, 360));
        monthInput.setName("calendar-month");
        search.setName("calendar-search");
        schedules.setName("calendar-schedules");
        linkedPosts.setName("calendar-linked-posts");
        details.setName("calendar-details");

        var monthView = new JPanel(new BorderLayout(0, 8));
        monthView.add(CampusCommunityPanel.row(
                button("上个月", () -> moveMonth(-1)), button("下个月", () -> moveMonth(1)),
                button("返回今天", () -> selectDate(LocalDate.now(), null)),
                monthInput, button("跳转", this::jumpMonth)), BorderLayout.NORTH);
        monthInput.setToolTipText("输入月份，如 2026-11");
        monthInput.getAccessibleContext().setAccessibleName("月份，格式 YYYY-MM");
        monthInput.addActionListener(event -> jumpMonth());
        monthView.add(days, BorderLayout.CENTER);

        var searchLabel = new JLabel("日程标题");
        searchLabel.setLabelFor(search);
        var add = button("新增日程", () -> editSchedule(null));
        add.setEnabled(service.writable());
        add(CampusCommunityPanel.row(searchLabel, search, button("清除搜索", () -> search.setText("")), add),
                BorderLayout.NORTH);

        var entries = new JPanel(new BorderLayout(0, 4));
        entries.add(listTitle, BorderLayout.NORTH);
        entries.add(new JScrollPane(schedules), BorderLayout.CENTER);
        edit.addActionListener(event -> editSchedule(schedules.getSelectedValue()));
        delete.addActionListener(event -> deleteSchedule());
        goToDate.addActionListener(event -> {
            var schedule = schedules.getSelectedValue();
            if (schedule != null) selectDate(schedule.date(), schedule.id());
        });
        entries.add(CampusCommunityPanel.row(edit, delete, goToDate), BorderLayout.SOUTH);

        var scheduleDetails = new JPanel(new BorderLayout(0, 4));
        scheduleDetails.setBorder(BorderFactory.createTitledBorder("日程详情"));
        var description = new JScrollPane(details);
        description.setMinimumSize(new Dimension(120, 94));
        scheduleDetails.add(description, BorderLayout.CENTER);
        var links = new JPanel(new BorderLayout(0, 3));
        links.add(new JLabel("关联的活动帖子"), BorderLayout.NORTH);
        links.add(new JScrollPane(linkedPosts), BorderLayout.CENTER);
        openLinked.addActionListener(event -> {
            var post = linkedPosts.getSelectedValue();
            if (post != null) openPost.accept(post.id());
        });
        links.add(CampusCommunityPanel.row(openLinked), BorderLayout.SOUTH);
        scheduleDetails.add(links, BorderLayout.SOUTH);

        var right = CampusCommunityPanel.split(JSplitPane.VERTICAL_SPLIT, entries, scheduleDetails, 0.40);
        right.setPreferredSize(new Dimension(440, 440));
        add(CampusCommunityPanel.split(JSplitPane.HORIZONTAL_SPLIT, monthView, right, 0.49), BorderLayout.CENTER);

        schedules.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) showDetails(schedules.getSelectedValue());
        });
        linkedPosts.addListSelectionListener(event -> openLinked.setEnabled(linkedPosts.getSelectedValue() != null));
        CampusCommunityPanel.onTextChange(search, () -> refreshList(selectedId()));
        refresh();
    }

    void refresh() {
        drawMonth();
        refreshList(selectedId());
    }

    void showSchedule(UUID id) {
        var schedule = service.schedule(id);
        if (schedule != null) selectDate(schedule.date(), id);
    }

    private void moveMonth(int delta) {
        try {
            selectMonth(month.plusMonths(delta));
        } catch (DateTimeException invalid) {
            CampusCommunityPanel.error(this, "月份超出可显示范围。");
        }
    }

    private void jumpMonth() {
        try {
            selectMonth(YearMonth.parse(monthInput.getText().strip()));
        } catch (DateTimeParseException invalid) {
            CampusCommunityPanel.error(this, "请输入有效月份，格式为 YYYY-MM，例如 2026-11。");
        }
    }

    private void selectMonth(YearMonth target) {
        selectDate(target.atDay(Math.min(selected.getDayOfMonth(), target.lengthOfMonth())), null);
    }

    private void selectDate(LocalDate date, UUID id) {
        selected = date;
        month = YearMonth.from(date);
        search.setText("");
        drawMonth();
        refreshList(id);
    }

    private void drawMonth() {
        monthInput.setText(month.toString());
        days.removeAll();
        for (String day : List.of("周一", "周二", "周三", "周四", "周五", "周六", "周日")) {
            days.add(new JLabel(day, SwingConstants.CENTER));
        }
        var counts = service.scheduleCounts(month);
        int offset = month.atDay(1).getDayOfWeek().getValue() - 1;
        var today = LocalDate.now();
        for (int cell = 0; cell < 42; cell++) {
            int number = cell - offset + 1;
            if (!month.isValidDay(number)) {
                days.add(new JLabel());
                continue;
            }
            var date = month.atDay(number);
            long count = counts.getOrDefault(date, 0L);
            var day = button(number + (count == 0 ? "" : " · " + count), () -> selectDate(date, null));
            day.setName(date.toString());
            day.setMargin(new Insets(1, 1, 1, 1));
            day.setToolTipText(date + "，" + count + " 个日程" + (date.equals(today) ? "（今天）" : ""));
            day.getAccessibleContext().setAccessibleName(day.getToolTipText());
            if (date.equals(today)) day.setForeground(CampusCommunityPanel.ACCENT);
            if (date.equals(selected)) {
                day.setBackground(CampusCommunityPanel.SELECTED_DAY);
                day.setBorder(BorderFactory.createLineBorder(CampusCommunityPanel.ACCENT, 2));
            }
            days.add(day);
        }
        days.revalidate();
        days.repaint();
    }

    private UUID selectedId() {
        var schedule = schedules.getSelectedValue();
        return schedule == null ? null : schedule.id();
    }

    private void refreshList(UUID preferred) {
        String query = search.getText();
        boolean searching = !query.isBlank();
        var entries = searching ? service.searchSchedules(query) : service.schedulesOn(selected);
        listTitle.setText((searching ? "全部日期的搜索结果" : selected + " 的日程") + "（" + entries.size() + "）");
        CampusCommunityPanel.replaceRows(schedules, entries);
        int index = 0;
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).id().equals(preferred)) { index = i; break; }
        }
        if (!entries.isEmpty()) {
            schedules.setSelectedIndex(index);
            schedules.ensureIndexIsVisible(index);
        } else {
            showDetails(null);
        }
    }

    private void showDetails(CampusCommunityData.Schedule schedule) {
        edit.setEnabled(schedule != null && service.writable());
        delete.setEnabled(schedule != null && service.writable());
        goToDate.setEnabled(schedule != null && !search.getText().isBlank());
        var links = schedule == null ? List.<CampusCommunityData.Post>of() : service.linkedPosts(schedule.id());
        CampusCommunityPanel.replaceRows(linkedPosts, links);
        if (!links.isEmpty()) linkedPosts.setSelectedIndex(0);
        openLinked.setEnabled(linkedPosts.getSelectedValue() != null);
        CampusCommunityPanel.showText(details, schedule == null ? "没有可显示的日程。" :
                schedule.title() + "\n" + schedule.date() + "  " + schedule.timeRange() +
                        "\n类别：" + schedule.category() +
                        "\n地点：" + (schedule.location().isBlank() ? "未填写" : schedule.location()) +
                        (schedule.description().isBlank() ? "" : "\n\n" + schedule.description()));
    }

    private void editSchedule(CampusCommunityData.Schedule existing) {
        var title = new JTextField(existing == null ? "" : existing.title(), 28);
        var description = CampusCommunityPanel.input(existing == null ? "" : existing.description(), 4);
        var date = new JTextField((existing == null ? selected : existing.date()).toString(), 14);
        var start = new JTextField(existing == null ? "09:00" : existing.start().toString(), 10);
        var end = new JTextField(existing == null ? "10:00" : existing.end().toString(), 10);
        var location = new JTextField(existing == null ? "" : existing.location(), 24);
        var category = new JComboBox<>(CampusCommunityData.Category.values());
        if (existing != null) category.setSelectedItem(existing.category());
        var form = new CampusCommunityPanel.Form();
        form.field("标题", title);
        form.field("描述", new JScrollPane(description));
        form.field("日期（YYYY-MM-DD）", date);
        form.field("开始时间（HH:mm）", start);
        form.field("结束时间（HH:mm）", end);
        form.field("地点", location);
        form.field("类别", category);
        var id = existing == null ? UUID.randomUUID() : existing.id();
        while (form.submit(this, existing == null ? "新增日程" : "编辑日程")) {
            final CampusCommunityData.Schedule schedule;
            try {
                schedule = new CampusCommunityData.Schedule(id, title.getText(), description.getText(),
                        LocalDate.parse(date.getText().strip()), LocalTime.parse(start.getText().strip()),
                        LocalTime.parse(end.getText().strip()), location.getText().strip(),
                        (CampusCommunityData.Category) category.getSelectedItem());
            } catch (DateTimeParseException invalid) {
                CampusCommunityPanel.error(this, "请输入有效日期和时间，例如 2026-11-23、09:30。");
                continue;
            } catch (IllegalArgumentException invalid) {
                CampusCommunityPanel.error(this, invalid.getMessage());
                continue;
            }
            if (persistSchedule(schedule)) {
                selectDate(schedule.date(), schedule.id());
                return;
            }
        }
    }

    private boolean persistSchedule(CampusCommunityData.Schedule schedule) {
        try {
            service.saveSchedule(schedule, false);
            return true;
        } catch (CampusCommunityService.ScheduleConflict conflict) {
            String list = conflict.schedules.stream().limit(6)
                    .map(other -> other.timeRange() + "  " + other.title()).collect(Collectors.joining("\n"));
            int remaining = conflict.schedules.size() - 6;
            if (remaining > 0) list += "\n另有 " + remaining + " 个冲突日程";
            return CampusCommunityPanel.confirm(this, "该时间段与以下日程重叠：\n" + list + "\n\n仍要保存吗？",
                    "日程冲突") && CampusCommunityPanel.save(this, () -> service.saveSchedule(schedule, true));
        } catch (IOException | SecurityException failure) {
            CampusCommunityPanel.saveError(this);
            return false;
        }
    }

    private void deleteSchedule() {
        var schedule = schedules.getSelectedValue();
        if (schedule == null) return;
        String message = "删除日程「" + schedule.title() + "」？";
        if (!service.linkedPosts(schedule.id()).isEmpty()) {
            message += "\n该日程关联了活动帖子，删除后帖子将保留，但不再关联日程。";
        }
        if (CampusCommunityPanel.confirm(this, message, "删除日程") &&
                CampusCommunityPanel.save(this, () -> service.deleteSchedule(schedule.id()))) refresh();
    }

    private static JButton button(String text, Runnable action) {
        var button = new JButton(text);
        button.addActionListener(event -> action.run());
        return button;
    }
}
