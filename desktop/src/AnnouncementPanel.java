import javax.imageio.ImageIO;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.image.BufferedImage;
import java.io.IOException;

/** Startup announcement and a reusable, keyboard-accessible notice overlay. */
public class AnnouncementPanel extends JPanel {
    public static final String EMBLEM_PATH = "images/dku-emblem.png";
    private static final Color BLUE = CampusTheme.NAVY;
    private final BufferedImage emblem;
    private final JButton closeButton = new JButton("×");
    private final JButton noticesButton = new JButton("全部公告 ↗");
    private final JButton enterButton = new JButton("Enter Campus");
    private final javax.swing.JTextArea bodyView = new javax.swing.JTextArea();
    private final javax.swing.JScrollPane bodyScroll = new javax.swing.JScrollPane(bodyView);
    private String title = CampusContent.DEFAULT_TITLE;
    private int cardX, cardY, cardWidth, cardHeight;

    public AnnouncementPanel(Runnable closeAction) {
        try (var stream = GameAssets.open(EMBLEM_PATH)) {
            emblem = ImageIO.read(stream);
            if (emblem == null) throw new IOException("Unsupported emblem image");
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to load the DKU announcement emblem", exception);
        }
        CampusTheme.plant(this, BotanicalArt.Plant.MAGNOLIA);
        setName("announcement-panel");
        getAccessibleContext().setAccessibleName("公告 · Announcements");
        getAccessibleContext().setAccessibleDescription("Hello DKU");
        setOpaque(false);
        setLayout(null);
        setFocusCycleRoot(true);
        // Capture the backdrop so clicks and scrolling never reach the campus below.
        addMouseListener(new MouseAdapter() { });
        addMouseWheelListener(event -> event.consume());

        closeButton.setName("announcement-close");
        closeButton.getAccessibleContext().setAccessibleName("Close announcement");
        closeButton.setToolTipText("Close announcement (Esc)");
        closeButton.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 25));
        closeButton.setForeground(BLUE);
        closeButton.setBackground(new Color(235, 241, 244));
        closeButton.setBorder(BorderFactory.createEmptyBorder());
        CampusTheme.button(closeButton, CampusTheme.Action.SECONDARY);
        closeButton.addActionListener(event -> closeAction.run());
        add(closeButton);

        enterButton.setName("announcement-enter");
        enterButton.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
        enterButton.setForeground(Color.WHITE);
        enterButton.setBackground(BLUE);
        enterButton.setBorder(BorderFactory.createEmptyBorder(8, 20, 8, 20));
        CampusTheme.button(enterButton, CampusTheme.Action.PRIMARY);
        enterButton.addActionListener(event -> closeAction.run());
        add(enterButton);
        var site = OnlineCampus.origin();
        if (site != null) {
            noticesButton.setName("announcement-all");
            CampusTheme.button(noticesButton, CampusTheme.Action.SECONDARY);
            noticesButton.addActionListener(event -> {
                try {
                    if (!java.awt.Desktop.isDesktopSupported()) throw new java.io.IOException();
                    java.awt.Desktop.getDesktop().browse(site.resolve("/#notices"));
                } catch (Exception unavailable) {
                    noticesButton.setText("请从社区打开公告");
                    noticesButton.setToolTipText(site.resolve("/#notices").toString());
                }
            });
            add(noticesButton);
        }
        bodyView.setEditable(false);
        bodyView.setFocusable(false);
        bodyView.setOpaque(false);
        bodyView.setLineWrap(true);
        bodyView.setWrapStyleWord(true);
        bodyView.setForeground(CampusTheme.INK);
        bodyView.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 17));
        CampusTheme.styleScroll(bodyScroll);
        bodyScroll.setOpaque(false);
        bodyScroll.getViewport().setOpaque(false);
        bodyScroll.setBorder(BorderFactory.createEmptyBorder());
        bodyScroll.setVisible(false);
        add(bodyScroll);

        for (int key : new int[]{KeyEvent.VK_ESCAPE, KeyEvent.VK_ENTER}) {
            getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(key, 0), "close");
        }
        getActionMap().put("close", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent event) { closeAction.run(); }
        });
    }

    void updateNotice(String title, String body) {
        this.title = title;
        bodyView.setText(body);
        bodyView.setCaretPosition(0);
        bodyScroll.setVisible(!body.isEmpty());
        getAccessibleContext().setAccessibleDescription(body.isEmpty() ? title : title + "\n" + body);
        revalidate();
        repaint();
    }

    public void showAnnouncement() {
        enterButton.setText(JournalHud.english?"Enter campus":"进入校园");
        setVisible(true);
        revalidate();
        repaint();
    }

    public void focusCloseButton() {
        enterButton.requestFocusInWindow();
    }

    @Override public void doLayout() {
        cardWidth = Math.min(760, Math.max(280, getWidth() - 80));
        cardHeight = Math.min(500, Math.max(280, getHeight() - 80));
        cardX = (getWidth() - cardWidth) / 2;
        cardY = (getHeight() - cardHeight) / 2;
        closeButton.setBounds(cardX + cardWidth - 64, cardY + 18, 44, 44);
        enterButton.setBounds(cardX + (cardWidth - 180) / 2,
                cardY + cardHeight - 82, 180, 46);
        if (noticesButton.getParent() != null) {
            int middle = cardX + cardWidth / 2;
            noticesButton.setBounds(middle - 178, cardY + cardHeight - 84, 170, 44);
            enterButton.setBounds(middle + 8, cardY + cardHeight - 84, 170, 44);
        }
        bodyScroll.setBounds(cardX + 58, cardY + 173, cardWidth - 116, cardHeight - 274);
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        CampusTheme.overlay(g, getWidth(), getHeight(), cardX, cardY, cardWidth, cardHeight, BotanicalArt.Plant.MAGNOLIA);
        BotanicalArt.draw(g, BotanicalArt.Plant.MAGNOLIA, cardX + 56, cardY + cardHeight - 96, 106, 88);

        int size = Math.min(cardHeight - 100, cardWidth - 90);
        g.setComposite(AlphaComposite.SrcOver.derive(0.055f));
        g.drawImage(emblem, cardX + (cardWidth - size) / 2,
                cardY + (cardHeight - size) / 2 - 5, size, size, null);
        g.setComposite(AlphaComposite.SrcOver);
        int x=cardX+36;
        g.setColor(new Color(0x16554e));
        g.fillPolygon(new int[]{x,x+48,x+48,x+24,x},new int[]{cardY,cardY,cardY+80,cardY+68,cardY+80},5);
        g.setColor(new Color(0xffdb9e));
        g.setStroke(new java.awt.BasicStroke(1.7f));
        g.drawRoundRect(x+9,cardY+24,30,22,5,5);
        g.drawPolyline(new int[]{x+10,x+24,x+38},new int[]{cardY+26,cardY+37,cardY+26},3);
        g.setColor(CampusTheme.INK);
        g.setFont(CampusTheme.titleFont(22));
        g.drawString(JournalHud.english?"Campus mail":"水庭来信",x+64,cardY+42);
        g.setFont(CampusTheme.font(Font.PLAIN,12));
        g.setColor(CampusTheme.QUIET);
        g.drawString(JournalHud.english?"Announcements":"校园公告",x+65,cardY+63);
        if(!bodyScroll.isVisible() && cardHeight>=370){
            String note=JournalHud.english?"Explore campus from the map or browse study spaces under Resources.":"打开地图探索校园，或在「资源」中查找自习空间。";
            g.setFont(CampusTheme.font(Font.PLAIN,15));
            int w=g.getFontMetrics().stringWidth(note);
            if(w<cardWidth-40)g.drawString(note,cardX+(cardWidth-w)/2,cardY+cardHeight/2+62);
        }
        g.setFont(CampusTheme.titleFont(bodyScroll.isVisible()?32:cardWidth<500?36:52));
        g.setColor(BLUE);
        int available = cardWidth - 100;
        Font font = g.getFont();
        while (font.getSize() > 10 && g.getFontMetrics(font).stringWidth(title) > available) {
            font = font.deriveFont(font.getSize() - 1f);
        }
        g.setFont(font);
        int textX = cardX + (cardWidth - g.getFontMetrics().stringWidth(title)) / 2;
        g.drawString(title, textX, cardY + (bodyScroll.isVisible() ? 147 : cardHeight / 2 + 18));
        g.dispose();
    }
}
