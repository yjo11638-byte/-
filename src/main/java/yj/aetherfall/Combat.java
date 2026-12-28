package yj.aetherfall;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ScoreAccess;
import net.minecraft.world.scores.Scoreboard;

final class Combat {
   static final ThreadLocal<Boolean> currentCrit = new ThreadLocal<>();
   static final int[] SPEED = new int[]{0, 10, 13, 11, 6, 17, 15, 19, 12, 12, 14};
   static final int[] BASE = new int[]{0, 7, 5, 6, 4, 10, 8, 13, 8, 4, 6};
   static final String[] STAT = new String[]{"", "str", "int", "dex", "dex", "vit", "int", "str", "str", "wis", "int"};
   static final int[] COLOR = new int[]{0, 4845055, 16742193, 3735449, 11815167, 16768100, 2483132, 16720946, 6847231, 16749787, 8773631};
   static final int[][] CD = new int[][]{
      new int[0],
      {10, 36, 85, 210},
      {13, 40, 105, 240},
      {11, 34, 90, 205},
      {6, 33, 100, 190},
      {17, 52, 155, 240},
      {15, 46, 100, 225},
      {19, 44, 145, 240},
      {12, 46, 98, 230},
      {12, 40, 120, 240},
      {14, 45, 95, 220}
   };
   static final int[] COST = new int[]{0, 12, 24, 44};
   static final String[] TIMERS = new String[]{"normal", "cd", "alt", "ult"};
   static final ResourceKey<DamageType> TYPE = ResourceKey.create(Registries.DAMAGE_TYPE, Aetherfall.at("strike"));
   static final Map<UUID, Combat.State> states = new HashMap<>();

   static void clear(UUID var0) {
      states.remove(var0);
   }

   static int score(ServerPlayer var0, String var1, int... var2) {
      Scoreboard var3 = var0.level().getScoreboard();
      Objective var4 = var3.getObjective("af_" + var1);
      if (var4 == null) {
         return 0;
      } else {
         ScoreAccess var5 = var3.getOrCreatePlayerScore(var0, var4);
         if (var2.length > 0) {
            var5.set(var2[0]);
         }

         return var5.get();
      }
   }

   static void tick(ServerPlayer var0) {
      Combat.State var1 = states.get(var0.getUUID());
      if (var1 != null) {
         if (var0.isAlive() && !var0.isSpectator() && var1.id == score(var0, "job")) {
            if (var1.lock > 0) {
               var1.lock--;
            }

            if (var1.fury > 0) {
               var1.fury--;
            }

            var1.active.removeIf(var1x -> var1x.p != var0 || var1x.w != var0.level() || var1x.step());
         } else {
            clear(var0.getUUID());
         }
      }
   }

   static void use(ServerPlayer var0, int var1) {
      int var2 = Aetherfall.id(var0.getMainHandItem());
      if (var1 >= 0 && var1 <= 3 && var0.isAlive() && !var0.isSpectator() && var2 != 0) {
         if (score(var0, "job") != var2) {
            var0.sendOverlayMessage(Component.literal("현재 직업 전용 무기를 들어주세요  /trigger af"));
         } else if (Armory.tier(var0.getMainHandItem()) > Armory.rank(var0, var2)) {
            var0.sendOverlayMessage(Component.literal("이 무기는 전직 후 사용할 수 있습니다."));
         } else {
            Combat.State var3 = states.computeIfAbsent(var0.getUUID(), var0x -> new Combat.State());
            if (var3.id != var2) {
               var3.active.clear();
               var3.id = var2;
               var3.fury = 0;
               var3.combo = 0;
            }

            if (var3.lock <= 0 && score(var0, TIMERS[var1]) <= 0 && var3.active.size() < 12) {
               int var4 = score(var0, "mp");
               if (var4 < COST[var1]) {
                  var0.sendSystemMessage(Component.literal("마나 부족  ·  " + COST[var1] + " MP 필요"));
               } else {
                  score(var0, "mp", var4 - COST[var1]);
                  score(var0, TIMERS[var1], CD[var2][var1] - (var1 == 0 ? 0 : Math.min(10, score(var0, "dex"))));
                  var3.lock = var1 == 0 ? SPEED[var2] : (var1 == 3 ? 14 : 6);
                  if (var1 == 0) {
                     var3.combo = var0.tickCount - var3.last <= 23 ? (var3.combo + 1) % 3 : 0;
                     var3.last = var0.tickCount;
                  }

                  var0.swing(InteractionHand.MAIN_HAND, true);
                  Combat.Cast var5 = new Combat.Cast(var0, var3, var1);
                  var3.active.add(var5);
                  var5.connected = true;
                  Cue.broadcast(var0, var2, var1, var1 == 0 ? var3.combo : 0, var5.origin, var5.focus, var5.aim);
               }
            }
         }
      }
   }

   static class Cast {
      final ServerPlayer p;
      final ServerLevel w;
      final Combat.State st;
      final int id;
      final int k;
      final int combo;
      final Vec3 eye;
      final Vec3 aim;
      final Vec3 flat;
      final Vec3 side;
      final Vec3 origin;
      final Vec3 focus;
      final DustParticleOptions ink;
      final DustParticleOptions white;
      final float dmg;
      final Set<Integer> struck = new HashSet<>();
      boolean connected;
      boolean critical;
      int t = -1;
      int impacts;
      Vec3 prev;
      LivingEntity marked;
      int scatter;

