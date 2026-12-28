package yj.aetherfall;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public final class Hands {
   private static int start = -100;

   private Hands() {
   }

   /** Left button while a relic is held: strike instead of punching or mining. */
   static boolean attack(LocalPlayer player) {
      if (player.isSpectator() || Aetherfall.id(player.getMainHandItem()) == 0) {
         return false;
      }
      send(0);
      return true;
   }

   /** Right button: opens the job book or casts. True when the click is used up. */
   public static boolean use() {
      LocalPlayer player = Minecraft.getInstance().player;
      if (player == null || player.isSpectator()) {
         return false;
      }
      // whatever is in the hand, somebody of a town in front of the player is spoken to
      if (Minecraft.getInstance().hitResult instanceof net.minecraft.world.phys.EntityHitResult hit && hit.getEntity() instanceof net.minecraft.world.entity.npc.villager.Villager) {
         return false;
      }
      if (Travel.use(player)) {
         return true;
      }
      ItemStack held = player.getMainHandItem();
      if (held.getItem() instanceof Armory.Tome || held.isEmpty() && player.getOffhandItem().getItem() instanceof Armory.Tome) {
         AetherfallClient.ask(0);
         return true;
      }
      if (Aetherfall.id(held) != 0) {
         send(player.isShiftKeyDown() ? 2 : 1);
         return true;
      }
      return false;
   }

   static void tick(Minecraft minecraft) {
      Motion.tick();
      Readout.tick();
      if (minecraft.player == null) {
         start = -100;
         return;
      }
      while (AetherfallClient.FINISH.consumeClick()) {
         if (minecraft.gui.screen() == null) {
            send(3);
         }
      }
   }

   private static void send(int key) {
      LocalPlayer player = Minecraft.getInstance().player;
      int now = player.tickCount;
      if (Aetherfall.id(player.getMainHandItem()) != 0 && !player.isSpectator() && (now < start || now - start >= 3)
         && ClientPlayNetworking.canSend(Aetherfall.Stroke.TYPE)) {
         start = now;
         ClientPlayNetworking.send(new Aetherfall.Stroke(key));
      }
   }

   /** Draws the main hand weapon in its attack pose. False leaves the normal hand to the game. */
   public static boolean pose(ItemInHandRenderer renderer, ItemStack stack, PoseStack pose, SubmitNodeCollector collector, int light, float partial) {
      LocalPlayer player = Minecraft.getInstance().player;
      Motion.Action action = player == null ? null : Motion.current(player);
      if (action == null || Aetherfall.id(stack) != action.c.job()) {
         return false;
      }
      Moves.Pose move = action.sample(partial);
      boolean left = player.getMainArm() == HumanoidArm.LEFT;
      int side = left ? -1 : 1;
      pose.pushPose();
      pose.translate(side * (0.56 + move.x), -0.52 + move.y, -0.72 + move.z);
      pose.translate(0.0, -0.12, 0.0);
      pose.mulPose(Axis.ZP.rotationDegrees((float)(side * move.roll)));
      pose.mulPose(Axis.YP.rotationDegrees((float)(side * move.yaw)));
      pose.mulPose(Axis.XP.rotationDegrees((float)move.pitch));
      pose.translate(0.0, 0.12, 0.0);
      renderer.renderItem(player, stack, left ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, pose, collector, light);
      pose.popPose();
      return true;
   }
}
