import javax.swing.*;
import javax.swing.event.HyperlinkEvent;

import java.awt.Color;
import java.awt.Desktop;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.net.URI;

/** A two-page overlay for game authors, campus sources, and soundtrack attribution. */
public class CreditsPanel extends JPanel {
    private static final String AUTHORS_CONTENT = """
            <html><head><style>
              body { font-family: sans-serif; color: #e6ebed; margin: 0; }
              p { text-align: center; font-size: 26px; margin-top: 65px; margin-bottom: 32px; }
            </style></head><body>
              <p>Zhen&#39;Ao Gong</p>
              <p>Xueyao Jiang</p>
            </body></html>
            """;

    private static final String SOURCES_CONTENT = """
            <html><head><style>
              body { font-family: sans-serif; font-size: 14px; color: #e6ebed; margin: 0; }
              h2 { font-size: 18px; color: #f3e6b3; margin-top: 14px; margin-bottom: 5px; }
              h3 { font-size: 16px; color: #f3e6b3; margin-top: 10px; margin-bottom: 5px; }
              p { margin-top: 5px; margin-bottom: 8px; }
              .music { margin-left: 24px; }
              a { color: #9ce3e3; }
            </style></head><body>
              <h2>Campus Information and Images</h2>
              <p>School information and images are sourced from the<br>
              <a href="https://www.dukekunshan.edu.cn/">Duke Kunshan University official website</a>.</p>
              <p>Announcement background: the university emblem from the
              <a href="https://www.dukekunshan.edu.cn/favicon-192x192.png">official DKU website</a>.</p>
              <h2>Music</h2>
              <div class="music">
              <h3>Daytime &mdash; Carefree</h3>
              <p>Music by Kevin MacLeod (incompetech.com)<br>
              <a href="https://incompetech.com/music/royalty-free/index.html?isrc=USUAN1400037">Original track and attribution</a></p>
              <h3>Nighttime &mdash; Dream Culture</h3>
              <p>Music by Kevin MacLeod (incompetech.com)<br>
              <a href="https://incompetech.com/music/royalty-free/index.html?isrc=USUAN1300046">Original track and attribution</a></p>
              <h3>License</h3>
              <p>Both tracks are licensed under<br>
              <a href="https://creativecommons.org/licenses/by/4.0/">Creative Commons Attribution 4.0 International (CC BY 4.0)</a>.</p>
              <p>Adapted for this game: audio format conversion and volume fades.</p>
              </div>
            </body></html>
            """;

    private static final String[] PAGES = {AUTHORS_CONTENT, SOURCES_CONTENT};
    private static final String[] PAGE_TITLES = {"Game Authors", "External Sources"};

    private final JEditorPane content = new JEditorPane();
    private final JScrollPane scroll = new JScrollPane(content);
    private final JButton closeButton = new JButton("Close");
    private final JButton previousButton = new JButton("Previous");
    private final JButton nextButton = new JButton("Next");
    private final JLabel pageIndicator = new JLabel("", SwingConstants.CENTER);
    private int currentPage;
    private int cardX;
    private int cardY;
    private int cardWidth;
    private int cardHeight;

