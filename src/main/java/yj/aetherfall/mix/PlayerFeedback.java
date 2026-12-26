package yj.aetherfall.mix;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yj.aetherfall.Feedback;

@Mixin(Player.class)
abstract class PlayerFeedback {
   @Unique
   private float aetherfall$beforePlayer;

   @Inject(method = "actuallyHurt", at = @At("HEAD"))
   private void aetherfall$beforeHurt(ServerLevel level, DamageSource source, float amount, CallbackInfo info) {
      this.aetherfall$beforePlayer = ((LivingEntity) (Object) this).getHealth();
   }

   @Inject(method = "actuallyHurt", at = @At("RETURN"))
   private void aetherfall$afterHurt(ServerLevel level, DamageSource source, float amount, CallbackInfo info) {
      LivingEntity self = (LivingEntity) (Object) this;
      Feedback.damage(self, source, this.aetherfall$beforePlayer - self.getHealth());
   }

}
