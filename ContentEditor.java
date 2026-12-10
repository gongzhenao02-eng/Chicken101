import java.awt.*;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** A private draft is only published after validation and an atomic save. */
final class ContentEditor extends JPanel {
    private final CampusContent draft;
    private final List<CampusContent.Actor> actors;
    private final Function<CampusContent.Actor, CampusContent.Position> currentPosition;
    private final JTextField title = new JTextField();
    private final JTextArea body = new JTextArea();
    private final JTextField search = new JTextField();
    private final DefaultListModel<CampusContent.Actor> matches = new DefaultListModel<>();
    private final JList<CampusContent.Actor> list = new JList<>(matches);
    private final JTextField name = new JTextField();
    private final JTextArea actorText = new JTextArea(3, 22);
    private final JLabel textLabel = new JLabel();
    private final JButton previewClub = new JButton("按学生视角预览社团卡");
    private java.util.function.BiConsumer<CampusContent.Actor, CampusContent.Edit> clubPreview;
    private final JTabbedPane tabs = new JTabbedPane();
    private final JButton onlineNotice = new JButton("全校公告 · 浏览器确认");
    private Runnable noticeUpdated = () -> {};
    private final JTextField x = new JTextField();
    private final JTextField y = new JTextField();
    private final JLabel location = new JLabel(" ");
    private final JLabel status = new JLabel(" ");
    private final JButton atPlayer = new JButton("使用我的站位");
    private CampusContent.Actor selected;
    private CampusContent.Position displayedPosition;

    ContentEditor(CampusContent source, List<CampusContent.Actor> catalog,
                  Function<CampusContent.Actor, CampusContent.Position> currentPosition,
                  Function<CampusContent, String> save, Runnable applied, Runnable cancel) {
        this(source,catalog,currentPosition,save,applied,cancel,null);
    }

