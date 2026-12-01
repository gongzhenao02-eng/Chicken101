import javax.swing.*;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.concurrent.atomic.AtomicReference;

public class LibraryCompanionTest {
    private static GamePanel game;
    private static CampusCompanion companion;

    public static void main(String[] args) throws Exception {
        Path previews = args.length == 0 ? null : Path.of(args[0]);
        System.setProperty("java.awt.headless","true");
        System.setProperty("user.home",Files.createTempDirectory("dku-library-chain").toString());
        edt(() -> {
            game = new GamePanel(DeveloperAccess.Role.VISITOR,false);
            game.setSize(1440,900);
            companion = (CampusCompanion)field(game,"companion");
            companion.afterAnnouncements();
            button("开始第一天").doClick(0);
            // From the public street, pass the two gateposts before turning west to the officer.
            var gate = CampusPerimeter.SOUTH;
            walkToward(new CampusTargets.Point(gate.x(),gate.y()-8),1.5);
            walkToward(companion.targets.get(CampusTargets.SOUTH_GUARD).point(),9);
            key(KeyEvent.VK_Q);
            named(game,"campus-story-topic",JButton.class).doClick(0);
            button("打开地图").doClick(0);
            companion.mapSearch.doClick(0);
            named(game,"campus-map-search",JTextField.class).setText("图书馆");
            JList<?> matches = named(game,"campus-map-results",JList.class);
            for (int i=0;i<matches.getModel().getSize();i++) {
                if (((CampusTargets.Target)matches.getModel().getElementAt(i)).id().equals(CampusTargets.LIBRARY)) matches.setSelectedIndex(i);
            }
            named(game,"navigate-map-result",JButton.class).doClick(0);
        });
        var outdoor = await(CampusTargets.OUTSIDE);
        if (previews != null) edt(() -> {
            game.openCompanionMap();
            snapshot(previews,"01-Navigation.png");
            key(KeyEvent.VK_ESCAPE);
        });
        edt(() -> {
            check(companion.journal.quests.get(CampusQuests.FIRST).step()==2,"Guard topic and actual route start");
            follow(outdoor);
            walkThrough(outdoor.door(), true);
            check(game.companionRoom()!=null && game.companionRoom().entry.building().name.equals("Library"),"Walking through the automatic door enters the Library");
            check(companion.currentDestination() == null, "Arriving at a building ends navigation");
            check(game.saveGame(),"Save after third step");
            game.stop();
            game=new GamePanel(DeveloperAccess.Role.VISITOR,false);
            companion=(CampusCompanion)field(game,"companion");
            check(companion.journal.quests.get(CampusQuests.FIRST).step()==3 && game.companionRoom()!=null,"Fourth step and library interior restored");
            key(KeyEvent.VK_R);
            named(game,"resource-search",JTextField.class).setText("IT Service Desk");
            named(game,"resource-navigate",JButton.class).doClick(0);
        });
        var indoor = await("library");
        edt(() -> {
            follow(indoor);
            key(KeyEvent.VK_Q);
            var topic=named(game,"campus-story-topic",JButton.class);
            check(topic.isShowing() || topic.isVisible() && ((ChatSidebar)field(game,"chatSidebar")).isVisible(),
                    "Route must end in the Library IT NPC's interactable zone");
            topic.doClick(0);
            button("阅读 IT 指南").doClick(0);
            check(companion.journal.quests.get(CampusQuests.FIRST).step()==4,"Actual IT topic plus displayed resource advances step");
            named(game,"resource-favorite",JButton.class).doClick(0);
            check(companion.journal.quests.get(CampusQuests.FIRST).step()==5,"Original resource footer favorites");
            check(game.saveGame(),"Persistent favorite and quest state");
            key(KeyEvent.VK_ESCAPE);
            key(KeyEvent.VK_ESCAPE);
        });
        completeStories(previews);
        System.out.println("PASS Library vertical slice: welcome, guard topic, full-map bilingual search, collision-walked path, automatic entry, save/restart, resource search, NPC path, IT dialogue and resource detail, favorite");
    }

