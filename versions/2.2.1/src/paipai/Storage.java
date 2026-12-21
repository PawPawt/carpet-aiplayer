package paipai;

import net.minecraft.*;
import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/** Runs on the server thread. Only vanilla storage and the bot's 36 main slots participate. */
final class Storage {
    private Storage() {}
    static class_1792 resolve(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String name = raw.trim().toLowerCase(Locale.ROOT);
        var id = class_2960.method_12829(name);
        var registry = class_7923.field_41178;
        if (id == null) return null;
        if (registry.method_10250(id)) return registry.method_10223(id);
        if (name.contains(":")) return null;
        class_1792 found = null;
        for (var key : registry.method_10235()) {
            if (!name.equals(key.method_12832())) continue;
            if (found != null) return null; // ambiguous bare mod item
            found = registry.method_10223(key);
        }
        return found;
    }

    static Predicate<class_1799> filter(String item) {
        return switch (item == null ? "" : item.trim().toLowerCase(Locale.ROOT)) {
            case "*" -> s -> true;
            case "logs", "minecraft:logs", "#minecraft:logs", "#logs" -> s -> s.method_31573(class_3489.field_15539);
            case "planks", "minecraft:planks", "#minecraft:planks", "#planks" -> s -> s.method_31573(class_3489.field_15537);
            default -> {
                var type = resolve(item);
                yield type == null ? null : s -> s.method_31574(type);
            }
        };
    }

    private static boolean available(class_2621 entity, class_3222 bot) {
        // Do not generate a structure's loot as a side effect of scanning a warehouse.
        return entity.method_54869() == null && entity.method_17489(bot);
    }

    private static class_1263 access(class_3222 bot, class_2338 pos, boolean scan) {
        var world = bot.method_51469();
        if (pos == null || bot.method_7325() || !bot.method_5805() || !world.method_37116(class_1923.method_37232(pos))
                || !world.method_8505(bot, pos) || (!scan && bot.method_5707(class_243.method_24953(pos)) > 64)) return null;
        var state = world.method_8320(pos);
        var entity = world.method_8321(pos);
        if (entity instanceof class_2611 ender && state.method_27852(class_2246.field_10443)) {
            var top = pos.method_10084();
            if (world.method_8320(top).method_26212(world, top) || (!scan && !ender.method_11218(bot))) return null;
            return bot.method_7274(); // Ender inventory belongs to this fake player, never to its owner.
        }
        if (!(entity instanceof class_2621 base) || !available(base, bot)) return null;
        class_1263 inv;
        if (state.method_26204() instanceof class_2281 chest && base instanceof class_2595) {
            boolean pair = state.method_11654(class_2281.field_10770) != class_2745.field_12569;
            if (pair) {
                var other = pos.method_10093(class_2281.method_9758(state));
                if (!world.method_37116(class_1923.method_37232(other)) || !world.method_8505(bot, other) ||
                        !(world.method_8321(other) instanceof class_2595 half) || !available(half, bot)) return null;
            }
            inv = class_2281.method_17458(chest, state, world, pos, false);
            if (pair && !(inv instanceof class_1258)) return null;
        } else if (base instanceof class_3719) {
            inv = base;
        } else if (base instanceof class_2627 shulker && state.method_26204() instanceof class_2480) {
            if (shulker.method_11313() == class_2627.class_2628.field_12065) {
                var extension = class_1606.method_33347(state.method_11654(class_2480.field_11496), 0, .5f)
                        .method_996(pos).method_1011(1.0E-6);
                if (!world.method_18026(extension)) return null;
            }
            inv = base;
        } else return null;
        return inv != null && (scan || inv.method_5443(bot)) ? inv : null;
    }

    /** Planning only. The actual transfer rechecks the loaded block, locks, distance and contents. */
    static int count(class_3222 bot, class_2338 pos, String item) {
        var inv = access(bot, pos, true);
        var test = filter(item);
        if (inv == null || test == null) return -1;
        int n = 0;
        for (int i = 0; i < inv.method_5439(); i++) {
            var s = inv.method_5438(i);
            if (!s.method_7960() && test.test(s)) n += s.method_7947();
        }
        return n;
    }

    // Slot images use copy-on-write. Never adjust a stack from a live inventory in place.
    static class_1799[] snapshot(class_1263 inv) {
        int size = inv instanceof class_1661 player ? player.field_7547.size() : inv.method_5439();
        var result = new class_1799[size];
        for (int i = 0; i < size; i++) result[i] = inv.method_5438(i).method_7972();
        return result;
    }

