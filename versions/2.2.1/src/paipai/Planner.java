package paipai;

import java.util.*;
import java.util.regex.*;
import net.minecraft.*;

/** Local grammar and strict boundary for model-suggested steps. No game or OS commands. */
final class Planner {
    record Step(String op,String item,int n,class_2338 pos) {
        Step(String op,String item,int n){this(op,item,n,null);}
        Step(String op){this(op,"*",1,null);}
        String encode(){
            if(pos!=null)return op+" "+pos.method_10263()+" "+pos.method_10264()+" "+pos.method_10260();
            if(SIMPLE.contains(op))return op;
            return op+" "+item+" "+n;
        }
    }
    static final Set<String> SIMPLE=Set.of("follow","come","sort","inspect","wear","sleep","fish","shear","milk","drink","irrigate","torch","store","portal","swim","dive","glide","shield","pickup","escape");
    static final Set<String> POS=Set.of("go","boat","rail","bridge","tunnel","fly");
    static final Set<String> ITEMS=Set.of("mine","gather","plant","bonemeal","farm","harvest","waitcrop","craft","order","get","give","deposit","withdraw","smelt","feed","breed","repair","cut","enchant","brew","smith","equip","eat","restock","hunt","place","use","mark","visit","wait","waystone");
    static boolean verb(String v){return SIMPLE.contains(v)||POS.contains(v)||ITEMS.contains(v);}
    static final String FORMAT="只根据玩家的本轮目标规划。只输出一行，英文动作之间用分号分隔，至多 12 步。不输出解释或斜杠、代码。无可行计划只输出 NONE。动作 go 整数X 整数Y 整数Z；无参数动作 "+SIMPLE+"；动作名 物品ID 数量(1..64) 支持 "+ITEMS+"。ID 用 minecraft 英文物品名或 mod:id。order 是自动按需找仓库及采集原料、制作并交给主人，get 是按需收集并交付，craft 只合成，give 是交付已有物品。最后交货不要重复。传送木碑 waystones:waystone，传送核心 waystones:wooden_warp_stone。不要自作主张增加或扩大目标。";
    private static final Map<String,String> alias=new HashMap<>();
    static {
        for(String pair:List.of("铁矿=iron_ore","煤矿=coal_ore","钻石矿=diamond_ore","金矿=gold_ore","红石矿=redstone_ore","铜矿=copper_ore","木材=logs","树干=logs","木头=logs","原木=logs","木板=planks","木棍=stick","传送木碑=waystones:waystone","木碑=waystones:waystone","传送核心=waystones:wooden_warp_stone","珍珠=ender_pearl","末影珍珠=ender_pearl","铁=iron_ingot","铁锭=iron_ingot","铁斧=iron_axe","铁镐=iron_pickaxe","土豆=potato","小麦种子=wheat_seeds","牛=cow","绵羊=sheep","羊=sheep","猪=pig","鸡=chicken","兔子=rabbit","马=horse","末影人=enderman","僵尸=zombie","全部=*","所有物品=*","所有=*","矿石=*","农作物=*","作物=*","圆石=cobblestone","原石=cobblestone","刷石机=cobblestone","木炭=charcoal","力量药水=strength","速度药水=swiftness","夜视药水=night_vision","治疗药水=healing","水肺药水=water_breathing","抗火药水=fire_resistance","粗制药水=awkward")){
            String[] t=pair.split("=");alias.put(t[0],t[1]);
        }
    }
    static String id(String s){
        s=s.strip().toLowerCase(Locale.ROOT).replaceFirst("^minecraft:","");
        String found=alias.get(s);if(found!=null)return found;
        if(s.matches("[a-z0-9_./-]+(:[a-z0-9_./-]+)?|\\*"))return s;
        String first=null;
        for(var item:class_7923.field_41178){
            if(!item.method_7848().getString().equals(s))continue;
            String key=class_7923.field_41178.method_10221(item).toString().replaceFirst("^minecraft:","");
            if(first!=null&&!first.equals(key))return null;
            first=key;
        }
        return first;
    }
    static Step parse(String cmd){
        try{
            String[] t=cmd.strip().split("\\s+");String op=t[0].toLowerCase(Locale.ROOT);
            if(SIMPLE.contains(op)&&t.length==1)return new Step(op);
            if(POS.contains(op)&&t.length==4){
                int x=Integer.parseInt(t[1]), y=Integer.parseInt(t[2]), z=Integer.parseInt(t[3]);
                if(Math.abs((long)x)>29999980||Math.abs((long)z)>29999980||y< -64||y>319)return null;
                return new Step(op,"*",1,new class_2338(x,y,z));
            }
            if(!ITEMS.contains(op)||t.length>3)return null;
            String item=t.length>=2?t[1]:"*";int n=t.length==3?Integer.parseInt(t[2]):(op.equals("deposit")||op.equals("withdraw"))?0:1;
            if(n<0||n>2304||n==0&&!Set.of("deposit","withdraw").contains(op))return null;
            if(op.equals("mark")||op.equals("visit")||op.equals("waystone")){
                if(!item.matches("[\\p{L}0-9_-]{1,24}"))return null;
            }else{
                String tail=op.equals("mine")&&item.matches(".+:(silk|fortune)")?item.substring(item.lastIndexOf(':')):"";
                item=id(item.substring(0,item.length()-tail.length()));
                if(item==null||item.length()>100)return null;
                if(item.equals("*")&&!Set.of("farm","harvest","plant","waitcrop","bonemeal","mine","feed","breed","deposit","withdraw","wait").contains(op))return null;
                item+=tail;
            }
            return new Step(op,item,n);
        }catch(Exception e){return null;}
    }
    static List<Step> read(String encoded,boolean model){
        if(encoded==null||encoded.length()>1000)return List.of();
        var lst=new ArrayList<Step>();
        for(String t:encoded.split("[;；]",-1)){
            Step st=parse(t);
            if(st==null||lst.size()>=12||model&&(st.n>64||st.n<1||st.item.equals("*")&&ITEMS.contains(st.op)||Set.of("mark","bridge","tunnel","fly","hunt","portal","waystone","store","place","use").contains(st.op)))return List.of();
            lst.add(st);
        }
        return List.copyOf(lst);
    }
    static String show(List<Step> steps){var s=new StringJoiner("; ");for(Step st:steps)s.add(st.encode());return s.toString();}
    private static final String DIGITS="零一二三四五六七八九";
    static String harvested(String item){
        String clean=item.replaceFirst(":(?:fortune|silk)$","");
        if(item.endsWith(":silk"))return clean;
        return switch(clean.replaceFirst("^deepslate_","")){
            case "iron_ore"->"raw_iron";case "gold_ore"->"raw_gold";case "copper_ore"->"raw_copper";
            case "diamond_ore"->"diamond";case "emerald_ore"->"emerald";case "coal_ore"->"coal";
            case "lapis_ore"->"lapis_lazuli";case "redstone_ore"->"redstone";case "nether_quartz_ore"->"quartz";
            case "stone"->"cobblestone";case "deepslate"->"cobbled_deepslate";case "melon"->"melon_slice";default->clean;};
    }
    private static final Pattern QTY=Pattern.compile("^(\\d{1,5}|[一二两三四五六七八九十百]{1,5})(?:个|把|根|颗|组|座|块|份|柄|棵|瓶|件|套|只|条|张|枚|支|株|桶|本|双|朵|片|锭|次|格|粒)?");
    static int number(String raw){
        raw=raw.replace('两','二');
        if(raw.matches("[0-9]+"))return Integer.parseInt(raw);
        int n=0,d=0;for(char ch:raw.toCharArray()){
            if(ch=='十'||ch=='百'){n+=Math.max(d,1)*(ch=='十'?10:100);d=0;}
            else d=DIGITS.indexOf(ch);
        }return n+d;
    }
    static boolean question(String s){return s.matches("(?s).*(?:不许|别去|先别|不要|不用|不能|别帮|别做|禁止|取消|停止|怎么办|怎么|如何|什么材料|为什么|需要多少|能不能|能否|可不可以|假如|如果我|告诉我|教我|[?？吗]).*")||s.strip().startsWith("别");}
    private static final Pattern XYZ=Pattern.compile("^(去|前往|走到|到|游到|跑到|去往|开船到|划船到|乘矿车到|搭桥到|挖隧道到|飞到)(?:坐标|位置)?\\s*[（(]?\\s*(-?\\d+)\\s*[，,\\s]+(-?\\d+)\\s*[，,\\s]+(-?\\d+)\\s*[）)]?$");
    static final String PREFIX="^(?:(?:帮我|帮忙|给我|请你|麻烦你|请|你|我想要|我缺少|我缺|我还差|我差|我想要你|我需要|我想让你|再|先|去|自动|替我|给我去|帮我去|把|将))+";
    static String clean(String raw){return raw.strip().replaceFirst("[。！!吧呀]+$","").replaceFirst("^(?:麻烦你|你能帮我|请你|帮我|请|你|先|再)+","").strip();}
    static List<Step> local(String raw){
        if(raw==null||raw.isBlank()||raw.length()>300||question(raw))return List.of();
        if(clean(raw).matches("(?:去|自动|去自动|给我)?(?:收|收割|收获)(?:一下|附近的|附近|成熟的)?(?:庄稼|农作物|作物)(?:吧|一下)?"))return List.of(new Step("harvest","*",64));
        String s=clean(raw).replace("一共要","我需要").replace("我现在需要","我需要").replace("我现在缺","我缺").replace("我还缺","我缺").replace("我想要你帮我","帮我").replace("我想让你帮我","帮我").replace("我急需","我需要").replace("给我送来","给我").replace("带回来给我","交给我").replace("然后交到我手上","交给我").replace("做好后交给我","交给我").replace("做好之后给我","交给我").replace("送到我手里","交给我").replace("给我整","帮我做").replace("帮我搞","帮我弄").replace("收割并补种","收割补种").replace("收获并补种","收获补种").replaceAll("(?:[，,]?)(?:如果)?(?:没有材料|材料不够|缺材料|材料不足|缺什么|材料不全)(?:的话)?(?:就)?(?:你)?(?:自己|自行|自动)?(?:去)?(?:收集|找|采集|获取|补齐|弄)(?:材料)?","")
            .replaceAll("[，,]?遇到(?:河流|河|水|山|障碍物|山路)(?:就)?(?:自己|自行|自动)?(?:游过去|游过河|绕过去|绕开)","")
            .replaceAll("(?<=-?\\d)[,，](?=-?\\d)"," ");
        var result=new ArrayList<Step>();
        String[] parts=s.split("(?:[，,；;。]|然后|接着|最后|之后|接下来|接下来再|并且|并(?=把|交|给|送|存|放)|再(?=帮|去|给|把|挖|做|合成|制作|取|收|种|放|存|交|送|整理|烧|回|拿|喂|捡))+");
        Step last=null;
        for(String p:parts){
            p=clean(p);if(p.isEmpty())continue;if(last!=null&&p.matches("(?:给我|交给我|送给我|拿给我|带给我|把成品给我)")){if(!last.op.equals("order")&&!last.op.equals("get"))result.add(new Step("give",last.item,last.n));continue;}
            Matcher xyz=XYZ.matcher(p);
            if(xyz.matches()){
                String action=switch(xyz.group(1)){case "开船到","划船到"->"boat";case "乘矿车到"->"rail";case "搭桥到"->"bridge";case "挖隧道到"->"tunnel";case "飞到"->"fly";default->"go";};
                Step st=parse(action+" "+xyz.group(2)+" "+xyz.group(3)+" "+xyz.group(4));if(st==null)return List.of();result.add(st);continue;
            }
            p=p.replaceAll("\\s+","").replaceFirst(PREFIX,"");
            String simple=switch(p){
                case "跟我","跟我走","跟着我","跟随我","跟上我"->"follow";case "过来","来我身边","到我身边","回来","回到我身边","朝我走过来","走到我旁边","靠近我","走过来","到我这里来","过来一下"->"come";
                case "整理箱子","整理一下箱子","整理仓库","整理这个箱子","合并箱子","整理潜影盒","整理末影箱"->"sort";
                case "查看箱子","查看仓库","打开箱子","看看箱子","查看潜影盒","查看末影箱"->"inspect";
                case "穿装备","穿戴装备","穿上装备","穿上盔甲","穿戴盔甲"->"wear";
                case "睡觉","睡一觉","上床睡觉"->"sleep";case "钓鱼","钓一条鱼"->"fish";case "剪羊毛"->"shear";case "挤奶","挤牛奶"->"milk";
                case "放水","浇水","浇灌","布置水源"->"irrigate";case "插火把","放火把","放置火把"->"torch";
                case "分类存储","分类入库","回仓库卸货","整理背包入库"->"store";case "穿过传送门","进下界","通过下界传送门","进地狱门"->"portal";
                case "游泳","浮上来","上浮"->"swim";case "潜水","下潜"->"dive";case "用鞘翅","滑翔","用鞘翅起飞"->"glide";case "举盾","使用盾牌"->"shield";
                case "捡起来","捡掉落物","收集掉落物","捡东西","拾取掉落物"->"pickup";case "脱困","出来"->"escape";case "喝药水","喝药"->"drink";default->null;};
            if(simple!=null){result.add(new Step(simple));continue;}
            if(p.matches("^(?:等|等待).+(?:长大|成熟|长好)$")){
                String crop=id(p.replaceFirst("^(?:等待|等)","").replaceFirst("(?:长大|成熟|长好)$",""));
                if(crop==null)return List.of();last=new Step("waitcrop",crop,1);result.add(last);continue;
            }
            if(last!=null&&last.op.equals("waitcrop")&&p.matches("(?:收获|收割|收了|收掉)(?:并补种|补种)?")){
                last=new Step(p.contains("补种")?"farm":"harvest",last.item,1);result.add(last);continue;
            }
            if(last!=null&&p.matches("(?:做好的|成品|它们?|东西)?(?:送给我|拿给我|交给我|给我|送过来|交货|放进箱子|存进箱子)")){
                if(!last.op.equals("order")&&!last.op.equals("get"))result.add(new Step(p.contains("箱子")?"deposit":"give",last.item,last.n));continue;
            }
            boolean delivery=p.matches(".*(?:并?交给我|并?给我|送给我|拿给我|送到我这里|送过来|给我送来|带给我)$");
            p=p.replaceFirst("(?:并?交给我|并?给我|送给我|拿给我|送到我这里|送过来|给我送来|带给我)$","");
            String op=null;
            if(p.matches(".+(?:放进|放到|存进|存入|放入|放回)(?:箱子|仓库|木桶|潜影盒|末影箱)(?:里)?$")){
                p=p.replaceFirst("(?:放进|放到|存进|存入|放入|放回)(?:箱子|仓库|木桶|潜影盒|末影箱)(?:里)?$","");op="deposit";
            }else{
                p=p.replaceFirst("^从(?:仓库|箱子|木桶|潜影盒|末影箱)(?:里面|里|中)?","从箱");
                for(String pair:List.of("withdraw=从箱取出|从箱拿出|从箱拿|从箱取|取出|拿出","deposit=存进箱子|存入箱子|存入|存放|存","order=制作|合成|打造|做出|做|造|弄","get=收集|找来|找齐|获取|获得|准备|带来|拿来|带回|拿|找","mine=挖掘|开采|采矿|挖矿|挖|采","waitcrop=等到成熟|等待成熟|等成熟","farm=经营农场|收割补种|收获补种|种田|耕种","harvest=收获|收割|采收","plant=种植|补种|种下|种","bonemeal=使用骨粉催熟|用骨粉催熟|催熟|撒骨粉","smelt=烧制|熔炼|冶炼|烧","feed=喂养|喂","breed=繁殖|配种","repair=修理|修复","cut=切石制作|切石|切割","enchant=附魔","brew=酿造","smith=锻造升级|锻造","equip=装备|拿起|选中|切换到","eat=吃掉|吃","hunt=猎杀|击杀","place=放置|摆放","waystone=使用传送木碑去|使用木碑去|传送到","use=使用","mark=记住这里叫|记住位置|记住","visit=回到|前往|回","restock=仓库补货|补货")){
                    String[] pairParts=pair.split("=");Matcher a=Pattern.compile("^(?:"+pairParts[1]+")").matcher(p);
                    if(a.find()){op=pairParts[0];p=p.substring(a.end());break;}
                }
            }
            if(op==null&&(s.matches("^(?:我想要|我需要|我缺|我还差|我差|给我|我想要你).*")||delivery))op="get";
            if(op==null&&raw.matches("^(?:帮我|请|给|送|带|想要).*")&&delivery)op="get";
            if(op==null)return List.of();
            if(op.equals("order")&&parts.length>1&&!delivery&&!s.matches(".*(?:交给我|送给我|拿给我|给我送来|带给我)$"))op="craft";
            if(op.equals("mine")&&p.equals("矿"))p="*";if(p.isEmpty()&&Set.of("mine","harvest","farm","plant","bonemeal","waitcrop","feed","breed").contains(op))p="*";
            if(op.equals("get")&&p.startsWith("来"))p=p.substring(1);
            String tail="";
            if(op.equals("mine")){
                if(p.contains("精准采集"))tail=":silk";else if(p.contains("时运"))tail=":fortune";
                p=p.replace("精准采集","").replace("时运","");
            }
            for(String noun:p.split("以及|和|、")){
                Matcher q=QTY.matcher(noun);int n=op.equals("deposit")||op.equals("withdraw")?0:1;
                if(q.find()&&(id(noun)==null||noun.matches("^[0-9].*"))){n=number(q.group(1))*(q.group().endsWith("组")?64:1);noun=noun.substring(q.end());}
                if(noun.isEmpty())return List.of();
                Step st=parse(op+" "+noun+tail+" "+n);if(st==null)return List.of();
                result.add(st);last=(op.equals("mine")||op.equals("harvest"))?new Step(op,harvested(st.item),n):st;
                if(delivery&&!op.equals("order")&&!op.equals("get"))result.add(new Step("give",last.item,n));
            }
        }
        return result.size()<=12?List.copyOf(result):List.of();
    }
}



