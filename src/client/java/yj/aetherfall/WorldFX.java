package yj.aetherfall;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Slashes, glyphs and bolts: additive quads that never write depth, so overlapping light adds up. */
final class WorldFX {
   private static final RenderType GLOW = RenderType.create("aetherfall_glow", RenderSetup.builder(pipeline("glow", BlendFunction.LIGHTNING)).createRenderSetup());
   /** Ordinary paint, for shapes that must also show on bright ground. */
   private static final RenderType VEIL = RenderType.create("aetherfall_veil", RenderSetup.builder(pipeline("veil", BlendFunction.TRANSLUCENT)).createRenderSetup());

   private WorldFX() {
   }

   private static RenderPipeline pipeline(String name, BlendFunction blend) {
      RenderPipeline base = RenderPipelines.LIGHTNING;
      RenderPipeline.Builder builder = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
         .withLocation(Aetherfall.at("pipeline/" + name))
         .withVertexShader(base.getVertexShader())
         .withFragmentShader(base.getFragmentShader())
         .withVertexBinding(0, base.getVertexFormatBinding(0))
         .withPrimitiveTopology(base.getPrimitiveTopology())
         .withColorTargetState(new ColorTargetState(blend))
         .withDepthStencilState(new DepthStencilState(base.getDepthStencilState().depthTest(), false))
         .withCull(false);
      return RenderPipelines.register(builder.build());
   }

   /** Loads the class so the pipeline is registered before shaders are first compiled. */
   static void prepare() {
   }

   static RenderType glow() {
      return GLOW;
   }

   static RenderType veil() {
      return VEIL;
   }

   static void draw(LevelRenderContext context) {
      Minecraft minecraft = Minecraft.getInstance();
      if (Motion.fx.isEmpty() || minecraft.level == null) {
         return;
      }
      Vec3 camera = context.levelState().cameraRenderState.pos;
      float partial = Motion.partial();
      boolean firstPerson = minecraft.options.getCameraType().isFirstPerson();
      context.submitNodeCollector().submitCustomGeometry(context.poseStack(), GLOW, (pose, buffer) -> {
         Scene scene = new Scene(camera, (at, color, alpha) -> buffer
            .addVertex(pose, (float)(at.x - camera.x), (float)(at.y - camera.y), (float)(at.z - camera.z))
            .setColor(color >> 16 & 0xFF, color >> 8 & 0xFF, color & 0xFF, (int)(255.0 * Math.min(1.0, Math.max(0.0, alpha)))));
         for (Motion.Action action : Motion.fx) {
            Cue cue = action.c;
            if (cue.from().distanceToSqr(camera) > 2304.0 && cue.to().distanceToSqr(camera) > 2304.0) {
               continue;
            }
            Entity owner = minecraft.level.getEntity(cue.owner());
            Vec3 at = owner == null ? cue.from() : owner.getPosition(partial);
            scene.frame(cue, action.age(partial), at, owner == minecraft.player && firstPerson);
         }
      });
   }
}
