package yj.aetherfall;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemStack;

/** Draws the Blender armour on whoever wears it, bone by bone, with cloth and wings that move. */
public final class GearView {
   private static final Map<String, FoeModel> models = new HashMap<>();

   private GearView() {
   }

   static FoeModel model(int set) {
      return models.computeIfAbsent(Gear.KINDS[set].key(), key -> FoeModel.load("gear/", key));
   }

   public static boolean covers(ItemStack stack) {
      return stack.getItem() instanceof Gear.Piece;
   }

   public static void draw(HumanoidModel<?> wearer, HumanoidRenderState state, PoseStack pose, SubmitNodeCollector out, int light) {
      piece(wearer, state, pose, out, light, state.chestEquipment);
      piece(wearer, state, pose, out, light, state.legsEquipment);
      piece(wearer, state, pose, out, light, state.feetEquipment);
      piece(wearer, state, pose, out, light, state.headEquipment);
   }

   private static void piece(HumanoidModel<?> wearer, HumanoidRenderState state, PoseStack pose, SubmitNodeCollector out, int light, ItemStack stack) {
      if (!(stack.getItem() instanceof Gear.Piece piece)) {
         return;
      }
      FoeModel model = model(piece.set);
      int overlay = LivingEntityRenderer.getOverlayCoords(state, 0);
      String prefix = Gear.PARTS[piece.part] + ".";
      double age = state.ageInTicks;
      float run = Math.min(1, state.walkAnimationSpeed);
      for (int bone = 0; bone < model.bones.length; bone++) {
         String name = model.bones[bone];
         if (!name.startsWith(prefix)) {
            continue;
         }
         boolean left = name.endsWith(".L");
         ModelPart part;
         float px = 0, py = 0;
         if (name.startsWith("helm")) {
            part = wearer.head;
         } else if (name.contains("arm")) {
            part = left ? wearer.leftArm : wearer.rightArm;
            px = left ? 5 : -5;
            py = 2;
         } else if (name.contains(".leg")) {
            part = left ? wearer.leftLeg : wearer.rightLeg;
            px = left ? 1.9F : -1.9F;
            py = 12;
         } else {
            part = wearer.body;
         }
         pose.pushPose();
         part.translateAndRotate(pose);
         // Blender stands on the ground looking forward, the game's body hangs from its neck and is turned over
         pose.translate(-px / 16, 1.5F - py / 16, 0);
         pose.scale(1, -1, -1);
         float rx = model.rest[bone * 3], ry = model.rest[bone * 3 + 1], rz = model.rest[bone * 3 + 2];
         float tip = 0, turn = 0, roll = 0;
         if (name.endsWith("cape")) {
            float flap = state instanceof AvatarRenderState avatar ? Math.max(-6, Math.min(32, avatar.capeFlap)) + Math.min(110, Math.max(0, avatar.capeLean)) * 0.62F : run * 46;
            tip = 4 + flap + run * 8 + (float)Math.sin(age * 0.08) * 1.8F + (float)Math.sin(age * 0.6) * run * 3;
            if (state.isCrouching) {
               tip += 22;
            }
            turn = state instanceof AvatarRenderState avatar ? Math.max(-20, Math.min(20, avatar.capeLean2)) * 0.5F : 0;
         } else if (name.contains("wing")) {
            float s = left ? 1 : -1;
            float beat = (float)Math.sin(age * (state.isFallFlying ? 0.5 : 0.07 + run * 0.10));
            turn = s * (4 + beat * (5 + run * 5) - run * 9);
            roll = s * beat * 3;
         } else if (name.endsWith("halo")) {
            pose.translate(0, (float)Math.sin(age * 0.07) * 0.012F, 0);
            roll = (float)Math.sin(age * 0.03) * 7;
         }
         if (tip != 0 || turn != 0 || roll != 0) {
            pose.translate(rx, ry, rz);
            pose.mulPose(Axis.YP.rotationDegrees(turn));
            pose.mulPose(Axis.XP.rotationDegrees(tip));
            pose.mulPose(Axis.ZP.rotationDegrees(roll));
            pose.translate(-rx, -ry, -rz);
         }
         int b = bone;
         out.submitCustomGeometry(pose, RenderTypes.entityCutout(model.texture), (at, buffer) -> model.bone(at, buffer, b, light, overlay, false));
         if (model.shines(b)) {
            out.submitCustomGeometry(pose, RenderTypes.eyes(model.texture), (at, buffer) -> model.bone(at, buffer, b, 0xF000F0, OverlayTexture.NO_OVERLAY, true));
         }
         pose.popPose();
      }
   }
}
