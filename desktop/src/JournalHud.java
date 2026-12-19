import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.function.IntConsumer;
import javax.imageio.ImageIO;
import javax.swing.*;

/** A sparse overlay. The world owns every pixel between the visible controls. */
final class JournalHud extends JPanel {
    private static final BufferedImage ATLAS = atlas();
    private static BufferedImage atlas() {
        try (var in = GameAssets.open("dku-online/design/atlas.png")) {
            return ImageIO.read(in);
        } catch (Exception ex) { throw new IllegalStateException("Missing journal atlas",ex); }
    }
    private static final Path LANGUAGE = PlayerSession.root().resolve("language.txt");
    static boolean english = readLanguage();
    private static boolean readLanguage() {
        try { return Files.readString(LANGUAGE).trim().equals("en"); }
        catch (java.io.IOException absent) { return false; }
    }
    static void language(boolean value) {
        english=value;
        try {
            Files.createDirectories(LANGUAGE.getParent());
            Files.writeString(LANGUAGE,value?"en":"zh");
        } catch (java.io.IOException unsaved) { System.err.println("Language applies to this session only"); }
    }
    static String label(int id) { return (english?JournalData.EN:JournalData.ZH)[id]; }
    private final JButton[] slots = new JButton[JournalData.KEY.length];
    private final GamePanel game;
    private final IntConsumer dispatch;
    private final JPanel list = new JPanel(new GridLayout(0,2,10,10));
    private final JScrollPane scroll = new JScrollPane(list);
    private final JTextField filter = new JTextField();
    private final JLabel heading = new JLabel();
    private final JPanel sheet = new JPanel(new BorderLayout(12,12)) {
        protected void paintComponent(Graphics raw) {
            var g=CampusTheme.graphics(raw);
            g.clip(new java.awt.geom.RoundRectangle2D.Double(0,0,getWidth(),getHeight(),48,48));
            CampusTheme.paper(g,0,0,getWidth(),getHeight(),CampusTheme.CREAM);
            BotanicalArt.draw(g,BotanicalArt.Plant.LOTUS,getWidth()-170,2,122,72);
            g.dispose();
        }
    };
    private final boolean developer;
    private int page;
    private boolean compact,night,external;
    private long walking;
    private String who="",where="",hint="";
    private final Rectangle minimap = new Rectangle();
    private final JButton mapHit = new JButton();

