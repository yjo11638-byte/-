package yj.aetherfall;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Draws the bosses in place of the mobs that carry them, with their moves, warnings, shots and last breath. */
public final class FoeView {
   private static final Identifier ASH = Identifier.withDefaultNamespace("textures/entity/enderdragon/dragon_exploding.png");
   private static final Map<String, Integer> names = new HashMap<>();
   private static final Map<Integer, Actor> actors = new HashMap<>();
   private static final List<Ghost> ghosts = new ArrayList<>();
   private static final List<Mark> marks = new ArrayList<>();
   private static Object level;

   static {
      for (int i = 0; i < Foes.ALL.length; i++) {
         names.put(Foes.ALL[i].name(), i);
      }
   }

   private FoeView() {
   }

   /** A boss the client can see. */
   public static final class Actor {
      final int number;
      final Foes.Kind kind;
      final FoeModel model;
      final Map<String, Bones.Clip> moves;
      String move = "";
      int begin;
      int since;
      boolean rage;
      boolean gone;
      /** How far its rage has already spread over the body. */
      float fury;
      float walk;
      double last;
      final int met = Motion.clock;
      private final float[] turn;
      private final float[] plain;
      private final float[] shift;
      private final float[] fromTurn;
      private final float[] fromShift;
      private final float[] sideTurn;
      private final float[] sideShift;
      private final float[] bone;
      private final float[] skin;
      private final ArrayDeque<double[]> trail = new ArrayDeque<>();
      /** Height of the ground below, or not a number high in the air. */
      private double floor = Double.NaN;
      /** Where and when it was last drawn. */
      private final double[] at = new double[4];
      private int drawn = -100;

      Actor(int number) {
         this.number = number;
         kind = Foes.ALL[number];
         model = FoeModel.get(kind.model());
         moves = FoeModel.moves(kind.model());
         int n = model.bones.length;
         turn = new float[n * 4];
         plain = new float[n * 4];
         shift = new float[n * 3];
         fromTurn = new float[n * 4];
         fromShift = new float[n * 3];
         sideTurn = new float[n * 4];
         sideShift = new float[n * 3];
         bone = new float[n * 12];
         skin = new float[model.corners() * 6];
         for (int i = 0; i < n; i++) {
            turn[i * 4 + 3] = plain[i * 4 + 3] = 1;
         }
         since = Motion.clock - 10;
      }

      void start(String name, float partial) {
         System.arraycopy(plain, 0, fromTurn, 0, plain.length);
         System.arraycopy(shift, 0, fromShift, 0, shift.length);
         move = name;
         begin = since = Motion.clock;
      }

      void pose(float partial, float speed, float stride, float yaw, float pitch) {
         double now = Motion.clock + partial;
         Bones.Clip clip = moves.get(move);
         if (clip != null && !clip.loop() && !"fall".equals(move) && now - begin >= clip.length() || "rush".equals(move) && now - begin > 13) {
            start("", partial);
            clip = null;
         }
         if (clip != null) {
            clip.sample(model.bones, now - begin, turn, shift);
         } else {
            moves.get("idle").sample(model.bones, now + number * 17, turn, shift);
            Bones.Clip gait = moves.get("walk");
            float w = Math.min(1, speed * 2.2F);
            walk += (w - walk) * (float)Math.min(1, Math.max(0, now - last) * 0.3);
            if (walk > 0.02F) {
               gait.sample(model.bones, stride * gait.length() / (9.4F * kind.size() * 0.8F), sideTurn, sideShift);
               for (int i = 0; i < model.bones.length; i++) {
                  FoeModel.mix(turn, i * 4, sideTurn, i * 4, walk, turn, i * 4);
               }
               for (int i = 0; i < shift.length; i++) {
                  shift[i] += (sideShift[i] - shift[i]) * walk;
               }
            }
            FoeModel.twist(turn, model.bone("head"), 1, (float)Math.toRadians(-Math.max(-50, Math.min(50, yaw))) * 0.8F, true);
            FoeModel.twist(turn, model.bone("head"), 0, (float)Math.toRadians(Math.max(-30, Math.min(30, pitch))) * 0.7F, true);
         }
         last = now;
         float mix = (float)Math.min(1, (now - since) / 5.0);
         if (mix < 1) {
            mix = mix * mix * (3 - 2 * mix);
            for (int i = 0; i < model.bones.length; i++) {
               FoeModel.mix(fromTurn, i * 4, turn, i * 4, mix, turn, i * 4);
            }
            for (int i = 0; i < shift.length; i++) {
               shift[i] = fromShift[i] + (shift[i] - fromShift[i]) * mix;
            }
         }
         System.arraycopy(turn, 0, plain, 0, turn.length);
         cloth(now, speed);
         model.solve(turn, shift, bone);
         if (!model.giant) {
            model.skin(bone, skin);
         }
      }

