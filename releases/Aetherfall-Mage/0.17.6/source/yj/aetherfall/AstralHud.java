/*
 * Decompiled with CFR 0.152.
 */
package yj.aetherfall;

import genesis.Rite;
import java.util.Locale;
import java.util.Objects;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import yj.aetherfall.Aetherfall;
import yj.aetherfall.Fusion;
import yj.aetherfall.Grimoire;
import yj.aetherfall.Readout;
import yj.aetherfall.Spells;

final class AstralHud {
    static final int ivory = -3124;
    static final int gold = -2115726;
    static final int blue = -7673862;
    static final int quiet = -5984834;
    static final int violet = -1853185;
    static final int ink = -586674403;
    static final Identifier[] icons = new Identifier[8];

    AstralHud() {
    }

    static void text(GuiGraphicsExtractor g, String s, int x, int y, int color, int max) {
        Readout.text(g, s, x, y, color, max);
    }

    static void center(GuiGraphicsExtractor g, String s, int x, int y, int color, int max) {
        AstralHud.text(g, s, x - Math.min(max, Minecraft.getInstance().font.width(s)) / 2, y, color, max);
    }

    static void cut(GuiGraphicsExtractor g, int x, int y, int w, int h, int c) {
        g.fill(x + 3, y, x + w - 3, y + h, c);
        g.fill(x + 1, y + 2, x + 3, y + h - 2, c);
        g.fill(x + w - 3, y + 2, x + w - 1, y + h - 2, c);
        g.fill(x + 4, y, x + w - 4, y + 1, -1853657275);
        g.fill(x + 4, y + h - 1, x + w - 4, y + h, -2140315577);
    }

    static void diamond(GuiGraphicsExtractor g, int x, int y, int c) {
        g.fill(x - 2, y, x + 3, y + 1, c);
        g.fill(x - 1, y - 1, x + 2, y + 2, c);
        g.fill(x, y - 3, x + 1, y + 4, c);
    }

    static void icon(GuiGraphicsExtractor g, int id, int x, int y, int s) {
        g.blit(RenderPipelines.GUI_TEXTURED, icons[id], x, y, 0.0f, 0.0f, s, s, 128, 128, 128, 128);
    }

    static String label(int i) {
        return Spells.binding[i].getTranslatedKeyMessage().getString();
    }

