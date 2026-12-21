package paipai;

import net.minecraft.*;
import paipai.Planner.Step;
import java.util.*;

/** Optional sources for Jobs.supply. Planning is read-only. Each return value is one
 * bounded attempt; the caller rechecks the requested inventory count afterwards. */
final class ProductionSources {
    private ProductionSources() {}

    private static final Map<String,String> CROPS = Map.of(
        "wheat_seeds","wheat", "beetroot_seeds","beetroot", "poisonous_potato","potato");
    private static final Map<String,String> SMELT = Map.ofEntries(
        Map.entry("cooked_cod","cod"), Map.entry("cooked_salmon","salmon"),
        Map.entry("cooked_mutton","mutton"), Map.entry("cooked_rabbit","rabbit"),
        Map.entry("dried_kelp","kelp"), Map.entry("green_dye","cactus"),
        Map.entry("lime_dye","sea_pickle"), Map.entry("popped_chorus_fruit","chorus_fruit"),
        Map.entry("netherite_scrap","ancient_debris"), Map.entry("sponge","wet_sponge"),
        Map.entry("terracotta","clay"), Map.entry("smooth_quartz","quartz_block"));
    private static final Map<String,String> ORE = Map.ofEntries(
        Map.entry("raw_iron","iron_ore"), Map.entry("raw_copper","copper_ore"),
        Map.entry("raw_gold","gold_ore"), Map.entry("coal","coal_ore"),
        Map.entry("diamond","diamond_ore"), Map.entry("emerald","emerald_ore"),
        Map.entry("lapis_lazuli","lapis_ore"), Map.entry("redstone","redstone_ore"),
        Map.entry("quartz","nether_quartz_ore"), Map.entry("gold_nugget","nether_gold_ore"));
    private static final Map<String,Set<String>> HOSTILES = Map.ofEntries(
        Map.entry("spider_eye", Set.of("spider","cave_spider")),
        Map.entry("phantom_membrane", Set.of("phantom")),
        Map.entry("magma_cream", Set.of("magma_cube")),
        Map.entry("prismarine_shard", Set.of("guardian")),
        Map.entry("prismarine_crystals", Set.of("guardian")),
        Map.entry("glowstone_dust", Set.of("witch")),
        Map.entry("bone", Set.of("stray","wither_skeleton")),
        Map.entry("string", Set.of("cave_spider")),
        Map.entry("rotten_flesh", Set.of("husk","drowned")));
    private static final Set<String> FLOWERS = Set.of("dandelion","poppy","azure_bluet",
        "blue_orchid","allium","cornflower","lily_of_the_valley","oxeye_daisy",
        "red_tulip","orange_tulip","white_tulip","pink_tulip","brown_mushroom","red_mushroom");
    private static final Set<String> TERRAIN = Set.of("grass_block","dirt","coarse_dirt","podzol",
        "mycelium","moss_block","rooted_dirt","gravel","clay","sand","stone","snow","snow_block",
        "short_grass","tall_grass","fern","large_fern","water","mud","calcite","tuff");
    private static final Map<String,String> POINTED = Map.of(
        "clay_ball","clay", "flint","gravel", "snowball","snow_block", "calcite","calcite");
    private static final List<String> PICKS = List.of("wooden_pickaxe","stone_pickaxe","iron_pickaxe");
    private static final List<String> SHOVELS = List.of("wooden_shovel","stone_shovel","iron_shovel");

    static List<Step> plan(Toolkit t,String item,int amount) {
        if (t==null || item==null || amount<1 || item.isBlank()) return List.of();
        String id=item.startsWith("minecraft:")?item.substring(10):item;
        if (id.contains(":") || id.equals("*") || id.equals("air")) return List.of();
        // Go to this one matching stack. Misc.pickup would sweep every item nearby.
        var stack=t.world.method_8390(class_1542.class,t.bot.method_5829().method_1014(7),
            e->e.method_5805() && !e.method_6977() && e.method_24828() && !e.method_5799()
                && (e.method_24921()==null || e.method_24921()==t.bot)
                && !e.method_6983().method_7938() && FieldWork.item(e.method_6983()).equals(id)
                && t.world.method_8320(e.method_24515()).method_26215()
                && t.bot.method_6057(e)).stream().min(Comparator.comparingDouble(t.bot::method_5858)).orElse(null);
        if (stack!=null && t.inv.method_7376()>=0)
            return List.of(new Step("go","*",1,stack.method_24515().method_10062()),new Step("wait","*",1));
        if (CROPS.containsKey(id)) return List.of(new Step("harvest",CROPS.get(id),1));
        if (SMELT.containsKey(id)) return smelt(t,id,Math.min(64,amount));
        if (id.equals("pufferfish") || id.equals("tropical_fish")) {
            if (usable(t,"fishing_rod")) return List.of(new Step("fish"));
            return tool(t,List.of("fishing_rod"),null);
        }
        if (id.endsWith("_wool")) {
            var nearest=t.world.method_8390(class_1472.class,new class_238(t.bot.method_24515()).method_1009(16,7,16),
                sheep->sheep.method_5805() && sheep.method_27072()).stream()
                .min(Comparator.comparingDouble(t.bot::method_5858)).orElse(null);
            if (nearest==null || !(nearest.method_6633().method_7792()+"_wool").equals(id)) return List.of();
            if (usable(t,"shears")) return List.of(new Step("shear","sheep",1));
            return tool(t,List.of("shears"),null);
        }
        if (ORE.containsKey(id)) {
            String ore=ORE.get(id);
            var p=t.find(b->b.equals(ore)||b.equals("deepslate_"+ore));
            if (p==null || t.d(p)>144) return List.of();
            var state=t.world.method_8320(p);
            if (t.slot(s->s.method_31573(class_3489.field_42614) && durable(s) && s.method_7951(state))<0)
                return tool(t,PICKS,state);
            if (id.equals("gold_nugget")) return List.of(new Step("mine",ore,1));
        }
        if (HOSTILES.containsKey(id)) return defend(t,HOSTILES.get(id));
        if (FLOWERS.contains(id) || POINTED.containsKey(id)) return pointed(t,id);
        return List.of();
    }

