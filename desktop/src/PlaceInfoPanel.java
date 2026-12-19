import javax.swing.*;
import javax.swing.event.HyperlinkEvent;
import javax.swing.text.View;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.image.BufferedImage;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A scrollable building guide: fixed title/footer, with photograph and linked text in one reading column. */
public class PlaceInfoPanel extends JPanel {
    private static final Font TITLE_FONT = new Font(Font.SANS_SERIF, Font.BOLD, 25);
    private static final int FOOTER_HEIGHT = 64;
    private static final Pattern LINK = Pattern.compile(
            "\\[([^\\[\\]]+)\\]\\(((?:https?://|mailto:)[^\\s)]+)\\)"
            + "|((?:https?://|www\\.)[^\\s<>]+)"
            + "|([A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,})", Pattern.CASE_INSENSITIVE);

    private final JEditorPane description = new JEditorPane();
    private final GuidePhotoGallery photo = new GuidePhotoGallery();
    private final ReadingContent content = new ReadingContent();
    private final JScrollPane scroll = new JScrollPane(content);
    private final JButton closeButton = new JButton("返回 · Esc");
    private final JButton ask = new JButton("问这里的人");
    private final DoorSketch sketch = new DoorSketch();
    private final JComboBox<String> entrance = new JComboBox<>();
    private final JButton clubStory = new JButton("翻开社团手记");
    private final JPanel footer = new JPanel(new FlowLayout(FlowLayout.TRAILING, 6, 3));
    private List<CampusDoors.Door> doors = List.of();
    private boolean clubDetails;
    private String fullText = "";
    private String activity = "";
    private BufferedImage portrait;
    private long openedAt;
    private final Timer reveal = new Timer(16,e->{
        repaintCover();
        if(System.nanoTime()-openedAt>=180_000_000L)((Timer)e.getSource()).stop();
    });

    private void repaintCover(){ repaint(cardX,cardY,cardWidth,headerHeight); }
    private java.util.function.Consumer<CampusWorld.Place> askAction;
    private final JButton addPlan = CompanionView.button("加入计划", () -> runAction(3));
    private java.util.function.Consumer<CampusWorld.Place> planAction = item -> {};
    private java.util.function.Predicate<CampusWorld.Place> favoriteState = item -> false;
    private final JButton campusRoute = CompanionView.button("导航至此", () -> { runAction(0); });
    private final JButton campusSave = CompanionView.button("收藏", () -> { runAction(1); });
    private final JButton clubRead = CompanionView.button("读完介绍", () -> { runAction(2); });
    private java.util.function.Consumer<CampusWorld.Place> routeAction = item -> {};
    private java.util.function.Consumer<CampusWorld.Place> favoriteAction = item -> {};
    private java.util.function.Consumer<CampusWorld.Place> readAction = item -> {};
    private boolean companionEnabled;
    private final JButton resourceButton = new JButton("校园资源 · Resources");
    private java.util.function.Consumer<CampusWorld.Place> resourceAction = place -> { };
    private Function<CampusWorld.Place, BufferedImage> locationIllustration = place -> null;
    private boolean resourcesEnabled;
    private CampusWorld.Place place;
    private int cardX, cardY, cardWidth, cardHeight, headerHeight;
    private int measuredWidth = -1;
    private int measuredHeight;
    private List<String> titleLines = List.of();