      Cast(ServerPlayer var1, Combat.State var2, int var3) {
         this.p = var1;
         this.w = this.p.level();
         this.st = var2;
         this.id = this.st.id;
         this.k = var3;
         this.combo = this.st.combo;
         this.eye = this.p.getEyePosition();
         this.origin = this.p.position();
         this.aim = this.p.getLookAngle();
         this.flat = Vec3.directionFromRotation(0.0F, this.p.getYRot());
         this.side = new Vec3(-this.flat.z, 0.0, this.flat.x);
         this.ink = dust(Combat.COLOR[this.id], 1.15F);
         this.white = dust(16187391, 0.76F);
         int var4 = Combat.score(this.p, "lv");
         int var5 = Combat.score(this.p, Combat.STAT[this.id]);
         boolean var6 = this.p.getRandom().nextFloat() * 100 < 1.5 * Stats.worth(Combat.score(this.p, "luk"));
         this.dmg = (float)((
               Combat.BASE[this.id] + Paths.BONUS[this.p.getMainHandItem() == null ? 1 : Armory.tier(this.p.getMainHandItem())]
                  + (this.k == 0 ? 0.36F : 1.0F) * (Stats.worth(var5) + Stats.rank(var4))
                  + (this.k == 0 ? 0 : (this.k == 1 ? 5 : (this.k == 2 ? 7 : 14)))
                  + (var6 ? 6 : 0)
            )
            * (this.st.fury > 0 ? 1.35F : 1.0F));
         this.critical = var6;
         if (var6) {
            this.sound(SoundEvents.PLAYER_ATTACK_CRIT, this.origin, 1.5F);
         }

         Vec3 var7 = this.clip(this.eye, this.eye.add(this.aim.scale(18.0)));
         this.marked = this.first(this.eye, var7, 0.4);
         this.focus = this.marked != null
            ? this.marked.position()
            : (
               var7.distanceTo(this.eye) < 17.95
                  ? var7.subtract(this.aim.scale(0.15))
                  : this.clip(this.origin.add(0.0, 0.5, 0.0), this.origin.add(this.flat.scale(7.0)).add(0.0, 0.5, 0.0))
                     .subtract(this.flat.scale(0.15))
            );
         this.prev = this.eye;
      }

      static DustParticleOptions dust(int var0, float var1) {
         return new DustParticleOptions(var0, var1);
      }

      Vec3 clip(Vec3 var1, Vec3 var2) {
         return this.w.clip(new ClipContext(var1, var2, Block.COLLIDER, Fluid.NONE, this.p)).getLocation();
      }

      boolean open(Vec3 var1, Vec3 var2) {
         return this.clip(var1, var2).distanceToSqr(var2) < 0.02;
      }

      boolean valid(LivingEntity var1) {
         return var1 instanceof Enemy && var1.isAlive() && !var1.isAlliedTo(this.p) && var1.level() == this.w;
      }

      List<LivingEntity> in(AABB var1) {
         return this.w.getEntitiesOfClass(LivingEntity.class, var1, this::valid);
      }

      Vec3 mid(LivingEntity var1) {
         return var1.getBoundingBox().getCenter();
      }

      /** The place a blast has to reach: the middle of a body, or for a giant whatever part of it is closest. */
      Vec3 near(LivingEntity body, Vec3 from) {
         if (Body.number(body) >= 0) {
            return Body.nearest(body, from);
         }
         AABB box = body.getBoundingBox();
         if (box.getYsize() < 3.5) {
            return box.getCenter();
         }
         box = box.deflate(0.3);
         return new Vec3(Math.clamp(from.x, box.minX, box.maxX), Math.clamp(from.y, box.minY, box.maxY), Math.clamp(from.z, box.minZ, box.maxZ));
      }

      List<LivingEntity> near(Vec3 var1, double var2) {
         List<LivingEntity> var4 = this.in(new AABB(var1, var1).inflate(var2));
         var4.removeIf(var4x -> this.near(var4x, var1).distanceTo(var1) > var2 || !this.open(var1, this.near(var4x, var1)));
         var4.sort(Comparator.comparingDouble(var1x -> var1x.distanceToSqr(var1)));
         return var4;
      }

      List<LivingEntity> path(Vec3 var1, Vec3 var2, double var3) {
         List<LivingEntity> var5 = this.in(new AABB(var1, var2).inflate(var3));
         var5.removeIf(var4 -> {
            if (Body.number(var4) >= 0) {
               return Body.clip(var4, var1, var2, var3) == null;
            }
            AABB var5x = var4.getBoundingBox().inflate(var3);
            return !var5x.contains(var1) && var5x.clip(var1, var2).isEmpty();
         });
         var5.sort(Comparator.comparingDouble(var1x -> var1x.distanceToSqr(var1)));
         return var5;
      }

      LivingEntity first(Vec3 var1, Vec3 var2, double var3) {
         List<LivingEntity> var5 = this.path(var1, var2, var3);
         return var5.isEmpty() ? null : var5.get(0);
      }

      void sound(SoundEvent var1, Vec3 var2, float var3) {
         this.w.playSound(null, var2.x, var2.y, var2.z, var1, SoundSource.PLAYERS, 0.74F, var3);
      }

      void puff(ParticleOptions var1, Vec3 var2, int var3, double var4, double var6) {
         this.w.sendParticles(var1, var2.x, var2.y, var2.z, var3, var4, var4, var4, var6);
      }

      void dot(Vec3 var1, ParticleOptions var2) {
         if (++this.scatter % 4 == 0) {
            this.puff(var2, var1, 1, 0.0, 0.0);
         }
      }

      void line(Vec3 var1, Vec3 var2, ParticleOptions var3, int var4) {
         for (int var5 = 0; var5 <= var4; var5++) {
            this.dot(var1.lerp(var2, (double)var5 / var4), var3);
         }
      }

      Vec3 polar(Vec3 var1, double var2, double var4, double var6) {
         return var1.add(var4 * Math.cos(var2), var6, var4 * Math.sin(var2));
      }

      void ring(Vec3 var1, double var2, ParticleOptions var4, int var5) {
         for (int var6 = 0; var6 < var5; var6++) {
            this.dot(this.polar(var1, var6 * 2 * Math.PI / var5, var2, 0.1), var4);
         }
      }

      void buff(LivingEntity var1, Holder<MobEffect> var2, int var3, int var4) {
         var1.addEffect(new MobEffectInstance(var2, var3, var4, false, false, true), this.p);
      }

      boolean hit(LivingEntity var1, double var2) {
         if (var1 != null && this.valid(var1)) {
            DamageSource var4 = new DamageSource(this.w.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(Combat.TYPE), this.p);
            Combat.currentCrit.set(this.critical);

            try {
               if (!var1.hurtServer(this.w, var4, (float)(this.dmg * var2))) {
                  return false;
               }
            } finally {
               Combat.currentCrit.remove();
            }

            if (this.connected && this.impacts++ < 4) {
               Cue.broadcast(this.p, this.id, 4, this.critical ? 2 : (this.k == 3 ? 1 : 0), this.origin, this.mid(var1), this.aim);
            }

            this.puff(ParticleTypes.CRIT, this.mid(var1), 3, 0.12, 0.06);
            return true;
         } else {
            return false;
         }
      }

