package yj.aetherfall;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/**
 * A skeleton made in Blender (art/) with the moves Blender recorded for it. Small things carry their mesh here, bound by at
 * most two weights per corner; the body of a boss is a {@link FoeMesh}.
 */
final class FoeModel {
   private static final Map<String, FoeModel> models = new HashMap<>();
   private static final Map<String, Map<String, Clip>> moves = new HashMap<>();

   final String name;
   /** The body is drawn by the graphics card alone. */
   final boolean giant;
   final Identifier texture;
   final String[] bones;
   final int[] parent;
   final float[] rest;
   private final float[] at;
   private final float[] normal;
   private final float[] uv;
   private final int[] boneA;
   private final int[] boneB;
   private final float[] weight;
   private final int[] quads;
   private final int solid;
   /** Bone and place of the far end of whatever the right hand holds; blade is -1 without a weapon. */
   int blade = -1;
   final float[] tip = new float[3];
   final float[] base = new float[3];
   float height;
   /** Reach to the sides at rest. */
   float wide = 0.5F;

   static FoeModel get(String name) {
      FoeModel model = models.get(name);
      if (model == null) {
         model = load("boss/", name);
         models.put(name, model);
      }
      return model;
   }

   static FoeModel load(String folder, String name) {
      try (InputStream in = open(folder + name + ".afm")) {
         return new FoeModel(folder, name, new DataInputStream(in));
      } catch (IOException failure) {
         throw new IllegalStateException("Model " + folder + name, failure);
      }
   }

   static Map<String, Clip> moves(String name) {
      return moves.computeIfAbsent(name, key -> {
         try (InputStream in = open("boss/" + key + ".afa")) {
            return Clip.read(new DataInputStream(in));
         } catch (IOException failure) {
            throw new IllegalStateException("Boss moves " + key, failure);
         }
      });
   }

