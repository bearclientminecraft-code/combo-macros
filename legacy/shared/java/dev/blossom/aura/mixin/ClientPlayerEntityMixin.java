package dev.blossom.aura.mixin;

import dev.blossom.aura.client.BlossomAura;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayerEntity.class)
public abstract class ClientPlayerEntityMixin {
  @Inject(method = "sendMovementPackets", at = @At("HEAD"))
  private void blossom$before(CallbackInfo ci) {
    var app = BlossomAura.INSTANCE;
    if (app != null) app.aura.beforeMovement(MinecraftClient.getInstance(), app.config());
  }

  @Inject(method = "sendMovementPackets", at = @At("TAIL"))
  private void blossom$after(CallbackInfo ci) {
    var app = BlossomAura.INSTANCE;
    if (app != null) app.aura.afterMovement(MinecraftClient.getInstance(), app.config());
  }
}
