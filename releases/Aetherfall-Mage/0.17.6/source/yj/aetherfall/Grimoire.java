/*
 * Decompiled with CFR 0.152.
 */
package yj.aetherfall;

import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.CopyOption;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.FileAttribute;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.TreeMap;
import java.util.TreeSet;
import yj.aetherfall.Four;
import yj.aetherfall.Growth;

final class Grimoire {
    static final String FILE = "mage_rules.properties";
    static final String[] NAME = new String[]{"", "\ucc28\uc6d0\uc808\uac1c", "\ud2b9\uc774\uc810", "\ucc9c\uccb4\ubcd1\uc7a5", "\ud5c8\uc218\ubcf4\ud589", "\ucc28\uc6d0\ubb38", "\uc2dc\uac04\ub3d9\uacb0", "\ucc3d\uc138 \uc774\uc804"};
    static final String DEFAULT;
    static final Map<String, Map<String, String>> BEFORE;
    static final Map<String, String> AIM_DEFAULTS;
    static volatile Grimoire shown;
    private final Map<String, double[]> values = new TreeMap<String, double[]>();
    final String wire;
    final int maximum;
    final int required;
    final double regeneration;

    Grimoire(String text) {
        Properties p = Grimoire.read(DEFAULT);
        Properties actual = Grimoire.read(text);
        StringBuilder b = new StringBuilder();
        for (String key : new TreeSet<String>(p.stringPropertyNames())) {
            String val = actual.getProperty(key, p.getProperty(key)).trim();
            double[] array = Grimoire.numbers(val);
            if (array.length != p.getProperty(key).split(",").length) {
                throw new IllegalArgumentException(key);
            }
            for (double d : array) {
                if (Double.isFinite(d) && !(d < 0.0) && !(d > 100000.0) && (d != 0.0 || key.matches("resist.*|mage.*|growth.kill|growth.eliteKill|s3.assist|surge.seconds|.*(damage|mana|cd|refund|lead|regenPerSec|regenPerWis|perInt|scatter|Penalty)"))) continue;
                throw new IllegalArgumentException(key);
            }
            this.values.put(key, array);
            b.append(key).append('=').append(val).append('\n');
        }
        this.wire = b.toString();
        this.maximum = this.i("mana.max");
        this.required = this.i("ultimate.required");
        this.regeneration = this.d("mana.regenPerSec") / 20.0;
        int product = 1;
        int sum = 0;
        for (int k = 0; k < 4; ++k) {
            double mult = this.v("s3.mult", k);
            if (mult > 72.0 || mult != (double)((int)mult)) {
                throw new IllegalArgumentException("s3.mult");
            }
            sum += (product *= (int)mult);
        }
        if (sum > 512 || this.required < 1 || this.maximum < 1 || this.i("limit.projectiles") > 512 || this.i("limit.chants") > 4 || this.i("limit.fields") > 4 || this.d("chant.refund") > 1.0 || this.i("s1.maxBranch") > 8 || this.i("s5.maxPass") > 8 || this.d("s3.assist") > 5.0 || this.d("s1.halfWidth") > 12.0 || this.d("s1.halfHeight") > 8.0 || this.d("s3.radius") > 6.0 || this.d("s2.radius") > 32.0 || this.d("s6.radius") > 32.0 || this.d("s5.range") > 128.0 || this.d("s1.speed") > 16.0 || this.d("s3.speed") > 16.0 || this.d("resist.magic") > 1.0 || this.d("mage.healthPenalty") >= 1.0 || this.d("mage.armourPenalty") > 1.0 || this.d("surge.seconds") > 600.0 || this.d("surge.manaMul") > 10.0 || this.d("surge.damageMul") > 10.0 || this.d("surge.cooldownMul") > 10.0 || this.wire.length() > 8192) {
            throw new IllegalArgumentException("Unsafe mage settings");
        }
        for (Map.Entry<String, double[]> kv : this.values.entrySet()) {
            for (double x : kv.getValue()) {
                String key = kv.getKey();
                if (!((key.endsWith("Ticks") || key.matches(".*(Period|Hits|Branch|Pass)|limit\\..*")) && x < 1.0 || key.startsWith("resist.") && !key.equals("resist.magic") && x > 1.0 || key.startsWith("power.") && x > 100.0) && (!key.endsWith(".range") && !key.endsWith(".dist") || !(x > 128.0))) continue;
                throw new IllegalArgumentException(key);
            }
        }
    }

