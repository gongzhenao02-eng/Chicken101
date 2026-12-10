import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.HyperlinkEvent;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.net.URI;

/** Searchable offline campus directory, with contextual entry points from places and people. */
public class ResourcePanel extends JPanel {
    private final JTextField search = new JTextField() {
        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g=(Graphics2D)graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(CampusTheme.GREEN);
            g.setStroke(new BasicStroke(1.8f));
            int y=getHeight()/2;
            g.drawOval(11,y-7,10,10);
            g.drawLine(20,y+2,25,y+7);
            if (getText().isEmpty() && !isFocusOwner()) {
                g.setColor(CampusTheme.QUIET);
                g.setFont(getFont());
                g.drawString("搜索服务、地点或关键词",34,y+5);
            }
            g.dispose();
        }
    };
    private final JLabel detailCategory = new JLabel();
    private final JComboBox<String> category = new JComboBox<>();
    private final DefaultListModel<SchoolResources.Entry> model = new DefaultListModel<>();
    private final JList<SchoolResources.Entry> results = new JList<>(model);
    private final JScrollPane resultScroll = new JScrollPane(results);
    private final JEditorPane detail = new JEditorPane();
    private final JScrollPane detailScroll = new JScrollPane(detail);
    private final JLabel scopeLabel = new JLabel("全部校园资源");
    private final JLabel countLabel = new JLabel();
    private final JButton clearScope = new JButton("查看全部");
    private final JButton addPlan = new JButton("加入计划");
    private final JButton navigate = new JButton("导航至此");
    private final JButton save = new JButton("收藏");
    private java.util.function.Predicate<SchoolResources.Entry> favorite = entry -> false;
    private java.util.function.Predicate<SchoolResources.Entry> canNavigate = entry -> false;
    private java.util.function.Consumer<SchoolResources.Entry> viewed = entry -> {};
    private final JButton openButton = new JButton("打开官网");
    private final JButton closeButton = new JButton("返回");
    private Runnable studySpacesAction;
    private String placeScope = "", npcScope = "";
    private int cardX, cardY, cardWidth, cardHeight;

    public ResourcePanel(Runnable closeAction) {
        CampusTheme.plant(this, BotanicalArt.Plant.FERN);
        setName("campus-resources");
        getAccessibleContext().setAccessibleName("校园资源 · Campus Resources");
        setOpaque(false); setLayout(null); setFocusCycleRoot(true);
        addMouseListener(new MouseAdapter() { });
        addMouseWheelListener(event -> event.consume());
        search.setName("resource-search");
        CampusTheme.field(search);
        search.setBorder(BorderFactory.createCompoundBorder(search.getBorder(),BorderFactory.createEmptyBorder(0,26,0,0)));
        detailCategory.setFont(CampusTheme.font(Font.BOLD,14));
        detailCategory.setForeground(CampusTheme.GREEN);
        detailCategory.setIconTextGap(9);
        add(detailCategory);
        search.getAccessibleContext().setAccessibleName("搜索资源、服务或关键词");
        search.setToolTipText("搜索：选课、写作、打印、报修、Canvas、WLS…");
        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent event) { refresh(); }
            public void removeUpdate(DocumentEvent event) { refresh(); }
            public void changedUpdate(DocumentEvent event) { refresh(); }
        });
        category.addItem("全部类别");
        SchoolResources.categories().forEach(category::addItem);
        CampusTheme.field(category);
        category.getAccessibleContext().setAccessibleName("资源类别");
        category.addActionListener(event -> refresh());
        add(search); add(category);
        scopeLabel.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,13));
        scopeLabel.setForeground(CampusTheme.QUIET); add(scopeLabel);
        CampusTheme.button(clearScope, CampusTheme.Action.SECONDARY);
        clearScope.addActionListener(event -> {
            placeScope = npcScope = ""; scopeLabel.setText("全部校园资源");
            clearScope.setEnabled(false); refresh();
        });
        add(clearScope);

        results.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        results.setBackground(CampusTheme.SURFACE);
        results.setFixedCellHeight(78);
        results.setVisibleRowCount(6);
        results.setCellRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list,Object value,int index,
                                                                     boolean selected,boolean focus) {
                JLabel label = (JLabel)super.getListCellRendererComponent(list,value,index,selected,focus);
                var entry = (SchoolResources.Entry)value;
                label.setIcon(FieldBadge.category(entry.category()));
                label.setIconTextGap(9);
                int textWidth = Math.max(72,(list.getWidth()-68)*3/4);
                label.setText("<html><div style='width:"+textWidth+"pt'><b>"+escape(entry.title())
                        +"</b><br><span style='font-size:10px'>"+escape(entry.category())+"</span></div></html>");
                label.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,13));
                label.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0,selected ? 4 : 0,1,0,selected ? CampusTheme.GREEN : CampusTheme.LINE),
                        BorderFactory.createEmptyBorder(5,selected ? 6 : 10,5,5)));
                label.setBackground(selected?CampusTheme.SKY:CampusTheme.SURFACE);
                label.setForeground(selected?CampusTheme.NAVY:CampusTheme.INK);
                label.setToolTipText(entry.summary());
                return label;
            }
        });
        results.addListSelectionListener(event -> { if(!event.getValueIsAdjusting()) showSelected(); });
        CampusTheme.styleScroll(resultScroll);
        resultScroll.setBorder(BorderFactory.createEmptyBorder());
        resultScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        add(resultScroll);

        detail.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES,Boolean.TRUE);
        detail.putClientProperty(JEditorPane.W3C_LENGTH_UNITS,Boolean.TRUE);
        detail.setContentType("text/html"); detail.setEditable(false); detail.setOpaque(false);
        detail.setBorder(BorderFactory.createEmptyBorder(12,20,12,14));
        detail.getAccessibleContext().setAccessibleName("资源简介、联系方式和官方来源");
        detail.addHyperlinkListener(event -> {
            if(event.getEventType()==HyperlinkEvent.EventType.ACTIVATED) openLink(URI.create(event.getDescription()));
            else if(event.getEventType()==HyperlinkEvent.EventType.ENTERED)
                detail.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            else detail.setCursor(Cursor.getDefaultCursor());
        });
        CampusTheme.styleScroll(detailScroll);
        detailScroll.setOpaque(false); detailScroll.getViewport().setOpaque(false);
        detailScroll.setBorder(BorderFactory.createEmptyBorder());
        detailScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        detailScroll.getVerticalScrollBar().setUnitIncrement(24);
        add(detailScroll);
        style(openButton,true); style(closeButton,false);
        openButton.addActionListener(event -> {
            var entry = results.getSelectedValue();
            if (entry == null) return;
            if (studySpacesAction != null && entry.id().equals(StudySpaces.RESOURCE_ID)) studySpacesAction.run();
            else openLink(entry.website());
        });
        openButton.setName("resource-open");
        closeButton.addActionListener(event -> closeAction.run());
        add(openButton); add(closeButton);
        style(navigate,true); style(save,false);
        navigate.setVisible(false); save.setVisible(false); addPlan.setVisible(false);
        style(addPlan,false); add(addPlan);
        navigate.setName("resource-navigate"); save.setName("resource-favorite");
        add(navigate); add(save);
        FieldBadge.ALL.install(clearScope);
        FieldBadge.WEB.install(openButton);
        FieldBadge.PIN.install(navigate);
        FieldBadge.STAR.install(save);
        FieldBadge.PLAN.install(addPlan);
        FieldBadge.CLOSE.install(closeButton);
        countLabel.setForeground(CampusTheme.QUIET);
        countLabel.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,12)); add(countLabel);
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE,0),"close");
        getActionMap().put("close",new AbstractAction() {
            @Override public void actionPerformed(ActionEvent event) { closeAction.run(); }
        });
        setVisible(false);
        refresh();
    }

    public void showResources(String place,String npc,String context) {
        placeScope=place; npcScope=npc;
        search.setText(""); category.setSelectedIndex(0);
        scopeLabel.setText(context.isEmpty()?"全部校园资源":context+" · 相关资源");
        clearScope.setEnabled(!place.isEmpty()||!npc.isEmpty());
        refresh(); setVisible(true); revalidate(); repaint();
        SwingUtilities.invokeLater(this::focusSearch);
    }
    public void focusSearch() { search.requestFocusInWindow(); }

    private void refresh() {
        String chosen=category.getSelectedIndex()>0?(String)category.getSelectedItem():"";
        model.clear();
        SchoolResources.search(search.getText(),chosen,placeScope,npcScope).forEach(model::addElement);
        countLabel.setText(model.size()+" 个资源 · 简介离线可读 · Esc: 返回");
        if(!model.isEmpty()) results.setSelectedIndex(0);
        else showSelected();
    }

    private void showSelected() {
        var entry=results.getSelectedValue();
        openButton.setText(entry != null && studySpacesAction != null && entry.id().equals(StudySpaces.RESOURCE_ID)
                ? "查看自习空间" : "打开官网");
        openButton.setEnabled(entry!=null);
        navigate.setEnabled(entry!=null && canNavigate.test(entry));
        navigate.setVisible(entry!=null && canNavigate.test(entry));
        save.setEnabled(entry!=null); addPlan.setEnabled(entry!=null);
        if (entry != null) save.setText(favorite.test(entry) ? "取消收藏" : "收藏");
        detailCategory.setIcon(entry == null ? FieldBadge.GUIDE : FieldBadge.category(entry.category()));
        detailCategory.setText(entry == null ? "资源检索" : entry.category());
        String body;
        if(entry==null) body="<h2>没有匹配的资源</h2><p>试试：选课、写作、打印、报修、Canvas、WLS。</p>";
        else body="<table width='100%' cellpadding='9' bgcolor='#dcebdd'><tr><td><h2>"+escape(entry.title())
                +"</h2></td></tr></table><p>"+escape(entry.summary())+"</p>"
                +(entry.places().isEmpty()?"":"<h3>相关地点</h3><p>"+escape(String.join(" · ",entry.places()))+"</p>")
                +(entry.email().isEmpty()?"":"<h3>联系部门</h3><p><a href='mailto:"+escape(entry.email())+"'>"
                    +escape(entry.email())+"</a></p>")
                +"<h3>官方入口</h3><p><a href='"+escape(entry.website().toString())+"'>"
                +"打开官方页面</a><br><span class='note'>"+escape(entry.website().getHost())+"</span></p>"
                +"<p class='note'>官方网站、预约和账户登录将在系统浏览器中打开。</p>"
                +"<p class='note'>核对日期："+entry.reviewed()+" · <a href='"+escape(entry.source().toString())
                +"'>查看官方来源</a></p>";
        detail.setText("<html><head><style>body{font-family:sans-serif;font-size:16px;color:#243443;}"
                +"h2{font-size:23px;color:#003A70;margin-top:8px;margin-bottom:16px;}"
                +"h3{font-size:15px;color:#246B52;margin-top:18px;margin-bottom:6px;}"
                +"p{margin-top:0;margin-bottom:12px;}a{color:#246B52;}.category{color:#246B52;font-size:13px;}"
                +".note{color:#4D605E;font-size:12px;}</style></head><body>"+body+"</body></html>");
        detail.setCaretPosition(0);
        revalidate(); repaint();
        if (entry != null && isVisible()) viewed.accept(entry);
    }

    void setStudySpacesAction(Runnable action) { studySpacesAction = action; }

    void companionActions(java.util.function.Consumer<SchoolResources.Entry> route,
                          java.util.function.Consumer<SchoolResources.Entry> saveAction,
                          java.util.function.Predicate<SchoolResources.Entry> state,
                          java.util.function.Predicate<SchoolResources.Entry> location,
                          java.util.function.Consumer<SchoolResources.Entry> detailViewed, java.util.function.Consumer<SchoolResources.Entry> plan) {
        favorite = state; canNavigate = location; viewed = detailViewed;
        navigate.addActionListener(e -> { if (results.getSelectedValue() != null) route.accept(results.getSelectedValue()); });
        save.addActionListener(e -> {
            if (results.getSelectedValue() != null) { saveAction.accept(results.getSelectedValue()); showSelected(); }
        });
        save.setVisible(true); addPlan.setVisible(true);
        addPlan.addActionListener(e -> { if (results.getSelectedValue() != null) plan.accept(results.getSelectedValue()); });
    }

    void selectEntry(SchoolResources.Entry wanted) {
        if (wanted == null) return;
        for (int i = 0; i < model.size(); i++) {
            if (!model.get(i).id().equals(wanted.id())) continue;
            results.setSelectedIndex(i);
            results.ensureIndexIsVisible(i);
            showSelected();
            return;
        }
    }

    @Override public void doLayout() {
        cardWidth=Math.min(1120,Math.max(400,getWidth()-64));
        cardHeight=Math.min(740,Math.max(320,getHeight()-64));
        cardX=(getWidth()-cardWidth)/2; cardY=(getHeight()-cardHeight)/2;
        search.setBounds(cardX+28,cardY+76,cardWidth-240,34);
        category.setBounds(cardX+cardWidth-196,cardY+76,168,34);
        scopeLabel.setBounds(cardX+30,cardY+116,cardWidth-180,20);
        clearScope.setBounds(cardX+cardWidth-152,cardY+9,64,60);
        int left=Math.min(320,cardWidth/3), top=cardY+148, height=cardHeight-237;
        resultScroll.setBounds(cardX+28,top,left,height);
        detailCategory.setBounds(cardX+left+55,top+4,cardWidth-left-96,37);
        detailScroll.setBounds(cardX+left+40,top+45,cardWidth-left-68,height-45);
        int right = cardX + cardWidth - 24;
        for (JButton action : new JButton[]{closeButton,openButton,navigate,save,addPlan}) {
            if (!action.isVisible()) {
                action.setBounds(cardX+24,cardY+cardHeight-78,68,65);
                continue;
            }
            right -= 68;
            action.setBounds(right,cardY+cardHeight-78,68,65);
        }
        countLabel.setBounds(cardX+28,cardY+cardHeight-51,Math.max(1,right-cardX-38),26);
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics); Graphics2D g=(Graphics2D)graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        CampusTheme.overlay(g, getWidth(), getHeight(), cardX, cardY, cardWidth, cardHeight, BotanicalArt.Plant.FERN);
        FieldBadge.GUIDE.paint(g,cardX+25,cardY+16,46);
        Rectangle listBox=resultScroll.getBounds(), page=detailScroll.getBounds();
        page.y-=45; page.height+=45;
        g.setColor(CampusTheme.SURFACE);
        g.fillRoundRect(page.x-3,page.y-3,page.width+6,page.height+6,18,18);
        g.setColor(CampusTheme.LINE);
        g.drawRoundRect(listBox.x-2,listBox.y-2,listBox.width+4,listBox.height+4,9,9);
        g.drawRoundRect(page.x-3,page.y-3,page.width+6,page.height+6,18,18);
        g.setFont(new Font(Font.SANS_SERIF,Font.BOLD,25));g.setColor(CampusTheme.NAVY);
        g.drawString("校园资源 · Campus Resources",cardX+82,cardY+42);
        g.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,12));g.setColor(CampusTheme.QUIET);
        g.drawString("搜索学校服务、学习支持和常用入口",cardX+83,cardY+62);
        g.dispose();
    }

    protected void openLink(URI uri) {
        openLink(uri, this);
    }

    void openLink(URI uri, Component owner) {
        if(!java.util.List.of("https","mailto").contains(uri.getScheme())) return;
        Desktop.Action action="mailto".equals(uri.getScheme())?Desktop.Action.MAIL:Desktop.Action.BROWSE;
        new SwingWorker<Void,Void>() {
            @Override protected Void doInBackground() throws Exception {
                if(!Desktop.isDesktopSupported()||!Desktop.getDesktop().isSupported(action))
                    throw new UnsupportedOperationException("System browser is unavailable");
                if(action==Desktop.Action.MAIL) Desktop.getDesktop().mail(uri); else Desktop.getDesktop().browse(uri);
                return null;
            }
            @Override protected void done() {
                try { get(); } catch(Exception exception) {
                    CampusDialogs.message(owner, "打开官方网页",
                            "无法启动系统浏览器。可复制此地址后重试。\n"+uri, CampusDialogs.Tone.ERROR);
                }
            }
        }.execute();
    }
    private static void style(JButton button,boolean primary) {
        CampusTheme.button(button, primary ? CampusTheme.Action.PRIMARY : CampusTheme.Action.SECONDARY);
    }
    private static String escape(String text) {
        return text.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;")
                .replace("'","&#39;").replace("\"","&quot;");
    }
}