    private static void completeStories(Path previews) throws Exception {
        navigate(CampusTargets.TOWER);
        edt(() -> {
            key(KeyEvent.VK_Q);
            button("领取「初见昆杜」").doClick(0);
            check(companion.quests.status(companion.quests.quest(CampusQuests.FIRST)) == CampusQuests.Status.COMPLETED,"Complete First Footsteps");
            check(companion.journal.stamps.containsKey("first-footsteps"),"Award First Footsteps");
            button("开始寻找学习角落").doClick(0);
        });
        moveRoute(CampusTargets.LIBRARIAN);
        talk("开始寻找学习角落","图书馆馆员");
        navigate(CampusTargets.STUDY);
        edt(() -> {
            interact("座位 1");
            button("坐下看看").doClick(0);
            check(field(game,"seated")!=null,"Seat in library");
            key(KeyEvent.VK_A);
            check(field(game,"seated")==null&&!game.companionRoom().blocked(game.companionPoint().x(),game.companionPoint().y(),Player.RADIUS),"Stand safely");
        });
        navigate(CampusTargets.GROUP);
        edt(() -> {
            interact("小组学习区 · 游戏中的学习空间");
            button(CampusTargets.resource("room-booking").title()).doClick(0);
            key(KeyEvent.VK_ESCAPE);
        });
        navigate(CampusTargets.PROJECT);
        talk("读完并返回","项目学生");
        edt(() -> {
            companion.pickStudyCorner();
            button("座位 1 · library").doClick(0);
            named(game,"plan-date",JTextField.class).setText("2026-02-30");
            named(game,"plan-save",JButton.class).doClick(0);
            check(companion.journal.plans.isEmpty(),"Invalid date leaves form open");
            check(named(game,"plan-title",JTextField.class).getText().equals("下次来这里学习"),"Form preserves typed fields");
            named(game,"plan-date",JTextField.class).setText("");
            named(game,"plan-save",JButton.class).doClick(0);
            check(companion.quests.status(companion.quests.quest(CampusQuests.STUDY)) == CampusQuests.Status.COMPLETED,"Complete Study Corner");
            check(companion.journal.plans.size()==1&&companion.journal.stamps.containsKey("study-explorer"),"Undated plan and Study Ink");
            button("查看计划").doClick(0);
            if(previews!=null) snapshot(previews,"03-My-Campus.png");
            key(KeyEvent.VK_ESCAPE);
        });

        navigate(CampusTargets.RECEPTION);
        talk("开始探索社团","活动志愿者");
        var clubs = new java.util.ArrayList<CampusTargets.Target>();
        edt(() -> companion.targets.all().stream().filter(t->t.kind()==CampusTargets.Kind.CLUB)
                .sorted(java.util.Comparator.comparingDouble(t->t.point().distance(companion.targets.get(CampusTargets.CLUBS).point())))
                .limit(3).forEach(clubs::add));
        for (var club:clubs) {
            navigate(club.id());
            edt(() -> {
                key(KeyEvent.VK_Q);
                var card=(PlaceInfoPanel)field(game,"placeInfoPanel");
                for(int i=0;i<10;i++) {
                    check(card.isVisible(),"Club card opens "+club.id());
                    button("读完介绍").doClick(0);
                }
                var progress=companion.journal.quests.get(CampusQuests.BEYOND);
                check(progress.clubs.size()==clubs.indexOf(club)+1 && progress.clubs.contains(club.id()),"Distinct representative ID");
                if (clubs.indexOf(club)==0) button("感兴趣").doClick(0);
                key(KeyEvent.VK_ESCAPE);
            });
        }
        edt(() -> check(companion.journal.quests.get(CampusQuests.BEYOND).step()==3,"Previously held club favorite advances on unlock"));
        navigate(CampusTargets.DINING);
        talk("阅读邮件指南","邮件领取处工作人员");
        navigate(CampusTargets.LAKE);
        edt(() -> {
            interact("湖边观察点");
            button("记录「课外的一小时」").doClick(0);
            check(companion.quests.status(companion.quests.quest(CampusQuests.BEYOND)) == CampusQuests.Status.COMPLETED,"Complete Beyond Classroom");
            key(KeyEvent.VK_ESCAPE);
            interact("湖边观察点");
            button("记录风景").doClick(0);
            key(KeyEvent.VK_N);
            interact("湖边观察点");
            button("记录夜色").doClick(0);
            check(companion.journal.stamps.size()==6,"Each of six unlocks earned through an actual action");
            companion.showQuests();
            if(previews!=null) snapshot(previews,"02-Campus-Quests.png");
            key(KeyEvent.VK_ESCAPE);
            companion.showDiary(2);
            if(previews!=null) snapshot(previews,"04-Campus-Passport.png");
            key(KeyEvent.VK_ESCAPE);
            check(game.saveGame(),"Save three stories, six stamps and one plan");
            game.stop();
            game=new GamePanel(DeveloperAccess.Role.VISITOR,false);
            companion=(CampusCompanion)field(game,"companion");
            check(companion.journal.stamps.size()==6&&companion.journal.plans.size()==1,"Progress, passport and plans restored");
            check(companion.quests.status(companion.quests.quest(CampusQuests.BEYOND))==CampusQuests.Status.COMPLETED,"Quest completion restored");
            companion.quests.accept(companion.quests.quest(CampusQuests.FIRST),true);
            check(companion.journal.quests.get(CampusQuests.FIRST).step()==0&&companion.journal.stamps.size()==6,"Replay does not duplicate or revoke rewards");
            game.stop();
            game=new GamePanel(DeveloperAccess.Role.DEVELOPER,false);
            companion=(CampusCompanion)field(game,"companion");
            check(companion.journal.stamps.isEmpty()&&companion.journal.plans.isEmpty(),"Developer progress isolated");
            game.setSize(1440,900);
            check(game.toggleCompanionDebug(),"Developer debug permitted");
            if(previews!=null) companion.begin(companion.targets.get(CampusTargets.TOWER));
        });
        if(previews!=null) {
            await(CampusTargets.OUTSIDE);
            edt(() -> snapshot(previews,"05-Developer-Navigation.png"));
        }
        edt(() -> game.stop());
        System.out.println("PASS Three complete real-action stories, repeated-club deduplication, held favorite, undated study plan, all six stamps, two profile restores and role isolation");
    }

