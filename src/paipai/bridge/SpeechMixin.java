package paipai.bridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import com.dwinovo.numen.api.client.voice.*;
import java.util.UUID;
import paipai.AudioBridge;
@Mixin(value=SpokenVoice.class,remap=false)
abstract class SpeechMixin {
 @Inject(method="of",at=@At("HEAD"),cancellable=true)
 private static void profile(UUID id,CallbackInfoReturnable<SpokenVoice> c){
    if(AudioBridge.local())c.setReturnValue(AudioBridge.muted()||id==null?null:AudioBridge.voice());
 }
 @Inject(method="createBackend",at=@At("HEAD"),cancellable=true)
 private void backend(CallbackInfoReturnable<TtsBackend> c){
    if("carpet-local".equals(((SpokenVoice)(Object)this).profile().backend()))c.setReturnValue(AudioBridge.TTS_BACKEND);
 }
}