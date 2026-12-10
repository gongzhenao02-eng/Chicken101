import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

final class CampusForumPanel extends JPanel {
    private static final String LOCAL_NOTICE = "本地论坛：内容仅保存在当前电脑，不会发送给其他用户。";
    private static final String ALL_SECTIONS = "全部分区";

    private final CampusCommunityService service;
    private final Consumer<UUID> openSchedule;
    private final JComboBox<Object> section = new JComboBox<>();
    private final JTextField search = new JTextField(14);
    private final JCheckBox favoritesOnly = new JCheckBox("只看收藏");
    private final JLabel listTitle = CampusTheme.label("", 15, CampusTheme.NAVY, true);
    private final CampusTheme.Header board = new CampusTheme.Header("校园公告栏", LOCAL_NOTICE,
            BotanicalArt.Plant.CHRYSANTHEMUM, false);
    private final CardLayout emptyStates = new CardLayout();
    private final JPanel postEmpty = new JPanel(emptyStates);
    private final CampusTheme.ListPage postPage;
    private final CampusTheme.ListPage commentPage;
    private final JList<CampusCommunityData.Post> posts = CampusCommunityPanel.list(
            post -> new CampusCommunityPanel.Row(post.title(), preview(post.body()),
                    post.nickname() + "  ·  " + CampusCommunityPanel.publishedAt(post.publishedAt()),
                    post.section() + (post.favorite() ? " · 已收藏" : "") + (post.scheduleId() != null ? " · 已关联日程" : ""),
                    CampusTheme.wash(CampusCommunityPanel.sectionPlant(post.section())),
                    post.favorite() ? BotanicalArt.Plant.OSMANTHUS : CampusCommunityPanel.sectionPlant(post.section())), 5, 85);
    private final JTextArea details = CampusCommunityPanel.text();
    private final NotebookHeading story = new NotebookHeading(new java.awt.Color(215,230,204));
    private final JTextArea activity = CampusCommunityPanel.text();
    private final JScrollPane activityScroll = new JScrollPane(activity);
    private final JPanel activityCard = CampusTheme.panel(new BorderLayout(0, 6), CampusTheme.LEAF);
    private final JList<CampusCommunityData.Comment> comments = CampusCommunityPanel.list(
            comment -> new CampusCommunityPanel.Row(comment.nickname(), "",
                    CampusCommunityPanel.publishedAt(comment.publishedAt()), "",
                    CampusTheme.GOLD_WASH, BotanicalArt.Plant.GINKGO), 3, 49);
    private final JTextArea commentDetails = CampusCommunityPanel.text();
    private final JButton edit = new JButton("编辑帖子");
    private final JButton delete = new JButton("删除帖子");
    private final JButton favorite = new JButton("收藏帖子");
    private final JButton addComment = new JButton("发表评论");
    private final JButton deleteComment = new JButton("删除评论");
    private final JButton openLinked = new JButton("查看关联日程");