    private static void snapshot(Path folder, String file) throws Exception {
        Files.createDirectories(folder);
        game.setSize(1440,900);
        layout(game); layout(game);
        var image=new BufferedImage(game.getWidth(),game.getHeight(),BufferedImage.TYPE_INT_RGB);
        var g=image.createGraphics();
        game.printAll(g); g.dispose();
        javax.imageio.ImageIO.write(image,"png",folder.resolve(file).toFile());
    }

    private static void layout(Container container) {
        container.doLayout();
        for(var child:container.getComponents()) if(child instanceof Container c) layout(c);
    }

    private static void talk(String action,String title) throws Exception {
        edt(() -> {
            interact("与"+title+"交谈");
            var story=named(game,"campus-story-topic",JButton.class);
            check(story.isVisible()&&((ChatSidebar)field(game,"chatSidebar")).isVisible(),"Correct NPC interaction "+title);
            story.doClick(0);
            button(action).doClick(0);
            if(((ChatSidebar)field(game,"chatSidebar")).isVisible())key(KeyEvent.VK_ESCAPE);
            var panel=(ResourcePanel)field(game,"resourcesPanel");
            if(panel.isVisible())key(KeyEvent.VK_ESCAPE);
            if(((ChatSidebar)field(game,"chatSidebar")).isVisible())key(KeyEvent.VK_ESCAPE);
        });
    }

    private static void interact(String label) throws Exception {
        key(KeyEvent.VK_Q);
        var choice=button(label);
        if(choice!=null)choice.doClick(0);
    }

    private static void navigate(String target) throws Exception {
        edt(() -> companion.beginAndReturn(companion.targets.get(target)));
        moveRoute(target);
    }

    private static void moveRoute(String target) throws Exception {
        for(int crossing=0;crossing<4;crossing++){
            var scene=new AtomicReference<String>();
            edt(() -> scene.set(game.companionRoom()==null?CampusTargets.OUTSIDE:CampusTargets.sceneId(game.companionRoom().entry.building())));
            var leg=await(scene.get());
            edt(() -> {
                follow(leg);
                if (leg.door() != null) walkThrough(leg.door(), leg.entering());
            });
            if(leg.door()==null)return;
        }
        throw new AssertionError("Too many scene transitions on "+target);
    }

