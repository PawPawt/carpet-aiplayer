package paipai;
import com.dwinovo.numen.api.client.stt.*;
import com.dwinovo.numen.api.client.voice.*;
import com.dwinovo.numen.api.voice.VoiceProfile;
import net.fabricmc.loader.api.FabricLoader;
import javax.sound.sampled.*;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

public final class AudioBridge {
    static final Path HOME=FabricLoader.getInstance().getGameDir().toAbsolutePath().resolve("carpet-aiplayer-runtime");
    private static final Path ASR=HOME.resolve("sensevoice");
    static final Path TTS=HOME.resolve("voice-serena");
    public static final String SAMPLE="等我一下啊，我把这点小麦收了就来。你先别跑太远。";
    private static final ExecutorService speaker=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"Serena audio");t.setDaemon(true);return t;});
    private static volatile Process reader,talker;
    private static final AtomicLong serial=new AtomicLong();
    static volatile long quietUntil;
    public static boolean local(){return AiModels.audio.equals("local");}
    public static boolean muted(){return local()&&!AiModels.voice;}
    public static boolean speaking(){return System.nanoTime()<quietUntil;}
    static boolean installed(){return Files.isRegularFile(ASR.resolve("model.int8.onnx"))&&Files.isRegularFile(ASR.resolve("recognize.py"));}
    public static void close(){Process p=reader;if(p!=null)p.destroyForcibly();p=talker;if(p!=null)p.destroyForcibly();}
    public static synchronized String recognize(byte[] pcm)throws Exception{
        if(pcm.length<6400)return "";
        if(pcm.length>1920000)throw new IOException("语音超过一分钟，请分段说。");
        if(!installed())throw new IOException("本地 SenseVoice 组件未安装。");
        if(reader==null||!reader.isAlive()){
            Path py=Path.of(Files.readString(ASR.resolve("python.txt")).strip());
            reader=new ProcessBuilder(py.toString(),"-I","-B","recognize.py").directory(ASR.toFile()).redirectError(ProcessBuilder.Redirect.DISCARD).start();
        }
        Process p=reader;long n=serial.incrementAndGet();
        CompletableFuture.delayedExecutor(20,TimeUnit.SECONDS).execute(()->{if(serial.compareAndSet(n,n+1))p.destroyForcibly();});
        try{
            var out=new DataOutputStream(p.getOutputStream());out.writeInt(pcm.length);out.write(pcm);out.flush();
            var in=new DataInputStream(p.getInputStream());int count=in.readInt();
            if(count<0||count>8192)throw new IOException();
            byte[] data=new byte[count];in.readFully(data);
            return new String(data,StandardCharsets.UTF_8).strip();
        }catch(IOException ex){p.destroyForcibly();throw new IOException("本地 SenseVoice 启动或识别失败，请检查运行组件。",ex);}
        finally{serial.incrementAndGet();}
    }
    public static final SttBackend STT=new SttBackend(){
        public String describe(){return "SenseVoice · 本机中文";}
        public SttSession open(SttListener listener){return new SttSession(){
            final ByteArrayOutputStream audio=new ByteArrayOutputStream();volatile boolean cancelled;boolean done;
            public synchronized void feed(byte[] chunk){if(!cancelled&&!done&&audio.size()<=1920000)audio.writeBytes(chunk);}
            public synchronized void cancel(){cancelled=true;audio.reset();}
            public synchronized void finish(){
                if(cancelled||done)return;done=true;
                byte[] pcm=audio.toByteArray();audio.reset();
                CompletableFuture.runAsync(()->{
                    String t;
                    try{t=recognize(pcm);}catch(Exception e){if(!cancelled)listener.onError(e);return;}
                    if(!cancelled)listener.onFinal(t);
                });
            }
        };}
    };
    public static SpokenVoice voice(){return new SpokenVoice(VoiceProfile.read("{\"backend\":\"carpet-local\",\"volume\":1.0}"),"");}
    public static final TtsBackend TTS_BACKEND=new TtsBackend(){
        public String describe(){return "本地 · "+VoiceTone.label();}
        public CompletableFuture<byte[]> synthesize(String text){
            return CompletableFuture.supplyAsync(()->{
                try{
                    if(!local()||muted())throw new IOException("本地语音已关闭");
                    byte[] pcm=VoiceSpeaker.render(text);
                    quietUntil=Math.max(System.nanoTime(),quietUntil)+TimeUnit.MILLISECONDS.toNanos(pcm.length/48+250);
                    return wave(pcm);
                }catch(Exception e){throw new CompletionException(e);}
            },speaker);
        }
    };
    public static byte[] wave(byte[] pcm)throws Exception{
        var b=new ByteArrayOutputStream();
        try(var ais=new AudioInputStream(new ByteArrayInputStream(pcm),new AudioFormat(24000f,16,1,true,false),pcm.length/2)){
            AudioSystem.write(ais,AudioFileFormat.Type.WAVE,b);
        }return b.toByteArray();
    }
    static byte[] serena(String text,java.util.function.Consumer<Process> started)throws Exception{
        if(!Files.isRegularFile(TTS.resolve("qwen-speak.exe")))throw new IOException("缺少 Serena 本地运行组件");
        Path file=Files.createTempFile(TTS,"say-",".wav");
        Process p=null;
        try{
            p=new ProcessBuilder(TTS.resolve("qwen-speak.exe").toString(),"--device","CUDA0","--model","qwen-talker-1.7b-customvoice-Q4_K_M.gguf","--codec","qwen-tokenizer-12hz-Q8_0.gguf","--lang","Chinese","--speaker","serena","--seed","90","--max-new",Integer.toString(Math.max(155,text.length()*6)),"--temp","0.84","-o",file.getFileName().toString(),"--instruct","Speak naturally at a comfortable pace with a warm and confident voice, as if you are right beside your teammate.")
                .directory(TTS.toFile()).redirectErrorStream(true).start();
            talker=p;started.accept(p);
            var logs=p.getInputStream();
            var diag=CompletableFuture.supplyAsync(()->{try{return new String(logs.readNBytes(262144),StandardCharsets.UTF_8);}catch(Exception e){return "";}});
            try(var out=p.getOutputStream()){out.write(text.getBytes(StandardCharsets.UTF_8));}
            if(!p.waitFor(55,TimeUnit.SECONDS)||p.exitValue()!=0||!diag.get(3,TimeUnit.SECONDS).contains("Talker backend: CUDA0"))
                throw new IOException("Serena 未能使用 CUDA，请检查 NVIDIA 显卡和显存。");
            try(var stream=AudioSystem.getAudioInputStream(file.toFile())){
                if(!stream.getFormat().matches(new AudioFormat(24000f,16,1,true,false)))throw new IOException("Serena 音频格式异常");
                byte[] data=stream.readNBytes(4000000);
                double rms=0;int peak=1;
                for(int i=0;i<data.length;i+=2){int x=(short)((data[i]&255)|(data[i+1]<<8));rms+=(double)x*x;peak=Math.max(peak,Math.abs(x));}
                if(data.length<2400||peak<50)throw new IOException("Serena 返回空音频");
                double gain=Math.min(30900.0/peak,3550.0/Math.max(1,Math.round(Math.sqrt(rms/(data.length/2)))));
                for(int i=0;i<data.length;i+=2){int x=(short)((data[i]&255)|(data[i+1]<<8));int y=(int)Math.rint(x*gain);data[i]=(byte)y;data[i+1]=(byte)(y>>8);}
                return data;
            }
        }finally{if(p!=null&&p.isAlive()){p.destroyForcibly();p.waitFor(2,TimeUnit.SECONDS);}if(talker==p)talker=null;Files.deleteIfExists(file);}
    }
}