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
    private static Future<?> active;
    private static int epoch;
    private static long cooldown;
    private static final String[] verbs={"help","ask","here","status","spawn","dismiss","clear","stop","tree","login","logout","shared","offline","online","memory","forget","refresh"};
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
    private static void mode(boolean localOnly){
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
        game().field_1705.method_1743().method_1812(class_2561.method_43473()
            .method_10852(class_2561.method_43470(prefix+" ").method_54663(color))
            .method_10852(class_2561.method_43470(message).method_54663(0xF4F6FA)));
    }
    static void info(String message){line("[AI]",0x63DFC1,message);}
    private static void help(){
        info("按 T 输入 @AI 你好 或 /ai 你好。本地优先，未识别的对话才会使用 Codex 额度。");
        info("本地示例  ·  现在几点  ·  我有多少原木  ·  看我  ·  蹲下  ·  站起来  ·  切到第2格");
        info("/ai here 问题  附上维度、时间、天气、血量和手持物品。/ai clear 清空本次对话。");
        info("/ai spawn 召唤假人  ·  /ai dismiss 下线  ·  /ai status 状态");
        info("/ai tree 对准树苗等它长大后伐木拾取  ·  /ai stop 停止");
        info("/ai offline 仅本地指令  ·  /ai online 恢复联网聊天。例：@AI 等这棵树长大，砍掉再捡起来");
        info("动作示例  ·  跟着我  ·  前进3格  ·  跳一下  ·  交换副手  ·  挖掉这个方块  ·  吃东西");
        info("/ai memory 查看本地知识条数  ·  /ai forget 问题  ·  /ai refresh 问题");
        info("/ai login 独立登录  ·  /ai logout 退出独立账号  ·  /ai shared 改用当前 Codex 账号");
    }
    public void onInitializeClient(){
        Body.init();
        Controls.init();
        TreeJob.init();
        ClientCommandRegistrationCallback.EVENT.register((dispatcher,access)->{
            var root=literal("ai").executes(c->{help();return 1;});
            for(String verb:verbs){
                var child=literal(verb).executes(c->handle(verb,""));
                if(verb.equals("here")||verb.equals("ask")||verb.equals("forget")||verb.equals("refresh"))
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
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->{reset(true);cache=null;});
    }
    private static void reset(boolean forget){
        epoch++;
        if(active!=null){active.cancel(true); Codex.cancel();active=null;}
        if(forget){memory.clear();cooldown=0;}
    }
    private static void submit(Callable<String> job,Consumer<String> onResult){
        int token=++epoch;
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
                if(failure!=null) info(failure);else onResult.accept(response);
            });
        });
    }
    private static int handle(String verb,String input){
        if(!local()){info("仅限本机单人世界，消息未发送。");return 0;}
        String text=input.strip();
        if(verb.equals("ask")){
            if(Controls.handle(game(),text))return 1;
            String id=LocalBrain.detect(text);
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
            case "memory" -> info("本机已保存 "+cache().size()+" 条知识。/ai forget 问题 可移除一条，/ai forget all 清除全部。");
            case "forget" -> {
                try{
                    if(text.isBlank())info("请附上要忘记的问题，或 /ai forget all。");
                    else if(text.equals("all")){reset(true);cache().wipe();info("已删除本地知识和本次对话上下文。");}
                    else {reset(true);info(cache().remove(text)?"已忘记这条本地知识。":"本地没有匹配的知识。");}
                }catch(java.io.IOException e){info("无法更新本机知识文件。");}
            }
            case "spawn","dismiss" -> {
                if(verb.equals("dismiss")){Controls.stop(game());TreeJob.request(game(),"stop");}
                Body.request(game(),verb);
            }
            case "offline" -> mode(true);
            case "online" -> mode(false);
            case "status" -> {
                info("本地语料 "+LocalBrain.size()+" 条 · "+Codex.mode()+" · "+(active==null?"空闲":"处理中")+" · 记得最近 "+memory.size()+" 轮。");
                Body.request(game(),"status");
                TreeJob.request(game(),"status");
                if(offline)info("当前为离线模式。");
            }
            case "tree" -> TreeJob.request(game(),"tree");
            case "stop" -> {reset(false);Controls.stop(game());TreeJob.request(game(),"stop");info("已停止当前请求。");}
            case "clear" -> {reset(true);info("已清空本次对话上下文。");}
            case "login","logout","shared" -> {
                if(offline){info("当前为离线模式。请先 /ai online 再管理账号。");return 0;}
                if(active!=null){info("请先等待当前请求结束，或用 /ai stop 取消。");return 0;}
                reset(true);
                if(verb.equals("login"))info("请在浏览器完成游戏独立登录。不要把密码或验证码发到聊天栏。");
                switch(verb){
                    case "login" -> submit(Codex::login,Companion::info);
                    case "logout" -> submit(Codex::logout,Companion::info);
                    default -> submit(Codex::shared,Companion::info);
                }
            }
            default -> ask(text,verb.equals("here"),verb.equals("refresh"));
        }
        return 1;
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
        line("<我 → MC_GPT>",0xB0C8FF,text);
        info("正在询问在线 AI…"+(withScene?" 已附加游戏状态。":""));
        submit(()->Codex.ask(req.toString(),separate),answer->{
            rememberTurn(text,answer);
            if(!withScene)try{cache().learn(text,answer);}
            catch(java.io.IOException ex){info("本地记忆未能写入，当前回复仍可查看。");}
            line("<MC_GPT>",0x52E9B1,answer);
        });
    }
}
