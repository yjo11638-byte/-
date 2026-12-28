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

   /** On a boss the number rises from the spot that was hit. */
   private static void number(LivingEntity boss, DamageSource source, float amount, int style) {
      if (amount > 0.0F && Float.isFinite(amount) && !boss.level().isClientSide()) {
         net.minecraft.world.phys.Vec3 at = Body.struck(boss, source);
         Aetherfall.around(boss, new Panel.FloatText(boss.getId(), at.x, at.y + 0.35, at.z, amount, style));
      }
   }

   public static void damage(LivingEntity entity, DamageSource source, float lost) {
      int flaw = Flaws.style(entity);
      Gear.landed(source, entity, lost);
      if (entity instanceof ServerPlayer || source.getEntity() instanceof ServerPlayer) {
         // a boss is tougher than the game lets its health show; the number tells how hard the blow was
         int style = Boolean.TRUE.equals(Combat.currentCrit.get()) ? 2 : 0;
         if (Foes.number(entity) >= 0) {
            number(entity, source, lost * Saga.toughness(entity), flaw > 0 ? flaw : style);
         } else {
            number(entity, lost, style);
         }
      }
   }

   public static void heal(LivingEntity entity, float gained) {
      if (entity instanceof ServerPlayer && entity.isAlive()) {
         number(entity, gained, 1);
      }
   }
}
