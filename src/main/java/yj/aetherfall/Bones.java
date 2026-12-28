package yj.aetherfall;

import java.io.DataInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/** Skeletons made in Blender (art/) and the moves recorded for them. What is drawn and what can be hit are posed by the same lines. */
final class Bones {
   private Bones() {
   }
   private static String word(DataInputStream in) throws IOException {
      byte[] text = new byte[in.readUnsignedByte()];
      in.readFully(text);
      return new String(text, java.nio.charset.StandardCharsets.US_ASCII);
   }

   /** What both kinds of file begin with: the bones, and for a boss also its weapon and size. */
   static final class Head {
      final boolean giant;
      final String[] bones;
      final int[] parent;
      final float[] rest;
      final float[] more = new float[9];
      int blade = -1;

      Head(DataInputStream in) throws IOException {
         int kind = in.readInt();
         if (kind != 0x41464D31 && kind != 0x41464D33) {
            throw new IOException("not a model");
         }
         giant = kind == 0x41464D33;
         int count = in.readUnsignedShort();
         bones = new String[count];
         parent = new int[count];
         rest = new float[count * 3];
         for (int i = 0; i < count; i++) {
            bones[i] = word(in);
            parent[i] = in.readShort();
            for (int k = 0; k < 3; k++) {
               rest[i * 3 + k] = in.readFloat();
            }
         }
         if (giant) {
            blade = in.readShort();
            for (int i = 0; i < more.length; i++) {
               more[i] = in.readFloat();
            }
         }
      }
   }

   /** World matrix (3 rows of 4) of every bone, already taking a corner from its rest place. */
   static void solve(int[] parent, float[] rest, float[] turn, float[] shift, float[] out) {
      for (int i = 0; i < parent.length; i++) {
         float x = turn[i * 4], y = turn[i * 4 + 1], z = turn[i * 4 + 2], w = turn[i * 4 + 3];
         float r00 = 1 - 2 * (y * y + z * z), r01 = 2 * (x * y - z * w), r02 = 2 * (x * z + y * w);
         float r10 = 2 * (x * y + z * w), r11 = 1 - 2 * (x * x + z * z), r12 = 2 * (y * z - x * w);
         float r20 = 2 * (x * z - y * w), r21 = 2 * (y * z + x * w), r22 = 1 - 2 * (x * x + y * y);
         float px = rest[i * 3], py = rest[i * 3 + 1], pz = rest[i * 3 + 2];
         // turn around the joint, then follow the parent
         float tx = px + shift[i * 3] - (r00 * px + r01 * py + r02 * pz);
         float ty = py + shift[i * 3 + 1] - (r10 * px + r11 * py + r12 * pz);
         float tz = pz + shift[i * 3 + 2] - (r20 * px + r21 * py + r22 * pz);
         int o = i * 12;
         int p = parent[i];
         if (p < 0) {
            out[o] = r00; out[o + 1] = r01; out[o + 2] = r02; out[o + 3] = tx;
            out[o + 4] = r10; out[o + 5] = r11; out[o + 6] = r12; out[o + 7] = ty;
            out[o + 8] = r20; out[o + 9] = r21; out[o + 10] = r22; out[o + 11] = tz;
         } else {
            p *= 12;
            for (int row = 0; row < 3; row++) {
               float a = out[p + row * 4], b = out[p + row * 4 + 1], c = out[p + row * 4 + 2], d = out[p + row * 4 + 3];
               out[o + row * 4] = a * r00 + b * r10 + c * r20;
               out[o + row * 4 + 1] = a * r01 + b * r11 + c * r21;
               out[o + row * 4 + 2] = a * r02 + b * r12 + c * r22;
               out[o + row * 4 + 3] = a * tx + b * ty + c * tz + d;
            }
         }
      }
   }

   /** One recorded move, twenty poses a second. */
   record Clip(boolean loop, int impact, int length, Map<String, float[]> turns, Map<String, float[]> shifts) {
      static Map<String, Clip> read(DataInputStream in) throws IOException {
         if (in.readInt() != 0x41464131) {
            throw new IOException("not a set of moves");
         }
         Map<String, Clip> out = new HashMap<>();
         for (int n = in.readUnsignedByte(); n > 0; n--) {
            String name = word(in);
            boolean loop = in.readBoolean();
            int impact = in.readUnsignedShort();
            int length = in.readUnsignedShort();
            int turning = in.readUnsignedByte();
            int moving = in.readUnsignedByte();
            Map<String, float[]> turns = new HashMap<>();
            Map<String, float[]> shifts = new HashMap<>();
            for (int i = 0; i < turning; i++) {
               String bone = word(in);
               float[] keys = new float[(length + 1) * 4];
               for (int k = 0; k < keys.length; k++) {
                  keys[k] = in.readShort() / 32767.0F;
               }
               turns.put(bone, keys);
            }
            for (int i = 0; i < moving; i++) {
               String bone = word(in);
               float[] keys = new float[(length + 1) * 3];
               for (int k = 0; k < keys.length; k++) {
                  keys[k] = in.readShort() / 4096.0F;
               }
               shifts.put(bone, keys);
            }
            out.put(name, new Clip(loop, impact, length, turns, shifts));
         }
         return out;
      }

