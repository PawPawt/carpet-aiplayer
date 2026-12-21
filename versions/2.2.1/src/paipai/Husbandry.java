package paipai;

import carpet.fakes.ServerPlayerInterface;
import carpet.helpers.EntityPlayerActionPack;
import net.minecraft.*;

import java.util.*;
import java.lang.reflect.Field;

/** Server-thread companion jobs that interact with living things or a fishing rod. */
final class Husbandry {
    private static final Set<String> LIVESTOCK=Set.of("cow","mooshroom","sheep","goat","pig","chicken","rabbit",
        "horse","donkey","llama","camel","bee","turtle","sniffer","panda","armadillo");
    private static final Set<String> PASSIVE_UNTIL_PROVOKED=Set.of("enderman","zombified_piglin","piglin");
    private static final Set<String> OPS=Set.of("feed","breed","shear","milk","fish","hunt","waitcrop");
    private final class_3222 bot;
    private final class_3218 world;
    private final class_1661 inv;
    private final Navigator nav;
    private final EntityPlayerActionPack pack;
    private final class_2338 origin,focus;
    private final String op,wanted;
    private final int goal,originalSlot;
    private final float hp;
    private final Set<UUID> processed=new HashSet<>(),oldDrops=new HashSet<>();
    private final Map<class_2338,String> crops=new LinkedHashMap<>();
    private class_1309 target;
    private class_1429 parent,mate;
    private class_2338 pickup,water;
    private class_1536 hook;
    private int done,ticks,phase,delay,result,attempts,scan,baseline,swings,lootTicks,slotWait,fishWait;
    private String message="",problem="";
    private boolean stopped,breeding;

