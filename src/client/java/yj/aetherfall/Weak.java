package yj.aetherfall;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Shows what can be used against a giant (Flaws): golden rings on its weak places, the things in its field, and what comes of them. */
final class Weak {
   private static final String[] MODELS = {"royal", "mirror", "brazier", "briar", "candle", "pillar", "crystal", "moonshard", "starshard", "riftarrow", null};
   static final int[] TONES = {0xFF5444, 0x52F07A, 0x55A8FF};
   private static final int GOLD = 0xFFC94A, PALE = 0xFFF3C8, VIOLET = 0xA060FF, WHITE = 0xFFFFFF;

   private static final Map<Integer, Fight> fights = new HashMap<>();
   private static final List<Fx> effects = new ArrayList<>();
   private static Object level;

   private Weak() {
   }

   private static final class Thing {
      Flaws.Thing m;
      final int begin = Motion.clock;
      int hit = -100;
      int gone = -1;
      int turned = Motion.clock;
      float yaw;

      Thing(Flaws.Thing m) {
         this.m = m;
         yaw = m.yaw();
      }
   }

   private static final class Fight {
      Flaws.Stage m;
      int heard;
      /** Since when these words are on the screen, and since when a marker is shown. */
      int words = -1000;
      int marked;
      int filled = -100;
      final Map<Integer, Thing> things = new HashMap<>();
   }

   private record Fx(Flaws.Burst m, int begin, Vec3 to) {
   }

   private static void reset() {
      Object now = Minecraft.getInstance().level;
      if (level != now) {
         level = now;
         fights.clear();
         effects.clear();
      }
   }

   static void stage(Flaws.Stage m) {
      reset();
      Fight f = fights.computeIfAbsent(m.entity(), key -> new Fight());
      String before = f.m == null ? "" : f.m.hint().replaceAll("[0-9]", "");
      if (!m.hint().isEmpty() && !m.hint().replaceAll("[0-9]", "").equals(before)) {
         f.words = Motion.clock;
      }
      if (f.m == null || f.m.spots().isEmpty() && !m.spots().isEmpty()) {
         f.marked = Motion.clock;
      }
      if (f.m != null && m.have() > f.m.have()) {
         f.filled = Motion.clock;
      }
      f.m = m;
      f.heard = Motion.clock;
      for (Thing one : f.things.values()) {
         if (one.gone < 0 && m.things().stream().noneMatch(t -> t.id() == one.m.id())) {
            one.gone = Motion.clock;
         }
      }
      for (Flaws.Thing t : m.things()) {
         Thing one = f.things.computeIfAbsent(t.id(), key -> new Thing(t));
         if (one.m.state() != t.state()) {
            one.turned = Motion.clock;
         }
         one.m = t;
      }
   }