    public PlaceInfoPanel(Runnable closeAction) {
        CampusTheme.plant(this, BotanicalArt.Plant.IVY);
        setOpaque(false);
        setLayout(null);
        setFocusCycleRoot(true);
        getAccessibleContext().setAccessibleName("Building information");
        addMouseListener(new MouseAdapter() { });
        addMouseWheelListener(event -> event.consume());

        description.putClientProperty(JEditorPane.W3C_LENGTH_UNITS, Boolean.TRUE);
        description.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
        description.setContentType("text/html");
        description.setEditable(false);
        description.setOpaque(false);
        description.setBorder(BorderFactory.createEmptyBorder());
        description.addHyperlinkListener(event -> {
            if (event.getEventType() == HyperlinkEvent.EventType.ENTERED) {
                description.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            } else if (event.getEventType() == HyperlinkEvent.EventType.EXITED) {
                description.setCursor(Cursor.getDefaultCursor());
            } else if (event.getEventType() == HyperlinkEvent.EventType.ACTIVATED) {
                try {
                    openLink(URI.create(event.getDescription()));
                } catch (IllegalArgumentException exception) {
                    CampusDialogs.message(this, "Campus Information", "Unable to open this link.", CampusDialogs.Tone.ERROR);
                }
            }
        });
        content.setOpaque(false);
        content.setLayout(null);
        content.add(photo);
        content.add(description);
        CampusTheme.button(ask, CampusTheme.Action.PRIMARY);
        ask.setName("ask-campus-community");
        ask.setVisible(false);
        ask.addActionListener(e -> { if (place != null && askAction != null) askAction.accept(place); });
        content.add(ask);
        photo.setVisible(false);
        CampusTheme.styleScroll(scroll);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_ALWAYS);
        scroll.getVerticalScrollBar().setUnitIncrement(28);
        scroll.getAccessibleContext().setAccessibleName("Scroll building photograph and information");
        add(scroll);

