import javax.swing.*;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dialog;
import java.awt.Window;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

public class CampusCommunityTest {
    private static final LocalDate DAY = LocalDate.of(2028, 2, 29);
    private static final CampusCommunityData.Section EVENTS = CampusCommunityData.Section.EVENTS;
    private static Path evidence;

    public static void main(String[] args) throws Exception {
        boolean window = Arrays.asList(args).contains("--window");
        for(String arg:args)if(arg.startsWith("--evidence="))evidence=Files.createDirectories(Path.of(arg.substring(11)));
        if (!window) System.setProperty("java.awt.headless", "true");
        Path home = Files.createTempDirectory("dku-community-test-");
        System.setProperty("user.home", home.toString());
        verifyStorage(home);
        if (window) {
            var closed = new CountDownLatch(1);
            try {
                Main.main(new String[0]);
                SwingUtilities.invokeAndWait(() -> verifyWindow(closed));
                check(closed.await(15, TimeUnit.SECONDS), "Main window closes after saving progress");
                check(Files.isRegularFile(home.resolve(".dku-explorer/save.properties")),
                        "Closing the main window saves the visitor's map progress");
            } finally {
                SwingUtilities.invokeAndWait(() -> {
                    for (var frame : JFrame.getFrames()) {
                        if (frame.isDisplayable() && Main.TITLE.equals(frame.getTitle()) && frame instanceof JFrame main) {
                            if (main.getContentPane() instanceof GamePanel game) game.stop();
                            main.dispose();
                        }
                    }
                });
            }
        } else {
            SwingUtilities.invokeAndWait(() -> verifyViews(home));
        }
        System.out.println("PASS: calendar, local forum, cross-links, persistence, invalid files and "
                + (window ? "actual application windows and editing dialogs" : "Swing tab navigation"));
    }

