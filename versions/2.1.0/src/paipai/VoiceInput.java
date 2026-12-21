package paipai;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.minecraft.*;
import javax.sound.sampled.*;
import java.io.*;
import java.nio.file.*;

/** The microphone is opened only on a physical keypress in a locally hosted world. */
final class VoiceInput {
    private static class_304 key;
    private static volatile Clip current;
    private static final AudioFormat FORMAT=new AudioFormat(16000,16,1,true,false);
    private static final class Clip {
        volatile boolean stop,cancel,decoding;
        final long start=System.nanoTime();
        volatile Thread worker;
        volatile TargetDataLine line;
    }
    static String binding(){return key==null?"V":key.method_16007().getString();}
    static void init(){
        key=KeyBindingHelper.registerKeyBinding(new class_304("key.carpet-aiplayer.voice",86,"key.categories.carpet-aiplayer"));
        ClientTickEvents.END_CLIENT_TICK.register(VoiceInput::tick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc->{cancel();AiModels.pause();LocalModel.cancel();});
    }
    static void cancel(){
        Clip clip=current;if(clip==null)return;
        current=null;clip.cancel=true;clip.stop=true;
        if(clip.worker!=null)clip.worker.interrupt();
    }
    private static void overlay(class_310 mc,String text){
        mc.field_1705.method_1758(class_2561.method_43470(text),false);
    }
    private static boolean inWorld(class_310 mc){
        return mc.field_1724!=null&&mc.method_1576()!=null&&mc.field_1755==null&&mc.method_1569();
    }
    private static void tick(class_310 mc){
        boolean toggle=false;
        while(key.method_1436())toggle=true;
        if(!inWorld(mc)){if(current!=null)cancel();return;}
        if(toggle){
            if(!AiModels.voice){overlay(mc,"语音已关闭 · 在模组菜单 → carpet-aiplayer 中开启");return;}
            var clip=current;
            if(clip==null){
                if(!VoiceBackend.available()){overlay(mc,"未找到 Windows 本地中文语音组件");return;}
                var fresh=new Clip();current=fresh;
                var world=mc.method_1576();
                fresh.worker=new Thread(()->{
                    String text="",failure="";
                    try{text=record(fresh);}
                    catch(InterruptedException e){return;}
                    catch(IOException e){failure=e.getMessage()==null?"语音转换失败":e.getMessage();}
                    catch(Exception e){failure="无法录音，请检查默认麦克风与 Windows 麦克风权限";}
                    finally{
                        String message=text,problem=failure;
                        mc.execute(()->{
                            if(current!=fresh)return;current=null;
                            if(fresh.cancel||!AiModels.voice||!inWorld(mc)||mc.method_1576()!=world)return;
                            present(mc,message,problem);
                        });
                    }
                },"MC_GPT local voice");
                fresh.worker.setDaemon(true);fresh.worker.start();
            }else clip.stop=true;
        }
        Clip clip=current;
        if(clip!=null){
            long seconds=(System.nanoTime()-clip.start)/1_000_000_000L;
            if(seconds>=15)clip.stop=true;
            overlay(mc,clip.stop||clip.decoding?"正在本地识别…":clip.line==null?"正在打开麦克风…":"● 录音 "+seconds+" / 15 秒  ·  再按 "+binding()+" 结束");
        }
    }
    private static void present(class_310 mc,String message,String problem){
        if(!problem.isBlank()){Companion.info(problem);return;}
        String text=message.replaceAll("[\\p{Cc}\\p{Cf}§]+"," ").strip().replaceFirst("(?i)^(?:@?AI|＠AI|@MC_GPT)[,，:： ]*","").replaceFirst("[。！!，,]+$","").strip();
        if(text.isBlank()){overlay(mc,"没听清，请靠近麦克风再试");return;}
        if(text.length()>240)text=text.substring(0,240);
        overlay(mc,"检查文字后回车发送给 AI，Esc 取消");
        mc.method_1507(new class_408("@AI "+text));
    }
    private static String record(Clip clip)throws Exception{
        var data=new ByteArrayOutputStream();
        AudioFormat actual=FORMAT;
        TargetDataLine input=null;
        for(int rate:new int[]{16000,48000,44100}){
            var f=new AudioFormat(rate,16,1,true,false);
            try{
                if(clip.stop||clip.cancel)return "";
                input=AudioSystem.getTargetDataLine(f);input.open(f);actual=f;break;
            }catch(IllegalArgumentException|LineUnavailableException e){if(input!=null)input.close();input=null;}
        }
        if(input==null)throw new LineUnavailableException();
        try{
            if(clip.cancel||clip.stop)return "";
            input.start();clip.line=input;
            int max=(int)actual.getFrameRate()*actual.getFrameSize()*15;
            byte[] buffer=new byte[4096];
            while(!clip.cancel&&System.nanoTime()-clip.start<15_000_000_000L&&data.size()<max){
                int n=Math.min(Math.min(buffer.length,input.available()),max-data.size())&~1;
                if(n>0){int got=input.read(buffer,0,n);if(got>0)data.write(buffer,0,got);}
                else if(clip.stop)break;
                else Thread.sleep(12);
            }
        }finally{clip.line=null;input.close();}
        clip.decoding=true;
        if(clip.cancel||data.size()<actual.getFrameRate()*.32)return "";
        try(var raw=new AudioInputStream(new ByteArrayInputStream(data.toByteArray()),actual,data.size()/actual.getFrameSize());
            var converted=actual.matches(FORMAT)?raw:AudioSystem.getAudioInputStream(FORMAT,raw)){
            return transcribe(converted.readAllBytes());
        }
    }
    static String transcribe(byte[] pcm)throws Exception{
        Path temp=Files.createTempFile("carpet-voice-",".wav");
        try(var wave=new AudioInputStream(new ByteArrayInputStream(pcm),FORMAT,pcm.length/2)){
            AudioSystem.write(wave,AudioFileFormat.Type.WAVE,temp.toFile());
            return VoiceBackend.recognize(temp);
        }finally{Files.deleteIfExists(temp);}
    }
}