      void blast(Vec3 var1, double var2, double var4) {
         for (LivingEntity var6 : this.near(var1, var2)) {
            this.hit(var6, var4);
         }
      }

      void allies(Vec3 var1, double var2, Consumer<ServerPlayer> var4) {
         for (ServerPlayer var5 : this.w.players()) {
            if (!var5.isSpectator() && var5.position().distanceTo(var1) <= var2 && this.open(var1, var5.getEyePosition())) {
               var4.accept(var5);
            }
         }
      }

      void arc(Vec3 var1, double var2, double var4, double var6, double var8, int var10) {
         for (int var11 = 0; var11 <= var10; var11++) {
            double var12 = var4 + (var6 - var4) * var11 / var10;
            Vec3 var14 = var1.add(this.flat.scale(var2 * Math.cos(var12)))
               .add(this.side.scale(var2 * Math.sin(var12)))
               .add(0.0, var8 * Math.sin(var12), 0.0);
            this.dot(var14, this.ink);
            if (var11 % 2 == 0) {
               this.dot(var14.lerp(var1, 0.08), this.white);
            }
         }
      }

      void fan(double var1, double var3, double var5, double var7) {
         Vec3 var9 = this.p.position().add(0.0, 1.0, 0.0);

         for (LivingEntity var10 : this.near(var9, var1)) {
            Vec3 var12 = this.mid(var10).subtract(var9).multiply(1.0, 0.0, 1.0).normalize();
            if (var12.dot(this.flat) >= var3 && this.hit(var10, var5) && var7 != 0.0) {
               var10.push(var7 * var12.x, 0.18, var7 * var12.z);
            }
         }
      }

      void bolt(Vec3 var1, Vec3 var2) {
         if (this.connected) {
            Cue.broadcast(this.p, this.id, 5, 0, var1, var2, this.aim);
         }

         Vec3 var3 = var1;

         for (int var4 = 1; var4 <= 8; var4++) {
            Vec3 var5 = var1.lerp(var2, var4 / 8.0);
            if (var4 < 8) {
               var5 = var5.add(
                  (this.p.getRandom().nextFloat() - 0.5) * 0.88, (this.p.getRandom().nextFloat() - 0.5) * 0.4, (this.p.getRandom().nextFloat() - 0.5) * 0.88
               );
            }

            this.line(var3, var5, this.ink, 3);
            this.dot(var5, ParticleTypes.ELECTRIC_SPARK);
            var3 = var5;
         }
      }

      Vec3 dash(Vec3 var1, double var2) {
         Vec3 var4 = this.p.position();
         Vec3 var5 = var4;
         if (!this.p.isPassenger() && !this.p.isSleeping()) {
            for (double var6 = 0.25; var6 <= var2; var6 += 0.25) {
               Vec3 var8 = var1.scale(var6);
               AABB var9 = this.p.getBoundingBox().move(var8);
               if (!this.w.getWorldBorder().isWithinBounds(var9) || !this.w.noCollision(this.p, var9) || !this.w.hasChunkAt(BlockPos.containing(var4.add(var8)))) {
                  break;
               }

               var5 = var4.add(var8);
            }

            if (var5 != var4) {
               this.p.teleportTo(var5.x, var5.y, var5.z);
            }

            return var5;
         } else {
            return var4;
         }
      }

      boolean shot(double var1, int var3, ParticleOptions var4, double var5) {
         Vec3 var7 = this.prev.add(this.aim.scale(var1));
         Vec3 var8 = this.clip(this.prev, var7);
         LivingEntity var9 = this.first(this.prev, var8, 0.24);
         if (var9 != null) {
            Vec3 limb = Body.clip(var9, this.prev, var8, 0.24);
            var8 = limb != null ? limb : var9.getBoundingBox().inflate(0.24).clip(this.prev, var8).orElse(this.prev);
         }

         if (this.connected) {
            Cue.broadcast(this.p, this.id, 6, this.k, this.prev, var8, this.aim);
         }

         this.line(this.prev, var8, var4, 5);
         this.dot(var8, this.ink);
         if (var9 == null && !(var8.distanceToSqr(var7) > 0.001) && !(this.eye.distanceTo(var8) >= var3)) {
            this.prev = var8;
            return false;
         } else {
            if (var5 > 0.0) {
               this.puff(ParticleTypes.FLAME, var8, 29, 0.35, 0.12);
               this.puff(ParticleTypes.EXPLOSION, var8, 1, 0.0, 0.0);
               this.sound(SoundEvents.GENERIC_EXPLODE.value(), var8, 1.48F);
               this.blast(var8, var5, 1.0);
            } else if (this.hit(var9, 1.0)) {
               if (this.id == 10) {
                  this.buff(var9, MobEffects.SLOWNESS, 34, 1);
               }

               if (this.id == 9) {
                  this.p.heal(1.0F);
               }
            }

            return true;
         }
      }

