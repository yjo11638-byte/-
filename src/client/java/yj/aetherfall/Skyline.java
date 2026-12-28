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
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.concurrent.CompletableFuture;
import java.util.zip.InflaterInputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Util;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

/**
 * Towns on the horizon. The game only draws what is loaded, so a city would jump out of nothing a few streets ahead; this
 * draws its shape through the haze from far away, taken from the same plan the city is built from.
 */
final class Skyline {
   private static final VertexFormat FORM = VertexFormat.builder(0).addAttribute("Position", GpuFormat.RGB32_FLOAT).addAttribute("Color", GpuFormat.RGBA8_UNORM).build();
   private static final int STRIDE = 16;
   private static final RenderPipeline HAZE = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
      .withLocation(Aetherfall.at("pipeline/skyline"))
      .withVertexShader(Aetherfall.at("core/skyline"))
      .withFragmentShader(Aetherfall.at("core/skyline"))
      .withBindGroupLayout(BindGroupLayout.builder().withSampler("Lightmap").build())
      .withVertexBinding(0, FORM)
      .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
      .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
      .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true))
      .withCull(false)
      .build());
   /** Blocks between a player and the nearest wall of a town at which it is first seen. */
   private static final double REACH = 1600;
   /** Side of one cell. */
   private static final int CELL = 2;

   private static final Map<Integer, Skyline> all = new HashMap<>();
   private static final List<Waystone.Road> now = new ArrayList<>();
   private static Vec3 camera = Vec3.ZERO;

   private final CompletableFuture<Shape> reading;
   private GpuBuffer corners;
   private GpuBuffer order;
   private int count;
   private int foot;
   private boolean floats;

   private Skyline(int town, int turn) {
      reading = CompletableFuture.supplyAsync(() -> Shape.of(Towns.plan(town), turn), Util.backgroundExecutor());
   }

   static void prepare() {
   }

   static void clear() {
      now.clear();
      all.values().removeIf(skyline -> {
         if (skyline.corners == null) {
            return false;
         }
         skyline.corners.close();
         skyline.order.close();
         return true;
      });
   }

   /** Remembers which towns lie within sight for this frame. */
   static void look(Waystone.Road[] roads, Vec3 from) {
      now.clear();
      camera = from;
      double loaded = Minecraft.getInstance().options.getEffectiveRenderDistance() * 16 * 0.8;
      for (Waystone.Road road : roads) {
         double dx = Math.max(Math.max(road.x0() - from.x, from.x - road.x1()), 0), dz = Math.max(Math.max(road.z0() - from.z, from.z - road.z1()), 0);
         double fx = Math.max(from.x - road.x0(), road.x1() - from.x), fz = Math.max(from.z - road.z0(), road.z1() - from.z);
         if (dx * dx + dz * dz < REACH * REACH && fx * fx + fz * fz > loaded * loaded) {
            now.add(road);
         }
      }
   }

   private boolean ready() {
      if (corners == null && reading.isDone()) {
         Shape shape = reading.join();
         corners = RenderSystem.getDevice().createBuffer(() -> "skyline corners", GpuBuffer.USAGE_VERTEX, shape.corners);
         order = RenderSystem.getDevice().createBuffer(() -> "skyline order", GpuBuffer.USAGE_INDEX, shape.order);
         count = shape.order.capacity() / 4;
         foot = shape.low;
         floats = shape.plan.floats;
         MemoryUtil.memFree(shape.corners);
         MemoryUtil.memFree(shape.order);
      }
      return corners != null;
   }

   /** Called right after the solid things of the world. */
   static void draw() {
      if (now.isEmpty()) {
         return;
      }
      Minecraft minecraft = Minecraft.getInstance();
      RenderTarget screen = minecraft.gameRenderer.mainRenderTarget();
      for (Waystone.Road road : now) {
         Skyline skyline = all.computeIfAbsent(road.town() * 4 + road.turn(), key -> new Skyline(key / 4, key % 4));
         if (!skyline.ready() || skyline.count == 0) {
            continue;
         }
         CommandEncoder out = RenderSystem.getDevice().createCommandEncoder();
         Vector3f offset = new Vector3f((float)(road.x0() - camera.x), (float)(road.lift() - camera.y), (float)(road.z0() - camera.z));
         double dx = Math.max(Math.max(offset.x, -offset.x - road.x1() + road.x0()), 0), dz = Math.max(Math.max(offset.z, -offset.z - road.z1() + road.z0()), 0);
         float mist = skyline.floats ? 0 : (float)Math.min(1, Math.hypot(dx, dz) / 160);
         GpuBufferSlice moving = RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrixCopy(), new Vector4f(skyline.foot, 26, mist, 1), offset, new Matrix4f());
         try (RenderPass pass = out.createRenderPass(() -> "skyline", screen.getColorTextureView(), Optional.empty(), screen.getDepthTextureView(), OptionalDouble.empty())) {
            pass.setPipeline(HAZE);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", moving);
            pass.bindTexture("Lightmap", minecraft.gameRenderer.levelLightmap(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            pass.setVertexBuffer(0, skyline.corners.slice());
            pass.setIndexBuffer(skyline.order, IndexType.INT);
            pass.drawIndexed(skyline.count, 1, 0, 0, 0);
         }
      }
      now.clear();
   }

   private static final Map<net.minecraft.resources.Identifier, Integer> means = new java.util.concurrent.ConcurrentHashMap<>();

   /** What a block looks like from afar: the mean of its texture, so that nothing changes colour as somebody walks up to it. */
   private static int look(BlockState state) {
      int map = state.getMapColor(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).col;
      Minecraft game = Minecraft.getInstance();
      if (game == null || game.getModelManager() == null || game.getModelManager().getBlockStateModelSet() == null) {
         return map;
      }
      if (state.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)) {
         return 0x5C7A3A;
      }
      int mean = means.computeIfAbsent(game.getModelManager().getBlockStateModelSet().getParticleMaterial(state).sprite().contents().name(), Skyline::mean);
      if (mean < 0) {
         return map;
      }
      net.minecraft.client.color.block.BlockTintSource source = game.getBlockColors().getTintSource(state, 0);
      if (source == null) {
         return mean;
      }
      int tint = source.color(state);
      return (mean >> 16 & 255) * (tint >> 16 & 255) / 255 << 16 | (mean >> 8 & 255) * (tint >> 8 & 255) / 255 << 8 | (mean & 255) * (tint & 255) / 255;
   }

   private static int mean(net.minecraft.resources.Identifier sprite) {
      try (java.io.InputStream in = Minecraft.getInstance().getResourceManager().open(sprite.withPath(path -> "textures/" + path + ".png"));
         com.mojang.blaze3d.platform.NativeImage image = com.mojang.blaze3d.platform.NativeImage.read(in)) {
         long red = 0, green = 0, blue = 0, n = 0;
         for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
               int pixel = image.getPixel(x, y);
               if (pixel >>> 24 > 40) {
                  red += pixel >> 16 & 255;
                  green += pixel >> 8 & 255;
                  blue += pixel & 255;
                  n++;
               }
            }
         }
         return n == 0 ? -1 : (int)(red / n << 16 | green / n << 8 | blue / n);
      } catch (IOException e) {
         return -1;
      }
   }

   /** The town as coarse coloured columns, already turned the way it stands. */
   static final class Shape {
      ByteBuffer corners;
      ByteBuffer order;
      int quads;
      private float[] spot = new float[1 << 18];
      private int[] tint = new int[1 << 14];
      private final Towns.Plan plan;
      private final int turn, wide, deep, low;
      /** For every cell the solid parts of its highest column from the ground up: from, to, kind of block. */
      private final int[][] parts;
      /** For every cell what is drawn of it: from, to. */
      private final int[][] spans;
      private final int[] color;
      private final boolean[] glow;
      private final boolean[] leaf;

      static Shape of(Towns.Plan plan, int turn) {
         try {
            Shape shape = new Shape(plan, turn);
            shape.tops();
            shape.sides();
            shape.pack();
            return shape;
         } catch (IOException e) {
            throw new IllegalStateException("[aetherfall] damaged town " + plan.key, e);
         }
      }

      private Shape(Towns.Plan plan, int turn) throws IOException {
         this.plan = plan;
         this.turn = turn;
         wide = plan.sx / CELL;
         deep = plan.sz / CELL;
         parts = new int[wide * deep][];
         spans = new int[wide * deep][];
         BlockState[] states = plan.states[0];
         color = new int[states.length];
         glow = new boolean[states.length];
         leaf = new boolean[states.length];
         boolean[] water = new boolean[states.length];
         for (int i = 2; i < states.length; i++) {
            water[i] = !states[i].getFluidState().isEmpty() && states[i].getLightEmission() == 0;
            // creepers, grass and torches are too thin to be seen
            boolean thin = !water[i] && states[i].getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty();
            color[i] = thin ? 0 : Math.max(1, look(states[i]));
            glow[i] = states[i].getLightEmission() > 9;
            leaf[i] = states[i].getBlock() instanceof net.minecraft.world.level.block.LeavesBlock;
         }
         for (int cz = 0; cz < plan.sz / 16; cz++) {
            for (int cx = 0; cx < plan.sx / 16; cx++) {
               read(plan.chunks[cz * (plan.sx / 16) + cx], cx * 16, cz * 16, water);
            }
         }
         int edge = Integer.MAX_VALUE;
         for (int i = 0; i < parts.length; i++) {
            int x = i % wide, z = i / wide;
            if (parts[i] != null && (x == 0 || z == 0 || x == wide - 1 || z == deep - 1)) {
               edge = Math.min(edge, parts[i][parts[i].length - 2]);
            }
         }
         low = edge == Integer.MAX_VALUE ? plan.y0 : edge - 4;
         for (int i = 0; i < parts.length; i++) {
            spans[i] = parts[i] == null ? new int[0] : span(parts[i]);
         }
      }

      private void read(byte[] packed, int x0, int z0, boolean[] water) throws IOException {
         byte[] all;
         try (InflaterInputStream in = new InflaterInputStream(new ByteArrayInputStream(packed))) {
            all = in.readAllBytes();
         }
         int[] mine = new int[3 * 512];
         for (int i = 0, at = 0; i < 256; i++) {
            int runs = (all[at] & 255) << 8 | all[at + 1] & 255, y = plan.y0, n = 0, wet = Integer.MIN_VALUE;
            at += 2;
            for (int k = 0; k < runs; k++, at += 4) {
               int id = (all[at] & 255) << 8 | all[at + 1] & 255, size = (all[at + 2] & 255) << 8 | all[at + 3] & 255;
               if (id > 1 && color[id] != 0 && n < mine.length && !(leaf[id] && size > 8)) {
                  if (water[id]) {
                     wet = y + size;
                  } else {
                     mine[n] = y;
                     mine[n + 1] = y + size;
                     mine[n + 2] = id;
                     n += 3;
                  }
               }
               y += size;
            }
            if (n == 0 || mine[n - 2] < wet) {
               continue;
            }
            int cell = (z0 + i / 16) / CELL * wide + (x0 + i % 16) / CELL;
            if (parts[cell] == null || parts[cell][parts[cell].length - 2] < mine[n - 2]) {
               parts[cell] = Arrays.copyOf(mine, n);
            }
         }
      }

      /** On the ground everything below a roof counts as full; islands in the sky keep the air between their storeys. */
      private int[] span(int[] part) {
         int top = part[part.length - 2];
         if (!plan.floats) {
            return new int[] {Math.min(low, top - 4), top};
         }
         int[] out = new int[part.length];
         int n = 0;
         for (int i = 0; i < part.length; i += 3) {
            if (n > 0 && part[i] - out[n - 1] < 6) {
               out[n - 1] = part[i + 1];
            } else {
               out[n++] = part[i];
               out[n++] = part[i + 1];
            }
         }
         return Arrays.copyOf(out, n);
      }

      /** Colour of the block at this height, or of the next one below. */
      private int block(int cell, int y) {
         int[] part = parts[cell];
         int id = part[2];
         for (int i = 0; i < part.length && part[i] <= y; i += 3) {
            id = part[i + 2];
         }
         return id;
      }

      private int paint(int id, float shade) {
         int c = color[id];
         return (int)((c >> 16 & 255) * shade) | (int)((c >> 8 & 255) * shade) << 8 | (int)((c & 255) * shade) << 16 | (glow[id] ? 0xFF000000 : 0);
      }

      private void tops() {
         for (int z = 0; z < deep; z++) {
            for (int x = 0; x < wide; x++) {
               int cell = z * wide + x;
               for (int i = 0; i < spans[cell].length; i += 2) {
                  int top = spans[cell][i + 1], id = block(cell, top - 1);
                  boolean last = i + 2 == spans[cell].length;
                  if (last && x > 0 && same(cell - 1, top, id)) {
                     continue;                                  // part of the strip that began further left
                  }
                  int end = x + 1;
                  while (last && end < wide && same(z * wide + end, top, id)) {
                     end++;
                  }
                  quad(x, top, z, end, top, z, end, top, z + 1, x, top, z + 1, paint(id, 1));
                  if (plan.floats) {
                     int foot = spans[cell][i];
                     quad(x, foot, z, x + 1, foot, z, x + 1, foot, z + 1, x, foot, z + 1, paint(block(cell, foot), 0.5F));
                  }
               }
            }
         }
      }

      private boolean same(int cell, int top, int id) {
         int[] span = spans[cell];
         return span.length > 0 && span[span.length - 1] == top && block(cell, top - 1) == id;
      }

      private void sides() {
         for (int z = 0; z < deep; z++) {
            for (int x = 0; x < wide; x++) {
               int cell = z * wide + x;
               for (int way = 0; way < 4 && spans[cell].length > 0; way++) {
                  int nx = x + (way == 0 ? 1 : way == 1 ? -1 : 0), nz = z + (way == 2 ? 1 : way == 3 ? -1 : 0);
                  int[] next = nx < 0 || nz < 0 || nx >= wide || nz >= deep ? new int[0] : spans[nz * wide + nx];
                  for (int i = 0; i < spans[cell].length; i += 2) {
                     int from = spans[cell][i], to = spans[cell][i + 1];
                     for (int k = 0; k < next.length && from < to; k += 2) {
                        if (next[k + 1] <= from) {
                           continue;
                        }
                        if (next[k] > from) {
                           wall(cell, x, z, way, from, Math.min(to, next[k]));
                        }
                        from = next[k + 1];
                     }
                     if (from < to) {
                        wall(cell, x, z, way, from, to);
                     }
                  }
               }
            }
         }
      }

      private void wall(int cell, int x, int z, int way, int from, int to) {
         float shade = way < 2 ? 0.64F : 0.82F;
         for (int y = from; y < to;) {
            int id = block(cell, Math.min(to - 1, y + 2)), end = Math.min(to, y + 5);
            while (end < to && block(cell, Math.min(to - 1, end + 2)) == id) {
               end = Math.min(to, end + 5);
            }
            int c = paint(id, shade);
            switch (way) {
               case 0 -> quad(x + 1, y, z, x + 1, y, z + 1, x + 1, end, z + 1, x + 1, end, z, c);
               case 1 -> quad(x, y, z, x, y, z + 1, x, end, z + 1, x, end, z, c);
               case 2 -> quad(x, y, z + 1, x + 1, y, z + 1, x + 1, end, z + 1, x, end, z + 1, c);
               default -> quad(x, y, z, x + 1, y, z, x + 1, end, z, x, end, z, c);
            }
            y = end;
         }
      }

      private void quad(float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz, int c) {
         if (quads * 12 + 12 > spot.length) {
            spot = Arrays.copyOf(spot, spot.length * 2);
         }
         if (quads + 1 > tint.length) {
            tint = Arrays.copyOf(tint, tint.length * 2);
         }
         float[] all = {ax, ay, az, bx, by, bz, cx, cy, cz, dx, dy, dz};
         for (int i = 0; i < 12; i += 3) {
            float x = all[i] * CELL, z = all[i + 2] * CELL;
            spot[quads * 12 + i] = switch (turn) { case 0 -> x; case 1 -> plan.sz - z; case 2 -> plan.sx - x; default -> z; };
            spot[quads * 12 + i + 1] = all[i + 1];
            spot[quads * 12 + i + 2] = switch (turn) { case 0 -> z; case 1 -> x; case 2 -> plan.sz - z; default -> plan.sx - x; };
         }
         tint[quads++] = c;
      }

      private void pack() {
         corners = MemoryUtil.memAlloc(quads * 4 * STRIDE);
         order = MemoryUtil.memAlloc(quads * 6 * 4);
         for (int q = 0; q < quads; q++) {
            for (int i = 0; i < 4; i++) {
               corners.putFloat(spot[q * 12 + i * 3]).putFloat(spot[q * 12 + i * 3 + 1]).putFloat(spot[q * 12 + i * 3 + 2]);
               corners.put((byte)tint[q]).put((byte)(tint[q] >> 8)).put((byte)(tint[q] >> 16)).put((byte)(tint[q] >>> 24));
            }
            order.putInt(q * 4).putInt(q * 4 + 1).putInt(q * 4 + 2).putInt(q * 4).putInt(q * 4 + 2).putInt(q * 4 + 3);
         }
         corners.flip();
         order.flip();
         spot = null;
         tint = null;
      }
   }
}