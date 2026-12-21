package paipai;
import java.util.*;
import java.nio.file.*;
import net.fabricmc.loader.api.FabricLoader;
import com.google.gson.*;
import paipai.Planner.Step;

/** A successful recipe is remembered as a typed intent, never executable text or a cached game result. */
final class Skills {
    private static final Gson G=new Gson();
    private static Path path(UUID id){return FabricLoader.getInstance().getConfigDir().resolve("carpet-aiplayer").resolve("skills-"+id+".json");}
    static synchronized JsonObject read(UUID id){
        try{Path p=path(id);if(Files.isRegularFile(p)&&Files.size(p)<300000)return JsonParser.parseString(Files.readString(p)).getAsJsonObject();}catch(Exception ignored){}
        return new JsonObject();
    }
    static String key(String s){return Planner.clean(s).replaceAll("[\\s，,。!！]","").replaceFirst("^(?:再|给我|帮我|请)+","");}
    static synchronized boolean learn(UUID id,String prompt,List<Step> plan){
        if(prompt.isBlank()||prompt.length()>256||plan.isEmpty()||plan.stream().anyMatch(step->step.pos()!=null||!Set.of("order","get","craft","smelt","give","withdraw","deposit","harvest","farm","plant","mine","bonemeal","cut","smith","brew","feed","breed","sort","come","wear","inspect").contains(step.op())))return true;
        try{
            var all=read(id);String k=key(prompt);String line=Planner.show(plan);int times=1;
            if(all.has(k))times+=all.getAsJsonObject(k).get("times").getAsInt();
            JsonObject entry=new JsonObject();entry.addProperty("steps",line);entry.addProperty("times",times);all.remove(k);all.add(k,entry);
            while(all.size()>240)all.remove(all.keySet().iterator().next());
            var file=path(id);Files.createDirectories(file.getParent());
            var tmp=Files.createTempFile(file.getParent(),"learn-",".tmp");Files.writeString(tmp,G.toJson(all));Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);return true;
        }catch(Exception ex){return false;}
    }
    static List<Step> lookup(UUID id,String s){
        if(Planner.question(s))return List.of();
        try{
            var all=read(id);String k=key(s);
            var record=all.getAsJsonObject(k);if(record!=null)return Planner.read(record.get("steps").getAsString(),true);
            // Only substitute one explicit quantity in a single verified delivery.
            var qty=java.util.regex.Pattern.compile("([0-9]{1,4}|[一二两三四五六七八九十百]{1,5})(?=[个根座块件把张本瓶支朵颗桶])");
            var m=qty.matcher(k);if(!m.find())return List.of();
            int n=Planner.number(m.group(1));if(n<1||n>64||m.find())return List.of();
            String template=qty.matcher(k).replaceFirst("#");
            for(var e:all.entrySet()){
                var prev=qty.matcher(e.getKey());if(!prev.find()||!template.equals(qty.matcher(e.getKey()).replaceFirst("#")))continue;
                var list=Planner.read(e.getValue().getAsJsonObject().get("steps").getAsString(),true);
                if(list.size()!=1)continue;var st=list.get(0);
                if((st.op().equals("order")||st.op().equals("get"))&&st.n()==Planner.number(prev.group(1)))
                    return List.of(new Step(st.op(),st.item(),n));
            }
        }catch(RuntimeException ignore){}
        return List.of();
    }
    static boolean forget(UUID id){try{Files.deleteIfExists(path(id));return true;}catch(Exception e){return false;}}
}