    Husbandry(class_3222 bot,String op,String item,int count,class_2338 focus){
        this.bot=bot;this.op=op==null?"":op;
        world=bot.method_51469();inv=bot.method_31548();
        nav=new Navigator(bot);pack=((ServerPlayerInterface)bot).getActionPack();
        goal=Math.max(1,count);originalSlot=inv.field_7545;hp=bot.method_6032();
        origin=bot.method_24515().method_10062();
        this.focus=focus!=null&&bot.method_5707(center(focus))<=24*24?focus.method_10062():null;
        String name=item==null||item.isBlank()?"*":item.strip().toLowerCase(Locale.ROOT).replaceFirst("^minecraft:","");
        wanted=this.op.equals("waitcrop")?FieldWork.cropName(name):name;
    }
    private static class_243 center(class_2338 pos){return class_243.method_24953(pos);}
    private boolean loaded(class_2338 p){
        return world.method_24794(p)&&world.method_22340(p)&&world.method_8621().method_11952(p);
    }
    private String block(class_2338 p){return loaded(p)?FieldWork.block(world.method_8320(p)):"";}
    private static String type(class_1297 e){
        var id=class_7923.field_41177.method_10221(e.method_5864());
        return id==null?"":id.method_12836().equals("minecraft")?id.method_12832():id.toString();
    }
    private int amount(String id){
        int total=0;
        for(int i=0;i<36;i++){
            var stack=inv.method_5438(i);
            if(FieldWork.item(stack).equals(id))total+=stack.method_7947();
        }
        return total;
    }
    private int slot(String id){
        int index=-1,score=-1;
        for(int i=0;i<36;i++){
            var stack=inv.method_5438(i);
            if(!FieldWork.item(stack).equals(id))continue;
            int value=stack.method_7963()?stack.method_7936()-stack.method_7919():1;
            if(stack.method_7963()&&value<2)continue;
            if(id.equals("fishing_rod"))value+=100*(class_1890.method_8215(stack)+class_1890.method_8223(stack));
            if(id.equals("bucket")&&stack.method_7947()==1)value+=2;
            if(value>score){score=value;index=i;}
        }
        return index;
    }
    private boolean select(int index){
        if(index<0||index>=36)return false;
        var expected=inv.method_5438(index);
        if(index>=9){
            inv.method_7365(index);inv.method_5431();bot.field_7498.method_7623();
            pack.setSlot(inv.field_7545+1);
        }else if(index!=inv.field_7545)pack.setSlot(index+1);
        return bot.method_6047()==expected;
    }
    private int food(class_1429 animal,int need){
        int supply=0,found=-1;
        for(int i=0;i<36;i++){
            var stack=inv.method_5438(i);
            if(stack.method_7960()||!animal.method_6481(stack)||stack.method_7963())continue;
            String id=FieldWork.item(stack);
            if(id.isEmpty()||id.equals("enchanted_golden_apple")||id.endsWith("_bucket"))continue;
            if(found<0)found=i;
            supply+=stack.method_7947();
            if(supply>=need)return found;
        }
        return -1;
    }
    private int weapon(class_1309 enemy,boolean allowSweep){
        double best=-1;
        int index=-1;
        for(int i=0;i<36;i++){
            var stack=inv.method_5438(i);
            boolean sword=stack.method_7909() instanceof class_1829;
            boolean axe=stack.method_31573(class_3489.field_42612)&&stack.method_7909() instanceof class_1766;
            if(!(sword&&allowSweep||axe))continue;
            int hp=stack.method_7936()-stack.method_7919();
            if(stack.method_7963()&&hp<(sword?2:3))continue;
            double strength=sword?((class_1829)stack.method_7909()).method_8020():((class_1766)stack.method_7909()).method_26366();
            strength+=class_1890.method_8218(stack,enemy.method_6046())+class_1890.method_8225(class_1893.field_9110,stack)*2;
            double score=strength*(sword?1.6:1)+Math.min(hp,2000)*.0005;
            if(score>best){best=score;index=i;}
        }
        return index;
    }
    private boolean active(class_1309 e){
        return e!=null&&e!=bot&&e.method_5805()&&!e.method_31481()&&e.method_37908()==world
            && e.method_5707(center(origin))<=24*24&&loaded(e.method_24515());
    }
    private boolean eligible(class_1309 e){
        if(!active(e)||processed.contains(e.method_5667()))return false;
        String species=type(e);
        if(!wanted.equals("*")&&!wanted.equals(species))return false;
        return switch(op){
            case "hunt" -> e instanceof class_1569&&!(e instanceof class_1657)&&!e.method_5655()&&e.method_5732()
                && (!wanted.equals("*") || !PASSIVE_UNTIL_PROVOKED.contains(species) && !e.method_16914());
            case "milk" -> !e.method_6109()&&(e instanceof class_1430||species.equals("goat"));
            case "shear" -> e instanceof class_1472 sheep&&sheep.method_27072();
            case "feed","breed" -> e instanceof class_1429 a&&LIVESTOCK.contains(species)
                && (!(a instanceof class_1496 horse)||horse.method_6727())
                && (a.method_5618()==0&&a.method_6482()||op.equals("feed")&&a.method_6109());
            default -> false;
        };
    }
    private int choose(){
        var pool=world.method_8390(class_1309.class,new class_238(origin).method_1009(16,7,16),this::eligible);
        pool.sort(Comparator.comparingDouble(e->e.method_5858(bot)));
        for(var e:pool){
            if(op.equals("breed")||op.equals("feed")){
                var a=(class_1429)e;
                if(food(a,op.equals("feed")?1:2)<0){problem="背包里缺少 "+type(a)+" 能吃的繁殖食物。";continue;}
                if(op.equals("breed")){
                    mate=pool.stream().filter(m->m!=a&&m.method_5864()==a.method_5864()&&m.method_5858(a)<=7*7)
                        .map(m->(class_1429)m).min(Comparator.comparingDouble(m->m.method_5858(a))).orElse(null);
                    if(mate==null){problem="需要两只相距不超过 7 格、可繁殖的同种成年动物。";continue;}
                    baseline=stat(class_3468.field_15410);
                    parent=a;
                }
            }
            target=e;phase=0;slotWait=0;swings=0;
            if(op.equals("hunt"))baseline=kills(e);
            nav.stop();return 0;
        }
        return finish(-1,problem.isEmpty()?switch(op){
            case "hunt" -> "附近没有匹配的敌对生物。";
            case "shear" -> "附近没有可以剪毛的成年绵羊。";
            case "milk" -> "附近没有能挤奶的成年牛、哞菇或山羊。";
            default -> "附近没有符合条件的动物，请检查年龄和繁殖冷却。";
        }:problem);
    }
    private int stat(class_2960 key){return bot.method_14248().method_15024(class_3468.field_15419,key);}
    private int kills(class_1309 e){return bot.method_14248().method_15024(class_3468.field_15403,e.method_5864());}
    private int reject(String why){
        if(target!=null)processed.add(target.method_5667());
        if(op.equals("breed")&&parent!=null&&parent.method_6479())return finish(-1,"第一只已喂食，"+why);
        problem=why;target=null;mate=parent=null;nav.stop();
        if(++attempts>=10)return finish(-1,why);
        return 0;
    }
    private int interact(){
        if(!eligible(target))return reject("目标离开、消失或已不符合条件。");
        if(++phase>520)return reject("接近目标或操作超时。");
        boolean hunt=op.equals("hunt");
        var eye=bot.method_33571();
        var aim=target.method_5829().method_1005();
        double distance=eye.method_1025(aim);
        if(distance>(hunt?8.7:12.25)||!bot.method_6057(target)||!bot.method_24828()){
            int route=nav.tick(target.method_24515(),1.75);
            if(route<0)return reject(nav.reason());
            if(route==1&&++slotWait>18)return reject("目标被遮挡，不能直接互动。");
            return 0;
        }
        nav.stop();pack.stopMovement().lookAt(aim);
        if(hunt)return strike(eye,aim);
        if(op.equals("breed")&&target==parent&&(!eligible(mate)||mate.method_5858(parent)>49))
            return reject("第二只动物已离开或无法繁殖。");
        int selected=switch(op){
            case "shear" -> slot("shears");
            case "milk" -> slot("bucket");
            default -> food((class_1429)target,op.equals("breed")&&parent==target?2:1);
        };
        if(!select(selected))return finish(-1,switch(op){
            case "shear" -> "请提供有剩余耐久的剪刀。";
            case "milk" -> "请提供空桶。";
            default -> "没有足够的合适食物。";
        });
        var hand=bot.method_6047();
        if((op.equals("milk")&&hand.method_7947()>1||op.equals("shear"))&&inv.method_7376()<0)
            return finish(-1,"请先给背包腾出空位。");
        int before=op.equals("milk")?amount("milk_bucket"):hand.method_7947();
        if(op.equals("shear"))track(target.method_24515());
        var outcome=bot.method_7287(target,class_1268.field_5808);
        if(!outcome.method_23665())return reject("动物没有接受这次互动。");
        bot.method_6104(class_1268.field_5808);
        if(op.equals("milk")){
            if(amount("milk_bucket")<=before)return finish(-1,"未检测到新增的奶桶。");
        }else if(op.equals("shear")){
            if(!((class_1472)target).method_6629())return finish(-1,"羊毛没有剪下。");
            lootTicks=1;
        }else{
            if(hand.method_7947()!=before-1)return reject("没有检测到食物消耗。");
            if(op.equals("breed")){
                if(!((class_1429)target).method_6479())return finish(-1,"食物已消耗，但动物没有进入繁殖状态。");
                if(target==parent){
                    target=mate;phase=slotWait=0;delay=4;return 0;
                }
                breeding=true;phase=0;return 0;
            }
        }
        if(!op.equals("milk"))processed.add(target.method_5667());
        done++;target=null;delay=4;return 0;
    }
    private int waitForPair(){
        if(stat(class_3468.field_15410)>baseline||active(parent)&&active(mate)&&parent.method_5618()>0&&mate.method_5618()>0){
            processed.add(parent.method_5667());processed.add(mate.method_5667());
            done++;breeding=false;target=parent=mate=null;delay=4;return 0;
        }
        if(!active(parent)||!active(mate)||++phase>620)return finish(-1,"已喂食两只动物，但未确认繁殖成功。");
        return 0;
    }
    private int strike(class_243 eye,class_243 aim){
        if(!(target instanceof class_1569)||target instanceof class_1657)return finish(-1,"只允许攻击敌对生物。");
        var box=target.method_5829().method_1009(1.2,.45,1.2);
        boolean crowded=!world.method_8390(class_1309.class,box,e->e!=target&&e!=bot&&e.method_5805()).isEmpty();
        if(!world.method_8390(class_1657.class,box,e->e!=bot).isEmpty())return reject("目标旁有其他玩家，已停止攻击。");
        var hit=class_1675.method_18075(bot,eye,aim,bot.method_5829().method_1014(3.5),e->e!=bot&&e instanceof class_1309&&e.method_5805(),9);
        if(hit==null||hit.method_17782()!=target)return reject("攻击路径被其他生物遮挡。");
        if(!select(weapon(target,!crowded)))return reject(crowded?"附近有其他生物，需要不带横扫的斧头。":"需要有耐久的剑或斧。");
        if(bot.method_7261(.5f)<.98f)return 0;
        if(++swings>36)return reject("攻击次数达到上限，未能击败目标。");
        track(target.method_24515());
        bot.method_7324(target);bot.method_6104(class_1268.field_5808);
        if(!target.method_5805()&&(kills(target)>baseline||target.method_6065()==bot)){
            done++;processed.add(target.method_5667());target=null;lootTicks=1;
        }
        delay=3;return 0;
    }
    private List<class_1542> drops(){
        return world.method_8390(class_1542.class,new class_238(pickup).method_1014(3),
            e->e.method_5805()&&!oldDrops.contains(e.method_5667())&&(!op.equals("shear")||FieldWork.item(e.method_6983()).endsWith("_wool")));
    }
    private void track(class_2338 p){
        pickup=p;oldDrops.clear();
        for(var e:drops())oldDrops.add(e.method_5667());
    }
    private int collect(){
        if(++lootTicks<13)return 0;
        var item=drops().stream().filter(e->e.method_24828()&&!e.method_6977()).min(Comparator.comparingDouble(e->e.method_5858(bot))).orElse(null);
        if(item==null&&lootTicks<24)return 0;
        if(item!=null&&lootTicks<95&&nav.tick(item.method_24515(),.75)>=0)return 0;
        nav.stop();lootTicks=0;return 0;
    }

