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
        info("语音快捷键 "+VoiceInput.binding()+" · 选定伙伴后任务统一由当前模型生成 Lua。");
        info("/ai run 任务 · /ai stop 停止 · /ai settings 选择模型");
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
        if(CARPET)Body.init();
        ClientCommandRegistrationCallback.EVENT.register((dispatcher,access)->{
            var root=literal("ai").executes(c->{help();return 1;});
            root.then(literal("settings").executes(c->{openSettings=true;return 1;}));
            var all=new LinkedHashSet<>(List.of(verbs));
            for(String verb:all){
                var child=literal(verb).executes(c->handle(verb,""));
                if(!Set.of("login","logout","settings","help","stop","spawn","dismiss","status","shared","online","offline","clear","memory").contains(verb))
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
        ClientPlayConnectionEvents.JOIN.register((handler,sender,mc)->AgentBridge.join());
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->{AgentBridge.leave();openSettings=false;VoiceInput.cancel();reset(true);cache=null;});
    }
    private static void reset(boolean forget){
        epoch++;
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
    private static final Deque<String> localTurns=new ArrayDeque<>();
    static boolean voiceBusy(){return voiceRequest&&active!=null;}
    static void voiceNotice(String t){line("[语音]",0xF3C779,t);}
    static void voiceLine(String t){line("[我 · 语音]",0xA5CCFA,t);}
    static void cancelVoicePlan(){}
    static void endVoice(){
        cancelVoicePlan();
        if(voiceBusy())reset(false);
        voiceRequest=false;
    }
    static void acceptVoicePlan(){info("没有待执行的语音计划。");}
    static void voiceAsk(String t,boolean confirmed){
        voiceTurn=true;approved=confirmed||OwnerPermissions.voice();
        try{handle("ask",t);}finally{voiceTurn=false;approved=false;}
    }
    static boolean requestBusy(){return active!=null;}
    static int handle(String verb,String input){
        String text=input.strip();
        if(!Set.of("help","spawn","dismiss","stop","status","login","logout","shared","offline","online","memory","forget","clear").contains(verb)){
            String message=Set.of("ask","run","here","refresh").contains(verb)?text:
                verb.equals("plan")?"请只说明计划，先不执行。"+text:(verb+" "+text).strip();
            if(message.isBlank()){help();return 0;}
            if(!AgentBridge.dispatch(message,voiceTurn&&!approved))info("请在伙伴面板创建并选中伙伴，再发送任务。");
            return 1;
        }
        if(verb.equals("stop")){AgentBridge.stop();reset(false);info("已发送停止请求。");return 1;}
        if(!local()&&!Set.of("login","shared","logout","online","offline","help").contains(verb)){info("请先进入单人世界。");return 0;}
        switch(verb){
            case "help" -> help();
            case "memory" -> info("本机已保存 "+cache().size()+" 条知识。/ai forget 问题 可移除一条，/ai forget all 清除全部。");
            case "forget" -> {
                try{
                    if(text.isBlank())info("请附上要忘记的问题，或 /ai forget all。");
                    else if(text.equals("all")){reset(true);cache().wipe();info("已删除本地知识和本次对话上下文。");}
                    else {reset(true);info(cache().remove(text)?"已忘记这条本地知识。":"本地没有匹配的知识。");}
                }catch(java.io.IOException e){info("无法更新本机知识文件。");}
            }
            case "spawn","dismiss" -> {
                if(!CARPET){info("这个命令需要 Carpet。");return 0;}
                if(verb.equals("dismiss"))reset(false);
                Body.request(game(),verb);
            }
            case "offline" -> {AgentBridge.select("local");mode(true);}
            case "online" -> mode(false);
            case "status" -> {
                info("模型来源 "+AgentBridge.label()+" · "+AiModels.selected().name()+" · "+LocalModel.status());
                if(CARPET)Body.request(game(),"status");
            }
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
        }
        return 1;
    }
}
