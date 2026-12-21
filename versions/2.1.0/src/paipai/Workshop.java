package paipai;
import java.util.*;
import net.minecraft.*;

/** Use actual block-entity ticks. Never clear another player's inputs or generate outputs. */
final class Workshop {
    final Toolkit t;
    final class_2338 pos;
    final String item;
    final int n;
    int ticks,stage;
    String failure="工作站已不可用。",product;
    class_2624 station;
    static final Map<String,String> RAW=Map.ofEntries(Map.entry("iron_ingot","raw_iron"),Map.entry("gold_ingot","raw_gold"),Map.entry("copper_ingot","raw_copper"),Map.entry("glass","sand"),Map.entry("stone","cobblestone"),Map.entry("smooth_stone","stone"),Map.entry("brick","clay_ball"),Map.entry("charcoal","logs"),Map.entry("baked_potato","potato"),Map.entry("nether_brick","netherrack"),Map.entry("cooked_beef","beef"),Map.entry("cooked_chicken","chicken"),Map.entry("cooked_porkchop","porkchop"));
    static final Map<String,String> REAGENT=Map.ofEntries(Map.entry("strength","blaze_powder"),Map.entry("swiftness","sugar"),Map.entry("healing","glistering_melon_slice"),Map.entry("night_vision","golden_carrot"),Map.entry("water_breathing","pufferfish"),Map.entry("fire_resistance","magma_cream"),Map.entry("regeneration","ghast_tear"),Map.entry("leaping","rabbit_foot"),Map.entry("slow_falling","phantom_membrane"),Map.entry("poison","spider_eye"),Map.entry("awkward","nether_wart"));
    Workshop(Toolkit t,class_2338 p,String item,int n){this.t=t;pos=p;this.item=item;this.n=n;}
    private int fail(String m){failure=m;return -1;}
    private boolean valid(boolean brew){
        var e=t.world.method_8321(pos);
        if(!(e instanceof class_2624 c)||(!brew&&!(e instanceof class_2609))||(brew&&!(e instanceof class_2589))||!c.method_5443(t.bot)||!t.world.method_8505(t.bot,pos))return false;
        if(station==null&&c.method_17489(t.bot))station=c;
        return station==c;
    }
    private boolean put(int index,String id,int amount){
        var filter=Storage.filter(id);
        if(filter==null||t.count(id)<amount||!station.method_5438(index).method_7960())return false;
        var bag=Storage.snapshot(t.inv);class_1799 out=class_1799.field_8037;int left=amount;
        for(int i=0;i<bag.length&&left>0;i++){
            var s=bag[i];if(s.method_7960()||!filter.test(s)||s.method_7938()||(!out.method_7960()&&!class_1799.method_31577(s,out)))continue;
            int take=Math.min(left,s.method_7947());out=s.method_46651(out.method_7947()+take);s.method_7934(take);left-=take;
        }
        if(left>0||amount>out.method_7914()||!station.method_5437(index,out))return false;
        Storage.commit(t.inv,bag);station.method_5447(index,out);station.method_5431();t.sync();return true;
    }
    private int take(int first,int last){
        var bag=Storage.snapshot(t.inv);
        for(int i=first;i<=last;i++){
            var s=station.method_5438(i);
            if(Storage.insert(t.inv,bag,s)!=s.method_7947())return fail("背包没有空间，成品保留在工作站。");
        }
        for(int i=first;i<=last;i++)station.method_5447(i,class_1799.field_8037);
        Storage.commit(t.inv,bag);station.method_5431();t.sync();return 1;
    }
    int smelt(){
        if(!valid(false))return -1;
        if(++ticks==1){
            if(n<1||n>64)return fail("单炉数量应在 1～64 之间。");
            if(!station.method_5442())return fail("炉内已有物品，请给我一座空熔炉。");
            String src=RAW.getOrDefault(item,item);
            int index=t.slot(s->Storage.filter(src)!=null&&Storage.filter(src).test(s));
            if(index<0||t.count(src)<n)return fail("缺少待烧制的 "+Toolkit.label(src)+" × "+Math.max(0,n-t.count(src))+"。");
            var input=t.inv.method_5438(index);
            var recipe=t.world.method_8433().method_8132(class_3956.field_17546,new class_1277(input.method_7972()),t.world);
            if(recipe.isEmpty())return fail("这种原料没有匹配的熔炉配方。");
            var result=recipe.get().comp_1933().method_8110(t.world.method_30349());
            product=Toolkit.key(result);
            if(RAW.containsKey(item)&&!product.equals(item))return fail("炉内配方产物与目标不符。");
            int time=recipe.get().comp_1933().method_8167()*n;
            var fuels=class_2609.method_11196();
            String fuel=null;int need=0;
            for(String f:List.of("coal","charcoal","coal_block","dried_kelp_block","blaze_rod","bamboo","stick")){
                int per=fuels.getOrDefault(Storage.resolve(f),0);if(per<=0)continue;
                int cnt=(time+per-1)/per;
                if(cnt<=64&&t.count(f)>=cnt){fuel=f;need=cnt;break;}
            }
            if(fuel==null)return fail("燃料不足，需要约 "+((time+1599)/1600)+" 个煤炭。");
            if(!put(0,Toolkit.key(input),n)||!put(1,fuel,need))return fail("投料未全部完成，已放入的材料留在炉内。");
        }
        if(ticks>n*220+400)return fail("熔炉未按时产出，材料保留在炉中。");
        var out=station.method_5438(2);if(out.method_7947()<n||!station.method_5438(0).method_7960())return 0;
        if(!Toolkit.key(out).equals(product)||out.method_7947()!=n)return fail("炉内产物变化，未取出物品。");
        return take(2,2);
    }
    String potion(class_1799 s){return class_7923.field_41179.method_10221(class_1844.method_8063(s)).method_12832();}
    int brew(){
        if(!valid(true))return -1;
        if(++ticks==1){
            if(n<1||n>3||!REAGENT.containsKey(item))return fail("每轮可酿造 1～3 瓶支持的基础药水。");
            if(!station.method_5442())return fail("需要空酿造台，已有物品未动。");
            int bottles=0;for(var s:t.inv.field_7547)if(Toolkit.key(s).equals("potion")&&potion(s).equals("water"))bottles++;
            if(bottles<n||t.count("nether_wart")<1||t.count("blaze_powder")<(item.equals("strength")?2:1)||t.count(REAGENT.get(item))<1)return fail("需要水瓶、烈焰粉、下界疣及 "+Toolkit.label(REAGENT.get(item))+"。");
            int i=0;for(int k=0;k<36&&i<n;k++){
                var s=t.inv.method_5438(k);if(!Toolkit.key(s).equals("potion")||!potion(s).equals("water"))continue;
                station.method_5447(i++,t.inv.method_5434(k,1));
            }
            if(!put(4,"blaze_powder",1)||!put(3,"nether_wart",1))return fail("投料失败，请检查酿造台。");
        }
        if(ticks>1100)return fail("酿造超时，已放入的材料留在酿造台。");
        if(!station.method_5438(3).method_7960())return 0;
        String now=potion(station.method_5438(0));
        for(int i=1;i<n;i++)if(!now.equals(potion(station.method_5438(i))))return fail("酿造台内容发生变化，未取药。");
        if(now.equals(item))return take(0,n-1);
        if(now.equals("awkward")&&stage++==0&&put(3,REAGENT.get(item),1))return 0;
        return fail("酿造结果未匹配，药水留在酿造台。");
    }
}
