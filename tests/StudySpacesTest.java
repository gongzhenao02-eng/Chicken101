import javax.swing.*;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dialog;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.*;
import java.util.List;
import java.util.ArrayDeque;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

public class StudySpacesTest {
    private static final LocalDate DATE = LocalDate.of(2028, 2, 29);
    private static final LocalTime START = LocalTime.of(10, 0), END = LocalTime.of(11, 0);

    public static void main(String[] args) throws Exception {
        boolean window = List.of(args).contains("--window");
        if (!window) System.setProperty("java.awt.headless", "true");
        Path home = Files.createTempDirectory("dku-study-test-");
        System.setProperty("user.home", home.toString());
        check(StudySpaces.find("Library 1124", StudySpaces.Use.GROUP).size() == 1, "Search English name and room number");
        check(StudySpaces.find("开放长桌", StudySpaces.Use.QUIET).size() == 1, "Find a published open seating area");
        check(StudySpaces.find("Library 4F", StudySpaces.Use.QUIET).size() == 1, "Search by English floor");
        check(StudySpaces.find("1124", StudySpaces.Use.QUIET).isEmpty(), "Apply the use filter");
        check(SchoolResources.search("自习 2008", "", "", "").stream().anyMatch(e -> e.id().equals(StudySpaces.RESOURCE_ID)), "Resource index includes the new entry");
        var journal = new PlayerJournal("VISITOR");
        var plain = plan("plain", "", LocalTime.of(9, 0), START);
        journal.plans.put(plain.id(), plain);
        var booking = plan("booking", "lib-1124", START, END);
        check(StudySpaces.conflicts(journal, booking).isEmpty(), "Consecutive times are not a conflict");
        journal.plans.put(booking.id(), booking);
        var duplicate = plan("other", "lib-1124", START, END);
        check(StudySpaces.duplicate(journal, duplicate) == booking, "Duplicate resolves to the existing plan");
        var overlapping = plan("different-room", "lib-2008", START, END);
        check(StudySpaces.duplicate(journal, overlapping) == null && StudySpaces.conflicts(journal, overlapping).equals(List.of(booking)), "Different rooms can overlap without being duplicates");
        try {
            StudySpaces.validateTime(START, START);
            throw new AssertionError("Equal times must be rejected");
        } catch (IllegalArgumentException expected) { }
        var restored = PlayerJournal.restore("VISITOR", journal.snapshot());
        check(restored.plans.get(plain.id()).studySpace().isEmpty(), "Load a legacy plan without a study space key");
        check(restored.plans.get(booking.id()).equals(booking), "Round-trip the space ID and reservation times");
        check(booking.rezone(ZoneId.of("America/New_York")).startInstant().equals(booking.startInstant()), "Changing journal zone preserves campus reservation time");
        SwingUtilities.invokeAndWait(StudySpacesTest::catalogPanel);
        if (window) SwingUtilities.invokeAndWait(StudySpacesTest::appWindow);
        System.out.println("PASS: study space search, public EMS link dispatch, offline catalog, validation, duplicates, persistence"
                + (window ? ", actual application windows, form and map return" : ""));
    }

    private static PlayerJournal.Plan plan(String id, String space, LocalTime start, LocalTime end) {
        return new PlayerJournal.Plan(id, id, DATE, start, end, StudySpaces.CAMPUS_ZONE, CampusTargets.LIBRARY,
                "", "", false, 0, Instant.EPOCH, Instant.EPOCH, false, space);
    }

    private static void catalogPanel() {
        CampusTheme.install();
        var opened = new AtomicReference<URI>();
        var panel = new StudySpacesPanel(opened::set, space -> {}, () -> {});
        JTextField query = named(panel, JTextField.class, "study-search");
        query.setText("1124");
        button(panel, "study-official").doClick(0);
        check(StudySpaces.EMS.equals(opened.get()) && query.getText().equals("1124"), "Forward the published EMS URI without modifying the filters");
        query.setText("开放长桌");
        check(!button(panel, "study-official").isVisible() && !button(panel, "study-record").isVisible(), "Open seating should not offer a booking button");
    }

