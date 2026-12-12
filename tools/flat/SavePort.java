import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import java.security.MessageDigest;

/** Offline, opt-in conversion. No modifications to the input profile. */
public final class SavePort {
    static final String MAP="save.properties",JOURNAL="companion.properties",CAL="private-calendar.properties",FORUM="campus-community.properties";
    static final Set<String> FILES=Set.of(MAP,JOURNAL,CAL,FORUM);
    static final int MAX=8*1024*1024;
    static Properties read(byte[] bytes,boolean utf8)throws IOException{
        if(bytes.length>MAX)throw new IOException("文件超过 8 MiB");
        var p=new Properties();
        if(utf8)p.load(new StringReader(new String(bytes,StandardCharsets.UTF_8)));
        else p.load(new ByteArrayInputStream(bytes));
        return p;
    }
    static void validate(String name,byte[] bytes,String role)throws IOException{
        var p=read(bytes,name.equals(CAL)||name.equals(FORUM));
        if(p.isEmpty())throw new IOException("空文件");
        switch(name){
            case MAP->{
                if(!Set.of("mapVersion","avatar","x","y","zoom","night","musicMuted","residenceCourtyards","explored","places").containsAll(p.stringPropertyNames()))throw new IOException("未知地图字段");
                if(!"dku-registered-model-v36".equals(p.getProperty("mapVersion")))throw new IOException("仅支持当前 v36 地图，请先在原版副本中确认兼容性");
                double x=Double.parseDouble(p.getProperty("x")),y=Double.parseDouble(p.getProperty("y"));
                if(!Double.isFinite(x+y)||x<0||y<0||x>CampusWorld.WIDTH||y>CampusWorld.HEIGHT)throw new IOException("落点越界");
                System.out.printf("地图 v36 · %s · (%.2f, %.2f)%n",p.getProperty("avatar","legacy"),x,y);
            }
            case JOURNAL->{
                var j=PlayerJournal.restore(role,p);
                if(j.readOnly||!j.warning.isEmpty()||!j.snapshot().stringPropertyNames().containsAll(p.stringPropertyNames()))throw new IOException("身份、版本或手记字段不兼容");
                System.out.printf("计划 %d · 收藏 %d · 任务 %d · 印章 %d%n",j.plans.size(),j.favorites.size(),j.quests.size(),j.stamps.size());
            }
            case CAL,FORUM->{
                CampusCommunityRepository.Snapshot a;
                try {
                    var method=CampusCommunityRepository.class.getDeclaredMethod("decode",Properties.class);
                    method.setAccessible(true);
                    a=(CampusCommunityRepository.Snapshot)method.invoke(null,p);
                } catch(ReflectiveOperationException e){throw new IOException("无法读取旧日程或帖子",e);}
                if(name.equals(CAL)&&!a.posts().isEmpty())throw new IOException("私人日程不能包含帖子");
                System.out.printf("%s · 日程 %d · 帖子 %d · 评论 %d%n",name.equals(CAL)?"私人":"共用",a.schedules().size(),a.posts().size(),a.posts().stream().mapToInt(v->v.comments().size()).sum());
            }
            default->throw new IOException("文件类型不支持");
        }
    }
    static String hash(byte[] b)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));}
    static Set<String> permitted(String role)throws IOException{
        return switch(role){case "PLAYER"->Set.of(MAP,JOURNAL,CAL);case "VISITOR"->Set.of(MAP,JOURNAL);case "SHARED"->Set.of(FORUM);default->throw new IOException("身份不支持");};
    }
    static Map<String,byte[]> collect(Path source,String role)throws Exception{
        var files=new TreeMap<String,byte[]>();
        for(String name:permitted(role)){
            Path f=source.resolve(name);
            if(Files.isRegularFile(f,LinkOption.NOFOLLOW_LINKS)){
                if(Files.size(f)>MAX)throw new IOException("文件过大");
                var bytes=Files.readAllBytes(f);validate(name,bytes,role);files.put(name,bytes);
            }
        }
        if(files.isEmpty())throw new IOException("没有可导出的进度");
        return files;
    }
    static void write(Path file,String role,Map<String,byte[]> files)throws Exception{
        Properties meta=new Properties();meta.setProperty("format","DKU25-1");meta.setProperty("role",role);
        try(var out=new ZipOutputStream(Files.newOutputStream(file,StandardOpenOption.CREATE_NEW))){
            for(var e:files.entrySet()){
                out.putNextEntry(new ZipEntry(e.getKey()));out.write(e.getValue());out.closeEntry();
                meta.setProperty(e.getKey(),hash(e.getValue()));
            }
            out.putNextEntry(new ZipEntry("manifest.properties"));meta.store(out,null);out.closeEntry();
        }
    }
    record Pack(String role,Map<String,byte[]> files){}
    static Pack unpack(Path file)throws Exception{
        var files=new TreeMap<String,byte[]>();
        try(var in=new ZipInputStream(Files.newInputStream(file))){
            for(ZipEntry e;(e=in.getNextEntry())!=null;){
                String k=e.getName();
                if((!FILES.contains(k)&&!k.equals("manifest.properties"))||files.containsKey(k))throw new IOException("未知或重复文件");
                var b=in.readNBytes(MAX+1);if(b.length>MAX)throw new IOException("超限");files.put(k,b);
            }
        }
        if(!files.containsKey("manifest.properties")||files.size()<2)throw new IOException("缺少清单或进度");
        var meta=read(files.remove("manifest.properties"),false);var role=meta.getProperty("role","");
        if(!"DKU25-1".equals(meta.getProperty("format"))||!permitted(role).containsAll(files.keySet()))throw new IOException("包类型与身份不符");
        for(var e:files.entrySet()){
            if(!hash(e.getValue()).equals(meta.getProperty(e.getKey())))throw new IOException("校验失败");
            validate(e.getKey(),e.getValue(),role);
        }
        return new Pack(role,files);
    }
    static int install(Pack pack,Path dest,boolean apply)throws Exception{
        int count=0;
        for(var e:pack.files.entrySet()){
            Path dst=dest.resolve(e.getKey());
            if(Files.exists(dst,LinkOption.NOFOLLOW_LINKS)){
                if(!Files.isRegularFile(dst,LinkOption.NOFOLLOW_LINKS)||Files.size(dst)!=e.getValue().length||!Arrays.equals(e.getValue(),Files.readAllBytes(dst)))throw new IOException("目标已有不同的 "+e.getKey()+"。不覆盖，请选择空白档案。");
            }else count++;
        }
        if(apply){
            Files.createDirectories(dest);
            for(var e:pack.files.entrySet()){
                var dst=dest.resolve(e.getKey());
                if(Files.exists(dst,LinkOption.NOFOLLOW_LINKS))continue;
                var tmp=Files.createTempFile(dest,".transfer-",".tmp");
                try{Files.write(tmp,e.getValue());Files.move(tmp,dst);}finally{Files.deleteIfExists(tmp);}
            }
        }
        return count;
    }
    static Path owner(Path root,Console console)throws IOException{
        var profile=new LocalProfiles(root).login(console.readLine("本机用户名　"),console.readPassword("密码　"));
        if(profile==null)throw new IOException("本机身份验证失败");
        return profile.directory();
    }
    public static void main(String[] args)throws Exception{
        Console c=System.console();
        if(c==null||args.length<2){System.out.println("请从终端运行 export <旧档根目录> <VISITOR|PLAYER|SHARED> <新文件.zip> 或 import <文件.zip> <desktop|web|godot>");return;}
        if(args[0].equals("export")&&args.length==4){
            Path src=Path.of(args[1]);String role=args[2];if(role.equals("PLAYER"))src=owner(src,c);
            var files=collect(src,role);
            if("YES".equals(c.readLine("导出 "+role+" · 可能含私人资料，确认本人有权备份后输入 YES　")))write(Path.of(args[3]),role,files);
        }else if(args[0].equals("import")&&args.length==3&&Set.of("desktop","web","godot").contains(args[2])){
            var pack=unpack(Path.of(args[1]));Path home=Path.of(System.getProperty("user.home"));
            if(args[2].equals("godot"))home=home.resolve("Library/Application Support/DKU Online V1");
            var root=home.resolve(".dku-online-v1").resolve(args[2]).resolve(".dku-explorer");
            Path dest=pack.role.equals("PLAYER")?owner(root,c):root;
            int count=install(pack,dest,false);
            System.out.printf("%s · %s · 将新增 %d 个文件。已有不同内容时拒绝覆盖。%n",args[2],pack.role,count);
            if(count>0&&"YES".equals(c.readLine("请确保游戏已关闭。确认归属后输入 YES　")))System.out.println("已写入 "+install(pack,dest,true)+" 个文件");
        }else throw new IOException("参数不正确");
    }
}
