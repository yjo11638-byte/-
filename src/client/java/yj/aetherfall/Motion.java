package yj.aetherfall;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;

public final class Motion {
   static final Map<Integer, Motion.Action> active = new HashMap<>();
   static final ArrayDeque<Motion.Action> fx = new ArrayDeque<>();
   static Object level;
   static int clock;
   static int lastHit = -90;

   static void tick() {
      Minecraft var0 = Minecraft.getInstance();
      if (level != var0.level) {
         level = var0.level;
         active.clear();
         fx.clear();
         lastHit = -90;
      }

      if (level != null && !var0.isPaused()) {
         clock++;
         active.values().removeIf(var0x -> var0x.age(0.0F) >= Moves.length(var0x.c.job(), var0x.c.key()));
         fx.removeIf(var0x -> var0x.age(0.0F) > Scene.life(var0x.c));
      }
   }

   static float partial() {
      return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
   }

   static Motion.Action current(LivingEntity var0) {
      Motion.Action var1 = active.get(var0.getId());
      return var1 != null && var1.c.job() == Aetherfall.id(var0.getMainHandItem()) && var0.isAlive() ? var1 : null;
   }

   static void audio(String var0, float var1, float var2) {
      Minecraft var3 = Minecraft.getInstance();
      var3.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(Aetherfall.at(var0)), var1, var2));
   }

   static void receive(Cue var0) {
      Minecraft var1 = Minecraft.getInstance();
      if (var1.player != null && var1.level != null) {
         if (level != var1.level) {
            tick();
         }

         if (!(var1.player.distanceToSqr(var0.to()) > 4096.0) || !(var1.player.distanceToSqr(var0.from()) > 4096.0)) {
            Motion.Action var2 = new Motion.Action(var0);
            int var3 = var0.job();
            int var4 = var0.key();
            boolean var5 = var0.owner() == var1.player.getId();
            if (var4 < 4) {
               active.put(var0.owner(), var2);
               if (var5) {
                  String var10000;
                  if (var4 == 3) {
                     var10000 = "surge";
                  } else {
                     switch (var3) {
                        case 1:
                        case 4:
                        case 6:
                           var10000 = "edge";
                           break;
                        case 2:
                        default:
                           var10000 = "spell";
                           break;
                        case 3:
                        case 8:
                           var10000 = "draw";
                           break;
                        case 5:
                        case 7:
                           var10000 = "maul";
                     }
                  }

                  audio(var10000, (float)(1.13 - var3 * 0.017 + var0.combo() * 0.07), var4 == 3 ? 0.59F : 0.44F);
               }
            } else if (var4 == 4) {
               Motion.Action var6 = active.get(var0.owner());
               if (var6 != null && var6.freezeAt < 0.0 && var6.c.job() == var3 && var6.age(0.0F) < Moves.length(var3, var6.c.key()) * 0.76) {
                  var6.freezeAt = var6.age(partial());
                  var6.hold = var3 != 5 && var3 != 7 ? 0.69 : 1.3;
               }

               if (var5 && clock - lastHit >= 3) {
                  audio("impact", var0.combo() == 2 ? 1.35F : 0.95F, 0.56F);
                  lastHit = clock;
               }
            }

            while (fx.size() >= 96) {
               fx.removeFirst();
            }

            fx.addLast(var2);
         }
      }
   }

   public static void pose(PlayerModel var0, LivingEntity var1) {
      Motion.Action var2 = current(var1);
      if (var2 != null && !var1.isPassenger() && !var1.isSwimming() && !var1.isFallFlying() && !var1.isSleeping()) {
         Moves.Pose var3 = var2.sample(partial());
         float var4 = (float)var3.weight;
         float var5 = var1.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
         ModelPart var6 = var5 == 1.0F ? var0.rightArm : var0.leftArm;
         ModelPart var7 = var5 == 1.0F ? var0.leftArm : var0.rightArm;
         float var8 = (float)(-var5 * var3.turn);
         var0.body.yRot = var8;
         var0.body.xRot = var0.body.xRot + (float)var3.lean;
         var0.head.yRot -= 0.24F * var8;
         var0.head.xRot = var0.head.xRot + (float)(var3.lean * 0.16);
         var6.x = (float)(-5.0F * var5 * Math.cos(var8));
         var6.z = (float)(5.0F * var5 * Math.sin(var8));
         var7.x = -var6.x;
         var7.z = -var6.z;
         var6.xRot = (float)(var6.xRot * (1.0F - var4) + var3.armX);
         var6.yRot = (float)(var5 * var3.armY + var8 * 0.37);
         var6.zRot = (float)(var5 * var3.armZ);
         var7.xRot = (float)(var7.xRot * (1.0F - var4) + var3.otherX);
         var7.yRot = (float)(var5 * var3.otherY + var8 * 0.33);
         var7.zRot = (float)(var5 * var3.otherZ);
         var0.rightLeg.xRot = (float)(var0.rightLeg.xRot * (1.0 - var4 * 0.68) + var5 * var3.step);
         var0.leftLeg.xRot = (float)(var0.leftLeg.xRot * (1.0 - var4 * 0.68) - var5 * var3.step);
         var0.rightLeg.zRot = 0.13F * var4;
         var0.leftLeg.zRot = -0.13F * var4;
      }
   }

   public static class Action {
      final Cue c;
      final int begin = Motion.clock;
      double freezeAt = -1.0;
      double hold = 0.0;

      Action(Cue var1) {
         this.c = var1;
      }

      double age(float var1) {
         double var2 = Motion.clock - this.begin + var1;
         return this.freezeAt < 0.0 ? var2 : var2 - Math.max(0.0, Math.min(this.hold, var2 - this.freezeAt));
      }

      Moves.Pose sample(float var1) {
         return new Moves.Pose(this.c.job(), this.c.key(), this.c.combo(), this.age(var1));
      }
   }
}