        CampusTheme.button(closeButton, CampusTheme.Action.SECONDARY);
        closeButton.addActionListener(event -> closeAction.run());
        footer.setOpaque(false);
        add(footer);
        CampusTheme.button(resourceButton, CampusTheme.Action.PRIMARY);
        resourceButton.addActionListener(event -> { if(place!=null) resourceAction.accept(place); });
        resourceButton.setVisible(false);
        for (var button : List.of(campusRoute,campusSave,clubRead,addPlan,resourceButton,closeButton)) footer.add(button);
        entrance.setName("place-entrance");
        entrance.getAccessibleContext().setAccessibleName("选择入口并在地图上高亮");
        entrance.addActionListener(e -> sketch.showDoors(doors, entrance.getSelectedIndex()));
        clubStory.setName("club-story");
        CampusTheme.button(clubStory, CampusTheme.Action.PRIMARY);
        clubStory.addActionListener(e -> showClubDetails(!clubDetails));
        content.add(entrance);
        content.add(sketch);
        content.add(clubStory);
        bindKey(KeyEvent.VK_ESCAPE, "close-place", () -> {
            if (clubDetails) { showClubDetails(false); clubStory.requestFocusInWindow(); }
            else closeAction.run();
        });
        bindKey(KeyEvent.VK_PAGE_DOWN, "page-down", () -> scrollBy(scroll.getViewport().getHeight() - 36));
        bindKey(KeyEvent.VK_PAGE_UP, "page-up", () -> scrollBy(-scroll.getViewport().getHeight() + 36));
        bindKey(KeyEvent.VK_DOWN, "scroll-down", () -> scrollBy(28));
        bindKey(KeyEvent.VK_UP, "scroll-up", () -> scrollBy(-28));
        bindKey(KeyEvent.VK_HOME, "scroll-home", () -> scroll.getVerticalScrollBar().setValue(0));
        bindKey(KeyEvent.VK_END, "scroll-end",
                () -> scroll.getVerticalScrollBar().setValue(scroll.getVerticalScrollBar().getMaximum()));
    }

    private void bindKey(int key, String name, Runnable action) {
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(key, 0), name);
        getActionMap().put(name, new AbstractAction() {
            @Override public void actionPerformed(ActionEvent event) { action.run(); }
        });
    }

    private void scrollBy(int delta) {
        JScrollBar bar = scroll.getVerticalScrollBar();
        bar.setValue(bar.getValue() + delta);
    }

    public void showPlace(CampusWorld.Place place) {
        this.place = place;
        portrait = null;
        activity = "";
        ask.setVisible(askAction != null);
        ask.setText(place.promotionalImages ? "问组织者" : "问这里的人");
        CampusTheme.plant(this, place.promotionalImages ? BotanicalArt.Plant.OSMANTHUS : BotanicalArt.Plant.IVY);
        campusRoute.setVisible(companionEnabled);
        campusSave.setVisible(companionEnabled);
        boolean club = place.promotionalImages;
        favoriteLabel();
        addPlan.setVisible(companionEnabled);
        clubRead.setVisible(companionEnabled && club);
        resourceButton.setVisible(resourcesEnabled && SchoolResources.hasPlace(place.name));
        CampusGuide.Entry guide = CampusGuide.entry(place);
        BufferedImage map = guide != null && place.imagePaths.isEmpty() ? locationIllustration.apply(place) : null;
        if (map != null) {
            photo.setIllustration(map);
        } else {
            photo.setPhotos(place.imagePaths, place.promotionalImages, guide == null ? "" : guide.caption());
        }
        photo.getAccessibleContext().setAccessibleDescription(place.name
                + (map != null ? " location on the game map" : place.promotionalImages ? " promotional images" : " photograph"));
        description.getAccessibleContext().setAccessibleName(place.displayTitle + " information and links");
        fullText = guide == null ? place.description : guide.introduction() + "\n\n" + place.description;
        clubStory.setVisible(club);
        showClubDetails(false);
        measuredWidth = -1;
        description.setCaretPosition(0);
        scroll.getViewport().setViewPosition(new Point());
        scroll.getVerticalScrollBar().setValue(0);
        setVisible(true);
        if(!Boolean.getBoolean("dku.reduceMotion")&&isShowing()){
            openedAt=System.nanoTime();
            reveal.restart();
        }
        revalidate();
        repaint();
    }

    void showDoors(List<CampusDoors.Door> choices) {
        doors = choices;
        entrance.setModel(new DefaultComboBoxModel<>(choices.stream().map(CampusDoors.Door::label).toArray(String[]::new)));
        entrance.setVisible(!choices.isEmpty());
        sketch.setVisible(!choices.isEmpty());
        sketch.showDoors(choices, 0);
    }

    void showPortrait(BufferedImage image) {
        portrait = image;
        revalidate();
        repaintCover();
    }

    void showActivity(String text) {
        activity = text;
        showClubDetails(clubDetails);
    }

    private void showClubDetails(boolean open) {
        clubDetails = open;
        clubStory.setText(open ? "返回原对话" : "翻开社团手记");
        String conversation = "欢迎来我们的展位。想了解我们平时做什么，还是想问最近的活动？";
        String copy=place != null && place.promotionalImages && !open ? conversation : fullText;
        description.setText(formatDescription(activity.isBlank()?copy:activity+"\n\n"+copy));
        description.setCaretPosition(0);
        measuredWidth = -1;
        content.revalidate();
        content.repaint();
    }

    public void closePlace() {
        reveal.stop();
        setVisible(false);
        place = null;
        photo.setPhotos(List.of(), false);
    }

    @Override public void removeNotify() {
        reveal.stop();
        super.removeNotify();
    }

    public void focusCloseButton() {
        closeButton.requestFocusInWindow();
    }

    void companionActions(java.util.function.Consumer<CampusWorld.Place> route,
                          java.util.function.Consumer<CampusWorld.Place> favorite,
                          java.util.function.Consumer<CampusWorld.Place> read, java.util.function.Consumer<CampusWorld.Place> plan,
                          java.util.function.Predicate<CampusWorld.Place> saved) {
        routeAction = route; favoriteAction = favorite; readAction = read; planAction = plan; favoriteState = saved;
        companionEnabled = true;
    }

    private void runAction(int action) {
        if (place == null) return;
        if (action == 0) routeAction.accept(place);
        else if (action == 1) { favoriteAction.accept(place); favoriteLabel(); }
        else if (action == 2) readAction.accept(place);
        else planAction.accept(place);
    }

    private void favoriteLabel() {
        campusSave.setText(favoriteState.test(place) ? "取消收藏" : place.promotionalImages ? "感兴趣" : "收藏");
    }

    public void setResourceAction(java.util.function.Consumer<CampusWorld.Place> action) {
        resourceAction = java.util.Objects.requireNonNull(action);
        resourcesEnabled = true;
        if(place!=null) resourceButton.setVisible(SchoolResources.hasPlace(place.name));
    }

    void setAskAction(java.util.function.Consumer<CampusWorld.Place> action) { askAction = action; }

    void setLocationIllustration(Function<CampusWorld.Place, BufferedImage> renderer) {
        locationIllustration = renderer;
    }

    @Override public void doLayout() {
        if (place == null) return;
        cardWidth = Math.min(getWidth()>=940?456:680, Math.max(1, getWidth() - (getWidth() < 600 ? 24 : 64)));
        cardHeight = Math.min(900, Math.max(1, getHeight() - (getHeight() < 520 ? 24 : 64)));
        titleLines = wrapTitle(cardWidth - (portrait == null ? 96 : 156));
        headerHeight = 50 + titleLines.size() * 30;
        cardX = getWidth()>=940?getWidth()-cardWidth-24:(getWidth() - cardWidth) / 2;
        cardY = (getHeight() - cardHeight) / 2;
        int count=0;
        for(var c:footer.getComponents())if(c.isVisible())count++;
        int columns=cardWidth>=520?3:2;
        int rows=Math.max(1,(count+columns-1)/columns);
        footer.setLayout(new java.awt.GridLayout(0,columns,6,6));
        int footerHeight=rows*50+8;
        scroll.setBounds(cardX + 24, cardY + headerHeight, Math.max(1,cardWidth - 48),
                Math.max(1, cardHeight - headerHeight - footerHeight));
        // Recalculate the reading height as the viewport width changes during resizing.
        content.revalidate();
        footer.setBounds(cardX + 18, cardY + cardHeight - footerHeight + 8, Math.max(1,cardWidth - 36),footerHeight - 12);
    }

    private int descriptionHeight(int width) {
        width = Math.max(1, width);
        if (measuredWidth != width) {
            View root = description.getUI().getRootView(description);
            root.setSize(width, Short.MAX_VALUE);
            measuredHeight = Math.max(1, (int) Math.ceil(root.getPreferredSpan(View.Y_AXIS)));
            measuredWidth = width;
        }
        return measuredHeight;
    }

    private List<String> wrapTitle(int width) {
        List<String> lines = new ArrayList<>();
        String line = "";
        for (String word : place.displayTitle.split("\\s+")) {
            String next = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && getFontMetrics(TITLE_FONT).stringWidth(next) > width) {
                lines.add(line);
                line = next;
            } else {
                line = next;
            }
        }
        lines.add(line);
        return lines;
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        CampusTheme.overlay(g, getWidth(), getHeight(), cardX, cardY, cardWidth, cardHeight, CampusTheme.plantOf(this));
        float opacity=reveal.isRunning()?Math.min(1,.55f+.45f*(System.nanoTime()-openedAt)/180_000_000f):1;
        g.setComposite(AlphaComposite.SrcOver.derive(opacity));
        g.setPaint(new GradientPaint(cardX, cardY, place.promotionalImages ? new Color(227, 211, 231) : new Color(200, 228, 236),
                cardX + cardWidth, cardY + headerHeight, CampusTheme.CREAM));
        g.fillRoundRect(cardX + 12, cardY + 8, Math.max(1, cardWidth - 24), headerHeight - 13, 34, 34);
        g.setComposite(AlphaComposite.SrcOver);
        if (portrait != null) {
            int width = 58;
            int x = cardX + cardWidth - 89;
            int y = cardY + 12;
            g.setColor(new Color(255,249,237));
            g.fillOval(x,y,width,width);
            g.drawImage(portrait,x+2,y+2,width-4,width-4,null);
        }
        g.setFont(TITLE_FONT);
        g.setColor(CampusTheme.NAVY);
        for (int i = 0; i < titleLines.size(); i++) {
            g.drawString(titleLines.get(i), cardX + 32, cardY + 42 + i * 30);
        }
        g.setColor(CampusTheme.LINE);
        g.drawLine(cardX + 28, cardY + headerHeight - 14,
                cardX + cardWidth - 28, cardY + headerHeight - 14);
        g.drawLine(cardX + 28, footer.getY() - 4,
                cardX + cardWidth - 28, footer.getY() - 4);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        g.setColor(CampusTheme.QUIET);
        g.dispose();
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private static String formatDescription(String text) {
        StringBuilder html = new StringBuilder("""
                <html><head><style>
                  body { font-family: sans-serif; font-size: 17px; color: #243443; margin: 0; }
                  p { margin-top: 0; margin-bottom: 18px; }
                  strong { color: #003A70; }
                  a { color: #246B52; text-decoration: underline; }
                </style></head><body>
                """);
        for (String paragraph : text.strip().split("\\n\\s*\\n")) {
            StringBuilder linked = new StringBuilder();
            Matcher matcher = LINK.matcher(paragraph);
            int previous = 0;
            while (matcher.find()) {
                linked.append(escape(paragraph.substring(previous, matcher.start())));
                String label, address, suffix = "";
                if (matcher.group(1) != null) {
                    label = matcher.group(1);
                    address = matcher.group(2);
                } else if (matcher.group(3) != null) {
                    String token = matcher.group(3);
                    int end = token.length();
                    while (end > 0 && isTrailingPunctuation(token.substring(0, end))) end--;
                    label = token.substring(0, end);
                    address = label.regionMatches(true, 0, "www.", 0, 4) ? "https://" + label : label;
                    suffix = token.substring(end);
                } else {
                    label = matcher.group(4);
                    address = "mailto:" + label;
                }
                linked.append("<a href=\"").append(escape(address)).append("\">")
                        .append(escape(label)).append("</a>").append(escape(suffix));
                previous = matcher.end();
            }
            linked.append(escape(paragraph.substring(previous)));
            String emphasized = linked.toString().replaceAll("\\*\\*(.+?)\\*\\*", "<strong>$1</strong>");
            html.append("<p>").append(emphasized.replace("\n", "<br>")).append("</p>");
        }
        return html.append("</body></html>").toString();
    }

    private static boolean isTrailingPunctuation(String token) {
        char last = token.charAt(token.length() - 1);
        if (".,;:!?，。；：！？]}".indexOf(last) >= 0) return true;
        if (last != ')') return false;
        return token.chars().filter(c -> c == ')').count() > token.chars().filter(c -> c == '(').count();
    }

    protected void openLink(URI uri) {
        String scheme = uri.getScheme();
        if (!"https".equalsIgnoreCase(scheme) && !"http".equalsIgnoreCase(scheme)
                && !"mailto".equalsIgnoreCase(scheme)) return;
        Desktop.Action action = "mailto".equalsIgnoreCase(scheme) ? Desktop.Action.MAIL : Desktop.Action.BROWSE;
        new SwingWorker<Void, Void>() {
            @Override protected Void doInBackground() throws Exception {
                if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(action)) {
                    throw new UnsupportedOperationException("Link application is unavailable");
                }
                if (action == Desktop.Action.MAIL) Desktop.getDesktop().mail(uri);
                else Desktop.getDesktop().browse(uri);
                return null;
            }

            @Override protected void done() {
                try { get(); }
                catch (Exception exception) {
                    CampusDialogs.message(PlaceInfoPanel.this, "Campus Information",
                            "Unable to open this link:\n" + uri, CampusDialogs.Tone.ERROR);
                }
            }
        }.execute();
    }

    private final class ReadingContent extends JPanel implements Scrollable {
        private int readingWidth() {
            int width = getWidth() > 0 ? getWidth() : scroll.getViewport().getWidth();
            return Math.max(1, width - 24);
        }

        private int photoHeight(int width) {
            return photo.heightFor(width);
        }

        @Override public Dimension getPreferredSize() {
            int width = readingWidth();
            int imageHeight = photoHeight(width);
            int gap = imageHeight > 0 ? 24 : 0;
            return new Dimension(width + 24, 24 + imageHeight + gap + descriptionHeight(width)
                    + (ask.isVisible() || clubStory.isVisible() ? 46 : 0) + (entrance.isVisible() ? 130 : 0));
        }

        @Override public void doLayout() {
            int width = readingWidth();
            int imageHeight = photoHeight(width);
            int start = ask.isVisible() || clubStory.isVisible() ? 46 : 0;
            ask.setBounds(12, 4, Math.min(clubStory.isVisible() ? width / 2 - 4 : width, 180), 36);
            clubStory.setBounds(12 + (ask.isVisible() ? Math.min(width / 2 + 4,188) : 0), 4, Math.min(168, width/2), 36);
            photo.setBounds(12, start + 8, width, imageHeight);
            int contentTop = start + 12 + imageHeight + (imageHeight > 0 ? 24 : 0);
            entrance.setBounds(12, contentTop, width, 30);
            sketch.setBounds(12, contentTop + 35, width, 88);
            description.setBounds(12, contentTop + (entrance.isVisible() ? 130 : 0),
                    width, descriptionHeight(width));
        }

        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle visible, int direction, int sign) { return 28; }
        @Override public int getScrollableBlockIncrement(Rectangle visible, int direction, int sign) {
            return Math.max(28, visible.height - 36);
        }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }
}
