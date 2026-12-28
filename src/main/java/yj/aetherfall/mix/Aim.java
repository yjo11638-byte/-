package yj.aetherfall.mix;

import java.util.Collection;
import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import yj.aetherfall.Body;

/** Blades, spears and arrows meet the limbs of a boss, not the box of the mob that carries it. */
@Mixin(ProjectileUtil.class)
abstract class Aim {
   @Inject(method = "getEntityHitResult(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;D)Lnet/minecraft/world/phys/EntityHitResult;",
      at = @At("HEAD"), cancellable = true)
   private static void aetherfall$look(Entity by, Vec3 from, Vec3 to, AABB area, Predicate<Entity> wanted, double most, CallbackInfoReturnable<EntityHitResult> info) {
      if (!(wanted instanceof Body.Others) && !Body.bosses(by.level()).isEmpty()) {
         info.setReturnValue(Body.first(by.level(), by, from, to, wanted, 0, most, true, ProjectileUtil.getEntityHitResult(by, from, to, area, new Body.Others(wanted), most)));
      }
   }

   @Inject(method = "getEntityHitResult(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;F)Lnet/minecraft/world/phys/EntityHitResult;",
      at = @At("HEAD"), cancellable = true)
   private static void aetherfall$shot(Level level, Entity by, Vec3 from, Vec3 to, AABB area, Predicate<Entity> wanted, float margin, CallbackInfoReturnable<EntityHitResult> info) {
      if (!(wanted instanceof Body.Others) && !Body.bosses(level).isEmpty()) {
         info.setReturnValue(Body.first(level, by, from, to, wanted, margin, Double.MAX_VALUE, false, ProjectileUtil.getEntityHitResult(level, by, from, to, area, new Body.Others(wanted), margin)));
      }
   }

   @Inject(method = "getManyEntityHitResult(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;FLnet/minecraft/world/level/ClipContext$Block;Z)Ljava/util/Collection;",
      at = @At("HEAD"), cancellable = true)
   private static void aetherfall$through(Level level, Entity by, Vec3 from, Vec3 to, AABB area, Predicate<Entity> wanted, float margin, ClipContext.Block walls, boolean inside, CallbackInfoReturnable<Collection<EntityHitResult>> info) {
      if (!(wanted instanceof Body.Others) && !Body.bosses(level).isEmpty()) {
         info.setReturnValue(Body.all(level, by, from, to, wanted, margin, inside, ProjectileUtil.getManyEntityHitResult(level, by, from, to, area, new Body.Others(wanted), margin, walls, inside)));
      }
   }
}