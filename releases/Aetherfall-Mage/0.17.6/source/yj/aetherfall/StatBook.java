/*
 * Decompiled with CFR 0.152.
 */
package yj.aetherfall;

import java.math.BigInteger;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import org.joml.Matrix3x2fStack;
import yj.aetherfall.AstralHud;
import yj.aetherfall.GrimoireScreen;
import yj.aetherfall.Growth;
import yj.aetherfall.MageNet;
import yj.aetherfall.Spells;

final class StatBook
extends Screen {
    static final int W = 438;
    static final int H = 252;
    static final int INK = -116715235;
    static final int GOLD = -1063561;
    static final int LIGHT = -2337;
    static final int DIM = -6180665;
    static final int COOL = -7219479;
    static final int[] STEPS = new int[]{1, 10, 100};
    static final Growth.Stat[] STATS = Growth.Stat.values();
    static final String[] EXPLANATIONS = new String[]{"\ucd5c\ub300 \ub9c8\ub098\uc640 \ucd08\ub2f9 \ub9c8\ub098 \ud68c\ubcf5\ub7c9", "\ubaa8\ub4e0 \ub9c8\ubc95\uc758 \ud53c\ud574 \ubc30\uc728", "\uc77c\ubc18 \ub9c8\ubc95\uacfc \uc601\ucc3d\uc758 \ud68c\ubcf5 \uc18d\ub3c4", "\ub9c8\uc9c0\ub9c9 \uc735\ud569 \ub2e8\uacc4\uc758 \ucd94\uac00 \ubc1c\ub3d9 \ud655\ub960", "\ucc98\uce58 \uc2dc \uc804\ub2ec\ud558\uac70\ub098 \uc800\uc7a5\ud560 \ucd08\uacfc \ud53c\ud574", "\uc11c\ub85c \ub2e4\ub978 \uc138 \ub9c8\ubc95\uc774 \ub9cc\ub4e0 \ud3ed\ubc1c \ud53c\ud574"};
    final BigInteger[] level = new BigInteger[6];
    final String[] before = new String[6];
    final String[] after = new String[6];
    BigInteger free;
    double stored;
    boolean locked;
    String note = "";
    int tick;
    int until;
    int step;
    int confirm;

    StatBook() {
        super((Component)Component.literal((String)"\ub9c8\ubc95\uc0ac \uc804\uc6a9 \ub2a5\ub825\uce58"));
    }

    static void receive(MageNet.Ranks ranks) {
        GrimoireScreen.receive(ranks);
    }

    static String n(BigInteger v) {
        String s = v.toString();
        return s.length() < 8 ? s : s.substring(0, 1) + "." + s.substring(1, 3) + "e" + (s.length() - 1);
    }

    static String fmt(double d) {
        return String.format(Locale.ROOT, d >= 100000.0 ? "%.2g" : "%.2f", d).replaceFirst("\\.00$", "").replaceFirst("(\\.\\d)0$", "$1");
    }

    static String effect(Growth.Stat stat, BigInteger value) {
        Growth g = new Growth(Spells.rules);
        g.free = value;
        if (value.signum() > 0) {
            g.invest(stat, value);
        }
        return switch (stat) {
            default -> throw new MatchException(null, null);
            case Growth.Stat.spirit -> "+" + StatBook.fmt(g.mana) + "  /  +" + StatBook.fmt(g.regen);
            case Growth.Stat.power -> "\u00d7" + StatBook.fmt(g.power);
            case Growth.Stat.haste -> "\u00d7" + StatBook.fmt(g.haste);
            case Growth.Stat.echo -> StatBook.n(value) + "%";
            case Growth.Stat.transfer -> StatBook.fmt(100.0 * g.ratio) + "%";
            case Growth.Stat.seal -> "+" + StatBook.fmt(g.seal);
        };
    }

    void refresh() {
        for (int i = 0; i < 6; ++i) {
            this.before[i] = StatBook.effect(STATS[i], this.level[i]);
            this.after[i] = StatBook.effect(STATS[i], this.level[i].add(BigInteger.valueOf(STEPS[this.step])));
        }
    }

    public boolean isPauseScreen() {
        return false;
    }

    public void tick() {
        ++this.tick;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.player.isAlive()) {
            this.onClose();
        } else if (this.tick % 20 == 0) {
            Spells.send("N");
        }
    }

    float scale() {
        return Math.min(1.55f, Math.min(((float)this.width - 8.0f) / 438.0f, ((float)this.height - 8.0f) / 252.0f));
    }

    int x(double x) {
        return (int)((x - (double)this.width / 2.0) / (double)this.scale() + 219.0);
    }

    int y(double y) {
        return (int)((y - (double)this.height / 2.0) / (double)this.scale() + 126.0);
    }

    static boolean inside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    boolean can() {
        return !this.locked && this.free.compareTo(BigInteger.valueOf(STEPS[this.step])) >= 0;
    }

    void send(String command) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p != null) {
            p.connection.sendCommand("mage " + command);
        }
    }

    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        int i;
        int my;
        if (event.button() != 0) {
            return false;
        }
        int mx = this.x(event.x());
        if (StatBook.inside(mx, my = this.y(event.y()), 403, 9, 25, 20)) {
            this.onClose();
            return true;
        }
        for (i = 0; i < 3; ++i) {
            if (!StatBook.inside(mx, my, 267 + 37 * i, 11, 34, 17)) continue;
            this.step = i;
            this.refresh();
            this.confirm = 0;
            return true;
        }
        for (i = 0; i < 6; ++i) {
            if (!StatBook.inside(mx, my, 166 + i / 3 * 212, 79 + i % 3 * 45, 42, 21)) continue;
            if (this.can()) {
                this.send("invest " + STATS[i].name() + " " + STEPS[this.step]);
            }
            this.confirm = 0;
            return true;
        }
        if (!this.locked && StatBook.inside(mx, my, 345, 218, 80, 22)) {
            if (this.confirm > this.tick) {
                this.send("refund");
                this.confirm = 0;
            } else {
                this.confirm = this.tick + 55;
            }
            return true;
        }
        this.confirm = 0;
        return true;
    }

    void draw(GuiGraphicsExtractor g, String s, int x, int y, int color, int width) {
        Matrix3x2fStack pose = g.pose();
        pose.pushMatrix();
        pose.translate((float)x, (float)y);
        float k = Math.min(1.0f, (float)width / (float)Math.max(1, this.font.width(s)));
        pose.scale(k, k);
        g.text(this.font, s, 0, 0, color, false);
        pose.popMatrix();
    }

    void button(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h, String label, boolean selected, boolean enabled) {
        boolean over;
        boolean bl = over = StatBook.inside(mx, my, x, y, w, h) && enabled;
        int line = enabled ? (selected || over ? -1063561 : -10463936) : -13945788;
        g.fill(x, y, x + w, y + h, line);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, over ? -10927836 : (selected ? -13293288 : -15656407));
        this.draw(g, label, x + Math.max(2, (w - this.font.width(label)) / 2), y + (h - 8) / 2, enabled ? -2337 : -9997434, w - 4);
    }

    public void extractBackground(GuiGraphicsExtractor g, int x, int y, float t) {
    }

    public void extractRenderState(GuiGraphicsExtractor g, int px, int py, float t) {
        int x;
        int i;
        int mx = this.x(px);
        int my = this.y(py);
        g.fillGradient(0, 0, this.width, this.height, 1746016558, -1543174128);
        Matrix3x2fStack pose = g.pose();
        pose.pushMatrix();
        pose.translate(((float)this.width - 438.0f * this.scale()) / 2.0f, ((float)this.height - 252.0f * this.scale()) / 2.0f);
        pose.scale(this.scale(), this.scale());
        g.fill(0, 0, 438, 252, -7835324);
        g.fill(1, 1, 437, 251, -116715235);
        g.fill(6, 36, 432, 37, -11516624);
        this.draw(g, "\ub9c8\ubc95\uc0ac  /  \ubcc4\ube5b\uc758 \uc11c\uc57d", 14, 15, -2337, 110);
        this.draw(g, "\uc794\uc5ec \ud3ec\uc778\ud2b8   " + StatBook.n(this.free), 135, 15, -1063561, 118);
        for (i = 0; i < 3; ++i) {
            this.button(g, mx, my, 267 + i * 37, 11, 34, 17, "+" + STEPS[i], i == this.step, true);
        }
        this.button(g, mx, my, 403, 9, 25, 20, "\u00d7", false, true);
        for (int col = 0; col < 2; ++col) {
            x = 13 + col * 212;
            this.draw(g, col == 0 ? "\uae30\ubcf8 \ub2a5\ub825\uce58" : "\ud2b9\ud654 \ub2a5\ub825\uce58", x + 2, 47, col == 0 ? -7219479 : -1063561, 90);
            g.fill(x, 61, x + 200, 62, col == 0 ? -13016719 : -9283789);
        }
        for (i = 0; i < 6; ++i) {
            x = 13 + i / 3 * 212;
            int y = 67 + i % 3 * 45;
            int accent = i < 3 ? -7219479 : -1063561;
            g.fill(x, y, x + 200, y + 42, -15589843);
            AstralHud.icon(g, (new int[]{2, 1, 6, 4, 5, 3})[i], x + 5, y + 8, 24);
            this.draw(g, StatBook.STATS[i].title, x + 34, y + 5, -2337, 58);
            this.draw(g, "Lv. " + StatBook.n(this.level[i]), x + 96, y + 5, accent, 50);
            this.draw(g, EXPLANATIONS[i], x + 34, y + 17, -6180665, 114);
            this.draw(g, this.before[i] + "  >  " + this.after[i], x + 34, y + 29, accent, 115);
            this.button(g, mx, my, x + 153, y + 12, 42, 21, "+" + STEPS[this.step], false, this.can());
        }
        g.fill(13, 206, 425, 207, -12895168);
        this.draw(g, "\uc804\uc774 \uc800\uc7a5\ub7c9  " + StatBook.fmt(this.stored) + "     /     \uc77c\ubc18 \uc801  +" + Spells.rules.i("growth.kill") + "     \ubcf4\uc2a4  +" + Spells.rules.i("growth.eliteKill"), 15, 216, -6180665, 319);
        String status = this.locked ? "\uc804\ud22c\uc640 \ub0a8\uc740 \ub9c8\ubc95\uc774 \ub05d\ub098\uba74 \ud22c\uc790\ud560 \uc218 \uc788\uc2b5\ub2c8\ub2e4." : (this.until > this.tick ? this.note : "\uc624\ub978\ucabd \uc218\uce58\ub294 \ud22c\uc790 \ud6c4 \uc608\uc0c1 \ud6a8\uacfc\uc785\ub2c8\ub2e4.");
        this.draw(g, status, 15, 231, this.locked ? -1063561 : -7219479, 317);
        this.button(g, mx, my, 345, 218, 80, 22, this.confirm > this.tick ? "\ud68c\uc218 \ud655\uc815" : "\uc804\uccb4 \ud68c\uc218", this.confirm > this.tick, !this.locked);
        pose.popMatrix();
    }
}

