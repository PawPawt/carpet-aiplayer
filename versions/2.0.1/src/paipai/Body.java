package paipai;

import carpet.patches.EntityPlayerMPFake;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.*;
import net.minecraft.server.MinecraftServer;
import java.util.UUID;

/** Integrated server only. All access to players and the Carpet dispatcher runs on the server thread. */
public final class Body {
    static final String NAME = "MC_GPT";
    private record Pending(MinecraftServer server,UUID owner,long deadline) {}
    private static Pending pending;
    private static String tag(UUID id){ return "carpet_companion.owner."+id; }
    static boolean mine(class_3222 player, UUID owner) {
        return player instanceof EntityPlayerMPFake fake && !fake.isAShadow && fake.method_5752().contains(tag(owner));
    }
    static void init(){
        ServerTickEvents.END_SERVER_TICK.register(Body::check);
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
            if (pending!=null && pending.server==s) pending=null;
        });
    }
    static void request(class_310 client, String action){
        var server=client.method_1576();
        if(server==null || client.field_1724==null) return;
        UUID id=client.field_1724.method_5667();
        server.execute(()->{
            var owner=server.method_3760().method_14602(id);
            if(owner==null || !server.method_19466(owner.method_7334())) return;
            var player=server.method_3760().method_14566(NAME);
            if(action.equals("status")){
                String state = player==null ? (pending!=null ? "正在召唤" : "未召唤，仍可聊天") :
                        mine(player,id) ? "在线" : "同名玩家已存在，未绑定";
                say(server,"假人"+state+"。");
                return;
            }
            if(action.equals("dismiss")){
                if (mine(player,id)) {
                    ((EntityPlayerMPFake)player).kill(class_2561.method_43470("AI 伙伴下线"));
                    say(server,"已让 MC_GPT 下线，仍可私聊。");
                } else say(server,"没有可下线的专属假人。");
                return;
            }
            if(pending!=null){say(server,"正在等 Carpet 创建假人，请稍候。");return;}
            if(player!=null){
                say(server,mine(player,id)?"MC_GPT 已在线。":"已有同名玩家，未接管。");return;
            }
            // Carpet itself decides whether spawning at the exact source pose is legal.
            pending=new Pending(server,id,System.nanoTime()+45_000_000_000L);
            try {
                // The only command is constant. Carpet checks permissions and fake-player rules normally.
                int result=server.method_3734().method_9235().execute("player MC_GPT spawn",owner.method_5671());
                if(result<=0) {pending=null;say(server,"Carpet 未允许召唤。检查 commandPlayer 规则、离线假人设置和名称。仍可直接聊天。");}
                else {say(server,"正在召唤 MC_GPT…");check(server);}
            } catch(Exception ex) {pending=null;say(server,"无法使用 Carpet 的 /player，请检查 commandPlayer 规则。聊天不受影响。");}
        });
    }
    /** Only a successful native command by this integrated server's owner can start binding. */
    public static void onCarpetSpawn(class_2168 source,String name){
        if(!NAME.equalsIgnoreCase(name)||pending!=null||!(source.method_9228() instanceof class_3222 owner)
                ||owner instanceof EntityPlayerMPFake)return;
        var server=source.method_9211();
        if(server!=class_310.method_1551().method_1576()||!server.method_19466(owner.method_7334())||
                server.method_3760().method_14602(owner.method_5667())!=owner)return;
        pending=new Pending(server,owner.method_5667(),System.nanoTime()+45_000_000_000L);
        check(server);
    }
    private static void check(MinecraftServer s){
        Pending p=pending;
        if(p==null || p.server!=s)return;
        var player=s.method_3760().method_14566(NAME);
        if (player==null && System.nanoTime()<p.deadline) return;
        pending=null;
        if (player instanceof EntityPlayerMPFake fake && !fake.isAShadow && s.method_3760().method_14602(fake.method_5667())==fake){
            if(fake.method_5752().stream().anyMatch(t->t.startsWith("carpet_companion.owner.") && !t.equals(tag(p.owner)))) {
                say(s,"同名假人已由其他玩家绑定，未接管。");return;
            }
            fake.method_5780(tag(p.owner));
            if (mine(fake,p.owner)) say(s,"MC_GPT 已上线。可说 @AI 前进3格 或 @AI 跟着我。/ai dismiss 让它下线。");
            else say(s,"无法标记假人归属，未接管。");
        } else say(s,"未找到可绑定的 Carpet 假人，仍可私聊。");
    }
    static void say(MinecraftServer server,String text){
        var c=class_310.method_1551();
        c.execute(()->{if(c.method_1576()==server && c.field_1724!=null) Companion.info(text);});
    }
}
