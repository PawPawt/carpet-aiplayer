package paipai;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.Future;
import java.io.ByteArrayOutputStream;
import java.util.concurrent.atomic.AtomicReference;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;

/** Local 24 kHz neural speech with a Windows voice as an optional fallback. */
final class VoiceSpeaker {
    private VoiceSpeaker() {}
    private static final Path EXE=Path.of(System.getenv().getOrDefault("SystemRoot","C:\\Windows"),
            "System32","WindowsPowerShell","v1.0","powershell.exe");
    private static final AtomicReference<Session> ACTIVE=new AtomicReference<>();
    private static final AudioFormat FORMAT=new AudioFormat(24000f,16,1,true,false);
    private static final int MAX_PCM=48000*300;
    private static final byte[] EMPTY=new byte[0];
    // Only this static script is executable. Speak(string) reads plain text, never SSML or a shell expression.
    // PowerShell always targets a memory stream. Even render() tests cannot open a playback device.
    private static final String SCRIPT="""
        $ErrorActionPreference='Stop'
        $ProgressPreference='SilentlyContinue'
        $tts=$null
        $memory=$null
        try {
          $txt=[Text.Encoding]::UTF8.GetString([Convert]::FromBase64String([Console]::In.ReadLine()))
          Add-Type -AssemblyName System.Speech
          $tts=[System.Speech.Synthesis.SpeechSynthesizer]::new()
          $voices=@($tts.GetInstalledVoices() | Where-Object { $_.Enabled -and $_.VoiceInfo.Culture.Name -eq 'zh-CN' })
          if($voices.Count -eq 0){ exit 6 }
          $voice=$voices | Where-Object { $_.VoiceInfo.Name -like '*Huihui*' } | Select-Object -First 1
          if($null -eq $voice){ $voice=$voices[0] }
          $tts.SelectVoice($voice.VoiceInfo.Name)
          $memory=[IO.MemoryStream]::new()
          $fmt=[System.Speech.AudioFormat.SpeechAudioFormatInfo]::new(24000,[System.Speech.AudioFormat.AudioBitsPerSample]::Sixteen,[System.Speech.AudioFormat.AudioChannel]::Mono)
          $tts.SetOutputToAudioStream($memory,$fmt)
          $tts.Rate=[int]$env:CARPET_SPEECH_RATE
          $tts.Speak($txt)
          $tts.SetOutputToNull()
          $bytes=$memory.ToArray()
          $stdout=[Console]::OpenStandardOutput()
          $stdout.Write($bytes,0,$bytes.Length)
          $stdout.Flush()
        } catch { exit 7 }
        finally {
          if($null -ne $tts){ $tts.Dispose() }
          if($null -ne $memory){ $memory.Dispose() }
        }
        """;

    private static volatile boolean fallback;
    static boolean usedFallback(){return fallback;}
    static boolean available(){
        return VoiceTone.serena()||Kokoro.installed()||systemAvailable();
    }
    private static boolean systemAvailable(){
        return System.getProperty("os.name","").toLowerCase(Locale.ROOT).startsWith("windows")
                && Files.isRegularFile(EXE);
    }
    /** Blocking. Never call from the game thread. */
    static void speak(String text)throws Exception{ run(text,true); }
    /** Silent synthesis for verification. Output is raw signed 16-bit little-endian mono PCM at 24 kHz. */
    static byte[] render(String text)throws Exception{ return run(text,false); }
    /** Signals the current session only. Playback checks every few ms, including while draining buffered audio. */
    static void cancel(){
        Session session=ACTIVE.getAndSet(null);
        if(session!=null)session.abort();
    }

    private static byte[] run(String text,boolean playback)throws Exception{
        if(text==null||text.isBlank())return EMPTY;
        if(!available())throw new IOException("系统未提供 Windows 本地中文语音合成。");
        String plain=VoiceTone.forSpeech(text).replaceAll("§[0-9A-FK-ORa-fk-or]","").replaceAll("[\\p{Cc}\\p{Cf}]+"," ").strip();
        if(plain.isEmpty())return EMPTY;
        if(plain.codePointCount(0,plain.length())>640)plain=plain.substring(0,plain.offsetByCodePoints(0,640));
        Session job=new Session();
        Session old=ACTIVE.getAndSet(job);
        if(old!=null)old.abort();
        try {
            fallback=false;
            if(VoiceTone.serena()){
                var total=new ByteArrayOutputStream();
                while(!plain.isEmpty()&&!job.stopped()){
                    int cut=Math.min(62,plain.length());
                    if(cut<plain.length()){
                        for(int i=cut-1;i>18;i--)if("。！？；，,!?".indexOf(plain.charAt(i))>=0){cut=i+1;break;}
                        if(Character.isHighSurrogate(plain.charAt(cut-1)))cut--;
                    }
                    byte[] bytes=AudioBridge.serena(plain.substring(0,cut),p->{job.child=p;if(job.stopped())p.destroyForcibly();});
                    if(job.stopped())return EMPTY;
                    if(playback)job.play(bytes);else total.write(bytes);
                    plain=plain.substring(cut).strip();
                }
                return total.toByteArray();
            }
            if(VoiceTone.neural()){
                if(Kokoro.installed()){
                    try{return job.neural(plain,playback);}
                    catch(InterruptedException e){throw e;}
                    catch(Exception ex){
                        if(job.stopped())return EMPTY;
                        Kokoro.stop();
                        if(job.played||!systemAvailable())throw ex;
                    }
                }
                fallback=true;
            }
            byte[] pcm=job.synthesize(plain);
            if(job.stopped())return EMPTY;
            if(playback)job.play(pcm);
            return job.stopped()?EMPTY:pcm;
        }catch(InterruptedException interrupted){
            Thread.currentThread().interrupt();
            throw interrupted;
        }catch(Exception e){
            if(job.cancelled)return EMPTY;
            throw e;
        }finally{ ACTIVE.compareAndSet(job,null); }
    }