      boolean normal() {
         if (this.t == 0) {
            this.sound(switch (this.id) {
               case 2 -> SoundEvents.BLAZE_SHOOT;
               case 3 -> SoundEvents.ARROW_SHOOT;
               case 4, 8 -> SoundEvents.PLAYER_ATTACK_KNOCKBACK;
               default -> SoundEvents.PLAYER_ATTACK_SWEEP;
               case 9, 10 -> SoundEvents.AMETHYST_BLOCK_HIT;
            }, this.eye, this.id == 7 ? 0.58F : 1.25F);
         }

         if (this.id != 2 && this.id != 3 && this.id != 9 && this.id != 10) {
            int var1 = (int)(Combat.SPEED[this.id] * 0.45);
            Vec3 var2 = this.p.position().add(0.0, 1.0, 0.0);
            if (this.t >= var1 - 1 && this.t <= var1 + 1) {
               double var3 = this.t - var1;
               switch (this.id) {
                  case 1:
                     this.arc(var2, 2.5, var3 * 0.65 - 0.42, var3 * 0.65 + 0.42, this.combo == 1 ? -0.66 : 0.66, 11);
                  case 2:
                  case 3:
                  default:
                     break;
                  case 4:
                  case 8:
                     this.line(
                        var2.add(this.side.scale(0.28)),
                        var2.add(this.aim.scale((this.id == 8 ? 4.4 : 2.6) * (1.0 - 0.23 * Math.abs(var3)))),
                        this.ink,
                        11
                     );
                     break;
                  case 5:
                     this.line(
                        var2.add(this.flat.scale(2.1)).add(0.0, 1.8 - var3, 0.0),
                        var2.add(this.flat.scale(2.1)).add(0.0, 0.5 - var3, 0.0),
                        this.ink,
                        8
                     );
                     break;
                  case 6:
                     this.arc(var2, 3.0 - var3 * 0.45, -1.8, 1.8, 0.19, 20);
                     break;
                  case 7:
                     this.arc(var2, 2.8, -0.9, 0.9, -1.1, 16);
               }
            }

            if (this.t == var1) {
               switch (this.id) {
                  case 1:
                     this.fan(3.25, 0.45, this.combo == 2 ? 1.45 : 1.0, this.combo == 2 ? 0.48 : 0.0);
                  case 2:
                  case 3:
                  default:
                     break;
                  case 4:
                     LivingEntity var8 = this.first(this.eye, this.clip(this.eye, this.eye.add(this.aim.scale(3.0))), 0.33);
                     if (var8 != null) {
                        this.hit(var8, var8.getLookAngle().dot(this.flat) > 0.4 ? 1.8 : 1.0);
                     }
                     break;
                  case 5:
                     Vec3 var7 = this.clip(var2, var2.add(this.flat.scale(2.3)));
                     this.puff(ParticleTypes.POOF, var7, 14, 0.35, 0.08);
                     this.sound(SoundEvents.ANVIL_LAND, var7, 1.4F);
                     this.blast(var7, 1.85, 1.0);
                     break;
                  case 6:
                     for (LivingEntity var6 : this.near(var2, 3.6)) {
                        if (this.mid(var6).subtract(var2).normalize().dot(this.flat) > -0.36 && this.hit(var6, 1.0)) {
                           this.p.heal(0.6F);
                        }
                     }
                     break;
                  case 7:
                     this.fan(3.5, 0.28, 1.0, 0.55);
                     this.sound(SoundEvents.PLAYER_ATTACK_STRONG, var2, 0.68F);
                     break;
                  case 8:
                     for (LivingEntity var5 : this.path(this.eye, this.clip(this.eye, this.eye.add(this.aim.scale(5.0))), 0.4)) {
                        this.hit(var5, 1.0);
                     }
               }
            }

            return this.t >= var1 + 1;
         } else if (this.t < 2) {
            return false;
         } else {
            return switch (this.id) {
               case 2 -> this.shot(1.25, 17, ParticleTypes.SMALL_FLAME, 0.0);
               case 3 -> this.shot(2.6, 30, ParticleTypes.CRIT, 0.0);
               case 9 -> this.shot(1.6, 19, ParticleTypes.END_ROD, 0.0);
               default -> this.shot(1.55, 18, ParticleTypes.SNOWFLAKE, 0.0);
            };
         }
      }

      boolean step() {
         this.impacts = 0;
         if (++this.t > 100) {
            return true;
         } else if (this.k == 0) {
            return this.normal();
         } else {
            return switch (this.id) {
               case 1 -> this.blade();
               case 2 -> this.mage();
               case 3 -> this.bow();
               case 4 -> this.shade();
               case 5 -> this.paladin();
               case 6 -> this.reaper();
               case 7 -> this.axe();
               case 8 -> this.storm();
               case 9 -> this.oracle();
               default -> this.frost();
            };
         }
      }

      void art(Vec3 var1) {
         Visual.show(this.w, this.id, var1, this.p.getYRot());
      }

      boolean blade() {
         Vec3 var1 = this.origin.add(0.0, 1.0, 0.0);
         if (this.k == 1) {
            if (this.t == 0) {
               this.sound(SoundEvents.PLAYER_ATTACK_SWEEP, var1, 1.5F);
            }

            Vec3 var7 = this.p.position().add(0.0, 0.94, 0.0);
            Vec3 var9 = this.dash(this.flat, 1.25).add(0.0, 0.94, 0.0);
            this.line(var7, var9, this.white, 5);
            this.arc(var9, 1.32, -1.42, 1.42, 0.55, 14);

            for (LivingEntity var10 : this.path(var7, var9, 1.2)) {
               if (this.struck.add(var10.getId())) {
                  this.hit(var10, 1.0);
               }
            }

            return this.t >= 4 || var7.distanceTo(var9) < 0.1;
         } else if (this.k == 2) {
            Vec3 var6 = this.p.position().add(0.0, 1.0, 0.0);
            double var8 = this.t * 0.63;
            this.arc(var6, 3.5, var8, var8 + 1.5, 0.35, 14);
            this.arc(var6, 2.6, var8 + Math.PI, var8 + Math.PI + 1.4, -0.5, 12);
            if (this.t % 10 == 0) {
               this.sound(SoundEvents.PLAYER_ATTACK_SWEEP, var6, 1.0F + this.t * 0.02F);
               this.blast(var6, 3.85, 0.48);
            }

            return this.t >= 20;
         } else {
            int var2 = this.t / 4;
            Vec3 var3 = this.polar(this.focus, var2 * 2.4, 2.55, 5.5);
            Vec3 var4 = this.focus.add(0.0, 0.8, 0.0);
            if (this.t % 4 == 0) {
               this.art(this.polar(var4, var2 * 2.4, 1.5, 0.0));
            }

            Vec3 var5 = var3.lerp(var4, (this.t % 4 + 1) / 4.0);
            this.line(var5, var5.add(0.0, 1.8, 0.0), this.ink, 13);
            this.line(var5.add(-0.42, 1.42, 0.0), var5.add(0.42, 1.42, 0.0), this.white, 7);
            if (this.t % 4 == 3) {
               this.sound(SoundEvents.TRIDENT_HIT, var4, 1.0F + var2 * 0.1F);
               this.blast(var4, 3.2, 0.29);
               this.puff(ParticleTypes.SWEEP_ATTACK, var4, 2, 0.65, 0.01);
            }

            return this.t >= 23;
         }
      }

