package paipai;

import carpet.fakes.ServerPlayerInterface;
import carpet.helpers.EntityPlayerActionPack;
import net.minecraft.*;

import java.util.*;

/** Tick-driven survival work. The caller owns the server-thread and owner checks.
 * Every block change goes through vanilla player interactions. Item entities are
 * collected by walking, so protection, loot tables, inventory capacity and XP apply. */
final class FieldWork {
    private enum Action { MINE, HARVEST, PICK, TILL, PLANT, FEED }
    private record Job(Action action, class_2338 pos, String block, String crop, boolean replant) {}
    private record Crop(String block, String seed, String soil) {}
    private static final Map<String,Crop> CROPS = Map.ofEntries(
        Map.entry("wheat",      new Crop("wheat","wheat_seeds","farmland")),
        Map.entry("potato",     new Crop("potatoes","potato","farmland")),
        Map.entry("carrot",     new Crop("carrots","carrot","farmland")),
        Map.entry("beetroot",   new Crop("beetroots","beetroot_seeds","farmland")),
        Map.entry("melon",      new Crop("melon_stem","melon_seeds","farmland")),
        Map.entry("pumpkin",    new Crop("pumpkin_stem","pumpkin_seeds","farmland")),
        Map.entry("nether_wart",new Crop("nether_wart","nether_wart","soul_sand")),
        Map.entry("bamboo",     new Crop("bamboo_sapling","bamboo","ground")),
        Map.entry("sugar_cane", new Crop("sugar_cane","sugar_cane","ground")),
        Map.entry("sweet_berries",new Crop("sweet_berry_bush","sweet_berries","ground"))
    );
    private static final Set<String> ORES = Set.of("coal_ore","iron_ore","copper_ore","gold_ore",
        "diamond_ore","emerald_ore","lapis_ore","redstone_ore","nether_gold_ore","nether_quartz_ore","ancient_debris");
    private static final Set<String> ROCKS = Set.of("stone","cobblestone","deepslate","cobbled_deepslate",
        "andesite","diorite","granite","tuff","calcite","basalt","blackstone","netherrack","end_stone","obsidian");
    private static final Set<String> LOOSE = Set.of("sand","red_sand","dirt","grass_block","coarse_dirt","rooted_dirt",
        "gravel","clay","mud","snow_block","soul_sand","soul_soil","moss_block","mycelium","podzol");
    private static final Set<String> LOGS = Set.of("oak_log","spruce_log","birch_log","jungle_log","acacia_log",
        "dark_oak_log","mangrove_log","cherry_log");
    private static final Set<String> NO_DIG = Set.of("tnt","respawn_anchor","bedrock","dragon_egg","bee_nest","beehive",
        "sculk_shrieker","sculk_sensor","calibrated_sculk_sensor","spawner","fire","soul_fire","end_portal_frame",
        "moving_piston","piston","sticky_piston","piston_head","redstone_block","redstone_wire","tripwire","tripwire_hook",
        "lava","water","pointed_dripstone","suspicious_sand","suspicious_gravel","scaffolding","powder_snow",
        "magma_block","cactus","lever","repeater","comparator","observer","nether_portal","end_portal",
        "bubble_column","budding_amethyst","reinforced_deepslate","ice","frosted_ice");
    private static final Set<String> SOIL = Set.of("dirt","grass_block","dirt_path");
    private static final Set<String> GROUND = Set.of("dirt","grass_block","coarse_dirt","podzol","rooted_dirt",
        "moss_block","mycelium","mud","sand","red_sand");
    private static final Set<String> REPLANT = Set.of("wheat","potato","carrot","beetroot","nether_wart");
    private static final Set<String> OPS = Set.of("mine","gather","dig","plant","harvest","farm","bonemeal");
    private static final int RADIUS=12, WIDTH=2*RADIUS+1, HEIGHT=11, VOLUME=WIDTH*WIDTH*HEIGHT;
    private final class_3222 bot;
    private final class_3218 world;
    private final class_1661 inv;
    private final EntityPlayerActionPack pack;
    private final Navigator nav;
    private final class_2338 origin,focus;
    private final String op,wanted,enchant;
    private final int goal,originalSlot;
    private final float hp;
    private final boolean sneak;
    private final Map<class_2338,Job> choices=new LinkedHashMap<>();
    private final Map<class_2338,class_2338> canopy=new HashMap<>();
    private final Set<class_2338> checkedWood=new HashSet<>();
    private final Set<class_2338> visited=new HashSet<>();
    private final Set<UUID> existing=new HashSet<>(), missed=new HashSet<>();
    private final Set<String> seeds=new LinkedHashSet<>();
    private final Map<String,Integer> before=new HashMap<>();
    private Job job;
    private class_2338 lastMine;
    private String lastOre="",message="",obstacle="";
    private boolean digging,collecting,generator,stopped;
    private class_1799 tool;
    private class_2350 face;
    private int scan,elapsed,wait,approach,aimTicks,breakTicks,done,replanted,tilled,picked,skipped,regrowth,result;

