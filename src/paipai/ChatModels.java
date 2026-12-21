package paipai;

import com.dwinovo.numen.api.client.screen.PopupMenu;
import com.dwinovo.numen.api.client.ui.*;
import com.dwinovo.numen.api.client.ui.frame.Frame;
import com.dwinovo.numen.api.client.ui.part.NamePill;
import net.minecraft.class_310;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import com.dwinovo.numen.api.client.agent.NumenRoster;
import com.dwinovo.numen.api.network.NumenNetwork;
import com.dwinovo.numen.api.network.payload.OfflineRequestPayload;
import com.dwinovo.numen.api.network.payload.SummonRequestPayload;
import com.dwinovo.numen.api.entity.SummonSetup;

public final class ChatModels {
    public interface Host {
        void aiplayer$menu(List<PopupMenu.Item> choices,int x,int y);
        void aiplayer$settings(String page);
        boolean aiplayer$memory();
        UUID aiplayer$target();
    }
    private ChatModels(){}
    public static void header(Frame f,NamePill.Model m,int left,int width,int top,Runnable profile){
        if(!(class_310.method_1551().field_1755 instanceof Host host) || width<84){
            NamePill.render(f,m,left,width,top,profile);return;
        }
        var s=f.surface();var pal=f.pal();
        UUID id=host.aiplayer$target();
        var entry=id==null?null:NumenRoster.instance().entry(id);
        boolean full=width>=254;
        int actionW=entry==null||width<120?0:full?45:22;
        int reserve=actionW==0?0:actionW+5;
        int available=width-reserve;
        String current=PlayerPreferences.current();
        String label=available>=224?current:available>=135?(AiModels.route.equals("local")?AiModels.selected().params():AgentBridge.label()):"";
        int w=label.isEmpty()?22:Math.min(available/2-5,s.textWidth(label)+35);
        int gap=5, edge=6, space=available-w-gap-edge*2;
        String name=TextClip.fit(s,m.name(),Math.max(9,space-46));
        int nameW=Math.min(space,44+s.textWidth("§l"+name));
        int start=left+(available-nameW-gap-w)/2, x=start+nameW+gap, y=top+NamePill.TOP;
        s.fillGradient(left,top,width,16,pal.solid(),PanelPalette.fade(pal.solid(),0));
        NamePill.render(f,new NamePill.Model(m.key(),m.avatar(),m.lead(),name,m.note(),m.icon(),m.paneOpen()),start,nameW,top,profile);
        int h=NamePill.HEIGHT;
        float hover=f.hover("ai:chat:model",f.over(x,y,w,h));
        s.roundRect(x,y,w,h,6,pal.solid(),0,0f);
        s.roundRect(x,y,w,h,5,PanelPalette.fade(pal.s2(),hover),0,0);
        f.icon("cpu",x+6,y+5,10,pal.text2(),0);
        if(!label.isEmpty()){
            f.text(TextClip.fit(s,label,w-33),x+20,NumenStyle.textTop(y,h),pal.text());
            f.icon("down",x+w-12,y+6,8,pal.text2(),0);
        }
        f.tip(x,y,w,h,"切换模型 · "+current+" · 所有伙伴共用");
        f.hit(x,y,w,h,()->menu(host,x+w,y+h+2));
        if(actionW>0){
            boolean offline=entry.outside().isOutside();
            int ax=x+w+gap;
            String action=offline?"召回":"踢出";
            int ink=offline?pal.accent():pal.text2();
            float hot=f.hover("ai:presence",f.over(ax,y,actionW,h));
            s.roundRect(ax,y,actionW,h,6,pal.solid(),0,0f);
            s.roundRect(ax,y,actionW,h,5,PanelPalette.fade(pal.s2(),hot),0,0);
            f.icon(offline?"user-plus":"out",ax+6,y+5,10,ink,0);
            if(full)f.text(action,ax+20,NumenStyle.textTop(y,h),ink);
            f.tip(ax,y,actionW,h,offline?"召回 "+entry.name():"让 "+entry.name()+" 下线，保留背包和记忆");
            f.hit(ax,y,actionW,h,()->presence(host,entry,ax+actionW,y+h+2));
        }
    }
    // Never construct a server command from a name. Re-read the roster on confirmation.
    private static void presence(Host host,NumenRoster.Entry target,int x,int y){
        boolean offline=target.outside().isOutside();
        String action=offline?"召回":"踢出";
        String name=target.name();
        host.aiplayer$menu(List.of(
            new PopupMenu.Item("person",name,false,()->{}),
            new PopupMenu.Item("book",offline?"从上次下线的位置回来":"保留背包、位置和对话",false,()->{}),
            PopupMenu.SEPARATOR,
            new PopupMenu.Item(offline?"user-plus":"out","确认"+action+" "+name,!offline,()->{
                var current=NumenRoster.instance().entry(target.uuid());
                if(class_310.method_1551().field_1755!=host || !target.uuid().equals(host.aiplayer$target())
                        || current==null || !name.equals(current.name()) || current.outside().isOutside()!=offline)return;
                if(offline)NumenNetwork.sendToServer(new SummonRequestPayload(name,SummonSetup.NONE));
                else NumenNetwork.sendToServer(new OfflineRequestPayload(target.uuid()));
            }),
            new PopupMenu.Item("x","取消",false,()->{})),x,y);
    }
    private static void menu(Host host,int x,int y){
        List<PopupMenu.Item> menu=new ArrayList<>();
        for(var m:AiModels.all)if(m.installed()){
            menu.add(PopupMenu.Item.choice("Qwen2.5 · "+m.params(),AiModels.route.equals("local")&&m==AiModels.selected(),
                ()->{if(!PlayerPreferences.switchTo("local",m))host.aiplayer$settings("ai-model");}));
        }
        if(!menu.isEmpty())menu.add(PopupMenu.SEPARATOR);
        for(String route:List.of("codex","numen")){
            String name=PlayerPreferences.label(route);
            menu.add(PopupMenu.Item.choice(name,AiModels.route.equals(route),()->{
                if(AiModels.route.equals(route))return;
                host.aiplayer$menu(List.of(
                    new PopupMenu.Item("plug","将联网发送对话和游戏信息",false,()->{}),
                    new PopupMenu.Item("q","可能产生费用",false,()->{}),
                    new PopupMenu.Item("check","确认切换至"+name,false,()->{
                        if(!PlayerPreferences.switchTo(route,AiModels.selected()))host.aiplayer$settings("ai-model");
                    }),new PopupMenu.Item("x","取消",false,()->{})),x,y);
            }));
        }
        menu.add(PopupMenu.SEPARATOR);
        menu.add(new PopupMenu.Item("gear","模型与下载",false,()->host.aiplayer$settings("ai-model")));
        menu.add(new PopupMenu.Item("mic","语音与按键",false,()->host.aiplayer$settings("ai-voice")));
        menu.add(new PopupMenu.Item("book","伙伴记忆",false,host::aiplayer$memory));
        host.aiplayer$menu(menu,x,y);
    }
}
