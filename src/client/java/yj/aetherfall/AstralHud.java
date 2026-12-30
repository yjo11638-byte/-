package yj.aetherfall;

import static yj.aetherfall.Spells.*;

import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

final class AstralHud {
  static final int ivory = 0xfffff3cc,
      gold = 0xffdfb772,
      blue = 0xff8ae7fa,
      quiet = 0xffa4adbe,
      violet = 0xffe3b8ff,
      ink = 0xdd080f1d;
  static final Identifier[] icons = new Identifier[8];

  static {
    for (int n = 1; n <= 7; n++) icons[n] = Aetherfall.at("textures/gui/astral/" + n + ".png");
  }

  static void text(GuiGraphicsExtractor g, String s, int x, int y, int color, int max) {
    Readout.text(g, s, x, y, color, max);
  }

  static void center(GuiGraphicsExtractor g, String s, int x, int y, int color, int max) {
    text(g, s, x - Math.min(max, Minecraft.getInstance().font.width(s)) / 2, y, color, max);
  }

  static void cut(GuiGraphicsExtractor g, int x, int y, int w, int h, int c) {
    g.fill(x + 3, y, x + w - 3, y + h, c);
    g.fill(x + 1, y + 2, x + 3, y + h - 2, c);
    g.fill(x + w - 3, y + 2, x + w - 1, y + h - 2, c);
    g.fill(x + 4, y, x + w - 4, y + 1, 0x91836f45);
    g.fill(x + 4, y + h - 1, x + w - 4, y + h, 0x806d6047);
  }

  static void diamond(GuiGraphicsExtractor g, int x, int y, int c) {
    g.fill(x - 2, y, x + 3, y + 1, c);
    g.fill(x - 1, y - 1, x + 2, y + 2, c);
    g.fill(x, y - 3, x + 1, y + 4, c);
  }

  static void icon(GuiGraphicsExtractor g, int id, int x, int y, int s) {
    g.blit(RenderPipelines.GUI_TEXTURED, icons[id], x, y, 0f, 0f, s, s, 128, 128, 128, 128);
  }

  static String label(int i) {
    return binding[i].getTranslatedKeyMessage().getString();
  }

  /** All the combos, each with the key that chooses it. */
  static void ways(GuiGraphicsExtractor g, int row) {
    int n = Combo.WAYS.length, width = Math.min(202, g.guiWidth() - 12), line = g.guiHeight() < 250 ? 9 : 12;
    cut(g, 6, row, width, 20 + line * n, 0xf0080e1b);
    text(g, "숫자로 콤보 고르기", 14, row + 5, gold, 100);
    String off = label(10) + "  끄기";
    text(g, off, 6 + width - 8 - Math.min(60, Minecraft.getInstance().font.width(off)), row + 5, quiet, 60);
    for (int k = 0; k < n; k++) {
      int y = row + 19 + line * k;
      boolean on = k == way;
      if (on) g.fill(10, y - 2, 2 + width, y + line - 2, 0x48dfb772);
      text(g, Combo.key(k), 14, y, on ? gold : blue, 8);
      text(g, Combo.WAYS[k].name(), 27, y, on ? gold : ivory, 54);
      text(g, Combo.WAYS[k].use(), 84, y, quiet, width - 86);
    }
  }

  /** The way that was chosen, the chant to cast next on it, what this takes, and the ones behind it. */
  static void combo(GuiGraphicsExtractor g, int row, int width) {
    boolean last = suggest.equals("7"), ready = due <= 0; // not the charge, which is gone a few frames earlier
    cut(g, 6, row, width, behind.isEmpty() ? 29 : 41, 0xd009101c);
    text(g, Combo.key(way) + "   " + Combo.WAYS[way].name(), 14, row + 5, gold, 90);
    String change = label(10) + "  바꾸기";
    text(g, change, 6 + width - 8 - Math.min(44, Minecraft.getInstance().font.width(change)), row + 5, quiet, 44);
    row += 12;
    text(g, "지금", 14, row + 5, quiet, 24);
    text(g, last ? "7   창세 이전" : suggest, 42, row + 5, ready ? last ? gold : ivory : quiet, last ? 80 : 40);
    String need = !ready ? String.format(java.util.Locale.ROOT, "%.1f초", Math.max(.1, due / 20))
        : last ? "" : rules.price(rules.new Plan(suggest).price, surge > 0, capacity) + " MP";
    text(g, need, 6 + width - 8 - Math.min(44, Minecraft.getInstance().font.width(need)), row + 5, ready ? blue : quiet, 44);
    if (behind.isEmpty()) return;
    text(g, "다음", 14, row + 17, quiet, 24);
    text(g, behind, 42, row + 17, quiet, width - 44);
  }

