package yj.aetherfall;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The tales as they are seen in the streets: marks over people and places, the way to them, and what a finished tale leaves in the air. */
final class Street {
   static final Identifier MARKS = Leaf.gui("marks");
   private static final int[] TINT = {0xFFD86A, 0x8FD8FF, 0x9BF0A8, 0xFFE9A8, 0xFF6A4A, 0xC9A0FF};
   private static final Set<Integer> told = new HashSet<>();
   private static int inside = -1;
   private static int since;
   private static double night;

   private Street() {
   }

   private static int[] ints(String name) {
      return Guide.page.getIntArray(name).orElse(new int[0]);
   }

   /** The tale the player follows, or -1. */
   static int tracked() {
      int one = Guide.page.getIntOr("track", 0) - 1;
      return one >= 0 && one < Lore.ALL.length && Tales.now(Guide.page, one) != null ? one : -1;
   }

   static void accept(Tales.Scene message) {
      Guide.reset();
      Minecraft minecraft = Minecraft.getInstance();
      Lore.Tale tale = Lore.ALL[message.tale()];
      Lore.Step step = message.step() >= 0 && message.step() < tale.steps().length ? tale.steps()[message.step()] : null;
      switch (message.kind()) {
         case Tales.SPEAK, Tales.GATE, Tales.READ -> {
            if (step != null && minecraft.player != null) {
               minecraft.gui.setScreen(new Talk(message.tale(), message.step(), message.kind(), message.extra()));
            }
         }
         case Tales.NEXT -> {
            if (message.step() + 1 < tale.steps().length) {
               Guide.card("「" + tale.title() + "」", tale.steps()[message.step() + 1].task());
            }
            remark(step);
         }
         case Tales.OVER -> {
            Guide.card("이야기 완결  ·  「" + tale.title() + "」", message.tale() == Tales.FEAST ? "일곱 마을의 벗" : Towns.NAMES[tale.town()] + "의 이야기를 끝까지 들었습니다");
            if (message.tale() != Tales.FEAST) {
               Guide.card("유품  ·  " + Tales.KEEPSAKE[message.tale()], "손에 들고 우클릭하면 지닐 수 있습니다");
            }
            remark(step);
         }
         case Tales.CLUE -> {
            if (step != null && step.clues() != null && message.extra() >= 0 && message.extra() < step.clues().length) {
               Guide.say(new Waystone.Say("단서", step.clues()[message.extra()]));
            }
         }
         case Tales.ALARM -> {
            Guide.card("습격!", Tales.FOES[message.tale()][0] + " " + message.extra() + "명이 나타났습니다");
            if (minecraft.player != null) {
               minecraft.player.playSound(SoundEvents.BELL_BLOCK, 0.9F, 0.7F);
            }
         }
         default -> {
         }
      }
   }

   private static void remark(Lore.Step step) {
      if (step != null && !step.lumi().isEmpty()) {
         Guide.cheer(step.lumi());
      }
   }

   static void tick() {
      Minecraft minecraft = Minecraft.getInstance();
      LocalPlayer player = minecraft.player;
      if (player == null) {
         told.clear();
         inside = -1;
         return;
      }
      night += minecraft.level.isDarkOutside() ? Math.min(0.01, 1 - night) : -Math.min(0.01, night);
      int now = Travel.inside();
      if (now != inside) {
         inside = now;
         since = Motion.clock;
      }
      if (inside < 0 || !Guide.known()) {
         return;
      }
      // whoever comes to a town hears what is wrong there, once
      if (Motion.clock - since == 130) {
         for (int i = Lore.ALL.length - 1; i >= 0; i--) {
            if (Lore.ALL[i].town() == inside && Tales.now(Guide.page, i) != null && Tales.step(Guide.page, i) == 0 && told.add(i)) {
               Guide.cheer(i == Tales.FEAST ? "엘리시아 씨가 손을 흔들고 있어요. 일곱 마을에서 손님이 왔대요!" : Lore.ALL[i].rumour() + " 머리 위에 별이 뜬 사람에게 말을 걸어 보세요!");
               break;
            }
         }
      }
      boolean over = Tales.over(Guide.page, inside);
      var random = player.getRandom();
      if (inside == 6 && over) {
         for (int i = 0; i < 3; i++) {
            minecraft.level.addParticle(ParticleTypes.CHERRY_LEAVES, player.getX() + random.nextGaussian() * 12, player.getY() + 5 + random.nextDouble() * 7, player.getZ() + random.nextGaussian() * 12, 0, 0, 0);
         }
      }
   }

