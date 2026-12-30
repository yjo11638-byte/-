package yj.aetherfall;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/** Floating numbers, fed by the hooks in yj.aetherfall.mix with the health that really changed. */
public final class Feedback {
   private Feedback() {
   }

   private static void number(LivingEntity entity, float amount, int style) {
      if (amount > 0.0F && Float.isFinite(amount) && !entity.level().isClientSide()) {
         Aetherfall.around(entity, new Panel.FloatText(entity.getId(), entity.getX(), entity.getY() + entity.getBbHeight() + 0.18, entity.getZ(), amount, style));
      }
   }

   public static void damage(LivingEntity entity, DamageSource source, float lost) {
      Mage.wounded(entity, source, lost);
      if (entity instanceof ServerPlayer || source.getEntity() instanceof ServerPlayer) {
         number(entity, lost, source.is(Battlefield.WOUND) ? Impact.returning == 6 ? 4 : 3 : Boolean.TRUE.equals(Combat.currentCrit.get()) ? 2 : 0);
      }
   }

   public static void heal(LivingEntity entity, float gained) {
      if (entity instanceof ServerPlayer && entity.isAlive()) {
         number(entity, gained, 1);
      }
   }
}