    private void watch(class_2338 p){
        String id=block(p),crop=FieldWork.cropName(id);
        if(!FieldWork.knownCrop(crop)||!wanted.equals("*")&&!wanted.equals(crop))return;
        if(crop.equals("bamboo")||crop.equals("sugar_cane")){
            for(int k=0;k<16&&FieldWork.cropName(block(p.method_10074())).equals(crop);k++)p=p.method_10074();
        }
        if(id.equals("melon")||id.equals("pumpkin")){
            if(!FieldWork.mature(world,p,world.method_8320(p),id))return;
            for(var d:class_2350.values()){
                var stem=p.method_10093(d);
                if(d.method_10164()==0&&block(stem).equals("attached_"+crop+"_stem")
                    && stem.method_10093(world.method_8320(stem).method_11654(class_2741.field_12481)).equals(p)){
                    p=stem;break;
                }
            }
        }
        crops.put(p,crop);
    }
    private boolean ripe(class_2338 p,String crop){
        if(!loaded(p))return false;
        String id=block(p);
        if(!FieldWork.cropName(id).equals(crop))return false;
        if(crop.equals("sugar_cane")||crop.equals("bamboo"))return block(p.method_10084()).equals(crop);
        if(id.equals("attached_melon_stem")||id.equals("attached_pumpkin_stem")){
            var side=world.method_8320(p).method_11654(class_2741.field_12481);
            return block(p.method_10093(side)).equals(crop);
        }
        return FieldWork.mature(world,p,world.method_8320(p),id);
    }
    private int waitCrop(){
        final int size=25*25*7;
        if(scan<size){
            if(scan==0&&focus!=null){
                watch(focus);if(crops.isEmpty())watch(focus.method_10084());
                if(crops.size()>=goal)scan=size;
            }
            for(int end=Math.min(size,scan+480);scan<end;scan++){
                int x=scan%25-12,z=scan/25%25-12;
                if(x*x+z*z<=144)watch(origin.method_10069(x,scan/625-3,z));
            }
            if(scan<size)return 0;
            if(crops.size()<goal)return finish(-1,"附近只找到 "+crops.size()+" 株对应作物，数量不足。");
        }
        if(phase++%20!=0)return 0;
        int intact=0;done=0;
        for(var row:crops.entrySet()){
            var pos=row.getKey();
            if(!loaded(pos)||!FieldWork.cropName(block(pos)).equals(row.getValue()))continue;
            intact++;
            if(ripe(pos,row.getValue())&&++done>=goal)return finish(1,"");
        }
        if(intact<goal)return finish(-1,"作物已移除或区块卸载，可观察数量不足。");
        return 0;
    }