      /** Cape, wings and hanging things hang down and trail behind instead of being stuck to the back. */
      private void cloth(double now, float speed) {
         // the moves of the giants already let long cloth hang down
         float lean = model.giant ? 0 : lean("pelvis") + lean("spine") + lean("chest");
         float wind = (float)Math.min(0.9, speed * 0.9) + ("rush".equals(move) ? 0.5F : 0);
         for (int i = 1; i <= 3; i++) {
            float sway = (float)Math.sin(now * 0.09 + i * -0.9 + number) * 0.035F * i;
            FoeModel.twist(turn, model.bone("cape" + i), 0, (i == 1 ? -lean * 0.72F : 0) + wind * (i == 1 ? 0.75F : 0.28F) + sway + 0.02F, false);
         }
         float beat = (float)Math.sin(now * (rage ? 0.16 : 0.09)) * (rage ? 0.17F : 0.10F);
         float open = "roar".equals(move) || "nova".equals(move) ? 0.45F : "rush".equals(move) ? -0.5F : 0;
         for (int side = 0; side < 2; side++) {
            float s = side == 0 ? 1 : -1;
            String tail = side == 0 ? ".L" : ".R";
            FoeModel.twist(turn, model.bone("wing" + tail), 1, s * (beat + 0.18F - open * 0.5F), false);
            FoeModel.twist(turn, model.bone("wing" + tail), 2, s * (beat * 0.6F + open * 0.3F), false);
            FoeModel.twist(turn, model.bone("wing2" + tail), 1, s * (beat * 1.4F + 0.12F - open * 0.4F), false);
            FoeModel.twist(turn, model.bone("wingD" + tail), 1, s * (beat * 0.8F + 0.2F), false);
         }
         FoeModel.twist(turn, model.bone("halo"), 0, -lean * 0.6F, false);
      }

      private float lean(String name) {
         int i = model.bone(name);
         return i < 0 ? 0 : 2 * (float)Math.atan2(turn[i * 4], turn[i * 4 + 3]);
      }

      /** Where a point fixed to a bone is, seen from the feet of the boss. */
      private double[] point(int which, float[] place, double yaw, float size) {
         double[] p = new double[3];
         for (int row = 0; row < 3; row++) {
            int k = which * 12 + row * 4;
            p[row] = (bone[k] * place[0] + bone[k + 1] * place[1] + bone[k + 2] * place[2] + bone[k + 3]) * size;
         }
         double s = Math.sin(-yaw), c = Math.cos(-yaw);
         return new double[] {p[0] * c + p[2] * s, p[1], -p[0] * s + p[2] * c};
      }

      private void ribbon(double x, double y, double z, double yaw, double now) {
         if (model.blade < 0) {
            return;
         }
         double[] a = point(model.blade, model.base, yaw, kind.size());
         double[] b = point(model.blade, model.tip, yaw, kind.size());
         trail.addFirst(new double[] {x + a[0], y + a[1], z + a[2], x + b[0], y + b[1], z + b[2], now});
         while (trail.size() > 40 || !trail.isEmpty() && now - trail.getLast()[6] > 5) {
            trail.removeLast();
         }
      }
   }

