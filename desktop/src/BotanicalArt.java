import java.awt.*;
import java.awt.geom.*;
import javax.swing.Icon;

/** Original, resolution-independent botanical drawings for the local campus notebook. */
final class BotanicalArt {
    enum Plant {
        GARDEN("校园植物花园"), BAMBOO("竹"), ORCHID("兰"), PLUM("梅"), CHRYSANTHEMUM("菊"),
        GINKGO("银杏"), MAGNOLIA("玉兰"), OSMANTHUS("桂花"), LOTUS("荷花"), CAMELLIA("山茶"),
        FERN("蕨"), IVY("常春藤"), MAPLE("枫"), CLOVER("三叶草"), WILLOW("柳"), SPROUT("竹笋");

        final String name;
        Plant(String name) { this.name = name; }
    }

    private static final Color STEM = new Color(68, 111, 81);
    private static final Color LEAF = new Color(106, 151, 100);
    private static final Color LIGHT_LEAF = new Color(169, 189, 124);
    private static final Color VEIN = new Color(51, 94, 65, 125);
    private static final Color BRANCH = new Color(111, 82, 72);
    private static final Color ROSE = new Color(186, 99, 133);
    private static final Color SOFT_ROSE = new Color(243, 200, 207);
    private static final Color GOLD = new Color(205, 151, 52);
    private static final Color HONEY = new Color(245, 207, 115);
    private static final Color IVORY = new Color(255, 245, 224);

    private BotanicalArt() { }

    static Icon icon(Plant plant, int size) {
        return new Icon() {
            @Override public int getIconWidth() { return size; }
            @Override public int getIconHeight() { return size; }
            @Override public void paintIcon(Component owner, Graphics graphics, int x, int y) {
                draw(graphics, plant, x, y, size, size);
            }
        };
    }

    static void draw(Graphics graphics, Plant specimen, double x, double y, double width, double height) {
        if (width <= 0 || height <= 0) return;
        var g = (Graphics2D) graphics.create();
        double scale = Math.min(width / 128, height / 100);
        g.translate(x + (width - 128 * scale) / 2, y + (height - 100 * scale) / 2);
        g.scale(scale, scale);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        switch (specimen) {
            case GARDEN -> garden(g);
            case BAMBOO -> bamboo(g);
            case ORCHID -> orchid(g);
            case PLUM -> plum(g);
            case CHRYSANTHEMUM -> chrysanthemum(g);
            case GINKGO -> ginkgo(g);
            case MAGNOLIA -> magnolia(g);
            case OSMANTHUS -> osmanthus(g);
            case LOTUS -> lotus(g);
            case CAMELLIA -> camellia(g);
            case FERN -> fern(g);
            case IVY -> ivy(g);
            case MAPLE -> maple(g);
            case CLOVER -> clover(g);
            case WILLOW -> willow(g);
            case SPROUT -> sprout(g);
        }
        g.dispose();
    }

    private static void bamboo(Graphics2D g) {
        for (int[] cane : new int[][]{{54, -12, 7}, {83, 8, 9}, {102, -9, 6}}) {
            var b = (Graphics2D) g.create();
            b.translate(cane[0], 93);
            b.rotate(Math.toRadians(cane[1]));
            b.setColor(LEAF);
            b.fillRoundRect(-cane[2] / 2, -83, cane[2], 87, 5, 5);
            for (int y = -70; y < 0; y += 21) {
                line(b, STEM, 1.6f, -5, y, 0, y - 1, 5, y);
                line(b, STEM, 1.1f, 0, y, -14, y - 7, -28, y - 11);
                leaf(b, -15, y - 7, -33, y - 18, 3.3, LIGHT_LEAF);
                leaf(b, -18, y - 8, -33, y - 4, 3, LEAF);
                leaf(b, -25, y - 10, -46, y - 12, 3.3, STEM);
            }
            b.dispose();
        }
        leaf(g, 77, 44, 121, 53, 5, LEAF);
        leaf(g, 87, 48, 108, 60, 4, LIGHT_LEAF);
    }

