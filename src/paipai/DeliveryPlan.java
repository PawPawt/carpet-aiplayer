package paipai;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import com.google.gson.*;
import net.minecraft.*;
import com.dwinovo.numen.api.agent.loop.ModelRequest;
import com.dwinovo.numen.api.agent.llm.ConvoState.Msg;
import com.dwinovo.numen.api.agent.provider.*;

/** Compile multi-product requests against the active recipe manager. The only actuator is Numen's Lua tool. */
final class DeliveryPlan {
    static final Pattern COUNT=Pattern.compile("([一二三四五六七八九十两百零0-9]{1,4})[个只把根块组座颗件条套张枚盏支]?([^一二三四五六七八九十两百零0-9、,，。！和与及再]+)");
    static final Pattern STOCK=Pattern.compile("STOCK:([0-9]+):([a-z0-9_:./-]+):([0-9]+)");
    static final String SCAN="""
        local m=minecraft
        local boxes=m.find_blocks("chest","barrel",{radius=16,count=12})
        for i,b in ipairs(boxes) do
          local a=m.block(b.pos)
          for _,v in ipairs(a.inventories or {}) do
            for _,s in ipairs(v.items or {}) do
              print("STOCK:"..i..":"..s.item..":"..s.count)
            end
          end
          print("BOX:"..i..":"..b.pos.x..":"..b.pos.y..":"..b.pos.z)
        end
        if m.find_block("crafting_table") then print("TABLE_PRESENT") end
        print("SCAN_END")
        """;
    static final String GROUND="""
        for i,e in ipairs(minecraft.entities("item",{radius=16})) do
          if i>16 then break end
          print("DROP:"..i..":"..e.item..":"..e.count)
        end
        """;
    static final String PREFIX="local m=minecraft\n-- recipe plan\n";
    static AssistantTurn lua(String code,String label){
        var obj=new JsonObject();obj.addProperty("description",label);obj.addProperty("code",code);
        return new AssistantTurn("",List.of(new LlmToolCall("call_"+UUID.randomUUID().toString().replace("-",""),"Lua",obj.toString())),null);
    }
    static AssistantTurn reply(String s){return new AssistantTurn(s,List.of(),null);}
    static String key(class_1792 it){return class_7923.field_41178.method_10221(it).toString();}
    static Map<String,Integer> goals(String query){
        var goals=new LinkedHashMap<String,Integer>();
        String target=query.split("(?:材料|原料|做好|做完|交给|送到|送给|别动|不要动|只能用|用附近|放在)",2)[0];
        if(!target.matches(".*(做|造|合成|缺|需要|制作|弄|给我|想要).*")||target.matches(".*(不要|别做|先别|不许|禁止|取消|停止|不想|怎么|如果|要不要|能否|能不能|几个|告诉我|教我|不是|[?？吗]).*"))return goals;
        Matcher matcher=COUNT.matcher(target);
        while(matcher.find()){
            int n=Planner.number(matcher.group(1));
            if(n<1||n>64||matcher.group().contains("组"))return Map.of();
            String name=matcher.group(2).replaceFirst("(请|帮我|拿来|给我|放进|放到|就行|吧|啊|呀|回来|并|然后).*$","").strip();
            String id=Planner.id(name);
            class_1792 item=Storage.resolve(id);
            if(item==null||item==class_1802.field_8162)return Map.of();
            goals.merge(key(item),n,Integer::sum);
        }
        return goals.size()>8?Map.of():goals;
    }
    static AssistantTurn tryPlan(UUID companion,ModelRequest req)throws Exception{
        if(req.tools().stream().noneMatch(t->t.name().equals("Lua")))return null;
        String query="",receipt="",previous=""; int attempts=0;
        for(int i=req.messages().size()-1;i>=0;i--){
            var msg=req.messages().get(i);
            if(msg instanceof Msg.User u&&u.content().strip().startsWith("<query ")){
                String raw=u.content().strip();int end=raw.lastIndexOf("</query>");if(end<0)return null;
                query=raw.substring(raw.indexOf('>')+1,end).strip();break;
            }
            if(msg instanceof Msg.Tool t&&receipt.isEmpty())receipt=t.content();
            if(msg instanceof Msg.Assistant a){
                if(a.turn().toolCalls().isEmpty())return null;
                for(var call:a.turn().toolCalls()){
                    attempts++;
                    if(previous.isEmpty()&&call.name().equals("Lua"))previous=JsonParser.parseString(call.arguments()).getAsJsonObject().get("code").getAsString();
                }
            }
        }
        if(query.isBlank()||query.contains("不要拿")||query.matches(".*[?？吗].*"))return null;
        if(previous.startsWith(PREFIX)){
            if(receipt.contains("DELIVERY_DONE")&&receipt.contains("\"success\":true"))return reply(Handoff.received(companion)?"做好了，成品都交到你背包里了。":"交付未全部确认，请检查背包空间和地上的物品。");
            Handoff.cancel(companion);
            if(receipt.contains("CRAFT_DONE")&&receipt.contains("\"success\":true"))return reply("做好了，成品已经放进我的背包。");
            return null;
        }
        if(attempts>0&&!previous.endsWith(SCAN))return null;
        boolean warehouse=query.matches(".*(?:材料|原料|仓库|箱子里|箱子中|箱中|储物箱).*")&&query.matches(".*(?:仓库|箱|木桶).*")&&!query.matches(".*(?:别|不准|禁止|不要|不用)(?:动|拿|碰|取|用|开|去|从).{0,3}(?:箱|仓库).*");
        boolean ground=query.matches(".*(?:地上|掉落|捡|拾取|落在).*")&&!query.matches(".*(?:别|禁止|不要|不用)(?:捡|拾取).*");
        boolean give=query.matches(".*(给我|送到|送来|送回|交付|拿来|我缺|我需要|我想要).*")&&!query.matches(".*(自己.*背包|别给|不要给|留着).*");
        var mc=class_310.method_1551();var server=mc.method_1576();
        if(server==null)return null;
        final String prompt=query,report=receipt;
        var result=new CompletableFuture<AssistantTurn>();
        server.execute(()->{
            try{
                var bot=server.method_3760().method_14602(companion);
                var order=goals(prompt);
                if(bot==null||order.isEmpty()){result.complete(null);return;}
                if((warehouse||ground)&&report.isEmpty()){result.complete(lua((ground?GROUND:"")+SCAN,"查找储物箱，清点可用材料和工作台"));return;}
                if((warehouse||ground)&&!report.contains("SCAN_END")){result.complete(null);return;}
                var boxes=new LinkedHashMap<Integer,String>();var stock=new LinkedHashMap<Integer,Map<String,Integer>>();
                var loc=Pattern.compile("BOX:(\\d+):(-?\\d+):(-?\\d+):(-?\\d+)").matcher(report);
                while(loc.find())boxes.put(Integer.parseInt(loc.group(1)),"{x="+loc.group(2)+",y="+loc.group(3)+",z="+loc.group(4)+"}");
                if(ground){
                    var drops=Pattern.compile("DROP:([0-9]+):([a-z0-9_:./-]+):([0-9]+)").matcher(report);
                    while(drops.find()){
                        var item=Storage.resolve(drops.group(2));if(item==null||prompt.contains("别动"+item.method_7848().getString()))continue;
                        stock.put(-Integer.parseInt(drops.group(1)),Map.of(key(item),Integer.parseInt(drops.group(3))));
                    }
                }
                var items=STOCK.matcher(warehouse?report:"");
                while(items.find()){
                    int k=Integer.parseInt(items.group(1));String id=items.group(2);
                    var type=Storage.resolve(id);if(type==null||!boxes.containsKey(k)||prompt.contains("别动"+type.method_7848().getString()))continue;
                    stock.computeIfAbsent(k,x->new LinkedHashMap<>()).merge(key(type),Math.min(2304,Integer.parseInt(items.group(3))),Integer::sum);
                }
                String plan=Crafting.lua(bot,order,boxes,stock,give,report.contains("TABLE_PRESENT"));
                if(plan!=null&&give)Handoff.start(bot,order);
                result.complete(plan==null?null:lua(plan,give?"按配方备料、制作并交给玩家":"按实际配方制作并检查背包"));
            }catch(Throwable e){result.completeExceptionally(e);}
        });return result.get(5,TimeUnit.SECONDS);
    }
}