    private static void verifyStorage(Path home) throws Exception {
        Path path = home.resolve("test-data").resolve("community.properties");
        var service = open(path);
        check(service.writable() && service.schedules().isEmpty() && service.posts(null, "", false).isEmpty(),
                "New database starts empty");
        var event = schedule(UUID.randomUUID(), "图书馆读书会", DAY, "09:00", "10:00", "图书馆");
        var adjacent = schedule(UUID.randomUUID(), "写作练习", DAY, "10:00", "11:00", "");
        var overlap = schedule(UUID.randomUUID(), "重叠日程", DAY, "09:30", "10:15", "");
        service.saveSchedule(event, false);
        service.saveSchedule(adjacent, false);
        try {
            service.saveSchedule(overlap, false);
            throw new AssertionError("The overlapping interval must prompt for confirmation");
        } catch (CampusCommunityService.ScheduleConflict conflict) {
            check(conflict.schedules.equals(List.of(event, adjacent)), "Both overlapping intervals are reported");
        }
        check(service.schedulesOn(DAY).equals(List.of(event, adjacent)), "Unconfirmed conflict does not save");
        service.saveSchedule(overlap, true);
        service.deleteSchedule(overlap.id());
        expect(IllegalArgumentException.class, () -> schedule(UUID.randomUUID(), "  ", DAY, "09:00", "10:00", ""));
        expect(IllegalArgumentException.class, () -> schedule(UUID.randomUUID(), "跨天", DAY, "22:00", "02:00", ""));
        expect(IllegalArgumentException.class, () -> schedule(UUID.randomUUID(), "同一时刻", DAY, "10:00", "10:00", ""));
        check(service.scheduleCounts(YearMonth.from(DAY)).get(DAY) == 2, "Month counts include both events");
        check(service.searchSchedules(" 读书 ").equals(List.of(event)), "Search matches Chinese titles");

        var linked = service.savePost(null, "读书会通知", "第一行\n第二行：中文", EVENTS, "Worthy", event.id());
        var unlinked = service.savePost(null, "无关联通知", "正文", EVENTS, "同学", null);
        var other = service.savePost(null, "Study Group", "读书只出现在正文", CampusCommunityData.Section.TEAM, "Agnes", null);
        check(service.posts(null, "", false).get(0).id().equals(other.id()), "Newest posts first");
        check(service.posts(EVENTS, "", false).size() == 2, "Filter by section");
        check(service.posts(EVENTS, "读书", false).equals(List.of(linked)), "Search titles within section");
        check(service.posts(null, "study", false).equals(List.of(other)), "Case-insensitive title search");
        expect(IllegalArgumentException.class, () -> service.savePost(null, "错误分区", "正文",
                CampusCommunityData.Section.LIFE, "昵称", event.id()));
        expect(IllegalArgumentException.class, () -> service.savePost(null, "无效关联", "正文",
                EVENTS, "昵称", UUID.randomUUID()));

        service.addComment(linked.id(), "昆杜同学", "我也参加！\n请问需要带书吗？");
        service.toggleFavorite(linked.id());
        var edited = schedule(event.id(), "读书会改期", DAY.plusDays(1), "11:00", "12:00", "创新楼");
        service.saveSchedule(edited, false);
        var reloaded = open(path);
        var favorite = reloaded.posts(EVENTS, "", true).get(0);
        check(favorite.id().equals(linked.id()) && favorite.publishedAt().equals(linked.publishedAt())
                && reloaded.schedule(favorite.scheduleId()).equals(edited), "Post links resolve current schedule after reopening");
        check(favorite.comments().get(0).body().contains("\n请问") && favorite.body().contains("\n第二行"),
                "Chinese and multiline text survive a full reload");
        check(!Files.readString(path).contains("post." + linked.id() + ".location"), "Posts store only the schedule ID");
        reloaded.savePost(linked.id(), "更新后的通知", favorite.body(), EVENTS, "Worthy", edited.id());
        var updated = reloaded.posts(EVENTS, "更新", true).get(0);
        check(updated.publishedAt().equals(linked.publishedAt()) && updated.comments().equals(favorite.comments()),
                "Editing a post retains publication time, favorite, and comments");
        reloaded.deleteComment(linked.id(), favorite.comments().get(0).id());
        reloaded.deleteSchedule(event.id());
        var detached = open(path).posts(EVENTS, "更新", true).get(0);
        check(detached.scheduleId() == null && detached.comments().isEmpty(),
                "Deleting a schedule keeps the post after reload and clears its link");
        reloaded.savePost(unlinked.id(), unlinked.title(), unlinked.body(), EVENTS, unlinked.nickname(), adjacent.id());
        reloaded.deletePost(unlinked.id());
        check(open(path).schedule(adjacent.id()) != null, "Deleting an event post keeps its linked schedule");
        reloaded.toggleFavorite(linked.id());
        check(open(path).posts(null, "", true).isEmpty(), "Unfavoriting persists");

        expect(IOException.class, () -> service.deletePost(other.id()));
        check(service.posts(null, "study", false).size() == 1 && open(path).posts(null, "更新", false).size() == 1,
                "A stale instance cannot overwrite newer data or change its own snapshot");
        String valid = Files.readString(path);
        Files.writeString(path, valid.replace("schedule." + adjacent.id() + ".date=" + DAY,
                "schedule." + adjacent.id() + ".date=2028-02-30"));
        check(!open(path).writable(), "An invalid date in a saved file produces a recovery message");
        byte[] corrupt = "version=1\nschedules=\n".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        Files.write(path, corrupt);
        var damaged = open(path);
        check(damaged.loadError() != null && !damaged.writable(), "Malformed file is reported as read-only");
        expect(IOException.class, () -> damaged.saveSchedule(event, false));
        check(Arrays.equals(Files.readAllBytes(path), corrupt), "Malformed file remains intact");
        Path blocked = home.resolve("not-a-directory");
        Files.writeString(blocked, "existing file");
        expect(IOException.class, () -> serviceWithBlockedSave(home, blocked, event));
    }

    private static void serviceWithBlockedSave(Path home, Path blocked, CampusCommunityData.Schedule schedule)
            throws IOException {
        Path directory = Files.createDirectory(home.resolve("blocked-save"));
        var service = open(directory.resolve("community.properties"));
        Files.delete(directory);
        Files.move(blocked, directory);
        try {
            service.saveSchedule(schedule, false);
        } catch (IOException failure) {
            check(service.schedules().isEmpty() && Files.readString(directory).equals("existing file"),
                    "A failed write leaves the in-memory state and existing file intact");
            throw failure;
        }
    }

