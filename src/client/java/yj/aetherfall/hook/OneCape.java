package yj.aetherfall.hook;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yj.aetherfall.GearView;

/** The account's cape stays in the wardrobe while a chest piece with a cape of its own is worn. */
@Mixin(CapeLayer.class)
abstract class OneCape {
   @Inject(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/AvatarRenderState;FF)V", at = @At("HEAD"), cancellable = true)
   private void aetherfall$one(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot, CallbackInfo info) {
      if (GearView.covers(state.chestEquipment)) {
         info.cancel();
      }
   }
}