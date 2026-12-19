import javax.swing.*;
import java.awt.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/** One draft inside the existing workbench. Publish goes through the existing validated save. */
final class CompanionEditor extends JPanel {
    private final CampusCompanion companion;
    private final GamePanel game;
    private final CampusContent draft;
    private final JLabel status = new JLabel("对内容的更改会加入工作台草稿。");
    private Properties properties;
    private Path fileSelection;
    private final JPanel panes = new JPanel(new BorderLayout());

    CompanionEditor(CampusCompanion companion, GamePanel game, CampusContent draft) {
        this.companion=companion;
        this.game=game;
        this.draft=draft;
        properties=draft.companion();
        setLayout(new BorderLayout(8,8));
        CampusTheme.plant(this, BotanicalArt.Plant.IVY);
        add(panes,BorderLayout.CENTER);
        var bottom = new JPanel(new BorderLayout());
        bottom.add(status,BorderLayout.NORTH);
        var operations = CompanionView.row();
        operations.add(CompanionView.button("预览修改",() -> validateAndPreview(properties,false)));
        operations.add(CompanionView.button("导出 ZIP",this::export));
        operations.add(CompanionView.button("导入 ZIP",this::importZip));
        operations.add(CompanionView.button("恢复默认",() -> {
            if(!CampusDialogs.confirm(this, "恢复配置", "将默认校园内容载入草稿？", "载入默认", BotanicalArt.Plant.IVY)) return;
            properties = new Properties();
            draft.setCompanion(properties);
            refresh();
            status.setText("已载入默认草稿。点击工作台保存后生效。");
        }));
        bottom.add(operations,BorderLayout.SOUTH);
        add(bottom,BorderLayout.SOUTH);
        refresh();
    }

    private void refresh() {
        var tabs = new JTabbedPane();
        tabs.setUI(new CampusTheme.NotebookTabsUI());
        tabs.addTab("地点与导航点", BotanicalArt.icon(BotanicalArt.Plant.MAPLE, 21), points());
        tabs.addTab("任务和步骤", BotanicalArt.icon(BotanicalArt.Plant.CLOVER, 21), quests());
        tabs.addTab("印章", BotanicalArt.icon(BotanicalArt.Plant.LOTUS, 21), stamps());
        tabs.addTab("调试", BotanicalArt.icon(BotanicalArt.Plant.FERN, 21), debug());
        panes.removeAll();
        panes.add(tabs,BorderLayout.CENTER);
        panes.revalidate(); panes.repaint();
    }

    private JComponent points() {
        var body=CompanionView.stack();
        var available=companion.targets.all().stream().filter(t -> t.point()!=null).toArray(CampusTargets.Target[]::new);
        var chooser=new JComboBox<>(available);
        var pointInfo=new JLabel();
        var x=new JTextField(9); var y=new JTextField(9);
        var first=CompanionView.row(); first.add(chooser); body.add(first);
        body.add(pointInfo);
        var coords=CompanionView.row(); coords.add(new JLabel("X")); coords.add(x); coords.add(new JLabel("Y")); coords.add(y); body.add(coords);
        var controls=CompanionView.row();
        var atPlayer=CompanionView.button("使用我的站位",() -> {
            var item=(CampusTargets.Target)chooser.getSelectedItem();
            String scene=game.companionRoom()==null?CampusTargets.OUTSIDE:CampusTargets.sceneId(game.companionRoom().entry.building());
            if(!item.scene().equals(scene)){status.setText("玩家与目标必须在同一场景。");return;}
            var at=game.companionSafePoint(); x.setText(Double.toString(at.x())); y.setText(Double.toString(at.y()));
        });
        var stage=CompanionView.button("暂存坐标",() -> {
            var item=(CampusTargets.Target)chooser.getSelectedItem();
            if(!CompanionConfig.editablePoint(item)) return;
            String key="point."+item.id()+".";
            var candidate=copy();
            candidate.setProperty(key+"x",x.getText().strip());
            candidate.setProperty(key+"y",y.getText().strip());
            stage(candidate);
        });
        var test=CompanionView.button("检测可达",() -> {
            var item=(CampusTargets.Target)chooser.getSelectedItem();
            var point=game.companionPoint(); var room=game.companionRoom();
            var tester=new NavigationService(companion.targets);
            pointInfo.setText(item.id()+" · 正在验证…");
            tester.request(point,room,item,route -> {
                tester.close();
                pointInfo.setText(item.id()+" · "+(route.problem().isEmpty()?String.format("可达 · %.0f 地图单位",route.length()):route.problem()));
            });
        });
        controls.add(atPlayer); controls.add(stage); controls.add(test); body.add(controls);
        Runnable select=() -> {
            var item=(CampusTargets.Target)chooser.getSelectedItem();
            boolean editable=CompanionConfig.editablePoint(item);
            pointInfo.setText(item.id()+" · "+item.scene()+" · "+(editable?"可编辑互动点":"结构只读；点击检测验证路线"));
            String prefix="point."+item.id()+".";
            x.setText(properties.getProperty(prefix+"x",String.format(java.util.Locale.ROOT,"%.2f",item.point().x())));
            y.setText(properties.getProperty(prefix+"y",String.format(java.util.Locale.ROOT,"%.2f",item.point().y())));
            x.setEditable(editable); y.setEditable(editable); atPlayer.setEnabled(editable); stage.setEnabled(editable);
        };
        chooser.addActionListener(e -> select.run()); select.run();
        return CampusTheme.scroll(body);
    }

