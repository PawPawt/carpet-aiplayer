package paipai;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import javax.sound.sampled.*;
public class ToneProbe {
 public static void main(String[] a)throws Exception{
  Path dest=Path.of(a[0]);
  AudioFormat fmt=new AudioFormat(24000,16,1,true,false);
  String script="我在呢！咱们先去收小麦，回来再做面包，好不好？";
  System.out.println(script);
  HashSet<Integer> unique=new HashSet<>();
  try {
    for(int i=0;i<5;i++){
       VoiceTone.choice=i;
       long then=System.nanoTime();
       byte[] pcm=VoiceSpeaker.render(script);
       if(VoiceSpeaker.usedFallback()||pcm.length<24000||pcm.length%2!=0||!unique.add(Arrays.hashCode(pcm)))throw new AssertionError("silent, duplicate or fallback "+i);
       long sum=0;int peak=0;
       for(int j=0;j<pcm.length;j+=2){ int x=(short)(((pcm[j+1]&255)<<8)|(pcm[j]&255));peak=Math.max(peak,Math.abs(x));sum+=(long)x*x;}
       try(var stream=new AudioInputStream(new ByteArrayInputStream(pcm),fmt,pcm.length/2)){
          AudioSystem.write(stream,AudioFileFormat.Type.WAVE,dest.resolve(VoiceTone.label()+".wav").toFile());
       }
       System.out.printf(Locale.ROOT,"PASS %s sid=%d speed=%d audio=%.2fs time=%.2fs peak=%d rms=%d%n",VoiceTone.label(),VoiceTone.IDS[i],VoiceTone.rate,pcm.length/48000.0,(System.nanoTime()-then)/1e9,peak,Math.round(Math.sqrt(sum/(pcm.length/2.0))));
    }
    VoiceTone.choice=0;
    Thread worker=new Thread(()->{try{VoiceSpeaker.render("先去砍树，再去收庄稼，再去查看仓库，告诉我还缺什么材料。".repeat(4));}catch(Exception e){}});
    worker.start();Thread.sleep(280);long t=System.nanoTime();VoiceSpeaker.cancel();worker.join(2500);
    if(worker.isAlive())throw new AssertionError("could not stop");
    System.out.println("PASS cancel ms="+((System.nanoTime()-t)/1000000));
    if(VoiceSpeaker.render("我在呢！").length<10000||VoiceSpeaker.usedFallback())throw new AssertionError("restart");
    System.out.println("PASS restart");
  }finally{Kokoro.stop();}
 }
}
