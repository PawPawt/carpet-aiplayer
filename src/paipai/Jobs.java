package paipai;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.*;
import net.minecraft.server.MinecraftServer;
import java.util.*;
import paipai.Planner.Step;
import static paipai.Toolkit.*;

/** Closed, bounded task scheduler. Only the host's tagged Carpet fake may execute actions. */
final class Jobs {
    private static Jobs active;
    private final MinecraftServer server;
    private final UUID id;
    private final class_3222 bot;
    private final List<Step> plan;
    private final String prompt;
    private final Deque<Step> todo=new ArrayDeque<>();
    private final Map<String,Integer> attempts=new HashMap<>();
    private final Set<class_2338> inaccessible=new HashSet<>();
    private Toolkit t;
    private Navigator nav;
    private FieldWork field;
    private Husbandry livestock;
    private RouteWork route;
    private Workshop station;
    private Misc misc;
    private Step step;
    private class_2338 dest;
    private int age,started,ticks,completed;
    private String error="",summary="",goal="";
    private boolean scanned;
    private static final Map<String,String> ORES=Map.ofEntries(
        Map.entry("raw_iron","iron_ore"),Map.entry("raw_copper","copper_ore"),Map.entry("raw_gold","gold_ore"),
        Map.entry("coal","coal_ore"),Map.entry("diamond","diamond_ore"),Map.entry("emerald","emerald_ore"),
        Map.entry("redstone","redstone_ore"),Map.entry("lapis_lazuli","lapis_ore"),Map.entry("quartz","nether_quartz_ore"),
        Map.entry("cobblestone","stone"),Map.entry("cobbled_deepslate","deepslate"));
    private static final Map<String,String> HUNT=Map.of("ender_pearl","enderman","bone","skeleton","string","spider","gunpowder","creeper","rotten_flesh","zombie","blaze_rod","blaze","slime_ball","slime");
    static void init(){
        ServerTickEvents.END_SERVER_TICK.register(s->{
            Jobs j=active;if(j==null||j.server!=s)return;
            try{j.tick();}catch(RuntimeException|LinkageError ex){ex.printStackTrace();j.finish("执行异常，已停止。"+ex.getClass().getSimpleName());}
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(s->{if(busy(s))active.finish(null);});
    }
    static boolean busy(MinecraftServer s){return active!=null&&active.server==s;}
    private Jobs(MinecraftServer s,UUID owner,class_3222 b,class_2338 hit,String raw,List<Step> list){
        server=s;id=owner;bot=b;prompt=raw;plan=List.copyOf(list);todo.addAll(plan);
        t=new Toolkit(bot,hit);nav=new Navigator(bot);
    }
    static void control(class_310 mc,String op){
        var s=mc.method_1576();if(s==null||mc.field_1724==null)return;var id=mc.field_1724.method_5667();
        s.execute(()->{if(busy(s)&&active.id.equals(id)){
            if(op.equals("stop"))active.finish("已停止任务。已取得的物品留在假人背包，工作站中的材料原地保留。");
            else Body.say(s,"任务中 · "+active.goal+" · 当前 "+(active.step==null?"准备":active.step.encode())+" · /ai stop 停止");
        }});
    }
    private static boolean allowedMode(class_3222 b,List<Step> list){
        if(b.field_13974.method_14257()==class_1934.field_9215)return true;
        return b.method_7337()&&list.stream().allMatch(st->switch(st.op()){
            case "go","come","follow","mark","visit","escape","wait" -> true;
            default -> false;
        });
    }
    static void start(class_310 mc,String raw,List<Step> list){
        if(list.isEmpty())return;
        var server=mc.method_1576();if(server==null||mc.field_1724==null)return;var id=mc.field_1724.method_5667();
        var hit=mc.field_1765 instanceof class_3965 h&&h.method_17783()==class_239.class_240.field_1332?h.method_17777().method_10062():null;
        server.execute(()->{
            var p=server.method_3760().method_14602(id);if(p==null||!server.method_19466(p.method_7334()))return;
            var b=server.method_3760().method_14566(Body.NAME);
            if(busy(server)||TreeJob.busy(server)||Controls.busy(server)){Body.say(server,"已有任务，请用 /ai status 查看或 /ai stop 停止。");return;}
            if(!Body.mine(b,id)){Body.say(server,"请先用 /ai spawn 或 /player MC_GPT spawn 召唤假人。");return;}
            if(!b.method_5805()||!allowedMode(b,list)){Body.say(server,"此任务需要生存模式。创造模式可以在地面行走、跟随和寻路。");return;}
            active=new Jobs(server,id,b,p.method_51469()==b.method_51469()?hit:null,raw,list);
            active.goal=list.size()>12?"区域挖掘 "+list.size()+" 格":Planner.show(list);Body.say(server,"已接单 · "+active.goal);
        });
    }
    private void reset(){
        if(field!=null)field.stop();if(livestock!=null)livestock.stop();if(route!=null)route.stop();if(misc!=null)misc.stop();
        if(nav!=null&&route==null)nav.stop();field=null;livestock=null;station=null;route=null;misc=null;dest=null;step=null;ticks=0;
    }
    private void finish(String msg){
        active=null;
        try{reset();}finally{if(scanned)t.save();if(msg!=null)Body.say(server,msg);}
    }
    private void say(String m){Body.say(server,m);}
    private int fail(String m){error=m;return -1;}
    private int result(String m){if(!m.startsWith("OK "))return fail(m);summary=m.substring(3);return 1;}
    private int before(Step... more){todo.addFirst(step);for(int i=more.length-1;i>=0;i--)todo.addFirst(more[i]);return 2;}
    private int replace(Step... more){for(int i=more.length-1;i>=0;i--)todo.addFirst(more[i]);return 2;}
    private void scan(){t.scan();t.boxes.removeAll(inaccessible);scanned=true;}
    private int travel(class_2338 p,double distance){
        if(p==null)return fail("找不到目标位置。");
        int status=nav.tick(p,distance);if(status<0)return fail(nav.reason());if(status==1)nav.stop();return status;
    }
    private void tick(){
        var p=server.method_3760().method_14602(id);
        if(p==null||!server.method_19466(p.method_7334())||!p.method_5805()||!Body.mine(bot,id)||server.method_3760().method_14566(Body.NAME)!=bot||!bot.method_5805()||!allowedMode(bot,plan)){
            finish("玩家或假人状态变化，已停止。");return;
        }
        if(bot.method_5809()||bot.method_5771()||bot.method_6032()<=6||bot.method_5669()<40){finish("假人着火、低血量或缺氧，已中止。");return;}
        if(++age>72000&&!(step!=null&&step.op().equals("follow"))||started>420){finish("超出任务时间或拆解上限，已停止。");return;}
        if(bot.method_51469()!=t.world){
            if(step!=null&&Set.of("portal","waystone").contains(step.op())){reset();t.save();t=new Toolkit(bot,null);scanned=false;nav=new Navigator(bot);inaccessible.clear();say("已到达 "+t.world.method_27983().method_29177()+"。");}
            else {finish("维度发生变化，已停止原任务。");return;}
        }
        if(step==null){
            if(todo.isEmpty()){
                if(!Skills.learn(id,prompt,plan))say("任务已完成，但没有写入技能文件。");
                finish("任务完成 · "+goal);return;
            }
            step=todo.removeFirst();started++;ticks=0;error="";summary="";
        }
        ticks++;
        int state=execute(p);
        if(state==0)return;
        if(state<0){
            if(Set.of("mine","gather","harvest").contains(step.op())&&!todo.isEmpty()&&todo.peekFirst().op().equals("need")){
                var needStep=todo.peekFirst();String source=step.op().equals("mine")?"矿场":step.op().equals("harvest")?"农场":"林场";
                var known=t.recall(source);
                if(known!=null&&t.d(known)>16&&attempts.merge(source+needStep.item(),1,Integer::sum)==1){
                    say("附近没有取得所需材料，改去已记录的"+source+"。");todo.addFirst(new Step("visit",source,1));reset();return;
                }
                if(t.count(needStep.item())>=needStep.n()){reset();return;}
                error+=" 还缺 "+label(needStep.item())+" × "+(needStep.n()-t.count(needStep.item()))+"。";
            }
            if(step.op().equals("produce")&&attempts.merge("retry-make:"+step.item(),1,Integer::sum)<=1){say("合成时条件变化，重查材料。");reset();return;}
            if(step.op().equals("fetch")&&dest!=null&&inaccessible.add(dest)&&inaccessible.size()<8){
                say("这个容器无法使用，重新查找来源。");reset();return;
            }
            String detail=step.encode()+" · "+error;finish("任务未完成 · "+detail+"  目标 "+goal);return;
        }
        if(state==1){completed++;if(!summary.isBlank())say(summary);}
        reset();
    }
    private int execute(class_3222 owner){
        String op=step.op(),item=step.item();int n=step.n();
        switch(op){
            case "order","get" -> {
                if(Storage.filter(item)==null)return fail("物品未注册，未尝试生成成品。");
                return replace(new Step("need",item,n),new Step("give",item,n));
            }
            case "need" -> {return supply(item,n);}
            case "give","come","follow" -> {
                if(owner.method_51469()!=t.world){
                    var from=t.world.method_27983();var to=owner.method_51469().method_27983();
                    if(((from.equals(class_1937.field_25179)&&to.equals(class_1937.field_25180))||(from.equals(class_1937.field_25180)&&to.equals(class_1937.field_25179)))&&
                            t.find("nether_portal"::equals)!=null&&attempts.merge("cross",1,Integer::sum)<=2){
                        say("你在另一维度，我会从附近的下界传送门过去。");
                        return before(new Step("portal"));
                    }
                    return fail("你和我不在同一维度，附近没有可达的传送门。");
                }
                double d=owner.method_5858(bot);
                if(d>(op.equals("follow")?10:6)||!owner.method_6057(bot)){
                    int r=travel(owner.method_24515(),!owner.method_6057(bot)?1:1.8);
                    if(r<=0)return r;
                }
                nav.stop();t.pack.lookAt(owner.method_33571());
                if(op.equals("follow"))return 0;
                return op.equals("give")?result(t.give(owner,item,n)):1;
            }
            case "mark" -> {
                t.remember(item,bot.method_24515());if(!t.save())return fail("地标无法保存。");return result("OK 已记住 "+item+"。");
            }
            case "visit" -> {return travel(t.recall(item),0);}
            case "go" -> {return travel(step.pos(),0);}
            case "wait" -> {return ticks>=n*20?1:0;}
            case "bridge","tunnel","fly","boat","rail" -> {
                if(route==null)route=new RouteWork(bot,op,step.pos());int r=route.tick();if(r==1)summary=route.reason();return r<0?fail(route.reason()):r;
            }
            case "mine","gather","plant","farm","harvest","bonemeal","dig" -> {
                if(op.equals("dig")&&step.pos()!=null&&t.at(step.pos()).matches("air|cave_air|void_air"))return 1;
                if(field==null){
                    if(t.inv.method_7376()<0&&!op.equals("dig")&&attempts.merge("unload",1,Integer::sum)<4)
                        return before(new Step("unload"),new Step("go","*",1,bot.method_24515().method_10062()));
                    field=new FieldWork(bot,op,item,n,step.pos()!=null?step.pos():t.focus);
                }
                int r=field.tick();if(r<0)return fail(field.reason());if(r>0){
                    summary=field.reason();
                    if(op.equals("mine")&&t.count("torch")>0&&t.world.method_8314(class_1944.field_9282,bot.method_24515())<=3
                            &&t.world.method_22339(bot.method_24515())<7&&bot.method_24828()){
                        var base=bot.method_24515().method_10074();int selected=t.inv.field_7545;
                        if(!t.world.method_8320(base).method_31709()&&t.world.method_8320(base).method_26206(t.world,base,class_2350.field_11036)
                             &&t.world.method_8320(bot.method_24515()).method_26215()&&t.select("torch")&&t.click(base,class_2350.field_11036))summary+=" 已插火把。";
                        t.pack.setSlot(selected+1);
                    }
                }return r;
            }
            case "feed","breed","shear","milk","fish","hunt","waitcrop" -> {
                if(livestock==null)livestock=new Husbandry(bot,op,item,n,t.focus);
                int r=livestock.tick();if(r<0)return fail(livestock.reason());if(r>0)summary=livestock.reason();return r;
            }
            case "sort","inspect","deposit","withdraw","fetch","file" -> {
                boolean take=op.equals("withdraw")||op.equals("fetch");
                if(dest==null){
                    if(step.pos()!=null)dest=step.pos();
                    else {scan();dest=t.box(item,take,op.equals("file"));}
                    if(dest==null)return fail("附近和已记住的仓库没有可用容器或匹配物品。");
                }
                int r=travel(dest,3.2);if(r<=0)return r;t.pack.lookAt(class_243.method_24953(dest));
                return result(Storage.run(bot,dest,take?"withdraw":op.equals("file")?"deposit":op,item,n));
            }
            case "store","unload" -> {
                scan();var next=new ArrayList<Step>();Set<String> seen=new HashSet<>();
                for(var s:t.inv.field_7547){
                    if(s.method_7960()||!seen.add(key(s)))continue;
                    if(op.equals("unload")&&(s.method_7963()||s.method_7938()||s.method_19267()||s.method_7947()<8))continue;
                    var b=t.box(key(s),false,true);if(b!=null)next.add(new Step("file",key(s),0,b));
                }
                if(next.isEmpty())return fail("没有找到同类库存或带有匹配分类告示牌的箱子。");
                return replace(next.toArray(Step[]::new));
            }
            case "restock" -> {
                if(dest==null){scan();dest=t.box(item,false,false);}
                if(dest==null)return fail("没有目标仓库。");
                int stored=Storage.count(bot,dest,item);if(stored<0)return fail("无法核实仓库库存。");
                if(stored>=n)return 1;
                return replace(new Step("makeonly",item,n-stored),new Step("deposit",item,n-stored,dest));
            }
            case "makeonly" -> {return supply(item,n);}
            case "craft","produce" -> {
                if(dest==null){
                    String small=Crafting.run(bot,null,item,n);
                    if(small.startsWith("OK "))return result(small);
                    dest=t.find("crafting_table"::equals);
                    if(dest==null){
                        if(op.equals("produce")&&!item.equals("crafting_table")&&attempts.merge("bench",1,Integer::sum)<=2){
                            if(t.count("crafting_table")==0)return replace(new Step("need","crafting_table",1),new Step("bench"));
                            return before(new Step("bench"));
                        }
                        return fail(small+" 附近没有工作台。");
                    }
                }
                int r=travel(dest,3.2);if(r<=0)return r;t.pack.lookAt(class_243.method_24953(dest));
                String made=Crafting.run(bot,dest,item,n);
                if(!made.startsWith("OK ")&&op.equals("produce")&&attempts.merge("replan:"+item,1,Integer::sum)<=2)return 2;
                return result(made);
            }
            case "smelt","brew","repair","cut","smith","enchant" -> {
                if(dest==null)dest=t.find(b->switch(op){
                    case "smelt"->b.equals("furnace");case "brew"->b.equals("brewing_stand");case "repair"->b.equals("anvil")||b.endsWith("_anvil");case "cut"->b.equals("stonecutter");case "smith"->b.equals("smithing_table");default->b.equals("enchanting_table");});
                if(dest==null)return fail("附近没有对应的工作站。");
                if(station==null){
                    int r=travel(dest,3.1);if(r<=0)return r;t.pack.lookAt(class_243.method_24953(dest));
                    if(!op.equals("smelt")&&!op.equals("brew"))return result(Stations.run(bot,dest,op,item,n));
                    station=new Workshop(t,dest,item,n);
                }
                int r=op.equals("smelt")?station.smelt():station.brew();if(r<0)return fail(station.failure);
                if(r>0)summary=(op.equals("smelt")?"烧制":"酿造")+"完成 × "+n+"。";return r;
            }
            default -> {
                if(misc==null)misc=new Misc(t,nav,step);
                int r=misc.tick();if(r<0)return fail(misc.message);if(r>0)summary=misc.message;return r;
            }
        }
    }

    /** Goal count is a postcondition. Recheck after every withdrawal, harvest or production step. */
    private int supply(String item,int wanted){
        int have=t.count(item),missing=wanted-have;
        if(missing<=0)return 1;
        String need=label(item)+" × "+missing;
        var signature=new TreeMap<String,Integer>();for(var s:t.inv.field_7547)if(!s.method_7960())signature.merge(key(s),s.method_7947(),Integer::sum);
        if(attempts.merge(step.op()+":"+item+":"+wanted+":"+signature,1,Integer::sum)>4)return fail("多次尝试仍缺 "+need+"，已停止重复操作。");
        scan();
        boolean noStore=step.op().equals("makeonly");
        if(!noStore){
            var ready=t.box(item,true,true);
            if(ready!=null){int amount=Math.min(missing,Storage.count(bot,ready,item));if(amount>0)return before(new Step("fetch",item,amount,ready));}
        }
        var warehouse=t.recall("仓库");
        if(!noStore&&warehouse!=null&&t.d(warehouse)>225&&attempts.merge("warehouse-"+item,1,Integer::sum)==1)return before(new Step("visit","仓库",1));
        int batch=Math.min(missing,64);
        var deficit=Crafting.missing(bot,item,batch);
        if(deficit!=null&&!t.boxes.isEmpty()){
            var found=new HashMap<String,Boolean>();
            var alternative=Crafting.missing(bot,item,batch,k->found.computeIfAbsent(k,x->t.box(x,true,true)!=null));
            if(alternative!=null)deficit=alternative;
        }
        if(deficit!=null&&deficit.isEmpty())return before(new Step("produce",item,batch));
        if(deficit!=null)for(var e:deficit.entrySet()){
            String part=e.getKey();if(part.equals(item))continue;
            var b=t.box(part,true,true);if(b==null)continue;
            int qty=Math.min(e.getValue(),Storage.count(bot,b,part));
            if(qty>0)return before(new Step("fetch",part,qty,b));
        }
        if(Workshop.RAW.containsKey(item)){
            String raw=Workshop.RAW.get(item);
            if(t.find("furnace"::equals)==null){
                if(attempts.merge("furnace",1,Integer::sum)>2)return fail("还缺 "+need+"，未能准备熔炉。");
                return before(new Step("need","furnace",1),new Step("furnace"));
            }
            if(t.count(raw)<batch)return before(new Step("need",raw,batch));
            int fuel=(batch+7)/8;
            if(t.count("coal")<fuel&&t.count("charcoal")<fuel&&t.count("coal_block")==0&&t.count("stick")<batch*2&&t.count("bamboo")<batch*4){
                for(String fuelId:List.of("coal","charcoal","coal_block","dried_kelp_block","blaze_rod","bamboo","stick")){
                    int heat=class_2609.method_11196().getOrDefault(Storage.resolve(fuelId),0);if(heat<=0)continue;
                    int num=(batch*200+heat-1)/heat;
                    if(num<=64&&t.box(fuelId,true,true)!=null)return before(new Step("need",fuelId,num));
                }
                return before(new Step("need","coal",fuel));
            }
            return before(new Step("smelt",item,batch));
        }
        var sources=ProductionSources.plan(t,item,missing);
        if(!sources.isEmpty())return before(sources.toArray(Step[]::new));
        if(item.startsWith("netherite_")&&!item.equals("netherite_ingot")&&!item.equals("netherite_scrap")&&!item.equals("netherite_upgrade_smithing_template")&&Storage.resolve("diamond_"+item.substring(10))!=null)
            return before(new Step("need","diamond_"+item.substring(10),1),new Step("need","netherite_ingot",1),new Step("need","netherite_upgrade_smithing_template",1),new Step("smith",item,1));
        if(item.equals("milk_bucket"))return before(new Step("need","bucket",1),new Step("milk"));
        if(item.equals("white_wool")&&t.count("shears")>0)return before(new Step("shear"));
        if(item.equals("cod")||item.equals("salmon"))return before(new Step("need","fishing_rod",1),new Step("fish"));
        if(item.equals("logs")||item.endsWith("_log")||Set.of("sand","red_sand","dirt","gravel","clay","mud","snow","soul_sand","soul_soil").contains(item))
            return before(new Step("gather",item,Math.min(batch,4)));
        if(FieldWork.knownCrop(item)||item.equals("melon_slice"))return before(new Step("harvest",item.equals("melon_slice")?"melon":item,1));
        if(ORES.containsKey(item)||item.endsWith("_ore")||Set.of("netherrack","obsidian","ancient_debris","granite","diorite","andesite","tuff","blackstone","end_stone","basalt").contains(item)){
            String block=ORES.getOrDefault(item,item);
            if(item.equals("cobblestone")&&t.at(t.focus).equals("cobblestone"))block="cobblestone";
            if((item.equals("cobblestone")||item.equals("cobbled_deepslate"))&&t.slot(s->s.method_31573(class_3489.field_42614)&&s.method_7936()-s.method_7919()>=2)<0)
                return before(new Step("need","wooden_pickaxe",1));
            if(item.endsWith("_ore"))block+=":silk";
            return before(new Step("mine",block,1));
        }
        if(HUNT.containsKey(item))return before(new Step("hunt",HUNT.get(item),1),new Step("pickup"));
        if(deficit!=null&&!deficit.isEmpty()){
            if(deficit.containsKey("planks")&&deficit.containsKey("logs")){
                int logs=deficit.get("logs")+(deficit.get("planks")+3)/4;
                return before(new Step("need","logs",t.count("logs")+logs));
            }
            for(var e:deficit.entrySet())if(!e.getKey().equals(item)){
                String part=e.getKey();int qty=e.getValue();
                if(part.equals("planks"))return before(new Step("need","logs",t.count("logs")+(qty+3)/4));
                return before(new Step("need",part,t.count(part)+qty));
            }
        }
        return fail("还缺 "+need+"。已检查随身物品、可用仓库和合成配方，附近没有已知可行来源。");
    }
}




