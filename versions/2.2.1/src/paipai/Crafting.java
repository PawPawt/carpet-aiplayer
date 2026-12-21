package paipai;

import net.minecraft.*;
import java.util.*;

/** Plans against a private inventory image using the running server's actual crafting recipes. */
final class Crafting {
    private record Made(class_8786<class_3955> entry, List<class_1799> inputs, class_1799 output) {}
    private record Need(int slot, class_1856 ingredient, class_1799[] options) {}
    private final class_3222 bot;
    private final class_3218 world;
    private final int side;
    private final boolean planning;
    private final Map<class_1792,List<class_8786<class_3955>>> index = new HashMap<>();
    private final Set<class_1792> path = new HashSet<>();
    private final List<Made> history = new ArrayList<>();
    private final Map<List<class_1792>,class_8786<class_3955>> matches = new HashMap<>();
    private final Map<class_1792,Boolean> reversible = new HashMap<>();
    private Map<String,Integer> deficit = new LinkedHashMap<>();
    private class_1799[] bag;
    private java.util.function.Predicate<String> stocked=x->false;
    private int budget = 16384;
    private boolean noSpace, needsTable, locked;
    private String missingName;

    private Crafting(class_3222 player, int side, boolean planning) {
        this.bot = player;
        this.world = player.method_51469();
        this.side = side;
        this.planning = planning;
        bag = Storage.snapshot(player.method_31548());
        for (var entry : world.method_8433().method_30027(class_3956.field_17545)) {
            var recipe = entry.comp_1933();
            var result = recipe.method_8110(world.method_30349());
            if (result.method_7960() || !result.method_45435(world.method_45162()) || recipe.method_8117().isEmpty()) continue;
            index.computeIfAbsent(result.method_7909(), k -> new ArrayList<>()).add(entry);
        }
    }

    static Map<String,Integer> missing(class_3222 bot, String item, int count) {
        return missing(bot,item,count,x->false);
    }
    static Map<String,Integer> missing(class_3222 bot,String item,int count,java.util.function.Predicate<String> available) {
        if (count < 0 || count > 2304) return null;
        var plan = new Crafting(bot, 3, true);plan.stocked=available;
        if (plan.produce(item, Math.max(1,count)) < Math.max(1,count)) return null;
        return new LinkedHashMap<>(plan.deficit);
    }

    static String run(class_3222 bot, class_2338 table, String item, int count) {
        if (bot.method_7325() || !bot.method_5805()) return "现在无法合成。";
        if (count < 0 || count > 2304) return "合成数量超过背包容量。";
        if (table != null) {
            var w = bot.method_51469();
            if (bot.method_5707(class_243.method_24953(table)) > 64 || !w.method_8505(bot, table)
                    || !w.method_8320(table).method_27852(class_2246.field_9980)) return "工作台已移走或距离太远。";
        }
        var plan = new Crafting(bot, table == null ? 2 : 3, false);
        int made = plan.produce(item, count);
        if (made <= 0 || made < count) {
            String reason = made < 0 ? "找不到可用的工作台合成配方" :
                    plan.budget <= 0 ? "配方分支过多，请拆成几步合成" :
                    plan.noSpace ? "背包没有足够空间放成品和剩余容器" :
                    plan.locked ? "当前世界限制合成，我还没有解锁所需配方" :
                    plan.needsTable ? "需要靠近工作台使用 3×3 合成" :
                    plan.missingName == null ? "材料不足或配方不匹配" : "材料不足，缺少可用的" + plan.missingName;
            return reason + "，未消耗材料。";
        }
        Storage.commit(bot.method_31548(), plan.bag);
        for (var step : plan.history) {
            step.output.method_7982(plan.world, bot, step.output.method_7947());
            var result = new class_1731();
            result.method_7662(step.entry);
            result.method_7664(bot, step.inputs);
        }
        bot.field_7512.method_7623();
        String label = "planks".equals(item) ? "木板" : plan.history.get(plan.history.size()-1).output.method_7909().method_7848().getString();
        return "OK 已合成 " + label + " × " + made + "，共完成 " + plan.history.size() + " 次合成。";
    }

