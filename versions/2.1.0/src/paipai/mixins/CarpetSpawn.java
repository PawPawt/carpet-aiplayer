package paipai.mixins;

import carpet.commands.PlayerCommand;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.class_2168;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import paipai.Body;

/** Passive observer only. Carpet owns parsing, permissions, spawn position and game mode. */
@Mixin(value=PlayerCommand.class,remap=false)
abstract class CarpetSpawn {
    @Inject(method="spawn",at=@At("RETURN"),require=0,remap=false)
    private static void paipai$afterSpawn(CommandContext<class_2168> context,CallbackInfoReturnable<Integer> result){
        if(result.getReturnValueI()<=0)return;
        String name;
        try{name=context.getArgument("player",String.class);}
        catch(IllegalArgumentException ignored){return;}
        Body.onCarpetSpawn(context.getSource(),name);
    }
}
