/*
 * Decompiled with CFR 0.152.
 */
package yj.aetherfall;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.util.EnumMap;
import java.util.Locale;
import java.util.StringJoiner;
import java.util.concurrent.ThreadLocalRandom;
import yj.aetherfall.Grimoire;

final class Growth {
    private final Grimoire rules;
    private final EnumMap<Stat, BigInteger> points = new EnumMap(Stat.class);
    BigInteger free = BigInteger.ZERO;
    double mana;
    double regen;
    double power = 1.0;
    double haste = 1.0;
    double ratio;
    double seal;
    double stored;
    private BigInteger repeats = BigInteger.ZERO;
    private int percent;

    Growth(Grimoire rules) {
        this.rules = rules;
    }

    BigInteger get(Stat s) {
        return this.points.getOrDefault((Object)s, BigInteger.ZERO);
    }

    boolean invest(Stat s, BigInteger n) {
        if (n.signum() <= 0 || this.free.compareTo(n) < 0) {
            return false;
        }
        this.free = this.free.subtract(n);
        this.points.merge(s, n, BigInteger::add);
        this.update();
        return true;
    }

    void refund() {
        this.points.values().forEach(n -> {
            this.free = this.free.add((BigInteger)n);
        });
        this.points.clear();
        this.update();
    }

    private double value(Stat s, String key) {
        return Math.min(1.7555597020139802E305, this.get(s).doubleValue() * this.rules.d("growth." + key));
    }

    private void update() {
        this.mana = this.value(Stat.spirit, "spiritMana");
        this.regen = this.value(Stat.spirit, "spiritRegen");
        this.power = 1.0 + this.value(Stat.power, "spellPower");
        this.haste = 1.0 + this.value(Stat.haste, "haste");
        BigInteger[] qr = this.get(Stat.echo).divideAndRemainder(BigInteger.valueOf(100L));
        this.repeats = qr[0];
        this.percent = qr[1].intValueExact();
        double half = this.rules.d("growth.transferHalf");
        this.ratio = 1.0 - half / (this.get(Stat.transfer).doubleValue() + half);
        this.seal = this.get(Stat.seal).signum() == 0 ? 0.0 : this.rules.d("growth.sealBase") + this.value(Stat.seal, "sealPower");
    }

    BigInteger echoes(int roll) {
        return roll < this.percent ? this.repeats.add(BigInteger.ONE) : this.repeats;
    }

    BigInteger echoes() {
        return this.echoes(ThreadLocalRandom.current().nextInt(100));
    }

    String describe() {
        StringJoiner j = new StringJoiner("  ");
        for (Stat s : Stat.values()) {
            j.add(s.title + " " + String.valueOf(this.get(s)));
        }
        return String.format(Locale.ROOT, "\u00a76\ub9c8\ubc95\uc0ac \u00b7 \ub0a8\uc740 \uc804\uc6a9 \ud3ec\uc778\ud2b8 %s\u00a7r\n%s\n\ub9c8\ub098 +%.4g \u00b7 \ucd08\ub2f9 +%.4g \u00b7 \uc8fc\ubb38\ub825 \u00d7%.4g \u00b7 \ud68c\ubcf5 \u00d7%.4g\n\uc794\ud5a5 %s\ud68c + %d%% \u00b7 \uc804\uc774 %.2f%% \u00b7 \uc800\uc7a5 %.4g \u00b7 \uac01\uc778 %.4g", this.free, j, this.mana, this.regen, this.power, this.haste, this.repeats, this.percent, 100.0 * this.ratio, this.stored, this.seal);
    }

    private static void writeNumber(DataOutputStream out, BigInteger n) throws IOException {
        byte[] bytes = n.toByteArray();
        out.writeInt(bytes.length);
        out.write(bytes);
    }

    private static BigInteger readNumber(DataInputStream in) throws IOException {
        int size = in.readInt();
        if (size < 1 || size > in.available()) {
            throw new IOException("Invalid mage rank");
        }
        return new BigInteger(1, in.readNBytes(size));
    }

    void save(DataOutputStream out) throws IOException {
        Growth.writeNumber(out, this.free);
        for (Stat s : Stat.values()) {
            Growth.writeNumber(out, this.get(s));
        }
        out.writeDouble(this.stored);
    }

    void load(DataInputStream in) throws IOException {
        this.free = Growth.readNumber(in);
        for (Stat s : Stat.values()) {
            this.points.put(s, Growth.readNumber(in));
        }
        this.stored = in.readDouble();
        if (this.stored < 0.0 || !Double.isFinite(this.stored)) {
            throw new IOException("Bad transfer value");
        }
        this.update();
    }

    static enum Stat {
        spirit("\uc815\uc2e0\ub825"),
        power("\uc8fc\ubb38\ub825"),
        haste("\uc8fc\ubb38 \uac00\uc18d"),
        echo("\uc794\ud5a5"),
        transfer("\uc804\uc774"),
        seal("\uac01\uc778");

        final String title;

        private Stat(String title) {
            this.title = title;
        }
    }
}

