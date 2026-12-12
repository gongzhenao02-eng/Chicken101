import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.time.*;
/** Two isolated players, one private schedule and one local forum post. */
public class ProfilePortTest {
    static LocalProfiles.Profile add(Path root,String user,boolean copy)throws IOException{
        var local=new LocalProfiles(root);
        String key=UUID.randomUUID().toString();
        var registration=LocalProfiles.registration(user,user,key.toCharArray());
        var profile=local.create(registration,key.toCharArray(),PlayableAvatar.QINGHE,copy);
        if(!local.login(user,key.toCharArray()).equals(profile))throw new AssertionError();
        return profile;
    }
    static void restore(Path src,Path dest,String role,int expected)throws Exception{
        var file=Files.createTempDirectory("dku-test-port-").resolve("save.zip");
        SavePort.write(file,role,SavePort.collect(src,role));
        var pack=SavePort.unpack(file);
        if(SavePort.install(pack,dest,false)!=expected || SavePort.install(pack,dest,true)!=expected
            || SavePort.install(pack,dest,true)!=0)throw new AssertionError(role);
    }
    public static void main(String[] args)throws Exception{
        var home=Files.createTempDirectory("dku-profile-port");
        var fresh=Files.createTempDirectory("dku-fresh-port");
        System.setProperty("user.home",home.toString());
        var source=PlayerSession.root();
        SavePort.install(SavePort.unpack(Path.of(args[0])),source,true);
        var old=add(source,"test_user",true);
        var item=new CampusCommunityData.Schedule(UUID.randomUUID(),"私人日程","",LocalDate.of(2026,12,6),
                LocalTime.of(9,0),LocalTime.of(10,0),"图书馆",CampusCommunityData.Category.STUDY);
        PlayerSession.player(old).community().saveSchedule(item,false);
        var shared=PlayerSession.legacy(DeveloperAccess.Role.VISITOR).community();
        shared.savePost(null,"本机讨论","测试帖子",CampusCommunityData.Section.EVENTS,"游客",null);
        System.setProperty("user.home",fresh.toString());
        var root=PlayerSession.root();
        var first=add(root,"test_user",false);var second=add(root,"second_user",false);
        restore(old.directory(),first.directory(),"PLAYER",3);
        if(PlayerSession.player(first).community().schedule(item.id())==null ||
           PlayerSession.player(second).community().schedule(item.id())!=null ||
           Files.exists(PlayerSession.player(second).map()) ||
           !PlayerSession.player(second).community().posts(null,"",false).isEmpty())throw new AssertionError();
        restore(source,root,"SHARED",1);
        if(PlayerSession.player(second).community().posts(null,"",false).size()!=1)throw new AssertionError();
        System.out.println("PASS 3 private files + 1 separate shared file, repeated import adds 0; second account sees the shared post only.");
    }
}
