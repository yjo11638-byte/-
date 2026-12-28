package yj.aetherfall;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the zones the giants lay down (Arts): first a red shape that fills up until the blow falls, then the blow itself,
 * made of light in the colour of the giant and of whatever it fights with: stars, columns, thorns, ice, fire, falling
 * swords. Red always means harm, green always means safety, whoever the giant is.
 */
final class ArtView {
   private static final List<Zone> zones = new ArrayList<>();
   private static final int WHITE = 0xFFFFFF, RED = 0x8A0C06, FILL = 0xE02A12, SAFE = 0x9CFFB0;

   private ArtView() {
   }

   static void mark(Arts.Mark message) {
      ClientLevel world = Minecraft.getInstance().level;
      if (world != null && zones.size() < 160) {
         zones.add(new Zone(world, message));
      }
   }

   static void change(Arts.Change message) {
      for (Zone z : zones) {
         if (z.m.id() == message.id()) {
            z.change(message);
         }
      }
   }

   static void clear() {
      zones.clear();
   }

   static boolean quiet() {
      return zones.isEmpty();
   }

   static void tick(ClientLevel world) {
      for (Iterator<Zone> it = zones.iterator(); it.hasNext();) {
         if (it.next().tick(world)) {
            it.remove();
         }
      }
   }

   static void shade(FoeView.Paint paint, double now, Vec3 camera) {
      for (Zone z : zones) {
         z.shade(paint, now - z.begin, camera);
      }
   }

   static void shine(FoeView.Paint paint, double now, Vec3 camera) {
      for (Zone z : zones) {
         z.shine(paint, now - z.begin, camera);
      }
   }

   /** A number from 0 to 1 that is always the same for the same place in the same zone. */
   private static double dice(int seed, int i) {
      int h = seed * 374761393 + i * 668265263;
      h = (h ^ h >>> 13) * 1274126177;
      return (h ^ h >>> 16 & 0x7FFFFFFF & 0xFFFF) * 0 + (h >>> 8 & 0xFFFF) / 65536.0;
   }

   private static double ease(double t) {
      t = Math.max(0, Math.min(1, t));
      return 1 - (1 - t) * (1 - t) * (1 - t);
   }

   private static final class Zone {
      final Arts.Mark m;
      final int begin = Motion.clock;
      final int color, light;
      final boolean flat;
      final int nu, nv;
      final double[] px, pz;
      final float[] py;
      double x, y, z;
      float yaw, yawBefore, pitch;
      double bx, by, bz;
      boolean locked;
      /** When it was broken off or burst; not yet: -1. */
      int cut = -1;
      boolean burst;

      Zone(ClientLevel world, Arts.Mark m) {
         this.m = m;
         color = Foes.ALL[Math.max(0, Math.min(Foes.ALL.length - 1, m.boss()))].color();
         light = FoeHud.mix(color, WHITE, 0.45);
         x = bx = m.at().x;
         y = by = m.at().y;
         z = bz = m.at().z;
         yaw = yawBefore = m.yaw();
         pitch = m.b();
         flat = m.shape() == Arts.CIRCLE || m.shape() == Arts.RING || m.shape() == Arts.CONE || m.shape() == Arts.LINE || m.shape() == Arts.POOL;
         switch (m.shape()) {
            case Arts.CIRCLE, Arts.POOL -> {
               nu = Math.max(2, (int)Math.ceil(m.a() / 1.6));
               nv = m.a() > 6 ? 48 : 32;
            }
            case Arts.RING -> {
               nu = Math.max(2, (int)Math.min(9, Math.ceil((m.b() - m.a()) / 2.2)));
               nv = 48;
            }
            case Arts.CONE -> {
               nu = Math.max(3, (int)Math.ceil(m.b() / 2));
               nv = Math.max(6, (int)(m.a() / 5));
            }
            case Arts.LINE -> {
               nu = Math.max(3, (int)Math.ceil(m.a() / 1.5));
               nv = 2;
            }
            default -> {
               nu = 1;
               nv = 1;
            }
         }
         px = new double[(nu + 1) * (nv + 1)];
         pz = new double[(nu + 1) * (nv + 1)];
         py = new float[(nu + 1) * (nv + 1)];
         lay(world);
      }

      /** Works out where the shape lies on the ground. u runs away from the giant, v across. */
      private void lay(ClientLevel world) {
         if (!flat) {
            return;
         }
         double turn = Math.toRadians(yaw), s = Math.sin(turn), c = Math.cos(turn);
         for (int i = 0; i <= nu; i++) {
            for (int k = 0; k <= nv; k++) {
               double u = i / (double)nu, v = k / (double)nv, ox, oz;
               switch (m.shape()) {
                  case Arts.LINE -> {
                     double along = u * m.a(), across = (v * 2 - 1) * m.b();
                     ox = -s * along + c * across;
                     oz = c * along + s * across;
                  }
                  case Arts.CONE -> {
                     double r = m.spin() + u * (m.b() - m.spin()), a = Math.toRadians(yaw + (v * 2 - 1) * m.a());
                     ox = -Math.sin(a) * r;
                     oz = Math.cos(a) * r;
                  }
                  default -> {
                     double from = m.shape() == Arts.RING ? m.a() : 0, to = m.shape() == Arts.RING ? m.b() : m.a();
                     double r = from + u * (to - from), a = Math.PI * 2 * v;
                     ox = Math.cos(a) * r;
                     oz = Math.sin(a) * r;
                  }
               }
               int at = i * (nv + 1) + k;
               px[at] = x + ox;
               pz[at] = z + oz;
               py[at] = (float)(Arts.floor(world, x + ox, y, z + oz) + 0.05);
            }
         }
      }

      void change(Arts.Change message) {
         if (message.what() == 0) {
            x = bx = message.at().x;
            y = by = message.at().y;
            z = bz = message.at().z;
            yaw = yawBefore = message.yaw();
            locked = true;
            ClientLevel world = Minecraft.getInstance().level;
            if (world != null) {
               lay(world);
            }
         } else if (cut < 0) {
            cut = Motion.clock;
            burst = message.what() == 2;
            if (burst) {
               x = bx = message.at().x;
               y = by = message.at().y;
               z = bz = message.at().z;
            }
         }
      }

      boolean tick(ClientLevel world) {
         int age = Motion.clock - begin;
         if (cut >= 0) {
            return Motion.clock - cut > 9;
         }
         bx = x;
         by = y;
         bz = z;
         yawBefore = yaw;
         Entity follow = m.follow() == 0 ? null : world.getEntity(m.follow());
         if (follow != null && !locked && age <= m.fuse() - Arts.LOCK) {
            double fx = follow.getX(), fz = follow.getZ();
            if (m.shape() == Arts.CIRCLE) {
               if (Math.abs(fx - x) + Math.abs(fz - z) > 0.02) {
                  x = fx;
                  z = fz;
                  y = Arts.floor(world, fx, follow.getY(), fz);
                  lay(world);
               }
            } else if (m.shape() == Arts.LINE || m.shape() == Arts.BEAM) {
               yaw = (float)Math.toDegrees(Math.atan2(x - fx, fz - z));
               lay(world);
            }
         }
         if (age > m.fuse()) {
            if (m.shape() == Arts.BEAM) {
               yaw = follow == null ? yaw + m.spin() : Arts.turn(yaw, (float)Math.toDegrees(Math.atan2(x - follow.getX(), follow.getZ() - z)), m.spin());
            } else if (m.shape() == Arts.SHOT) {
               if (follow != null) {
                  yaw = Arts.turn(yaw, (float)Math.toDegrees(Math.atan2(x - follow.getX(), follow.getZ() - z)), m.spin());
                  if (m.look() == Arts.STAR) {
                     pitch = Arts.dive(pitch, x, y, z, follow, m.spin());
                  }
               }
               double a = Math.toRadians(yaw), p = Math.toRadians(pitch);
               x -= Math.sin(a) * Math.cos(p) * m.a();
               z += Math.cos(a) * Math.cos(p) * m.a();
               y -= Math.sin(p) * m.a();
            }
         }
         return age > m.fuse() + m.last() + (flat && m.shape() != Arts.POOL ? 22 : 6);
      }

