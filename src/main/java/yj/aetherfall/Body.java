package yj.aetherfall;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The part of a boss that can be hit. The mob that carries a giant is only as wide as its feet, so that it can walk; whatever is
 * swung or shot at a boss is tested against boxes around every limb instead, and those follow the move the boss is making.
 */
public final class Body {
   /** No boss reaches further than this from where it stands. */
   private static final double SURE = 26;

   /** Where a boss stands, which way it looks, and the matrix of every bone. */
   record Look(double x, double y, double z, double yaw, float[] bone) {
   }

   /** What only the client knows: which mob is a boss, and how it was drawn last. */
   interface Sight {
      int number(Entity entity);

      /** Null when the boss was not on the screen just now. */
      Look look(Entity entity);

      List<Mob> bosses(Level level);
   }

   static Sight sight;

   private Body() {
   }

   /** Boxes around the limbs of one boss, in the place they have while the skeleton rests. */
   static final class Shape {
      final Bones.Head head;
      final Map<String, Bones.Clip> moves;
      /** From the middle to the side of its legs and trunk, in blocks. */
      final float girth;
      final int[] bone;
      final float[] box;

      Shape(String name, float girth, int limbs) throws IOException {
         this.girth = girth;
         bone = new int[limbs];
         box = new float[limbs * 6];
         try (DataInputStream in = open(name + ".afm")) {
            head = new Bones.Head(in);
         }
         try (DataInputStream in = open(name + ".afa")) {
            moves = Bones.Clip.read(in);
            Bones.Clip.freeze(moves, name);
         }
      }

      /** How it stands in the middle of a move, or at ease. */
      float[] pose(String move, double since, double time) {
         int n = head.bones.length;
         float[] turn = new float[n * 4], shift = new float[n * 3], out = new float[n * 12];
         Bones.Clip clip = moves.get(move);
         if (clip == null || !clip.loop() && !move.equals("fall") && since >= clip.length() || move.equals("rush") && since > 13) {
            moves.get("idle").sample(head.bones, time, turn, shift);
         } else {
            clip.sample(head.bones, since, turn, shift);
         }
         Bones.solve(head.parent, head.rest, turn, shift, out);
         return out;
      }
   }

   private static Shape[] shapes;

   private static DataInputStream open(String file) throws IOException {
      InputStream in = Body.class.getResourceAsStream("/assets/aetherfall/boss/" + file);
      if (in == null) {
         throw new java.io.FileNotFoundException(file);
      }
      return new DataInputStream(new BufferedInputStream(in, 1 << 14));
   }

   static synchronized Shape shape(int number) {
      if (shapes == null) {
         Shape[] all = new Shape[Foes.ALL.length];
         try (InputStream in = open("limbs.txt")) {
            java.util.Iterator<String> lines = new String(in.readAllBytes(), StandardCharsets.US_ASCII).lines().iterator();
            for (int i = 0; i < all.length; i++) {
               String[] first = lines.next().split(" ");
               if (!first[0].equals(Foes.ALL[i].model())) {
                  throw new IOException("limbs of " + first[0] + " where " + Foes.ALL[i].model() + " should be");
               }
               all[i] = new Shape(first[0], Float.parseFloat(first[1]), Integer.parseInt(first[2]));
               for (int k = 0; k < all[i].bone.length; k++) {
                  String[] part = lines.next().split(" ");
                  all[i].bone[k] = Integer.parseInt(part[0]);
                  for (int j = 0; j < 6; j++) {
                     all[i].box[k * 6 + j] = Float.parseFloat(part[j + 1]);
                  }
               }
            }
         } catch (IOException failure) {
            throw new IllegalStateException("Boss limbs", failure);
         }
         shapes = all;
      }
      return shapes[number];
   }

   /** Which boss this is on either side, or -1. */
   public static int number(Entity entity) {
      if (!(entity instanceof Mob)) {
         return -1;
      }
      return !entity.level().isClientSide() ? Foes.number(entity) : sight == null ? -1 : sight.number(entity);
   }

   public static List<Mob> bosses(Level level) {
      return !level.isClientSide() ? Foes.here(level) : sight == null ? List.of() : sight.bosses(level);
   }

