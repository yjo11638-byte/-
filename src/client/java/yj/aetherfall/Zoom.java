package yj.aetherfall;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** A spyglass for the eye: hold the key to look closer, turn the wheel to choose how close. */
public final class Zoom {
   private static final double LEAST = 1.5, MOST = 30, FIRST = 4;
   static final KeyMapping KEY = new KeyMapping("key.aetherfall.zoom", 67, AetherfallClient.FINISH.getCategory());

   private static double power = FIRST;
   private static double now = 1;
   private static long last;

   private Zoom() {
   }

   private static boolean held() {
      Minecraft minecraft = Minecraft.getInstance();
      return KEY.isDown() && minecraft.player != null && minecraft.gui.screen() == null;
   }

   /** Called for every frame with the angle the game would show; returns the one to show instead. */
   public static float angle(float fov) {
      long time = System.nanoTime();
      double passed = Math.min(0.1, (time - last) / 1e9);
      last = time;
      double want = held() ? power : Talk.near() ? 1.16 : 1;
      now = Math.exp(Math.log(now) + (Math.log(want) - Math.log(now)) * (1 - Math.exp(-passed * 16)));
      if (Math.abs(now - want) < 0.002) {
         now = want;
      }
      if (now == 1) {
         if (!held()) {
            power = FIRST;
         }
         return fov;
      }
      return (float)Math.toDegrees(2 * Math.atan(Math.tan(Math.toRadians(fov) / 2) / now));
   }

   /** The closer the look, the slower the mouse, so that aiming stays as easy as before. */
   public static double calm(double turn) {
      return turn / now;
   }

   /** True when the wheel was meant for the spyglass and not for the hotbar. */
   public static boolean wheel(double turns) {
      if (!held()) {
         return false;
      }
      power = Math.max(LEAST, Math.min(MOST, power * Math.pow(1.25, Math.max(-3, Math.min(3, turns)))));
      return true;
   }

   static void hud(GuiGraphicsExtractor g, DeltaTracker delta) {
      if (now < 1.05 || !held()) {
         return;
      }
      Minecraft minecraft = Minecraft.getInstance();
      String text = String.format(java.util.Locale.ROOT, "%.1f×", now);
      int x = g.guiWidth() / 2 + 14, y = g.guiHeight() / 2 + 10;
      g.text(minecraft.font, text, x, y, (int)(210 * Math.min(1, (now - 1) * 2)) << 24 | 0xFFE3A0);
   }
}