   // ---- in the world ----------------------------------------------------------------------------------------------

   static void world(LevelRenderContext context) {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.level == null || minecraft.player == null || minecraft.level.dimension() != Level.OVERWORLD || !Guide.known()) {
         return;
      }
      Vec3 camera = context.levelState().cameraRenderState.pos;
      double time = Motion.clock + Motion.partial();
      PoseStack pose = context.poseStack();
      SubmitNodeCollector out = context.submitNodeCollector();
      boolean plain = !minecraft.gui.hud.isHidden() && !Talk.open();
      if (plain) {
         out.submitCustomGeometry(pose, RenderTypes.entityCutout(MARKS), (p, buffer) -> each(camera, (what, at, far, mine) -> {
            double size = Math.min(2.4, 0.24 + far * 0.014) * (mine ? 1.15 : 1), high = at.y + (what == Tales.SPOT ? 1.4 : 2.34) + size + 0.06 * Math.sin(time * 0.09);
            Vec3 to = new Vec3(camera.x - at.x, 0, camera.z - at.z);
            Vec3 side = to.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : new Vec3(to.z, 0, -to.x).normalize();
            float u = what % 3 / 3F, v = what / 3 / 2F;
            for (int i = 0; i < 4; i++) {
               int a = i == 1 || i == 2 ? 1 : 0, b = i >= 2 ? 1 : 0;
               buffer.addVertex(p, (float)(at.x + side.x * size * (a * 2 - 1) - camera.x), (float)(high + size * (b * 2 - 1) - camera.y), (float)(at.z + side.z * size * (a * 2 - 1) - camera.z))
                  .setColor(-1).setUv(u + a / 3F, v + (1 - b) / 2F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(p, 0, 1, 0);
            }
         }));
      }
      Late.shape(out, pose, WorldFX.glow(), (p, buffer) -> {
         FoeView.Paint paint = FoeView.paint(p, buffer, camera);
         if (plain) {
            each(camera, (what, at, far, mine) -> {
               double beat = 0.8 + 0.2 * Math.sin(time * 0.1), size = Math.min(2.4, 0.24 + far * 0.014);
               int color = TINT[what];
               FoeView.glow(paint, at.x, at.y + (what == Tales.SPOT ? 1.4 : 2.34) + size, at.z, size * 1.9, color, 0.22 * beat, camera);
               if (what == Tales.SPOT || what == Tales.FRAY) {
                  Guide.column(paint, at, what == Tales.FRAY ? 0.9 : 0.35, what == Tales.FRAY ? 24 : 9, color, 0.36 * beat, camera);
                  FoeView.glow(paint, at.x, at.y + 0.35, at.z, 0.7 + 0.1 * beat, color, 0.5 * beat, camera);
                  for (int i = 0; i < 9 && far < 60; i++) {
                     double s = (time * 0.012 + i * 0.137) % 1, a = i * 2.4 + time * 0.02;
                     FoeView.glow(paint, at.x + Math.cos(a) * 0.7, at.y + 0.1 + s * 1.9, at.z + Math.sin(a) * 0.7, 0.05 * (1 - s) + 0.015, i % 3 == 0 ? 0xFFFFFF : color, 0.9 * Math.sin(Math.PI * s), camera);
                  }
                  if (far < 80) {
                     double r = what == Tales.FRAY ? 9 : 1.1 + 0.1 * beat;
                     flat(paint, at, r, what == Tales.FRAY ? 0.35 : 0.14, color, 0.4 * beat);
                  }
               }
            });
         }
         air(paint, camera, time);
      });
   }

