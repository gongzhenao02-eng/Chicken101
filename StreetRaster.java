import java.awt.image.*;
import java.util.Arrays;

/** Software depth buffer shared by surveyed triangles, campus furniture and actors. */
final class StreetRaster {
    final BufferedImage image;
    final int[] pixels;
    final float[] depth;
    final int w,h;
    final StreetCamera camera;
    private boolean glassSurface,nightGlass;
    private float[] side=new float[0],forward=new float[0],screenX=new float[0],screenY=new float[0],inv=new float[0];
    private final double[] clipX=new double[4],clipY=new double[4],clipZ=new double[4];
    private final double[] inputX=new double[3],inputY=new double[3],inputZ=new double[3];
    StreetRaster(StreetCamera camera,int w,int h){
        this.camera=camera;this.w=w;this.h=h;
        image=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        pixels=((DataBufferInt)image.getRaster().getDataBuffer()).getData();depth=new float[w*h];
    }
    static int mix(int a,int b,int t){
        int u=256-t;
        return (((((a&0xff00ff)*u+(b&0xff00ff)*t)>>>8)&0xff00ff)
                |((((a&0xff00)*u+(b&0xff00)*t)>>>8)&0xff00));
    }
    void landscape(int[] ground,int gw,int gh,boolean night){
        var c=camera;
        int sky=night?0x192945:0x78afce,mist=night?0x546578:0xe8ece0;
        for(int j=0;j<h;j++){
            int start=j*w;
            if(j+.5<=c.horizon){
                double v=j/c.horizon;
                int color=mix(sky,mist,(int)(230*v));
                // Soft cirrus bands track the viewing direction when the player turns.
                for(int i=0;i<w;i++){
                    double longitude=c.sin*1.67+c.cos*(i-c.center)/c.focal;
                    double wave=v+.038*Math.sin(longitude*4.3)+.022*Math.sin(longitude*10.4+v*5);
                    double streak=Math.max(0,1-Math.abs(wave-.54)*24)+Math.max(0,1-Math.abs(wave-.63)*43);
                    pixels[start+i]=mix(color,night?0x8b96a2:0xfcf4dd,(int)(streak*(night?12:45)));
                }
                Arrays.fill(depth,start,start+w,0);continue;
            }
            double d=c.focal*StreetCamera.EYE/(j+.5-c.horizon);
            double scale=d/c.focal;
            double wx=c.x+c.sin*d+(.5-c.center)*c.cos*scale,wy=c.y-c.cos*d+(.5-c.center)*c.sin*scale;
            int fog=(int)Math.min(235,d*.26);
            for(int i=0;i<w;i++,wx+=c.cos*scale,wy+=c.sin*scale){
                int gx=(int)Math.floor(wx),gy=(int)Math.floor(wy);
                int color=0x94ac82;
                if(gx>=0 && gy>=0 && gx<gw && gy<gh)color=ground[gx+gy*gw];
                color=LibraryPaving.sample(wx,wy,color);
                // Fine grain anchored to the paving and grass, faded before it aliases.
                if(d<65) {
                    int seed=((int)Math.floor(wx*6)*73856093)^((int)Math.floor(wy*6)*19349663);
                    color=mix(color,(seed&1)==0?0x424b47:0xf4edcc,(int)((1-d/65)*(seed>>>28)));
                }
                if(night)color=mix(color,0x192c44,177);
                pixels[start+i]=mix(color,mist,fog);depth[start+i]=(float)(1/d);
            }
        }
    }
    void model(StreetMesh cell,boolean night){
        var c=camera;
        double distance=c.depth(cell.centerX,cell.centerY),sideways=c.side(cell.centerX,cell.centerY);
        double extent=Math.max(c.center,w-c.center)/c.focal;
        if(distance+cell.radius<StreetCamera.NEAR || distance-cell.radius>650 ||
                Math.abs(sideways)>Math.max(0,distance)*extent+cell.radius*(1+extent))return;
        int n=cell.x.length;
        if(side.length<n){side=new float[n];forward=new float[n];screenX=new float[n];screenY=new float[n];inv=new float[n];}
        for(int i=0;i<n;i++){
            side[i]=(float)c.side(cell.x[i],cell.y[i]);float d=forward[i]=(float)c.depth(cell.x[i],cell.y[i]);
            if(d<StreetCamera.NEAR)continue;
            inv[i]=1/d;screenX[i]=(float)(c.center+c.focal*side[i]*inv[i]);
            screenY[i]=(float)(c.horizon+c.focal*(StreetCamera.EYE-cell.height[i])*inv[i]);
        }
        int fog=(int)Math.max(0,Math.min(126,distance*.19));
        for(int f=0,k=0;f<cell.colors.length;f++){
            int a=cell.indices[k++],b=cell.indices[k++],e=cell.indices[k++];
            float da=forward[a],db=forward[b],de=forward[e];
            if(da<StreetCamera.NEAR && db<StreetCamera.NEAR && de<StreetCamera.NEAR)continue;
            int material=cell.colors[f],color=material&0xffffff;
            if(night)color=mix(color,(material>>>24)>0?0xdcb178:0x192a45,(material>>>24)>0?105:153);
            color=mix(color,night?0x546578:0xe1e8df,fog);
            glassSurface=(material>>>24)>0;nightGlass=night;
            if(da>=StreetCamera.NEAR && db>=StreetCamera.NEAR && de>=StreetCamera.NEAR)
                triangle(screenX[a],screenY[a],inv[a],screenX[b],screenY[b],inv[b],screenX[e],screenY[e],inv[e],color);
            else clipped(side[a],cell.height[a],da,side[b],cell.height[b],db,side[e],cell.height[e],de,color);
        }
        glassSurface=false;
    }
    // Clip in camera space before perspective division, including walls alongside the player.
    void clipped(double ax,double ay,double az,double bx,double by,double bz,double cx,double cy,double cz,int color){
        inputX[0]=ax;inputX[1]=bx;inputX[2]=cx;inputY[0]=ay;inputY[1]=by;inputY[2]=cy;
        inputZ[0]=az;inputZ[1]=bz;inputZ[2]=cz;
        int n=0;
        for(int i=0,j=2;i<3;j=i++){
            boolean inside=inputZ[i]>=StreetCamera.NEAR,previous=inputZ[j]>=StreetCamera.NEAR;
            if(previous!=inside){
                double t=(StreetCamera.NEAR-inputZ[j])/(inputZ[i]-inputZ[j]);
                clipX[n]=inputX[j]+t*(inputX[i]-inputX[j]);clipY[n]=inputY[j]+t*(inputY[i]-inputY[j]);clipZ[n++]=StreetCamera.NEAR;
            }
            if(inside){clipX[n]=inputX[i];clipY[n]=inputY[i];clipZ[n++]=inputZ[i];}
        }
        for(int i=0;i<n;i++){
            clipZ[i]=1/clipZ[i];clipX[i]=camera.center+camera.focal*clipX[i]*clipZ[i];
            clipY[i]=camera.horizon+camera.focal*(StreetCamera.EYE-clipY[i])*clipZ[i];
        }
        for(int i=2;i<n;i++)triangle(clipX[0],clipY[0],clipZ[0],clipX[i-1],clipY[i-1],clipZ[i-1],clipX[i],clipY[i],clipZ[i],color);
    }
    private void triangle(double ax,double ay,double az,double bx,double by,double bz,double cx,double cy,double cz,int color){
        int left=Math.max(0,(int)Math.ceil(Math.min(ax,Math.min(bx,cx))-.5));
        int right=Math.min(w-1,(int)Math.floor(Math.max(ax,Math.max(bx,cx))-.5));
        int top=Math.max(0,(int)Math.ceil(Math.min(ay,Math.min(by,cy))-.5));
        int bottom=Math.min(h-1,(int)Math.floor(Math.max(ay,Math.max(by,cy))-.5));
        if(left>right||top>bottom)return;
        double abx=bx-ax,aby=by-ay,acx=cx-ax,acy=cy-ay,area=abx*acy-aby*acx;
        if(Math.abs(area)<.10)return;
        double us=acy/area,vs=-aby/area,ut=-acx/area,vt=abx/area;
        double u0=us*(left+.5-ax)+ut*(top+.5-ay),v0=vs*(left+.5-ax)+vt*(top+.5-ay);
        for(int y=top;y<=bottom;y++,u0+=ut,v0+=vt){
            double u=u0,v=v0;
            for(int x=left,p=y*w+left;x<=right;x++,p++,u+=us,v+=vs){
                if(u<-.00001||v<-.00001||u+v>1.00001)continue;
                float d=(float)(az+u*(bz-az)+v*(cz-az));
                if(d>=depth[p]){
                    depth[p]=d;
                    pixels[p]=glassSurface?glazing(x,y,d,color):color;
                }
            }
        }
    }
    private int glazing(int x,int y,float inverseDepth,int tint){
        // Screen-space bands are intentionally used here.  A world-space reflection for
        // every covered pixel looked similar at the playable scale but doubled frame time.
        int phase=(x+(y>>1)+(int)(camera.sin*37+camera.cos*19))&127;
        int ridge=Math.abs(64-phase);
        int skyAmount=(int)Math.max(0,Math.min(242,184-(y-camera.horizon)*2+ridge));
        int lower=nightGlass?0x464b50:0x375867,upper=nightGlass?0xebcb91:0xb6d8dd;
        int reflected=mix(lower,upper,skyAmount);
        if(ridge>55)reflected=mix(reflected,0xe1dfc3,18);
        return mix(tint,reflected,nightGlass?120:162);
    }
    void billboard(BufferedImage sprite,double x,double y,double width,double height,double lift,boolean night){
        double d=camera.depth(x,y);
        if(d<=1 || d>410)return;
        double scale=camera.focal/d;
        double l=camera.center+scale*camera.side(x,y)-width*scale*.5;
        double top=camera.horizon+(StreetCamera.EYE-height-lift)*scale;
        double sw=width*scale,sh=height*scale;
        int x0=Math.max(0,(int)Math.ceil(l)),x1=Math.min(w,(int)Math.ceil(l+sw));
        int y0=Math.max(0,(int)Math.ceil(top)),y1=Math.min(h,(int)Math.ceil(top+sh));
        float z=(float)(1/d);
        for(int py=y0;py<y1;py++){
            int sy=(int)((py-top)*sprite.getHeight()/sh);
            for(int px=x0;px<x1;px++){
                int k=py*w+px;if(z<depth[k])continue;
                int col=sprite.getRGB((int)((px-l)*sprite.getWidth()/sw),sy),alpha=col>>>24;
                if(alpha<40)continue;
                if(night)col=mix(col,0x1b3048,125);
                pixels[k]=mix(pixels[k],col,alpha+1);depth[k]=z;
            }
        }
    }
}
