package yj.aetherfall.hook;

import genesis.Rite;
import net.minecraft.client.renderer.ItemInHandRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
abstract class Gesture {
  @Inject(method = "submitHandsWithItems", at = @At("HEAD"), cancellable = true)
  private void aetherfall$Gesture(
      float partial,
      com.mojang.blaze3d.vertex.PoseStack pose,
      net.minecraft.client.renderer.SubmitNodeCollector collector,
      net.minecraft.client.player.LocalPlayer player,
      int light,
      CallbackInfo ci) {
    if (Rite.blind()) ci.cancel();
    else {
      yj.aetherfall.SpellPose.hand(pose, player);
      Rite.gesture(pose);
    }
  }
}