    static void hud(GuiGraphicsExtractor g, DeltaTracker dt) {
        String code;
        Minecraft mc = Minecraft.getInstance();
        if (!Spells.installed || !Spells.wand() || mc.gui.screen() != null || mc.gui.hud.isHidden() || mc.gui.hud.getDebugOverlay().showDebugScreen() || Rite.veil() || Rite.blind()) {
            return;
        }
        int w = g.guiWidth();
        int h = g.guiHeight();
        int x = w / 2;
        int y = h - 85;
        if (!Spells.active()) {
            if (Spells.prompt > 0) {
                AstralHud.cut(g, x - 57, h - 71, 114, 17, -586674403);
                AstralHud.center(g, AstralHud.label(0) + "   /   \uc7ac\uadc0\uc601\ucc3d", x, h - 66, -3124, 100);
            }
            return;
        }
        boolean compact = h < 250;
        int width = Math.min(154, w / 2 - 8);
        boolean glow = Spells.surge > 0;
        AstralHud.cut(g, 6, 6, width, glow ? 56 : 40, glow ? -284160502 : -804712420);
        AstralHud.diamond(g, 14, 15, -7673862);
        AstralHud.text(g, "M A N A", 21, 11, -7673862, 48);
        String mp = Spells.capacity < 1000000.0 ? (long)Math.floor(Spells.mana + 0.001) + " / " + (long)Spells.capacity : String.format(Locale.ROOT, "%.2g/%.2g", Spells.mana, Spells.capacity);
        AstralHud.text(g, mp, width - 49, 11, -3124, 49);
        int track = width - 16;
        g.fill(14, 22, 14 + track, 26, -14339261);
        int fill = (int)Math.round((double)track * (Spells.mana / Spells.capacity));
        g.fill(14, 22, 14 + fill, 26, -14194032);
        g.fill(14, 22, 14 + fill, 24, -7673862);
        for (int k = 1; k < 10; ++k) {
            int q = 14 + k * track / 10;
            g.fill(q, 22, q + 1, 26, -1876676544);
        }
        AstralHud.diamond(g, 14, 34, -2115726);
        AstralHud.text(g, "GENESIS", 21, 30, -2115726, 50);
        if (Spells.charge > 0 && width > 132) {
            AstralHud.text(g, String.format(Locale.ROOT, "+%.1f%%", (double)Math.min(50, Spells.charge) * 0.6), 69, 30, -3124, 32);
        }
        AstralHud.text(g, Spells.charge + " / " + Spells.rules.required, width - 49, 30, Spells.charge == Spells.rules.required ? -3124 : -2115726, 49);
        g.fill(14, 40, 14 + track, 42, -12306652);
        g.fill(14, 40, 14 + track * Spells.charge / Spells.rules.required, 42, -2115726);
        if (glow) {
            int all = Math.max(Spells.surge, (int)Math.round(20.0 * Spells.rules.d("surge.seconds")));
            AstralHud.diamond(g, 14, 50, -2115726);
            AstralHud.text(g, "\ub9c8\ub825 \uacfc\ubd80\ud558", 21, 46, -2115726, 70);
            AstralHud.text(g, String.format(Locale.ROOT, "%.1f\ucd08", (double)Spells.surge / 20.0), width - 28, 46, -3124, 32);
            g.fill(14, 56, 14 + track, 58, -12504547);
            g.fill(14, 56, 14 + track * Spells.surge / all, 58, -2115726);
        }
        if (Spells.tips && !Spells.suggest.isEmpty() && Spells.charge < Spells.rules.required) {
            int row = glow ? 64 : 48;
            AstralHud.cut(g, 6, row, width, 16, -1106635999);
            AstralHud.text(g, "\ubbf8\uc0ac\uc6a9   " + Spells.suggest, 14, row + 4, -3124, width - 12);
        }
        if (Spells.feedback > 0 && !Spells.message.isEmpty()) {
            int bar = Math.min(w - 12, mc.font.width(Spells.message) + 24);
            AstralHud.cut(g, x - bar / 2, 7, bar, 17, -586674403);
            AstralHud.center(g, Spells.message, x, 12, Spells.retry.isEmpty() ? -3124 : -21879, bar - 10);
        }
        if (Spells.next > 0) {
            int delay = Spells.rules.i("deploy.delayTicks");
            for (int k = 0; k < 20; ++k) {
                int xx = x + (int)(Math.sin(0.314 * (double)k) * 12.0);
                int yy = h / 2 - (int)(Math.cos(0.314 * (double)k) * 12.0);
                g.fill(xx, yy, xx + 1, yy + 1, k * delay >= Spells.next * 20 ? -3124 : -1874370705);
            }
        }
        int spacing = Math.min(35, (w - 16) / 7);
        int s = Math.min(spacing - 3, compact ? 21 : 27);
        if (compact) {
            y = h - 76;
        }
        int left = x - spacing * 3;
        g.fill(left - 7, y + 10, x + 3 * spacing + 7, y + 11, -1413176978);
        for (int k = 1; k <= 7; ++k) {
            int m = left + (k - 1) * spacing;
            boolean muted = Spells.cd[k] > 0 || (k == 7 ? Spells.charge < Spells.rules.required : Spells.mana < (double)Spells.rules.price(Spells.rules.i("s" + k + ".mana"), glow, Spells.capacity));
            int size = k == 7 ? s + 3 : s;
            int top = y + (s - size) / 2;
            if (!muted && k == 7) {
                AstralHud.diamond(g, m, y - 6, -3124);
            }
            AstralHud.icon(g, k, m - size / 2, top, size);
            if (muted) {
                AstralHud.cut(g, m - size / 2, top, size, size, -1928916704);
                Object label = Spells.cd[k] > 0 ? (Spells.cd[k] > 60 ? "" + (Spells.cd[k] + 19) / 20 : String.format(Locale.ROOT, "%.1f", (double)Spells.cd[k] / 20.0)) : (k == 7 ? "" + Spells.charge : "MP");
                AstralHud.center(g, (String)label, m, top + size / 2 - 4, -3124, size - 2);
                if (k < 7 && Spells.total[k] > 0 && Spells.cd[k] > 0) {
                    int bar = (size - 2) * (Spells.total[k] - Spells.cd[k]) / Spells.total[k];
                    g.fill(m - size / 2 + 1, top + size - 2, m - size / 2 + 1 + bar, top + size - 1, -7673862);
                }
            }
            AstralHud.cut(g, m - 6, y + s - 3, 13, 12, -317515735);
            AstralHud.center(g, AstralHud.label(k), m, y + s - 1, muted ? -5984834 : -3124, 10);
        }
        String string = code = Spells.composing ? Spells.buffer : Spells.retry;
        if (Spells.composing || !code.isEmpty()) {
            int top = y - (compact ? 30 : 36);
            int panel = Math.min(226, w - 12);
            AstralHud.cut(g, x - panel / 2, top, panel, compact ? 27 : 32, -335016421);
            if (code.isEmpty()) {
                AstralHud.center(g, "\uc7ac\uadc0\uc601\ucc3d     \u25c7    \u25c7    \u25c7    \u25c7", x, top + 5, -3124, panel - 12);
                AstralHud.center(g, "1 \u2013 6    /    \ucd5c\ub300 4\ub2e8", x, top + 16, -5984834, panel - 10);
            } else {
                Grimoire grimoire = Spells.rules;
                Objects.requireNonNull(grimoire);
                Grimoire.Plan plan = new Grimoire.Plan(grimoire, code);
                if (plan.n >= 2 && !compact) {
                    String fusion = Fusion.title(code);
                    int bar = Math.min(panel, mc.font.width(fusion) + 24);
                    AstralHud.cut(g, x - bar / 2, top - 16, bar, 15, -586674661);
                    AstralHud.center(g, fusion, x, top - 12, -2115726, bar - 8);
                }
                int blocked = 0;
                int price = Spells.rules.price(plan.price, glow, Spells.capacity);
                for (int k = 0; k < 4; ++k) {
                    int xx = x - 100 + k * 30;
                    if (k < plan.n) {
                        if (Spells.cd[plan.skill[k]] > 0) {
                            blocked = plan.skill[k];
                        }
                        AstralHud.icon(g, plan.skill[k], xx - 3, top + 2, 15);
                        Grimoire grimoire2 = Spells.rules;
                        Objects.requireNonNull(grimoire2);
                        int cost = Spells.rules.price(new Grimoire.Plan((Grimoire)grimoire2, (String)code.substring((int)0, (int)(k + 1))).price, glow, Spells.capacity);
                        AstralHud.center(g, "" + cost, xx + 5, top + 17, glow ? -2115726 : -7673862, 24);
                        if (k >= 3) continue;
                        AstralHud.text(g, "\u203a", xx + 16, top + 6, -2115726, 7);
                        continue;
                    }
                    AstralHud.diamond(g, xx + 5, top + 10, -11115919);
                }
                AstralHud.text(g, code + "    " + price + " MP", x + 20, top + 5, (double)price <= Spells.mana ? -3124 : -28556, 84);
                boolean scored = Spells.used.get(Grimoire.index(code));
                AstralHud.text(g, (String)(blocked > 0 ? Grimoire.NAME[blocked] + " \ub300\uae30" : (scored ? "\uc774\ubbf8 \ucda9\uc804\ud568" : "\uae30\uc5ec \uc2dc  +" + code.length())), x + 20, top + 16, scored ? -5984834 : -2115726, 83);
            }
        } else if (!compact && Spells.prompt > 0) {
            AstralHud.cut(g, x - 92, y - 21, 184, 16, -586674403);
            AstralHud.center(g, AstralHud.label(8) + "  +  1\u20136   /   \uc7ac\uadc0\uc601\ucc3d", x, y - 17, -3124, 172);
        }
    }

    static {
        for (int n = 1; n <= 7; ++n) {
            AstralHud.icons[n] = Aetherfall.at("textures/gui/astral/" + n + ".png");
        }
    }
}