   /** The bosses of this world that have been seen, gathered once a tick. */
   private static List<Mob> here = List.of();

   /** Blows are aimed at the body as it was last drawn. */
   static final Body.Sight SIGHT = new Body.Sight() {
      @Override
      public int number(Entity entity) {
         return FoeView.number(entity);
      }

      @Override
      public Body.Look look(Entity entity) {
         Actor actor = actors.get(entity.getId());
         return actor == null || actor.gone || Motion.clock - actor.drawn > 2 ? null : new Body.Look(actor.at[0], actor.at[1], actor.at[2], actor.at[3], actor.bone);
      }

      @Override
      public List<Mob> bosses(net.minecraft.world.level.Level world) {
         return world == level ? here : List.of();
      }
   };

   /** Outlines of everything on a boss that can be hit. */
   public static void limits(Entity entity) {
      for (double[] p : Body.corners(entity, number(entity))) {
         for (int i = 0; i < 8; i++) {
            for (int side = 1; side < 8; side <<= 1) {
               if ((i & side) == 0) {
                  int j = i | side;
                  net.minecraft.gizmos.Gizmos.line(new Vec3(p[i * 3], p[i * 3 + 1], p[i * 3 + 2]), new Vec3(p[j * 3], p[j * 3 + 1], p[j * 3 + 2]), 0xFFFFD060);
               }
            }
         }
      }
   }

   /** What stays for a moment after a boss has fallen. */
   private record Ghost(Actor actor, Vec3 at, float yaw, int begin, int light) {
   }

   /** Which boss this mob is on the client, or -1. Tags are not sent, so the name decides. */
   static int number(Entity entity) {
      Component name = entity.getCustomName();
      return name == null ? -1 : names.getOrDefault(name.getString(), -1);
   }

   static int named(String name) {
      return names.getOrDefault(name, -1);
   }

   static boolean raging(int number) {
      for (Actor actor : actors.values()) {
         if (actor.number == number && actor.rage) {
            return true;
         }
      }
      return false;
   }

   static void act(Foes.Act message) {
      Minecraft minecraft = Minecraft.getInstance();
      Entity entity = minecraft.level == null ? null : minecraft.level.getEntity(message.entity());
      if (entity == null) {
         return;
      }
      Actor actor = actor(entity);
      if (actor != null) {
         actor.rage = message.rage();
         if (message.move() >= 0 && message.move() < Foes.MOVES.length) {
            actor.start(message.move() == 0 ? "" : Foes.MOVES[message.move()], 0);
            if (message.move() == Foes.RISE) {
               FoeHud.meet(actor.number);
            } else if (message.move() == Foes.ROAR) {
               FoeHud.anger(actor.number);
            }
         }
      }
   }

   static void sign(Foes.Sign message) {
      ClientLevel world = Minecraft.getInstance().level;
      if (world != null && marks.size() < 200) {
         marks.add(new Mark(world, message));
      }
   }

   static Actor actor(Entity entity) {
      reset();
      int number = number(entity);
      if (number < 0) {
         return null;
      }
      Actor actor = actors.get(entity.getId());
      if (actor == null || actor.number != number) {
         actor = new Actor(number);
         actors.put(entity.getId(), actor);
      }
      return actor;
   }

   private static void reset() {
      Object now = Minecraft.getInstance().level;
      if (level != now) {
         level = now;
         here = List.of();
         FoeMesh.tidy(true);
         Skyline.clear();
         actors.clear();
         ghosts.clear();
         marks.clear();
         ArtView.clear();
      }
   }

   static void tick() {
      reset();
      ClientLevel world = Minecraft.getInstance().level;
      if (world == null) {
         return;
      }
      ArtView.tick(world);
      actors.entrySet().removeIf(entry -> world.getEntity(entry.getKey()) == null);
      List<Mob> found = actors.isEmpty() ? List.of() : new ArrayList<>();
      for (int id : actors.keySet()) {
         if (world.getEntity(id) instanceof Mob boss && boss.isAlive()) {
            found.add(boss);
         }
      }
      here = found;
      if (Motion.clock % 100 == 0) {
         FoeMesh.tidy(false);
      }
      ghosts.removeIf(ghost -> Motion.clock - ghost.begin > 84);
      for (Iterator<Mark> it = marks.iterator(); it.hasNext();) {
         if (it.next().over(world)) {
            it.remove();
         }
      }
   }

