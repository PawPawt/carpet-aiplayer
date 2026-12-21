package paipai;

import carpet.fakes.ServerPlayerInterface;
import carpet.helpers.EntityPlayerActionPack;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.*;
import net.minecraft.server.MinecraftServer;

import java.util.*;

/** One explicitly targeted sapling. State and all gameplay interactions live on the integrated server thread. */
final class TreeJob {
    private enum Stage { WAIT, AIM, CUT, STEP, PICKUP, UP, DOWN, REPLANT }
    private static final Set<String> SPECIES = Set.of("oak","spruce","birch","jungle","acacia","cherry","dark_oak");
    private static final Set<String> LARGE = Set.of("dark_oak_sapling","spruce_sapling","jungle_sapling");
    private static final Set<String> ROOTS = Set.of("mangrove_roots","muddy_mangrove_roots");
    private static final int RADIUS=10, HEIGHT=43;
    private static String woodFor(String seed){
        if(seed.endsWith("_sapling") && SPECIES.contains(seed.substring(0,seed.length()-8)))
            return seed.substring(0,seed.length()-8)+"_log";
        return switch(seed) {
            case "mangrove_propagule" -> "mangrove_log";
            case "azalea","flowering_azalea" -> "oak_log";
            case "crimson_fungus" -> "crimson_stem";
            case "warped_fungus" -> "warped_stem";
            case "bamboo_sapling","bamboo" -> "bamboo";
            default -> "";
        };
    }
    private static final int WAIT_TICKS=30*60*20, PICKUP_TICKS=20*20;
    private static TreeJob active;
    private final MinecraftServer server;
    private final class_3218 world;
    private final UUID owner;
    private final class_3222 bot;
    private final EntityPlayerActionPack pack;
    private final class_2338 root;
    private final class_243 center;
    private final String sapling,log;
    private final Set<class_2338> oldWood=new HashSet<>();
    private final Set<class_2338> planted=new HashSet<>();
    private final Set<class_2338> freshLeaves=new HashSet<>();
    private final boolean bamboo, mangrove, fungus;
    private int cutLogs;
    private boolean trimming;
    private class_2680 trimState;
    private final Map<class_2338,class_2680> tree=new LinkedHashMap<>();
    private final Set<class_2338> skipped=new HashSet<>();
    private class_2338 target;
    private int workTicks;
    private final Set<UUID> oldDrops=new HashSet<>();
    private final float startHealth;
    private Stage stage=Stage.WAIT;
    private int ticks,phase,cutTime,initialLogs,initialOther;
    private boolean chopping;
    private class_2350 face=class_2350.field_11036;

    // One fresh TreeJob per harvest. Only the orchard plan and its totals survive a cycle.
    private static final class Orchard {
        final int cycles;
        final boolean bone;
        final Toolkit kit;
        int done,wood,meal;
        Orchard(int cycles,boolean bone,Toolkit kit){this.cycles=cycles;this.bone=bone;this.kit=kit;}
        String tally(){return "树场已完成 "+done+"/"+cycles+" 轮，捡到木材或竹子 "+wood+" 个，消耗骨粉 "+meal+" 份。";}
    }
    private Orchard orchard;
    private int feedCount;
    private boolean feedStopped,waitingForSeeds;
    private final Set<class_2338> replanted=new HashSet<>();

