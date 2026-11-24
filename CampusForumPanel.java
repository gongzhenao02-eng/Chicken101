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
    private final JLabel listTitle = new JLabel();
    private final JList<CampusCommunityData.Post> posts = CampusCommunityPanel.list(
            post -> (post.favorite() ? "★  " : "") + post.title() + "  ·  " + post.section(), 10);
    private final JTextArea details = CampusCommunityPanel.text();
    private final JTextArea activity = CampusCommunityPanel.text();
    private final JScrollPane activityScroll = new JScrollPane(activity);
    private final JList<CampusCommunityData.Comment> comments = CampusCommunityPanel.list(
            comment -> comment.nickname() + "  ·  " + CampusCommunityPanel.publishedAt(comment.publishedAt()), 4);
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

        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        section.setName("forum-section");
        search.setName("forum-search");
        posts.setName("forum-posts");
        details.setName("forum-post-details");
        comments.setName("forum-comments");
        activity.setName("forum-linked-schedule");

        var notice = new JLabel(LOCAL_NOTICE);
        notice.setForeground(CampusCommunityPanel.ACCENT);
        section.addItem(ALL_SECTIONS);
        for (var item : CampusCommunityData.Section.values()) section.addItem(item);
        var sectionLabel = new JLabel("分区");
        sectionLabel.setLabelFor(section);
        var searchLabel = new JLabel("帖子标题");
        searchLabel.setLabelFor(search);
        var reset = new JButton("清除筛选");
        reset.addActionListener(event -> resetFilters());
        var publish = new JButton("发布帖子");
        publish.addActionListener(event -> editPost(null));
        publish.setEnabled(service.writable());
        var header = new JPanel(new BorderLayout(0, 5));
        header.add(notice, BorderLayout.NORTH);
        header.add(CampusCommunityPanel.row(sectionLabel, section, searchLabel, search, favoritesOnly, reset, publish),
                BorderLayout.CENTER);
        add(header, BorderLayout.NORTH);

        var postList = new JPanel(new BorderLayout(0, 4));
        postList.add(listTitle, BorderLayout.NORTH);
        postList.add(new JScrollPane(posts), BorderLayout.CENTER);
        postList.setMinimumSize(new Dimension(185, 100));
        postList.setPreferredSize(new Dimension(285, 430));

        var postView = new JPanel(new BorderLayout(0, 5));
        postView.setBorder(BorderFactory.createTitledBorder("帖子详情"));
        var postText = new JScrollPane(details);
        postText.setMinimumSize(new Dimension(120, 94));
        postView.add(postText, BorderLayout.CENTER);
        var postFooter = new JPanel(new BorderLayout(0, 4));
        activity.setRows(3);
        activity.setBackground(postView.getBackground());
        activityScroll.setBorder(null);
        activityScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        postFooter.add(activityScroll, BorderLayout.CENTER);
        postFooter.add(CampusCommunityPanel.row(edit, delete, favorite, openLinked), BorderLayout.SOUTH);
        postView.add(postFooter, BorderLayout.SOUTH);

        var commentView = new JPanel(new BorderLayout(0, 4));
        commentView.setBorder(BorderFactory.createTitledBorder("评论"));
        var commentSplit = CampusCommunityPanel.split(JSplitPane.HORIZONTAL_SPLIT,
                new JScrollPane(comments), new JScrollPane(commentDetails), 0.50);
        commentView.add(commentSplit, BorderLayout.CENTER);
        commentView.add(CampusCommunityPanel.row(addComment, deleteComment), BorderLayout.SOUTH);

        var right = CampusCommunityPanel.split(JSplitPane.VERTICAL_SPLIT, postView, commentView, 0.65);
        right.setPreferredSize(new Dimension(575, 440));
        add(CampusCommunityPanel.split(JSplitPane.HORIZONTAL_SPLIT, postList, right, 0.31), BorderLayout.CENTER);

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
        listTitle.setText((favoritesOnly.isSelected() ? "收藏帖子" : "帖子") + "（" + entries.size() + "）");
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
        CampusCommunityPanel.showText(details, post == null ? "没有可显示的帖子。" :
                post.title() + "\n" + post.section() + "  ·  " + post.nickname() + "  ·  "
                        + CampusCommunityPanel.publishedAt(post.publishedAt()) + "\n\n" + post.body());
        var linked = post == null || post.scheduleId() == null ? null : service.schedule(post.scheduleId());
        openLinked.setEnabled(linked != null);
        activityScroll.setVisible(linked != null);
        CampusCommunityPanel.showText(activity, linked == null ? "" :
                "关联日程：" + linked.title() + "\n" + linked.date() + "  " + linked.timeRange()
                        + "\n地点：" + (linked.location().isBlank() ? "未填写" : linked.location()));
        CampusCommunityPanel.replaceRows(comments, post == null ? List.of() : post.comments());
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
        var body = CampusCommunityPanel.input(existing == null ? "" : existing.body(), 7);
        var nickname = new JTextField(existing == null ? "" : existing.nickname(), 24);
        var group = new JComboBox<>(CampusCommunityData.Section.values());
        if (existing != null) group.setSelectedItem(existing.section());
        else if (selectedSection() != null) group.setSelectedItem(selectedSection());

        var linked = new JComboBox<ScheduleChoice>();
        linked.setPrototypeDisplayValue(new ScheduleChoice(null, "2026-11-23  09:00–10:00  校园活动名称"));
        linked.addItem(new ScheduleChoice(null, "不关联日程"));
        for (var schedule : service.schedules()) {
            var choice = new ScheduleChoice(schedule.id(), schedule.date() + "  " + schedule.timeRange()
                    + "  " + schedule.title());
            linked.addItem(choice);
            if (existing != null && schedule.id().equals(existing.scheduleId())) linked.setSelectedItem(choice);
        }
        var form = new CampusCommunityPanel.Form();
        form.field("标题", title);
        form.field("正文", new JScrollPane(body));
        form.field("昵称（本地展示）", nickname);
        form.field("分区", group);
        form.field("关联已有日程", linked);
        Runnable updateLink = () -> linked.setEnabled(group.getSelectedItem() == CampusCommunityData.Section.EVENTS);
        group.addActionListener(event -> updateLink.run());
        updateLink.run();
        while (form.submit(this, existing == null ? "发布帖子" : "编辑帖子")) {
            var selected = (CampusCommunityData.Section) group.getSelectedItem();
            var choice = (ScheduleChoice) linked.getSelectedItem();
            UUID scheduleId = selected == CampusCommunityData.Section.EVENTS && choice != null ? choice.id() : null;
            try {
                var saved = service.savePost(existing == null ? null : existing.id(), title.getText(), body.getText(),
                        selected, nickname.getText(), scheduleId);
                showPost(saved.id());
                return;
            } catch (java.io.IOException | SecurityException failure) {
                CampusCommunityPanel.saveError(this);
            } catch (IllegalArgumentException invalid) {
                CampusCommunityPanel.error(this, invalid.getMessage());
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
        if (post != null && CampusCommunityPanel.save(this, () -> service.toggleFavorite(post.id()))) refresh(post.id());
    }

    private void addComment() {
        var post = posts.getSelectedValue();
        if (post == null) return;
        var nickname = new JTextField(23);
        var comment = CampusCommunityPanel.input("", 5);
        var form = new CampusCommunityPanel.Form();
        form.field("昵称（本地展示）", nickname);
        form.field("评论", new JScrollPane(comment));
        while (form.submit(this, "发表评论")) {
            if (CampusCommunityPanel.save(this, () -> service.addComment(post.id(), nickname.getText(), comment.getText()))) {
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

    private record ScheduleChoice(UUID id, String label) {
        @Override public String toString() { return label; }
    }
}
