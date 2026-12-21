package paipai;

import java.util.*;
import java.util.function.*;
import net.minecraft.*;
import carpet.fakes.ServerPlayerInterface;
import carpet.helpers.EntityPlayerActionPack;
import java.nio.file.*;
import com.google.gson.*;

/** All mutations happen on the integrated server thread. */
class Toolkit {
    final class_3222 bot;
    final class_3218 world;
    final EntityPlayerActionPack pack;
    final class_1661 inv;
    final class_2338 focus;
    final List<class_2338> boxes=new ArrayList<>();
    private final Map<class_2338,String> labels=new HashMap<>();
    private final Map<String,class_2338> saved=new LinkedHashMap<>();
    private Path file;
    Toolkit(class_3222 b,class_2338 f){
        bot=b;world=b.method_51469();pack=((ServerPlayerInterface)b).getActionPack();inv=b.method_31548();focus=f;
        String dim=world.method_27983().method_29177().toString().replaceAll("[^a-zA-Z0-9_-]","_");
        file=b.method_5682().method_27050(class_5218.field_24188).resolve("carpet-aiplayer").resolve("places-"+dim+".json");
        try{if(Files.isRegularFile(file)&&Files.size(file)<60000)for(var e:JsonParser.parseString(Files.readString(file)).getAsJsonObject().entrySet())saved.put(e.getKey(),class_2338.method_10092(e.getValue().getAsLong()));}catch(Exception ignored){}
    }
    void remember(String name,class_2338 p){if(saved.size()<200||saved.containsKey(name))saved.put(name,p);}
    class_2338 recall(String name){return saved.get(name);}
    boolean save(){
        try{Files.createDirectories(file.getParent());var json=new JsonObject();saved.forEach((k,p)->json.addProperty(k,p.method_10063()));
            var tmp=Files.createTempFile(file.getParent(),"places-",".tmp");Files.writeString(tmp,json.toString());Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);return true;
        }catch(Exception e){return false;}
    }
    static String key(class_1799 s){return class_7923.field_41178.method_10221(s.method_7909()).toString().replaceFirst("^minecraft:","");}
    static String label(String id){var t=Storage.resolve(id);return id.equals("logs")?"原木":id.equals("planks")?"木板":t==null?id:t.method_7848().getString();}
    String at(class_2338 p){if(p==null||!world.method_22340(p))return "";return class_7923.field_41175.method_10221(world.method_8320(p).method_26204()).toString().replaceFirst("^minecraft:","");}
    static boolean container(String b){return b.equals("chest")||b.equals("trapped_chest")||b.equals("barrel")||b.equals("ender_chest")||b.endsWith("shulker_box");}
    double d(class_2338 p){return bot.method_5707(class_243.method_24953(p));}
    class_2338 find(Predicate<String> wanted){
        if(focus!=null&&d(focus)<=32*32&&wanted.test(at(focus)))return focus;
        for(var p:class_2338.method_25996(bot.method_24515(),16,6,16)){
            if(world.method_22340(p)&&!world.method_8320(p).method_26215()&&wanted.test(at(p)))return p.method_10062();
        }
        return saved.values().stream().filter(p->wanted.test(at(p))).min(Comparator.comparingDouble(this::d)).orElse(null);
    }
    String sign(class_2338 pos){
        var text=new StringBuilder();
        for(var dir:class_2350.values()){
            var p=pos.method_10093(dir);
            if(world.method_22340(p)&&world.method_8321(p) instanceof class_2625 sign)
                for(boolean front:new boolean[]{true,false})for(var t:sign.method_49843(front).method_49877(false))text.append(t.getString()).append(" ");
        }
        return text.toString().strip().toLowerCase(Locale.ROOT);
    }
    void scan(){
        var list=new LinkedHashSet<class_2338>();
        for(var p:class_2338.method_25996(bot.method_24515(),15,5,15)){
            if(world.method_22340(p)&&world.method_8320(p).method_31709()&&container(at(p)))list.add(p.method_10062());
            if(list.size()>=80)break;
        }
        for(var e:saved.entrySet())if(e.getKey().startsWith("#")&&container(at(e.getValue())))list.add(e.getValue());
        if(focus!=null&&d(focus)<1024&&container(at(focus)))list.add(focus);
        boxes.clear();labels.clear();boxes.addAll(list);boxes.sort(Comparator.comparingDouble(p->p.equals(focus)?-1:d(p)));
        for(var p:boxes){labels.put(p,sign(p));remember("#"+p.method_10063(),p);}
    }
    String category(String item){
        if(item.matches(".*(?:_log|_wood|_planks|_stem|_sapling|stick|bamboo)$"))return "木材";
        if(item.matches(".*(?:ore|ingot|diamond|emerald|lapis_lazuli|redstone|coal|quartz|raw_.*)$"))return "矿物";
        if(item.matches(".*(?:axe|shovel|hoe|sword|shears|fishing_rod|bow)$"))return "工具";
        if(item.matches(".*(?:boots|helmet|chestplate|leggings|shield|elytra)$"))return "装备";
        var t=Storage.resolve(item);if(t!=null&&t.method_7854().method_19267())return "食物";
        return t instanceof class_1747?"建材":"杂物";
    }
    class_2338 box(String item,boolean take,boolean strict){
        if(!strict&&container(at(focus))&&boxes.contains(focus))return focus;
        class_2338 best=null;double score=-1e12;
        String cat=category(item),name=label(item);
        for(var p:boxes){
            int n=Storage.count(bot,p,item);if(n<0||take&&n==0)continue;
            String t=labels.getOrDefault(p,"");
            boolean named=t.contains(name)||t.contains(item),match=t.contains(cat);
            if(strict&&!named&&!match&&n==0)continue;
            double v=(named?1e8:match?1e7:n>0?1e6:0)-d(p);
            if(v>score){best=p;score=v;}
        }
        return best;
    }
    int count(String id){
        var test=Storage.filter(id);if(test==null)return 0;int sum=0;
        for(var s:inv.field_7547)if(!s.method_7960()&&test.test(s))sum+=s.method_7947();return sum;
    }
    int slot(Predicate<class_1799> pred){for(int i=0;i<36;i++){var s=inv.method_5438(i);if(!s.method_7960()&&pred.test(s))return i;}return -1;}
    boolean select(String item){var f=Storage.filter(item);return f!=null&&select(slot(f));}
    boolean select(int i){
        if(i<0||i>=36)return false;
        if(i>=9){var a=inv.method_5438(i);inv.method_5447(i,inv.method_5438(inv.field_7545));inv.method_5447(inv.field_7545,a);sync();}
        else pack.setSlot(i+1);
        return true;
    }
    void sync(){inv.method_5431();bot.field_7512.method_34252();}
    String give(class_3222 owner,String item,int n){
        if(owner.method_51469()!=world||owner.method_5858(bot)>10||!owner.method_5805()||!owner.method_6057(bot))return "没能走到你身边，物品还在我这里。";
        var test=Storage.filter(item);if(test==null||count(item)<n)return "交付前复核数量不足，缺 "+label(item)+" × "+Math.max(0,n-count(item))+"。";
        var from=Storage.snapshot(inv);var to=Storage.snapshot(owner.method_31548());int left=n;
        for(int i=0;i<from.length&&left>0;i++){
            var s=from[i];if(s.method_7960()||!test.test(s))continue;int want=Math.min(left,s.method_7947());
            int moved=Storage.insert(owner.method_31548(),to,s.method_46651(want));
            left-=moved;from[i]=s.method_7947()==moved?class_1799.field_8037:s.method_46651(s.method_7947()-moved);
        }
        if(left!=0)return "你的背包空间不足，成品仍在我的背包里。";
        Storage.commit(inv,from);Storage.commit(owner.method_31548(),to);sync();owner.field_7512.method_34252();
        return "OK 已交给你 "+label(item)+" × "+n+"。";
    }
    int armor(){
        int changed=0;
        for(var side:List.of(class_1304.field_6169,class_1304.field_6174,class_1304.field_6172,class_1304.field_6166)){
            var cur=bot.method_6118(side);if(!cur.method_7960()&&(class_1890.method_8224(cur)||!(cur.method_7909() instanceof class_1738)))continue;
            double best=rating(cur);int idx=-1;
            for(int i=0;i<36;i++){var s=inv.method_5438(i);
                if(s.method_7909() instanceof class_1738&&class_1309.method_32326(s)==side&&!class_1890.method_8224(s)&&rating(s)>best){
                    best=rating(s);idx=i;}}
            if(idx>=0){var chosen=inv.method_5438(idx);inv.method_5447(idx,cur);bot.method_5673(side,chosen);changed++;}
        }sync();return changed;
    }
    double rating(class_1799 s){return s.method_7909() instanceof class_1738 a?a.method_7687()*100+a.method_26353()*5+(s.method_7936()-s.method_7919())/(double)Math.max(1,s.method_7936()):0;}
    boolean click(class_2338 pos,class_2350 side){
        if(pos==null||!world.method_22340(pos)||!world.method_8505(bot,pos))return false;
        var v=class_243.method_24953(pos).method_43206(side,.499);
        if(bot.method_33571().method_1025(v)>20.25)return false;
        pack.lookAt(v);
        return bot.field_13974.method_14262(bot,world,bot.method_6047(),class_1268.field_5808,new class_3965(v,side,pos,false)).method_23665();
    }
    boolean air(){return bot.field_13974.method_14256(bot,world,bot.method_6047(),class_1268.field_5808).method_23665();}
}

