import java.awt.*;
import java.awt.geom.*;
import java.util.stream.Stream;

/** Developer overlays are drawn in the same transformed ground plane as movement and map pins. */
final class MapCalibrationTool {
    enum Layer { OFF, PLANS, INTERACTIONS, TERRAIN }
    private Layer layer = Layer.OFF;
    boolean active(){return layer!=Layer.OFF;}

    String next() {
        layer = Layer.values()[(layer.ordinal()+1)%Layer.values().length];
        return switch(layer) {
            case OFF -> "校准图层已关闭";
            case PLANS -> "青绿 模型首层 · 蓝 模型上层 · 白 现有占地 · 红虚线 旧图 · 黄 长轴";
            case INTERACTIONS -> "橙 碰撞 · 绿 门外落脚点 · 紫金 建筑交互与地图标记";
            case TERRAIN -> "模型地表边线 · 网格每格 25 米";
        };
    }

    void draw(Graphics2D graphics, CampusWorld world, Rectangle2D view) {
        if (layer==Layer.OFF) return;
        Graphics2D g=(Graphics2D)graphics.create();
        try {
            float unit=(float)(1/Math.max(.01,Math.hypot(g.getTransform().getScaleX(),g.getTransform().getShearY())));
            g.setFont(new Font(Font.SANS_SERIF,Font.BOLD,12).deriveFont(11*unit));
            g.setStroke(new BasicStroke(1.2f*unit));
            if (layer==Layer.TERRAIN) {
                for(var patch:CampusGeometryData.grounds()) {
                    if (!patch.shape().intersects(view)) continue;
                    g.setColor(patch.kind().equals("water") ? Color.CYAN : new Color(159,70,166,205));
                    g.draw(patch.shape());
                }
                g.setColor(new Color(0,58,112,105));
                double step=25*ModelCoordinateMapper.SCALE;
                var zero=ModelCoordinateMapper.point(0,0);
                for(double x=zero.x+Math.floor((view.getMinX()-zero.x)/step)*step;x<view.getMaxX();x+=step)
                    g.draw(new Line2D.Double(x,view.getMinY(),x,view.getMaxY()));
                for(double y=zero.y+Math.floor((view.getMinY()-zero.y)/step)*step;y<view.getMaxY();y+=step)
                    g.draw(new Line2D.Double(view.getMinX(),y,view.getMaxX(),y));
                return;
            }
            if (layer==Layer.INTERACTIONS) {
                world.drawCollision(g,view);
                for (var door:world.doors) {
                    g.setColor(new Color(137,53,155));
                    g.draw(new Line2D.Double(door.x(),door.y(),door.outsideX(),door.outsideY()));
                    g.setColor(new Color(30,173,82));
                    g.fill(new Ellipse2D.Double(door.outsideX()-1.8,door.outsideY()-1.8,3.6,3.6));
                }
                g.setColor(new Color(154,54,169));
                for (var place:world.places) {
                    for(Shape s:place.calibrationAreas()) if(s.intersects(view)) g.draw(s);
                    g.draw(new Ellipse2D.Double(place.x-2,place.y-2,4,4));
                }
                return;
            }
            var stroke=new BasicStroke(1.1f*unit);
            var legacyStroke=new BasicStroke(1.3f*unit,BasicStroke.CAP_BUTT,BasicStroke.JOIN_ROUND,10,
                    new float[]{5*unit,4*unit},0);
            for (var b:Stream.concat(world.buildings.stream(),Stream.of(world.pavilion)).toList()) {
                var entry=CampusGeometryData.layer(b);
                drawPlan(g,view,stroke,legacyStroke,entry,b.legacyShape,b.shape);
            }
            var tower=CampusGeometryData.entry("Tower");
            var c=tower.center();
            var oldFeet=new Area(new Rectangle2D.Double(c.x-17,c.y-3,9,7));
            oldFeet.add(new Area(new Rectangle2D.Double(c.x+8,c.y-3,9,7)));
            drawPlan(g,view,stroke,legacyStroke,tower,oldFeet,tower.footprint());
        } finally { g.dispose(); }
    }

    private static void drawPlan(Graphics2D g,Rectangle2D view,Stroke stroke,Stroke previous,
                                 CampusGeometryData.Entry entry,Shape legacy,Shape current) {
        if (!entry.outline().intersects(view) && !legacy.intersects(view)) return;
        g.setStroke(previous);g.setColor(new Color(202,48,71,205));g.draw(legacy);
        g.setStroke(stroke);g.setColor(new Color(26,161,125,95));g.fill(entry.footprint());
        g.setColor(new Color(33,103,201));g.draw(entry.outline());
        g.setColor(Color.WHITE);g.draw(current);
        var c=entry.center();
        g.setColor(new Color(243,183,54));
        g.fill(new Ellipse2D.Double(c.x-1.6,c.y-1.6,3.2,3.2));
        g.draw(new Line2D.Double(c.x,c.y,c.x+15*Math.cos(entry.angle()),c.y+15*Math.sin(entry.angle())));
        g.setColor(new Color(0,53,90));g.drawString(entry.id(),(float)c.x+2,(float)c.y-2);
    }
}
