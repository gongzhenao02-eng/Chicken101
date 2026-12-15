import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Arrays;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.*;

final class LoginPanel extends JPanel {
    private enum Page { LOGIN, REGISTER, DEVELOPER }

    private static final BufferedImage SOUTH_GATE = AvatarPicker.read("images/player-selection/south-gate.jpg");
    private final LocalProfiles profiles = new LocalProfiles(PlayerSession.root());
    private final Consumer<PlayerSession> open;
    private final JPanel screens = new JPanel(new CardLayout());
    private final JPanel formSide = CampusTheme.panel(new GridBagLayout(), CampusTheme.CREAM);
    private final JTextField username = new JTextField(20);
    private final JTextField nickname = new JTextField(20);
    private final JPasswordField password = new JPasswordField(20);
    private final char echo = password.getEchoChar();
    private final JCheckBox reveal = new JCheckBox("显示密码");
    private final JLabel status = CampusTheme.label(" ", 13, CampusTheme.RED, false);
    private final JButton submit = CampusTheme.button("登录并继续", CampusTheme.Action.PRIMARY, this::submit);
    private final JButton secondary = CampusTheme.button("创建玩家", CampusTheme.Action.SECONDARY, this::secondary);
    private final JButton visitor = CampusTheme.button("游客进入", CampusTheme.Action.SECONDARY,
            () -> enter(PlayerSession.legacy(DeveloperAccess.Role.VISITOR)));
    private final JButton developer = CampusTheme.button("开发者入口", CampusTheme.Action.SECONDARY,
            () -> show(Page.DEVELOPER));
    private Page page = Page.LOGIN;
    private AvatarPicker picker;
    private char[] registrationSecret;
    private boolean busy;

    LoginPanel(Consumer<PlayerSession> open) {
        super(new BorderLayout());
        this.open = open;
        CampusTheme.plant(this, BotanicalArt.Plant.CAMELLIA);
        screens.add(welcome(), "welcome");
        add(screens, BorderLayout.CENTER);
        for (var field : new JTextField[]{username, nickname, password}) {
            CampusTheme.field(field);
            field.addActionListener(e -> submit.doClick());
        }
        reveal.setOpaque(false);
        reveal.addActionListener(event -> password.setEchoChar(reveal.isSelected() ? (char)0 : echo));
        visitor.setName("visit-as-visitor");
        developer.setName("developer-entry");
        show(Page.LOGIN);
        new SwingWorker<String, Void>() {
            @Override protected String doInBackground() { return profiles.rememberedUsername(); }
            @Override protected void done() {
                try {
                    if (page == Page.LOGIN && username.getText().isBlank() && !busy) username.setText(get());
                } catch (InterruptedException failure) { Thread.currentThread().interrupt(); }
                catch (ExecutionException ignored) { /* Remembering the name is optional. */ }
            }
        }.execute();
    }

    void focusForm() { username.requestFocusInWindow(); }

    boolean closePage() {
        if (busy) return false;
        clearSecret();
        password.setText("");
        return true;
    }