      // -- pieces to draw with --

      private void corner(FoeView.Paint paint, double u, double v, double up, int color, double alpha) {
         double fu = Math.max(0, Math.min(nu, u * nu)), fv = Math.max(0, Math.min(nv, v * nv));
         int i = Math.min(nu - 1, (int)fu), k = Math.min(nv - 1, (int)fv);
         double a = fu - i, b = fv - k;
         int p = i * (nv + 1) + k, q = p + nv + 1;
         double w0 = (1 - a) * (1 - b), w1 = (1 - a) * b, w2 = a * (1 - b), w3 = a * b;
         paint.dot(px[p] * w0 + px[p + 1] * w1 + px[q] * w2 + px[q + 1] * w3, py[p] * w0 + py[p + 1] * w1 + py[q] * w2 + py[q + 1] * w3 + up, pz[p] * w0 + pz[p + 1] * w1 + pz[q] * w2 + pz[q + 1] * w3, color, alpha);
      }

      private double[] spot(double u, double v) {
         double[] out = new double[3];
         corner((ax, ay, az, c, a) -> {
            out[0] = ax;
            out[1] = ay;
            out[2] = az;
         }, u, v, 0, 0, 0);
         return out;
      }

      /** Everything between two depths of the shape. */
      private void fill(FoeView.Paint paint, double from, double to, int color, double alphaFrom, double alphaTo) {
         int first = (int)Math.floor(from * nu + 1e-6);
         for (int i = first; i < nu && i / (double)nu < to; i++) {
            double a = Math.max(from, i / (double)nu), b = Math.min(to, (i + 1) / (double)nu);
            if (b - a < 1e-5) {
               continue;
            }
            double p = alphaFrom + (alphaTo - alphaFrom) * (a - from) / (to - from), q = alphaFrom + (alphaTo - alphaFrom) * (b - from) / (to - from);
            for (int k = 0; k < nv; k++) {
               double v = k / (double)nv, w = (k + 1) / (double)nv;
               corner(paint, a, v, 0, color, p);
               corner(paint, a, w, 0, color, p);
               corner(paint, b, w, 0, color, q);
               corner(paint, b, v, 0, color, q);
            }
         }
      }

      /** The outline, softly lit inwards. */
      private void rim(FoeView.Paint paint, int color, double alpha, double wide) {
         double deep = m.shape() == Arts.LINE ? m.a() : m.shape() == Arts.CONE ? m.b() - m.spin() : m.shape() == Arts.RING ? m.b() - m.a() : m.a();
         double w = Math.min(0.5, wide / Math.max(0.2, deep));
         fill(paint, 1 - w, 1, color, 0, alpha);
         if (m.shape() == Arts.LINE || m.shape() == Arts.CONE && m.a() < 179) {
            double side = m.shape() == Arts.LINE ? Math.min(0.5, wide / (2 * m.b())) : Math.min(0.4, wide / (Math.toRadians(m.a() * 2) * m.b() * 0.6));
            for (int i = 0; i < nu; i++) {
               double a = i / (double)nu, b = (i + 1) / (double)nu;
               corner(paint, a, 0, 0, color, alpha);
               corner(paint, b, 0, 0, color, alpha);
               corner(paint, b, side, 0, color, 0);
               corner(paint, a, side, 0, color, 0);
               corner(paint, a, 1, 0, color, alpha);
               corner(paint, b, 1, 0, color, alpha);
               corner(paint, b, 1 - side, 0, color, 0);
               corner(paint, a, 1 - side, 0, color, 0);
            }
         }
         if (m.shape() == Arts.CONE && m.spin() > 0.5) {
            fill(paint, 0, w, color, alpha, 0);
         }
      }

      // -- warning --

      void shade(FoeView.Paint paint, double age, Vec3 camera) {
         if (cut >= 0) {
            return;
         }
         int fuse = m.fuse();
         if (m.shape() == Arts.BEAM && age < fuse) {
            double in = Math.min(1, age / 5);
            strip(paint, yaw(), 0.06, RED, 0.42 * in, m.b());
            strip(paint, yaw(), 0.07, FILL, 0.4 * in, m.b() * age / fuse);
            return;
         }
         if (m.shape() == Arts.POOL && age >= fuse) {
            double left = Math.min(1, (fuse + m.last() - age) / 16), in = Math.min(1, (age - fuse) / 5);
            int deep = m.look() == Arts.FLAME ? 0x5A1204 : m.look() == Arts.MIST ? 0x123A0C : 0x4A3208;
            fill(paint, 0, 1, deep, 0.72 * left * in, 0.42 * left * in);
            return;
         }
         if (!flat) {
            return;
         }
         if (age < fuse) {
            double in = Math.min(1, age / 4), t = age / fuse;
            boolean harmless = m.shape() == Arts.LINE && m.look() == Arts.PLAIN;
            double quiet = harmless ? 0.8 : 1;
            fill(paint, 0, 1, RED, 0.22 * in * quiet, 0.34 * in * quiet);
            fill(paint, 0, t, FILL, 0.20 * quiet, 0.42 * quiet);
            return;
         }
         solid(paint, age - fuse, camera);
      }

      private float yaw() {
         return Mth.rotLerp(Motion.partial(), yawBefore, yaw);
      }

      /** A straight stripe on the ground for beams, which turn too fast to follow every bump. */
      private void strip(FoeView.Paint paint, float yaw, double up, int color, double alpha, double half) {
         double a = Math.toRadians(yaw), s = Math.sin(a), c = Math.cos(a), len = m.a();
         paint.dot(x + c * half, y + up, z + s * half, color, alpha);
         paint.dot(x - c * half, y + up, z - s * half, color, alpha);
         paint.dot(x - s * len - c * half, y + up, z + c * len - s * half, color, alpha * 0.7);
         paint.dot(x - s * len + c * half, y + up, z + c * len + s * half, color, alpha * 0.7);
      }

