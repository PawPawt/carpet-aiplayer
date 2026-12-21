package paipai.bridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import com.dwinovo.numen.api.client.stt.*;
import com.dwinovo.numen.api.platform.services.ISttSettings;
import paipai.AudioBridge;
@Mixin(value=SttProviders.class,remap=false)
abstract class RecognitionMixin {
 @Inject(method="fromConfig",at=@At("HEAD"),cancellable=true)
 private static void backend(ISttSettings settings,CallbackInfoReturnable<SttBackend> c){
    if(AudioBridge.local())c.setReturnValue(AudioBridge.muted()?null:AudioBridge.STT);
 }
}