   private interface Seen {
      void at(int what, Vec3 at, double far, boolean mine);
   }

   /** Every mark near enough to be drawn. */
   private static void each(Vec3 camera, Seen seen) {
      int mine = tracked();
      for (int i = 0; i < Lore.ALL.length; i++) {
         int[] all = ints("m" + i);
         for (int k = 0; k + 3 < all.length; k += 4) {
            Vec3 at = new Vec3(all[k + 1] + 0.5, all[k + 2], all[k + 3] + 0.5);
            double far = at.distanceTo(camera);
            if (far < 170) {
               seen.at(Math.floorMod(all[k], TINT.length), at, far, i == mine);
            }
         }
      }
   }

   /** A ring that stays level, for places on bridges and under roofs. */
   private static void flat(FoeView.Paint paint, Vec3 at, double r, double wide, int color, double alpha) {
      int n = 40;
      for (int i = 0; i < n; i++) {
         double a = Math.PI * 2 * i / n, b = Math.PI * 2 * (i + 1) / n;
         for (int s = -1; s <= 1; s += 2) {
            paint.dot(at.x + Math.cos(a) * r, at.y + 0.07, at.z + Math.sin(a) * r, color, alpha);
            paint.dot(at.x + Math.cos(b) * r, at.y + 0.07, at.z + Math.sin(b) * r, color, alpha);
            paint.dot(at.x + Math.cos(b) * (r + s * wide), at.y + 0.07, at.z + Math.sin(b) * (r + s * wide), color, 0);
            paint.dot(at.x + Math.cos(a) * (r + s * wide), at.y + 0.07, at.z + Math.sin(a) * (r + s * wide), color, 0);
         }
      }
   }

   private static double noise(int i, int k) {
      long h = i * 374761393L + k * 668265263L;
      h = (h ^ h >>> 13) * 1274126177L;
      return ((h ^ h >>> 16) & 0xFFFF) / 65536.0;
   }

