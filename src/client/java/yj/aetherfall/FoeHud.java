package yj.aetherfall;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.network.chat.Component;

/** Boss bar, the card that names a boss when it wakes, and the card for a victory. */
public final class FoeHud {
   private static final int WIDE = 250;
   private static final Map<UUID, float[]> drained = new HashMap<>();
   private static final Map<Integer, Integer> met = new HashMap<>();
   private static boolean shifted;
   private static int card = -1;
   private static int cardAt;
   private static int won = -1;
   private static int wonAt;
   private static int wonTime;
   private static int angry = -1;
   private static int angryAt;

   private FoeHud() {
   }

   static void meet(int number) {
      card = number;
      cardAt = Motion.clock;
      met.put(number, Motion.clock);
   }

   static void anger(int number) {
      angry = number;
      angryAt = Motion.clock;
   }

   static void fell(int number) {
      won = number;
      wonAt = Motion.clock;
      wonTime = met.containsKey(number) ? Motion.clock - met.remove(number) : -1;
      card = -1;
   }

   private static int alpha(double a, int color) {
      return (int)(255 * Math.max(0, Math.min(1, a))) << 24 | color & 0xFFFFFF;
   }

   static void scaled(GuiGraphicsExtractor g, Component text, float x, float y, float size, int color, boolean centre) {
      Font font = Minecraft.getInstance().font;
      if ((color >>> 24) < 5) {
         return;
      }
      g.pose().pushMatrix();
      g.pose().translate(x, y);
      g.pose().scale(size, size);
      g.text(font, text, centre ? -font.width(text) / 2 : 0, 0, color);
      g.pose().popMatrix();
   }

   /** Draws the bars of our bosses and returns the rest for the game to draw. */
   public static Collection<LerpingBossEvent> bars(Collection<LerpingBossEvent> events, GuiGraphicsExtractor g) {
      List<LerpingBossEvent> rest = new ArrayList<>();
      int y = 8;
      for (LerpingBossEvent event : events) {
         int number = FoeView.named(event.getName().getString());
         if (number < 0) {
            rest.add(event);
         } else if (number == card && Motion.clock - cardAt < 70) {
            // the card names it first
            continue;
         } else if (y < g.guiHeight() / 3) {
            bar(g, event, number, y);
            y += 34;
         }
      }
      shifted = y > 8 && !rest.isEmpty();
      if (shifted) {
         g.pose().pushMatrix();
         g.pose().translate(0, y - 4);
      }
      drained.keySet().removeIf(id -> events.stream().noneMatch(event -> event.getId().equals(id)));
      return rest;
   }

   public static void done(GuiGraphicsExtractor g) {
      if (shifted) {
         g.pose().popMatrix();
         shifted = false;
      }
   }

   private static void bar(GuiGraphicsExtractor g, LerpingBossEvent event, int number, int y) {
      Foes.Kind kind = Foes.ALL[number];
      int wide = Math.min(WIDE, g.guiWidth() - 230), x = g.guiWidth() / 2 - wide / 2, by = y + 13;
      float hp = event.getProgress();
      float[] slow = drained.computeIfAbsent(event.getId(), id -> new float[] {hp, Motion.clock});
      float dt = Math.max(0, Math.min(5, Motion.clock + Motion.partial() - slow[1]));
      slow[1] = Motion.clock + Motion.partial();
      slow[0] = hp >= slow[0] ? hp : Math.max(hp, slow[0] - dt * Math.max(0.004F, (slow[0] - hp) * 0.09F));
      boolean rage = FoeView.raging(number);
      double beat = rage ? 0.75 + 0.25 * Math.sin((Motion.clock + Motion.partial()) * 0.35) : 1;
      scaled(g, Component.literal(kind.name()), g.guiWidth() / 2F, y, 1, 0xFFFFF2D8, true);
      g.fill(x - 2, by - 2, x + wide + 2, by + 9, 0xE0100C14);
      g.fill(x - 1, by - 1, x + wide + 1, by + 8, 0xFFB08A48);
      g.fill(x, by, x + wide, by + 7, 0xFF1C1218);
      int full = Math.round(wide * hp), late = Math.round(wide * slow[0]);
      if (late > full) {
         g.fill(x + full, by, x + late, by + 7, 0xFFF5E6C0);
      }
      if (full > 0) {
         int c = mix(kind.color(), 0xFF2A14, rage ? 0.45 : 0);
         g.fillGradient(x, by, x + full, by + 7, 0xFF000000 | mix(c, 0xFFFFFF, 0.28 * beat), 0xFF000000 | mix(c, 0x000000, 0.45));
         g.fill(x, by, x + full, by + 1, 0x70FFFFFF);
      }
      // half of the bar is where the fight turns
      g.fill(x + wide / 2, by, x + wide / 2 + 1, by + 7, 0xC0100C14);
   }

   static int mix(int a, int b, double t) {
      int out = 0;
      for (int shift = 0; shift <= 16; shift += 8) {
         int p = a >> shift & 0xFF, q = b >> shift & 0xFF;
         out |= (int)Math.round(p + (q - p) * t) << shift;
      }
      return out;
   }