    // 1.20.4 exposes the bobber but has no public accessor for the synchronized
    // bite flag. Read only that boolean. There is no forced bite or loot injection.
    private static final Field BITE=biteFlag();
    private static Field biteFlag(){
        try{
            Field f=class_1536.class.getDeclaredField("field_23232");
            return f.getType()==boolean.class&&f.trySetAccessible()?f:null;
        }catch(ReflectiveOperationException|RuntimeException ignored){return null;}
    }
    private boolean surface(class_2338 p){
        return block(p).equals("water")&&world.method_8316(p).method_15771()
            &&loaded(p.method_10084())&&world.method_8320(p.method_10084()).method_26215();
    }
    private double waterScore=Double.POSITIVE_INFINITY;
    private void considerWater(class_2338 p){
        if(!surface(p))return;
        double distance=Math.sqrt(bot.method_5707(center(p)));
        if(distance<1.4)return;
        int room=0;
        for(var d:class_2350.values())if(d.method_10164()==0&&surface(p.method_10093(d)))room++;
        double cost=Math.abs(distance-5.0)-room*1.1+(p.equals(focus)?-20:0);
        if(cost<waterScore){water=p;waterScore=cost;}
    }
    private boolean useRod(){
        var used=bot.field_13974.method_14256(bot,world,bot.method_6047(),class_1268.field_5808);
        if(used.method_23666())bot.method_6104(class_1268.field_5808);
        return used.method_23665();
    }
    private int fish(){
        if(BITE==null)return finish(-1,"这个游戏版本不能读取鱼漂咬钩状态。");
        if(hook!=null){
            if(hook!=bot.field_7513||!hook.method_5805()||!FieldWork.item(bot.method_6047()).equals("fishing_rod"))
                return finish(-1,"鱼漂已消失或鱼竿被换走。");
            if(hook.method_26957()!=null)return finish(-1,"鱼钩碰到了实体，已取消收线。");
            if(++fishWait>1800)return finish(-1,"等待咬钩超时，请检查水面和上方空间。");
            if(fishWait>30&&hook.method_24828()&&!hook.method_5799()){
                useRod();hook=null;delay=8;
                if(++attempts>2)return finish(-1,"鱼漂没有落入水中。");
                return 0;
            }
            boolean bite;
            try{bite=BITE.getBoolean(hook);}catch(IllegalAccessException e){return finish(-1,"无法读取鱼漂状态。");}
            if(!bite)return 0;
            track(hook.method_24515());baseline=stat(class_3468.field_15391);
            if(!useRod()||bot.field_7513!=null)return finish(-1,"收竿未成功。");
            hook=null;
            if(stat(class_3468.field_15391)<=baseline&&drops().isEmpty())return finish(-1,"已经收竿，但没有检测到渔获。");
            done++;attempts=0;delay=28;
            return 0;
        }
        if(bot.field_7513!=null)return finish(-1,"已有鱼漂在外，请先收竿。");
        if(slot("fishing_rod")<0)return finish(-1,"请提供有剩余耐久的钓鱼竿。");
        if(inv.method_7376()<0)return finish(-1,"请先给渔获腾出一个背包空位。");
        final int size=25*25*7;
        if(scan<size){
            if(scan==0&&focus!=null){
                considerWater(focus);considerWater(focus.method_10084());
            }
            for(int end=Math.min(size,scan+320);scan<end;scan++){
                int x=scan%25-12,z=scan/25%25-12;
                if(x*x+z*z<=144)considerWater(origin.method_10069(x,scan/625-4,z));
            }
            if(scan<size)return 0;
        }
        if(water==null||!surface(water))return finish(-1,"附近没有合适的开阔静水面。");
        if(bot.method_5707(center(water))>7.5*7.5){
            if(nav.tick(water,6)<0)return finish(-1,nav.reason());
            return 0;
        }
        nav.stop();
        if(!bot.method_24828()||bot.method_5799())return finish(-1,"请让我站稳在岸边。");
        if(!select(slot("fishing_rod")))return finish(-1,"没有可用的钓鱼竿。");
        var eye=bot.method_33571();
        var surface=center(water).method_1031(0,.42,0);
        double flat=Math.hypot(surface.field_1352-eye.field_1352,surface.field_1350-eye.field_1350);
        var aim=surface.method_1031(0,Math.max(0,(flat-1)*.055+attempts*.14),0);
        var ray=world.method_17742(new class_3959(eye,aim,class_3959.class_3960.field_17559,class_3959.class_242.field_1348,bot));
        if(ray.method_17783()==class_239.class_240.field_1332)return finish(-1,"岸边有障碍挡住抛竿路线。");
        var entity=class_1675.method_18075(bot,eye,aim,bot.method_5829().method_1014(9),
            e->e!=bot&&e instanceof class_1309&&e.method_5805(),100);
        if(entity!=null)return finish(-1,"抛竿路线有其他生物，暂不抛竿。");
        pack.stopMovement().lookAt(aim);
        if(!useRod()||bot.field_7513==null)return finish(-1,"没有抛出鱼漂。");
        hook=bot.field_7513;fishWait=0;return 0;
    }

