import java.awt.*;
import java.awt.geom.*;

/** Ground lines drive the feet collision, post positions and front-to-back drawing of each rail. */
record CampusRail(double ax, double ay, double bx, double by, Material material) {
    enum Material { TIMBER, FENCE, NET, PERIMETER }
    private static final Color WOOD = new Color(105, 75, 64), WARM_EDGE = new Color(217, 173, 131);
    private static final Color STEEL = new Color(74, 98, 96), WIRE = new Color(79, 104, 101, 144);
    private static final Color TAPE = new Color(231, 226, 202);

    Shape footprint() {
        return new BasicStroke(material == Material.TIMBER ? .54f : .36f, BasicStroke.CAP_ROUND,
                BasicStroke.JOIN_ROUND).createStrokedShape(new Line2D.Double(ax, ay, bx, by));
    }

    void paint(Graphics2D g, double feetY, Rectangle2D view) {
        double h = switch (material) { case TIMBER -> 2.4; case NET -> 2.3; case FENCE -> 5; case PERIMETER -> 2.9; };
        double minY = Math.min(ay, by), maxY = Math.max(ay, by);
        if (feetY >= maxY || !view.intersects(Math.min(ax,bx)-1, minY-h-1,
                Math.abs(ax-bx)+2, maxY-minY+h+2)) return;
        double start = 0, end = 1;
        if (feetY > minY) {
            double cross = (feetY-ay)/(by-ay);
            if (ay < by) start = cross; else end = cross;
        }
        boolean timber = material == Material.TIMBER;
        double length = Point2D.distance(ax,ay,bx,by);
        int spans = Math.max(1, (int)Math.round(length/(timber ? 6.3 : 9.5)));
        for (int i=0; i<=spans; i++) {
            double t = (double)i/spans;
            if (t < start || t > end || material == Material.NET && i != 0 && i != spans) continue;
            double x = ax+(bx-ax)*t, y = ay+(by-ay)*t;
            line(g,timber ? WOOD : STEEL,timber ? .62f : .46f,x,y,x,y-h-.22);
            line(g,timber ? WARM_EDGE : TAPE,.18f,x-.13,y-.1,x-.13,y-h-.25);
        }
        double x1 = ax+(bx-ax)*start, y1 = ay+(by-ay)*start;
        double x2 = ax+(bx-ax)*end, y2 = ay+(by-ay)*end;
        if (material == Material.PERIMETER) {
            line(g,STEEL,.35f,x1,y1-h,x2,y2-h);
            line(g,WARM_EDGE,.13f,x1,y1-h-.12,x2,y2-h-.12);
            line(g,STEEL,.19f,x1,y1-h*.44,x2,y2-h*.44);
        } else if (timber) {
            line(g,WOOD,.48f,x1,y1-h,x2,y2-h);
            line(g,WARM_EDGE,.18f,x1,y1-h-.16,x2,y2-h-.16);
            line(g,WOOD,.31f,x1,y1-h*.48,x2,y2-h*.48);
        } else {
            // Shallow perspective keeps wire permeable. The rail remains visible edge-on.
            line(g,material == Material.NET ? TAPE : STEEL,.34f,x1,y1-h,x2,y2-h);
            line(g,WIRE,.19f,x1,y1-.24,x2,y2-.24);
            line(g,WIRE,.14f,x1,y1-h*.48,x2,y2-h*.48);
            if (Math.abs(ax-bx) > 2) {
                // Keep wires readable over a moving lawn. Anchor the spacing to the rail in world space.
                double pixelsPerUnit = Math.hypot(g.getTransform().getScaleX(),g.getTransform().getShearY());
                if(pixelsPerUnit<2.2)return;
                int cells = Math.max(1,(int)Math.round(length/(material==Material.FENCE?3.25:2.25)));
                for(int i=0;i<cells;i++) {
                    double from=(double)i/cells, to=(i+1.0)/cells;
                    if(from<start || to>end) continue;
                    double x=ax+(bx-ax)*from,y=ay+(by-ay)*from;
                    double nextX=ax+(bx-ax)*to,nextY=ay+(by-ay)*to;
                    line(g,WIRE,.18f,x,y-h,nextX,nextY-.25);
                    line(g,WIRE,.18f,x,y-.25,nextX,nextY-h);
                }
            }
        }
    }

    private static void line(Graphics2D g,Color c,float width,double x,double y,double xx,double yy) {
        g.setColor(c);
        g.setStroke(new BasicStroke(width,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(x,y,xx,yy));
    }
}
