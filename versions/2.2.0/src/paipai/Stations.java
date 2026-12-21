package paipai;

import net.minecraft.*;
import java.util.*;
import java.util.function.Predicate;

/** Server-side station operations. Vanilla screen handlers validate input, price and take-result effects. */
final class Stations {
    private final class_3222 bot;
    private final class_3218 world;
    private final class_1661 inv;
    private final class_2338 pos;
    private final class_3914 context;
    private final class_1792 target;
    private final Set<Integer> repaired = new HashSet<>();
    private String failure;
    private int levels, materials, partialRepairs;

    private Stations(class_3222 bot, class_2338 pos, class_1792 target) {
        this.bot = bot;
        this.pos = pos;
        this.target = target;
        world = bot.method_51469();
        inv = bot.method_31548();
        context = class_3914.method_17392(world, pos);
    }

    static String run(class_3222 bot, class_2338 pos, String op, String item, int count) {
        var target = Storage.resolve(item);
        if (target == null) return "找不到指定的物品。";
        if (count < 1 || count > 2304) return "请输入有效数量。";
        if (bot.method_7325() || !bot.method_5805() || pos == null ||
                bot.method_5707(class_243.method_24953(pos)) > 64 || !bot.method_51469().method_8505(bot, pos))
            return "目前无法使用工作站，请检查距离和权限。";
        var job = new Stations(bot, pos, target);
        String action = switch (op) {
            case "repair" -> "修理";
            case "enchant" -> "附魔";
            case "cut" -> "切石";
            case "smith" -> "锻造升级";
            default -> null;
        };
        if (action == null) return "无法识别工作站操作。";
        int done = 0;
        while (done < count) {
            var state = job.world.method_8320(pos);
            int n = switch (op) {
                case "repair" -> state.method_26164(class_3481.field_15486) ? job.repair() : job.fail("需要可用的铁砧。");
                case "enchant" -> state.method_27852(class_2246.field_10485) ? job.enchant() : job.fail("需要可用的附魔台。");
                case "cut" -> state.method_27852(class_2246.field_16335) ? job.cut() : job.fail("需要可用的切石机。");
                case "smith" -> state.method_27852(class_2246.field_16329) ? job.smith() : job.fail("需要可用的锻造台。");
                default -> 0;
            };
            if (n == 0) break;
            done += n;
        }
        if (done == 0) return job.failure;
        bot.field_7512.method_7623();
        return "OK 已" + action + " " + target.method_7848().getString() + " × " + done +
                (job.levels > 0 ? "，消耗 " + job.levels + " 级经验" : "") +
                (job.materials > 0 ? "，消耗 " + job.materials + (op.equals("enchant") ? " 个青金石" : " 份修补材料") : "") +
                "。" + (job.partialRepairs > 0 ? "其中 " + job.partialRepairs + " 件耐久尚未补满。" : "") +
                (done < count ? "未全部完成，" + job.failure : "");
    }

    private int fail(String reason) { failure = reason; return 0; }
    private static boolean ordinary(class_1799 s) {
        return !s.method_7985() || class_1799.method_31577(s, s.method_7909().method_7854());
    }
    private static int find(class_1799[] bag, Predicate<class_1799> filter) {
        for (int i = 0; i < bag.length; i++) if (!bag[i].method_7960() && filter.test(bag[i])) return i;
        return -1;
    }
    private static class_1799 take(class_1799[] bag, int slot, int n) {
        var source = bag[slot];
        var stack = source.method_46651(n);
        bag[slot] = n == source.method_7947() ? class_1799.field_8037 : source.method_46651(source.method_7947()-n);
        return stack;
    }
    private static int available(class_1799[] bag, class_1799 sample) {
        int total = 0;
        for (var s : bag) if (class_1799.method_31577(s, sample)) total += s.method_7947();
        return Math.min(total, sample.method_7914());
    }
    private static void spend(class_1799[] bag, class_1799 sample, int count) {
        for (int i = 0; i < bag.length && count > 0; i++) if (class_1799.method_31577(bag[i], sample)) {
            int n = Math.min(count, bag[i].method_7947());
            take(bag, i, n);
            count -= n;
        }
    }
    private static class_1799 collect(class_1703 handler, int slot, class_3222 bot) {
        return handler.method_7611(slot).method_32753(Integer.MAX_VALUE, Integer.MAX_VALUE, bot);
    }

    private int repair() {
        var bag = Storage.snapshot(inv);
        int i = -1;
        for (int j = 0; j < bag.length; j++) if (!repaired.contains(j) && bag[j].method_31574(target) &&
                bag[j].method_7986() && bag[j].method_7947() == 1) { i = j; break; }
        if (i < 0) return fail("我的主背包里没有需要修理的指定装备。");
        var tool = bag[i];
        int m = find(bag, s -> ordinary(s) && target.method_7878(tool, s));
        if (m < 0) return fail("缺少与这件装备匹配的铁砧修补材料。");
        var h = new class_1706(0, inv, context);
        if (!h.method_7597(bot)) return fail("无法使用铁砧。");
        // Supplying the original name before the first calculation prevents vanilla from clearing it.
        if (tool.method_7938() && !h.method_7625(tool.method_7964().getString())) return fail("铁砧无法保留原名称，已停止。");
        h.method_7611(0).method_53512(tool.method_7972());
        int before = available(bag, bag[m]);
        h.method_7611(1).method_53512(bag[m].method_46651(before));
        int price = h.method_17369();
        var preview = h.method_7611(2).method_7677();
        if (preview.method_7960() || !preview.method_31574(target) || preview.method_7919() >= tool.method_7919() ||
                (tool.method_7938() && !tool.method_7964().equals(preview.method_7964())))
            return fail(price >= 40 ? "铁砧显示过于昂贵。" : "铁砧不接受这组物品。");
        if (!h.method_7611(2).method_7674(bot)) return fail("修理需要 " + price + " 级经验，我当前有 " + bot.field_7520 + " 级。");
        int xp = bot.field_7520;
        var result = collect(h, 2, bot);
        if (result.method_7960()) return fail("铁砧未返回成品。");
        bag[i] = result;
        int used = before - h.method_7611(1).method_7677().method_7947();
        spend(bag, bag[m], used);
        materials += used;
        if (result.method_7986()) partialRepairs++;
        levels += xp - bot.field_7520;
        repaired.add(i);
        Storage.commit(inv, bag);
        return 1;
    }