    private static void verifyViews(Path home) {
        try {
            var service = open(home.resolve("view-data").resolve("community.properties"));
            var event = schedule(UUID.randomUUID(), "联动测试日程", DAY, "09:00", "10:00", "图书馆");
            service.saveSchedule(event, false);
            var post = service.savePost(null, "联动测试帖子", "活动正文", EVENTS, "Worthy", event.id());
            var panel = new CampusCommunityPanel(service, () -> { });
            var tabs = named(panel, JTabbedPane.class, "community-tabs");
            Container calendar = (Container) tabs.getSelectedComponent();
            named(calendar, JTextField.class, "calendar-search").setText("联动");
            check(named(calendar, JList.class, "calendar-schedules").getSelectedValue().equals(event), "Search shows the event");
            button(calendar, "转到该日期").doClick(0);
            check(named(calendar, JButton.class, DAY.toString()).getText().equals("29 · 1"), "Leap day cell shows event count");
            button(calendar, "查看活动帖子").doClick(0);
            Container forum = (Container) tabs.getSelectedComponent();
            check(named(forum, JList.class, "forum-posts").getSelectedValue().equals(post), "Calendar opens exact forum post");
            check(named(forum, JTextArea.class, "forum-linked-schedule").getText().contains("图书馆"), "Forum shows event details");
            button(forum, "收藏帖子").doClick(0);
            find(forum, JCheckBox.class, it -> it.getText().equals("只看收藏")).doClick(0);
            check(named(forum, JList.class, "forum-posts").getModel().getSize() == 1, "Favorite filter works in Swing");
            named(forum, JComboBox.class, "forum-section").setSelectedItem(CampusCommunityData.Section.TEAM);
            check(named(forum, JList.class, "forum-posts").getModel().getSize() == 0, "Empty section filter works in Swing");
            button(forum, "清除筛选").doClick(0);
            button(forum, "查看关联日程").doClick(0);
            check(tabs.getSelectedComponent() == calendar
                    && named(calendar, JList.class, "calendar-schedules").getSelectedValue().equals(event),
                    "Forum opens the linked date and selects the exact event");
            var month = named(calendar, JTextField.class, "calendar-month");
            button(calendar, "下个月").doClick(0);
            check(month.getText().equals("2028-03"), "Next month changes the grid");
            button(calendar, "上个月").doClick(0);
            check(month.getText().equals("2028-02"), "Previous month returns to leap February");
            month.setText("2025-12");
            button(calendar, "跳转").doClick(0);
            check(named(calendar, JButton.class, "2025-12-31").getText().equals("31"), "Jump opens the specified month");
            button(calendar, "返回今天").doClick(0);
            check(month.getText().equals(YearMonth.now().toString())
                    && named(calendar, JButton.class, LocalDate.now().toString()) != null, "Today returns to the current month");
        } catch (IOException failure) {
            throw new AssertionError(failure);
        }
    }

    private static void verifyWindow(CountDownLatch closed) {
        var frame = Arrays.stream(JFrame.getFrames()).filter(JFrame.class::isInstance).map(JFrame.class::cast)
                .filter(Window::isShowing).findFirst().orElseThrow();
        named(frame, JButton.class, "visit-as-visitor").doClick(0);
        named(frame, JButton.class, "announcement-enter").doClick(0);
        var game = (GamePanel) frame.getContentPane();
        // A fresh visitor may be offered the existing Campus Companion onboarding overlay.
        if (!game.companionHud()) button(game, "自由探索").doClick(0);
        named(game, JButton.class, "journal-community").doClick(0);
        dialogs(() -> named(game, JButton.class, "journal-forum").doClick(0),
                new Step("DKU Online · 日历与论坛", win -> {
                    try { verifyForms(win); }
                    finally { win.dispose(); }
                }));
        frame.addWindowListener(new WindowAdapter() {
            @Override public void windowClosed(WindowEvent event) { closed.countDown(); }
        });
        frame.dispatchEvent(new WindowEvent(frame, WindowEvent.WINDOW_CLOSING));
    }