      void shine(FoeView.Paint paint, double age, Vec3 camera) {
         if (cut >= 0) {
            double t = (Motion.clock + Motion.partial() - cut) / 9;
            if (burst) {
               FoeView.glow(paint, x, y, z, 0.6 + 2 * t, color, 0.9 * (1 - t), camera);
               FoeView.glow(paint, x, y, z, 0.6 * (1 - t) + 0.1, WHITE, 1 - t, camera);
               rays(paint, x, y, z, 9, 1.6 * ease(t), 0.07, light, 1 - t, camera);
            } else if (flat && t < 1) {
               fill(paint, 0, 1, SAFE, 0.3 * (1 - t), 0.3 * (1 - t));
            }
            return;
         }
         switch (m.shape()) {
            case Arts.BEAM -> beam(paint, age, camera);
            case Arts.WAVE -> wave(paint, age);
            case Arts.SHOT -> shot(paint, age, camera);
            case Arts.GAZE -> eye(paint, age, camera);
            case Arts.STILL -> frost(paint, age, camera);
            default -> {
               if (age < m.fuse()) {
                  warn(paint, age, camera);
               } else if (m.shape() == Arts.POOL) {
                  simmer(paint, age - m.fuse(), camera);
               } else if (m.look() != Arts.PLAIN || m.shape() != Arts.LINE) {
                  strike(paint, age - m.fuse(), camera);
               }
            }
         }
      }

      private void warn(FoeView.Paint paint, double age, Vec3 camera) {
         int fuse = m.fuse();
         double in = Math.min(1, age / 4), t = age / fuse, beat = 0.7 + 0.3 * Math.sin(age * (0.45 + 0.5 * t));
         rim(paint, color, 0.95 * in * beat, 0.42);
         rim(paint, WHITE, 0.45 * in * beat, 0.10);
         fill(paint, Math.max(0, t - 0.10), t, 0xFFB070, 0, 0.55);
         if (m.shape() == Arts.RING && m.a() > 1) {
            double deep = m.b() - m.a();
            fill(paint, 0, Math.min(0.5, 0.3 / deep), SAFE, 0.95 * in, 0);
            if (m.b() > 20) {
               refuge(paint, age, in);
            }
         }
         double left = fuse - age;
         switch (m.look()) {
            case Arts.STAR -> {
               if (m.shape() == Arts.CIRCLE && left < 15) {
                  double h = left / 15 * 27, r = 0.35 + m.a() * 0.13;
                  double sx = x + h * 0.32, sz = z + h * 0.18, sy = y + h;
                  for (int i = 1; i < 11; i++) {
                     FoeView.glow(paint, sx + i * 0.32 * r * 1.5, sy + i * r * 1.5, sz + i * 0.18 * r * 1.5, r * (1.5 - i * 0.12), color, 0.5 * (1 - i / 11.0), camera);
                  }
                  FoeView.glow(paint, sx, sy, sz, r * 2.2, color, 0.8, camera);
                  FoeView.glow(paint, sx, sy, sz, r, WHITE, 1, camera);
               }
            }
            case Arts.BLADE -> {
               if (left < 9) {
                  blades(paint, left / 9 * 20, 1);
               }
            }
            case Arts.VOID -> {
               for (int i = 0; i < 26; i++) {
                  double q = (age * 0.035 + dice(m.id(), i)) % 1, a = i * 2.39996 + q * 3, r = reach() * (1 - q);
                  FoeView.glow(paint, x + Math.cos(a) * r, y + 0.3 + q * 1.6, z + Math.sin(a) * r, 0.16 + 0.1 * q, color, 0.8 * in * q, camera);
               }
            }
            case Arts.PILLAR, Arts.BOLT -> {
               for (int i = 0; i < 12; i++) {
                  double q = (age * 0.05 + dice(m.id(), i)) % 1;
                  double[] p = spot(dice(m.id() + 7, i), dice(m.id() + 13, i));
                  FoeView.glow(paint, p[0], p[1] + q * 2.4, p[2], 0.10, light, 0.8 * in * (1 - q), camera);
               }
            }
            case Arts.FLAME -> {
               for (int i = 0; i < 10; i++) {
                  double q = (age * 0.06 + dice(m.id(), i)) % 1;
                  double[] p = spot(dice(m.id() + 7, i), dice(m.id() + 13, i));
                  FoeView.glow(paint, p[0], p[1] + q * 1.4, p[2], 0.13 * (1 - q) + 0.03, 0xFFA030, 0.9 * in, camera);
               }
            }
            default -> {
            }
         }
      }

      private double reach() {
         return m.shape() == Arts.CIRCLE || m.shape() == Arts.LINE ? m.a() : m.b();
      }

      /** Light standing over the only safe place, so that it is seen from everywhere. */
      private void refuge(FoeView.Paint paint, double age, double in) {
         double r = m.a(), beat = 0.75 + 0.25 * Math.sin(age * 0.3);
         int n = 28;
         for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n, b = Math.PI * 2 * (i + 1) / n, h = 5 + Math.sin(i * 1.7 + age * 0.12);
            paint.dot(x + Math.cos(a) * r, y + 0.05, z + Math.sin(a) * r, SAFE, 0.5 * in * beat);
            paint.dot(x + Math.cos(b) * r, y + 0.05, z + Math.sin(b) * r, SAFE, 0.5 * in * beat);
            paint.dot(x + Math.cos(b) * r, y + h, z + Math.sin(b) * r, SAFE, 0);
            paint.dot(x + Math.cos(a) * r, y + h, z + Math.sin(a) * r, SAFE, 0);
            paint.dot(x, y + 0.07, z, SAFE, 0.10 * in);
            paint.dot(x, y + 0.07, z, SAFE, 0.10 * in);
            paint.dot(x + Math.cos(b) * r, y + 0.07, z + Math.sin(b) * r, SAFE, 0.34 * in * beat);
            paint.dot(x + Math.cos(a) * r, y + 0.07, z + Math.sin(a) * r, SAFE, 0.34 * in * beat);
         }
      }

      // -- the blow --

      /** How many places the blow springs from, depending on how much ground it covers. */
      private int many(double each, int most) {
         double room = switch (m.shape()) {
            case Arts.CIRCLE -> Math.PI * m.a() * m.a();
            case Arts.RING -> Math.PI * (m.b() * m.b() - m.a() * m.a());
            case Arts.CONE -> Math.toRadians(m.a()) * (m.b() * m.b() - m.spin() * m.spin());
            default -> m.a() * m.b() * 2;
         };
         return Math.max(3, Math.min(most, (int)(room / each)));
      }

      /** A place inside, spread evenly. */
      private double[] place(int i, int n) {
         double u = (i + 0.5) / n, v = (i * 0.61803399 + dice(m.id(), i) * 0.2) % 1;
         if (m.shape() == Arts.CIRCLE) {
            u = Math.sqrt(u) * 0.92;
         } else if (m.shape() == Arts.RING) {
            u = (Math.sqrt(m.a() * m.a() + u * (m.b() * m.b() - m.a() * m.a())) - m.a()) / (m.b() - m.a());
         } else if (m.shape() == Arts.CONE) {
            u = Math.sqrt(u);
         } else {
            v = 0.14 + v * 0.72;
         }
         double[] p = spot(u, v);
         return new double[] {p[0], p[1], p[2], u, v};
      }

