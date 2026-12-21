package paipai.bridge;

import com.dwinovo.numen.api.client.screen.NumenScreen;
import com.dwinovo.numen.api.client.screen.PopupMenu;
import com.dwinovo.numen.api.client.ui.widget.UiRoot;
import net.minecraft.class_310;
import java.util.UUID;
import com.dwinovo.numen.api.client.screen.settings.SettingsWindow;
import java.util.List;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import paipai.ChatModels;

@Mixin(value=NumenScreen.class,remap=false)
abstract class WorkspaceMixin implements ChatModels.Host {
    @Shadow @Final private SettingsWindow settings;
    @Shadow @Final private com.dwinovo.numen.api.client.screen.chat.ChatPage page;
    public boolean aiplayer$memory(){
        if(!page.showMemory())return false;
        settings.hide();
        return true;
    }
    @Shadow @Final private UiRoot overlayUi;
    public UiRoot aiplayer$prompts(){return overlayUi;}
    @Shadow private PopupMenu contextMenu;
    @Shadow private String room;
    @Shadow private int railX, panelW;
    @Shadow private UUID solo(){throw new AssertionError();}
    public UUID aiplayer$target(){return room==null?solo():null;}
    public void aiplayer$menu(List<PopupMenu.Item> rows,int x,int y){
        if(contextMenu==null)contextMenu=new PopupMenu(class_310.method_1551().field_1772);
        int anchor=Math.min(railX+panelW-4,Math.max(x,railX+210));
        contextMenu.open(overlayUi,rows,anchor,y,false);
    }
    public void aiplayer$settings(String page){settings.show(page);}
    @Inject(method="method_25426",at=@At("TAIL"))
    private void aiplayer$resume(CallbackInfo ci){settings.restoreMedia();}
    @Inject(method="method_25432",at=@At("HEAD"))
    private void aiplayer$leave(CallbackInfo ci){settings.stopMedia();}
}