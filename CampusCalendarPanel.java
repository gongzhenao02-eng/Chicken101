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
    private final JPanel days = new JPanel(new GridLayout(6, 7, 5, 5));
    private final JLabel monthTitle = CampusTheme.label("", 23, CampusTheme.NAVY, true);
    private final CampusTheme.ListPage dayEntries;
    private final JTextField monthInput = new JTextField(8);
    private final JTextField search = new JTextField(15);
    private final JLabel listTitle = new JLabel();
    private final JList<CampusCommunityData.Schedule> schedules = CampusCommunityPanel.list(
            schedule -> new CampusCommunityPanel.Row(schedule.title(), "",
                    schedule.date() + "  " + schedule.timeRange(), schedule.category().toString(),
                    CampusCommunityPanel.categoryTone(schedule.category()), null), 4, 66);
    private final JTextArea details = CampusCommunityPanel.text();
    private final NotebookHeading ticket = new NotebookHeading(new java.awt.Color(244,218,175));
    private final JList<CampusCommunityData.Post> linkedPosts = CampusCommunityPanel.list(
            post -> new CampusCommunityPanel.Row(post.title(), "", "", "", CampusTheme.GOLD_WASH,
                    BotanicalArt.Plant.CHRYSANTHEMUM), 1, 33);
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

        CampusTheme.plant(this, BotanicalArt.Plant.BAMBOO);
        setOpaque(false);
        CampusTheme.inset(this, 5);
        days.setOpaque(false);
        days.setPreferredSize(new Dimension(480, 360));
        CampusTheme.field(monthInput);
        CampusTheme.field(search);
        listTitle.setFont(CampusTheme.font(Font.BOLD, 15));
        listTitle.setForeground(CampusTheme.NAVY);
        edit.setToolTipText("编辑日程");
        delete.setToolTipText("删除日程");
        edit.getAccessibleContext().setAccessibleName("编辑日程");
        delete.getAccessibleContext().setAccessibleName("删除日程");
        CampusTheme.button(edit, CampusTheme.Action.SECONDARY);
        CampusTheme.button(delete, CampusTheme.Action.DANGER);
        CampusTheme.button(openLinked, CampusTheme.Action.SECONDARY);
        CampusTheme.button(goToDate, CampusTheme.Action.SECONDARY);
        monthInput.setName("calendar-month");
        search.setName("calendar-search");
        schedules.setName("calendar-schedules");
        linkedPosts.setName("calendar-linked-posts");
        details.setName("calendar-details");

        var monthView = CampusTheme.panel(new BorderLayout(0, 6), CampusTheme.SURFACE);
        CampusTheme.inset(monthView, 11);
        var calendarTop = CampusTheme.stack();
        var nav = new JPanel(new BorderLayout());
        nav.setOpaque(false);
        nav.add(monthTitle, BorderLayout.WEST);
        nav.add(CampusTheme.flow(FlowLayout.TRAILING, button("上个月", () -> moveMonth(-1)),
                button("下个月", () -> moveMonth(1))), BorderLayout.CENTER);
        calendarTop.add(nav);
        calendarTop.add(CampusCommunityPanel.row(button("返回今天", () -> selectDate(LocalDate.now(), null)),
                monthInput, button("跳转", this::jumpMonth)));
        monthInput.setToolTipText("输入月份，如 2026-11");
        monthInput.getAccessibleContext().setAccessibleName("月份，格式 YYYY-MM");
        monthInput.addActionListener(event -> jumpMonth());
        var weekday = new JPanel(new GridLayout(1, 7, 5, 0));
        weekday.setOpaque(false);
        for (String day : List.of("周一", "周二", "周三", "周四", "周五", "周六", "周日")) {
            var label = CampusTheme.label(day, 12, CampusTheme.QUIET, true);
            label.setHorizontalAlignment(SwingConstants.CENTER);
            weekday.add(label);
        }
        calendarTop.add(weekday);
        monthView.add(calendarTop, BorderLayout.NORTH);
        monthView.add(days, BorderLayout.CENTER);
        monthView.setMinimumSize(new Dimension(390, 330));

        var searchLabel = CampusTheme.label("日程标题", 13, CampusTheme.NAVY, true);
        searchLabel.setLabelFor(search);
        var add = CampusTheme.button("新增日程", CampusTheme.Action.PRIMARY, () -> editSchedule(null));
        add.setEnabled(service.writable());
        var header = new JPanel(new BorderLayout(0, 4));
        header.setOpaque(false);
        header.add(new CampusTheme.Header("校园日程", "竹语手账  ·  选择日期查看当日手记", BotanicalArt.Plant.BAMBOO, false));
        header.add(CampusCommunityPanel.row(searchLabel, search, button("清除搜索", () -> search.setText("")), add),
                BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);

        var entries = CampusTheme.panel(new BorderLayout(0, 5), CampusTheme.SURFACE);
        CampusTheme.inset(entries, 10);
        listTitle.setIcon(BotanicalArt.icon(BotanicalArt.Plant.BAMBOO, 24));
        entries.add(listTitle, BorderLayout.NORTH);
        dayEntries = new CampusTheme.ListPage(CampusTheme.scroll(schedules),
                CampusTheme.empty("这里还没有日程", "可以从上方新增日程或清除搜索。", BotanicalArt.Plant.SPROUT));
        entries.add(dayEntries, BorderLayout.CENTER);
        edit.addActionListener(event -> editSchedule(schedules.getSelectedValue()));
        delete.addActionListener(event -> deleteSchedule());
        goToDate.addActionListener(event -> {
            var schedule = schedules.getSelectedValue();
            if (schedule != null) selectDate(schedule.date(), schedule.id());
        });
        entries.add(CampusCommunityPanel.row(edit, delete, goToDate), BorderLayout.SOUTH);
        entries.setPreferredSize(new Dimension(394, 212));

        var scheduleDetails = CampusTheme.panel(new BorderLayout(0, 3), CampusTheme.SURFACE);
        CampusTheme.plant(scheduleDetails, BotanicalArt.Plant.PLUM);
        CampusTheme.inset(scheduleDetails, 10);
        scheduleDetails.add(ticket, BorderLayout.NORTH);
        var description = CampusTheme.scroll(details);
        description.setMinimumSize(new Dimension(120, 55));
        scheduleDetails.add(description, BorderLayout.CENTER);
        var links = new JPanel(new BorderLayout(0, 2));
        links.setOpaque(false);
        links.add(CampusTheme.label("关联的活动帖子", 12, CampusTheme.QUIET, true), BorderLayout.NORTH);
        links.add(CampusTheme.scroll(linkedPosts), BorderLayout.CENTER);
        openLinked.addActionListener(event -> {
            var post = linkedPosts.getSelectedValue();
            if (post != null) openPost.accept(post.id());
        });
        links.add(CampusCommunityPanel.row(openLinked), BorderLayout.SOUTH);
        scheduleDetails.add(links, BorderLayout.SOUTH);
        scheduleDetails.setPreferredSize(new Dimension(390, 235));
        var right = CampusCommunityPanel.split(JSplitPane.VERTICAL_SPLIT, entries, scheduleDetails, 0.48);
        right.setMinimumSize(new Dimension(320, 315));
        right.setPreferredSize(new Dimension(430, 445));
        add(CampusCommunityPanel.split(JSplitPane.HORIZONTAL_SPLIT, monthView, right, 0.55), BorderLayout.CENTER);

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
        boolean restoreFocus = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner() instanceof DateTile;
        monthInput.setText(month.toString());
        monthTitle.setText(month.getYear() + " 年 " + month.getMonthValue() + " 月");
        days.removeAll();
        var grouped = service.schedules().stream().filter(item -> YearMonth.from(item.date()).equals(month))
                .collect(Collectors.groupingBy(CampusCommunityData.Schedule::date));
        LocalDate first = month.atDay(1);
        int offset = first.getDayOfWeek().getValue() - 1;
        var today = LocalDate.now();
        DateTile selectedTile = null;
        for (int cell = 0; cell < 42; cell++) {
            LocalDate date;
            try { date = first.plusDays(cell - offset); }
            catch (DateTimeException beyondRange) { days.add(new JLabel()); continue; }
            boolean inMonth = YearMonth.from(date).equals(month);
            var list = grouped.getOrDefault(date, List.of());
            var tile = new DateTile(date, list, inMonth, today.equals(date), selected.equals(date));
            if (inMonth) tile.addActionListener(event -> selectDate(date, null));
            days.add(tile);
            if (selected.equals(date)) selectedTile = tile;
        }
        days.revalidate();
        days.repaint();
        if (restoreFocus && selectedTile != null) selectedTile.requestFocusInWindow();
    }

    private static final class DateTile extends JButton {
        private final LocalDate day;
        private final List<CampusCommunityData.Schedule> entries;
        private final boolean currentMonth, today, selected;

        DateTile(LocalDate day, List<CampusCommunityData.Schedule> entries, boolean currentMonth, boolean today, boolean selected) {
            super(day.getDayOfMonth() + (entries.isEmpty() ? "" : " · " + entries.size()));
            this.day = day;
            this.entries = entries;
            this.currentMonth = currentMonth;
            this.today = today;
            this.selected = selected;
            if (currentMonth) setName(day.toString());
            setEnabled(currentMonth);
            setFocusable(currentMonth);
            setBorder(BorderFactory.createEmptyBorder());
            setOpaque(false);
            setRolloverEnabled(true);
            setToolTipText(day + "，" + entries.size() + " 个日程" + (today ? "（今天）" : "")
                    + (selected ? "（已选中）" : "") + (!currentMonth ? "（非本月）" : ""));
            getAccessibleContext().setAccessibleName(getToolTipText());
        }

        @Override protected void paintComponent(Graphics graphics) {
            var g = CampusTheme.graphics(graphics);
            int w = getWidth(), h = getHeight();
            Color base = selected ? CampusTheme.LEAF : today ? CampusTheme.SKY : CampusTheme.SURFACE;
            if (!currentMonth) base = CampusTheme.mix(CampusTheme.CREAM, CampusTheme.LINE, .18);
            else if (getModel().isPressed()) base = CampusTheme.mix(base, CampusTheme.GREEN, .16);
            else if (getModel().isRollover()) base = CampusTheme.mix(base, CampusTheme.LEAF, .6);
            CampusTheme.card(g, 0, 0, w - 1, h - 1, base);
            if (selected || today || hasFocus()) {
                g.setColor(selected ? CampusTheme.GREEN : CampusTheme.NAVY);
                g.setStroke(new BasicStroke(hasFocus() ? 2f : 1.4f));
                g.drawRoundRect(1, 1, w - 3, h - 3, CampusTheme.RADIUS, CampusTheme.RADIUS);
            }
            g.setFont(CampusTheme.font(Font.BOLD, 14));
            g.setColor(currentMonth ? CampusTheme.NAVY : CampusTheme.QUIET);
            g.drawString(Integer.toString(day.getDayOfMonth()), 7, 17);
            if (today && w > 45) {
                g.setFont(CampusTheme.font(Font.BOLD, 10));
                g.drawString("今", w - 18, 16);
            }
            if (!entries.isEmpty() && h >= 33) {
                int rows = h >= 77 ? 2 : 1;
                int shown = Math.min(entries.size(), h < 54 && entries.size() > 1 ? 0 : rows);
                for (int i = 0; i < shown; i++) {
                    var schedule = entries.get(i);
                    String category = schedule.category().toString().substring(0, 1);
                    CampusTheme.chip(g, category + " " + schedule.title(), 4, 21 + i * 17, w - 8,
                            CampusCommunityPanel.categoryTone(schedule.category()), CampusTheme.INK);
                }
                if (shown < entries.size()) {
                    g.setFont(CampusTheme.font(Font.BOLD, 10));
                    g.setColor(CampusTheme.QUIET);
                    String more = "还有 " + (entries.size() - shown) + " 项";
                    g.drawString(CampusTheme.fit(more, g.getFontMetrics(), w - 9), 5, h - 5);
                }
            }
            g.dispose();
        }
    }

    private UUID selectedId() {
        var schedule = schedules.getSelectedValue();
        return schedule == null ? null : schedule.id();
    }

    private void refreshList(UUID preferred) {
        String query = search.getText();
        boolean searching = !query.isBlank();
        var entries = searching ? service.searchSchedules(query) : service.schedulesOn(selected);
        listTitle.setText((searching ? "全部日期的搜索结果" : "当日手记  " + selected) + "（" + entries.size() + "）");
        dayEntries.showEntries(!entries.isEmpty());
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
        ticket.update(schedule==null?"日程详情":schedule.title(),schedule==null?"":schedule.date()+" · "+schedule.timeRange()
                +(schedule.location().isBlank()?"":" · "+schedule.location()));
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
        var plant = existing == null ? BotanicalArt.Plant.ORCHID : BotanicalArt.Plant.PLUM;
        var form = new CampusCommunityPanel.Form(plant);
        form.section("基本信息");
        form.field("标题", title);
        form.field("类别", category);
        form.section("时间与地点");
        form.field("日期（YYYY-MM-DD）", date);
        form.field("开始时间（HH:mm）", start);
        form.field("结束时间（HH:mm）", end);
        form.field("地点", location);
        form.section("补充信息");
        form.field("描述", new JScrollPane(description));
        var id = existing == null ? UUID.randomUUID() : existing.id();
        while (form.submit(this, existing == null ? "新增日程" : "编辑日程")) {
            final CampusCommunityData.Schedule schedule;
            try {
                schedule = new CampusCommunityData.Schedule(id, title.getText(), description.getText(),
                        LocalDate.parse(date.getText().strip()), LocalTime.parse(start.getText().strip()),
                        LocalTime.parse(end.getText().strip()), location.getText().strip(),
                        (CampusCommunityData.Category) category.getSelectedItem());
            } catch (DateTimeParseException invalid) {
                CampusCommunityPanel.error(this, "请输入有效日期和时间，例如 2026-11-23、09:30。", plant);
                continue;
            } catch (IllegalArgumentException invalid) {
                CampusCommunityPanel.error(this, invalid.getMessage(), plant);
                continue;
            }
            if (persistSchedule(schedule)) {
                CampusCommunityPanel.saved(this, "日程已保存。", plant);
                selectDate(schedule.date(), schedule.id());
                return;
            }
        }
    }

    private boolean persistSchedule(CampusCommunityData.Schedule schedule) {
        try {
            CampusDialogs.saving(this, () -> { service.saveSchedule(schedule, false); return null; });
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
        return CampusTheme.button(text, CampusTheme.Action.SECONDARY, action);
    }
}
