package paipai;

import carpet.fakes.ServerPlayerInterface;
import carpet.helpers.EntityPlayerActionPack;
import net.minecraft.*;
import paipai.mixins.BoatAccess;

import java.util.*;

/** Explicit coordinate jobs. A job never places a vehicle, creates a stack,
 * sets a position/velocity, or removes flight equipment during a glide. */
final class RouteWork {
    private static final Set<String> MATERIALS=Set.of("cobblestone","cobbled_deepslate","dirt","stone",
            "netherrack","andesite","diorite","granite","blackstone","deepslate","end_stone");
    private static final Set<String> NATURAL=Set.of("stone","granite","andesite","diorite","deepslate","tuff",
            "calcite","dirt","coarse_dirt","grass_block","clay","netherrack","basalt","blackstone",
            "soul_soil","end_stone","terracotta","sandstone","red_sandstone","dripstone_block");
    private static final Set<String> DANGER=Set.of("magma_block","campfire","soul_campfire","tnt",
            "sand","red_sand","suspicious_sand","suspicious_gravel","gravel","slime_block","honey_block",
            "powder_snow","ice","blue_ice","packed_ice","frosted_ice","cactus","scaffolding");
    private final class_3222 bot;
    private final class_3218 world;
    private final EntityPlayerActionPack pack;
    private final class_1661 inventory;
    private final class_2338 target,origin;
    private final String op;
    private final boolean sneak;
    private final int slot;
    private final float health;
    private final Navigator nav;
    private class_2338 cursor,digging;
    private FieldWork excavate;
    private class_1297 ride;
    private String message="";
    private int age,stepTicks,blocks,result,lastBoost=-100,rockets,scan;
    private double progress=Double.MAX_VALUE;
    private float boatYaw;
    private boolean stopped,jump,launched,landed,returning,aligned;

    RouteWork(class_3222 bot,String op,class_2338 target){
        this.bot=bot;this.op=op;this.target=target==null?null:target.method_10062();
        world=bot.method_51469();inventory=bot.method_31548();slot=inventory.field_7545;
        health=bot.method_6032();sneak=bot.method_5715();nav=new Navigator(bot);
        pack=((ServerPlayerInterface)bot).getActionPack();
        cursor=origin=bot.method_24515().method_10062();
    }
    String reason(){return message;}
    void stop(){
        if(stopped)return;
        stopped=true;
        if(result==0)result=-1;
        if(excavate!=null)excavate.stop();
        nav.stop();
        if(jump)pack.start(EntityPlayerActionPack.ActionType.JUMP,null);
        if(ride instanceof class_1690 boat && boat.method_31483()==bot){
            boat.method_7535(false,false,false,false);
            boat.method_7538(false,false);
        }
        boolean edge=op.equals("bridge")&&bot.method_51469()==world&&bot.method_24828()&&
                (!floor(bot.method_24515().method_10074())||flat(bot,cursor)>.4);
        pack.stopMovement().setSneaking(!bot.method_5765()&&(sneak||edge));
        if(slot!=inventory.field_7545)pack.setSlot(slot+1);
    }
    private int finish(int code,String text){
        message=text;
        if(blocks!=0)message+=" 本次已"+(op.equals("bridge")?"放置":"挖掘")+blocks+" 格。";
        if(rockets!=0)message+=" 已使用 "+rockets+" 枚烟花。";
        result=code;stop();return code;
    }
    private int fail(String why){return finish(-1,why);}
    private static int x(class_2338 p){return p.method_10263();}
    private static int y(class_2338 p){return p.method_10264();}
    private static int z(class_2338 p){return p.method_10260();}
    private static double flat(class_1297 e,class_2338 p){return Math.hypot(x(p)+.5-e.method_23317(),z(p)+.5-e.method_23321());}
    private static float heading(double dx,double dz){return (float)Math.toDegrees(Math.atan2(-dx,dz));}
    private static float wrap(float a){return (float)Math.IEEEremainder(a,360.0);}
    private static String id(class_2680 s){
        var key=class_7923.field_41175.method_10221(s.method_26204());
        return key.method_12836().equals("minecraft")?key.method_12832():"";
    }
    private boolean loaded(class_2338 p){
        return world.method_24794(p)&&world.method_22340(p)&&world.method_8621().method_11952(p);
    }
    private boolean air(class_2338 p){return loaded(p)&&world.method_8320(p).method_26215();}
    private boolean floor(class_2338 p){
        if(!loaded(p))return false;
        var s=world.method_8320(p);
        String name=id(s);
        return !name.isEmpty()&&!DANGER.contains(name)&&!name.endsWith("_concrete_powder")&&
                !s.method_31709()&&s.method_26227().method_15769()&&s.method_26234(world,p);
    }
    int tick(){
        if(stopped)return result;
        if(target==null||!world.method_24794(target)||!world.method_8621().method_11952(target))
            return fail("目标坐标超出世界边界或高度限制。");
        if(++age>20*60*20)return fail("行程超过 20 分钟，已停止。");
        if(bot.method_51469()!=world||bot.field_13974.method_14257()!=class_1934.field_9215||
                !bot.method_5805()||bot.method_5771()||bot.method_5809()||bot.method_6032()<health||
                bot.method_6113()||bot.field_7512!=bot.field_7498)return fail("假人受伤或当前状态不适合继续。");
        return switch(op){
            case "bridge","tunnel" -> construct();
            case "boat","rail" -> transport();
            case "fly" -> fly();
            default -> fail("未知的行程类型。");
        };
    }