    private static void plum(Graphics2D g) {
        line(g, BRANCH, 4, 13, 95, 37, 71, 64, 58, 107, 22, 119, 10);
        line(g, BRANCH, 2.1f, 46, 66, 47, 35, 36, 17);
        line(g, BRANCH, 1.9f, 65, 57, 91, 58, 112, 50);
        for (int[] bloom : new int[][]{{36, 18, 9}, {48, 38, 11}, {78, 46, 12}, {106, 24, 10}, {111, 50, 8}, {60, 63, 8}}) {
            blossom(g, bloom[0], bloom[1], bloom[2], 5, SOFT_ROSE, ROSE);
        }
        dot(g, 116, 12, 4, ROSE);
        dot(g, 30, 61, 3, SOFT_ROSE);
    }

    private static void orchid(Graphics2D g) {
        curve(g, STEM, 2.2f, 64, 79, 77, 50, 52, 29, 77, 19);
        curve(g, STEM, 1.6f, 62, 77, 53, 47, 29, 37, 33, 22);
        for (int[] bloom : new int[][]{{36, 27}, {56, 37}, {76, 16}, {86, 32}}) {
            var p = (Graphics2D) g.create();
            p.translate(bloom[0], bloom[1]);
            p.rotate((bloom[0] - 59) * .012);
            oval(p, -7, -12, 14, 15, SOFT_ROSE);
            oval(p, -14, -3, 16, 9, new Color(220, 170, 210));
            oval(p, -3, -3, 16, 9, new Color(229, 179, 217));
            leaf(p, 0, 1, -9, 10, 3, ROSE);
            leaf(p, 0, 1, 9, 10, 3, ROSE);
            oval(p, -4, 1, 8, 9, IVORY);
            dot(p, 0, 4, 2.2, GOLD);
            p.dispose();
        }
        leaf(g, 62, 82, 23, 58, 8, LEAF);
        leaf(g, 65, 83, 105, 60, 7, LIGHT_LEAF);
        leaf(g, 62, 83, 62, 54, 6, STEM);
        polygon(g, new Color(177, 120, 94), 50, 79, 79, 79, 74, 96, 54, 96);
        g.setColor(new Color(210, 154, 123));
        g.fillRoundRect(47, 76, 35, 6, 5, 5);
    }

    private static void chrysanthemum(Graphics2D g) {
        curve(g, STEM, 2.1f, 47, 95, 68, 64, 55, 55, 62, 38);
        curve(g, STEM, 1.5f, 54, 92, 77, 71, 91, 65, 98, 51);
        leaf(g, 55, 81, 23, 66, 6, LEAF);
        leaf(g, 58, 73, 83, 76, 6, LIGHT_LEAF);
        leaf(g, 78, 73, 112, 72, 5, STEM);
        rays(g, 62, 36, 23, HONEY, GOLD);
        rays(g, 100, 51, 14, new Color(241, 186, 154), new Color(175, 109, 83));
    }

    private static void ginkgo(Graphics2D g) {
        for (int[] fan : new int[][]{{53, 77, -29, 32}, {72, 72, 26, 29}, {89, 86, 50, 24}}) {
            var p = (Graphics2D) g.create();
            p.translate(fan[0], fan[1]);
            p.rotate(Math.toRadians(fan[2]));
            p.scale(fan[3] / 29.0, fan[3] / 29.0);
            var shape = new Path2D.Double();
            shape.moveTo(0, 0);
            shape.curveTo(-9, -5, -23, -12, -28, -29);
            shape.curveTo(-22, -39, -10, -40, -2, -36);
            shape.lineTo(1, -32);
            shape.curveTo(7, -41, 20, -38, 28, -29);
            shape.curveTo(22, -12, 9, -6, 0, 0);
            p.setColor(HONEY); p.fill(shape);
            p.setColor(GOLD); p.setStroke(new BasicStroke(1)); p.draw(shape);
            for (int side = -1; side <= 1; side += 2) {
                for (int i = 1; i < 5; i++) {
                    curve(p, GOLD, .65f, 0, -1, side * i, -13, side * i * 4, -21, side * i * 5.8, -34 + i);
                }
            }
            curve(p, STEM, 1.8f, 0, -3, -2, 7, 4, 12, 1, 19);
            p.dispose();
        }
    }

