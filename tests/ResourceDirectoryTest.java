import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;

/** Directory loading from the shipped JAR, searching, contextual navigation and modal input. */
public class ResourceDirectoryTest {
    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless","true");
        System.setProperty("user.home",Files.createTempDirectory("dku-resources-").toString());
        var world=new CampusWorld();
        check(SchoolResources.all().size()==56,"The offline catalog should contain 56 resources");
        check(SchoolResources.categories().size()==8,"Resources should cover eight categories");
        var ids=new HashSet<String>();
        for(var entry:SchoolResources.all()) {
            check(ids.add(entry.id()),"Duplicate resource ID");
            check(!entry.title().isBlank()&&!entry.summary().isBlank(),"Resource needs a readable summary");
            check(entry.website().getScheme().equals("https")&&entry.source().getScheme().equals("https"),
                    "Resources must retain official HTTPS entry points and sources");
            LocalDate.parse(entry.reviewed());
            for(String place:entry.places()) check(world.places.stream().anyMatch(p->p.name.equals(place)),
                    "Unknown map place: "+place);
            for(String npc:entry.npcs()) check(world.npcs.stream().anyMatch(n->n.id.equals(npc)),
                    "Unknown NPC association: "+npc);
        }
        for(var npc:world.npcs) check(SchoolResources.hasNPC(npc.id),"Missing contextual resources: "+npc.name);
        for(var place:world.places) check(SchoolResources.hasPlace(place.name),"Missing contextual resources: "+place.name);
        check(SchoolResources.search("WLS","","","").size()>=2,"English search should match resources");
        check(SchoolResources.search("报修","","","").stream().anyMatch(e->e.id().equals("housing-help")),
                "Chinese search should find housing work requests");
        check(SchoolResources.search("校园 打印","","","").stream().anyMatch(e->e.id().equals("eprint")),
                "Search should match multiple keywords");
        check(SchoolResources.search("no-such-resource-xyz","","","").isEmpty(),"Unmatched search must be empty");
        SwingUtilities.invokeAndWait(()->{
            try { testInterface(args.length==0?null:Path.of(args[0])); }
            catch(Exception exception) {throw new RuntimeException(exception);}
        });
        System.out.println("PASS: 56 bundled resources, official source metadata, eight categories, bilingual search, "
                + "all NPC/place associations, browser dispatch, building/chat return, search typing and modal pause");
    }

    private static void testInterface(Path previews) throws Exception {
        class LinkedResources extends ResourcePanel {
            URI clicked;
            LinkedResources() {super(()->{});}
            @Override protected void openLink(URI uri) {clicked=uri;}
        }
        var linked=new LinkedResources();linked.setSize(1500,950);linked.showResources("","","");
        layout(linked);layout(linked);
        ((JButton)field(linked,"openButton")).doClick(0);
        check(linked.clicked.equals(SchoolResources.all().get(0).website()),"Open button must dispatch the selected URL");
        JTextField query=(JTextField)field(linked,"search");
        JComboBox<?> category=(JComboBox<?>)field(linked,"category");
        JList<?> results=(JList<?>)field(linked,"results");
        query.setText("writing");check(results.getModel().getSize()>0,"Live search should update results");
        query.setText("");category.setSelectedItem("住宿与生活");
        for(int i=0;i<results.getModel().getSize();i++) check(((SchoolResources.Entry)results.getModel().getElementAt(i))
                .category().equals("住宿与生活"),"Category filter must be applied");
        query.setText("no-such-resource-xyz");
        check(results.getModel().getSize()==0&&!((JButton)field(linked,"openButton")).isEnabled(),
                "Empty results should disable opening a website");

        GamePanel game=new GamePanel();game.setSize(1500,950);
        ((AnnouncementPanel)field(game,"announcementPanel")).getActionMap().get("close").actionPerformed(null);
        press(game,KeyEvent.VK_R);invoke(game,"tick");
        var panel=(ResourcePanel)field(game,"resourcesPanel");
        check(panel.isVisible(),"R should open the resource directory");
        layout(game);layout(game);
        if(previews!=null) snapshot(game,previews.resolve("campus-resources.png"));
        for(int[] size:new int[][]{{1000,700},{1500,950},{1920,1080}}) {
            game.setSize(size[0],size[1]);layout(game);
            Rectangle window=new Rectangle(0,0,size[0],size[1]);
            for(Component child:panel.getComponents()) check(window.contains(child.getBounds()),
                    "All directory controls must fit supported window sizes");
        }
        ((JTextField)field(panel,"search")).setText("Registrar");
        press(game,KeyEvent.VK_R);invoke(game,"tick");
        check(panel.isVisible(),"Typing R while searching must not dismiss the resource directory");
        Player player=(Player)field(game,"player");double x=player.x,y=player.y;
        press(game,KeyEvent.VK_D);invoke(game,"tick");
        check(player.x==x&&player.y==y,"Players must stay still while browsing resources");
        panel.getActionMap().get("close").actionPerformed(null);
        check(!panel.isVisible(),"Escape action should dismiss the directory");

        CampusWorld world=(CampusWorld)field(game,"world");
        var library=world.places.stream().filter(p->p.name.equals("Library")).findFirst().orElseThrow();
        var openPlace=GamePanel.class.getDeclaredMethod("openPlaceDialog",CampusWorld.Place.class);
        openPlace.setAccessible(true);openPlace.invoke(game,library);
        var guide=(PlaceInfoPanel)field(game,"placeInfoPanel");layout(game);layout(game);
        var guideScroll=(JScrollPane)field(guide,"scroll");guideScroll.getVerticalScrollBar().setValue(40);
        int position=guideScroll.getVerticalScrollBar().getValue();
        ((JButton)field(guide,"resourceButton")).doClick(0);
        check(panel.isVisible()&&field(panel,"placeScope").equals("Library"),
                "Building resource button must show the building's resources");
        JList<?> context=(JList<?>)field(panel,"results");
        for(int i=0;i<context.getModel().getSize();i++) check(((SchoolResources.Entry)context.getModel().getElementAt(i))
                .places().contains("Library"),"Building scope should not leak unrelated resources");
        game.setSize(1500,950);layout(game);layout(game);
        if(previews!=null) snapshot(game,previews.resolve("library-resources.png"));
        panel.getActionMap().get("close").actionPerformed(null);
        check(guide.isVisible()&&guideScroll.getVerticalScrollBar().getValue()==position,
                "Returning from resources must preserve the building guide and reading position");
        invoke(game,"closePlaceDialog");
        var maya=world.npcs.stream().filter(n->n.id.equals("residence_1")).findFirst().orElseThrow();
        var openChat=GamePanel.class.getDeclaredMethod("openChat",NPC.class);openChat.setAccessible(true);openChat.invoke(game,maya);
        var chat=(ChatSidebar)field(game,"chatSidebar");int selected=(Integer)field(chat,"selectedIndex");
        ((JButton)field(chat,"resourceButton")).doClick(0);
        check(panel.isVisible()&&!chat.isVisible()&&field(panel,"npcScope").equals(maya.id),
                "Character resource buttons must show related resources and pause chat");
        ((JButton)field(panel,"clearScope")).doClick(0);
        check(((JList<?>)field(panel,"results")).getModel().getSize()==56,"Clear scope must expose the full directory");
        panel.getActionMap().get("close").actionPerformed(null);
        check(chat.isVisible()&&(Integer)field(chat,"selectedIndex")==selected,
                "Closing resources must restore the same conversation");
        game.stop();
    }
    private static Object field(Object object,String name) throws Exception {
        Class<?> type=object instanceof ResourcePanel?ResourcePanel.class:object.getClass();
        var f=type.getDeclaredField(name);f.setAccessible(true);return f.get(object);
    }
    private static void invoke(Object object,String name) throws Exception {
        var m=object.getClass().getDeclaredMethod(name);m.setAccessible(true);m.invoke(object);
    }
    private static void press(GamePanel game,int key) {game.getActionMap().get(key+"_pressed").actionPerformed(null);}
    private static void layout(Container parent) {
        parent.doLayout();for(Component child:parent.getComponents()) if(child instanceof Container c) layout(c);
    }
    private static void snapshot(JPanel panel,Path path) throws Exception {
        Files.createDirectories(path.toAbsolutePath().getParent());
        var image=new BufferedImage(panel.getWidth(),panel.getHeight(),BufferedImage.TYPE_INT_RGB);
        Graphics2D g=image.createGraphics();panel.printAll(g);g.dispose();ImageIO.write(image,"png",path.toFile());
    }
    private static void check(boolean condition,String message) {if(!condition) throw new AssertionError(message);}
}
