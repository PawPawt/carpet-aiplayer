package paipai;

import com.google.gson.*;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.*;
import java.util.*;
import java.nio.file.*;
import net.fabricmc.loader.api.FabricLoader;
import java.util.concurrent.*;
import java.util.function.*;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.*;

public final class Companion implements ClientModInitializer {
    private static final ExecutorService IO=Executors.newSingleThreadExecutor(r->{
        var t=new Thread(r,"MC_GPT chat"); t.setDaemon(true);return t;
    });
    private static final Deque<JsonObject> memory=new ArrayDeque<>();
    private static volatile Future<?> active;
    private static int epoch;
    private static long cooldown;
    private static final String[] verbs={"help","ask","here","status","spawn","dismiss","clear","stop","tree","login","logout","shared","offline","online","memory","forget","refresh","plan","run","confirm","skills","orchard","cleararea","forgetskills","walk","order","go","craft","get","mine","farm","deposit","withdraw","give","sort","inspect","smelt","mark","visit"};
    private static final boolean CARPET=FabricLoader.getInstance().isModLoaded("carpet");
    private static final Path OFFLINE = FabricLoader.getInstance().getConfigDir().resolve("carpet-companion.offline");
    private static boolean offline=Files.exists(OFFLINE);
    private static Knowledge cache;
    private static Knowledge cache(){
        if(cache==null)cache=new Knowledge(OFFLINE.getParent().resolve("carpet-companion").resolve("knowledge-"+game().field_1724.method_5667()+".json"));
        return cache;
    }
    private static void rememberTurn(String q,String a){
        JsonObject pair=new JsonObject();pair.addProperty("player",q);pair.addProperty("MC_GPT",a);
        memory.addLast(pair);while(memory.size()>6)memory.removeFirst();
    }
    static boolean offline(){return offline;}
    static void mode(boolean localOnly){
        if(localOnly){reset(true);offline=true;}
        try{
            if(localOnly){if(!Files.exists(OFFLINE))Files.createFile(OFFLINE);}
            else Files.deleteIfExists(OFFLINE);
            offline=localOnly;
            info(localOnly?"已开启离线模式，中文任务在本地执行，不调用在线模型。/ai online 恢复。":"已开启本地优先模式，识别不了的对话才会转给 Codex。");
        }catch(java.io.IOException ex){offline=true;info("无法保存模式，本次保持离线。");}
    }
    private static class_310 game(){return class_310.method_1551();}
    private static boolean local(){return game().field_1724!=null && game().method_1576()!=null;}
    private static void line(String prefix,int color,String message){
        if(game().field_1724==null)return;
        VoiceInput.onReply(prefix,message);
        game().field_1705.method_1743().method_1812(class_2561.method_43473()
            .method_10852(class_2561.method_43470(prefix+" ").method_54663(color))
            .method_10852(class_2561.method_43470(message).method_54663(0xF4F6FA)));
    }
    static void info(String message){line("[AI]",0x63DFC1,message);}
    private static boolean openSettings;
    private static void help(){
        info("carpet-aiplayer · /ai settings 打开设置 · 当前模型来源 "+AgentBridge.label());
        info("在伙伴列表选中伙伴，输入 @AI 帮我做一把石镐 或用语音下达任务。/ai stop 停止。");
        info("/ai login 独立登录  ·  /ai logout 退出独立账号  ·  /ai shared 改用当前 Codex 账号");
        if(!CARPET)return;
        info("模组菜单中开启语音后，按 "+VoiceInput.binding()+" 连续对话，再按一次结束。停顿后自动识别，回复同时显示和朗读。");
        info("没有选中伙伴时，可以使用以下 Carpet 假人指令。");
        info("本地示例  ·  现在几点  ·  我有多少原木  ·  看我  ·  蹲下  ·  站起来  ·  切到第2格");
        info("/ai here 问题  附上维度、时间、天气、血量和手持物品。/ai clear 清空本次对话。");
        info("/ai spawn 或 /player MC_GPT spawn 原位召唤  ·  /ai dismiss 下线  ·  /ai status 状态");
        info("/ai tree 对准树苗等它长大后伐木拾取  ·  /ai stop 停止");
        info("/ai offline 仅本地指令  ·  /ai online 恢复联网聊天。例：@AI 等这棵树长大，砍掉再捡起来");
        info("动作示例  ·  跟着我  ·  前进3格  ·  跳一下  ·  交换副手  ·  挖掉这个方块  ·  吃东西");
        info("/ai memory 查看本地知识条数  ·  /ai forget 问题  ·  /ai refresh 问题");
        info("交货示例  ·  @AI 我缺两把铁斧  ·  @AI 帮我做两座传送木碑  ·  /ai order chest 2");
        info("规划  ·  /ai plan 任务  ·  /ai confirm 确认  ·  /ai run mine iron_ore 2; sort  ·  /ai skills");
        info("工作  ·  /ai go 12 64 -8  ·  /ai orchard 3 bone  ·  /ai farm wheat 8  ·  /ai store");
    }
    public void onInitializeClient(){
        VoiceInput.init();
        // The vanilla chat screen closes after command dispatch.
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(mc->{
            if(openSettings){
                openSettings=false;
                if(mc.field_1724!=null && mc.field_1755==null)com.dwinovo.numen.api.client.screen.NumenScreen.openSettings();
            }
        });
        if(CARPET){Body.init();Controls.init();TreeJob.init();Jobs.init();}
        ClientCommandRegistrationCallback.EVENT.register((dispatcher,access)->{
            var root=literal("ai").executes(c->{help();return 1;});
            root.then(literal("settings").executes(c->{openSettings=true;return 1;}));
            var all=new LinkedHashSet<>(List.of(verbs));all.addAll(Planner.SIMPLE);all.addAll(Planner.POS);all.addAll(Planner.ITEMS);
            if(!CARPET)all.retainAll(Set.of("login","logout","shared","online","offline","help","clear","memory","forget","ask","stop"));
            for(String verb:all){
                var child=literal(verb).executes(c->handle(verb,""));
                if(Planner.verb(verb)||Set.of("plan","run","orchard","cleararea","walk").contains(verb)||verb.equals("here")||verb.equals("ask")||verb.equals("forget")||verb.equals("refresh"))
                    child.then(argument("message",StringArgumentType.greedyString()).executes(c->handle(verb,StringArgumentType.getString(c,"message"))));
                root.then(child);
            }
            root.then(argument("message",StringArgumentType.greedyString()).executes(c->handle("ask",StringArgumentType.getString(c,"message"))));
            dispatcher.register(root);
        });
        ClientSendMessageEvents.ALLOW_CHAT.register(text->{
            String raw=text.strip();
            for(String prefix:List.of("@MC_GPT","@AI","＠AI")) {
                if(!raw.regionMatches(true,0,prefix,0,prefix.length()))continue;
                String rest=raw.substring(prefix.length());
                if(!rest.isEmpty() && Character.isLetterOrDigit(rest.charAt(0)) && rest.charAt(0)<128)continue;
                handle("ask",rest.replaceFirst("^[\\s，,：:]+",""));
                return false;
            }
            return true;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->{openSettings=false;Handoff.clear();LocalTasks.clear();VoiceInput.cancel();reset(true);cache=null;});
    }
    private static void reset(boolean forget){
        epoch++;pending=null;
        if(active!=null){active.cancel(true); Codex.cancel();LocalModel.cancel();active=null;}
        if(forget){memory.clear();localTurns.clear();cooldown=0;}
    }
    private static void submit(Callable<String> job,Consumer<String> onResult){
        int token=++epoch;voiceRequest=voiceTurn;boolean spoken=voiceTurn;
        var server=game().method_1576();
        active=IO.submit(()->{
            String answer=null, error=null;
            try {answer=job.call();}
            catch (InterruptedException e){Thread.currentThread().interrupt();return;}
            catch (TimeoutException e){error="等待超时，可检查网络后重试。";}
            catch (IllegalStateException e){error=e.getMessage();}
            catch (Exception e){error="未能连接 Codex，请检查本机 Codex 是否已安装并登录。";}
            String response=answer, failure=error;
            game().execute(()->{
                if(token!=epoch || !local() || game().method_1576()!=server)return;
                active=null;
                voiceRequest=false;voiceTurn=spoken;
                try{if(failure!=null) info(failure);else onResult.accept(response);}
                finally{voiceTurn=false;}
            });
        });
    }
    private static boolean voiceTurn,approved;
    private static volatile boolean voiceRequest;
    private static Pending voicePlan;
    private static final Deque<String> localTurns=new ArrayDeque<>();
    static boolean voiceBusy(){return voiceRequest&&active!=null;}
    static void voiceNotice(String t){line("[语音]",0xF3C779,t);}
    static void voiceLine(String t){line("[我 · 语音]",0xA5CCFA,t);}
    static void cancelVoicePlan(){if(voicePlan!=null&&voicePlan==pending)pending=null;voicePlan=null;}
    static void endVoice(){
        cancelVoicePlan();
        if(voiceBusy())reset(false);
        voiceRequest=false;
    }
    static void acceptVoicePlan(){
        if(voicePlan==null||voicePlan!=pending){info("之前的语音计划已失效。");return;}
        voicePlan=null;handle("confirm","");
    }
    static void voiceAsk(String t,boolean confirmed){
        voiceTurn=true;approved=confirmed;
        try{handle("ask",t);}finally{voiceTurn=false;approved=false;}
    }
    private static boolean defer(String raw){
        if(!voiceTurn||approved)return false;
        VoiceInput.guard(raw);return true;
    }
    static boolean requestBusy(){return active!=null;}
    static int handle(String verb,String input){
        // Keep the question-only commands for ordinary scene and cache queries.
        if((verb.equals("here")||verb.equals("refresh"))&&input.matches("^(?:请|帮我|请帮我)?(?:砍|伐木|把|收割|收获|补种|捡起|从箱|取出|去坐标|做|制作|合成).*(?:原木|小麦|收割|补种|捡起|取出|存进|交给我|绕开墙).*")
                &&!input.matches(".*(?:怎么|如何|别|不要|禁止|可不可以|不许|为什么|吗|[?？]).*")
                &&AgentBridge.dispatch(input.strip(),voiceTurn&&!approved))return 1;
        if(verb.equals("ask")&&!input.isBlank()&&AgentBridge.dispatch(input.strip(),voiceTurn&&!approved))return 1;
        if(verb.equals("stop"))AgentBridge.stop();
        if(!CARPET&&!Set.of("login","logout","shared","online","offline","help","clear","memory","forget").contains(verb)){
            if(verb.equals("stop")){reset(false);info("已向伙伴发出停止请求。");return 1;}
            info("请在伙伴面板创建并选中伙伴，再用 @AI 下达任务。旧版假人命令需要 Carpet。");return 0;
        }
        if(!local()&&!Set.of("login","shared","logout","online","offline").contains(verb)){info("仅限本机单人世界，消息未发送。");return 0;}
        String text=input.strip();
        if(verb.equals("ask")){
            if(text.matches("^(?:停止|停下|全部停止|取消任务|停止任务|停|别动|别跟了|停下来)[。！!]*$"))return handle("stop","");
            if(voiceTurn&&!approved&&!Planner.question(text)&&text.matches("^(?:循环伐木|经营树场|循环种树|经营林场).*")){VoiceInput.guard(text);return 1;}
            if(text.matches("(?:召唤假人|召唤助手|召唤伙伴)"))return handle("spawn","");
            if(!Planner.question(text)&&text.matches("^(?:循环伐木|经营树场|循环种树|经营林场).*"))return handle("orchard",text.replaceAll("[^0-9]","").isBlank()?"3"+(text.contains("骨粉")?" bone":""):text.replaceAll("[^0-9]","")+(text.contains("骨粉")?" bone":""));
            if(!Planner.question(text)){
                var plan=Planner.local(text);
                if(!plan.isEmpty()){
                    if(plan.stream().anyMatch(st->!Set.of("follow","come","go","wait","inspect","visit").contains(st.op()))&&defer(text))return 1;
                    pending=null;Jobs.start(game(),text,plan);return 1;
                }
                var learned=Skills.lookup(game().field_1724.method_5667(),text);
                if(!learned.isEmpty()){preview(text,learned,"本地技能");return 1;}
            }
            if(voiceTurn&&!approved&&Controls.voiceChange(text)&&defer(text))return 1;
            if(Controls.handle(game(),text))return 1;
            if(text.matches(".*(?:不要|不用|别帮我|禁止|不许).*")||text.startsWith("别")){info("没有执行动作。要取消进行中的任务，请用 /ai stop。");return 1;}
            if(!Planner.question(text)&&text.matches("^(?:(?:我(?:现在|还)?(?:缺|需要|想要|急需|差)|帮我(?:做|造|弄|拿|找|收集)|给我(?:做|来|拿|搞|弄)|制作|合成|打造|收集|弄|做|种植|挖掘|开采).+|(?:小伙伴|请|你|麻烦|帮我|给我|去|先|帮忙|取|挖|找|采集|做出|造|拿|把|从).*(?:然后|再把|给我|并且|交给|做|合成|收集|制作|采集|挖矿|种植|取出|[，；]).*)$")&&!LocalIntent.isTree(text)){requestPlan(text);return 1;}
            String id=LocalBrain.detect(text);
            if(id!=null&&Set.of("DISMISS","TREE","CLEAR").contains(id)&&defer(text))return 1;
            if(id!=null){
                String localAnswer=switch(id){
                    case "HELLO" -> "我在！可以和我聊天，也可以让我看背包、报坐标或守着树苗。";
                    case "THANKS" -> "不客气，有需要再叫我。";
                    case "WHO" -> "我是 MC_GPT，你的空岛伙伴。聊天和 Carpet 假人可以分开用。";
                    case "MODE" -> offline?"现在是离线模式，任务只在本机处理。":"当前优先本地识别，只有无法识别的对话或 /ai here 会调用 Codex。";
                    case "CORE" -> "传送核心需要四角放木板，中心放原木，上下左右各放一颗末影珍珠。";
                    case "STONE" -> "传送木碑上排正中放木板，中排放木板、传送核心、木板，下排放三根原木。竹板能用，竹块不能替代原木。";
                    case "LOGINHELP" -> "/ai login 单独登录游戏账号，/ai logout 退出独立登录，/ai shared 改用当前 Codex 账号。";
                    case "TREEHELP" -> "在平地距树苗约 3 格处用 /ai spawn 召唤我。给我一把斧头，准星对着树苗说「等树长大再砍」。/ai stop 可以停。";
                    default -> LocalInfo.answer(game(),id,text);
                };
                if(localAnswer!=null){line("<MC_GPT> [本地]",0x52E9B1,localAnswer);return 1;}
                switch(id){
                    case "SPAWN","DISMISS","STOP","CLEAR","TREE","STATUS","HELP" -> verb=id.toLowerCase(Locale.ROOT);
                    default -> {LocalActions.doAction(game(),id);return 1;}
                }
            }
        }
        switch(verb){
            case "help" -> help();
            case "skills" -> {var db=Skills.read(game().field_1724.method_5667());info("本地记录了 "+db.size()+" 个成功任务。最近记录 "+db.keySet().stream().skip(Math.max(0,db.size()-4)).toList());}
            case "forgetskills" -> {pending=null;info(Skills.forget(game().field_1724.method_5667())?"已清除本账号的任务技能。":"清除失败。");}
            case "confirm" -> {
                var x=pending;pending=null;
                if(x==null||x.server!=game().method_1576()||System.nanoTime()>x.deadline){info("没有待确认计划，或两分钟已过期。");return 0;}
                Jobs.start(game(),x.raw,x.plan);
            }
            case "plan","run" -> {
                pending=null;var plan=Planner.local(text);if(plan.isEmpty())plan=Planner.read(text,false);
                if(plan.isEmpty())plan=Skills.lookup(game().field_1724.method_5667(),text);
                if(plan.isEmpty())requestPlan(text);
                else if(verb.equals("run"))Jobs.start(game(),text,plan);else preview(text,plan,"本地计划");
            }
            case "orchard" -> {
                if(!text.matches("(?:[1-9]|[1-5][0-9]|6[0-4])(?: bone)?"))info("请对准树苗输入 /ai orchard 3 bone，最后一项可省略。");
                else TreeJob.orchard(game(),Integer.parseInt(text.split(" ")[0]),text.endsWith(" bone"));
            }
            case "walk" -> {
                String distance=text.isEmpty()?"1":text;
                if(!distance.matches("[1-9]|1[0-2]")){info("用法 /ai walk 3，支持前进 1～12 格。");return 0;}
                Controls.handle(game(),"前进"+distance+"格");
            }
            case "cleararea" -> area(text);
            case "memory" -> info("本机已保存 "+cache().size()+" 条知识。/ai forget 问题 可移除一条，/ai forget all 清除全部。");
            case "forget" -> {
                try{
                    if(text.isBlank())info("请附上要忘记的问题，或 /ai forget all。");
                    else if(text.equals("all")){reset(true);cache().wipe();info("已删除本地知识和本次对话上下文。");}
                    else {reset(true);info(cache().remove(text)?"已忘记这条本地知识。":"本地没有匹配的知识。");}
                }catch(java.io.IOException e){info("无法更新本机知识文件。");}
            }
            case "spawn","dismiss" -> {
                if(verb.equals("dismiss")){reset(false);Jobs.control(game(),"stop");Controls.stop(game());TreeJob.request(game(),"stop");}
                Body.request(game(),verb);
            }
            case "offline" -> {AgentBridge.select("local");mode(true);}
            case "online" -> mode(false);
            case "status" -> {
                info("本地语料 "+LocalBrain.size()+" 条 · "+Codex.mode()+" · "+(active==null?"空闲":"处理中")+" · 记得最近 "+memory.size()+" 轮。");
                Jobs.control(game(),"status");Body.request(game(),"status");
                TreeJob.request(game(),"status");
                info(AiModels.selected().name()+" · "+LocalModel.status());
                info((offline?"当前为离线模式。":"本地优先，未识别时可联网。")+(LocalModel.ready()?"本地 Qwen 可用。":"本地规则可用。"));
            }
            case "tree" -> TreeJob.request(game(),"tree");
            case "stop" -> {reset(false);Jobs.control(game(),"stop");Controls.stop(game());TreeJob.request(game(),"stop");info("已停止当前请求。");}
            case "clear" -> {reset(true);info("已清空本次对话上下文。");}
            case "login","logout","shared" -> {
                if(offline&&!AiModels.route.equals("codex")){info("当前为离线模式。请先 /ai online 再管理账号。");return 0;}
                if(active!=null){info("请先等待当前请求结束，或用 /ai stop 取消。");return 0;}
                reset(true);
                if(verb.equals("login"))info("请在浏览器完成游戏独立登录。不要把密码或验证码发到聊天栏。");
                switch(verb){
                    case "login" -> submit(Codex::login,Companion::info);
                    case "logout" -> submit(Codex::logout,Companion::info);
                    default -> submit(Codex::shared,Companion::info);
                }
            }
            default -> {
                if(Planner.verb(verb)){
                    var st=Planner.parse(verb+" "+text);
                    if(st==null)info("参数不匹配。示例 /ai order iron_axe 2 或 /ai go 12 64 -8");
                    else {pending=null;Jobs.start(game(),st.encode(),List.of(st));}
                }else ask(text,verb.equals("here"),verb.equals("refresh"));
            }
        }
        return 1;
    }
    private record Pending(Object server,String raw,List<Planner.Step> plan,long deadline){}
    private static Pending pending;
    private static void preview(String raw,List<Planner.Step> plan,String title){
        pending=new Pending(game().method_1576(),raw,List.copyOf(plan),System.nanoTime()+120_000_000_000L);
        info(title+" · "+Planner.show(plan));
        if(voiceTurn&&VoiceInput.active()){voicePlan=pending;VoiceInput.guard("");}
        else info("两分钟内 /ai confirm 执行，或 /ai stop 取消。");
    }
    private static void area(String raw){
        try{
            var a=Arrays.stream(raw.strip().split(" +")).mapToInt(Integer::parseInt).toArray();
            if(a.length!=6)throw new IllegalArgumentException();
            long count=1;for(int i=0;i<3;i++){long size=Math.abs((long)a[i]-a[i+3])+1;if(size>32)throw new IllegalArgumentException();count*=size;}
            if(count>256||Math.min(a[1],a[4])< -64||Math.max(a[1],a[4])>319)throw new IllegalArgumentException();
            var list=new ArrayList<Planner.Step>();
            for(int y=Math.max(a[1],a[4]);y>=Math.min(a[1],a[4]);y--)for(int x=Math.min(a[0],a[3]);x<=Math.max(a[0],a[3]);x++)for(int z=Math.min(a[2],a[5]);z<=Math.max(a[2],a[5]);z++){
                if(Math.abs((long)x)>29999980||Math.abs((long)z)>29999980)throw new IllegalArgumentException();
                list.add(new Planner.Step("dig","*",1,new class_2338(x,y,z)));
            }
            pending=new Pending(game().method_1576(),"",list,System.nanoTime()+120_000_000_000L);
            info("将从上到下挖掘 "+raw+" 范围内的 "+count+" 个位置。确认无误后 /ai confirm 执行。");
        }catch(Exception e){info("用法 /ai cleararea x1 y1 z1 x2 y2 z2，每边最多 32 格，总计不超过 256 格。");}
    }
    private static void requestPlan(String raw){
        if(raw.isBlank()||raw.length()>256||Planner.question(raw)){info("请描述要完成的动作和数量，最多 256 个字符。");return;}
        if(active!=null){info("上一个请求还在处理。");return;}
        boolean separate=Codex.dedicated();boolean localOnly=offline;
        pending=null;
        if(!LocalModel.ready()&&localOnly)info("正在重新检查 "+AiModels.selected().params()+" 的本地运行环境…");
        if(LocalModel.ready()||localOnly)info("正在用本机模型规划…");else info("正在请在线 AI 规划，确认前不执行。");
        submit(()->{
            var local=localOnly||LocalModel.ready()?LocalModel.plan(raw):"";
            if(!local.isEmpty())return "L"+local;
            if(localOnly)return "L";
            return "C"+Codex.complete(new Gson().toJson(raw),separate,Planner.FORMAT);
        },answer->{
            var plan=Planner.read(answer.substring(1),true);
            if(plan.isEmpty()){
                if(localOnly)info("本地模型没能把这句话转成可执行的动作。没有联网，也没有改动世界。可以试试“帮我收庄稼”或“我需要两把铁斧”。");
                else info("没有可安全执行的完整计划，未执行任何步骤。");
                return;
            }
            preview(raw,plan,answer.startsWith("L")?"本机模型计划":"在线建议");
        });
    }
    private static void ask(String text,boolean withScene,boolean refresh){
        if(text.isEmpty()){help();return;}
        if(!withScene&&!refresh){
            String answer=cache().lookup(text);
            if(answer!=null){
                line("<MC_GPT> [本地记忆]",0x52E9B1,answer);
                return;
            }
        }
        if((offline||LocalModel.ready())&&active==null&&!withScene&&!refresh&&text.length()<=256){
            boolean localOnly=offline;
            var history=List.copyOf(localTurns);
            submit(()->LocalModel.chat(text,history),answer->{
                if(!answer.isBlank()){
                    localTurns.addLast("玩家说 "+text+"。你回答 "+answer.substring(0,Math.min(answer.length(),160)));
                    while(localTurns.size()>3)localTurns.removeFirst();
                    line("<MC_GPT> [离线模型]",0x52E9B1,answer);
                }
                else if(localOnly||offline)info("本地模型没有生成可用回复，未联网。");
                else askOnline(text,false);
            });
            return;
        }
        askOnline(text,withScene);
    }
    private static void askOnline(String text,boolean withScene){
        if(offline){info("离线模式下未识别，未联网。试试 @AI 等树长大再砍掉并捡起来，或 /ai 查看指令。");return;}
        if(text.length()>256){info("消息请控制在 256 个字符内。");return;}
        if(active!=null){info("我正在处理上一条消息，请稍等，或用 /ai stop 取消。");return;}
        long now=System.nanoTime();
        if(cooldown!=0 && now<cooldown){info("请稍等两秒再发下一条。");return;}
        cooldown=now+2_000_000_000L;
        JsonObject req=new JsonObject(); JsonArray turns=new JsonArray();
        memory.forEach(turns::add);
        req.add("turns",turns);req.addProperty("player",text);
        if(withScene){
            var mc=game(); var p=mc.field_1724;var w=mc.field_1687;
            JsonObject scene=new JsonObject();
            scene.addProperty("dimension",w.method_27983().method_29177().toString());
            scene.addProperty("time",Math.floorMod(w.method_8532(),24000));
            scene.addProperty("raining",w.method_8419());
            scene.addProperty("hp",p.method_6032());
            scene.addProperty("hand",class_7923.field_41178.method_10221(p.method_6047().method_7909()).toString());
            req.add("scene",scene);
        }
        boolean separate=Codex.dedicated();
        if(!voiceTurn)line("<我 → MC_GPT>",0xB0C8FF,text);
        info("正在询问在线 AI…"+(withScene?" 已附加游戏状态。":""));
        submit(()->Codex.ask(req.toString(),separate),answer->{
            rememberTurn(text,answer);
            if(!withScene)try{cache().learn(text,answer);}
            catch(java.io.IOException ex){info("本地记忆未能写入，当前回复仍可查看。");}
            line("<MC_GPT>",0x52E9B1,answer);
        });
    }
}

