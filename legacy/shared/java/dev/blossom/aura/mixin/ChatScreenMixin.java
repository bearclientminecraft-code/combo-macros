package dev.blossom.aura.mixin;

import dev.blossom.aura.client.BlossomAura;
import net.minecraft.client.gui.screen.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChatScreen.class)
public abstract class ChatScreenMixin {
  @Inject(method = "sendMessage(Ljava/lang/String;Z)Z", at = @At("HEAD"), cancellable = true)
  private void blossom$chat(String message, boolean addToHistory, CallbackInfoReturnable<Boolean> cir) {
    var app = BlossomAura.INSTANCE;
    if (message != null && message.startsWith(".") && app != null && app.commands() != null) {
      app.commands().execute(message);
      cir.setReturnValue(false);
    }
  }
}