    private JComponent quests() {
        var body=CompanionView.stack();
        var selector=new JComboBox<>(CampusQuests.DEFAULTS.toArray(CampusQuests.Quest[]::new));
        JTextField title=new JTextField(34), summary=new JTextField(38);
        var enabled=new JCheckBox("启用任务");
        var step=new JComboBox<String>();
        JTextField instruction=new JTextField(40), target=new JTextField(32);
        field(body,"任务",selector); field(body,"标题",title); field(body,"描述",summary); field(body,"开放状态",enabled);
        field(body,"固定步骤",step); field(body,"步骤提示",instruction); field(body,"目标实体 ID",target);
        Runnable loadStep=() -> {
            var q=(CampusQuests.Quest)selector.getSelectedItem();
            if(step.getSelectedIndex()<0)return;
            var current=q.steps().get(step.getSelectedIndex());
            String prefix="quest."+q.id()+".step."+current.id()+".";
            instruction.setText(properties.getProperty(prefix+"instructions",current.instructions()));
            target.setText(properties.getProperty(prefix+"target",current.target()));
        };
        Runnable loadQuest=() -> {
            var q=(CampusQuests.Quest)selector.getSelectedItem();
            String prefix="quest."+q.id()+".";
            title.setText(properties.getProperty(prefix+"title",q.title()));
            summary.setText(properties.getProperty(prefix+"description",q.description()));
            enabled.setSelected(Boolean.parseBoolean(properties.getProperty(prefix+"enabled","true")));
            step.setModel(new DefaultComboBoxModel<>(q.steps().stream().map(CampusQuests.Step::id).toArray(String[]::new)));
            loadStep.run();
        };
        selector.addActionListener(e -> loadQuest.run()); step.addActionListener(e -> loadStep.run()); loadQuest.run();
        body.add(CompanionView.button("暂存任务和所选步骤",() -> {
            var q=(CampusQuests.Quest)selector.getSelectedItem();
            var active=q.steps().get(step.getSelectedIndex());
            String prefix="quest."+q.id()+".";
            var candidate=copy();
            candidate.setProperty(prefix+"title",title.getText());
            candidate.setProperty(prefix+"description",summary.getText());
            candidate.setProperty(prefix+"enabled",Boolean.toString(enabled.isSelected()));
            candidate.setProperty(prefix+"step."+active.id()+".instructions",instruction.getText());
            candidate.setProperty(prefix+"step."+active.id()+".target",target.getText());
            stage(candidate);
        }));
        return CampusTheme.scroll(body);
    }

    private JComponent stamps() {
        var body=CompanionView.stack();
        var selector=new JComboBox<>(CampusQuests.STAMPS.toArray(CampusQuests.Stamp[]::new));
        JTextField title=new JTextField(30), hint=new JTextField(38), location=new JTextField(32);
        field(body,"印章",selector); field(body,"名称",title); field(body,"说明",hint); field(body,"观察点 ID",location);
        Runnable load=() -> {
            var stamp=(CampusQuests.Stamp)selector.getSelectedItem();
            String prefix="stamp."+stamp.id()+".";
            title.setText(properties.getProperty(prefix+"title",stamp.title()));
            hint.setText(properties.getProperty(prefix+"hint",stamp.hint()));
            location.setText(properties.getProperty(prefix+"location",stamp.location()));
            location.setEditable(CompanionConfig.observed(stamp.id()));
        };
        selector.addActionListener(e -> load.run()); load.run();
        body.add(CompanionView.button("暂存印章",() -> {
            var stamp=(CampusQuests.Stamp)selector.getSelectedItem();
            String prefix="stamp."+stamp.id()+".";
            var candidate=copy();
            candidate.setProperty(prefix+"title",title.getText());
            candidate.setProperty(prefix+"hint",hint.getText());
            candidate.setProperty(prefix+"location",location.getText());
            stage(candidate);
        }));
        return CampusTheme.scroll(body);
    }

