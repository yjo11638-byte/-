package yj.aetherfall;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;
import java.util.zip.CRC32;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * Shader packs can let light catch on the joints of a wall, but only where a texture comes with a map of its bumps, and none of
 * the game's own do. Iris asks for such a map next to every block texture; where there is none, one is worked out from the
 * picture itself. That happens in the game of whoever plays, so no picture of the game is ever passed on.
 */
public final class Relief {
   private static final String FOLDER = "textures/block/", END = "_n.png";

   private Relief() {
   }

   public static Optional<Resource> of(ResourceManager from, Identifier wanted) {
      String path = wanted.getPath();
      if (!path.startsWith(FOLDER) || !path.endsWith(END)) {
         return Optional.empty();
      }
      String name = path.substring(FOLDER.length(), path.length() - END.length());
      Optional<Resource> picture = from.getResource(wanted.withPath(FOLDER + name + ".png"));
      if (picture.isEmpty()) {
         return Optional.empty();
      }
      try {
         if (picture.get().metadata().getSection(AnimationMetadataSection.TYPE).isPresent()) {
            return Optional.empty();
         }
         byte[] map = map(picture.get(), light(name));
         return map == null ? Optional.empty() : Optional.of(new Resource(picture.get().source(), () -> new ByteArrayInputStream(map)));
      } catch (IOException | RuntimeException damaged) {
         return Optional.empty();
      }
   }

   /** Dark lines are joints between stones, except where the mortar is the lighter part. */
   private static boolean light(String name) {
      return name.equals("bricks") || name.startsWith("mud_brick") || name.startsWith("resin_brick");
   }

   private static byte[] map(Resource picture, boolean light) throws IOException {
      int wide, high;
      float[] tall;
      try (InputStream in = picture.open(); NativeImage image = NativeImage.read(in)) {
         wide = image.getWidth();
         high = image.getHeight();
         if (wide != high || wide > 512) {
            return null;
         }
         tall = new float[wide * high];
         for (int i = 0; i < tall.length; i++) {
            int pixel = image.getPixel(i % wide, i / wide);
            if (pixel >>> 24 < 255) {
               return null;                                        // leaves, flowers and glass are thin things
            }
            float bright = ((pixel >> 16 & 255) * 0.30F + (pixel >> 8 & 255) * 0.59F + (pixel & 255) * 0.11F) / 255;
            tall[i] = light ? 1 - bright : bright;
         }
      }
      return png(wide, high, bumps(tall, wide, high));
   }

   /** Red and green: which way the surface leans. Blue: how much light reaches the bottom of a joint. Alpha: height. */
   static byte[] bumps(float[] tall, int wide, int high) {
      float low = Float.MAX_VALUE, top = -Float.MAX_VALUE;
      for (float t : tall) {
         low = Math.min(low, t);
         top = Math.max(top, t);
      }
      float steep = 2.6F * wide / 16;
      byte[] out = new byte[wide * high * 4];
      for (int y = 0; y < high; y++) {
         for (int x = 0; x < wide; x++) {
            float here = at(tall, wide, high, x, y);
            float dx = slope(at(tall, wide, high, x + 1, y) - at(tall, wide, high, x - 1, y), steep);
            float dy = slope(at(tall, wide, high, x, y + 1) - at(tall, wide, high, x, y - 1), steep);
            float around = 0;
            for (int i = 0; i < 9; i++) {
               around += i == 4 ? 0 : at(tall, wide, high, x + i % 3 - 1, y + i / 3 - 1) / 8;
            }
            float length = (float)Math.sqrt(dx * dx + dy * dy + 1), open = 1 - Math.min(0.75F, Math.max(0, around - here) * 4.5F);
            int at = (y * wide + x) * 4;
            out[at] = (byte)Math.round((-dx / length * 0.5F + 0.5F) * 255);
            out[at + 1] = (byte)Math.round((-dy / length * 0.5F + 0.5F) * 255);
            out[at + 2] = (byte)Math.round(open * 255);
            out[at + 3] = (byte)Math.round(255 - 90 * (top - here) / Math.max(0.25F, top - low));
         }
      }
      return out;
   }

   private static float slope(float rise, float steep) {
      float s = rise * 0.5F * steep;
      return s / (float)Math.sqrt(1 + s * s);                     // never steeper than half a right angle
   }

   private static float at(float[] tall, int wide, int high, int x, int y) {
      return tall[Math.floorMod(y, high) * wide + Math.floorMod(x, wide)];
   }

   static byte[] png(int wide, int high, byte[] colours) throws IOException {
      ByteArrayOutputStream rows = new ByteArrayOutputStream();
      Deflater fast = new Deflater(Deflater.BEST_SPEED);
      try (DeflaterOutputStream packed = new DeflaterOutputStream(rows, fast)) {
         for (int y = 0; y < high; y++) {
            packed.write(0);
            packed.write(colours, y * wide * 4, wide * 4);
         }
      } finally {
         fast.end();
      }
      ByteArrayOutputStream head = new ByteArrayOutputStream(), all = new ByteArrayOutputStream();
      DataOutputStream size = new DataOutputStream(head), out = new DataOutputStream(all);
      size.writeInt(wide);
      size.writeInt(high);
      size.write(new byte[] {8, 6, 0, 0, 0});
      out.writeLong(0x89504E470D0A1A0AL);
      part(out, "IHDR", head.toByteArray());
      part(out, "IDAT", rows.toByteArray());
      part(out, "IEND", new byte[0]);
      return all.toByteArray();
   }

   private static void part(DataOutputStream out, String name, byte[] what) throws IOException {
      byte[] letters = name.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
      CRC32 sum = new CRC32();
      sum.update(letters);
      sum.update(what);
      out.writeInt(what.length);
      out.write(letters);
      out.write(what);
      out.writeInt((int)sum.getValue());
   }
}