    JournalHud(GamePanel game, boolean developer, IntConsumer dispatch) {
        this.game=game;
        this.developer=developer;
        this.dispatch=dispatch;
        setLayout(null);
        setOpaque(false);
        setName("journal-hud");
        for(int id=1;id<slots.length;id++) {
            JButton b=new Slot(id);
            slots[id]=b;
            b.setName("journal-"+JournalData.KEY[id]);
            b.setRolloverEnabled(true);
            b.setOpaque(false);
            b.setBorderPainted(false);
            b.setContentAreaFilled(false);
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            final int action=id;
            b.addActionListener(e->activate(action));
            b.setPreferredSize(new Dimension(160,54));
            if(id<=8)add(b);
        }
        mapHit.setName("journal-minimap");
        mapHit.setOpaque(false);
        mapHit.setContentAreaFilled(false);
        mapHit.setBorderPainted(false);
        mapHit.addActionListener(e->activate(2));
        add(mapHit);
        list.setOpaque(false);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(25);
        scroll.setBorder(null);
        sheet.setOpaque(false);
        sheet.setBorder(BorderFactory.createEmptyBorder(20,24,20,24));
        heading.setFont(CampusTheme.titleFont(24));
        heading.setForeground(CampusTheme.NAVY);
        var top=new JPanel(new BorderLayout(8,10));
        top.setOpaque(false);
        top.add(heading,BorderLayout.CENTER);
        top.add(slots[22],BorderLayout.EAST);
        CampusTheme.field(filter);
        filter.setPreferredSize(new Dimension(150,44));
        filter.getDocument().addDocumentListener(new javax.swing.event.DocumentListener(){
            public void insertUpdate(javax.swing.event.DocumentEvent e){populate();}
            public void removeUpdate(javax.swing.event.DocumentEvent e){populate();}
            public void changedUpdate(javax.swing.event.DocumentEvent e){populate();}
        });
        top.add(filter,BorderLayout.SOUTH);
        sheet.add(top,BorderLayout.NORTH);
        sheet.add(scroll);
        add(sheet,0);
        sheet.setVisible(false);
        addMouseListener(new MouseAdapter(){
            public void mousePressed(MouseEvent event){if(page!=0)close();}
        });
        sheet.addMouseListener(new MouseAdapter(){});
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke("ESCAPE"),"dismiss");
        getActionMap().put("dismiss",new AbstractAction(){
            public void actionPerformed(ActionEvent event){close();}
        });
        translate();
        setVisible(false);
    }
    private void translate() {
        for(int i=1;i<slots.length;i++){
            var b=slots[i];
            b.setText(label(i));
            b.getAccessibleContext().setAccessibleName(label(i));
            b.setToolTipText(label(i)+switch(i){case 2->" · Tab";case 8->" · Q";case 9->" · R";default->"";});
        }
        mapHit.setToolTipText(label(2)+" · Tab");
        mapHit.getAccessibleContext().setAccessibleName(label(2));
        filter.getAccessibleContext().setAccessibleName(label(21));
    }
    boolean opened(){return page!=0;}
    void focusFirst(){if(opened())slots[22].requestFocusInWindow();else slots[1].requestFocusInWindow();}
    void close(){
        int from=page;
        page=0;
        sheet.setVisible(false);
        game.clearInput();
        game.refreshJournal();
        if(from!=0&&!external)slots[from].requestFocusInWindow();
        else game.requestFocusInWindow();
    }
    void activate(int id) {
        if(id<=0||id>=slots.length||!game.journalAvailable())return;
        if((id==15||id==16)&&!developer)return;
        game.clearInput();
        if(id==22){close();return;}
        if(id==23){language(!english);translate();id=6;}
        if(id==1||id==3||id==4||id==5||id==6||id==21){
            page=id;
            heading.setText(label(page));
            filter.setVisible(id==21);
            filter.setText("");
            populate();
            sheet.setVisible(true);
            game.refreshJournal();
            if(id==21)filter.requestFocusInWindow();else focusFirst();
            return;
        }
        page=0;
        sheet.setVisible(false);
        game.requestFocusInWindow();
        dispatch.accept(id);
        game.refreshJournal();
    }
    private void populate() {
        int[] items=switch(page) {
            case 1->new int[]{7,18,10,21};
            case 3->new int[]{18,17,24,11};
            case 4->new int[]{10,9,21};
            case 5->new int[]{19,11};
            case 6->new int[]{20,23,12,13,21,15,16,14};
            default->new int[]{2,7,9,10,11,12,13,14,15,16,17,18,19,20,23,24};
        };
        list.removeAll();
        String q=filter.getText().strip().toLowerCase(java.util.Locale.ROOT);
        for(int id:items) {
            if((id==15||id==16)&&!developer)continue;
            if(!q.isEmpty()&&!(JournalData.ZH[id]+JournalData.EN[id]).toLowerCase(java.util.Locale.ROOT).contains(q))continue;
            if(id<=8) {
                var item=CampusTheme.button(label(id),CampusTheme.Action.PRIMARY,()->activate(id));
                item.setName("journal-link-"+JournalData.KEY[id]);
                item.setPreferredSize(new Dimension(140,54));
                list.add(item);
            }else list.add(slots[id]);
        }
        if(list.getComponentCount()==0)list.add(new JLabel(english?"No matching tools":"未找到功能"));
        list.revalidate();list.repaint();
        scroll.getViewport().setViewPosition(new Point());
        doLayout();
    }
    void sync(boolean active,boolean remote,boolean dark,boolean moving,String name,String location,String target,Rectangle map) {
        night=dark;
        external=remote;
        who=name; where=location;
        if(!hint.equals(target)) {
            hint=target;
            slots[8].setToolTipText(hint+" · Q");
            slots[8].getAccessibleContext().setAccessibleName(hint+" · Q");
        }
        minimap.setBounds(map);
        if(!moving)walking=0;
        else if(walking==0)walking=System.nanoTime();
        compact=walking!=0&&System.nanoTime()-walking>=2_000_000_000L;
        setVisible(active&&(!external||opened()));
        for(int i=1;i<=8;i++)slots[i].setVisible(!opened()&&(i!=8||!hint.isEmpty()));
        mapHit.setVisible(!opened()&&!map.isEmpty());
        mapHit.setBounds(map);
    }
    public boolean contains(int x,int y){
        if(opened())return true;
        for(Component c:getComponents())if(c.isVisible()&&c.getBounds().contains(x,y))return true;
        return false;
    }
    public void doLayout(){
        int w=getWidth(),h=getHeight(),m=w>=1024?JournalData.MARGIN:10;
        int unit=Math.min(english?96:JournalData.DOCK/5,(w-2*m)/5),bh=h<500?48:JournalData.HEIGHT;
        for(int i=1;i<=5;i++)slots[i].setBounds((w-unit*5)/2+(i-1)*unit,h-m-bh,unit,bh);
        slots[6].setBounds(m,m,w<365?100:w<768?142:w<1280?194:224,64);
        slots[7].setBounds(minimap.isEmpty()?w-m-50:minimap.x-70,m,50,50);
        slots[8].setBounds(w-m-96,h-m-bh-(w<780?72:0),96,64);
        int width=Math.min(530,w-20);
        int cols=width<420?1:2;
        ((GridLayout)list.getLayout()).setColumns(cols);
        int rows=(list.getComponentCount()+cols-1)/cols;
        int height=Math.min(h-20,112+(filter.isVisible()?54:0)+Math.max(rows,2)*64);
        sheet.setBounds((w-width)/2,(h-height)/2,width,height);
        sheet.doLayout();
    }
    protected void paintComponent(Graphics raw){
        var g=CampusTheme.graphics(raw);
        if(opened()){
            g.setColor(new Color(5,28,42,138));
            g.fillRect(0,0,getWidth(),getHeight());
        }else{
            Rectangle r=slots[1].getBounds();
            g.setColor(new Color(6,30,42,90));
            g.fillRoundRect(r.x-4,r.y+1,r.width*5+8,r.height+6,40,40);
            g.setColor(new Color(0xC89A50));
            g.fillRoundRect(r.x-2,r.y-2,r.width*5+4,r.height+4,38,38);
        }
        g.dispose();
    }
    private class Slot extends JButton {
        final int id;
        Slot(int id){this.id=id;}
        private void line(Graphics2D g,String s,int x,int y,int max,boolean center) {
            var metrics=g.getFontMetrics();
            if(metrics.stringWidth(s)>max){
                while(!s.isEmpty()&&metrics.stringWidth(s+"…")>max)s=s.substring(0,s.offsetByCodePoints(s.length(),-1));
                s+="…";
            }
            g.drawString(s,center?x-metrics.stringWidth(s)/2:x,y);
        }
        protected void paintComponent(Graphics raw){
            var g=CampusTheme.graphics(raw);
            int w=getWidth(),h=getHeight();
            boolean dock=id<=5, over=getModel().isRollover()||isFocusOwner();
            int y=getModel().isPressed()?2:0;
            g.translate(0,y);
            Color base=night?new Color(0x122e3a):new Color(0x123e45);
            g.setPaint(new GradientPaint(0,0,over?new Color(0x287b70):new Color(0x22595a),0,h,base));
            int arc=dock?34:Math.min(44,h-4);
            g.fillRoundRect(0,0,w,h,arc,arc);
            if(dock&&id>1)g.fillRect(0,0,w/2,h);
            if(dock&&id<5)g.fillRect(w/2,0,w-w/2,h);
            g.setColor(new Color(255,243,200,110));
            if(dock&&id>1)g.drawLine(0,12,0,h-12);
            if(!dock)g.drawRoundRect(1,1,w-3,h-3,arc,arc);
            if(isFocusOwner()||Boolean.getBoolean("dku.hits")){
                g.setColor(new Color(0x94f3d8));g.setStroke(new BasicStroke(3));
                g.drawRoundRect(3,3,w-7,h-7,22,22);
            }
            boolean hide=(compact&&!over&&dock)||h<50;
            int size=id==6?36:25;
            int ix=id==6?14:dock||id==7||id==8?w/2-size/2:12;
            int iy=dock&&!hide||id==8?8:(h-size)/2;
            int icon=(id-1)*64;
            g.drawImage(ATLAS,ix,iy,ix+size,iy+size,icon,0,icon+64,64,null);
            g.setColor(CampusTheme.CREAM);
            g.setFont(CampusTheme.font(Font.BOLD,english?13:15));
            if(id==6){
                line(g,who,60,27,w-70,false);
                g.setColor(new Color(0xafe5d7));g.setFont(CampusTheme.font(Font.PLAIN,12));
                line(g,where,60,47,w-70,false);
            }else if(id==8)line(g,"Q · "+hint,w/2,51,w-12,true);
            else if(dock&&!hide)line(g,label(id),w/2,54,w-6,true);
            else if(!dock&&id!=7)line(g,label(id),44,h/2+5,w-50,false);
            g.dispose();
        }
    }
}
