import java.awt.*;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import javax.swing.*;

/** The application dialogs keep JOptionPane's modal return codes and standard keyboard traversal. */
final class CampusDialogs {
    enum Tone { FORM, INFORMATION, SUCCESS, WARNING, ERROR }

    private CampusDialogs() { }

    static void message(Component owner, String title, String text, Tone tone) {
        message(owner, title, text, tone, CampusTheme.plantOf(owner));
    }

    static void message(Component owner, String title, String text, Tone tone, BotanicalArt.Plant plant) {
        open(owner, title, text, tone, plant, "关闭", null, JOptionPane.OK_OPTION);
    }

    static boolean confirm(Component owner, String title, String text, String action, BotanicalArt.Plant plant) {
        return open(owner, title, text, Tone.WARNING, plant, action, "取消", JOptionPane.YES_OPTION);
    }

    static boolean form(Component owner, String title, JComponent fields, BotanicalArt.Plant plant, String action) {
        return open(owner, title, fields, Tone.FORM, plant, action, "取消", JOptionPane.OK_OPTION);
    }

    private static boolean open(Component owner, String title, Object message, Tone tone, BotanicalArt.Plant plant,
                                String confirm, String cancel, int affirmative) {
        var pane = new JOptionPane();
        pane.setBackground(CampusTheme.CREAM);
        CampusTheme.plant(pane, plant);
        var primary = CampusTheme.button(new JButton(confirm), tone == Tone.WARNING
                && (title.startsWith("删除") || "New Game".equals(title)) ? CampusTheme.Action.DANGER : CampusTheme.Action.PRIMARY);
        primary.setName("campus-dialog-confirm");
        primary.addActionListener(e -> pane.setValue(affirmative));
        JButton close = cancel == null ? null : CampusTheme.button(new JButton(cancel), CampusTheme.Action.SECONDARY);
        if (close != null) {
            close.setName("campus-dialog-cancel");
            close.addActionListener(e -> pane.setValue(JOptionPane.CANCEL_OPTION));
        }

        String original = message instanceof String text ? text : "";
        var body = new JPanel(new BorderLayout(0, 10)) {
            @Override public String toString() { return original; }
        };
        body.setOpaque(false);
        body.setBorder(BorderFactory.createEmptyBorder(8, 10, 0, 10));
        String note = switch (tone) {
            case WARNING -> "请确认此操作";
            case ERROR -> "操作未完成";
            case SUCCESS -> "操作完成";
            default -> "";
        };
        var heading = new CampusTheme.Header(title, note, plant, true);
        body.add(heading, BorderLayout.NORTH);
        if (message instanceof JComponent component) {
            var scroll = CampusTheme.scroll(component);
            Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            int limit = Math.max(180, Math.min(545, screen.height - 165));
            scroll.setPreferredSize(new Dimension(Math.min(558, screen.width - 85),
                    Math.min(limit, component.getPreferredSize().height + 8)));
            body.add(scroll, BorderLayout.CENTER);
        } else {
            var view = new JTextArea(original, 0, 32);
            view.setFont(CampusTheme.font(Font.PLAIN, 15));
            view.setLineWrap(true);
            view.setWrapStyleWord(true);
            view.setEditable(false);
            view.setForeground(tone == Tone.ERROR ? CampusTheme.RED : CampusTheme.INK);
            view.setOpaque(false);
            view.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 10));
            var notePanel = CampusTheme.panel(new BorderLayout(6, 0), switch (tone) {
                case WARNING -> CampusTheme.GOLD_WASH;
                case ERROR -> CampusTheme.ROSE_WASH;
                case SUCCESS -> CampusTheme.LEAF;
                default -> CampusTheme.SURFACE;
            });
            CampusTheme.inset(notePanel, 9);
            var mark = new JLabel(new StatusIcon(tone));
            mark.setVerticalAlignment(SwingConstants.TOP);
            notePanel.add(mark, BorderLayout.WEST);
            var scroll = CampusTheme.scroll(view);
            scroll.getViewport().setOpaque(false);
            view.setSize(345, Short.MAX_VALUE);
            scroll.setPreferredSize(new Dimension(360, Math.min(265, Math.max(45, view.getPreferredSize().height + 2))));
            notePanel.add(scroll, BorderLayout.CENTER);
            body.add(notePanel, BorderLayout.CENTER);
        }
        pane.setMessage(body);
        pane.setMessageType(JOptionPane.PLAIN_MESSAGE);
        pane.setOptions(close == null ? new Object[]{primary} : new Object[]{close, primary});
        pane.setInitialValue(close == null ? primary : close);

        var dialog = pane.createDialog(owner, title);
        dialog.setResizable(true);
        dialog.setMinimumSize(new Dimension(405, tone == Tone.FORM ? 255 : 190));
        dialog.getRootPane().setDefaultButton(close == null || tone == Tone.FORM ? primary : close);
        dialog.getRootPane().registerKeyboardAction(e -> pane.setValue(JOptionPane.CANCEL_OPTION),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        try { dialog.setVisible(true); }
        finally { dialog.dispose(); }
        return Integer.valueOf(affirmative).equals(pane.getValue());
    }

    static <T> T saving(Component owner, Callable<T> task) throws IOException {
        if (GraphicsEnvironment.isHeadless() || !SwingUtilities.isEventDispatchThread()) {
            try { return task.call(); }
            catch (Exception e) { return rethrow(e); }
        }
        var progress = new JDialog(SwingUtilities.getWindowAncestor(owner), "正在保存", Dialog.ModalityType.DOCUMENT_MODAL);
        var card = CampusTheme.panel(new BorderLayout(), CampusTheme.CREAM);
        CampusTheme.inset(card, 12);
        card.add(new CampusTheme.Header("正在保存…", "", CampusTheme.plantOf(owner), true));
        progress.setContentPane(card);
        progress.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        progress.setResizable(false);
        progress.pack();
        progress.setLocationRelativeTo(owner);
        var worker = new SwingWorker<T, Void>() {
            @Override protected T doInBackground() throws Exception { return task.call(); }
            @Override protected void done() { progress.dispose(); }
        };
        worker.execute();
        progress.setVisible(true);
        try { return worker.get(); }
        catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("保存等待被中断。", e);
        } catch (ExecutionException e) { return rethrow(e.getCause()); }
    }

    private static <T> T rethrow(Throwable failure) throws IOException {
        if (failure instanceof IOException e) throw e;
        if (failure instanceof RuntimeException e) throw e;
        if (failure instanceof Error e) throw e;
        throw new IOException(failure);
    }

    private record StatusIcon(Tone tone) implements Icon {
        @Override public int getIconWidth() { return 23; }
        @Override public int getIconHeight() { return 23; }
        @Override public void paintIcon(Component c, Graphics graphics, int x, int y) {
            var g = CampusTheme.graphics(graphics);
            g.translate(x, y);
            Color ink = switch (tone) {
                case WARNING -> new Color(0x79540F);
                case ERROR -> CampusTheme.RED;
                case SUCCESS -> CampusTheme.GREEN;
                default -> CampusTheme.NAVY;
            };
            g.setColor(ink);
            g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            if (tone == Tone.WARNING) g.drawPolygon(new int[]{11, 21, 1}, new int[]{2, 20, 20}, 3);
            else g.drawOval(2, 2, 18, 18);
            if (tone == Tone.SUCCESS) g.drawPolyline(new int[]{6, 10, 16}, new int[]{11, 15, 7}, 3);
            else {
                g.drawLine(11, 8, 11, 13);
                g.fillOval(10, 15, 2, 2);
            }
            g.dispose();
        }
    }
}