   static Look look(Entity boss, int number) {
      Look look = boss.level().isClientSide() ? sight.look(boss) : Foes.look((Mob)boss, number);
      return look != null ? look : new Look(boss.getX(), boss.getY(), boss.getZ(), Math.toRadians(((LivingEntity)boss).yBodyRot), shape(number).pose("", 0, 0));
   }

   /** From the middle of a boss to its side, for everything that asks how close somebody stands. */
   static double girth(Entity boss, int number) {
      return Math.max(boss.getBbWidth() * 0.5, shape(number).girth);
   }

   /** Point or direction seen from a resting limb; size included. */
   private static double[] into(float[] m, int o, double x, double y, double z, boolean point) {
      if (point) {
         x -= m[o + 3];
         y -= m[o + 7];
         z -= m[o + 11];
      }
      return new double[] {m[o] * x + m[o + 4] * y + m[o + 8] * z, m[o + 1] * x + m[o + 5] * y + m[o + 9] * z, m[o + 2] * x + m[o + 6] * y + m[o + 10] * z};
   }

   /** Where a line first meets the body, or null. A line that begins inside meets it at once. */
   public static Vec3 clip(Entity boss, Vec3 from, Vec3 to, double margin) {
      int number = number(boss);
      if (number < 0 || Math.min(from.distanceToSqr(boss.position()), near(from, to, boss.position())) > SURE * SURE) {
         return null;
      }
      double best = clip(shape(number), look(boss, number), Foes.ALL[number].size(), from, to, margin);
      return best > 1 ? null : from.lerp(to, best);
   }

   private static double near(Vec3 a, Vec3 b, Vec3 p) {
      Vec3 way = b.subtract(a);
      double t = way.lengthSqr() < 1.0E-9 ? 0 : Math.clamp(p.subtract(a).dot(way) / way.lengthSqr(), 0, 1);
      return a.add(way.scale(t)).distanceToSqr(p);
   }

   /** How much of the way a line has gone when it meets the body; 2 when it never does. */
   static double clip(Shape shape, Look look, double size, Vec3 from, Vec3 to, double margin) {
      double s = Math.sin(-look.yaw), c = Math.cos(-look.yaw), best = 2, wide = margin / size;
      double px = from.x - look.x, py = (from.y - look.y) / size, pz = from.z - look.z, wx = to.x - from.x, wy = (to.y - from.y) / size, wz = to.z - from.z;
      double ax = (px * c - pz * s) / size, az = (px * s + pz * c) / size, dx = (wx * c - wz * s) / size, dz = (wx * s + wz * c) / size;
      int last = -1;
      double[] a = null, d = null;
      for (int i = 0; i < shape.bone.length; i++) {
         if (shape.bone[i] != last) {
            last = shape.bone[i];
            a = into(look.bone, last * 12, ax, py, az, true);
            d = into(look.bone, last * 12, dx, wy, dz, false);
         }
         double in = 0, out = Math.min(1, best);
         for (int k = 0; k < 3 && in <= out; k++) {
            double low = shape.box[i * 6 + k] - wide - a[k], high = shape.box[i * 6 + 3 + k] + wide - a[k];
            if (Math.abs(d[k]) < 1.0E-9) {
               if (low > 0 || high < 0) {
                  in = 3;
               }
            } else {
               double one = low / d[k], two = high / d[k];
               in = Math.max(in, Math.min(one, two));
               out = Math.min(out, Math.max(one, two));
            }
         }
         if (in <= out && in < best) {
            best = in;
         }
      }
      return best;
   }

   /** The part of the body that is closest to a place. */
   public static Vec3 nearest(Entity boss, Vec3 to) {
      int number = number(boss);
      Shape shape = shape(number);
      Look look = look(boss, number);
      double size = Foes.ALL[number].size(), s = Math.sin(-look.yaw), c = Math.cos(-look.yaw), px = to.x - look.x, pz = to.z - look.z, best = Double.MAX_VALUE;
      double x = 0, y = 0, z = 0;
      for (int i = 0; i < shape.bone.length; i++) {
         int o = shape.bone[i] * 12;
         double[] a = into(look.bone, o, (px * c - pz * s) / size, (to.y - look.y) / size, (px * s + pz * c) / size, true);
         double far = 0;
         double[] q = new double[3];
         for (int k = 0; k < 3; k++) {
            q[k] = Math.clamp(a[k], shape.box[i * 6 + k], shape.box[i * 6 + 3 + k]);
            far += (a[k] - q[k]) * (a[k] - q[k]);
         }
         if (far < best) {
            float[] m = look.bone;
            best = far;
            x = m[o] * q[0] + m[o + 1] * q[1] + m[o + 2] * q[2] + m[o + 3];
            y = m[o + 4] * q[0] + m[o + 5] * q[1] + m[o + 6] * q[2] + m[o + 7];
            z = m[o + 8] * q[0] + m[o + 9] * q[1] + m[o + 10] * q[2] + m[o + 11];
         }
      }
      return new Vec3(look.x + (x * c + z * s) * size, look.y + y * size, look.z + (z * c - x * s) * size);
   }

