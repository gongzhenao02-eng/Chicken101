import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.geom.Line2D;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

final class CampusCompanion {
    final CampusTargets targets;
    final PlayerJournal journal;
    final JournalStore store;
    final CampusQuests quests;
    final NavigationService navigation;
    final CompanionView view = new CompanionView();
    final JButton mapSearch = CompanionView.button("搜索地点", this::searchMap);
    final JButton tasksButton = CompanionView.button("任务", this::showQuests);
    final JButton diaryButton = CompanionView.button("我的校园", () -> showDiary(0));
    final JPanel tracker = CompanionView.stack();
    final JPanel routeCard = CompanionView.stack();
    final JButton postcard = CompanionView.button("导出校园明信片", this::exportPostcard);

    private final GamePanel game;
    private final CampusDiary diary;
    private final JTextArea trackText = CompanionView.text("");
    private final JTextArea navText = CompanionView.text("");
    private final JButton trackNavigate = CompanionView.button("导航", this::trackDestination);
    private final JButton cancelRoute = CompanionView.button("取消", this::cancelNavigation);
    private CampusTargets.Target destination;
    private NavigationService.Route route;
    private String routeText = "";
    private boolean working;
    private boolean freshRequest;
    private long requestedAt;
    private long lastReminderCheck;
    private boolean arrived;
    private boolean collapsed;
    private final java.util.Set<String> shownStamps = new java.util.HashSet<>();

    CampusCompanion(GamePanel game, CampusWorld world, CampusContent content, Path savePath, DeveloperAccess.Role role) {
        this.game = game;
        targets = new CampusTargets(world,content);
        store = new JournalStore(savePath.resolveSibling(role == DeveloperAccess.Role.DEVELOPER
                ? "developer-companion.properties" : "companion.properties"));
        journal = store.load(role.name());
        shownStamps.addAll(journal.stamps.keySet());
        quests = new CampusQuests(journal,targets,this::changed,game::companionToast);
        navigation = new NavigationService(targets);
        if (!content.companion().isEmpty()) {
            try {
                var overrides = CompanionConfig.validate(content.companion(),targets,false);
                for (var edit : overrides.points()) {
                    var t=edit.original();
                    targets.addPoint(new CampusTargets.Target(t.id(),t.kind(),t.title(),t.scene(),edit.point(),t.keywords()));
                }
                quests.configure(overrides.quests(),overrides.stamps(),overrides.disabled());
            } catch (IllegalArgumentException ex) {
                journal.warning = "本机校园内容配置有误，已使用内置内容。";
            }
        }
        diary = new CampusDiary(this,game);

        tracker.setBorder(BorderFactory.createEmptyBorder(8,12,7,8));
        tracker.add(trackText);
        var trackButtons = CompanionView.row();
        trackButtons.add(trackNavigate);
        trackButtons.add(CompanionView.button("展开",this::showQuests));
        trackButtons.add(CompanionView.button("收起", () -> { collapsed = true; updateControls(); }));
        tracker.add(trackButtons);

        routeCard.setBorder(BorderFactory.createEmptyBorder(8,12,7,8));
        routeCard.add(navText);
        var routeActions = CompanionView.row();
        routeActions.add(cancelRoute);
        routeActions.add(CompanionView.button("重算", () -> { if (destination != null) searchRoute(); }));
        routeCard.add(routeActions);
        view.scale(journal.ui);
    }

    void restore() {
        if (!journal.door.isEmpty()) game.restoreCompanionScene(journal.door,journal.x,journal.y);
        if (!journal.warning.isEmpty()) game.companionToast(journal.warning);
        var target = targets.get(journal.destination);
        if (target != null) begin(target);
    }

    void afterAnnouncements() {
        if (journal.welcomed || journal.readOnly || !journal.role.equals("VISITOR")) return;
        journal.welcomed = true;
        changed();
        message("我的校园一天", "想用几个小任务认识校园吗？你可以随时从任务面板回来。",
                CompanionView.button("开始第一天", () -> {
                    quests.accept(quests.quest(CampusQuests.FIRST), false);
                    closeView();
                }), CompanionView.button("自由探索", this::closeView));
    }

    void closeView() {
        view.setVisible(false);
        game.companionClosed();
        updateControls();
    }