    private static void magnolia(Graphics2D g) {
        line(g, BRANCH, 3.5f, 27, 96, 59, 62, 87, 34, 99, 13);
        line(g, BRANCH, 2, 59, 62, 49, 41, 44, 24);
        for (int[] bloom : new int[][]{{49, 53, -25}, {83, 40, 25}, {100, 24, 20}}) {
            var p = (Graphics2D) g.create();
            p.translate(bloom[0], bloom[1]);
            p.rotate(Math.toRadians(bloom[2]));
            leaf(p, 0, 1, -17, -18, 6, SOFT_ROSE);
            leaf(p, 0, 1, 18, -19, 7, SOFT_ROSE);
            leaf(p, 0, 1, -8, -24, 7, IVORY);
            leaf(p, 0, 1, 5, -26, 7, new Color(254, 235, 241));
            dot(p, 0, -2, 4, ROSE);
            p.dispose();
        }
        leaf(g, 59, 63, 85, 62, 5, LEAF);
        leaf(g, 44, 28, 36, 6, 3.5, SOFT_ROSE);
    }

    private static void osmanthus(Graphics2D g) {
        line(g, BRANCH, 2.5f, 33, 95, 61, 62, 73, 39, 92, 13);
        for (int[] pair : new int[][]{{57, 67, 30, 34}, {60, 63, 106, 63}, {74, 37, 53, 17}, {79, 31, 115, 24}}) {
            leaf(g, pair[0], pair[1], pair[2], pair[3], 7, LEAF);
        }
        for (int[] group : new int[][]{{56, 59}, {81, 45}, {88, 22}}) {
            for (int i = 0; i < 6; i++) {
                double angle = i * Math.PI / 3;
                blossom(g, group[0] + 10 * Math.cos(angle), group[1] + 7 * Math.sin(angle),
                        4.8, 4, IVORY, GOLD);
            }
        }
    }

    private static void lotus(Graphics2D g) {
        oval(g, 22, 71, 89, 19, new Color(208, 231, 234));
        oval(g, 23, 76, 38, 9, LIGHT_LEAF);
        oval(g, 73, 73, 37, 10, LEAF);
        curve(g, STEM, 2.5f, 64, 82, 63, 68, 70, 58, 63, 48);
        for (int i = -3; i <= 3; i++) leaf(g, 64, 54, 64 + i * 10.5, 23 + 5 * Math.abs(i), 7,
                i % 2 == 0 ? IVORY : SOFT_ROSE);
        for (int i = -2; i <= 2; i++) leaf(g, 64, 56, 64 + i * 13, 41 - 3 * Math.abs(i), 6, SOFT_ROSE);
        oval(g, 58, 39, 12, 9, HONEY);
        line(g, STEM, .8f, 26, 86, 45, 88, 57, 86);
        line(g, STEM, .8f, 89, 89, 100, 88, 111, 87);
    }

    private static void camellia(Graphics2D g) {
        curve(g, BRANCH, 3, 26, 95, 58, 83, 71, 60, 94, 19);
        leaf(g, 45, 84, 12, 61, 9, STEM);
        leaf(g, 61, 73, 38, 42, 10, LEAF);
        leaf(g, 74, 56, 118, 63, 10, STEM);
        leaf(g, 89, 29, 118, 13, 7, LEAF);
        blossom(g, 75, 48, 24, 7, new Color(228, 146, 158), new Color(171, 81, 106));
        blossom(g, 76, 47, 14, 6, SOFT_ROSE, ROSE);
        dot(g, 76, 46, 4, HONEY);
        blossom(g, 98, 22, 8, 5, SOFT_ROSE, ROSE);
    }

    private static void fern(Graphics2D g) {
        curve(g, STEM, 2, 38, 95, 54, 68, 77, 50, 86, 13);
        for (int i = 0; i < 11; i++) {
            double x = 43 + 4 * i, y = 88 - 6.4 * i;
            double length = 24 - 1.3 * i;
            leaf(g, x, y, x - length, y - 7 - length / 3, 2.7, i % 2 == 0 ? LEAF : LIGHT_LEAF);
            leaf(g, x, y, x + length + 2, y - 13, 2.7, i % 2 == 0 ? LIGHT_LEAF : STEM);
        }
    }

