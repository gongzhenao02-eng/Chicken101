import java.awt.*;
import java.nio.file.*;
import java.util.List;
import javax.swing.*;
/** Verification only, never included in release archives. Drives the live game; does not inject images. */
public final class CameraAgent {
    static JButton visitor(Container c){
        for(Component child:c.getComponents()){
            if(child instanceof JButton b&&"visit-as-visitor".equals(b.getName()))return b;
            if(child instanceof Container k){var b=visitor(k);if(b!=null)return b;}
        }
        return null;
    }
    static Object field(Object o,String name)throws Exception{
        var f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);
    }
    static void flag(GamePanel game,String name,boolean value)throws Exception{
        var f=GamePanel.class.getDeclaredField(name);f.setAccessible(true);f.setBoolean(game,value);
    }
    static void extras(GamePanel game,CampusWorld world,int i)throws Exception{
        if(i==1||i==3)flag(game,"night",i==1);
        if(i==3||i==4)flag(game,"mapOpen",i==3);
        if(i==4){
            var m=GamePanel.class.getDeclaredMethod("openResources",String.class,String.class,String.class);
            m.setAccessible(true);m.invoke(game,"","","");
        }
        if(i==5){
            var m=GamePanel.class.getDeclaredMethod("closeResources");m.setAccessible(true);m.invoke(game);
            m=GamePanel.class.getDeclaredMethod("enterBuilding",CampusDoors.Door.class);m.setAccessible(true);
            m.invoke(game,world.doors.stream().filter(d->d.side()==CampusDoors.Side.SOUTH&&d.building().name.equals("Library")).findFirst().orElseThrow());
        }
    }
    public static void premain(String path)throws Exception{
        var base=Path.of(path);Files.createDirectories(base);
        System.setProperty("user.home",Files.createTempDirectory("dku-camera-").toString());
        SwingUtilities.invokeLater(()->{
            var timer=new Timer(75,null);
            timer.addActionListener(e->{
                try{
                    for(Window w:Window.getWindows())if(w instanceof JFrame frame&&frame.getContentPane() instanceof LoginPanel login){
                        timer.stop();visitor(login).doClick(0);
                        var game=(GamePanel)frame.getContentPane();
                        ((Timer)field(game,"timer")).stop();
                        var close=GamePanel.class.getDeclaredMethod("closeAnnouncements");close.setAccessible(true);close.invoke(game);
                        var player=(Player)field(game,"player");var world=(CampusWorld)field(game,"world");
                        // CampusWalkSurvey takes all first paints within one EDT dispatch, before the cache
                        // worker starts. Keep this same cold-cache condition while external viewers read frames.
                        var cache=GamePanel.class.getDeclaredField("groundCache");cache.setAccessible(true);
                        cache.set(game,new CampusGroundCache(world,job->{}));
                        var points=new java.util.ArrayList<double[]>(List.of(new double[]{Player.SPAWN_X,Player.SPAWN_Y},new double[]{1269,981}));
                        for(String label:List.of("Library","Innovation Building","Sports Complex","Undergraduate Student Residence Courtyard I")){
                            var door=world.doors.stream().filter(d->d.side()==CampusDoors.Side.SOUTH&&d.building().name.equals(label)).findFirst().orElseThrow();
                            points.add(new double[]{door.outsideX(),door.outsideY()});
                        }
                        var wp=CampusGeometryData.entry("WP").outline().getBounds2D();
                        points.add(new double[]{wp.getCenterX(),wp.getMinY()-9});points.add(new double[]{480,592});
                        boolean supplemental=System.getenv("DKU_SUPPLEMENT")!=null;
                        boolean capture=System.getenv("DKU_CAPTURE_PANEL")!=null;
                        if(supplemental){
                            var south=points.get(0);var library=points.get(2);var plaza=points.get(1);
                            points.clear();points.addAll(List.of(new double[]{1088.64,851.36},south,library,plaza,plaza,library));
                        }
                        if(capture){game.setPreferredSize(new Dimension(1200,760));frame.pack();frame.validate();}
                        int[] i={0};
                        new Timer(50,a->{
                            try{
                                if(i[0]>=points.size()||!capture&&i[0]>0&&!Files.exists(base.resolve("next"+i[0])))return;
                                double[] p=points.get(i[0]);player.x=p[0];player.y=p[1];world.discover(p[0],p[1]);
                                if(supplemental)extras(game,world,i[0]);
                                frame.validate();
                                if(capture){
                                    var image=new java.awt.image.BufferedImage(1200,760,java.awt.image.BufferedImage.TYPE_INT_RGB);
                                    var g=image.createGraphics();game.paint(g);g.dispose();
                                    javax.imageio.ImageIO.write(image,"png",base.resolve("extra-"+(++i[0])+".png").toFile());
                                    if(i[0]==points.size()){game.stop();frame.dispose();System.exit(0);}
                                    return;
                                }
                                Files.writeString(base.resolve("ready"+(++i[0])),player.x+","+player.y);
                            }catch(Exception ex){ex.printStackTrace();System.exit(1);}
                        }).start();return;
                    }
                }catch(Exception ex){ex.printStackTrace();System.exit(1);}
            });timer.start();
        });
    }
}