    private JPanel welcome() {
        var layout = new JPanel(new GridBagLayout());
        var cover = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics graphics) {
                var g = CampusTheme.graphics(graphics);
                g.setColor(new Color(0x304941));
                g.fillRect(0, 0, getWidth(), getHeight());
                if (SOUTH_GATE != null) {
                    double scale = Math.max(getWidth() / (double)SOUTH_GATE.getWidth(), getHeight() / (double)SOUTH_GATE.getHeight());
                    int width = (int)Math.ceil(SOUTH_GATE.getWidth() * scale);
                    int height = (int)Math.ceil(SOUTH_GATE.getHeight() * scale);
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    g.drawImage(SOUTH_GATE, (getWidth() - width) / 2, (getHeight() - height) / 2, width, height, null);
                }
                g.setPaint(new GradientPaint(0, 0, new Color(11, 31, 37, 224), 0, 200, new Color(11, 31, 37, 0)));
                g.fillRect(0, 0, getWidth(), 200);
                g.setPaint(new GradientPaint(0, getHeight() - 115, new Color(11,31,37,0),
                        0, getHeight(), new Color(11,31,37,204)));
                g.fillRect(0, getHeight() - 115, getWidth(), 115);
                g.dispose();
            }
        };
        cover.setPreferredSize(new Dimension(550, 520));
        CampusTheme.inset(cover, 32);
        var headline = CampusTheme.stack();
        headline.setOpaque(false);
        var title = CampusTheme.label("DKU Online", 44, CampusTheme.CREAM, true);
        title.setFont(CampusTheme.titleFont(44));
        headline.add(title);
        headline.add(CampusTheme.label("从南门出发，走进昆杜。", 20, CampusTheme.CREAM, true));
        cover.add(headline, BorderLayout.NORTH);
        cover.add(CampusTheme.label("昆山杜克大学  /  南门", 15, CampusTheme.CREAM, true), BorderLayout.SOUTH);

        var slot = new GridBagConstraints();
        slot.gridy = 0; slot.weighty = 1; slot.weightx = .62; slot.fill = GridBagConstraints.BOTH;
        layout.add(cover, slot);
        slot.gridx = 1; slot.weightx = .38;
        formSide.setPreferredSize(new Dimension(450, 520));
        var scroll = new JScrollPane(formSide, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        layout.add(scroll, slot);
        return layout;
    }

    private void show(Page next) {
        page = next;
        password.setText("");
        reveal.setSelected(false);
        password.setEchoChar(echo);
        status.setText(" ");
        boolean registering = page == Page.REGISTER;
        boolean staff = page == Page.DEVELOPER;
        username.setName(staff ? "developer-username" : "player-username");
        nickname.setName("player-nickname");
        password.setName(staff ? "developer-password" : "player-password");
        submit.setName(staff ? "developer-login" : registering ? "registration-next" : "player-login");
        boolean en=JournalHud.english;
        visitor.setText(en?"Continue as guest":"游客进入");
        reveal.setText(en?"Show password":"显示密码");
        developer.setText(en?"Developer access":"开发者入口");
        submit.setText(en?(staff?"Developer login":registering?"Choose character":"Sign in"):staff ? "开发者登录" : registering ? "继续选角" : "登录并继续");
        secondary.setName(registering || staff ? "back-to-login" : "create-player");
        secondary.setText(en?(registering||staff?"Back":"Create player"):registering || staff ? "返回登录" : "创建玩家");

        var card = CampusTheme.panel(new GridBagLayout(), CampusTheme.SURFACE);
        card.setBorder(BorderFactory.createEmptyBorder(18,22,18,22));
        for(var b:new JButton[]{visitor,submit,secondary,developer})b.setPreferredSize(new Dimension(Math.max(156,b.getPreferredSize().width),44));
        var c = new GridBagConstraints();
        c.gridx = 0; c.gridy = 0;
        c.weightx = 1; c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(3, 0, 3, 0);
        card.add(new CampusTheme.Header(en?(staff?"Studio":registering?"New player":"Welcome to DKU"):staff ? "开发者工作台" : registering ? "创建玩家" : "欢迎来到昆杜",
                en?"Local profile · Offline play":staff ? "本机编辑" : "本机账号 · 可离线游玩", BotanicalArt.Plant.LOTUS, true), c);
        if (!staff && !registering) {
            var choice=CampusTheme.button(en?"简体中文":"English",CampusTheme.Action.SECONDARY,()->{
                JournalHud.language(!JournalHud.english);
                show(Page.LOGIN);
            });
            choice.setName("journal-language");choice.setPreferredSize(new Dimension(96,44));
            row(card,c,CampusTheme.flow(FlowLayout.LEADING,
                    CampusTheme.label(en?"Language · English":"语言 · 简体中文",14,CampusTheme.INK,true),choice));
        }
        field(card, c, en?"Username":"用户名", username);
        if (registering) field(card, c, en?"Nickname":"昵称", nickname);
        field(card, c, en?"Password":"密码", password);
        row(card, c, reveal);
        row(card, c, status);
        row(card, c, submit);
        row(card, c, secondary);
        row(card, c, visitor);
        if (!staff && !registering) row(card, c, CampusTheme.flow(FlowLayout.TRAILING, developer));
        formSide.removeAll();
        var in = new GridBagConstraints();
        in.fill = GridBagConstraints.HORIZONTAL;
        in.insets = new Insets(14, 22, 14, 22); in.weightx = 1;
        formSide.add(card, in);
        formSide.revalidate();
        formSide.repaint();
        ((CardLayout)screens.getLayout()).show(screens, "welcome");
        if (getRootPane() != null) getRootPane().setDefaultButton(submit);
        SwingUtilities.invokeLater(this::focusForm);
    }

    private static void field(JPanel panel, GridBagConstraints pos, String name, JTextField field) {
        var label = CampusTheme.label(name, 13, CampusTheme.INK, true);
        label.setLabelFor(field);
        row(panel,pos,label);
        row(panel,pos,field);
    }

    private static void row(JPanel panel, GridBagConstraints pos, Component component) {
        pos.gridy++;
        panel.add(component,pos);
    }

    private void secondary() {
        if (page != Page.LOGIN) { show(Page.LOGIN); return; }
        show(Page.REGISTER);
        nickname.setText("");
    }

    private void enter(PlayerSession session) {
        clearSecret();
        password.setText("");
        open.accept(session);
    }

    private void submit() {
        if (busy) return;
        String user = username.getText();
        char[] supplied = password.getPassword();
        password.setText("");
        if (page == Page.DEVELOPER) {
            if (DeveloperAccess.accepts(user, supplied)) enter(PlayerSession.legacy(DeveloperAccess.Role.DEVELOPER));
            else notice(DeveloperAccess.configured() ? "用户名或密码有误。" : "请设置 DKU_DEVELOPER_PASSWORD。", false);
        } else if (page == Page.LOGIN) {
            work(() -> {
                var profile = profiles.login(user, supplied);
                if (profile != null) profiles.remember(user);
                return profile;
            }, profile -> {
                if (profile == null) { notice("用户名或密码有误。", false); password.requestFocusInWindow(); }
                else enter(PlayerSession.player(profile));
            }, () -> Arrays.fill(supplied, '\0'));
        } else {
            try {
                var registration = LocalProfiles.registration(user, nickname.getText(), supplied);
                clearSecret();
                registrationSecret = supplied;
                work(() -> {
                    profiles.checkAvailable(registration);
                    return profiles.hasGuestProgress();
                }, canCopy -> chooseAvatar(registration, canCopy), this::clearSecret);
            } catch (IllegalArgumentException invalid) {
                Arrays.fill(supplied, '\0');
                notice(invalid.getMessage(), false);
            }
        }
    }

    private void chooseAvatar(LocalProfiles.Registration registration, boolean canCopy) {
        var copy = new JCheckBox("复制旧游客进度（保留原档）");
        copy.setName("copy-guest-progress");
        copy.setOpaque(false);
        var pagePanel = CampusTheme.panel(new BorderLayout(6, 6), CampusTheme.CREAM);
        CampusTheme.inset(pagePanel, 16);
        picker = new AvatarPicker(PlayableAvatar.QINGHE, "选定并进入校园", avatar -> {
            char[] draft = registrationSecret.clone();
            boolean importGuest = copy.isSelected();
            copy.setEnabled(false);
            work(() -> {
                var profile = profiles.create(registration, draft, avatar, importGuest);
                profiles.remember(registration.username());
                return profile;
            }, profile -> enter(PlayerSession.player(profile)), () -> copy.setEnabled(true));
        }, () -> {
            clearSecret();
            screens.remove(pagePanel);
            picker = null;
            show(Page.REGISTER);
        });
        pagePanel.add(picker, BorderLayout.CENTER);
        if (canCopy) {
            var row = CampusTheme.stack();
            row.add(copy);
            row.add(CampusTheme.label("复制地图探索、任务、护照、计划及资源收藏。共用日历和论坛留在原处。", 13, CampusTheme.QUIET, false));
            pagePanel.add(row, BorderLayout.SOUTH);
        }
        screens.add(pagePanel, "pick");
        ((CardLayout)screens.getLayout()).show(screens, "pick");
        if (getRootPane() != null) getRootPane().setDefaultButton(null);
        SwingUtilities.invokeLater(picker::focusChoice);
    }

    private void clearSecret() {
        if (registrationSecret != null) Arrays.fill(registrationSecret, '\0');
        registrationSecret = null;
    }

    private void notice(String message, boolean working) {
        status.setText(message);
        status.setForeground(working ? CampusTheme.GREEN : CampusTheme.RED);
    }

    private void working(boolean working, String message) {
        busy = working;
        if (picker != null) picker.busy(working, message);
        else notice(message, working);
        for (var c : new JComponent[]{username, nickname, password, reveal, submit, secondary, visitor, developer}) {
            c.setEnabled(!working);
        }
    }

    private <T> void work(Callable<T> action, Consumer<T> success, Runnable onFailure) {
        working(true, "正在读取或保存本机档案…");
        new SwingWorker<T, Void>() {
            @Override protected T doInBackground() throws Exception { return action.call(); }
            @Override protected void done() {
                working(false, " ");
                try { success.accept(get()); }
                catch (InterruptedException stop) {
                    Thread.currentThread().interrupt();
                    onFailure.run();
                    working(false, "操作已中断，请重试。");
                } catch (ExecutionException failed) {
                    onFailure.run();
                    var cause = failed.getCause();
                    String message = cause.getMessage();
                    if (!(cause instanceof IllegalArgumentException || cause instanceof IOException)
                            || message == null || message.isBlank() || message.matches(".*[A-Za-z/\\\\].*")) {
                        message = "无法读取或保存本机档案，请检查数据目录权限。";
                    }
                    working(false, message);
                }
            }
        }.execute();
    }
}