    private static final class Session {
        volatile boolean cancelled,timedOut;
        volatile Process child;
        volatile Future<byte[]> synthesis;
        volatile boolean played;
        byte[] neural(String text,boolean playback)throws Exception{
            var pieces=VoiceTone.segments(text);if(pieces.isEmpty())return EMPTY;
            final int sid=VoiceTone.IDS[VoiceTone.choice],rate=VoiceTone.rate;
            ByteArrayOutputStream whole=playback?null:new ByteArrayOutputStream();
            synthesis=Kokoro.request(pieces.get(0),sid,rate);
            for(int i=0;i<pieces.size()&&!stopped();i++){
                byte[] audio=synthesis.get(42,TimeUnit.SECONDS);
                if(stopped())return EMPTY;
                if(i+1<pieces.size())synthesis=Kokoro.request(pieces.get(i+1),sid,rate);
                else synthesis=null;
                if(playback){play(audio);played=true;}
                else{whole.write(audio);if(whole.size()>MAX_PCM)throw new IOException("语音回复过长");}
            }
            return playback||stopped()?EMPTY:whole.toByteArray();
        }
        void abort(){
            cancelled=true;
            var f=synthesis;
            if(f!=null){f.cancel(true);Kokoro.stop();}
            Process p=child;
            if(p!=null&&p.isAlive())p.destroyForcibly();
        }
        boolean stopped(){return cancelled||Thread.currentThread().isInterrupted();}
        byte[] synthesize(String plain)throws Exception{
            if(stopped())return EMPTY;
            ProcessBuilder builder=new ProcessBuilder(EXE.toString(),"-NoLogo","-NoProfile","-NonInteractive",
                    "-WindowStyle","Hidden","-Command",SCRIPT).redirectError(ProcessBuilder.Redirect.DISCARD);
            builder.environment().put("CARPET_SPEECH_RATE",Integer.toString((VoiceTone.rate-100)/10));
            Process p=builder.start();
            child=p;
            try {
                if(stopped())return EMPTY;
                p.onExit().orTimeout(20,TimeUnit.SECONDS).exceptionally(error->{
                    if(p.isAlive()){timedOut=true;p.destroyForcibly();}
                    return null;
                });
                try(var input=p.getOutputStream()){
                    input.write(Base64.getEncoder().encode(plain.getBytes(StandardCharsets.UTF_8)));
                    input.write(10);
                }
                byte[] pcm;
                try(var out=p.getInputStream()){ pcm=out.readNBytes(MAX_PCM+1); }
                if(stopped())return EMPTY;
                if(pcm.length>MAX_PCM)throw new IOException("语音回复过长，请缩短内容后重试。");
                if(!p.waitFor(2,TimeUnit.SECONDS)||timedOut)throw new IOException("Windows 本地语音合成超时。");
                if(p.exitValue()==6)throw new IOException("请在 Windows 语言设置中安装中文（简体，中国）的文字转语音组件。");
                if(p.exitValue()!=0||pcm.length<2||(pcm.length&1)!=0)
                    throw new IOException("Windows 本地语音合成失败，请检查中文语音组件。");
                return pcm;
            }finally{
                if(p.isAlive())p.destroyForcibly();
                child=null;
            }
        }
        void play(byte[] pcm)throws Exception{
            if(stopped()||pcm.length==0)return;
            try(SourceDataLine line=AudioSystem.getSourceDataLine(FORMAT)){
                if(stopped())return;
                line.open(FORMAT,4800);
                if(stopped())return;
                line.start();
                try {
                    int sent=0;
                    long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);
                    while(sent<pcm.length&&!stopped()){
                        // Never block on an entire recording or an uninterruptible drain().
                        int count=Math.min(640,Math.min(line.available(),pcm.length-sent))&~1;
                        int wrote=count>0?line.write(pcm,sent,count):0;
                        if(wrote>0){
                            sent+=wrote;
                            deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);
                        }else{
                            if(System.nanoTime()>deadline)throw new IOException("系统输出设备没有响应。");
                            Thread.sleep(4);
                        }
                    }
                    long tail=System.nanoTime()+TimeUnit.MILLISECONDS.toNanos(500L+line.getBufferSize()/48);
                    while(!stopped()&&line.getLongFramePosition()<sent/2&&System.nanoTime()<tail)Thread.sleep(4);
                }finally{line.stop();line.flush();}
            }
        }
    }
}
