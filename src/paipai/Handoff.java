package paipai;
import net.minecraft.*;
import java.util.*;
import java.util.concurrent.*;
public final class Handoff {
    private record Ticket(class_3222 bot,class_3222 owner,Map<String,Integer> remaining,long end){}
    private static final Map<UUID,Ticket> pending=new ConcurrentHashMap<>();
    static void start(class_3222 bot,Map<String,Integer> goals){
        var client=class_310.method_1551();if(client.field_1724==null||client.method_1576()==null)return;
        var owner=client.method_1576().method_3760().method_14602(client.field_1724.method_5667());
        if(owner!=null)pending.put(bot.method_5667(),new Ticket(bot,owner,new ConcurrentHashMap<>(goals),System.nanoTime()+TimeUnit.MINUTES.toNanos(4)));
    }
    static void cancel(UUID who){pending.remove(who);}
    static void clear(){pending.clear();}
    static boolean received(UUID id){
        var ticket=pending.remove(id);
        return ticket!=null&&ticket.remaining.isEmpty();
    }
    public static boolean accept(class_3222 bot,class_1799 stack){
        var id=bot.method_5667();var t=pending.get(id);
        if(t==null||t.bot!=bot||!AiModels.route.equals("local"))return false;
        if(t.end<System.nanoTime()){pending.remove(id,t);return false;}
        String key=DeliveryPlan.key(stack.method_7909());int n=stack.method_7947();
        int expected=t.remaining.getOrDefault(key,0);
        if(n<1||n>expected||(stack.method_7985()&&!class_1799.method_31577(stack,stack.method_7909().method_7854())))return false;
        var owner=t.owner;
        // Never deliver to a different player or bypass a distance or permission check.
        if(owner.method_5805()&&owner.method_51469()==bot.method_51469()&&owner.method_5858(bot)<=10&&owner.method_6057(bot)
                &&bot.method_51469().method_8503().method_3760().method_14602(owner.method_5667())==owner){
            var inv=owner.method_31548();var after=Storage.snapshot(inv);
            if(Storage.insert(inv,after,stack)==n){
                Storage.commit(inv,after);owner.field_7512.method_34252();
                if(n==expected)t.remaining.remove(key);else t.remaining.put(key,expected-n);
                return true;
            }
        }
        // No space or the owner walked away. Return the stack to the slot space just vacated by tryDrop.
        bot.method_31548().method_7394(stack);
        return stack.method_7960();
    }
}