    private boolean safeRocket(class_1799 stack){
        if(!stack.method_31574(class_1802.field_8639))return false;
        var nbt=stack.method_7941("Fireworks");
        return nbt==null||!nbt.method_10545("Explosions")&&Byte.toUnsignedInt(nbt.method_10571("Flight"))<=1;
    }
    private int find(boolean rocket){
        for(int i=0;i<36;i++){
            var stack=inventory.method_5438(i);
            if(stack.method_7960())continue;
            if(rocket){
                if(safeRocket(stack))return i;
            }else if(stack.method_7909() instanceof class_1747 block){
                var key=class_7923.field_41175.method_10221(block.method_7711());
                if(key.method_12836().equals("minecraft")&&
                        (MATERIALS.contains(key.method_12832())||key.method_12832().endsWith("_planks")))return i;
            }
        }
        return -1;
    }
    private boolean equip(int index){
        if(index<0)return false;
        var item=inventory.method_5438(index);
        if(index>=9){
            inventory.method_7365(index);
            inventory.method_5431();bot.field_7498.method_7623();
            pack.setSlot(inventory.field_7545+1);
        }else pack.setSlot(index+1);
        return bot.method_6047()==item;
    }
    private void approach(double px,double pz){
        double dx=px-bot.method_23317(),dz=pz-bot.method_23321();
        pack.look(heading(dx,dz),0).setSneaking(true).setSprinting(false).setStrafing(0)
                .setForward((float)Math.min(1,Math.hypot(dx,dz)*6));
    }
    private int retreat(String why){
        message=why;returning=true;
        pack.stopMovement().setSneaking(true);
        return 0;
    }
    private int construct(){
        boolean bridge=op.equals("bridge");
        if(y(target)!=y(origin))return fail("搭桥和挖隧道需要与起点脚部同一高度的坐标。");
        if(bot.method_5765()||bot.method_5799()||!bot.method_24828()||
                Math.abs(bot.method_23318()-y(cursor))>.03||!floor(cursor.method_10074())||flat(bot,cursor)>1.25)
            return fail("施工位置发生变化或脚下不再安全。");
        if(++stepTicks>500)return fail("本格施工超时，已停下。");
        if(returning){
            if(flat(bot,cursor)<.15)return fail(message);
            approach(x(cursor)+.5,z(cursor)+.5);return 0;
        }
        if(excavate!=null){
            if(!loaded(digging))return fail("隧道前方区块已卸载。");
            int state=excavate.tick();
            if(air(digging)){
                excavate.stop();excavate=null;blocks++;stepTicks=0;
            }else if(state!=0)return fail("未能挖通下一格。"+excavate.reason());
            return 0;
        }
        if(!aligned){
            if(flat(bot,cursor)>.095){approach(x(cursor)+.5,z(cursor)+.5);return 0;}
            aligned=true;
        }
        if(cursor.equals(target))return finish(1,"已沿施工路线到达目标。");
        int dx=x(target)-x(cursor),dz=z(target)-z(cursor);
        var dir=Math.abs(dx)>=Math.abs(dz)?(dx>0?class_2350.field_11034:class_2350.field_11039)
                :(dz>0?class_2350.field_11035:class_2350.field_11043);
        var next=cursor.method_10093(dir);
        var base=next.method_10074();
        if(!loaded(base)||!loaded(next.method_10084()))return retreat("前方区块未加载或位于世界边界外。");
        if(!bridge&&!floor(base))return retreat("隧道前方没有安全地板，不继续开挖。");
        for(var p:List.of(next.method_10084(),next)){
            if(air(p))continue;
            if(bridge)return retreat("桥面上方有障碍物，不自动拆除。");
            var s=world.method_8320(p);String name=id(s);
            if(!NATURAL.contains(name)&&!name.endsWith("_ore"))
                return retreat("遇到非天然岩土、液体或受保护方块，已停止开挖。");
            pack.stopMovement();digging=p;
            excavate=new FieldWork(bot,"dig","*",1,p);
            return 0;
        }
        if(!floor(base)){
            if(!bridge||!air(base)||!world.method_8505(bot,base)||!world.method_8505(bot,cursor.method_10074()))
                return retreat("无法在前方支撑面放置桥块。");
            if(!equip(find(false)))return retreat("缺少圆石、泥土、木板等普通桥材。");
            return place(dir,base);
        }
        if(flat(bot,next)>.115){approach(x(next)+.5,z(next)+.5);return 0;}
        pack.stopMovement().setSneaking(true);
        cursor=next;aligned=false;stepTicks=0;
        return 0;
    }
    private int place(class_2350 dir,class_2338 base){
        int dx=dir.method_10148(),dz=dir.method_10165();
        double cx=x(cursor)+.5,cz=z(cursor)+.5;
        double out=(bot.method_23317()-cx)*dx+(bot.method_23321()-cz)*dz;
        // Vanilla sneak prevents walking off the current block. The eye must
        // actually cross its outer face before a side-face ray can succeed.
        if(out<.59){approach(cx+dx*.66,cz+dz*.66);return 0;}
        pack.stopMovement().setSneaking(true);
        if(out>.79)return retreat("站位过于靠近边缘。");
        var support=cursor.method_10074();
        var aim=new class_243(cx+dx*.499,y(cursor)-.30,cz+dz*.499);
        pack.lookAt(aim);
        var ray=bot.method_5745(4.5,1f,false);
        if(!(ray instanceof class_3965 hit)||ray.method_17783()!=class_239.class_240.field_1332||
                !hit.method_17777().equals(support)||hit.method_17780()!=dir)
            return retreat("未能瞄准桥头侧面，已退回。");
        var stack=bot.method_6047();int count=stack.method_7947();
        var r=bot.field_13974.method_14262(bot,world,stack,class_1268.field_5808,hit);
        if(!r.method_23665()||stack.method_7947()!=count-1||!floor(base))
            return retreat("服务器未允许放置桥块。");
        bot.method_6104(class_1268.field_5808);blocks++;
        return 0;
    }