   static InputStream open(String path) throws IOException {
      Minecraft minecraft = Minecraft.getInstance();
      // without a running game, as in the tests, straight from the jar
      InputStream in = minecraft != null ? minecraft.getResourceManager().open(Aetherfall.at(path)) : FoeModel.class.getResourceAsStream("/assets/aetherfall/" + path);
      if (in == null) {
         throw new java.io.FileNotFoundException(path);
      }
      return new java.io.BufferedInputStream(in, 1 << 16);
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

   private FoeModel(String folder, String name, DataInputStream in) throws IOException {
      this.name = name;
      texture = Aetherfall.at("textures/" + folder + name + ".png");
      Head head = new Head(in);
      giant = head.giant;
      bones = head.bones;
      parent = head.parent;
      rest = head.rest;
      if (giant) {
         blade = head.blade;
         System.arraycopy(head.more, 0, tip, 0, 3);
         System.arraycopy(head.more, 3, base, 0, 3);
         height = head.more[7];
         wide = head.more[8];
         at = normal = uv = weight = new float[0];
         boneA = boneB = quads = new int[0];
         solid = 0;
         return;
      }
      int corners = in.readInt();
      at = new float[corners * 3];
      normal = new float[corners * 3];
      uv = new float[corners * 2];
      boneA = new int[corners];
      boneB = new int[corners];
      weight = new float[corners];
      for (int i = 0; i < corners; i++) {
         for (int k = 0; k < 3; k++) {
            at[i * 3 + k] = in.readShort() / 4096.0F;
         }
         for (int k = 0; k < 3; k++) {
            normal[i * 3 + k] = in.readByte() / 127.0F;
         }
         uv[i * 2] = in.readUnsignedShort() / 65535.0F;
         uv[i * 2 + 1] = in.readUnsignedShort() / 65535.0F;
         boneA[i] = in.readUnsignedByte();
         boneB[i] = in.readUnsignedByte();
         weight[i] = in.readUnsignedByte() / 255.0F;
         height = Math.max(height, at[i * 3 + 1]);
      }
      int faces = in.readInt();
      solid = in.readInt();
      quads = new int[faces * 4];
      for (int i = 0; i < quads.length; i++) {
         quads[i] = in.readUnsignedShort();
      }
      int hand = Arrays.asList(bones).indexOf("held.R");
      float far = 0.5F;
      for (int i = 0; hand >= 0 && i < corners; i++) {
         if (boneA[i] == hand && weight[i] < 0.5F) {
            float x = at[i * 3] - rest[hand * 3], y = at[i * 3 + 1] - rest[hand * 3 + 1], z = at[i * 3 + 2] - rest[hand * 3 + 2];
            float d = (float)Math.sqrt(x * x + y * y + z * z);
            // the front end only: staffs and poles also reach backwards
            if (d > far && z > 0) {
               far = d;
               blade = hand;
               System.arraycopy(at, i * 3, tip, 0, 3);
            }
         }
      }
      if (blade >= 0) {
         for (int k = 0; k < 3; k++) {
            base[k] = rest[hand * 3 + k] + (tip[k] - rest[hand * 3 + k]) * 0.35F;
         }
      }
   }

   int corners() {
      return weight.length;
   }

   int bone(String name) {
      for (int i = 0; i < bones.length; i++) {
         if (bones[i].equals(name)) {
            return i;
         }
      }
      return -1;
   }

   /** Quads that hang on one bone alone, the shining ones last; made when first asked for. */
   private int[][] own;
   private int[] ownSolid;

   private void sort() {
      own = new int[bones.length][];
      ownSolid = new int[bones.length];
      for (int b = 0; b < bones.length; b++) {
         int n = 0;
         int[] list = new int[quads.length / 4];
         for (int q = 0; q < list.length; q++) {
            int c = quads[q * 4];
            if ((weight[c] < 0.5F ? boneA[c] : boneB[c]) == b) {
               ownSolid[b] += q < solid ? 1 : 0;
               list[n++] = q;
            }
         }
         own[b] = Arrays.copyOf(list, n);
      }
   }

   boolean shines(int bone) {
      if (own == null) {
         sort();
      }
      return own[bone].length > ownSolid[bone];
   }

   void bone(PoseStack.Pose pose, VertexConsumer buffer, int bone, int light, int overlay, boolean glowOnly) {
      if (own == null) {
         sort();
      }
      for (int i = glowOnly ? ownSolid[bone] : 0; i < own[bone].length; i++) {
         int q = own[bone][i], shine = i >= ownSolid[bone] ? 0xF000F0 : light;
         for (int k = 0; k < 4; k++) {
            int c = quads[q * 4 + k];
            buffer.addVertex(pose, at[c * 3], at[c * 3 + 1], at[c * 3 + 2]).setColor(-1).setUv(uv[c * 2], uv[c * 2 + 1])
               .setOverlay(overlay).setLight(shine).setNormal(pose, normal[c * 3], normal[c * 3 + 1], normal[c * 3 + 2]);
         }
      }
   }

   /** World matrix (3 rows of 4) of every bone, already taking a corner from its rest place. */
   void solve(float[] turn, float[] shift, float[] out) {
      for (int i = 0; i < bones.length; i++) {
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

   /** Moves every corner once; six numbers per corner: place and normal. */
   void skin(float[] bone, float[] out) {
      for (int i = 0; i < weight.length; i++) {
         float x = at[i * 3], y = at[i * 3 + 1], z = at[i * 3 + 2];
         float nx = normal[i * 3], ny = normal[i * 3 + 1], nz = normal[i * 3 + 2];
         float w = weight[i], v = 1 - w;
         int a = boneA[i] * 12, b = boneB[i] * 12;
         for (int row = 0; row < 3; row++) {
            int k = row * 4;
            float m0 = bone[a + k], m1 = bone[a + k + 1], m2 = bone[a + k + 2], m3 = bone[a + k + 3];
            if (w > 0) {
               m0 = m0 * v + bone[b + k] * w;
               m1 = m1 * v + bone[b + k + 1] * w;
               m2 = m2 * v + bone[b + k + 2] * w;
               m3 = m3 * v + bone[b + k + 3] * w;
            }
            out[i * 6 + row] = m0 * x + m1 * y + m2 * z + m3;
            out[i * 6 + 3 + row] = m0 * nx + m1 * ny + m2 * nz;
         }
      }
   }

   void draw(PoseStack.Pose pose, VertexConsumer buffer, float[] skin, int light, int overlay, int color, boolean glowOnly) {
      for (int q = glowOnly ? solid : 0; q < quads.length / 4; q++) {
         int shine = q >= solid ? 0xF000F0 : light;
         for (int k = 0; k < 4; k++) {
            int c = quads[q * 4 + k];
            int s = c * 6;
            buffer.addVertex(pose, skin[s], skin[s + 1], skin[s + 2]).setColor(color).setUv(uv[c * 2], uv[c * 2 + 1])
               .setOverlay(overlay).setLight(shine).setNormal(pose, skin[s + 3], skin[s + 4], skin[s + 5]);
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

      /** Writes the pose at a time; bones the move does not mention go to rest. */
      void sample(FoeModel model, double time, float[] turn, float[] shift) {
         double t = loop ? (time % length + length) % length : Math.max(0, Math.min(length, time));
         int i = (int)Math.min(t, length - 1);
         float f = (float)(t - i);
         for (int b = 0; b < model.bones.length; b++) {
            float[] keys = turns.get(model.bones[b]);
            if (keys == null) {
               turn[b * 4] = turn[b * 4 + 1] = turn[b * 4 + 2] = 0;
               turn[b * 4 + 3] = 1;
            } else {
               mix(keys, i * 4, keys, i * 4 + 4, f, turn, b * 4);
            }
            keys = shifts.get(model.bones[b]);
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
