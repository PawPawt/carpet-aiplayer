package paipai;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.minecraft.*;
import javax.sound.sampled.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;

/** Private voice turns. Only open a device after an explicit keypress. */
final class VoiceInput {
    private static class_304 key;
    private static volatile Session current;
    private static final AudioFormat FORMAT=new AudioFormat(16000,16,1,true,false);
    private static volatile Supplier<TargetDataLine> source;
    private static volatile Consumer<String> speaker;
    private static final class Session {
        final Object world;
        final BlockingQueue<String> speech=new LinkedBlockingQueue<>(10);
        volatile Thread worker;
        volatile String phase="正在打开麦克风";
        volatile boolean listening,muted,warned;
        volatile long confirmBy;
        volatile String request;
        Session(Object server){world=server;}
        boolean alive(){return this==current&&!Thread.currentThread().isInterrupted();}
    }
    static boolean active(){return current!=null;}
    static boolean listening(){Session s=current;return s!=null&&s.listening;}
    static boolean awaitingConfirmation(){Session s=current;return s!=null&&s.request!=null&&System.nanoTime()<s.confirmBy;}
    static String binding(){return key==null?"J":key.method_16007().getString();}
    static void init(){
        key=KeyBindingHelper.registerKeyBinding(new class_304("key.carpet-aiplayer.voice",74,"key.categories.carpet-aiplayer"));
        ClientTickEvents.END_CLIENT_TICK.register(VoiceInput::tick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc->{cancel();AiModels.pause();LocalModel.cancel();Kokoro.stop();AudioBridge.close();});
    }
    static void cancel(){
        Session s=current;if(s==null)return;
        current=null;s.request=null;s.speech.clear();
        if(s.worker!=null)s.worker.interrupt();
        VoiceSpeaker.cancel();Companion.endVoice();
    }
    private static void overlay(class_310 mc,String text){mc.field_1705.method_1758(class_2561.method_43470(text),false);}
    private static boolean inWorld(class_310 mc){return mc.field_1724!=null&&mc.method_1576()!=null&&mc.field_1755==null&&mc.method_1569();}
    private static void tick(class_310 mc){
        boolean toggle=false;while(key.method_1436())toggle=true;
        if(!inWorld(mc)||current!=null&&mc.method_1576()!=current.world){cancel();return;}
        if(toggle){
            if(current!=null){cancel();overlay(mc,"语音对话已结束 · 麦克风已关闭");return;}
            if(!AiModels.voice||!AudioBridge.local()){overlay(mc,"请先在模组菜单 → carpet-aiplayer 中开启语音");return;}
            if(!VoiceBackend.available()){overlay(mc,"缺少本地识别组件");return;}
            var s=new Session(mc.method_1576());current=s;if(VoiceTone.neural())Kokoro.warm();
            s.worker=new Thread(()->loop(mc,s),"MC_GPT private dialogue");s.worker.setDaemon(true);s.worker.start();
        }
        var s=current;
        if(s!=null){
            if(s.request!=null&&!awaitingConfirmation()){s.request=null;Companion.cancelVoicePlan();Companion.info("语音确认超时，已取消。");}
            String label=s.listening?(awaitingConfirmation()?"请说「确认执行」或「取消执行」":"正在听"):s.phase;
            overlay(mc,AgentBridge.label()+"  ·  "+label+"  ·  "+binding()+" 结束");
        }
    }
    static void onReply(String prefix,String text){
        Session s=current;if(s==null||s.muted||text==null||text.isBlank())return;
        if(!(prefix.startsWith("<MC_GPT>")||prefix.equals("[AI]")))return;
        if(text.startsWith("正在询问在线 AI")||text.startsWith("正在用本机模型")||text.startsWith("正在请在线 AI")||text.startsWith("本地语料 ")||text.startsWith("正在召唤 MC_GPT"))return;
        String clean=text.replaceAll("https?://\\S+","链接").replaceAll("[§\\x60*_#]"," ").replaceAll("\\s+"," ").strip();
        if(!clean.isEmpty())s.speech.offer(clean);
    }
    static void guard(String raw){
        Session s=current;if(s==null)return;
        s.request=raw;s.confirmBy=System.nanoTime()+60_000_000_000L;
        Companion.info((raw.isEmpty()?"":"收到「"+raw+"」。")+"请说「确认执行」或「取消执行」。");
    }
    private static void deliver(class_310 mc,Session s,String message){
        if(current!=s||!inWorld(mc)||s.world!=mc.method_1576()||!AiModels.voice)return;
        String t=message.replaceAll("[\\p{Cc}\\p{Cf}§]+"," ").strip().replaceFirst("(?i)^(?:@?AI|＠AI|@MC_GPT)[,，:： ]*","").replaceFirst("[。！!，,]+$","").strip();
        if(t.isBlank())return;
        if(t.length()>240){Companion.info("这句话太长，请分开说。");return;}
        Companion.voiceLine(t);
        if(t.matches("关闭语音|结束对话|结束语音|退出语音")){cancel();overlay(mc,"语音对话已结束");return;}
        if(t.matches("确认执行|确定执行|确认任务")){
            if(!awaitingConfirmation()){Companion.info("没有待确认的语音任务。");return;}
            String request=s.request;s.request=null;
            if(request.isEmpty())Companion.acceptVoicePlan();else Companion.voiceAsk(request,true);
            return;
        }
        if(t.matches("取消执行|取消|不执行|取消确认")){
            s.request=null;Companion.cancelVoicePlan();Companion.info("已取消，未执行。");return;
        }
        if(s.request!=null){s.request=null;Companion.cancelVoicePlan();}
        Companion.voiceAsk(t,false);
    }
    private static void loop(class_310 mc,Session s){
        try{
            while(s.alive()){
                if(!s.speech.isEmpty()){
                    s.phase="正在朗读";StringBuilder msg=new StringBuilder(s.speech.take());
                    while(msg.length()<460){
                        String t=s.speech.poll(65,TimeUnit.MILLISECONDS);if(t==null)break;msg.append("。").append(t);
                    }
                    if(!s.alive())break;
                    try{var fn=speaker;if(fn!=null)fn.accept(msg.toString());else {
                            VoiceSpeaker.speak(msg.toString());
                            if(VoiceSpeaker.usedFallback()&&!s.warned){
                                s.warned=true;
                                mc.execute(()->{if(current==s)Companion.voiceNotice("神经语音暂不可用，已使用系统原声。");});
                            }
                        }}
                    catch(InterruptedException e){throw e;}
                    catch(Exception e){
                        if(!s.alive())break;
                        s.muted=true;s.speech.clear();
                        mc.execute(()->{if(current==s)Companion.info("无法朗读，仍可语音输入。请检查 Windows 中文语音和默认播放设备。");});
                    }
                    Thread.sleep(260);continue;
                }
                if(AudioBridge.speaking()||com.dwinovo.numen.api.client.stt.VoiceInputController.isActive()){s.phase="等待语音结束";Thread.sleep(90);continue;}
                if(Companion.voiceBusy()){s.phase="正在思考";Thread.sleep(45);continue;}
                s.phase="准备收音";byte[] audio=capture(s);
                if(!s.alive())break;
                if(audio==null||audio.length==0)continue;
                s.phase="正在识别";String msg=transcribe(audio);
                if(!s.alive())break;
                if(msg.isBlank()){s.phase="没听清，请再说一次";Thread.sleep(500);continue;}
                var sent=new CompletableFuture<Void>();
                mc.execute(()->{try{deliver(mc,s,msg);sent.complete(null);}catch(Throwable t){sent.completeExceptionally(t);}});
                sent.get(20,TimeUnit.SECONDS);s.phase="正在处理";
                for(int i=0;i<12&&s.alive()&&s.speech.isEmpty()&&!Companion.voiceBusy();i++)Thread.sleep(25);
            }
        }catch(InterruptedException e){Thread.currentThread().interrupt();}
        catch(Exception e){
            String why=e instanceof IOException&&e.getMessage()!=null&&e.getMessage().length()<90?e.getMessage():"请检查默认麦克风和 Windows 麦克风权限。";
            mc.execute(()->{if(current==s){cancel();Companion.info("语音对话已停止。"+why);}});
        }finally{s.listening=false;}
    }
    private static byte[] capture(Session s)throws Exception{
        TargetDataLine line=null;AudioFormat f=FORMAT;
        for(int rate:new int[]{16000,48000,44100}){
            f=new AudioFormat(rate,16,1,true,false);
            if(!s.alive())return null;
            try{
                var src=source;
                line=src==null?AudioSystem.getTargetDataLine(f):src.get();line.open(f);break;
            }catch(IllegalArgumentException|LineUnavailableException e){if(line!=null)line.close();line=null;}
        }
        if(line==null)throw new LineUnavailableException();
        int size=(int)f.getSampleRate()/50*2;
        byte[] frame=new byte[size];Deque<byte[]> lead=new ArrayDeque<>();var data=new ByteArrayOutputStream();
        int high=0,quiet=0,frames=0,spoken=0;double floor=75;
        try{
            if(!s.alive())return null;
            line.start();s.listening=true;
            int offset=0;
            while(s.alive()&&s.speech.isEmpty()){
                if(AudioBridge.speaking()||com.dwinovo.numen.api.client.stt.VoiceInputController.isActive())return null;
                int available=Math.min(size-offset,line.available())&~1;
                if(available<=0){Thread.sleep(8);continue;}
                int read=line.read(frame,offset,available);
                if(read<=0){Thread.sleep(5);continue;}
                offset+=read;if(offset<size)continue;offset=0;
                long sum=0;for(int i=0;i<size;i+=2){int v=(short)((frame[i]&255)|(frame[i+1]<<8));sum+=(long)v*v;}
                double energy=Math.sqrt(sum/(double)(size/2));
                boolean loud=energy>Math.max(215,Math.min(1800,floor*3.0));
                if(data.size()==0){
                    if(!loud)floor=.945*floor+.055*energy;
                    lead.addLast(frame.clone());if(lead.size()>13)lead.removeFirst();
                    high=loud?high+1:Math.max(0,high-1);
                    if(high<3)continue;
                    for(var part:lead)data.write(part);lead.clear();spoken=3;
                }else data.write(frame);
                frames++;
                if(energy>Math.max(135,floor*1.75)){quiet=0;spoken++;}else quiet++;
                if(quiet>=43||frames>=1350){
                    if(spoken>=7)break;
                    high=quiet=frames=spoken=0;data.reset();
                }
            }
        }finally{s.listening=false;try{line.stop();}finally{line.close();}}
        if(!s.alive()||!s.speech.isEmpty()||spoken<7)return null;
        byte[] raw=data.toByteArray();
        if(f.matches(FORMAT))return raw;
        try(var stream=new AudioInputStream(new ByteArrayInputStream(raw),f,raw.length/f.getFrameSize());
            var converted=AudioSystem.getAudioInputStream(FORMAT,stream)){return converted.readAllBytes();}
    }
    static String transcribe(byte[] pcm)throws Exception{
        if(AudioBridge.local())return AudioBridge.recognize(pcm);
        Path temp=Files.createTempFile("carpet-voice-",".wav");
        try(var wave=new AudioInputStream(new ByteArrayInputStream(pcm),FORMAT,pcm.length/2)){
            AudioSystem.write(wave,AudioFileFormat.Type.WAVE,temp.toFile());
            return VoiceBackend.recognize(temp);
        }finally{Files.deleteIfExists(temp);}
    }
}