    FieldWork(class_3222 bot,String op,String item,int count,class_2338 focus) {
        this.bot=bot; this.op=op==null?"":op;
        this.world=bot.method_51469(); this.inv=bot.method_31548();
        this.pack=((ServerPlayerInterface)bot).getActionPack();
        this.nav=new Navigator(bot); this.origin=bot.method_24515().method_10062();
        this.focus=focus!=null && bot.method_5707(center(focus))<=24*24 ? focus.method_10062() : null;
        this.goal=this.op.equals("dig")?1:Math.max(1,count); this.originalSlot=inv.field_7545;
        this.hp=bot.method_6032(); this.sneak=bot.method_5715();
        String id=item==null?"*":item.strip().toLowerCase(Locale.ROOT).replaceFirst("^minecraft:","");
        this.enchant=id.endsWith(":silk")?"silk":id.endsWith(":fortune")?"fortune":"";
        this.wanted=excavating()?id.replaceFirst(":(silk|fortune)$",""):cropName(id);
        rememberSeeds();
    }
    private boolean excavating(){return op.equals("mine")||op.equals("dig")||op.equals("gather");}

    static String cropName(String id) {
        return switch(id) {
            case "wheat_seeds" -> "wheat";
            case "potatoes" -> "potato";
            case "carrots" -> "carrot";
            case "beetroots","beetroot_seeds" -> "beetroot";
            case "melon_stem","melon_seeds","melon_slice" -> "melon";
            case "pumpkin_stem","pumpkin_seeds" -> "pumpkin";
            case "attached_melon_stem" -> "melon";
            case "attached_pumpkin_stem" -> "pumpkin";
            case "bamboo_sapling" -> "bamboo";
            case "sweet_berry_bush" -> "sweet_berries";
            case "sugarcane" -> "sugar_cane";
            default -> id;
        };
    }
    private static String ore(String name) {
        return name.startsWith("deepslate_")?name.substring(10):name;
    }
    private static boolean matchesMine(String wanted,String block) {
        // A normal ore name accepts its deep variant. A deep name is exact.
        return ORES.contains(ore(block)) && (wanted.equals("*")||wanted.equals(ore(block))||wanted.equals(block))
            || ROCKS.contains(block) && wanted.equals(block);
    }
    static boolean knownCrop(String crop){return CROPS.containsKey(crop);}
    static String block(class_2680 state) {
        var id=class_7923.field_41175.method_10221(state.method_26204());
        return id!=null && id.method_12836().equals("minecraft")?id.method_12832():"";
    }
    static String item(class_1799 stack) {
        if(stack.method_7960())return "";
        var id=class_7923.field_41178.method_10221(stack.method_7909());
        return id!=null && id.method_12836().equals("minecraft")?id.method_12832():"";
    }
    private static class_243 center(class_2338 pos){return class_243.method_24953(pos);}
    private boolean loaded(class_2338 pos){return world.method_22340(pos)&&world.method_8621().method_11952(pos);}
    private String at(class_2338 pos){return loaded(pos)?block(world.method_8320(pos)):"";}
    private boolean allowed(class_2338 pos){return loaded(pos)&&world.method_8505(bot,pos);}
    private static int durability(class_1799 stack) {
        return stack.method_7963()?stack.method_7936()-stack.method_7919():Integer.MAX_VALUE;
    }
    private int slot(String name) {
        for(int i=0;i<36;i++)if(name.equals(item(inv.method_5438(i))))return i;
        return -1;
    }
    private void rememberSeeds(){
        seeds.clear();
        for(int i=0;i<36;i++){
            String seed=item(inv.method_5438(i)),crop=cropName(seed);
            if(CROPS.containsKey(crop)&&CROPS.get(crop).seed.equals(seed))seeds.add(crop);
        }
    }
    private boolean equip(int index){
        if(index<0 || index>=36)return false;
        var selected=inv.method_5438(index);
        if(index>=9){
            inv.method_7365(index); // Vanilla pick-from-inventory swap, never duplicates or fabricates a stack.
            inv.method_5431(); bot.field_7498.method_7623();
            pack.setSlot(inv.field_7545+1);
        }else if(index!=inv.field_7545)pack.setSlot(index+1);
        return bot.method_6047()==selected;
    }
    private int bestTool(class_2680 state,Action action,String crop){
        int best=-1;
        double bestScore=Double.NEGATIVE_INFINITY;
        for(int i=0;i<36;i++){
            var stack=inv.method_5438(i);
            if(durability(stack)<2)continue;
            boolean hoe=stack.method_31573(class_3489.field_42613);
            boolean sword=stack.method_31573(class_3489.field_42611);
            boolean axe=stack.method_31573(class_3489.field_42612);
            int fortune=class_1890.method_8225(class_1893.field_9130,stack);
            int efficiency=class_1890.method_8225(class_1893.field_9131,stack);
            boolean silk=class_1890.method_8225(class_1893.field_9099,stack)>0;
            double speed=stack.method_7924(state);
            if(speed>1 && efficiency>0)speed+=efficiency*efficiency+1;
            double bonus=0;
            if(action==Action.MINE){
                if(state.method_29291()&&!stack.method_7951(state))continue;
                if(op.equals("mine")&&!stack.method_31573(class_3489.field_42614))continue;
                if(sword||stack.method_7963()&&speed<=1)continue;
                if(enchant.equals("silk")&&!silk || enchant.equals("fortune")&&fortune==0)continue;
                if(ORES.contains(ore(block(state))))bonus=fortune*120-(silk?60:0);
                else if(silk&&enchant.isEmpty())bonus=-50;
                if(speed>1)bonus+=80;
                else if(!stack.method_7960())bonus-=1;
            }else if(action==Action.TILL){
                if(!hoe)continue;
            }else{
                if(crop.equals("bamboo")&&sword&&durability(stack)>=3)bonus=160;
                else if((crop.equals("melon")||crop.equals("pumpkin"))&&axe)bonus=100+(silk?50:fortune*10);
                else if(hoe&&!silk)bonus=5+fortune*100;
                else if(!stack.method_7960() && (stack.method_7963() || item(stack).equals("bone_meal")))continue;
            }
            double score=bonus+speed+Math.min(2500,durability(stack))*.006+(i==inv.field_7545?.01:0);
            if(score>bestScore){bestScore=score;best=i;}
        }
        return best;
    }