    private int produce(String item, int count) {
        var targets = new ArrayList<class_1792>();
        if ("planks".equals(item) || "minecraft:planks".equals(item)) {
            var types = class_1856.method_8106(class_3489.field_15537).method_8105();
            for (var type : types) if (index.containsKey(type.method_7909())) targets.add(type.method_7909());
        } else {
            var target = Storage.resolve(item);
            if (target != null && index.containsKey(target)) targets.add(target);
        }
        if (targets.isEmpty()) return -1;
        int total = 0;
        while ((count == 0 || total < count) && budget > 0 && total < 2304) {
            int n = 0;
            if (planning && targets.size() == 1) {
                var type = targets.get(0);
                String id = key(type);
                if (id.endsWith("_ingot") && bestCost(type) > 0 && reversible(type)) {
                    deficit.merge(id, count - total, Integer::sum);
                    return count;
                }
            }
            if (targets.size() > 1) {
                targets.sort(Comparator.comparingInt(this::bestCost));
                if (planning && bestCost(targets.get(0)) > 0) {
                    // Any standard log works when the caller asked for ordinary planks.
                    deficit.merge("logs", (count - total + 3) / 4, Integer::sum);
                    return count;
                }
            }
            for (var target : targets) {
                n = make(target);
                if (n > 0) break;
            }
            if (n == 0) break;
            total += n;
        }
        return total;
    }

    private static String key(class_1792 item) {
        var id = class_7923.field_41178.method_10221(item);
        return id.method_12836().equals("minecraft") ? id.method_12832() : id.toString();
    }

    private boolean usable(class_1799 s) {
        // Keep named, damaged, enchanted or otherwise customized stacks intact.
        return !s.method_7960() && !path.contains(s.method_7909()) &&
                (!s.method_7985() || class_1799.method_31577(s, s.method_7909().method_7854()));
    }

    private class_1799 take(class_1856 ingredient) {
        int best = -1;
        for (int i = 0; i < bag.length; i++) {
            var s = bag[i];
            if (usable(s) && ingredient.method_8093(s) && (best < 0 || s.method_7947() < bag[best].method_7947())) best = i;
        }
        if (best < 0) return class_1799.field_8037;
        var s = bag[best];
        bag[best] = s.method_7947() == 1 ? class_1799.field_8037 : s.method_46651(s.method_7947()-1);
        return s.method_46651(1);
    }

    private int cost(class_8786<class_3955> entry) {
        int absent = 0;
        int[] used = new int[bag.length];
        for (var ingredient : entry.comp_1933().method_8117()) {
            if (ingredient.method_8103()) continue;
            boolean have = false;
            for (int i = 0; i < bag.length; i++) {
                var s = bag[i];
                if (s.method_7947() <= used[i] || !usable(s) || !ingredient.method_8093(s)) continue;
                used[i]++;
                have = true;
                break;
            }
            if (!have) absent++;
        }
        // Compare shortages per output. For example, two planks make four sticks,
        // while two bamboo make only one. Existing materials always take priority.
        int yield = entry.comp_1933().method_8110(world.method_30349()).method_7947();
        return absent == 0 ? 0 : Math.max(1, absent * 64 / Math.max(1, yield));
    }
    private int bestCost(class_1792 type) {
        int best = Integer.MAX_VALUE;
        for (var entry : index.getOrDefault(type, List.of())) best = Math.min(best, cost(entry));
        return best;
    }

    private int make(class_1792 type) {
        if (budget <= 0 || path.size() >= 12 || !index.containsKey(type) || !path.add(type)) return 0;
        try {
            var choices = new ArrayList<>(index.get(type));
            if (choices.size() > 1) choices.sort(Comparator.comparingInt(this::cost));
            for (var entry : choices) {
                if (--budget < 0) return 0;
                if (!entry.comp_1933().method_8113(side, side)) { needsTable = true; continue; }
                if (!planning && !new class_1731().method_7665(world, bot, entry)) { locked = true; continue; }
                var original = bag;
                var prior = deficit;
                int historySize = history.size();
                bag = bag.clone();
                if (planning) deficit = new LinkedHashMap<>(prior);
                int made = assemble(entry, type);
                if (made > 0) return made;
                bag = original;
                deficit = prior;
                history.subList(historySize, history.size()).clear();
            }
            return 0;
        } finally { path.remove(type); }
    }

