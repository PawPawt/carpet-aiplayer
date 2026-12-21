package paipai.bridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import com.dwinovo.numen.api.entity.NumenPlayer;
import net.minecraft.*;
import paipai.Handoff;
/** tryDrop has already obtained the owner's permission and removed the exact stack. */
@Mixin(targets="com.dwinovo.numen.plugins.minecraft.task.inventory.DropCompanionTask",remap=false)
abstract class HandoffMixin {
 @Redirect(method="tryDrop",at=@At(value="INVOKE",target="Lcom/dwinovo/numen/api/entity/NumenPlayer;method_7328(Lnet/minecraft/class_1799;Z)Lnet/minecraft/class_1542;"),require=1)
 private class_1542 deliver(NumenPlayer who,class_1799 stack,boolean random){
    if(Handoff.accept(who,stack))return null;
    return who.method_7328(stack,random);
 }
}