   /** Called while a living entity is prepared for drawing. Returns null for everything that is not a boss. */
   public static Object prepare(LivingEntity entity, LivingEntityRenderState state, float partial) {
      Actor actor = actor(entity);
      if (actor == null) {
         return null;
      }
      actor.gone = entity.deathTime > 0 || entity.getHealth() <= 0;
      if (actor.gone) {
         boolean known = false;
         for (Ghost ghost : ghosts) {
            known |= ghost.actor == actor;
         }
         if (!known && entity.getY() > -200) {
            actor.start("fall", partial);
            ghosts.add(new Ghost(actor, entity.position(), state.bodyRot, Motion.clock, state.lightCoords));
            FoeHud.fell(actor.number);
         }
         return actor;
      }
      actor.at[0] = state.x;
      actor.at[1] = state.y;
      actor.at[2] = state.z;
      actor.at[3] = Math.toRadians(state.bodyRot);
      actor.drawn = Motion.clock;
      actor.pose(partial, state.walkAnimationSpeed, state.walkAnimationPos, state.yRot, state.xRot);
      net.minecraft.world.phys.HitResult below = entity.level().clip(new net.minecraft.world.level.ClipContext(new Vec3(state.x, state.y + 0.4, state.z), new Vec3(state.x, state.y - 14, state.z),
         net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, entity));
      actor.floor = below.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? Double.NaN : below.getLocation().y;
      double yaw = Math.toRadians(state.bodyRot);
      actor.ribbon(state.x, state.y, state.z, yaw, Motion.clock + partial);
      return actor;
   }

   /** Draws the bodies gathered for this frame. */
   public static void bodies() {
      if (!Late.on()) {
         Skyline.draw();
         FoeMesh.draw();
      }
   }

   /** The room a boss may fill with cloak, wings and weapon, so that it does not vanish at the edge of the screen. */
   public static net.minecraft.world.phys.AABB reach(Entity entity) {
      Foes.Kind kind = Foes.ALL[number(entity)];
      FoeModel model = FoeModel.get(kind.model());
      double wide = (model.wide + 0.6) * kind.size(), high = (model.height + 0.5) * kind.size();
      return new net.minecraft.world.phys.AABB(entity.getX() - wide, entity.getY() - 1, entity.getZ() - wide, entity.getX() + wide, entity.getY() + high, entity.getZ() + wide);
   }

   public static boolean isFoe(Entity entity) {
      return number(entity) >= 0;
   }

   /** Draws the boss instead of the mob. */
   public static void submit(Object foe, LivingEntityRenderState state, PoseStack pose, SubmitNodeCollector out) {
      Actor actor = (Actor)foe;
      if (!actor.gone) {
         draw(actor, pose, out, state.bodyRot, state.lightCoords, state.hasRedOverlay, 1, actor.floor - state.y);
      }
   }