    void openView(String title, JComponent body, Runnable close, JButton... actions) {
        view.show(title,body,close,actions);
        game.companionOpened();
    }

    void message(String title, String body, JButton... actions) {
        openView(title,CompanionView.text(body),this::closeView,actions);
    }

    void changed() {
        shownStamps.retainAll(journal.stamps.keySet());
        for (String stamp : journal.stamps.keySet()) if (shownStamps.add(stamp)) game.companionStamp(stamp);
        capture();
        store.submit(journal, error -> SwingUtilities.invokeLater(() -> game.companionToast(error)));
        updateControls();
    }

    void capture() {
        journal.door = game.companionRoom() == null ? "" : CampusTargets.doorId(game.companionRoom().entry);
        var at = game.companionSafePoint();
        journal.x = at.x(); journal.y = at.y();
    }

    void stop() { navigation.close(); store.close(); }

    boolean hasView() { return view.isVisible(); }

    void layout(int w, int h, int controlX, int controlY) {
        view.setBounds(0,0,w,h);
        mapSearch.setBounds(w-232,22,200,38);
        tasksButton.setBounds(controlX,controlY,211,36);
        diaryButton.setBounds(controlX,controlY+40,211,36);
        tracker.setBounds(21,92,284,160);
        routeCard.setBounds(21,tracker.isVisible()?260:92,284,117);
        postcard.setBounds(w-255,h-60,224,36);
    }

    void updateControls() {
        if (game == null) return;
        boolean hud = game.companionHud();
        mapSearch.setVisible(game.companionMap() && !hasView());
        tasksButton.setVisible(hud);
        diaryButton.setVisible(hud);
        postcard.setVisible(game.companionPhoto() && !hasView());
        var quest = quests.quest(journal.tracking);
        var current = quest == null ? null : quests.current(quest);
        tracker.setVisible(hud && quest != null && !collapsed);
        if (quest != null) {
            int count = journal.quests.get(quest.id()) == null ? 0 : journal.quests.get(quest.id()).step();
            trackText.setText(quest.title() + "\n" + (current == null ? "已完成 " + count + "/" + quest.steps().size()
                    : (count+1) + "/" + quest.steps().size() + "  " + current.instructions() + clubCount(quest)));
            trackNavigate.setEnabled(current != null);
        }
        routeCard.setVisible(hud && destination != null);
        navText.setText(routeText);
    }

    private String clubCount(CampusQuests.Quest quest) {
        return quests.isCurrent(quest.id(),"meet-clubs") ? " · " + journal.quests.get(quest.id()).clubs.size()+"/3" : "";
    }

