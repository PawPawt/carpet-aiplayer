package paipai;

import net.minecraft.*;
import java.util.ArrayList;
import java.util.List;

public final class ModelScreen extends class_437 {
    private final class_437 parent;
    private final List<class_4185> rows=new ArrayList<>();
    private class_4185 backend,voice,network,check,keys,tone,speed,preview;
    private volatile Thread playing;
    private volatile String speechStatus="";
    private void stopPreview(){
        Thread t=playing;playing=null;
        if(t!=null){t.interrupt();VoiceSpeaker.cancel();}
    }
    @Override public void method_25432(){stopPreview();super.method_25432();}
    private void soundChoice(boolean selectVoice){
        stopPreview();int old=VoiceTone.choice,oldRate=VoiceTone.rate;
        if(selectVoice)VoiceTone.choice=(old+1)%VoiceTone.IDS.length;
        else VoiceTone.rate=oldRate>=120?90:oldRate+10;
        if(!AiModels.save(AiModels.selected(),AiModels.backend,AiModels.voice)){
            VoiceTone.choice=old;VoiceTone.rate=oldRate;
        }
        speechStatus="";update();
    }
    private void listen(){
        if(playing!=null){stopPreview();speechStatus="";update();return;}
        speechStatus="正在试听 · "+VoiceTone.label();
        Thread t=new Thread(()->{
            String msg="";
            try{
                VoiceSpeaker.speak(VoiceTone.serena()?AudioBridge.SAMPLE:"我在呢！咱们先去收小麦，回来再做面包，好不好？");
                if(VoiceSpeaker.usedFallback())msg="神经语音未加载，这次使用了系统原声。";
            }catch(Exception e){msg="试听失败，请检查音频设备、CUDA 和语音组件。";}
            if(playing==Thread.currentThread()){speechStatus=msg;playing=null;}
        },"MC_GPT voice preview");
        playing=t;t.setDaemon(true);t.start();update();
    }
    private int left,width,top,step,listY,bar,action,columns,sub,foot;
    private AiModels.Model confirm;
    private long expiry;
    private boolean wide;
    private final boolean[] present=new boolean[AiModels.all.size()];
    private int ticks;
    private static final int WHITE=0xF2F7FC,MINT=0x71E7C0,LIGHT=0xB1C7D8;
    private static class_2561 txt(String s){return class_2561.method_43470(s);}
    public ModelScreen(class_437 parent){super(txt("AI 玩家 · 本地模型与语音"));this.parent=parent;}
    private class_4185 button(int x,int y,int w,int h,String s,Runnable fn,String tip){
        var b=class_4185.method_46430(txt(s),ignored->fn.run()).method_46434(x,y,w,h).method_46431();
        if(tip!=null)b.method_47400(class_7919.method_47407(txt(tip)));
        method_37063(b);return b;
    }
    private void choose(AiModels.Model m){
        if(AiModels.downloading==m){AiModels.pause();return;}
        if(m.installed()){
            confirm=null;
            if(AiModels.save(m,AiModels.backend,AiModels.voice))AiModels.notice="已选择 "+m.name()+" · 下次本地推理生效";
        }else if(confirm==m&&System.nanoTime()<expiry){
            confirm=null;AiModels.download(m);
        }else{confirm=m;expiry=System.nanoTime()+12_000_000_000L;}
        update();
    }
    @Override protected void method_25426(){
        rows.clear();width=Math.min(556,field_22789-12);left=(field_22789-width)/2;wide=width>=395;
        step=Math.min(36,Math.max(19,(field_22790-136)/5));
        int height=step*5+131;
        top=Math.max(2,(field_22790-height)/2);bar=top+19;listY=bar+40;foot=listY+step*5;
        int bw=(width-8)/3;
        backend=button(left,bar,bw,20,"",()->{AiModels.cycle();update();},"自动优先尝试 CUDA，失败后改用 CPU。强制 CUDA 时失败会明确提示。");
        network=button(left+bw+4,bar,bw,20,"",()->field_22787.method_1507(parent instanceof AgentScreen?parent:new AgentScreen(this)),"选择 Numen 原接口、Codex 登录或本地 Qwen。可测试麦克风。");
        voice=button(left+2*bw+8,bar,width-2*bw-8,20,"",()->{
            if(!AudioBridge.local())field_22787.method_1507(parent instanceof AgentScreen?parent:new AgentScreen(this));else if(AiModels.voice||VoiceBackend.available())AiModels.save(AiModels.selected(),AiModels.backend,!AiModels.voice);
            else AiModels.notice="需要 Windows 本地中文语音组件";
            update();
        },"V 按住说话，J 连续对话。快捷键可改。点击中间的模型来源可单独测试识别。");
        action=wide?78:64;columns=width-action-10;sub=left+columns;
        for(int i=0;i<AiModels.all.size();i++){
            final var m=AiModels.all.get(i);
            int h=Math.min(20,step-2);
            rows.add(button(left+width-action-3,listY+i*step+(step-h)/2,action,h,"",()->choose(m),
                m.name()+" · "+m.quant()+"\n"+m.size()+" · 模型建议显存 "+m.gpu()+"\n仅从 Qwen 官方仓库下载，逐文件校验。需另外为游戏预留显存。"));
        }
        int y=foot+22;
        tone=button(left,y,bw,20,"",()->soundChoice(true),"Serena 使用本机 CUDA 和试听原速。可切换四种其他音色和系统原声。");
        speed=button(left+bw+4,y,bw,20,"",()->soundChoice(false),"切换 0.9、1.0、1.1 和 1.2 倍语速。");
        preview=button(left+2*bw+8,y,width-2*bw-8,20,"试听",this::listen,"在本机试听选中的声音。无需开启麦克风，点第二次可停止。");
        y+=24;
        check=button(left,y,bw,20,"实测",()->{confirm=null;LocalModel.test();},"用当前模型在本机实际生成一条短回复，检查 GPU 加载层数。不会调用云端。");
        keys=button(left+bw+4,y,bw,20,"",()->field_22787.method_1507(new class_6599(this,field_22787.field_1690)),"打开原版按键设置，查找 Carpet AI 玩家。");
        button(left+2*bw+8,y,width-2*bw-8,20,"完成",this::method_25419,"修改会自动保存，关闭菜单后下载继续。");
        update();
    }
    private void label(class_4185 b,String text){if(!b.method_25369().getString().equals(text))b.method_25355(txt(text));}
    private void update(){
        speed.field_22763=!VoiceTone.serena();
        if(confirm!=null&&System.nanoTime()>=expiry)confirm=null;
        backend.field_22763=!LocalModel.busy();
        label(backend,"推理："+AiModels.engine());label(voice,!AudioBridge.local()?"原版语音":AiModels.voice?"语音：开":"语音：关");
        label(tone,"音色："+VoiceTone.label());label(speed,"语速："+VoiceTone.speed());
        label(preview,playing!=null?"停止试听":"试听");
        label(network,AgentBridge.label());
        label(keys,"按键："+field_22793.method_27523(VoiceInput.binding(),keys.method_25368()-35));
        check.field_22763=LocalModel.ready()&&!LocalModel.busy();
        for(int i=0;i<rows.size();i++){
            var b=rows.get(i);var m=AiModels.all.get(i);
            boolean active=AiModels.downloading==m,installed=present[i]=m.installed();
            boolean selected=installed&&m==AiModels.selected();
            b.field_22763=active||(!selected&&(installed?!LocalModel.busy():AiModels.downloading==null));
            label(b,active?"暂停 "+AiModels.percent+"%":selected?"使用中":installed?"使用":confirm==m?"确认下载":"下载");
        }
    }
    @Override public void method_25393(){if(++ticks%5==0)update();}
    @Override public void method_25419(){field_22787.method_1507(parent);}
    private void draw(class_332 g,String s,int x,int y,int color,int limit){
        String show=field_22793.method_1727(s)>limit?field_22793.method_27523(s,Math.max(1,limit-7))+"…":s;
        g.method_51433(field_22793,show,x,y,color,false);
    }
    @Override public void method_25420(class_332 g,int mx,int my,float dt){
        super.method_25420(g,mx,my,dt);
        int r=left+width;
        g.method_25294(0,0,field_22789,field_22790,0xAC050B14);
        g.method_25294(left-5,top-4,r+5,foot+71,0xF2121D29);
        g.method_25294(left-5,top-4,r+5,top-2,0xFF4ED3A8);
        draw(g,"AI 玩家",left+3,top+5,MINT,49);
        draw(g,"Numen  /  模型与语音",left+53,top+5,WHITE,width-125);
        String version="3.1.0";
        draw(g,version,r-5-field_22793.method_1727(version),top+5,LIGHT,43);
        int sizeX=left+(wide?columns*25/100:columns*21/100);
        int gpuX=left+(wide?columns*49/100:columns*47/100);
        int head=bar+27;
        draw(g,"参数",left+8,head,LIGHT,47);draw(g,"文件大小",sizeX,head,LIGHT,gpuX-sizeX-2);
        draw(g,wide?"显存建议 / 示例显卡":"显存 / 示例显卡",gpuX,head,LIGHT,sub-gpuX+3);
        for(int i=0;i<rows.size();i++){
            var m=AiModels.all.get(i);
            int y=listY+i*step,mid=y+(step-9)/2;boolean selected=present[i]&&m==AiModels.selected();
            g.method_25294(left,y,r,y+step-1,selected?0xFF1D453F:i%2==0?0xFF203244:0xFF1B2939);
            if(selected)g.method_25294(left,y,left+3,y+step-1,0xFF61E3B8);
            if(AiModels.downloading==m)g.method_25294(left,y+step-3,left+width*AiModels.percent/100,y+step-1,0xFF78ACFF);
            draw(g,m.params(),left+8,mid,selected?MINT:WHITE,sizeX-left-10);
            draw(g,m.size(),sizeX,mid,LIGHT,gpuX-sizeX-3);
            draw(g,m.gpu().replace(" ","")+"  "+m.card(),gpuX,mid,WHITE,sub-gpuX+3);
        }
        String line=confirm!=null?"确认从 Qwen 下载 "+confirm.params()+"（"+confirm.size()+"）？再次点击确认":AiModels.notice.isEmpty()?LocalModel.status():AiModels.notice;
        if(!speechStatus.isBlank())line=speechStatus;
        draw(g,line,left+3,foot+6,confirm!=null?0xFFD184:MINT,width-6);
        if(field_22790>foot+88)g.method_25300(field_22793,"显存为模型估算值，运行游戏和光影还需额外空间。",field_22789/2,foot+77,LIGHT);
    }
}
