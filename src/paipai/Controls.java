package paipai;

import carpet.fakes.ServerPlayerInterface;
import carpet.helpers.EntityPlayerActionPack;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.*;
import net.minecraft.server.MinecraftServer;

import java.util.*;
import java.util.regex.Pattern;

/** Closed, local grammar. No model or chat text is passed to a command dispatcher. */
final class Controls {
    private enum Op { JUMP, SWAP, USE, HOLD, EAT, ATTACK, MINE, LOOK, WALK, RUN, COME, FOLLOW, RIDE, DISMOUNT, DROP, STACK }
    private record Order(Op op,int seconds,int steps,int angle) {
        Order(Op op){this(op,0,0,0);}
    }
    private static final Pattern MOVE=Pattern.compile("^(?:向|往|朝)?(前进|后退|前|后|左|右|左移|右移|疾跑|冲刺|跑步|快跑)(?:移动|走|跑|挪|行走)?([1-9]|1[0-2]|[一二两三四五六七八九十]|十一|十二)?(?:格|步|米)?$");
    private static final Pattern HOLD=Pattern.compile("^(?:按住|长按)(?:右键|使用键)([1-5一二两三四五])?秒?$");
    private static final Set<String> UNSAFE=Set.of("magma_block","powder_snow","campfire","soul_campfire","slime_block","cactus","ice","packed_ice","blue_ice","frosted_ice","honey_block","tnt","scaffolding","sand","red_sand","gravel","suspicious_sand","suspicious_gravel");
    private static final Set<String> MINE_UNSAFE=Set.of("tnt","respawn_anchor","end_crystal","bedrock","dragon_egg","bee_nest","beehive","sculk_shrieker","sculk_sensor","infested_stone","spawner","fire","soul_fire","obsidian","end_portal_frame","moving_piston","piston","sticky_piston","redstone_block","lava","water","pointed_dripstone");
    private static Controls active;
    private final MinecraftServer server;
    private final UUID owner;
    private final class_3222 bot;
    private final class_3218 world;
    private final EntityPlayerActionPack pack;
    private final Order order;
    private final class_243 origin;
    private final float hp;
    private final Navigator ground;
    private int offGround;
    private final boolean crouch;
    private int ticks,limit,stalled;
    private class_243 goal,last;
    private class_2338 block;
    private class_2680 state;
    private class_2350 side;
    private boolean moving,using,mining;
    private int initialCount;
    private class_1799 hand;

