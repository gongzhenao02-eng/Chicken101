import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;

/** Read from the shipped game classes, without activating test-only navigation. */
public final class CatalogTest {
    public static void main(String[] args)throws Exception{
        var records=new TreeMap<String,String>();
        var world=new CampusWorld();
        var index=new CampusTargets(world,new CampusContent());
        for(var t:index.all()){
            String doors=t.doors().stream().map(d->"door:"+CampusTargets.doorId(d)).collect(Collectors.joining(","));
            String locations=t.kind()!=CampusTargets.Kind.RESOURCE?"":index.locations(CampusTargets.resource(t.id())).stream().map(CampusTargets.Target::id).collect(Collectors.joining(","));
            String row=String.join("\t",t.kind().name(),t.title(),Objects.toString(t.scene(),""),t.point()==null?"":String.valueOf(t.point().x()),t.point()==null?"":String.valueOf(t.point().y()),doors,locations);
            if(records.put(t.id(),row)!=null)throw new AssertionError("Duplicate "+t.id());
        }
        int k=0;
        for(var c:world.cats)records.put("cat-"+k++,"CAT\t"+c.name+"\tcampus\t"+c.x+"\t"+c.y+"\t\t");
        var lines=new ArrayList<String>();lines.add("id\tkind\ttitle\tscene\tx\ty\tdoors\tlocations");
        for(var entry:records.entrySet())lines.add(entry.getKey()+"\t"+entry.getValue());
        Files.write(Path.of(args[0]),lines);
    }
}
