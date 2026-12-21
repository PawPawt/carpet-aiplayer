package paipai.bridge;

import com.dwinovo.numen.api.entity.NumenPlayer;
import com.dwinovo.numen.api.entity.Controls;
import net.minecraft.class_2338;
import net.minecraft.class_4050;
import net.minecraft.class_7923;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import java.util.function.Consumer;
import paipai.LocalTasks;

@Mixin(targets="com.dwinovo.numen.plugins.minecraft.act.BlockDigger",remap=false)
abstract class TreeDigMixin {
    @Shadow @Final private NumenPlayer player;
    @Unique private boolean ai$held;
    @Unique private boolean ai$previous;
    @Unique private boolean ai$key;
    @Unique private class_4050 ai$pose;
    @Inject(method="digStep",at=@At(value="INVOKE",target="Lcom/dwinovo/numen/api/entity/Controls;stop()V",shift=At.Shift.AFTER))
    private void ai$before(class_2338 pos,Consumer<?> sink,CallbackInfoReturnable<?> cir){
        if(!LocalTasks.cutting(player.method_5667()))return;
        var state=player.method_37908().method_8320(pos);
        if(!class_7923.field_41175.method_10221(state.method_26204()).method_12832().endsWith("_log"))return;
        ai$previous=player.method_5715();
        ai$held=true;
        ai$key=player.controls().held(Controls.Key.SNEAK);
        ai$pose=player.method_18376();
        player.controls().press(Controls.Key.SNEAK);
        player.method_5660(true);
        // FallingTree checks the actual crouching pose in the same tick as the swing.
        if(ai$pose==class_4050.field_18076)player.method_18380(class_4050.field_18081);
    }
    @Inject(method="digStep",at=@At("RETURN"))
    private void ai$after(class_2338 pos,Consumer<?> sink,CallbackInfoReturnable<?> cir){
        if(ai$held){
            if(player.method_18276())player.method_18380(ai$pose);
            player.method_5660(ai$previous);
            player.controls().set(Controls.Key.SNEAK,ai$key);
            ai$held=false;
        }
    }
}