    private JComponent debug() {
        var body=CompanionView.stack();
        body.add(CompanionView.text("F4 切换导航调试。在游戏画面标出碰撞边界、网格、门落脚点和当前路径。测试奖励标记为测试数据，只作用在开发者档案。"));
        body.add(CompanionView.button("切换导航调试层",() -> status.setText(game.toggleCompanionDebug()?"调试层开启":"调试层关闭")));
        var type=new JComboBox<>(CampusQuests.EventType.values());
        var target=new JTextField(32);
        field(body,"测试事件",type); field(body,"事件 ID",target);
        body.add(CompanionView.button("模拟事件",() -> {
            if(!game.companionDeveloper())return;
            companion.quests.record(new CampusQuests.Event((CampusQuests.EventType)type.getSelectedItem(),target.getText().strip()),true);
            status.setText("已向开发者档案发送测试事件。");
        }));
        body.add(CompanionView.button("重置开发者任务",() -> {
            if(!game.companionDeveloper() || !CampusDialogs.confirm(this, "任务调试",
                    "重置开发者档案中的任务与测试印章？", "重置任务", BotanicalArt.Plant.FERN))return;
            companion.journal.quests.clear();
            companion.journal.stamps.values().removeIf(PlayerJournal.Stamp::test);
            companion.journal.tracking="";
            companion.changed();
            status.setText("已重置开发者任务。");
        }));
        return CampusTheme.scroll(body);
    }

    private void stage(Properties candidate) {
        try {
            CompanionConfig.validate(candidate,companion.targets,false);
            properties=candidate;
            draft.setCompanion(candidate);
            status.setText("已暂存。可以预览或和公告、人物一起保存。");
        } catch (IllegalArgumentException e) { status.setText(e.getMessage()); }
    }

    private Properties copy() { var copy=new Properties(); copy.putAll(properties); return copy; }

    private void validateAndPreview(Properties incoming, boolean importing) {
        if(!game.companionDeveloper())return;
        var previous=copy();
        status.setText("正在验证引用与可达性…");
        new SwingWorker<CompanionConfig.Content,Void>() {
            @Override protected CompanionConfig.Content doInBackground() {
                return CompanionConfig.validate(incoming,companion.targets,true);
            }
            @Override protected void done() {
                try {
                    var validated=get();
                    var keys=new java.util.HashSet<String>(previous.stringPropertyNames());
                    keys.addAll(incoming.stringPropertyNames());
                    long count=keys.stream().filter(k -> !java.util.Objects.equals(previous.getProperty(k),incoming.getProperty(k))).count();
                    String preview = importing ? count+" 项修改将合并到工作台草稿。" : incoming.size()+" 个覆盖字段已通过验证。";
                    String details=validated.points().size()+" 个互动点 · "+validated.disabled().size()+" 条停用任务";
                    for(var quest:validated.quests()) details += "\n"+quest.title()+" · "+quest.steps().size()+" 步";
                    if (!importing) {
                        CampusDialogs.message(CompanionEditor.this, "配置预览", preview+"\n"+details, CampusDialogs.Tone.SUCCESS);
                    } else if (properties.equals(previous) && CampusDialogs.confirm(CompanionEditor.this, "导入预览",
                            preview+"\n"+details, "导入草稿", BotanicalArt.Plant.IVY)) {
                        properties=incoming;
                        draft.setCompanion(incoming);
                        refresh();
                        status.setText("已导入草稿。点击保存后生效。");
                        return;
                    }
                    status.setText("配置验证通过。");
                } catch (Exception e) {
                    var reason=e.getCause() == null ? e : e.getCause();
                    status.setText("验证失败 · "+reason.getMessage());
                }
            }
        }.execute();
    }

    private void export() {
        if(!game.companionDeveloper())return;
        var chooser=new JFileChooser();
        chooser.setSelectedFile(new java.io.File("DKU-Companion-Config.zip"));
        if(chooser.showSaveDialog(this)!=JFileChooser.APPROVE_OPTION)return;
        Path path=chooser.getSelectedFile().toPath();
        if(!path.toString().endsWith(".zip"))path=path.resolveSibling(path.getFileName()+".zip");
        if(Files.exists(path)&&!CampusDialogs.confirm(this, "导出", "确认覆盖？", "覆盖文件", BotanicalArt.Plant.IVY))return;
        var target = path;
        var snapshot = copy();
        try {
            CampusDialogs.saving(this, () -> { CompanionConfig.writeZip(target, snapshot); return null; });
            status.setText("已导出本机内容配置。");
        }
        catch(Exception e) { status.setText("导出失败 · "+e.getMessage()); }
    }

    private void importZip() {
        if(!game.companionDeveloper())return;
        var chooser=new JFileChooser();
        if(chooser.showOpenDialog(this)!=JFileChooser.APPROVE_OPTION)return;
        try { validateAndPreview(CompanionConfig.readZip(chooser.getSelectedFile().toPath()),true); }
        catch(Exception e) { status.setText("导入失败 · "+e.getMessage()); }
    }

    private static void field(JPanel body,String label,JComponent field) {
        var row=CompanionView.row();
        var heading=new JLabel(label); heading.setPreferredSize(new Dimension(105,30)); heading.setLabelFor(field);
        row.add(heading); row.add(field); body.add(row);
    }
}
