import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;

public class CompanionWindowTest {
    public static void main(String[] args) throws Exception {
        var home = Files.createTempDirectory("dku-companion-window");
        System.setProperty("user.home",home.toString());
        Path destination = home.resolve("campus-postcard.png");
        var approved = new AtomicBoolean();
        SwingUtilities.invokeAndWait(() -> {
            var game = new GamePanel(DeveloperAccess.Role.VISITOR,false);
            var frame = new JFrame("Campus Companion verification");
            frame.setContentPane(game); frame.setSize(1440,900); frame.setVisible(true);
            try {
                game.requestFocusInWindow();
                game.getActionMap().get(KeyEvent.VK_F2+"_pressed").actionPerformed(null);
                var key=GamePanel.class.getDeclaredMethod("handleActions");
                key.setAccessible(true); key.invoke(game);
                findButton(game,"导出校园明信片").doClick(0);
                var save=findButton(game,"选择位置并导出 PNG");
                if(save==null||!save.isShowing()) throw new AssertionError("Preview must appear in a visible frame");
                choose(destination,false,save);
                if(Files.exists(destination)) throw new AssertionError("Cancelling the real chooser created a file");
                choose(destination,true,save);
                approved.set(true);
            } catch (Exception e) { throw new RuntimeException(e); }
            finally { game.stop(); frame.dispose(); }
        });
        long deadline=System.nanoTime()+10_000_000_000L;
        while(!Files.exists(destination)&&System.nanoTime()<deadline) Thread.sleep(25);
        if(!approved.get()||!Files.exists(destination)||javax.imageio.ImageIO.read(destination.toFile())==null) {
            throw new AssertionError("The real file chooser did not export a valid PNG");
        }
        System.out.println("PASS Companion actual Swing window: F2, preview, file chooser cancel and confirmed PNG");
    }

    private static void choose(Path file,boolean accept,JButton button) {
        var timer = new Timer(150,null);
        timer.addActionListener(e -> {
            for(var window:Window.getWindows()) {
                if(!window.isShowing())continue;
                var chooser=findChooser(window);
                if(chooser==null)continue;
                chooser.setSelectedFile(file.toFile());
                if(accept)chooser.approveSelection(); else chooser.cancelSelection();
                timer.stop();
                return;
            }
        });
        timer.start();
        try { button.doClick(0); } finally { timer.stop(); }
    }

    private static JFileChooser findChooser(Container parent) {
        for(Component c:parent.getComponents()){
            if(c instanceof JFileChooser chooser)return chooser;
            if(c instanceof Container child){
                var result=findChooser(child);
                if(result!=null)return result;
            }
        }
        return null;
    }

    private static JButton findButton(Container parent,String title) {
        for(Component c:parent.getComponents()){
            if(!c.isVisible())continue;
            if(c instanceof JButton button && button.getText().equals(title))return button;
            if(c instanceof Container child){
                var result=findButton(child,title);
                if(result!=null)return result;
            }
        }
        return null;
    }
}
