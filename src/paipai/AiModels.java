package paipai;

import com.google.gson.*;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;

final class AiModels {
    static final Path base=Path.of(System.getenv().getOrDefault("LOCALAPPDATA",System.getProperty("user.home")),"CarpetCompanion","offline-qwen");
    static final Path cfg=FabricLoader.getInstance().getConfigDir().resolve("carpet-aiplayer/settings.json");
    private static final Set<Path> invalid=ConcurrentHashMap.newKeySet();
    private static final Map<Path,Long> validated=new ConcurrentHashMap<>();
    record Part(String name,String url,long bytes,String sha256){}
    record Model(String id,String params,String name,String quant,long bytes,String gpu,List<Part> files) {
        Path folder(){return base.resolve("models").resolve(id);}
        Path first(){return legacy()?base.resolve("qwen.gguf"):folder().resolve(files.get(0).name);}
        boolean legacy(){return id.equals("qwen2.5-0.5b")&&!invalid.contains(base.resolve("qwen.gguf"))&&sized(base.resolve("qwen.gguf"),bytes)&&!sized(folder().resolve(files.get(0).name),bytes);}
        boolean installed(){
            if(legacy())return true;
            for(Part f:files)if(invalid.contains(folder().resolve(f.name))||!sized(folder().resolve(f.name),f.bytes))return false;
            return true;
        }
        String size(){return bytes<1_000_000_000L?Math.round(bytes/1e6)+" MB":String.format(Locale.ROOT,"%.2f GB",bytes/1e9);}
        String card(){return switch(params){case "0.5B"->"GTX 1650";case "1.5B"->"GTX 1660";case "3B"->"RTX 3050";case "7B"->"RTX 3060";default->"RTX 4070";};}
    }
    static final List<Model> all=readCatalog();
    static volatile String backend="auto";
    static volatile boolean voice=false;
    static volatile String route="local",audio="local";
    private static volatile Model selected=all.get(0);
    static volatile String notice="";
    static volatile int percent;
    static volatile Model downloading;
    private static volatile boolean cancelled;
    private static volatile Thread worker;
    private static final Gson gson=new GsonBuilder().setPrettyPrinting().create();
    static {
        if(Files.isRegularFile(cfg))try{
            var obj=JsonParser.parseString(Files.readString(cfg)).getAsJsonObject();
            if(obj.has("model"))for(var m:all)if(m.id.equals(obj.get("model").getAsString()))selected=m;
            if(obj.has("backend")&&Set.of("auto","cpu","cuda").contains(obj.get("backend").getAsString()))backend=obj.get("backend").getAsString();
            if(obj.has("route")&&Set.of("numen","codex","local").contains(obj.get("route").getAsString()))route=obj.get("route").getAsString();
            if(obj.has("audio")&&"numen".equals(obj.get("audio").getAsString()))audio="numen";
            if(obj.has("voice"))voice=obj.get("voice").getAsBoolean();
            if(obj.has("tone")){
                int v=obj.get("tone").getAsInt();
                if(v>=0&&v<VoiceTone.IDS.length)VoiceTone.choice=v;
            }
            if(obj.has("speechRate")){
                int rate=obj.get("speechRate").getAsInt();
                for(int n:VoiceTone.RATES)if(n==rate)VoiceTone.rate=n;
            }
        }catch(Exception e){voice=false;notice="设置文件无效，语音已关闭";}
    }
    static Model selected(){return selected;}
    private static List<Model> readCatalog(){
        try(var stream=AiModels.class.getResourceAsStream("/assets/carpet-aiplayer/models.json")){
            var models=new Gson().fromJson(new InputStreamReader(Objects.requireNonNull(stream),StandardCharsets.UTF_8),Model[].class);
            for(var m:models){
                if(!m.id.matches("qwen[.0-9a-z-]+")||m.files.isEmpty()||m.files.stream().mapToLong(Part::bytes).sum()!=m.bytes)throw new IOException();
                for(var f:m.files)if(!f.name.matches("[.a-z0-9_-]+\\.gguf")||!f.url.startsWith("https://huggingface.co/Qwen/")||!f.sha256.matches("[a-f0-9]{64}"))throw new IOException();
            }
            return List.of(models);
        }catch(IOException ex){throw new IllegalStateException("Missing model catalog",ex);}
    }
    private static boolean sized(Path file,long size){
        try{return Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)&&Files.size(file)==size;}catch(IOException ex){return false;}
    }
    static synchronized boolean save(Model model,String engine,boolean enabled){
        try{
            var obj=new JsonObject();
            obj.addProperty("route",route);obj.addProperty("audio",audio);obj.addProperty("model",model.id);obj.addProperty("backend",engine);obj.addProperty("voice",enabled);obj.addProperty("tone",VoiceTone.choice);obj.addProperty("speechRate",VoiceTone.rate);
            Files.createDirectories(cfg.getParent());
            var tmp=Files.createTempFile(cfg.getParent(),"settings-",".tmp");
            try{Files.writeString(tmp,gson.toJson(obj));move(tmp,cfg);}finally{Files.deleteIfExists(tmp);}
            boolean changed=selected!=model||!backend.equals(engine);
            selected=model;backend=engine;voice=enabled;notice="";
            if(changed)LocalModel.changed();
            if(!enabled)VoiceInput.cancel();
            return true;
        }catch(IOException ex){notice="设置保存失败，请检查配置目录权限";return false;}
    }
    private static void move(Path from,Path to)throws IOException{
        try{Files.move(from,to,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
        catch(AtomicMoveNotSupportedException e){Files.move(from,to,StandardCopyOption.REPLACE_EXISTING);}
    }
    static String engine(){return switch(backend){case "cpu"->"CPU";case "cuda"->"CUDA";default->"自动";};}
    static void cycle(){save(selected,switch(backend){case "auto"->"cpu";case "cpu"->"cuda";default->"auto";},voice);}
    static synchronized void download(Model m){
        if(downloading!=null||m.installed())return;
        downloading=m;percent=0;cancelled=false;notice="正在连接模型仓库…";
        worker=new Thread(()->{
            try{
                var root=m.folder();
                Files.createDirectories(root);
                long required=0;
                for(var part:m.files)if(!sized(root.resolve(part.name),part.bytes)){
                    Path partial=root.resolve(part.name+".part");
                    long n=Files.isRegularFile(partial,LinkOption.NOFOLLOW_LINKS)?Files.size(partial):0;
                    required+=part.bytes-(n<part.bytes?n:0);
                }
                if(Files.getFileStore(root).getUsableSpace()<required+128L*1024*1024)throw new IllegalStateException("磁盘空间不足，请先腾出 "+m.size());
                long done=0;
                for(var part:m.files){
                    check();var target=root.resolve(part.name);
                    if(!sized(target,part.bytes)||!verified(target,part)){
                        var tmp=root.resolve(part.name+".part");
                        if(Files.isSymbolicLink(tmp))throw new IOException();
                        if(Files.exists(tmp)&&Files.size(tmp)>part.bytes)Files.delete(tmp);
                        int attempts=0;
                        while(!sized(tmp,part.bytes)){
                            check();
                            try{fetch(m,part,tmp,done);attempts=0;}
                            catch(IOException ex){check();if(++attempts>2)throw ex;Thread.sleep(attempts*750L);}
                        }
                        notice="正在校验 "+m.params+" 的 SHA-256…";
                        if(!verified(tmp,part)){Files.deleteIfExists(tmp);throw new IllegalStateException("文件校验失败，已丢弃损坏的分片，请重试");}
                        check();move(tmp,target);validated.remove(target);
                    }
                    invalid.remove(target);done+=part.bytes;
                }
                notice=m.params+" 已校验，点击「使用」切换";
            }catch(InterruptedException e){notice="已暂停，点击下载可继续";}
            catch(IllegalStateException e){notice=e.getMessage();}
            catch(Exception e){notice=cancelled?"已暂停，点击下载可继续":"下载失败，检查网络或磁盘后可继续";}
            finally{synchronized(AiModels.class){worker=null;downloading=null;}}
        },"MC_GPT verified download");
        worker.setDaemon(true);worker.start();
    }
    static synchronized void pause(){if(worker!=null){cancelled=true;worker.interrupt();notice="正在暂停…";}}
    private static void check()throws InterruptedException{if(cancelled||Thread.currentThread().isInterrupted())throw new InterruptedException();}
    static void validate(Model model)throws InterruptedException{
        for(Part part:model.files){
            Path file=model.legacy()?model.first():model.folder().resolve(part.name);
            try{
                long stamp=Files.getLastModifiedTime(file).toMillis();
                if(Objects.equals(validated.get(file),stamp))continue;
                if(!verified(file,part)){invalid.add(file);throw new IllegalStateException("模型损坏，请重新下载 "+model.params);}
                invalid.remove(file);validated.put(file,stamp);
            }catch(InterruptedException|IllegalStateException e){throw e;}
            catch(Exception e){throw new IllegalStateException("无法校验 "+model.params+"，请检查模型文件。");}
        }
    }
    private static boolean verified(Path path,Part part)throws Exception{
        var digest=MessageDigest.getInstance("SHA-256");
        try(var in=Files.newInputStream(path)){
            byte[] buf=new byte[262144];int n;
            while((n=in.read(buf))!=-1){if(Thread.currentThread().isInterrupted()||Thread.currentThread()==worker&&cancelled)throw new InterruptedException();digest.update(buf,0,n);}
        }
        return HexFormat.of().formatHex(digest.digest()).equals(part.sha256);
    }
    private static void fetch(Model m,Part p,Path path,long done)throws Exception{
        long start=Files.exists(path)?Files.size(path):0;
        var conn=(javax.net.ssl.HttpsURLConnection)URI.create(p.url).toURL().openConnection();
        conn.setConnectTimeout(13000);conn.setReadTimeout(20000);conn.setInstanceFollowRedirects(true);
        conn.setRequestProperty("Accept-Encoding","identity");
        if(start>0)conn.setRequestProperty("Range","bytes="+start+"-");
        try{
            int rc=conn.getResponseCode();
            if(rc==200)start=0;
            else if(rc==206){
                String range=conn.getHeaderField("Content-Range");
                if(range==null||!range.startsWith("bytes "+start+"-")||!range.endsWith("/"+p.bytes))throw new IOException();
            }else throw new IOException("HTTP "+rc);
            long size=conn.getContentLengthLong();
            if(size==0||size>p.bytes-start)throw new IOException();
            try(var in=conn.getInputStream();var out=Files.newOutputStream(path,StandardOpenOption.CREATE,StandardOpenOption.WRITE,start==0?StandardOpenOption.TRUNCATE_EXISTING:StandardOpenOption.APPEND,LinkOption.NOFOLLOW_LINKS)){
                byte[] buf=new byte[131072];int n;long current=start;
                while((n=in.read(buf))!=-1){
                    check();current+=n;if(current>p.bytes)throw new IOException();
                    out.write(buf,0,n);percent=(int)(100*(done+current)/m.bytes);
                    notice="下载 "+m.params+"   "+percent+"%   ·   "+Math.round((done+current)/1e6)+" MB / "+m.size();
                }
                if(current<=start||rc==200&&current<p.bytes)throw new IOException();
            }
        }finally{conn.disconnect();}
    }
}