      boolean mage() {
         if (this.k == 1) {
            if (this.t == 0) {
               this.sound(SoundEvents.FIRECHARGE_USE, this.eye, 1.0F);
            }

            return this.shot(1.12, 24, ParticleTypes.FLAME, 3.25);
         } else if (this.k != 2) {
            Vec3 var4 = this.focus.add(0.0, 0.6, 0.0);
            if (this.t == 0) {
               this.art(var4);
            }

            if (this.t < 16) {
               Vec3 var6 = var4.add(5.0, 11.0, -4.0).lerp(var4, this.t / 16.0);
               this.puff(ParticleTypes.FLAME, var6, 28, 0.66, 0.075);
               this.puff(ParticleTypes.LARGE_SMOKE, var6, 7, 0.41, 0.03);
               this.ring(var4, 4.5 - this.t * 0.22, ParticleTypes.SMALL_FLAME, 20);
               if (this.t == 0) {
                  this.sound(SoundEvents.BLAZE_SHOOT, var4, 0.55F);
               }
            } else if (this.t == 16) {
               this.blast(var4, 5.5, 1.7);
               this.puff(ParticleTypes.EXPLOSION_EMITTER, var4, 1, 0.0, 0.0);
               this.sound(SoundEvents.GENERIC_EXPLODE.value(), var4, 0.66F);
            } else {
               this.ring(var4, (this.t - 16) * 0.8, ParticleTypes.FLAME, 27);
            }

            return this.t >= 23;
         } else {
            Vec3 var1 = this.origin.add(this.flat.scale(3.5)).add(0.0, 0.3, 0.0);
            if (this.t % 3 == 0) {
               for (int var2 = -8; var2 <= 8; var2++) {
                  Vec3 var3 = var1.add(this.side.scale(var2 * 0.5));
                  if (this.open(this.eye, var3)) {
                     this.puff(ParticleTypes.FLAME, var3, 3, 0.16, 0.073);
                  }
               }
            }

            if (this.t % 12 == 0) {
               this.sound(SoundEvents.FIRE_AMBIENT, var1, 1.35F);

               for (LivingEntity var5 : this.near(var1, 4.65)) {
                  if (Math.abs(this.mid(var5).subtract(var1).dot(this.flat)) < 1.2 && this.open(this.eye, this.mid(var5))) {
                     this.hit(var5, 0.4);
                     var5.igniteForSeconds(3);
                  }
               }
            }

            return this.t >= 48;
         }
      }

      boolean bow() {
         if (this.k == 1) {
            if (this.t == 0) {
               this.sound(SoundEvents.ARROW_SHOOT, this.eye, 1.6F);
            }

            for (int var8 = -2; var8 <= 2; var8++) {
               if (!this.struck.contains(var8)) {
                  Vec3 var11 = this.aim.add(this.side.scale(var8 * 0.16)).normalize();
                  Vec3 var12 = this.eye.add(var11.scale(this.t * 2.6));
                  Vec3 var4 = var12.add(var11.scale(2.6));
                  Vec3 var5 = this.clip(var12, var4);
                  this.line(var12, var5, this.ink, 4);
                  this.dot(var5, ParticleTypes.CRIT);
                  LivingEntity var6 = this.first(var12, var5, 0.26);
                  if (var6 != null) {
                     this.hit(var6, 0.64);
                     this.struck.add(var8);
                  } else if (var5.distanceToSqr(var4) > 0.001) {
                     this.struck.add(var8);
                  }
               }
            }

            return this.t >= 9;
         } else if (this.k != 2) {
            if (this.t % 5 == 0) {
               this.sound(SoundEvents.ARROW_SHOOT, this.focus, 0.82F);
            }

            for (int var7 = 0; var7 < 5; var7++) {
               Vec3 var10 = this.polar(this.focus, var7 * 2.4 + this.t / 5 * 0.88, 1.0 + var7 * 0.79, 8.0 - this.t % 5 * 1.8);
               if (this.t % 5 == 0 && var7 % 2 == 0) {
                  this.art(var10.add(0.0, -7.25, 0.0));
               }

               this.line(var10.add(0.0, 1.0, 0.0), var10.add(0.0, -0.77, 0.0), this.ink, 6);
               this.dot(var10, ParticleTypes.CRIT);
            }

            if (this.t % 5 == 4) {
               this.blast(this.focus.add(0.0, 0.6, 0.0), 4.6, 0.32);
            }

            return this.t >= 29;
         } else {
            Vec3 var1 = this.focus.add(0.0, 0.5, 0.0);
            if (this.t % 5 == 0) {
               for (int var2 = 0; var2 < 3; var2++) {
                  this.line(
                     this.polar(var1, var2 * Math.PI / 3.0, 1.7, 0.0), this.polar(var1, var2 * Math.PI / 3.0 + Math.PI, 1.7, 0.0), ParticleTypes.HAPPY_VILLAGER, 6
                  );
               }
            }

            if (this.near(var1, 2.6).isEmpty()) {
               return this.t >= 95;
            } else {
               for (LivingEntity var9 : this.near(var1, 3.5)) {
                  this.hit(var9, 1.0);
                  this.buff(var9, MobEffects.SLOWNESS, 65, 8);
                  this.buff(var9, MobEffects.GLOWING, 90, 0);
                  this.line(var9.position(), this.mid(var9).add(0.0, 1.1, 0.0), this.ink, 13);
               }

               this.sound(SoundEvents.CROSSBOW_LOADING_END.value(), var1, 0.8F);
               return true;
            }
         }
      }

