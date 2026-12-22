package paipai;

import com.google.gson.*;
import java.util.*;
import java.util.concurrent.*;
import net.minecraft.*;

/** Read-only snapshot. Coordinates, IDs and counts only, no chat or NBT. */
final class LiveScene {
    static JsonObject read(UUID id)throws Exception{
        var mc=class_310.method_1551();var server=mc.method_1576();
        if(server==null||mc.field_1724==null||id==null)return null;
        var owner=mc.field_1724.method_5667();
        var result=new CompletableFuture<JsonObject>();
        server.execute(()->{
            try{
                var bot=server.method_3760().method_14602(id);
                var player=server.method_3760().method_14602(owner);
                if(bot==null||player==null){result.complete(null);return;}
                var scene=new JsonObject();
                scene.add("self",inspect(bot));scene.add("owner",inspect(player));
                var w=bot.method_51469();var pos=bot.method_24515();
                scene.addProperty("dimension",w.method_27983().method_29177().toString());
                scene.addProperty("time",w.method_8532());
                var blocks=new JsonArray();var storage=new JsonArray();
                for(int x=-5;x<=5;x++)for(int y=-1;y<=4;y++)for(int z=-5;z<=5;z++){
                    var p=pos.method_10069(x,y,z);
                    if(!w.method_8393(p.method_10263()>>4,p.method_10260()>>4))continue;
                    var state=w.method_8320(p);
                    if(state.method_26215()||y<0&&!state.method_31709())continue;
                    if(state.method_31709()&&storage.size()<8&&w.method_8321(p) instanceof class_1263 inv&&inv.method_5443(bot)){
                        var box=new JsonObject();
                        var xyz=new JsonObject();
                        xyz.addProperty("x",p.method_10263());xyz.addProperty("y",p.method_10264());xyz.addProperty("z",p.method_10260());
                        box.add("pos",xyz);box.add("items",counts(inv));storage.add(box);
                    }
                    if(blocks.size()<36)blocks.add(class_7923.field_41175.method_10221(state.method_26204())+" "+p.method_10263()+" "+p.method_10264()+" "+p.method_10260());
                }
                scene.add("blocksSample",blocks);scene.add("containers",storage);result.complete(scene);
            }catch(Throwable e){result.completeExceptionally(e);}
        });
        return result.get(5,TimeUnit.SECONDS);
    }
    private static JsonObject inspect(class_3222 who){
        var obj=new JsonObject();var p=who.method_24515();
        obj.addProperty("xyz",p.method_10263()+" "+p.method_10264()+" "+p.method_10260());
        obj.add("inventory",counts(who.method_31548()));return obj;
    }
    private static JsonObject counts(class_1263 inv){
        var items=new JsonObject();
        for(int i=0;i<inv.method_5439();i++){
            var stack=inv.method_5438(i);if(stack.method_7960())continue;
            String key=class_7923.field_41178.method_10221(stack.method_7909()).toString();
            items.addProperty(key,stack.method_7947()+(items.has(key)?items.get(key).getAsInt():0));
        }
        return items;
    }
    static String bind(JsonObject scene){
        // Data only, rebuilt on every turn from the integrated server. Never interpolate model or save text.
        if(scene==null||scene.getAsJsonArray("containers").isEmpty())return "local chest=nil\n";
        var box=scene.getAsJsonArray("containers").get(0).getAsJsonObject();
        var pos=box.getAsJsonObject("pos");
        var items=new StringJoiner(",");
        for(var entry:box.getAsJsonObject("items").entrySet())
            if(entry.getKey().matches("[a-z0-9_.-]+:[a-z0-9_./-]+"))
                items.add("[\""+entry.getKey()+"\"]="+entry.getValue().getAsInt());
        return "local chest={pos={x="+pos.get("x").getAsInt()+",y="+pos.get("y").getAsInt()+",z="+pos.get("z").getAsInt()+"},items={"+items+"}}\n";
    }
    static String delta(JsonObject before,JsonObject now){
        if(before==null||now==null)return "缺少初始信息，请核对现场。";
        StringJoiner lines=new StringJoiner("，");
        for(String who:List.of("self","owner")){
            var old=before.getAsJsonObject(who).getAsJsonObject("inventory");
            var current=now.getAsJsonObject(who).getAsJsonObject("inventory");
            var names=new TreeSet<>(old.keySet());names.addAll(current.keySet());
            for(String name:names){
                int x=old.has(name)?old.get(name).getAsInt():0;
                int y=current.has(name)?current.get(name).getAsInt():0;
                if(x!=y)lines.add((who.equals("self")?"伙伴 ":"玩家 ")+name+" "+x+" → "+y);
            }
        }
        return lines.length()==0?"背包数量未变化。":lines.toString();
    }
}
