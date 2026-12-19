import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.time.*;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

final class CampusDiary {
    private final CampusCompanion companion;
    private final GamePanel game;
    private final PlayerJournal journal;
    private int tab;
    private int filter;
    private String focusedPlan = "";
    private PlayerJournal.Plan removed;
    private long undoUntil;

    CampusDiary(CampusCompanion companion, GamePanel game) {
        this.companion = companion; this.game = game; journal = companion.journal;
    }

    void show(int requestedTab) {
        tab = requestedTab;
        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,15));
        tabs.setUI(new CampusTheme.NotebookTabsUI());
        tabs.addTab("计划", BotanicalArt.icon(BotanicalArt.Plant.ORCHID, 23), wrap(plans(), "个人计划", BotanicalArt.Plant.ORCHID));
        tabs.addTab("收藏", BotanicalArt.icon(BotanicalArt.Plant.OSMANTHUS, 23), wrap(favorites(), "我的收藏", BotanicalArt.Plant.OSMANTHUS));
        tabs.addTab("护照", BotanicalArt.icon(BotanicalArt.Plant.LOTUS, 23), wrap(passport(), "校园护照", BotanicalArt.Plant.LOTUS));
        tabs.addTab("设置", BotanicalArt.icon(BotanicalArt.Plant.FERN, 23), wrap(settings(), "我的设置", BotanicalArt.Plant.FERN));
        tabs.setSelectedIndex(tab);
        tabs.addChangeListener(e -> tab = tabs.getSelectedIndex());
        companion.openView("我的校园 · Campus Companion",tabs,companion::closeView);
    }

    private JComponent wrap(JPanel panel, String title, BotanicalArt.Plant plant) {
        panel.setBorder(new EmptyBorder(10, 10, 8, 10));
        var outer = CampusTheme.panel(new BorderLayout(0, 6), CampusTheme.SURFACE);
        CampusTheme.plant(outer, plant);
        CampusTheme.inset(outer, 7);
        outer.add(new CampusTheme.Header(title, "", plant, true), BorderLayout.NORTH);
        outer.add(CampusTheme.scroll(panel), BorderLayout.CENTER);
        return outer;
    }

    private JPanel plans() {
        JPanel body = CompanionView.stack();
        var toolbar = CompanionView.row();
        toolbar.add(CompanionView.button("新建事项", () -> edit(null,null,null)));
        var filters = new JComboBox<>(new String[]{"全部","今天","未来","无日期","已完成"});
        filters.setSelectedIndex(filter);
        filters.addActionListener(e -> { filter=filters.getSelectedIndex(); show(0); });
        toolbar.add(filters);
        if (removed != null && System.nanoTime() < undoUntil) toolbar.add(CompanionView.button("撤销删除",() -> {
            if (System.nanoTime() > undoUntil || journal.readOnly) return;
            journal.plans.put(removed.id(),removed); removed = null;
            companion.changed(); show(0);
        }));
        body.add(toolbar);
        body.add(CompanionView.text("时区 "+journal.zone+"。个人计划和提醒只在本机保存，添加事项不会发起学校预约。"));
        LocalDate today = LocalDate.now(journal.zone);
        Predicate<PlayerJournal.Plan> visible = switch(filter) {
            case 1 -> plan -> today.equals(plan.date()) && !plan.done();
            case 2 -> plan -> plan.date()!=null && plan.date().isAfter(today) && !plan.done();
            case 3 -> plan -> plan.date()==null && !plan.done();
            case 4 -> PlayerJournal.Plan::done;
            default -> plan -> true;
        };
        var items = journal.plans.values().stream().filter(visible)
                .sorted(Comparator.comparing(PlayerJournal.Plan::date,Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(PlayerJournal.Plan::start,Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(PlayerJournal.Plan::created)).toList();
        if (items.isEmpty()) body.add(CompanionView.text("这里还没有事项。你可以从图书馆、设施或已收藏资源开始。"));
        String selected = focusedPlan;
        focusedPlan = "";
        for (var plan : items) {
            var location = companion.targets.get(plan.location());
            var resource = companion.targets.get(plan.resource());
            String when = plan.date() == null ? "暂不设时间" : plan.date()+(plan.start()==null?"":" "+plan.start())+(plan.end()==null?"":"–"+plan.end());
            String missing = location == null && !plan.location().isEmpty() || resource == null && !plan.resource().isEmpty() ? " · 关联内容已移除" : "";
            boolean booking = !plan.studySpace().isEmpty();
            var description = CompanionView.text((plan.done()?"✓ ":"○ ")+plan.title()+"\n"+when
                    +(location==null?"":" · "+location.title())+missing
                    +(booking?"\n北京时间 · "+StudySpaces.PERSONAL:"")
                    +(plan.minutes()==0?"":" · 提前 "+plan.minutes()+" 分钟提醒")
                    +(plan.note().isBlank()?"":"\n"+plan.note()));
            description.setName("plan-item-" + plan.id());
            if (plan.id().equals(selected)) {
                description.setOpaque(true);
                description.setBackground(CampusTheme.LEAF);
            }
            body.add(description);
            var actions = CompanionView.row();
            var editor = CompanionView.button("编辑", () -> {
                if (booking) studyReservation(companion.view, StudySpaces.get(plan.studySpace()), plan);
                else edit(plan,null,null);
            });
            actions.add(editor);
            actions.add(CompanionView.button(plan.done()?"重新打开":"完成", () -> {
                if (journal.readOnly) return;
                journal.plans.put(plan.id(),plan.updateStatus(!plan.done(),plan.notified()));
                companion.changed(); show(0);
            }));
            actions.add(CompanionView.button("删除", () -> {
                if (journal.readOnly) return;
                if (booking && !CampusDialogs.confirm(companion.view, "删除本机预约记录",
                        "这里只会删除个人计划中的记录。"+StudySpaces.MANAGE_ONLINE, "删除记录", BotanicalArt.Plant.ORCHID)) return;
                removed = journal.plans.remove(plan.id()); undoUntil = System.nanoTime()+12_000_000_000L;
                companion.changed(); show(0);
            }));
            if (location!=null) actions.add(CompanionView.button("前往",() -> companion.beginAndReturn(location)));
            if (resource!=null) actions.add(CompanionView.button("关联资料",() -> openInfo(resource)));
            body.add(actions);
            if (plan.id().equals(selected)) SwingUtilities.invokeLater(() -> {
                if (description.isShowing()) {
                    description.scrollRectToVisible(new Rectangle(0, 0, description.getWidth(), description.getHeight()));
                    editor.requestFocusInWindow();
                }
            });
        }
        return body;
    }

    void studyReservation(JComponent owner, StudySpaces.Space space, PlayerJournal.Plan old) {
        if (journal.readOnly) {
            CampusCommunityPanel.error(owner, "此档案目前为只读，无法保存预约记录。", BotanicalArt.Plant.ORCHID);
            return;
        }
        if (old == null && (space == null || space.access() != StudySpaces.Access.EMS)) return;
        String title = space == null ? old.title() : space.title();
        var form = new CampusCommunityPanel.Form(BotanicalArt.Plant.ORCHID);
        form.section(StudySpaces.PERSONAL);
        form.section(StudySpaces.MANAGE_ONLINE);
        form.section(title + " · 北京时间");
        var date = new JTextField(old == null ? LocalDate.now(StudySpaces.CAMPUS_ZONE).toString() : old.date().toString(), 12);
        var start = new JTextField(old == null ? "" : old.start().toString(), 8);
        var end = new JTextField(old == null ? "" : old.end().toString(), 8);
        date.setName("study-date"); start.setName("study-start"); end.setName("study-end");
        form.field("日期（YYYY-MM-DD）", date);
        form.field("开始（HH:mm）", start);
        form.field("结束（HH:mm）", end);
        while (form.submit(owner, old == null ? "记录学校预约" : "编辑本机预约记录")) {
            try {
                var startTime = LocalTime.parse(start.getText().strip());
                var endTime = LocalTime.parse(end.getText().strip());
                StudySpaces.validateTime(startTime, endTime);
                var now = Instant.now();
                var plan = new PlayerJournal.Plan(old == null ? PlayerJournal.Plan.newId() : old.id(), title,
                        LocalDate.parse(date.getText().strip()), startTime, endTime, StudySpaces.CAMPUS_ZONE,
                        CampusTargets.LIBRARY, "resource:" + StudySpaces.RESOURCE_ID,
                        space == null ? old.note() : space.location(), old != null && old.done(), 0,
                        old == null ? now : old.created(), now, false, old == null ? space.id() : old.studySpace());
                var existing = StudySpaces.duplicate(journal, plan);
                if (existing != null) {
                    CampusDialogs.message(owner, "已找到个人记录", "此空间和时段已记录，将打开已有事项。",
                            CampusDialogs.Tone.INFORMATION, BotanicalArt.Plant.ORCHID);
                    focusPlan(existing);
                    return;
                }
                var clashes = StudySpaces.conflicts(journal, plan);
                if (!clashes.isEmpty()) {
                    String names = String.join("、", clashes.stream().limit(4).map(PlayerJournal.Plan::title).toList());
                    if (!CampusDialogs.confirm(owner, "时间冲突", "时间与已有个人计划重叠。\n"+names,
                            "仍然保存", BotanicalArt.Plant.ORCHID)) continue;
                }
                journal.plans.put(plan.id(), plan);
                if (old == null) companion.quests.record(CampusQuests.EventType.PLAN_ITEM_CREATED, plan.location());
                companion.changed();
                focusPlan(plan);
                return;
            } catch (DateTimeException invalid) {
                CampusCommunityPanel.error(owner, "日期或时间无效，请使用 YYYY-MM-DD 和 HH:mm。", BotanicalArt.Plant.ORCHID);
            } catch (IllegalArgumentException invalid) {
                CampusCommunityPanel.error(owner, invalid.getMessage(), BotanicalArt.Plant.ORCHID);
            }
        }
    }

    private void focusPlan(PlayerJournal.Plan plan) {
        filter = 0;
        focusedPlan = plan.id();
        show(0);
    }

    void edit(PlayerJournal.Plan plan, CampusTargets.Target preset, CampusTargets.Target ref) {
        edit(plan,preset,ref,false,() -> show(tab));
    }

    void edit(PlayerJournal.Plan plan, CampusTargets.Target preset, CampusTargets.Target ref, boolean study, Runnable back) {
        if (journal.readOnly) { game.companionToast("此档案目前为只读。"); return; }
        JPanel form = CompanionView.stack();
        JTextField title = field(form,"标题",plan!=null?plan.title():study?"下次来这里学习":"");
        title.setName("plan-title");
        JTextField date = field(form,"日期 · YYYY-MM-DD，可留空",plan==null||plan.date()==null?"":plan.date().toString());
        date.setName("plan-date");
        JTextField start = field(form,"开始时间 · HH:mm，可留空",plan==null||plan.start()==null?"":plan.start().toString());
        start.setName("plan-start");
        JTextField end = field(form,"结束时间 · HH:mm，可留空",plan==null||plan.end()==null?"":plan.end().toString());
        end.setName("plan-end");
        var locations = new JComboBox<CampusTargets.Target>();
        locations.addItem(new CampusTargets.Target("",CampusTargets.Kind.PLACE,"无地点","",null,""));
        companion.targets.all().stream().filter(t -> t.point()!=null && t.kind()!=CampusTargets.Kind.CLUB).forEach(locations::addItem);
        select(locations,plan==null?preset==null?"":preset.id():plan.location());
        if (study) locations.setEnabled(false);
        formField(form,"地点",locations);
        var items = new JComboBox<CampusTargets.Target>();
        items.addItem(new CampusTargets.Target("",CampusTargets.Kind.RESOURCE,"无关联资料","",null,""));
        companion.targets.all().stream().filter(t -> t.kind()==CampusTargets.Kind.RESOURCE || t.kind()==CampusTargets.Kind.CLUB).forEach(items::addItem);
        select(items,plan==null?ref==null?"":ref.id():plan.resource());
        formField(form,"关联资源或社团",items);
        var notes=new JTextArea(plan==null?"":plan.note(),4,35);
        notes.setName("plan-note");
        notes.setLineWrap(true); notes.setWrapStyleWord(true);
        formField(form,"个人备注 · 最多 1000 字符",new JScrollPane(notes));
        var reminder = new JComboBox<>(new String[]{"关闭","提前 5 分钟","提前 15 分钟","提前 30 分钟"});
        int[] minutes={0,5,15,30};
        if (plan!=null) for(int i=0;i<minutes.length;i++) if(minutes[i]==plan.minutes()) reminder.setSelectedIndex(i);
        formField(form,"运行时提醒",reminder);
        var error=new JLabel("时区 "+journal.zone+" · 可暂不设时间");
        error.setForeground(CompanionView.INK);
        form.add(error);
        var save=CompanionView.button("保存事项",() -> {
            try {
                var now=Instant.now();
                String location=((CampusTargets.Target)locations.getSelectedItem()).id();
                String resource=((CampusTargets.Target)items.getSelectedItem()).id();
                if (plan!=null && location.isEmpty() && companion.targets.get(plan.location())==null) location=plan.location();
                if (plan!=null && resource.isEmpty() && companion.targets.get(plan.resource())==null) resource=plan.resource();
                var entry = new PlayerJournal.Plan(plan==null?PlayerJournal.Plan.newId():plan.id(),title.getText(),
                        date.getText().isBlank()?null:LocalDate.parse(date.getText().strip()),
                        start.getText().isBlank()?null:LocalTime.parse(start.getText().strip()),
                        end.getText().isBlank()?null:LocalTime.parse(end.getText().strip()),
                        journal.zone,location,resource,notes.getText(),plan!=null&&plan.done(),minutes[reminder.getSelectedIndex()],
                        plan==null?now:plan.created(),now,false);
                if (plan!=null && java.util.Objects.equals(plan.startInstant(),entry.startInstant()) && plan.minutes()==entry.minutes() && plan.notified()) {
                    entry=entry.updateStatus(entry.done(),true);
                }
                journal.plans.put(entry.id(),entry);
                if (plan==null) companion.quests.record(CampusQuests.EventType.PLAN_ITEM_CREATED,entry.location());
                companion.changed();
                if (study && companion.quests.status(companion.quests.quest(CampusQuests.STUDY))==CampusQuests.Status.COMPLETED) {
                    var chosen=companion.targets.get(entry.location());
                    companion.message("我的学习角落",chosen.title()+" 已加入个人计划。",
                            CompanionView.button("去这里",() -> companion.beginAndReturn(chosen)),
                            CompanionView.button("查看计划",() -> show(0)));
                } else show(0);
            } catch (java.time.DateTimeException ex) {
                error.setText("日期或时间无效，请使用 YYYY-MM-DD 和 HH:mm。"); error.setForeground(CampusTheme.RED);
            } catch (IllegalArgumentException ex) {
                error.setText(ex.getMessage()); error.setForeground(CampusTheme.RED);
            }
        });
        save.setName("plan-save");
        companion.openView(plan==null?"新建个人计划":"编辑个人计划",form,back,save);
    }

    private void openInfo(CampusTargets.Target item) {
        companion.closeView();
        game.showCompanionInformation(item,() -> show(tab));
    }

    private JPanel favorites() {
        JPanel body=CompanionView.stack();
        body.add(CompanionView.text("这里保存你留意过的地点、官方资料和社团。社团收藏只表示个人兴趣。"));
        if (journal.favorites.isEmpty()) body.add(CampusTheme.empty("暂无收藏", "可以在校园资源或地点介绍中收藏。", BotanicalArt.Plant.OSMANTHUS));
        for(var favorite:journal.favorites.values()) {
            var t=companion.targets.get(favorite.target());
            var resource=t==null?null:CampusTargets.resource(t.id());
            String related=resource==null?"":String.join(" · ",resource.places());
            body.add(CompanionView.text((t==null?"关联内容已移除":t.kind().label+"  ·  "+t.title())
                    +(related.isEmpty()?"":"\n"+related)+(favorite.note().isBlank()?"":"\n"+favorite.note())));
            JPanel actions=CompanionView.row();
            if(t!=null) {
                if(t.point()!=null || resource!=null&&!companion.targets.locations(resource).isEmpty())
                    actions.add(CompanionView.button("导航",() -> companion.beginAndReturn(t)));
                actions.add(CompanionView.button("打开资料",() -> openInfo(t)));
                if (resource != null) actions.add(CompanionView.button("打开官网",() -> game.openCompanionWebsite(resource)));
                actions.add(CompanionView.button("加入计划",() -> edit(null,t.point()==null||t.kind()==CampusTargets.Kind.CLUB?null:t,
                        t.kind()==CampusTargets.Kind.RESOURCE||t.kind()==CampusTargets.Kind.CLUB?t:null)));
            }
            actions.add(CompanionView.button("备注",() -> note("收藏备注",favorite.note(),1000,value -> {
                journal.favorites.put(favorite.target(),new PlayerJournal.Favorite(favorite.target(),value)); companion.changed(); show(1);
            },1)));
            actions.add(CompanionView.button("取消收藏",() -> {
                if(journal.readOnly) return;
                journal.favorites.remove(favorite.target()); companion.changed(); show(1);
            }));
            body.add(actions);
        }
        return body;
    }

    private JPanel passport() {
        JPanel body=CompanionView.stack();
        String cover=journal.stamps.containsKey("first-footsteps")?"First Footsteps · 初见昆杜":"校园护照";
        body.add(CompanionView.text(cover+"\n印章 "+journal.stamps.size()+"/"+companion.quests.stamps.size()
                +"   ·   本版本开放地点已到访 "+game.companionVisited()+"/"+companion.targets.world.places.size()));
        for(var stamp:companion.quests.stamps) {
            var earned=journal.stamps.get(stamp.id());
            var row=CompanionView.row();
            row.add(new JLabel(CampusPassport.icon(stamp.id(),earned!=null,48)));
            var text = new JLabel(stamp.title()+"  ·  "+(earned==null?"尚未获得":"已获得"+(earned.test()?" · 测试数据":"")));
            text.setFont(new Font(Font.SANS_SERIF,Font.BOLD,18));
            text.setForeground(CompanionView.INK); row.add(text);
            body.add(row);
            var at=earned==null?null:companion.targets.get(earned.place());
            body.add(CompanionView.text(earned==null?stamp.hint():earned.earned().atZone(journal.zone).toLocalDate()
                    +" · "+(at==null?"游戏观察记录":at.title())+(earned.note().isBlank()?"":"\n"+earned.note())));
            var actions=CompanionView.row();
            if(earned!=null) actions.add(CompanionView.button("个人备注",() -> note("印章备注",earned.note(),200,value -> {
                journal.stamps.put(stamp.id(),new PlayerJournal.Stamp(earned.id(),earned.earned(),earned.place(),value,earned.test()));
                companion.changed(); show(2);
            },2)));
            var location=companion.targets.get(stamp.location());
            if(location!=null) actions.add(CompanionView.button("地图导航",() -> companion.beginAndReturn(location)));
            body.add(actions);
            if(earned!=null&&stamp.id().equals("beyond-classroom")) {
                var history=journal.quests.get(CampusQuests.BEYOND);
                if(history!=null) {
                    var clubIds = journal.stampedClubs.isEmpty() ? history.clubs : journal.stampedClubs;
                    var clubs=clubIds.stream().map(companion.targets::get).filter(java.util.Objects::nonNull)
                            .map(CampusTargets.Target::title).toList();
                    body.add(CompanionView.text("了解过的社团 · "+String.join("、",clubs)));
                    var chosen=companion.targets.get(journal.stampedInterest.isEmpty()?history.club:journal.stampedInterest);
                    if(chosen!=null) body.add(CompanionView.button("打开感兴趣的社团",() -> openInfo(chosen)));
                }
            }
            body.add(Box.createVerticalStrut(15));
        }
        return body;
    }

    private JPanel settings() {
        var body=CompanionView.stack();
        var profile = CompanionView.row();
        var avatar = game.avatar();
        var identity = game.localNickname().isEmpty() ? "当前档案" : game.localNickname() + " · 本机玩家";
        var portrait = CharacterArt.portrait(avatar == null ? CharacterDesign.AGNES : avatar.design, 48);
        profile.add(new JLabel(new ImageIcon(portrait)));
        profile.add(CampusTheme.label(identity + " · " + (avatar == null ? "经典主角" : avatar.label), 15, CampusTheme.NAVY, true));
        var choose = CompanionView.button("更换主角", this::chooseAvatar);
        choose.setName("change-avatar");
        choose.setEnabled(game.canSaveAvatar());
        profile.add(choose);
        var signOut = CompanionView.button("返回登录页", game::signOut);
        signOut.setName("player-sign-out");
        profile.add(signOut);
        body.add(profile);
        var zones = new JComboBox<>(ZoneId.getAvailableZoneIds().stream().sorted().toArray(String[]::new));
        zones.setSelectedItem(journal.zone.getId());
        formField(body,"个人时区",zones);
        var scale=new JComboBox<>(new Integer[]{100,125,150});
        scale.setSelectedItem(journal.ui);
        formField(body,"界面字号缩放 (%)",scale);
        var projection = new JComboBox<>(CampusDepthMode.values());
        projection.setName("campus-depth-mode");
        projection.setSelectedItem(journal.depthMode);
        formField(body,"建筑投影 (F8)",projection);
        var reduce=new JCheckBox("减少动态效果",journal.reduceMotion);
        reduce.setOpaque(false);
        formField(body,"动画",reduce);
        body.add(CompanionView.text("调整时区会保留每条事项填写的当地日期和钟点，提醒会按新时区计算。"));
        body.add(CompanionView.button("应用设置",() -> {
            if(journal.readOnly)return;
            journal.zone=ZoneId.of((String)zones.getSelectedItem());
            journal.plans.replaceAll((id,plan)->plan.rezone(journal.zone));
            journal.ui=(Integer)scale.getSelectedItem(); journal.reduceMotion=reduce.isSelected();
            journal.depthMode=(CampusDepthMode)projection.getSelectedItem();
            companion.view.scale(journal.ui); companion.changed(); show(3);
        }));
        body.add(CompanionView.button("清空个人数据",() -> companion.openView("清空个人数据",CompanionView.text(
                "将删除这个身份的个人任务、收藏、计划和护照。地图探索与其他身份的进度仍保留。"),() -> show(3),
                CompanionView.button("继续",() -> companion.openView("再次确认",CompanionView.text("确认清空当前身份的个人数据？"),
                        () -> show(3),CompanionView.button("确认清空",() -> {
                            if(journal.readOnly)return;
                            journal.quests.clear(); journal.favorites.clear(); journal.plans.clear(); journal.stamps.clear();
                            journal.stampedClubs.clear(); journal.stampedInterest="";
                            journal.tracking=""; companion.cancelNavigation(); show(3);
                        }))))));
        return body;
    }

    private void chooseAvatar() {
        var dialog = new JDialog(SwingUtilities.getWindowAncestor(game), "DKU Online · 更换主角", Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        var picker = new AvatarPicker(game.avatar(), "选定并返回校园", selected -> {
            game.changeAvatar(selected);
            dialog.dispose();
            companion.closeView();
        }, dialog::dispose);
        dialog.setContentPane(picker);
        dialog.setMinimumSize(new Dimension(590, 470));
        dialog.setSize(Math.min(game.getWidth() - 36, 880), Math.min(game.getHeight() - 40, 690));
        dialog.setLocationRelativeTo(game);
        SwingUtilities.invokeLater(picker::focusChoice);
        dialog.setVisible(true);
    }

    private void note(String heading,String current,int limit,java.util.function.Consumer<String> save,int returnTab) {
        if(journal.readOnly)return;
        JPanel body=CompanionView.stack();
        var value=new JTextArea(current,5,32);
        value.setLineWrap(true); value.setWrapStyleWord(true);
        formField(body,"个人备注 · 最多 "+limit+" 字符",new JScrollPane(value));
        JLabel error=new JLabel(" ");
        error.setForeground(CampusTheme.RED);
        body.add(error);
        companion.openView(heading,body,()->show(returnTab),CompanionView.button("保存备注",() -> {
            if(value.getText().length()>limit){ error.setText("备注最多 "+limit+" 个字符。"); return; }
            save.accept(value.getText().strip());
        }));
    }

    private static void select(JComboBox<CampusTargets.Target> box,String id) {
        for(int i=0;i<box.getItemCount();i++) if(box.getItemAt(i).id().equals(id)) { box.setSelectedIndex(i); return; }
    }

    private static JTextField field(JPanel group,String label,String value) {
        JTextField field=new JTextField(value,24);
        formField(group,label,field);
        return field;
    }

    private static void formField(JPanel group,String label,JComponent component) {
        var row=CompanionView.row();
        JLabel title=new JLabel(label);
        title.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,15));
        title.setForeground(CompanionView.INK);
        title.setPreferredSize(new Dimension(218,36));
        title.setLabelFor(component);
        component.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,15));
        row.add(title); row.add(component);
        group.add(row);
    }
}