   /** What the tales have changed: lights at sea, northern lights, fireflies, gold in the wind, letters, embers. */
   private static void air(FoeView.Paint paint, Vec3 camera, double time) {
      int[] lamp = ints("beacon");
      if (lamp.length == 3 && night > 0.02) {
         Vec3 from = new Vec3(lamp[0] + 0.5, lamp[1] + 0.5, lamp[2] + 0.5);
         double far = from.distanceTo(camera);
         if (far < 460) {
            FoeView.glow(paint, from.x, from.y, from.z, 5.5 + 0.4 * Math.sin(time * 0.1), 0xFFE2A0, 0.6 * night, camera);
            FoeView.glow(paint, from.x, from.y, from.z, 1.8, 0xFFFFFF, 0.9 * night, camera);
            for (int k = 0; k < 2; k++) {
               double a = time * 0.011 + Math.PI * k;
               Vec3 way = new Vec3(Math.cos(a), -0.05, Math.sin(a)), end = from.add(way.scale(240));
               Vec3 side = way.cross(camera.subtract(from)).normalize();
               for (int s = -1; s <= 1; s += 2) {
                  paint.dot(from.x, from.y, from.z, 0xFFF0C8, 0.55 * night);
                  paint.dot(from.x + side.x * 1.4 * s, from.y + side.y * 1.4 * s, from.z + side.z * 1.4 * s, 0xFFE2A0, 0);
                  paint.dot(end.x + side.x * 17 * s, end.y + side.y * 17 * s, end.z + side.z * 17 * s, 0xFFE2A0, 0);
                  paint.dot(end.x, end.y, end.z, 0xFFE2A0, 0);
               }
            }
         }
      }
      if (inside < 0) {
         return;
      }
      boolean over = Tales.over(Guide.page, inside);
      switch (inside) {
         case 1 -> {
            if (over && night > 0.02) {
               for (int band = 0; band < 3; band++) {
                  int color = band == 0 ? 0x6BFFC0 : band == 1 ? 0x7FD0FF : 0xC28CFF;
                  double high = Math.max(camera.y, 60) + 44 + band * 13;
                  for (int i = 0; i < 26; i++) {
                     double x = camera.x - 221 + i * 17, y = x + 17;
                     double z = camera.z - 150 + band * 38 + 22 * Math.sin(x * 0.024 + time * 0.006 + band), w = camera.z - 150 + band * 38 + 22 * Math.sin(y * 0.024 + time * 0.006 + band);
                     double fade = Math.sin(Math.PI * (i + 0.5) / 26), a = 0.62 * night * fade * (0.6 + 0.4 * Math.sin(i * 0.9 + time * 0.03)), b = 0.62 * night * Math.sin(Math.PI * Math.min(1, (i + 1.5) / 26)) * (0.6 + 0.4 * Math.sin((i + 1) * 0.9 + time * 0.03));
                     // bright a little above the hem, and gone at both ends
                     paint.dot(x, high, z, color, 0);
                     paint.dot(y, high, w, color, 0);
                     paint.dot(y, high + 13, w, color, b);
                     paint.dot(x, high + 13, z, color, a);
                     paint.dot(x, high + 13, z, color, a);
                     paint.dot(y, high + 13, w, color, b);
                     paint.dot(y, high + 70 + 14 * Math.sin((i + 1) * 1.7), w, color, 0);
                     paint.dot(x, high + 70 + 14 * Math.sin(i * 1.7), z, color, 0);
                  }
               }
            }
         }
         case 2 -> {
            if (over) {
               motes(paint, camera, time, 90, 24, 0.004, 0.13, 0xC8FF6A, 0.25 + 0.75 * night, 0.35);
            }
         }
         case 3 -> {
            if (over) {
               motes(paint, camera, time, 80, 24, 0.010, 0.08, 0xFFD060, 0.8, 0.05);
            }
         }
         case 4 -> motes(paint, camera, time, over ? 70 : 24, 28, 0.006, over ? 0.16 : 0.12, over ? 0xE8DCFF : 0x8F9CD8, 0.8, -0.35);
         case 5 -> {
            if (over) {
               motes(paint, camera, time, 80, 22, 0.008, 0.09, 0xFF8A3A, 0.9, 0.6);
            }
         }
         case 6 -> {
            // before the spring may end, petals hang still in the air
            if (!over) {
               motes(paint, camera, 0, 60, 26, 0, 0.09, 0xFFB0D0, 0.85, 0);
            }
         }
         default -> {
         }
      }
   }

   /** Small lights that belong to the place and not to the eye: they stay where they are while the player walks through them. */
   private static void motes(FoeView.Paint paint, Vec3 camera, double time, int count, double wide, double drift, double size, int color, double alpha, double rise) {
      for (int i = 0; i < count; i++) {
         double x = noise(i, 1) * wide * 2 + Math.sin(time * drift * 3 + i) * 1.5, y = noise(i, 2) * 14 + time * rise * 0.05, z = noise(i, 3) * wide * 2 + Math.cos(time * drift * 2 + i * 1.7) * 1.5;
         x = camera.x - wide + Math.floorMod((long)Math.floor((x - camera.x) * 256), (long)(wide * 512)) / 256.0;
         y = camera.y - 5 + Math.floorMod((long)Math.floor((y - camera.y) * 256), 14L * 256) / 256.0;
         z = camera.z - wide + Math.floorMod((long)Math.floor((z - camera.z) * 256), (long)(wide * 512)) / 256.0;
         double far = Math.sqrt((x - camera.x) * (x - camera.x) + (z - camera.z) * (z - camera.z)), rim = Math.max(0, 1 - far / wide) * Math.min(1, far / 1.5), beat = drift == 0 ? 1 : 0.55 + 0.45 * Math.sin(time * 0.12 + i * 1.9);
         double edge = Math.min(1, Math.min(y - camera.y + 5, camera.y + 9 - y) / 2);
         FoeView.glow(paint, x, y, z, size, color, alpha * beat * Math.min(1, rim * 2) * edge, camera);
      }
   }

   // ---- on the screen ---------------------------------------------------------------------------------------------

