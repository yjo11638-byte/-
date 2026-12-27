package yj.aetherfall.hook;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yj.aetherfall.Motion;

@Mixin(PlayerModel.class)
abstract class PlayerPose {
   @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("RETURN"))
   private void aetherfall$pose(AvatarRenderState state, CallbackInfo info) {
      genesis.Rite.pose((PlayerModel) (Object) this,state);
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.level != null && minecraft.level.getEntity(state.id) instanceof LivingEntity living) {
         Motion.pose((PlayerModel) (Object) this, living);
      }
   }
}