    private int enchant() {
        var bag = Storage.snapshot(inv);
        int i = find(bag, s -> s.method_31574(target) && s.method_46651(1).method_7923());
        if (i < 0) return fail("没有可在附魔台附魔的指定物品。");
        boolean creative = bot.method_31549().field_7477;
        int m = find(bag, s -> s.method_31574(class_1802.field_8759) && ordinary(s));
        if (m < 0 && !creative) return fail("附魔需要青金石。");
        var h = new class_1718(0, inv, context);
        if (!h.method_7597(bot)) return fail("无法使用附魔台。");
        h.method_7611(0).method_53512(take(bag, i, 1));
        int before = m < 0 ? 0 : available(bag, bag[m]);
        if (m >= 0) h.method_7611(1).method_53512(bag[m].method_46651(before));
        int option = -1;
        for (int a = 2; a >= 0; a--) if (h.field_7808[a] > 0 && (creative ||
                (a+1 <= before && bot.field_7520 >= Math.max(a+1, h.field_7808[a])))) { option = a; break; }
        if (option < 0) return fail("当前经验等级、青金石或可选附魔不足。");
        int place = i;
        if (!bag[i].method_7960()) {
            place = -1;
            for (int j = 0; j < bag.length; j++) if (bag[j].method_7960()) { place = j; break; }
            if (place < 0 && !creative && bag[m].method_7947() <= option+1) place = m;
            if (place < 0) return fail("请留一格背包空间放附魔成品。");
        }
        int xp = bot.field_7520;
        if (!h.method_7604(bot, option)) return fail("附魔台拒绝了当前选项。");
        var result = h.method_7611(0).method_7677();
        if (result.method_7960() || (!result.method_7942() && result.method_31574(target))) return fail("没有生成附魔成品。");
        if (m >= 0) {
            int used = before - h.method_7611(1).method_7677().method_7947();
            spend(bag, bag[m], used);
            materials += used;
        }
        levels += xp - bot.field_7520;
        bag[place] = result.method_7972();
        Storage.commit(inv, bag);
        return 1;
    }

    private int cut() {
        var bag = Storage.snapshot(inv);
        var h = new class_3971(0, inv, context);
        if (!h.method_7597(bot)) return fail("无法使用切石机。");
        Set<class_1792> seen = new HashSet<>();
        for (int i = 0; i < bag.length; i++) {
            var s = bag[i];
            if (s.method_7960() || !ordinary(s) || !seen.add(s.method_7909())) continue;
            h.method_7611(0).method_53512(s.method_46651(1));
            var recipes = h.method_17863();
            for (int k = 0; k < recipes.size(); k++) {
                var recipe = recipes.get(k).comp_1933();
                if (!recipe.method_8110(world.method_30349()).method_31574(target) || !h.method_7604(bot, k)) continue;
                var result = h.method_7611(1).method_7677();
                if (result.method_7960() || !result.method_31574(target) || !result.method_45435(world.method_45162())) continue;
                take(bag, i, 1);
                int amount = result.method_7947();
                if (Storage.insert(inv, bag, result) != amount) return fail("背包没有足够空间放切石成品。");
                if (collect(h, 1, bot).method_7960()) return fail("无法取出切石成品。");
                Storage.commit(inv, bag);
                return amount;
            }
        }
        return fail("没有能切出目标成品的可用原料或配方。");
    }

    private int smith() {
        var bag = Storage.snapshot(inv);
        for (var entry : world.method_8433().method_30027(class_3956.field_25388)) {
            var r = entry.comp_1933();
            if (r instanceof class_8062 || !r.method_8110(world.method_30349()).method_31574(target)) continue;
            var next = bag.clone();
            int t = find(next, s -> ordinary(s) && r.method_48453(s));
            if (t < 0) continue;
            var template = take(next, t, 1);
            int b = find(next, r::method_48454);
            if (b < 0) continue;
            var base = take(next, b, 1);
            int a = find(next, s -> ordinary(s) && r.method_30029(s));
            if (a < 0) continue;
            var extra = take(next, a, 1);
            var h = new class_4862(0, inv, context);
            if (!h.method_7597(bot)) return fail("无法使用锻造台。");
            h.method_7611(0).method_53512(template);
            h.method_7611(1).method_53512(base);
            h.method_7611(2).method_53512(extra);
            var result = h.method_7611(3).method_7677();
            if (result.method_7960() || !result.method_31574(target) || !result.method_45435(world.method_45162())) continue;
            int amount = result.method_7947();
            if (Storage.insert(inv, next, result) != amount) return fail("背包没有空间放升级成品。");
            if (collect(h, 3, bot).method_7960()) return fail("无法取出锻造成品。");
            Storage.commit(inv, next);
            return amount;
        }
        return fail("缺少匹配的锻造模板、基础装备、升级材料或锻造配方。");
    }
}