   private static double[] goal(Minecraft minecraft, int tale) {
      int[] all = ints("m" + tale);
      double[] best = null;
      Vec3 me = minecraft.player.position();
      for (int k = 0; k + 3 < all.length; k += 4) {
         double x = all[k + 1] + 0.5 - me.x, z = all[k + 3] + 0.5 - me.z, far = Math.sqrt(x * x + z * z);
         if (best == null || far < best[2]) {
            best = new double[] {x, z, far, all[k], all[k + 2] - me.y};
         }
      }
      return best;
   }

   static void hud(GuiGraphicsExtractor g, DeltaTracker delta) {
      Minecraft minecraft = Minecraft.getInstance();
      int tale = tracked();
      if (tale < 0 || minecraft.player == null || minecraft.gui.screen() != null || minecraft.level.dimension() != Level.OVERWORLD || FoeHud.fighting() || Travel.pointing() || minecraft.gui.hud.getDebugOverlay().showDebugScreen()) {
         return;
      }
      double[] to = goal(minecraft, tale);
      if (to == null || to[2] < 3) {
         return;
      }
      int w = g.guiWidth(), half = Math.max(50, Math.min(110, w / 2 - 150)), y = Guide.falling() ? 54 : 22, what = Math.floorMod((int)to[3], TINT.length);
      double turn = ((Math.toDegrees(Math.atan2(-to[0], to[1])) - minecraft.gameRenderer.mainCamera().yRot()) % 360 + 540) % 360 - 180;
      int x = w / 2 + (int)(Math.max(-1, Math.min(1, turn / 70)) * (half - 8));
      FoeHud.band(g, w / 2, y + 4, half, 1, 0xA0E8C36A);
      g.blit(RenderPipelines.GUI_TEXTURED, MARKS, x - 8, y - 4, what % 3 * 64, what / 3 * 64, 16, 16, 64, 64, 192, 128);
      Lore.Step step = Tales.now(Guide.page, tale);
      String side = Math.abs(turn) < 70 ? "" : turn < 0 ? "◀ " : "▶ ";
      String name = Travel.inside() != Lore.ALL[tale].town() ? Towns.NAMES[Lore.ALL[tale].town()] : what == Tales.SPOT ? "단서" : what == Tales.FRAY ? "싸움터" : step.who();
      String up = to[2] > 40 ? "" : to[4] > 5 ? "  ▲ 위쪽" : to[4] < -5 ? "  ▼ 아래쪽" : "";
      g.centeredText(minecraft.font, side + name + "  ·  " + (int)to[2] + "m" + up, w / 2, y + 13, 0xFFFFE9B8);
   }

   /** The followed tale below the great quest at the side of the screen; returns where the next line may begin. */
   static int tracker(GuiGraphicsExtractor g, Font font, int y, int wide) {
      int tale = tracked();
      if (tale < 0) {
         return y;
      }
      Lore.Step step = Tales.now(Guide.page, tale);
      int color = 0xFF000000 | Towns.COLORS[Lore.ALL[tale].town()], part = Tales.row(Guide.page, "parts")[tale];
      List<FormattedCharSequence> rows = font.split(Component.literal(step.task()), wide - 12);
      int have = step.kind() == Lore.FIND ? Integer.bitCount(part) : step.kind() == Lore.BRING ? Math.min(step.need(), Minecraft.getInstance().player.getInventory().countItem(Tales.wanted(step))) : part;
      int tall = 21 + rows.size() * 10;
      g.fill(6, y, 6 + wide, y + tall, 0xA80A1026);
      g.fill(6, y, 8, y + tall, color);
      g.text(font, Lore.ALL[tale].title(), 13, y + 5, color);
      for (int i = 0; i < rows.size(); i++) {
         g.text(font, rows.get(i), 13, y + 17 + i * 10, 0xFFDDE6F8);
      }
      if (step.need() > 1) {
         String count = have + "/" + step.need();
         g.text(font, count, 6 + wide - 5 - font.width(count), y + 5, 0xFF8FD8FF);
      }
      return y + tall + 4;
   }
}