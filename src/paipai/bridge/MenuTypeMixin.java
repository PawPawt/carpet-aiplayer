package paipai.bridge;
import com.dwinovo.numen.api.client.ui.mc.DesktopType;
import com.dwinovo.numen.api.client.screen.PopupMenu;
import net.minecraft.class_327;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(value=PopupMenu.class,remap=false)
abstract class MenuTypeMixin {
    @Redirect(method="open(Lcom/dwinovo/numen/api/client/ui/widget/UiRoot;Ljava/util/List;IIZI)V",at=@At(value="INVOKE",target="Lnet/minecraft/class_327;method_1727(Ljava/lang/String;)I"))
    private int aiplayer$menuWidth(class_327 font,String value){
        return DesktopType.enabled()?DesktopType.width(value):font.method_1727(value);
    }
}
