package paipai;
import javax.sound.sampled.*;
import java.io.*;

/** Runs tests only on explicit clicks; leaving the tab clears transient results. */
final class MediaChecks {
    volatile String test="";
    volatile boolean recording,closed;
    volatile Thread mike;
    private volatile Thread playing;
    private volatile String speechStatus="";
    private void stopPreview(){
        Thread t=playing;playing=null;
        if(t!=null){t.interrupt();VoiceSpeaker.cancel();}
    }
    private void soundChoice(boolean selectVoice){
        stopPreview();int old=VoiceTone.choice,oldRate=VoiceTone.rate;
        if(selectVoice)VoiceTone.choice=(old+1)%VoiceTone.IDS.length;
        else VoiceTone.rate=oldRate>=120?90:oldRate+10;
        if(!AiModels.save(AiModels.selected(),AiModels.backend,AiModels.voice)){
            VoiceTone.choice=old;VoiceTone.rate=oldRate;
        }
        speechStatus="";
    }
    private void listen(){
        if(playing!=null){stopPreview();speechStatus="";return;}
        speechStatus="正在试听 · "+VoiceTone.label();
        Thread t=new Thread(()->{
            String msg="";
            try{
                VoiceSpeaker.speak(VoiceTone.serena()?AudioBridge.SAMPLE:"我在呢！咱们先去收小麦，回来再做面包，好不好？");
                if(VoiceSpeaker.usedFallback())msg="神经语音未加载，这次使用了系统原声。";
            }catch(Exception e){msg="试听失败，请检查音频设备、CUDA 和语音组件。";}
            if(playing==Thread.currentThread()){speechStatus=msg;playing=null;}
        },"MC_GPT voice preview");
        playing=t;t.setDaemon(true);t.start();
    }
    void testMic(){
        if(closed)return;
        if(mike!=null){recording=false;return;}
        recording=true;test="正在收音，最多 8 秒。点「结束录音」查看文字。";
        mike=new Thread(()->{
            var fmt=new AudioFormat(16000f,16,1,true,false);
            try{
                var bytes=new ByteArrayOutputStream();
                try(var line=AudioSystem.getTargetDataLine(fmt)){
                    line.open(fmt);line.start();byte[] buf=new byte[1600];long end=System.nanoTime()+8000000000L;
                    while(recording&&!closed&&System.nanoTime()<end){int n=Math.min(buf.length,line.available())&~1;if(n==0){Thread.sleep(10);continue;}bytes.write(buf,0,line.read(buf,0,n));}
                }
                if(closed||Thread.currentThread()!=mike)return;recording=false;test="正在本地识别…";
                String r=AudioBridge.recognize(bytes.toByteArray());test=r.isBlank()?"没有听清，请靠近麦克风再说一次。":"听到「"+r+"」";
            }catch(Exception e){test=e instanceof IOException?e.getMessage():"请检查默认麦克风和录音权限。";}
            finally{if(Thread.currentThread()==mike){recording=false;mike=null;}}
        },"SenseVoice test");mike.setDaemon(true);mike.start();
    }

    String speech(){return speechStatus;}
    boolean previewing(){return playing!=null;}
    void preview(){listen();}
    void voice(boolean changeTone){soundChoice(changeTone);}
    void close(){
        closed=true;recording=false;
        Thread t=mike;
        if(t!=null)t.interrupt();
        stopPreview();test="";speechStatus="";
    }
}
