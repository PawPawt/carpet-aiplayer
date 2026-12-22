package paipai.bridge;

import com.dwinovo.numen.api.agent.conversation.Conversation;
import com.dwinovo.numen.api.client.agent.Conversations;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import paipai.AgentBridge;

@Mixin(value=Conversations.class,remap=false)
abstract class CancelMixin {
    @Inject(method="abort",at=@At("HEAD"))
    private void ai$abort(Conversation conversation,CallbackInfo c){
        if(net.minecraft.class_310.method_1551().field_1724!=null)
            AgentBridge.cancel(((Conversations)(Object)this).soloOf(conversation));
    }
}
