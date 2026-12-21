package paipai;

import com.dwinovo.numen.api.client.screen.settings.SettingsWindow;
import net.minecraft.*;
import com.dwinovo.numen.api.client.screen.settings.HostThemeColors;
import com.dwinovo.numen.api.client.ui.mc.McDrawSurface;
import com.dwinovo.numen.api.client.ui.widget.UiRoot;
import java.util.List;
import java.util.UUID;

/** Mod Menu can be used before joining a world. Host the same sections without server-dependent pages. */
public final class AgentScreen extends class_437 implements SettingsWindow.Screen, ModelConfirmation.Host {
    private final UiRoot prompts=new UiRoot();
    public UiRoot aiplayer$prompts(){return prompts;}
    private final class_437 parent;
    private final SettingsWindow window = new SettingsWindow(this,true);
    public AgentScreen(class_437 parent){ super(class_2561.method_43470("AIPlayer")); this.parent=parent; }
    @Override protected void method_25426(){ if(!window.open())window.show(); else {window.rebuilt();window.restoreMedia();} }
    public class_327 font(){return field_22793;}
    public int panelW(){return Math.min(field_22789,570);}
    public int panelH(){return Math.min(field_22790,400);}
    public int left(){return (field_22789-panelW())/2;}
    public int top(){return (field_22790-panelH())/2;}
    public UUID uuid(){return null;}
    public void rebuild(){window.rebuilt();}
    public void repaintPalette(){}
    public void tip(List<class_2561> lines,int x,int y){if(!lines.isEmpty())method_47415(lines.get(0));}
    public void close(){method_25419();}
    @Override public void method_25419(){field_22787.method_1507(parent);}
    @Override public void method_25432(){prompts.clear();window.stopMedia();super.method_25432();}
    @Override public void method_25420(class_332 g,int mx,int my,float delta){
        super.method_25420(g,mx,my,delta);
        if(window.advance(System.currentTimeMillis()))window.render(g,mx,my,!prompts.hasOverlay());
        prompts.renderOverlayLayer(new McDrawSurface(g,font()),HostThemeColors.current(),mx,my,System.currentTimeMillis());
    }
    @Override public boolean method_25402(double x,double y,int b){return prompts.hasOverlay()?prompts.mouseClicked(x,y,b):window.mouseClicked(x,y,b);}
    @Override public boolean method_25401(double x,double y,double dx,double dy){return prompts.hasOverlay()||window.mouseScrolled(x,y,dy);}
    @Override public boolean method_25404(int key,int scan,int mods){
        return prompts.hasOverlay()?prompts.keyPressed(key,mods):super.method_25404(key,scan,mods);
    }
}