    private boolean suitable(class_1297 e){
        return op.equals("boat")?e instanceof class_1690:e instanceof class_1695;
    }
    private int transport(){
        boolean boat=op.equals("boat");
        if(ride==null){
            pack.stopMovement();
            if(!bot.method_5765()){
                var candidates=world.method_8390(class_1297.class,bot.method_5829().method_1014(3),
                        e->suitable(e)&&e.method_5805()&&!e.method_5782()&&bot.method_5858(e)<=9&&bot.method_6057(e));
                var nearest=candidates.stream().min(Comparator.comparingDouble(bot::method_5858)).orElse(null);
                if(nearest==null)return fail(boat?"请先把空船停在我三格内的水面上。":"请先把空矿车停在我三格内的铁轨上。");
                pack.lookAt(nearest.method_33571());
                bot.method_7287(nearest,class_1268.field_5808);
            }
            ride=bot.method_5854();
            if(ride==null||!suitable(ride))return fail(boat?"没有登上船。":"没有坐上普通矿车。");
            boatYaw=ride.method_36454();
        }
        if(bot.method_5854()!=ride||!ride.method_5805()||ride.method_31483()!=bot||ride.method_5685().size()!=1)
            return fail("驾驶位置已改变或有其他乘客，已停止操作。");
        double distance=flat(ride,target);
        if(distance<=1.45&&Math.abs(ride.method_23318()-y(target))<1.8)
            return finish(1,boat?"已乘船抵达附近，仍在船上。":"矿车已到达目标附近，仍在车内，车辆可能继续滑行。");
        if(distance<progress-.2){progress=distance;stepTicks=0;}
        else if(++stepTicks>(boat?220:400))return fail(boat?"航线被挡住，已停桨。":"矿车停止前进或铁轨偏离目标，请检查线路和动力。");
        float yaw=heading(x(target)+.5-ride.method_23317(),z(target)+.5-ride.method_23321());
        pack.look(yaw,0).setSneaking(false).setSprinting(false).setStrafing(0);
        if(ride instanceof class_1690 vessel)return paddle(vessel,yaw);
        var p=ride.method_24515();
        if(!loaded(p)||!(world.method_8320(p).method_26164(class_3481.field_15463)||
                world.method_8320(p.method_10074()).method_26164(class_3481.field_15463)))
            return fail("矿车不在铁轨上。");
        // Rails choose direction and supply propulsion. Do not impart artificial velocity.
        pack.setForward(1);
        return 0;
    }
    private int paddle(class_1690 boat,float yaw){
        if(boat.method_5869()||boat.method_5771())return fail("船已没入水下或遇到熔岩。");
        if(!(boat instanceof BoatAccess physics))return fail("当前环境缺少原版划桨接口，已停桨。");
        float turn=wrap(boat.method_36454()-boatYaw);boatYaw=boat.method_36454();
        float angle=wrap(yaw-boatYaw);
        double adjust=angle-turn*3.8;
        double rad=Math.toRadians(boatYaw);
        for(double ahead:new double[]{0,.9}){
            var p=class_2338.method_49637(boat.method_23317()-Math.sin(rad)*ahead,boat.method_23318(),
                    boat.method_23321()+Math.cos(rad)*ahead);
            if(!loaded(p)||!world.method_8320(p).method_26227().method_15767(class_3486.field_15517)||
                    !air(p.method_10084())||!air(p.method_10086(2)))return fail("前方水路不通或水面净空不足，已停桨。");
        }
        boat.method_7535(adjust< -1.5,adjust>1.5,Math.abs(angle)<28,false);
        // Vanilla calls updatePaddles only on the client. Carpet can make
        // the fake passenger's boat authoritative on the server, which
        // already applies buoyancy and movement, but still omits paddling.
        boolean simulated=boat.method_5787();
        if(!simulated)physics.paipai$buoyancy();
        physics.paipai$paddle();
        if(!simulated)boat.method_5784(class_1313.field_6308,boat.method_18798());
        return 0;
    }

