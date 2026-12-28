package yj.aetherfall;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** The gates of fog before the great battles, and the fog that closes around whoever walks through one. */
final class Mists {
   private static final int WAY_BACK = 0xFFE2A0;
   private static Arena.Mist[] gates = new Arena.Mist[0];
   private static Object level;
   private static int phase = 2, since = -1000, opened, bound;

   private Mists() {
   }

   static void accept(Arena.Gates message) {
      gates = message.all();
   }

   static void accept(Arena.Veil message) {
      phase = message.phase();
      since = opened = Motion.clock;
      bound = message.number();
   }

   static void world(LevelRenderContext context) {
      Minecraft minecraft = Minecraft.getInstance();
      if (level != minecraft.level) {
         level = minecraft.level;
         gates = new Arena.Mist[0];
      }
      if (gates.length == 0) {
         return;
      }
      Vec3 camera = context.levelState().cameraRenderState.pos;
      double time = Motion.clock + Motion.partial();
      PoseStack pose = context.poseStack();
      SubmitNodeCollector out = context.submitNodeCollector();
      for (Arena.Mist gate : gates) {
         if (gate.state() == Arena.SEALED) {
            continue;
         }
         Vec3 at = gate.at();
         boolean back = gate.state() == Arena.BACK;
         int color = back ? WAY_BACK : Foes.ALL[gate.number()].color();
         // close by the fog thins out, so that it never blinds whoever stands in it
         double far = Math.clamp((Math.hypot(camera.x - at.x, camera.z - at.z) - 2.5) / 9, 0, 1);
         double strong = (gate.state() == Arena.ASLEEP ? 0.28 : 1) * (0.14 + 0.86 * far * far * (3 - 2 * far)), big = back ? 0.8 : 1;
         Late.shape(out, pose, WorldFX.glow(), (p, buffer) -> {
            FoeView.Paint paint = FoeView.paint(p, buffer, camera);
            double beat = 0.86 + 0.14 * Math.sin(time * 0.06);
            Guide.ring(paint, at, 2.5 * big, 0.7, color, 0.55 * beat * strong);
            Guide.ring(paint, at, 1.5 * big, 0.25, 0xFFFFFF, 0.25 * beat * strong);
            Guide.column(paint, at, 2.1 * big, 9 * big, color, 0.30 * beat * strong, camera);
            Guide.column(paint, at, 0.8 * big, 7 * big, 0xFFFFFF, 0.10 * beat * strong, camera);
            // the fog itself: soft clouds that climb and turn
            for (int i = 0; i < 44; i++) {
               double s = (time * (0.0026 + i % 5 * 0.0006) + i * 0.137) % 1, a = i * 2.39996 + time * (0.012 + i % 3 * 0.005), r = (0.35 + i % 6 * 0.33) * big * (1 - 0.35 * s);
               double size = (0.75 + i % 4 * 0.22) * big;
               FoeView.glow(paint, at.x + Math.cos(a) * r, at.y + 0.3 + s * 5.2 * big, at.z + Math.sin(a) * r, size, i % 3 == 0 ? 0xFFF6E4 : color, 0.13 * Math.sin(Math.PI * s) * strong, camera);
            }
            for (int i = 0; i < 18; i++) {
               double s = (time * 0.011 + i * 0.137) % 1, a = i * 2.4 - time * 0.03, r = 2.4 * big * (1 - 0.6 * s);
               FoeView.glow(paint, at.x + Math.cos(a) * r, at.y + s * 6 * big, at.z + Math.sin(a) * r, 0.08 * (1 - s) + 0.02, i % 3 == 0 ? 0xFFFFFF : color, 0.9 * Math.sin(Math.PI * s) * strong, camera);
            }
         });
      }
   }

   /** Whether the field has arrived, so that nobody sees it being put together. */
   private static boolean landed() {
      var level = Minecraft.getInstance().level;
      if (level == null) {
         return false;
      }
      if (level.dimension() != Arena.DIM) {
         return true;
      }
      int x = (bound * Arena.APART + Arena.APART / 2) >> 4, z = Arena.APART / 2 >> 4;
      for (int i = -6; i < 6; i++) {
         for (int k = -6; k < 6; k++) {
            if (!level.getChunkSource().hasChunk(x + i, z + k)) {
               return false;
            }
         }
      }
      return true;
   }

   static void hud(GuiGraphicsExtractor g, DeltaTracker delta) {
      if (phase == 1 && Motion.clock - since < 3 && Motion.clock - opened < 160 && !landed()) {
         since = Motion.clock;
      }
      double age = Motion.clock + delta.getGameTimeDeltaPartialTick(false) - since;
      if (phase == 2 || phase == 1 && age > 44 || age > 1200) {
         return;
      }
      double a = phase == 0 ? Math.pow(Math.min(1, age / 22), 1.6) : age < 12 ? 1 : Math.pow(1 - (age - 12) / 32, 1.4);
      int w = g.guiWidth(), h = g.guiHeight(), color = FoeHud.mix(Foes.ALL[bound].color(), 0xE9E6DE, 0.82);
      g.fill(0, 0, w, h, (int)(255 * a) << 24 | color);
      if (phase == 0 && age > 90) {
         FoeHud.scaled(g, Component.literal("안개 너머의 땅을 깨우는 중입니다…"), w / 2F, h * 0.46F, 1, 0xFF3A3630, false);
      }
   }
}