      private void strike(FoeView.Paint paint, double t, Vec3 camera) {
         double fade = Math.max(0, 1 - t / 16), flash = Math.max(0, 1 - t / 5);
         fill(paint, 0, 1, color, 0.5 * fade * fade, 0.62 * fade * fade);
         if (flash > 0) {
            fill(paint, 0, 1, 0xFFF0D8, 0.5 * flash, 0.3 * flash);
         }
         rim(paint, light, fade, 0.5);
         switch (m.look()) {
            case Arts.STAR -> {
               if (m.shape() == Arts.CIRCLE) {
                  double r = m.a();
                  rays(paint, x, y + 0.3, z, 14, r * 1.5 * ease(t / 6), 0.10 + r * 0.02, light, fade, camera);
                  FoeView.glow(paint, x, y + 0.6, z, r * (0.5 + 0.6 * ease(t / 8)), color, 0.8 * fade, camera);
                  FoeView.glow(paint, x, y + 0.6, z, r * 0.4 * flash + 0.05, WHITE, flash, camera);
                  sparks(paint, t, 16, r, camera);
               } else {
                  columns(paint, t, 7, 0.35, camera);
                  sparks(paint, t, 30, 3, camera);
               }
            }
            case Arts.PILLAR -> columns(paint, t, m.shape() == Arts.LINE ? 2.4 : 6.5, m.shape() == Arts.CIRCLE ? Math.min(1.5, m.a() * 0.5) : 0.42, camera);
            case Arts.SLASH -> slash(paint, t, color, WHITE);
            case Arts.PETAL -> {
               slash(paint, t, color, 0xFFE8F4);
               petals(paint, t, camera);
            }
            case Arts.FLAME -> tongues(paint, t, 18, 1, camera);
            case Arts.VOID -> {
               double r = reach();
               for (int i = 0; i < 18; i++) {
                  double a = i * 2.39996, h = dice(m.id(), i) * 3.5 * ease(t / 9), q = r * (0.2 + 0.8 * dice(m.id() + 5, i));
                  if (m.shape() != Arts.CIRCLE) {
                     double[] p = place(i, 18);
                     FoeView.glow(paint, p[0], p[1] + h, p[2], 0.5 * fade + 0.1, color, 0.7 * fade, camera);
                  } else {
                     FoeView.glow(paint, x + Math.cos(a) * q, y + h, z + Math.sin(a) * q, 0.5 * fade + 0.1, color, 0.7 * fade, camera);
                  }
               }
               walls(paint, t, 2.6);
            }
            case Arts.BOLT -> {
               if (t < 8) {
                  int n = many(16, 12);
                  for (int i = 0; i < n; i++) {
                     double[] p = place(i, n);
                     bolt(paint, p, (int)(t / 2) * 31 + i, t < 6 ? 1 : 0.4, camera);
                  }
               }
               walls(paint, t, 1.4);
            }
            case Arts.BLADE -> {
               blades(paint, 0, Math.max(0, Math.min(1, (18 - t) / 8)));
               sparks(paint, t, 10, 2, camera);
            }
            case Arts.SPIKE, Arts.ICE -> spikes(paint, t, true);
            case Arts.QUAKE, Arts.ROCK -> {
               cracks(paint, t);
               walls(paint, t, 0.9);
            }
            default -> walls(paint, t, 1.2 + reach() * 0.12);
         }
      }

      /** Things that are bodies, not light, drawn with the darkening colours. */
      private void solid(FoeView.Paint paint, double t, Vec3 camera) {
         switch (m.look()) {
            case Arts.SPIKE, Arts.ICE -> spikes(paint, t, false);
            case Arts.QUAKE, Arts.ROCK -> {
               if (t < 20) {
                  int n = many(3.2, 22);
                  double out = Math.max(0, Math.min(1, (20 - t) / 5));
                  for (int i = 0; i < n; i++) {
                     double[] p = place(i, n);
                     double v = 0.30 + 0.24 * dice(m.id() + 3, i), h = v * t - 0.030 * t * t, s = 0.16 + 0.26 * dice(m.id() + 9, i), a = i * 2.4 + t * 0.2;
                     if (h > -0.2) {
                        rock(paint, p[0] + Math.cos(i * 2.4) * t * 0.05, p[1] + h, p[2] + Math.sin(i * 2.4) * t * 0.05, s, a, out);
                     }
                  }
               }
               if (m.look() == Arts.ROCK && m.shape() == Arts.CIRCLE && t < 12) {
                  rock(paint, x, y + 0.4 - t * 0.04, z, m.a() * 0.42, m.id(), Math.max(0, Math.min(1, (12 - t) / 5)));
               }
            }
            case Arts.VOID -> {
               double out = Math.max(0, 1 - t / 12);
               fill(paint, 0, 1, 0x05020A, 0.8 * out, 0.3 * out);
            }
            default -> {
               double out = Math.max(0, 1 - t / 20);
               fill(paint, 0, 1, 0x120A08, 0.34 * out, 0.12 * out);
            }
         }
      }

