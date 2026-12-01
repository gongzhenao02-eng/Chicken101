import javax.swing.*;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.KeyEvent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.*;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

public class CompanionSystemsTest {
    private static Path home;
    private static GamePanel game;
    private static CampusCompanion companion;

    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless","true");
        home=Files.createTempDirectory("dku-companion-systems");
        System.setProperty("user.home",home.toString());
        persistence();
        onEdt(() -> {
            game=new GamePanel(DeveloperAccess.Role.VISITOR,false);
            game.setSize(1280,800);
            companion=field(game,"companion",CampusCompanion.class);
        });
        navigation();
        verifyConfiguration();
        onEdt(CompanionSystemsTest::interactionAndPostcard);
        System.out.println("PASS Companion systems: backup and future-version protection, queue ordering, source-linked navigation, door alternatives, asynchronous request isolation, deviation retry, seats, input focus, reminders, configuration and PNG");
    }

    private static void persistence() throws Exception {
        Path file=home.resolve("verified.properties");
        PlayerJournal journal;
        try(var store=new JournalStore(file)) {
            journal=store.load("VISITOR");
            check(journal.zone.equals(ZoneId.of("Asia/Shanghai"))&&journal.plans.isEmpty(),"Missing old fields default safely");
            journal.destination="place:library";
            check(store.flush(journal),"First write");
            journal.destination="point:tower";
            store.submit(journal,error -> { throw new AssertionError(error); });
            journal.destination="point:lake";
            check(store.flush(journal),"Latest snapshot overrides scheduled snapshots");
        }
        try(var store=new JournalStore(file)) {
            check(store.load("VISITOR").destination.equals("point:lake"),"Latest commit preserved");
        }
        Files.writeString(file,"schemaVersion=invalid\n");
        try(var store=new JournalStore(file)) {
            journal=store.load("VISITOR");
            check(journal.destination.equals("place:library")&&!journal.warning.isEmpty(),"Recover latest known good backup");
            check(store.flush(journal),"Recovered file writes");
            try(var entries=Files.list(home)) {
                check(entries.anyMatch(p -> p.getFileName().toString().endsWith(".damaged")),"Preserve damaged original");
            }
        }
        Files.writeString(file,"schemaVersion=50\nrole=VISITOR\nfuture.entry=retain\n");
        try(var store=new JournalStore(file)) {
            journal=store.load("VISITOR");
            check(journal.readOnly&&store.flush(journal),"Future record opens read-only");
            check(Files.readString(file).contains("future.entry=retain"),"Future format stays intact");
        }
        var partial=new Properties();
        partial.setProperty("zone","planet/invalid");
        partial.setProperty("favorite.resource:library","Valid");
        check(PlayerJournal.restore("VISITOR",partial).favorites.size()==1,"An invalid field cannot corrupt a favorite");

        Path healthy=home.resolve("write-failure.properties");
        try(var store=new JournalStore(healthy)) {
            journal=new PlayerJournal("VISITOR");
            journal.destination="place:library";
            check(store.flush(journal),"First healthy save");
            Path backup=healthy.resolveSibling(healthy.getFileName()+".bak");
            Files.createDirectory(backup);
            Files.writeString(backup.resolve("force-failure"),"Keep the destination nonempty");
            journal.destination="point:lake";
            check(!store.flush(journal),"Failed atomic replacement is reported");
            check(Files.readString(healthy).contains("place\\:library"),"The last valid save survived a write failure");
        }
    }

    private static void navigation() throws Exception {
        var at=new CampusTargets.Point(Player.SPAWN_X,Player.SPAWN_Y);
        var target=companion.targets.get(CampusTargets.LIBRARY);
        var collision=companion.targets.world.navigationCollision();
        try(var planner = new NavigationService(companion.targets)){
            var original=planner.plan(at,null,target,collision);
            check(original.problem().isEmpty()&&original.first().door()!=null,"Library route exists");
            var first=NavigationService.outside(original.first().door());
            var excluded=planner.plan(at,null,target,(x,y,r) -> collision.blocked(x,y,r)||first.distance(new CampusTargets.Point(x,y))<1);
            check(excluded.problem().isEmpty() && excluded.first().door()!=original.first().door(),"Alternate entrance when checked endpoint is obstructed");
            var noDoors=planner.plan(at,null,target,(x,y,r) -> collision.blocked(x,y,r)||target.doors().stream()
                    .anyMatch(d -> NavigationService.outside(d).distance(new CampusTargets.Point(x,y))<1));
            check(noDoors.first()==null&&!noDoors.problem().isEmpty(),"Failed routes have no phantom line");
            for(var leg:excluded.legs()) for(int i=1;i<leg.points().size();i++) {
                check(NavigationService.clear(leg.points().get(i-1),leg.points().get(i),collision,Player.RADIUS),"Every shortcut respects real obstacles");
            }
            check(companion.targets.search("CCTE").stream().anyMatch(t -> t.id().equals("place:community-center-e"))
                    && companion.targets.search("西门").stream().anyMatch(t -> t.id().equals("place:west-gate")),"Search names and abbreviations");
            var multi=companion.targets.locations(CampusTargets.resource("room-booking"));
            check(multi.size()>1,"Room booking has actual choices");
            var online=SchoolResources.all().stream().filter(e -> companion.targets.locations(e).isEmpty()).findFirst().orElseThrow();
            check(companion.targets.locations(online).isEmpty(),"No invented coordinates for online-only entries");
            var ranked=new AtomicReference<List<NavigationService.Route>>();
            onEdt(() -> planner.rank(at,null,multi,ranked::set));
            waitFor(() -> ranked.get()!=null);
            for(int i=1;i<ranked.get().size();i++) check(ranked.get().get(i-1).length() <=ranked.get().get(i).length(),"Sorted by route length");

            var callbacks=new AtomicInteger();
            var picked=new AtomicReference<String>();
            onEdt(() -> {
                planner.request(at,null,target,r -> callbacks.incrementAndGet());
                planner.request(at,null,companion.targets.get(CampusTargets.TOWER),r -> {
                    callbacks.incrementAndGet(); picked.set(r.target().id());
                });
            });
            waitFor(() -> picked.get()!=null);
            check(callbacks.get()==1&&CampusTargets.TOWER.equals(picked.get()),"Only newest background path result applies");
        }

        onEdt(() -> {
            // Deviation needs an open apron. The narrow exterior gate approach does
            // not support a 21-unit sideways step. Spawn-to-library is checked above.
            Player avatar = field(game, "player", Player.class);
            avatar.x = 1293;
            avatar.y = 1015;
            check(NavigationService.clear(game.companionPoint(), new CampusTargets.Point(1314, 1015),
                    collision, Player.RADIUS), "Deviate on continuous walkable paving");
            companion.begin(companion.targets.get(CampusTargets.LIBRARY));
        });
        awaitRoute();
        var latest=new AtomicReference<CampusTargets.Point>();
        onEdt(() -> {
            Player avatar=field(game,"player",Player.class);
            avatar.x+=21;
            latest.set(game.companionPoint());
            var requested=CampusCompanion.class.getDeclaredField("requestedAt");
            requested.setAccessible(true); requested.setLong(companion,0);
            companion.tick();
        });
        NavigationService.Leg newLeg=awaitRoute();
        check(newLeg.points().get(0).equals(latest.get()),"Deviation produces route from new position");
    }

    private static NavigationService.Leg awaitRoute() throws Exception {
        var result=new AtomicReference<NavigationService.Leg>();
        waitFor(() -> {
            onEdt(() -> result.set(companion.leg(CampusTargets.OUTSIDE)));
            return result.get()!=null;
        });
        return result.get();
    }

    private static void verifyConfiguration() throws Exception {
        var temp=home.resolve("portable-campus.zip");
        var values=new Properties(); values.setProperty("quest.first-day.title","测试新标题");
        values.setProperty("stamp.first-footsteps.title","塔印");
        var parsed=CompanionConfig.validate(values,companion.targets,true);
        check(parsed.quests().get(0).title().equals("测试新标题")&&parsed.stamps().get(0).id().equals("first-footsteps"),"Rename keeps stable reward");
        CompanionConfig.writeZip(temp,values);
        check(CompanionConfig.readZip(temp).equals(values),"ZIP export/import round trip");
        var invalid=new Properties(); invalid.putAll(values);
        invalid.setProperty("quest.first-day.step.welcome.target","npc:unknown");
        rejects(() -> CompanionConfig.validate(invalid,companion.targets,true),"Unknown quest reference");
        invalid.clear(); invalid.setProperty("point.point:tower.x","0"); invalid.setProperty("point.point:tower.y","0");
        rejects(() -> CompanionConfig.validate(invalid,companion.targets,true),"A point in the fence is rejected");
        check(CompanionConfig.readZip(temp).equals(values),"Validation never changes the configured file");
        Path malicious=home.resolve("unexpected-entry.zip");
        try(var zip=new java.util.zip.ZipOutputStream(Files.newOutputStream(malicious))){
            zip.putNextEntry(new java.util.zip.ZipEntry("../companion.properties"));
            zip.write(0); zip.closeEntry();
        }
        rejects(() -> CompanionConfig.readZip(malicious),"Archive rejects unknown path");
        check(!game.toggleCompanionDebug(),"Visitor cannot toggle developer debug");
        onEdt(() -> {
            var draft=new CampusContent(); draft.setCompanion(values);
            check(game.commitCampusContent(draft)!=null,"Visitor cannot publish configuration");
            var dev=new GamePanel(DeveloperAccess.Role.DEVELOPER,false);
            check(dev.commitCampusContent(draft)==null,"Developer publishes validated draft");
            var draftBad=draft.copy(); draftBad.setCompanion(invalid);
            check(dev.commitCampusContent(draftBad)!=null,"Illegal draft cannot replace publication");
            var refreshed=new GamePanel(DeveloperAccess.Role.VISITOR,false);
            var newCompanion=field(refreshed,"companion",CampusCompanion.class);
            check(newCompanion.quests.quest(CampusQuests.FIRST).title().equals("测试新标题"),"Visitors receive only validated content");
            dev.stop(); refreshed.stop();
        });
    }

    private static void interactionAndPostcard() throws Exception {
        companion.cancelNavigation();
        String[] buildings={"Library","Community Center W","Innovation Building"};
        int[] counts={4,4,2};
        for(int i=0;i<buildings.length;i++){
            String building=buildings[i];
            var door=companion.targets.world.doors.stream().filter(d -> d.building().name.equals(building)).findFirst().orElseThrow();
            var model=companion.targets.sample(CampusTargets.sceneId(door.building()));
            var seats=model.activities.stream().filter(s -> s.seat()!=null).toList();
            check(seats.size()>=counts[i],"Minimum seats in "+building);
            for (var seat:seats) {
                game.restoreIndoorVisit(new GamePanel.IndoorVisit(door.label(),seat.approach().x(),seat.approach().y()));
                key(KeyEvent.VK_Q);
                var choose=findButton(game,seat.title());
                if(choose!=null) choose.doClick(0);
                findButton(game,"坐下看看").doClick(0);
                check(field(game,"seated",IndoorActivities.Spot.class)!=null,"Sit in "+building);
                key(KeyEvent.VK_ESCAPE);
                var at=game.companionPoint();
                check(!game.companionRoom().blocked(at.x(),at.y(),Player.RADIUS),"Safe standing in "+building);
            }
        }

        var previous=game.companionPoint();
        companion.showDiary(0);
        findButton(game,"新建事项").doClick(0);
        key(KeyEvent.VK_W); key(KeyEvent.VK_F2); key(KeyEvent.VK_TAB); key(KeyEvent.VK_N); key(KeyEvent.VK_R);
        check(game.companionPoint().equals(previous)&&!game.companionNight()&&!game.companionMap(),"Focus keeps movement, doors, map and day actions in the form");
        var title=findName(game,"plan-title",JTextField.class);
        title.setText("  ");
        findName(game,"plan-save",JButton.class).doClick(0);
        check(companion.journal.plans.isEmpty(),"Empty title rejected");
        title.setText("规划会议");
        findName(game,"plan-date",JTextField.class).setText("2026-12-01");
        findName(game,"plan-start",JTextField.class).setText("14:30");
        findName(game,"plan-end",JTextField.class).setText("13:00");
        findName(game,"plan-save",JButton.class).doClick(0);
        check(companion.journal.plans.isEmpty(),"Reversed times rejected");
        findName(game,"plan-end",JTextField.class).setText("15:00");
        findName(game,"plan-save",JButton.class).doClick(0);
        check(companion.journal.plans.values().iterator().next().start().equals(LocalTime.of(14,30)),"Valid plan saved");
        findButton(game,"删除").doClick(0);
        check(companion.journal.plans.isEmpty(),"Delete moves plan to undo");
        findButton(game,"撤销删除").doClick(0);
        check(companion.journal.plans.size()==1,"Undo restores exact item");
        var now=Instant.parse("2026-12-07T02:00:00Z");
        var clock=now.plusSeconds(600).atZone(companion.journal.zone);
        var reminder=new PlayerJournal.Plan("test-reminder","测试提醒",clock.toLocalDate(),clock.toLocalTime(),null,
                companion.journal.zone,"","","",false,15,now,now,false);
        companion.journal.plans.put(reminder.id(),reminder);
        companion.reminders(now);
        var seen=companion.journal.plans.get(reminder.id());
        companion.reminders(now.plusSeconds(1));
        check(seen.notified()&&seen.equals(companion.journal.plans.get(reminder.id())),"Once-per-plan reminder");
        var expired=new PlayerJournal.Plan("expired","测试过期",clock.toLocalDate(),clock.toLocalTime(),null,
                companion.journal.zone,"","","",false,15,now,now,false);
        companion.journal.plans.put(expired.id(),expired);
        companion.reminders(now.plusSeconds(1000));
        check(!companion.journal.plans.get(expired.id()).notified(),"Historical reminders don't fire");
        check(seen.rezone(ZoneId.of("UTC")).start().equals(seen.start()),"Time-zone change retains local clock");
        var photo=game.captureCampusWorld();
        var withFooter=CampusPostcard.compose(photo,game.postcardPlace(),"可运行测试","","lake-observer");
        check(withFooter.getHeight()>photo.getHeight(),"Postcard footer");
        check(photo.getRGB(80,80)==withFooter.getRGB(80,80),"Independent world-only rendering");
        CampusPostcard.write(withFooter,home.resolve("postcard.png"));
        check(javax.imageio.ImageIO.read(home.resolve("postcard.png").toFile()).getWidth()==photo.getWidth(),"Saved PNG can be reopened");
        check(game.companionPoint().equals(previous),"Postcard did not move player");
        for(int[] size:new int[][]{{1280,800},{1440,900},{1920,1080}}){
            game.setSize(size[0],size[1]);
            companion.showDiary(2);
            layout(game); layout(game);
            var back=findButton(game,"返回");
            var absolute=SwingUtilities.convertRectangle(back.getParent(),back.getBounds(),game);
            check(absolute.x>=0&&absolute.y>=0&&absolute.getMaxY()<=size[1]&&absolute.getMaxX()<=size[0],"Footer fits "+size[0]);
            companion.closeView();
        }
        check(game.saveGame(),"Completed system exercise saves");
        game.stop();
    }

    private static void layout(Container c) { c.doLayout(); for(Component child:c.getComponents()) if(child instanceof Container node)layout(node); }
    private static void key(int code) throws Exception {
        game.clearInput();
        game.getActionMap().get(code+"_pressed").actionPerformed(null);
        var method=GamePanel.class.getDeclaredMethod("handleActions");
        method.setAccessible(true); method.invoke(game); game.clearInput();
    }
    private static JButton findButton(Container root,String text) {
        return find(root,c -> c instanceof JButton b&&b.getText().equals(text),JButton.class);
    }
    private static <T extends Component>T findName(Container root,String name,Class<T> type){
        return find(root,c -> name.equals(c.getName()),type);
    }
    private static <T extends Component>T find(Container root,java.util.function.Predicate<Component> condition,Class<T> type){
        for(var c:root.getComponents()){
            if(!c.isVisible())continue;
            if(type.isInstance(c)&&condition.test(c))return type.cast(c);
            if(c instanceof Container more){var result=find(more,condition,type);if(result!=null)return result;}
        }
        return null;
    }
    private static <T>T field(Object instance,String name,Class<T> type) throws Exception {
        var field=instance.getClass().getDeclaredField(name); field.setAccessible(true); return type.cast(field.get(instance));
    }
    private interface Checked {void run() throws Exception;}
    private interface Condition {boolean get() throws Exception;}
    private static void waitFor(Condition ready) throws Exception {
        long deadline=System.nanoTime()+25_000_000_000L;
        while(System.nanoTime()<deadline){if(ready.get())return;Thread.sleep(30);}
        throw new AssertionError("Timed out while waiting on background navigation");
    }
    private static void onEdt(Checked action) throws Exception {
        SwingUtilities.invokeAndWait(() -> {try{action.run();}catch(Exception e){throw new RuntimeException(e);}});
    }
    private static void rejects(Checked action,String name) throws Exception {
        try{action.run();}catch(IllegalArgumentException|java.io.IOException expected){return;}
        throw new AssertionError(name);
    }
    private static void check(boolean condition,String reason){if(!condition)throw new AssertionError(reason);}
}
