package yj.aetherfall.mix;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import yj.aetherfall.Gear;
import yj.aetherfall.Saga;

/** Gear, stars and world tiers change what a blow does; a kill moves the story on. */
@Mixin(LivingEntity.class)
abstract class Fray {
   @Shadow
   protected boolean dead;

   @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
   private float aetherfall$strike(float amount, ServerLevel level, DamageSource source) {
      return Gear.strike((LivingEntity) (Object) this, source, amount);
   }

   /** Walls, crowds and hot ground are nothing to a giant. */
   @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
   private void aetherfall$shrug(ServerLevel level, DamageSource source, float amount, CallbackInfoReturnable<Boolean> info) {
      if (yj.aetherfall.Foes.shrugs((LivingEntity) (Object) this, source)) {
         info.setReturnValue(false);
      }
   }

   /** What a giant wears is already counted in how tough it is; armour on top would swallow four fifths of every blow. */
   @Inject(method = "getDamageAfterArmorAbsorb", at = @At("HEAD"), cancellable = true)
   private void aetherfall$bare(DamageSource source, float amount, CallbackInfoReturnable<Float> info) {
      if (yj.aetherfall.Foes.number((LivingEntity) (Object) this) >= 0) {
         info.setReturnValue(amount);
      }
   }

   /** A swing at the air can still answer a star, a blade, or something that stands in the field. */
   @Inject(method = "swing(Lnet/minecraft/world/InteractionHand;Z)V", at = @At("HEAD"))
   private void aetherfall$swung(net.minecraft.world.InteractionHand hand, boolean all, CallbackInfo info) {
      if ((Object) this instanceof net.minecraft.server.level.ServerPlayer) {
         yj.aetherfall.Flaws.swung((LivingEntity) (Object) this);
      }
   }

   @Inject(method = "checkTotemDeathProtection", at = @At("HEAD"), cancellable = true)
   private void aetherfall$refuse(DamageSource source, CallbackInfoReturnable<Boolean> info) {
      if (Gear.refuse((LivingEntity) (Object) this, source)) {
         info.setReturnValue(true);
      }
   }

   @Inject(method = "die", at = @At("HEAD"))
   private void aetherfall$slain(DamageSource source, CallbackInfo info) {
      if (!this.dead && !((LivingEntity) (Object) this).isRemoved()) {
         Saga.slain((LivingEntity) (Object) this, source);
      }
   }
}