  static void hud(GuiGraphicsExtractor g, DeltaTracker dt) {
    Minecraft mc = Minecraft.getInstance();
    if (!installed
        || !wand()
        || mc.gui.screen() != null
        || mc.gui.hud.isHidden()
        || mc.gui.hud.getDebugOverlay().showDebugScreen()
        || genesis.Rite.inFrame()
        || genesis.Rite.veil()
        || genesis.Rite.blind()) return;
    int w = g.guiWidth(), h = g.guiHeight(), x = w / 2, y = h - 85;
    if (!active()) {
      if (prompt > 0) {
        cut(g, x - 57, h - 71, 114, 17, ink);
        center(g, label(0) + "   /   재귀영창", x, h - 66, ivory, 100);
      }
      return;
    }
    boolean compact = h < 250;
    int width = Math.min(154, w / 2 - 8);
    boolean glow = surge > 0; // the state after the ultimate
    cut(g, 6, 6, width, glow ? 56 : 40, glow ? 0xef100e0a : 0xd009101c);
    diamond(g, 14, 15, blue);
    text(g, "M A N A", 21, 11, blue, 48);
    String mp = capacity < 1e6 ? (long) Math.floor(mana + .001) + " / " + (long) capacity
        : String.format(java.util.Locale.ROOT, "%.2g/%.2g", mana, capacity);
    text(g, mp, width - 49, 11, ivory, 49);
    int track = width - 16;
    g.fill(14, 22, 14 + track, 26, 0xff253343);
    int fill = (int) Math.round(track * (mana / capacity));
    g.fill(14, 22, 14 + fill, 26, 0xff276a90);
    g.fill(14, 22, 14 + fill, 24, blue);
    for (int k = 1; k < 10; k++) {
      int q = 14 + k * track / 10;
      g.fill(q, 22, q + 1, 26, 0x90243040);
    }
    diamond(g, 14, 34, gold);
    text(g, "GENESIS", 21, 30, gold, 50);
    if (charge > 0 && width > 132)
      text(g, String.format(java.util.Locale.ROOT, "+%.1f%%", Math.min(50,charge)*.6), 69, 30, ivory, 32);
    text(
        g,
        charge + " / " + rules.required,
        width - 49,
        30,
        charge == rules.required ? ivory : gold,
        49);
    g.fill(14, 40, 14 + track, 42, 0xff443724);
    g.fill(14, 40, 14 + track * charge / rules.required, 42, gold);
    if (glow) {
      int all = Math.max(surge, (int) Math.round(20 * rules.d("surge.seconds")));
      diamond(g, 14, 50, gold);
      text(g, "마력 과부하", 21, 46, gold, 70);
      text(g, String.format(java.util.Locale.ROOT, "%.1f초", surge / 20.), width - 28, 46, ivory, 32);
      g.fill(14, 56, 14 + track, 58, 0xff41321d);
      g.fill(14, 56, 14 + track * surge / all, 58, gold);
    }
    if (choosing > 0) ways(g, glow ? 64 : 48);
    else if (tips && !suggest.isEmpty()) combo(g, glow ? 64 : 48, width);
    if (feedback > 0 && !message.isEmpty()) {
      int bar = Math.min(w - 12, mc.font.width(message) + 24);
      cut(g, x - bar / 2, 7, bar, 17, ink);
      center(g, message, x, 12, retry.isEmpty() ? ivory : 0xffffaa89, bar - 10);
    }
    if (next > 0) {
      int delay = rules.i("deploy.delayTicks");
      for (int k = 0; k < 20; k++) {
        int xx = x + (int) (Math.sin(.314 * k) * 12), yy = h / 2 - (int) (Math.cos(.314 * k) * 12);
        g.fill(xx, yy, xx + 1, yy + 1, k * delay >= next * 20 ? ivory : 0x90475f6f);
      }
    }
    int spacing = Math.min(35, (w - 16) / 7), s = Math.min(spacing - 3, compact ? 21 : 27);
    if (compact) y = h - 76;
    int left = x - spacing * 3;
    g.fill(left - 7, y + 10, x + 3 * spacing + 7, y + 11, 0xabc4a16e);
    for (int k = 1; k <= 7; k++) {
      int m = left + (k - 1) * spacing;
      boolean muted =
          cd[k] > 0 || (k == 7 ? charge < rules.required : mana < rules.price(rules.i("s" + k + ".mana"), glow, capacity));
      int size = k == 7 ? s + 3 : s;
      int top = y + (s - size) / 2;
      if (!muted && k == 7) diamond(g, m, y - 6, ivory);
      icon(g, k, m - size / 2, top, size);
      if (muted) {
        cut(g, m - size / 2, top, size, size, 0x8d071120);
        String label =
            cd[k] > 0
                ? (cd[k] > 60
                    ? "" + (cd[k] + 19) / 20
                    : String.format(java.util.Locale.ROOT, "%.1f", cd[k] / 20.))
                : k == 7 ? charge + "" : "MP";
        center(g, label, m, top + size / 2 - 4, ivory, size - 2);
        if (k < 7 && total[k] > 0 && cd[k] > 0) {
          int bar = (size - 2) * (total[k] - cd[k]) / total[k];
          g.fill(m - size / 2 + 1, top + size - 2, m - size / 2 + 1 + bar, top + size - 1, blue);
        }
      }
      cut(g, m - 6, y + s - 3, 13, 12, 0xed131829);
      center(g, label(k), m, y + s - 1, muted ? quiet : ivory, 10);
    }
    String code = composing ? buffer : retry;
    if (composing || !code.isEmpty()) {
      int top = y - (compact ? 30 : 36), panel = Math.min(226, w - 12);
      cut(g, x - panel / 2, top, panel, compact ? 27 : 32, 0xec080e1b);
      if (code.isEmpty()) {
        center(g, "재귀영창     ◇    ◇    ◇    ◇", x, top + 5, ivory, panel - 12);
        center(g, "1 – 6    /    최대 4단", x, top + 16, quiet, panel - 10);
      } else {
        var plan = rules.new Plan(code);
        if (plan.n >= 2 && !compact) {
          String fusion = Fusion.title(code);
          int bar = Math.min(panel, mc.font.width(fusion) + 24);
          cut(g, x - bar / 2, top - 16, bar, 15, 0xdd080e1b);
          center(g, fusion, x, top - 12, gold, bar - 8);
        }
        int blocked = 0, price = rules.price(plan.price, glow, capacity);
        for (int k = 0; k < 4; k++) {
          int xx = x - 100 + k * 30;
          if (k < plan.n) {
            if (cd[plan.skill[k]] > 0) blocked = plan.skill[k];
            icon(g, plan.skill[k], xx - 3, top + 2, 15);
            int cost = rules.price(rules.new Plan(code.substring(0, k + 1)).price, glow, capacity);
            center(g, "" + cost, xx + 5, top + 17, glow ? gold : blue, 24);
            if (k < 3) text(g, "›", xx + 16, top + 6, gold, 7);
          } else diamond(g, xx + 5, top + 10, 0xff566271);
        }
        text(
            g,
            code + "    " + price + " MP",
            x + 20,
            top + 5,
            price <= mana ? ivory : 0xffff9074,
            84);
        boolean scored = used.get(Grimoire.index(code));
        text(
            g,
            blocked > 0
                ? Grimoire.NAME[blocked] + " 대기"
                : scored ? "이미 충전함" : "기여 시  +" + code.length(),
            x + 20,
            top + 16,
            scored ? quiet : gold,
            83);
      }
    } else if (!compact && prompt > 0) {
      cut(g, x - 92, y - 21, 184, 16, ink);
      center(g, label(8) + "  +  1–6   /   재귀영창", x, y - 17, ivory, 172);
    }
  }
}
