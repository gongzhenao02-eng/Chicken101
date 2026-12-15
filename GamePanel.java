import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.Timer;
import javax.swing.BorderFactory;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Rectangle;

import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import java.awt.geom.Ellipse2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

import java.awt.image.BufferedImage;

import java.io.IOException;
import java.io.InputStream;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import java.util.Locale;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Properties;
import java.util.Set;

public class GamePanel extends JPanel {
    private final OrbitPortal orbitPortal = new OrbitPortal();
    private StreetScene streetScene;
    private int streetDirection;

    private static final int MAP_RASTER_WIDTH = 1000;
    private static final double CAT_INTERACTION_DISTANCE = 16;
    private static final double INTERACTION_DISTANCE = 20;
    private static final int MINIMAP_WIDTH = 176;
    private static final int MINIMAP_MARGIN = 24;
    private static final double MIN_ZOOM = 0.60;
    private static final double MAX_ZOOM = 1.80;
    private static final double ZOOM_STEP = 1.14;
    private static final int WHEEL_IDLE_MILLIS = 45;
    private static final int MAX_WHEEL_STEPS = 4;

    /*
     * Update this version when landmark identities or map geometry change.
     * Known earlier versions can migrate their progress; unknown versions restore only a safe position.
     */
    private static final String MAP_VERSION = "dku-registered-model-v36";
    private static final String MAP_V35 = "dku-perimeter-and-rooms-v35";
    private static final String MAP_V34 = "dku-campus-map-reference-v34";
    private static final Set<String> PREVIOUS_MAP_VERSIONS = Set.of(
            "dku-shapes-npc-v3", "dku-names-pavilion-v4", "dku-waterfront-offset-v5",
            "dku-campus-boundary-v6", "dku-landmark-tower-v7", "dku-delivery-lockers-v8",
            "dku-pavilion-courts-v9", "dku-campus-places-v10", "dku-campus-places-v11",
            "dku-conference-passage-v12", "dku-lakeshore-lighting-v13", "dku-conference-alex-v14",
            "dku-academic-passage-v15", "dku-alex-pacing-v16", "dku-lake-skater-v17",
            "dku-residence-markers-v18", "dku-conference-interior-v19", "dku-security-booth-v20",
            "dku-lakeshore-bridge-v21", "dku-east-marker-removed-v22", "dku-cctw-student-v23",
            "dku-cctw-patrol-v24", "dku-bicycle-marker-removed-v25", "dku-gate-markers-v26",
            "dku-west-gate-crossing-v27", "dku-undergraduate-marker-merged-v28",
            "dku-benches-removed-v29", "dku-observatory-v30", "dku-bicycles-removed-v31",
            "dku-service-employee-markers-merged-v32", "dku-tennis-courts-marker-v33", MAP_V34, MAP_V35
    );

    private final CampusWorld world;
    private final CampusGroundCache groundCache;
    private BufferedImage miniMapBase;
    private record MiniMapKey(CampusDepthMode mode, String courtyards, double sx, double sy) {}
    private MiniMapKey miniMapKey;
    private CampusFrameEvent frameTrace;
    private long lastProfilePaint, profileTick;
    private final CampusContent content;
    private final DeveloperAccess.Role role;
    private final PlayerSession session;
    private PlayableAvatar avatar;
    private final JButton developerButton = new JButton("工作台 · 编辑眼前对象");
    private final JButton signOutButton = new JButton("返回登录页 · Sign out");
    private Runnable reloadContent = () -> { };
    private Runnable returnToLogin = () -> { };
    private boolean editorOpen;
    private boolean communityOpen;
    private final Player player = new Player();

    private final Input input;
    private final ChatSidebar chatSidebar;
    private final BackgroundMusic music;
    private final JButton newGameButton = new JButton("New Game");
    private final JButton musicButton = new JButton("Music: On");
    private final JButton creditsButton = new JButton("Credits");
    private final JButton announcementButton = new JButton("公告 · Announcements");
    private final JButton resourcesButton = new JButton("校园资源 · Resources");
    private final JButton studySpacesButton = new JButton("自习空间 · Study Spaces");
    private final JButton communityButton = new JButton("日历与论坛");
    private final JButton orbitButton = new JButton("进入星球讨论区");
    private final CampusCommunityService community;
    private final ResourcePanel resourcesPanel;
    private final StudySpacesPanel studySpaces;
    private Runnable studyMapBack;
    private Runnable studySpacesBack;
    private final AnnouncementPanel announcementPanel;
    private final CreditsPanel creditsPanel;
    private final PlaceInfoPanel placeInfoPanel;
    private final JButton petCatButton = new JButton("Pet");
    private final JButton leaveCatButton = new JButton("Leave");

    private final Timer timer;
    private final Timer wheelCommitTimer = new Timer(WHEEL_IDLE_MILLIS, event -> commitWheelZoom());
    private final BufferedImage mapImage;
    private final java.util.EnumMap<CampusDepthMode,BufferedImage> mapForeground =
            new java.util.EnumMap<>(CampusDepthMode.class);

    private Runnable fullscreenAction = () -> {
    };

    private long previousNanos;

    private double time;
    private double saveClock;
    private double statisticsClock;

    private double exploredPercent;

    private double zoom = 1.0;
    private double targetZoom = 1.0;
    private double pendingWheelRotation;

    private boolean mapOpen;
    private boolean mapRouteStudy;
    private CampusWorld.Place hoveredMapPlace;
    private String mapTravelMessage;
    private boolean chatOpen;
    private boolean night;
    private final ObliqueTiles.ViewCache campusTiles = new ObliqueTiles.ViewCache();
    private boolean neutralLight = Boolean.getBoolean("dku.neutralLight");
    private boolean debug;
    private final MapCalibrationTool calibration = new MapCalibrationTool();
    private boolean help;
    private boolean photoMode;
    private boolean musicErrorShown;
    private boolean musicRequested;

    private String toast = "";
    private double toastTime;
    private String revealedStamp = "";
    private long stampRevealedAt;

    // Place information opened with Q.
    private CampusWorld.Place dialog;
    private CampusCat catInteraction;
    private final List<AutomaticDoors.Doorway> outsideDoors;
    private final AutomaticDoors automaticDoors;
    private BuildingInterior interior;

    private final Path savePath;
    private boolean futureMapSave;
    private final CampusCompanion companion;
    private IndoorActivities.Spot seated;
    private Runnable resourceReturn;
    private Runnable placeReturn;

    public GamePanel() {
        this(new BackgroundMusic());
    }

    GamePanel(BackgroundMusic music) {
        this(music, PlayerSession.legacy(DeveloperAccess.Role.VISITOR), true);
    }

    GamePanel(DeveloperAccess.Role role, boolean showAnnouncement) {
        this(PlayerSession.legacy(role), showAnnouncement);
    }

    GamePanel(PlayerSession session, boolean showAnnouncement) {
        this(new BackgroundMusic(), session, showAnnouncement);
    }

