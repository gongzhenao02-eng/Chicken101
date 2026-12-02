import java.awt.*;
import java.awt.geom.Path2D;
import javax.swing.*;
import javax.swing.plaf.basic.BasicButtonUI;

/** Small enamel pins for campus tools. All artwork is drawn in a 48-unit circle. */
enum FieldBadge implements Icon {
    NEWS("公告",0xf3bd98), GUIDE("资源",0xa6d8b8), STUDY("自习",0xf2d080),
    CALENDAR("日历论坛",0xb4cce7), MUSIC("音乐",0xd2bee2), CREDITS("鸣谢",0xf1b9b5),
    RESTART("新游戏",0xf2c4a7), TOOLS("开发",0xc5cbdc), EXIT("退出登录",0xe3c3bf),
    TASKS("任务",0xc6d8a3), JOURNAL("我的校园",0xa1d4cb), ORBIT("星球讨论区",0x464773),
    PIN("导航",0xb3d5dc), WEB("官网",0xb2d4ed), STAR("收藏",0xf2ce81),
    HOME("住宿",0xe4bc9f), HEALTH("健康",0xf0b5be), FOOD("餐饮",0xe2c4a5),
    DEVICE("系统",0xb8cdeb), CLOSE("返回",0xced6dc), PLAN("计划",0xbfd7ae), ALL("全部资源",0xc1d9c0);

    final String title;
    final Color glaze;
    FieldBadge(String title,int rgb) { this.title=title; this.glaze=new Color(rgb); }
    public int getIconWidth() { return 34; }
    public int getIconHeight() { return 34; }
    public void paintIcon(Component c,Graphics g,int x,int y) { paint((Graphics2D)g,x,y,34); }

    static FieldBadge category(String category) {
        return switch (category) {
            case "学习与教务" -> STUDY;
            case "图书馆与创作" -> JOURNAL;
            case "IT与校园系统" -> DEVICE;
            case "健康与运动" -> HEALTH;
            case "住宿与生活" -> HOME;
            case "出行与访客" -> PIN;
            case "餐饮与校园服务" -> FOOD;
            case "生涯与活动" -> CALENDAR;
            default -> GUIDE;
        };
    }

    void install(JButton b) {
        b.setUI(new PinUI(this));
        b.setOpaque(false);
        b.setContentAreaFilled(false);
        b.setBorder(BorderFactory.createEmptyBorder());
        b.setFocusable(true);
        b.setRolloverEnabled(true);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        if (b.getToolTipText()==null) b.setToolTipText(b.getText());
        b.getAccessibleContext().setAccessibleName(title+" · "+b.getText());
        b.addPropertyChangeListener("text", e -> b.getAccessibleContext().setAccessibleName(title+" · "+b.getText()));
    }

    private static final class PinUI extends BasicButtonUI {
        final FieldBadge badge;
        PinUI(FieldBadge badge) { this.badge=badge; }
        @Override public void paint(Graphics graphics,JComponent c) {
            JButton b=(JButton)c;
            Graphics2D g=(Graphics2D)graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            String label=badge.title;
            if (badge==MUSIC && !"Music: On".equals(b.getText())) label="Music: Off".equals(b.getText())?"音乐关":"音乐异常";
            if (badge==STAR || badge==WEB || badge==PLAN || badge==PIN || badge==CLOSE || badge==ALL) label=b.getText();
            int d=Math.min(46,Math.min(c.getWidth()-4,c.getHeight()-18));
            int x=(c.getWidth()-d)/2, y=b.getModel().isPressed()?3:1;
            if (!b.isEnabled()) g.setComposite(AlphaComposite.SrcOver.derive(.53f));
            FieldBadge drawing = badge==WEB && "查看自习空间".equals(label) ? STUDY : badge;
            drawing.paint(g,x,y,d);
            if (badge==STAR && "取消收藏".equals(label)) {
                g.setColor(CampusTheme.GREEN); g.fillOval(x+d-15,y+d-16,14,14);
                g.setColor(Color.WHITE); shape(g,false,x+d-12,y+d-9,x+d-9,y+d-6,x+d-4,y+d-12);
            }
            if (b.hasFocus() || b.getModel().isRollover()) {
                g.setColor(CampusTheme.NAVY); g.setStroke(new BasicStroke(2)); g.drawOval(x,y,d-1,d-1);
            }
            if (badge==MUSIC && !"Music: On".equals(b.getText())) {
                g.setColor(CampusTheme.RED); g.setStroke(new BasicStroke(2)); g.drawLine(x+d/4,y+3*d/4,x+3*d/4,y+d/4);
            }
            g.setFont(CampusTheme.font(Font.BOLD,11));
            int w=g.getFontMetrics().stringWidth(label)+8;
            int cy=y+d-1;
            g.setColor(CampusTheme.CREAM); g.fillRoundRect((c.getWidth()-w)/2,cy,w,15,10,10);
            g.setColor(CampusTheme.INK); g.drawString(label,(c.getWidth()-w)/2+4,cy+11);
            g.dispose();
        }
    }