    private boolean runway(double dx,double dz,double distance){
        // Rocket duration varies. Check a continuous landing strip, including
        // the glide beyond the requested coordinate and room for braking.
        double ux=dx/distance,uz=dz/distance;
        // Project the actual block centres onto the flight direction. Rounding
        // rotated sample points would leave unchecked holes on diagonal runs.
        for(int i=-27;i<=27;i++)for(int j=-27;j<=27;j++){
            double along=i*ux+j*uz;
            if(along< -12.49||along>26.49||Math.abs(i*uz-j*ux)>2.49)continue;
            var at=target.method_10069(i,0,j);
            if(!floor(at.method_10074()))return false;
            for(int h=0;h<=4;h++)if(!air(at.method_10086(h)))return false;
        }
        return true;
    }
    private int fly(){
        if(bot.method_5765()||bot.method_5799())return fail("请先下车、离开水面再起飞。");
        double dx=x(target)+.5-bot.method_23317(),dz=z(target)+.5-bot.method_23321();
        double dist=Math.hypot(dx,dz);
        if(landed||launched&&bot.method_24828()){
            landed=true;
            int state=nav.tick(target,0);
            if(state<0)return fail("已落地，余下的路无法步行通过。"+nav.reason());
            if(state>0)return finish(1,"已降落并步行到达目标坐标。");
            return 0;
        }
        var wings=bot.method_6118(class_1304.field_6174);
        if(!wings.method_31574(class_1802.field_8833)||!class_1770.method_7804(wings)||
                !launched&&wings.method_7936()-wings.method_7919()<8)
            return fail("请先穿好有足够耐久的鞘翅。");
        float yaw=heading(dx,dz);
        if(!launched){
            if(!jump){
                pack.stopMovement();
                if(!bot.method_24828()||!floor(origin.method_10074())||flat(bot,origin)>.72)
                    return fail("起飞前请先在平地站稳。");
                if(dist<48||dist>256||Math.abs(y(target)-y(origin))>8)
                    return fail("当前飞行需 48 至 256 格的开阔直线航道，起降高度差不超过 8 格。");
                int reserve=(int)Math.ceil(dist/70);
                for(int i=0;i<36&&reserve>0;i++){
                    var stack=inventory.method_5438(i);
                    if(safeRocket(stack))reserve-=stack.method_7947();
                }
                if(reserve>0)return fail("还需要 "+reserve+" 枚无爆炸效果、飞行时间 1 的普通烟花火箭。");
                if(scan==0&&!runway(dx,dz,dist))return fail("落地区需要平整开阔，沿飞行方向在目标前留 12 格、后留 26 格，两侧各留 2 格。");
                // Verify the entire intended corridor in batches before leaving the ground.
                int length=(int)Math.ceil(dist);
                for(int n=0;n<8&&scan<=length;n++,scan++){
                    double t=scan/(double)length;
                    var p=class_2338.method_49637(bot.method_23317()+dx*t,
                            y(origin)+(y(target)-y(origin))*t,bot.method_23321()+dz*t);
                    for(int h=0;h<=15;h++)for(int k=-1;k<=1;k++){
                        int sx=Math.abs(dx)>Math.abs(dz)?0:k;
                        if(!air(p.method_10069(sx,h,sx==0?k:0)))return fail("飞行航道未加载或有障碍，已取消起飞。");
                    }
                }
                if(scan<=length)return 0;
                pack.look(yaw,-20).start(EntityPlayerActionPack.ActionType.JUMP,EntityPlayerActionPack.Action.once());
                jump=true;return 0;
            }
            if(++stepTicks>20)return fail("没能在跳起后展开鞘翅。");
            if(bot.method_24828()||bot.method_18798().field_1351>.06)return 0;
            if(!bot.method_23668())return fail("当前状态无法展开鞘翅。");
            launched=true;stepTicks=0;
        }
        if(!bot.method_6128())return fail("滑翔中断，已停止推进。");
        var speed=bot.method_18798();
        double height=bot.method_23318()-y(target);
        boolean landing=dist<42;
        float pitch=landing?(float)Math.min(30,Math.max(3,Math.toDegrees(Math.atan2(height,Math.max(4,dist)))*1.38))
                :(float)Math.max(-22,Math.min(6,(height-9)*2.4));
        if(height<2.4&&speed.field_1351<-.32)pitch=-8;
        if(dist<3||dx*speed.field_1352+dz*speed.field_1350<0&&dist<14)yaw=bot.method_36454();
        pack.look(yaw,pitch).setForward(0).setStrafing(0);
        if(age-lastBoost>36&&(rockets==0||!landing&&dist>50&&speed.method_37267()<1.05)){
            if(!equip(find(true)))return 0; // Glide to a landing if the last rocket is spent.
            var hand=bot.method_6047();int amount=hand.method_7947();
            var used=bot.field_13974.method_14256(bot,world,hand,class_1268.field_5808);
            lastBoost=age;
            if(used.method_23665()&&hand.method_7947()==amount-1)rockets++;
        }
        return 0;
    }
}
