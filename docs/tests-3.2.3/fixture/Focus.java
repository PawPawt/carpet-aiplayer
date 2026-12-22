package twprobe.mixin;
import net.minecraft.class_310;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(value=class_310.class,remap=false)
abstract class Focus {
 @Inject(method="method_1569",at=@At("HEAD"),cancellable=true)
 private void qaFocus(CallbackInfoReturnable<Boolean> c){c.setReturnValue(true);}
}