    private static void verifyForms(Window window) {
        var tabs = named(window, JTabbedPane.class, "community-tabs");
        var calendar = (Container) tabs.getSelectedComponent();
        dialogs(() -> button(calendar, "新增日程").doClick(0),
                new Step("新增日程", dialog -> {
                    check(field(dialog, "描述", JScrollPane.class).getViewport().getHeight() >= 80,
                            "The date form leaves room to edit a multi-line description");
                    field(dialog, "标题", JTextField.class).setText("图书馆活动");
                    field(dialog, "日期（YYYY-MM-DD）", JTextField.class).setText("2028-02-30");
                    option(dialog, JOptionPane.OK_OPTION);
                }),
                new Step("DKU Online", dialog -> {
                    check(message(dialog).contains("有效日期"), "Invalid date gets a message");
                    option(dialog, JOptionPane.OK_OPTION);
                }),
                new Step("新增日程", dialog -> {
                    check(field(dialog, "标题", JTextField.class).getText().equals("图书馆活动"), "Invalid input preserves draft");
                    field(dialog, "日期（YYYY-MM-DD）", JTextField.class).setText(DAY.toString());
                    field(dialog, "地点", JTextField.class).setText("图书馆");
                    option(dialog, JOptionPane.OK_OPTION);
                }));
        check(named(calendar, JList.class, "calendar-schedules").getModel().getSize() == 1, "Saving shows schedule on leap day");
        dialogs(() -> button(calendar, "新增日程").doClick(0),
                new Step("新增日程", dialog -> {
                    field(dialog, "标题", JTextField.class).setText("同一时间");
                    option(dialog, JOptionPane.OK_OPTION);
                }),
                new Step("日程冲突", dialog -> {
                    check(message(dialog).contains("图书馆活动"), "Overlap warning identifies the other schedule");
                    option(dialog, JOptionPane.YES_OPTION);
                }));
        check(named(calendar, JList.class, "calendar-schedules").getModel().getSize() == 2, "Confirmed overlap saves");

        tabs.setSelectedIndex(1);
        var forum = (Container) tabs.getSelectedComponent();
        dialogs(() -> button(forum, "发布帖子").doClick(0), new Step("发布帖子", dialog -> {
            field(dialog, "标题", JTextField.class).setText("活动通知");
            find(field(dialog, "正文", JScrollPane.class), JTextArea.class, item -> true).setText("欢迎参加");
            field(dialog, "昵称（本地展示）", JTextField.class).setText("同学");
            field(dialog, "分区", JComboBox.class).setSelectedItem(EVENTS);
            var links = field(dialog, "关联已有日程", JComboBox.class);
            check(links.isEnabled(), "Event posts can select an existing schedule");
            for (int i = 1; i < links.getItemCount(); i++) {
                if (links.getItemAt(i).toString().endsWith("图书馆活动")) links.setSelectedIndex(i);
            }
            check(links.getSelectedIndex() > 0, "Selected the linked schedule");
            option(dialog, JOptionPane.OK_OPTION);
        }));
        check(named(forum, JTextArea.class, "forum-linked-schedule").getText().contains("图书馆活动"),
                "Published post shows its linked schedule");
        dialogs(() -> button(forum, "发表评论").doClick(0), new Step("发表评论", dialog -> {
            field(dialog, "昵称（本地展示）", JTextField.class).setText("Worthy");
            find(field(dialog, "评论", JScrollPane.class), JTextArea.class, item -> true).setText("我也参加！");
            option(dialog, JOptionPane.OK_OPTION);
        }));
        check(named(forum, JList.class, "forum-comments").getModel().getSize() == 1, "Comment appears");
        button(forum, "收藏帖子").doClick(0);
        snapshot(window,"desktop-local-forum");
        button(forum, "查看关联日程").doClick(0);
        snapshot(window,"desktop-local-calendar");
        dialogs(() -> button(calendar, "编辑").doClick(0), new Step("编辑日程", dialog -> {
            field(dialog, "开始时间（HH:mm）", JTextField.class).setText("11:00");
            field(dialog, "结束时间（HH:mm）", JTextField.class).setText("12:00");
            field(dialog, "地点", JTextField.class).setText("创新楼");
            option(dialog, JOptionPane.OK_OPTION);
        }));
        button(calendar, "查看活动帖子").doClick(0);
        check(named(forum, JTextArea.class, "forum-linked-schedule").getText().contains("11:00–12:00\n地点：创新楼"),
                "Post shows the updated time and location");
        button(forum, "查看关联日程").doClick(0);
        dialogs(() -> button(calendar, "删除").doClick(0),
                new Step("删除日程", dialog -> {
                    check(message(dialog).contains("该日程关联了活动帖子，删除后帖子将保留，但不再关联日程。"),
                            "Delete confirmation explains detaching the post");
                    option(dialog, JOptionPane.YES_OPTION);
                }));
        tabs.setSelectedIndex(1);
        check(named(forum, JTextArea.class, "forum-post-details").getText().contains("活动通知")
                && !button(forum, "查看关联日程").isEnabled(), "The post still opens after deleting its schedule");
    }