    ContentEditor(CampusContent source, List<CampusContent.Actor> catalog,
                  Function<CampusContent.Actor, CampusContent.Position> currentPosition,
                  Function<CampusContent, String> save, Runnable applied, Runnable cancel,
                  Function<CampusContent, JComponent> companionTab) {
        draft = source.copy();
        actors = catalog.stream().sorted(Comparator.<CampusContent.Actor>comparingInt(actor ->
                        actor.id().equals(CampusContent.PLAYER_ID) ? 0 : actor.scene().equals(CampusContent.OUTDOOR) ? 1 : 2)
                .thenComparing(CampusContent.Actor::scene).thenComparing(CampusContent.Actor::name)).toList();
        this.currentPosition = currentPosition;
        setLayout(new BorderLayout(0, 14));
        setBorder(new EmptyBorder(18, 19, 18, 19));
        setBackground(CampusTheme.CREAM);
        CampusTheme.plant(this, BotanicalArt.Plant.IVY);
        add(new CampusTheme.Header("开发者工作台", "本机草稿 · 保存后用于本机校园", BotanicalArt.Plant.IVY, false), BorderLayout.NORTH);

        tabs.setUI(new CampusTheme.NotebookTabsUI());
        tabs.addTab("公告", BotanicalArt.icon(BotanicalArt.Plant.WILLOW, 23), notice());
        tabs.addTab("人物", BotanicalArt.icon(BotanicalArt.Plant.FERN, 23), characters());
        if (companionTab != null) tabs.addTab("校园伴侣", BotanicalArt.icon(BotanicalArt.Plant.LOTUS, 23), companionTab.apply(draft));
        add(tabs, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout(12, 0));
        footer.setOpaque(false);
        status.setForeground(CampusTheme.GREEN);
        footer.add(status, BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 7, 0));
        actions.setOpaque(false);
        JButton cancelButton = new JButton("取消");
        JButton saveButton = new JButton("保存到本机");
        saveButton.setName("publish-campus-content");
        CampusTheme.button(saveButton, CampusTheme.Action.PRIMARY);
        CampusTheme.button(cancelButton, CampusTheme.Action.SECONDARY);
        cancelButton.addActionListener(e -> cancel.run());
        saveButton.addActionListener(e -> {
            try {
                stageNotice();
                if (selected != null) stageActor();
                var snapshot = draft.copy();
                saveButton.setEnabled(false);
                cancelButton.setEnabled(false);
                status.setText("正在验证并保存…");
                new SwingWorker<String,Void>() {
                    @Override protected String doInBackground() { return save.apply(snapshot); }
                    @Override protected void done() {
                        saveButton.setEnabled(true); cancelButton.setEnabled(true);
                        try {
                            String problem = get();
                            if (problem == null) applied.run();
                            else status.setText(problem);
                        } catch (Exception error) { status.setText("保存失败，原配置已保留。"); }
                    }
                }.execute();
            } catch (IllegalArgumentException ex) {
                status.setText(ex.getMessage());
            }
        });
        actions.add(cancelButton);
        actions.add(saveButton);
        footer.add(actions, BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);
        updateSearch();
    }

    private JComponent notice() {
        JPanel panel = CampusTheme.panel(new BorderLayout(0, 10), CampusTheme.SURFACE);
        CampusTheme.plant(panel, BotanicalArt.Plant.WILLOW);
        panel.setBorder(new EmptyBorder(14, 14, 14, 14));
        JPanel header = new JPanel(new BorderLayout(0, 5));
        header.setOpaque(false);
        header.add(CampusTheme.section("公告标题", BotanicalArt.Plant.WILLOW), BorderLayout.NORTH);
        CampusTheme.field(title);
        CampusTheme.field(body);
        title.setText(draft.title());
        header.add(title);
        panel.add(header, BorderLayout.NORTH);
        body.setText(draft.body());
        body.setLineWrap(true);
        body.setWrapStyleWord(true);
        body.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 15));
        var scroll = CampusTheme.scroll(body);
        scroll.setBorder(BorderFactory.createTitledBorder("公告正文"));
        panel.add(scroll, BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        JButton preview = new JButton("预览公告");
        preview.addActionListener(event -> {
            try {
                stageNotice();
                var dialog = new JDialog(SwingUtilities.getWindowAncestor(this), "公告预览", Dialog.ModalityType.APPLICATION_MODAL);
                dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
                var announcement = new AnnouncementPanel(dialog::dispose);
                announcement.updateNotice(draft.title(), draft.body());
                dialog.setContentPane(announcement);
                dialog.setSize(850, 620);
                dialog.setLocationRelativeTo(this);
                dialog.setVisible(true);
            } catch (IllegalArgumentException ex) {
                status.setText(ex.getMessage());
            }
        });
        JButton reset = new JButton("恢复默认公告");
        reset.addActionListener(event -> { title.setText(CampusContent.DEFAULT_TITLE); body.setText(""); });
        actions.add(preview);
        actions.add(reset);
        onlineNotice.setVisible(OnlineCampus.origin()!=null);
        onlineNotice.addActionListener(e -> {
            try {
                stageNotice();
                if(draft.body().isBlank())throw new IllegalArgumentException("请填写公告正文。");
                String username=JOptionPane.showInputDialog(this,"用于确认发布的在线开发者用户名");
                if(username==null||username.isBlank())return;
                onlineNotice.setEnabled(false);
                OnlineCampus.confirmNotice(username.strip(),draft.title(),draft.body(),message -> {
                    status.setText(message);
                    if(!message.startsWith("正在")&&!message.startsWith("请"))onlineNotice.setEnabled(true);
                },noticeUpdated);
            } catch (IllegalArgumentException invalid) { status.setText(invalid.getMessage()); }
        });
        actions.add(onlineNotice);
        panel.add(actions, BorderLayout.SOUTH);
        return panel;
    }

    private JComponent characters() {
        JPanel left = CampusTheme.panel(new BorderLayout(0, 7), CampusTheme.SURFACE);
        CampusTheme.plant(left, BotanicalArt.Plant.FERN);
        for (JTextField field : List.of(search, name, x, y)) CampusTheme.field(field);
        left.setBorder(new EmptyBorder(13, 10, 13, 7));
        search.setToolTipText("搜索人物或场景");
        JPanel filter = new JPanel(new BorderLayout(5, 0));
        filter.add(new JLabel("搜索"), BorderLayout.WEST);
        filter.add(search, BorderLayout.CENTER);
        left.add(filter, BorderLayout.NORTH);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        left.add(CampusTheme.scroll(list));
        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { updateSearch(); }
            public void removeUpdate(DocumentEvent e) { updateSearch(); }
            public void changedUpdate(DocumentEvent e) { updateSearch(); }
        });
        list.addListSelectionListener(e -> { if (!e.getValueIsAdjusting()) select(list.getSelectedValue()); });

        JPanel fields = CampusTheme.panel(new GridBagLayout(), CampusTheme.SURFACE);
        fields.setBorder(new EmptyBorder(14, 12, 14, 12));
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 0;
        c.gridwidth = 2;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.anchor = GridBagConstraints.NORTHWEST;
        c.insets = new Insets(4, 4, 6, 4);
        fields.add(location, c);
        c.gridy++;
        fields.add(new JLabel("显示名称"), c);
        c.gridy++;
        fields.add(name, c);
        c.gridy++;
        textLabel.setLabelFor(actorText);
        fields.add(textLabel, c);
        c.gridy++;
        actorText.setLineWrap(true);
        actorText.setWrapStyleWord(true);
        fields.add(CampusTheme.scroll(actorText), c);
        c.gridy++;
        fields.add(new JLabel("场景坐标  X / Y"), c);
        c.gridy++;
        c.gridwidth = 1;
        x.setColumns(7);
        y.setColumns(7);
        fields.add(x, c);
        c.gridx = 1;
        fields.add(y, c);
        c.gridy++;
        c.gridx = 0;
        c.gridwidth = 2;
        atPlayer.addActionListener(event -> {
            var pos = selected == null ? null : currentPosition.apply(selected);
            if (pos != null) fillPosition(pos);
        });
        fields.add(atPlayer, c);
        c.gridy++;
        JButton stage = new JButton("加入本次修改");
        stage.addActionListener(event -> {
            try {
                if (selected == null) return;
                stageActor();
                status.setText("已加入本次修改。可继续编辑其他人物。");
            } catch (IllegalArgumentException ex) { status.setText(ex.getMessage()); }
        });
        fields.add(stage, c);
        c.gridy++;
        JButton restore = new JButton("恢复此人物默认设置");
        restore.addActionListener(event -> {
            if (selected == null) return;
            draft.setEdit(selected.id(), null);
            select(selected);
            status.setText("默认设置已加入本次修改。");
        });
        fields.add(restore, c);
        c.gridy++;
        previewClub.addActionListener(e -> {
            try {
                stageActor();
                clubPreview.accept(selected, draft.edit(selected.id()));
            } catch (IllegalArgumentException ex) { status.setText(ex.getMessage()); }
        });
        fields.add(previewClub, c);
        c.gridy++;
        c.weighty = 1;
        var instructions = new JTextArea("主角坐标决定新档出生点。\n修改 NPC 位置后，该角色在新位置驻留。\n可以先走到同一场景的目标点，再打开工作台。", 4, 24);
        instructions.setEditable(false);
        instructions.setOpaque(false);
        instructions.setLineWrap(true);
        instructions.setWrapStyleWord(true);
        fields.add(instructions, c);
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, CampusTheme.scroll(fields));
        split.setResizeWeight(.52);
        split.setDividerLocation(370);
        return split;
    }

    private void updateSearch() {
        String term = search.getText().strip().toLowerCase(Locale.ROOT);
        matches.clear();
        for (var actor : actors) {
            CampusContent.Edit edit = draft.edit(actor.id());
            String current = edit == null || edit.name() == null ? "" : edit.name();
            if ((actor + " " + current).toLowerCase(Locale.ROOT).contains(term)) matches.addElement(actor);
        }
        if (!matches.isEmpty()) list.setSelectedIndex(0);
    }

    private void select(CampusContent.Actor actor) {
        selected = actor;
        previewClub.setVisible(clubPreview != null && actor != null && actor.id().startsWith("club:"));
        actorText.setEnabled(actor != null && actor.defaultText() != null);
        textLabel.setText(actor != null && actor.id().startsWith("club:") ? "社团简介" : "首次对话");
        actorText.setText("");
        location.setText(actor == null ? "选择一位人物" : actor.scene());
        name.setEnabled(actor != null);
        x.setEnabled(actor != null);
        y.setEnabled(actor != null);
        atPlayer.setEnabled(actor != null && currentPosition.apply(actor) != null);
        if (actor == null) {
            name.setText(""); x.setText(""); y.setText("");
            displayedPosition = null;
            return;
        }
        CampusContent.Edit edit = draft.edit(actor.id());
        actorText.setText(edit == null || edit.text() == null ? actor.defaultText() : edit.text());
        name.setText(edit == null || edit.name() == null ? actor.name() : edit.name());
        fillPosition(edit == null || edit.position() == null ? actor.position() : edit.position());
    }

    void setClubPreview(java.util.function.BiConsumer<CampusContent.Actor, CampusContent.Edit> action) {
        clubPreview = action;
        previewClub.setVisible(selected != null && selected.id().startsWith("club:"));
    }

    void focusActor(String id) {
        for (int i = 0; i < matches.size(); i++) {
            if (matches.get(i).id().equals(id)) {
                tabs.setSelectedIndex(1);
                list.setSelectedIndex(i);
                list.ensureIndexIsVisible(i);
                return;
            }
        }
    }

    private void fillPosition(CampusContent.Position pos) {
        displayedPosition = pos;
        x.setText(formatCoordinate(pos.x()));
        y.setText(formatCoordinate(pos.y()));
    }

    private static String formatCoordinate(double value) {
        String rounded = String.format(Locale.ROOT, "%.2f", value);
        int end = rounded.length();
        while (rounded.charAt(end - 1) == '0') end--;
        if (rounded.charAt(end - 1) == '.') end--;
        return rounded.substring(0, end);
    }

    private void stageNotice() { draft.setNotice(title.getText(), body.getText()); }

    void onNoticePublished(Runnable refresh) { noticeUpdated=refresh; }

    private void stageActor() {
        String display = name.getText().strip();
        CampusContent.Position position;
        try {
            String horizontal = x.getText().strip(), vertical = y.getText().strip();
            if (horizontal.equals(formatCoordinate(displayedPosition.x())) && vertical.equals(formatCoordinate(displayedPosition.y()))) {
                position = displayedPosition;
            } else {
                position = new CampusContent.Position(Double.parseDouble(horizontal), Double.parseDouble(vertical));
            }
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("请输入有效的 X 和 Y 坐标。");
        }
        draft.setEdit(selected.id(), new CampusContent.Edit(display.equals(selected.name()) ? null : display,
                position.equals(selected.position()) ? null : position,
                actorText.isEnabled() && !actorText.getText().strip().equals(selected.defaultText())
                        ? actorText.getText().strip() : null));
    }
}
