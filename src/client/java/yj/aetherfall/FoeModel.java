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
   private static final Map<String, Map<String, Bones.Clip>> moves = new HashMap<>();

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
         model = load(name.startsWith("folk/") ? "" : "boss/", name);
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

   static Map<String, Bones.Clip> moves(String name) {
      return moves.computeIfAbsent(name, key -> {
         try (InputStream in = open(home(key) + ".afa")) {
            Map<String, Bones.Clip> all = Bones.Clip.read(new DataInputStream(in));
            Bones.Clip.freeze(all, key);
            return all;
         } catch (IOException failure) {
            throw new IllegalStateException("Boss moves " + key, failure);
         }
      });
   }

   /** Bosses are called by their name alone, everyone else with the folder in front. */
   static String home(String name) {
      return name.startsWith("folk/") ? name : "boss/" + name;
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

   private FoeModel(String folder, String name, DataInputStream in) throws IOException {
      this.name = name;
      texture = Aetherfall.at("textures/" + folder + name + ".png");
      Bones.Head head = new Bones.Head(in);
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
      Bones.solve(parent, rest, turn, shift, out);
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

   static void mix(float[] a, int i, float[] b, int j, float f, float[] out, int o) {
      Bones.mix(a, i, b, j, f, out, o);
   }

   static void twist(float[] turn, int bone, int axis, float angle, boolean before) {
      Bones.twist(turn, bone, axis, angle, before);
   }
}
