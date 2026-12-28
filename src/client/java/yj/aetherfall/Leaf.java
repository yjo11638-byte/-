package yj.aetherfall;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/** What every page of the mod shares: a sheet of fixed size in the middle of the screen, and the pens to write on it. */
abstract class Leaf extends Screen {
   static final int W = 432, H = 256;
   static final int TEXT = 0xFFE4EBFA, SOFT = 0xFF9AA8C8, GOLD = 0xFFFFE3A0, BLUE = 0xFF8FD8FF, GREEN = 0xFF9BF0A8, RED = 0xFFFF9A8A, DIM = 0xFF7C8AAE;
   private static final Identifier BUTTON = gui("button");

   final List<Spot> spots = new ArrayList<>();
   double mx;
   double my;
   List<Component> hint;
   ItemStack shown;

   record Spot(int x, int y, int w, int h, Runnable act) {
      boolean inside(double px, double py) {
         return px >= x && px < x + w && py >= y && py < y + h;
      }
   }

   Leaf(String title) {
      super(Component.literal(title));
   }

   static Identifier gui(String name) {
      return Aetherfall.at("textures/gui/" + name + ".png");
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   float size() {
      return Math.min(1.35F, Math.min((width - 8F) / W, (height - 8F) / H));
   }

   double ux(double x) {
      return (x - width * 0.5) / size() + W * 0.5;
   }

   double uy(double y) {
      return (y - height * 0.5) / size() + H * 0.5;
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
      if (event.button() == 0) {
         double x = ux(event.x()), y = uy(event.y());
         for (Spot spot : List.copyOf(spots)) {
            if (spot.inside(x, y)) {
               Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.2F, 0.35F));
               spot.act.run();
               return true;
            }
         }
      }
      return super.mouseClicked(event, twice);
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor g, int x, int y, float partial) {
      g.fill(0, 0, width, height, 0x90040610);
   }

   void txt(GuiGraphicsExtractor g, String text, int x, int y, int color) {
      g.text(font, text, x, y, color, false);
   }

   void mid(GuiGraphicsExtractor g, String text, int x, int y, int color) {
      g.text(font, text, x - font.width(text) / 2, y, color, false);
   }

   void fit(GuiGraphicsExtractor g, String text, int x, int y, int wide, int color, float most) {
      float s = Math.min(most, (float)wide / Math.max(1, font.width(text)));
      g.pose().pushMatrix();
      g.pose().translate(x, y);
      g.pose().scale(s, s);
      g.text(font, text, 0, 0, color, false);
      g.pose().popMatrix();
   }

   int wrap(GuiGraphicsExtractor g, String text, int x, int y, int wide, int color, int most) {
      List<FormattedCharSequence> rows = font.split(Component.literal(text), wide);
      for (int i = 0; i < Math.min(most, rows.size()); i++) {
         g.text(font, rows.get(i), x, y + i * 10, color, false);
      }
      return y + Math.min(most, rows.size()) * 10;
   }

   void pic(GuiGraphicsExtractor g, Identifier what, int x, int y, int w, int h, int u, int v, int sw, int sh, int tw, int th, int tint) {
      g.blit(RenderPipelines.GUI_TEXTURED, what, x, y, u, v, w, h, sw, sh, tw, th, tint);
   }

   boolean over(int x, int y, int w, int h) {
      return mx >= x && mx < x + w && my >= y && my < y + h;
   }

   void button(GuiGraphicsExtractor g, String text, int x, int y, int w, boolean on, Runnable act) {
      int row = !on ? 2 : over(x, y, w, 18) ? 1 : 0, half = w / 2;
      if (w > 96) {
         // a long one keeps its two ends and stretches the plain part between them
         pic(g, BUTTON, x, y, 14, 18, 0, row * 36, 28, 36, 192, 108, -1);
         pic(g, BUTTON, x + 14, y, w - 28, 18, 28, row * 36, 136, 36, 192, 108, -1);
         pic(g, BUTTON, x + w - 14, y, 14, 18, 164, row * 36, 28, 36, 192, 108, -1);
      } else {
         pic(g, BUTTON, x, y, half, 18, 0, row * 36, half * 2, 36, 192, 108, -1);
         pic(g, BUTTON, x + half, y, w - half, 18, 192 - (w - half) * 2, row * 36, (w - half) * 2, 36, 192, 108, -1);
      }
      int wide = font.width(text);
      if (wide > w - 10) {
         fit(g, text, x + 5, y + 6, w - 10, on ? GOLD : DIM, 1);
      } else {
         mid(g, text, x + w / 2, y + 5, on ? GOLD : DIM);
      }
      if (on) {
         spots.add(new Spot(x, y, w, 18, act));
      }
   }

   void bar(GuiGraphicsExtractor g, int x, int y, int w, int h, double part, int color) {
      g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF4A3A20);
      g.fill(x, y, x + w, y + h, 0xFF0A1024);
      int full = (int)Math.round(w * Math.max(0, Math.min(1, part)));
      if (full > 0) {
         g.fillGradient(x, y, x + full, y + h, 0xFF000000 | FoeHud.mix(color, 0xFFFFFF, 0.25), 0xFF000000 | FoeHud.mix(color, 0, 0.35));
      }
   }

   void item(GuiGraphicsExtractor g, ItemStack stack, int x, int y, float s) {
      g.pose().pushMatrix();
      g.pose().translate(x, y);
      g.pose().scale(s, s);
      g.item(stack, 0, 0);
      g.pose().popMatrix();
      if (over(x, y, (int)(16 * s), (int)(16 * s))) {
         shown = stack;
      }
   }

   void edge(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
      g.fill(x, y, x + w, y + 1, color);
      g.fill(x, y + h - 1, x + w, y + h, color);
      g.fill(x, y + 1, x + 1, y + h - 1, color);
      g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
   }
}
