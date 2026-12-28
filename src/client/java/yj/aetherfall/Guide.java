package yj.aetherfall;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayDeque;
import java.util.List;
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
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Lumi, what she says, the quest on the side of the screen, light over fallen gear, and the falling star. */
final class Guide {
   private static final Identifier DIALOG = Aetherfall.at("textures/gui/dialog.png");
   private static final Identifier FACE = Aetherfall.at("textures/gui/lumi.png");
   private static final Identifier STAR = Aetherfall.at("textures/gui/meteor.png");
   /** The last page of the journal the server sent. */
   static CompoundTag page = new CompoundTag();
   private static Object level;

   private record Line(String text, boolean cheer, String who) {
      Line(String text, boolean cheer) {
         this(text, cheer, null);
      }

   }

   private static final ArrayDeque<Line> lines = new ArrayDeque<>();
   private static Line now;
   private static int nowAt;
   private static final ArrayDeque<String[]> cards = new ArrayDeque<>();
   private static String[] card;
   private static int cardAt;

   private static Vec3 lumi;
   private static Vec3 lumiBefore;
   private static float lumiYaw;
   private static float lumiYawBefore;

   private static Omen.Sky sky;
   private static int skyAt;

   private Guide() {
   }

   static void reset() {
      Object now = Minecraft.getInstance().level;
      if (level != now) {
         if (now == null) {
            page = new CompoundTag();
            lines.clear();
            cards.clear();
            Guide.now = null;
            card = null;
         }
         level = now;
         lumi = null;
         sky = null;
      }
   }

   static boolean known() {
      return page.contains("kills");
   }

   static void accept(Saga.Page message) {
      reset();
      page = message.tag();
   }

   static void word(Saga.Word message) {
      reset();
      switch (message.kind()) {
         case 0 -> {
            if (message.a() < Saga.STORY.length) {
               lines.removeIf(line -> !line.cheer);
               for (String text : Saga.STORY[message.a()].say()) {
                  lines.add(new Line(text, false));
               }
            }
         }
         case 1 -> {
            if (message.a() < Saga.STORY.length) {
               Saga.Step step = Saga.STORY[message.a()];
               cards.add(new String[] {"여정 완료", step.title()});
               lines.add(new Line(step.done(), true));
            }
         }
         case 2 -> cards.add(new String[] {"의뢰 완료", "모험 일지에서 보상을 받으세요"});
         case 3 -> cards.add(new String[] {"별자리 포인트", "밝힐 수 있는 별 " + message.a() + "개"});
         default -> {
         }
      }
      while (lines.size() > 12) {
         lines.removeFirst();
      }
   }

   /** Lumi has a word to say about what just happened. */
   static void cheer(String text) {
      lines.add(new Line(text, true));
   }

   static void card(String head, String text) {
      cards.add(new String[] {head, text});
   }

   /** Someone in a town speaks; what they say replaces their last words. */
   static void say(Waystone.Say message) {
      reset();
      FolkView.said();
      lines.removeIf(line -> line.who != null);
      if (now != null && now.who != null) {
         now = null;
      }
      lines.addFirst(new Line(message.text(), false, message.who()));
   }

   static void sky(Omen.Sky message) {
      reset();
      if (sky == null && message.phase() == 1) {
         cards.add(new String[] {"별이 떨어집니다", "빛기둥이 선 곳으로 가 보세요"});
      }
      sky = message.phase() == 0 ? null : message;
      skyAt = Motion.clock;
   }

   static void tick() {
      reset();
      Minecraft minecraft = Minecraft.getInstance();
      LocalPlayer player = minecraft.player;
      if (player == null) {
         return;
      }
      if (Talk.open()) {
         // one voice at a time
         nowAt++;
         cardAt++;
         follow(player);
         return;
      }
      if (now == null && !lines.isEmpty() && !FoeHud.busy() && !FoeHud.fighting()) {
         now = lines.removeFirst();
         nowAt = Motion.clock;
         player.playSound(now.who != null ? SoundEvents.BOOK_PAGE_TURN : now.cheer ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM, 0.5F, now.cheer ? 1.5F : 1.35F);
      }
      if (now != null && Motion.clock - nowAt > 46 + now.text.length() * 2) {
         now = null;
      }
      if (card == null && !cards.isEmpty() && !FoeHud.busy()) {
         card = cards.removeFirst();
         cardAt = Motion.clock;
      }
      if (card != null && Motion.clock - cardAt > 70) {
         card = null;
      }
      if (sky != null && Motion.clock - skyAt > 100) {
         sky = null;
      }
      follow(player);
   }