      boolean shade() {
         if (this.k == 1) {
            Vec3 var7 = this.p.position();
            Vec3 var9 = this.dash(this.flat, 4.5);
            this.line(var7.add(0.0, 1.0, 0.0), var9.add(0.0, 1.0, 0.0), ParticleTypes.REVERSE_PORTAL, 20);
            this.sound(SoundEvents.ENDERMAN_TELEPORT, var9, 1.4F);

            for (LivingEntity var11 : this.path(var7.add(0.0, 0.8, 0.0), var9.add(0.0, 0.8, 0.0), 0.9)) {
               this.hit(var11, 1.18);
               this.buff(var11, MobEffects.POISON, 70, 1);
            }

            return true;
         } else if (this.k != 2) {
            if (this.t % 4 == 0) {
               List<LivingEntity> var6 = this.near(this.origin.add(0.0, 1.0, 0.0), 11.0);
               if (var6.isEmpty()) {
                  return true;
               }

               LivingEntity var8 = var6.get(this.t / 4 % var6.size());
               Vec3 var10 = this.mid(var8);
               Vec3 var4 = this.polar(var10, this.t * 0.67, 2.0, 1.3);
               Vec3 var5 = var10.scale(2.0).subtract(var4);
               this.art(var10);
               this.line(var4, var5, this.ink, 22);
               this.line(var4.add(0.0, 0.13, 0.0), var5, this.white, 16);
               this.sound(SoundEvents.PLAYER_ATTACK_CRIT, var10, 1.4F);
               this.hit(var8, 0.43);
            }

            return this.t >= 16;
         } else {
            if (this.t == 0) {
               this.buff(this.p, MobEffects.INVISIBILITY, 100, 0);
               this.buff(this.p, MobEffects.SPEED, 100, 2);
               this.sound(SoundEvents.FIRE_EXTINGUISH, this.origin, 0.7F);
            }

            if (this.t % 4 == 0) {
               this.puff(ParticleTypes.LARGE_SMOKE, this.origin.add(0.0, 0.85, 0.0), 32, 1.3, 0.025);
            }

            if (this.t % 10 == 0) {
               for (LivingEntity var1 : this.near(this.origin.add(0.0, 0.8, 0.0), 4.0)) {
                  this.buff(var1, MobEffects.WEAKNESS, 60, 1);
                  this.buff(var1, MobEffects.SLOWNESS, 40, 2);
                  if (var1 instanceof Mob var3 && var3.getTarget() == this.p) {
                     var3.setTarget(null);
                  }
               }
            }

            return this.t >= 30;
         }
      }

      boolean paladin() {
         Vec3 var1 = this.p.position().add(0.0, 1.0, 0.0);
         if (this.k == 1) {
            Vec3 var6 = this.origin.add(0.0, 0.82, 0.0).add(this.flat.scale(1.35 + this.t * 0.9));
            if (!this.open(this.eye, var6)) {
               return true;
            } else {
               this.line(var6.add(this.side), var6.subtract(this.side), this.ink, 9);
               this.line(var6.add(0.0, -0.78, 0.0), var6.add(0.0, 0.92, 0.0), this.white, 8);

               for (LivingEntity var9 : this.near(var6, 1.65)) {
                  if (this.struck.add(var9.getId())) {
                     this.hit(var9, 1.2);
                     var9.push(this.flat.x * 0.9, 0.45, this.flat.z * 0.9);
                  }
               }

               if (this.t == 0) {
                  this.sound(SoundEvents.ANVIL_LAND, this.origin, 1.55F);
               }

               return this.t >= 6;
            }
         } else if (this.k == 2) {
            if (this.t == 0) {
               this.sound(SoundEvents.BEACON_ACTIVATE, var1, 1.3F);
               this.allies(var1, 5.0, var1x -> {
                  this.buff(var1x, MobEffects.RESISTANCE, 120, 1);
                  this.buff(var1x, MobEffects.ABSORPTION, 120, 1);
               });
            }

            if (this.t % 3 == 0) {
               for (int var5 = 0; var5 < 8; var5++) {
                  Vec3 var8 = this.polar(var1, this.t * 0.055 + var5 * Math.PI / 4.0, 2.25, 0.0);
                  this.line(var8.add(0.0, -0.68, 0.0), var8.add(0.0, 0.85, 0.0), this.ink, 6);
                  this.line(var8.add(-0.34, 0.3, 0.0), var8.add(0.34, 0.3, 0.0), this.white, 3);
               }
            }

            return this.t >= 33;
         } else {
            Vec3 var2 = this.focus.add(0.0, 0.6, 0.0);
            if (this.t == 0) {
               this.art(var2);
            }

            if (this.t < 12) {
               Vec3 var3 = var2.add(0.0, 8.0 - 0.58 * this.t, 0.0);

               for (int var4 = -1; var4 <= 1; var4++) {
                  this.line(
                     var3.add(this.side.scale(2.0)).add(0.0, var4 * 0.45, 0.0),
                     var3.subtract(this.side.scale(2.0)).add(0.0, var4 * 0.45, 0.0),
                     this.ink,
                     15
                  );
               }

               this.line(var3, var3.add(0.0, 3.0, 0.0), this.white, 10);
            } else if (this.t == 12) {
               this.sound(SoundEvents.BELL_BLOCK, var2, 0.8F);
               this.blast(var2, 5.0, 1.5);
               this.allies(var2, 5.0, var0 -> var0.heal(8.0F));

               for (int var7 = 0; var7 < 8; var7++) {
                  this.line(this.polar(var2, var7 * Math.PI / 4.0, 4.0, 0.0), var2, ParticleTypes.END_ROD, 12);
               }
            }

            return this.t >= 12;
         }
      }

