package dev.blossom.aura.mixin;

import dev.blossom.aura.client.BlossomAura;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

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

  // 1.21.11 local-player overrides ignore tickProgress entirely; vanilla does NOT interpolate.
  @Inject(method = "getYaw(F)F", at = @At("HEAD"), cancellable = true)
  private void blossom$yaw(float partialTick, CallbackInfoReturnable<Float> cir) {
    var app = BlossomAura.INSTANCE;
    if (app == null) return;
    var r = app.aura.visual(MinecraftClient.getInstance(), app.config(), partialTick);
    if (r != null) cir.setReturnValue((float) r.yaw());
  }

  @Inject(method = "getPitch(F)F", at = @At("HEAD"), cancellable = true)
  private void blossom$pitch(float partialTick, CallbackInfoReturnable<Float> cir) {
    var app = BlossomAura.INSTANCE;
    if (app == null) return;
    var r = app.aura.visual(MinecraftClient.getInstance(), app.config(), partialTick);
    if (r != null) cir.setReturnValue((float) r.pitch());
  }
}
