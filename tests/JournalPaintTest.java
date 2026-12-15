import java.awt.image.BufferedImage;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.util.Arrays;
import javax.swing.SwingUtilities;

/** Repeatable software paint sample, not a GPU/display frame rate measurement. */
public final class JournalPaintTest {
    public static void main(String[] args) throws Exception {
        System.setProperty("user.home",Files.createTempDirectory("journal-paint").toString());
        System.setProperty("java.awt.headless","true");
        SwingUtilities.invokeAndWait(()->run(Integer.parseInt(args[0]),Integer.parseInt(args[1])));
    }
    private static void run(int w,int h) {
        var game=new GamePanel(DeveloperAccess.Role.VISITOR,false);
        game.setSize(w,h);
        game.doLayout();
        var surface=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        var g=surface.createGraphics();
        var clock=ManagementFactory.getThreadMXBean();
        if(!clock.isCurrentThreadCpuTimeSupported())throw new IllegalStateException("CPU timer unavailable");
        long[] times=new long[120],hud=new long[120];
        var overlay=Arrays.stream(game.getComponents()).filter(c->"journal-hud".equals(c.getName())).findFirst();
        for(int i=-40;i<times.length;i++){
            long start=clock.getCurrentThreadCpuTime();
            game.paint(g);
            long mid=clock.getCurrentThreadCpuTime();
            overlay.ifPresent(c->c.paint(g));
            long end=clock.getCurrentThreadCpuTime();
            if(i>=0){times[i]=mid-start;hud[i]=end-mid;}
        }
        g.dispose();game.stop();
        Arrays.sort(times);Arrays.sort(hud);
        System.out.printf("%dx%d world+UI median %.3f ms p95 %.3f ms, overlay-only p95 %s ms%n",w,h,
                times[59]/1e6,times[113]/1e6,overlay.isEmpty()?"N/A":String.format("%.3f",hud[113]/1e6));
    }
}
