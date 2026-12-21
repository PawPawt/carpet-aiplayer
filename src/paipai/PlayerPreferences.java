package paipai;

import com.dwinovo.numen.api.client.agent.Conversations;
import com.dwinovo.numen.api.client.ui.RowPlace;
import com.dwinovo.numen.api.client.ui.frame.Frame;
import com.dwinovo.numen.api.client.ui.part.PageKit;
import java.util.List;
import net.minecraft.class_310;
import net.minecraft.class_6599;

/** All visible controls use the conversation workspace's palette, fonts and frame event registry. */
public final class PlayerPreferences {
    private static final List<String> ROUTES=List.of("local","numen","codex");
    private static final List<String> ENGINES=List.of("auto","cpu","cuda");
    private MediaChecks media=new MediaChecks();
    private String pending="";
    private long deadline;
    private int x,y,w,group;
    private Frame f;
    private long refresh;
    private final boolean[] installed=new boolean[AiModels.all.size()];
    private String status="";
    public void enter(){pending="";refresh=0;media.close();media=new MediaChecks();}
    public void close(){media.close();pending="";}
    static String label(String route){return switch(route){
        case "numen"->"原版接口"; case "codex"->"Codex 登录"; default->"本地 Qwen";};}
    static String current(){return "local".equals(AiModels.route)?"Qwen "+AiModels.selected().params()+" · "+AiModels.engine():label(AiModels.route);}
    private static boolean busy(){
        if(LocalModel.busy()||Companion.requestBusy())return true;
        if(class_310.method_1551().field_1724==null)return false;
        var chats=Conversations.instance();
        return chats.all().stream().anyMatch(chats::canAbort);
    }
    private static boolean idle(){
        if(!busy())return true;
        AiModels.notice="伙伴正在处理任务，请等它完成或先停止任务。";return false;
    }
    static boolean switchTo(String route,AiModels.Model m){
        if(route.equals(AiModels.route)&&m==AiModels.selected())return true;
        if(!idle())return false;
        if("local".equals(route)&&!m.installed()){AiModels.notice="请先下载本地模型。";return false;}
        if(!AgentBridge.select(route,m))return false;
        AiModels.notice="已切换到 "+current()+"，下次请求生效。";
        return true;
    }
    private boolean confirmed(String key){
        if(key.equals(pending)&&System.nanoTime()<deadline){pending="";return true;}
        pending=key;deadline=System.nanoTime()+12_000_000_000L;return false;
    }
    private void source(String route){
        if(route.equals(AiModels.route)){pending="";return;}
        if(!route.equals("local")&&!confirmed(route))return;
        pending="";
        if(route.equals("local")&&!AiModels.selected().installed()){
            var ready=AiModels.all.stream().filter(AiModels.Model::installed).findFirst();
            if(ready.isPresent()){switchTo(route,ready.get());return;}
        }
        switchTo(route,AiModels.selected());
    }
    private void model(AiModels.Model m){
        if(AiModels.downloading==m){AiModels.pause();return;}
        if(m.installed()){pending="";switchTo("local",m);}
        else if(AiModels.downloading==null&&confirmed(m.id()))AiModels.download(m);
    }
    private void note(String text){
        if(text!=null&&!text.isBlank())y+=PageKit.paragraph(f,x+2,y,w-4,text,f.pal().text2())+6;
    }
    private void begin(){group=y;}
    private void end(){PageKit.groupFrame(f,x,group,w,y-group);y+=8;}
    private void row(String id,String icon,String text,String detail,String value,RowPlace pos,Runnable run){
        y+=PageKit.navRow(f,"aip:"+id,x,y,w,icon,text,detail,value,false,pos,run);
    }
    public int draw(Frame frame,int left,int top,int width,boolean voice){
        f=frame;x=left;y=top;w=width;
        if(System.nanoTime()>=deadline)pending="";
        if(voice)sound();else models();
        f=null;return y;
    }
    private void models(){
        long now=System.nanoTime();
        if(now>=refresh){
            for(int i=0;i<installed.length;i++)installed[i]=AiModels.all.get(i).installed();
            status=LocalModel.status();refresh=now+500_000_000L;
        }
        note("所有伙伴共用  ·  "+current());
        begin();
        if(w>=245){
            y+=PageKit.segmentRow(f,"aip:source",x,y,w,"模型来源",List.of("本地 Qwen","原版接口","Codex"),null,
                ROUTES.indexOf(AiModels.route),RowPlace.ONLY,null,i->source(ROUTES.get(i)));
        }else for(int i=0;i<ROUTES.size();i++){
            var route=ROUTES.get(i);
            boolean confirm=pending.equals(route);
            String name=confirm?"再次点击确认 · "+label(route):label(route);
            y+=PageKit.radioRow(f,"aip:route:"+route,x,y,w,name,null,AiModels.route.equals(route),
                RowPlace.of(i,ROUTES.size()),()->source(route));
        }
        end();
        if(ROUTES.contains(pending))note("可能向联网服务发送对话和游戏状态并产生费用。再点一次确认切换到"+label(pending)+"。");
        else if(AiModels.route.equals("numen"))note("使用伙伴资料中绑定的模型。请在「接口配置」里管理模型。");
        else if(AiModels.route.equals("codex")){
            note(Codex.mode()+" · 对话和游戏状态可能发送到云端并消耗额度。");
            if(class_310.method_1551().field_1724!=null){
                begin();
                var actions=List.of("login","shared","logout");
                for(int i=0;i<actions.size();i++){
                    String cmd=actions.get(i);
                    row(cmd,null,List.of("登录独立账号","切回共用账号","退出独立账号").get(i),null,
                        cmd.equals(pending)?"再次确认":"",RowPlace.of(i,3),()->{
                            if(confirmed(cmd)&&idle())Companion.handle(cmd,"");
                        });
                }end();
            }else note("进入世界后可管理登录账号。");
        }
        if(!AiModels.notice.isEmpty()&&!AiModels.notice.startsWith("已切换到 "))note(AiModels.notice);
        begin();
        y+=PageKit.segmentRow(f,"aip:engine",x,y,w,"本地推理",List.of("自动","CPU","CUDA"),null,
            ENGINES.indexOf(AiModels.backend),RowPlace.ONLY,null,i->{
                if(idle()){AiModels.save(AiModels.selected(),ENGINES.get(i),AiModels.voice);refresh=0;}
            });
        end();
        begin();
        for(int i=0;i<AiModels.all.size();i++){
            var m=AiModels.all.get(i);
            boolean active=AiModels.downloading==m;
            String action=active?"暂停 "+AiModels.percent+"%":installed[i]?
                (AiModels.route.equals("local")&&m==AiModels.selected()?"使用中":"使用"):
                pending.equals(m.id())?"确认下载":AiModels.downloading!=null?"等待":"下载";
            row("model"+i,null,"Qwen2.5  "+m.params(),m.size()+" · "+m.quant()+" · 建议显存 "+m.gpu(),action,
                RowPlace.of(i,installed.length),()->model(m));
        }
        end();
        begin();
        row("check","cpu","本地推理",null,LocalModel.busy()?"忙碌中":"实测",RowPlace.ONLY,()->{
            if(!idle())return;
            if(LocalModel.ready()){LocalModel.test();refresh=0;}else AiModels.notice=LocalModel.status();
        });end();
        note(status);
        note("自动模式优先使用 CUDA。模型从 Qwen 官方仓库下载，完成后校验文件。");
    }
    private void sound(){
        begin();
        y+=PageKit.segmentRow(f,"aip:audio",x,y,w,"语音来源",List.of("本地","原版"),null,
            AudioBridge.local()?0:1,RowPlace.ONLY,null,i->{
                String value=i==0?"local":"numen";
                if(value.equals(AiModels.audio)){pending="";return;}
                if(i==1&&!confirmed("voice"))return;
                media.close();media=new MediaChecks();pending="";
                String old=AiModels.audio;AiModels.audio=value;
                if(!AiModels.save(AiModels.selected(),AiModels.backend,AiModels.voice))AiModels.audio=old;
            });
        end();
        if("voice".equals(pending))note("原版语音可能把录音和文字发送到联网服务。再次点「原版」确认。");
        if(AudioBridge.local()){
            begin();
            y+=PageKit.toggleRow(f,"aip:voice",x,y,w,0,"本地语音",null,AiModels.voice,RowPlace.FIRST,null,()->{
                if(AiModels.voice||VoiceBackend.available())AiModels.save(AiModels.selected(),AiModels.backend,!AiModels.voice);
                else AiModels.notice="请检查本机语音识别组件。";
            });
            row("tone","wave","音色",null,VoiceTone.label(),RowPlace.MIDDLE,()->media.voice(true));
            row("rate",null,"语速",null,VoiceTone.speed(),RowPlace.MIDDLE,()->{if(!VoiceTone.serena())media.voice(false);});
            row("listen",media.previewing()?"stop":"play","试听声音",null,media.previewing()?"停止":"播放",RowPlace.LAST,
                ()->{if(media.mike==null)media.preview();});
            end();note(media.speech());
            if(VoiceTone.serena())note("Serena 使用原速。点击音色可依次切换其他本地声音。");
        }else note("在伙伴设置的「识别服务」和「声线库」管理原版语音服务。");
        begin();
        row("mic","mic","测试本地识别",null,media.recording?"结束录音":media.mike!=null?"识别中":"开始",RowPlace.FIRST,
            ()->{if(!media.previewing()&&(media.mike==null||media.recording))media.testMic();});
        row("key","gear","按键设置",null,"连续对话 "+VoiceInput.binding(),RowPlace.LAST,()->{
            var mc=class_310.method_1551();
            mc.method_1507(new class_6599(mc.field_1755,mc.field_1690));
        });end();
        note(media.test.isBlank()?"识别测试最多录音 8 秒，仅在本地显示文字，不会提交任务。":media.test);
        if(AiModels.notice.contains("失败")||AiModels.notice.contains("语音"))note(AiModels.notice);
    }
}