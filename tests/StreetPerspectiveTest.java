import java.awt.*;
import java.awt.image.BufferedImage;
import java.lang.reflect.*;

/** Headless checks for the packaged pedestrian renderer and camera-relative movement. */
public final class StreetPerspectiveTest {
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    public static void main(String[] args)throws Exception{
        Class<?> mesh=Class.forName("StreetMesh");
        Field cellsField=mesh.getDeclaredField("CELLS");cellsField.setAccessible(true);
        java.util.List<?> cells=(java.util.List<?>)cellsField.get(null);
        check(cells.size()>250,"street mesh cells were not packaged");
        long triangles=0;
        Field colors=mesh.getDeclaredField("colors");colors.setAccessible(true);
        for(Object cell:cells)triangles+=((int[])colors.get(cell)).length;
        check(triangles>650_000,"street mesh lost building geometry: "+triangles);

        Class<?> worldType=Class.forName("CampusWorld");
        Object world=worldType.getDeclaredConstructor().newInstance();
        Class<?> playerType=Class.forName("Player");
        Object player=playerType.getDeclaredConstructor().newInstance();
        playerType.getField("x").setDouble(player,660d);playerType.getField("y").setDouble(player,1035d);
        Class<?> sceneType=Class.forName("StreetScene");
        Constructor<?> constructor=sceneType.getDeclaredConstructor(worldType);constructor.setAccessible(true);
        Object scene=constructor.newInstance(world);
        Method draw=sceneType.getDeclaredMethod("draw",Graphics2D.class,int.class,int.class,double.class,double.class,
                double.class,playerType,boolean.class,Class.forName("AutomaticDoors"),Class.forName("NavigationService$Leg"));
        draw.setAccessible(true);
        BufferedImage frame=new BufferedImage(960,600,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=frame.createGraphics();
        Class<?> doorsType=Class.forName("AutomaticDoors");
        Constructor<?> doorsConstructor=doorsType.getDeclaredConstructor(java.util.List.class);doorsConstructor.setAccessible(true);
        Object doors=doorsConstructor.newInstance(java.util.List.of());
        draw.invoke(scene,g,960,600,480d,1d,0d,player,false,doors,null);g.dispose();
        check(luma(frame.getRGB(480,45))>luma(frame.getRGB(480,560)),"eye-level sky and ground were not separated");
        check(unique(frame)>120,"pedestrian frame is unexpectedly blank");

        Class<?> cameraType=Class.forName("StreetCamera");
        Field eye=cameraType.getDeclaredField("EYE");eye.setAccessible(true);
        Field scale=Class.forName("ModelCoordinateMapper").getDeclaredField("SCALE");scale.setAccessible(true);
        check(Math.abs(eye.getDouble(null)-1.65*scale.getDouble(null))<.01,
                "camera is not at the 1.65m pedestrian eye height");
        System.out.println("Street perspective OK: "+cells.size()+" cells, "+triangles+" triangles");
    }
    private static int luma(int c){return ((c>>16)&255)*3+((c>>8)&255)*6+(c&255);}
    private static int unique(BufferedImage image){
        java.util.HashSet<Integer> set=new java.util.HashSet<>();
        for(int y=0;y<image.getHeight();y+=3)for(int x=0;x<image.getWidth();x+=3)set.add(image.getRGB(x,y));
        return set.size();
    }
}