    CampusForumPanel(CampusCommunityService service, Consumer<UUID> openSchedule) {
        super(new BorderLayout(8, 8));
        this.service = service;
        this.openSchedule = openSchedule;

        setOpaque(false);
        CampusTheme.inset(this, 5);
        CampusTheme.field(section);
        CampusTheme.field(search);
        CampusTheme.plant(this, BotanicalArt.Plant.CHRYSANTHEMUM);
        section.setRenderer(CampusCommunityPanel.sectionRenderer());
        favoritesOnly.setOpaque(false);
        for (JButton action : new JButton[]{edit, favorite, openLinked, addComment})
            CampusTheme.button(action, action == addComment ? CampusTheme.Action.PRIMARY : CampusTheme.Action.SECONDARY);
        CampusTheme.button(delete, CampusTheme.Action.DANGER);
        CampusTheme.button(deleteComment, CampusTheme.Action.DANGER);
        section.setName("forum-section");
        search.setName("forum-search");
        posts.setName("forum-posts");
        details.setName("forum-post-details");
        comments.setName("forum-comments");
        activity.setName("forum-linked-schedule");

        section.addItem(ALL_SECTIONS);
        for (var item : CampusCommunityData.Section.values()) section.addItem(item);
        var sectionLabel = CampusTheme.label("分区", 13, CampusTheme.NAVY, true);
        sectionLabel.setLabelFor(section);
        var searchLabel = CampusTheme.label("帖子标题", 13, CampusTheme.NAVY, true);
        searchLabel.setLabelFor(search);
        var reset = CampusTheme.button("清除筛选", CampusTheme.Action.SECONDARY, this::resetFilters);
        var publish = CampusTheme.button("发布帖子", CampusTheme.Action.PRIMARY, () -> editPost(null));
        publish.setEnabled(service.writable());
        var header = new JPanel(new BorderLayout(0, 5));
        header.setOpaque(false);
        header.add(board, BorderLayout.NORTH);
        header.add(CampusCommunityPanel.row(sectionLabel, section, searchLabel, search, favoritesOnly, reset, publish),
                BorderLayout.CENTER);
        add(header, BorderLayout.NORTH);

        var postList = CampusTheme.panel(new BorderLayout(0, 4), CampusTheme.SURFACE);
        CampusTheme.inset(postList, 10);
        postList.add(listTitle, BorderLayout.NORTH);
        postEmpty.setOpaque(false);
        postEmpty.add(CampusTheme.empty("公告栏还是空的", "从上方发布第一篇帖子。", BotanicalArt.Plant.CHRYSANTHEMUM), "board");
        postEmpty.add(CampusTheme.empty("找不到符合条件的帖子", "可修改关键字或选择其他分区。", BotanicalArt.Plant.FERN), "search");
        postEmpty.add(CampusTheme.empty("这里还没有收藏", "可以在帖子详情中收藏。", BotanicalArt.Plant.OSMANTHUS), "favorites");
        postPage = new CampusTheme.ListPage(CampusTheme.scroll(posts), postEmpty);
        postList.add(postPage, BorderLayout.CENTER);
        postList.setMinimumSize(new Dimension(242, 140));
        postList.setPreferredSize(new Dimension(365, 440));

        var postView = CampusTheme.panel(new BorderLayout(0, 5), CampusTheme.SURFACE);
        CampusTheme.inset(postView, 10);
        CampusTheme.plant(postView, BotanicalArt.Plant.GINKGO);
        postView.add(story, BorderLayout.NORTH);
        var reading = new JPanel(new BorderLayout(8, 0));
        reading.setOpaque(false);
        reading.add(CampusTheme.scroll(details), BorderLayout.CENTER);
        CampusTheme.inset(activityCard, 8);
        activityCard.setPreferredSize(new Dimension(207, 75));
        activityCard.add(CampusTheme.section("关联活动", BotanicalArt.Plant.BAMBOO), BorderLayout.NORTH);
        activity.setBackground(CampusTheme.LEAF);
        activity.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
        CampusTheme.styleScroll(activityScroll);
        activityScroll.getViewport().setBackground(CampusTheme.LEAF);
        activityCard.add(activityScroll, BorderLayout.CENTER);
        reading.add(activityCard, BorderLayout.EAST);
        postView.add(reading, BorderLayout.CENTER);
        postView.add(CampusCommunityPanel.row(edit, delete, favorite, openLinked), BorderLayout.SOUTH);
        postView.setPreferredSize(new Dimension(490, 292));
        postView.setMinimumSize(new Dimension(370, 171));

        var commentView = CampusTheme.panel(new BorderLayout(0, 4), CampusTheme.SURFACE);
        CampusTheme.plant(commentView, BotanicalArt.Plant.GINKGO);
        CampusTheme.inset(commentView, 10);
        commentView.add(CampusTheme.section("校园留言", BotanicalArt.Plant.GINKGO), BorderLayout.NORTH);
        var commentList = CampusTheme.scroll(comments);
        commentList.setMinimumSize(new Dimension(125, 40));
        commentList.setPreferredSize(new Dimension(168, 105));
        var commentText = CampusTheme.scroll(commentDetails);
        commentText.setMinimumSize(new Dimension(160, 40));
        var commentSplit = CampusCommunityPanel.split(JSplitPane.HORIZONTAL_SPLIT, commentList, commentText, 0.27);
        commentPage = new CampusTheme.ListPage(commentSplit,
                CampusTheme.empty("这里还没有评论", "欢迎留下第一条校园留言。", BotanicalArt.Plant.GINKGO));
        commentView.add(commentPage, BorderLayout.CENTER);
        commentView.add(CampusCommunityPanel.row(addComment, deleteComment), BorderLayout.SOUTH);
        commentView.setMinimumSize(new Dimension(370, 133));

        var right = CampusCommunityPanel.split(JSplitPane.VERTICAL_SPLIT, postView, commentView, 0.59);
        right.setPreferredSize(new Dimension(570, 482));
        right.setMinimumSize(new Dimension(385, 316));
        add(CampusCommunityPanel.split(JSplitPane.HORIZONTAL_SPLIT, postList, right, 0.34), BorderLayout.CENTER);

        edit.addActionListener(event -> editPost(posts.getSelectedValue()));
        delete.addActionListener(event -> deletePost());
        favorite.addActionListener(event -> toggleFavorite());
        addComment.addActionListener(event -> addComment());
        deleteComment.addActionListener(event -> deleteComment());
        openLinked.addActionListener(event -> {
            var post = posts.getSelectedValue();
            if (post != null && post.scheduleId() != null) openSchedule.accept(post.scheduleId());
        });
        posts.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) showDetails(posts.getSelectedValue());
        });
        comments.addListSelectionListener(event -> showComment(comments.getSelectedValue()));
        section.addActionListener(event -> refresh());
        favoritesOnly.addActionListener(event -> refresh());
        CampusCommunityPanel.onTextChange(search, this::refresh);
        refresh();
    }

    void refresh() {
        var selected = posts.getSelectedValue();
        refresh(selected == null ? null : selected.id());
    }

    void showPost(UUID id) {
        resetFilters();
        refresh(id);
    }

    private void resetFilters() {
        section.setSelectedIndex(0);
        search.setText("");
        favoritesOnly.setSelected(false);
        refresh();
    }

    private void refresh(UUID preferred) {
        var entries = service.posts(selectedSection(), search.getText(), favoritesOnly.isSelected());
        boolean saved = favoritesOnly.isSelected();
        var plant = saved ? BotanicalArt.Plant.OSMANTHUS : BotanicalArt.Plant.CHRYSANTHEMUM;
        CampusTheme.plant(this, plant);
        board.update(saved ? "我的收藏" : "校园公告栏", LOCAL_NOTICE, plant);
        listTitle.setText((saved ? "收藏帖子" : "帖子") + "（" + entries.size() + "）");
        listTitle.setIcon(BotanicalArt.icon(plant, 24));
        postPage.showEntries(!entries.isEmpty());
        emptyStates.show(postEmpty, saved ? "favorites"
                : selectedSection() != null || !search.getText().isBlank() ? "search" : "board");
        CampusCommunityPanel.replaceRows(posts, entries);
        int index = 0;
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).id().equals(preferred)) { index = i; break; }
        }
        if (!entries.isEmpty()) {
            posts.setSelectedIndex(index);
            posts.ensureIndexIsVisible(index);
        } else {
            showDetails(null);
        }
    }

    private CampusCommunityData.Section selectedSection() {
        return section.getSelectedItem() instanceof CampusCommunityData.Section selected ? selected : null;
    }

    private void showDetails(CampusCommunityData.Post post) {
        boolean editable = post != null && service.writable();
        edit.setEnabled(editable);
        delete.setEnabled(editable);
        favorite.setEnabled(editable);
        addComment.setEnabled(editable);
        favorite.setText(post != null && post.favorite() ? "取消收藏" : "收藏帖子");
        story.update(post==null?"帖子详情":post.title(),post==null?"":post.nickname()+" · "+CampusCommunityPanel.publishedAt(post.publishedAt()));
        CampusCommunityPanel.showText(details, post == null ? "没有可显示的帖子。" :
                post.title() + "\n" + post.section() + "  ·  " + post.nickname() + "  ·  "
                        + CampusCommunityPanel.publishedAt(post.publishedAt()) + "\n\n" + post.body());
        var linked = post == null ? null : service.publishedSchedule(post);
        openLinked.setEnabled(linked != null && !service.privateCalendar());
        openLinked.setVisible(!service.privateCalendar());
        activityCard.setVisible(linked != null);
        CampusCommunityPanel.showText(activity, linked == null ? "" :
                "关联日程：" + linked.title() + "\n" + linked.date() + "  " + linked.timeRange()
                        + "\n地点：" + (linked.location().isBlank() ? "未填写" : linked.location()));
        CampusCommunityPanel.replaceRows(comments, post == null ? List.of() : post.comments());
        commentPage.showEntries(comments.getModel().getSize() > 0);
        if (comments.getModel().getSize() > 0) comments.setSelectedIndex(0);
        else showComment(null);
    }

    private void showComment(CampusCommunityData.Comment comment) {
        deleteComment.setEnabled(comment != null && service.writable());
        CampusCommunityPanel.showText(commentDetails, comment == null ? "暂无评论。" :
                comment.nickname() + "  ·  " + CampusCommunityPanel.publishedAt(comment.publishedAt())
                        + "\n\n" + comment.body());
    }

    private void editPost(CampusCommunityData.Post existing) {
        var title = new JTextField(existing == null ? "" : existing.title(), 30);
        var body = CampusCommunityPanel.input(existing == null ? "" : existing.body(), 9);
        var nickname = new JTextField(existing == null ? "" : existing.nickname(), 24);
        var group = new JComboBox<>(CampusCommunityData.Section.values());
        if (existing != null) group.setSelectedItem(existing.section());
        else if (selectedSection() != null) group.setSelectedItem(selectedSection());

        var linked = new JComboBox<ScheduleChoice>();
        linked.setPrototypeDisplayValue(new ScheduleChoice(null, "2026-11-23  09:00–10:00  校园活动名称"));
        linked.addItem(new ScheduleChoice(null, "不关联日程"));
        var linkable = service.privateCalendar() ? java.util.Optional.ofNullable(existing)
                .map(service::publishedSchedule).stream().toList() : service.schedules();
        for (var schedule : linkable) {
            var choice = new ScheduleChoice(schedule.id(), schedule.date() + "  " + schedule.timeRange()
                    + "  " + schedule.title());
            linked.addItem(choice);
            if (existing != null && schedule.id().equals(existing.scheduleId())) linked.setSelectedItem(choice);
        }
        var plant = BotanicalArt.Plant.MAGNOLIA;
        var form = new CampusCommunityPanel.Form(plant);
        form.section("帖子信息");
        form.field("标题", title);
        form.field("昵称（本地展示）", nickname);
        form.field("分区", group);
        group.setRenderer(CampusCommunityPanel.sectionRenderer());
        if (!service.privateCalendar() || !linkable.isEmpty()) form.field("关联已有日程", linked);
        else form.section("个人日历仅本档案可见，不能关联到论坛。");
        form.section("帖子内容");
        form.field("正文", new JScrollPane(body));
        Runnable updateLink = () -> linked.setEnabled(group.getSelectedItem() == CampusCommunityData.Section.EVENTS);
        group.addActionListener(event -> updateLink.run());
        updateLink.run();
        while (form.submit(this, existing == null ? "发布帖子" : "编辑帖子")) {
            var selected = (CampusCommunityData.Section) group.getSelectedItem();
            var choice = (ScheduleChoice) linked.getSelectedItem();
            UUID scheduleId = selected == CampusCommunityData.Section.EVENTS && choice != null ? choice.id() : null;
            try {
                String heading = title.getText(), text = body.getText(), author = nickname.getText();
                var saved = CampusDialogs.saving(this, () -> service.savePost(
                        existing == null ? null : existing.id(), heading, text, selected, author, scheduleId));
                showPost(saved.id());
                CampusCommunityPanel.saved(this, "帖子已保存在本机。", plant);
                return;
            } catch (java.io.IOException | SecurityException failure) {
                CampusCommunityPanel.saveError(this);
            } catch (IllegalArgumentException invalid) {
                CampusCommunityPanel.error(this, invalid.getMessage(), plant);
            }
        }
    }

    private void deletePost() {
        var post = posts.getSelectedValue();
        if (post == null) return;
        if (CampusCommunityPanel.confirm(this, "删除帖子「" + post.title() + "」和它的评论？", "删除帖子")
                && CampusCommunityPanel.save(this, () -> service.deletePost(post.id()))) refresh();
    }

    private void toggleFavorite() {
        var post = posts.getSelectedValue();
        if (post != null && CampusCommunityPanel.save(this, () -> service.toggleFavorite(post.id()))) {
            refresh(post.id());
            CampusCommunityPanel.saved(this, post.favorite() ? "已取消收藏。" : "已加入收藏。", BotanicalArt.Plant.OSMANTHUS);
        }
    }

    private void addComment() {
        var post = posts.getSelectedValue();
        if (post == null) return;
        var nickname = new JTextField(23);
        var comment = CampusCommunityPanel.input("", 5);
        var form = new CampusCommunityPanel.Form(BotanicalArt.Plant.GINKGO);
        form.field("昵称（本地展示）", nickname);
        form.field("评论", new JScrollPane(comment));
        while (form.submit(this, "发表评论")) {
            String author = nickname.getText(), content = comment.getText();
            if (CampusCommunityPanel.save(commentDetails, () -> service.addComment(post.id(), author, content))) {
                refresh(post.id());
                int last = comments.getModel().getSize() - 1;
                comments.setSelectedIndex(last);
                comments.ensureIndexIsVisible(last);
                return;
            }
        }
    }

    private void deleteComment() {
        var post = posts.getSelectedValue();
        var comment = comments.getSelectedValue();
        if (post == null || comment == null) return;
        if (CampusCommunityPanel.confirm(this, "删除「" + comment.nickname() + "」的评论？", "删除评论")
                && CampusCommunityPanel.save(this, () -> service.deleteComment(post.id(), comment.id()))) refresh(post.id());
    }

    private static String preview(String text) {
        String sample = text.length() > 170 ? text.substring(0, 169) + "…" : text;
        return sample.replaceAll("\\s+", " ").strip();
    }

    private record ScheduleChoice(UUID id, String label) {
        @Override public String toString() { return label; }
    }
}
