package dev.blossom.aura.mixin;

import dev.blossom.aura.client.BlossomAura;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayerEntity.class)
public abstract class ChatSendMixin {
  @Inject(method = "sendChatMessage(Ljava/lang/String;)V", at = @At("HEAD"), cancellable = true)
  private void blossom$chat(String message, CallbackInfo ci) {
    var app = BlossomAura.INSTANCE;
    if (message != null && message.startsWith(".") && app != null && app.commands() != null) {
      app.commands().execute(message);
      ci.cancel();
    }
  }
}
