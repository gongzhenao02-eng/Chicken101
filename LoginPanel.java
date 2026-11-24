import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

final class LoginPanel extends JPanel {
    private static final Color INK = new Color(23, 54, 70);
    private static final Color SAND = new Color(253, 249, 235);
    private final JPanel form = new JPanel(new GridBagLayout());
    private final JTextField username = new JTextField(18);
    private final JPasswordField password = new JPasswordField(18);
    private final JButton signIn = new JButton("Sign in");
    private final JButton visit = new JButton("Visit as a visitor");
    private final JLabel error = new JLabel(" ");
    private final BufferedImage emblem;

    LoginPanel(Consumer<DeveloperAccess.Role> open) {
        setLayout(null);
        setBackground(INK);
        try (var stream = GameAssets.open(AnnouncementPanel.EMBLEM_PATH)) {
            emblem = ImageIO.read(stream);
        } catch (IOException e) {
            throw new IllegalStateException("Missing campus emblem", e);
        }

        form.setOpaque(false);
        form.setBorder(new EmptyBorder(30, 34, 28, 34));
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 0;
        c.weightx = 1;
        c.anchor = GridBagConstraints.WEST;
        c.fill = GridBagConstraints.HORIZONTAL;
        JLabel heading = new JLabel("Developer sign in");
        heading.setFont(new Font(Font.SERIF, Font.BOLD, 32));
        heading.setForeground(INK);
        row(form, heading, c, 21);
        JLabel accountLabel = new JLabel("Username");
        accountLabel.setLabelFor(username);
        row(form, accountLabel, c, 4);
        username.setName("developer-username");
        username.setPreferredSize(new Dimension(266, 37));
        row(form, username, c, 12);
        JLabel passwordLabel = new JLabel("Password");
        passwordLabel.setLabelFor(password);
        row(form, passwordLabel, c, 4);
        password.setName("developer-password");
        password.setPreferredSize(new Dimension(266, 37));
        row(form, password, c, 3);
        error.setForeground(new Color(148, 57, 49));
        error.setFont(error.getFont().deriveFont(12f));
        row(form, error, c, 10);
        style(signIn, new Color(35, 88, 88), SAND);
        signIn.setName("developer-login");
        row(form, signIn, c, 0);
        add(form);

        style(visit, new Color(236, 227, 196), INK);
        visit.setName("visit-as-visitor");
        add(visit);

        signIn.addActionListener(event -> {
            boolean ok = DeveloperAccess.accepts(username.getText(), password.getPassword());
            password.setText("");
            if (ok) open.accept(DeveloperAccess.Role.DEVELOPER);
            else {
                error.setText(DeveloperAccess.configured() ? "Incorrect username or password."
                        : "Set DKU_DEVELOPER_PASSWORD to enable developer sign-in.");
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

    static void style(JButton button, Color background, Color foreground) {
        button.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
        button.setForeground(foreground);
        button.setBackground(background);
        button.setOpaque(true);
        button.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(127, 154, 148)),
                new EmptyBorder(10, 16, 10, 16)));
    }

    void focusForm() { username.requestFocusInWindow(); }

    @Override public void doLayout() {
        int half = 392, x = (getWidth() - half * 2) / 2, y = (getHeight() - 388) / 2;
        form.setBounds(x + half, y, half, 388);
        visit.setBounds(getWidth() - 238, getHeight() - 72, 205, 44);
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setPaint(new GradientPaint(0, 0, new Color(16, 48, 65), getWidth(), getHeight(), new Color(48, 92, 91)));
        g.fillRect(0, 0, getWidth(), getHeight());
        g.setStroke(new BasicStroke(1));
        g.setColor(new Color(231, 222, 182, 39));
        for (int i = 0; i < 7; i++) {
            int inset = 55 + 32 * i;
            g.drawRoundRect(-inset, getHeight() - 250 - inset, getWidth() / 2 + inset,
                    440 + inset, 145, 145);
        }
        int half = 392, x = (getWidth() - half * 2) / 2, y = (getHeight() - 388) / 2;
        g.setColor(new Color(5, 24, 35, 87));
        g.fillRoundRect(x + 8, y + 12, half * 2, 388, 25, 25);
        g.setColor(SAND);
        g.fillRoundRect(x, y, half * 2, 388, 25, 25);
        g.setColor(new Color(229, 235, 214));
        g.fillRoundRect(x, y, half + 14, 388, 25, 25);
        g.fillRect(x + half - 12, y, 12, 388);
        if (emblem != null) {
            g.setComposite(AlphaComposite.SrcOver.derive(.86f));
            g.drawImage(emblem, x + 48, y + 42, 85, 85, null);
            g.setComposite(AlphaComposite.SrcOver);
        }
        g.setFont(new Font(Font.SERIF, Font.BOLD, 55));
        g.setColor(INK);
        g.drawString("DKU Online", x + 43, y + 216);
        g.setColor(new Color(57, 104, 95));
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 17));
        g.drawString("昆山杜克大学 · Campus Explorer", x + 47, y + 260);
        g.dispose();
    }
}
