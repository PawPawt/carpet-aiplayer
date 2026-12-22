package paipai;

import java.util.regex.*;
import java.util.Locale;

/** Interpret the player's own words, never agent-generated text or world events. */
final class SpokenTasks {
    enum Kind { TREE, PICKUP, CROP, FETCH, ASK, OTHER }
    record Intent(Kind kind,String wood,int times,String canonical,String reason) {}
    private static final String N="[零一二两三四五六七八九十百0-9]+";
    private static final Pattern TIMES=Pattern.compile("("+N+")(?:轮|遍|回|次|趟)");
    private static final Pattern SPECIES=Pattern.compile("深色橡木|金合欢|橡木|白桦|樱花|云杉|丛林|红树");
    static final Pattern FETCH=Pattern.compile("("+N+")(?:块|个|根|枚|颗|把|支)?(铁锭|金锭|铜锭|钻石|煤炭|火把|圆石|红石粉|苹果|面包|木棍)");
    private static final String CLASSIFY="""
        判断游戏中玩家指令的目标。仅输出一个英文标签。不要回答问题，不写代码。
        FOREST 从活树收原木、存箱并补种。GROUND 只捡掉落物入箱。
        FARM 收成熟作物再播种。DELIVER 从容器取指定数量给玩家。
        如果是否下达命令不明确、含否定、只是询问、涉及其他操作，输出 OTHER。
        """;
    static String clean(String msg){
        return msg.replaceAll("[\\s，,、。!！；;：:]","")
            .replace("金合欢木","金合欢").replace("相思木","金合欢")
            .replace("箱儿","箱子").replace("储物柜","箱子");
    }
    private static boolean has(String t,String pattern){return Pattern.compile(pattern).matcher(t).find();}
    private static Intent clarify(String reason){return new Intent(Kind.ASK,"",-1,"",reason);}
    private static final Intent OTHER=new Intent(Kind.OTHER,"",-1,"","");
    static Intent parse(String input,boolean infer) throws InterruptedException {
        String t=clean(input);
        if(t.length()>200||t.isEmpty())return OTHER;

        boolean box=has(t,"箱|木桶");
        boolean crop=has(t,"小麦|胡萝卜|马铃薯|土豆|甜菜根");
        boolean logs=has(t,"树|伐木|原木|木材|木头|木料|林场|木场");
        boolean loop=has(t,"循环|不停|一直|反复|重复|持续|每次|每当|一轮接一轮|周而复始|直到|照此|照旧|来回|接着干|一遍遍|长.{0,3}再砍|长.{0,3}再来")||TIMES.matcher(t).find();
        boolean sow=has(t,"种|栽|补苗|补回|插苗|埋苗|补一棵|树苗.{0,3}(?:放|插|埋)|下苗|播回|播种");
        boolean ground=has(t,"掉落|落地|地上|地面|散落|地皮");
        boolean deposit=box&&has(t,"存|放|装|入箱|收进|收回|送进|塞|归箱|丢进|扔进|搁|码进|堆进|丢箱|收纳|进箱|收到|攒|收集到|搬到|扔到");
        if(!box&&!crop)return OTHER;
        if(has(t,"[0-9]{7,}"))return clarify("物品数量或轮数太大，请核对后再说。");
        if(has(t,"你会|你能|能做|能帮忙吗|什么|为啥|为何|为什么|能否|怎么|如何|吗|[?？]|是否|示例|举例|教程|假设|假如|如果|能不能|可不可以|告诉我|教我|代码|命令|之前|刚才|上次|解释|演示|想问|听说|说说|支持|有没有|「|」|“|”|[\"<>]"))return OTHER;
        if(has(t,"合成|做一|做个|配方|打个|制作|造个|制造|盖房|建造|加工|木板|炭窑|烧成"))return OTHER;
        var wood=SPECIES.matcher(t);
        String species=wood.find()?wood.group():"";
        while(wood.find())if(!wood.group().equals(species))return clarify("这次有多种树，请分别指定要处理的树种和轮数。");
        boolean noChop=has(t,"(?:不要|不许|禁止|别|不用|不准|不能|不)(?:再|去|动|乱)?(?:砍|伐|碰树|动树)|只(?:要|许)?(?:捡|拾|收集地上)");
        String rest=t.replaceAll("(?:不要|不许|禁止|别|不用|不准|不能|不)(?:再|去|动|乱)?(?:砍树?|伐木|碰树|动树)","");
        if(has(rest.replace("不停","").replace("不要停",""),"不|无须|禁止|取消|停止|暂停|先别|别|放弃|莫|不能|拒绝|严禁")){
            if(logs&&box&&(sow||loop||ground))return clarify("这句话有限制条件，我还没确认能全部遵守，没有动树和箱子。");
            return OTHER;
        }
        if(has(t,"左边|右边|坐标|指定|[第][一二三四0-9]|只在|附近的房|拆|砸|挖掉|红石机|骨粉|清空|丢弃|扔掉|仓库里拿|哪棵"))return OTHER;
        if(box&&logs&&!sow&&!loop&&ground&&!has(rest,"砍|伐|锯|收割|手里|背包|身上|给我送|交给我|给别人|取出|拿出|木棍|树苗")
                &&((deposit&&has(t,"捡|拾|收|拿"))||infer&&classify(input,"GROUND"))){
            if(has(t,"[0-9两二三四五六七八九十]|一组|一根|一块"))return clarify("请确认要捡全部掉落的原木，还是指定数量。");
            return new Intent(Kind.PICKUP,species,-1,"","");
        }
        if(ground&&logs&&box&&has(t,"只捡|只收|只拾"))return clarify("只捡掉落物的范围或数量不明确，未动树和箱子。");
        if(noChop&&logs&&box)return clarify("我先不砍树。要收地上的原木，可以说只捡地上的原木放箱子。");
        if(box&&logs&&sow&&!crop&&!ground){
            if(has(t,"直到|满了|装满|够了|凑够|分钟|小时|天亮|天黑|等我|[几多]轮|几次|过会|过一会|先等到|明天|等我说|等一下"))return clarify("我还不能可靠判断这个停止或开始条件。请指定轮数，或说一直循环。");
            if(has(t,"从箱|从木桶|箱子里拿|拿给|交给|给我送|送给|还给|送来|摆放|换成|改种|把箱|连箱|只砍|只收|只种|[0-9一二三四五六七八九十两]+(?:组|根|堆|箱|捆|块)"))return OTHER;
            var times=TIMES.matcher(t);
            int rounds=loop?0:1;
            if(times.find()){
                if(!has(t,"一轮接一轮|一次又一次|一遍又一遍")){
                    rounds=Planner.number(times.group(1));
                    if(rounds<1||rounds>100||times.find())return clarify("请明确做几轮，支持 1 到 100 轮，也可以说一直循环。");
                }
            }else if(has(t,"[0-9两二三四五六七八九十百]"))return clarify("数量是指原木还是轮数？我还没有开始。");

            boolean cut=has(t,"砍|采伐|伐木|砍伐|锯|收割|收集|收取|采集|收木|打木|收树|采木|弄点|撸树|撸木|刷木|打树|收原木");
            if((cut&&deposit)||(infer&&classify(input,"FOREST")))
                return new Intent(Kind.TREE,species,rounds,"","");
        }
        if(crop&&!box&&!loop&&sow&&!logs&&!has(t,"只|留下|留着|给我|送来|拿来|块|[0-9二三四五六七八九十两]")){
            var names=Pattern.compile("小麦|胡萝卜|马铃薯|土豆|甜菜根").matcher(t);
            names.find();String name=names.group();
            if(names.find())return OTHER;
            if(has(t,"收|割|拔|摘|采|刨|薅")||infer&&classify(input,"FARM"))
                return new Intent(Kind.CROP,"",-1,"收割成熟的"+name+"并补种","");
        }
        if(box&&!logs&&!loop&&!sow&&!crop&&has(t,"给我|给咱|送来|送过来|递过来|拿来|送到我|带过来|我这|我身上|给俺")){
            var item=FETCH.matcher(t);
            if(item.find()&&!has(t,"箱子和|别人|给他|给她|给我爸|给我妈|顺便|另外|和|以及|一组|还要|只剩|保留")){
                String amount=item.group(1),material=item.group(2);
                if(item.find()||has(t.replaceFirst(Pattern.quote(amount),"").replace("一下","").replace("一趟",""),N))return clarify("我没分清要取的数量，请把物品和数量一起说。");
                if(Planner.number(amount)<1||Planner.number(amount)>64)return clarify("请指定每次取 1 到 64 件。");
                if(has(t,"拿|取|找|带|递|掏|送|捎|来|搬")||infer&&classify(input,"DELIVER"))
                    return new Intent(Kind.FETCH,"",-1,"从箱子里取出"+amount+"个"+material+"交给我","");
            }
        }
        return OTHER;
    }
    private static boolean classify(String input,String expected)throws InterruptedException{
        if(!LocalModel.ready())return false;
        String label=LocalModel.run(CLASSIFY,input,18).strip().toUpperCase(Locale.ROOT);
        return label.replaceFirst("[。.!！]$","").equals(expected);
    }
}