      boolean reaper() {
         Vec3 var1 = this.p.position().add(0.0, 1.0, 0.0);
         if (this.k == 1) {
            if (this.t == 0) {
               this.sound(SoundEvents.FISHING_BOBBER_THROW, var1, 0.6F);
            }

            if (this.marked != null && this.valid(this.marked) && this.open(var1, this.mid(this.marked))) {
               Vec3 var8 = this.mid(this.marked);
               this.line(var1, var8, ParticleTypes.SOUL, 16);
               if (this.t == 4) {
                  this.hit(this.marked, 1.0);
                  Vec3 var11 = var1.subtract(var8).normalize();
                  this.marked.push(var11.x * 1.5, 0.32, var11.z * 1.5);
                  this.p.heal(3.0F);
               }

               return this.t >= 6;
            } else {
               return true;
            }
         } else if (this.k != 2) {
            for (int var7 = 0; var7 < 3; var7++) {
               Vec3 var10 = this.polar(var1, this.t * 0.15 + var7 * 2.094, 2.1, 1.0 + 0.3 * Math.sin(var7 + this.t * 0.24));
               if (this.t % 16 == 0) {
                  this.art(var10);
               }

               this.puff(ParticleTypes.SOUL_FIRE_FLAME, var10, 3, 0.09, 0.005);
               if (this.t % 12 == var7 * 4) {
                  List<LivingEntity> var4 = this.near(var10, 12.0);
                  if (!var4.isEmpty()) {
                     LivingEntity var5 = var4.get(0);
                     this.line(var10, this.mid(var5), ParticleTypes.SOUL, 13);
                     this.hit(var5, 0.28);
                     this.sound(SoundEvents.VEX_CHARGE, var10, 1.6F);
                  }
               }
            }

            return this.t >= 59;
         } else {
            if (this.t % 10 == 0) {
               for (LivingEntity var2 : this.near(var1, 6.0)) {
                  this.buff(var2, MobEffects.WITHER, 65, 0);
                  if (this.hit(var2, 0.21)) {
                     this.p.heal(0.65F);
                  }
               }
            }

            if (this.t % 2 == 0) {
               for (int var6 = 0; var6 < 4; var6++) {
                  Vec3 var9 = this.polar(var1, this.t * 0.21 + var6 * 1.57, 5.8 - this.t % 12 * 0.43, 0.42 * Math.sin(this.t * 0.41));
                  this.puff(ParticleTypes.SOUL, var9, 3, 0.13, 0.005);
               }
            }

            return this.t >= 40;
         }
      }

      boolean axe() {
         Vec3 var1 = this.origin.add(0.0, 0.62, 0.0);
         if (this.k == 1) {
            Vec3 var6 = var1.add(this.flat.scale((this.t + 1) * 1.2));
            if (!this.open(this.eye, var6)) {
               return true;
            } else {
               for (int var7 = -1; var7 <= 1; var7++) {
                  Vec3 var4 = var6.add(this.side.scale(var7 * 0.8));
                  this.line(var4, var4.add(0.0, 1.0, 0.0), this.ink, 6);
                  this.puff(ParticleTypes.POOF, var4, 4, 0.16, 0.1);
               }

               for (LivingEntity var8 : this.near(var6, 1.95)) {
                  if (this.struck.add(var8.getId())) {
                     this.hit(var8, 1.25);
                     var8.push(0.0, 0.56, 0.0);
                  }
               }

               if (this.t % 3 == 0) {
                  this.sound(SoundEvents.STONE_BREAK, var6, 0.6F);
               }

               return this.t >= 7;
            }
         } else if (this.k == 2) {
            if (this.t == 0) {
               this.st.fury = 120;
               this.buff(this.p, MobEffects.SPEED, 120, 1);
               this.sound(SoundEvents.RAVAGER_ROAR, var1, 0.86F);
            }

            if (this.t % 2 == 0) {
               this.puff(ParticleTypes.ANGRY_VILLAGER, this.p.position().add(0.0, 1.6, 0.0), 3, 0.58, 0.05);
            }

            return this.t >= 18;
         } else {
            if (this.t < 9) {
               Vec3 var2 = this.dash(this.flat, 0.72);
               this.puff(ParticleTypes.CLOUD, var2, 8, 0.3, 0.03);
            }

            if (this.t == 9) {
               this.sound(SoundEvents.GENERIC_EXPLODE.value(), this.p.position(), 0.52F);
               this.fan(6.0, -1.1, 1.75, 0.96);
            }

            if (this.t >= 9) {
               for (int var5 = 0; var5 < 8; var5++) {
                  Vec3 var3 = this.polar(this.p.position(), var5 * 0.785 + Math.sin(this.t) * 0.09, (this.t - 8) * 0.75, 0.22);
                  if (this.t == 12) {
                     this.art(var3);
                  }

                  this.line(var3, var3.add(0.0, 1.7, 0.0), this.ink, 6);
                  this.puff(ParticleTypes.CAMPFIRE_COSY_SMOKE, var3, 1, 0.04, 0.02);
               }
            }

            return this.t >= 16;
         }
      }

      boolean storm() {
         if (this.k == 1) {
            Vec3 var5 = this.clip(this.eye, this.eye.add(this.aim.scale(25.0)));
            this.bolt(this.eye, var5);
            this.sound(SoundEvents.TRIDENT_THROW.value(), this.eye, 1.42F);

            for (LivingEntity var6 : this.path(this.eye, var5, 0.62)) {
               this.hit(var6, 1.12);
               this.buff(var6, MobEffects.GLOWING, 50, 0);
            }

            return true;
         } else if (this.k != 2) {
            if (this.t % 6 == 0) {
               Vec3 var4 = this.focus.add(0.0, 0.65, 0.0);
               List<LivingEntity> var2 = this.near(var4, 6.0);
               if (!var2.isEmpty()) {
                  var4 = this.mid(var2.get(this.t / 6 % var2.size()));
               }

               this.art(var4);
               this.bolt(var4.add(0.0, 12.0, 0.0), var4);
               this.puff(ParticleTypes.ELECTRIC_SPARK, var4, 21, 0.63, 0.3);
               this.blast(var4, 2.8, 0.48);
               this.sound(SoundEvents.LIGHTNING_BOLT_IMPACT, var4, 1.02F);
            }

            return this.t >= 24;
         } else {
            if (this.t % 4 == 0) {
               LivingEntity var1 = this.t == 0
                  ? this.marked
                  : this.near(this.prev, 7.0).stream().filter(var1x -> !this.struck.contains(var1x.getId())).findFirst().orElse(null);
               if (var1 == null || !this.valid(var1)) {
                  return true;
               }

               this.bolt(this.prev, this.mid(var1));
               this.prev = this.mid(var1);
               this.struck.add(var1.getId());
               this.hit(var1, 1.02);
               this.sound(SoundEvents.LIGHTNING_BOLT_IMPACT, this.prev, 1.7F);
            }

            return this.t >= 16;
         }
      }

