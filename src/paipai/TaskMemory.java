package paipai;

import com.dwinovo.numen.api.client.agent.Conversations;
import com.dwinovo.numen.api.client.seat.ClientSeats;
import com.dwinovo.numen.api.agent.provider.AssistantTurn;
import com.google.gson.Gson;
import java.util.*;
import java.nio.file.*;
import java.io.IOException;
import java.util.concurrent.*;
import net.minecraft.*;

/** Checkpoints contain goals and observations only. Never load Lua from a world. */
final class TaskMemory {
    private static final Gson JSON=new Gson();
    record Entry(String dimension,SkillPlan.Job plan,ForestPlan.State tree){}
    record Session(Object server,UUID owner,Path directory){}
    private static final Map<UUID,Entry> inbox=new ConcurrentHashMap<>();
    private static final Set<UUID> checked=ConcurrentHashMap.newKeySet();
    private static volatile Session session;
    private static int ticks;
    private static final String CONTINUE="继续本存档中未完成的伙伴工作";
    static synchronized void leave(){
        session=null;checked.clear();inbox.clear();ticks=0;
    }
    private static Path path(Session s,UUID id){return s.directory.resolve(id+".json");}
    static synchronized void erase(UUID id){
        if(id==null)return;
        inbox.remove(id);checked.add(id);
        var s=session;
        if(s!=null&&s.server==class_310.method_1551().method_1576())try{Files.deleteIfExists(path(s,id));}catch(IOException e){warn("无法删除任务记录。");}
    }
    private static void warn(String msg){class_310.method_1551().execute(()->Companion.info(msg));}
    static String dimension(){
        var mc=class_310.method_1551();
        return mc.field_1687==null?"":mc.field_1687.method_27983().method_29177().toString();
    }
    static synchronized void save(UUID id,SkillPlan.Job plan,ForestPlan.State tree){
        var s=session;
        if(s==null||s.server!=class_310.method_1551().method_1576()||Thread.currentThread().isInterrupted())return;
        String dim=dimension();if(dim.isEmpty())return;
        checked.add(id);
        try{
            Files.createDirectories(s.directory);
            var tmp=s.directory.resolve(id+".tmp");
            Files.writeString(tmp,JSON.toJson(new Entry(dim,plan,tree)));
            try{Files.move(tmp,path(s,id),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException e){Files.move(tmp,path(s,id),StandardCopyOption.REPLACE_EXISTING);}
        }catch(IOException e){warn("任务进度写入失败，请检查存档目录。");}
    }
    static void tick(class_310 mc){
        if(mc.method_1576()==null||mc.field_1724==null||mc.field_1687==null||!"local".equals(AiModels.route))return;
        var server=mc.method_1576();
        UUID owner=mc.field_1724.method_5667();
        if(session==null||session.server!=server||!session.owner.equals(owner)){
            leave();
            session=new Session(server,owner,server.method_27050(class_5218.field_24188)
                .resolve("carpet-aiplayer").resolve("tasks-v1").resolve(owner.toString()));
        }
        if(++ticks<120||ticks%40!=0)return;
        var cv=Conversations.instance();
        for(var conversation:cv.all()){
            UUID id=cv.soloOf(conversation);
            if(id==null||checked.contains(id)||ClientSeats.brain(id)==null||cv.canAbort(conversation))continue;
            var entity=mc.field_1687.method_18470(id);
            if(entity==null)continue;
            var file=path(session,id);
            if(!Files.isRegularFile(file)){checked.add(id);continue;}
            try{
                var e=JSON.fromJson(Files.readString(file),Entry.class);
                if(e==null||!dimension().equals(e.dimension))continue;
                if(e.tree!=null&&(e.tree.paused||e.tree.awaitingBox||e.tree.awaitingRole)){
                    LocalTasks.restoreTree(id,e.tree,false);
                    checked.add(id);continue;
                }
                inbox.put(id,e);
                if(cv.say(conversation,CONTINUE)){checked.add(id);return;}
                inbox.remove(id);
            }catch(Exception ex){checked.add(id);warn("未能读取伙伴任务，保留记录供核查。");}
        }
    }
    static AssistantTurn resume(UUID id,String query)throws Exception{
        if(!CONTINUE.equals(query))return null;
        var e=inbox.remove(id);
        if(e==null||!dimension().equals(e.dimension))return DeliveryPlan.reply("没有待恢复的记录。");
        if(e.plan!=null)return SkillPlan.restore(id,e.plan);
        if(e.tree!=null)return LocalTasks.restoreTree(id,e.tree,true);
        return DeliveryPlan.reply("找不到可恢复的工作。");
    }
}