   /** Lumi drifts after the player, comes forward to talk and stays behind when there is a fight. */
   private static void follow(LocalPlayer player) {
      if (!page.getBooleanOr("lumi", true) || !known() || player.isSpectator()) {
         lumi = null;
         return;
      }
      boolean talking = now != null;
      double t = Motion.clock * 0.05, a = Math.toRadians(player.getYRot() + (FoeHud.fighting() ? 140 : talking ? 26 : 38));
      double far = talking ? 1.9 : 2.3;
      Vec3 goal = player.position().add(-Math.sin(a) * far, player.getEyeHeight() - 0.28 + Math.sin(t * 1.7) * 0.10 + (talking ? 0 : 0.22), Math.cos(a) * far);
      if (lumi == null || lumi.distanceToSqr(goal) > 400) {
         lumi = lumiBefore = goal;
      }
      lumiBefore = lumi;
      lumi = lumi.add(goal.subtract(lumi).scale(0.13));
      BlockPos in = BlockPos.containing(lumi);
      if (!player.level().getBlockState(in).getCollisionShape(player.level(), in).isEmpty()) {
         lumi = lumi.add(player.getEyePosition().subtract(lumi).scale(0.3));
      }
      Vec3 look = talking || lumi.distanceToSqr(lumiBefore) < 0.0025 ? player.getEyePosition().subtract(lumi) : lumi.subtract(lumiBefore);
      float yaw = (float)Math.toDegrees(Math.atan2(-look.x, look.z));
      lumiYawBefore = lumiYaw;
      float d = ((yaw - lumiYaw) % 360 + 540) % 360 - 180;
      lumiYaw += d * 0.18F;
   }

   // ---- in the world ----------------------------------------------------------------------------------------------