    private static boolean durable(class_1799 s) {
        return !s.method_7963() || s.method_7936()-s.method_7919()>=2;
    }
    private static boolean usable(Toolkit t,String key) {
        return t.slot(s->FieldWork.item(s).equals(key) && durable(s))>=0;
    }
    // A tool is a prerequisite only when a complete recipe already exists in the
    // bag, or the exact tool is in storage. Never request ore to make its own pick.
    private static List<Step> tool(Toolkit t,List<String> options,class_2680 state) {
        for (String id:options) {
            var type=Storage.resolve(id);
            if (type==null || t.count(id)>0 || state!=null && !type.method_7854().method_7951(state)) continue;
            if (t.box(id,true,true)!=null) return List.of(new Step("need",id,1));
            var missing=Crafting.missing(t.bot,id,1);
            if (missing!=null && missing.isEmpty()) return List.of(new Step("need",id,1));
        }
        return List.of();
    }

    private static List<Step> smelt(Toolkit t,String output,int count) {
        String raw=SMELT.get(output);
        // Workshop accepts an explicit raw input unless the ID is already one of
        // its product aliases. Confirm the live world's recipe and its actual yield.
        if (Workshop.RAW.containsKey(raw) || t.find("furnace"::equals)==null) return List.of();
        var type=Storage.resolve(raw);
        if (type==null) return List.of();
        var recipe=t.world.method_8433().method_8132(class_3956.field_17546,new class_1277(type.method_7854()),t.world);
        if (recipe.isEmpty()) return List.of();
        var result=recipe.get().comp_1933().method_8110(t.world.method_30349());
        if (!FieldWork.item(result).equals(output) || result.method_7960()) return List.of();
        int n=Math.min((count+result.method_7947()-1)/result.method_7947(),type.method_7854().method_7914());
        if (t.count(raw)==0) {
            if (t.box(raw,true,true)!=null || Set.of("cod","salmon","ancient_debris").contains(raw))
                return List.of(new Step("need",raw,n));
            return List.of();
        }
        n=Math.min(n,t.count(raw));
        int duration=recipe.get().comp_1933().method_8167()*n;
        var fuels=class_2609.method_11196();
        for (String fuel:List.of("coal","charcoal","coal_block","dried_kelp_block","blaze_rod","bamboo","stick")) {
            int heat=fuels.getOrDefault(Storage.resolve(fuel),0);
            if (heat>0 && heat*Math.min(64,t.count(fuel))>=duration) return List.of(new Step("smelt",raw,n));
        }
        return List.of(new Step("need","coal",(duration+1599)/1600));
    }

    // Only react to an unnamed hostile already attacking this bot. Husbandry
    // independently validates reach, weapon, players, line of sight and attack.
    private static List<Step> defend(Toolkit t,Set<String> types) {
        var mobs=t.world.method_8390(class_1308.class,new class_238(t.bot.method_24515()).method_1009(16,7,16),
            e->e instanceof class_1569 && e.method_5805() && e.method_5732() && !e.method_5655());
        mobs.sort(Comparator.comparingDouble(t.bot::method_5858));
        Set<String> seen=new HashSet<>();
        for (var e:mobs) {
            var key=class_7923.field_41177.method_10221(e.method_5864());
            if (key==null || !key.method_12836().equals("minecraft") || !types.contains(key.method_12832())
                || !seen.add(key.method_12832()) || e.method_16914() || e.method_5968()!=t.bot
                || e.method_5858(t.bot)>64 || !t.bot.method_6057(e)) continue;
            if (!t.world.method_8390(class_1309.class,e.method_5829().method_1014(3),
                other->other!=t.bot && other!=e && other.method_5805()).isEmpty()) continue;
            return List.of(new Step("hunt",key.method_12832(),1));
        }
        return List.of();
    }

    // No free-form excavation of terrain, structures or decorations. Accept a
    // single exact crosshair target in a natural patch with no nearby inhabitants.
    private static List<Step> pointed(Toolkit t,String item) {
        var p=t.focus;
        String block=POINTED.getOrDefault(item,item);
        if (p==null || t.d(p)>100 || !t.at(p).equals(block) || !t.world.method_8505(t.bot,p)
            || !t.world.method_8320(p.method_10084()).method_26215()) return List.of();
        if (!t.world.method_8390(class_1309.class,new class_238(p).method_1014(2.5),
            e->e!=t.bot && !(e instanceof class_1657) && e.method_5805()).isEmpty()) return List.of();
        int same=0;
        for (var n:class_2338.method_25996(p,2,1,2)) {
            if (!t.world.method_22340(n)) return List.of();
            var state=t.world.method_8320(n);
            if (state.method_26215()) continue;
            String id=FieldWork.block(state);
            if (state.method_31709() || !TERRAIN.contains(id) && !FLOWERS.contains(id)) return List.of();
            if (id.equals(block)) same++;
        }
        if (POINTED.containsKey(item) && same<3) return List.of();
        if (item.equals("snowball") && t.slot(s->s.method_31573(class_3489.field_42615) && durable(s))<0)
            return tool(t,SHOVELS,t.world.method_8320(p));
        if (item.equals("calcite") && t.slot(s->s.method_31573(class_3489.field_42614) && durable(s))<0)
            return tool(t,PICKS,t.world.method_8320(p));
        return List.of(new Step("dig","*",1,p.method_10062()));
    }
}