    private Controls(MinecraftServer s,UUID u,class_3222 fake,Order plan){
        server=s; owner=u;bot=fake;order=plan;world=fake.method_51469();
        pack=((ServerPlayerInterface)fake).getActionPack();origin=fake.method_19538();last=origin;
        ground=new Navigator(fake);hp=fake.method_6032();crouch=fake.method_5715();
    }
    static void init(){
        ServerTickEvents.END_SERVER_TICK.register(s->{
            Controls job=active;
            if(job==null||job.server!=s)return;
            try{job.tick();}catch(RuntimeException ex){job.finish("动作执行异常，已停止。");}
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(s->{if(busy(s))active.finish(null);});
    }
    static boolean busy(MinecraftServer s){return active!=null&&active.server==s;}
    static void stop(class_310 c){
        var s=c.method_1576();if(s==null||c.field_1724==null)return;
        var id=c.field_1724.method_5667();
        s.execute(()->{if(busy(s)&&active.owner.equals(id))active.finish("已停止假人动作。");});
    }
    private static int digit(String s,int fallback){
        if(s==null)return fallback;
        if(s.equals("十"))return 10;
        if(s.equals("十一"))return 11;
        if(s.equals("十二"))return 12;
        int cn="零一二三四五六七八九".indexOf(s.replace('两','二'));
        return cn>0?cn:Integer.parseInt(s);
    }
    static boolean voiceChange(String raw){
        var order=parse(raw);
        return order!=null&&switch(order.op){
            case WALK,RUN,COME,FOLLOW,JUMP,LOOK -> false;
            default -> true;
        };
    }
    private static Order parse(String raw){
        if(raw==null||raw.length()>40||raw.contains("?")||raw.contains("？"))return null;
        String text=raw.strip().replaceAll("[ 　]","").replaceFirst("[！!。]+$","")
                .replaceFirst("^(?:请你|请帮我|请|麻烦你|帮我|你)","").replaceFirst("吧$","");
        if(text.matches("(?:走|走走|走一下|走动|走动一下|往前走走|向前走走|往前走一下|向前走一下|动一下)"))text="前进1格";
        else if(text.matches("走[0-9一二两三四五六七八九十]{1,2}[步格米]?"))text="前进"+text.substring(1);
        Op op=switch(text){
            case "跳","跳一下","跳一跳","原地跳","原地跳一下","跳跃" ->Op.JUMP;
            case "交换副手","交换主副手","主副手交换","切换副手","主副手互换","换副手" ->Op.SWAP;
            case "吃东西","吃饭","吃一下","吃手里的食物","吃手上的食物","吃掉手里的食物" ->Op.EAT;
            case "右键","使用一次","右键一下","点一下右键","使用一下","使用手中物品","按一次右键" ->Op.USE;
            case "攻击一下","攻击一次","打一下怪物","攻击这个怪物","攻击我指的怪物","打它一下" ->Op.ATTACK;
            case "挖掉这个方块","挖这个方块","挖掉这块","挖掉我指的方块","破坏这个方块","挖一下这个方块" ->Op.MINE;
            case "看我指的地方","看这里","看这边","瞄准这里","瞄准我指的地方","看我指的方块","看这个方块" ->Op.LOOK;
            case "过来","到我身边","来我身边","朝我走过来","走到我旁边","靠近我","走过来" ->Op.COME;
            case "跟我","跟着我","跟随我","跟上我","跟我走" ->Op.FOLLOW;
            case "骑乘","上马","上船","骑上去","骑乘这个","上矿车" ->Op.RIDE;
            case "下马","下船","下车","下矿车","取消骑乘","停止骑乘" ->Op.DISMOUNT;
            case "丢一个","丢出一个","丢掉一个","扔一个","扔出一个","丢一个主手物品" ->Op.DROP;
            case "丢一组","丢出一组","丢掉一组","扔一组","扔出一组","丢一组主手物品" ->Op.STACK;
            default->null;
        };
        if(op!=null)return new Order(op);
        var hold=HOLD.matcher(text);if(hold.matches())return new Order(Op.HOLD,digit(hold.group(1),2),0,0);
        var match=MOVE.matcher(text);
        if(!match.matches())return null;
        String dir=match.group(1);
        if(match.group(2)==null&&Set.of("前","后","左","右").contains(text))return null;
        boolean run=Set.of("疾跑","冲刺","跑步","快跑").contains(dir)||text.contains("跑");
        int angle=dir.startsWith("后")?180:dir.startsWith("左")?-90:dir.startsWith("右")?90:0;
        return new Order(run?Op.RUN:Op.WALK,0,digit(match.group(2),run?3:1),angle);
    }
    static boolean handle(class_310 c,String raw){
        Order plan=parse(raw);if(plan==null)return false;
        var s=c.method_1576();if(s==null||c.field_1724==null)return true;
        UUID id=c.field_1724.method_5667();
        var hit=c.field_1765;
        class_2338 target=hit instanceof class_3965 h&&h.method_17783()==class_239.class_240.field_1332?h.method_17777().method_10062():null;
        UUID entity=hit instanceof class_3966 h?h.method_17782().method_5667():null;
        s.execute(()->{
            var p=s.method_3760().method_14602(id);if(p==null||!s.method_19466(p.method_7334()))return;
            var bot=s.method_3760().method_14566(Body.NAME);
            if(!Body.mine(bot,id)){Body.say(s,"请先用 /ai spawn 召唤自己的假人。");return;}
            if(busy(s)||TreeJob.busy(s)||Jobs.busy(s)){Body.say(s,"已有动作或伐木任务，请先 /ai stop。");return;}
            boolean movement=switch(plan.op){case WALK,RUN,COME,FOLLOW,LOOK,JUMP -> true;default -> false;};
            if(p.method_51469()!=bot.method_51469()||!bot.method_5805()||bot.field_13974.method_14257()!=class_1934.field_9215&&!(movement&&bot.method_7337())||p.method_5858(bot)>32*32){
                Body.say(s,"需要同维度且在 32 格内。采集和交互请用生存模式。");return;
            }
            var job=new Controls(s,id,bot,plan);
            try{job.start(p,target,entity);}catch(RuntimeException ex){job.finish("操作未完成，已停止。");}
        });
        return true;
    }
    private void say(String text){Body.say(server,text);}
    private static double flat(class_243 a,class_243 b){return Math.hypot(a.field_1352-b.field_1352,a.field_1350-b.field_1350);}
    private static String id(class_2680 b){return class_7923.field_41175.method_10221(b.method_26204()).toString().replaceFirst("^minecraft:","");}
    private boolean floor(class_2338 feet){
        if(!world.method_22340(feet))return false;
        var pos=feet.method_10074();var b=world.method_8320(pos);String name=id(b);
        return !name.contains(":")&&!UNSAFE.contains(name)&&!name.endsWith("_concrete_powder")&&!name.endsWith("trapdoor")&&
            b.method_26227().method_15769()&&b.method_26206(world,pos,class_2350.field_11036);
    }
    private double support(double x,double z,double ref){
        double min=Double.POSITIVE_INFINITY,max=Double.NEGATIVE_INFINITY;
        for(double dx:new double[]{-.299,.299})for(double dz:new double[]{-.299,.299}){
            double top=ground.surface(x+dx,z+dz,ref);
            if(!Double.isFinite(top))return Double.NaN;
            min=Math.min(min,top);max=Math.max(max,top);
        }
        return max-min<=.60001?max:Double.NaN;
    }
    private boolean path(class_243 start,class_243 end,double buffer){
        double length=flat(start,end);
        if(length>16.25)return false;
        boolean movement=order.op==Op.WALK||order.op==Op.RUN||order.op==Op.COME||order.op==Op.FOLLOW;
        double height=start.field_1351;
        int n=Math.max(1,(int)Math.ceil((length+buffer)*6));
        for(int i=0;i<=n;i++){
            double k=length<.001?0:(length+buffer)*i/n/length;
            double x=start.field_1352+(end.field_1352-start.field_1352)*k;
            double z=start.field_1350+(end.field_1350-start.field_1350)*k;
            height=support(x,z,height);
            if(!Double.isFinite(height)||!movement&&Math.abs(height-start.field_1351)>.15)return false;
        }
        return true;
    }
    private boolean stable(){
        var p=bot.method_19538();
        return bot.method_24828()&&!bot.method_5799()&&!bot.method_5809()&&!bot.method_5765()&&
                Math.abs(support(p.field_1352,p.field_1350,p.field_1351)-p.field_1351)<.02;
    }
    private boolean walking(){
        if(bot.method_5799()||bot.method_5809()||bot.method_5765()||bot.method_5771())return false;
        if(bot.method_24828())offGround=0;else if(++offGround>6)return false;
        var p=bot.method_19538();
        double top=support(p.field_1352,p.field_1350,p.field_1351);
        return Double.isFinite(top)&&Math.abs(top-p.field_1351)<=.60001;
    }
    private class_3965 aim(class_2338 pos){
        var eye=bot.method_33571();var center=class_243.method_24953(pos);
        if(eye.method_1025(center)>30.25)return null;
        var h=world.method_17742(new class_3959(eye,center,class_3959.class_3960.field_17559,class_3959.class_242.field_1348,bot));
        if(h.method_17783()!=class_239.class_240.field_1332||!h.method_17777().equals(pos)||eye.method_1025(h.method_17784())>20.25)return null;
        return h;
    }
    private void start(class_3222 p,class_2338 target,UUID entity){
        var obj=entity==null?null:world.method_14190(entity);
        if(target!=null && p.method_33571().method_1025(class_243.method_24953(target))>36)target=null;
        if(obj!=null&&p.method_5858(obj)>36)obj=null;
        if(order.op==Op.DISMOUNT){
            if(!bot.method_5765()){say("我没有骑乘。");return;}
            var mount=bot.method_5854();
            for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)if(!floor(mount.method_24515().method_10069(x,0,z))){say("附近地面不安全，暂不下车。");return;}
            pack.dismount();say(bot.method_5765()?"没能下车。":"已下车。");return;
        }
        if(order.op==Op.LOOK){
            class_243 at=obj!=null?obj.method_33571():target!=null?class_243.method_24953(target):null;
            if(at==null){say("请把准星对准附近的方块或生物。");return;}
            pack.lookAt(at);say("已经看向你指的位置。");return;
        }
        if(bot.method_5765()||bot.method_6113()||bot.method_6115()||bot.method_5809()){say("请先让假人下车并回到安全待命状态。");return;}
        hand=bot.method_6047();initialCount=hand.method_7947();
        switch(order.op){
            case JUMP -> {
                if(!stable()||!world.method_8320(bot.method_24515().method_10086(2)).method_26215()||!world.method_8320(bot.method_24515().method_10086(3)).method_26215()||flat(bot.method_18798(),class_243.field_1353)>.08){say("请站稳并确保头顶有空间。");return;}
                pack.start(EntityPlayerActionPack.ActionType.JUMP,EntityPlayerActionPack.Action.once());say("原地跳一下。");
            }
            case SWAP -> {pack.start(EntityPlayerActionPack.ActionType.SWAP_HANDS,EntityPlayerActionPack.Action.once());say("交换主副手。");}
            case DROP,STACK -> {
                if(hand.method_7960()){say("我的主手是空的。");return;}
                if(!stable()||flat(origin,p.method_19538())>4.5||!path(origin,p.method_19538(),.6)){say("请在同一平地靠近我，确认中间有安全落点。");return;}
                double yaw=Math.toRadians(bot.method_36454());
                var to=p.method_19538();
                if(flat(origin,to)<.2)to=origin.method_1031(-Math.sin(yaw),0,Math.cos(yaw));
                double range=flat(origin,to);
                var spot=origin.method_1031((to.field_1352-origin.field_1352)/range*1.5,0,(to.field_1350-origin.field_1350)/range*1.5);
                if(!path(origin,spot,.9)){say("前面没有足够的安全地面，已取消丢物。");return;}
                pack.lookAt(spot);
                say(bot.method_37413(order.op==Op.STACK)?"已向你丢出主手物品。":"未能丢出物品。");
            }
            case RIDE -> {
                if(!(obj instanceof class_1690||obj instanceof class_1695||obj instanceof class_1496||obj instanceof class_1452||obj instanceof class_4985)||
                        obj.method_5782()||bot.method_5858(obj)>9||!bot.method_6057(obj)){say("请对准假人三格以内可骑乘的空船、矿车或坐骑。");return;}
                if(!hand.method_7960()){say("请先将假人切到空手再骑乘。");return;}
                pack.setSneaking(false).lookAt(obj.method_33571());bot.method_7287(obj,class_1268.field_5808);
                say(bot.method_5765()?"已骑乘。":"目标暂时不能骑乘。");
            }
            case ATTACK -> {
                if(!(obj instanceof class_1569)||!(obj instanceof class_1309)||!obj.method_5805()||bot.method_5858(obj)>9||!bot.method_6057(obj)){say("只攻击你准星指向、假人三格内看得见的敌对生物。");return;}
                if(!world.method_8390(class_1657.class,obj.method_5829().method_1014(1.6),v->v!=bot).isEmpty()){say("目标旁有玩家，已取消这次攻击。");return;}
                pack.lookAt(obj.method_33571());bot.method_7324(obj);bot.method_6104(class_1268.field_5808);say("已攻击一次。");
            }
            case MINE -> {
                if(target==null||!stable()||target.method_10264()+1e-6<bot.method_23318()||target.method_10264()+1e-6<p.method_23318()){say("请瞄准双方脚面以上的单个方块，不能挖脚下地板。");return;}
                block=target;state=world.method_8320(block);var hit=aim(block);
                float delta=state.method_26165(bot,world,block);
                if(hit==null||delta<=0||state.method_31709()||state.method_26164(class_3481.field_15475)||id(state).contains(":")||
                        id(state).startsWith("infested_")||id(state).endsWith("_bed")||id(state).endsWith("_door")||MINE_UNSAFE.contains(id(state))||
                        !state.method_26227().method_15769()||!world.method_8320(block.method_10084()).method_26215()){say("目标超出视线、连着其他方块或受保护，已取消。原木请用伐木任务。");return;}
                for(var d:class_2350.values())if(!world.method_8320(block.method_10093(d)).method_26227().method_15769()){say("旁边有液体，不挖这块。");return;}
                limit=(int)Math.ceil(1d/delta)+1;if(limit<1||limit>180){say("用当前工具挖掘时间过长。");return;}
                side=hit.method_17780();pack.lookAt(hit.method_17784());active=this;mining=true;
                mine(class_2846.class_2847.field_12968);bot.method_6104(class_1268.field_5808);
            }
            case USE,HOLD,EAT -> use(target);
            case WALK,RUN,COME,FOLLOW -> {
                if(!walking()){say("当前位置没有足够的支撑或净空，无法起步。");return;}
                if(order.op==Op.WALK||order.op==Op.RUN){
                    double yaw=Math.toRadians(bot.method_36454()+order.angle);
                    goal=origin.method_1031(-Math.sin(yaw)*order.steps,0,Math.cos(yaw)*order.steps);
                    if(!path(origin,goal,order.op==Op.RUN?.45:.12)){say("前方有障碍、虚空或危险落点，已拒绝移动。");return;}
                }else if(flat(origin,p.method_19538())>12||!path(origin,p.method_19538(),0)){say("请在同层 12 格内的空旷平地上叫我。");return;}
                limit=order.op==Op.FOLLOW?20*60:20*12;
                moving=true;active=this;pack.stopMovement();
                say(order.op==Op.FOLLOW?"开始跟随，最多一分钟，/ai stop 可停止。":"开始移动。");
            }
            default -> {}
        }
    }
    private void mine(class_2846.class_2847 a){
        bot.field_13974.method_14263(block,a,side,world.method_31600(),-1);
    }
    private void use(class_2338 at){
        if(hand.method_31574(class_1802.field_8233)){say("紫颂果有随机传送风险，已取消。");return;}
        if(order.op==Op.EAT&&!hand.method_19267()){say("请先把食物拿到我主手。");return;}
        var action=hand.method_7976();
        if(order.op==Op.USE&&at!=null&&action!=class_1839.field_8950&&action!=class_1839.field_8946&&action!=class_1839.field_8949){
            var h=aim(at);String b=id(world.method_8320(at));
            if(h==null || !(hand.method_7960()||hand.method_7909() instanceof class_1747) ||
                    hand.method_31574(class_1802.field_8626) || b.endsWith("_bed") || b.equals("respawn_anchor") || b.equals("tnt") || b.equals("lever") || b.endsWith("_button")){
                say("请瞄准安全、可触及的方块，并空手或手持普通方块。");return;
            }
            if(!hand.method_7960()){
                String placing=class_7923.field_41178.method_10221(hand.method_7909()).toString();
                if(!placing.matches("minecraft:(?:dirt|cobblestone|stone|cobbled_deepslate|netherrack|[a-z_]+_planks|torch|[a-z_]+_sapling)")){say("只支持放置基础建材、树苗和火把。");return;}
            }
            pack.lookAt(h.method_17784());
            var result=bot.field_13974.method_14262(bot,world,hand,class_1268.field_5808,h);
            if(result.method_23666())bot.method_6104(class_1268.field_5808);
            say(result.method_23665()?"已对目标使用一次右键。":"目标没有响应。");return;
        }
        if(action!=class_1839.field_8950&&action!=class_1839.field_8946&&action!=class_1839.field_8949){
            say("持续使用仅限主手食物、饮品或盾牌。");return;
        }
        var r=bot.field_13974.method_14256(bot,world,hand,class_1268.field_5808);
        if(!r.method_23665()||!bot.method_6115()){say("物品无法使用，可能已吃饱。");return;}
        using=true;active=this;limit=order.op==Op.HOLD?order.seconds*20:Math.min(100,hand.method_7935()+3);
    }
    private void tick(){
        ticks++;
        var p=server.method_3760().method_14602(owner);
        if(p==null||p.method_51469()!=world||bot.method_51469()!=world||server.method_3760().method_14566(Body.NAME)!=bot||
                !Body.mine(bot,owner)||!bot.method_5805()||bot.method_6032()<hp||bot.method_5809()||p.method_5858(bot)>32*32||TreeJob.busy(server)){
            finish("动作条件发生变化，已停止。");return;
        }
        if(using){
            if(!bot.method_6115()||ticks>=limit)finish(order.op==Op.EAT?(bot.method_6047().method_7947()<initialCount?"已进食。":"进食结束。"):"物品使用结束。");
            return;
        }
        if(mining){
            var now=world.method_8320(block);
            if(now.method_26215()){mining=false;finish("已挖掉目标方块。");return;}
            if(state!=now||hand!=bot.method_6047()||aim(block)==null||!stable()){finish("挖掘条件变化，已取消。");return;}
            if(ticks>=limit){
                mine(class_2846.class_2847.field_12973);
                if(world.method_8320(block).method_26215()){mining=false;finish("已挖掉目标方块。");}
                else finish("未能破坏方块。");
            }else if(ticks%4==0)bot.method_6104(class_1268.field_5808);
            return;
        }
        if(!moving)return;
        if(ticks>limit||!walking()){finish("移动超时或脚下不再安全，已停止。");return;}
        var here=bot.method_19538();
        boolean follow=order.op==Op.FOLLOW,approach=follow||order.op==Op.COME;
        if(approach)goal=p.method_19538();
        double distance=flat(here,goal);
        if(approach&&(distance>12||Math.abs(goal.field_1351-here.field_1351)>.15||flat(here,origin)>24)){finish("超出同层安全跟随范围。");return;}
        if(distance<(approach?1.85:.20)){
            pack.stopMovement();
            if(!follow){finish("已到达。");return;}
            stalled=0;last=here;return;
        }
        if(flat(last,here)<.005)stalled++;else stalled=0;
        last=here;
        boolean sprint=order.op==Op.RUN&&distance>1.7;
        if(stalled>25||!path(here,goal,approach?0:sprint?.45:.10)){finish("前方有障碍或缺少落脚点，已停止。");return;}
        float yaw=(float)Math.toDegrees(Math.atan2(-(goal.field_1352-here.field_1352),goal.field_1350-here.field_1350));
        pack.look(yaw,0).setSprinting(sprint).setSneaking(!sprint&&distance<.75).setForward(1f);
    }
    private void finish(String message){
        if(active==this)active=null;
        if(server.method_3760().method_14566(Body.NAME)==bot && Body.mine(bot,owner)){
            if(moving)pack.stopMovement().setSneaking(crouch);
            if(mining&&bot.method_51469()==world)mine(class_2846.class_2847.field_12971);
            if(using&&bot.method_6115())bot.method_6021();
        }
        if(message!=null)say(message);
    }
}

