package paipai;

import com.dwinovo.numen.api.agent.provider.AssistantTurn;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import net.minecraft.class_310;

/** Session state is scoped to a companion and cleared on disconnect, stop and model changes. */
public final class ForestPlan {
    private static final Map<UUID,State> jobs=new ConcurrentHashMap<>();
    private static final Set<UUID> awaitingSubject=ConcurrentHashMap.newKeySet();
    static final class State {
        volatile boolean model,missingAxe,paused,watch,autoAxe,awaitingBox,awaitingRole,store=true,interrupted;
        String wood="",order="";
        transient String anchor;
        int[] coords;
        int carried=-1,stored=-1;
        transient boolean recovering;
        volatile ForestDecision.Decision decision;
        int rounds,done,total,limit,boxes;
        transient String repairCall;
    }
    private static final Map<UUID,String> requests=new ConcurrentHashMap<>();
    static void remember(UUID who,String prompt){requests.put(who,prompt.substring(0,Math.min(prompt.length(),240)));}
    static void clear(){requests.clear();jobs.clear();awaitingSubject.clear();}
    static void restore(UUID id,State s){jobs.put(id,s);}
    static void forget(UUID id){TaskMemory.erase(id);requests.remove(id);jobs.remove(id);awaitingSubject.remove(id);}
    static State get(UUID id){return jobs.get(id);}
    static State start(UUID id,int rounds,String wood,boolean store,boolean watch){
        State s=new State();
        s.order=requests.getOrDefault(id,"");s.wood=wood;s.rounds=rounds;s.store=store;s.watch=watch;
        jobs.put(id,s);
        return s;
    }
    private static boolean question(String t){return t.matches(".*(?:[?？吗]|怎么|能否|如何|假如|你会|能不能|为什么|举例|代码|教程|之前说|告诉我|如果我|示例|解释|是否|你能|“|”|「|」).*");}
    private static boolean pause(String t){return t.matches(".*(?:先别砍|别再砍|停一下|暂停|先停|先歇|先别干|歇一会|先过来|先别忙|先停手|停一停).*");}
    private static boolean resume(String t){return t.matches("(?:行了|好了|好|那|现在|你|请|帮我|麻烦|再|把|就|咱们|接着|继续|刚才的|刚才|之前的|上回的|任务|事情|事|活儿|活|工作|去|干|做|吧|执行|恢复|原来的|往下|刚刚的|刚刚|被暂停的|林场|干活)+")&&t.matches(".*(?:继续|接着|恢复).*");}
    private static boolean guard(String t){return t.matches(".*(?:守着|守在|看守|盯着|盯住|观察|看着|看住|照看).*(?:树|林).*")||t.matches(".*(?:树|林).*(?:守着|看守|观察|看着|盯着|看住).*");}
    private static boolean role(String t){return t.matches(".*(?:林子|林场|树林|树场|这片树).*(?:交给|接管|归你|你负责|你管|归你管|打理吧).*");}
    private static boolean axe(String t){return t.matches(".*(?:斧头?|斧子).*(?:做|造|合成|补上|补一).*")&&t.matches(".*(?:没|缺|坏|耗尽|用完|断|不够).*");}
    private static final Pattern BOXES=Pattern.compile("([一二三四五六七八九十两0-9]{1,3})(?:个)?(?:单|双|小|大)?箱");
    private static final Pattern LIMIT=Pattern.compile("([一二三四五六七八九十两百零0-9]{1,5})根");
    private static boolean quota(String t){return t.matches(".*(?:木头|木材|原木|木料|箱|根).*")&&t.matches(".*(?:就停|停手|就行|为止|停下|够了|达到|目标|存够).*");}
    public static boolean interrupt(UUID id,String msg){
        if(id==null||msg==null||!"local".equals(AiModels.route))return false;
        String t=SpokenTasks.clean(msg);State s=get(id);
        if(s==null||question(t))return false;
        if(t.matches("停止|取消|停止任务|取消任务|停下|别干了|彻底停止|结束任务")||pause(t)||quota(t)||axe(t)||role(t)||s.watch&&!t.isEmpty()){
            s.interrupted=true;
            LocalTasks.end(id);
            return true;
        }
        return false;
    }
    private static AssistantTurn ask(String q){return DeliveryPlan.reply(q);}
    private static AssistantTurn run(UUID id,State s){
        s.paused=false;s.interrupted=false;
        return LocalTasks.restart(id,s);
    }
    static boolean direct(UUID id,String t){
        var s=get(id);
        return awaitingSubject.contains(id)||s!=null&&(s.awaitingRole||s.awaitingBox)||
            pause(t)||quota(t)||axe(t)||t.matches("停止|取消|停止任务|取消任务|停下|别干了|彻底停止|结束任务");
    }
    static AssistantTurn come(UUID who){
        var s=get(who);
        if(s!=null){s.paused=true;s.interrupted=false;LocalTasks.end(who);TaskMemory.save(who,null,s);}
            return DeliveryPlan.lua(LocalTasks.HEADER+"""
                local m=minecraft
                local p=m.owner()
                if not p.online then print('AP_OFFLINE') return end
                m.walk(p.pos,1)
                local a=m.self().pos
                local b=m.owner().pos
                if b and (a.x-b.x)^2+(a.z-b.z)^2+(a.y-b.y)^2<9 then print('AP_NEAR') else print('AP_BLOCKED') end
                ""","暂停树场并走到你身边");
    }
    static AssistantTurn model(UUID who,String t,String op)throws Exception{
        var s=get(who);
        if(op.equals("AXE"))return command(who,"没斧头就自己做");
        if(op.equals("PAUSE"))return command(who,"暂停");
        if(op.equals("MANAGE")||role(t))return command(who,"这片林子交给你了");
        if(op.equals("RESUME")){
            if(s==null)return null;
            s.model=true;
            return command(who,"接着干吧");
        }
        if(op.equals("WATCH")){
            s=start(who,0,LocalTasks.species(t),false,true);
        }else if(op.equals("HARVEST")||op.equals("FOREST")){
            if(s==null&&!t.matches(".*(?:树|木|树林|林场|林子|林地|伐|林区).*")){
                awaitingSubject.add(who);
                return ask("你指的是树还是作物？答「树」会在附近同一树位循环采伐补种，也可以告诉我作物名。");
            }
            if(s==null&&op.equals("HARVEST")&&t.matches(".*(?:箱|桶|入库).*"))return null;
            if(s==null||!s.watch&&!LocalTasks.species(t).isEmpty()&&!LocalTasks.species(t).equals(s.wood))
                s=start(who,0,LocalTasks.species(t),op.equals("FOREST"),false);
            s.watch=false;s.rounds=0;
            if(op.equals("FOREST"))s.store=true;
        }else return null;
        s.model=true;
        return run(who,s);
    }
    static AssistantTurn command(UUID who,String input)throws Exception{
        String t=SpokenTasks.clean(input);
        State s=get(who);
        if(question(t)){
            awaitingSubject.remove(who);
            return null;
        }
        if(t.matches("(?:行了|好了|你|请)?(?:停止|取消|停止任务|取消任务|别干了|彻底停止|停下|结束任务)")){
            forget(who);LocalTasks.end(who);return ask("已结束任务。");
        }
        // Only a direct answer to the last question can start this work.
        if(awaitingSubject.remove(who)){
            if(t.matches("(?:就是|我指的是|是|指的是|附近的|这些|这里的|那些)*(?:树|树木|树苗|这棵树|这片树|金合欢|橡树|白桦树|云杉树|樱花树)")){
                return run(who,start(who,0,LocalTasks.species(t.replace("橡树","橡木")),false,false));
            }
            if(t.matches("(?:是|田里的|地里的)?(?:小麦|胡萝卜|土豆|马铃薯|甜菜根)")){
                return LocalTasks.single(who,"收割成熟的"+t.replaceFirst("^(是|田里的|地里的)","")+"并补种");
            }
            if(t.matches("(?:田里的|地里的|是)?(?:作物|庄稼|农作物)")){
                awaitingSubject.add(who);
                return ask("是哪种作物？请说小麦、胡萝卜、马铃薯或甜菜根，我会收一次成熟的并补种。");
            }
        }
        if(pause(t)){
            boolean come=t.matches(".*(?:过来|来我|到我|回来|找我|身边).*");
            if(s!=null){s.paused=true;s.missingAxe=false;s.interrupted=false;LocalTasks.end(who);TaskMemory.save(who,null,s);}
            if(come)return come(who);
            return ask(s==null?"当前没有树场工作。":"已暂停，保留树位和进度。");
        }
        if(resume(t)){
            if(s==null&&t.matches("(?:请)?继续(?:刚才的任务|干活|执行)?"))return null;
            if(s==null)return ask("当前没有可恢复的树场记录。你想让我守树，还是砍树、存箱后补种？");
            if(s.awaitingBox)return ask("还要确认库存目标。你说的是单箱还是双箱？");
            if(s.awaitingRole)return ask("是只看守，还是需要砍树、存箱、补种？");
            if(!s.paused&&!s.interrupted&&LocalTasks.cutting(who))return ask("我还在执行这项工作。");
            if(s.rounds>0&&s.done>=s.rounds)return ask("上一项任务已完成。要再做几轮？");
            return run(who,s);
        }
        if(s!=null&&s.awaitingBox&&t.matches(".*(?:单箱|小箱|双箱|大箱|根).*")){
            if(t.matches(".*(?:不|别|禁止|取消|先等).*"))return ask("我先不开始。请确认单箱、双箱或目标根数，也可以说取消任务。");
            var n=LIMIT.matcher(t);
            if(n.find())s.limit=Planner.number(n.group(1));
            else if(t.matches(".*(?:单箱|小箱).*")&&t.matches(".*(?:双箱|大箱).*"))return ask("请只选一种箱子，或者直接告诉我几根。");
            else s.limit=s.boxes*(t.matches(".*(?:双箱|大箱).*")?3456:1728);
            if(s.limit<=0)return ask("需要多少根原木？");
            s.awaitingBox=false;s.store=true;
            if(s.watch||s.paused)return ask("已记下目标 "+s.limit+" 根。想开始采集时请告诉我。");
            return run(who,s);
        }
        if(quota(t)&&!t.contains("别")&&!t.contains("不要")){
            if(s==null)return ask("要给哪片树场设置停止条件？先带我到树边，并说明单箱、双箱或原木根数。");
            var boxes=BOXES.matcher(t);var n=LIMIT.matcher(t);
            if(n.find())s.limit=Planner.number(n.group(1));
            else if(boxes.find()){
                s.boxes=Planner.number(boxes.group(1));
                if(s.boxes<1||s.boxes>Integer.MAX_VALUE/3456)return ask("请直接告诉我目标根数。");
                if(!t.matches(".*(?:单箱|小箱|双箱|大箱).*")){
                    s.awaitingBox=true;
                    return ask("我先停下确认。按单箱算是 "+s.boxes*1728+" 根，按双箱算是 "+s.boxes*3456+" 根。算哪种？会计入树场附近已存的原木。");
                }
                s.limit=s.boxes*(t.matches(".*(?:双箱|大箱).*")?3456:1728);
            }else return ask("要存够多少根原木才停？");
            if(s.limit<1)return ask("请给一个大于零的库存目标。");
            s.store=true;s.awaitingBox=false;
            if(s.watch||s.paused)return ask("已记下库存目标 "+s.limit+" 根，当前不砍树。");
            return run(who,s);
        }
        if(axe(t)&&!t.matches(".*(?:别|不要|不许|不能|禁止|铁斧|钻石斧|石斧).*")){
            if(s==null)return ask("要给哪项伐木工作补斧头？我可以用背包材料和附近的工作台制作木斧。");
            s.autoAxe=true;
            if(s.missingAxe&&!s.watch&&!s.awaitingRole&&!s.awaitingBox){
                s.paused=false;s.missingAxe=false;
                return repair(who,s);
            }
            if(s.paused||s.watch||s.awaitingBox||s.awaitingRole)return ask("已记下。伐木时没有斧头就用现有材料做木斧。");
            return run(who,s);
        }
        if(role(t)&&!t.matches(".*(?:别|不要|禁止).*")){
            if(s==null||s.watch){
                if(s==null)s=start(who,0,"",true,true);
                s.awaitingRole=true;
                return ask("你希望我只在这里守着，还是等树长大后砍掉、收齐原木放箱子，再原地补种？");
            }
            if(s.awaitingBox)return ask("请先确认是单箱还是双箱。");
            s.rounds=0;return run(who,s);
        }
        if(s!=null&&s.awaitingRole&&t.matches(".*(?:后者|第二种|按后面|砍.*种|收.*种|都做).*")&&!t.matches(".*(?:别|不|禁).*")){
            s.watch=false;s.store=true;s.awaitingRole=false;s.rounds=0;
            return run(who,s);
        }
        if((guard(t)&&!t.matches(".*(?:砍|伐木|收集).*"))||s!=null&&s.awaitingRole&&t.matches(".*(?:前者|第一种|只看守|只守着).*")){
            if(t.matches(".*(?:不要守|不用守|别守|不用看|别看).*"))return ask("好的，未安排看守。");
            return run(who,start(who,0,"",false,true));
        }
        if(t.matches(".*(?:别|不要|不许|禁止|只捡|不能|不准).*"))return null;
        boolean chop=t.matches(".*(?:砍|伐木|伐树|锯树|撸树|打木头).*");
        boolean growth=t.matches(".*(?:长大|长成|长出来|长好|长起来|成熟).*");
        if(chop&&growth&&t.matches(".*(?:种|栽|补苗).*")&&!t.contains("箱")&&!t.matches(".*(?:轮|次|遍).*")){
            if(s==null&&!t.contains("树")){
                awaitingSubject.add(who);
                return ask("你指的是树还是作物？答「树」会在附近同一树位循环伐木和补种，原木留在背包。也可以告诉我作物名，我会收一次成熟的并补种。");
            }
            if(s==null)s=start(who,0,"",false,false);
            if(s.awaitingBox)return ask("请先确认库存是按单箱还是双箱计算。");
            s.watch=false;s.awaitingRole=false;s.rounds=0;
            return run(who,s);
        }
        if(chop&&t.matches(".*(?:一直|循环|不停|持续|反复).*")&&!t.matches(".*(?:箱|轮|次|遍|交给|送|丢|搭|盖|挖|坐标|直到|斧|清空|全部|所有|[0-9]).*")&&t.contains("树")){
            String species=LocalTasks.species(t);
            return run(who,start(who,0,species,false,false));
        }
        if(t.matches(".*(?:搞|弄|砍|收集|采集|打|整).*(?:原木|木头|木材|木料).*(?:存起来|收起来|存好|入库|放好|收好).*")&&!t.matches(".*(?:[0-9两二三四五六七八九十]|地上|掉落|循环|一直|种|交给).*"))
            return LocalTasks.gather(who,LocalTasks.species(t));
        return null;
    }
    static AssistantTurn repair(UUID who,State s)throws Exception{
        var server=class_310.method_1551().method_1576();
        if(server==null)return ask("当前没有可用的单人世界，没制作斧头。");
        var result=new CompletableFuture<String>();
        server.execute(()->{
            try{
                var bot=server.method_3760().method_14602(who);
                result.complete(bot==null?null:Crafting.lua(bot,Map.of("minecraft:wooden_axe",1),Map.of(),Map.of(),false,true));
            }catch(Exception ex){result.completeExceptionally(ex);}
        });
        String plan=result.get(5,TimeUnit.SECONDS);
        if(plan==null){s.paused=true;return ask("缺少制作木斧的材料，树已保留。请准备木板、木棍及工作台后让我继续。");}
        var turn=DeliveryPlan.lua(LocalTasks.HEADER+plan,"根据实际配方制作木斧并检查背包");
        s.repairCall=turn.toolCalls().get(0).id();
        return turn;
    }
}