   /** Where something fixed to a bone is now; place is where it is while the skeleton rests. */
   static Vec3 point(Entity boss, int number, int bone, Vec3 place) {
      Look look = look(boss, number);
      float[] m = look.bone;
      int o = bone * 12;
      double size = Foes.ALL[number].size(), s = Math.sin(-look.yaw), c = Math.cos(-look.yaw);
      double x = m[o] * place.x + m[o + 1] * place.y + m[o + 2] * place.z + m[o + 3], y = m[o + 4] * place.x + m[o + 5] * place.y + m[o + 6] * place.z + m[o + 7], z = m[o + 8] * place.x + m[o + 9] * place.y + m[o + 10] * place.z + m[o + 11];
      return new Vec3(look.x + (x * c + z * s) * size, look.y + y * size, look.z + (z * c - x * s) * size);
   }

   /** The eight corners of every limb in the world, 24 numbers each. */
   static double[][] corners(Entity boss, int number) {
      Shape shape = shape(number);
      Look look = look(boss, number);
      double size = Foes.ALL[number].size(), s = Math.sin(-look.yaw), c = Math.cos(-look.yaw);
      double[][] all = new double[shape.bone.length][24];
      for (int i = 0; i < all.length; i++) {
         int o = shape.bone[i] * 12;
         float[] m = look.bone;
         for (int k = 0; k < 8; k++) {
            float qx = shape.box[i * 6 + (k & 1) * 3], qy = shape.box[i * 6 + 1 + (k >> 1 & 1) * 3], qz = shape.box[i * 6 + 2 + (k >> 2) * 3];
            double x = m[o] * qx + m[o + 1] * qy + m[o + 2] * qz + m[o + 3], y = m[o + 4] * qx + m[o + 5] * qy + m[o + 6] * qz + m[o + 7], z = m[o + 8] * qx + m[o + 9] * qy + m[o + 10] * qz + m[o + 11];
            all[i][k * 3] = look.x + (x * c + z * s) * size;
            all[i][k * 3 + 1] = look.y + y * size;
            all[i][k * 3 + 2] = look.z + (z * c - x * s) * size;
         }
      }
      return all;
   }

   /** Whether any limb reaches into a box. */
   public static boolean touches(Entity boss, AABB box) {
      int number = number(boss);
      if (number < 0 || box.distanceToSqr(boss.position()) > SURE * SURE) {
         return false;
      }
      double[] half = {box.getXsize() / 2, box.getYsize() / 2, box.getZsize() / 2}, mid = {box.minX + half[0], box.minY + half[1], box.minZ + half[2]};
      for (double[] limb : corners(boss, number)) {
         if (meets(limb, mid, half)) {
            return true;
         }
      }
      return false;
   }

   /** Two boxes miss each other exactly when some direction keeps them apart: their sides, and across every pair of edges. */
   private static boolean meets(double[] limb, double[] mid, double[] half) {
      double[][] edge = new double[3][3];
      double[] away = new double[3];
      for (int k = 0; k < 3; k++) {
         edge[0][k] = (limb[3 + k] - limb[k]) / 2;
         edge[1][k] = (limb[6 + k] - limb[k]) / 2;
         edge[2][k] = (limb[12 + k] - limb[k]) / 2;
         away[k] = (limb[k] + limb[21 + k]) / 2 - mid[k];
      }
      for (int k = 0; k < 3; k++) {
         if (Math.abs(away[k]) > half[k] + Math.abs(edge[0][k]) + Math.abs(edge[1][k]) + Math.abs(edge[2][k])) {
            return false;
         }
      }
      for (int i = 0; i < 3; i++) {
         if (apart(edge[i][0], edge[i][1], edge[i][2], edge, away, half) || apart(0, -edge[i][2], edge[i][1], edge, away, half)
            || apart(edge[i][2], 0, -edge[i][0], edge, away, half) || apart(-edge[i][1], edge[i][0], 0, edge, away, half)) {
            return false;
         }
      }
      return true;
   }