    private boolean mature(class_2338 p,class_2680 state,String id) {
        return mature(world,p,state,id);
    }
    static boolean mature(class_3218 world,class_2338 p,class_2680 state,String id) {
        if(state.method_26204() instanceof class_2302 crop)return crop.method_9825(state);
        return switch(id) {
            case "nether_wart" -> state.method_11654(class_2421.field_11306)==3;
            case "sweet_berry_bush" -> state.method_11654(class_3830.field_17000)==3;
            case "sugar_cane","bamboo" -> block(world.method_8320(p.method_10074())).equals(id)&&!block(world.method_8320(p.method_10087(2))).equals(id);
            case "melon","pumpkin" -> attachedFruit(world,p,id);
            default -> false;
        };
    }
    private static boolean attachedFruit(class_3218 world,class_2338 p,String id){
        for(var d:class_2350.values()){
            if(d.method_10164()!=0)continue;
            var n=p.method_10093(d);
            if(!world.method_22340(n)||!block(world.method_8320(n)).equals("attached_"+id+"_stem"))continue;
            var stem=world.method_8320(n);
            if(n.method_10093(stem.method_11654(class_2741.field_12481)).equals(p))return true;
        }
        return false;
    }
    private boolean canFeed(class_2338 p,class_2680 state,String crop){
        return CROPS.containsKey(crop) && state.method_26204() instanceof class_2256 fertilizable
            && fertilizable.method_9651(world,p,state);
    }
    private boolean water(class_2338 p,int radius){
        for(int x=-radius;x<=radius;x++)for(int z=-radius;z<=radius;z++){
            if(radius==1 && Math.abs(x)+Math.abs(z)!=1)continue;
            var n=p.method_10069(x,0,z);
            if(at(n).equals("water") || radius>1 && at(n.method_10084()).equals("water"))return true;
        }
        return false;
    }
    private boolean canSow(class_2338 p,String soil,String crop){
        Crop c=CROPS.get(crop);
        if(c==null || !world.method_8320(p.method_10084()).method_26215())return false;
        if(c.soil.equals(soil))return true;
        if(c.soil.equals("farmland")){
            return SOIL.contains(soil) && (p.equals(focus)||op.equals("plant")&&water(p,4));
        }
        if(!c.soil.equals("ground") || !GROUND.contains(soil))return false;
        if(crop.equals("sugar_cane"))return water(p,1);
        if(crop.equals("sweet_berries")&&soil.endsWith("sand"))return false;
        return true;
    }
    private boolean generatorAt(class_2338 p,String id){
        if(!p.equals(focus) || !(id.equals("cobblestone")||id.equals("stone")))return false;
        boolean water=false,lava=false;
        for(var d:class_2350.values()){
            String n=at(p.method_10093(d));
            if(n.equals("water"))water=true;
            if(n.equals("lava"))lava=true;
        }
        return water&&lava;
    }
    private boolean exposed(class_2338 p){
        for(var d:class_2350.values()){
            var n=p.method_10093(d);
            if(loaded(n)&&world.method_8320(n).method_26215())return true;
        }
        return false;
    }
    private boolean looseOrLog(String id){
        return LOOSE.contains(id)&&wanted.equals(id) || LOGS.contains(id)&&(wanted.equals("logs")||wanted.equals(id));
    }
    private boolean diggable(class_2338 p,class_2680 state,String id){
        return !id.isEmpty() && !state.method_26215() && !state.method_31709() && state.method_26214(world,p)>=0
            && state.method_26227().method_15769() && !NO_DIG.contains(id) && !id.startsWith("infested_")
            && !state.method_26164(class_3481.field_16443) && !state.method_26164(class_3481.field_21780)
            && !state.method_26164(class_3481.field_15493) && !state.method_26164(class_3481.field_24076)
            && !state.method_26164(class_3481.field_15487) && !state.method_28498(class_2741.field_12533);
    }
    private boolean trunkClear(class_2338 p,String id){
        var state=world.method_8320(p);
        if(!state.method_28498(class_2741.field_12496) ||
            state.method_11654(class_2741.field_12496)!=class_2350.class_2351.field_11052)return false;
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
            var n=p.method_10069(x,0,z);
            if(!loaded(n))return false;
            var s=world.method_8320(n);
            if(s.method_26215())continue;
            String b=block(s);
            if(s.method_31709()||s.method_26164(class_3481.field_15471)||s.method_26164(class_3481.field_15475)&&!b.equals(id)
                ||b.endsWith("_stairs")||b.endsWith("_slab")||b.endsWith("_fence")||b.endsWith("_door")||b.endsWith("glass")
                ||b.endsWith("_bricks")||b.endsWith("torch")||b.endsWith("_rail")||b.equals("ladder")||b.equals("crafting_table"))return false;
        }
        return true;
    }
    private boolean naturalLeaves(class_2338 top,String log){
        String expected=log.substring(0,log.length()-4)+"_leaves";
        int leaves=0;
        for(int y=-1;y<=1;y++)for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
            var p=top.method_10069(x,y,z);
            if(!loaded(p))return false;
            var state=world.method_8320(p);
            if(!state.method_26164(class_3481.field_15503))continue;
            String leaf=block(state);
            if(!leaf.equals(expected)&&!(log.equals("oak_log")&&leaf.endsWith("azalea_leaves")))continue;
            if(!state.method_28498(class_2741.field_12514)||state.method_11654(class_2741.field_12514))return false;
            leaves++;
        }
        return leaves>=3;
    }
    // For existing timber there is no sapling snapshot. Only accept continuous
    // upright trunks rooted on natural ground, with a matching, nonpersistent crown.
    private boolean naturalTrunk(class_2338 p,String id){
        if(checkedWood.contains(p))return canopy.containsKey(p);
        var base=p;
        for(int i=0;i<32&&at(base.method_10074()).equals(id);i++)base=base.method_10074();
        String root=at(base.method_10074());
        boolean natural=GROUND.contains(root)&&!root.endsWith("sand")||id.equals("mangrove_log")&&root.equals("mangrove_roots");
        var column=new ArrayList<class_2338>();
        var n=base;
        while(column.size()<33&&at(n).equals(id)){
            column.add(n);checkedWood.add(n);
            if(!trunkClear(n,id))natural=false;
            n=n.method_10084();
        }
        if(!natural||column.size()<3||column.size()>32||!naturalLeaves(n.method_10074(),id))return false;
        for(var part:column)canopy.put(part,n.method_10074());
        return true;
    }
    private void consider(class_2338 p){
        if(visited.contains(p)||choices.containsKey(p)||!loaded(p))return;
        var state=world.method_8320(p);
        if(state.method_26215())return;
        String id=block(state);
        if(op.equals("dig")){
            if(p.equals(focus)&&diggable(p,state,id))choices.put(p,new Job(Action.MINE,p,id,"",false));
            return;
        }
        if(op.equals("gather")){
            if(looseOrLog(id)&&(!LOGS.contains(id)||naturalTrunk(p,id))&&exposed(p))
                choices.put(p,new Job(Action.MINE,p,id,"",false));
            return;
        }
        if(op.equals("mine")){
            if(matchesMine(wanted,id) && (exposed(p)||generatorAt(p,id)))
                choices.put(p,new Job(Action.MINE,p,id,"",false));
            return;
        }
        String crop=cropName(id);
        if((wanted.equals("*")||wanted.equals(crop))&&CROPS.containsKey(crop)){
            if(op.equals("bonemeal")&&canFeed(p,state,crop)){
                choices.put(p,new Job(Action.FEED,p,id,crop,false));return;
            }
            if((op.equals("harvest")||op.equals("farm"))&&mature(p,state,id)){
                choices.put(p,new Job(id.equals("sweet_berry_bush")?Action.PICK:Action.HARVEST,p,id,crop,false));return;
            }
        }
        if(!op.equals("plant")&&!op.equals("farm"))return;
        if(!id.equals("farmland")&&!id.equals("soul_sand")&&!GROUND.contains(id)&&!SOIL.contains(id))return;
        // Automatic farming confines new rows to prepared beds. Planting into natural
        // terrain needs either an explicit crop/plant order or a pointed soil block.
        if(op.equals("farm")&&!p.equals(focus)&&!id.equals("farmland")&&!id.equals("soul_sand"))return;
        for(String seed:seeds){
            if(!wanted.equals("*")&&!wanted.equals(seed))continue;
            if(wanted.equals("*")&&CROPS.get(seed).soil.equals("ground")&&!p.equals(focus))continue;
            if(!canSow(p,id,seed))continue;
            boolean till=CROPS.get(seed).soil.equals("farmland")&&!id.equals("farmland");
            choices.put(p,new Job(till?Action.TILL:Action.PLANT,p,id,seed,false));return;
        }
    }
    private void scanBatch(){
        if(op.equals("dig")){
            if(focus!=null)consider(focus);
            scan=VOLUME;return;
        }
        if(scan==0&&focus!=null){
            consider(focus);consider(focus.method_10084());consider(focus.method_10074());
            if(op.equals("mine")&&choices.containsKey(focus)&&generatorAt(focus,at(focus))){
                generator=true;scan=VOLUME;return;
            }
        }
        // Bound synchronous chunk reads per tick. Work only in already loaded chunks.
        for(int end=Math.min(scan+512,VOLUME);scan<end;scan++){
            int x=scan%WIDTH-RADIUS,z=scan/WIDTH%WIDTH-RADIUS,y=scan/(WIDTH*WIDTH)-4;
            if(x*x+z*z<=RADIUS*RADIUS)consider(origin.method_10069(x,y,z));
        }
    }
    private double priority(Job task){
        if(task.pos.equals(focus))return -10000;
        double score=bot.method_5707(center(task.pos));
        if(task.action==Action.TILL)score+=1000;
        if(op.equals("farm")&&task.action==Action.PLANT)score+=500;
        if(lastMine!=null&&ore(lastOre).equals(ore(task.block))&&center(lastMine).method_1025(center(task.pos))<=3.01)
            score-=400;
        return score;
    }
    private void start(Job task){
        job=task;wait=0;approach=0;aimTicks=0;breakTicks=0;
        nav.stop();
    }

    private boolean safeBreak(class_2338 p){
        // Do not remove support under any person/mob or open a fluid/gravity trap.
        if(!world.method_8390(class_1309.class,new class_238(p).method_989(0,1,0),e->e.method_5805()).isEmpty())return false;
        if(generator && !generatorAt(p,job.block))return false;
        for(var d:class_2350.values()){
            var n=p.method_10093(d);
            if(!loaded(n))return false;
            var s=world.method_8320(n);
            if(s.method_26215())continue;
            String id=block(s);
            if(!s.method_26227().method_15769()){
                if(generator && (id.equals("water")||id.equals("lava")))continue;
                return false;
            }
            if(generator&&id.equals("hopper")&&d==class_2350.field_11033)continue;
            if(s.method_31709() || id.equals("tnt") || id.equals("pointed_dripstone") || id.endsWith("_torch")
                || id.endsWith("_button") || id.equals("lever") || id.equals("redstone_wire") || id.equals("ladder"))return false;
            if(d==class_2350.field_11036&&(s.method_26204() instanceof class_2346||!s.method_26212(world,n)
                && !(LOGS.contains(job.block)&&s.method_26164(class_3481.field_15503))))return false;
        }
        return true;
    }
    private boolean valid(Job task,class_2680 state){
        if(!block(state).equals(task.block)||!allowed(task.pos))return false;
        return switch(task.action){
            case MINE -> diggable(task.pos,state,task.block)&&safeBreak(task.pos)&&switch(op){
                case "dig" -> task.pos.equals(focus);
                case "gather" -> looseOrLog(task.block)&&(!LOGS.contains(task.block)
                    ||canopy.containsKey(task.pos)&&trunkClear(task.pos,task.block)&&naturalLeaves(canopy.get(task.pos),task.block));
                default -> matchesMine(wanted,task.block);
            };
            case PICK,HARVEST -> mature(task.pos,state,task.block)
                && (!(task.block.equals("melon")||task.block.equals("pumpkin"))||safeBreak(task.pos));
            case FEED -> canFeed(task.pos,state,task.crop);
            case PLANT,TILL -> allowed(task.pos.method_10084()) && canSow(task.pos,task.block,task.crop);
        };
    }
    private class_3965 sight(Job task,class_2680 state){
        var p=task.pos;
        var eye=bot.method_33571();
        if(eye.method_1025(center(p))>30.25)return null;
        var shape=state.method_26218(world,p);
        if(shape.method_1110())return null;
        var box=shape.method_1107();
        var point=box.method_1005().method_1031(p.method_10263(),p.method_10264(),p.method_10260());
        boolean top=task.action==Action.TILL||task.action==Action.PLANT;
        // Aim just inside the top face, including farmland and soul sand. Also try
        // off-centre rays to a partially visible face from an adjacent crop row.
        if(top)point=point.method_1031(0,p.method_10264()+box.field_1325-.005-point.field_1351,0);
        for(int k=0;k<7;k++){
            var to=switch(k){
                case 1 -> point.method_1031(.31,0,0);
                case 2 -> point.method_1031(-.31,0,0);
                case 3 -> point.method_1031(0,0,.31);
                case 4 -> point.method_1031(0,0,-.31);
                case 5 -> point.method_1031(0,.34,0);
                case 6 -> point.method_1031(0,-.34,0);
                default -> point;
            };
            var ray=world.method_17742(new class_3959(eye,to,class_3959.class_3960.field_17559,class_3959.class_242.field_1348,bot));
            if(ray.method_17783()==class_239.class_240.field_1332&&p.equals(ray.method_17777())
                &&(!top||ray.method_17780()==class_2350.field_11036)&&eye.method_1025(ray.method_17784())<=20.25)return ray;
        }
        return null;
    }
    private void dig(class_2846.class_2847 action){
        bot.field_13974.method_14263(job.pos,action,face,world.method_31600(),-1);
    }
    private void abort(){
        if(digging && bot.method_51469()==world)dig(class_2846.class_2847.field_12971);
        digging=false;
    }
    private int skip(String why){
        abort(); nav.stop();
        if(generator||job.replant)return finish(-1,job.replant?"收获后补种失败，"+why:why);
        obstacle=why;visited.add(job.pos);skipped++;job=null;
        return 0;
    }
    private int approach(){
        if(digging)return skip("挖掘时目标离开视线。");
        aimTicks=0;
        // Narrow the arrival radius when a low seedling or a neighbouring wall
        // still obscures the target. No obstruction is broken to make a path.
        double radius=approach==0?2.55:approach==1?1.35:.70;
        int state=nav.tick(job.pos,radius);
        if(state<0)return skip("无法接近目标，"+nav.reason());
        if(state>0&&++approach>2)return skip("目标超出触及距离或被遮挡。");
        return 0;
    }
    private int work(){
        if(++wait>520)return skip("接近或操作目标超时。");
        if(!loaded(job.pos))return skip("目标区块已卸载。");
        var state=world.method_8320(job.pos);
        if(!valid(job,state))return skip("方块已变化、受到保护或缺少安全支撑。");
        var hit=sight(job,state);
        if(hit==null)return approach();
        nav.stop();pack.stopMovement().lookAt(hit.method_17784());
        if(!bot.method_24828()){
            if(digging)return skip("挖掘中失去立足点。");
            aimTicks=0;return 0;
        }
        if(++aimTicks<2)return 0;
        var ray=bot.method_5745(4.5,1f,false);
        if(!(ray instanceof class_3965 real)||ray.method_17783()!=class_239.class_240.field_1332||!real.method_17777().equals(job.pos)
            ||((job.action==Action.TILL||job.action==Action.PLANT)&&real.method_17780()!=class_2350.field_11036))return approach();
        if(digging){
            if(tool!=bot.method_6047()||durability(tool)<2 || !bot.method_7305(state))return skip("工具被换走或耐久不足。");
            float delta=state.method_26165(bot,world,job.pos);
            if(delta<=0)return skip("当前无法挖掘。");
            if(++breakTicks*delta>=1){
                dig(class_2846.class_2847.field_12973);
                if(!world.method_8320(job.pos).method_26215())return skip("服务器未允许采集这个方块。");
                digging=false;return harvested();
            }
            if(breakTicks%4==0)bot.method_6104(class_1268.field_5808);
            return 0;
        }
        if((job.action==Action.TILL||job.action==Action.PLANT)&&slot(CROPS.get(job.crop).seed)<0)
            return skip("缺少种植物品 "+CROPS.get(job.crop).seed+"。");
        int selected=switch(job.action){
            case FEED -> slot("bone_meal");
            case PLANT -> slot(CROPS.get(job.crop).seed);
            default -> bestTool(state,job.action,job.crop);
        };
        if(!equip(selected)){
            if(job.action==Action.FEED)return finish(-1,"骨粉已用完。");
            if(job.action==Action.TILL)return skip("缺少有耐久的锄头。");
            if(job.action==Action.MINE)return skip("缺少等级足够且有剩余耐久的"+switch(enchant){
                case "silk" -> "精准采集工具。";case "fortune" -> "时运工具。"; default -> op.equals("mine")?"镐。":"工具。";});
            return skip("没有合适的手持物品或空位。");
        }
        tool=bot.method_6047();
        if(job.action==Action.MINE||job.action==Action.HARVEST||job.action==Action.PICK){
            if(inv.method_7376()<0&&!canStack())return finish(-1,"背包没有可存放收获物的空间。");
            snapshot();
        }
        if(job.action==Action.MINE||job.action==Action.HARVEST){
            if(!bot.method_7305(state)||state.method_26165(bot,world,job.pos)<=0)return skip("手中工具不能正常采集。");
            face=real.method_17780(); digging=true;
            dig(class_2846.class_2847.field_12968);
            bot.method_6104(class_1268.field_5808);
            if(world.method_8320(job.pos).method_26215()){digging=false;return harvested();}
            return 0;
        }
        int amount=tool.method_7947();
        var outcome=bot.field_13974.method_14262(bot,world,tool,class_1268.field_5808,real);
        if(!outcome.method_23665())return skip("服务器没有接受本次使用。");
        bot.method_6104(class_1268.field_5808);
        switch(job.action){
            case TILL -> {
                if(!at(job.pos).equals("farmland"))return skip("未能锄地。");
                tilled++;
                start(new Job(Action.PLANT,job.pos,"farmland",job.crop,false));return 0;
            }
            case PLANT -> {
                String planted=at(job.pos.method_10084());
                if(!cropName(planted).equals(job.crop)||tool.method_7947()!=amount-1)return skip("未能在这块地上播种。");
                if(job.replant)replanted++;else done++;
            }
            case PICK -> {
                if(mature(job.pos,world.method_8320(job.pos),job.block))return skip("浆果没有采下。");
                return harvested();
            }
            case FEED -> {
                if(tool.method_7947()!=amount-1)return skip("骨粉没有消耗。");
                done++;
                var now=world.method_8320(job.pos);
                if(done<goal&&block(now).equals(job.block)&&canFeed(job.pos,now,job.crop)){
                    start(job);return 0;
                }
            }
            default -> throw new IllegalStateException();
        }
        visited.add(job.pos);job=null;
        return 0;
    }

    private static boolean isDrop(String id,String block,String crop){
        if(id.equals(block))return true;
        if(!crop.isEmpty()){
            return id.equals(crop)||id.equals(CROPS.get(crop).seed)
                || crop.equals("potato")&&id.equals("poisonous_potato")
                || crop.equals("melon")&&id.equals("melon_slice");
        }
        return id.equals(switch(ore(block)){
            case "coal_ore" -> "coal";
            case "copper_ore" -> "raw_copper";
            case "iron_ore" -> "raw_iron";
            case "gold_ore" -> "raw_gold";
            case "redstone_ore" -> "redstone";
            case "diamond_ore" -> "diamond";
            case "emerald_ore" -> "emerald";
            case "lapis_ore" -> "lapis_lazuli";
            case "nether_gold_ore" -> "gold_nugget";
            case "nether_quartz_ore" -> "quartz";
            case "clay" -> "clay_ball";
            case "gravel" -> "flint";
            case "grass_block","podzol","mycelium","dirt_path","farmland" -> "dirt";
            case "snow_block" -> "snowball";
            case "stone" -> "cobblestone";
            case "deepslate" -> "cobbled_deepslate";
            default -> block;
        });
    }
    private boolean loot(class_1799 stack){return isDrop(item(stack),job.block,job.crop);}
    private boolean canStack(){
        for(int i=0;i<36;i++){
            var stack=inv.method_5438(i);
            if(loot(stack)&&stack.method_7947()<stack.method_7914())return true;
        }
        return false;
    }
    private Map<String,Integer> inventory(){
        Map<String,Integer> totals=new HashMap<>();
        for(int i=0;i<36;i++){
            var stack=inv.method_5438(i);
            if(loot(stack))totals.merge(item(stack),stack.method_7947(),Integer::sum);
        }
        return totals;
    }
    private List<class_1542> drops(){
        var box=new class_238(job.pos).method_1009(3,2.5,3);
        if(job.crop.equals("bamboo"))box=box.method_35578(job.pos.method_10264()+17);
        return world.method_8390(class_1542.class,box,e->e.method_5805()&&loot(e.method_6983())
            && !existing.contains(e.method_5667())&&!missed.contains(e.method_5667()));
    }
    private void snapshot(){
        before.clear();before.putAll(inventory());
        existing.clear();missed.clear();
        for(var e:drops())existing.add(e.method_5667());
    }
    private int harvested(){
        done++;collecting=true;wait=0;nav.stop();
        visited.add(job.pos);
        if(job.action==Action.MINE){
            lastMine=job.pos;lastOre=job.block;
            if(!generator&&!op.equals("dig")){
                // Only newly exposed neighbours may enter the queue. The bot never
                // tunnels through unrelated stone to reach a concealed vein.
                for(var d:class_2350.values()){
                    var n=job.pos.method_10093(d);
                    if(center(n).method_1025(center(origin))<=RADIUS*RADIUS)consider(n);
                }
            }
        }
        return 0;
    }
    private int collect(){
        wait++;
        if(wait<12)return 0; // vanilla block drops have a pickup delay
        var entities=drops();
        if(!generator&&!entities.isEmpty()&&wait<125){
            var next=entities.stream().filter(e->!e.method_6977()&&e.method_24828())
                .min(Comparator.comparingDouble(e->e.method_5858(bot))).orElse(null);
            if(next==null&&wait<50)return 0;
            if(next!=null){
                var pos=next.method_24515();
                // A drop resting on farmland/soul sand lies in the supporting cell.
                if(at(pos).equals("farmland")||at(pos).equals("soul_sand"))pos=pos.method_10084();
                int route=nav.tick(pos,.72);
                if(route<0||route>0&&wait>24)missed.add(next.method_5667());
                return 0;
            }
        }
        nav.stop();collecting=false;
        for(var entry:inventory().entrySet())
            picked+=Math.max(0,entry.getValue()-before.getOrDefault(entry.getKey(),0));
        if(op.equals("farm")&&REPLANT.contains(job.crop)){
            var soil=job.pos.method_10074();
            String seed=CROPS.get(job.crop).seed;
            if(slot(seed)<0)return finish(-1,"已收获但没有捡到可补种的 "+seed+"。");
            start(new Job(Action.PLANT,soil,CROPS.get(job.crop).soil,job.crop,true));
        }else{
            job=null;regrowth=0;
        }
        return 0;
    }
    private int next(){
        if(done>=goal)return finish(1,"");
        if(generator){
            if(!loaded(focus))return finish(-1,"刷石机区块已卸载。");
            String now=at(focus);
            if(matchesMine(wanted,now)&&generatorAt(focus,now)){
                start(new Job(Action.MINE,focus,now,"",false));return 0;
            }
            if(++regrowth>180)return finish(-1,"原位未再生成目标石块，已停止等待。");
            return 0;
        }
        if(choices.isEmpty()){
            if(done>0&&op.equals("harvest")&&wanted.equals("*")&&goal==64&&obstacle.isEmpty())return finish(1,"");
            String why=obstacle.isEmpty()?switch(op){
                case "mine" -> "附近没有符合要求的外露矿石或石材。";
                case "dig" -> "目标不存在、受保护或不适合安全挖掘。";
                case "gather" -> "附近没有可安全采集的对应材料或符合自然树冠特征的树干。";
                case "bonemeal" -> "附近没有可催熟的目标作物。";
                case "plant" -> "附近没有适合播种的空地，请检查种子、土壤和水源。";
                case "farm" -> "附近没有更多成熟作物或适合补种的空田。";
                default -> "附近没有更多成熟作物。";
            }:obstacle;
            return finish(-1,why);
        }
        var best=choices.values().stream().min(Comparator.comparingDouble(this::priority)).orElseThrow();
        choices.remove(best.pos);start(best);return 0;
    }
    int tick(){
        if(stopped)return result;
        if(++elapsed>20*60*12)return finish(-1,"作业已达到 12 分钟时限。");
        if(!bot.method_5805()||bot.method_51469()!=world||bot.field_13974.method_14257()!=class_1934.field_9215
            ||bot.method_5765()||bot.method_5809()||bot.method_5799()||bot.method_6032()<hp
            ||bot.field_7512!=bot.field_7498 || bot.method_5707(center(origin))>32*32)
            return finish(-1,"假人受伤、离开作业区或当前无法安全操作。");
        if(elapsed==1){
            if(!OPS.contains(op)||(!excavating()&&!wanted.equals("*")&&!CROPS.containsKey(wanted)))
                return finish(-1,"不支持这个作业或作物名称。");
            if(op.equals("mine")&&!wanted.equals("*")&&!matchesMine(wanted,wanted))return finish(-1,"不支持这种矿石或石材。");
            if(op.equals("gather")&&!wanted.equals("logs")&&!looseOrLog(wanted))return finish(-1,"不支持这种采集材料。");
            if(op.equals("dig")&&focus==null)return finish(-1,"请指定假人 24 格以内的一个方块。");
            if(op.equals("plant")&&(seeds.isEmpty()||!wanted.equals("*")&&!seeds.contains(wanted)))return finish(-1,"背包中缺少对应的种子或种植物品。");
            if(op.equals("bonemeal")&&slot("bone_meal")<0)return finish(-1,"背包里没有骨粉。");
        }
        if(scan<VOLUME){scanBatch();return 0;}
        if(collecting)return collect();
        return job==null?next():work();
    }
    private String progress(){
        String label=switch(op){
            case "mine" -> "采掘";
            case "dig" -> "挖掘";
            case "gather" -> "采集";
            case "plant" -> "播种";
            case "bonemeal" -> "使用骨粉";
            case "farm" -> "农田作业";
            default -> "收获";
        };
        return label+" "+done+"/"+goal+(tilled>0?"，锄地 "+tilled+" 格":"")+(replanted>0?"，补种 "+replanted+" 株":"")
            +(excavating()||op.equals("harvest")||op.equals("farm")?"，捡入背包 "+picked+" 件":"")
            +(skipped>0?"，跳过 "+skipped+" 处":"")+"。";
    }
    String reason(){return message.isEmpty()?progress():message;}
    private int finish(int status,String why){
        message=progress()+why;result=status;stop();return result;
    }
    void stop(){
        if(stopped)return;
        stopped=true;if(result==0)result=-1;
        abort();nav.stop();
        pack.stopMovement().setSneaking(sneak);
        if(inv.field_7545!=originalSlot)pack.setSlot(originalSlot+1);
    }
}