    public CreditsPanel(Runnable closeAction) {
        setOpaque(false);
        setLayout(null);
        setFocusCycleRoot(true);
        // Intercept clicks on the shaded background instead of passing them to the game.
        addMouseListener(new MouseAdapter() { });
        content.putClientProperty(JEditorPane.W3C_LENGTH_UNITS, Boolean.TRUE);
        content.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
        content.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
        content.setContentType("text/html");
        content.setEditable(false);
        content.setOpaque(false);
        content.setBorder(BorderFactory.createEmptyBorder());
        content.addHyperlinkListener(event -> {
            if (event.getEventType() == HyperlinkEvent.EventType.ACTIVATED) {
                openLink(URI.create(event.getDescription()));
            }
        });
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        add(scroll);

        for (JButton button : new JButton[]{previousButton, nextButton, closeButton}) {
            button.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
            button.setForeground(new Color(243, 230, 179));
            button.setBackground(new Color(35, 60, 72));
            button.setOpaque(true);
            button.setFocusPainted(false);
            button.setBorder(BorderFactory.createLineBorder(new Color(134, 169, 177)));
            add(button);
        }
        previousButton.setToolTipText("Previous credits page (Left arrow)");
        nextButton.setToolTipText("Next credits page (Right arrow)");
        previousButton.addActionListener(event -> showPage(currentPage - 1));
        nextButton.addActionListener(event -> showPage(currentPage + 1));
        pageIndicator.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
        pageIndicator.setForeground(new Color(176, 196, 205));
        add(pageIndicator);
        closeButton.setToolTipText("Close credits (Esc)");
        closeButton.addActionListener(event -> closeAction.run());
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "close-credits");
        getActionMap().put("close-credits", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent event) {
                closeAction.run();
            }
        });
        bindPageKey(KeyEvent.VK_LEFT, "previous-page", -1);
        bindPageKey(KeyEvent.VK_RIGHT, "next-page", 1);
        showPage(0);
    }

    public void showCredits() {
        showPage(0);
        setVisible(true);
    }

    private void showPage(int page) {
        if (page < 0 || page >= PAGES.length) return;
        currentPage = page;
        // Give each page its own stylesheet so author typography cannot affect source text.
        content.setDocument(content.getEditorKit().createDefaultDocument());
        content.setText(PAGES[page]);
        content.setCaretPosition(0);
        scroll.getVerticalScrollBar().setValue(0);
        pageIndicator.setText((page + 1) + " / " + PAGES.length);
        previousButton.setEnabled(page > 0);
        nextButton.setEnabled(page < PAGES.length - 1);
        revalidate();
        repaint();
    }

    private void bindPageKey(int key, String action, int direction) {
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(key, 0), action);
        getActionMap().put(action, new AbstractAction() {
            @Override public void actionPerformed(ActionEvent event) {
                showPage(currentPage + direction);
            }
        });
    }

    public void focusCloseButton() {
        closeButton.requestFocusInWindow();
    }

    @Override
    public void doLayout() {
        cardWidth = Math.min(660, Math.max(280, getWidth() - 80));
        cardHeight = Math.min(620, Math.max(300, getHeight() - 80));
        cardX = (getWidth() - cardWidth) / 2;
        cardY = (getHeight() - cardHeight) / 2;
        scroll.setBounds(cardX + 36, cardY + 105, cardWidth - 72, cardHeight - 182);
        int navigationX = cardX + (cardWidth - 396) / 2;
        int navigationY = cardY + cardHeight - 58;
        previousButton.setBounds(navigationX, navigationY, 100, 36);
        pageIndicator.setBounds(navigationX + 112, navigationY, 60, 36);
        nextButton.setBounds(navigationX + 184, navigationY, 100, 36);
        closeButton.setBounds(navigationX + 296, navigationY, 100, 36);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(8, 18, 26, 170));
        g.fillRect(0, 0, getWidth(), getHeight());
        g.setColor(new Color(7, 14, 21, 95));
        g.fillRoundRect(cardX + 8, cardY + 10, cardWidth, cardHeight, 24, 24);
        g.setColor(new Color(20, 35, 46));
        g.fillRoundRect(cardX, cardY, cardWidth, cardHeight, 24, 24);
        g.setColor(new Color(134, 169, 177, 150));
        g.drawRoundRect(cardX, cardY, cardWidth, cardHeight, 24, 24);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 28));
        g.setColor(new Color(243, 230, 179));
        g.drawString("Credits", cardX + 36, cardY + 48);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 15));
        g.setColor(new Color(176, 196, 205));
        g.drawString(PAGE_TITLES[currentPage], cardX + 36, cardY + 75);
        g.setColor(new Color(134, 169, 177, 75));
        g.drawLine(cardX + 36, cardY + 90, cardX + cardWidth - 36, cardY + 90);
        g.dispose();
    }

    private void openLink(URI uri) {
        new SwingWorker<Void, Void>() {
            @Override protected Void doInBackground() throws Exception {
                if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                    throw new UnsupportedOperationException("Browser is unavailable");
                }
                Desktop.getDesktop().browse(uri);
                return null;
            }

            @Override protected void done() {
                try {
                    get();
                } catch (Exception exception) {
                    JOptionPane.showMessageDialog(CreditsPanel.this,
                            "Unable to open this link:\n" + uri, "Credits", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }
}