   private static void draw(Actor actor, PoseStack pose, SubmitNodeCollector out, float yaw, int lit, boolean struck, float solid, double floor) {
      // the star inside a boss keeps its shape visible in the darkest hall
      int light = Math.max(lit & 0xFFFF, 150) | lit & 0xFFFF0000;
      double ground = pose.last().pose().m31() + floor + 0.03;
      pose.pushPose();
      pose.mulPose(Axis.YP.rotationDegrees(-yaw));
      float size = actor.kind.size();
      pose.scale(size, size, size);
      FoeModel model = actor.model;
      float[] skin = actor.skin;
      int overlay = struck ? OverlayTexture.pack(0, true) : OverlayTexture.NO_OVERLAY;
      if (model.giant) {
         actor.fury += ((actor.rage ? 1 : 0) - actor.fury) * 0.05F;
         FoeMesh.add(model, actor.bone, pose.last().pose(), size, light, struck, solid, actor.fury, actor.kind.color(), actor.number * 7, ground);
      } else if (solid < 1) {
         int color = (int)(255 * Math.max(0.0F, solid)) << 24 | 0xFFFFFF;
         out.submitCustomGeometry(pose, RenderTypes.entityCutoutDissolve(model.texture, ASH), (at, buffer) -> model.draw(at, buffer, skin, light, OverlayTexture.NO_OVERLAY, color, false));
      } else {
         out.submitCustomGeometry(pose, RenderTypes.entityCutout(model.texture), (at, buffer) -> model.draw(at, buffer, skin, light, overlay, -1, false));
         out.submitCustomGeometry(pose, RenderTypes.eyes(model.texture), (at, buffer) -> model.draw(at, buffer, skin, 0xF000F0, OverlayTexture.NO_OVERLAY, -1, true));
      }
      pose.popPose();
   }

