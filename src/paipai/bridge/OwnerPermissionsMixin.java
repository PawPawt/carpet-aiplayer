package paipai.bridge;

import com.dwinovo.numen.api.permission.PermissionStore;
import com.dwinovo.numen.permission.Preset;
import com.dwinovo.numen.permission.Settings;
import java.util.UUID;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import paipai.OwnerPermissions;

/** Apply the game's built-in preset only for the integrated world's local owner. */
@Mixin(value=PermissionStore.class,remap=false)
abstract class OwnerPermissionsMixin {
    @Shadow @Final private UUID owner;

    @Inject(method="settingsOf",at=@At("RETURN"),cancellable=true)
    private void ai$ownerPreset(UUID companion,CallbackInfoReturnable<Settings> result){
        if(OwnerPermissions.enabled(owner))result.setReturnValue(result.getReturnValue().with(Preset.BYPASS));
    }
}
