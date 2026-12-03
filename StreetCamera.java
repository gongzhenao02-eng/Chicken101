import java.awt.geom.Point2D;

/** Level pinhole camera. Quantities up to projection are horizontal world units. */
final class StreetCamera {
    static final double EYE=1.65*ModelCoordinateMapper.SCALE, NEAR=.42;
    double x,y,sin,cos,focal,center,horizon;
    int width,height;

    void set(CampusWorld world,Player player,double yaw,double zoom,int w,int h,double centerFraction){
        sin=Math.sin(yaw);cos=Math.cos(yaw);
        // Shorten the camera arm at a wall. The viewpoint stays on the player's side.
        double arm=0;
        for(double step=.55;step<=12;step+=.55) {
            double px=player.x-sin*step,py=player.y+cos*step;
            if(world.blocked(px,py,.25))break;
            arm=step;
        }
        x=player.x-arm*sin;y=player.y+arm*cos;
        width=w;height=h;center=w*centerFraction;horizon=h*.56;
        focal=h*.77*Math.max(.6,Math.min(1.65,zoom));
    }
    double depth(double wx,double wy){return (wx-x)*sin-(wy-y)*cos;}
    double side(double wx,double wy){return (wx-x)*cos+(wy-y)*sin;}
    Point2D pixel(double wx,double wy,double z){
        double d=depth(wx,wy);
        return d<NEAR?null:new Point2D.Double(center+focal*side(wx,wy)/d,horizon+focal*(EYE-z)/d);
    }
}