      private void rock(FoeView.Paint paint, double cx, double cy, double cz, double s, double turn, double alpha) {
         double c = Math.cos(turn) * s, d = Math.sin(turn) * s;
         double[][] q = {{c - d, d + c}, {-c - d, -d + c}, {-c + d, -d - c}, {c + d, d - c}};
         int[] tone = {0x5A5048, 0x3C342E, 0x4A4038, 0x2E2824};
         for (int i = 0; i < 4; i++) {
            double[] a = q[i], b = q[(i + 1) % 4];
            paint.dot(cx + a[0], cy - s, cz + a[1], tone[i], alpha);
            paint.dot(cx + b[0], cy - s, cz + b[1], tone[i], alpha);
            paint.dot(cx + b[0] * 0.8, cy + s, cz + b[1] * 0.8, tone[i], alpha);
            paint.dot(cx + a[0] * 0.8, cy + s, cz + a[1] * 0.8, tone[i], alpha);
         }
         for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < 4; i++) {
               double[] a = q[side > 0 ? i : 3 - i];
               double k = side > 0 ? 0.8 : 1;
               paint.dot(cx + a[0] * k, cy + side * s, cz + a[1] * k, 0x6A6058, alpha);
            }
         }
      }

      /** Thorns of bone, crystal or ice that shoot up and sink again. */
      private void spikes(FoeView.Paint paint, double t, boolean glow) {
         int n = many(m.look() == Arts.ICE ? 1.7 : 2.0, 64);
         boolean ice = m.look() == Arts.ICE;
         int dark = ice ? 0x3E78A8 : FoeHud.mix(color, 0x141018, 0.72), pale = ice ? 0xDDF6FF : FoeHud.mix(color, 0xF0E8E0, 0.55);
         for (int i = 0; i < n; i++) {
            double[] p = place(i, n);
            double wait = p[3] * 4, up = ease((t - wait) / 3.5) * Math.max(0, Math.min(1, (21 - t) / 6));
            if (up <= 0.01) {
               continue;
            }
            double high = (1.1 + 2.1 * dice(m.id() + 2, i)) * up, w = 0.16 + 0.17 * dice(m.id() + 4, i), a = i * 2.39996, lean = 0.5 * dice(m.id() + 6, i);
            double tx = p[0] + Math.cos(a) * lean * high * 0.6, tz = p[2] + Math.sin(a) * lean * high * 0.6;
            for (int k = 0; k < 4; k++) {
               double f = a + k * Math.PI / 2, g = f + Math.PI / 2;
               double ax = p[0] + Math.cos(f) * w, az = p[2] + Math.sin(f) * w, cx = p[0] + Math.cos(g) * w, cz = p[2] + Math.sin(g) * w;
               int base = glow ? color : FoeHud.mix(dark, 0, k * 0.13), tip = glow ? light : FoeHud.mix(pale, 0, k * 0.10);
               double al = glow ? 0.10 : ice ? 0.86 : 1, bl = glow ? 0.55 * up : ice ? 0.92 : 1;
               paint.dot(ax, p[1] - 0.1, az, base, al);
               paint.dot(cx, p[1] - 0.1, cz, base, al);
               paint.dot(tx, p[1] + high, tz, tip, bl);
               paint.dot(tx, p[1] + high, tz, tip, bl);
            }
         }
      }

      private void columns(FoeView.Paint paint, double t, double each, double wide, Vec3 camera) {
         int n = m.shape() == Arts.CIRCLE ? 1 : many(each, 26);
         for (int i = 0; i < n; i++) {
            double[] p = n == 1 ? new double[] {x, y, z, 0, 0} : place(i, n);
            double wait = p[3] * 5, q = (t - wait) / 13;
            if (q <= 0 || q >= 1) {
               continue;
            }
            double a = (1 - q) * (1 - q), w = wide * (0.5 + 0.8 * ease(q * 2)), h = 13 * ease(q * 3 + 0.1);
            beam(paint, p[0], p[1], p[2], h, w, color, 0.7 * a, camera);
            beam(paint, p[0], p[1], p[2], h, w * 0.4, WHITE, 0.9 * a, camera);
            FoeView.glow(paint, p[0], p[1] + 0.3, p[2], w * 2.2, light, 0.7 * a, camera);
         }
      }

      /** An upright shaft of light turned towards the viewer. */
      private static void beam(FoeView.Paint paint, double x, double y, double z, double high, double wide, int color, double alpha, Vec3 camera) {
         double dx = camera.x - x, dz = camera.z - z, d = Math.max(0.01, Math.sqrt(dx * dx + dz * dz)), sx = -dz / d * wide, sz = dx / d * wide;
         for (int side = -1; side <= 1; side += 2) {
            paint.dot(x, y, z, color, alpha);
            paint.dot(x + sx * side, y, z + sz * side, color, 0);
            paint.dot(x + sx * side, y + high, z + sz * side, color, 0);
            paint.dot(x, y + high, z, color, 0);
         }
      }

      private void walls(FoeView.Paint paint, double t, double high) {
         double fade = Math.max(0, 1 - t / 14), h = high * ease(t / 5);
         fade *= fade;
         for (int k = 0; k < nv; k++) {
            double v = k / (double)nv, w = (k + 1) / (double)nv, a = h * (0.7 + 0.3 * Math.sin(k * 2.7)), b = h * (0.7 + 0.3 * Math.sin(k * 2.7 + 2.7));
            corner(paint, 1, v, 0, color, 0.8 * fade);
            corner(paint, 1, w, 0, color, 0.8 * fade);
            corner(paint, 1, w, b, color, 0);
            corner(paint, 1, v, a, color, 0);
         }
         if (m.shape() == Arts.LINE) {
            for (int side = 0; side < 2; side++) {
               for (int i = 0; i < nu; i++) {
                  double u = i / (double)nu, w = (i + 1) / (double)nu;
                  corner(paint, u, side, 0, color, 0.8 * fade);
                  corner(paint, w, side, 0, color, 0.8 * fade);
                  corner(paint, w, side, h * (0.6 + 0.4 * Math.sin(i * 3.1 + 3.1)), color, 0);
                  corner(paint, u, side, h * (0.6 + 0.4 * Math.sin(i * 3.1)), color, 0);
               }
            }
         }
      }

      /** Glowing cracks running outwards. */
      private void cracks(FoeView.Paint paint, double t) {
         double fade = Math.max(0, 1 - t / 20), grow = ease(t / 4);
         int n = m.shape() == Arts.LINE ? 2 : Math.max(5, (int)(nv * (m.shape() == Arts.CONE ? 0.5 : 0.28)));
         int steps = 7;
         for (int i = 0; i < n; i++) {
            double v = m.shape() == Arts.LINE ? 0.3 + i * 0.4 : (i + 0.5) / n, last = v;
            for (int k = 0; k < steps; k++) {
               double u0 = k / (double)steps * grow, u1 = (k + 1) / (double)steps * grow, next = v + (dice(m.id() + i * 17, k) - 0.5) * (m.shape() == Arts.LINE ? 0.5 : 0.8 / n);
               double w = 0.006 + 0.020 * (1 - u1) * (m.shape() == Arts.LINE ? 3 : 1);
               next = Math.max(0.02, Math.min(0.98, next));
               corner(paint, u0, last - w, 0.02, light, fade);
               corner(paint, u0, last + w, 0.02, light, fade);
               corner(paint, u1, next + w, 0.02, color, fade * 0.8);
               corner(paint, u1, next - w, 0.02, color, fade * 0.8);
               last = next;
            }
         }
      }

      /** One great sweep of a blade through the shape. */
      private void slash(FoeView.Paint paint, double t, int edge, int core) {
         double fade = Math.max(0, 1 - t / 11), run = ease(t / 4);
         if (m.shape() == Arts.LINE) {
            double h = 3.4 * fade + 0.2;
            for (int i = 0; i < nu; i++) {
               double u = i / (double)nu, w = (i + 1) / (double)nu;
               if (u > run) {
                  break;
               }
               double thin = Math.sin(Math.PI * Math.min(1, u * 0.9 + 0.08)), thin2 = Math.sin(Math.PI * Math.min(1, w * 0.9 + 0.08));
               for (int side = -1; side <= 1; side += 2) {
                  corner(paint, u, 0.5, 1.1, core, fade);
                  corner(paint, w, 0.5, 1.1, core, fade);
                  corner(paint, w, 0.5, 1.1 + side * h * 0.5 * thin2, edge, 0);
                  corner(paint, u, 0.5, 1.1 + side * h * 0.5 * thin, edge, 0);
               }
               corner(paint, u, 0.5, 0.02, core, fade);
               corner(paint, w, 0.5, 0.02, core, fade);
               corner(paint, w, 0.95, 0.02, edge, 0);
               corner(paint, u, 0.95, 0.02, edge, 0);
               corner(paint, u, 0.5, 0.02, core, fade);
               corner(paint, w, 0.5, 0.02, core, fade);
               corner(paint, w, 0.05, 0.02, edge, 0);
               corner(paint, u, 0.05, 0.02, edge, 0);
            }
            return;
         }
         if (m.shape() == Arts.CIRCLE || m.shape() == Arts.RING) {
            walls(paint, t, 2);
            return;
         }
         int n = nv * 2;
         for (int layer = 0; layer < 2; layer++) {
            double up = 0.9 + layer * 0.5, in = 0.50 + layer * 0.16;
            for (int k = 0; k < n; k++) {
               double v = k / (double)n, w = (k + 1) / (double)n;
               if (v > run) {
                  break;
               }
               double tail = Math.max(0, 1 - (run - v) * 1.1) * fade, tail2 = Math.max(0, 1 - (run - w) * 1.1) * fade;
               double c = Math.sin(Math.PI * v), d = Math.sin(Math.PI * w);
               corner(paint, 1 - (1 - in) * c, v, up, edge, 0);
               corner(paint, 1 - (1 - in) * d, w, up, edge, 0);
               corner(paint, 0.98, w, up, edge, 0.85 * tail2);
               corner(paint, 0.98, v, up, edge, 0.85 * tail);
               corner(paint, 1 - 0.10 * c, v, up, core, 0);
               corner(paint, 1 - 0.10 * d, w, up, core, 0);
               corner(paint, 1, w, up, core, tail2);
               corner(paint, 1, v, up, core, tail);
            }
         }
      }

      private void petals(FoeView.Paint paint, double t, Vec3 camera) {
         int n = many(1.6, 46);
         double fade = Math.max(0, 1 - t / 21);
         for (int i = 0; i < n; i++) {
            double[] p = place(i, n);
            double a = i * 2.4 + t * 0.16, r = t * 0.06, h = 0.4 + dice(m.id(), i) * 1.6 + ease(t / 10) * 1.2 - t * 0.02, s = 0.11;
            double cx = p[0] + Math.cos(a) * r, cy = p[1] + h, cz = p[2] + Math.sin(a) * r, q = Math.sin(t * 0.5 + i);
            paint.dot(cx - Math.cos(a) * s, cy, cz - Math.sin(a) * s, 0xFFC0DC, 0.9 * fade);
            paint.dot(cx - Math.sin(a) * s * 0.6, cy + s * q, cz + Math.cos(a) * s * 0.6, 0xFFE4F0, 0.9 * fade);
            paint.dot(cx + Math.cos(a) * s, cy, cz + Math.sin(a) * s, 0xFFA8CC, 0.9 * fade);
            paint.dot(cx + Math.sin(a) * s * 0.6, cy - s * q, cz - Math.cos(a) * s * 0.6, 0xFFE4F0, 0.9 * fade);
         }
      }

      private void tongues(FoeView.Paint paint, double t, double life, double strong, Vec3 camera) {
         int n = many(1.5, 56);
         for (int i = 0; i < n; i++) {
            double[] p = place(i, n);
            double q = (t - p[3] * 4) / life;
            if (q <= 0 || q >= 1) {
               continue;
            }
            flame(paint, p[0], p[1], p[2], (1.1 + 2.2 * dice(m.id() + 2, i)) * Math.sin(Math.PI * Math.min(1, q * 1.25 + 0.05)) * strong, 0.32 + 0.24 * dice(m.id() + 3, i), t * 0.5 + i, 1 - q, camera);
         }
      }

      private void flame(FoeView.Paint paint, double fx, double fy, double fz, double high, double wide, double beat, double alpha, Vec3 camera) {
         if (high < 0.05) {
            return;
         }
         double dx = camera.x - fx, dz = camera.z - fz, d = Math.max(0.01, Math.sqrt(dx * dx + dz * dz)), sx = -dz / d, sz = dx / d;
         double bend = Math.sin(beat) * 0.22 * high * 0.4;
         int hot = 0xFFE08A, mid = FoeHud.mix(color, 0xFF7A18, 0.6);
         for (int layer = 0; layer < 2; layer++) {
            double w = wide * (layer == 0 ? 1 : 0.5), h = high * (layer == 0 ? 1 : 0.62);
            int low = layer == 0 ? mid : hot;
            double a = alpha * (layer == 0 ? 0.55 : 0.85);
            paint.dot(fx - sx * w, fy, fz - sz * w, low, a * 0.4);
            paint.dot(fx + sx * w, fy, fz + sz * w, low, a * 0.4);
            paint.dot(fx + sx * (w * 0.8 + bend * 0.4), fy + h * 0.42, fz + sz * (w * 0.8 + bend * 0.4), low, a);
            paint.dot(fx - sx * (w * 0.8 - bend * 0.4), fy + h * 0.42, fz - sz * (w * 0.8 - bend * 0.4), low, a);
            paint.dot(fx - sx * (w * 0.8 - bend * 0.4), fy + h * 0.42, fz - sz * (w * 0.8 - bend * 0.4), low, a);
            paint.dot(fx + sx * (w * 0.8 + bend * 0.4), fy + h * 0.42, fz + sz * (w * 0.8 + bend * 0.4), low, a);
            paint.dot(fx + sx * bend, fy + h, fz + sz * bend, color, 0);
            paint.dot(fx + sx * bend, fy + h, fz + sz * bend, color, 0);
         }
      }

      private void bolt(FoeView.Paint paint, double[] p, int seed, double alpha, Vec3 camera) {
         double bx = p[0], bz = p[2], by = p[1];
         double dx = camera.x - bx, dz = camera.z - bz, d = Math.max(0.01, Math.sqrt(dx * dx + dz * dz)), sx = -dz / d, sz = dx / d;
         for (int i = 0; i < 9; i++) {
            double nx = p[0] + (dice(seed, i) - 0.5) * (i + 1) * 0.55, nz = p[2] + (dice(seed + 5, i) - 0.5) * (i + 1) * 0.55, ny = by + 2;
            for (int layer = 0; layer < 2; layer++) {
               double w = layer == 0 ? 0.26 : 0.07;
               int c = layer == 0 ? color : WHITE;
               for (int side = -1; side <= 1; side += 2) {
                  paint.dot(bx, by, bz, c, alpha * (layer == 0 ? 0.6 : 1));
                  paint.dot(bx + sx * w * side, by, bz + sz * w * side, c, 0);
                  paint.dot(nx + sx * w * side, ny, nz + sz * w * side, c, 0);
                  paint.dot(nx, ny, nz, c, alpha * (layer == 0 ? 0.6 : 1));
               }
            }
            bx = nx;
            by = ny;
            bz = nz;
         }
         FoeView.glow(paint, p[0], p[1] + 0.3, p[2], 1.1, light, alpha, camera);
      }

      /** Swords of light that fall point first and stay for a moment. */
      private void blades(FoeView.Paint paint, double up, double alpha) {
         if (alpha <= 0) {
            return;
         }
         int n = m.shape() == Arts.CIRCLE ? m.a() > 6 ? 16 : m.a() > 3 ? 3 : 1 : many(7, 30);
         for (int i = 0; i < n; i++) {
            double[] p = n == 1 ? new double[] {x, y, z} : place(i, n);
            double a = i * 1.1 + m.id(), s = 0.9 + 0.35 * dice(m.id(), i), base = p[1] + up;
            for (int turn = 0; turn < 2; turn++) {
               double c = Math.cos(a + turn * Math.PI / 2) * 0.20 * s, d = Math.sin(a + turn * Math.PI / 2) * 0.20 * s;
               // blade
               paint.dot(p[0], base - 0.2, p[2], WHITE, alpha);
               paint.dot(p[0] + c, base + 0.5 * s, p[2] + d, color, 0.55 * alpha);
               paint.dot(p[0] + c, base + 3 * s, p[2] + d, color, 0.55 * alpha);
               paint.dot(p[0], base + 3 * s, p[2], WHITE, alpha);
               paint.dot(p[0], base - 0.2, p[2], WHITE, alpha);
               paint.dot(p[0] - c, base + 0.5 * s, p[2] - d, color, 0.55 * alpha);
               paint.dot(p[0] - c, base + 3 * s, p[2] - d, color, 0.55 * alpha);
               paint.dot(p[0], base + 3 * s, p[2], WHITE, alpha);
               // guard and grip
               double g = turn == 0 ? 3.2 : 0.6;
               paint.dot(p[0] - c * g, base + 3 * s, p[2] - d * g, light, alpha);
               paint.dot(p[0] + c * g, base + 3 * s, p[2] + d * g, light, alpha);
               paint.dot(p[0] + c * g, base + 3.16 * s, p[2] + d * g, light, alpha);
               paint.dot(p[0] - c * g, base + 3.16 * s, p[2] - d * g, light, alpha);
               paint.dot(p[0] - c * 0.3, base + 3.16 * s, p[2] - d * 0.3, color, alpha);
               paint.dot(p[0] + c * 0.3, base + 3.16 * s, p[2] + d * 0.3, color, alpha);
               paint.dot(p[0] + c * 0.3, base + 3.9 * s, p[2] + d * 0.3, light, alpha);
               paint.dot(p[0] - c * 0.3, base + 3.9 * s, p[2] - d * 0.3, light, alpha);
            }
         }
      }

      private void sparks(FoeView.Paint paint, double t, int n, double wide, Vec3 camera) {
         double fade = Math.max(0, 1 - t / 20);
         for (int i = 0; i < n; i++) {
            double[] p = m.shape() == Arts.CIRCLE ? new double[] {x, y, z} : place(i, n);
            double a = i * 2.39996, v = 0.10 + 0.14 * dice(m.id(), i), h = (0.20 + 0.18 * dice(m.id() + 1, i)) * t - 0.014 * t * t;
            if (h > -0.1) {
               FoeView.glow(paint, p[0] + Math.cos(a) * v * t * wide * 0.4, p[1] + 0.2 + h, p[2] + Math.sin(a) * v * t * wide * 0.4, 0.13, light, fade, camera);
            }
         }
      }

      /** Thin spears of light in every direction. */
      private static void rays(FoeView.Paint paint, double x, double y, double z, int n, double far, double wide, int color, double alpha, Vec3 camera) {
         for (int i = 0; i < n; i++) {
            double h = 1 - (i + 0.5) / n, q = Math.sqrt(1 - h * h), a = i * 2.39996, l = far * (0.6 + 0.4 * Math.sin(i * 5.3));
            double dx = Math.cos(a) * q, dy = h, dz = Math.sin(a) * q;
            Vec3 side = new Vec3(dx, dy, dz).cross(new Vec3(camera.x - x, camera.y - y, camera.z - z)).normalize().scale(wide);
            paint.dot(x - side.x, y - side.y, z - side.z, color, alpha);
            paint.dot(x + side.x, y + side.y, z + side.z, color, alpha);
            paint.dot(x + dx * l, y + dy * l, z + dz * l, color, 0);
            paint.dot(x + dx * l, y + dy * l, z + dz * l, color, 0);
         }
      }

      // -- zones that live on --

      private void beam(FoeView.Paint paint, double age, Vec3 camera) {
         int fuse = m.fuse();
         double a = Math.toRadians(yaw()), s = -Math.sin(a), c = Math.cos(a), len = m.a();
         if (age < fuse) {
            double in = Math.min(1, age / 5), t = age / fuse;
            shaft(paint, s, c, len, 0.10 + 0.16 * t, color, 0.55 * in, camera);
            // the way it is going to turn
            if (m.follow() == 0 && m.spin() != 0) {
               for (int k = 0; k < 7; k++) {
                  double b = Math.toRadians(yaw() + m.spin() * (k + 1) * 3.4 * ((age * 0.05) % 1 + 0.4)), r = Math.min(len, 7);
                  FoeView.glow(paint, x - Math.sin(b) * r, y + 0.25, z + Math.cos(b) * r, 0.30 - k * 0.03, 0xFFB070, 0.8 * in * (1 - k / 7.0), camera);
               }
            }
            return;
         }
         double t = age - fuse, on = Math.min(1, t / 3) * Math.min(1, Math.max(0, (m.last() + 4 - t) / 5));
         double beat = 1 + 0.10 * Math.sin(age * 1.9);
         shaft(paint, s, c, len, m.b() * 1.7 * beat, color, 0.55 * on, camera);
         shaft(paint, s, c, len, m.b() * 0.9 * beat, light, 0.75 * on, camera);
         shaft(paint, s, c, len, m.b() * 0.36, WHITE, on, camera);
         strip(paint, yaw(), 0.08, color, 0.42 * on, m.b());
         FoeView.glow(paint, x, y + 1.2, z, m.b() * 2.4, light, 0.9 * on, camera);
         for (int i = 0; i < 16; i++) {
            double q = (dice(m.id(), i) + age * 0.05) % 1, side = (dice(m.id() + 3, i) - 0.5) * m.b() * 2.4, h = 0.1 + (age * 0.09 + i * 0.37) % 1 * 2;
            FoeView.glow(paint, x + s * q * len + c * side, y + h, z + c * q * len - s * side, 0.13, light, 0.8 * on, camera);
         }
      }

      /** A lying shaft of light, seen from any side. */
      private void shaft(FoeView.Paint paint, double s, double c, double len, double wide, int color, double alpha, Vec3 camera) {
         double h = y + 1.2;
         Vec3 way = new Vec3(s, 0, c), to = new Vec3(camera.x - x - s * len * 0.5, camera.y - h, camera.z - z - c * len * 0.5);
         Vec3 side = way.cross(to).normalize().scale(wide);
         for (int k = -1; k <= 1; k += 2) {
            paint.dot(x, h, z, color, alpha);
            paint.dot(x + side.x * k, h + side.y * k, z + side.z * k, color, 0);
            paint.dot(x + s * len + side.x * k, h + side.y * k, z + c * len + side.z * k, color, 0);
            paint.dot(x + s * len, h, z + c * len, color, alpha * 0.8);
         }
      }

      private void wave(FoeView.Paint paint, double age) {
         int fuse = m.fuse(), n = 64;
         if (age < fuse) {
            double in = Math.min(1, age / 5), t = age / fuse, r = 0.8 + 1.6 * (1 - t);
            hoop(paint, r, 0.5, 0.9, color, 0.8 * in, n);
            hoop(paint, Math.min(m.b(), 3 + (age * 0.22) % 4), 0.14, 0.35, 0xFFB070, 0.5 * in, n);
            return;
         }
         double t = age - fuse, r = 0.5 + t * m.spin(), out = Math.min(1, Math.max(0, (m.b() - r) / 3 + 0.25));
         hoop(paint, r, 1.0, 1.25, color, 0.95 * out, n);
         hoop(paint, r, 0.3, 0.75, WHITE, 0.95 * out, n);
         if (r > 1.6) {
            hoop(paint, r - 0.9, 0.9, 0.5, color, 0.35 * out, n);
         }
      }

      /** A ring of light with a wall on it. */
      private void hoop(FoeView.Paint paint, double r, double thick, double high, int color, double alpha, int n) {
         for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n, b = Math.PI * 2 * (i + 1) / n, ca = Math.cos(a), sa = Math.sin(a), cb = Math.cos(b), sb = Math.sin(b);
            double h = high * (0.8 + 0.2 * Math.sin(i * 1.9)), g = high * (0.8 + 0.2 * Math.sin((i + 1) % n * 1.9)), in = Math.max(0, r - thick);
            paint.dot(x + ca * r, y + 0.06, z + sa * r, color, alpha);
            paint.dot(x + cb * r, y + 0.06, z + sb * r, color, alpha);
            paint.dot(x + cb * (r - 0.12), y + g, z + sb * (r - 0.12), color, 0);
            paint.dot(x + ca * (r - 0.12), y + h, z + sa * (r - 0.12), color, 0);
            paint.dot(x + ca * r, y + 0.07, z + sa * r, color, alpha * 0.8);
            paint.dot(x + cb * r, y + 0.07, z + sb * r, color, alpha * 0.8);
            paint.dot(x + cb * in, y + 0.07, z + sb * in, color, 0);
            paint.dot(x + ca * in, y + 0.07, z + sa * in, color, 0);
         }
      }

      private void simmer(FoeView.Paint paint, double t, Vec3 camera) {
         double left = Math.min(1, (m.last() - t) / 16), in = Math.min(1, t / 5) * Math.max(0, left);
         double beat = 0.7 + 0.3 * Math.sin(t * 0.2 + m.id());
         rim(paint, color, 0.75 * in * beat, 0.5);
         fill(paint, 0, 1, color, 0.10 * in, 0.20 * in * beat);
         int n = many(2.6, 16);
         for (int i = 0; i < n; i++) {
            double[] p = place(i, n);
            double q = (t * 0.045 + dice(m.id(), i)) % 1;
            if (m.look() == Arts.FLAME) {
               flame(paint, p[0], p[1], p[2], (0.7 + 0.8 * dice(m.id() + 2, i)) * (0.6 + 0.4 * Math.sin(t * 0.4 + i * 2)) * in, 0.28, t * 0.4 + i, 0.9 * in, camera);
            } else if (m.look() == Arts.MIST) {
               FoeView.glow(paint, p[0], p[1] + 0.3 + q * 1.3, p[2], 0.5 + 0.7 * q, 0x5AD03A, 0.22 * in * Math.sin(Math.PI * q), camera);
            } else {
               double a = t * 0.10 + i * 2.4, r = m.a() * (1 - q);
               FoeView.glow(paint, x + Math.cos(a + q * 4) * r, y + 0.12, z + Math.sin(a + q * 4) * r, 0.16, light, 0.6 * in, camera);
            }
         }
      }

      private void shot(FoeView.Paint paint, double age, Vec3 camera) {
         double f = Motion.partial(), cx = bx + (x - bx) * f, cy = by + (y - by) * f, cz = bz + (z - bz) * f;
         if (age < m.fuse()) {
            double t = age / m.fuse();
            FoeView.glow(paint, cx, cy, cz, 0.2 + 0.4 * t, color, 0.7 * t, camera);
            FoeView.glow(paint, cx, cy, cz, 0.16 * t, WHITE, t, camera);
            return;
         }
         double a = Math.toRadians(yaw), sx = -Math.sin(a) * m.a(), sz = Math.cos(a) * m.a();
         for (int i = 1; i < 8; i++) {
            if (age - m.fuse() > i * 0.7) {
               FoeView.glow(paint, cx - sx * i * 0.7, cy, cz - sz * i * 0.7, 0.44 - i * 0.045, color, 0.4 * (1 - i / 8.0), camera);
            }
         }
         FoeView.glow(paint, cx, cy, cz, 0.85 + 0.08 * Math.sin(age * 1.3), color, 0.6, camera);
         FoeView.glow(paint, cx, cy, cz, 0.42, color, 1, camera);
         FoeView.glow(paint, cx, cy, cz, 0.24, WHITE, 1, camera);
      }

      /** The eye that must not be looked at: it opens above the giant and flares. */
      private void eye(FoeView.Paint paint, double age, Vec3 camera) {
         double t = Math.min(1, age / m.fuse()), after = age - m.fuse(), h = y + 7.5;
         double dx = camera.x - x, dz = camera.z - z, d = Math.max(0.01, Math.sqrt(dx * dx + dz * dz)), sx = -dz / d, sz = dx / d;
         double open = after < 0 ? 0.12 + 0.88 * t * t : 1, alpha = after < 0 ? 0.4 + 0.6 * t : Math.max(0, 1 - after / 6), big = 2.6 + (after > 0 ? after * 0.9 : 0);
         int n = 24;
         for (int layer = 0; layer < 2; layer++) {
            for (int i = 0; i < n; i++) {
               double u = i / (double)n * 2 - 1, v = (i + 1) / (double)n * 2 - 1;
               double p = (1 - u * u) * open * big * 0.5, q = (1 - v * v) * open * big * 0.5;
               for (int side = -1; side <= 1; side += 2) {
                  double w = layer == 0 ? 0.55 : 0.10;
                  int c = layer == 0 ? color : WHITE;
                  paint.dot(x + sx * u * big, h + side * p, z + sz * u * big, c, alpha);
                  paint.dot(x + sx * v * big, h + side * q, z + sz * v * big, c, alpha);
                  paint.dot(x + sx * v * big, h + side * (q + w), z + sz * v * big, c, 0);
                  paint.dot(x + sx * u * big, h + side * (p + w), z + sz * u * big, c, 0);
               }
            }
         }
         FoeView.glow(paint, x, h, z, big * 0.55 * open, color, alpha, camera);
         FoeView.glow(paint, x, h, z, big * 0.24 * open, 0xFFFFFF, alpha, camera);
         if (after > 0) {
            rays(paint, x, h, z, 20, 9, 0.25, light, alpha, camera);
         }
      }

      /** Frost creeping over everything while nobody may stand still. */
      private void frost(FoeView.Paint paint, double age, Vec3 camera) {
         double t = age - m.fuse(), in = Math.min(1, age / 20), r = t < 0 ? 3 + 9 * age / m.fuse() : 14;
         double beat = t < 0 ? 0 : Math.max(0, 1 - (t % 14) / 5);
         double out = Math.min(1, Math.max(0, (m.last() + 6 - t) / 10));
         hoop(paint, r, 1.6, 0.8, 0xBEEBFF, 0.5 * in * out, 56);
         for (int i = 0; i < 60; i++) {
            double a = i * 2.39996, q = Math.sqrt((i + 0.5) / 60) * r, h = (age * 0.03 + dice(m.id(), i)) % 1;
            double cx = x + Math.cos(a) * q, cz = z + Math.sin(a) * q;
            FoeView.glow(paint, cx, y + h * 3, cz, 0.10 + 0.12 * beat, 0xE8FAFF, (0.5 + 0.5 * beat) * in * out * Math.sin(Math.PI * h), camera);
         }
         if (beat > 0) {
            hoop(paint, 14 * (1 - beat), 2.4, 1.6, 0xFFFFFF, 0.7 * beat * out, 56);
         }
      }
   }
}