      void star(Vec3 var1, double var2, double var4) {
         for (int var6 = 0; var6 < 5; var6++) {
            this.line(this.polar(var1, var4 + var6 * 2.513, var2, 0.0), this.polar(var1, var4 + (var6 + 1) * 2.513, var2, 0.0), this.ink, 9);
         }
      }

      boolean oracle() {
         Vec3 var1 = this.p.position().add(0.0, 1.0, 0.0);
         if (this.k == 1) {
            this.sound(SoundEvents.AMETHYST_BLOCK_CHIME, var1, 1.5F);
            this.allies(var1, 8.0, var2x -> {
               var2x.heal(6.0F + (float)Stats.worth(Combat.score(this.p, "wis")) * 0.4F);
               this.line(var1, var2x.getEyePosition(), ParticleTypes.END_ROD, 10);
               this.puff(ParticleTypes.HEART, var2x.getEyePosition(), 4, 0.26, 0.01);
            });
            return true;
         } else if (this.k == 2) {
            Vec3 var5 = this.origin.add(0.0, 0.25, 0.0);
            if (this.t % 4 == 0) {
               this.star(var5, 4.5, this.t * 0.038);
            }

            if (this.t % 20 == 0) {
               this.sound(SoundEvents.AMETHYST_BLOCK_CHIME, var5, 0.92F);
               this.allies(var5, 5.0, var1x -> {
                  var1x.heal(2.0F);
                  this.buff(var1x, MobEffects.REGENERATION, 42, 0);
               });
               this.blast(var5, 4.8, 0.32);
            }

            return this.t >= 80;
         } else {
            if (this.t == 0) {
               this.art(var1.add(0.0, 1.4, 0.0));
            }

            if (this.t <= 12) {
               if (this.t % 2 == 0) {
                  this.star(var1.add(0.0, 4.0, 0.0), this.t * 0.37, 0.14 * this.t);
               }

               for (int var2 = 0; var2 < 5; var2++) {
                  this.dot(this.polar(var1, var2 * 1.256, 4.4, this.t * 0.32), ParticleTypes.END_ROD);
               }
            } else if (this.t == 13) {
               this.sound(SoundEvents.BEACON_ACTIVATE, var1, 1.8F);
               this.allies(var1, 10.0, var1x -> {
                  var1x.heal(14.0F);
                  var1x.removeEffect(MobEffects.POISON);
                  var1x.removeEffect(MobEffects.WITHER);
                  this.buff(var1x, MobEffects.ABSORPTION, 160, 1);
                  this.line(var1x.position(), var1x.position().add(0.0, 6.0, 0.0), ParticleTypes.END_ROD, 20);
               });

               for (LivingEntity var4 : this.near(var1, 9.0)) {
                  this.line(this.mid(var4), var1.add(0.0, 4.0, 0.0), this.ink, 18);
                  this.hit(var4, 0.95);
               }
            }

            return this.t >= 13;
         }
      }

      void spike(Vec3 var1, double var2) {
         for (int var4 = 0; var4 < 3; var4++) {
            this.line(this.polar(var1, var4 * 2.094, 0.39, 0.0), var1.add(0.0, var2, 0.0), var4 == 1 ? this.white : this.ink, 8);
         }

         this.puff(ParticleTypes.SNOWFLAKE, var1.add(0.0, var2, 0.0), 4, 0.15, 0.02);
      }

      boolean frost() {
         if (this.k == 1) {
            Vec3 var5 = this.origin.add(this.flat.scale(1.2 + this.t * 1.48)).add(0.0, 0.22, 0.0);
            if (!this.open(this.eye, var5)) {
               return true;
            } else {
               this.spike(var5, 1.4 + this.t * 0.23);
               this.sound(SoundEvents.GLASS_BREAK, var5, 1.7F);

               for (LivingEntity var10 : this.near(var5, 2.13)) {
                  if (this.struck.add(var10.getId())) {
                     this.hit(var10, 1.0);
                     this.buff(var10, MobEffects.SLOWNESS, 75, 4);
                  }
               }

               return this.t >= 7;
            }
         } else {
            Vec3 var1 = this.focus.add(0.0, 0.6, 0.0);
            if (this.k == 2) {
               if (this.t == 0) {
                  for (int var7 = 0; var7 < 8; var7++) {
                     this.art(this.polar(var1, var7 * 0.785, 3.0, -0.48));
                  }
               }

               if (this.t % 5 == 0) {
                  for (int var8 = 0; var8 < 8; var8++) {
                     this.spike(this.polar(var1, var8 * 0.785, 3.0, -0.48), 2.7);
                  }
               }

               if (this.t % 10 == 0) {
                  for (LivingEntity var9 : this.near(var1, 3.6)) {
                     this.buff(var9, MobEffects.SLOWNESS, 55, 9);
                     if (this.t == 0) {
                        this.hit(var9, 0.75);
                     }
                  }
               }

               return this.t >= 30;
            } else {
               if (this.t < 16) {
                  for (int var2 = 0; var2 < 5; var2++) {
                     this.puff(
                        ParticleTypes.SNOWFLAKE, this.polar(var1, this.t * 0.36 + var2 * 1.257, 5.0 - 0.23 * this.t, 3.0 - 0.16 * this.t), 4, 0.18, 0.025
                     );
                  }
               } else {
                  this.sound(SoundEvents.GLASS_BREAK, var1, 0.62F);

                  for (LivingEntity var6 : this.near(var1, 6.0)) {
                     boolean var4 = var6.hasEffect(MobEffects.SLOWNESS);
                     this.spike(var6.position(), 3.2);
                     this.hit(var6, var4 ? 2.0 : 1.17);
                  }

                  this.puff(ParticleTypes.SNOWFLAKE, var1, 75, 1.35, 0.27);
               }

               return this.t >= 16;
            }
         }
      }
   }

   static class State {
      int lock;
      int combo;
      int last = -100;
      int id;
      int fury;
      final List<Combat.Cast> active = new ArrayList<>();
   }
}
