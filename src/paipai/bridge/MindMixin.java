package paipai.bridge;
import com.dwinovo.numen.api.mind.LlmMind;
import com.dwinovo.numen.api.agent.http.CancelToken;
import com.dwinovo.numen.api.agent.llm.LlmEndpoint;
import com.dwinovo.numen.api.agent.loop.*;
import com.dwinovo.numen.api.library.EntryId;
import java.util.UUID;
import java.util.function.Consumer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import paipai.AgentBridge;
@Mixin(value=LlmMind.class,remap=false)
abstract class MindMixin {
 @Inject(method="unavailable",at=@At("HEAD"),cancellable=true)
 private void check(EntryId provider,CallbackInfoReturnable<Cause> c){if(AgentBridge.active())c.setReturnValue(null);}
 @Inject(method="endpoint",at=@At("HEAD"),cancellable=true)
 private void model(EntryId provider,CallbackInfoReturnable<LlmEndpoint> c){if(AgentBridge.active())c.setReturnValue(AgentBridge.endpoint());}
 @Inject(method="ask",at=@At("HEAD"),cancellable=true)
 private void route(EntryId provider,UUID id,ModelRequest req,CancelToken cancel,Consumer<ModelPort.Delta> delta,Consumer<ModelOutcome> done,CallbackInfo c){
    if(!AgentBridge.wrapped(done)){
       c.cancel();AgentBridge.route((LlmMind)(Object)this,provider,id,req,cancel,delta,done);
    }
 }
}