    private static void ivy(Graphics2D g) {
        curve(g, STEM, 2, 9, 86, 27, 23, 82, 80, 120, 11);
        for (int[] segment : new int[][]{{37,53,-1},{57,58,1},{78,48,-1},{102,36,1}}) {
            int x=segment[0], y=segment[1], d=segment[2];
            polygon(g, d > 0 ? LEAF : LIGHT_LEAF, x, y, x - 13, y + d*8, x - 9, y+d*14,
                    x, y+d*27, x+8, y+d*14, x+15, y+d*7);
            line(g, VEIN, 1, x,y,x,y+d*19);
        }
    }

    private static void maple(Graphics2D g) {
        for (int[] f : new int[][]{{39, 57, -22, 29}, {84, 68, 24, 34}, {107, 35, 32, 18}}) {
            var p = (Graphics2D) g.create();
            p.translate(f[0], f[1]); p.rotate(Math.toRadians(f[2])); p.scale(f[3]/30.0,f[3]/30.0);
            polygon(p, f[0] == 39 ? GOLD : new Color(212, 139, 105),
                    0, 15, -23, 4, -28, -10, -11, -5, -12, -20, -6, -15, 0, -31,
                    6, -15, 12, -20, 11, -5, 28, -10, 23, 4);
            line(p, BRANCH, 1,0,-22,0,23);
            line(p,BRANCH,.8f,-20,-6,0,7,20,-6);
            p.dispose();
        }
    }

    private static void clover(Graphics2D g) {
        for (int[] f : new int[][]{{43, 60, 18}, {84, 39, 22}, {96, 67, 15}}) {
            curve(g, STEM, 1.7f, 67, 93, 69, 78, f[0], 74, f[0], f[1]);
            for (int i=0;i<3;i++) {
                double a = i*2*Math.PI/3 - Math.PI/2;
                leaf(g, f[0], f[1], f[0]+f[2]*Math.cos(a), f[1]+f[2]*Math.sin(a), f[2]*.38, i==0?LIGHT_LEAF:LEAF);
            }
            dot(g,f[0],f[1],2,STEM);
        }
    }

    private static void willow(Graphics2D g) {
        curve(g, BRANCH, 3, 22, 19, 58, 4, 94, 12, 112, 35);
        for (int i=0;i<6;i++) {
            int x=43+i*12, y=16+i*3;
            curve(g, STEM, 1.35f,x,y,x+19,y+21,x+7,y+44,x+8,y+65);
            for (int j=0;j<5;j++) {
                int stemX=x+6+(j<2?3*j:5), stemY=y+11+j*9;
                leaf(g,stemX,stemY,stemX+(j%2==0?9:-8),stemY+12,2.3,j%2==0?LEAF:LIGHT_LEAF);
            }
        }
    }

    private static void sprout(Graphics2D g) {
        oval(g, 24, 83, 80, 11, new Color(219, 216, 187));
        for (int[] stalk : new int[][]{{47,86,22,50}, {72,88,26,64}, {89,86,17,35}}) {
            int x=stalk[0], y=stalk[1], w=stalk[2], h=stalk[3];
            polygon(g, LEAF, x-w/2,y,x-w/2+2,y-h/2,x+3,y-h,x+w/2,y-h/2,x+w/2,y);
            line(g,STEM,1.5f,x-w/2,y-8,x+w/3,y-16);
            line(g,IVORY,1.5f,x-w/3,y-h/2,x+w/3,y-h/2-8);
        }
    }