      /** Adds the pose of a giant whose weapon, or whose antlers, will not come out of the ground. */
      static void freeze(Map<String, Clip> all, String model) {
         boolean beast = model.equals("stag_lord");
         Clip from = all.get(beast ? "stun" : "slam");
         if (from != null) {
            int at = Math.min(from.length, beast ? 20 : 29);
            all.put("stuck", new Clip(true, 0, 1, hold(from.turns, at, 4), hold(from.shifts, at, 3)));
         }
      }

      private static Map<String, float[]> hold(Map<String, float[]> all, int at, int wide) {
         Map<String, float[]> out = new HashMap<>();
         all.forEach((bone, keys) -> {
            float[] two = new float[wide * 2];
            System.arraycopy(keys, at * wide, two, 0, wide);
            System.arraycopy(keys, at * wide, two, wide, wide);
            out.put(bone, two);
         });
         return out;
      }

      /** Writes the pose at a time; bones the move does not mention go to rest. */
      void sample(String[] bones, double time, float[] turn, float[] shift) {
         double t = loop ? (time % length + length) % length : Math.max(0, Math.min(length, time));
         int i = (int)Math.min(t, length - 1);
         float f = (float)(t - i);
         for (int b = 0; b < bones.length; b++) {
            float[] keys = turns.get(bones[b]);
            if (keys == null) {
               turn[b * 4] = turn[b * 4 + 1] = turn[b * 4 + 2] = 0;
               turn[b * 4 + 3] = 1;
            } else {
               mix(keys, i * 4, keys, i * 4 + 4, f, turn, b * 4);
            }
            keys = shifts.get(bones[b]);
            for (int k = 0; k < 3; k++) {
               shift[b * 3 + k] = keys == null ? 0 : keys[i * 3 + k] + (keys[i * 3 + 3 + k] - keys[i * 3 + k]) * f;
            }
         }
      }
   }

   /** Blend of two rotations along the shorter way. */
   static void mix(float[] a, int i, float[] b, int j, float f, float[] out, int o) {
      float dot = a[i] * b[j] + a[i + 1] * b[j + 1] + a[i + 2] * b[j + 2] + a[i + 3] * b[j + 3];
      float s = dot < 0 ? -f : f, r = 1 - f;
      float x = a[i] * r + b[j] * s, y = a[i + 1] * r + b[j + 1] * s, z = a[i + 2] * r + b[j + 2] * s, w = a[i + 3] * r + b[j + 3] * s;
      float n = 1 / Math.max(1.0E-6F, (float)Math.sqrt(x * x + y * y + z * z + w * w));
      out[o] = x * n;
      out[o + 1] = y * n;
      out[o + 2] = z * n;
      out[o + 3] = w * n;
   }

   /** turn = turn * (rotation around one axis: 0 x, 1 y, 2 z); before = applied outside instead. */
   static void twist(float[] turn, int bone, int axis, float angle, boolean before) {
      if (bone < 0 || angle == 0) {
         return;
      }
      float s = (float)Math.sin(angle * 0.5F), c = (float)Math.cos(angle * 0.5F);
      float bx = axis == 0 ? s : 0, by = axis == 1 ? s : 0, bz = axis == 2 ? s : 0;
      int i = bone * 4;
      float ax = turn[i], ay = turn[i + 1], az = turn[i + 2], aw = turn[i + 3];
      if (before) {
         float x = ax, y = ay, z = az, w = aw;
         ax = bx; ay = by; az = bz; aw = c;
         bx = x; by = y; bz = z; c = w;
      }
      turn[i] = aw * bx + ax * c + ay * bz - az * by;
      turn[i + 1] = aw * by - ax * bz + ay * c + az * bx;
      turn[i + 2] = aw * bz + ax * by - ay * bx + az * c;
      turn[i + 3] = aw * c - ax * bx - ay * by - az * bz;
   }
}
