package paipai;

import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.io.*;
import java.util.*;
import java.util.regex.*;
import com.google.gson.*;

/** Local retrieval index, separate from the online conversation and never executed as an action. */
final class Knowledge {
    private final Path file;
    private final LinkedHashMap<String,String> entries=new LinkedHashMap<>();
    private static final Pattern PRIVATE=Pattern.compile("密码|密钥|口令|凭据|登录|账号|邮箱|电话|验证码|手机号|账户|令牌|身份证|地址|https?://|sk-|token|password|[a-z0-9._+-]+@[a-z0-9.-]+|\\d{7,}|(?:-?\\d+[，, ]+){2}-?\\d+",Pattern.CASE_INSENSITIVE);
    private static final Pattern LIVE=Pattern.compile("我的(?!世界)|你的|我在|我有|我手|你在|你有|我刚|帮我|我给|刚才|位置|坐标|现在|今天|天气|当前|最近|最新|这个|那个|这里|那里|它的|上次|刚刚|背包|先前|价格|今年|版本号|前面说|上一个|接着|之前|记住|只回复|只回答|接下来|然后呢|执行|指令|命令|/");
    private static final Pattern FACT=Pattern.compile("怎么|怎样|如何|为什么|什么是|是什么|合成|做法|配方|材料|用途|用处|原理|区别|机制|介绍|攻略|需要|能不能|可以|有什么|解释|多少|哪里|几格|几块|几层|多高|多大|获得|干嘛|作用|方法|做什么|能做|哪里找|有啥|有哪些|为啥|多久|条件|效率|范围|哪里有|用来|生成|掉落|多远|会不会|哪种|是啥|能否");
    private static final Pattern RECIPE=Pattern.compile("^(?:怎么合成|怎么制作|如何合成|怎么做|如何制作|怎样做|怎样制作|怎么制作|怎样合成|合成|制作)(.{2,18}?)(?:需要什么材料|需要哪些材料|要什么材料|需要啥材料|的配方|的合成表|配方|合成表)?$|^(.{2,18}?)(?:如何合成|怎么合成|怎样合成|合成方法|怎样制作|如何制作|怎么制作|怎么做|的?合成表|的?配方|的?合成配方|的?配方是什么|的?合成配方是什么|的?合成表是什么|的?做法|要什么材料|需要什么材料|合成需要什么材料|的?制作方法)$");
    Knowledge(Path path){
        file=path;
        try {
            if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)>2_500_000)return;
            JsonObject obj=JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            for(var e:obj.entrySet()){
                if(entries.size()>=350)break;
                String k=e.getKey(),v=e.getValue().getAsString();
                if(k.length()<=256&&v.length()<=1300&&!PRIVATE.matcher(k+v).find())entries.put(k,v);
            }
        }catch(Exception ignored){entries.clear();}
    }
    static String key(String raw){
        if(raw.length()>160||PRIVATE.matcher(raw).find()||LIVE.matcher(raw).find()||!FACT.matcher(raw).find())return null;
        String s=raw.toLowerCase(Locale.ROOT).replaceAll("[\\p{P}\\p{Z}\\s]","")
          .replaceFirst("^(?:你好|请你|请问一下|请问|能告诉我|麻烦你|请告诉我|告诉我|我想知道|请教一下|请|在我的世界里|我的世界中|我的世界里|minecraft里|mc里|mc中){1,4}","")
          .replaceFirst("(?:谢谢你|谢谢|呢|啊|呀|呗|吗|嘛|一下)$","");
        if(s.length()<4||s.length()>90)return null;
        var r=RECIPE.matcher(s);
        if(r.matches() && !s.contains("还是") && !s.contains("不能") && !s.contains("为什么")){
            String item=r.group(1)==null?r.group(2):r.group(1);
            if(!item.matches(".*(?:怎么|如何|什么|多少|怎样|配方|材料|需要|合成|使用|和|以及|没有|不是|能否|不|功能|做法).*"))
                return "合成/"+item;
        }
        return s.replace("如何","怎么").replace("怎样","怎么").replace("为啥","为什么")
                .replace("有什么用处","有什么用").replace("有什么用途","有什么用")
                .replace("有啥用","有什么用").replace("是啥","是什么").replace("怎么获取","怎么获得")
                .replace("怎么得到","怎么获得").replace("能够","能").replace("是否可以","可以").replace("能不能","能否");
    }
    String lookup(String raw){
        String k=key(raw);
        if(k==null)return null;
        return entries.get(k);
    }
    boolean learn(String raw,String value) throws IOException {
        String key=key(raw);
        if(key==null||value.isBlank()||value.length()>1300||PRIVATE.matcher(value).find()||value.matches(".*(?:不确定|不知道|不能确认|我无法|无法确定|没法确认|未能|请提供|你指的是|看不到|请补充|你刚才|你之前|根据上文|我已|我会帮你).*"))return false;
        entries.remove(key);entries.put(key,value);
        while(entries.size()>350)entries.remove(entries.keySet().iterator().next());
        save();return true;
    }
    boolean remove(String raw)throws IOException{
        String k=key(raw);if(k==null||entries.remove(k)==null)return false;
        save();return true;
    }
    void wipe()throws IOException{entries.clear();Files.deleteIfExists(file);}
    int size(){return entries.size();}
    private void save()throws IOException{
        Files.createDirectories(file.getParent());
        Path temp=Files.createTempFile(file.getParent(),"memory-",".tmp");
        try{
            Files.writeString(temp,new GsonBuilder().setPrettyPrinting().create().toJson(entries),StandardCharsets.UTF_8);
            try{Files.move(temp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException e){Files.move(temp,file,StandardCopyOption.REPLACE_EXISTING);}
        }finally{Files.deleteIfExists(temp);}
    }
}