   static void world(LevelRenderContext context) {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.level == null || minecraft.player == null) {
         return;
      }
      Vec3 camera = context.levelState().cameraRenderState.pos;
      float partial = Motion.partial();
      double time = Motion.clock + partial;
      PoseStack pose = context.poseStack();
      SubmitNodeCollector out = context.submitNodeCollector();
      if (lumi != null && !minecraft.gui.hud.isHidden()) {
         Vec3 at = lumiBefore.lerp(lumi, partial);
         if (at.distanceToSqr(camera) > 0.5) {
            spirit(pose, out, at.subtract(camera), lumiYawBefore + (lumiYaw - lumiYawBefore) * partial, time, 1, LightCoordsUtil.getLightCoords(minecraft.level, BlockPos.containing(at)));
         }
      }
      if (sky != null && sky.phase() >= 2) {
         rock(pose, out, camera, time, LightCoordsUtil.getLightCoords(minecraft.level, BlockPos.containing(sky.at()).above()));
      }
      Late.shape(out, pose, WorldFX.glow(), (at, buffer) -> {
         FoeView.Paint paint = FoeView.paint(at, buffer, camera);
         if (lumi != null && !minecraft.gui.hud.isHidden()) {
            Vec3 p = lumiBefore.lerp(lumi, partial);
            FoeView.glow(paint, p.x, p.y + 0.26, p.z, 0.55 + 0.04 * Math.sin(time * 0.2), 0x6FC4FF, 0.20, camera);
            for (int i = 0; i < 5; i++) {
               double s = (time * 0.03 + i * 0.2) % 1, a = i * 2.4 + time * 0.04;
               FoeView.glow(paint, p.x + Math.cos(a) * 0.28, p.y + 0.30 - s * 0.55, p.z + Math.sin(a) * 0.28, 0.028 * (1 - s) + 0.008, 0xFFE9A8, 0.8 * Math.sin(Math.PI * s), camera);
            }
         }
         for (Entity entity : minecraft.level.entitiesForRendering()) {
            if (entity instanceof ItemEntity item && item.getItem().getItem() instanceof Gear.Piece && item.distanceToSqr(camera) < 48 * 48) {
               beam(paint, item.getPosition(partial), Gear.grade(item.getItem()), time, camera);
            }
         }
         if (sky != null) {
            star(paint, time, camera);
         }
      });
   }

   static void spirit(PoseStack pose, SubmitNodeCollector out, Vec3 at, float yaw, double time, float size, int light) {
      FoeModel model = FoeModel.get("lumi");
      int n = model.bones.length;
      float[] turn = new float[n * 4], shift = new float[n * 3], bone = new float[n * 12], skin = new float[model.corners() * 6];
      for (int i = 0; i < n; i++) {
         turn[i * 4 + 3] = 1;
      }
      float flap = (float)Math.sin(time * 0.95), breath = (float)Math.sin(time * 0.10);
      for (int side = 0; side < 2; side++) {
         float s = side == 0 ? 1 : -1;
         String end = side == 0 ? ".L" : ".R";
         FoeModel.twist(turn, model.bone("wing" + end), 1, s * (0.15F + flap * 0.42F), false);
         FoeModel.twist(turn, model.bone("wing2" + end), 1, s * (0.10F - flap * 0.34F), false);
         FoeModel.twist(turn, model.bone("arm" + end), 2, s * (breath * 0.14F), false);
      }
      FoeModel.twist(turn, model.bone("tail"), 0, 0.12F + (float)Math.sin(time * 0.13) * 0.22F, false);
      FoeModel.twist(turn, model.bone("head"), 2, (float)Math.sin(time * 0.06) * 0.12F, false);
      FoeModel.twist(turn, model.bone("head"), 0, breath * 0.06F, false);
      FoeModel.twist(turn, model.bone("star"), 2, (float)Math.sin(time * 0.17) * 0.25F, false);
      model.solve(turn, shift, bone);
      model.skin(bone, skin);
      pose.pushPose();
      pose.translate(at.x, at.y, at.z);
      pose.mulPose(Axis.YP.rotationDegrees(-yaw));
      pose.scale(size, size, size);
      int bright = Math.max(light & 0xFFFF, 176) | light & 0xFFFF0000;
      out.submitCustomGeometry(pose, RenderTypes.entityCutout(model.texture), (p, buffer) -> model.draw(p, buffer, skin, bright, OverlayTexture.NO_OVERLAY, -1, false));
      out.submitCustomGeometry(pose, RenderTypes.eyes(model.texture), (p, buffer) -> model.draw(p, buffer, skin, 0xF000F0, OverlayTexture.NO_OVERLAY, 0xFFB0B0B0, true));
      pose.popPose();
   }

   private static void rock(PoseStack pose, SubmitNodeCollector out, Vec3 camera, double time, int light) {
      FoeModel model = FoeModel.get("meteor");
      int n = model.bones.length;
      float[] turn = new float[n * 4], shift = new float[n * 3], bone = new float[n * 12], skin = new float[model.corners() * 6];
      for (int i = 0; i < n; i++) {
         turn[i * 4 + 3] = 1;
      }
      double since = sky.since() + time - skyAt;
      float gone = sky.phase() == 3 ? (float)Math.max(0, 1 - since / 30) : 1;
      int core = model.bone("core"), ring = model.bone("ring");
      FoeModel.twist(turn, core, 1, (float)(time * 0.03), false);
      FoeModel.twist(turn, ring, 1, (float)(time * -0.045), false);
      shift[core * 3 + 1] = (float)Math.sin(time * 0.08) * 0.07F - (1 - gone) * 1.4F;
      shift[ring * 3 + 1] = (float)Math.sin(time * 0.06 + 1) * 0.10F - (1 - gone) * 1.1F;
      model.solve(turn, shift, bone);
      model.skin(bone, skin);
      float sink = sky.phase() == 3 && since > 140 ? (float)(since - 140) * 0.02F : 0;
      pose.pushPose();
      pose.translate(sky.at().x - camera.x, sky.at().y - camera.y - 0.12 - sink, sky.at().z - camera.z);
      pose.scale(1.35F, 1.35F, 1.35F);
      out.submitCustomGeometry(pose, RenderTypes.entityCutout(model.texture), (p, buffer) -> model.draw(p, buffer, skin, light, OverlayTexture.NO_OVERLAY, -1, false));
      out.submitCustomGeometry(pose, RenderTypes.eyes(model.texture), (p, buffer) -> model.draw(p, buffer, skin, 0xF000F0, OverlayTexture.NO_OVERLAY, -1, true));
      pose.popPose();
   }

   /** Two crossed sheets of light that thin out towards the sky. */
   static void column(FoeView.Paint paint, Vec3 at, double wide, double high, int color, double alpha, Vec3 camera) {
      Vec3 to = new Vec3(camera.x - at.x, 0, camera.z - at.z);
      Vec3 side = to.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : new Vec3(-to.z, 0, to.x).normalize();
      for (int s = -1; s <= 1; s += 2) {
         paint.dot(at.x, at.y, at.z, color, alpha);
         paint.dot(at.x + side.x * wide * s, at.y, at.z + side.z * wide * s, color, 0);
         paint.dot(at.x + side.x * wide * s, at.y + high, at.z + side.z * wide * s, color, 0);
         paint.dot(at.x, at.y + high, at.z, color, 0);
      }
   }

   private static void beam(FoeView.Paint paint, Vec3 at, int grade, double time, Vec3 camera) {
      int color = Gear.GRADE_COLOR[grade];
      double beat = 0.85 + 0.15 * Math.sin(time * 0.12), high = new double[] {0.9, 1.6, 2.8, 5, 9}[grade];
      column(paint, at, 0.10 + grade * 0.035, high, color, 0.55 * beat, camera);
      column(paint, at, 0.035 + grade * 0.008, high * 0.8, 0xFFFFFF, 0.5 * beat, camera);
      FoeView.glow(paint, at.x, at.y + 0.25, at.z, 0.34 + grade * 0.07, color, 0.35 * beat, camera);
      for (int i = 0; i < grade * 3; i++) {
         double s = (time * 0.018 + i * 0.37) % 1, a = i * 2.4 + time * 0.03;
         FoeView.glow(paint, at.x + Math.cos(a) * 0.32, at.y + s * high * 0.45, at.z + Math.sin(a) * 0.32, 0.045 * (1 - s) + 0.01, color, 0.9 * Math.sin(Math.PI * s), camera);
      }
   }

   private static void star(FoeView.Paint paint, double time, Vec3 camera) {
      double age = sky.age() + time - skyAt;
      Vec3 at = sky.at();
      if (sky.phase() == 1 && age < Omen.FALL) {
         double t = age / Omen.FALL, left = Math.pow(1 - t, 1.25);
         Vec3 from = new Vec3(-70, 150, 46);
         Vec3 p = at.add(from.scale(left));
         Vec3 to = p.subtract(camera);
         // the far sky is cut off by the view distance, so the star is drawn closer and smaller
         double far = to.length(), near = Math.min(far, 90), shrink = near / Math.max(1, far);
         for (int i = 14; i >= 0; i--) {
            Vec3 q = camera.add(at.add(from.scale(Math.min(1.4, left + i * 0.012))).subtract(camera).scale(shrink));
            FoeView.glow(paint, q.x, q.y, q.z, (3.6 - i * 0.2) * shrink, i < 3 ? 0xFFF3D0 : 0x7FD0FF, 0.5 * (1 - i / 15.0), camera);
         }
         Vec3 q = camera.add(to.scale(shrink));
         FoeView.glow(paint, q.x, q.y, q.z, 1.8 * shrink, 0xFFFFFF, 1, camera);
         column(paint, at, 0.5 * t, 26, 0x7FD0FF, 0.25 * t, camera);
         return;
      }
      double since = sky.since() + time - skyAt, fade = sky.phase() == 3 ? Math.max(0, 1 - since / 60) : 1;
      double blow = age - Omen.FALL;
      if (blow >= 0 && blow < 22) {
         double t = blow / 22;
         FoeView.glow(paint, at.x, at.y + 1, at.z, 3 + 11 * Math.sqrt(t), 0x9CDCFF, 0.9 * (1 - t), camera);
         ring(paint, at, 2 + 16 * Math.sqrt(t), 1.6, 0xC8F0FF, 0.9 * (1 - t));
      }
      double beat = 0.8 + 0.2 * Math.sin(time * 0.09);
      column(paint, at, 1.3, 70, 0x59BCFF, 0.42 * fade * beat, camera);
      column(paint, at, 0.4, 60, 0xE8FAFF, 0.55 * fade * beat, camera);
      FoeView.glow(paint, at.x, at.y + 1.5, at.z, 1.7 + 0.15 * beat, 0x7FD0FF, 0.42 * fade, camera);
      if (sky.phase() == 2) {
         ring(paint, at, 8, 0.22, 0x7FD0FF, 0.35 * beat);
      } else if (since < 16) {
         double t = since / 16;
         FoeView.glow(paint, at.x, at.y + 1.5, at.z, 1.5 + 6 * t, 0xFFF0C0, 1 - t, camera);
      }
      for (int i = 0; i < 14; i++) {
         double s = (time * 0.012 + i * 0.137) % 1, a = i * 2.4 + time * 0.012;
         FoeView.glow(paint, at.x + Math.cos(a) * (0.8 + i % 4 * 0.35), at.y + s * 7, at.z + Math.sin(a) * (0.8 + i % 4 * 0.35), 0.09 * (1 - s) + 0.02, 0xBDEBFF, 0.9 * fade * Math.sin(Math.PI * s), camera);
      }
   }

   static void ring(FoeView.Paint paint, Vec3 at, double r, double wide, int color, double alpha) {
      var world = Minecraft.getInstance().level;
      int n = 56;
      double[] y = new double[n];
      for (int i = 0; i < n; i++) {
         double a = Math.PI * 2 * i / n;
         int x = (int)Math.floor(at.x + Math.cos(a) * r), z = (int)Math.floor(at.z + Math.sin(a) * r);
         double top = world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) + 0.06;
         y[i] = Math.abs(top - at.y) < 6 ? top : at.y + 0.06;
      }
      for (int i = 0; i < n; i++) {
         int k = (i + 1) % n;
         double a = Math.PI * 2 * i / n, b = Math.PI * 2 * k / n;
         for (int s = -1; s <= 1; s += 2) {
            paint.dot(at.x + Math.cos(a) * r, y[i], at.z + Math.sin(a) * r, color, alpha);
            paint.dot(at.x + Math.cos(b) * r, y[k], at.z + Math.sin(b) * r, color, alpha);
            paint.dot(at.x + Math.cos(b) * (r + s * wide), y[k], at.z + Math.sin(b) * (r + s * wide), color, 0);
            paint.dot(at.x + Math.cos(a) * (r + s * wide), y[i], at.z + Math.sin(a) * (r + s * wide), color, 0);
         }
      }
   }

   // ---- on the screen ---------------------------------------------------------------------------------------------

   private static int alpha(double a, int color) {
      return (int)(255 * Math.max(0, Math.min(1, a))) << 24 | color & 0xFFFFFF;
   }

   static void hud(GuiGraphicsExtractor g, DeltaTracker delta) {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.player == null || minecraft.player.isSpectator() || minecraft.gui.hud.getDebugOverlay().showDebugScreen() || Journal.state[7] == 0 || Talk.open()) {
         return;
      }
      double time = Motion.clock + delta.getGameTimeDeltaPartialTick(false);
      int w = g.guiWidth(), h = g.guiHeight();
      if (minecraft.gui.screen() == null) {
         // on a small screen the words of Lumi take the place of the quest
         if (now == null || w > 590) {
            tracker(g, minecraft.font, h);
         }
         if (sky != null && sky.phase() >= 1) {
            compass(g, minecraft, w);
         }
      }
      if (card != null) {
         double age = time - cardAt, in = Math.min(1, age / 8), out = Math.max(0, Math.min(1, (70 - age) / 12)), a = Math.min(in, out);
         int y = (int)(h * 0.19), half = (int)(Math.max(64, Math.min(118, w / 2 - 148)) * (0.6 + 0.4 * in));
         FoeHud.band(g, w / 2, y - 6, half, 34, alpha(0.62 * a, 0x0A0E22));
         FoeHud.line(g, w / 2, y - 6, half, alpha(a, 0xE8C36A));
         FoeHud.line(g, w / 2, y + 27, half, alpha(a, 0xE8C36A));
         FoeHud.scaled(g, Component.literal(card[0]), w / 2F, y, 1, alpha(a, 0xFFE3A0), true);
         FoeHud.scaled(g, Component.literal(card[1]), w / 2F, y + 12, 1, alpha(a, 0xE6ECFA), true);
      }
      if (now != null && !FoeHud.busy()) {
         double age = time - nowAt, left = 46 + now.text.length() * 2 - age, a = Math.max(0, Math.min(1, Math.min(age / 6, left / 8)));
         int x = w / 2 - 150, y = h - 134 + (int)(6 * (1 - Math.min(1, age / 6))), tint = alpha(a, 0xFFFFFF);
         g.blit(RenderPipelines.GUI_TEXTURED, DIALOG, x, y, 0, 0, 300, 66, 600, 132, 600, 132, tint);
         boolean guest = now.who != null;
         int in = 76;
         if (guest) {
            g.blit(RenderPipelines.GUI_TEXTURED, STAR, x + 17, y + 16, 0, 0, 32, 32, 32, 32, 32, 32, tint);
         } else g.blit(RenderPipelines.GUI_TEXTURED, FACE, x + 9, y + 8 + (int)Math.round(Math.sin(time * 0.15)), 0, 0, 48, 48, 112, 112, 112, 112, tint);
         if (a > 0.1) {
            g.text(minecraft.font, guest ? now.who : "루미", x + in, y + 14, alpha(a, 0xFFE08A));
            int shown = (int)Math.min(now.text.length(), age * 1.6);
            List<FormattedCharSequence> rows = minecraft.font.split(Component.literal(now.text.substring(0, shown)), 210);
            for (int i = 0; i < Math.min(3, rows.size()); i++) {
               g.text(minecraft.font, rows.get(i), x + in, y + 27 + i * 10, alpha(a, 0xEAF1FF));
            }
         }
      }
   }

   private static void tracker(GuiGraphicsExtractor g, Font font, int h) {
      if (!known()) {
         return;
      }
      int at = page.getIntOr("step", 0), y = 104, wide = 132;
      if (at < Saga.STORY.length) {
         Saga.Step step = Saga.STORY[at];
         List<FormattedCharSequence> rows = font.split(Component.literal(step.task()), wide - 12);
         int tall = 27 + rows.size() * 10;
         g.fill(6, y, 6 + wide, y + tall, 0xA80A1026);
         g.fill(6, y, 8, y + tall, 0xFFE8C36A);
         g.text(font, step.title(), 13, y + 5, 0xFFFFE3A0);
         for (int i = 0; i < rows.size(); i++) {
            g.text(font, rows.get(i), 13, y + 17 + i * 10, 0xFFDDE6F8);
         }
         int have = Math.min(step.need(), page.getIntOr("count", 0));
         g.fill(13, y + tall - 6, wide, y + tall - 4, 0xFF26304E);
         g.fill(13, y + tall - 6, 13 + (wide - 13) * have / step.need(), y + tall - 4, 0xFF8FD8FF);
         if (step.need() > 1) {
            String count = have + "/" + step.need();
            g.text(font, count, 6 + wide - 5 - font.width(count), y + 5, 0xFF8FD8FF);
         }
         y += tall + 4;
      }
      y = Street.tracker(g, font, y, wide);
      int done = 0, open = 0;
      for (int i = 0; i < 3; i++) {
         int[] job = page.getIntArray("b" + i).orElse(new int[4]);
         done += job.length == 4 && job[1] > 0 && job[2] >= job[1] && job[3] == 0 ? 1 : 0;
         open += job.length == 4 && job[2] < job[1] ? 1 : 0;
      }
      int points = page.getIntOr("points", 0) - Stars.spent(page.getIntOr("stars", 0));
      String key = AetherfallClient.BOOK.getTranslatedKeyMessage().getString();
      if (done > 0) {
         g.text(font, "✦ 의뢰 보상 " + done + "개  [" + key + "]", 8, y, 0xFF9BF0A8);
      } else if (points > 0) {
         g.text(font, "✦ 별자리 포인트 " + points + "  [" + key + "]", 8, y, 0xFFFFE08A);
      } else {
         g.text(font, "[" + key + "] 모험 일지" + (open > 0 ? "  ·  의뢰 " + open : ""), 8, y, 0xFF8F9BB8);
      }
   }

   /** Something falls from the sky and is pointed at already. */
   static boolean falling() {
      return sky != null && sky.phase() >= 1;
   }

   private static void compass(GuiGraphicsExtractor g, Minecraft minecraft, int w) {
      Vec3 to = sky.at().subtract(minecraft.player.position());
      double far = Math.sqrt(to.x * to.x + to.z * to.z);
      double turn = Math.toRadians(((Math.toDegrees(Math.atan2(-to.x, to.z)) - minecraft.gameRenderer.mainCamera().yRot()) % 360 + 540) % 360 - 180);
      int half = Math.max(40, Math.min(104, w / 2 - 150)), x = w / 2 + (int)(Math.max(-1, Math.min(1, turn / 1.2)) * (half - 14));
      int y = 22;
      FoeHud.band(g, w / 2, y + 7, half, 1, 0xA07FD0FF);
      g.blit(RenderPipelines.GUI_TEXTURED, STAR, x - 8, y, 0, 0, 16, 16, 32, 32, 32, 32);
      g.centeredText(minecraft.font, sky.phase() == 1 ? "낙하 중" : (int)far + "m", x, y + 17, 0xFFBDEBFF);
   }
}
