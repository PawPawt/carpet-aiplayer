package paipai;

import com.dwinovo.numen.api.client.screen.UiTheme;
import com.dwinovo.numen.api.client.ui.*;
import com.dwinovo.numen.api.client.ui.mc.NumenSpace;
import com.dwinovo.numen.api.client.ui.widget.UiRoot;
import net.minecraft.class_310;

/** Use the same blocking prompt in the chat, settings and Mod Menu. */
public final class ModelConfirmation implements UiRoot.Overlay {
    public interface Host { UiRoot aiplayer$prompts(); }
    private final UiRoot root;
    private final String title, detail, warning, action;
    private final Runnable accept;
    private int x,y,w;
    private static final int H=106, BH=22;
    private boolean closed;

    private ModelConfirmation(UiRoot root,String title,String detail,String warning,String action,Runnable accept){
        this.root=root;
        this.title=title;
        this.detail=detail;
        this.warning=warning;
        this.action=action;
        this.accept=accept;
    }
    private static void show(String title,String detail,String warning,String action,Runnable accept){
        if(!(class_310.method_1551().field_1755 instanceof Host host))return;
        UiRoot root=host.aiplayer$prompts();
        root.openOverlay(new ModelConfirmation(root,title,detail,warning,action,accept));
    }
    static void change(String route,Runnable accept){
        String target="codex".equals(route)?"Codex":PlayerPreferences.label(route);
        show("切换到 "+target+"？","当前使用 "+PlayerPreferences.current()+"  ·  所有伙伴共用",
            "对话和游戏信息可能发送到云端，并产生费用。","确认切换",accept);
    }
    static void download(AiModels.Model model){
        show("下载 Qwen2.5 "+model.params()+"？","文件大小  "+model.size()+"  ·  "+model.quant(),
            "支持暂停和续传。下载完成后，点击「使用」即可切换。","确认下载",()->{
                if(!model.installed() && AiModels.downloading==null)AiModels.download(model);
            });
    }
    private int buttonY(){return y+H-12-BH;}
    private int confirmX(){return x+w-82;}
    private int cancelX(){return confirmX()-62;}
    private boolean over(double mx,double my,int left,int width){
        return mx>=left&&mx<left+width&&my>=buttonY()&&my<buttonY()+BH;
    }
    private void button(IDrawSurface s,int left,int width,String text,int fill,int ink){
        s.roundRect(left,buttonY(),width,BH,5,fill,0,0);
        s.drawText(text,left+(width-s.textWidth(text))/2,NumenStyle.textTop(buttonY(),BH),ink,false);
    }
    @Override public void renderOverlay(IDrawSurface s,NumenTheme.Colors colors,int mx,int my,long now){
        if(closed)return;
        int left,top,width,height;
        if(class_310.method_1551().field_1755 instanceof AgentScreen a){
            left=a.left();top=a.top();width=a.panelW();height=a.panelH();
        }else{
            var area=NumenSpace.now().frame();
            left=area.x();top=area.y();width=area.w();height=area.h();
        }
        w=Math.min(248,width-16);x=left+(width-w)/2;y=top+(height-H)/2;
        boolean dark=UiTheme.current().isDark();
        var pal=PanelPalette.of(dark,PanelPalette.DEFAULT_ACCENT);
        s.roundRect(left,top,width,height,6,0x65000000,0,0);
        s.roundRect(x,y+2,w,H,8,0x20000000,0,0);
        s.roundRect(x,y,w,H,8,pal.solid(),pal.s3(),s.hairline());
        s.drawIcon("cpu",x+12,y+11,11,pal.accent());
        s.drawText("§l"+title,x+29,y+12,pal.text(),false);
        s.drawText(detail,x+12,y+29,pal.text2(),false);
        String line="";
        int ty=y+45;
        for(int i=0;i<warning.length();i++){
            String next=line+warning.charAt(i);
            if(s.textWidth(next)>w-24){s.drawText(line,x+12,ty,pal.text2(),false);line="";ty+=12;}
            line+=warning.charAt(i);
        }
        s.drawText(line,x+12,ty,pal.text2(),false);
        button(s,cancelX(),56,"取消",over(mx,my,cancelX(),56)?pal.s3():pal.s2(),pal.text());
        int blue=over(mx,my,confirmX(),70)?0xFF184F99:0xFF2164B8;
        button(s,confirmX(),70,action,blue,PanelPalette.ON_ACCENT);
    }
    @Override public boolean overlayClicked(double mx,double my,int button){
        if(closed||w<=0||button!=0)return true;
        boolean confirm=over(mx,my,confirmX(),70);
        if(confirm||over(mx,my,cancelX(),56)||mx<x||mx>=x+w||my<y||my>=y+H){
            root.closeOverlay(this);
            if(confirm)accept.run();
        }
        return true;
    }
    @Override public boolean overlayScrolled(double x,double y,double d){return true;}
    @Override public boolean overlayKey(int key,int mods){
        if(key==256)root.closeOverlay(this);
        return true;
    }
    @Override public boolean overlayChar(char ch){return true;}
    @Override public void closeOverlay(){closed=true;}
}
