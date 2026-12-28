package yj.aetherfall;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.joml.Matrix4fStack;
import org.joml.Matrix4fc;

/**
 * Shader packs (Iris) paint the whole world anew and know nothing of the shaders of this mod: whatever those drew in the
 * middle of a frame would be lost. While a pack is in use, everything of ours that is not made of ordinary game parts is
 * kept back and laid over the finished picture, still hidden by whatever stands in front of it.
 */
public final class Late {
   private record Shape(PoseStack.Pose pose, RenderType type, SubmitNodeCollector.CustomGeometryRenderer what) {
   }

   private static final MethodHandle USED = ask("isShaderPackInUse"), SHADOW = ask("isRenderingShadowPass");
   private static final List<Shape> shapes = new ArrayList<>();
   private static StagedVertexBuffer buffer;

   private Late() {
   }

   private static MethodHandle ask(String question) {
      try {
         Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
         Object iris = api.getMethod("getInstance").invoke(null);
         return MethodHandles.publicLookup().findVirtual(api, question, MethodType.methodType(boolean.class)).bindTo(iris);
      } catch (ReflectiveOperationException | LinkageError missing) {
         return null;
      }
   }

   private static boolean is(MethodHandle question) {
      try {
         return question != null && (boolean)question.invokeExact();
      } catch (Throwable broken) {
         return false;
      }
   }

   /** Whether a shader pack paints the world right now. */
   static boolean on() {
      return is(USED);
   }

   /** Whether the pack is only looking from the sun, to find out where shadows fall. */
   static boolean shadow() {
      return is(SHADOW);
   }

   /** Light and paint without a texture; goes the usual way unless a pack is in use. */
   static void shape(SubmitNodeCollector out, PoseStack pose, RenderType type, SubmitNodeCollector.CustomGeometryRenderer what) {
      if (!on()) {
         out.submitCustomGeometry(pose, type, what);
      } else if (!shadow() && shapes.size() < 512) {
         shapes.add(new Shape(pose.last().copy(), type, what));
      }
   }

   /** The world is finished, the depth of it is still there, and the hand has not been drawn over it yet. */
   public static void draw(Matrix4fc view) {
      if (!on()) {
         shapes.clear();
         return;
      }
      Matrix4fStack stack = RenderSystem.getModelViewStack();
      stack.pushMatrix();
      stack.set(view);
      try {
         Skyline.draw();
         FoeMesh.draw();
         shapes();
      } finally {
         stack.popMatrix();
         shapes.clear();
      }
   }

   private static void shapes() {
      if (shapes.isEmpty()) {
         return;
      }
      if (buffer == null) {
         buffer = new StagedVertexBuffer(() -> "aetherfall late", 1 << 18);
      }
      // paint first, light over it
      shapes.sort((a, b) -> Boolean.compare(a.type == WorldFX.glow(), b.type == WorldFX.glow()));
      List<StagedVertexBuffer.Draw> draws = new ArrayList<>();
      List<RenderType> types = new ArrayList<>();
      for (Shape shape : shapes) {
         if (types.isEmpty() || types.getLast() != shape.type) {
            types.add(shape.type);
            draws.add(buffer.appendDraw(shape.type.format(), shape.type.primitiveTopology()));
         }
         shape.what.render(shape.pose, buffer.getVertexBuilder(draws.getLast()));
      }
      buffer.upload();
      for (int i = 0; i < draws.size(); i++) {
         StagedVertexBuffer.ExecuteInfo info = buffer.getExecuteInfo(draws.get(i));
         if (info != null) {
            types.get(i).prepare().drawFromBuffer(info);
         }
      }
      buffer.endFrame();
   }
}
