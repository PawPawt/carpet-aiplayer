package paipai;

import net.minecraft.*;
import java.util.*;
import java.util.stream.Collectors;
import java.util.function.Predicate;

/** Queries only the local client state. Never passes inventory, coordinates or target data to a provider. */
final class LocalInfo {
    private LocalInfo(){}
    static String answer(class_310 mc,String id,String original){
        var p=mc.field_1724;
        var w=mc.field_1687;
        if(p==null||w==null)return "进世界后就能查到。";
        var pos=p.method_24515();
        String dim=dimension(w.method_27983().method_29177().toString());
        var food=p.method_7344();
        return switch(id){
            case "TIME" -> {
                long t=w.method_8532();
                int minutes=(int)((Math.floorMod(t,24000)*60L/1000+360)%1440);
                yield String.format(Locale.ROOT,"游戏内第 %d 天，主世界时间 %02d:%02d。",Math.floorDiv(t,24000)+1,minutes/60,minutes%60);
            }
            case "WEATHER" -> {
                if(!dim.equals("主世界"))yield dim+"不按主世界的天气变化。";
                if(!w.method_8419())yield "现在是晴天。";
                var precipitation=w.method_23753(pos).comp_349().method_48162(pos);
                String area=precipitation==class_1959.class_1963.field_9383?"这里露天会下雪":
                        precipitation==class_1959.class_1963.field_9382?"这里露天会下雨":"这里不会下雨或下雪";
                yield (w.method_8546()?"现在是雷雨天气，":"现在是雨天，")+area+"。";
            }
            case "HEALTH" -> "生命值 "+num(p.method_6032())+"/"+num(p.method_6063())+"（"+num(p.method_6032()/2)+" 颗心）"+
                    (p.method_6067()>0?"，额外吸收 "+num(p.method_6067()):"")+"，饥饿值 "+food.method_7586()+"/20。";
            case "FOOD" -> "饥饿值 "+food.method_7586()+"/20，客户端显示的饱和度 "+num(food.method_7589())+"。";
            case "HAND" -> "主手"+stack(p.method_6047())+"，副手"+stack(p.method_6079())+"。";
            case "POSITION" -> String.format(Locale.ROOT,"%s，X %.2f，Y %.2f，Z %.2f。",dim,p.method_23317(),p.method_23318(),p.method_23321());
            case "DIMENSION" -> "你在"+dim+"。";
            case "BIOME" -> w.method_23753(pos).method_40230().map(k->{
                var key=k.method_29177();
                String lang=key.method_42093("biome");
                return "这里的生物群系是"+(class_1074.method_4663(lang)?class_1074.method_4662(lang):key.toString())+"。";
            }).orElse("这个生物群系没有注册名称。");
            case "FACING" -> "朝"+switch(p.method_5735().method_10151()){
                case "east" -> "东（X 增大）"; case "west" -> "西（X 减小）";
                case "south" -> "南（Z 增大）"; default -> "北（Z 减小）";
            }+"。";
            case "TARGET" -> {
                var hit=mc.field_1765;
                if(hit instanceof class_3966 entity)yield "准星对着"+plain(entity.method_17782().method_5477().getString())+"。";
                if(hit instanceof class_3965 block && hit.method_17783()==class_239.class_240.field_1332){
                    var b=block.method_17777();
                    yield "准星对着"+plain(w.method_8320(b).method_26204().method_9518().getString())+"（"+
                            b.method_10263()+"，"+b.method_10264()+"，"+b.method_10260()+"）。";
                }
                yield "准星范围内没指到方块或实体。";
            }
            case "LIGHT" -> "脚边亮度 "+w.method_22339(pos)+"，方块光 "+w.method_8314(class_1944.field_9282,pos)+
                    "，天空光 "+w.method_8314(class_1944.field_9284,pos)+"。";
            case "INVENTORY" -> inventory(p.method_31548());
            case "COUNT" -> count(p.method_31548(),original);
            case "XP" -> {
                int need=p.method_7349();
                yield "经验等级 "+p.field_7520+"，升到下一级还差约 "+Math.max(0,need-Math.round(need*p.field_7510))+" 点经验。";
            }
            case "ARMOR" -> {
                String gear=p.method_31548().field_7548.stream().filter(i->!i.method_7960()).map(LocalInfo::stack).collect(Collectors.joining("、"));
                yield "护甲值 "+p.method_6096()+"，"+(gear.isEmpty()?"当前没有装备护甲":gear)+"。";
            }
            case "EFFECTS" -> {
                var effects=p.method_6026();
                String list=effects.stream().limit(8).map(e->{
                    int sec=(e.method_5584()+19)/20;
                    String duration=e.method_48559()?"无限":String.format(Locale.ROOT,"%d:%02d",sec/60,sec%60);
                    return plain(e.method_5579().method_5560().getString())+" "+(e.method_5578()+1)+" 级（"+duration+"）";
                }).collect(Collectors.joining("、"));
                yield list.isEmpty()?"目前没有状态效果。":list+(effects.size()>8?"等 "+effects.size()+" 种效果":"")+"。";
            }
            default -> null;
        };
    }
    private static String plain(String s){
        String t=s.replaceAll("§.|[\\p{Cc}\\p{Cf}]","").strip();
        return t.codePointCount(0,t.length())>25?t.substring(0,t.offsetByCodePoints(0,25))+"…":t;
    }
    private static String num(float f){return String.format(Locale.ROOT,"%.2f",f).replaceFirst("\\.?0+$","");}
    private static String dimension(String key){
        return switch(key){
            case "minecraft:overworld" -> "主世界";
            case "minecraft:the_end" -> "末地";
            case "minecraft:the_nether" -> "下界";
            default -> key;
        };
    }
    private static String stack(class_1799 i){
        if(i.method_7960())return "空着";
        String label=plain(i.method_7964().getString());
        if(i.method_7963())return label+"（耐久 "+(i.method_7936()-i.method_7919())+"/"+i.method_7936()+"）";
        return label+" × "+i.method_7947();
    }
    private static String inventory(class_1661 inv){
        int free=0;
        Map<String,Integer> total=new LinkedHashMap<>();
        for(var s:inv.field_7547){
            if(s.method_7960()){free++;continue;}
            total.merge(plain(s.method_7964().getString()),s.method_7947(),Integer::sum);
        }
        String top=total.entrySet().stream().sorted(Map.Entry.<String,Integer>comparingByValue().reversed()).limit(5)
            .map(e->e.getKey()+" × "+e.getValue()).collect(Collectors.joining("、"));
        return "背包和快捷栏还有 "+free+"/"+inv.field_7547.size()+" 个空格"+(top.isEmpty()?"":"，数量较多的有"+top)+"。";
    }
    private static final Map<String,class_6862<class_1792>> groups=Map.ofEntries(
        Map.entry("原木",class_3489.field_15539),Map.entry("木头",class_3489.field_15539),Map.entry("木板",class_3489.field_15537),
        Map.entry("树苗",class_3489.field_15528),Map.entry("树叶",class_3489.field_15558),Map.entry("羊毛",class_3489.field_15544),
        Map.entry("斧头",class_3489.field_42612),Map.entry("镐子",class_3489.field_42614),Map.entry("铲子",class_3489.field_42615),
        Map.entry("锄头",class_3489.field_42613),Map.entry("鱼类",class_3489.field_15527));
    private static String count(class_1661 inv,String raw){
        String q=raw.toLowerCase(Locale.ROOT).replaceAll("[\\p{P}\\p{Z}\\s]","")
            .replace("末影珠","末影珍珠").replace("末影珍珠子","末影珍珠")
            .replace("小黑珍珠","末影珍珠").replace("圆石头","圆石").replace("鹅卵石","圆石");
        // Resolve the longest match against the registered item names, even when the count is zero.
        String key="";
        Predicate<class_1799> filter=null;
        for(var group:groups.entrySet()){
            String label=group.getKey();
            if(label.length()>key.length()&&q.contains(label)){
                key=label;filter=s->s.method_31573(group.getValue());
            }
        }
        for(var item:class_7923.field_41178){
            String label=item.method_7848().getString();
            if(label.length()<=key.length() || label.isBlank() || !q.contains(label.toLowerCase(Locale.ROOT)))continue;
            key=label;filter=s->s.method_31574(item);
        }
        if(filter==null)return "请说出要统计的物品名，比如「背包里有几颗末影珍珠」。";
        int n=0;
        for(var s:inv.field_7547)if(!s.method_7960()&&filter.test(s))n+=s.method_7947();
        for(var s:inv.field_7544)if(!s.method_7960()&&filter.test(s))n+=s.method_7947();
        return "背包、快捷栏和副手中，"+plain(key)+"共 "+n+" 个。";
    }
}