    int tick(){
        if(stopped)return result;
        if(!OPS.contains(op))return finish(-1,"无法识别这项工作。");
        if(++ticks>(op.equals("waitcrop")?30:12)*60*20)return finish(-1,"已达到等待时限。");
        if(bot.method_51469()!=world||!bot.method_5805()||bot.method_5765()||bot.method_5809()
            ||bot.field_13974.method_14257()!=class_1934.field_9215||bot.field_7512!=bot.field_7498
            ||bot.method_5707(center(origin))>32*32||(op.equals("hunt")?bot.method_6032()<=8:bot.method_6032()<hp))
            return finish(-1,"假人受伤、离开作业区或当前无法安全操作。");
        if(delay>0){delay--;return 0;}
        if(lootTicks>0)return collect();
        if(done>=goal)return finish(1,"");
        if(op.equals("waitcrop"))return waitCrop();
        if(op.equals("fish"))return fish();
        if(breeding)return waitForPair();
        if(op.equals("hunt")&&target!=null&&!target.method_5805()&&kills(target)>baseline){
            done++;target=null;lootTicks=1;return 0;
        }
        return target==null?choose():interact();
    }
    private String progress(){
        String action=switch(op){
            case "feed" -> "喂食";
            case "breed" -> "繁殖成功";
            case "shear" -> "剪羊毛";
            case "milk" -> "挤奶";
            case "hunt" -> "击败目标";
            case "fish" -> "钓获";
            case "waitcrop" -> "作物成熟";
            default -> "进度";
        };
        return action+" "+done+"/"+goal+"。";
    }
    String reason(){return message.isEmpty()?progress():message;}
    private int finish(int status,String why){
        message=progress()+why;result=status;stop();return result;
    }
    void stop(){
        if(stopped)return;
        stopped=true;if(result==0)result=-1;
        nav.stop();
        if(hook!=null&&hook==bot.field_7513&&bot.method_5805()&&bot.method_51469()==world
            &&FieldWork.item(bot.method_6047()).equals("fishing_rod")){
            if(hook.method_26957()==null)useRod();
            else{
                // Switching away makes vanilla discard the line without pulling a mob/player.
                for(int i=0;i<9;i++)if(!FieldWork.item(inv.method_5438(i)).equals("fishing_rod")){pack.setSlot(i+1);return;}
            }
        }
        if(inv.field_7545!=originalSlot)pack.setSlot(originalSlot+1);
    }
}
