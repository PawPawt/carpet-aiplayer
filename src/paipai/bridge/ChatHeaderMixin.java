package paipai.bridge;

import com.dwinovo.numen.api.client.screen.chat.ChatPage;
import com.dwinovo.numen.api.client.ui.frame.Frame;
import com.dwinovo.numen.api.client.ui.part.NamePill;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import paipai.ChatModels;

@Mixin(value=ChatPage.class,remap=false)
abstract class ChatHeaderMixin {
    // Only the companion conversation. Requests and group chats retain their original headers.
    @Redirect(method="renderPill",at=@At(value="INVOKE",ordinal=2,
        target="Lcom/dwinovo/numen/api/client/ui/part/NamePill;render(Lcom/dwinovo/numen/api/client/ui/frame/Frame;Lcom/dwinovo/numen/api/client/ui/part/NamePill$Model;IIILjava/lang/Runnable;)V"))
    private void aiplayer$header(Frame f,NamePill.Model model,int x,int width,int top,Runnable profile){
        ChatModels.header(f,model,x,width,top,profile);
    }
}