package paipai.bridge;

import com.dwinovo.numen.api.client.ui.mc.DesktopType;
import com.dwinovo.numen.api.client.ui.mc.McDrawSurface;
import net.minecraft.class_332;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=McDrawSurface.class,remap=false)
abstract class SurfaceTypeMixin {
    @Shadow @Final private class_332 g;
    @Inject(method="drawText",at=@At("HEAD"),cancellable=true)
    private void aiplayer$paint(String text,int x,int y,int color,boolean shadow,CallbackInfo ci){
        if(DesktopType.enabled()){DesktopType.draw(g,text,x,y,color);ci.cancel();}
    }
    @Inject(method="textWidth",at=@At("HEAD"),cancellable=true)
    private void aiplayer$width(String text,CallbackInfoReturnable<Integer> ci){
        if(DesktopType.enabled())ci.setReturnValue(DesktopType.width(text));
    }
}