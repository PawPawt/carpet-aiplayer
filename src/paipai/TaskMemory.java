package paipai;

import com.dwinovo.numen.api.client.agent.Conversations;
import com.dwinovo.numen.api.client.seat.ClientSeats;
import java.util.*;
import java.util.concurrent.*;
import net.minecraft.*;

/** Wake only the original companion in the owner's integrated world. */
final class TaskMemory {
    private static final Set<UUID> checked=ConcurrentHashMap.newKeySet();
    private static Object world;
    private static UUID player;
    private static long ticks;
    static final String CONTINUE="继续本存档中未完成的伙伴工作";
    static void leave(){
        OpenTasks.leave();world=null;player=null;checked.clear();ticks=0;
    }
    static void erase(UUID id){
        if(id!=null){checked.add(id);OpenTasks.clear(id);}
    }
    static String dimension(){
        var mc=class_310.method_1551();
        return mc.field_1687==null?"":mc.field_1687.method_27983().method_29177().toString();
    }
    static void tick(class_310 mc){
        var server=mc.method_1576();
        if(server==null||mc.field_1724==null||mc.field_1687==null)return;
        UUID owner=mc.field_1724.method_5667();
        if(world!=server||!owner.equals(player)){
            leave();world=server;player=owner;
            OpenTasks.enter(server,server.method_27050(class_5218.field_24188)
                .resolve("carpet-aiplayer").resolve("tasks-v2").resolve(owner.toString()));
        }
        if(++ticks<120||ticks%40!=0)return;
        var cv=Conversations.instance();
        for(var conversation:cv.all()){
            UUID id=cv.soloOf(conversation);
            if(id==null||checked.contains(id)||ClientSeats.brain(id)==null||cv.canAbort(conversation))continue;
            if(!OpenTasks.exists(id)){checked.add(id);continue;}
            if(mc.field_1687.method_18470(id)==null)continue;
            try{
                if(!OpenTasks.queue(id))continue;
                if(cv.say(conversation,CONTINUE)){checked.add(id);return;}
                OpenTasks.unqueue(id);
            }catch(Exception ex){checked.add(id);Companion.info("未能读取伙伴任务，保留进度供核查。");}
        }
    }
}
