package paipai.mixins;

import net.minecraft.class_1690;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Access only. No injection into the normal boat or player tick. */
@Mixin(value=class_1690.class,remap=false)
public interface BoatAccess {
    @Invoker(value="method_7534",remap=false) void paipai$buoyancy();
    @Invoker(value="method_7549",remap=false) void paipai$paddle();
}