    private GamePanel(BackgroundMusic music, PlayerSession session, boolean showAnnouncement) {
        this.music = music;
        this.session = session;
        role = session.role();
        avatar = session.profile() == null ? null : PlayableAvatar.find(session.profile().avatar());
        CampusTheme.plant(this, BotanicalArt.Plant.GARDEN);
        content = CampusContent.load();
        world = new CampusWorld();
        groundCache = new CampusGroundCache(world);
        outsideDoors = world.doors.stream().map(AutomaticDoors.Doorway::outside).toList();
        automaticDoors = new AutomaticDoors(outsideDoors);
        world.applyContent(OnlineCampus.applyPublishedActors(content,OnlineCampus.content()));
        setupPlayer();
        savePath = session.map();
        community = session.community();
        setFocusable(true);
        // Let the game canvas receive Tab instead of using it to transfer focus.
        setFocusTraversalKeysEnabled(false);
        setDoubleBuffered(true);
        setBackground(new Color(30, 42, 48));
        setPreferredSize(new Dimension(1500, 950));

        /*
         * Position the chat sidebar on the left using absolute layout.
         * Outdoor camera framing uses the clear space beside the sidebar.
         */
        setLayout(null);

        input = new Input(this);

        chatSidebar = new ChatSidebar(
                world.npcs,
                this::closeChat,
                input::clear
        );

        chatSidebar.setPlayerName(player.name());
        chatSidebar.setVisible(false);
        add(chatSidebar);

        newGameButton.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        newGameButton.setForeground(new Color(53, 83, 84));
        newGameButton.setBackground(new Color(243, 238, 218));
        newGameButton.setOpaque(true);
        newGameButton.setFocusPainted(false);
        newGameButton.setFocusable(false);
        newGameButton.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(173, 188, 172)),
                BorderFactory.createEmptyBorder(6, 12, 6, 12)));
        newGameButton.setToolTipText("Start a new game and reset saved progress");
        newGameButton.addActionListener(e -> requestNewGame());
        add(newGameButton);

        musicButton.setFont(newGameButton.getFont());
        musicButton.setForeground(newGameButton.getForeground());
        musicButton.setBackground(newGameButton.getBackground());
        musicButton.setOpaque(true);
        musicButton.setFocusPainted(false);
        musicButton.setFocusable(false);
        musicButton.setBorder(newGameButton.getBorder());
        musicButton.setToolTipText("Toggle background music (B)");
        musicButton.addActionListener(e -> toggleMusic());
        add(musicButton);

        creditsButton.setFont(newGameButton.getFont());
        creditsButton.setForeground(newGameButton.getForeground());
        creditsButton.setBackground(newGameButton.getBackground());
        creditsButton.setOpaque(true);
        creditsButton.setFocusPainted(false);
        creditsButton.setFocusable(false);
        creditsButton.setBorder(newGameButton.getBorder());
        creditsButton.setToolTipText("View game authors, campus sources, music credits and licenses");
        creditsButton.addActionListener(event -> openCredits());
        add(creditsButton);

        announcementButton.setFont(newGameButton.getFont());
        announcementButton.setForeground(newGameButton.getForeground());
        announcementButton.setBackground(new Color(221, 233, 221));
        announcementButton.setOpaque(true);
        announcementButton.setFocusPainted(false);
        announcementButton.setFocusable(false);
        announcementButton.setBorder(newGameButton.getBorder());
        announcementButton.setToolTipText("Open campus announcements");
        announcementButton.addActionListener(event -> openAnnouncements());
        add(announcementButton);

        resourcesButton.setFont(newGameButton.getFont());
        resourcesButton.setForeground(newGameButton.getForeground());
        resourcesButton.setBackground(new Color(234, 238, 218));
        resourcesButton.setOpaque(true);
        resourcesButton.setFocusPainted(false);
        resourcesButton.setFocusable(false);
        resourcesButton.setBorder(newGameButton.getBorder());
        resourcesButton.setToolTipText("Search campus services and official resources (R)");
        resourcesButton.addActionListener(event -> openResources("","",""));
        add(resourcesButton);

        configureSessionButton(communityButton, this::openCommunity);
        communityButton.setName("campus-community");
        communityButton.setToolTipText("查看日程和本地论坛");
        configureSessionButton(studySpacesButton, this::openStudyShortcut);
        studySpacesButton.setName("campus-study-spaces");
        configureSessionButton(orbitButton, () -> {
            if (companionHud() && !editorOpen && !communityOpen) openOrbitSpace();
        });
        orbitButton.setName("campus-orbit-space");
        orbitButton.setToolTipText("在系统浏览器中打开星球讨论区");

        creditsPanel = new CreditsPanel(this::closeCredits);
        creditsPanel.setVisible(false);
        add(creditsPanel);
        setComponentZOrder(creditsPanel, 0);

        placeInfoPanel = new PlaceInfoPanel(this::closePlaceDialog);
        placeInfoPanel.setVisible(false);
        add(placeInfoPanel);
        setComponentZOrder(placeInfoPanel, 1);

        announcementPanel = new AnnouncementPanel(this::closeAnnouncements);
        announcementPanel.updateNotice(content.title(), content.body());
        showPublishedNotice(OnlineCampus.content());
        announcementPanel.setVisible(false);
        add(announcementPanel);
        setComponentZOrder(announcementPanel, 0);

        resourcesPanel = new ResourcePanel(this::closeResources);
        add(resourcesPanel);
        setComponentZOrder(resourcesPanel,1);
        placeInfoPanel.setResourceAction(place -> openResources(place.name,"",place.displayTitle));
        placeInfoPanel.setAskAction(place -> openDiscussion(informationTarget(place)));
        chatSidebar.setResourceAction(npc -> openResources("",npc.id,npc.name));

        configureCatButton(petCatButton, this::petNearbyCat);
        configureCatButton(leaveCatButton, this::closeCatInteraction);
        configureSessionButton(developerButton, this::openDeveloperEditor);
        configureSessionButton(signOutButton, () -> { if (role == DeveloperAccess.Role.DEVELOPER) returnToLogin.run(); });
        developerButton.setName("developer-editor");
        signOutButton.setName("developer-sign-out");
        updateCampusControls();


        wheelCommitTimer.setRepeats(false);
        addMouseWheelListener(e -> {
            if (interior != null || announcementPanel.isVisible() || resourcesPanel.isVisible() || creditsPanel.isVisible() || mapOpen || chatOpen || dialog != null || catInteraction != null) {
                return;
            }
            double rotation = e.getPreciseWheelRotation();
            if (!Double.isFinite(rotation) || rotation == 0) return;
            pendingWheelRotation += rotation;
            if (Math.abs(rotation) >= 1 && rotation == Math.rint(rotation)) {
                wheelCommitTimer.stop();
                commitWheelZoom();
            } else {
                wheelCommitTimer.restart();
            }
        });

        MouseAdapter mapMouse = new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                if (event.getButton() == MouseEvent.BUTTON1 && canUseMap()) {
                    if (orbitMapHit(event.getX(), event.getY())) {
                        companion.beginAndReturn(companion.targets.get(CampusTargets.SPACE));
                    } else companion.mapClick(companionMapPlaceAt(event.getX(), event.getY()));
                }
            }

            @Override
            public void mouseMoved(MouseEvent event) {
                boolean orbit = canUseMap() && orbitMapHit(event.getX(), event.getY());
                CampusWorld.Place place = canUseMap() && !orbit ? companionMapPlaceAt(event.getX(), event.getY()) : null;
                setCursor(Cursor.getPredefinedCursor(orbit || place != null ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
                if (hoveredMapPlace != place) {
                    hoveredMapPlace = place;
                    repaint();
                }
            }

            @Override
            public void mouseExited(MouseEvent event) {
                clearMapHover();
            }
        };
        addMouseListener(mapMouse);
        addMouseMotionListener(mapMouse);

        mapImage = createMapImage(false,CampusDepthMode.FLAT);
        // Build the small shared map rasters with the scene. F8 can then switch the
        // minimap and full map together without rasterizing the entire campus on a keypress.
        for (CampusDepthMode mode : CampusDepthMode.values()) {
            if (mode == mode.mapProjection()) {
                mapForeground.put(mode, createMapImage(true, mode));
            }
        }
        placeInfoPanel.setLocationIllustration(this::locationIllustration);

        companion = new CampusCompanion(this, world, content, session);
        chatSidebar.setAskAction(npc -> openDiscussion(companion.targets.person(npc)));
        developerButton.setToolTipText("编辑眼前对象 · 靠近人物后打开，可直接修改该人物");
        studySpaces = new StudySpacesPanel(uri -> resourcesPanel.openLink(uri, this),
                space -> companion.recordStudyReservation(space), this::openStudyMap);
        resourcesPanel.setStudySpacesAction(() -> {
            resourcesPanel.setVisible(false);
            showStudySpaces(() -> {
                companion.closeView();
                resourcesPanel.setVisible(true);
                resourcesPanel.focusSearch();
                companion.updateControls();
                repaint();
            });
        });
        for (var component : List.of(companion.view, companion.mapSearch, companion.tasksButton,
                companion.diaryButton, companion.tracker, companion.routeCard, companion.postcard)) add(component);
        setComponentZOrder(companion.view, 0);
        resourcesPanel.companionActions(companion::guideResource, entry -> companion.favorite(companion.targets.get("resource:"+entry.id())),
                entry -> companion.isFavorite("resource:"+entry.id()), entry -> !companion.targets.locations(entry).isEmpty(),
                companion::resourceViewed, entry -> companion.addPlan(companion.targets.get("resource:"+entry.id())));
        chatSidebar.companionActions(companion::topic, companion::speak, companion::ordinaryTopic,
                npc -> companion.beginAndReturn(companion.targets.person(npc)), npc -> companion.targets.person(npc)!=null);
        placeInfoPanel.companionActions(this::informationNavigate, this::informationFavorite, this::informationReadClub,
                place -> companion.addPlan(informationTarget(place)),
                place -> { var target = informationTarget(place); return target != null && companion.isFavorite(target.id()); });
        loadGame();
        chatSidebar.setPlayerDesign(player.design());
        orbitPortal.settleAt(player.x, player.y);
        music.setNight(night);
        updateMusicButton();

        // Reveal at least the area around the player on first entry.
        world.discover(player.x, player.y);
        exploredPercent = world.exploredPercent();

        timer = new Timer(16, e -> tick());
        timer.setCoalesce(true);
        if (showAnnouncement) openAnnouncements();
        companion.restore();
        updateCampusControls();
        installNavigationTheme();
    }

    private JournalHud journalHud;
    private boolean externalHud;
    private String interaction = "";
    private boolean movingNow;
    boolean journalAvailable() {
        return companionHud() && !editorOpen && !communityOpen && interior==null;
    }
    void externalHud(boolean on) { externalHud=on; refreshJournal(); }
    int journalState() {
        if (!journalAvailable() || journalHud.opened()) return 0;
        return 1 | (night?2:0) | (interaction.isEmpty()?0:4) | (JournalHud.english?8:0)
                | (movingNow?16:0) | (companion.journal.reduceMotion?32:0);
    }
    void journalAction(int id) {
        if (id>=1 && id<=8 && journalAvailable() && !journalHud.opened()) journalHud.activate(id);
    }
    void refreshJournal() {
        if(journalHud==null)return;
        boolean active=journalAvailable();
        var near=active && !journalHud.opened()?nearestInteraction():null;
        interaction=near==null?"":near.hint();
        int width=miniWidth();
        boolean en=JournalHud.english;
        String name=role==DeveloperAccess.Role.PLAYER?localNickname():
                companionDeveloper()?(en?"Developer":"开发者"):(en?"Guest · local only":"访客 · 仅本机");
        String place=player.y>CampusWorld.HEIGHT*.86?(en?"South Gate":"南门"):
                (en?"Campus":"校园")+"  ·  "+world.discoveredCount()+" / "+world.places.size();
        journalHud.sync(active,externalHud,night,movingNow,name,place,interaction,
                new java.awt.Rectangle(getWidth()-width-MINIMAP_MARGIN,MINIMAP_MARGIN,width,miniMapHeight()));
    }

    private void installNavigationTheme() {
        var controls = new JButton[]{announcementButton, resourcesButton, studySpacesButton, communityButton, musicButton, creditsButton,
                newGameButton, developerButton, signOutButton, companion.tasksButton, companion.diaryButton, orbitButton};
        // Keep one source of truth for permissions, listeners and existing automation IDs.
        var commands=new javax.swing.JPanel();
        commands.setVisible(false);
        for(var button:controls)commands.add(button);
        add(commands);
        journalHud=new JournalHud(this,companionDeveloper(),id->{
            switch(id) {
                case 2 -> { setMapOpen(true);clearMapHover();mapTravelMessage=null; }
                case 8 -> { var target=nearestInteraction(); if(target!=null)target.open().run(); }
                case 20 -> companion.showDiary(3);
                case 24 -> companion.showDiary(2);
                default -> {
                    int index=switch(id){
                        case 7->0;case 9->1;case 10->2;case 11->3;case 12->4;case 13->5;
                        case 14->6;case 15->7;case 16->8;case 17->9;case 18->10;case 19->11;
                        default->-1;
                    };
                    if(index>=0&&controls[index].isVisible())controls[index].doClick(0);
                }
            }
        });
        add(journalHud,0);
        refreshJournal();
        FieldBadge[] badges = {FieldBadge.NEWS, FieldBadge.GUIDE, FieldBadge.STUDY, FieldBadge.CALENDAR,
                FieldBadge.MUSIC, FieldBadge.CREDITS, FieldBadge.RESTART, FieldBadge.TOOLS,
                FieldBadge.EXIT, FieldBadge.TASKS, FieldBadge.JOURNAL, FieldBadge.ORBIT};
        for (int i = 0; i < controls.length; i++) badges[i].install(controls[i]);
        CampusTheme.button(petCatButton, CampusTheme.Action.PRIMARY);
        CampusTheme.button(leaveCatButton, CampusTheme.Action.SECONDARY);
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_F6, 0), "campus-navigation");
        getActionMap().put("campus-navigation", new javax.swing.AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent event) {
                if (!companionHud()) return;
                if (!isFocusOwner()) requestFocusInWindow();
                else journalHud.focusFirst();
            }
        });
    }

    // =========================================================
    // Main window interface
    // =========================================================

    public void setFullscreenAction(Runnable action) {
        fullscreenAction = action == null ? () -> {
        } : action;
    }

    TileLoadQueue.Metrics tileMetrics() { return campusTiles.metrics(); }

    public void clearInput() {
        input.clear();
    }

    public void start() {
        OnlineCampus.refresh(this::showPublishedNotice);
        previousNanos = System.nanoTime();
        timer.start();
        if (!announcementPanel.isVisible() && !resourcesPanel.isVisible()) chatSidebar.resumeMessages();
        if (announcementPanel.isVisible()) {
            javax.swing.SwingUtilities.invokeLater(announcementPanel::focusCloseButton);
        }
        music.setNight(night);
        musicErrorShown = false;
        if (musicRequested && !music.isMuted()) music.start();
    }

    private void showPublishedNotice(java.util.Properties published) {
        announcementPanel.updateNotice(published.getProperty("announcement.title",content.title()),
                published.getProperty("announcement.body",content.body()));
    }

    public void stop() {
        timer.stop();
        wheelCommitTimer.stop();
        pendingWheelRotation = 0;
        groundCache.pause();
        campusTiles.close();
        chatSidebar.pauseMessages();
        input.clear();
        music.stop();
        companion.stop();
    }

    private void toggleMusic() {
        boolean enabled = musicRequested && !music.isMuted();
        musicRequested = true;
        music.setMuted(enabled);
        if (!music.isMuted() && timer.isRunning()) {
            musicErrorShown = false;
            music.start();
        }
        updateMusicButton();
        showToast(music.isMuted() ? "Music muted" : "Music enabled", 2.5);
        requestFocusInWindow();
    }

    private void commitWheelZoom() {
        double rotation = pendingWheelRotation;
        pendingWheelRotation = 0;
        if (Math.abs(rotation) < .15) return;

        int steps = Math.min(MAX_WHEEL_STEPS, Math.max(1, (int) Math.round(Math.abs(rotation))));
        int currentStep = (int) Math.round(Math.log(targetZoom) / Math.log(ZOOM_STEP));
        int direction = rotation < 0 ? 1 : -1;
        targetZoom = Math.max(MIN_ZOOM,
                Math.min(MAX_ZOOM, Math.pow(ZOOM_STEP, currentStep + direction * steps)));
    }

    private void updateMusicButton() {
        musicButton.setText(!musicRequested || music.isMuted() ? "Music: Off"
                : music.failureMessage() == null ? "Music: On" : "Music: --");
        musicButton.setToolTipText(music.failureMessage() == null
                ? "Toggle background music (B)" : "Toggle music off and on to retry (B)");
    }

    private void openAnnouncements() {
        input.clear();
        clearMapHover();
        chatSidebar.pauseMessages();
        chatSidebar.setVisible(false);
        announcementPanel.showAnnouncement();
        if (companion != null) companion.updateControls();
        announcementPanel.focusCloseButton();
        revalidate();
        repaint();
    }

    private void openResources(String place,String npc,String context) {
        input.clear(); clearMapHover();
        chatSidebar.pauseMessages(); chatSidebar.setVisible(false);
        resourcesPanel.showResources(place,npc,context);
        companion.updateControls();
        revalidate(); repaint();
    }

    private void closeResources() {
        resourcesPanel.setVisible(false); input.clear();
        companion.updateControls();
        if (resourceReturn != null) {
            var back=resourceReturn; resourceReturn=null; back.run(); return;
        }
        if(announcementPanel.isVisible()) announcementPanel.focusCloseButton();
        else if(creditsPanel.isVisible()) creditsPanel.focusCloseButton();
        else if(chatOpen) {
            chatSidebar.setVisible(true);
            if(timer.isRunning()) chatSidebar.resumeMessages();
            chatSidebar.focusOptions();
        } else if(placeInfoPanel.isVisible()) placeInfoPanel.focusCloseButton();
        else requestFocusInWindow();
        repaint();
    }

    private void closeAnnouncements() {
        announcementPanel.setVisible(false);
        input.clear();
        if (creditsPanel.isVisible()) {
            creditsPanel.focusCloseButton();
        } else if (chatOpen) {
            chatSidebar.setVisible(true);
            if (timer.isRunning()) chatSidebar.resumeMessages();
            chatSidebar.focusOptions();
        } else if (placeInfoPanel.isVisible()) {
            placeInfoPanel.focusCloseButton();
        } else {
            requestFocusInWindow();
        }
        repaint();
        companion.updateControls();
        if (timer.isRunning()) companion.afterAnnouncements();
    }

    private void openCredits() {
        input.clear();
        clearMapHover();
        chatSidebar.setVisible(false);
        creditsPanel.showCredits();
        creditsPanel.focusCloseButton();
        revalidate();
        repaint();
    }

    private void closeCredits() {
        creditsPanel.setVisible(false);
        input.clear();
        if (chatOpen) {
            chatSidebar.setVisible(true);
            chatSidebar.focusOptions();
        } else if (placeInfoPanel.isVisible()) {
            placeInfoPanel.focusCloseButton();
        } else {
            requestFocusInWindow();
        }
        repaint();
    }

    private void requestNewGame() {
        if(externalHud) {
            boolean en=JournalHud.english;
            companion.message(JournalHud.label(14),en?"Reset saved progress and chat history?":"确定重置存档与聊天记录吗？",
                    CompanionView.button(en?"Start over":"确认重置",()->{companion.closeView();startNewGame();}));
            return;
        }
        boolean wasRunning = timer.isRunning();
        timer.stop();
        chatSidebar.pauseMessages();
        input.clear();
        try {
            if (confirmNewGame()) {
                startNewGame();
            }
        } finally {
            input.clear();
            previousNanos = System.nanoTime();
            if (wasRunning) {
                timer.start();
            }
            chatSidebar.resumeMessages();
            if (creditsPanel.isVisible()) {
                creditsPanel.focusCloseButton();
            } else if (chatOpen) {
                chatSidebar.focusOptions();
            } else if (placeInfoPanel.isVisible()) {
                placeInfoPanel.focusCloseButton();
            } else {
                requestFocusInWindow();
            }
        }
    }

    protected boolean confirmNewGame() {
        return CampusDialogs.confirm(this, "New Game",
                "Start a new game?\nYour saved progress and chat history will be reset.",
                "Start New Game", BotanicalArt.Plant.SPROUT);
    }

    private void startNewGame() {
        resourcesPanel.setVisible(false);
        announcementPanel.setVisible(false);
        creditsPanel.setVisible(false);
        placeInfoPanel.closePlace();
        interior = null;
        automaticDoors.setScene(outsideDoors, null);
        seated = null;
        companion.cancelNavigation();
        world.resetNPCs();
        world.resetCats();
        setupPlayer();
        orbitPortal.settleAt(player.x, player.y);
        world.resetExploration();
        closeCatInteraction();
        chatSidebar.setVisible(false);
        chatSidebar.resetConversations();
        dialog = null;
        photoMode = false;
        setMapOpen(false);
        clearMapHover();
        mapTravelMessage = null;
        chatOpen = false;
        night = false;
        music.setNight(false);
        debug = false;
        help = false;
        zoom = 1.0;
        streetDirection = 0;
        targetZoom = 1.0;
        pendingWheelRotation = 0;
        wheelCommitTimer.stop();
        time = 0;
        saveClock = 0;
        statisticsClock = 0;
        world.discover(player.x, player.y);
        exploredPercent = world.exploredPercent();

        boolean saved = saveGame();
        showToast(saved ? "New game started."
                : "New game started. Saving failed; autosave will retry.", 6);
        revalidate();
        repaint();
    }

    @Override
    public void doLayout() {
        super.doLayout();

        if(companion!=null)companion.layout(getWidth(),getHeight());
        if(journalHud!=null){
            journalHud.setBounds(0,0,getWidth(),getHeight());
            refreshJournal();
            journalHud.doLayout();
        }
        announcementPanel.setBounds(0, 0, getWidth(), getHeight());
        resourcesPanel.setBounds(0, 0, getWidth(), getHeight());
        creditsPanel.setBounds(0, 0, getWidth(), getHeight());
        placeInfoPanel.setBounds(0, 0, getWidth(), getHeight());

        int catWidth = Math.min(440, getWidth() - 60);
        int catX = (getWidth() - catWidth) / 2;
        int catY = (getHeight() - 242) / 2;
        petCatButton.setBounds(catX + 28, catY + 174, 150, 42);
        leaveCatButton.setBounds(catX + catWidth - 178, catY + 174, 150, 42);

        if (chatSidebar == null) {
            return;
        }

        int width = Math.min(350, Math.max(280, getWidth() - 40));
        int top = 160;
        int bottomMargin = 110;

        int height = Math.max(
                220,
                getHeight() - top - bottomMargin
        );

        chatSidebar.setBounds(
                20,
                top,
                width,
                height
        );
    }

    // =========================================================
    // Game loop
    // =========================================================

    private void tick() {
        long now = System.nanoTime();

        double dt = Math.min(
                (now - previousNanos) / 1_000_000_000.0,
                0.05
        );

        previousNanos = now;

        handleActions();

        if (music.failureMessage() != null && !musicErrorShown) {
            musicErrorShown = true;
            updateMusicButton();
            showToast(music.failureMessage(), 6);
        }

        time += dt;
        saveClock += dt;
        statisticsClock += dt;

        toastTime = Math.max(0, toastTime - dt);

        double zoomResponse = 1 - Math.exp(-26 * dt);
        zoom += (targetZoom - zoom) * zoomResponse;
        if (Math.abs(targetZoom - zoom) < .0015) zoom = targetZoom;

        boolean movementPaused = journalHud.opened() || editorOpen || communityOpen || companion.hasView() || announcementPanel.isVisible()
                || resourcesPanel.isVisible() || creditsPanel.isVisible() || mapOpen || chatOpen
                || dialog != null || catInteraction != null;
        boolean outdoorCharactersPaused = movementPaused || interior != null;
        world.updateNPCs(dt, player.x, player.y, outdoorCharactersPaused);
        world.updateCats(dt, player.x, player.y, outdoorCharactersPaused);
        if (catInteraction != null) petCatButton.setEnabled(!catInteraction.isBeingPetted());

        if (!movementPaused && seated == null) {
            double oldX=player.x,oldY=player.y;
            advancePlayer(dt);
            movingNow=player.x!=oldX||player.y!=oldY;
            if (interior == null && orbitPortal.entered(player.x, player.y)) {
                openOrbitSpace();
            }
        }

        world.updateResidenceCourtyardColors(dt);

        // Exploration percentages do not need to be recalculated every frame.
        if (statisticsClock >= 0.5) {
            statisticsClock = 0;
            exploredPercent = world.exploredPercent();
        }

        if(movementPaused)movingNow=false;
        companion.tick();
        refreshJournal();

        if (saveClock >= 12) {
            saveClock = 0;
            autosaveGame();
        }

        input.endFrame();
        repaint();
        if (CampusFrameEvent.ENABLED) profileTick=System.nanoTime()-now;
    }

    private void handleActions() {
        if(journalHud.opened()){
            if(input.take(KeyEvent.VK_ESCAPE))journalHud.close();
            input.clear();
            return;
        }
        if (editorOpen || communityOpen) { input.clear(); return; }
        if (companion.hasView()) {
            if (input.take(KeyEvent.VK_ESCAPE)) companion.view.close();
            input.clear();
            return;
        }
        if (input.take(KeyEvent.VK_F11)) {
            input.clear();
            fullscreenAction.run();

            if (announcementPanel.isVisible()) {
                announcementPanel.focusCloseButton();
            } else if (resourcesPanel.isVisible()) {
                resourcesPanel.focusSearch();
            } else if (creditsPanel.isVisible()) {
                creditsPanel.focusCloseButton();
            } else if (chatOpen) {
                chatSidebar.focusOptions();
            } else if (placeInfoPanel.isVisible()) {
                placeInfoPanel.focusCloseButton();
            }
        }

        if (announcementPanel.isVisible()) {
            if (input.take(KeyEvent.VK_ESCAPE) || input.take(KeyEvent.VK_ENTER)) closeAnnouncements();
            input.clear();
            return;
        }

        if (resourcesPanel.isVisible()) {
            if(input.take(KeyEvent.VK_ESCAPE)) closeResources();
            input.clear();
            return;
        }

        if (input.take(KeyEvent.VK_B)) {
            toggleMusic();
        }

        if (creditsPanel.isVisible()) {
            if (input.take(KeyEvent.VK_ESCAPE)) {
                closeCredits();
            }
            input.clear();
            return;
        }

        /*
         * Disable game shortcuts during option-based dialogue.
         * The player stays still even if focus temporarily returns to GamePanel.
         */
        if (chatOpen) {
            if (input.take(KeyEvent.VK_ESCAPE)) {
                closeChat();
            }

            input.clear();
            return;
        }

        if (catInteraction != null) {
            if (input.take(KeyEvent.VK_ESCAPE)) {
                closeCatInteraction();
            } else if (input.take(KeyEvent.VK_ENTER)) {
                petNearbyCat();
            }
            input.clear();
            return;
        }

        if (interior != null && !mapOpen && !photoMode) {
            if (seated != null) {
                if (input.take(KeyEvent.VK_ESCAPE) || hasMovementKey()) standUp();
                return;
            }
            if (input.take(KeyEvent.VK_Q)) {
                var choices = indoorInteractions();
                if (choices.size() >= 2 && choices.get(1).distance() - choices.get(0).distance() < 1.5) {
                    var body = CompanionView.stack();
                    for (var choice : choices.subList(0, Math.min(4,choices.size()))) {
                        body.add(CompanionView.button(choice.title(), () -> { companion.closeView(); choice.action().run(); }));
                    }
                    companion.openView("选择互动对象",body,companion::closeView);
                } else if (!choices.isEmpty()) choices.get(0).action().run();
                return;
            }
        }

        if (input.take(KeyEvent.VK_R)) {
            if(dialog!=null && world.places.contains(dialog)) openResources(dialog.name,"",dialog.displayTitle);
            else openResources("","","");
            return;
        }

        if (input.take(KeyEvent.VK_F2) && !mapOpen && dialog == null) {
            photoMode = !photoMode;
            updateCampusControls();
        }

        if (input.take(KeyEvent.VK_TAB)) {
            setMapOpen(!mapOpen);
            clearMapHover();
            mapTravelMessage = null;
            if (dialog != null) closePlaceDialog();
        }

        if (input.take(KeyEvent.VK_G) && canUseMap()) {
            mapRouteStudy = !mapRouteStudy;
        }

        if (input.take(KeyEvent.VK_N)) {
            if (input.down(KeyEvent.VK_SHIFT)) {
                neutralLight = !neutralLight;
                showToast(neutralLight ? "中性日光" : "落日光照", 2.5);
            } else {
                night = !night;
                music.setNight(night);
                showToast(night ? "Night mode" : "Day mode", 2.5);
            }
        }

        if (input.take(KeyEvent.VK_H)) {
            help = !help;
        }

        if (input.take(KeyEvent.VK_F4)) toggleCompanionDebug();
        if (input.take(KeyEvent.VK_F7) && companionDeveloper()) showToast(calibration.next(), 5);
        if (input.take(KeyEvent.VK_F8) && !mapOpen && dialog == null) {
            companion.journal.depthMode = companion.journal.depthMode.next();
            if (!companion.journal.readOnly) companion.changed();
            showToast("建筑投影 · " + companion.journal.depthMode, 2.5);
        }
        if (input.take(KeyEvent.VK_F3)) {
            debug = !debug;
        }

        if (input.take(KeyEvent.VK_ESCAPE)) {
            if (dialog != null) {
                closePlaceDialog();
            } else if (mapOpen) {
                setMapOpen(false);
                clearMapHover();
                mapTravelMessage = null;
            } else if (photoMode) {
                photoMode = false;
                updateCampusControls();
            } else {
                help = !help;
            }
        }

        if (input.take(KeyEvent.VK_Q) && interior == null && !mapOpen && !photoMode && dialog == null) {
            InteractionTarget nearby = nearestInteraction();
            if (nearby != null) {
                nearby.open().run();
            } else {
                showToast("Nothing nearby to interact with. Move closer to a place, character or cat.", 2.5);
            }
        }
    }

    private void setupPlayer() {
        player.reset();
        player.setAvatar(avatar);
        if (session.profile() != null) {
            player.setName(session.profile().nickname());
            return;
        }
        var edit = content.edit(CampusContent.PLAYER_ID);
        if (edit == null) return;
        player.setName(edit.name());
        var spawn = edit.position();
        if (spawn != null && world.canPlaceActor(spawn, null)) {
            player.x = spawn.x();
            player.y = spawn.y();
        }
    }

    private BuildingInterior loadInterior(CampusDoors.Door door) {
        var room = new BuildingInterior(door, world.doors);
        room.applyContent(OnlineCampus.applyPublishedActors(content,OnlineCampus.content()));
        room.player.setName(player.name());
        room.player.setAvatar(avatar);
        return room;
    }

    PlayableAvatar avatar() { return avatar; }

    String localNickname() { return session.profile() == null ? "" : session.profile().nickname(); }

    boolean canSaveAvatar() { return !futureMapSave; }

    void changeAvatar(PlayableAvatar selected) {
        if (futureMapSave || selected == null) return;
        applyAvatar(selected);
        autosaveGame();
        repaint();
    }

    private void applyAvatar(PlayableAvatar selected) {
        avatar = selected;
        player.setAvatar(avatar);
        if (interior != null) interior.player.setAvatar(avatar);
        chatSidebar.setPlayerDesign(player.design());
    }

    void signOut() { returnToLogin.run(); }

    void setSessionActions(Runnable reload, Runnable logout) {
        reloadContent = reload;
        returnToLogin = logout;
    }

    record IndoorVisit(String door, double x, double y) { }

    IndoorVisit indoorVisit() {
        return interior == null ? null : new IndoorVisit(interior.entry.label(), interior.player.x, interior.player.y);
    }

    void restoreIndoorVisit(IndoorVisit visit) {
        if (visit == null) return;
        for (var door : world.doors) {
            if (!door.label().equals(visit.door())) continue;
            interior = loadInterior(door);
            automaticDoors.setScene(interior.doorways, null);
            if (!interior.blocked(visit.x(), visit.y(), Player.RADIUS)) {
                interior.player.x = visit.x();
                interior.player.y = visit.y();
            }
            updateCampusControls();
            doLayout();
            return;
        }
    }

    private boolean routedRendering = true;
    private boolean companionDebug;
    boolean companionDeveloper() { return role == DeveloperAccess.Role.DEVELOPER; }
    boolean toggleCompanionDebug() {
        if (!companionDeveloper()) return false;
        companionDebug = !companionDebug;
        repaint();
        return companionDebug;
    }

    BuildingInterior companionRoom() { return interior; }

    CampusTargets.Point companionPoint() {
        Player walking = interior == null ? player : interior.player;
        return new CampusTargets.Point(walking.x,walking.y);
    }

    CampusTargets.Point companionSafePoint() { return seated == null ? companionPoint() : seated.approach(); }

    boolean prepareForNavigation() {
        if(seated != null) standUp();
        return seated == null;
    }

    boolean companionNight() { return night; }
    boolean companionPhoto() { return photoMode; }
    boolean companionMap() { return mapOpen; }
    boolean companionHud() {
        return !companion.hasView() && !mapOpen && !photoMode && !chatOpen && dialog == null
                && !resourcesPanel.isVisible() && !announcementPanel.isVisible() && !creditsPanel.isVisible() && catInteraction == null;
    }

    void companionToast(String message) { showToast(message,5); }

    void companionStamp(String id) {
        revealedStamp=id;
        stampRevealedAt=System.nanoTime();
    }

    private void drawStampReveal(Graphics2D graphics) {
        if(revealedStamp.isEmpty()||photoMode||mapOpen||companion.hasView())return;
        double elapsed=(System.nanoTime()-stampRevealedAt)/1_000_000_000.0;
        if(elapsed>1.5)return;
        double entrance=companion.journal.reduceMotion ? 1 : Math.min(1,elapsed/.30);
        double size=52+14*entrance;
        var g=(Graphics2D)graphics.create();
        g.setComposite(java.awt.AlphaComposite.SrcOver.derive((float)Math.max(0,Math.min(entrance,(1.5-elapsed)*4))));
        g.translate((getWidth()-size)/2,98);
        CampusPassport.draw(g,revealedStamp,true,size);
        g.dispose();
    }

    void companionOpened() {
        clearInput();
        setComponentZOrder(companion.view,0);
        companion.updateControls();
        repaint();
    }

    void companionClosed() {
        clearInput();
        if (resourcesPanel.isVisible()) resourcesPanel.focusSearch();
        else if (chatOpen) chatSidebar.focusOptions();
        else requestFocusInWindow();
        repaint();
    }

    void leaveCompanionMenus() {
        resourceReturn=null; placeReturn=null;
        if (resourcesPanel.isVisible()) closeResources();
        if (chatOpen) closeChat();
        if (dialog != null) closePlaceDialog();
        setMapOpen(false);
        clearMapHover();
        clearInput();
    }

    void openCompanionMap() {
        setMapOpen(true);
        clearInput();
        repaint();
    }

    void showCompanionInformation(CampusTargets.Target target, Runnable back) {
        if (target.kind() == CampusTargets.Kind.RESOURCE) {
            resourceReturn=back;
            showCompanionResource(target.id());
        } else if(target.kind()==CampusTargets.Kind.CLUB) {
            world.clubRepresentatives.stream().filter(c -> ("club:"+c.profile.id()).equals(target.id())).findFirst()
                    .ifPresent(club -> { placeReturn=back; showInformation(club.information); });
        } else {
            world.places.stream().filter(p -> target.equals(companion.targets.place(p.name))).findFirst()
                    .ifPresentOrElse(p -> { placeReturn=back; showInformation(p); },
                            () -> companion.openView(target.title(),CompanionView.text("游戏场景 · "+target.scene()),back,
                                    CompanionView.button("导航至此",() -> companion.beginAndReturn(target))));
        }
    }

    void openCompanionWebsite(SchoolResources.Entry entry) { resourcesPanel.openLink(entry.website()); }

    private void openStudyShortcut() {
        if (companionHud()) showStudySpaces(companion::closeView);
    }

    private void showStudySpaces(Runnable back) {
        studySpacesBack = back;
        companion.openView("自习空间 · Study Spaces", studySpaces, back);
        javax.swing.SwingUtilities.invokeLater(studySpaces::focusSearch);
    }

    private void openStudyMap() {
        var target = companion.targets.get(CampusTargets.LIBRARY);
        if (target == null || !prepareForNavigation()) return;
        if (interior != null) {
            companion.beginAndReturn(target);
            return;
        }
        companion.closeView();
        studyMapBack = studySpacesBack;
        companion.begin(target);
        openCompanionMap();
    }

    void showCompanionResource(String id) {
        openResources("","","");
        resourcesPanel.selectEntry(CampusTargets.resource(id));
    }

    void restoreCompanionScene(String id, double x, double y) {
        for (var door : world.doors) {
            if (!CampusTargets.doorId(door).equals(id)) continue;
            restoreIndoorVisit(new IndoorVisit(door.label(),x,y));
            return;
        }
        companionToast("原室内场景已移动，已回到原来的室外位置。");
    }

    BufferedImage captureCampusWorld() {
        var result = new BufferedImage(Math.max(1,getWidth()),Math.max(1,getHeight()),BufferedImage.TYPE_INT_RGB);
        var g = result.createGraphics();
        setupGraphics(g);
        g.setColor(getBackground());
        g.fillRect(0,0,result.getWidth(),result.getHeight());
        if(interior == null) {
            routedRendering=false;
            try { drawWorld(g, false); }
            finally { routedRendering=true; }
        } else interior.draw(g,getWidth(),getHeight(),null,0,seated,false,false,automaticDoors::openness);
        g.dispose();
        return result;
    }

    String postcardPlace() {
        if (interior != null) return interior.entry.buildingLabel()+" · "+interior.roomName();
        var nearest=world.places.stream().min(Comparator.comparingDouble(p -> Point2D.distanceSq(player.x,player.y,p.x,p.y))).orElse(null);
        return nearest == null ? "DKU Campus" : nearest.displayTitle;
    }

    int companionVisited() { return world.discoveredCount(); }

    private CampusWorld.Place companionMapPlaceAt(int x, int y) {
        var discovered = mapPlaceAt(x,y);
        if (discovered != null) return discovered;
        var bounds = fullMapBounds();
        if (!bounds.contains(x,y)) return null;
        var projection = CampusProjection.map(bounds.x, bounds.y, bounds.width, bounds.height);
        var point = projection.world(x, y);
        double radius = 15 / projection.scale();
        return world.places.stream().filter(p -> point.distanceSq(p.x, p.y) < radius * radius)
                .min(Comparator.comparingDouble(p -> point.distanceSq(p.x, p.y))).orElse(null);
    }

    private CampusTargets.Target informationTarget(CampusWorld.Place place) {
        if (place.promotionalImages || !world.places.contains(place)) {
            return world.clubRepresentatives.stream().filter(c -> c.information == place)
                    .map(c -> companion.targets.get("club:"+c.profile.id())).findFirst().orElse(null);
        }
        return companion.targets.place(place.name);
    }

    private void informationNavigate(CampusWorld.Place place) { companion.beginAndReturn(informationTarget(place)); }
    private void informationFavorite(CampusWorld.Place place) { companion.favorite(informationTarget(place)); }
    private void informationReadClub(CampusWorld.Place place) {
        world.clubRepresentatives.stream().filter(c -> c.information == place).findFirst().ifPresent(c -> {
            companion.clubRead(c);
            companionToast("已阅读社团介绍");
        });
    }

    private record IndoorAction(String id, String title, double distance, Runnable action) { }

    private List<IndoorAction> indoorInteractions() {
        var choices = new ArrayList<IndoorAction>();
        if (seated != null) return choices;
        var at = companionPoint();
        NPC npc = interior.nearbyPerson();
        if (npc != null) choices.add(new IndoorAction(npc.id,"与"+npc.name+"交谈",
                at.distance(new CampusTargets.Point(npc.x,npc.y)), () -> openChat(npc)));
        for (var spot : interior.activities) {
            var target = companion.targets.get(spot.id());
            var approach = target == null ? spot.approach() : target.point();
            double distance = at.distance(approach);
            if (distance > 6 || !NavigationService.clear(at,approach,interior::blocked,Player.RADIUS)) continue;
            choices.add(new IndoorAction(spot.id(),spot.title(),distance,() -> {
                if (spot.seat() == null) companion.openFacility(spot);
                else companion.message(spot.title(),"在这里坐一会儿。按方向键或 Esc 可起身。",
                        CompanionView.button("坐下看看",() -> { companion.closeView(); sit(spot); }));
            }));
        }
        choices.sort(Comparator.comparingDouble(IndoorAction::distance).thenComparing(IndoorAction::id));
        return choices;
    }

    private boolean hasMovementKey() {
        return input.down(KeyEvent.VK_W) || input.down(KeyEvent.VK_A) || input.down(KeyEvent.VK_S) || input.down(KeyEvent.VK_D)
                || input.down(KeyEvent.VK_UP) || input.down(KeyEvent.VK_LEFT) || input.down(KeyEvent.VK_DOWN) || input.down(KeyEvent.VK_RIGHT);
    }

    private void sit(IndoorActivities.Spot spot) {
        if (interior == null || !interior.activities.contains(spot)) return;
        seated = spot;
        var at = spot.seat().position();
        interior.player.x = at.x(); interior.player.y = at.y();
        interior.player.face(spot.seat().direction().x(),spot.seat().direction().y());
        companion.quests.record(CampusQuests.EventType.SEAT_USED,spot.id());
        clearInput();
    }

    private void standUp() {
        var point = NavigationService.closest(seated.approach(),interior::blocked,6);
        if (point == null) { companionToast("附近没有安全的起身位置。"); clearInput(); return; }
        interior.player.x = point.x(); interior.player.y = point.y();
        seated = null;
        clearInput();
        companion.changed();
    }

    private static String indoorScene(BuildingInterior room) {
        var building = room.entry.building();
        String name = building.name;
        if (name.equals("Faculty Residence Quad")) {
            name += building.legacyShape.getBounds2D().getMinX() < 180 ? " · 西侧组团" : " · 北翼";
        }
        return "室内 · " + name;
    }

    private static List<CampusDoors.Door> buildingEntrances(CampusWorld layout) {
        java.util.Set<CampusWorld.Building> seen = new java.util.HashSet<>();
        return layout.doors.stream().filter(door -> seen.add(door.building())).toList();
    }

    List<CampusContent.Actor> editorActors() {
        if (role != DeveloperAccess.Role.DEVELOPER) return List.of();
        List<CampusContent.Actor> actors = new java.util.ArrayList<>();
        actors.add(new CampusContent.Actor(CampusContent.PLAYER_ID, CampusContent.OUTDOOR, Player.NAME,
                new CampusContent.Position(Player.SPAWN_X, Player.SPAWN_Y)));
        for (NPC npc : world.npcs) {
            actors.add(new CampusContent.Actor(CampusContent.npc(npc.id), CampusContent.OUTDOOR, npc.originalName(), npc.homePosition(), npc.originalGreeting));
        }
        for (var club : world.clubRepresentatives) {
            actors.add(new CampusContent.Actor(CampusContent.club(club.profile.id()), CampusContent.OUTDOOR,
                    club.profile.label(), club.homePosition(), club.profile.summary()));
        }
        for (var entry : buildingEntrances(world)) {
            var room = new BuildingInterior(entry, world.doors);
            for (NPC npc : room.people) {
                actors.add(new CampusContent.Actor(CampusContent.npc(npc.id), indoorScene(room), npc.originalName(), npc.homePosition(), npc.originalGreeting));
            }
        }
        return List.copyOf(actors);
    }

    private CampusContent.Position editorPosition(CampusContent.Actor actor) {
        if (interior == null && actor.scene().equals(CampusContent.OUTDOOR)) {
            return new CampusContent.Position(player.x, player.y);
        }
        if (interior != null && actor.scene().equals(indoorScene(interior))) {
            return new CampusContent.Position(interior.player.x, interior.player.y);
        }
        return null;
    }

    String commitCampusContent(CampusContent draft) {
        if (role != DeveloperAccess.Role.DEVELOPER) return "只有开发者账号可以保存。";
        var trial = new CampusWorld();
        List<String> blockedActors = trial.applyContent(draft);
        for (var entry : buildingEntrances(trial)) {
            var room = new BuildingInterior(entry, trial.doors);
            blockedActors.addAll(room.applyContent(draft));
        }
        var spawn = draft.edit(CampusContent.PLAYER_ID);
        if (spawn != null && spawn.position() != null && !trial.canPlaceActor(spawn.position(), null)) {
            blockedActors.add("主角出生点");
        }
        if (!blockedActors.isEmpty()) {
            return blockedActors.get(0) + "的位置被占用、超出场景或挡住入口。请调整坐标。";
        }
        try {
            if (!draft.companion().isEmpty()) CompanionConfig.validate(draft.companion(),new CampusTargets(trial,draft),true);
            draft.save();
            return null;
        } catch (IOException | SecurityException e) {
            return "保存失败。请检查本机存档目录的写入权限。";
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        }
    }

    void openOrbitSpace() {
        input.clear();
        orbitPortal.open(message -> showToast(message, 10));
    }

    private void openDiscussion(CampusTargets.Target target) {
        if (target == null) { showToast("此对象尚未绑定校园入口。可关闭卡片继续探索。", 8); return; }
        clearInput();
        orbitPortal.open(target.id(), message -> showToast(message, 8));
    }

    String nearbyEditorActor() {
        if (role != DeveloperAccess.Role.DEVELOPER) return null;
        if (interior != null) {
            var person = interior.nearbyPerson();
            return person == null ? null : CampusContent.npc(person.id);
        }
        var npc = world.nearestNPC(player.x, player.y, INTERACTION_DISTANCE);
        var club = world.nearestClubRepresentative(player.x, player.y, INTERACTION_DISTANCE);
        if (club != null && (npc == null || Point2D.distanceSq(player.x, player.y, club.x, club.y)
                < Point2D.distanceSq(player.x, player.y, npc.x, npc.y))) return CampusContent.club(club.profile.id());
        return npc == null ? null : CampusContent.npc(npc.id);
    }

    private void openCommunity() {
        if (communityOpen || editorOpen || !companionHud()) return;
        clearInput();
        if(externalHud) {
            companion.openView(JournalHud.label(11),new CampusCommunityPanel(community,companion::closeView),companion::closeView);
            return;
        }
        communityOpen = true;
        var window = new javax.swing.JDialog(javax.swing.SwingUtilities.getWindowAncestor(this),
                "DKU Online · 日历与论坛", java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        window.setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        window.setContentPane(new CampusCommunityPanel(community, window::dispose));
        window.setMinimumSize(new Dimension(872, 620));
        var area = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        window.setSize(Math.min(1230, area.width), Math.min(835, area.height));
        window.setLocationRelativeTo(this);
        window.getRootPane().registerKeyboardAction(event -> window.dispose(),
                javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
        try {
            window.setVisible(true);
        } finally {
            communityOpen = false;
            clearInput();
            requestFocusInWindow();
        }
    }

    private void openDeveloperEditor() {
        if (role != DeveloperAccess.Role.DEVELOPER || editorOpen || announcementPanel.isVisible() || chatOpen) return;
        clearInput();
        editorOpen = true;
        var window = new javax.swing.JDialog(javax.swing.SwingUtilities.getWindowAncestor(this), "DKU Online · Developer",
                java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        window.setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        var panel = new ContentEditor(content, editorActors(), this::editorPosition, this::commitCampusContent, () -> {
            window.dispose();
            reloadContent.run();
        }, window::dispose, draft -> new CompanionEditor(companion,this,draft));
        panel.onNoticePublished(() -> OnlineCampus.refresh(this::showPublishedNotice));
        panel.focusActor(nearbyEditorActor());
        panel.setClubPreview((actor, edit) -> world.clubRepresentatives.stream()
                .filter(club -> CampusContent.club(club.profile.id()).equals(actor.id())).findFirst().ifPresent(club -> {
                    if (edit != null && edit.position() != null && !world.canPlaceActor(edit.position(), club.collision)) {
                        throw new IllegalArgumentException("此站位被占用、超出场景或挡住入口。请调整坐标。");
                    }
                    var preview = new ClubRepresentative(club.profile, club.homePosition().x(), club.homePosition().y());
                    if (edit != null) preview.applyContent(edit, true);
                    var dialog = new javax.swing.JDialog(window, "学生视角 · 本机草稿", java.awt.Dialog.ModalityType.APPLICATION_MODAL);
                    dialog.setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
                    var card = new PlaceInfoPanel(dialog::dispose);
                    card.setAskAction(place -> openDiscussion(companion.targets.get(actor.id())));
                    card.showPlace(preview.information);
                    dialog.setContentPane(card);
                    dialog.setSize(window.getSize());
                    dialog.setLocationRelativeTo(window);
                    dialog.setVisible(true);
                }));
        window.setContentPane(panel);
        window.setMinimumSize(new Dimension(780, 560));
        window.setSize(850, 640);
        window.setLocationRelativeTo(this);
        try { window.setVisible(true); }
        finally { editorOpen = false; clearInput(); requestFocusInWindow(); }
    }

    private void configureSessionButton(JButton button, Runnable action) {
        button.setFont(newGameButton.getFont());
        button.setForeground(newGameButton.getForeground());
        button.setBackground(newGameButton.getBackground());
        button.setBorder(newGameButton.getBorder());
        button.setFocusable(false);
        button.setVisible(false);
        button.addActionListener(event -> action.run());
        add(button);
    }

    void advancePlayer(double dt) {
        boolean outside = interior == null;
        Player avatar = outside ? player : interior.player;
        Player.Collision collision = outside ? world::blocked : interior::blocked;
        double fromX = avatar.x, fromY = avatar.y;
        if(outside && pedestrianView()) {
            int turn = (input.take(KeyEvent.VK_X) ? 1 : 0) - (input.take(KeyEvent.VK_Z) ? 1 : 0);
            streetDirection = Math.floorMod(streetDirection + turn, 4);
            avatar.update(dt, input, collision);
            double dx = avatar.x - fromX, dy = avatar.y - fromY;
            if (Math.hypot(dx, dy) > .0001) {
                int horizontal = dx > 0 ? 1 : 3, vertical = dy > 0 ? 2 : 0;
                if (Math.abs(Math.abs(dx) - Math.abs(dy)) < .0001) {
                    // Keep a compatible heading on a diagonal to avoid frame-to-frame flips.
                    if (streetDirection != horizontal && streetDirection != vertical) streetDirection = horizontal;
                } else {
                    streetDirection = Math.abs(dx) > Math.abs(dy) ? horizontal : vertical;
                }
            }
        } else avatar.update(dt,input,collision);
        var crossed = automaticDoors.update(fromX, fromY, avatar.x, avatar.y, dt, collision,
                companion.journal.reduceMotion);
        if (crossed != null) {
            if (outside) enterBuilding(crossed);
            else leaveBuilding(crossed);
        }
        if (outside) {
            String discovered = world.discover(player.x, player.y);
            if (discovered != null && interior == null) showToast("Place discovered: " + discovered, 4);
        }
    }

    private void enterBuilding(CampusDoors.Door door) {
        // Keep the safe outdoor pad for legacy saves and indoor profile recovery.
        player.x = door.outsideX();
        player.y = door.outsideY();
        interior = loadInterior(door);
        toastTime = 0;
        finishDoorCrossing(door, interior.doorways);
    }

    private void leaveBuilding(CampusDoors.Door door) {
        Point2D.Double landing = door.exitLanding(world);
        if (landing == null) {
            showToast("这扇门外暂时被挡住了。", 2.5);
            return;
        }
        player.x = landing.x;
        player.y = landing.y;
        player.face(door.side().dx, door.side().dy);
        interior = null;
        finishDoorCrossing(door, outsideDoors);
    }

    private void finishDoorCrossing(CampusDoors.Door door, List<AutomaticDoors.Doorway> doorways) {
        automaticDoors.setScene(doorways, door);
        updateCampusControls();
        doLayout();
        companion.sceneChanged(door);
    }

    private record InteractionTarget(String hint, double x, double y, Color color, Runnable open) { }

    private InteractionTarget nearestInteraction() {
        if (companion != null) {
            var destination=companion.currentDestination();
            if(destination!=null && destination.kind()==CampusTargets.Kind.CLUB) {
                var club=world.clubRepresentatives.stream().filter(c -> ("club:"+c.profile.id()).equals(destination.id()))
                        .findFirst().orElse(null);
                if(club!=null && world.reachesClub(club,player.x,player.y)) {
                    return new InteractionTarget(club.label(),club.x,club.y,new Color(213,248,172),
                            () -> showInformation(club.information));
                }
            }
            for (String id : List.of(CampusTargets.TOWER,CampusTargets.LAKE)) {
                var point = companion.targets.get(id);
                if (point == null || companionPoint().distance(point.point()) > 7
                        || !NavigationService.clear(companionPoint(),point.point(),world::blocked,Player.RADIUS)) continue;
                return new InteractionTarget(point.title(),point.point().x(),point.point().y(),new Color(255,229,143),
                        () -> companion.observe(point));
            }
        }
        InteractionTarget target = null;
        double bestDistance = Double.POSITIVE_INFINITY;
        NPC npc = world.nearestNPC(player.x, player.y, INTERACTION_DISTANCE);
        if (npc != null) {
            bestDistance = Point2D.distanceSq(player.x, player.y, npc.x, npc.y);
            target = new InteractionTarget("Talk · " + npc.name, npc.x, npc.y,
                    new Color(166, 231, 255), () -> openChat(npc));
        }

        CampusCat cat = world.nearestCat(player.x, player.y, CAT_INTERACTION_DISTANCE);
        if (cat != null) {
            double distance = Point2D.distanceSq(player.x, player.y, cat.x, cat.y);
            if (distance < bestDistance) {
                bestDistance = distance;
                target = new InteractionTarget("Pet · " + cat.name, cat.x, cat.y,
                        new Color(255, 193, 210), () -> openCatInteraction(cat));
            }
        }

        ClubRepresentative representative = world.nearestClubRepresentative(player.x, player.y, INTERACTION_DISTANCE);
        if (representative != null && Point2D.distanceSq(player.x, player.y, representative.x, representative.y) < bestDistance) {
            return new InteractionTarget(representative.label(), representative.x, representative.y, new Color(213, 248, 172),
                    () -> showInformation(representative.information));
        }

        // Nearby people and cats remain easy to select when standing beside a building wall.
        CampusWorld.Place place = target == null
                ? world.nearestPlace(player.x, player.y, INTERACTION_DISTANCE) : null;
        if (place != null) {
            target = new InteractionTarget(place.name, player.x, player.y,
                    new Color(255, 229, 143), () -> openPlaceDialog(place));
        }
        return target;
    }

    private void openPlaceDialog(CampusWorld.Place place) {
        place.discovered = true;
        showInformation(place);
    }

    private void showInformation(CampusWorld.Place place) {
        dialog = place;
        input.clear();
        placeInfoPanel.showPlace(place);
        var target = informationTarget(place);
        placeInfoPanel.showDoors(target == null ? List.of() : target.doors());
        if(place.promotionalImages)world.clubRepresentatives.stream().filter(rep->rep.information==place)
                .findFirst().ifPresent(rep->placeInfoPanel.showPortrait(rep.portrait()));
        if(target!=null)OnlineCampus.activity(target.id(),text->{
            if(dialog==place)placeInfoPanel.showActivity(text);
        });
        companion.updateControls();
        placeInfoPanel.focusCloseButton();
        revalidate();
        repaint();
    }

    private void closePlaceDialog() {
        dialog = null;
        placeInfoPanel.closePlace();
        if (placeReturn != null) {
            var back=placeReturn; placeReturn=null; back.run();
        }
        companion.updateControls();
        input.clear();
        requestFocusInWindow();
        repaint();
    }

    private void configureCatButton(JButton button, Runnable action) {
        button.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
        button.setForeground(new Color(243, 230, 179));
        button.setBackground(new Color(35, 60, 72));
        button.setOpaque(true);
        button.setFocusPainted(false);
        button.setFocusable(false);
        button.setBorder(BorderFactory.createLineBorder(new Color(134, 169, 177)));
        button.addActionListener(e -> action.run());
        button.setVisible(false);
        add(button);
    }

    private void openCatInteraction(CampusCat cat) {
        input.clear();
        catInteraction = cat;
        petCatButton.setEnabled(!cat.isBeingPetted());
        petCatButton.setVisible(true);
        leaveCatButton.setVisible(true);
        requestFocusInWindow();
        revalidate();
        repaint();
    }

    private void petNearbyCat() {
        if (catInteraction != null && !catInteraction.isBeingPetted()) {
            catInteraction.pet();
            petCatButton.setEnabled(false);
            input.clear();
            repaint();
        }
    }

    private void closeCatInteraction() {
        catInteraction = null;
        petCatButton.setVisible(false);
        leaveCatButton.setVisible(false);
        input.clear();
        requestFocusInWindow();
        repaint();
    }

    // =========================================================
    // Opening and closing chat
    // =========================================================

    private void openChat(NPC npc) {
        closeCatInteraction();
        input.clear();

        closePlaceDialog();
        setMapOpen(false);
        clearMapHover();
        chatOpen = true;

        chatSidebar.setVisible(true);
        chatSidebar.openConversation(npc);
        companion.updateControls();

        revalidate();
        repaint();
    }

    private void closeChat() {

        chatOpen = false;
        input.clear();

        chatSidebar.setVisible(false);
        companion.updateControls();

        requestFocusInWindow();
        repaint();
    }

    private void showToast(String text, double seconds) {
        toast = text;
        toastTime = seconds;
    }

    // =========================================================
    // Main rendering
    // =========================================================

    @Override
    protected void paintComponent(Graphics graphics) {
        if (!CampusFrameEvent.ENABLED) {
            paintScene(graphics);
            return;
        }
        long start=System.nanoTime();
        var event=new CampusFrameEvent();
        event.tick=profileTick;
        event.indoor=interior!=null;
        event.begin();
        frameTrace=event;
        try { paintScene(graphics); }
        finally {
            frameTrace=null;
            event.after(start,lastProfilePaint,campusTiles.metrics());
            lastProfilePaint=start;
        }
    }

    private void paintScene(Graphics graphics) {
        super.paintComponent(graphics);

        Graphics2D g = (Graphics2D) graphics.create();
        setupGraphics(g);
        boolean interactive = !isPaintingForPrint();

        if (interior != null) {
            if (interactive) {
                campusTiles.idle();
                groundCache.pause();
            }
            int left = chatOpen && chatSidebar.isVisible() ? chatSidebar.getX() + chatSidebar.getWidth() : 0;
            int roomWidth = Math.max(1, getWidth() - left);
            if (left > 0) BuildingInterior.drawBackdrop(g,left,getHeight());
            Graphics2D roomView = (Graphics2D)g.create(left,0,roomWidth,getHeight());
            interior.draw(roomView, roomWidth, getHeight(), routedRendering ?
                    companion.leg(CampusTargets.sceneId(interior.entry.building())) : null,
                    companion.journal.reduceMotion ? 0 : (float)(time*1.4), seated, companionDebug,
                    true, automaticDoors::openness);
            roomView.dispose();
            if (mapOpen) drawFullMap(g);
            else if (!photoMode) {
                drawInteriorHud(g);
                if (!chatOpen && companionHud()) interior.drawMiniMap(g,getWidth()-MINIMAP_WIDTH-MINIMAP_MARGIN,
                        MINIMAP_MARGIN,MINIMAP_WIDTH,miniMapHeight(),companion.leg(CampusTargets.sceneId(interior.entry.building())));
            }
            drawStampReveal(g);
            if (toastTime > 0 && !photoMode) drawToast(g);
            g.dispose();
            return;
        }

        if (mapOpen) {
            if (interactive) {
                campusTiles.idle();
                groundCache.pause();
            }
            drawFullMap(g);
        } else {
            drawWorld(g, interactive);
            if (!photoMode) {
                long start=frameTrace==null?0:System.nanoTime();
                drawHud(g);
                if(frameTrace!=null) frameTrace.hud=System.nanoTime()-start;
            }
        }

        if (catInteraction != null) {
            drawCatDialog(g);
        }
        drawStampReveal(g);

        /*
         * ChatSidebar is a Swing child component
         * and is rendered automatically after paintComponent.
         */
        g.dispose();
    }

    private void setupGraphics(Graphics2D g) {
        g.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON
        );

        g.setRenderingHint(
                RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON
        );

        g.setRenderingHint(
                RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR
        );
    }

    CampusProjection outdoorCamera() {
        return outdoorCamera(zoom);
    }

    private CampusProjection outdoorCamera(double requestedZoom) {
        int left = chatOpen ? chatSidebar.getX() + chatSidebar.getWidth() : 0;
        int right = photoMode ? 0 : MINIMAP_MARGIN + MINIMAP_WIDTH;
        return CampusProjection.campus(player.x, player.y, requestedZoom, getWidth(), getHeight(), left, right);
    }

    private Rectangle2D cameraView(CampusProjection camera) {
        return camera.view(new Rectangle(0, 0, getWidth(), getHeight()));
    }

    private void drawWorld(Graphics2D screen, boolean interactive) {
        if(pedestrianView()) {
            if (interactive) {
                campusTiles.idle();
                groundCache.pause();
            }
            if(streetScene==null)streetScene=new StreetScene(world);
            double left=chatOpen?chatSidebar.getX()+chatSidebar.getWidth():0;
            double right=photoMode?0:Math.min(getWidth()*.18,MINIMAP_MARGIN+MINIMAP_WIDTH);
            double center=(left+getWidth()-right)/(2*Math.max(1,getWidth()));
            streetScene.draw(screen,getWidth(),getHeight(),center,zoom,streetYaw(),player,night,automaticDoors,
                    routedRendering && !photoMode ? companion.leg(CampusTargets.OUTSIDE):null);
            return;
        }
        CampusProjection camera = outdoorCamera();
        double scale = camera.scale();
        Rectangle2D view = cameraView(camera);
        Graphics2D g = (Graphics2D) screen.create();
        camera.apply(g);
        double sceneTime = companion.journal.reduceMotion ? 0 : time;

        g.clip(new Rectangle2D.Double(
                0,
                0,
                CampusWorld.WIDTH,
                CampusWorld.HEIGHT
        ));

        Point2D focus = new Point2D.Double(player.x, player.y);
        CampusDepthMode projection = companion.journal.depthMode.mapProjection();
        boolean sunset = projection == CampusDepthMode.OBLIQUE && !night && !neutralLight;
        long mark=frameTrace==null?0:System.nanoTime();
        if(frameTrace!=null) frameTrace.sunset=sunset;
        boolean cachedGround = false;
        if (interactive) {
            if (projection == CampusDepthMode.OBLIQUE) {
                var target = zoom == targetZoom ? camera : outdoorCamera(targetZoom);
                cachedGround = groundCache.draw(screen, camera, target, view, getWidth(), getHeight(), sceneTime, sunset);
            } else {
                groundCache.pause();
            }
        }
        if (!cachedGround) world.drawTerrain(g, view, sceneTime, focus, scale, sunset);
        world.drawResidenceCourtyardColors(g, view);
        if(frameTrace!=null) { frameTrace.terrain=System.nanoTime()-mark; mark=System.nanoTime(); }
        if (sunset) {
            CampusSunset.castBuildings(g, view);
            if(frameTrace!=null) { frameTrace.staticShadows=System.nanoTime()-mark; mark=System.nanoTime(); }
            world.drawWalkShadows(g, view, player);
        }
        world.drawTreeShadows(g, view, sceneTime, sunset);
        if(frameTrace!=null) { frameTrace.dynamicShadows=System.nanoTime()-mark; mark=System.nanoTime(); }
        if (interactive && projection == CampusDepthMode.OBLIQUE && !night) {
            try (var tileFrame = campusTiles.begin(view)) {
                world.drawBuildings(g, view, focus, scale, false, projection, night, sunset);
            }
        } else {
            if (interactive) campusTiles.idle();
            world.drawBuildings(g, view, focus, scale, false, projection, night, sunset);
        }
        if(frameTrace!=null) { frameTrace.buildings=System.nanoTime()-mark; mark=System.nanoTime(); }
        world.drawFacilities(g, view, sceneTime, scale, projection, sunset);
        if(frameTrace!=null) frameTrace.facilities=System.nanoTime()-mark;
        for (CampusDoors.Door door : world.doors) {
            if (!view.intersects(door.x()-16,door.y()-9,32,16)) continue;
            if (projection == CampusDepthMode.OBLIQUE && door.side()==CampusDoors.Side.SOUTH) {
                door.drawSouthEntrance(g,automaticDoors.openness(door));
                if(LibraryCanopy.at(door)) LibraryCanopy.draw(g,door);
            } else door.draw(g,false,automaticDoors.openness(door));
        }

        if (routedRendering && (!photoMode || companionDebug)) {
            companion.drawPath(g,CampusTargets.OUTSIDE,.54,(float)(sceneTime*1.4));
            for (String id : List.of(CampusTargets.TOWER,CampusTargets.LAKE)) {
                var location = companion.targets.get(id);
                if (location == null) continue;
                var point = location.point();
                if (!view.contains(point.x(),point.y())) continue;
                g.setColor(new Color(40,105,98,190));
                g.draw(new Ellipse2D.Double(point.x()-2.5,point.y()-2.5,5,5));
            }
        }
        orbitPortal.draw(g, view, sceneTime, night);
        if(frameTrace!=null) mark=System.nanoTime();
        world.drawCharacters(g, view, player, sceneTime);
        if(frameTrace!=null) frameTrace.actors=System.nanoTime()-mark;
        if (night) world.drawNight(g, view, sceneTime);
        if (companionDeveloper()) calibration.draw(g,world,view);
        if (routedRendering && !Player.NAME.equals(player.name())) player.drawName(g);

        if (companionDebug && routedRendering) {
            int minX=(int)Math.floor(view.getMinX()/4)*4, minY=(int)Math.floor(view.getMinY()/4)*4;
            g.setColor(new Color(49,163,154,116));
            for (int yy=minY; yy<view.getMaxY(); yy+=4) {
                for(int xx=minX; xx<view.getMaxX(); xx+=4) g.fill(new Ellipse2D.Double(xx-.12,yy-.12,.24,.24));
            }
            g.setColor(new Color(249,203,103));
            for(var door:world.doors) {
                if(!view.contains(door.outsideX(),door.outsideY())) continue;
                g.draw(new java.awt.geom.Line2D.Double(door.x(),door.y(),door.outsideX(),door.outsideY()));
                g.fill(new Ellipse2D.Double(door.outsideX()-.7,door.outsideY()-.7,1.4,1.4));
            }
        }
        if ((debug || companionDebug) && routedRendering) {
            world.drawCollision(g, view);

            g.setStroke(new BasicStroke(.28f));
            g.setColor(new Color(225,172,90));
            g.draw(OrbitPortal.threshold());
            for (var door : outsideDoors) {
                if (view.contains(door.door().x(), door.door().y())) {
                    var position = door.door();
                    g.draw(new java.awt.geom.Line2D.Double(position.x() - 3 * position.side().dy,
                            position.y() + 3 * position.side().dx, position.x() + 3 * position.side().dy,
                            position.y() - 3 * position.side().dx));
                }
            }
            g.setColor(Color.CYAN);
            g.fill(new Ellipse2D.Double(player.x - .35, player.y - .35, .7, .7));

            g.draw(new Rectangle2D.Double(
                    player.x - Player.RADIUS,
                    player.y - Player.RADIUS,
                    Player.RADIUS * 2,
                    Player.RADIUS * 2
            ));
        }

        g.dispose();
    }

    // =========================================================
    // HUD
    // =========================================================

    private void drawHud(Graphics2D g) {
        long mapStart=frameTrace==null?0:System.nanoTime();
        if(journalAvailable()&&!journalHud.opened())drawMiniMap(g);
        if(frameTrace!=null) frameTrace.miniMap=System.nanoTime()-mapStart;

        if (!announcementPanel.isVisible() && !resourcesPanel.isVisible()
                && !creditsPanel.isVisible() && !mapOpen && !chatOpen && dialog == null && catInteraction == null) {
            if(!journalAvailable())drawInteractionHints(g);
            drawDoorSigns(g);
        }

        if (help && !mapOpen) {
            drawHelp(g);
        }

        if (toastTime > 0
                && !announcementPanel.isVisible()
                && !resourcesPanel.isVisible()
                && !creditsPanel.isVisible()
                && !mapOpen
                && !chatOpen
                && dialog == null
                && catInteraction == null) {
            drawToast(g);
        }

        if (debug && !mapOpen) {
            g.setFont(new Font(
                    Font.MONOSPACED,
                    Font.PLAIN,
                    13
            ));

            g.setColor(Color.WHITE);

            g.drawString(
                    String.format(
                            Locale.ROOT,
                            "Map=(%.1f, %.1f) Scale=%.2f NPC=%d",
                            player.x,
                            player.y,
                            outdoorCamera().scale(),
                            world.npcs.size()
                    ),
                    25,
                    148
            );
        }
    }

    private void drawInteractionHints(Graphics2D g) {
        InteractionTarget nearby = nearestInteraction();
        if (nearby == null) return;
        Point2D anchor = outdoorAnchor(nearby.x(),nearby.y(),3);
        if(anchor==null)return;
        int anchorX = (int) Math.round(anchor.getX());
        int anchorY = (int) Math.round(anchor.getY());
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        int width = Math.min(getWidth()-40, g.getFontMetrics().stringWidth(nearby.hint())+53);
        boolean atPlayer = nearby.x() == player.x && nearby.y() == player.y;
        int wantedX = atPlayer ? anchorX + 29 : anchorX - width / 2;
        int wantedY = atPlayer ? anchorY + 12 : anchorY - 64;
        int x = Math.max(20, Math.min(getWidth() - width - 20, wantedX));
        int y = Math.max(96, Math.min(getHeight() - 58, wantedY));
        paperPanel(g, x, y, width, 30);
        g.setColor(new Color(53, 84, 86));
        g.fillRoundRect(x+7,y+6,19,18,5,5);
        g.setColor(nearby.color());
        g.drawString("Q", x+11,y+20);
        Graphics2D label = (Graphics2D) g.create();
        label.setColor(new Color(43, 76, 82));
        label.clipRect(x+31,y,width-36,30);
        label.drawString(nearby.hint(), x+32, y+20);
        label.dispose();
    }

    private void drawDoorSigns(Graphics2D g) {
        CampusDoors.Door ready = automaticDoors.nearest();
        for (CampusDoors.Door door : world.doors) {
            if (Math.hypot(door.x() - player.x, door.y() - player.y) > 30) continue;
            Point2D threshold = outdoorAnchor(door.x(),door.y(),4.5);
            if(threshold==null)continue;
            int x = (int) Math.round(threshold.getX());
            int y = (int) Math.round(threshold.getY());
            if (x < 0 || x >= getWidth() || y < 0 || y >= getHeight()) continue;
            String text = door == ready ? door.label() + " · 走过门槛进入" : door.label();
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 15));
            int width = g.getFontMetrics().stringWidth(text) + 24;
            boolean toRight = x + width + 42 < getWidth() - 10;
            int left = toRight ? x + 42 : Math.max(10, x - width - 42);
            int top = Math.max(91, Math.min(getHeight() - 35, y - 35));
            g.setColor(new Color(72, 111, 110));
            g.drawLine(x, y + 1, toRight ? left : left + width, top + 20);
            paperPanel(g, left, top, width, 27);
            g.setColor(new Color(37, 73, 73));
            g.drawString(text, left + 12, top + 19);
        }
    }

    private void drawInteriorHud(Graphics2D g) {
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 19));
        String title = interior.entry.buildingLabel() + "  ·  " + interior.roomName();
        int width = g.getFontMetrics().stringWidth(title) + 34;
        paperPanel(g, 21, 20, width, 44);
        g.setColor(new Color(43, 76, 82));
        g.drawString(title, 38, 49);

        if (chatOpen) return;
        CampusDoors.Door exit = automaticDoors.nearest();
        var actions = indoorInteractions();
        String hint = exit == null ? "" : "走过" + exit.label() + "即可离开";
        if (!actions.isEmpty()) hint += (hint.isEmpty() ? "" : "    |    ") + "Q  ·  " + actions.get(0).title();
        if (seated != null) hint = "正在坐下  ·  WASD / 方向键 / Esc 起身";
        if (hint.isEmpty()) hint = "WASD 移动  ·  靠近人物按 Q 交谈  ·  走过门槛自动离开";
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 15));
        width = g.getFontMetrics().stringWidth(hint) + 32;
        int left = (getWidth() - width) / 2;
        int y = getHeight() - 59;
        paperPanel(g, left, y, width, 36);
        g.setColor(new Color(43, 76, 82));
        g.drawString(hint, left + 16, y + 24);
    }

    private double streetYaw() {
        return streetDirection * (Math.PI / 2);
    }

    private boolean pedestrianView(){
        return companion.journal.depthMode == CampusDepthMode.PEDESTRIAN
                && !(companionDeveloper() && (companionDebug || calibration.active()));
    }
    private Point2D outdoorAnchor(double x,double y,double z){
        return pedestrianView() && streetScene!=null ? streetScene.anchor(x,y,z) : outdoorCamera().pixel(x,y);
    }

    private static void paperPanel(Graphics2D g, int x, int y, int w, int h) {
        g.setColor(new Color(37, 54, 61, 44));
        g.fillRoundRect(x+2, y+3, w, h, CampusTheme.RADIUS, CampusTheme.RADIUS);
        CampusTheme.card(g, x, y, w, h, CampusTheme.CREAM);
    }

    private void drawHelp(Graphics2D g) {
        String primary = chatOpen ? "Choose a reply  ·  Esc close"
                : "WASD move  ·  Q interact  ·  Walk through doors  ·  Tab map  ·  R resources  ·  F2 postcard";
        String secondary = "Shift run  ·  Wheel zoom  ·  N night  ·  H hide  ·  F6 菜单焦点  ·  F8 建筑投影"+(companionDeveloper()?"  ·  F4 navigation debug":"");
        if (!chatOpen && getWidth() < 1200) {
            primary = "WASD 移动  ·  Q 互动  ·  Tab 地图  ·  R 资源";
            secondary = "Shift 跑步  ·  滚轮缩放  ·  N 昼夜  ·  H 帮助";
        }
        if(!chatOpen && pedestrianView()){
            primary="WASD 按地图方向移动  ·  镜头随行  ·  Z / X 原地转向  ·  Q 互动  ·  Tab 地图";
            secondary="Shift 跑步  ·  滚轮缩放  ·  N 昼夜  ·  F8 切换视角";
        }
        int y = getHeight() - 162;
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        int width = Math.max(g.getFontMetrics().stringWidth(primary),
                g.getFontMetrics().stringWidth(secondary)) + 28;
        paperPanel(g, 21, y, width, 46);
        g.setColor(new Color(45, 78, 82));
        g.drawString(primary, 35, y+18);
        if (!chatOpen) g.drawString(secondary, 35, y+35);
    }

    private void drawToast(Graphics2D g) {
        g.setFont(new Font(
                Font.SANS_SERIF,
                Font.BOLD,
                16
        ));

        int width = Math.min(
                getWidth() - 60,
                g.getFontMetrics().stringWidth(toast) + 40
        );

        int x = getWidth() / 2 - width / 2;

        roundedPanel(g, x, 153, width, 46, 220);

        Graphics2D text = (Graphics2D) g.create();

        text.clipRect(x + 14, 158, width - 28, 36);
        text.setColor(new Color(248, 229, 173));
        text.drawString(toast, x + 20, 183);

        text.dispose();
    }

    // =========================================================
    // Minimap and full map
    // =========================================================

    private BufferedImage locationIllustration(CampusWorld.Place place) {
        if (!world.places.contains(place)) return null;
        var chart = new BufferedImage(760, 330, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = chart.createGraphics();
        setupGraphics(g);
        double scale = 1.55;
        double width = chart.getWidth() / scale;
        double height = chart.getHeight() / scale;
        double x = Math.max(0, Math.min(place.x - width / 2, CampusWorld.WIDTH - width));
        double y = Math.max(0, Math.min(place.y - height / 2, CampusWorld.HEIGHT - height));
        var screen = g.getTransform();
        g.scale(scale, scale);
        g.translate(-x, -y);
        g.drawImage(mapImage, 0, 0, CampusWorld.WIDTH, CampusWorld.HEIGHT, null);
        world.drawResidenceCourtyardColors(g, new Rectangle2D.Double(x, y, width, height));
        g.drawImage(mapForeground(), 0, 0, CampusWorld.WIDTH, CampusWorld.HEIGHT, null);
        g.setTransform(screen);

        int markerX = (int) Math.round((place.x - x) * scale);
        int markerY = (int) Math.round((place.y - y) * scale);
        g.setColor(new Color(248, 246, 224));
        g.fillOval(markerX - 11, markerY - 11, 22, 22);
        g.setColor(new Color(21, 96, 88));
        g.fillOval(markerX - 8, markerY - 8, 16, 16);
        g.setColor(Color.WHITE);
        g.fillOval(markerX - 2, markerY - 2, 4, 4);

        int northX = chart.getWidth() - 30;
        g.setColor(new Color(248, 246, 224, 235));
        g.fillRoundRect(northX - 15, 12, 30, 44, 10, 10);
        g.setColor(new Color(21, 65, 61));
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
        g.drawString("N", northX - 4, 27);
        g.fillPolygon(new int[]{northX, northX - 6, northX + 6}, new int[]{32, 46, 46}, 3);
        g.dispose();
        return chart;
    }

    private BufferedImage mapForeground() {
        return mapForeground.get(companion.journal.depthMode.mapProjection());
    }

    private BufferedImage createMapImage(boolean foreground, CampusDepthMode mode) {
        int height = (int) Math.round(MAP_RASTER_WIDTH * CampusWorld.HEIGHT / (double) CampusWorld.WIDTH);
        BufferedImage image = new BufferedImage(MAP_RASTER_WIDTH, height,
                foreground ? BufferedImage.TYPE_INT_ARGB_PRE : BufferedImage.TYPE_USHORT_565_RGB);

        Graphics2D g = image.createGraphics();
        setupGraphics(g);
        g.scale(image.getWidth() / (double) CampusWorld.WIDTH, image.getHeight() / (double) CampusWorld.HEIGHT);

        Rectangle2D all = new Rectangle2D.Double(
                0,
                0,
                CampusWorld.WIDTH,
                CampusWorld.HEIGHT
        );

        if (foreground) {
            world.drawBuildings(g, all, null, 1, true, mode, false);
            world.drawFacilities(g, all, 0, 1, mode);
        } else {
            world.drawTerrain(g, all, 0);
        }

        g.dispose();
        return image;
    }

    private int miniWidth() { return getWidth()<768?100:getWidth()<1280?144:MINIMAP_WIDTH; }
    private int miniMapHeight() {
        return (int) Math.round(miniWidth() * CampusWorld.HEIGHT / (double) CampusWorld.WIDTH);
    }

    private void drawMiniMap(Graphics2D g) {
        int width = miniWidth();
        int height = miniMapHeight();
        int x = getWidth() - width - MINIMAP_MARGIN;
        int y = MINIMAP_MARGIN;

        paperPanel(g, x - 8, y - 8, width + 16, height + 43);

        drawMapContents(
                g,
                x,
                y,
                width,
                height,
                false
        );

        g.setColor(new Color(49, 80, 84));
        g.setFont(new Font(
                Font.SANS_SERIF,
                Font.PLAIN,
                13
        ));

        g.drawString(
                JournalHud.english?"Tab  ·  ↑ N":"Tab  ·  ↑ 北",
                x + 8,
                y + height + 23
        );
    }

    private void drawMapContents(
            Graphics2D graphics,
            int x,
            int y,
            int width,
            int height,
            boolean full
    ) {
        Graphics2D g = (Graphics2D) graphics.create();

        g.clipRect(x, y, width, height);
        CampusProjection projection = CampusProjection.map(x, y, width, height);
        double sx = projection.scale();
        Rectangle2D all = new Rectangle2D.Double(
                0,
                0,
                CampusWorld.WIDTH,
                CampusWorld.HEIGHT
        );

        if (!full && drawMiniMapBase(g, x, y, width, height, all)) {
            projection.apply(g);
        } else {
            projection.apply(g);
            drawMapBase(g, all);
        }
        world.drawFog(g, all, true);
        if (full && companionDeveloper()) calibration.draw(g,world,all);
        if (full) {
            if (mapRouteStudy) CampusMapDetails.drawRouteStudy(g, sx);
            CampusMapDetails.drawFacilities(g, sx);
            CampusPerimeter.drawMapLabels(g, sx);
        }
        drawClubMapPins(g, sx, full);
        if (!full) {
            g.setColor(new Color(69, 58, 105));
            g.fill(new Ellipse2D.Double(OrbitPortal.X - 2.5 / sx, OrbitPortal.Y - 2.5 / sx, 5 / sx, 5 / sx));
            g.setColor(new Color(248, 208, 129));
            g.fill(new Ellipse2D.Double(OrbitPortal.X - 1 / sx, OrbitPortal.Y - 1 / sx, 2 / sx, 2 / sx));
        }

        for (CampusWorld.Place place : world.places) {
            if (full || !place.discovered) {
                continue;
            }

            double radius = 7;

            g.setColor(new Color(255, 214, 100));

            g.fill(new Ellipse2D.Double(
                    place.x - radius,
                    place.y - radius,
                    radius * 2,
                    radius * 2
            ));
        }

        g.setColor(new Color(255, 255, 255, 140));
        g.setStroke(new BasicStroke((float) (1.0 / sx)));

        if (interior == null) {
            if(pedestrianView()){
                var direction=new java.awt.geom.Path2D.Double();
                direction.moveTo(player.x+42*Math.sin(streetYaw()-.60),player.y-42*Math.cos(streetYaw()-.60));
                direction.lineTo(player.x,player.y);
                direction.lineTo(player.x+42*Math.sin(streetYaw()+.60),player.y-42*Math.cos(streetYaw()+.60));
                g.draw(direction);
            }else g.draw(cameraView(outdoorCamera()));
            companion.drawPath(g,CampusTargets.OUTSIDE, (full ? 2.05 : 1.1)/sx, (float)time);
        }
        for (var favorite : companion.journal.favorites.values()) {
            var target = companion.targets.get(favorite.target());
            if (target == null || !target.scene().equals(CampusTargets.OUTSIDE) || target.point() == null) continue;
            double radius = full ? 5 / sx : 2 / sx;
            g.setColor(CompanionView.GOLD);
            g.fill(new Ellipse2D.Double(target.point().x()-radius,target.point().y()-radius,radius*2,radius*2));
        }

        if (!full && interior == null) {
            double marker = 13;
            g.setColor(new Color(10, 40, 68));
            g.fill(new Ellipse2D.Double(
                    player.x - marker * 1.4,
                    player.y - marker * 1.4,
                    marker * 2.8,
                    marker * 2.8
            ));
            g.setColor(new Color(113, 235, 255));
            g.fill(new Ellipse2D.Double(
                    player.x - marker,
                    player.y - marker,
                    marker * 2,
                    marker * 2
            ));
        }

        g.dispose();

        if (full) {
            drawFullMapPlaces(graphics, x, y, width, height);
        }
    }

    private void drawMapBase(Graphics2D ground, Rectangle2D all) {
        ground.drawImage(mapImage, 0, 0, CampusWorld.WIDTH, CampusWorld.HEIGHT, null);
        world.drawResidenceCourtyardColors(ground, all);
        ground.drawImage(mapForeground(), 0, 0, CampusWorld.WIDTH, CampusWorld.HEIGHT, null);
    }

    private boolean drawMiniMapBase(Graphics2D graphics, int x, int y, int width, int height, Rectangle2D all) {
        var device = graphics.getTransform();
        double sx = device.getScaleX(), sy = device.getScaleY();
        var origin = device.transform(new Point2D.Double(x, y), null);
        // Avoid a second resample for fractional monitor pixel positions.
        if (device.getShearX() != 0 || device.getShearY() != 0 || sx <= 0 || sy <= 0
                || sx > 4 || sy > 4 || Math.rint(origin.getX()) != origin.getX()
                || Math.rint(origin.getY()) != origin.getY()) return false;
        var key = new MiniMapKey(companion.journal.depthMode.mapProjection(),
                world.residenceCourtyardFlags(), sx, sy);
        if (!key.equals(miniMapKey)) {
            var next = new BufferedImage((int) Math.ceil(width * sx), (int) Math.ceil(height * sy),
                    BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D paint = next.createGraphics();
            paint.setRenderingHints(graphics.getRenderingHints());
            paint.scale(sx, sy);
            CampusProjection.map(0, 0, width, height).apply(paint);
            drawMapBase(paint, all);
            paint.dispose();
            miniMapBase = next;
            miniMapKey = key;
        }
        var placement = AffineTransform.getTranslateInstance(x, y);
        placement.scale(1 / sx, 1 / sy);
        graphics.drawImage(miniMapBase, placement, null);
        return true;
    }

    private void drawClubMapPins(Graphics2D graphics, double scale, boolean full) {
        Graphics2D g = (Graphics2D) graphics.create();
        double radius = (full ? 3.3 : 2) / scale;
        g.setStroke(new BasicStroke((float) (0.85 / scale)));
        for (ClubRepresentative rep : world.clubRepresentatives) {
            if (!full && Point2D.distanceSq(player.x, player.y, rep.x, rep.y) > 135 * 135) continue;
            var pin = new Ellipse2D.Double(rep.x - radius, rep.y - radius, radius * 2, radius * 2);
            g.setColor(new Color(159, 233, 135));
            g.fill(pin);
            g.setColor(new Color(32, 80, 61));
            g.draw(pin);
        }
        g.dispose();
    }

    private record MapPlaceLabel(CampusWorld.Place place, Point2D marker,
                                 List<String> lines, Rectangle2D bounds) { }

    private void setMapOpen(boolean open) {
        mapOpen = open;
        updateCampusControls();
        if (!open && studyMapBack != null) {
            var back = studyMapBack;
            studyMapBack = null;
            showStudySpaces(back);
        }
    }

    private void updateCampusControls() {
        boolean visible = interior == null && !mapOpen && !photoMode;
        announcementButton.setVisible(visible);
        resourcesButton.setVisible(visible);
        studySpacesButton.setVisible(visible);
        communityButton.setVisible(visible);
        orbitButton.setVisible(visible);
        musicButton.setVisible(visible);
        creditsButton.setVisible(visible);
        newGameButton.setVisible(visible);
        boolean editing = role == DeveloperAccess.Role.DEVELOPER && !mapOpen && !photoMode;
        developerButton.setVisible(editing);
        signOutButton.setVisible(editing);
        if (companion != null) companion.updateControls();
        refreshJournal();
    }

    private boolean canUseMap() {
        return mapOpen && interior == null && !announcementPanel.isVisible() && !resourcesPanel.isVisible() && !creditsPanel.isVisible() && !chatOpen && dialog == null && catInteraction == null;
    }

    private void clearMapHover() {
        hoveredMapPlace = null;
        setCursor(Cursor.getDefaultCursor());
        repaint();
    }

    private Rectangle fullMapBounds() {
        double scale = Math.min(Math.max(1, getWidth() - 90) / (double)CampusWorld.WIDTH,
                Math.max(1, getHeight() - 145) / (double)CampusWorld.HEIGHT);
        int width = Math.max(1, (int)(CampusWorld.WIDTH * scale));
        int height = Math.max(1, (int)(CampusWorld.HEIGHT * scale));
        return new Rectangle((getWidth() - width) / 2, 83, width, height);
    }

    private CampusWorld.Place mapPlaceAt(int screenX, int screenY) {
        Rectangle map = fullMapBounds();
        if (!map.contains(screenX, screenY)) return null;
        Graphics2D g = mapImage.createGraphics();
        List<MapPlaceLabel> labels;
        try {
            setupGraphics(g);
            labels = layoutMapLabels(g, map.width, map.height);
        } finally {
            g.dispose();
        }
        double x = screenX - map.x, y = screenY - map.y;
        for (MapPlaceLabel label : labels) {
            if (label.bounds().contains(x, y)) return label.place();
        }
        MapPlaceLabel nearest = null;
        double distance = 11 * 11;
        for (MapPlaceLabel label : labels) {
            double candidate = label.marker().distanceSq(x, y);
            if (candidate <= distance) {
                nearest = label;
                distance = candidate;
            }
        }
        return nearest == null ? null : nearest.place();
    }

    private void drawFullMapPlaces(Graphics2D graphics, int x, int y, int width, int height) {
        // Draw in screen pixels so badges and names stay readable at every window size.
        Graphics2D g = (Graphics2D) graphics.create();
        g.clipRect(x, y, width, height);
        g.translate(x, y);
        List<MapPlaceLabel> labels = layoutMapLabels(g, width, height);

        g.setStroke(new BasicStroke(1));
        g.setColor(new Color(246, 211, 120, 180));
        for (MapPlaceLabel label : labels) {
            Rectangle2D box = label.bounds();
            double endX = Math.max(box.getMinX(), Math.min(label.marker().getX(), box.getMaxX()));
            double endY = Math.max(box.getMinY(), Math.min(label.marker().getY(), box.getMaxY()));
            g.draw(new java.awt.geom.Line2D.Double(label.marker().getX(), label.marker().getY(), endX, endY));
        }

        FontMetrics metrics = g.getFontMetrics();
        for (MapPlaceLabel label : labels) {
            Rectangle2D box = label.bounds();
            boolean hovered = label.place() == hoveredMapPlace;
            g.setStroke(new BasicStroke(hovered ? 2 : 1));
            g.setColor(hovered ? new Color(41, 65, 76, 245) : new Color(14, 30, 40, 240));
            g.fill(new java.awt.geom.RoundRectangle2D.Double(box.getX(), box.getY(),
                    box.getWidth(), box.getHeight(), 8, 8));
            g.setColor(new Color(246, 211, 120, hovered ? 255 : 150));
            g.draw(new java.awt.geom.RoundRectangle2D.Double(box.getX(), box.getY(),
                    box.getWidth(), box.getHeight(), 8, 8));
            g.setColor(new Color(255, 239, 191));
            for (int line = 0; line < label.lines().size(); line++) {
                String text = label.lines().get(line);
                g.drawString(text, (float)(box.getCenterX() - metrics.stringWidth(text) / 2.0),
                        (float)(box.getY() + 5 + metrics.getAscent() + line * metrics.getHeight()));
            }
        }

        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        for (MapPlaceLabel label : labels) {
            double cx = label.marker().getX(), cy = label.marker().getY();
            g.setColor(new Color(255, 214, 100, label.place() == hoveredMapPlace ? 130 : 55));
            g.fill(new Ellipse2D.Double(cx - 11, cy - 11, 22, 22));
            g.setColor(new Color(18, 35, 44, 220));
            g.fill(new Ellipse2D.Double(cx - 9, cy - 8, 18, 18));
            Ellipse2D badge = new Ellipse2D.Double(cx - 8, cy - 8, 16, 16);
            g.setColor(new Color(255, 214, 100));
            g.fill(badge);
            g.setColor(new Color(255, 246, 220));
            g.setStroke(new BasicStroke(1.3f));
            g.draw(badge);
            g.setColor(new Color(35, 51, 60));
            g.drawString("i", (float)(cx - g.getFontMetrics().stringWidth("i") / 2.0), (float)(cy + 4.5));
        }

        // Keep the player's blue position marker above the discovered-place badges.
        var projection = CampusProjection.map(0, 0, width, height);
        Point2D worldPin = projection.pixel(OrbitPortal.X, OrbitPortal.Y);
        Point2D badge = orbitMapBadge(projection);
        g.setColor(new Color(70, 56, 98));
        g.draw(new java.awt.geom.Line2D.Double(worldPin, badge));
        g.fill(new Ellipse2D.Double(worldPin.getX() - 2, worldPin.getY() - 2, 4, 4));
        g.fill(new Ellipse2D.Double(badge.getX() - 6, badge.getY() - 6, 12, 12));
        g.setColor(new Color(248, 207, 128));
        g.draw(new Ellipse2D.Double(badge.getX() - 7, badge.getY() - 2.5, 14, 5));
        Point2D playerPin = projection.pixel(player.x, player.y);
        double playerX = playerPin.getX(), playerY = playerPin.getY();
        g.setColor(new Color(10, 40, 68));
        g.fill(new Ellipse2D.Double(playerX - 8, playerY - 8, 16, 16));
        g.setColor(new Color(113, 235, 255));
        g.fill(new Ellipse2D.Double(playerX - 5.5, playerY - 5.5, 11, 11));
        g.dispose();
    }

    private static Point2D orbitMapBadge(CampusProjection projection) {
        Point2D foot = projection.pixel(OrbitPortal.X, OrbitPortal.Y);
        // An offset badge keeps both the gate and the adjacent orbital threshold selectable.
        return new Point2D.Double(foot.getX() + 19, foot.getY() - 12);
    }

    boolean orbitMapHit(int x, int y) {
        Rectangle b = fullMapBounds();
        return b.contains(x, y) && orbitMapBadge(CampusProjection.map(b.x, b.y, b.width, b.height)).distance(x, y) <= 9;
    }

    private List<MapPlaceLabel> layoutMapLabels(Graphics2D g, int width, int height) {
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, width >= 1200 ? 11 : width >= 900 ? 10 : 8));
        FontMetrics metrics = g.getFontMetrics();
        List<CampusWorld.Place> discovered = world.places.stream().filter(place -> place.discovered)
                .toList();
        var projection = CampusProjection.map(0, 0, width, height);
        List<Rectangle2D> occupied = new ArrayList<>();
        for (CampusWorld.Place place : discovered) {
            var pin = projection.pixel(place.x, place.y);
            occupied.add(new Rectangle2D.Double(pin.x - 8, pin.y - 8, 16, 16));
        }
        Point2D badge = orbitMapBadge(projection);
        occupied.add(new Rectangle2D.Double(badge.getX() - 8, badge.getY() - 8, 16, 16));
        var playerPin = projection.pixel(player.x, player.y);
        occupied.add(new Rectangle2D.Double(playerPin.x - 9, playerPin.y - 9, 18, 18));

        List<MapPlaceLabel> labels = new ArrayList<>();
        for (CampusWorld.Place place : discovered) {
            CampusWorld.Building building = world.buildings.stream()
                    .filter(candidate -> candidate.name.equals(place.name))
                    .max(Comparator.comparingDouble(candidate -> {
                        Rectangle2D roof = candidate.shape.getBounds2D();
                        return roof.getWidth() * roof.getHeight();
                    })).orElse(null);
            // A small dome needs its map name beside the badge rather than covering the structure.
            if ("Duke Kunshan Observatory".equals(place.name)) building = null;
            // Fit names to their own building region instead of pushing them across the map.
            int maxTextWidth = building == null ? Math.min(140, Math.max(100, width / 10))
                    : (int)Math.max(62, Math.min(140,
                            building.shape.getBounds2D().getWidth() * width / CampusWorld.WIDTH * 0.9));
            List<String> lines = new ArrayList<>();
            String line = "";
            for (String word : place.name.split("\\s+")) {
                String next = line.isEmpty() ? word : line + " " + word;
                if (!line.isEmpty() && metrics.stringWidth(next) > maxTextWidth) {
                    lines.add(line);
                    line = word;
                } else {
                    line = next;
                }
            }
            lines.add(line);
            int labelWidth = lines.stream().mapToInt(metrics::stringWidth).max().orElse(0) + 12;
            int labelHeight = lines.size() * metrics.getHeight() + 8;
            Point2D marker = projection.pixel(place.x, place.y);
            Point2D anchor;
            if (building != null) {
                Rectangle2D roof = building.shape.getBounds2D();
                double anchorX = roof.getCenterX(), anchorY = roof.getCenterY();
                if ("Conference Center".equals(place.name)) {
                    anchorX = roof.getMinX() + roof.getWidth() * 0.25;
                    anchorY = roof.getMinY() + roof.getHeight() * 0.10;
                } else if ("Service Building I".equals(place.name) || "Service Building II".equals(place.name)) {
                    anchorY = roof.getMinY() + roof.getHeight() * 0.67;
                } else if ("Residence Hall".equals(place.name)) {
                    // The courtyard marker sits near the compound's center; label its northern roof.
                    anchorY = roof.getMinY() + roof.getHeight() * 0.18;
                } else if ("Academic Building".equals(place.name)) {
                    // Use the broad upper roof instead of the narrow wing beside the entrance badge.
                    anchorY = roof.getMinY() + roof.getHeight() * 0.18;
                }
                anchor = projection.pixel(anchorX, anchorY);
            } else {
                // Landmarks without a building keep their name directly above the actual marker.
                anchor = new Point2D.Double(marker.getX(), marker.getY() - 14 - labelHeight / 2.0);
            }
            Rectangle2D bounds = findMapLabelBounds(anchor, building == null ? marker : null,
                    labelWidth, labelHeight, width, height, occupied);
            labels.add(new MapPlaceLabel(place, marker, lines, bounds));
            occupied.add(bounds);
        }
        return labels;
    }

    private Rectangle2D findMapLabelBounds(Point2D anchor, Point2D landmarkMarker, int labelWidth, int labelHeight,
                                         int width, int height, List<Rectangle2D> occupied) {
        Rectangle2D best = null;
        double bestScore = Double.POSITIVE_INFINITY;
        List<Point2D> positions = new ArrayList<>();
        positions.add(anchor);
        if (landmarkMarker != null) {
            // A free landmark may use another side of its badge, keeping the gap short.
            positions.add(new Point2D.Double(landmarkMarker.getX(), landmarkMarker.getY() + 14 + labelHeight / 2.0));
            positions.add(new Point2D.Double(landmarkMarker.getX() - 14 - labelWidth / 2.0, landmarkMarker.getY()));
            positions.add(new Point2D.Double(landmarkMarker.getX() + 14 + labelWidth / 2.0, landmarkMarker.getY()));
        }
        // Only make small adjustments around the building anchor, retaining its identity and position.
        for (Point2D position : positions) {
            double cx = position.getX(), cy = position.getY();
            for (int offsetX : new int[]{0, -4, 4, -8, 8, -12, 12, -16, 16}) {
                for (int offsetY : new int[]{0, -4, 4, -8, 8, -12, 12, -16, 16}) {
                    Rectangle2D box = new Rectangle2D.Double(
                            Math.max(4, Math.min(cx - labelWidth / 2.0 + offsetX, width - labelWidth - 4)),
                            Math.max(4, Math.min(cy - labelHeight / 2.0 + offsetY, height - labelHeight - 4)), labelWidth, labelHeight);
                    double score = anchor.distanceSq(box.getCenterX(), box.getCenterY());
                    for (Rectangle2D other : occupied) {
                        double overlapX = Math.min(box.getMaxX(), other.getMaxX() + 1)
                                - Math.max(box.getMinX(), other.getMinX() - 1);
                        double overlapY = Math.min(box.getMaxY(), other.getMaxY() + 1)
                                - Math.max(box.getMinY(), other.getMinY() - 1);
                        if (overlapX > 0 && overlapY > 0) score += overlapX * overlapY * 1000;
                    }
                    if (score < bestScore) {
                        best = box;
                        bestScore = score;
                    }
                }
            }
        }
        return best;
    }

    private void drawFullMap(Graphics2D g) {
        if (interior != null) {
            CampusTheme.card(g, 18, 13, getWidth() - 36, 69, CampusTheme.SKY);
            g.setColor(CampusTheme.NAVY);
            g.setFont(new Font(Font.SANS_SERIF,Font.BOLD,24));
            g.drawString("室内地图 · "+interior.entry.buildingLabel(),35,42);
            g.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,14));
            g.drawString("青绿色虚线是当前楼层路线 · Tab / Esc 返回 · 用右上角搜索全校地点",36,65);
            return;
        }
        g.setColor(CampusTheme.CREAM);
        g.fillRect(0, 0, getWidth(), getHeight());
        BotanicalArt.draw(g, BotanicalArt.Plant.MAPLE, 12, 4, 88, 70);

        Rectangle map = fullMapBounds();
        int x = map.x, y = map.y, width = map.width, height = map.height;

        g.setFont(new Font(
                Font.SANS_SERIF,
                Font.BOLD,
                25
        ));

        g.setColor(CampusTheme.NAVY);
        g.drawString("Campus Exploration Map", x, 42);

        g.setFont(new Font(
                Font.SANS_SERIF,
                Font.PLAIN,
                14
        ));

        g.setColor(CampusTheme.QUIET);

        g.drawString(
                "点击地点步行导航 · 绿点：社团 · G：路线参考 · Tab / Esc：返回",
                x,
                65
        );

        drawMapContents(
                g,
                x,
                y,
                width,
                height,
                true
        );

        g.setColor(CampusTheme.GREEN);
        g.drawRect(x, y, width, height);
        g.setColor(CampusTheme.INK);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        String legend = "金环  南门 Space    ·    P 停车场    ·    B 自行车    ·    M 急救车位    ·    A 集合点";
        var destination = companion.currentDestination();
        if (destination != null) legend = "当前导航 · "+destination.title()+"   ｜   青绿色虚线为步行路径";
        g.drawString(mapTravelMessage == null ? legend : mapTravelMessage, x, y + height + 22);
        if (mapRouteStudy && mapTravelMessage == null) {
            g.setColor(CampusTheme.QUIET);
            g.drawString("G  模型道路边界与步道",
                    x, y + height + 41);
        }
    }

    // =========================================================
    // Cat interaction popup
    // =========================================================
    private void drawCatDialog(Graphics2D g) {
        g.setColor(new Color(0, 0, 0, 100));
        g.fillRect(0, 0, getWidth(), getHeight());
        int width = Math.min(440, getWidth() - 60);
        int height = 242;
        int x = (getWidth() - width) / 2;
        int y = (getHeight() - height) / 2;
        CampusTheme.card(g, x, y, width, height, CampusTheme.CREAM);
        BotanicalArt.draw(g, BotanicalArt.Plant.CLOVER, x+width-90, y+9, 75, 61);

        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 23));
        g.setColor(CampusTheme.NAVY);
        g.drawString(catInteraction.name + "  /  Campus cat", x + 28, y + 43);

        Graphics2D portrait = (Graphics2D) g.create();
        portrait.translate(x + 79, y + 139);
        portrait.scale(5.8, 5.8);
        portrait.translate(-catInteraction.x, -catInteraction.y);
        catInteraction.draw(portrait);
        portrait.dispose();

        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 17));
        g.setColor(CampusTheme.INK);
        drawWrappedText(g, catInteraction.isBeingPetted()
                        ? catInteraction.name + " purrs happily."
                        : "Would you like to pet " + catInteraction.name + "?",
                x + 145, y + 96, width - 173, 26);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        g.setColor(CampusTheme.QUIET);
        g.drawString("Enter: pet     Esc: leave", x + 28, y + height - 10);
    }

    private void drawWrappedText(
            Graphics2D g,
            String text,
            int x,
            int y,
            int maxWidth,
            int lineHeight
    ) {
        StringBuilder line = new StringBuilder();
        int currentY = y;

        for (String paragraph : text.split("\\n", -1)) {
            line.setLength(0);
            for (String word : paragraph.split("\\s+")) {
                String candidate = line.length() == 0
                        ? word : line + " " + word;
                if (line.length() > 0
                        && g.getFontMetrics().stringWidth(candidate) > maxWidth) {
                    g.drawString(line.toString(), x, currentY);
                    currentY += lineHeight;
                    line.setLength(0);
                }
                if (line.length() > 0) {
                    line.append(' ');
                }
                line.append(word);
            }
            g.drawString(line.toString(), x, currentY);
            currentY += lineHeight;
        }
    }

    private void roundedPanel(
            Graphics2D g,
            int x,
            int y,
            int width,
            int height,
            int alpha
    ) {
        g.setColor(new Color(20, 35, 46, alpha));
        g.fillRoundRect(x, y, width, height, 18, 18);

        g.setColor(new Color(150, 181, 193, 70));
        g.drawRoundRect(x, y, width, height, 18, 18);
    }

    // =========================================================
    // Save data
    // =========================================================

    public boolean saveGame() {
        var properties = legacySnapshot();
        companion.capture();
        return companion.store.flush(companion.journal,() -> writeLegacy(properties));
    }

    void finishSession(java.util.function.Consumer<Boolean> done) {
        timer.stop();
        wheelCommitTimer.stop();
        pendingWheelRotation = 0;
        clearInput();
        var properties = legacySnapshot();
        companion.capture();
        companion.store.finish(companion.journal, () -> writeLegacy(properties),
                saved -> javax.swing.SwingUtilities.invokeLater(() -> done.accept(saved)));
    }

    void resumeSession() { timer.start(); }

    private void autosaveGame() {
        var properties = legacySnapshot();
        companion.capture();
        companion.store.autosave(companion.journal,() -> writeLegacy(properties),
                error -> javax.swing.SwingUtilities.invokeLater(() -> companionToast(error)));
    }

    private Properties legacySnapshot() {
        Properties properties = new Properties();

        properties.setProperty("mapVersion", MAP_VERSION);
        if (avatar != null || session.profile() != null) properties.setProperty("avatar", avatar == null ? "legacy" : avatar.id);

        properties.setProperty(
                "x",
                Double.toString(player.x)
        );

        properties.setProperty(
                "y",
                Double.toString(player.y)
        );

        properties.setProperty(
                "zoom",
                Double.toString(targetZoom)
        );

        properties.setProperty(
                "night",
                Boolean.toString(night)
        );
        properties.setProperty("musicMuted", Boolean.toString(music.isMuted()));
        properties.setProperty("residenceCourtyards", world.residenceCourtyardFlags());

        StringBuilder fog = new StringBuilder(
                CampusWorld.COLS * CampusWorld.ROWS
        );

        for (int y = 0; y < CampusWorld.ROWS; y++) {
            for (int x = 0; x < CampusWorld.COLS; x++) {
                fog.append(
                        world.explored[x][y] ? '1' : '0'
                );
            }
        }

        properties.setProperty(
                "explored",
                fog.toString()
        );

        StringBuilder discovered = new StringBuilder();

        for (CampusWorld.Place place : world.places) {
            discovered.append(
                    place.discovered ? '1' : '0'
            );
        }

        properties.setProperty(
                "places",
                discovered.toString()
        );

        return properties;
    }

    private boolean writeLegacy(Properties properties) {
        if (futureMapSave) return true;
        Path temporary = null, backupDraft = null;
        try {
            Files.createDirectories(savePath.getParent());
            temporary = Files.createTempFile(savePath.getParent(),savePath.getFileName().toString(),".tmp");
            try (var output = Files.newOutputStream(temporary)) { properties.store(output,"DKU Explorer Save"); }
            if (Files.isRegularFile(savePath)) {
                try {
                    readLegacy(savePath);
                    Path backup=savePath.resolveSibling(savePath.getFileName()+".bak");
                    backupDraft=Files.createTempFile(savePath.getParent(),savePath.getFileName().toString(),".bak.tmp");
                    Files.copy(savePath,backupDraft,StandardCopyOption.REPLACE_EXISTING);
                    JournalStore.replace(backupDraft,backup);
                } catch (IllegalArgumentException e) {
                    Path damaged=Files.createTempFile(savePath.getParent(),savePath.getFileName().toString(),".damaged");
                    Files.copy(savePath,damaged,StandardCopyOption.REPLACE_EXISTING);
                }
            }
            JournalStore.replace(temporary,savePath);
            return true;
        } catch (IOException | SecurityException error) {
            System.err.println("Unable to save exploration: "+error.getMessage());
            return false;
        } finally {
            try {
                if (temporary!=null) Files.deleteIfExists(temporary);
                if (backupDraft!=null) Files.deleteIfExists(backupDraft);
            } catch (IOException ignored) { }
        }
    }

    private static Properties readLegacy(Path file) throws IOException {
        var properties=new Properties();
        try (InputStream input=Files.newInputStream(file)) { properties.load(input); }
        if (properties.isEmpty()) throw new IllegalArgumentException("Empty legacy save");
        return properties;
    }

    private void loadGame() {
        try {
            Path backup=savePath.resolveSibling(savePath.getFileName()+".bak");
            if (!Files.exists(savePath) && !Files.exists(backup)) return;
            Properties properties;
            try { properties = readLegacy(savePath); }
            catch (IOException | IllegalArgumentException e) {
                properties = readLegacy(backup);
                showToast("地图档案无法读取，已使用上一份备份。",6);
            }
            if (properties.containsKey("avatar")) applyAvatar(PlayableAvatar.find(properties.getProperty("avatar")));

            double x = readDouble(
                    properties,
                    "x",
                    player.x
            );

            double y = readDouble(
                    properties,
                    "y",
                    player.y
            );

            // A moved trunk or seat may now cover an old footpoint. Keep the rest of
            // the profile and restore the nearest clear ground before considering spawn.
            var requested = new CampusTargets.Point(x, y);
            var landing = NavigationService.closest(requested, world::blocked, 80);
            boolean restoredPosition = requested.equals(landing);
            if (landing != null) {
                player.x = landing.x();
                player.y = landing.y();
            }

            targetZoom = Math.max(
                    MIN_ZOOM,
                    Math.min(
                            MAX_ZOOM,
                            readDouble(properties, "zoom", 1.0)
                    )
            );

            zoom = targetZoom;

            night = Boolean.parseBoolean(
                    properties.getProperty("night", "false")
            );
            music.setMuted(Boolean.parseBoolean(properties.getProperty("musicMuted", "false")));

            String savedMapVersion = properties.getProperty("mapVersion", "");
            var version = java.util.regex.Pattern.compile("-v([0-9]{1,6})$").matcher(savedMapVersion);
            if (version.find() && Integer.parseInt(version.group(1)) > 36) {
                futureMapSave = true;
                showToast("地图进度来自更新版本，旧版将保留原文件。",6);
                return;
            }
            boolean sameMap = MAP_VERSION.equals(savedMapVersion);
            boolean previousMap = PREVIOUS_MAP_VERSIONS.contains(savedMapVersion);

            if (!sameMap && !previousMap) {
                showToast(
                        "Map updated. Using a safe position; exploration progress reset.",
                        6
                );
                return;
            }

            // Older saves have no courtyard color flags; approaching each courtyard reveals it.
            world.restoreResidenceCourtyardColors(properties.getProperty("residenceCourtyards", ""));

            String fog = properties.getProperty(
                    "explored",
                    ""
            );

            int savedColumns = sameMap || MAP_V35.equals(savedMapVersion) ? CampusWorld.COLS : CampusWorld.LEGACY_COLS;
            for (int row = 0; row < CampusWorld.ROWS; row++) {
                for (int col = 0; col < savedColumns; col++) {
                    int index = row * savedColumns + col;
                    if (index < fog.length()) {
                        world.explored[col][row] =
                                fog.charAt(index) == '1' && world.isInsideCampus(
                                        (col + 0.5) * CampusWorld.TILE,
                                        (row + 0.5) * CampusWorld.TILE
                                );
                    }

                }
            }

            String places = properties.getProperty(
                    "places",
                    ""
            );

            // Versions v3-v8 included the removed Waterfront Walkway at index 22.
            boolean hadWaterfrontWalkway = switch (savedMapVersion) {
                case "dku-shapes-npc-v3", "dku-names-pavilion-v4", "dku-waterfront-offset-v5",
                        "dku-campus-boundary-v6", "dku-landmark-tower-v7", "dku-delivery-lockers-v8" -> true;
                default -> false;
            };
            boolean hadWestEntrance = hadWaterfrontWalkway
                    || "dku-pavilion-courts-v9".equals(savedMapVersion)
                    || "dku-campus-places-v10".equals(savedMapVersion);
            boolean hadDuplicateFacultyMarker = switch (savedMapVersion) {
                case "dku-shapes-npc-v3", "dku-names-pavilion-v4", "dku-waterfront-offset-v5",
                        "dku-campus-boundary-v6", "dku-landmark-tower-v7", "dku-delivery-lockers-v8",
                        "dku-pavilion-courts-v9", "dku-campus-places-v10", "dku-campus-places-v11",
                        "dku-conference-passage-v12", "dku-lakeshore-lighting-v13", "dku-conference-alex-v14",
                        "dku-academic-passage-v15", "dku-alex-pacing-v16", "dku-lake-skater-v17" -> true;
                default -> false;
            };
            boolean hadEastEntrance = switch (savedMapVersion) {
                case "dku-shapes-npc-v3", "dku-names-pavilion-v4", "dku-waterfront-offset-v5",
                        "dku-campus-boundary-v6", "dku-landmark-tower-v7", "dku-delivery-lockers-v8",
                        "dku-pavilion-courts-v9", "dku-campus-places-v10", "dku-campus-places-v11",
                        "dku-conference-passage-v12", "dku-lakeshore-lighting-v13", "dku-conference-alex-v14",
                        "dku-academic-passage-v15", "dku-alex-pacing-v16", "dku-lake-skater-v17",
                        "dku-residence-markers-v18", "dku-conference-interior-v19", "dku-security-booth-v20",
                        "dku-lakeshore-bridge-v21" -> true;
                default -> false;
            };
            boolean hadBasketballCourt = sameMap || MAP_V35.equals(savedMapVersion) || MAP_V34.equals(savedMapVersion);
            boolean hadTennisCourts = hadBasketballCourt || "dku-tennis-courts-marker-v33".equals(savedMapVersion);
            boolean hadMergedBuildingMarkers = hadTennisCourts
                    || "dku-service-employee-markers-merged-v32".equals(savedMapVersion);
            boolean hadGateMarkers = hadMergedBuildingMarkers || "dku-gate-markers-v26".equals(savedMapVersion)
                    || "dku-west-gate-crossing-v27".equals(savedMapVersion)
                    || "dku-undergraduate-marker-merged-v28".equals(savedMapVersion)
                    || "dku-benches-removed-v29".equals(savedMapVersion)
                    || "dku-observatory-v30".equals(savedMapVersion)
                    || "dku-bicycles-removed-v31".equals(savedMapVersion);
            boolean hadObservatoryMarker = hadMergedBuildingMarkers || "dku-observatory-v30".equals(savedMapVersion)
                    || "dku-bicycles-removed-v31".equals(savedMapVersion);
            // Versions v3-v31 kept separate markers for both service buildings and employee courtyards.
            boolean hadSeparateBuildingMarkers = previousMap && !hadMergedBuildingMarkers;
            boolean hadSeparateCourtyardMarkers = switch (savedMapVersion) {
                case "dku-shapes-npc-v3", "dku-names-pavilion-v4", "dku-waterfront-offset-v5",
                        "dku-campus-boundary-v6", "dku-landmark-tower-v7", "dku-delivery-lockers-v8",
                        "dku-pavilion-courts-v9", "dku-campus-places-v10", "dku-campus-places-v11",
                        "dku-conference-passage-v12", "dku-lakeshore-lighting-v13", "dku-conference-alex-v14",
                        "dku-academic-passage-v15", "dku-alex-pacing-v16", "dku-lake-skater-v17",
                        "dku-residence-markers-v18", "dku-conference-interior-v19", "dku-security-booth-v20",
                        "dku-lakeshore-bridge-v21", "dku-east-marker-removed-v22", "dku-cctw-student-v23",
                        "dku-cctw-patrol-v24", "dku-bicycle-marker-removed-v25", "dku-gate-markers-v26",
                        "dku-west-gate-crossing-v27" -> true;
                default -> false;
            };
            // Ignore trailing flags for the removed Bicycle Parking and Southwest Waterfront markers.
            for (int i = 0; i < world.places.size(); i++) {
                CampusWorld.Place place = world.places.get(i);
                // Tennis Courts is new in v33; no earlier trailing flag can unlock it.
                if ((!hadTennisCourts && "Tennis Courts".equals(place.name))
                        || (!hadBasketballCourt && CampusMapDetails.BASKETBALL_NAME.equals(place.name))) {
                    place.discovered = false;
                    continue;
                }
                // Older trailing flags belong to removed markers, never to the new observatory.
                if (!hadObservatoryMarker && "Duke Kunshan Observatory".equals(place.name)) {
                    place.discovered = false;
                    continue;
                }
                // The three gates are new in v26; older trailing flags belong to removed places.
                if (!hadGateMarkers && ("South Gate".equals(place.name)
                        || "North Gate".equals(place.name) || "West Gate".equals(place.name))) {
                    place.discovered = false;
                    continue;
                }
                // Before v32 the second service and employee markers followed indices 5 and 15.
                int beforeBuildingMerge = i + (hadSeparateBuildingMarkers && i > 5 ? 1 : 0)
                        + (hadSeparateBuildingMarkers && i > 14 ? 1 : 0);
                // Before v28 the four undergraduate courtyards occupied indices 10 through 13.
                int beforeCourtyardMerge = beforeBuildingMerge
                        + (hadSeparateCourtyardMarkers && beforeBuildingMerge > 10 ? 3 : 0);
                // Versions before v22 included East Entrance after Duke Kunshan Square.
                int beforeEastRemoval = beforeCourtyardMerge
                        + (hadEastEntrance && beforeCourtyardMerge >= 23 ? 1 : 0);
                // Versions before v18 had a second Faculty Residence Quad marker at index 7.
                int previousIndex = beforeEastRemoval
                        + (hadDuplicateFacultyMarker && beforeEastRemoval >= 7 ? 1 : 0);
                // Saves before v11 included West Entrance after Duke Kunshan Square.
                int savedIndex = previousIndex + (hadWestEntrance && previousIndex >= 24 ? 1 : 0);
                if (hadWaterfrontWalkway && previousIndex >= 22) savedIndex++;
                if (savedIndex >= places.length()) {
                    break;
                }
                // Preserve earlier progress while letting relocated lake landmarks be rediscovered.
                boolean relocated = ("dku-shapes-npc-v3".equals(savedMapVersion)
                        || "dku-names-pavilion-v4".equals(savedMapVersion))
                        && "Water Pavilion".equals(place.name);
                place.discovered = !relocated && places.charAt(savedIndex) == '1';
                // Either former marker unlocks its merged service or employee marker.
                if (hadSeparateBuildingMarkers && ("Service Building".equals(place.name)
                        || "Employee Center Courtyard".equals(place.name)) && savedIndex + 1 < places.length()) {
                    place.discovered |= places.charAt(savedIndex + 1) == '1';
                }
                // Visiting any of the four former markers counts toward the merged residence marker.
                if (hadSeparateCourtyardMarkers
                        && "Undergraduate Student Residence Courtyard".equals(place.name)) {
                    for (int offset = 1; offset < 4 && savedIndex + offset < places.length(); offset++) {
                        place.discovered |= places.charAt(savedIndex + offset) == '1';
                    }
                }
                // Either former faculty marker counts as visiting the remaining marker.
                if (hadDuplicateFacultyMarker && "Faculty Residence Quad".equals(place.name) && places.length() > 7) {
                    place.discovered |= places.charAt(7) == '1';
                }
            }

            if (!restoredPosition) {
                showToast(landing == null ? "存档位置超出校园，已回到南门。" : "原脚点被占用，已移至附近可行走处。", 5);
            } else {
                showToast(previousMap
                        ? "Map updated. Exploration progress restored."
                        : "Position and exploration progress restored.", 4);
            }

        } catch (IOException
                 | IllegalArgumentException
                 | SecurityException e) {
            if (session.profile() != null) futureMapSave = true;
            System.err.println(
                    "Unable to load save: " + e.getMessage()
            );

            showToast("无法读取地图进度，原档已保留。当前使用默认位置。", 6);
        }
    }

    private double readDouble(
            Properties properties,
            String key,
            double fallback
    ) {
        try {
            double value = Double.parseDouble(
                    properties.getProperty(key, "")
            );

            return Double.isFinite(value)
                    ? value
                    : fallback;

        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}