    private int assemble(class_8786<class_3955> entry, class_1792 type) {
        var recipe = entry.comp_1933();
        var ingredients = recipe.method_8117();
        var stacks = class_2371.method_10213(side*side, class_1799.field_8037);
        int width = recipe instanceof class_1869 shaped ? shaped.method_8150() : side;
        if (width <= 0 || width > side || ingredients.size() > width*side) return 0;
        List<Need> needs = new ArrayList<>();
        for (int i = 0; i < ingredients.size(); i++) {
            var in = ingredients.get(i);
            if (!in.method_8103()) needs.add(new Need((i/width)*side+i%width, in, in.method_8105()));
        }
        if (needs.isEmpty()) return 0;
        // Reserve narrow matches and existing ingredients before converting any raw materials.
        needs.sort(Comparator.comparingInt(n -> n.options.length));
        for (var need : needs) stacks.set(need.slot, take(need.ingredient));
        for (var need : needs) {
            if (!stacks.get(need.slot).method_7960()) continue;
            var ingredient = supply(need);
            if (ingredient.method_7960()) return 0;
            stacks.set(need.slot, ingredient);
        }
        var grid = new class_1715(bot.field_7512, side, side, stacks);
        if (!recipe.method_8115(grid, world)) return 0;
        if (!planning) {
            // Match the same winning recipe a real crafting screen would select for this grid.
            var signature = stacks.stream().map(class_1799::method_7909).toList();
            var winner = matches.computeIfAbsent(signature, k -> world.method_8433()
                    .method_8132(class_3956.field_17545, grid, world).orElse(null));
            if (winner == null || !winner.comp_1932().equals(entry.comp_1932())) return 0;
        }
        var output = recipe.method_8116(grid, world.method_30349());
        if (output.method_7960() || !output.method_31574(type) || !output.method_45435(world.method_45162())) return 0;
        var remainder = recipe.method_8111(grid);
        for (var s : remainder) if (!put(s)) return 0;
        if (!put(output)) return 0;
        if (!planning) history.add(new Made(entry, List.copyOf(stacks), output.method_7972()));
        return output.method_7947();
    }

    private boolean put(class_1799 s) {
        if (s.method_7960() || Storage.insert(bot.method_31548(), bag, s) == s.method_7947()) return true;
        noSpace = true;
        return false;
    }

    private class_1799 supply(Need need) {
        var in = need.ingredient;
        var direct = take(in); // A previous conversion may have yielded extra pieces.
        if (!direct.method_7960()) return direct;
        var options = new ArrayList<class_1792>();
        for (var s : need.options) if (!s.method_7960() && !path.contains(s.method_7909()) && in.method_8093(s)) {
            options.add(s.method_7909());
        }
        if (options.isEmpty()) return class_1799.field_8037;
        var first = options.get(0);
        String group = group(need.options);
        if(planning){
            // Stored intermediates take priority over manufacturing new components.
            for(var candidate:options){
                String id=key(candidate);
                if(stocked.test(id)){
                    deficit.merge(id,1,Integer::sum);
                    return candidate.method_7854();
                }
            }
        }
        // In a shortage report, keep interchangeable raw materials generic. Prefer recipes
        // that can already run, and never ask for iron blocks to make missing iron ingots.
        if (options.size() > 1) options.sort(Comparator.comparingInt(this::bestCost));
        for (var candidate : options) {
            if (budget <= 0) return class_1799.field_8037;
            if (planning && bestCost(candidate) > 0 &&
                    (options.size() > 1 || reversible.computeIfAbsent(candidate, this::reversible))) continue;
            if (make(candidate) > 0) {
                var made = take(in);
                if (!made.method_7960()) return made;
                return class_1799.field_8037;
            }
        }
        if (!planning) {
            if (missingName == null) missingName = "logs".equals(group) ? "原木" : "planks".equals(group) ? "木板" : first.method_7848().getString();
            return class_1799.field_8037;
        }
        if (budget <= 0) return class_1799.field_8037;
        deficit.merge(group == null ? key(first) : group, 1, Integer::sum);
        return first.method_7854(); // synthetic input lives only in the dry-run plan; it is never committed
    }

    private boolean reversible(class_1792 type) {
        for (var entry : index.getOrDefault(type, List.of())) {
            var in = entry.comp_1933().method_8117();
            if (in.isEmpty()) continue;
            var choices = in.get(0).method_8105();
            if (choices.length != 1) continue;
            var source = choices[0].method_7909();
            if (!in.stream().allMatch(i -> i.method_8093(choices[0]))) continue;
            for (var reverse : index.getOrDefault(source, List.of())) {
                var back = reverse.comp_1933().method_8117();
                if (!back.isEmpty() && back.stream().allMatch(i -> i.method_8093(type.method_7854()))) return true;
            }
        }
        return false;
    }

    private static String group(class_1799[] options) {
        if (options.length < 2) return null;
        boolean logs = true, planks = true;
        for (var option : options) {
            logs &= option.method_31573(class_3489.field_15539);
            planks &= option.method_31573(class_3489.field_15537);
        }
        if (logs && options.length == class_1856.method_8106(class_3489.field_15539).method_8105().length) return "logs";
        if (planks && options.length == class_1856.method_8106(class_3489.field_15537).method_8105().length) return "planks";
        return null;
    }
}