    private static void walkThrough(CampusDoors.Door door, boolean entering) {
        int sign = entering ? -1 : 1;
        int dx = door.side().dx * sign, dy = door.side().dy * sign;
        game.clearInput();
        send(dx < 0 ? KeyEvent.VK_A : dx > 0 ? KeyEvent.VK_D : dy < 0 ? KeyEvent.VK_W : KeyEvent.VK_S);
        var before = game.companionRoom();
        for (int i = 0; i < 8 && before == game.companionRoom(); i++) game.advancePlayer(.02);
        game.clearInput();
        check((game.companionRoom() != null) == entering, "Walk across " + door.label());
    }

    private static NavigationService.Leg await(String scene) throws Exception {
        long deadline = System.nanoTime()+20_000_000_000L;
        AtomicReference<NavigationService.Leg> result=new AtomicReference<>();
        while(System.nanoTime()<deadline){
            edt(() -> result.set(companion.leg(scene)));
            if(result.get()!=null) return result.get();
            Thread.sleep(35);
        }
        throw new AssertionError("Path unavailable for "+scene+" "+field(companion,"routeText"));
    }

    private static void follow(NavigationService.Leg leg) throws Exception {
        for (var point : leg.points()) {
            var start=game.companionPoint();
            Player.Collision collision=game.companionRoom()==null
                    ? ((CampusWorld)field(game,"world"))::blocked : game.companionRoom()::blocked;
            check(NavigationService.clear(start,point,collision,Player.RADIUS),"Walk segment crosses a wall "+start+" to "+point);
            int checkpoints = Math.max(1,(int)Math.ceil(start.distance(point)/.75));
            for(int i=1;i<=checkpoints;i++){
                double t=(double)i/checkpoints;
                walkToward(new CampusTargets.Point(start.x()+(point.x()-start.x())*t,
                        start.y()+(point.y()-start.y())*t),.15);
            }
        }
    }

    private static void walkToward(CampusTargets.Point point,double tolerance) throws Exception {
        var scene = game.companionRoom();
        Player player=scene==null ? (Player)field(game,"player") : scene.player;
        Input input=(Input)field(game,"input");
        for(int step=0;step<10000 && game.companionPoint().distance(point)>tolerance;step++){
            double x=point.x()-player.x,y=point.y()-player.y;
            input.clear();
            if(Math.abs(x)>.085) send(x>0?KeyEvent.VK_D:KeyEvent.VK_A);
            if(Math.abs(y)>.085) send(y>0?KeyEvent.VK_S:KeyEvent.VK_W);
            game.advancePlayer(.0015);
            check(game.companionRoom() == scene, "Approaching a route waypoint cannot cross a doorway prematurely");
        }
        input.clear();
        check(game.companionPoint().distance(point)<=tolerance,"Unable to walk to "+point+" reached "+game.companionPoint());
    }

    private static void key(int code) throws Exception {
        game.clearInput(); send(code);
        Method handler=GamePanel.class.getDeclaredMethod("handleActions");
        handler.setAccessible(true); handler.invoke(game);
        game.clearInput();
    }

    private static void send(int code) { game.getActionMap().get(code+"_pressed").actionPerformed(null); }
    private static JButton button(String title) {
        return find(game,c -> c instanceof JButton b && b.getText().equals(title) && visibleTree(b),JButton.class);
    }

    private static boolean visibleTree(Component c) {
        while(c!=null){if(!c.isVisible())return false;c=c.getParent();}
        return true;
    }
    private static <T extends Component> T named(Container root,String name,Class<T> type) {
        return find(root,c -> name.equals(c.getName()),type);
    }
    private static <T extends Component> T find(Container root,java.util.function.Predicate<Component> test,Class<T> type) {
        for(Component c:root.getComponents()){
            if(test.test(c)&&type.isInstance(c)) return type.cast(c);
            if(c instanceof Container child){
                T result=find(child,test,type);
                if(result!=null)return result;
            }
        }
        return null;
    }
    private static Object field(Object object,String name) throws Exception {
        var field=object.getClass().getDeclaredField(name);
        field.setAccessible(true);return field.get(object);
    }
    private interface Checked { void run() throws Exception; }
    private static void edt(Checked action) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try { action.run(); } catch(Exception e){ throw new RuntimeException(e); }
        });
    }
    private static void check(boolean condition,String message){ if(!condition)throw new AssertionError(message); }
}
