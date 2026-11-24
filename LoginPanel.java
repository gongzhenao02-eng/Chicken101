import java.awt.*;
import java.util.function.Consumer;
import javax.swing.*;

final class LoginPanel extends JPanel {
    private final JPanel form = new JPanel(new GridBagLayout());
    private final JTextField username = new JTextField(18);
    private final JPasswordField password = new JPasswordField(18);
    private final JButton signIn = new JButton("Sign in");
    private final JButton visit = new JButton("Visit as a visitor");
    private final JLabel error = CampusTheme.label(" ", 12, CampusTheme.RED, false);

    LoginPanel(Consumer<DeveloperAccess.Role> open) {
        super(new GridBagLayout());
        CampusTheme.plant(this, BotanicalArt.Plant.CAMELLIA);
        setBackground(CampusTheme.CREAM);
        CampusTheme.inset(this, 30);

        var book = new JPanel(new GridLayout(1, 2, 11, 0));
        book.setOpaque(false);
        book.setPreferredSize(new Dimension(842, 470));
        var cover = CampusTheme.panel(new BorderLayout(), CampusTheme.LEAF);
        CampusTheme.inset(cover, 26);
        var coverText = CampusTheme.stack();
        var title = CampusTheme.label("DKU Online", 44, CampusTheme.NAVY, true);
        title.setFont(CampusTheme.titleFont(44));
        coverText.add(title);
        coverText.add(Box.createVerticalStrut(5));
        coverText.add(CampusTheme.label("DKU 校园植物手记", 17, CampusTheme.GREEN, true));
        cover.add(coverText, BorderLayout.NORTH);
        var illustration = new JPanel() {
            @Override protected void paintComponent(Graphics graphics) {
                var g = CampusTheme.graphics(graphics);
                BotanicalArt.draw(g, BotanicalArt.Plant.GARDEN, 0, 0, getWidth(), getHeight());
                BotanicalArt.draw(g, BotanicalArt.Plant.CAMELLIA, getWidth() - 108, getHeight() - 78, 106, 78);
                g.dispose();
            }
        };
        illustration.setOpaque(false);
        cover.add(illustration, BorderLayout.CENTER);
        cover.add(CampusTheme.label("昆山杜克大学 · Campus Explorer", 13, CampusTheme.QUIET, false), BorderLayout.SOUTH);
        book.add(cover);

        var signInPage = CampusTheme.panel(new BorderLayout(), CampusTheme.SURFACE);
        CampusTheme.inset(signInPage, 24);
        signInPage.add(new CampusTheme.Header("Developer sign in", "开发者工作台", BotanicalArt.Plant.CAMELLIA, true), BorderLayout.NORTH);
        form.setOpaque(false);
        var c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 0;
        c.weightx = 1;
        c.anchor = GridBagConstraints.WEST;
        c.fill = GridBagConstraints.HORIZONTAL;
        var userLabel = CampusTheme.label("Username", 13, CampusTheme.INK, true);
        userLabel.setLabelFor(username);
        row(form, userLabel, c, 4);
        username.setName("developer-username");
        CampusTheme.field(username);
        row(form, username, c, 13);
        var passwordLabel = CampusTheme.label("Password", 13, CampusTheme.INK, true);
        passwordLabel.setLabelFor(password);
        row(form, passwordLabel, c, 4);
        password.setName("developer-password");
        CampusTheme.field(password);
        row(form, password, c, 4);
        row(form, error, c, 9);
        CampusTheme.button(signIn, CampusTheme.Action.PRIMARY);
        signIn.setName("developer-login");
        row(form, signIn, c, 8);
        signInPage.add(form, BorderLayout.CENTER);
        CampusTheme.button(visit, CampusTheme.Action.SECONDARY);
        visit.setName("visit-as-visitor");
        visit.setIcon(BotanicalArt.icon(BotanicalArt.Plant.CAMELLIA, 23));
        signInPage.add(visit, BorderLayout.SOUTH);
        book.add(signInPage);
        add(book);

        signIn.addActionListener(event -> {
            boolean ok = DeveloperAccess.accepts(username.getText(), password.getPassword());
            password.setText("");
            if (ok) open.accept(DeveloperAccess.Role.DEVELOPER);
            else {
                error.setText(DeveloperAccess.configured() ? "Incorrect username or password."
                        : "请设置 DKU_DEVELOPER_PASSWORD。");
                password.requestFocusInWindow();
            }
        });
        password.addActionListener(event -> signIn.doClick());
        username.addActionListener(event -> password.requestFocusInWindow());
        visit.addActionListener(event -> {
            password.setText("");
            open.accept(DeveloperAccess.Role.VISITOR);
        });
    }

    private static void row(JPanel panel, JComponent component, GridBagConstraints c, int gap) {
        c.insets = new Insets(0, 0, gap, 0);
        panel.add(component, c);
        c.gridy++;
    }

    void focusForm() { username.requestFocusInWindow(); }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        var g = CampusTheme.graphics(graphics);
        CampusTheme.paper(g, 0, 0, getWidth(), getHeight(), CampusTheme.CREAM);
        g.setColor(CampusTheme.NAVY);
        g.fillRect(0, 0, getWidth(), 8);
        g.setColor(CampusTheme.GOLD);
        g.fillRect(0, getHeight() - 3, getWidth(), 3);
        g.dispose();
    }
}