    private record Step(String title, Consumer<Window> action) { }

    private static void snapshot(Window window,String name) {
        if(evidence==null)return;
        var image=new java.awt.image.BufferedImage(window.getWidth(),window.getHeight(),java.awt.image.BufferedImage.TYPE_INT_RGB);
        var graphics=image.createGraphics();
        window.printAll(graphics);
        graphics.dispose();
        try { javax.imageio.ImageIO.write(image,"png",evidence.resolve(name+".png").toFile()); }
        catch(java.io.IOException failure) { throw new AssertionError(failure); }
    }

    private static void dialogs(Runnable open, Step... steps) {
        var pending = new ArrayDeque<>(List.of(steps));
        var active = new ArrayList<Window>();
        var failure = new AtomicReference<Throwable>();
        long deadline = System.nanoTime() + 8_000_000_000L;
        var timer = new Timer(25, null);
        timer.addActionListener(event -> {
            try {
                var step = pending.peek();
                for (var window : Window.getWindows()) {
                    if (!(window instanceof Dialog dialog) || !window.isShowing()
                            || !dialog.getTitle().equals(step.title())) continue;
                    active.add(window);
                    pending.remove();
                    if (pending.isEmpty()) timer.stop();
                    step.action().accept(window);
                    return;
                }
                if (System.nanoTime() > deadline) throw new AssertionError("Dialog missing: " + step.title());
            } catch (Throwable problem) {
                failure.set(problem);
                timer.stop();
                for (var window : Window.getWindows()) {
                    if (window instanceof Dialog && window.isShowing()) window.dispose();
                }
            }
        });
        timer.start();
        try { open.run(); }
        finally { timer.stop(); }
        if (failure.get() != null) throw new AssertionError(failure.get());
        check(pending.isEmpty(), "All expected dialogs opened: " + active.size());
    }

    private static void option(Window window, int value) {
        find(window, JOptionPane.class, pane -> true).setValue(value);
    }

    private static String message(Window window) {
        return String.valueOf(find(window, JOptionPane.class, pane -> true).getMessage());
    }

    private static <T extends Component> T field(Window window, String label, Class<T> type) {
        return type.cast(find(window, JLabel.class, it -> label.equals(it.getText())).getLabelFor());
    }

    private static JButton button(Container root, String text) {
        return find(root, JButton.class, item -> text.equals(item.getText()));
    }

    private static <T extends Component> T named(Container root, Class<T> type, String name) {
        return find(root, type, item -> name.equals(item.getName()));
    }

    private static <T extends Component> T find(Container root, Class<T> type, java.util.function.Predicate<T> predicate) {
        T item = search(root, type, predicate);
        if (item == null) throw new AssertionError("Missing " + type.getSimpleName());
        return item;
    }

    private static <T extends Component> T search(Container root, Class<T> type, java.util.function.Predicate<T> predicate) {
        for (var child : root.getComponents()) {
            if (type.isInstance(child) && predicate.test(type.cast(child))) return type.cast(child);
            if (child instanceof Container box) {
                T nested = search(box, type, predicate);
                if (nested != null) return nested;
            }
        }
        return null;
    }

    private static CampusCommunityData.Schedule schedule(UUID id, String title, LocalDate date, String start,
            String end, String place) {
        return new CampusCommunityData.Schedule(id, title, "中文便笺", date, LocalTime.parse(start), LocalTime.parse(end),
                place, CampusCommunityData.Category.CAMPUS);
    }

    private static CampusCommunityService open(Path file) {
        return new CampusCommunityService(new CampusCommunityRepository(file));
    }

    private interface Checked { void run() throws IOException; }

    private static void expect(Class<? extends Exception> expected, Checked action) throws IOException {
        try {
            action.run();
        } catch (IOException | IllegalArgumentException failure) {
            if (expected.isInstance(failure)) return;
            throw failure;
        }
        throw new AssertionError("Expected " + expected.getSimpleName());
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