   private static double ease(double t) {
      t = Math.max(0, Math.min(1, t));
      return 1 - (1 - t) * (1 - t) * (1 - t);
   }

   static void hud(GuiGraphicsExtractor g, DeltaTracker delta) {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.level == null || minecraft.player == null) {
         return;
      }
      double now = Motion.clock + delta.getGameTimeDeltaPartialTick(false);
      int w = g.guiWidth(), h = g.guiHeight();
      if (angry >= 0) {
         double t = (now - angryAt) / 34;
         if (t >= 1) {
            angry = -1;
         } else {
            double a = t < 0.15 ? t / 0.15 : 1 - (t - 0.15) / 0.85;
            g.fillGradient(0, 0, w, h / 4, alpha(0.42 * a, 0xB01408), alpha(0, 0xB01408));
            g.fillGradient(0, h * 3 / 4, w, h, alpha(0, 0xB01408), alpha(0.42 * a, 0xB01408));
            scaled(g, Component.literal("격노"), w / 2F, h * 0.24F, (float)(3.2 - 0.9 * ease(t * 4)), alpha(a * 1.4, 0xFF5A3C), true);
            scaled(g, Component.literal("새로운 기술을 조심하세요"), w / 2F, h * 0.24F + 30, 1, alpha(a * 1.4, 0xF0D0B8), true);
         }
      }
      if (card >= 0) {
         double age = now - cardAt;
         if (age > 96) {
            card = -1;
         } else {
            name(g, Foes.ALL[card], age, w, h);
         }
      }
      if (won >= 0) {
         double age = now - wonAt - 24;
         if (age > 110) {
            won = -1;
         } else if (age > 0) {
            victory(g, Foes.ALL[won], age, w, h);
         }
      }
   }

   private static void name(GuiGraphicsExtractor g, Foes.Kind kind, double age, int w, int h) {
      double in = ease((age - 6) / 16), out = Math.max(0, Math.min(1, (96 - age) / 18)), a = Math.min(in, out);
      int bars = (int)(h * 0.085 * Math.min(ease(age / 12), out));
      g.fill(0, 0, w, bars, 0xFF000000);
      g.fill(0, h - bars, w, h, 0xFF000000);
      float x = w * 0.5F, y = h * 0.62F;
      int half = (int)(w * 0.36 * in);
      band(g, (int)x, (int)y - 12, half, 58, alpha(0.66 * a, 0x08060C));
      line(g, (int)x, (int)y - 12, half, alpha(a, kind.color()));
      line(g, (int)x, (int)y + 45, half, alpha(a, kind.color()));
      scaled(g, Component.literal(kind.place()), x, y - 4, 1, alpha(a, 0xD8C8A8), true);
      scaled(g, Component.literal(kind.name()), x, y + 9, 2.2F, alpha(a, mix(kind.color(), 0xFFFFFF, 0.55)), true);
      scaled(g, Component.literal("권장 레벨 " + kind.level()), x, y + 33, 1, alpha(a * 0.9, 0xB8B0A8), true);
   }

   private static void victory(GuiGraphicsExtractor g, Foes.Kind kind, double age, int w, int h) {
      double in = ease(age / 14), out = Math.max(0, Math.min(1, (110 - age) / 20)), a = Math.min(in, out);
      float x = w * 0.5F, y = h * 0.30F;
      int half = (int)(w * 0.34 * in);
      band(g, (int)x, (int)y - 10, half, 62, alpha(0.58 * a, 0x0A0806));
      line(g, (int)x, (int)y - 10, half, alpha(a, 0xE8C36A));
      line(g, (int)x, (int)y + 51, half, alpha(a, 0xE8C36A));
      scaled(g, Component.literal("토벌 완료"), x, y, (float)(3.0 - 0.6 * in), alpha(a, 0xFFE3A0), true);
      scaled(g, Component.literal(kind.name()), x, y + 25, 1.2F, alpha(a, mix(kind.color(), 0xFFFFFF, 0.5)), true);
      if (wonTime > 0) {
         int seconds = wonTime / 20;
         scaled(g, Component.literal(String.format("걸린 시간  %d:%02d", seconds / 60, seconds % 60)), x, y + 39, 1, alpha(a, 0xD8D0C4), true);
      }
   }

   /** A dark strip that fades out at both ends. */
   private static void band(GuiGraphicsExtractor g, int x, int y, int half, int high, int color) {
      int a = color >>> 24, n = Math.max(1, half / 3);
      for (int i = 0; i < n; i++) {
         int from = half * i / n, to = half * (i + 1) / n;
         double t = 1 - (double)i / n;
         int c = (int)(a * Math.min(1, t * 1.5)) << 24 | color & 0xFFFFFF;
         g.fill(x + from, y, x + to, y + high, c);
         g.fill(x - to, y, x - from, y + high, c);
      }
   }

   private static void line(GuiGraphicsExtractor g, int x, int y, int half, int color) {
      band(g, x, y, half, 1, color);
   }
}