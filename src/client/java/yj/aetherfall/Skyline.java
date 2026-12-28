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
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

/**
 * Towns before their blocks are there. The game only draws what is loaded, so a city would jump out of nothing a few streets
 * ahead and be full of holes while it loads; this draws its shape, taken from the same plan the city is built from: through
 * the haze from far away, and in clear colours wherever the real blocks are still on their way.
 */
final class Skyline {
   private static final VertexFormat FORM = VertexFormat.builder(0).addAttribute("Position", GpuFormat.RGB32_FLOAT).addAttribute("Color", GpuFormat.RGBA8_UNORM).addAttribute("Light", GpuFormat.RGBA8_UNORM).build();
   private static final int STRIDE = 20;
   private static final RenderPipeline HAZE = pipeline("skyline", new ColorTargetState(BlendFunction.TRANSLUCENT));
   /** Only how far away everything is; keeps walls behind walls when a finished picture is painted over. */
   private static final RenderPipeline DEPTH = pipeline("skyline_depth", new ColorTargetState(Optional.empty(), GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_NONE));
   /** Blocks between a player and the nearest wall of a town at which it is first seen. */
   private static final double REACH = 1600;
   /** Side of one cell, and cells along one side of a chunk. */
   private static final int CELL = 2, SIDE = 16 / CELL;
   /** What is drawn of a chunk: nothing, the far shape over the last real blocks, or a stand-in for missing blocks. */
   private static final byte REAL = 0, FAR = 1, MISSING = 2;
   /** The game draws walls to the east and west, and to the north and south, a little darker than roofs. */
   private static final float EAST = 0.64F, SOUTH = 0.82F;

   private static final Map<Long, Skyline> all = new HashMap<>();
   private static final List<Waystone.Road> now = new ArrayList<>();
   private static Vec3 camera = Vec3.ZERO;

   private final CompletableFuture<Shape> reading = new CompletableFuture<>();
   private GpuBuffer corners;
   private GpuBuffer order;
   private int foot;
   private boolean floats;
   /** For every chunk of the plan the first square of its walls and roofs, then the first of its water and seams; one more at the end. */
   private int[] first;
   /** For every chunk of the plan which slabs of eight blocks hold a roof, counted from the bottom of the plan. */
   private long[] slabs;
   private int bottom;
   private byte[] state;
   private int[] since;
   private int turnOfScan;

