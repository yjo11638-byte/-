package yj.aetherfall.mix;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import yj.aetherfall.Body;

/** Whoever searches a place finds a boss there as soon as one of its limbs is in it. */
@Mixin(Level.class)
abstract class Limbs {
   @Inject(method = "getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;", at = @At("RETURN"))
   private void aetherfall$any(Entity except, AABB box, Predicate<? super Entity> wanted, CallbackInfoReturnable<List<Entity>> info) {
      List<Mob> bosses = Body.bosses((Level)(Object)this);
      if (!bosses.isEmpty()) {
         Body.<Entity>gather(bosses, except, box, boss -> boss, wanted, info.getReturnValue(), Integer.MAX_VALUE);
      }
   }

   @Inject(method = "getEntities(Lnet/minecraft/world/level/entity/EntityTypeTest;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;Ljava/util/List;I)V", at = @At("RETURN"))
   private <T extends Entity> void aetherfall$kind(EntityTypeTest<Entity, T> kind, AABB box, Predicate<? super T> wanted, List<? super T> found, int most, CallbackInfo info) {
      List<Mob> bosses = Body.bosses((Level)(Object)this);
      if (!bosses.isEmpty()) {
         Body.gather(bosses, null, box, kind::tryCast, wanted, found, most);
      }
   }

   /** Only its feet can be bumped into; nobody shoves a giant around by leaning on its arm. */
   @Inject(method = "getPushableEntities", at = @At("RETURN"))
   private void aetherfall$feet(Entity by, AABB box, CallbackInfoReturnable<List<Entity>> info) {
      if (!Body.bosses((Level)(Object)this).isEmpty()) {
         info.getReturnValue().removeIf(one -> Body.number(one) >= 0 && !one.getBoundingBox().intersects(box));
      }
   }
}