   static void world(LevelRenderContext context) {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.level == null || actors.isEmpty() && ghosts.isEmpty() && marks.isEmpty() && ArtView.quiet()) {
         return;
      }
      Vec3 camera = context.levelState().cameraRenderState.pos;
      float partial = Motion.partial();
      double now = Motion.clock + partial;
      PoseStack pose = context.poseStack();
      for (Ghost ghost : ghosts) {
         double age = now - ghost.begin;
         ghost.actor.pose(partial, 0, 0, 0, 0);
         pose.pushPose();
         pose.translate(ghost.at.x - camera.x, ghost.at.y - camera.y, ghost.at.z - camera.z);
         draw(ghost.actor, pose, context.submitNodeCollector(), ghost.yaw, ghost.light, false, age < 44 ? 1 : (float)(1 - (age - 44) / 38), ghost.actor.floor - ghost.at.y);
         pose.popPose();
      }
      Late.shape(context.submitNodeCollector(), pose, WorldFX.veil(), (at, buffer) -> {
         Paint paint = paint(at, buffer, camera);
         for (Mark mark : marks) {
            mark.shade(paint, now);
         }
         ArtView.shade(paint, now, camera);
      });
      Late.shape(context.submitNodeCollector(), pose, WorldFX.glow(), (at, buffer) -> {
         Paint paint = paint(at, buffer, camera);
         for (Mark mark : marks) {
            mark.shine(paint, now, camera);
         }
         ArtView.shine(paint, now, camera);
         for (Actor actor : actors.values()) {
            if (!actor.gone) {
               sweep(paint, actor, now);
            }
         }
         for (Ghost ghost : ghosts) {
            embers(paint, ghost, now, camera);
         }
      });
   }

   /** Corner of a coloured quad in world coordinates. */
   interface Paint {
      void dot(double x, double y, double z, int color, double alpha);
   }

   static Paint paint(PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer buffer, Vec3 camera) {
      return (x, y, z, color, alpha) -> buffer.addVertex(pose, (float)(x - camera.x), (float)(y - camera.y), (float)(z - camera.z))
         .setColor(color >> 16 & 0xFF, color >> 8 & 0xFF, color & 0xFF, (int)(255 * Math.max(0, Math.min(1, alpha))));
   }

   /** Light left behind by the weapon while it moves fast. */
   private static void sweep(Paint paint, Actor actor, double now) {
      double[] last = null;
      if ("".equals(actor.move) || "rise".equals(actor.move)) {
         return;
      }
      for (double[] p : actor.trail) {
         if (last != null) {
            double dt = Math.max(0.02, last[6] - p[6]);
            double path = Math.sqrt(sq(p[3] - last[3]) + sq(p[4] - last[4]) + sq(p[5] - last[5]));
            // a heavier body needs a wider swing before the air burns, and only the outer blade cuts it
            double a = Math.min(1, Math.max(0, (path / dt / actor.kind.size() - 0.30) * 1.5)) * 0.34;
            if (a > 0.01 && path < actor.kind.size() * 1.5) {
               double u = a * sq(1 - (now - last[6]) / 5), v = a * sq(1 - (now - p[6]) / 5);
               int color = actor.kind.color();
               double in = 0.42;
               paint.dot(last[0] + (last[3] - last[0]) * in, last[1] + (last[4] - last[1]) * in, last[2] + (last[5] - last[2]) * in, color, 0);
               paint.dot(last[3], last[4], last[5], color, u);
               paint.dot(p[3], p[4], p[5], color, v);
               paint.dot(p[0] + (p[3] - p[0]) * in, p[1] + (p[4] - p[1]) * in, p[2] + (p[5] - p[2]) * in, color, 0);
            }
         }
         last = p;
      }
   }

   private static double sq(double v) {
      return v * v;
   }

   private static void embers(Paint paint, Ghost ghost, double now, Vec3 camera) {
      double age = now - ghost.begin - 26;
      if (age < 0) {
         return;
      }
      double big = Math.max(1, ghost.actor.kind.size() / 1.6);
      for (int i = 0; i < 46; i++) {
         double born = i * 0.8, t = (age - born) / 26;
         if (t <= 0 || t >= 1) {
            continue;
         }
         double a = i * 2.39996, r = ghost.actor.kind.size() * (0.25 + 0.75 * (i * 0.618 % 1));
         glow(paint, ghost.at.x + Math.cos(a + t) * r, ghost.at.y + 0.2 + t * (2.2 + i % 5 * 0.5) * big, ghost.at.z + Math.sin(a + t) * r, (0.10 * (1 - t) + 0.03) * Math.sqrt(big), ghost.actor.kind.color(), 0.9 * Math.sin(Math.PI * t), camera);
      }
   }

   /** Soft round light that always faces the viewer. */
   static void glow(Paint paint, double x, double y, double z, double size, int color, double alpha, Vec3 camera) {
      Vec3 to = new Vec3(camera.x - x, camera.y - y, camera.z - z).normalize();
      Vec3 side = Math.abs(to.y) > 0.98 ? new Vec3(1, 0, 0) : new Vec3(-to.z, 0, to.x).normalize();
      Vec3 up = to.cross(side);
      int n = 10;
      for (int i = 0; i < n; i += 2) {
         paint.dot(x, y, z, color, alpha);
         for (int k = 0; k <= 2; k++) {
            double a = Math.PI * 2 * (i + k) / n, c = Math.cos(a) * size, s = Math.sin(a) * size;
            paint.dot(x + side.x * c + up.x * s, y + side.y * c + up.y * s, z + side.z * c + up.z * s, color, 0);
         }
      }
   }

   /** A warning lying on the ground, or a shot. The data pack deals the damage at the end of the same count. */
   private static final class Mark {
      private static final int SEGMENTS = 48;
      final Foes.Sign sign;
      final int begin = Motion.clock;
      final int color;
      final double[] rings;
      final float[] ground;
      final int fuse;
      Vec3 at;
      Vec3 before;
      final Vec3 step;
      int hit = -1;

      Mark(ClientLevel world, Foes.Sign sign) {
         this.sign = sign;
         color = Foes.ALL[Math.max(0, Math.min(Foes.ALL.length - 1, sign.boss()))].color();
         at = before = sign.at();
         fuse = sign.kind() == 1 ? 36 : 24;
         step = Vec3.directionFromRotation(sign.pitch(), sign.yaw()).scale(0.55);
         double r = sign.size();
         rings = sign.kind() == 2 ? new double[0] : sign.kind() == 1 ? new double[] {4, 5.5, 7, 8.5, 10, 11.5, 13} : r > 4 ? new double[] {0, r * 0.2, r * 0.4, r * 0.6, r * 0.8, r} : new double[] {0, r / 3, r * 2 / 3, r};
         ground = new float[rings.length * SEGMENTS];
         for (int i = 0; i < rings.length; i++) {
            for (int k = 0; k < SEGMENTS; k++) {
               double a = Math.PI * 2 * k / SEGMENTS;
               ground[i * SEGMENTS + k] = floor(world, at.x + Math.cos(a) * rings[i], at.y, at.z + Math.sin(a) * rings[i]);
            }
         }
      }

      private static float floor(ClientLevel world, double x, double y, double z) {
         for (int d = 1; d >= -3; d--) {
            BlockPos pos = BlockPos.containing(x, y + d + 0.01, z);
            VoxelShape shape = world.getBlockState(pos).getCollisionShape(world, pos);
            if (!shape.isEmpty()) {
               double top = pos.getY() + shape.max(Direction.Axis.Y);
               if (top <= y + 1.6) {
                  return (float)(top + 0.045);
               }
            }
         }
         return (float)(y + 0.045);
      }

      boolean over(ClientLevel world) {
         int age = Motion.clock - begin;
         if (sign.kind() != 2) {
            return age > fuse + 14;
         }
         if (hit >= 0) {
            return Motion.clock - hit > 8;
         }
         before = at;
         at = at.add(step);
         BlockPos pos = BlockPos.containing(at);
         boolean wall = !world.getBlockState(pos).getCollisionShape(world, pos).isEmpty();
         boolean touch = world.players().stream().anyMatch(player -> !player.isSpectator() && !player.isCreative() && player.position().distanceToSqr(at) < 2.25);
         if (wall || touch || age > 60) {
            hit = Motion.clock;
         }
         return false;
      }

      private void ring(Paint paint, int i, int j, double from, double to, int color, double alphaFrom, double alphaTo) {
         // from and to: share of the way from ring i to ring j
         for (int k = 0; k < SEGMENTS; k++) {
            int n = (k + 1) % SEGMENTS;
            corner(paint, i, j, k, from, color, alphaFrom);
            corner(paint, i, j, n, from, color, alphaFrom);
            corner(paint, i, j, n, to, color, alphaTo);
            corner(paint, i, j, k, to, color, alphaTo);
         }
      }

      private void corner(Paint paint, int i, int j, int k, double t, int color, double alpha) {
         double a = Math.PI * 2 * k / SEGMENTS, r = rings[i] + (rings[j] - rings[i]) * t;
         float h = ground[i * SEGMENTS + k] + (ground[j * SEGMENTS + k] - ground[i * SEGMENTS + k]) * (float)Math.max(0, Math.min(1, t));
         paint.dot(at.x + Math.cos(a) * r, h, at.z + Math.sin(a) * r, color, alpha);
      }

      void shade(Paint paint, double now) {
         double age = now - begin;
         if (rings.length == 0 || age >= fuse) {
            return;
         }
         double in = Math.min(1, age / 4), t = age / fuse;
         for (int i = 0; i + 1 < rings.length; i++) {
            ring(paint, i, i + 1, 0, 1, 0x7A0A06, 0.20 * in, 0.30 * in);
         }
         // the filling edge says exactly when it goes off
         double first = rings[0], edge = first + (rings[rings.length - 1] - first) * t;
         for (int i = 0; i + 1 < rings.length && rings[i] < edge; i++) {
            ring(paint, i, i + 1, 0, Math.min(1, (edge - rings[i]) / (rings[i + 1] - rings[i])), 0xE02A12, 0.24, 0.40);
         }
      }

      void shine(Paint paint, double now, Vec3 camera) {
         if (sign.kind() == 2) {
            shot(paint, now, camera);
            return;
         }
         double age = now - begin;
         int last = rings.length - 1;
         if (age < fuse) {
            double beat = 0.65 + 0.35 * Math.sin(age * (0.5 + age * 0.025));
            double in = Math.min(1, age / 4), wide = 0.13 / Math.max(0.1, rings[last] - rings[last - 1]);
            ring(paint, last - 1, last, 1 - wide * 2.2, 1, color, 0, 0.85 * in * beat);
            ring(paint, last - 1, last, 1, 1 + wide * 1.2, color, 0.85 * in * beat, 0);
            if (sign.kind() == 1) {
               // the inner circle is the safe place
               double w = 0.16 / (rings[1] - rings[0]);
               ring(paint, 0, 1, -w * 2, 0, 0x9CFFB0, 0, 0.9 * in);
               ring(paint, 0, 1, 0, w, 0x9CFFB0, 0.9 * in, 0);
            }
            double t = age / fuse, first = rings[0], edge = first + (rings[last] - first) * t;
            for (int i = 0; i < last; i++) {
               if (rings[i] <= edge && rings[i + 1] > edge) {
                  double at = (edge - rings[i]) / (rings[i + 1] - rings[i]);
                  ring(paint, i, i + 1, Math.max(0, at - 0.30 / (rings[i + 1] - rings[i])), at, 0xFFB070, 0, 0.55);
               }
            }
            return;
         }
         double t = (age - fuse) / 14;
         if (t < 1) {
            // the blow: a wall of light rising from the edge and a wave running out
            double fade = (1 - t) * (1 - t), high = (0.6 + sign.size() * 0.28) * Math.sqrt(t);
            for (int k = 0; k < SEGMENTS; k++) {
               int n = (k + 1) % SEGMENTS;
               double a = Math.PI * 2 * k / SEGMENTS, b = Math.PI * 2 * n / SEGMENTS;
               for (int e = sign.kind() == 1 ? 0 : last; e <= last; e += Math.max(1, last)) {
                  double r = rings[e], h = high * (0.7 + 0.3 * Math.sin(k * 2.7)), g = high * (0.7 + 0.3 * Math.sin(n * 2.7));
                  float y = ground[e * SEGMENTS + k], z = ground[e * SEGMENTS + n];
                  paint.dot(at.x + Math.cos(a) * r, y, at.z + Math.sin(a) * r, color, 0.8 * fade);
                  paint.dot(at.x + Math.cos(b) * r, z, at.z + Math.sin(b) * r, color, 0.8 * fade);
                  paint.dot(at.x + Math.cos(b) * r * 1.03, z + g, at.z + Math.sin(b) * r * 1.03, color, 0);
                  paint.dot(at.x + Math.cos(a) * r * 1.03, y + h, at.z + Math.sin(a) * r * 1.03, color, 0);
               }
            }
            for (int i = 0; i < last; i++) {
               ring(paint, i, i + 1, 0, 1, color, 0.42 * fade, 0.55 * fade);
            }
            if (t < 0.45) {
               for (int i = 0; i < last; i++) {
                  ring(paint, i, i + 1, 0, 1, 0xFFF0D8, 0.8 * (0.45 - t), 0.5 * (0.45 - t));
               }
            }
         }
      }

      private void shot(Paint paint, double now, Vec3 camera) {
         float partial = Motion.partial();
         Vec3 p = hit >= 0 ? at : before.lerp(at, partial);
         if (hit >= 0) {
            double t = (now - hit) / 8;
            glow(paint, p.x, p.y, p.z, 0.7 + 1.6 * t, color, 0.9 * (1 - t), camera);
            glow(paint, p.x, p.y, p.z, 0.5 * (1 - t) + 0.1, 0xFFFFFF, 1 - t, camera);
            return;
         }
         for (int i = 1; i < 9; i++) {
            Vec3 q = p.subtract(step.scale(i * 0.55));
            if (q.distanceToSqr(sign.at()) > 0.05 && now - begin > i * 0.5) {
               glow(paint, q.x, q.y, q.z, 0.42 - i * 0.034, color, 0.36 * (1 - i / 9.0), camera);
            }
         }
         glow(paint, p.x, p.y, p.z, 0.85 + 0.08 * Math.sin(now * 1.3), color, 0.6, camera);
         glow(paint, p.x, p.y, p.z, 0.42, color, 1, camera);
         glow(paint, p.x, p.y, p.z, 0.24, 0xFFFFFF, 1, camera);
      }
   }
}