    private TreeJob(MinecraftServer s,UUID player,class_3222 fake,class_2338 target,String seed) {
        server=s;owner=player;bot=fake;world=bot.method_51469();root=target;
        pack=((ServerPlayerInterface)fake).getActionPack();
        sapling=seed;log=woodFor(seed);
        bamboo=log.equals("bamboo");mangrove=log.equals("mangrove_log");fungus=log.endsWith("_stem");
        center=class_243.method_24953(root);startHealth=fake.method_6032();
    }
    static boolean busy(MinecraftServer s){return active!=null && active.server==s;}
    static void init(){
        ServerTickEvents.END_SERVER_TICK.register(s->{
            if(active!=null && active.server==s){
                var task=active;
                try{task.tick();}catch(RuntimeException ex){
                    task.finish("伐木任务异常，已停止。");
                }
            }
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(s->{
            if(active!=null && active.server==s)active.finish(null);
        });
    }
    static void request(class_310 mc,String action){
        request(mc,action,0,false);
    }
    static void orchard(class_310 mc,int cycles,boolean boneMeal){
        request(mc,"orchard",cycles,boneMeal);
    }
    private static void request(class_310 mc,String action,int cycles,boolean boneMeal){
        var server=mc.method_1576();
        if(server==null||mc.field_1724==null)return;
        UUID id=mc.field_1724.method_5667();
        class_2338 target=mc.field_1765 instanceof class_3965 hit && hit.method_17783()==class_239.class_240.field_1332
                ? hit.method_17777().method_10062() : null;
        server.execute(()->{
            var p=server.method_3760().method_14602(id);
            if(p==null || !server.method_19466(p.method_7334())) return;
            if(action.equals("status")){
                if(active!=null&&active.owner.equals(id))Body.say(server,"伐木任务"+active.progress()+"，/ai stop 可取消。");
                return;
            }
            if(action.equals("stop")){
                if(active!=null && active.owner.equals(id)) active.finish("已取消伐木任务。");
                return;
            }
            boolean repeat=action.equals("orchard");
            if(!repeat&&!action.equals("tree"))return;
            if(repeat&&(cycles<1||cycles>64)){Body.say(server,"树场轮数须为 1～64。");return;}
            if(Controls.busy(server)||Jobs.busy(server)){Body.say(server,"请先用 /ai stop 停止上一个动作。");return;}
            if(active!=null){Body.say(server,"已有一棵树正在处理。请先 /ai stop。");return;}
            var bot=server.method_3760().method_14566(Body.NAME);
            if(!Body.mine(bot,id)||bot.method_51469()!=p.method_51469()){
                Body.say(server,"请先在当前维度用 /ai spawn 召唤专属假人。");return;
            }
            if(target==null || p.method_33571().method_1025(class_243.method_24953(target))>30.25){
                Body.say(server,"请靠近并用准星对着一棵树苗，再输入 "+(repeat?"/ai orchard "+cycles+(boneMeal?" bone":""):"/ai tree")+"。");return;
            }
            String sap=name(p.method_51469().method_8320(target));
            if(woodFor(sap).isEmpty()){
                Body.say(server,"请对准树苗、红树繁殖体、杜鹃、绯红菌、诡异菌、竹笋或竹子。");return;
            }
            var job=new TreeJob(server,id,bot,target,sap);
            if(repeat)job.orchard=new Orchard(cycles,boneMeal,new Toolkit(bot,target));
            String problem=job.prepare();
            if(problem!=null){Body.say(server,problem);return;}
            active=job;
            job.pack.stopMovement().lookAt(job.center);
            if(repeat)Body.say(server,"已锁定树场，计划 "+cycles+" 轮，"+(job.bamboo?"留底采竹":"采伐后原位补种同种树苗")+
                (boneMeal?"，每轮最多使用 16 份骨粉":"")+"。每轮最多等 30 分钟，/ai stop 可取消。");
            else Body.say(server,"已锁定树苗，等它长大后会砍树并收集周围掉落。最多等待 30 分钟，/ai stop 可取消。");
        });
    }
    private static String name(class_2680 state){
        var id=class_7923.field_41175.method_10221(state.method_26204());
        return id!=null&&id.method_12836().equals("minecraft")?id.method_12832():"";
    }
    private boolean loaded(){
        for(int dx:new int[]{-RADIUS-1,0,RADIUS+1})for(int dz:new int[]{-RADIUS-1,0,RADIUS+1})
            if(!world.method_22340(root.method_10069(dx,0,dz)))return false;
        return true;
    }
    private String prepare(){
        if(!loaded())return "树苗周围区块尚未加载，暂不采伐。";
        if(bot.field_13974.method_14257()!=class_1934.field_9215)return "请让假人使用生存模式。";
        if(!bamboo && orchard==null && !hasAxe())return "请先把有耐久的斧头放进假人主手，再对准树苗。";
        if(bot.method_31548().method_7376()<0)return "请先给假人腾出一个背包空位。";
        double d=flat(bot.method_19538(),center);
        if(d<1.2 || d>3.5 || !grounded() || !safeFloor(bot.method_24515()))
            return "请让假人站在距树苗 1.2～3.5 格的同层安全平地上。";
        planted.add(root);
        if(bamboo){
            String below=name(world.method_8320(root.method_10074()));
            if(below.equals("bamboo")||below.equals("bamboo_sapling"))return "请瞄准最底下的竹笋或竹子，采伐时会保留底节。";
            return null;
        }
        if(mangrove){
            var propagule=world.method_8320(root);
            if(propagule.method_28498(class_2741.field_16561)&&propagule.method_11654(class_2741.field_16561))
                return "请对准种在地面上的红树繁殖体。";
        }
        if(LARGE.contains(sapling)){
            for(int x:new int[]{-1,1})for(int z:new int[]{-1,1}){
                var group=List.of(root,root.method_10069(x,0,0),root.method_10069(0,0,z),root.method_10069(x,0,z));
                if(group.stream().allMatch(n->name(world.method_8320(n)).equals(sapling)))planted.addAll(group);
            }
            if(planted.size()>4)return "树苗连在一起，请选择独立的一组 2×2 树苗。";
            if(sapling.equals("dark_oak_sapling")&&planted.size()!=4)return "深色橡树需要种成 2×2 的四棵树苗。";
        }
        for(var base:planted)for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
            var n=base.method_10069(x,0,z);
            if(!planted.contains(n)&&!woodFor(name(world.method_8320(n))).isEmpty())return "树苗过密，请只保留这一株或单独一组 2×2 树苗。";
        }
        if(orchard!=null){
            if(planted.stream().anyMatch(p->flat(bot.method_19538(),class_243.method_24953(p))<1.0))
                return "请让假人离开树苗所在位置，避免树长大时被困。";
            if(!hasAxe())return "假人背包中没有至少剩 2 点耐久的斧头。";
        }
        // Snapshot only near the intended plant, before any break. Exclude already existing logs/roots/canopy.
        for(int x=-RADIUS;x<=RADIUS;x++)for(int z=-RADIUS;z<=RADIUS;z++)for(int y=-1;y<=HEIGHT;y++){
            var pos=root.method_10069(x,y,z);
            var st=world.method_8320(pos);
            if(st.method_26215())continue;
            if(isWood(st)||isCanopy(st))oldWood.add(pos);
        }
        return null;
    }
    private String progress(){
        return (orchard==null?"":"第 "+(orchard.done+1)+"/"+orchard.cycles+" 轮，")+switch(stage){
            case WAIT -> "正在等树长大";
            case AIM,CUT,STEP -> "正在伐木";
            case PICKUP -> "正在收集掉落物";
            case UP -> "正在跳起垫高";
            case DOWN -> "正在回收垫块下撤";
            case REPLANT -> "正在回到树场并补种";
        };
    }
    private static boolean usableAxe(class_1799 stack){
        return stack.method_31573(class_3489.field_42612) && (!stack.method_7963() || stack.method_7936()-stack.method_7919()>=2);
    }
    private boolean hasAxe(){
        if(usableAxe(bot.method_6047()))return true;
        return orchard!=null&&!bamboo&&orchard.kit.select(orchard.kit.slot(TreeJob::usableAxe))&&usableAxe(bot.method_6047());
    }
    private void preferWholeTreeAxe(){
        // FallingTree can apply wear for several logs in one interaction. Prefer a spare with room for all of them.
        if(orchard==null||bamboo||!net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("fallingtree"))return;
        var hand=bot.method_6047();
        if(!hand.method_7963()||hand.method_7936()-hand.method_7919()>tree.size())return;
        int spare=orchard.kit.slot(s->usableAxe(s)&&(!s.method_7963()||s.method_7936()-s.method_7919()>tree.size()));
        if(spare>=0)orchard.kit.select(spare);
    }
    // Aim at the actual plant shape, or at the upper face of the soil under an empty planting cell.
    private class_243 usePoint(class_2338 at,boolean plant){
        return plant?class_243.method_24955(at).method_1031(0,-.005,0):plantPoint(at);
    }
    private boolean hits(class_239 ray,class_2338 at,boolean plant){
        return ray instanceof class_3965 hit && ray.method_17783()==class_239.class_240.field_1332
                && hit.method_17777().equals(plant?at.method_10074():at) && (!plant||hit.method_17780()==class_2350.field_11036);
    }
    private boolean visible(class_243 eye,class_2338 at,boolean plant){
        var point=usePoint(at,plant);
        if(eye.method_1025(point)>20.25)return false;
        return hits(world.method_17742(new class_3959(eye,point,class_3959.class_3960.field_17559,class_3959.class_242.field_1348,bot)),at,plant);
    }
    // Leave the working axe in its hotbar slot while handling seeds, meal or scaffold material.
    private boolean selectSupply(String item){
        int slot=orchard.kit.slot(s->Toolkit.key(s).equals(item));
        if(slot>=9&&usableAxe(bot.method_6047())){
            var inv=bot.method_31548();
            int spare=inv.method_7376();
            pack.setSlot((spare>=0&&spare<9?spare:(inv.field_7545+1)%9)+1);
        }
        return orchard.kit.select(slot);
    }
    private boolean useItem(String item,class_2338 at,boolean plant){
        if(!world.method_8505(bot,at)||!world.method_8505(bot,at.method_10074())||!selectSupply(item)
                ||!item.equals(Toolkit.key(bot.method_6047())))return false;
        pack.lookAt(usePoint(at,plant));
        var ray=bot.method_5745(4.5,1f,false);
        if(!hits(ray,at,plant))return false;
        int before=bot.method_6047().method_7947();
        var result=bot.field_13974.method_14262(bot,world,bot.method_6047(),class_1268.field_5808,(class_3965)ray);
        if(!result.method_23665()||bot.method_6047().method_7947()!=before-1)return false;
        bot.method_6104(class_1268.field_5808);
        return true;
    }
    private void fertilize(){
        if(orchard==null||!orchard.bone||feedStopped||phase%10!=4)return;
        if(!bamboo&&planted.stream().anyMatch(at->!sapling.equals(name(world.method_8320(at))))){
            finish("树苗组已改变，停止施肥。");return;
        }
        var at=planted.stream().filter(p->visible(bot.method_33571(),p,false))
                .min(Comparator.comparingDouble(p->bot.method_5707(class_243.method_24953(p)))).orElse(null);
        String reason=feedCount>=16?"本轮已用 16 份骨粉":orchard.kit.count("bone_meal")==0?"骨粉已用完":
                at==null?"树苗被遮挡":!useItem("bone_meal",at,false)?"无法继续施肥":null;
        if(reason==null){feedCount++;orchard.meal++;return;}
        feedStopped=true;
        Body.say(server,reason+"，暂停施肥，继续等候生长。");
    }
    private boolean plantingSpot(class_243 feet){
        double d=flat(feet,center);
        if(d<1.25||d>3.4)return false;
        var eye=feet.method_1031(0,bot.method_33571().field_1351-bot.method_23318(),0);
        for(var at:planted){
            if(flat(feet,class_243.method_24953(at))<1.1)return false;
            if(!replanted.contains(at)&&!visible(eye,at,!bamboo))return false;
        }
        return true;
    }
    private class_243 returnPath(){
        var goals=new HashSet<class_2338>();
        for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++){
            var p=root.method_10069(x,0,z);
            if(walkable(p)&&plantingSpot(class_243.method_24955(p)))goals.add(p);
        }
        var start=bot.method_24515();
        var mid=class_243.method_24955(start);
        if(goals.contains(start)&&flat(bot.method_19538(),mid)>.05&&pathClear(bot.method_19538(),mid))return mid;
        return pathTo(goals);
    }
    private void replant(){
        if(phase>500){finish("回到树场或补种超时，请检查树苗附近的地面和遮挡。");return;}
        if(bamboo){
            if(!name(world.method_8320(root)).equals("bamboo")){finish("竹子底节已被移除，停止循环。");return;}
            if(orchard.done+1==orchard.cycles){completeCycle();return;}
        }else{
            for(var at:planted){
                var st=world.method_8320(at);
                if(name(st).equals(sapling)){replanted.add(at);continue;}
                if(replanted.contains(at)||!st.method_26215()){
                    finish("原种植位置已被占用或改变，已补种 "+replanted.size()+"/"+planted.size()+" 株。");return;
                }
            }
            if(replanted.size()==planted.size()){completeCycle();return;}
            int missing=planted.size()-replanted.size()-orchard.kit.count(sapling);
            if(missing>0){finish("同种树苗不足，还需要 "+missing+" 株"+Toolkit.label(sapling)+" 才能完成补种。");return;}
        }
        var here=bot.method_19538();
        if(!plantingSpot(here)){
            if(waypoint==null||flat(here,waypoint)<.12||!pathClear(here,waypoint))waypoint=returnPath();
            if(waypoint==null){finish("找不到能安全返回并看清种植位置的路线。");return;}
            pack.setSneaking(true).lookAt(waypoint).setForward(1f);return;
        }
        pack.stopMovement().setSneaking(true);
        waypoint=null;
        if(phase%6!=0)return;
        if(bamboo){completeCycle();return;}
        // Far cells first, so the nearest sapling cannot hide the soil farther away.
        var at=planted.stream().filter(p->!replanted.contains(p))
                .max(Comparator.comparingDouble(p->bot.method_5707(class_243.method_24953(p)))).orElseThrow();
        if(!useItem(sapling,at,true)||!name(world.method_8320(at)).equals(sapling)){
            finish("补种未成功，请检查土壤、空间和使用权限。已补种 "+replanted.size()+"/"+planted.size()+" 株。");return;
        }
        replanted.add(at);
        if(replanted.size()==planted.size())completeCycle();
    }
    private void completeCycle(){
        pack.stopMovement();
        orchard.done++;
        if(orchard.done>=orchard.cycles){finish(bamboo?"采竹结束，已保留底节。":"采伐结束，原位补种了 "+planted.size()+" 株同种树苗。");return;}
        String seed=name(world.method_8320(root));
        if(!(bamboo?seed.equals("bamboo"):seed.equals(sapling))){finish("种植位置已改变，停止循环。");return;}
        var next=new TreeJob(server,owner,bot,root,seed);
        next.orchard=orchard;
        String problem=next.prepare();
        if(problem!=null){finish(problem);return;}
        if(!next.planted.equals(planted)){finish("树苗组范围已改变，停止循环。");return;}
        // Leaves still decaying from our own tree may be replaced by the new canopy or trunk.
        // All pre-existing wood, persistent leaves and unrelated canopy remain protected.
        next.oldWood.removeIf(p->freshLeaves.contains(p)&&next.isCanopy(world.method_8320(p)));
        active=next;
        pack.lookAt(center);
        Body.say(server,(bamboo?"已保留竹子底节":"已补种 "+planted.size()+" 株同种树苗")+"，开始第 "+(orchard.done+1)+"/"+orchard.cycles+" 轮。");
    }
    private boolean grounded(){
        return bot.method_24828() && !bot.method_5765() && !bot.method_5799() && !bot.method_5809()
                && Math.abs(bot.method_23318()-root.method_10264()-tower.size())<0.1;
    }
    private boolean safeFloor(class_2338 feet){
        var below=feet.method_10074();
        var floor=world.method_8320(below);
        String id=name(floor);
        return !id.isEmpty() && !Set.of("sand","red_sand","gravel","scaffolding","tnt","suspicious_sand","suspicious_gravel","honey_block").contains(id) && !id.endsWith("_concrete_powder") && !id.endsWith("_trapdoor") && !id.contains("ice") && !id.contains("magma") && !id.contains("campfire")
                && !id.contains("cactus") && !id.contains("slime") && !id.contains("powder_snow")
                && floor.method_26227().method_15769() && floor.method_26206(world,below,class_2350.field_11036);
    }
    private static double flat(class_243 a,class_243 b){
        return Math.hypot(a.field_1352-b.field_1352,a.field_1350-b.field_1350);
    }
    private void tick(){
        ticks++;phase++;
        var p=server.method_3760().method_14602(owner);
        if(p==null || p.method_51469()!=world || p.method_5707(center)>64*64 ||
                server.method_3760().method_14566(Body.NAME)!=bot || !Body.mine(bot,owner) ||
                !bot.method_5805() || bot.method_51469()!=world || bot.field_13974.method_14257()!=class_1934.field_9215){
            finish("玩家或假人离开了作业区，伐木已停止。");return;
        }
        if(stage==Stage.UP || stage==Stage.DOWN){climbTick();return;}
        if(!loaded() || !grounded() || bot.method_6032()<startHealth || !safeFloor(bot.method_24515()) ||
                flat(bot.method_19538(),center)>(stage==Stage.PICKUP||stage==Stage.REPLANT||recovering?10.5:4.25)) {
            finish("假人离开安全平地或受伤，任务已停止。");return;
        }
        if(stage==Stage.PICKUP){pickup();return;}
        if(stage==Stage.REPLANT){replant();return;}
        var state=world.method_8320(target==null?root:target);
        String now=name(state);
        if(stage==Stage.WAIT){
            if(ticks>WAIT_TICKS){finish("树苗还没长大，等待已超时。");return;}
            if(bamboo){
                if(!now.equals("bamboo") && !now.equals("bamboo_sapling")){finish("目标竹子已被移除。");return;}
                if(!now.equals("bamboo")||!name(world.method_8320(root.method_10084())).equals("bamboo")
                        ||!name(world.method_8320(root.method_10086(2))).equals("bamboo")){fertilize();return;}
            }else if(now.equals(sapling)){fertilize();return;}
            if(!naturalTree()){
                finish("树苗被替换或树干与其他木料相连，已停止以保护建筑。");return;
            }
            if(!bamboo && !hasAxe()){finish(orchard==null?"树已长大，假人主手没有可用的斧头。":"树已长大，假人背包里缺少可用的斧头。");return;}
            preferWholeTreeAxe();
            if(bamboo&&orchard!=null&&bot.method_6047().method_7963())orchard.kit.select(bot.method_31548().method_7376());
            initialLogs=count(true);initialOther=count(false);
            for(var e:drops())oldDrops.add(e.method_5667());
            pack.stopMovement().setSneaking(true);
            target=availableTarget();
            if(target==null){nextLog(true);return;}
            pack.lookAt(aimPoint(target));
            stage=Stage.AIM;phase=0;
            Body.say(server,bamboo?"竹子已长高，正在留底采收。":"树长大了，正在挥斧伐木。");return;
        }
        if(++workTicks>4300){Body.say(server,"采伐时间已到，准备下撤。");startPickup();return;}
        if(stage==Stage.STEP){
            var here=bot.method_19538();
            if(flat(here,center)<.45 || phase>65 || !pathClear(here,center)){
                pack.stopMovement().setSneaking(true);
                nextLog(false);
            }else pack.setSneaking(true).lookAt(center).setForward(1f);
            return;
        }
        if(trimming ? (state.method_26204()!=trimState.method_26204() || !isCanopy(state)) : state!=tree.get(target)){
            if(trimming && state.method_26215()){afterCut();return;}
            if(!chopping || !state.method_26215()){finish("目标木块已被替换，停止挖掘。");return;}
            afterCut();return;
        }
        if(!bamboo && !hasAxe()){
            if(orchard!=null&&!tower.isEmpty()){
                if(chopping){action(class_2846.class_2847.field_12971);chopping=false;}
                Body.say(server,"没有足够耐久的备用斧头，准备下撤。");startPickup();return;
            }
            finish(orchard==null?"斧头已更换或耐久不足，已停止。":"背包里没有足够耐久的备用斧头，已停止。");return;
        }
        pack.setSneaking(true).lookAt(aimPoint(target));
        if(stage==Stage.AIM && phase<3)return;
        var ray=bot.method_5745(4.5,1.0f,false);
        if(!(ray instanceof class_3965 hit) || ray.method_17783()!=class_239.class_240.field_1332 || !target.equals(hit.method_17777())){
            if(chopping){finish("假人看不到目标树干，请保持中间无遮挡。");return;}
            skipped.add(target);trimming=false;nextLog(false);return;
        }
        face=hit.method_17780();
        if(stage==Stage.AIM){
            float delta=state.method_26165(bot,world,target);
            if(delta<=0 || !unchanged()){finish("树木不满足安全采伐条件。");return;}
            cutTime=Math.max(1,(int)Math.ceil(1.0/delta)+1);
            if(cutTime>180){finish("当前无法正常伐木，已停止。");return;}
            stage=Stage.CUT;phase=0;chopping=true;
            action(class_2846.class_2847.field_12968);
            bot.method_6104(class_1268.field_5808);
        }else if(phase>=cutTime){
            if(!unchanged()){finish("树干周围发生变化，已停止。");return;}
            action(class_2846.class_2847.field_12973);
            if(world.method_8320(target).method_26215()){
                afterCut();
            }else finish("服务器没有允许砍下这棵树，任务已停止。");
        }else if(phase%4==0)bot.method_6104(class_1268.field_5808);
    }
    private void afterCut(){
        chopping=false;
        if(trimming){freshLeaves.remove(target);trimming=false;}
        else if(tree.remove(target)!=null && nameOfWood(target))cutLogs++;
        skipped.clear();
        nextLog(true);
    }
    private boolean nameOfWood(class_2338 at){return !mangrove || mainLogs.contains(at);}
    private final Set<class_2338> mainLogs=new HashSet<>();
    Set<class_2338> getRemaining(){
        Set<class_2338> left=new LinkedHashSet<>(tree.keySet());left.retainAll(mainLogs);return left;
    }
    private class_243 aimPoint(class_2338 at){
        if(!bamboo)return class_243.method_24953(at);
        return plantPoint(at);
    }
    private class_243 plantPoint(class_2338 at){
        var shape=world.method_8320(at).method_26218(world,at);
        return shape.method_1110()?class_243.method_24953(at):shape.method_1107().method_1005().method_1031(at.method_10263(),at.method_10264(),at.method_10260());
    }
    private class_2338 firstHit(class_2338 at){
        class_243 eye=bot.method_33571(),point=aimPoint(at);
        if(eye.method_1025(point)>30.25)return null;
        var ray=world.method_17742(new class_3959(eye,point,class_3959.class_3960.field_17559,class_3959.class_242.field_1348,bot));
        return ray.method_17783()==class_239.class_240.field_1332 && ray.method_17784().method_1025(eye)<=20.25?ray.method_17777():null;
    }
    // Only a matching, newly-grown canopy obstruction directly in front of a recorded trunk may be trimmed.
    private class_2338 availableTarget(){
        trimming=false;
        class_2338 obstacle=null;
        var candidates=getRemaining().stream().sorted(Comparator.comparingInt(class_2338::method_10264)
                .thenComparingDouble(pos->bot.method_5707(class_243.method_24953(pos)))).toList();
        for(var at:candidates){
            if(skipped.contains(at))continue;
            var hit=firstHit(at);
            if(hit==null||skipped.contains(hit))continue;
            if(tree.containsKey(hit)&&mainLogs.contains(hit))return hit;
            if(obstacle==null&&(tree.containsKey(hit) || (freshLeaves.contains(hit)&&isCanopy(world.method_8320(hit)))))obstacle=hit;
        }
        if(obstacle==null && mangrove){
            obstacle=tree.keySet().stream().filter(t->!skipped.contains(t)&&t.equals(firstHit(t)))
                .min(Comparator.comparingDouble(n->bot.method_5707(class_243.method_24953(n)))).orElse(null);
        }
        if(obstacle!=null&&!tree.containsKey(obstacle)){
            trimming=true;trimState=world.method_8320(obstacle);
        }
        return obstacle;
    }
    private void nextLog(boolean allowStep){
        for(var iterator=tree.keySet().iterator();iterator.hasNext();){
            var n=iterator.next();
            if(world.method_8320(n).method_26215()){iterator.remove();if(mainLogs.contains(n))cutLogs++;}
        }
        if(getRemaining().isEmpty()){
            if(recovering && freeCanopy())return;
            startPickup();return;
        }
        if(!unchanged()){finish("树干周围发生变化，已停止。");return;}
        phase=0;
        var here=bot.method_19538();
        if(allowStep && tower.isEmpty() && !bamboo && flat(here,center)>.6 && pathClear(here,center)){
            stage=Stage.STEP;return;
        }
        target=availableTarget();
        if(target==null){if(!tryPillar())startPickup();return;}
        stage=Stage.AIM;
        pack.setForward(0).setSneaking(true).lookAt(aimPoint(target));
    }
    private boolean unchanged(){
        if(bamboo)return name(world.method_8320(root)).equals("bamboo");
        for(var entry:tree.entrySet()){
            var at=entry.getKey();
            if(world.method_8320(at)!=entry.getValue())return false;
            for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)for(int y=-1;y<=1;y++){
                var n=at.method_10069(x,y,z);
                if(!tree.containsKey(n)&&isWood(world.method_8320(n))){
                    if(mangrove&&n.method_10264()<root.method_10264()&&ROOTS.contains(name(world.method_8320(n)))&&!oldWood.contains(n))continue;
                    return false;
                }
            }
        }
        return true;
    }
    private void action(class_2846.class_2847 type){
        bot.field_13974.method_14263(target,type,face,world.method_31600(),-1);
    }
    private boolean isWood(class_2680 block){
        return block.method_26164(class_3481.field_15475)||(mangrove&&ROOTS.contains(name(block)));
    }
    private boolean isCanopy(class_2680 b){
        if(fungus)return name(b).equals(log.equals("crimson_stem")?"nether_wart_block":"warped_wart_block");
        if(!b.method_26164(class_3481.field_15503)||!b.method_28498(class_2741.field_12514)||b.method_11654(class_2741.field_12514))return false;
        if(sapling.endsWith("azalea"))return name(b).endsWith("azalea_leaves");
        return name(b).equals(log.substring(0,log.length()-4)+"_leaves");
    }
    private boolean naturalTree(){
        if(bamboo){
            var segment=root.method_10084();
            tree.put(segment,world.method_8320(segment));mainLogs.add(segment);
            return true;
        }
        class_2338 first=root;
        if(!name(world.method_8320(first)).equals(log)){
            if(!mangrove&&!sapling.endsWith("azalea"))return false;
            first=null;
            for(int y=0;y<=13&&first==null;y++)for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
                var at=root.method_10069(x,y,z);
                if(!oldWood.contains(at)&&name(world.method_8320(at)).equals(log))first=at;
            }
            if(first==null)return false;
        }
        Set<class_2338> visited=new HashSet<>();
        ArrayDeque<class_2338> queue=new ArrayDeque<>();
        queue.add(first);visited.add(first);
        while(!queue.isEmpty()){
            var at=queue.remove();
            int height=at.method_10264()-root.method_10264();
            if(height<0||height>=HEIGHT||Math.abs(at.method_10263()-root.method_10263())>=RADIUS||
                    Math.abs(at.method_10260()-root.method_10260())>=RADIUS || oldWood.contains(at) || tree.size()>=384)return false;
            var state=world.method_8320(at);String id=name(state);
            if(id.equals(log)){
                if(height==0&&!planted.contains(at)&&!fungus&&!mangrove)return false;
                mainLogs.add(at);
            }else if(!mangrove||!ROOTS.contains(id))return false;
            tree.put(at,state);
            for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)for(int y=-1;y<=1;y++){
                var n=at.method_10069(x,y,z);
                if(!visited.add(n))continue;
                var b=world.method_8320(n);
                if(isWood(b)){
                    if(n.method_10264()<root.method_10264()&&mangrove&&ROOTS.contains(name(b))&&!oldWood.contains(n))continue;
                    queue.add(n);
                }
                if(!oldWood.contains(n)&&isCanopy(b))freshLeaves.add(n);
            }
        }
        if(mainLogs.size()<3 || freshLeaves.size()<2)return false;
        // Include only newly generated, connected canopy around this tree, never pre-existing foliage.
        queue.addAll(freshLeaves);
        while(!queue.isEmpty()&&freshLeaves.size()<1800){
            var at=queue.remove();
            for(var dir:class_2350.values()){
                var n=at.method_10093(dir);
                if(Math.abs(n.method_10263()-root.method_10263())>RADIUS||Math.abs(n.method_10260()-root.method_10260())>RADIUS
                        ||n.method_10264()<root.method_10264()||n.method_10264()>root.method_10264()+HEIGHT
                        ||freshLeaves.contains(n)||oldWood.contains(n))continue;
                if(isCanopy(world.method_8320(n))){freshLeaves.add(n);queue.add(n);}
            }
        }
        return true;
    }
    // Survival-only jump placing; keep the exact stack slot and coordinates for the return trip.
    private final Deque<class_2338> tower=new ArrayDeque<>();
    private int axeSlot=-1,soilSlot=-1;
    private class_2338 liftAt;
    private boolean placed,descending,settling;
    private int downTime,downWait;
    private boolean isDirt(class_2338 at){return name(world.method_8320(at)).equals("dirt");}
    private boolean tryPillar(){
        if(bamboo || tower.size()>=36||descending||!grounded()||!hasAxe())return false;
        var foot=bot.method_24515();
        boolean high=recovering || getRemaining().stream().anyMatch(t->t.method_10264()>foot.method_10264()+3 &&
               Math.abs(t.method_10263()-foot.method_10263())<=4 && Math.abs(t.method_10260()-foot.method_10260())<=4);
        if(!high) return false;
        if(!tower.isEmpty()&&!tower.peek().equals(foot.method_10074()))return false;
        for(int i=0;i<=3;i++)if(!world.method_8320(foot.method_10086(i)).method_26215()){
            Body.say(server,"头顶没有足够的跳跃空间，不能继续垫高。");return false;
        }
        if(!safeFloor(foot)||!world.method_8320(foot.method_10074()).method_26212(world,foot.method_10074()))return false;
        var inv=bot.method_31548();
        soilSlot=-1;
        for(int i=0;i<9;i++){
            var stack=inv.method_5438(i);
            if(!stack.method_7960()&&class_7923.field_41178.method_10221(stack.method_7909()).toString().equals("minecraft:dirt")){
                soilSlot=i;break;
            }
        }
        if(soilSlot<0&&orchard!=null){
            int original=inv.field_7545;
            if(selectSupply("dirt"))soilSlot=inv.field_7545;
            pack.setSlot(original+1);
        }
        if(soilSlot<0){Body.say(server,"高处还有树干。请在假人快捷栏放普通泥土，供它跳起垫高。");return false;}
        if(tower.isEmpty())Body.say(server,"高处还有树干，我会用快捷栏里的泥土垫高，结束后逐层拆回。");
        axeSlot=inv.field_7545;
        liftAt=foot;placed=false;stage=Stage.UP;phase=0;
        pack.stopMovement().setSneaking(false).look(class_2350.field_11033);
        pack.setSlot(soilSlot+1);
        return true;
    }
    private void climbTick(){
        if(!loaded() || bot.method_6032()<startHealth || bot.method_5765() || bot.method_5799()||bot.method_5809()){
            finish("垫高时环境发生变化，我已停下。");return;
        }
        var foot=bot.method_24515();
        var column=stage==Stage.UP?liftAt:tower.peek();
        if(column==null || column.method_10263()!=foot.method_10263()||column.method_10260()!=foot.method_10260()||phase>130){
            finish("离开垫柱或操作超时，停止施工。");return;
        }
        if(stage==Stage.UP){
            if(phase==3){
                pack.start(EntityPlayerActionPack.ActionType.JUMP,EntityPlayerActionPack.Action.once());
            }
            if(!placed && bot.method_23318()>=liftAt.method_10264()+1.01){
                var ray=bot.method_5745(4.5,1f,false);
                if(!(ray instanceof class_3965 hit)||!hit.method_17777().equals(liftAt.method_10074())||hit.method_17780()!=class_2350.field_11036
                    ||!world.method_8320(liftAt).method_26215() || !safeFloor(liftAt)
                    ||!class_7923.field_41178.method_10221(bot.method_6047().method_7909()).toString().equals("minecraft:dirt")){
                    placed=true;return;
                }
                int before=bot.method_6047().method_7947();
                bot.field_13974.method_14262(bot,world,bot.method_6047(),class_1268.field_5808,hit);
                if(isDirt(liftAt)&&bot.method_6047().method_7947()==before-1){
                    tower.push(liftAt);bot.method_6104(class_1268.field_5808);
                }
                placed=true;
            }
            if(phase>9 && bot.method_24828()){
                pack.setSlot(axeSlot+1);pack.setSneaking(true);
                if(!liftAt.equals(tower.peek())||!grounded()){Body.say(server,"没有成功垫高，准备原路返回。");startPickup();return;}
                skipped.clear();nextLog(false);
            }
            return;
        }
        if(settling){
            if(!bot.method_24828()||++downWait<3)return;
            if(!foot.equals(column)){finish("下撤落点发生变化，停止施工。");return;}
            tower.pop();settling=false;phase=0;
            if(tower.isEmpty()){pack.setSlot(axeSlot+1);Body.say(server,"垫块已拆完，已回到地面。");startPickup();}
            return;
        }
        if(!bot.method_24828()||!column.equals(foot.method_10074())||!safeFloor(column)
            ||(tower.size()>1&&!isDirt(column.method_10074()))||!isDirt(column)){
            finish("垫柱或地面已改变，停止拆除。");return;
        }
        pack.setSneaking(true).look(class_2350.field_11033);
        if(phase<3)return;
        var ray=bot.method_5745(4.5,1f,false);
        if(!(ray instanceof class_3965 hit)||!hit.method_17777().equals(column)){finish("脚下垫块被遮挡，停止拆除。");return;}
        if(phase==3){
            float speed=world.method_8320(column).method_26165(bot,world,column);
            if(speed<=0){finish("无法回收泥土，已停止。");return;}
            downTime=(int)Math.ceil(1/speed)+4;
            bot.field_13974.method_14263(column,class_2846.class_2847.field_12968,class_2350.field_11036,world.method_31600(),-1);
        }else if(phase>=downTime){
            bot.field_13974.method_14263(column,class_2846.class_2847.field_12973,class_2350.field_11036,world.method_31600(),-1);
            if(!world.method_8320(column).method_26215()){finish("垫块未能回收，已停止。");return;}
            settling=true;downWait=0;
        }
        if(phase%4==0)bot.method_6104(class_1268.field_5808);
    }
    private void startPickup(){
        if(!tower.isEmpty()){
            descending=true;settling=false;stage=Stage.DOWN;phase=0;
            pack.stopMovement().setSneaking(true).look(class_2350.field_11033);
            pack.setSlot(soilSlot+1);
            Body.say(server,"正在逐层拆除刚才放的 "+tower.size()+" 块泥土。");return;
        }
        stage=Stage.PICKUP;phase=0;recovering=false;heldUp=null;descending=false;waypoint=null;idleTicks=0;
        pack.stopMovement().setSneaking(true);
        if(cutLogs==0){finish("没有可安全够到的树干，任务已停止。");return;}
        if(!initiatedPickup)Body.say(server,bamboo?"竹子已留底，正在收集附近掉落物。":"正在收集附近的掉落物。");initiatedPickup=true;
    }
    private static boolean extra(class_1799 item){
        String id=class_7923.field_41178.method_10221(item.method_7909()).method_12832();
        return ROOTS.contains(id)||id.endsWith("azalea")||id.equals("crimson_fungus")||id.equals("warped_fungus")||
                item.method_31573(class_3489.field_15528)||item.method_31574(class_1802.field_8600)||item.method_31574(class_1802.field_8279);
    }
    private boolean isLog(class_1799 item){
        return log.equals(class_7923.field_41178.method_10221(item.method_7909()).method_12832());
    }
    private int count(boolean logs){
        int sum=0;
        var inv=bot.method_31548();
        for(int i=0;i<inv.method_5439();i++){
            var item=inv.method_5438(i);
            if(logs?isLog(item):extra(item))sum+=item.method_7947();
        }
        return sum;
    }
    private List<class_1542> drops(){
        return world.method_8390(class_1542.class,new class_238(root).method_1009(10.0,HEIGHT+2.0,10.0),
                item->item.method_5805() && !oldDrops.contains(item.method_5667()) &&
                        (isLog(item.method_6983())||extra(item.method_6983())) && flat(item.method_19538(),center)<=9.5);
    }
    private boolean pathClear(class_243 from,class_243 to){
        double dist=flat(from,to);
        int steps=Math.max(1,(int)Math.ceil(dist*5));
        for(int i=0;i<=steps;i++){
            double t=i/(double)steps;
            double x=from.field_1352+(to.field_1352-from.field_1352)*t;
            double z=from.field_1350+(to.field_1350-from.field_1350)*t;
            for(double dx:new double[]{-.32,.32})for(double dz:new double[]{-.32,.32}){
                var p=class_2338.method_49637(x+dx,root.method_10264(),z+dz);
                if(!safeFloor(p)||!clearFeet(p)||!clearFeet(p.method_10084()))return false;
            }
        }
        return true;
    }
    private class_243 waypoint;
    private int idleTicks;
    private boolean waitingForDrops,recovering,initiatedPickup;
    private int recoveryAttempts,collectAge;
    private UUID heldUp;
    private boolean freeCanopy(){
        if(heldUp==null || !hasAxe() || ++recoveryAttempts>64 || workTicks>4100)return false;
        var entity=world.method_14190(heldUp);
        if(!(entity instanceof class_1542 drop)||!drop.method_5805()||!drop.method_24828()||!isLog(drop.method_6983()))return false;
        var support=drop.method_24515().method_10074();
        if(!freshLeaves.contains(support)||!isCanopy(world.method_8320(support))||flat(drop.method_19538(),bot.method_19538())>2.1)return false;
        var eye=bot.method_33571();
        var ray=world.method_17742(new class_3959(eye,class_243.method_24953(support),class_3959.class_3960.field_17559,class_3959.class_242.field_1348,bot));
        if(ray.method_17783()!=class_239.class_240.field_1332)return false;
        var leaf=ray.method_17777();
        if(!freshLeaves.contains(leaf)||!isCanopy(world.method_8320(leaf))||skipped.contains(leaf))return false;
        if(leaf.equals(firstHit(leaf))){
            target=leaf;trimState=world.method_8320(leaf);trimming=true;phase=0;stage=Stage.AIM;
            pack.stopMovement().setSneaking(true).lookAt(aimPoint(leaf));
            return true;
        }
        return leaf.method_10264()>bot.method_24515().method_10264()+3 && tryPillar();
    }
    private void checkCanopy(List<class_1542> items){
        if(bamboo||!hasAxe()||recoveryAttempts>=64||collectAge>1950||!getRemaining().isEmpty())return;
        for(var item:items){
            if(!item.method_24828()||!isLog(item.method_6983())||item.method_23318()<=root.method_10264()+1.35)continue;
            var below=item.method_24515().method_10074();
            if(!freshLeaves.contains(below)||!isCanopy(world.method_8320(below)))continue;
            var mid=class_243.method_24953(below);
            if(flat(bot.method_19538(),mid)>.58){
                if(pathClear(bot.method_19538(),mid)){waypoint=mid;return;}
                if(flat(bot.method_19538(),mid)>2.0)continue;
            }
            if(phase<10 || phase%10!=1)return;
            recovering=true;heldUp=item.method_5667();skipped.clear();
            if(freeCanopy())return;
            recovering=false;heldUp=null;
        }
    }
    private boolean walkable(class_2338 pos){
        return Math.abs(pos.method_10263()-root.method_10263())<=9 && Math.abs(pos.method_10260()-root.method_10260())<=9 &&
            safeFloor(pos) && clearFeet(pos)&&clearFeet(pos.method_10084());
    }
    private boolean clearFeet(class_2338 p){
        var st=world.method_8320(p);
        return st.method_26215() || Set.of("short_grass","fern","vine","twisting_vines","twisting_vines_plant","weeping_vines","weeping_vines_plant","crimson_roots","warped_roots","nether_sprouts","bamboo","bamboo_sapling","azalea","flowering_azalea").contains(name(st))&&st.method_26220(world,p).method_1110();
    }
    // Breadth-first search over walkable, supported same-level cells. Replan as drops move or merge.
    private class_243 wayTo(List<class_1542> items){
        var here=bot.method_19538();
        Set<class_2338> goals=new HashSet<>();
        for(var item:items){
            var to=item.method_19538();
            if(item.method_6977()||Math.abs(to.field_1351-here.field_1351)>1.35||flat(here,to)<.5)continue;
            if(pathClear(here,to))return to;
            var at=class_2338.method_49637(to.field_1352,root.method_10264(),to.field_1350);
            for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++){
                var n=at.method_10069(i,0,j);
                if(flat(to,class_243.method_24953(n))<=1.05&&walkable(n))goals.add(n);
            }
        }
        return pathTo(goals);
    }
    private class_243 pathTo(Set<class_2338> goals){
        if(goals.isEmpty())return null;
        var here=bot.method_19538();
        var start=bot.method_24515();
        var startMid=class_243.method_24953(start);
        
        var parent=new HashMap<class_2338,class_2338>();
        var q=new ArrayDeque<class_2338>();parent.put(start,start);q.offer(start);
        while(!q.isEmpty()&&parent.size()<=370){
            var n=q.remove();
            if(goals.contains(n)&&!n.equals(start)){
                var original=n;
                var path=new ArrayList<class_2338>();
                while(!n.equals(start)){path.add(n);n=parent.get(n);}
                for(var v:path){var mid=class_243.method_24953(v);if(pathClear(here,mid))return mid;}
                if(flat(here,startMid)>.18 && pathClear(here,startMid))return startMid;
                n=original;
            }
            for(var d:new class_2350[]{class_2350.field_11034,class_2350.field_11039,class_2350.field_11043,class_2350.field_11035}){
                var v=n.method_10093(d);
                if(!parent.containsKey(v)&&walkable(v)){parent.put(v,n);q.offer(v);}
            }
        }
        return null;
    }
    private void pickup(){
        collectAge++;
        if(collectAge>=PICKUP_TICKS && phase%20==0){
            boolean suspended=drops().stream().anyMatch(e->isLog(e.method_6983()) && e.method_23318()>root.method_10264()+1.35);
            if(suspended && !waitingForDrops){
                waitingForDrops=true;
                Body.say(server,"树冠上还有木材，我会在地面等树叶消失，采集总时长最多 2 分钟。");
            }
            if(collectAge<2400 && (suspended || idleTicks<50))return;
            if(orchard!=null&&!bamboo&&collectAge<1600&&getRemaining().isEmpty()&&orchard.kit.count(sapling)<planted.size()
                    &&freshLeaves.stream().anyMatch(p->isCanopy(world.method_8320(p)))){
                if(!waitingForSeeds){waitingForSeeds=true;Body.say(server,"同种树苗还不够补种，我会再等树叶掉落，也可以给我备用树苗。");}
                return;
            }
            int logs=Math.max(0,count(true)-initialLogs),other=Math.max(0,count(false)-initialOther);
            String rest=getRemaining().isEmpty()?"":" 仍有 "+getRemaining().size()+" 段树干超出安全采伐范围。";
            int loose=drops().stream().filter(e->isLog(e.method_6983())).mapToInt(e->e.method_6983().method_7947()).sum();
            if(loose>0)rest+=" 附近仍有 "+loose+" 个木材掉落物没有捡到。";
            String summary="收集结束，假人背包新增 "+logs+" 个"+(bamboo?"竹子":fungus?"菌柄":"原木")+"、"+other+" 个树苗或其他树木掉落物。"+rest;
            if(orchard==null){finish(summary);return;}
            orchard.wood+=logs;
            if(!getRemaining().isEmpty()){finish(summary+" 树干没有采完，停止循环。");return;}
            Body.say(server,summary);
            stage=Stage.REPLANT;phase=0;waypoint=null;pack.stopMovement().setSneaking(true);
            return;
        }
        var here=bot.method_19538();
        if(phase%5==1){
            var items=drops();
            items.sort(Comparator.<class_1542>comparingInt(e->isLog(e.method_6983())?0:1).thenComparingDouble(e->e.method_5858(bot)));
            waypoint=wayTo(items);
            if(waypoint==null){checkCanopy(items);if(stage!=Stage.PICKUP)return;}
        }
        if(waypoint!=null&&flat(here,waypoint)>.2&&pathClear(here,waypoint)){
            pack.lookAt(waypoint).setSneaking(true).setForward(1f);idleTicks=0;
        }else{pack.setForward(0).setStrafing(0).setSneaking(true);idleTicks++;}
    }
    private void finish(String message){
        if(active==this)active=null;
        if(message!=null&&orchard!=null)message+=" "+orchard.tally();
        if(message!=null&&!tower.isEmpty())message+=" 仍有 "+tower.size()+" 块垫柱未拆，请留意假人的高度。";
        if(server.method_3760().method_14566(Body.NAME)==bot){
            pack.stopMovement();
            if((stage==Stage.UP||stage==Stage.DOWN)&&axeSlot>=0)pack.setSlot(axeSlot+1);
            if(!tower.isEmpty())pack.setSneaking(true);
            if(chopping && bot.method_51469()==world)action(class_2846.class_2847.field_12971);
        }
        if(message!=null)Body.say(server,message);
    }
}