    static void commit(class_1263 inv, class_1799[] slots) {
        for (int i = 0; i < slots.length; i++) {
            if (!class_1799.method_7973(inv.method_5438(i), slots[i])) inv.method_5447(i, slots[i]);
        }
        inv.method_5431();
    }

    static int insert(class_1263 inv, class_1799[] slots, class_1799 input) {
        if (input.method_7960() || (inv instanceof class_2627 && !input.method_7909().method_31568())) return 0;
        int limit = Math.min(input.method_7914(), inv.method_5444());
        int left = input.method_7947();
        for (int pass = 0; pass < 2 && left > 0; pass++) {
            for (int i = 0; i < slots.length && left > 0; i++) {
                var s = slots[i];
                if ((pass == 1) != s.method_7960() || !inv.method_5437(i, input)) continue;
                if (!s.method_7960() && (!s.method_7946() || !class_1799.method_31577(s, input))) continue;
                int add = Math.min(left, limit - s.method_7947());
                if (add <= 0) continue;
                slots[i] = input.method_46651(s.method_7947() + add);
                left -= add;
            }
        }
        return input.method_7947() - left;
    }

    private static String inspect(class_1799[] slots, Predicate<class_1799> test) {
        Map<String,Integer> totals = new TreeMap<>();
        int occupied = 0, total = 0;
        for (var s : slots) if (!s.method_7960()) {
            occupied++;
            if (test.test(s)) {
                total += s.method_7947();
                totals.merge(s.method_7909().method_7848().getString(), s.method_7947(), Integer::sum);
            }
        }
        var detail = totals.entrySet().stream().sorted(Map.Entry.<String,Integer>comparingByValue().reversed())
                .limit(8).map(e -> e.getKey() + "×" + e.getValue()).collect(Collectors.joining("、"));
        return "OK 容器占用 " + occupied + "/" + slots.length + " 格，匹配 " + total + " 件" +
                (detail.isEmpty() ? "" : "，" + detail + (totals.size() > 8 ? "等 " + totals.size() + " 种" : "")) + "。";
    }

    static String run(class_3222 bot, class_2338 chest, String op, String item, int count) {
        if (count < 0) return "数量不能为负。";
        var box = access(bot, chest, false);
        if (box == null) return "无法使用这个容器。请检查距离、遮挡、锁和未开启的战利品箱。";
        var contents = snapshot(box);
        if ("sort".equals(op)) {
            var packed = new class_1799[contents.length];
            Arrays.fill(packed, class_1799.field_8037);
            Arrays.sort(contents, Comparator.comparing(s -> class_7923.field_41178.method_10221(s.method_7909()).toString()));
            for (var s : contents) {
                if (!s.method_7960() && insert(box, packed, s) != s.method_7947()) return "有物品无法按堆叠规则归位，容器保持原样。";
            }
            commit(box, packed);
            return "OK 已按物品 ID 排序并合并相同堆叠，使用 " +
                    Arrays.stream(packed).filter(s -> !s.method_7960()).count() + "/" + packed.length + " 格。";
        }
        boolean inspect = "inspect".equals(op);
        var test = filter(inspect && (item == null || item.isBlank()) ? "*" : item);
        if (test == null) return "没有找到这个物品，请检查物品 ID。";
        if (inspect) return inspect(contents, test);
        boolean deposit = "deposit".equals(op);
        if (!deposit && !"withdraw".equals(op)) return "无法识别容器操作。";
        var player = bot.method_31548();
        var bag = snapshot(player);
        var from = deposit ? bag : contents;
        var to = deposit ? contents : bag;
        int moved = 0, matched = 0;
        for (int i = 0; i < from.length && (count == 0 || moved < count); i++) {
            var s = from[i];
            if (s.method_7960() || !test.test(s)) continue;
            matched += s.method_7947();
            int want = count == 0 ? s.method_7947() : Math.min(s.method_7947(), count - moved);
            int n = insert(deposit ? box : player, to, s.method_46651(want));
            if (n > 0) {
                from[i] = n == s.method_7947() ? class_1799.field_8037 : s.method_46651(s.method_7947() - n);
                moved += n;
            }
        }
        if (matched == 0) return (deposit ? "我的背包" : "容器") + "里没有匹配的物品。";
        if (count > 0 && matched < count) return "只找到 " + matched + " 件，未移动物品。";
        if (moved == 0 || moved < count) return "目标空间不足或物品不能放入，未移动物品。";
        commit(player, bag);
        commit(box, contents);
        bot.field_7512.method_7623();
        return "OK 已" + (deposit ? "存入 " : "取出 ") + moved + " 件物品" +
                (count == 0 && moved < matched ? "，另有 " + (matched - moved) + " 件无法放入" : "") + "。";
    }
}
