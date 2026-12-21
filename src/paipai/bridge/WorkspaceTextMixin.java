package paipai.bridge;

import com.dwinovo.numen.api.client.ui.mc.DesktopType;
import com.dwinovo.numen.api.client.screen.Nb;
import net.minecraft.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=Nb.class,remap=false)
abstract class WorkspaceTextMixin {
    @Inject(method="text(Lnet/minecraft/class_332;Lnet/minecraft/class_327;Ljava/lang/String;III)V",at=@At("HEAD"),cancellable=true)
    private static void aiplayer$paint(class_332 g,class_327 font,String text,int x,int y,int color,CallbackInfo ci){
        if(DesktopType.enabled()){DesktopType.draw(g,text,x,y,(color>>>24)==0?color|0xff000000:color);ci.cancel();}
    }
}