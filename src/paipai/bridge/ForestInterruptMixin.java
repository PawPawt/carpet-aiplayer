package paipai.bridge;

import com.dwinovo.numen.api.agent.conversation.Conversation;
import com.dwinovo.numen.api.client.agent.Conversations;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.List;
import paipai.ForestPlan;

@Mixin(value=Conversations.class,remap=false)
abstract class ForestInterruptMixin {
    @Inject(method="say(Lcom/dwinovo/numen/api/agent/conversation/Conversation;Ljava/lang/String;)Z",at=@At("HEAD"))
    private void ai$text(Conversation conversation,String message,CallbackInfoReturnable<Boolean> result){
        var api=(Conversations)(Object)this;
        if(api.canAbort(conversation)&&ForestPlan.interrupt(api.soloOf(conversation),message))api.abort(conversation);
    }
    @Inject(method="say(Lcom/dwinovo/numen/api/agent/conversation/Conversation;Ljava/lang/String;Ljava/util/List;)Ljava/util/concurrent/CompletableFuture;",at=@At("HEAD"))
    private void ai$media(Conversation conversation,String message,List<?> pictures,CallbackInfoReturnable<?> result){
        var api=(Conversations)(Object)this;
        if(api.canAbort(conversation)&&ForestPlan.interrupt(api.soloOf(conversation),message))api.abort(conversation);
    }
}
