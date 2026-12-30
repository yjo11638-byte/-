package yj.aetherfall;

import java.util.ArrayDeque;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.player.LocalPlayer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.DeltaTracker;
import org.joml.Matrix3x2fStack;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

public final class Readout {
   static final ArrayDeque<Readout.Number> numbers = new ArrayDeque<>();
   static int count;

   static void add(Panel.FloatText var0) {
      Journal.reset();
      Minecraft var1 = Minecraft.getInstance();
      if (var1.player != null && !(var1.player.distanceToSqr(var0.x(), var0.y(), var0.z()) > 1024.0)) {
         for (Readout.Number var2 : numbers) {
            if (var2.m.target() == var0.target() && var2.m.style() == var0.style() && var2.age(0.0F) < 4.0) {
               var2.value = var2.value + var0.amount();
               return;
            }
         }

         if (numbers.size() >= 64) {
            numbers.removeFirst();
         }

         numbers.addLast(new Readout.Number(var0));
      }
   }

   static void tick() {
      Journal.reset();
      numbers.removeIf(var0 -> var0.age(0.0F) >= 25.0);
   }

   static void labels(LevelRenderContext context) {
      Minecraft minecraft = Minecraft.getInstance();
      if (numbers.isEmpty() || Journal.state[7] == 0 || minecraft.player == null || minecraft.gui.hud.isHidden()) {
         return;
      }
      CameraRenderState camera = context.levelState().cameraRenderState;
      PoseStack pose = context.poseStack();
      float partial = Motion.partial();
      long returned = numbers.stream().filter(n -> n.m.style() > 2).count(); // a pack does not need the word over every head
      for (Readout.Number number : numbers) {
         Panel.FloatText at = number.m;
         if (at.target() == minecraft.player.getId()) {
            continue;
         }
         double age = number.age(partial);
         Vec3 offset = new Vec3(at.x(), at.y(), at.z()).subtract(camera.pos);
         double distance = offset.length();
         if (distance < 0.22 || distance > 32.0) {
            continue;
         }
         float size = (float)((0.022 + distance * 0.0022) * (1.0 + 0.31 * Math.exp(-age * 0.42)) * (at.style() == 2 ? 1.3 : at.style() > 2 ? 1.42 : 1.0));
         pose.pushPose();
         pose.translate(offset.x, offset.y + 0.67 * (1.0 - Math.exp(-age * 0.095)), offset.z);
         pose.mulPose(camera.orientation);
         pose.scale(size, -size, size);
         String text = number.text(returned > 7);
         context.submitNodeCollector().submitText(pose, -minecraft.font.width(text) * 0.5F + (number.lane - 1) * 9, -10 * number.lane,
            Component.literal(text).getVisualOrderText(), true, Font.DisplayMode.NORMAL, 15728880, number.color(partial), 1393103904, 0);
         pose.popPose();
      }
   }

   static void bar(GuiGraphicsExtractor var0, int var1, int var2, int var3, int var4, float var5, int var6) {
      var0.fill(var1, var2, var1 + var3, var2 + var4, -14207930);
      int var7 = (int)(var3 * Math.min(1.0F, Math.max(0.0F, var5)));
      if (var7 > 0) {
         var0.fill(var1, var2, var1 + var7, var2 + var4, var6);
         var0.fill(var1, var2, var1 + var7, var2 + 1, 1090519039);
      }
   }

   static void text(GuiGraphicsExtractor var0, String var1, int var2, int var3, int var4, int var5) {
      Font var6 = Minecraft.getInstance().font;
      float var7 = Math.min(1.0F, (float)var5 / Math.max(1, var6.width(var1)));
      Matrix3x2fStack var8 = var0.pose();
      var8.pushMatrix();
      var8.translate(var2, var3);
      var8.scale(var7, var7);
      var0.text(var6, var1, 0, 0, var4);
      var8.popMatrix();
   }