   static void burst(Flaws.Burst m) {
      reset();
      ClientLevel world = Minecraft.getInstance().level;
      if (world == null) {
         return;
      }
      if (effects.size() < 60) {
         effects.add(new Fx(m, Motion.clock, heart(world, m.entity(), 1)));
      }
      for (Fight f : fights.values()) {
         for (Thing one : f.things.values()) {
            if (m.what() == 0 && one.m.at().distanceToSqr(m.at()) < 5) {
               one.hit = Motion.clock;
            }
         }
      }
      if (m.what() == 1) {
         BlockState of = switch (m.kind()) {
            case Flaws.THORN -> Blocks.OAK_LEAVES.defaultBlockState();
            case Flaws.CRYSTAL, Flaws.ANCHOR -> Blocks.AMETHYST_BLOCK.defaultBlockState();
            case Flaws.PILLAR -> Blocks.STONE_BRICKS.defaultBlockState();
            default -> Blocks.IRON_BLOCK.defaultBlockState();
         };
         float[] bulk = Flaws.BULK[Math.min(m.kind(), Flaws.BULK.length - 1)];
         for (int i = 0; i < 90; i++) {
            double a = Math.random() * Math.PI * 2, r = Math.random() * bulk[0], up = Math.random() * bulk[1];
            world.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, of), m.at().x + Math.cos(a) * r, m.at().y + up, m.at().z + Math.sin(a) * r, Math.cos(a) * 0.35, 0.25, Math.sin(a) * 0.35);
         }
      }
   }

   /** The middle of a giant; high: 1 at the chest. */
   private static Vec3 heart(ClientLevel world, int entity, double high) {
      Entity boss = world.getEntity(entity);
      if (boss == null) {
         return null;
      }
      int number = FoeView.number(boss);
      return boss.getPosition(Motion.partial()).add(0, number < 0 ? boss.getBbHeight() * 0.6 : Foes.ALL[number].size() * 1.25 * high, 0);
   }

   static void tick() {
      reset();
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.level == null || fights.isEmpty() && effects.isEmpty()) {
         return;
      }
      effects.removeIf(fx -> Motion.clock - fx.begin > Math.max(26, fx.m.ticks() + 8));
      for (Iterator<Map.Entry<Integer, Fight>> it = fights.entrySet().iterator(); it.hasNext();) {
         Map.Entry<Integer, Fight> entry = it.next();
         Fight f = entry.getValue();
         Entity boss = minecraft.level.getEntity(entry.getKey());
         if (Motion.clock - f.heard > 110 || boss == null && Motion.clock - f.heard > 20) {
            it.remove();
            continue;
         }
         f.things.values().removeIf(one -> one.gone >= 0 && Motion.clock - one.gone > 7);
         for (Thing one : f.things.values()) {
            one.yaw = Arts.turn(one.yaw, one.m.yaw(), 14);
            solid(minecraft.player, one);
            mist(minecraft.level, one);
         }
      }
   }

   /** Nobody walks through a pillar. Only the player at this screen is kept out; everybody else is by their own game. */
   private static void solid(LocalPlayer player, Thing one) {
      int kind = one.m.kind();
      if (player == null || player.isSpectator() || one.gone >= 0 || kind == Flaws.THORN || kind == Flaws.MOON || kind == Flaws.SWORD || kind == Flaws.STAR || kind == Flaws.CANDLE) {
         return;
      }
      double wide = switch (kind) {
         case Flaws.PILLAR -> 1.0;
         case Flaws.MIRROR, Flaws.BRAZIER -> 0.62;
         default -> 0.5;
      } + 0.3, x = player.getX() - one.m.at().x, z = player.getZ() - one.m.at().z, far = Math.sqrt(x * x + z * z);
      if (far < wide && player.getY() < one.m.at().y + Flaws.BULK[kind][1] && player.getY() > one.m.at().y - 2) {
         double out = Math.min(0.35, wide - far);
         Vec3 way = far < 0.01 ? new Vec3(1, 0, 0) : new Vec3(x / far, 0, z / far);
         player.move(net.minecraft.world.entity.MoverType.SELF, way.scale(out));
      }
   }

   private static void mist(ClientLevel world, Thing one) {
      if (one.gone >= 0) {
         return;
      }
      Vec3 at = one.m.at();
      if (one.m.kind() == Flaws.BRAZIER && one.m.state() > 0) {
         for (int i = 0; i < 2; i++) {
            world.addParticle(ParticleTypes.FLAME, at.x + (Math.random() - 0.5) * 0.7, at.y + 1.3, at.z + (Math.random() - 0.5) * 0.7, 0, 0.05 + Math.random() * 0.05, 0);
         }
         if (Motion.clock % 3 == 0) {
            world.addParticle(ParticleTypes.SMOKE, at.x, at.y + 2, at.z, 0, 0.06, 0);
         }
      } else if (one.m.kind() == Flaws.CANDLE && one.m.state() == 2 && Motion.clock % 6 == 0) {
         world.addParticle(ParticleTypes.SMOKE, at.x, at.y + 1.75, at.z, 0, 0.03, 0);
      }
   }

   // ---- the things ------------------------------------------------------------------------------------------------------

   static void world(LevelRenderContext context) {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.level == null || fights.isEmpty() && effects.isEmpty() || level != minecraft.level) {
         return;
      }
      ClientLevel world = minecraft.level;
      Vec3 camera = context.levelState().cameraRenderState.pos;
      double now = Motion.clock + Motion.partial();
      PoseStack pose = context.poseStack();
      SubmitNodeCollector out = context.submitNodeCollector();
      for (Fight f : fights.values()) {
         for (Thing one : f.things.values()) {
            thing(pose, out, world, one, camera, now);
         }
      }
      for (Fx fx : effects) {
         if (fx.m.what() == 2 && fx.m.kind() < MODELS.length && MODELS[fx.m.kind()] != null) {
            flying(pose, out, world, fx, camera, now);
         }
      }
      Late.shape(out, pose, WorldFX.glow(), (at, buffer) -> {
         FoeView.Paint paint = FoeView.paint(at, buffer, camera);
         for (Fight f : fights.values()) {
            for (Thing one : f.things.values()) {
               light(paint, one, f, camera, now);
            }
            for (Flaws.Spot spot : f.m.spots()) {
               Vec3 p = place(world, f.m, spot);
               if (p != null) {
                  mark(paint, world, f, spot, p, camera, now);
               }
            }
         }
         for (Fx fx : effects) {
            shine(paint, world, fx, camera, now);
         }
      });
   }

   /** Where a weak place is on the body as it is drawn now. */
   static Vec3 place(ClientLevel world, Flaws.Stage stage, Flaws.Spot spot) {
      Entity on = world.getEntity(spot.entity());
      if (on == null) {
         return null;
      }
      return spot.bone() < 0 ? on.getPosition(Motion.partial()).add(spot.at()) : Body.point(on, stage.boss(), spot.bone(), spot.at());
   }

   /** 0 while it is still in the ground or already gone. */
   private static double grown(Thing one, double now) {
      double t = Math.min(1, (now - one.begin) / 9);
      t = 1 - (1 - t) * (1 - t) * (1 - t);
      return one.gone < 0 ? t : t * Math.max(0, 1 - (now - one.gone) / 7);
   }

   private static void body(PoseStack pose, SubmitNodeCollector out, String name, int light, int color) {
      FoeModel model = FoeModel.get(name);
      int n = model.bones.length;
      float[] turn = new float[n * 4], shift = new float[n * 3], bone = new float[n * 12], skin = new float[model.corners() * 6];
      for (int i = 0; i < n; i++) {
         turn[i * 4 + 3] = 1;
      }
      model.solve(turn, shift, bone);
      model.skin(bone, skin);
      out.submitCustomGeometry(pose, RenderTypes.entityCutout(model.texture), (p, buffer) -> model.draw(p, buffer, skin, light, OverlayTexture.NO_OVERLAY, color, false));
      out.submitCustomGeometry(pose, RenderTypes.eyes(model.texture), (p, buffer) -> model.draw(p, buffer, skin, 0xF000F0, OverlayTexture.NO_OVERLAY, color, true));
   }

   private static void thing(PoseStack pose, SubmitNodeCollector out, ClientLevel world, Thing one, Vec3 camera, double now) {
      int kind = one.m.kind();
      if (kind >= MODELS.length || MODELS[kind] == null) {
         return;
      }
      double t = grown(one, now);
      if (t < 0.02) {
         return;
      }
      Vec3 at = one.m.at();
      int light = LightCoordsUtil.getLightCoords(world, BlockPos.containing(at.x, at.y + 1.2, at.z));
      light = Math.max(light & 0xFFFF, kind == Flaws.CRYSTAL || kind == Flaws.MOON || kind == Flaws.STAR ? 208 : 144) | light & 0xFFFF0000;
      float size = 1, yaw = one.yaw;
      double up = 0;
      if (kind == Flaws.MOON) {
         up = 0.15 + 0.16 * Math.sin(now * 0.09);
         yaw = (float)(now * 2.6);
         size = (float)(1.15 * t);
      } else if (kind == Flaws.STAR) {
         up = 0.05 * Math.sin(now * 0.12);
         size = (float)(1.1 * t);
      } else if (kind == Flaws.SWORD) {
         // it comes down from above
         up = (1 - t) * 9;
      } else {
         up = (t - 1) * Flaws.BULK[kind][1] * 0.9;
      }
      pose.pushPose();
      pose.translate(at.x - camera.x, at.y - camera.y + up, at.z - camera.z);
      pose.mulPose(Axis.YP.rotationDegrees(-yaw));
      if (one.hit > Motion.clock - 6) {
         pose.mulPose(Axis.ZP.rotationDegrees((float)(Math.sin((now - one.hit) * 2.4) * 5 * (1 - (now - one.hit) / 6))));
      }
      pose.scale(size, size, size);
      body(pose, out, MODELS[kind], light, kind == Flaws.CRYSTAL ? 0xFF000000 | FoeHud.mix(TONES[one.m.state() % 3], WHITE, 0.12) : -1);
      pose.popPose();
   }

   private static void flying(PoseStack pose, SubmitNodeCollector out, ClientLevel world, Fx fx, Vec3 camera, double now) {
      double t = (now - fx.begin) / Math.max(1, fx.m.ticks());
      Vec3 to = heart(world, fx.m.entity(), 1);
      if (t >= 1 || to == null) {
         return;
      }
      Vec3 p = path(fx.m.at(), to, t);
      pose.pushPose();
      pose.translate(p.x - camera.x, p.y - camera.y, p.z - camera.z);
      pose.mulPose(Axis.YP.rotationDegrees((float)(now * 38)));
      pose.mulPose(Axis.XP.rotationDegrees((float)(now * 24)));
      pose.translate(0, -1.2, 0);
      body(pose, out, MODELS[fx.m.kind()], 0xF000F0, -1);
      pose.popPose();
   }

   private static Vec3 path(Vec3 from, Vec3 to, double t) {
      double u = t * t * (1.6 - 0.6 * t);
      return from.lerp(to, u).add(0, Math.sin(Math.PI * u) * 1.6, 0);
   }

   // ---- light -----------------------------------------------------------------------------------------------------------

   private static void light(FoeView.Paint paint, Thing one, Fight f, Vec3 camera, double now) {
      double t = grown(one, now);
      Vec3 at = one.m.at();
      double beat = 0.75 + 0.25 * Math.sin(now * 0.22);
      int state = one.m.state();
      switch (one.m.kind()) {
         case Flaws.SWORD -> {
            FoeView.glow(paint, at.x, at.y + 1.3, at.z, 1.1, 0x6CB8FF, 0.24 * t * beat, camera);
            ground(paint, at, 0.55, 0.95, GOLD, 0.55 * t * beat, now);
            Guide.column(paint, at, 0.22, 4.5, 0x9CD0FF, 0.30 * t, camera);
         }
         case Flaws.MIRROR -> {
            double a = Math.toRadians(one.yaw), fx = -Math.sin(a), fz = Math.cos(a);
            FoeView.glow(paint, at.x + fx * 0.25, at.y + 1.75, at.z + fz * 0.25, state > 0 ? 1.5 : 0.95, 0xFFD070, (state > 0 ? 0.55 : 0.16) * beat * t, camera);
            if (state > 0) {
               // where its light falls
               Vec3 from = at.add(fx * 0.2, 1.75, fz * 0.2);
               ribbon(paint, from, from.add(fx * 6, 0.6, fz * 6), 0.35, 1.3, 0xFFD070, 0.20 * beat * t, 0, camera);
            } else {
               ground(paint, at, 0.85, 1.25, GOLD, 0.5 * t * beat, now);
            }
         }
         case Flaws.BRAZIER -> {
            if (state > 0) {
               double w = 0.85 + 0.15 * Math.sin(now * 1.7) * Math.sin(now * 0.9);
               FoeView.glow(paint, at.x, at.y + 1.55, at.z, 1.5 * w, 0xFF7A20, 0.55, camera);
               FoeView.glow(paint, at.x, at.y + 1.45, at.z, 0.7 * w, 0xFFE090, 0.85, camera);
               // how far the warmth reaches
               ground(paint, at, 5.7, 6.2, 0xFF8A30, 0.42 * beat, now);
            } else {
               ground(paint, at, 0.75, 1.10, GOLD, 0.5 * t * beat, now);
            }
         }
         case Flaws.THORN -> ground(paint, at, 2.0, 2.45, 0x9CE05A, 0.55 * t * beat, now);
         case Flaws.CANDLE -> {
            Vec3 p = at.add(0, 1.76, 0);
            if (state == 1) {
               FoeView.glow(paint, p.x, p.y + 0.10, p.z, 0.95 + 0.1 * Math.sin(now * 0.9), VIOLET, 0.75 * t, camera);
               flame(paint, p, 0.62, VIOLET, WHITE, t, camera, now);
               ground(paint, at, 0.55, 0.95, GOLD, 0.7 * t * beat, now);
               Guide.column(paint, at.add(0, 1.6, 0), 0.20, 5, VIOLET, 0.40 * t, camera);
            } else if (state == 0) {
               flame(paint, p, 0.26, 0x4A5AA0, 0x9CB0E8, 0.7 * t, camera, now);
            }
         }
         case Flaws.PILLAR -> ground(paint, at, 1.25, 1.75, 0xFFB45A, 0.5 * t * beat, now);
         case Flaws.CRYSTAL -> {
            int c = TONES[state % 3];
            FoeView.glow(paint, at.x, at.y + 1.0, at.z, 1.5, c, 0.34 * t * beat, camera);
            ground(paint, at, 0.8, 1.3, c, 0.6 * t * beat, now);
         }
         case Flaws.MOON -> {
            FoeView.glow(paint, at.x, at.y + 1.2, at.z, 1.5, 0xB8CCFF, 0.45 * t * beat, camera);
            ground(paint, at, 1.1, 1.7, 0xCCDcFF, 0.6 * t * beat, now);
            Guide.column(paint, at, 0.45, 14, 0xB8CCFF, 0.50 * t, camera);
         }
         case Flaws.STAR -> {
            FoeView.glow(paint, at.x, at.y + 1.0, at.z, 1.6, GOLD, 0.45 * t * beat, camera);
            ground(paint, at, 0.8, 1.3, GOLD, 0.6 * t * beat, now);
            Guide.column(paint, at, 0.30, 7, GOLD, 0.35 * t, camera);
         }
         case Flaws.ANCHOR -> {
            FoeView.glow(paint, at.x, at.y + 0.5, at.z, 1.3, VIOLET, 0.45 * t * beat, camera);
            ground(paint, at, 0.65, 1.15, GOLD, 0.6 * t * beat, now);
            // a thread runs to the one who shot it
            Vec3 to = heart(Minecraft.getInstance().level, f.m.entity(), 1);
            if (to != null) {
               ribbon(paint, at.add(0, 1.9, 0), to, 0.05, 0.05, VIOLET, 0.45 * t * beat, 0.10, camera);
            }
         }
         default -> {
         }
      }
   }

   /** A ring on the ground, broken into four turning pieces. */
   private static void ground(FoeView.Paint paint, Vec3 at, double in, double out, int color, double alpha, double now) {
      ClientLevel world = Minecraft.getInstance().level;
      double y = at.y + 0.06, mid = (in + out) / 2;
      int n = 32;
      for (int i = 0; i < n; i++) {
         if (i % 8 == 7) {
            continue;
         }
         double a = Math.PI * 2 * i / n + now * 0.02, b = Math.PI * 2 * (i + 1) / n + now * 0.02;
         for (int side = 0; side < 2; side++) {
            double r = side == 0 ? in : out;
            double ya = mid > 3 ? Arts.floor(world, at.x + Math.cos(a) * mid, at.y, at.z + Math.sin(a) * mid) + 0.07 : y, yb = mid > 3 ? Arts.floor(world, at.x + Math.cos(b) * mid, at.y, at.z + Math.sin(b) * mid) + 0.07 : y;
            paint.dot(at.x + Math.cos(a) * r, ya, at.z + Math.sin(a) * r, color, 0);
            paint.dot(at.x + Math.cos(b) * r, yb, at.z + Math.sin(b) * r, color, 0);
            paint.dot(at.x + Math.cos(b) * mid, yb, at.z + Math.sin(b) * mid, color, alpha);
            paint.dot(at.x + Math.cos(a) * mid, ya, at.z + Math.sin(a) * mid, color, alpha);
         }
      }
   }

   private static void ribbon(FoeView.Paint paint, Vec3 a, Vec3 b, double wa, double wb, int color, double alphaA, double alphaB, Vec3 camera) {
      Vec3 way = b.subtract(a), side = way.cross(camera.subtract(a.lerp(b, 0.5)));
      if (side.lengthSqr() < 1.0E-6) {
         return;
      }
      side = side.normalize();
      for (int s = -1; s <= 1; s += 2) {
         paint.dot(a.x, a.y, a.z, color, alphaA);
         paint.dot(b.x, b.y, b.z, color, alphaB);
         paint.dot(b.x + side.x * wb * s, b.y + side.y * wb * s, b.z + side.z * wb * s, color, 0);
         paint.dot(a.x + side.x * wa * s, a.y + side.y * wa * s, a.z + side.z * wa * s, color, 0);
      }
   }

   private static void flame(FoeView.Paint paint, Vec3 at, double high, int color, int core, double alpha, Vec3 camera, double now) {
      double lick = 1 + 0.12 * Math.sin(now * 1.3) + 0.07 * Math.sin(now * 2.9);
      FoeView.glow(paint, at.x, at.y + high * 0.22, at.z, high * 0.42, color, 0.9 * alpha, camera);
      ribbon(paint, at.add(0, high * 0.1, 0), at.add(0.02 * Math.sin(now), high * lick, 0.02 * Math.cos(now * 1.2)), high * 0.26, 0.01, color, alpha, 0, camera);
      ribbon(paint, at.add(0, high * 0.05, 0), at.add(0, high * 0.6 * lick, 0), high * 0.13, 0.01, core, alpha, 0, camera);
   }

   /** Turned towards the viewer: a ring with four points that close in on a weak place. */
   private static void mark(FoeView.Paint paint, ClientLevel world, Fight f, Flaws.Spot spot, Vec3 p, Vec3 camera, double now) {
      double in = Math.min(1, (now - f.marked) / 6), beat = 0.5 + 0.5 * Math.sin(now * 0.32);
      int look = spot.look();
      if (look == Flaws.ARC) {
         behind(paint, world, f, p, spot.r(), camera, now, in);
         return;
      }
      if (look == Flaws.GLOW && spot.bone() < 0) {
         ward(paint, world, f, p, spot.r(), now, in);
         return;
      }
      Vec3 to = camera.subtract(p);
      double far = to.length();
      if (far < 0.3) {
         return;
      }
      to = to.scale(1 / far);
      // in front of the armour, or it would be hidden inside it
      Vec3 q = p.add(to.scale(Math.min(far * 0.6, spot.r() * 1.15 + 0.35)));
      if (look >= 10) {
         int c = TONES[(look - 10) % 3];
         FoeView.glow(paint, q.x, q.y, q.z, spot.r() * (1.9 + 0.2 * beat), c, 0.8 * in, camera);
         FoeView.glow(paint, q.x, q.y, q.z, spot.r() * 0.8, WHITE, 0.75 * in, camera);
         ring(paint, q, to, spot.r() * 1.35, 0.10, c, 0.9 * in, now * 0.05, 1);
         return;
      }
      if (look == Flaws.GLOW) {
         FoeView.glow(paint, q.x, q.y, q.z, spot.r() * (1.0 + 0.08 * beat), GOLD, 0.30 * in, camera);
         ring(paint, q, to, spot.r() * 0.95, 0.05, PALE, 0.35 * in, now * 0.02, 1);
         return;
      }
      if (look == Flaws.PREY) {
         Vec3 top = p.add(0, 1.5 + 0.15 * beat, 0);
         ribbon(paint, top.add(0, 0.7, 0), top, 0.34, 0.01, GOLD, 0.95 * in, 0.95 * in, camera);
         FoeView.glow(paint, p.x, p.y, p.z, 1.3, GOLD, 0.35 * in, camera);
         return;
      }
      if (look == Flaws.FLASH) {
         double t = Math.max(0, 1 - (now - f.marked) / 14);
         glint(paint, q, to, 1.2 + 2.6 * t, PALE, 0.95, now * 0.03);
         FoeView.glow(paint, q.x, q.y, q.z, 0.9 + 0.8 * t, GOLD, 0.8, camera);
         ring(paint, q, to, spot.r() * (0.7 + 1.9 * t), 0.09, WHITE, 0.95, 0, 0);
         return;
      }
      FoeView.glow(paint, q.x, q.y, q.z, spot.r() * (0.95 + 0.15 * beat), GOLD, (0.40 + 0.22 * beat) * in, camera);
      ring(paint, q, to, spot.r() * (1.02 + 0.9 * (1 - in)), 0.085, GOLD, 0.95 * in, now * 0.045, 1);
      ring(paint, q, to, spot.r() * 0.62, 0.035, PALE, 0.55 * in, -now * 0.06, 1);
      glint(paint, q, to, spot.r() * (0.40 + 0.16 * beat), PALE, 0.9 * in, 0);
   }

   private static Vec3[] plane(Vec3 to) {
      Vec3 side = Math.abs(to.y) > 0.98 ? new Vec3(1, 0, 0) : new Vec3(-to.z, 0, to.x).normalize();
      return new Vec3[] {side, to.cross(side)};
   }

   private static void ring(FoeView.Paint paint, Vec3 at, Vec3 to, double r, double thick, int color, double alpha, double turn, int points) {
      Vec3[] p = plane(to);
      int n = 36;
      for (int i = 0; i < n; i++) {
         if (points > 0 && i % 9 == 8) {
            continue;
         }
         double a = Math.PI * 2 * i / n + turn, b = Math.PI * 2 * (i + 1) / n + turn;
         for (int side = -1; side <= 1; side += 2) {
            double e = r + side * thick * 1.6;
            dot(paint, at, p, a, r, color, alpha);
            dot(paint, at, p, b, r, color, alpha);
            dot(paint, at, p, b, e, color, 0);
            dot(paint, at, p, a, e, color, 0);
         }
      }
      for (int i = 0; i < points * 4; i++) {
         double a = Math.PI / 2 * i + turn - Math.PI * 2 / 36 * 0.5, in = r * 0.70, half = 0.13;
         dot(paint, at, p, a, in, color, alpha);
         dot(paint, at, p, a - half, r * 1.12, color, alpha);
         dot(paint, at, p, a, r * 1.03, color, alpha);
         dot(paint, at, p, a + half, r * 1.12, color, alpha);
      }
   }

   private static void dot(FoeView.Paint paint, Vec3 at, Vec3[] p, double a, double r, int color, double alpha) {
      double c = Math.cos(a) * r, s = Math.sin(a) * r;
      paint.dot(at.x + p[0].x * c + p[1].x * s, at.y + p[0].y * c + p[1].y * s, at.z + p[0].z * c + p[1].z * s, color, alpha);
   }

   /** A star with four thin rays. */
   private static void glint(FoeView.Paint paint, Vec3 at, Vec3 to, double r, int color, double alpha, double turn) {
      Vec3[] p = plane(to);
      for (int i = 0; i < 4; i++) {
         double a = Math.PI / 2 * i + turn;
         paint.dot(at.x, at.y, at.z, color, alpha);
         dot(paint, at, p, a - 0.7, r * 0.12, color, alpha * 0.5);
         dot(paint, at, p, a, r, color, 0);
         dot(paint, at, p, a + 0.7, r * 0.12, color, alpha * 0.5);
      }
   }

   /** The side a shield does not cover, drawn on the ground. */
   private static void behind(FoeView.Paint paint, ClientLevel world, Fight f, Vec3 p, double r, Vec3 camera, double now, double in) {
      if (!(world.getEntity(f.m.entity()) instanceof LivingEntity boss)) {
         return;
      }
      double back = Math.toRadians(net.minecraft.util.Mth.rotLerp(Motion.partial(), boss.yBodyRotO, boss.yBodyRot)) + Math.PI, half = Math.toRadians(66), beat = 0.7 + 0.3 * Math.sin(now * 0.25);
      int n = 22;
      for (int i = 0; i < n; i++) {
         double a = back - half + 2 * half * i / n, b = back - half + 2 * half * (i + 1) / n, ia = r * 0.52, ib = r;
         double ax = -Math.sin(a), az = Math.cos(a), bx = -Math.sin(b), bz = Math.cos(b);
         double ya = Arts.floor(world, p.x + ax * ib, p.y, p.z + az * ib) + 0.07, yb = Arts.floor(world, p.x + bx * ib, p.y, p.z + bz * ib) + 0.07;
         double edge = Math.min(1, Math.min(i, n - 1 - i) / 3.0 + 0.25);
         paint.dot(p.x + ax * ia, ya, p.z + az * ia, GOLD, 0);
         paint.dot(p.x + bx * ia, yb, p.z + bz * ia, GOLD, 0);
         paint.dot(p.x + bx * ib, yb, p.z + bz * ib, GOLD, 0.60 * beat * in * edge);
         paint.dot(p.x + ax * ib, ya, p.z + az * ib, GOLD, 0.60 * beat * in * edge);
         paint.dot(p.x + ax * ib, ya, p.z + az * ib, PALE, 0.75 * beat * in * edge);
         paint.dot(p.x + bx * ib, yb, p.z + bz * ib, PALE, 0.75 * beat * in * edge);
         paint.dot(p.x + bx * (ib + 0.16), yb, p.z + bz * (ib + 0.16), GOLD, 0);
         paint.dot(p.x + ax * (ib + 0.16), ya, p.z + az * (ib + 0.16), GOLD, 0);
      }
   }

   /** Something that takes the edge off every blow: a wall of cold, or of curses, close around the giant. */
   private static void ward(FoeView.Paint paint, ClientLevel world, Fight f, Vec3 p, double r, double now, double in) {
      int color = f.m.boss() == 9 ? VIOLET : 0x9CE0FF;
      double high = Foes.ALL[f.m.boss()].size() * 1.5;
      int n = 40;
      for (int i = 0; i < n; i++) {
         double a = Math.PI * 2 * i / n, b = Math.PI * 2 * (i + 1) / n;
         double wa = 0.5 + 0.5 * Math.sin(a * 5 + now * 0.06), wb = 0.5 + 0.5 * Math.sin(b * 5 + now * 0.06);
         paint.dot(p.x + Math.cos(a) * r, p.y, p.z + Math.sin(a) * r, color, 0.42 * in);
         paint.dot(p.x + Math.cos(b) * r, p.y, p.z + Math.sin(b) * r, color, 0.42 * in);
         paint.dot(p.x + Math.cos(b) * r * 1.04, p.y + high * (0.22 + 0.16 * wb), p.z + Math.sin(b) * r * 1.04, color, 0);
         paint.dot(p.x + Math.cos(a) * r * 1.04, p.y + high * (0.22 + 0.16 * wa), p.z + Math.sin(a) * r * 1.04, color, 0);
      }
   }

   private static void shine(FoeView.Paint paint, ClientLevel world, Fx fx, Vec3 camera, double now) {
      Flaws.Burst m = fx.m;
      double age = now - fx.begin;
      Vec3 at = m.at(), to = camera.subtract(at);
      to = to.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : to.normalize();
      switch (m.what()) {
         case 0, 4 -> {
            double t = age / (m.what() == 4 ? 14 : 10), big = m.what() == 4 ? 1.9 : 1;
            if (t < 1) {
               Vec3 q = at.add(to.scale(0.8));
               FoeView.glow(paint, q.x, q.y, q.z, (0.5 + 1.0 * t) * big, GOLD, 0.95 * (1 - t), camera);
               glint(paint, q, to, (1.6 + t) * big, WHITE, 1 - t, 0.4);
               ring(paint, q, to, (0.3 + 1.5 * Math.sqrt(t)) * big, 0.10 * (1 - t) + 0.02, PALE, 1 - t, 0, 0);
               for (int i = 0; i < 14; i++) {
                  double a = i * 2.39996, r = (0.3 + (1.3 + i % 4 * 0.35) * Math.sqrt(t)) * big;
                  Vec3[] p = plane(to);
                  Vec3 s = q.add(p[0].scale(Math.cos(a) * r)).add(p[1].scale(Math.sin(a) * r)).add(0, -t * t * 0.9, 0);
                  FoeView.glow(paint, s.x, s.y, s.z, 0.10 * big * (1 - t) + 0.02, i % 3 == 0 ? WHITE : GOLD, 1 - t, camera);
               }
            }
         }
         case 1 -> {
            double t = age / 12;
            if (t < 1) {
               FoeView.glow(paint, at.x, at.y + 1, at.z, 1 + 2.4 * t, PALE, 0.6 * (1 - t), camera);
            }
         }
         case 2 -> {
            Vec3 end = heart(world, m.entity(), 1);
            end = end != null ? end : fx.to;
            double t = age / Math.max(1, m.ticks());
            if (end == null) {
               return;
            }
            int c = m.kind() == Flaws.SOUL ? 0x7CF0E0 : m.kind() == Flaws.MOON ? 0xCCDCFF : GOLD;
            if (t < 1) {
               for (int i = 0; i < 9; i++) {
                  double u = t - i * 0.05;
                  if (u > 0) {
                     Vec3 p = path(at, end, u);
                     FoeView.glow(paint, p.x, p.y, p.z, 0.95 - i * 0.08, c, 0.8 * (1 - i / 9.0), camera);
                  }
               }
            } else if (age - m.ticks() < 8) {
               double u = (age - m.ticks()) / 8;
               FoeView.glow(paint, end.x, end.y, end.z, 1 + 4 * u, c, 0.95 * (1 - u), camera);
               FoeView.glow(paint, end.x, end.y, end.z, 1.4 * (1 - u) + 0.1, WHITE, 1 - u, camera);
            }
         }
         case 3 -> {
            double t = age / 22;
            if (t < 1) {
               double e = 1 - (1 - t) * (1 - t) * (1 - t), r = 1 + 9 * e, y = at.y - Foes.ALL[m.kind()].size() * 0.9 + 0.12;
               FoeView.glow(paint, at.x, at.y, at.z, 2 + 6 * e, GOLD, 0.75 * (1 - t), camera);
               for (int i = 0; i < 48; i++) {
                  double a = Math.PI * 2 * i / 48, b = Math.PI * 2 * (i + 1) / 48;
                  paint.dot(at.x + Math.cos(a) * r, y, at.z + Math.sin(a) * r, PALE, 0.9 * (1 - t));
                  paint.dot(at.x + Math.cos(b) * r, y, at.z + Math.sin(b) * r, PALE, 0.9 * (1 - t));
                  paint.dot(at.x + Math.cos(b) * r * 0.96, y + 1.6 * (1 - t), at.z + Math.sin(b) * r * 0.96, GOLD, 0);
                  paint.dot(at.x + Math.cos(a) * r * 0.96, y + 1.6 * (1 - t), at.z + Math.sin(a) * r * 0.96, GOLD, 0);
               }
            }
         }
         case 5, 6 -> {
            double t = age / 16;
            Vec3 end = heart(world, m.entity(), 1.1);
            if (t < 1 && end != null) {
               int c = m.what() == 6 ? TONES[m.kind() % 3] : 0xFFD070;
               double wide = (m.what() == 5 ? 0.9 : 0.4) * (1 - t);
               ribbon(paint, at, end, wide * 0.4, wide, c, 0.9 * (1 - t), 0.9 * (1 - t), camera);
               ribbon(paint, at, end, wide * 0.15, wide * 0.4, WHITE, 1 - t, 1 - t, camera);
               FoeView.glow(paint, end.x, end.y, end.z, 1.5 + 2 * t, c, 0.9 * (1 - t), camera);
            }
         }
         default -> {
         }
      }
   }

   // ---- the screen ------------------------------------------------------------------------------------------------------

   private static Fight fight(int number) {
      for (Fight f : fights.values()) {
         if (f.m.boss() == number && !f.m.name().isEmpty() && Motion.clock - f.heard < 60) {
            return f;
         }
      }
      return null;
   }

   /** Everything the client shows of a fight, for the checks. */
   static Flaws.Stage shown() {
      for (Fight f : fights.values()) {
         return f.m;
      }
      return null;
   }

   /** Under the bar of a giant: the name of its flaw and how much of the work is done. Returns the height it takes. */
   static int bar(GuiGraphicsExtractor g, int number, int mid, int y) {
      Fight f = fight(number);
      if (f == null) {
         return 0;
      }
      double now = Motion.clock + Motion.partial(), words = now - f.words;
      net.minecraft.client.gui.Font font = Minecraft.getInstance().font;
      String name = "약점  " + f.m.name();
      int pips = f.m.need() > 1 ? f.m.need() : 0, wide = (int)(font.width(name) * 0.85F) + pips * 8 + (pips > 0 ? 6 : 0), x = mid - wide / 2;
      FoeHud.scaled(g, Component.literal(name), x, y, 0.85F, 0xFFFFD98A, false);
      x += (int)(font.width(name) * 0.85F) + 9;
      for (int i = 0; i < pips; i++, x += 8) {
         boolean full = i < f.m.have();
         double jump = i == f.m.have() - 1 ? Math.max(0, 1 - (now - f.filled) / 8) : 0;
         diamond(g, x, y + 3, 3 + (int)Math.round(2 * jump), 0xE0100C14);
         diamond(g, x, y + 3, 2 + (int)Math.round(2 * jump), full ? 0xFF000000 | FoeHud.mix(0xFFC94A, WHITE, jump) : 0xFF4A3C28);
      }
      double stay = 130;
      if (words >= stay) {
         return 10;
      }
      double a = Math.min(Math.min(1, words / 6), Math.min(1, (stay - words) / 14));
      int half = (int)(font.width(f.m.hint()) * 0.85F) / 2 + 20;
      FoeHud.band(g, mid, y + 9, half, 11, (int)(150 * a) << 24 | 0x08060C);
      FoeHud.scaled(g, Component.literal(f.m.hint()), mid, y + 11, 0.85F, (int)(255 * a) << 24 | 0xFFF3C8, true);
      return 21;
   }

   private static void diamond(GuiGraphicsExtractor g, int x, int y, int r, int color) {
      for (int i = -r; i <= r; i++) {
         int w = r - Math.abs(i);
         g.fill(x - w, y + i, x + w + 1, y + i + 1, color);
      }
   }
}
