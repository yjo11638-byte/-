package yj.aetherfall.mix;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yj.aetherfall.Feedback;

@Mixin(LivingEntity.class)
abstract class LivingEntityFeedback {
   @Unique
   private float aetherfall$beforeLivingEntity;

   @Inject(method = "actuallyHurt", at = @At("HEAD"))
   private void aetherfall$beforeHurt(ServerLevel level, DamageSource source, float amount, CallbackInfo info) {
      this.aetherfall$beforeLivingEntity = ((LivingEntity) (Object) this).getHealth();
   }

   @Inject(method = "actuallyHurt", at = @At("RETURN"))
   private void aetherfall$afterHurt(ServerLevel level, DamageSource source, float amount, CallbackInfo info) {
      LivingEntity self = (LivingEntity) (Object) this;
      Feedback.damage(self, source, this.aetherfall$beforeLivingEntity - self.getHealth());
   }

   // Observe post-mitigation health before setHealth clamps it. Never change the argument.
   @org.spongepowered.asm.mixin.injection.ModifyArg(method = "actuallyHurt",
       at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"),
       index = 0)
   private float aetherfall$excess(float health) {
      if (health < 0) yj.aetherfall.Impact.observe((LivingEntity)(Object)this, -health);
      return health;
   }

   // Every player's blow counts for more against an enemy that a singularity or a stillness has weakened.
   @org.spongepowered.asm.mixin.injection.ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
   private float aetherfall$frailty(float amount, ServerLevel level, DamageSource source) {
      return amount * yj.aetherfall.Mage.frailty(level, (LivingEntity)(Object)this, source);
   }

   @Unique
   private float aetherfall$beforeHeal;

   @Inject(method = "heal", at = @At("HEAD"))
   private void aetherfall$beforeHeal(float amount, CallbackInfo info) {
      this.aetherfall$beforeHeal = ((LivingEntity) (Object) this).getHealth();
   }

   @Inject(method = "heal", at = @At("RETURN"))
   private void aetherfall$afterHeal(float amount, CallbackInfo info) {
      LivingEntity self = (LivingEntity) (Object) this;
      Feedback.heal(self, self.getHealth() - this.aetherfall$beforeHeal);
   }
}