    void searchMap() {
        JTextField query = new JTextField();
        query.setName("campus-map-search");
        var choices = new DefaultListModel<CampusTargets.Target>();
        var results = new JList<>(choices);
        results.setName("campus-map-results");
        results.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,16));
        results.setFixedCellHeight(35);
        results.setCellRenderer((list, item, index, selected, focused) -> {
            var label = new DefaultListCellRenderer().getListCellRendererComponent(list,item,index,selected,focused);
            ((JLabel)label).setText(item.title()+"   ·   "+item.kind().label+"   ·   "+item.scene());
            return label;
        });
        JButton go = CompanionView.button("导航至此", () -> {
            var choice = results.getSelectedValue();
            if (choice != null) beginAndReturn(choice);
        });
        go.setName("navigate-map-result");
        Runnable filter = () -> {
            choices.clear();
            List<CampusTargets.Target> matching = targets.search(query.getText());
            for (var choice : matching) choices.addElement(choice);
            if (!matching.isEmpty()) results.setSelectedIndex(0);
            go.setEnabled(!matching.isEmpty());
        };
        onText(query,filter);
        query.addActionListener(e -> go.doClick());
        var body = new JPanel(new BorderLayout(0,8));
        body.setOpaque(false);
        query.setToolTipText("例如 Library、图书馆、AB、CCTE、南门");
        query.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,16));
        body.add(query,BorderLayout.NORTH);
        var pins = new JScrollPane(results);
        pins.setPreferredSize(new Dimension(660,395));
        body.add(pins,BorderLayout.CENTER);
        filter.run();
        openView("全图 · 搜索地点",body,this::closeView,go);
        SwingUtilities.invokeLater(query::requestFocusInWindow);
    }

    static void onText(JTextField field, Runnable refresh) {
        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { refresh.run(); }
            @Override public void removeUpdate(DocumentEvent e) { refresh.run(); }
            @Override public void changedUpdate(DocumentEvent e) { refresh.run(); }
        });
    }

    void mapClick(CampusWorld.Place place) {
        if (place != null) beginAndReturn(targets.place(place.name));
    }

    void beginAndReturn(CampusTargets.Target target) {
        if (target == null) return;
        closeView();
        game.leaveCompanionMenus();
        if (game.prepareForNavigation()) begin(target);
    }

    void begin(CampusTargets.Target target) {
        if (target == null) return;
        if (target.kind() == CampusTargets.Kind.RESOURCE) {
            var entry = CampusTargets.resource(target.id());
            if (entry != null) guideResource(entry);
            return;
        }
        if (destination != null && destination.id().equals(target.id()) && (working || route != null && route.problem().isEmpty())) return;
        destination = target;
        journal.destination = target.id();
        freshRequest = true;
        route = null;
        searchRoute();
        changed();
    }

    void guideResource(SchoolResources.Entry entry) {
        List<CampusTargets.Target> options = targets.locations(entry);
        if (options.isEmpty()) {
            game.companionToast("只有线上入口。可以打开官网或收藏该资源。");
            return;
        }
        if (options.size() == 1) { beginAndReturn(options.get(0)); return; }
        var list = new JList<NavigationService.Route>();
        list.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,16));
        list.setFixedCellHeight(36);
        list.setCellRenderer((owner, result, index, selected, focus) -> {
            var label = (JLabel)new DefaultListCellRenderer().getListCellRendererComponent(owner,result,index,selected,focus);
            label.setText(result.target().title()+" · "+(result.problem().isEmpty() ? String.format("%.0f 地图单位",result.length()) : result.problem()));
            return label;
        });
        var go = CompanionView.button("导航至此", () -> {
            var selected = list.getSelectedValue();
            if (selected != null && selected.problem().isEmpty()) beginAndReturn(selected.target());
        });
        go.setEnabled(false);
        list.addListSelectionListener(e -> go.setEnabled(list.getSelectedValue() != null && list.getSelectedValue().problem().isEmpty()));
        var body=new JPanel(new BorderLayout(0,10));
        body.setOpaque(false);
        var status=new JLabel("正在按实际路径长度查找可达地点…");
        body.add(status,BorderLayout.NORTH);
        body.add(new JScrollPane(list),BorderLayout.CENTER);
        openView("选择地点 · "+entry.title(),body,this::closeView,go);
        navigation.rank(game.companionPoint(),game.companionRoom(),options, ranked -> {
            list.setListData(ranked.toArray(NavigationService.Route[]::new));
            status.setText(ranked.stream().anyMatch(r -> r.problem().isEmpty())
                    ? "默认选中路径最短的可达地点。也可以手动选择。":"从当前位置暂时找不到可达地点。");
            if (!ranked.isEmpty()) list.setSelectedIndex(0);
        });
    }

    void searchRoute() {
        if (destination == null) return;
        working = true; arrived = false; route = null;
        requestedAt = System.nanoTime();
        routeText = destination.title()+"\n正在计算路径…";
        updateControls();
        navigation.request(game.companionPoint(),game.companionRoom(),destination,result -> {
            working = false;
            route = result;
            if (freshRequest && result.problem().isEmpty()) {
                freshRequest = false;
                quests.record(CampusQuests.EventType.NAVIGATION_STARTED,result.target().id());
            }
            updateRoute();
        });
    }

    void cancelNavigation() {
        destination = null; route = null; working = false;
        journal.destination = "";
        navigation.cancel();
        changed();
    }

    void sceneChanged(CampusDoors.Door crossed) {
        if (game.companionRoom() != null) {
            quests.record(CampusQuests.EventType.ENTER_SCENE, CampusTargets.sceneId(game.companionRoom().entry.building()));
            if (destination != null && destination.doors().contains(crossed)) {
                game.companionToast("已进入 " + crossed.buildingLabel());
                cancelNavigation();
                return;
            }
        }
        route = null;
        if (destination != null) searchRoute();
        changed();
    }

    CampusTargets.Target currentDestination() { return destination; }

    NavigationService.Leg leg(String scene) {
        if (route == null || route.first() == null || !scene.equals(route.first().scene())) return null;
        return route.first();
    }

    void drawPath(Graphics2D g, String scene, double stroke, float phase) {
        NavigationService.draw(g,leg(scene),stroke,journal.reduceMotion ? 0 : phase);
    }

    boolean isFavorite(String id) { return journal.favorites.containsKey(id); }

    void tick() {
        if (destination != null && route != null && !working) {
            var leg = route.first();
            if (leg != null) {
                var at = game.companionPoint();
                if (!arrived && routeDistance(leg,at) > (game.companionRoom() == null ? 8 : 4)
                        && System.nanoTime()-requestedAt >= 500_000_000L) searchRoute();
                else updateRoute();
            }
        }
        long now = System.nanoTime();
        if (now-lastReminderCheck >= 1_000_000_000L) {
            lastReminderCheck = now;
            reminders(Instant.now());
        }
    }

    private double routeDistance(NavigationService.Leg leg, CampusTargets.Point at) {
        double minimum = Double.POSITIVE_INFINITY;
        for (int i = 1; i < leg.points().size(); i++) {
            var a = leg.points().get(i-1);
            var b = leg.points().get(i);
            minimum = Math.min(minimum,Line2D.ptSegDist(a.x(),a.y(),b.x(),b.y(),at.x(),at.y()));
        }
        return minimum;
    }

    private void updateRoute() {
        if (route == null) return;
        if (!route.problem().isEmpty()) {
            routeText = route.target().title()+"\n"+route.problem()+" · 可重算或更换入口";
        } else {
            var leg = route.first();
            var at = game.companionPoint();
            var end = leg.points().get(leg.points().size()-1);
            arrived = at.distance(end) <= (leg.door() == null ? 3 : 5);
            double remaining = route.length() - leg.length() + remainingOn(leg,at);
            String next = leg.door() == null ? arrived ? "已到达交互点" : "沿青绿色路线前进"
                    : arrived ? "已到门前，继续走过门槛" + (leg.entering() ? "进入" : "离开")
                    : (leg.entering() ? "前往 " : "从室内走向 ") + leg.door().label();
            routeText = route.target().title()+"\n"+next+"\n"+String.format("%.0f 地图单位",remaining);
        }
        if (!routeText.equals(navText.getText())) navText.setText(routeText);
    }

    private static double remainingOn(NavigationService.Leg leg, CampusTargets.Point at) {
        double nearest = Double.POSITIVE_INFINITY, rest = 0, bestRest = 0;
        for (int i = leg.points().size()-1; i > 0; i--) {
            var end = leg.points().get(i);
            var start = leg.points().get(i-1);
            double length = start.distance(end);
            if (length == 0) continue;
            double dx = (end.x()-start.x())/length, dy = (end.y()-start.y())/length;
            double along = Math.max(0,Math.min(length,(at.x()-start.x())*dx+(at.y()-start.y())*dy));
            double distance = at.distance(new CampusTargets.Point(start.x()+along*dx,start.y()+along*dy));
            if (distance < nearest) { nearest = distance; bestRest = rest + length-along; }
            rest += length;
        }
        return bestRest;
    }

    void showQuests() {
        JPanel body = CompanionView.stack();
        for (var quest : quests.quests) {
            var state = quests.status(quest);
            var q = journal.quests.get(quest.id());
            String status = !quests.enabled(quest) ? "暂未开放" : switch (state) {
                case AVAILABLE -> "可接受"; case ACTIVE -> "进行中"; case COMPLETED -> "已完成";
            };
            StringBuilder steps = new StringBuilder();
            for (int i = 0; i < quest.steps().size(); i++) {
                var step = quest.steps().get(i);
                String mark = q == null ? "○" : i < q.step() ? "✓" : i == q.step() ? "▶" : "○";
                steps.append("\n").append(mark).append("  ").append(i+1).append(". ").append(step.instructions());
            }
            body.add(CompanionView.text(quest.title()+"  ·  "+status+"\n"+quest.description()+clubCount(quest)+steps));
            var actions = CompanionView.row();
            boolean npcStarts = state == CampusQuests.Status.AVAILABLE && !quest.id().equals(CampusQuests.FIRST);
            var accept = CompanionView.button(state == CampusQuests.Status.COMPLETED ? "重新体验"
                    : state == CampusQuests.Status.ACTIVE ? "追踪任务" : npcStarts ? "导航到接任务的人物" : "开始任务", () -> {
                collapsed = false;
                if (npcStarts) {
                    beginAndReturn(targets.get(quest.steps().get(0).target()));
                    return;
                }
                quests.accept(quest,state == CampusQuests.Status.COMPLETED);
                closeView();
            });
            accept.setEnabled(quests.enabled(quest));
            actions.add(accept);
            if (quest.id().equals(journal.tracking)) actions.add(CompanionView.button("暂停追踪", () -> {
                journal.tracking = ""; changed(); closeView();
            }));
            if (quests.current(quest) != null) actions.add(CompanionView.button("当前目标", () -> stepAction(quest)));
            if (state == CampusQuests.Status.COMPLETED && quest.id().equals(CampusQuests.FIRST)) {
                actions.add(CompanionView.button("开始寻找学习角落", () -> beginAndReturn(targets.get(quests.quest(CampusQuests.STUDY).steps().get(0).target()))));
                actions.add(CompanionView.button("查看校园护照", () -> showDiary(2)));
            }
            if (state == CampusQuests.Status.COMPLETED && quest.id().equals(CampusQuests.STUDY) && q != null) {
                actions.add(CompanionView.button("去我的学习角落", () -> beginAndReturn(targets.get(q.study))));
                actions.add(CompanionView.button("查看计划", () -> showDiary(0)));
            }
            body.add(actions);
            body.add(Box.createVerticalStrut(14));
        }
        openView("校园任务",body,this::closeView);
    }

    private void trackDestination() {
        var quest = quests.quest(journal.tracking);
        if (quest != null) stepAction(quest);
    }

    private void stepAction(CampusQuests.Quest quest) {
        var current = quests.current(quest);
        if (current == null) return;
        if (current.id().equals("library-route")) {
            closeView(); game.openCompanionMap(); searchMap();
        } else if (current.id().equals("my-corner")) {
            pickStudyCorner();
        } else if (current.target().startsWith("resource:")) {
            closeView(); game.showCompanionResource(current.target());
        } else beginAndReturn(targets.get(current.target()));
    }

    String topic(NPC npc) { return quests.topic(targets.person(npc)); }

    void speak(NPC npc) {
        var target = targets.person(npc);
        if (target == null || quests.topic(target).isEmpty()) return;
        JButton action = switch (quests.topicKey(target)) {
            case CampusTargets.SOUTH_GUARD -> CompanionView.button("打开地图", () -> {
                completeTopic(target);
                closeView(); game.leaveCompanionMenus(); game.openCompanionMap();
            });
            case CampusTargets.IT -> CompanionView.button("阅读 IT 指南", () -> {
                completeTopic(target);
                closeView(); game.showCompanionResource("it-help");
            });
            case CampusTargets.LIBRARIAN -> CompanionView.button("开始寻找学习角落", () -> {
                quests.accept(quests.quest(CampusQuests.STUDY),false);
                completeTopic(target); closeView();
            });
            case CampusTargets.RECEPTION -> CompanionView.button("开始探索社团", () -> {
                quests.accept(quests.quest(CampusQuests.BEYOND),false);
                completeTopic(target); beginAndReturn(targets.get(CampusTargets.CLUBS));
            });
            case CampusTargets.DINING -> CompanionView.button("阅读邮件指南", () -> {
                completeTopic(target); closeView(); game.showCompanionResource("mail-center");
            });
            default -> CompanionView.button("读完并返回", () -> { completeTopic(target); closeView(); });
        };
        action.setName("finish-campus-topic");
        message(quests.topic(target),quests.dialogue(target),action);
    }

    private void completeTopic(CampusTargets.Target target) {
        quests.record(CampusQuests.EventType.DIALOGUE_TOPIC_FINISHED,target.id());
        if (target.scene().equals("library") && journal.award("library-visitor",CampusTargets.LIBRARY,false)) changed();
    }

    void ordinaryTopic(NPC npc) {
        var target = targets.person(npc);
        if (target != null && target.scene().equals("library")
                && journal.award("library-visitor",CampusTargets.LIBRARY,false)) changed();
    }

    void resourceViewed(SchoolResources.Entry entry) {
        quests.record(CampusQuests.EventType.RESOURCE_VIEWED,"resource:"+entry.id());
    }

    void favorite(CampusTargets.Target target) {
        if (target == null || journal.readOnly) return;
        if (journal.favorites.remove(target.id()) == null) {
            journal.favorites.put(target.id(),new PlayerJournal.Favorite(target.id(),""));
            quests.record(CampusQuests.EventType.FAVORITE_ADDED,target.id());
            game.companionToast(target.kind() == CampusTargets.Kind.CLUB ? "已标为感兴趣 · 本地收藏" : "已加入收藏");
        } else game.companionToast("已移除收藏");
        changed();
    }

    void clubRead(ClubRepresentative club) {
        quests.record(CampusQuests.EventType.DIALOGUE_TOPIC_FINISHED,"club:"+club.profile.id());
    }

    void openFacility(IndoorActivities.Spot spot) {
        quests.reachedFacility(spot.id());
        var body = CompanionView.stack();
        body.add(CompanionView.text("游戏中的互动点。预约流程和校方服务以目录中的官方链接为准。"));
        for (String id : spot.resources()) {
            var resource = CampusTargets.resource(id);
            var row = CompanionView.row();
            row.add(CompanionView.button(resource.title(), () -> { closeView(); game.showCompanionResource(id); }));
            row.add(CompanionView.button(isFavorite("resource:"+id) ? "取消收藏" : "收藏", () -> {
                favorite(targets.get("resource:"+id)); openFacility(spot);
            }));
            body.add(row);
        }
        openView(spot.title(),body,this::closeView);
    }

    void observe(CampusTargets.Target point) {
        var buttons = new ArrayList<JButton>();
        String at = point.id();
        if (at.equals(quests.stampLocation("first-footsteps")) && quests.isCurrent(CampusQuests.FIRST,"tower")) {
            buttons.add(CompanionView.button("领取「初见昆杜」", () -> {
                quests.record(CampusQuests.EventType.OBSERVATION,"first-footsteps");
                closeView();
                message("First Footsteps · 初见昆杜","你的校园护照有了新封面。",
                        CompanionView.button("开始寻找学习角落", () -> beginAndReturn(targets.get(quests.quest(CampusQuests.STUDY).steps().get(0).target()))),
                        CompanionView.button("查看校园护照", () -> showDiary(2)));
            }));
        }
        if (at.equals(quests.stampLocation("lake-observer"))) {
            buttons.add(CompanionView.button("记录风景", () -> earn("lake-observer",at)));
        }
        if (at.equals(quests.stampLocation("night-walk")) && game.companionNight()) {
            buttons.add(CompanionView.button("记录夜色", () -> earn("night-walk",at)));
        }
        if (at.equals(quests.stampLocation("beyond-classroom")) && quests.isCurrent(CampusQuests.BEYOND,"lakeside")) {
            buttons.add(CompanionView.button("记录「课外的一小时」", () -> {
                quests.record(CampusQuests.EventType.OBSERVATION,"beyond-classroom");
                closeView(); showDiary(2);
            }));
        }
        message(point.title(),"这是游戏中的观察点。你可以在这里停一会儿，把这一段路记进校园护照。",
                buttons.toArray(JButton[]::new));
    }

    private void earn(String stamp, String at) {
        if (!journal.readOnly && journal.award(stamp,at,false)) {
            quests.record(CampusQuests.EventType.STAMP_COLLECTED,stamp);
            game.companionToast("护照获得新印章");
            changed();
        }
        closeView();
    }

    void reminders(Instant now) {
        if (journal.readOnly) return;
        var due = new ArrayList<String>();
        for (var plan : List.copyOf(journal.plans.values())) {
            if (plan.done() || plan.minutes() == 0 || plan.notified()) continue;
            Instant start = plan.startInstant();
            if (start == null || !now.isBefore(start) || now.isBefore(start.minusSeconds(60L*plan.minutes()))) continue;
            journal.plans.put(plan.id(),plan.updateStatus(false,true));
            due.add(plan.title());
        }
        if (!due.isEmpty()) {
            game.companionToast("个人计划提醒 · "+String.join("、",due));
            changed();
        }
    }

    void showDiary(int tab) { diary.show(tab); }

    void recordStudyReservation(StudySpaces.Space space) {
        diary.studyReservation(view, space, null);
    }

    void addPlan(CampusTargets.Target target) {
        if (target == null) return;
        diary.edit(null,target.point()!=null && target.kind()!=CampusTargets.Kind.CLUB ? target : null,
                target.kind()==CampusTargets.Kind.CLUB || target.kind()==CampusTargets.Kind.RESOURCE ? target : null,
                false,this::closeView);
    }

    void pickStudyCorner() {
        JPanel body = CompanionView.stack();
        body.add(CompanionView.text("把一个地点加入你的个人计划。可以暂不设时间。"));
        for (String id : List.of(CampusTargets.STUDY,CampusTargets.GROUP,CampusTargets.PROJECT)) {
            var target=targets.get(id);
            if(target!=null) body.add(CompanionView.button(target.title()+" · "+target.scene(),
                    () -> diary.edit(null,target,null,true,this::pickStudyCorner)));
        }
        openView("选一个学习角落",body,this::showQuests);
    }

    void exportPostcard() {
        var world = game.captureCampusWorld();
        String place = game.postcardPlace();
        var body = CompanionView.stack();
        var title = new JTextField(25);
        title.setName("postcard-title");
        var titleRow = CompanionView.row();
        titleRow.add(new JLabel("短标题（可留空）")); titleRow.add(title);
        body.add(titleRow);
        var date = new JCheckBox("显示今天的日期",false);
        date.setOpaque(false);
        var customize = CompanionView.row();
        customize.add(date);
        var stamps = new JComboBox<String>();
        stamps.addItem("无印章");
        var earned = quests.stamps.stream().filter(stamp -> journal.stamps.containsKey(stamp.id())).toList();
        for (var stamp : earned) stamps.addItem(stamp.title());
        customize.add(stamps); body.add(customize);
        JLabel preview = new JLabel();
        preview.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(preview);
        JLabel error = new JLabel("预览 · PNG 仅包含画面与下边栏");
        error.setForeground(CompanionView.INK);
        body.add(error);
        java.util.function.Supplier<java.awt.image.BufferedImage> compose = () -> CampusPostcard.compose(world,place,title.getText(),
                date.isSelected()?java.time.LocalDate.now(journal.zone).toString():"",
                stamps.getSelectedIndex()==0?"":earned.get(stamps.getSelectedIndex()-1).id());
        Runnable refresh = () -> {
            try {
                var image=compose.get();
                int width=Math.min(590,image.getWidth());
                preview.setIcon(new ImageIcon(image.getScaledInstance(width,
                        image.getHeight()*width/image.getWidth(),Image.SCALE_SMOOTH)));
                error.setText("预览 · PNG 仅包含画面与下边栏");
            } catch (IllegalArgumentException e) { error.setText(e.getMessage()); }
        };
        var debounce=new javax.swing.Timer(130,e -> refresh.run());
        debounce.setRepeats(false);
        onText(title,debounce::restart);
        date.addActionListener(e -> refresh.run());
        stamps.addActionListener(e -> refresh.run());
        refresh.run();
        var save=CompanionView.button("选择位置并导出 PNG",() -> {
            final java.awt.image.BufferedImage image;
            try { image=compose.get(); }
            catch(IllegalArgumentException e) { error.setText(e.getMessage()); return; }
            JFileChooser picker = new JFileChooser();
            picker.setDialogTitle("导出校园明信片");
            picker.setSelectedFile(new java.io.File("DKU-Online-明信片.png"));
            if(picker.showSaveDialog(game) != JFileChooser.APPROVE_OPTION) return;
            var file=picker.getSelectedFile().toPath();
            if (!file.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".png")) {
                file=file.resolveSibling(file.getFileName()+".png");
            }
            if(java.nio.file.Files.exists(file) && !CampusDialogs.confirm(game, "确认覆盖",
                    "覆盖 "+file.getFileName()+"？", "覆盖文件", BotanicalArt.Plant.MAGNOLIA)) return;
            var path=file;
            new SwingWorker<Void,Void>() {
                @Override protected Void doInBackground() throws Exception { CampusPostcard.write(image,path); return null; }
                @Override protected void done() {
                    try { get(); closeView(); game.companionToast("明信片已导出 · "+path.getFileName()); }
                    catch(Exception e) { error.setText("导出失败，请检查目标文件夹是否可写。"); }
                }
            }.execute();
        });
        openView("校园明信片",body,this::closeView,save);
    }
}
