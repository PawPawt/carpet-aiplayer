package paipai;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;

/** A single private child, no ports. Releases weights after 75 seconds of silence. */
final class Kokoro {
    static final Path dir=Path.of(System.getenv().getOrDefault("LOCALAPPDATA",System.getProperty("user.home")),"CarpetCompanion","voice-kokoro");
    private static final Object lock=new Object();
    private static final AtomicReference<Process> child=new AtomicReference<>();
    private static final ScheduledExecutorService timer=Executors.newSingleThreadScheduledExecutor(r->{
        var t=new Thread(r,"MC_GPT voice timeout");t.setDaemon(true);return t;
    });
    private static volatile long lastUse=0;
    private static ScheduledFuture<?> idle;
    private static final ExecutorService prep=Executors.newSingleThreadExecutor(r->{
        var t=new Thread(r,"MC_GPT voice renderer");t.setDaemon(true);return t;
    });
    static boolean installed(){
        for(var f:new String[]{"voice.exe","model.int8.onnx","voices.bin","tokens.txt","lexicon-zh.txt","sherpa-onnx-c-api.dll","onnxruntime.dll"})
            if(!Files.isRegularFile(dir.resolve(f)))return false;
        return true;
    }
    static void warm(){
        if(!VoiceTone.neural()||!installed())return;
        prep.execute(()->{synchronized(lock){try{scheduleIdle(engine());}catch(IOException ignored){}}});
    }
    private static void scheduleIdle(Process p){
        if(idle!=null)idle.cancel(false);
        long token=++lastUse;
        idle=timer.schedule(()->{if(token==lastUse&&child.compareAndSet(p,null))p.destroyForcibly();},75,TimeUnit.SECONDS);
    }
    private static Process engine()throws IOException{
        Process p=child.get();
        if(p!=null&&p.isAlive())return p;
        var pb=new ProcessBuilder(dir.resolve("voice.exe").toString()).directory(dir.toFile()).redirectError(ProcessBuilder.Redirect.DISCARD);
        p=pb.start();child.set(p);return p;
    }
    static void stop(){
        var p=child.getAndSet(null);
        if(p!=null&&p.isAlive())p.destroyForcibly();
    }
    static Future<byte[]> request(String text,int sid,int rate){
        return prep.submit(()->generate(text,sid,rate));
    }
    private static byte[] generate(String text,int sid,int rate)throws Exception{
        synchronized(lock){
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            if(idle!=null)idle.cancel(false);
            ++lastUse;
            Process p=engine();
            ScheduledFuture<?> task=timer.schedule(()->{if(child.compareAndSet(p,null))p.destroyForcibly();},35,TimeUnit.SECONDS);
            try{
                byte[] bytes=text.getBytes(StandardCharsets.UTF_8);
                DataOutputStream out=new DataOutputStream(p.getOutputStream());
                for(int word:new int[]{sid,rate,bytes.length})out.writeInt(Integer.reverseBytes(word));
                out.write(bytes);out.flush();
                DataInputStream in=new DataInputStream(p.getInputStream());
                int n=Integer.reverseBytes(in.readInt());
                if(n<=0||(n&1)!=0||n>4_560_000)throw new IOException("语音模型没有返回有效声音");
                var audio=new byte[n];in.readFully(audio);
                scheduleIdle(p);return audio;
            }catch(Exception e){
                if(child.compareAndSet(p,null))p.destroyForcibly();throw e;
            }finally{task.cancel(false);}
        }
    }
}