   private static boolean apart(double x, double y, double z, double[][] edge, double[] away, double[] half) {
      double reach = Math.abs(x) * half[0] + Math.abs(y) * half[1] + Math.abs(z) * half[2];
      for (double[] e : edge) {
         reach += Math.abs(e[0] * x + e[1] * y + e[2] * z);
      }
      return Math.abs(away[0] * x + away[1] * y + away[2] * z) > reach + 1.0E-9;
   }

   /** The boss as something small enough to measure a distance to: the part of it closest to somebody's eyes. */
   public static AABB at(Entity target, Entity from) {
      if (number(target) < 0) {
         return target.getBoundingBox();
      }
      Vec3 at = nearest(target, from.getEyePosition());
      return new AABB(at, at);
   }

   /** Where a blow from this source met the boss. */
   static Vec3 struck(LivingEntity boss, DamageSource source) {
      Entity by = source.getDirectEntity();
      if (by == null || by == boss) {
         return nearest(boss, boss.position().add(0, Foes.ALL[number(boss)].size(), 0));
      }
      Vec3 eye = by.getEyePosition();
      Vec3 at = by instanceof LivingEntity ? clip(boss, eye, eye.add(by.getLookAngle().scale(9)), 0.4) : null;
      at = at != null ? at : nearest(boss, eye);
      Vec3 way = eye.subtract(at);
      return way.lengthSqr() < 0.36 ? at : at.add(way.normalize().scale(0.5));
   }

   /** Adds the bosses that reach into a searched box with a limb, as the game itself does for the parts of its dragon. */
   public static <T extends Entity> void gather(List<Mob> bosses, Entity except, AABB box, java.util.function.Function<Mob, T> cast, Predicate<? super T> wanted, List<? super T> found, int most) {
      for (Mob boss : bosses) {
         T one = boss == except || found.size() >= most ? null : cast.apply(boss);
         if (one != null && box.distanceToSqr(boss.position()) < SURE * SURE && !found.contains(one) && wanted.test(one) && touches(boss, box)) {
            found.add(one);
         }
      }
   }

   /** Everybody but the bosses; the rest of a search for a target is left to the game. */
   public record Others(Predicate<Entity> all) implements Predicate<Entity> {
      @Override
      public boolean test(Entity entity) {
         return number(entity) < 0 && all.test(entity);
      }
   }

   /** Where a line meets a boss. Somebody who stands between its feet cannot swing past it. */
   private static Vec3 meet(Mob boss, Vec3 from, Vec3 to, double margin, boolean within) {
      return within && boss.getBoundingBox().contains(from) ? from : clip(boss, from, to, margin);
   }

   /** Puts the bosses a line meets in front of or behind what the game found. */
   public static EntityHitResult first(Level level, Entity by, Vec3 from, Vec3 to, Predicate<Entity> wanted, double margin, double most, boolean within, EntityHitResult found) {
      double best = found == null ? most : found.getLocation().distanceToSqr(from);
      for (Mob boss : bosses(level)) {
         if (boss != by && wanted.test(boss)) {
            Vec3 at = meet(boss, from, to, margin, within);
            if (at != null && (at.distanceToSqr(from) < best || best == 0 && found == null)) {
               best = at.distanceToSqr(from);
               found = new EntityHitResult(boss, at);
            }
         }
      }
      return found;
   }

   public static Collection<EntityHitResult> all(Level level, Entity by, Vec3 from, Vec3 to, Predicate<Entity> wanted, double margin, boolean within, Collection<EntityHitResult> found) {
      List<EntityHitResult> out = new ArrayList<>(found);
      for (Mob boss : bosses(level)) {
         if (boss != by && wanted.test(boss)) {
            Vec3 at = meet(boss, from, to, margin, within);
            if (at != null) {
               out.add(new EntityHitResult(boss, at));
            }
         }
      }
      return out;
   }
}