   static void hud(GuiGraphicsExtractor var4, DeltaTracker var0) {
      if (Spells.active()) return;
      Minecraft var1 = Minecraft.getInstance();
      LocalPlayer var2 = var1.player;
      int[] var3 = Journal.state;
      if (var2 != null && !var2.isSpectator() && !var1.gui.hud.getDebugOverlay().showDebugScreen() && var1.gui.screen() == null && var3[7] != 0) {
         int var5 = var4.guiWidth();
         int var6 = var3[0];
         if (var6 == 0) {
            text(var4, "직업책을 들고 우클릭", 9, 10, -9339, 160);
         } else {
            int var7 = var3[var6 + 12];
            int var8 = 0xFF000000 | Combat.COLOR[var6];
            var4.fill(6, 6, 144, 57, -435613665);
            var4.fill(6, 6, 8, 57, var8);
            text(var4, "Lv." + var3[1] + "  " + Paths.job(var6, var7), 12, 11, var8, 89);
            text(var4, Paths.eligible(var7, var3[1]) ? "전직 가능" : var7 + "차", 103, 11, -9598, 39);
            bar(var4, 12, 24, 127, 11, var2.getHealth() / var2.getMaxHealth(), -5491383);
            bar(var4, 12, 37, 127, 11, (float)var3[5] / Math.max(1, var3[6]), -14457671);
            text(var4, "HP   " + (int)Math.ceil(var2.getHealth()) + " / " + (int)Math.ceil(var2.getMaxHealth()), 15, 25, -1, 120);
            text(var4, "MP   " + var3[5] + " / " + var3[6], 15, 38, -1, 120);
            bar(var4, 12, 51, 127, 3, var3[1] >= 13 ? 1.0F : (float)var3[2] / Math.max(1, var3[3]), -14486);

            for (Readout.Number var9 : numbers) {
               if (var9.m.target() == var2.getId()) {
                  text(var4, var9.text(false), 10 + var9.lane * 47, 79 - (int)(0.81 * var9.age(var0.getGameTimeDeltaPartialTick(false))), var9.color(var0.getGameTimeDeltaPartialTick(false)), 45);
               }
            }

            int var19 = Aetherfall.id(var2.getMainHandItem());
            if (var19 != 0 && var19 != 2) {
               if (var6 == var19 && Armory.tier(var2.getMainHandItem()) <= var7) {
                  int var20 = var5 - 101;

                  for (int var11 = 1; var11 <= 3; var11++) {
                     int var12 = 7 + 27 * (var11 - 1);
                     int var13 = var3[7 + var11];
                     int var14 = Combat.COST[var11];
                     boolean var15 = var13 <= 0 && var3[5] >= var14;
                     int var16 = var15 ? var8 : (var13 > 0 ? -2564371 : -23192);
                     var4.fill(var20, var12, var5 - 6, var12 + 24, -452390882);
                     var4.fill(var20, var12, var20 + 2, var12 + 24, var16);
                     String var17 = var11 == 1 ? "우클릭" : (var11 == 2 ? "Shift+우" : AetherfallClient.FINISH.getTranslatedKeyMessage().getString());
                     text(var4, Component.translatable("skill.aetherfall." + Armory.NAMES[var6] + "." + var11).getString(), var20 + 6, var12 + 3, var16, 54);
                     text(var4, var17, var20 + 6, var12 + 13, -3877905, 48);
                     String var18 = var13 >= 20 ? (var13 + 19) / 20 + "초" : String.format(Locale.ROOT, "%.1f초", var13 / 20.0);
                     text(var4, var13 > 0 ? var18 : (var15 ? "준비" : "MP 부족"), var20 + 59, var12 + 3, var16, 33);
                     text(var4, var14 + " MP", var20 + 59, var12 + 13, -5255169, 32);
                     bar(var4, var20 + 2, var12 + 23, 93, 1, 1.0F - (float)var13 / Combat.CD[var6][var11], var16);
                  }
               } else {
                  text(var4, "직업과 전직 단계를 확인하세요", 10, 94, -19365, 160);
               }
            }
         }
      }
   }

   static class Number {
      final Panel.FloatText m;
      final int start = Motion.clock;
      final int lane = Readout.count++ % 3;
      float value;

      Number(Panel.FloatText var1) {
         this.m = var1;
         this.value = this.m.amount();
      }

      double age(float var1) {
         return Motion.clock - this.start + var1;
      }

      int color(float var1) {
         return Math.max(5, Math.min(255, (int)((25.0 - this.age(var1)) * 38.0))) << 24
            | (switch (this.m.style()) {
               case 1 -> 6881178;
               case 2 -> 16765782;
               case 3 -> 0xCBA2FF; // out of a singularity
               case 4 -> 0x6FF2CF; // out of a stillness
               default -> 16741221;
            });
      }

      String text(boolean brief) {
         String var1 = Math.abs(Math.round(this.value) - this.value) < 0.045
            ? String.valueOf(Math.round(this.value))
            : String.format(Locale.ROOT, "%.1f", Math.max(0.1F, this.value));
         return switch (this.m.style()) {
            case 1 -> "+";
            case 2 -> "치명타  -";
            case 3 -> brief ? "-" : "붕괴  -";
            case 4 -> brief ? "-" : "되감기  -";
            default -> "-";
         } + var1;
      }
   }
}