    private static void garden(Graphics2D g) {
        oval(g, 6, 12, 116, 80, new Color(241, 236, 209));
        var left=(Graphics2D)g.create(); left.translate(-8,33); left.scale(.67,.64); fern(left); left.dispose();
        var right=(Graphics2D)g.create(); right.translate(48,34); right.scale(.67,.62); camellia(right); right.dispose();
        g.setColor(new Color(131, 151, 138));
        g.setStroke(new BasicStroke(1.2f));
        g.draw(new RoundRectangle2D.Double(32,46,49,26,2,2));
        line(g,STEM,1.4f,28,47,57,28,85,47);
        line(g,STEM,1,48,72,48,57,63,57,63,72);
        for (int i=0;i<3;i++) g.drawRect(36+i*17,49,6,6);
        line(g,STEM,1.2f,22,76,58,74,96,76);
        var front=(Graphics2D)g.create(); front.translate(19,59); front.scale(.48,.38); sprout(front); front.dispose();
    }

    private static void rays(Graphics2D g, double x, double y, double size, Color petals, Color ink) {
        for (int ring=0;ring<3;ring++) {
            int count=22-ring*4;
            for(int i=0;i<count;i++) {
                double a=2*Math.PI*(i+.4*ring)/count, r=size*(1-.24*ring);
                var p=(Graphics2D)g.create();
                p.translate(x,y); p.rotate(a);
                oval(p,r*.18,-r*.10,r*.88,r*.23,ring==1?IVORY:petals);
                curve(p,ink,.52f,r*.22,0,r*.50,1,r*.74,2,r*.98,0);
                p.dispose();
            }
        }
        dot(g,x,y,size*.18,ink);
        for(int i=0;i<8;i++) dot(g,x+Math.cos(i*Math.PI/4)*size*.1,y+Math.sin(i*Math.PI/4)*size*.1,1.1,HONEY);
    }

    private static void blossom(Graphics2D g,double x,double y,double size,int petals,Color fill,Color center) {
        var p=(Graphics2D)g.create();
        p.translate(x,y);
        for(int i=0;i<petals;i++) {
            p.rotate(2*Math.PI/petals);
            oval(p,-size*.33,-size*.99,size*.68,size*.94,fill);
            line(p,center,.55f,0,-size*.13,0,-size*.54);
        }
        dot(p,0,0,size*.17,center);
        p.dispose();
    }

    private static void leaf(Graphics2D g,double x,double y,double endX,double endY,double width,Color fill) {
        double dx=endX-x, dy=endY-y, length=Math.hypot(dx,dy);
        if(length==0) return;
        double nx=-dy*width/length, ny=dx*width/length;
        var p=new Path2D.Double();
        p.moveTo(x,y);
        p.curveTo(x+dx*.26+nx,y+dy*.26+ny,x+dx*.72+nx,y+dy*.72+ny,endX,endY);
        p.curveTo(x+dx*.71-nx,y+dy*.71-ny,x+dx*.27-nx,y+dy*.27-ny,x,y);
        g.setColor(fill); g.fill(p);
        line(g,VEIN,.55f,x,y,x+dx*.87,y+dy*.87);
    }

    private static void line(Graphics2D g,Color color,float weight,double... points) {
        var path=new Path2D.Double();
        path.moveTo(points[0],points[1]);
        for(int i=2;i<points.length;i+=2)path.lineTo(points[i],points[i+1]);
        g.setStroke(new BasicStroke(weight,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.setColor(color); g.draw(path);
    }

    private static void curve(Graphics2D g,Color color,float weight,double x,double y,double a,double b,
                              double c,double d,double endX,double endY) {
        g.setStroke(new BasicStroke(weight,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.setColor(color); g.draw(new CubicCurve2D.Double(x,y,a,b,c,d,endX,endY));
    }

    private static void polygon(Graphics2D g,Color color,double... points) {
        var path=new Path2D.Double();
        path.moveTo(points[0],points[1]);
        for(int i=2;i<points.length;i+=2)path.lineTo(points[i],points[i+1]);
        path.closePath(); g.setColor(color); g.fill(path);
    }

    private static void dot(Graphics2D g,double x,double y,double radius,Color color) {
        oval(g,x-radius,y-radius,radius*2,radius*2,color);
    }

    private static void oval(Graphics2D g,double x,double y,double w,double h,Color color) {
        g.setColor(color); g.fill(new Ellipse2D.Double(x,y,w,h));
    }
}
