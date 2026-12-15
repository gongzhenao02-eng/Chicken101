import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Checks the announcement user flow, input isolation, responsive controls and packaged emblem. */
public class AnnouncementTest {
    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        System.setProperty("user.home", Files.createTempDirectory("dku-announcement-").toString());
        try (var stream = GameAssets.open(AnnouncementPanel.EMBLEM_PATH)) {
            check(ImageIO.read(stream) != null, "The official emblem must be readable from the JAR");
        }
        SwingUtilities.invokeAndWait(() -> {
            try {
                GamePanel game = new GamePanel();
                AnnouncementPanel page = (AnnouncementPanel) field(game, "announcementPanel");
                JButton notice = (JButton) field(game, "announcementButton");
                Player player = (Player) field(game, "player");
                check(page.isVisible(), "The announcement must appear on every fresh game launch");
                check("Hello DKU".equals(page.getAccessibleContext().getAccessibleDescription()),
                        "The announcement content must be Hello DKU");

                JournalHud hud=(JournalHud)field(game,"journalHud");
                check(!hud.isVisible(),"Modal must suppress the controls");
                game.setSize(1500, 950);
                layout(game);
                if (args.length > 0) snapshot(game, Path.of(args[0], "announcement.png"));

                double x = player.x, y = player.y;
                press(game, KeyEvent.VK_D);
                press(game, KeyEvent.VK_TAB);
                tick(game);
                check(player.x == x && player.y == y, "The player must stay still beneath the notice");
                check(!(Boolean) field(game, "mapOpen"), "Map shortcut must not open behind the notice");
                JButton enter = childButton(page, "announcement-enter");
                enter.doClick(0);
                check(!page.isVisible(), "Enter Campus should dismiss the notice");
                check(!((Input) field(game, "input")).down(KeyEvent.VK_D), "Dismissal must clear held keys");
                layout(game);
                if (args.length > 0) snapshot(game, Path.of(args[0], "campus-controls.png"));
                for (int[] size:new int[][]{{1000,700},{1500,950},{1920,1080},{1280,720},{1024,768},{844,390},{390,844},{360,740},{320,680}}) {
                    game.setSize(size[0],size[1]); layout(game);
                    check(hud.isVisible(),"World needs visible navigation");
                    var buttons=new ArrayList<JButton>();
                    for(Component c:hud.getComponents())if(c instanceof JButton b&&b.isVisible())buttons.add(b);
                    check(buttons.size()>=8,"Five tabs, account, notice and minimap are required");
                    int last=-1;
                    for(String name:List.of("today","map","journal","resources","community")){
                        var b=childButton(hud,"journal-"+name);
                        check(b.isVisible()&&b.getX()>last&&b.getY()>size[1]/2,"Stable bottom slots");
                        last=b.getX();
                    }
                    for(JButton b:buttons) {
                        check(new Rectangle(size[0],size[1]).contains(b.getBounds()),"Outside: "+b.getName());
                        check(b.getWidth()>=44&&b.getHeight()>=44,"Touch size");
                        for(JButton other:buttons)check(b==other||!b.getBounds().intersects(other.getBounds()),"Overlap "+b.getName()+" "+other.getName());
                    }
                    check(!hud.contains(size[0]/2,size[1]/2),"The center must pass through to the world");
                }
                game.setSize(1500,950);layout(game);
                for(int i=0;i<50;i++){
                    childButton(hud,"journal-community").doClick(0); layout(game);
                    check(hud.opened()&&attached(hud,"journal-space")&&attached(hud,"journal-forum"),"Orbit and calendar/forum must remain reachable");
                    press(game,KeyEvent.VK_ESCAPE);tick(game);
                    check(!hud.opened(),"One Esc returns to campus");
                }
                childButton(hud,"journal-resources").doClick(0);layout(game);
                check(attached(hud,"journal-study")&&attached(hud,"journal-guide"),"Study spaces and directory");
                if(args.length>0)snapshot(game,Path.of(args[0],"tools.png"));
                hud.activate(10);layout(game);
                check(((CampusCompanion)field(game,"companion")).hasView(),"Study must open");
                press(game,KeyEvent.VK_ESCAPE);tick(game);
                childButton(hud,"journal-map").doClick(0);tick(game);
                check((Boolean)field(game,"mapOpen"),"Map click opens map");
                press(game,KeyEvent.VK_ESCAPE);tick(game);
                game.externalHud(true);
                check(!hud.isVisible()&&(game.journalState()&1)!=0,"Only the external controls are active");
                game.journalAction(7); tick(game);
                check(page.isVisible()&&game.journalState()==0,"External action opens the same notice");
                game.journalAction(2);
                check(!(Boolean)field(game,"mapOpen"),"Remote actions respect modals");
                enter.doClick(0);game.externalHud(false);

                notice.doClick(0);
                check(page.isVisible(), "The announcement button must reopen the page");
                childButton(page, "announcement-close").doClick(0);
                check(!page.isVisible(), "The close button must return to campus");
                for (int key : new int[]{KeyEvent.VK_ENTER, KeyEvent.VK_ESCAPE}) {
                    notice.doClick(0);
                    press(game, key);
                    tick(game);
                    check(!page.isVisible(), "Enter and Escape must dismiss the page");
                }
                // Opening on top of an existing chat must preserve that conversation's visibility.
                var world = (CampusWorld) field(game, "world");
                var openChat = GamePanel.class.getDeclaredMethod("openChat", NPC.class);
                openChat.setAccessible(true);
                openChat.invoke(game, world.npcs.get(0));
                notice.doClick(0);
                var chat = (ChatSidebar) field(game, "chatSidebar");
                check(!chat.isVisible(), "Chat must be hidden while reading the announcement");
                enter.doClick(0);
                check(chat.isVisible(), "Closing the announcement must restore the chat");
                game.stop();
            } catch (Exception exception) { throw new RuntimeException(exception); }
        });
        System.out.println("PASS: startup announcement, reopen, close/Enter/Escape, input isolation, "
                + "chat restoration, responsive five-slot HUD and bundled DKU emblem");
    }

    private static Object field(GamePanel game, String name) throws Exception {
        var field = GamePanel.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(game);
    }

    private static void tick(GamePanel game) throws Exception {
        var method = GamePanel.class.getDeclaredMethod("tick");
        method.setAccessible(true);
        method.invoke(game);
    }

    private static void press(GamePanel game, int key) {
        game.getActionMap().get(key + "_pressed").actionPerformed(null);
    }

    private static boolean attached(Container parent,String name){
        for(Component c:parent.getComponents())if(c.isVisible()&&(name.equals(c.getName())||c instanceof Container nested&&attached(nested,name)))return true;
        return false;
    }

    private static JButton childButton(Container parent, String name) {
        for (Component child : parent.getComponents()) {
            if (child instanceof JButton button && name.equals(button.getName())) return button;
        }
        throw new AssertionError("Button not found: " + name);
    }

    private static void layout(Container parent) {
        parent.doLayout();
        for (Component child : parent.getComponents()) {
            if (child instanceof Container container) layout(container);
        }
    }

    private static void snapshot(JPanel panel, Path path) throws Exception {
        Files.createDirectories(path.toAbsolutePath().getParent());
        BufferedImage image = new BufferedImage(panel.getWidth(), panel.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        panel.printAll(graphics);
        graphics.dispose();
        ImageIO.write(image, "png", path.toFile());
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
