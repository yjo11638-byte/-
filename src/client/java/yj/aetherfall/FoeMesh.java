package yj.aetherfall;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.IndexType;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.util.Util;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

/**
 * The body of a boss: far too fine to be moved by the processor, so the graphics card bends it itself and lights it with
 * a shader of its own (assets/aetherfall/shaders/core/foe). Read in the background when a boss is first met.
 */
final class FoeMesh {
   private static final VertexFormat FORM = VertexFormat.builder(0)
      // whole numbers: the game forgets to scale the signed 16 bit format that would fit better
      .addAttribute("Position", GpuFormat.RGBA16_SINT)
      .addAttribute("Normal", GpuFormat.RGBA8_SNORM)
      .addAttribute("Tangent", GpuFormat.RGBA8_SNORM)
      .addAttribute("UV0", GpuFormat.RG16_UNORM)
      .addAttribute("Joint", GpuFormat.RGBA8_UINT)
      .addAttribute("Share", GpuFormat.RGBA8_UNORM)
      .build();
   private static final int STRIDE = 28;
   private static final VertexFormat PLAIN = VertexFormat.builder(0).addAttribute("Position", GpuFormat.RGB32_FLOAT).build();
   private static final BindGroupLayout FOE = BindGroupLayout.builder().withUniform("Foe", UniformType.UNIFORM_BUFFER).build();
   private static final BindGroupLayout SKIN = BindGroupLayout.builder()
      .withSampler("Paint").withSampler("Relief").withSampler("Ember").withSampler("Dusk").withSampler("Lightmap").build();
   private static final BindGroupLayout DUSK = BindGroupLayout.builder().withSampler("Dusk").build();
   private static final RenderPipeline BODY = body("foe", false);
   private static final RenderPipeline ASHES = body("foe_ashes", true);
   private static final RenderPipeline SHADE = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
      .withLocation(Aetherfall.at("pipeline/foe_shade"))
      .withVertexShader(Aetherfall.at("core/foe"))
      .withFragmentShader(Aetherfall.at("core/foe_shade"))
      .withShaderDefine("SHADE")
      .withBindGroupLayout(FOE)
      .withVertexBinding(0, FORM)
      .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
      .withColorTargetState(new ColorTargetState(Optional.empty(), GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_NONE))
      .withDepthStencilState(DepthStencilState.DEFAULT)
      .withCull(false)
      .build());
   private static final RenderPipeline FLOOR = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
      .withLocation(Aetherfall.at("pipeline/foe_floor"))
      .withVertexShader(Aetherfall.at("core/foe_floor"))
      .withFragmentShader(Aetherfall.at("core/foe_floor"))
      .withBindGroupLayout(FOE)
      .withBindGroupLayout(DUSK)
      .withVertexBinding(0, PLAIN)
      .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
      .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
      .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
      .withCull(false)
      .build());
   private static final BindGroupLayout COAT = BindGroupLayout.builder().withSampler("Paint").withSampler("Relief").withSampler("Ember").withSampler("Lightmap").build();
   private static final RenderPipeline FOLK = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
      .withLocation(Aetherfall.at("pipeline/folk"))
      .withVertexShader(Aetherfall.at("core/foe"))
      .withFragmentShader(Aetherfall.at("core/folk"))
      .withBindGroupLayout(FOE)
      .withBindGroupLayout(COAT)
      .withVertexBinding(0, FORM)
      .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
      .withColorTargetState(ColorTargetState.DEFAULT)
      .withDepthStencilState(DepthStencilState.DEFAULT)
      .withCull(false)
      .build());
   /** Side of the shadow map in pixels. */
   private static final int DARK = 2048;
   private static final int BONES = 64;
   private static final int BLOCK = 64 + 64 + 16 * 4 + 16 * 3 * BONES;
   /** Towards the lamp that lights every boss: high up and to the side. */
   private static final Vector3f KEY = new Vector3f(-0.45F, 0.80F, 0.40F).normalize();

   private static final Map<String, FoeMesh> all = new HashMap<>();
   private static final List<Shot> shots = new ArrayList<>();
   private static final List<Shot> crowd = new ArrayList<>();
   /** Pieces that may still go to the graphics card in this frame. */
   private static int room = 3;
   private static final ByteBuffer block = MemoryUtil.memAlloc(BLOCK);
   private static GpuSampler fine;
   private static GpuTextureView dark, dummy, black;
   private static GpuBuffer square;

   private final String name;
   private final CompletableFuture<Raw> reading;
   private Raw raw;
   private int step;
   private int seen;
   private GpuBuffer corners;
   private GpuBuffer order;
   private int count;
   /** How many corners each of the three finenesses has; they follow each other in the same list. */
   private int[] parts = new int[1];
   private final GpuTexture[] picture = new GpuTexture[3];
   private final GpuTextureView[] view = new GpuTextureView[3];

   /** One boss of this frame. World takes the model to blocks around the camera. */
   private record Shot(FoeMesh mesh, FoeModel model, float[] bone, Matrix4f world, float size, int light, boolean struck, float solid, float rage, int color, int seed, double floor, int part) {
   }

   private FoeMesh(String name) {
      this.name = name;
      reading = CompletableFuture.supplyAsync(() -> {
         try {
            return Raw.read(name);
         } catch (IOException failure) {
            throw new IllegalStateException("Boss " + name, failure);
         }
      }, Util.backgroundExecutor());
   }

   private static RenderPipeline body(String name, boolean dissolve) {
      RenderPipeline.Builder builder = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
         .withLocation(Aetherfall.at("pipeline/" + name))
         .withVertexShader(Aetherfall.at("core/foe"))
         .withFragmentShader(Aetherfall.at("core/foe"))
         .withBindGroupLayout(FOE)
         .withBindGroupLayout(SKIN)
         .withVertexBinding(0, FORM)
         .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
         .withColorTargetState(ColorTargetState.DEFAULT)
         .withDepthStencilState(DepthStencilState.DEFAULT)
         .withCull(false);
      if (dissolve) {
         builder.withShaderDefine("DISSOLVE");
      }
      return RenderPipelines.register(builder.build());
   }

   /** Loads the class so the pipelines are registered before shaders are first compiled. */
   static void prepare() {
   }

   static FoeMesh get(String name) {
      return all.computeIfAbsent(name, FoeMesh::new);
   }

   /** Remembers a boss for this frame; it is drawn together with the solid things of the world. */
   static void add(FoeModel model, float[] bone, Matrix4f world, float size, int light, boolean struck, float solid, float rage, int color, int seed, double floor) {
      if (Late.shadow()) {
         return;
      }
      FoeMesh mesh = get(model.name);
      mesh.seen = Motion.clock;
      if (mesh.ready()) {
         shots.add(new Shot(mesh, model, bone, new Matrix4f(world), size, light, struck, solid, rage, color, seed, floor, 0));
      }
   }

   /** Remembers one of the townspeople; part is 0 for the full figure and more for the coarser ones far away. */
   static void folk(FoeModel model, float[] bone, Matrix4f world, float size, int light, boolean struck, int part) {
      FoeMesh mesh = get(model.name);
      mesh.seen = Motion.clock;
      if (mesh.ready()) {
         crowd.add(new Shot(mesh, model, bone, new Matrix4f(world), size, light, struck, 1, 0, 0xFFFFFF, 0, Double.NaN, Math.min(part, mesh.parts.length - 1)));
      }
   }

   /** Moves one more piece to the graphics card each frame, so that meeting a boss does not stop the game. */
   private boolean ready() {
      if (step > 3) {
         return true;
      }
      if (raw == null) {
         if (!reading.isDone()) {
            return false;
         }
         raw = reading.join();
      }
      if (room-- <= 0) {
         return false;
      }
      GpuDevice device = RenderSystem.getDevice();
      if (step == 0) {
         corners = device.createBuffer(() -> "boss corners " + name, GpuBuffer.USAGE_VERTEX, raw.corners);
         order = device.createBuffer(() -> "boss order " + name, GpuBuffer.USAGE_INDEX, raw.order);
         parts = raw.parts;
         count = parts[0];
         MemoryUtil.memFree(raw.corners);
         MemoryUtil.memFree(raw.order);
      } else {
         Picture from = raw.pictures[step - 1];
         if (from != null) {
            GpuTexture to = device.createTexture(() -> "boss " + name, GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, GpuFormat.RGBA8_UNORM, from.wide, from.high, 1, from.level.length);
            CommandEncoder out = device.createCommandEncoder();
            for (int i = 0; i < from.level.length; i++) {
               out.writeToTexture(to, from.level[i], i, 0, 0, 0, from.wide >> i, from.high >> i);
               MemoryUtil.memFree(from.level[i]);
            }
            picture[step - 1] = to;
            view[step - 1] = device.createTextureView(to);
         }
      }
      if (++step > 3) {
         raw = null;
         return true;
      }
      return false;
   }

   /** Gives back what bosses not met for a while hold on the graphics card. */
   static void tidy(boolean everything) {
      all.values().removeIf(mesh -> {
         if (mesh.step < 4 || !everything && Motion.clock - mesh.seen < 1200) {
            return false;
         }
         mesh.corners.close();
         mesh.order.close();
         for (int i = 0; i < 3; i++) {
            if (mesh.picture[i] != null) {
               mesh.view[i].close();
               mesh.picture[i].close();
            }
         }
         return true;
      });
   }

   private static GpuTextureView sheet(String name, int usage, GpuFormat format, int side) {
      GpuDevice device = RenderSystem.getDevice();
      return device.createTextureView(device.createTexture(() -> name, usage, format, side, side, 1, 1));
   }

   private static void tools() {
      if (fine != null) {
         return;
      }
      GpuDevice device = RenderSystem.getDevice();
      fine = device.createSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, Math.min(8, device.getDeviceInfo().limits().maxAnisotropy()), OptionalDouble.empty());
      int target = GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING;
      dark = sheet("boss shadow", target, GpuFormat.D32_FLOAT, DARK);
      dummy = sheet("boss shadow colour", target, GpuFormat.RGBA8_UNORM, DARK);
      black = sheet("no fire", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, GpuFormat.RGBA8_UNORM, 1);
      try (MemoryStack stack = MemoryStack.stackPush()) {
         device.createCommandEncoder().writeToTexture(black.texture(), stack.bytes((byte)0, (byte)0, (byte)0, (byte)-1), 0, 0, 0, 0, 1, 1);
         ByteBuffer at = stack.malloc(4, 72);
         for (int i : new int[] {0, 1, 2, 0, 2, 3}) {
            at.putFloat(i == 1 || i == 2 ? 1 : -1).putFloat(0).putFloat(i > 1 ? 1 : -1);
         }
         square = device.createBuffer(() -> "boss floor", GpuBuffer.USAGE_VERTEX, at.flip());
      }
   }

   /** Called right after the solid things of the world. */
   public static void draw() {
      room = 3;
      crowd();
      if (shots.isEmpty()) {
         return;
      }
      tools();
      Minecraft minecraft = Minecraft.getInstance();
      RenderTarget screen = minecraft.gameRenderer.mainRenderTarget();
      GpuSampler near = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
      GpuSampler soft = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
      GpuBufferSlice moving = RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrixCopy());
      for (Shot shot : shots) {
         FoeMesh mesh = shot.mesh;
         CommandEncoder out = RenderSystem.getDevice().createCommandEncoder();
         GpuBufferSlice foe = out.transientMemory().uploadGpu(fill(shot), 256, GpuBuffer.USAGE_UNIFORM);
         try (RenderPass pass = out.createRenderPass(() -> "boss shadow", dummy, Optional.empty(), dark, OptionalDouble.of(0))) {
            pass.setPipeline(SHADE);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", moving);
            pass.setUniform("Foe", foe);
            pass.setVertexBuffer(0, mesh.corners.slice());
            pass.setIndexBuffer(mesh.order, IndexType.INT);
            pass.drawIndexed(mesh.count, 1, 0, 0, 0);
         }
         try (RenderPass pass = out.createRenderPass(() -> "boss", screen.getColorTextureView(), Optional.empty(), screen.getDepthTextureView(), OptionalDouble.empty())) {
            pass.setPipeline(shot.solid < 1 ? ASHES : BODY);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", moving);
            pass.setUniform("Foe", foe);
            pass.bindTexture("Paint", mesh.view[0], fine);
            pass.bindTexture("Relief", mesh.view[1], fine);
            pass.bindTexture("Ember", mesh.view[2] == null ? black : mesh.view[2], fine);
            pass.bindTexture("Dusk", dark, near);
            pass.bindTexture("Lightmap", minecraft.gameRenderer.levelLightmap(), soft);
            pass.setVertexBuffer(0, mesh.corners.slice());
            pass.setIndexBuffer(mesh.order, IndexType.INT);
            pass.drawIndexed(mesh.count, 1, 0, 0, 0);
            if (!Double.isNaN(shot.floor)) {
               pass.setPipeline(FLOOR);
               RenderSystem.bindDefaultUniforms(pass);
               pass.setUniform("DynamicTransforms", moving);
               pass.setUniform("Foe", foe);
               pass.bindTexture("Dusk", dark, near);
               pass.setVertexBuffer(0, square.slice());
               pass.draw(6, 1, 0, 0);
            }
         }
      }
      shots.clear();
   }

   /** The people of a street: one pass for all of them, and no shadow map, the soft round shadow of the game serves them. */
   private static void crowd() {
      if (crowd.isEmpty()) {
         return;
      }
      tools();
      Minecraft minecraft = Minecraft.getInstance();
      RenderTarget screen = minecraft.gameRenderer.mainRenderTarget();
      GpuSampler soft = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
      GpuBufferSlice moving = RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrixCopy());
      CommandEncoder out = RenderSystem.getDevice().createCommandEncoder();
      GpuBufferSlice[] each = new GpuBufferSlice[crowd.size()];
      for (int i = 0; i < each.length; i++) {
         each[i] = out.transientMemory().uploadGpu(fill(crowd.get(i)), 256, GpuBuffer.USAGE_UNIFORM);
      }
      try (RenderPass pass = out.createRenderPass(() -> "townspeople", screen.getColorTextureView(), Optional.empty(), screen.getDepthTextureView(), OptionalDouble.empty())) {
         pass.setPipeline(FOLK);
         RenderSystem.bindDefaultUniforms(pass);
         pass.setUniform("DynamicTransforms", moving);
         pass.bindTexture("Lightmap", minecraft.gameRenderer.levelLightmap(), soft);
         for (int i = 0; i < each.length; i++) {
            FoeMesh mesh = crowd.get(i).mesh;
            int from = 0, part = crowd.get(i).part;
            for (int k = 0; k < part; k++) {
               from += mesh.parts[k];
            }
            pass.setUniform("Foe", each[i]);
            pass.bindTexture("Paint", mesh.view[0], fine);
            pass.bindTexture("Relief", mesh.view[1], fine);
            pass.bindTexture("Ember", mesh.view[2] == null ? black : mesh.view[2], fine);
            pass.setVertexBuffer(0, mesh.corners.slice());
            pass.setIndexBuffer(mesh.order, IndexType.INT);
            pass.drawIndexed(mesh.parts[part], 1, from, 0, 0);
         }
      }
      crowd.clear();
   }

   private static ByteBuffer fill(Shot shot) {
      FoeModel model = shot.model;
      ByteBuffer to = block.clear().order(ByteOrder.nativeOrder());
      shot.world.get(0, to);
      // the lamp sees a ball around the whole boss, with room for raised arms and weapons
      float ball = (float)Math.hypot(model.wide, model.height * 0.5) * shot.size * 1.12F;
      Vector3f middle = shot.world.transformPosition(new Vector3f(0, model.height * 0.5F, 0));
      Vector3f side = new Vector3f(KEY).cross(0, 1, 0).normalize(), up = new Vector3f(side).cross(KEY).normalize();
      float r = 1 / ball, d = 1 / (4 * ball);
      new Matrix4f(
         side.x * r, up.x * r, KEY.x * d, 0,
         side.y * r, up.y * r, KEY.y * d, 0,
         side.z * r, up.z * r, KEY.z * d, 0,
         -side.dot(middle) * r, -up.dot(middle) * r, 0.5F - KEY.dot(middle) * d, 1).get(64, to);
      to.position(128);
      to.putFloat((shot.color >> 16 & 255) / 255F).putFloat((shot.color >> 8 & 255) / 255F).putFloat((shot.color & 255) / 255F).putFloat(shot.rage);
      to.putFloat((shot.light & 0xFFFF) / 256F).putFloat((shot.light >> 16 & 0xFFFF) / 256F).putFloat(shot.struck ? 1 : 0).putFloat(shot.solid);
      to.putFloat(KEY.x).putFloat(KEY.y).putFloat(KEY.z).putFloat((float)((Motion.clock + Motion.partial()) / 20.0 % 3600));
      to.putFloat(model.height * shot.size).putFloat(1F / DARK).putFloat(shot.seed).putFloat(ball * 1.5F);
      // the floor lies where the ground is, not at the feet of a boss in the middle of a leap
      to.putFloat(BLOCK - 4, Double.isNaN(shot.floor) ? 0 : (float)shot.floor);
      for (int i = 0; i < model.bones.length * 12; i++) {
         to.putFloat(shot.bone[i]);
      }
      return to.position(0).limit(BLOCK);
   }

   /** Reads one boss without a graphics card and tells what is wrong with it, or null. */
   static String check(String name, int bones) throws IOException {
      Raw raw = Raw.read(name);
      try {
         int corners = raw.corners.capacity() / STRIDE, count = raw.order.capacity() / 4;
         if (corners == 0 || count == 0 || count % 3 != 0) {
            return "empty";
         }
         for (int i = 0; i < count; i++) {
            if (raw.order.getInt(i * 4) < 0 || raw.order.getInt(i * 4) >= corners) {
               return "corner " + raw.order.getInt(i * 4) + " of " + corners;
            }
         }
         for (int i = 0; i < corners; i++) {
            for (int k = 0; k < 3; k++) {
               if ((raw.corners.get(i * STRIDE + 20 + k) & 255) >= bones) {
                  return "bone " + (raw.corners.get(i * STRIDE + 20 + k) & 255) + " of " + bones;
               }
            }
         }
         return raw.pictures[0] == null || raw.pictures[1] == null ? "no picture" : bones * 3 >= 191 ? "too many bones" : null;
      } finally {
         MemoryUtil.memFree(raw.corners);
         MemoryUtil.memFree(raw.order);
      }
   }

   /** Everything read from the jar, still in ordinary memory. */
   private static final class Raw {
      ByteBuffer corners;
      ByteBuffer order;
      int[] parts;
      final Picture[] pictures = new Picture[3];

      static Raw read(String name) throws IOException {
         Raw raw = new Raw();
         String[] tail = {"", "_n", "_e"};
         for (int i = 0; i < 3; i++) {
            raw.pictures[i] = Picture.read("textures/" + FoeModel.home(name) + tail[i] + ".jpg", i == 2);
         }
         try (InputStream in = FoeModel.open(FoeModel.home(name) + ".afm")) {
            raw.shape(new DataInputStream(in));
            raw.parts = new int[] {raw.order.capacity() / 4};
            if (name.startsWith("folk/")) {
               raw.coarser(57, 140);
            }
         }
         return raw;
      }

      /** Adds the same body with fewer and fewer triangles: corners that lie together and look the same way become one. */
      private void coarser(int... cells) {
         int n = corners.capacity() / STRIDE, count = order.capacity() / 4, all = count;
         int[][] made = new int[cells.length][];
         parts = new int[cells.length + 1];
         parts[0] = count;
         for (int c = 0; c < cells.length; c++) {
            Map<Long, Integer> first = new HashMap<>();
            int[] to = new int[n], out = new int[count];
            for (int i = 0; i < n; i++) {
               int at = i * STRIDE, cell = cells[c];
               long key = Math.floorDiv(corners.getShort(at), cell) & 1023;
               key = key << 10 | Math.floorDiv(corners.getShort(at + 2), cell) & 1023;
               key = key << 10 | Math.floorDiv(corners.getShort(at + 4), cell) & 1023;
               int x = corners.get(at + 8), y = corners.get(at + 9), z = corners.get(at + 10), ax = Math.abs(x), ay = Math.abs(y), az = Math.abs(z);
               key = key << 3 | (ax >= ay && ax >= az ? x < 0 ? 0 : 1 : ay >= az ? y < 0 ? 2 : 3 : z < 0 ? 4 : 5);
               key = key << 5 | (corners.getShort(at + 16) & 0xFFFF) >> 11;
               key = key << 5 | (corners.getShort(at + 18) & 0xFFFF) >> 11;
               Integer known = first.putIfAbsent(key, i);
               to[i] = known == null ? i : known;
            }
            int k = 0;
            for (int i = 0; i < count; i += 3) {
               int a = to[order.getInt(i * 4)], b = to[order.getInt(i * 4 + 4)], d = to[order.getInt(i * 4 + 8)];
               if (a != b && b != d && a != d) {
                  out[k++] = a;
                  out[k++] = b;
                  out[k++] = d;
               }
            }
            made[c] = out;
            parts[c + 1] = k;
            all += k;
         }
         ByteBuffer whole = MemoryUtil.memAlloc(all * 4);
         whole.put(order.duplicate().order(whole.order()));
         for (int c = 0; c < cells.length; c++) {
            for (int i = 0; i < parts[c + 1]; i++) {
               whole.putInt(made[c][i]);
            }
         }
         MemoryUtil.memFree(order);
         order = whole.flip();
      }

      private static int[] wide(DataInputStream in, int n, boolean signed) throws IOException {
         byte[] low = in.readNBytes(n), high = in.readNBytes(n);
         int[] out = new int[n];
         for (int i = 0, v = 0; i < n; i++) {
            int z = low[i] & 255 | (high[i] & 255) << 8;
            v += (z & 1) == 0 ? z >> 1 : -(z + 1 >> 1);
            out[i] = signed ? (short)v : v & 0xFFFF;
         }
         return out;
      }

      private static byte[] small(DataInputStream in, int n) throws IOException {
         byte[] out = in.readNBytes(n);
         for (int i = 1; i < n; i++) {
            out[i] += out[i - 1];
         }
         return out;
      }

      private void shape(DataInputStream in) throws IOException {
         new Bones.Head(in);
         int n = in.readInt(), faces = in.readInt();
         in.readInt();
         int[] x = wide(in, n, true), y = wide(in, n, true), z = wide(in, n, true);
         byte[] nx = small(in, n), ny = small(in, n), nz = small(in, n);
         int[] u = wide(in, n, false), v = wide(in, n, false);
         byte[][] rest = new byte[7][];
         for (int i = 0; i < 7; i++) {
            rest[i] = small(in, n);
         }
         byte[] back = in.readNBytes(in.readInt());
         int[] quad = new int[faces * 4];
         int triangles = 0;
         for (int i = 0, p = 0, high = 0; i < quad.length; i++) {
            int b = 0;
            for (int shift = 0;; shift += 7) {
               byte k = back[p++];
               b |= (k & 127) << shift;
               if (k >= 0) {
                  break;
               }
            }
            quad[i] = high - b;
            high = Math.max(high, quad[i] + 1);
            if ((i & 3) == 3) {
               triangles += quad[i] == quad[i - 1] ? 1 : 2;
            }
         }
         // which way the picture runs across the surface, for the relief
         float[] t = new float[n * 3], b = new float[n * 3];
         order = MemoryUtil.memAlloc(triangles * 12);
         for (int q = 0; q < quad.length; q += 4) {
            for (int half = 0; half < (quad[q + 3] == quad[q + 2] ? 1 : 2); half++) {
               int i = quad[q], j = quad[q + 1 + half], k = quad[q + 2 + half];
               order.putInt(i).putInt(j).putInt(k);
               float ax = x[j] - x[i], ay = y[j] - y[i], az = z[j] - z[i], bx = x[k] - x[i], by = y[k] - y[i], bz = z[k] - z[i];
               float au = u[j] - u[i], av = v[i] - v[j], bu = u[k] - u[i], bv = v[i] - v[k];
               float det = au * bv - bu * av;
               if (det == 0) {
                  continue;
               }
               float s = Math.signum(det);
               float tx = (ax * bv - bx * av) * s, ty = (ay * bv - by * av) * s, tz = (az * bv - bz * av) * s;
               float cx = (bx * au - ax * bu) * s, cy = (by * au - ay * bu) * s, cz = (bz * au - az * bu) * s;
               float long1 = 1 / Math.max(1e-6F, (float)Math.sqrt(tx * tx + ty * ty + tz * tz)), long2 = 1 / Math.max(1e-6F, (float)Math.sqrt(cx * cx + cy * cy + cz * cz));
               for (int c : new int[] {i, j, k}) {
                  t[c * 3] += tx * long1;
                  t[c * 3 + 1] += ty * long1;
                  t[c * 3 + 2] += tz * long1;
                  b[c * 3] += cx * long2;
                  b[c * 3 + 1] += cy * long2;
                  b[c * 3 + 2] += cz * long2;
               }
            }
         }
         order.flip();
         corners = MemoryUtil.memAlloc(n * STRIDE);
         for (int i = 0; i < n; i++) {
            float ox = nx[i] / 127F, oy = ny[i] / 127F, oz = nz[i] / 127F, tx = t[i * 3], ty = t[i * 3 + 1], tz = t[i * 3 + 2];
            float along = ox * tx + oy * ty + oz * tz;
            tx -= ox * along;
            ty -= oy * along;
            tz -= oz * along;
            float l = (float)Math.sqrt(tx * tx + ty * ty + tz * tz);
            if (l < 1e-5F) {                                  // any direction across the surface will do
               tx = Math.abs(oy) < 0.9F ? oz : 0;
               ty = Math.abs(oy) < 0.9F ? 0 : -oz;
               tz = Math.abs(oy) < 0.9F ? -ox : oy;
               l = Math.max(1e-5F, (float)Math.sqrt(tx * tx + ty * ty + tz * tz));
            }
            tx /= l;
            ty /= l;
            tz /= l;
            float hand = (oy * tz - oz * ty) * b[i * 3] + (oz * tx - ox * tz) * b[i * 3 + 1] + (ox * ty - oy * tx) * b[i * 3 + 2];
            corners.putShort((short)x[i]).putShort((short)y[i]).putShort((short)z[i]).putShort(Short.MAX_VALUE);
            corners.put(nx[i]).put(ny[i]).put(nz[i]).put((byte)0);
            corners.put((byte)Math.round(tx * 127)).put((byte)Math.round(ty * 127)).put((byte)Math.round(tz * 127)).put((byte)(hand < 0 ? -127 : 127));
            corners.putShort((short)u[i]).putShort((short)v[i]);
            corners.put(rest[0][i]).put(rest[1][i]).put(rest[2][i]).put((byte)0);
            corners.put(rest[3][i]).put(rest[4][i]).put(rest[5][i]).put(rest[6][i]);
         }
         corners.flip();
      }
   }

   /** A picture with all its smaller copies. */
   private static final class Picture {
      int wide;
      int high;
      ByteBuffer[] level;

      static Picture read(String path, boolean mayMiss) throws IOException {
         byte[] file;
         try (InputStream in = FoeModel.open(path)) {
            file = in.readAllBytes();
         } catch (java.io.FileNotFoundException missing) {
            if (mayMiss) {
               return null;
            }
            throw missing;
         }
         ByteBuffer packed = MemoryUtil.memAlloc(file.length);
         ByteBuffer open;
         Picture out = new Picture();
         try (MemoryStack stack = MemoryStack.stackPush()) {
            java.nio.IntBuffer w = stack.mallocInt(1), h = stack.mallocInt(1), parts = stack.mallocInt(1);
            open = STBImage.stbi_load_from_memory(packed.put(file).flip(), w, h, parts, 4);
            if (open == null) {
               throw new IOException(path + ": " + STBImage.stbi_failure_reason());
            }
            out.wide = w.get(0);
            out.high = h.get(0);
         } finally {
            MemoryUtil.memFree(packed);
         }
         out.level = new ByteBuffer[32 - Integer.numberOfLeadingZeros(Math.min(out.wide, out.high))];
         out.level[0] = MemoryUtil.memAlloc(out.wide * out.high * 4);
         MemoryUtil.memCopy(open, out.level[0]);
         STBImage.stbi_image_free(open);
         for (int i = 1; i < out.level.length; i++) {
            int w = out.wide >> i, h = out.high >> i, row = w * 2;
            long from = MemoryUtil.memAddress(out.level[i - 1]);
            out.level[i] = MemoryUtil.memAlloc(w * h * 4);
            long to = MemoryUtil.memAddress(out.level[i]);
            for (int y = 0; y < h; y++) {
               for (int x = 0; x < w; x++) {
                  long a = from + (y * 2L * row + x * 2L) * 4, b = a + row * 4L;
                  for (int k = 0; k < 4; k++) {
                     int sum = (MemoryUtil.memGetByte(a + k) & 255) + (MemoryUtil.memGetByte(a + 4 + k) & 255) + (MemoryUtil.memGetByte(b + k) & 255) + (MemoryUtil.memGetByte(b + 4 + k) & 255);
                     MemoryUtil.memPutByte(to++, (byte)(sum + 2 >> 2));
                  }
               }
            }
         }
         return out;
      }
   }
}