    static Properties read(String s) {
        try {
            Properties p = new Properties();
            p.load(new StringReader(s));
            return p;
        }
        catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static Grimoire load(Path config) {
        try {
            Path f = config.resolve(FILE);
            if (!Files.exists(f, new LinkOption[0])) {
                Files.createDirectories(config, new FileAttribute[0]);
                Files.writeString(f, (CharSequence)DEFAULT, StandardOpenOption.CREATE_NEW);
            }
            String text = Files.readString(f);
            String next = Grimoire.upgrade(text);
            Grimoire g = new Grimoire(next);
            if (!next.equals(text)) {
                Grimoire.save(f, next);
            }
            return g;
        }
        catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void save(Path f, String text) {
        try {
            if (!Files.isWritable(f)) {
                throw new AccessDeniedException(f.getFileName().toString());
            }
            Path old = null;
            int n = 1;
            while (old == null) {
                try {
                    old = Files.copy(f, f.resolveSibling("mage_rules.old" + n + ".properties"), new CopyOption[0]);
                }
                catch (FileAlreadyExistsException fileAlreadyExistsException) {
                    // empty catch block
                }
                ++n;
            }
            Files.writeString(f, (CharSequence)text, new OpenOption[0]);
            System.out.println("[Mage] mage_rules.properties updated, previous file kept as " + String.valueOf(old.getFileName()));
        }
        catch (IOException e) {
            System.err.println("[Mage] mage_rules.properties could not be updated, new values apply until restart: " + String.valueOf(e));
        }
    }

    /*
     * WARNING - void declaration
     */
    static String upgrade(String text) {
        Properties now = Grimoire.read(DEFAULT);
        Properties mine = Grimoire.read(text);
        Map<String, String> before = BEFORE.get(mine.getProperty("rules.version", "").trim());
        if (before == null) {
            return text;
        }
        StringBuilder b = new StringBuilder();
        for (String string : DEFAULT.split("\\R")) {
            void var8_8;
            int cut = string.startsWith("#") ? -1 : string.indexOf(61);
            String key = cut < 0 ? "" : string.substring(0, cut).trim();
            String val = mine.getProperty(key);
            if (val != null && !Grimoire.same(val, now.getProperty(key)) && !Grimoire.same(val, before.getOrDefault(key, AIM_DEFAULTS.getOrDefault(key, now.getProperty(key))))) {
                String string2 = key + " = " + val.trim();
            }
            b.append((String)var8_8).append('\n');
        }
        return b.toString();
    }

    private static boolean same(String a, String b) {
        try {
            return Arrays.equals(Grimoire.numbers(a), Grimoire.numbers(b));
        }
        catch (NumberFormatException e) {
            return false;
        }
    }

    private static double[] numbers(String s) {
        return Arrays.stream(s.split(",")).mapToDouble(Double::parseDouble).toArray();
    }

    static String rank(int tier) {
        return "\u00d7" + new BigDecimal("" + shown.v("power.tier", tier - 1)).stripTrailingZeros().toPlainString();
    }

    double power(int level, int intelligence, int tier) {
        return this.v("power.level", Math.clamp((long)level, 1, this.values.get("power.level").length) - 1) * (1.0 + this.d("power.perInt") * (double)Math.max(0, intelligence)) * this.v("power.tier", Math.clamp((long)tier, 1, this.values.get("power.tier").length) - 1);
    }

    int price(int usual, boolean surge, double capacity) {
        if (!surge) {
            return usual;
        }
        return Math.max(usual, (int)Math.ceil((double)usual * this.d("surge.manaMul") - 1.0E-9));
    }

    String surge() {
        return "\ub9c8\ub098 " + this.times("surge.manaMul") + " \u00b7 \ud53c\ud574 " + this.times("surge.damageMul") + " \u00b7 \ud68c\ubcf5 \uc18d\ub3c4 \u00d7" + BigDecimal.valueOf(1.0 / this.d("surge.cooldownMul")).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    private String times(String key) {
        return "\u00d7" + new BigDecimal("" + this.d(key)).stripTrailingZeros().toPlainString();
    }

    double d(String key) {
        return this.values.get(key)[0];
    }

    int i(String key) {
        return (int)Math.round(this.d(key));
    }

    double v(String key, int n) {
        return this.values.get(key)[n];
    }

    static boolean valid(String code) {
        if (code == null || code.isEmpty() || code.length() > 4) {
            return false;
        }
        for (int n = 0; n < code.length(); ++n) {
            if (code.charAt(n) >= '1' && code.charAt(n) <= '6') continue;
            return false;
        }
        return true;
    }

    static int index(String code) {
        int k = 0;
        for (int j = 0; j < code.length(); ++j) {
            k = 6 * k + code.charAt(j) - 48;
        }
        return k;
    }

    static String code(int index) {
        Object s = "";
        while (index > 0) {
            s = 1 + --index % 6 + (String)s;
            index /= 6;
        }
        return s;
    }

    static {
        BEFORE = Map.of("", Map.of("chant.lockoutTicks", "20", "s1.damage", "24", "s1.pierceDecay", "0.7", "s1.branchDamage", "0.6", "s3.damage", "10", "s3.genDamage", "1.0, 0.8, 0.65, 0.5"), "5", Map.of("rules.version", "5", "s3.genDamage", "1.0, 0.5, 0.4, 0.285", "ultimate.damage", "550"), "11", Map.of("rules.version", "11"), "12", Map.of("rules.version", "12", "surge.damageMul", "2"), "13", Map.of("rules.version", "13"));
        AIM_DEFAULTS = Map.of("s1.range", "28", "s1.halfWidth", "1.5", "s2.range", "18", "s2.radius", "6", "s3.range", "32", "s3.radius", "0.25", "s5.range", "28", "s6.range", "16", "s6.radius", "5", "link.radius", "3.6");
        try (InputStream in = Grimoire.class.getResourceAsStream("/mage_rules.properties");){
            DEFAULT = new String(Objects.requireNonNull(in).readAllBytes(), StandardCharsets.UTF_8);
        }
        catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        shown = new Grimoire(DEFAULT);
    }

    final class Book {
        double mana;
        double power;
        double bonus;
        int charge;
        int cycle;
        int lock;
        int evade;
        long earned;
        boolean mode;
        boolean ignore;
        final BitSet used;
        final int[] cd;
        final int[] total;
        final int[] stamp;
        int serial;
        int surge;
        final Growth growth;
        final double[] progress;
        int ultimateCd;
        int ultimateTotal;
        final /* synthetic */ Grimoire this$0;

        Book(Grimoire this$0) {
            Grimoire grimoire = this$0;
            Objects.requireNonNull(grimoire);
            this.this$0 = grimoire;
            this.mana = this.this$0.maximum;
            this.power = 1.0;
            this.used = new BitSet(1555);
            this.cd = new int[7];
            this.total = new int[7];
            this.stamp = new int[7];
            this.growth = new Growth(this.this$0);
            this.progress = new double[7];
        }

        void surge() {
            this.surge = (int)Math.round(20.0 * this.this$0.d("surge.seconds"));
        }

        double capacity() {
            return (double)this.this$0.maximum + this.growth.mana + Four.capacity(this);
        }

        double regen() {
            return this.this$0.regeneration + this.bonus + this.growth.regen / 20.0;
        }

        int recover(int s, int debt, double speed) {
            if (debt <= 0) {
                return 0;
            }
            double paid = this.progress[s] + speed;
            int whole = (int)Math.floor(paid + 1.0E-9);
            this.progress[s] = whole >= debt ? 0.0 : Math.max(0.0, paid - (double)whole);
            return Math.max(0, debt - whole);
        }

        int remaining(int s, int debt) {
            double normal = this.growth.haste;
            double fast = normal / this.this$0.d("surge.cooldownMul");
            double due = Math.max(0.0, (double)debt - this.progress[s]);
            double during = Math.min((double)this.surge, due / fast);
            return due == 0.0 ? 0 : Math.max(1, (int)Math.ceil(during + Math.max(0.0, due - during * fast) / normal - 1.0E-9));
        }

        double boost() {
            return (1.0 + (double)Math.min(50, this.charge) * 0.006) * (this.surge > 0 ? this.this$0.d("surge.damageMul") : 1.0);
        }

        int price(Plan q) {
            return this.this$0.price(q.price, this.surge > 0, this.capacity());
        }

        void tick() {
            double speed = this.growth.haste / (this.surge > 0 ? this.this$0.d("surge.cooldownMul") : 1.0);
            this.lock = this.recover(0, this.lock, speed);
            for (int i = 1; i <= 6; ++i) {
                this.cd[i] = this.recover(i, this.cd[i], speed);
            }
            if (this.ultimateCd > 0) {
                --this.ultimateCd;
            }
            if (this.surge > 0) {
                --this.surge;
            }
            this.mana = Math.min(this.capacity(), this.mana + this.regen());
            if (this.evade > 0) {
                --this.evade;
            }
        }

        String reject(Plan q, int running) {
            if (!this.mode) {
                return "\uc804\ud22c \ubaa8\ub4dc\uac00 \uaebc\uc838 \uc788\uc2b5\ub2c8\ub2e4";
            }
            if (q.n > 1 && this.lock > 0) {
                return "\uc601\ucc3d \uac04\uaca9 \u00b7 " + Math.ceil((double)this.remaining(0, this.lock) / 2.0) / 10.0 + "\ucd08";
            }
            if (q.n > 1 && running >= this.this$0.i("limit.chants")) {
                return "\ub3d9\uc2dc \uc601\ucc3d \ud55c\ub3c4";
            }
            for (int s = 1; s <= 6; ++s) {
                if (q.cool[s] <= 0 || this.cd[s] <= 0) continue;
                return NAME[s] + " \u00b7 " + Math.ceil((double)this.remaining(s, this.cd[s]) / 2.0) / 10.0 + "\ucd08";
            }
            if (this.mana + 1.0E-7 < (double)this.price(q)) {
                return "\ub9c8\ub098 \ubd80\uc871 \u00b7 " + this.price(q) + " \ud544\uc694";
            }
            return "";
        }

        int pay(Plan q) {
            ++this.serial;
            int cost = this.price(q);
            q.rate = (double)cost / (double)Math.max(1, q.price);
            this.mana = Math.max(0.0, this.mana - (double)cost);
            if (q.n > 1) {
                this.lock = this.this$0.i("chant.lockoutTicks");
                this.progress[0] = 0.0;
            }
            for (int s = 1; s <= 6; ++s) {
                if (q.cool[s] <= 0) continue;
                this.stamp[s] = this.serial;
                this.total[s] = this.cd[s] = q.cool[s];
                this.progress[s] = 0.0;
            }
            return this.serial;
        }

        double refund(Plan q, int reached, int ticket) {
            double amount = 0.0;
            boolean[] done = new boolean[7];
            for (int k = 0; k < q.n; ++k) {
                int s = q.skill[k];
                if (k >= reached) {
                    amount += q.costs[k] * this.this$0.d("chant.refund") * q.rate;
                    if (!done[s] && this.stamp[s] == ticket) {
                        this.cd[s] = (int)Math.ceil((double)this.cd[s] * (1.0 - this.this$0.d("chant.refund")));
                    }
                }
                done[s] = true;
            }
            this.mana = Math.min(this.capacity(), this.mana + amount);
            return amount;
        }

        int credit(String code, int reached, boolean useful, int fromCycle) {
            if (!useful || reached <= 0 || fromCycle != this.cycle || this.used.get(Grimoire.index(code)) || this.charge >= this.this$0.required) {
                return 0;
            }
            this.used.set(Grimoire.index(code));
            int grant = Math.min(this.this$0.required - this.charge, Math.min(code.length(), reached));
            this.charge += grant;
            return grant;
        }

        void consume() {
            this.charge = 0;
            this.used.clear();
            ++this.cycle;
        }
    }

    final class Plan {
        final String code;
        final int[] skill;
        final int[] ordinal;
        final int[] cool;
        final int[] cap;
        final boolean[] split;
        final double[] costs;
        final int n;
        final int price;
        double rate;

        Plan(Grimoire this$0, String input) {
            Objects.requireNonNull(this$0);
            this.skill = new int[4];
            this.ordinal = new int[4];
            this.cool = new int[7];
            this.cap = new int[4];
            this.split = new boolean[4];
            this.costs = new double[4];
            this.rate = 1.0;
            if (!Grimoire.valid(input)) {
                throw new IllegalArgumentException("chant");
            }
            this.code = input;
            this.n = this.code.length();
            int[] count = new int[7];
            double sum = 0.0;
            int swords = 1;
            for (int k = 0; k < this.n; ++k) {
                int s;
                int n = s = (this.skill[k] = this.code.charAt(k) - 48);
                count[n] = count[n] + 1;
                int ord = this.ordinal[k];
                this.cool[s] = (int)Math.round(20.0 * this$0.d("s" + s + ".cd") * this$0.v("chant.cdStackMul", ord));
                boolean bl = this.split[k] = s == 1 && k > 0 && (this.skill[k - 1] == 3 || this.split[k - 1]);
                if (s == 3) {
                    swords *= (int)this$0.v("s3.mult", ord);
                }
                this.cap[k] = s == 3 ? swords : (this.split[k] ? this$0.i("s1.maxBranch") : 1);
                double load = switch (s) {
                    case 3 -> this$0.v("s3.genCost", ord);
                    case 1 -> {
                        if (this.split[k]) {
                            yield 1.0 + this$0.d("s1.branchCost") * (double)(this.cap[k] - 1);
                        }
                        yield 1.0;
                    }
                    case 4 -> 1.0;
                    default -> this$0.v("repeat.deployCost", ord);
                };
                this.costs[k] = this$0.d("s" + s + ".mana") * this$0.v("chant.stageCostMul", k) * load;
                sum += this.costs[k];
            }
            this.price = (int)Math.ceil(sum - 1.0E-9);
        }
    }
}