    private static void appWindow() {
        JFrame frame = new JFrame("Study spaces test");
        var game = new GamePanel(DeveloperAccess.Role.VISITOR, false);
        frame.setContentPane(game);
        frame.setSize(1000, 700);
        frame.setVisible(true);
        try {
            button(game, "campus-study-spaces").doClick(0);
            JTextField query = named(game, JTextField.class, "study-search");
            query.setText("1124");
            var record = button(game, "study-record");
            check(record.isShowing(), "Room search reveals the local recording action");
            button(game, "study-map").doClick(0);
            check(game.companionMap(), "Study space opens the full map");
            press(game, KeyEvent.VK_ESCAPE);
            check(query.isShowing() && query.getText().equals("1124") && record.isShowing(), "Map return preserves the room and query");
            var companion = (CampusCompanion) privateField(game, "companion");
            companion.view.close();
            press(game, KeyEvent.VK_R);
            JTextField resourceSearch = named(game, JTextField.class, "resource-search");
            resourceSearch.setText("自习 1124");
            button(game, "resource-open").doClick(0);
            check(query.isShowing() && query.getText().equals("1124"), "Existing resource search opens the feature");
            dialogs(record,
                    new Step("记录学校预约", dialog -> fillTime(dialog, "11:00", "10:00")),
                    new Step("DKU Online", dialog -> button(dialog, "campus-dialog-confirm").doClick(0)),
                    new Step("记录学校预约", dialog -> fillTime(dialog, "10:00", "11:00")));
            check(find(game, JTextArea.class, area -> area.isShowing() && area.getText().contains(StudySpaces.PERSONAL)) != null,
                    "After saving, the journal opens on the personal booking record");
            companion.view.close();
            button(game, "campus-study-spaces").doClick(0);
            dialogs(record,
                    new Step("记录学校预约", dialog -> fillTime(dialog, "10:00", "11:00")),
                    new Step("已找到个人记录", dialog -> button(dialog, "campus-dialog-confirm").doClick(0)));
            check(companion.journal.plans.size() == 1, "Duplicate leaves only one persisted personal plan");
            check(game.saveGame(), "Test session should save");
        } finally {
            game.stop();
            frame.dispose();
        }

        var restarted = new GamePanel(DeveloperAccess.Role.VISITOR, false);
        try {
            var companion = (CampusCompanion) privateField(restarted, "companion");
            check(companion.journal.plans.values().stream().anyMatch(plan -> plan.studySpace().equals("lib-1124")
                    && plan.date().equals(DATE) && plan.start().equals(START) && plan.end().equals(END)), "Read the actual record after restart");
            check(companion.journal.destination.equals(CampusTargets.LIBRARY), "Study navigation uses the existing library target");
        } finally { restarted.stop(); }
    }

    private static void fillTime(Dialog dialog, String start, String end) {
        named(dialog, JTextField.class, "study-date").setText(DATE.toString());
        named(dialog, JTextField.class, "study-start").setText(start);
        named(dialog, JTextField.class, "study-end").setText(end);
        button(dialog, "campus-dialog-confirm").doClick(0);
    }

    private record Step(String title, Consumer<Dialog> action) { }

    private static void dialogs(JButton open, Step... steps) {
        var failure = new AtomicReference<Throwable>();
        var pending = new ArrayDeque<>(List.of(steps));
        var timeout = System.nanoTime() + 8_000_000_000L;
        var timer = new Timer(25, event -> {
            var expected = pending.peek();
            for (Window window : Window.getWindows()) if (window instanceof Dialog dialog && dialog.isShowing() && dialog.getTitle().equals(expected.title())) {
                pending.remove();
                if (pending.isEmpty()) ((Timer)event.getSource()).stop();
                try { expected.action().accept(dialog); }
                catch (Throwable error) { failure.set(error); dialog.dispose(); ((Timer)event.getSource()).stop(); }
                return;
            }
            if (System.nanoTime() >= timeout) {
                for (Window window : Window.getWindows()) if (window instanceof Dialog) window.dispose();
                ((Timer)event.getSource()).stop();
            }
        });
        timer.start();
        try { open.doClick(0); }
        finally { timer.stop(); }
        if (failure.get() != null) throw new AssertionError(failure.get());
        check(pending.isEmpty(), "All expected dialogs opened and accepted input");
    }

    private static void press(GamePanel game, int key) {
        game.getActionMap().get(key+"_pressed").actionPerformed(null);
        try {
            var tick = GamePanel.class.getDeclaredMethod("tick");
            tick.setAccessible(true);
            tick.invoke(game);
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
        game.getActionMap().get(key+"_released").actionPerformed(null);
    }

    private static Object privateField(Object object, String name) {
        try {
            var field = object.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return field.get(object);
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }

    private static JButton button(Container root, String name) { return named(root, JButton.class, name); }
    private static <T extends Component> T named(Container root, Class<T> type, String name) {
        var result = find(root, type, component -> name.equals(component.getName()));
        if (result == null) throw new AssertionError("Missing control " + name);
        return result;
    }
    private static <T extends Component> T find(Component component, Class<T> type, java.util.function.Predicate<T> predicate) {
        if (type.isInstance(component) && predicate.test(type.cast(component))) return type.cast(component);
        if (component instanceof Container parent) for (var child : parent.getComponents()) {
            T item = find(child, type, predicate);
            if (item != null) return item;
        }
        return null;
    }
    private static void check(boolean ok, String message) { if (!ok) throw new AssertionError(message); }
}