   private static RenderPipeline pipeline(String name, ColorTargetState colour) {
      return RenderPipelines.register(RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
         .withLocation(Aetherfall.at("pipeline/" + name))
         .withVertexShader(Aetherfall.at("core/skyline"))
         .withFragmentShader(Aetherfall.at("core/skyline"))
         .withBindGroupLayout(BindGroupLayout.builder().withSampler("Lightmap").build())
         .withVertexBinding(0, FORM)
         .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
         .withColorTargetState(colour)
         .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true))
         .withCull(false)
         .build());
   }

   private Skyline(int town, int turn) {
      // not with the other work of the game: that queue is full exactly when a town has to be seen
      Thread reader = new Thread(() -> {
         try {
            reading.complete(Shape.of(Towns.plan(town), turn));
         } catch (RuntimeException | Error failure) {
            System.err.println("[aetherfall] no far view of town " + town + ": " + failure);
            reading.completeExceptionally(failure);
         }
      }, "aetherfall far view");
      reader.setDaemon(true);
      reader.start();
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

   private static Skyline of(Waystone.Road road) {
      return all.computeIfAbsent(road.town() * 4L + road.turn(), key -> new Skyline(road.town(), road.turn()));
   }

   /** Remembers which towns lie within sight for this frame. */
   static void look(Waystone.Road[] roads, Vec3 from) {
      if (Late.shadow()) {
         return;
      }
      now.clear();
      camera = from;
      for (Waystone.Road road : roads) {
         double dx = Math.max(Math.max(road.x0() - from.x, from.x - road.x1()), 0), dz = Math.max(Math.max(road.z0() - from.z, from.z - road.z1()), 0);
         if (dx * dx + dz * dz < REACH * REACH) {
            now.add(road);
            of(road);
         }
      }
   }

   private boolean ready() {
      if (corners == null && reading.isDone() && !reading.isCompletedExceptionally()) {
         Shape shape = reading.join();
         if (shape.corners == null) {
            return false;
         }
         corners = RenderSystem.getDevice().createBuffer(() -> "skyline corners", GpuBuffer.USAGE_VERTEX, shape.corners);
         order = RenderSystem.getDevice().createBuffer(() -> "skyline order", GpuBuffer.USAGE_INDEX, shape.order);
         foot = shape.low;
         floats = shape.plan.floats;
         bottom = shape.plan.y0;
         first = shape.first;
         slabs = shape.slabs;
         state = new byte[slabs.length];
         since = new int[slabs.length];
         Arrays.fill(state, MISSING);
         Arrays.fill(since, -1);
         MemoryUtil.memFree(shape.corners);
         MemoryUtil.memFree(shape.order);
         shape.corners = shape.order = null;
      }
      return corners != null;
   }

   /** Finds out where the real blocks can already be seen; a third of the town each frame. */
   private void scan(Waystone.Road road) {
      Minecraft minecraft = Minecraft.getInstance();
      ClientLevel level = minecraft.level;
      int sight = minecraft.options.getEffectiveRenderDistance() * 16, wide = road.x1() - road.x0() >> 4, deep = road.z1() - road.z0() >> 4;
      int planWide = road.turn() % 2 == 0 ? wide : deep, planDeep = road.turn() % 2 == 0 ? deep : wide;
      BlockPos.MutableBlockPos spot = new BlockPos.MutableBlockPos();
      turnOfScan = (turnOfScan + 1) % 3;
      for (int i = turnOfScan; i < wide * deep; i += 3) {
         int a = i % wide, b = i / wide;
         int plan = switch (road.turn()) {
            case 0 -> b * planWide + a;
            case 1 -> (planDeep - 1 - a) * planWide + b;
            case 2 -> (planDeep - 1 - b) * planWide + planWide - 1 - a;
            default -> a * planWide + planWide - 1 - b;
         };
         int x = road.x0() + a * 16, z = road.z0() + b * 16;
         double near = Math.hypot(Math.max(Math.max(x - camera.x, camera.x - x - 16), 0), Math.max(Math.max(z - camera.z, camera.z - z - 16), 0));
         double far = Math.hypot(Math.max(x + 16 - camera.x, camera.x - x), Math.max(z + 16 - camera.z, camera.z - z));
         if (near > sight || !level.getChunkSource().hasChunk(x >> 4, z >> 4)) {
            since[plan] = near > sight ? -1 : -2;
            state[plan] = MISSING;
            continue;
         }
         if (since[plan] < 0) {
            since[plan] = Motion.clock;
         }
         if (state[plan] == MISSING && !there(minecraft, spot, x + 8, z + 8, road.lift(), slabs[plan], Motion.clock - since[plan])) {
            continue;
         }
         state[plan] = far > sight * 0.72 ? FAR : REAL;
      }
   }

   /** What nobody can see is never built by the game, so after a while a part of the roofs is enough. */
   private boolean there(Minecraft minecraft, BlockPos.MutableBlockPos spot, int x, int z, int lift, long roofs, int age) {
      int built = 0, all = 0, last = Integer.MIN_VALUE;
      for (long left = roofs; left != 0; left &= left - 1) {
         int y = bottom + lift + Long.numberOfTrailingZeros(left) * 8 + 4;
         if (y >> 4 != last) {
            last = y >> 4;
            all++;
            built += minecraft.levelRenderer.isSectionCompiledAndVisible(spot.set(x, y, z)) ? 1 : 0;
         }
      }
      return built == all || built > 0 && age > 40 || age > 160;
   }

   /** Called right after the solid things of the world, or after a shader pack has finished the whole picture. */
   static void draw() {
      Minecraft minecraft = Minecraft.getInstance();
      if (now.isEmpty() || minecraft.level == null) {
         return;
      }
      RenderTarget screen = minecraft.gameRenderer.mainRenderTarget();
      boolean pack = Late.on();
      Matrix4f light = pack ? light(minecraft) : new Matrix4f();
      for (Waystone.Road road : now) {
         Skyline skyline = of(road);
         if (!skyline.ready()) {
            continue;
         }
         skyline.scan(road);
         int[] far = skyline.ranges(FAR), missing = skyline.ranges(MISSING);
         if (far.length + missing.length == 0) {
            continue;
         }
         CommandEncoder out = RenderSystem.getDevice().createCommandEncoder();
         Vector3f offset = new Vector3f((float)(road.x0() - camera.x), (float)(road.lift() - camera.y), (float)(road.z0() - camera.z));
         double dx = Math.max(Math.max(offset.x, -offset.x - road.x1() + road.x0()), 0), dz = Math.max(Math.max(offset.z, -offset.z - road.z1() + road.z0()), 0);
         float mist = skyline.floats ? 0 : (float)Math.min(1, Math.hypot(dx, dz) / 160);
         GpuBufferSlice[] moving = new GpuBufferSlice[2];
         for (int i = 0; i < 2; i++) {
            // the texture matrix carries what this shader wants to know: whether a pack is in use, and how far to step back
            Matrix4f extra = new Matrix4f(light).m00(pack ? 1 : 0).m01(i == 0 ? 0 : 2.5F).m02(road.turn() % 2 == 0 ? EAST : SOUTH).m03(road.turn() % 2 == 0 ? SOUTH : EAST);
            moving[i] = RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrixCopy(), new Vector4f(skyline.foot, 26, mist, i), offset, extra);
         }
         try (RenderPass pass = out.createRenderPass(() -> "skyline", screen.getColorTextureView(), Optional.empty(), screen.getDepthTextureView(), OptionalDouble.empty())) {
            for (int step = pack ? 0 : 1; step < 2; step++) {
               pass.setPipeline(step == 0 ? DEPTH : HAZE);
               RenderSystem.bindDefaultUniforms(pass);
               pass.bindTexture("Lightmap", minecraft.gameRenderer.levelLightmap(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
               pass.setVertexBuffer(0, skyline.corners.slice());
               pass.setIndexBuffer(skyline.order, IndexType.INT);
               for (int i = 0; i < 2; i++) {
                  pass.setUniform("DynamicTransforms", moving[i]);
                  int[] ranges = i == 0 ? far : missing;
                  for (int k = 0; k < ranges.length; k += 2) {
                     pass.drawIndexed((ranges[k + 1] - ranges[k]) * 6, 1, ranges[k] * 6, 0, 0);
                  }
               }
            }
         }
      }
      now.clear();
   }

   /** How far shader packs tilt the way of the sun to the south. */
   private static final double TILT = Math.toRadians(30);
   /** How many places on the way of the sun are known to be behind a roof or not. */
   private static final int PLACES = 16;

   /** Where the sun stands when this much of a half turn has passed since it rose. */
   private static Vector3f sun(double past) {
      double angle = (past - 0.5) * Math.PI;
      return new Vector3f((float)-Math.sin(angle), (float)(Math.cos(TILT) * Math.cos(angle)), (float)(Math.sin(TILT) * Math.cos(angle)));
   }

   /** What a shader pack would shine on these walls: the way to the light, its colour, and the colour of the sky. */
   private static Matrix4f light(Minecraft minecraft) {
      double turn = minecraft.gameRenderer.mainCamera().attributeProbe().getValue(net.minecraft.world.attribute.EnvironmentAttributes.SUN_ANGLE, 1.0F) / 180.0 + 0.5;
      double past = turn - 2 * Math.floor(turn / 2);
      boolean moon = past > 1;
      Vector3f way = sun(moon ? past - 1 : past);
      float height = moon ? -way.y : way.y, rain = minecraft.level.getRainLevel(1.0F);
      float up = smooth(0.0F, 0.42F, height), dawn = smooth(-0.16F, 0.12F, height), shine = smooth(0.0F, 0.07F, Math.abs(height)) * (1 - 0.92F * rain);
      Vector3f beam = moon ? new Vector3f(0.060F, 0.066F, 0.090F) : new Vector3f(1.55F, 0.62F, 0.21F).lerp(new Vector3f(1.95F, 1.72F, 1.45F), up);
      Vector3f sky = new Vector3f(0.050F, 0.052F, 0.076F).lerp(new Vector3f(0.40F, 0.21F, 0.13F), dawn).lerp(new Vector3f(0.25F, 0.31F, 0.40F), up).mul(1 - 0.35F * rain);
      beam.mul(shine);
      return new Matrix4f(0, 0, 0, 0, way.x, way.y, way.z, (float)((moon ? past - 1 : past) * (PLACES - 1)), beam.x, beam.y, beam.z, 1 - dawn, sky.x, sky.y, sky.z, 0);
   }

   private static float smooth(float from, float to, float x) {
      float t = Math.max(0, Math.min(1, (x - from) / (to - from)));
      return t * t * (3 - 2 * t);
   }

   /** The squares of all chunks in this state, neighbours joined: from, to, from, to. */
   private int[] ranges(byte wanted) {
      int[] out = new int[64];
      int n = 0;
      for (int i = 0; i < state.length; i++) {
         // water shows only close by; from afar its edge would be a line in the sea
         int from = first[i * 2], to = wanted == MISSING && since[i] != -1 ? first[i * 2 + 2] : first[i * 2 + 1];
         if (state[i] != wanted || from == to) {
            continue;
         }
         if (n > 0 && out[n - 1] == from) {
            out[n - 1] = to;
         } else {
            if (n + 2 > out.length) {
               out = Arrays.copyOf(out, n * 2);
            }
            out[n++] = from;
            out[n++] = to;
         }
      }
      return Arrays.copyOf(out, n);
   }

   /** How many chunks of the towns in sight are still stand-ins; for tests. */
   static String missing() {
      int n = 0, of = 0;
      for (Skyline skyline : all.values()) {
         for (int i = 0; skyline.state != null && i < skyline.state.length; i++) {
            n += skyline.state[i] == MISSING ? 1 : 0;
            of++;
         }
      }
      return n + " of " + of;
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
      if (state.is(net.minecraft.world.level.block.Blocks.WATER)) {
         return 0x3A5FA8;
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
      /** For every chunk of the plan where its walls and roofs begin, and where its water does. */
      final int[] first;
      /** For every chunk of the plan the slabs of eight blocks in which a roof ends. */
      final long[] slabs;
      private float[] spot = new float[1 << 18];
      private int[] tint = new int[1 << 14];
      /** Which way every square looks: 0 to 3 as in {@link #side}, 4 up, 5 down. */
      private byte[] facing = new byte[1 << 14];
      private int[] lit;
      private final Towns.Plan plan;
      private final int turn, wide, deep, low;
      /** For every cell what is solid in any of its columns, from the ground up: from, to, kind of block. */
      private final int[][] parts;
      /** For every cell what is drawn of it: from, to. */
      private final int[][] spans;
      private final int[] color;
      private final boolean[] glow;
      private final boolean[] leaf;
      /** For every cell the top of the water in it and what kind of water, or 0. */
      private final int[] pool;

      static Shape of(Towns.Plan plan, int turn) {
         try {
            Shape shape = new Shape(plan, turn);
            int wide = plan.sx / 16;
            for (int i = 0; i < shape.slabs.length; i++) {
               int x = i % wide * SIDE, z = i / wide * SIDE;
               shape.first[i * 2] = shape.quads;
               shape.tops(x, z);
               shape.sides(x, z);
               shape.first[i * 2 + 1] = shape.quads;
               shape.water(x, z);
               shape.seams(x, z);
            }
            shape.first[shape.slabs.length * 2] = shape.quads;
            shape.light();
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
         pool = new int[wide * deep];
         slabs = new long[plan.sx / 16 * (plan.sz / 16)];
         first = new int[slabs.length * 2 + 1];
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
            int runs = (all[at] & 255) << 8 | all[at + 1] & 255, y = plan.y0, n = 0, wet = Integer.MIN_VALUE, kind = 0;
            at += 2;
            for (int k = 0; k < runs; k++, at += 4) {
               int id = (all[at] & 255) << 8 | all[at + 1] & 255, size = (all[at + 2] & 255) << 8 | all[at + 3] & 255;
               if (id > 1 && color[id] != 0 && n < mine.length && !(leaf[id] && size > 8)) {
                  if (water[id]) {
                     wet = y + size;
                     kind = id;
                  } else {
                     mine[n] = y;
                     mine[n + 1] = y + size;
                     mine[n + 2] = id;
                     n += 3;
                  }
               }
               y += size;
            }
            int cell = (z0 + i / 16) / CELL * wide + (x0 + i % 16) / CELL;
            if (n == 0 || mine[n - 2] < wet) {
               if (kind != 0) {
                  pool[cell] = wet << 16 | kind;
               }
               continue;
            }
            int[] column = Arrays.copyOf(mine, n);
            parts[cell] = parts[cell] == null ? column : merge(parts[cell], column);
         }
      }

      /** Everything that is solid in one column or the other. */
      private static int[] merge(int[] a, int[] b) {
         int[] out = new int[a.length + b.length + 3];
         int n = 0, i = 0, k = 0, y = Math.min(a[0], b[0]);
         while (i < a.length || k < b.length) {
            if (i < a.length && a[i + 1] <= y) {
               i += 3;
            } else if (k < b.length && b[k + 1] <= y) {
               k += 3;
            } else {
               int id, end;
               if (i < a.length && a[i] <= y) {
                  id = a[i + 2];
                  end = a[i + 1];
               } else if (k < b.length && b[k] <= y) {
                  id = b[k + 2];
                  end = i < a.length ? Math.min(b[k + 1], a[i]) : b[k + 1];
               } else {
                  y = Math.min(i < a.length ? a[i] : Integer.MAX_VALUE, k < b.length ? b[k] : Integer.MAX_VALUE);
                  continue;
               }
               if (n > 0 && out[n - 2] == y && out[n - 1] == id) {
                  out[n - 2] = end;
               } else {
                  if (n + 3 > out.length) {
                     out = Arrays.copyOf(out, n * 2);
                  }
                  out[n] = y;
                  out[n + 1] = end;
                  out[n + 2] = id;
                  n += 3;
               }
               y = end;
            }
         }
         return Arrays.copyOf(out, n);
      }

      /** Rooms count as full; whatever hangs far above the ground, like the rings around the towers, keeps the air below it. */
      private int[] span(int[] part) {
         int[] out = new int[part.length];
         int n = 0;
         for (int i = 0; i < part.length; i += 3) {
            if (n > 0 && part[i] - out[n - 1] < (plan.floats ? 6 : 9)) {
               out[n - 1] = part[i + 1];
            } else {
               out[n++] = part[i];
               out[n++] = part[i + 1];
            }
         }
         if (!plan.floats) {
            out[0] = Math.min(low, out[1] - 4);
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

      private void water(int x0, int z0) {
         for (int z = z0; z < z0 + SIDE; z++) {
            for (int x = x0; x < x0 + SIDE; x++) {
               int cell = z * wide + x, end = x + 1;
               if (pool[cell] == 0 || plan.floats || x > x0 && pool[cell - 1] == pool[cell]) {
                  continue;
               }
               while (end < x0 + SIDE && pool[z * wide + end] == pool[cell]) {
                  end++;
               }
               float top = (pool[cell] >> 16) - 0.12F;
               quad(x, top, z, end, top, z, end, top, z + 1, x, top, z + 1, paint(pool[cell] & 0xFFFF, 1), 4);
            }
         }
      }

      private void tops(int x0, int z0) {
         for (int z = z0; z < z0 + SIDE; z++) {
            for (int x = x0; x < x0 + SIDE; x++) {
               int cell = z * wide + x;
               for (int i = 0; i < spans[cell].length; i += 2) {
                  int top = spans[cell][i + 1], id = block(cell, top - 1);
                  boolean last = i + 2 == spans[cell].length;
                  if (last || plan.floats) {
                     slabs[z0 / SIDE * (wide / SIDE) + x0 / SIDE] |= 1L << Math.max(0, Math.min(63, top - 1 - plan.y0 >> 3));
                  }
                  if (last && x > x0 && same(cell - 1, top, id)) {
                     continue;                                  // part of the strip that began further left
                  }
                  int end = x + 1;
                  while (last && end < x0 + SIDE && same(z * wide + end, top, id)) {
                     end++;
                  }
                  quad(x, top, z, end, top, z, end, top, z + 1, x, top, z + 1, paint(id, 1), 4);
                  if (plan.floats || i > 0) {
                     int foot = spans[cell][i];
                     quad(x, foot, z, x + 1, foot, z, x + 1, foot, z + 1, x, foot, z + 1, paint(block(cell, foot), 0.5F), 5);
                  }
               }
            }
         }
      }

      private boolean same(int cell, int top, int id) {
         int[] span = spans[cell];
         return span.length > 0 && span[span.length - 1] == top && block(cell, top - 1) == id;
      }

      private void sides(int x0, int z0) {
         for (int z = z0; z < z0 + SIDE; z++) {
            for (int x = x0; x < x0 + SIDE; x++) {
               for (int way = 0; way < 4; way++) {
                  side(x, z, way);
               }
            }
         }
      }

      /** The walls of the chunks around that face this one: real blocks leave them out where they expect this chunk to be. */
      private void seams(int x0, int z0) {
         for (int i = 0; i < SIDE; i++) {
            side(x0 - 1, z0 + i, 0);
            side(x0 + SIDE, z0 + i, 1);
            side(x0 + i, z0 - 1, 2);
            side(x0 + i, z0 + SIDE, 3);
         }
      }

      /** Everything of this cell that the next one in this direction does not cover. */
      private void side(int x, int z, int way) {
         if (x < 0 || z < 0 || x >= wide || z >= deep) {
            return;
         }
         int cell = z * wide + x, nx = x + (way == 0 ? 1 : way == 1 ? -1 : 0), nz = z + (way == 2 ? 1 : way == 3 ? -1 : 0);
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

      private boolean solid(int cell, int y) {
         for (int i = 0; i < parts[cell].length; i += 3) {
            if (parts[cell][i] <= y && y < parts[cell][i + 1]) {
               return true;
            }
         }
         return false;
      }

      /** Below the edge of a roof one sees the wall behind it, not the grass at its foot. */
      private int skin(int cell, int x, int z, int way, int y) {
         int dx = way == 0 ? -1 : way == 1 ? 1 : 0, dz = way == 2 ? -1 : way == 3 ? 1 : 0;
         for (int i = 0; i < 4; i++, x += dx, z += dz) {
            if (x < 0 || z < 0 || x >= wide || z >= deep || parts[z * wide + x] == null) {
               break;
            }
            if (solid(z * wide + x, y)) {
               return block(z * wide + x, y);
            }
         }
         int[] part = parts[cell];
         for (int i = 0; i < part.length; i += 3) {
            if (part[i] > y) {
               return part[i + 2];
            }
         }
         return block(cell, y);
      }

      private void wall(int cell, int x, int z, int way, int from, int to) {
         float shade = way < 2 ? EAST : SOUTH;
         for (int y = from; y < to;) {
            int id = skin(cell, x, z, way, Math.min(to - 1, y + 2)), end = Math.min(to, y + 5);
            while (end < to && end - y < 15 && skin(cell, x, z, way, Math.min(to - 1, end + 2)) == id) {
               end = Math.min(to, end + 5);
            }
            int c = paint(id, shade);
            switch (way) {
               case 0 -> quad(x + 1, y, z, x + 1, y, z + 1, x + 1, end, z + 1, x + 1, end, z, c, 0);
               case 1 -> quad(x, y, z, x, y, z + 1, x, end, z + 1, x, end, z, c, 1);
               case 2 -> quad(x, y, z + 1, x + 1, y, z + 1, x + 1, end, z + 1, x, end, z + 1, c, 2);
               default -> quad(x, y, z, x + 1, y, z, x + 1, end, z, x, end, z, c, 3);
            }
            y = end;
         }
      }

      private void quad(float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz, int c, int way) {
         if (quads * 12 + 12 > spot.length) {
            spot = Arrays.copyOf(spot, spot.length * 2);
         }
         if (quads + 1 > tint.length) {
            tint = Arrays.copyOf(tint, tint.length * 2);
            facing = Arrays.copyOf(facing, facing.length * 2);
         }
         float[] all = {ax, ay, az, bx, by, bz, cx, cy, cz, dx, dy, dz};
         for (int i = 0; i < 12; i += 3) {
            float x = all[i] * CELL, z = all[i + 2] * CELL;
            spot[quads * 12 + i] = switch (turn) { case 0 -> x; case 1 -> plan.sz - z; case 2 -> plan.sx - x; default -> z; };
            spot[quads * 12 + i + 1] = all[i + 1];
            spot[quads * 12 + i + 2] = switch (turn) { case 0 -> z; case 1 -> x; case 2 -> plan.sz - z; default -> plan.sx - x; };
         }
         facing[quads] = (byte)way;
         tint[quads++] = c;
      }

      /** Works out for every corner how much of the sky it sees and from where the sun reaches it. */
      private void light() {
         lit = new int[quads * 4];
         int peak = 0;
         for (int[] span : spans) {
            peak = Math.max(peak, span.length == 0 ? 0 : span[span.length - 1]);
         }
         float[][] ways = new float[PLACES][];
         for (int i = 0; i < PLACES; i++) {
            Vector3f to = sun(i / (PLACES - 1.0));
            float x = switch (turn) { case 0 -> to.x; case 1 -> to.z; case 2 -> -to.x; default -> -to.z; };
            float z = switch (turn) { case 0 -> to.z; case 1 -> -to.x; case 2 -> -to.z; default -> to.x; };
            float flat = Math.max(0.05F, (float)Math.hypot(x, z));
            ways[i] = new float[] {x / flat, z / flat, Math.max(0.02F, to.y) / flat * CELL};
         }
         int highest = peak;
         Thread[] help = new Thread[3];
         for (int i = 0; i < help.length; i++) {
            int from = (int)((long)quads * i / help.length), to = (int)((long)quads * (i + 1) / help.length);
            help[i] = new Thread(() -> light(from, to, ways, highest), "aetherfall far light");
            help[i].setDaemon(true);
            help[i].start();
         }
         try {
            for (Thread each : help) {
               each.join();
            }
         } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
         }
      }

      private static final float[] STEPS = {1, 2, 3, 4, 5, 6.5F, 8, 10, 13, 17, 22, 29, 38, 50, 66, 86};

      private void light(int from, int to, float[][] ways, int peak) {
         float[] px = new float[4], py = new float[4], pz = new float[4];
         for (int q = from; q < to; q++) {
            float mx = 0, my = 0, mz = 0;
            for (int i = 0; i < 4; i++) {
               float x = spot[q * 12 + i * 3], z = spot[q * 12 + i * 3 + 2];
               px[i] = switch (turn) { case 0 -> x; case 1 -> z; case 2 -> plan.sx - x; default -> plan.sx - z; } / CELL;
               pz[i] = switch (turn) { case 0 -> z; case 1 -> plan.sz - x; case 2 -> plan.sz - z; default -> x; } / CELL;
               py[i] = spot[q * 12 + i * 3 + 1];
               mx += px[i] / 4;
               my += py[i] / 4;
               mz += pz[i] / 4;
            }
            int way = facing[q];
            float ox = way == 0 ? 0.3F : way == 1 ? -0.3F : 0, oz = way == 2 ? 0.3F : way == 3 ? -0.3F : 0, oy = way == 4 ? 0.4F : way == 5 ? -0.6F : 0;
            for (int i = 0; i < 4; i++) {
               // a corner exactly between two houses belongs to neither
               float x = px[i] + ox + Math.signum(mx - px[i]) * 0.35F, z = pz[i] + oz + Math.signum(mz - pz[i]) * 0.35F, y = py[i] + oy + Math.signum(my - py[i]) * 0.8F;
               int mask = 0;
               for (int k = 0; k < ways.length; k++) {
                  float[] w = ways[k];
                  if (way < 4 && (w[0] * ox + w[1] * oz) <= 0 || way == 5 || !blocked(x, y, z, w, peak)) {
                     mask |= 1 << k;
                  }
               }
               lit[q * 4 + i] = mask | Math.round(open(x, y, z, ox, oz, way) * 255) << 16;
            }
         }
      }

      private boolean blocked(float x, float y, float z, float[] w, int peak) {
         for (float step : STEPS) {
            float at = y + w[2] * step;
            int cx = (int)Math.floor(x + w[0] * step), cz = (int)Math.floor(z + w[1] * step);
            if (at >= peak || cx < 0 || cz < 0 || cx >= wide || cz >= deep) {
               return false;
            }
            int[] span = spans[cz * wide + cx];
            for (int i = 0; i < span.length; i += 2) {
               if (span[i] <= at && at < span[i + 1]) {
                  return true;
               }
            }
         }
         return false;
      }

      /** Share of the sky that is not hidden by what stands around. */
      private float open(float x, float y, float z, float ox, float oz, int way) {
         if (way == 5) {
            return 0.35F;
         }
         float sum = 0, all = 0;
         for (int k = 0; k < 8; k++) {
            float dx = (float)Math.cos(k * Math.PI / 4 + 0.2), dz = (float)Math.sin(k * Math.PI / 4 + 0.2), part = way == 4 ? 1 : (dx * ox + dz * oz) / 0.3F;
            if (part <= 0.05F) {
               continue;
            }
            float steep = 0;
            for (int i = 0; i < 9; i += 2) {
               int cx = (int)Math.floor(x + dx * STEPS[i]), cz = (int)Math.floor(z + dz * STEPS[i]);
               if (cx < 0 || cz < 0 || cx >= wide || cz >= deep) {
                  break;
               }
               int[] span = spans[cz * wide + cx];
               for (int j = 0; j < span.length; j += 2) {
                  // what hangs high above lets the light in below it
                  if (span[j + 1] > y && span[j] <= y + STEPS[i] * CELL) {
                     steep = Math.max(steep, (span[j + 1] - y) / (STEPS[i] * CELL));
                  }
               }
            }
            sum += part * (1 - steep / (float)Math.sqrt(1 + steep * steep));
            all += part;
         }
         return sum / Math.max(0.01F, all);
      }

      private void pack() {
         corners = MemoryUtil.memAlloc(quads * 4 * STRIDE);
         order = MemoryUtil.memAlloc(quads * 6 * 4);
         for (int q = 0; q < quads; q++) {
            for (int i = 0; i < 4; i++) {
               corners.putFloat(spot[q * 12 + i * 3]).putFloat(spot[q * 12 + i * 3 + 1]).putFloat(spot[q * 12 + i * 3 + 2]);
               corners.put((byte)tint[q]).put((byte)(tint[q] >> 8)).put((byte)(tint[q] >> 16)).put((byte)(tint[q] >>> 24));
               int light = lit[q * 4 + i];
               corners.put((byte)light).put((byte)(light >> 8)).put((byte)(light >> 16)).put((byte)0);
            }
            order.putInt(q * 4).putInt(q * 4 + 1).putInt(q * 4 + 2).putInt(q * 4).putInt(q * 4 + 2).putInt(q * 4 + 3);
         }
         corners.flip();
         order.flip();
         spot = null;
         tint = null;
         facing = null;
         lit = null;
      }
   }
}