    private static void shape(Graphics2D g,boolean filled,int... coords) {
        Path2D.Double path=new Path2D.Double();
        path.moveTo(coords[0],coords[1]);
        for (int i=2;i<coords.length;i+=2) path.lineTo(coords[i],coords[i+1]);
        if (filled) { path.closePath(); g.fill(path); } else g.draw(path);
    }
    void paint(Graphics2D original,int x,int y,int size) {
        Graphics2D g=(Graphics2D)original.create();
        g.translate(x,y); g.scale(size/48.0,size/48.0);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(CampusTheme.INK); g.fillOval(1,2,46,46);
        g.setColor(glaze); g.fillOval(2,1,44,44);
        g.setColor(CampusTheme.CREAM); g.drawOval(5,4,38,38);
        g.setStroke(new BasicStroke(2.4f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.setColor(CampusTheme.INK);
        switch(this) {
            case ORBIT -> {
                g.setColor(new Color(0xbbccec)); g.fillOval(14,14,20,20);
                g.setColor(new Color(0x8695c7)); g.fillArc(14,14,20,20,200,155);
                g.rotate(-.37,24,24);
                g.setColor(new Color(0xffda94)); g.drawArc(7,18,34,12,150,240);
                g.fillOval(34,12,3,3);
            }
            case ALL -> { for (int i=0;i<4;i++) g.fillRoundRect(13+(i%2)*13,13+(i/2)*13,10,10,3,3); }
            case NEWS -> { shape(g,true,12,20,20,20,33,13,33,31,20,26,12,26); shape(g,false,17,27,19,34,23,34,21,28); g.drawLine(36,19,38,17); }
            case GUIDE -> { shape(g,false,10,15,19,12,28,17,37,14,37,33,28,36,19,31,10,34,10,15); g.drawLine(19,13,19,30); g.drawLine(28,18,28,34); }
            case STUDY -> { shape(g,true,13,23,18,13,26,17,26,23); shape(g,false,24,15,30,13,33,17,27,30,27,34); g.drawLine(19,35,34,35); }
            case CALENDAR, PLAN -> { g.drawRoundRect(12,15,23,18,3,3); g.drawLine(13,20,34,20); g.drawLine(17,12,17,17);g.drawLine(29,12,29,17);
                if(this==PLAN){g.drawLine(24,23,24,30);g.drawLine(21,26,27,26);} else {g.setColor(CampusTheme.CREAM);g.fillRoundRect(23,24,14,9,4,4);g.setColor(CampusTheme.INK);g.drawRoundRect(23,24,14,9,4,4);shape(g,true,25,32,25,37,30,33);} }
            case MUSIC -> { shape(g,false,18,31,18,17,32,13,32,28);g.fillOval(11,28,9,7);g.fillOval(25,25,9,7);g.drawLine(19,20,31,17); }
            case CREDITS -> { g.drawOval(16,10,16,16);shape(g,true,18,26,16,36,22,33,24,37,25,27);shape(g,true,25,27,29,36,31,32,35,33,30,24);g.fillOval(21,15,6,6); }
            case RESTART -> {g.drawArc(12,13,24,22,145,265);shape(g,true,10,13,11,23,20,20);shape(g,true,22,20,22,29,29,24);}
            case TOOLS -> {g.drawLine(15,33,29,19);g.drawArc(24,10,12,12,145,240);g.drawLine(15,15,31,32);g.fillRoundRect(12,11,6,9,2,2);}
            case EXIT, CLOSE -> {g.drawLine(13,13,13,34);g.drawLine(13,13,23,13);g.drawLine(13,34,23,34);shape(g,false,20,24,36,24,30,17);g.drawLine(36,24,30,30);}
            case TASKS -> {g.drawRoundRect(14,13,21,23,3,3);g.fillRoundRect(19,10,11,6,2,2);shape(g,false,18,24,22,28,30,20);}
            case JOURNAL -> {shape(g,false,10,15,17,14,24,18,31,14,38,15,38,32,31,31,24,35,17,31,10,32,10,15);g.drawLine(24,19,24,34);}
            case WEB -> {g.drawOval(11,11,26,26);g.drawOval(18,11,12,26);g.drawLine(12,24,36,24);}
            case PIN -> {g.fillOval(15,11,18,18);shape(g,true,16,23,24,37,32,23);g.setColor(CampusTheme.CREAM);g.fillOval(21,17,6,6);}
            case STAR -> shape(g,true,24,10,28,19,38,20,30,27,32,37,24,32,15,37,17,27,10,20,20,19);
            case HOME -> {shape(g,false,10,24,24,12,38,24);g.drawRect(15,23,18,12);g.drawRect(22,27,5,8);}
            case HEALTH -> {g.fillRoundRect(20,11,8,25,2,2);g.fillRoundRect(12,19,24,8,2,2);}
            case FOOD -> {g.drawArc(11,18,26,15,180,180);g.drawLine(10,24,38,24);g.drawLine(18,35,30,35);g.drawLine(24,21,31,11);g.drawLine(29,21,36,12);}
            case DEVICE -> {g.drawRoundRect(11,13,26,18,3,3);g.drawLine(24,31,24,35);g.drawLine(18,35,30,35);}
        }
        g.dispose();
    }
}
