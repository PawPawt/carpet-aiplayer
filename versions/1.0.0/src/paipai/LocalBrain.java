package paipai;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;

/** Small character 1..3-gram TF-IDF nearest-neighbour classifier. Fuzzy matches are read-only. */
final class LocalBrain {
    private record Sample(String id,Map<String,Double> unit){}
    static final Set<String> ACTIONS=Set.of("SPAWN","DISMISS","STOP","CLEAR","LOOK","SNEAK","STAND","LEFT","RIGHT","BACK","UP","DOWN","NORTH","SOUTH","WEST","EAST");
    private static final Map<String,String> lexicon=new LinkedHashMap<>();
    private static final Map<String,Double> idf=new HashMap<>();
    private static final ArrayList<Sample> samples=new ArrayList<>();
    private static final Pattern SLOT=Pattern.compile("(?:切|换|切换|选择|使用|拿)(?:到|至)?(?:快捷栏|物品栏)?第?([1-9一二三四五六七八九])(?:号|个)?(?:格|栏|槽|格子|快捷栏|物品栏|号位)");
    static {
        try(var input=LocalBrain.class.getResourceAsStream("/companion-zh.txt");
            var reader=new BufferedReader(new InputStreamReader(Objects.requireNonNull(input),StandardCharsets.UTF_8))){
            for(String line:reader.lines().toList()){
                if(line.isBlank()||line.startsWith("#"))continue;
                String[] cols=line.split("\\|");
                for(int i=1;i<cols.length;i++)lexicon.put(normalize(cols[i]),cols[0]);
            }
        }catch(IOException e){throw new ExceptionInInitializerError(e);}
        for(String phrase:lexicon.keySet())for(String g:grams(phrase))idf.merge(g,1.0,Double::sum);
        idf.replaceAll((g,n)->Math.log((lexicon.size()+1)/(n+1))+1);
        lexicon.forEach((phrase,id)->{if(!ACTIONS.contains(id))samples.add(new Sample(id,vector(phrase)));});
    }
    static int size(){return lexicon.size();}
    private static String normalize(String s){return s.toLowerCase(Locale.ROOT).replaceAll("[\\p{P}\\p{Z}\\s]","");}
    private static Set<String> grams(String s){
        Set<String> set=new HashSet<>();
        for(int i=0;i<s.length();i++)for(int n=1;n<=3&&i+n<=s.length();n++)set.add(s.substring(i,i+n));
        return set;
    }
    private static Map<String,Double> vector(String s){
        Map<String,Double> m=new HashMap<>();
        double norm=0;
        for(String g:grams(s)){
            double v=idf.getOrDefault(g,6.0)*(g.length()==1?0.88:g.length()==2?1.2:1);
            m.put(g,v);norm+=v*v;
        }
        double scale=1/Math.sqrt(Math.max(1,norm));m.replaceAll((g,v)->v*scale);return m;
    }
    private static String fuzzy(String q){
        if(q.length()<3||q.length()>23||q.matches(".*(?:为什么|怎么办|怎么做|怎么才能|给我讲|故事|写一|假如|如果|原理|代码|翻译|是什么原因|是什么意思|建造|设计|推荐|攻略|算一算).*"))return null;
        Map<String,Double> features=vector(q),ranks=new HashMap<>();
        for(Sample sample:samples){
            double sim=0;
            for(var e:sample.unit.entrySet())sim+=e.getValue()*features.getOrDefault(e.getKey(),0.0);
            ranks.merge(sample.id,sim,Math::max);
        }
        String best=null;double a=0,b=0;
        for(var e:ranks.entrySet()){
            if(e.getValue()>a){b=a;a=e.getValue();best=e.getKey();}
            else b=Math.max(b,e.getValue());
        }
        return a>=.63 && a-b>=.085?best:null;
    }
    static String detect(String raw){
        String full=normalize(raw);
        if(full.isEmpty()||full.length()>110)return null;
        String q=full.replaceFirst("^(?:(?:小助手|mcgpt|麻烦你|麻烦|请你|请问|请|帮我|你帮我|给我|告诉我|帮忙|能否帮我|报一下|查一下|查看一下|看一下|查询一下|查查)){1,3}","")
                .replaceFirst("(?:谢谢你|谢谢|一下吧|一下|吧|呀|呗|呢|啊|啦)$","");
        boolean question=raw.contains("?")||raw.contains("？");
        for(String word:List.of(full,q)){
            String id=lexicon.get(word);
            if(id!=null&&(!ACTIONS.contains(id)||!question||id.equals("STOP")))return id;
        }
        if(!question){
            var slot=SLOT.matcher(q);
            if(slot.matches())return "SLOT"+("一二三四五六七八九".contains(slot.group(1))?1+"一二三四五六七八九".indexOf(slot.group(1)):Integer.parseInt(slot.group(1)));
            if(LocalIntent.isTree(raw)||LocalIntent.isTree(q))return "TREE";
        }
        if(q.matches("(?:我|我现在|我身上|我的背包里|我的背包|我背包里|背包里|背包中|背包|身上|手上|物品栏里)(?:还|一共|总共|现在)?(?:有|剩下|剩)?(?:多少|几颗|几个|几块|几组|几根|几把|几份|几只|几棵).{1,12}") && !q.matches(".*(?:血|饥饿|饱食|经验|心|等级|空格|位置|空位|生命|耐久|空间|护甲|天|级).*"))return "COUNT";
        if(q.matches("(?:我|我的)?(?:背包里|身上|物品栏里).{1,10}(?:有多少|还剩多少|有几个|剩几块|有几颗|有几根)"))return "COUNT";
        if(q.matches("(?:我|我的|游戏里|游戏内|现在|当前|这里|此时|一下|的){0,5}(?:几点钟了|几点钟|几点了|几点|第几天|时间|是什么时候|是什么时间|是几点|是几点钟了)"))return "TIME";
        return fuzzy(q);
    }
}
