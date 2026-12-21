package paipai;
import net.minecraft.*;
import javax.sound.sampled.*;
import java.io.*;
import java.util.*;

public final class AgentScreen extends class_437 {
    final class_437 parent;
    int x,y,w,b;
    String pending="";
    volatile String test="";
    volatile boolean recording,closed;
    volatile Thread mike;
    final Map<String,class_4185> tabs=new LinkedHashMap<>();
    class_4185 mic,speech;
    public AgentScreen(class_437 parent){super(t("AI 玩家 · 伙伴设置"));this.parent=parent;}
    static class_2561 t(String s){return class_2561.method_43470(s);}
    class_4185 btn(int xx,int yy,int ww,String text,Runnable task){
        var button=class_4185.method_46430(t(text),ignored->task.run()).method_46434(xx,yy,ww,20).method_46431();method_37063(button);return button;
    }
    static String label(String key){return key.equals("local")?"本地 Qwen":key.equals("numen")?"原版接口":"Codex 登录";}
    void choose(String key){
        if(!key.equals("local")&&!pending.equals(key)){pending=key;return;}
        AgentBridge.select(key);pending="";
    }
    @Override protected void method_25426(){
        closed=false;w=Math.min(472,field_22789-20);b=(w-8)/3;x=(field_22789-w)/2;y=Math.max(3,(field_22790-218)/2);
        tabs.clear();
        for(String k:List.of("numen","codex","local"))tabs.put(k,btn(x+tabs.size()*(b+4),y+37,b,label(k),()->choose(k)));
        btn(x,y+90,b,"模型与下载",()->field_22787.method_1507(new ModelScreen(this)));
        speech=btn(x+b+4,y+90,b,"",()->{
            String old=AiModels.audio;
            AiModels.audio=AudioBridge.local()?"numen":"local";
            if(!AiModels.save(AiModels.selected(),AiModels.backend,AiModels.voice))AiModels.audio=old;
        });
        mic=btn(x+(b+4)*2,y+90,b,"测试识别",this::testMic);
        btn(x,y+184,b,"按键设置",()->field_22787.method_1507(new class_6599(this,field_22787.field_1690)));
        btn(x+b+4,y+184,b,"音色与试听",()->field_22787.method_1507(new ModelScreen(this)));
        btn(x+2*(b+4),y+184,b,"完成",this::method_25419);
        method_25393();
    }
    void testMic(){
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
                if(closed)return;recording=false;test="正在本地识别…";
                String r=AudioBridge.recognize(bytes.toByteArray());test=r.isBlank()?"没有听清，请靠近麦克风再说一次。":"听到「"+r+"」";
            }catch(Exception e){test=e instanceof IOException?e.getMessage():"请检查默认麦克风和录音权限。";}
            finally{recording=false;mike=null;}
        },"SenseVoice test");mike.setDaemon(true);mike.start();
    }
    @Override public void method_25432(){closed=true;recording=false;super.method_25432();}
    @Override public void method_25419(){field_22787.method_1507(parent);}
    @Override public void method_25393(){
        tabs.forEach((k,v)->{v.field_22763=!AiModels.route.equals(k);v.method_25355(t((!v.field_22763?"✓ ":pending.equals(k)?"确认 ":"")+label(k)));});
        speech.method_25355(t(AudioBridge.local()?"语音 · 本地":"语音 · 原版"));
        mic.method_25355(t(recording?"结束录音":"测试识别"));mic.field_22763=recording||mike==null;
    }
    void row(class_332 g,String s,int h,int color){
        g.method_51433(field_22793,field_22793.method_27523(s,w-8),x+4,y+h,color,false);
    }
    @Override public void method_25420(class_332 g,int mx,int my,float dt){
        super.method_25420(g,mx,my,dt);
        g.method_25294(0,0,field_22789,field_22790,0xBD060D17);g.method_25294(x-6,y-1,x+w+6,y+212,0xF214202D);
        g.method_25294(x-6,y-1,x+w+6,y+1,0xFF63DFC1);
        int fg=0xFFE9F3FF,dim=0xFFB7C9DB,teal=0xFF7DE6CA;
        row(g,"carpet-aiplayer    /    伙伴设置",9,teal);g.method_51433(field_22793,"3.1.0",x+w-4-field_22793.method_1727("3.1.0"),y+9,dim,false);
        row(g,"任务执行模型",24,fg);
        row(g,!pending.isEmpty()?"联网时会发送对话、环境和执行记录，可能多次计费。再点确认。":
            switch(AiModels.route){case "codex"->Codex.mode()+"   /ai login 独立登录    /ai shared 共用";case "numen"->"沿用每个伙伴在伙伴面板绑定的提供商和模型。";default->AiModels.selected().name()+" · "+AiModels.engine()+" · 不自动转云端";},64,pending.isEmpty()?dim:0xFFFFCB87);
        row(g,"语音与模型",78,fg);
        row(g,AudioBridge.local()?("SenseVoice 中文 · "+(AiModels.voice?VoiceTone.label():"已关闭")+"    测试录音不会发给伙伴。"):"使用原版语音配置。测试识别始终使用本地模型。",117,dim);
        row(g,test.isBlank()?"在伙伴列表选中伙伴，按住快捷语音键或发送 @AI 任务。":test,134,teal);
        row(g,"连续对话键  "+VoiceInput.binding()+"       停止当前任务  /ai stop",152,fg);
        row(g,"下载由你选择，已安装的本地模型可以直接使用。",167,dim);
    }
}