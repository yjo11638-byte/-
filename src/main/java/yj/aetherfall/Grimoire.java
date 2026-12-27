package yj.aetherfall;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Immutable rules shared with the HUD. No external list of combos on the gameplay path. */
final class Grimoire {
  static final String FILE = "mage_rules.properties";
  static final String[] NAME = {"", "차원절개", "특이점", "천체병장", "허수보행", "차원문", "시간동결", "창세 이전"};
  static final String DEFAULT;

  static {
    try (var in = Grimoire.class.getResourceAsStream("/" + FILE)) {
      DEFAULT = new String(Objects.requireNonNull(in).readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private final Map<String, double[]> values = new TreeMap<>();
  final String wire;
  final int maximum, required;
  final double regeneration;

  Grimoire(String text) {
    Properties p = read(DEFAULT), actual = read(text);
    StringBuilder b = new StringBuilder();
    for (String key : new TreeSet<>(p.stringPropertyNames())) {
      String val = actual.getProperty(key, p.getProperty(key)).trim();
      double[] array = Arrays.stream(val.split(",")).mapToDouble(Double::parseDouble).toArray();
      if (array.length != p.getProperty(key).split(",").length)
        throw new IllegalArgumentException(key);
      for (double d : array) {
        if (!Double.isFinite(d)
            || d < 0
            || d > 100000
            || d == 0
                && !key.matches(
                    "resist.*|mage.*|.*(damage|mana|cd|refund|lead|regenPerSec|scatter|Penalty)"))
          throw new IllegalArgumentException(key);
      }
      values.put(key, array);
      b.append(key).append('=').append(val).append('\n');
    }
    wire = b.toString();
    maximum = i("mana.max");
    required = i("ultimate.required");
    regeneration = d("mana.regenPerSec") / 20;
    int product = 1, sum = 0;
    for (int k = 0; k < 4; k++) {
      double mult = v("s3.mult", k);
      if (mult > 72 || mult != (int) mult) throw new IllegalArgumentException("s3.mult");
      product *= (int) mult;
      sum += product;
    }
    if (sum > 512
        || required < 1
        || maximum < 1
        || i("limit.projectiles") > 512
        || i("limit.chants") > 4
        || i("limit.fields") > 4
        || d("chant.refund") > 1
        || i("s1.maxBranch") > 8
        || i("s5.maxPass") > 8
        || d("s2.radius") > 32
        || d("s6.radius") > 32
        || d("s5.range") > 128
        || d("s1.speed") > 16
        || d("s3.speed") > 16
        || d("resist.magic") > 1
        || d("mage.healthPenalty") >= 1
        || d("mage.armourPenalty") > 1
        || wire.length() > 8192) throw new IllegalArgumentException("Unsafe mage settings");
    for (var kv : values.entrySet())
      for (double x : kv.getValue()) {
        String key = kv.getKey();
        if ((key.endsWith("Ticks") || key.matches(".*(Period|Hits|Branch|Pass)|limit\\..*"))
                && x < 1
            || key.startsWith("resist.") && !key.equals("resist.magic") && x > 1
            || (key.endsWith(".range") || key.endsWith(".dist")) && x > 128)
          throw new IllegalArgumentException(key);
      }
  }

  static Properties read(String s) {
    try {
      Properties p = new Properties();
      p.load(new StringReader(s));
      return p;
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  static Grimoire load(Path config) {
    try {
      Path f = config.resolve(FILE);
      if (!Files.exists(f)) {
        Files.createDirectories(config);
        Files.writeString(f, DEFAULT, StandardOpenOption.CREATE_NEW);
      }
      return new Grimoire(Files.readString(f));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  double d(String key) {
    return values.get(key)[0];
  }

  int i(String key) {
    return (int) Math.round(d(key));
  }

  double v(String key, int n) {
    return values.get(key)[n];
  }

  static boolean valid(String code) {
    if (code == null || code.isEmpty() || code.length() > 4) return false;
    for (int n = 0; n < code.length(); n++)
      if (code.charAt(n) < '1' || code.charAt(n) > '6') return false;
    return true;
  }

  static int index(String code) {
    int k = 0;
    for (int j = 0; j < code.length(); j++) k = 6 * k + code.charAt(j) - '0';
    return k;
  }

  static String code(int index) {
    String s = "";
    while (index > 0) {
      index--;
      s = (1 + index % 6) + s;
      index /= 6;
    }
    return s;
  }

  final class Plan {
    final String code;
    final int[] skill = new int[4], ordinal = new int[4], cool = new int[7], cap = new int[4];
    final boolean[] split = new boolean[4];
    final double[] costs = new double[4];
    final int n, price;

    Plan(String input) {
      if (!valid(input)) throw new IllegalArgumentException("chant");
      code = input;
      n = code.length();
      int[] count = new int[7];
      double sum = 0;
      int swords = 1;
      for (int k = 0; k < n; k++) {
        int s = skill[k] = code.charAt(k) - '0', ord = ordinal[k] = count[s]++;
        cool[s] = (int) Math.round(20 * d("s" + s + ".cd") * v("chant.cdStackMul", ord));
        split[k] = s == 1 && k > 0 && (skill[k - 1] == 3 || split[k - 1]);
        if (s == 3) swords *= (int) v("s3.mult", ord);
        cap[k] = s == 3 ? swords : split[k] ? i("s1.maxBranch") : 1;
        double load =
            switch (s) {
              case 3 -> v("s3.genCost", ord);
              case 1 -> split[k] ? 1 + d("s1.branchCost") * (cap[k] - 1) : 1;
              case 4 -> 1;
              default -> v("repeat.deployCost", ord);
            };
        sum += costs[k] = d("s" + s + ".mana") * v("chant.stageCostMul", k) * load;
      }
      price = (int) Math.ceil(sum - 1e-9);
    }
  }

  /** All times are server ticks. Cycle prevents a lingering gate scoring into the next ultimate. */
  final class Book {
    double mana = maximum;
    int charge, cycle, lock, evade;
    boolean mode, ignore;
    final BitSet used = new BitSet(1555);
    final int[] cd = new int[7], total = new int[7];
    final int[] stamp = new int[7];
    int serial;

    void tick() {
      mana = Math.min(maximum, mana + regeneration);
      if (lock > 0) lock--;
      if (evade > 0) evade--;
      for (int i = 1; i <= 6; i++) if (cd[i] > 0) cd[i]--;
    }

    String reject(Plan q, int running) {
      if (!mode) return "전투 모드가 꺼져 있습니다";
      if (q.n > 1 && lock > 0) return "영창 간격 · " + lock + "t";
      if (q.n > 1 && running >= i("limit.chants")) return "동시 영창 한도";
      for (int s = 1; s <= 6; s++)
        if (q.cool[s] > 0 && cd[s] > 0) return NAME[s] + " · " + Math.ceil(cd[s] / 2.) / 10 + "초";
      if (mana + 1e-7 < q.price) return "마나 부족 · " + q.price + " 필요";
      return "";
    }

    int pay(Plan q) {
      serial++;
      mana = Math.max(0, mana - q.price);
      if (q.n > 1) lock = i("chant.lockoutTicks");
      for (int s = 1; s <= 6; s++)
        if (q.cool[s] > 0) {
          stamp[s] = serial;
          total[s] = cd[s] = q.cool[s];
        }
      return serial;
    }

    double refund(Plan q, int reached, int ticket) {
      double amount = 0;
      boolean[] done = new boolean[7];
      for (int k = 0; k < q.n; k++) {
        int s = q.skill[k];
        if (k >= reached) {
          amount += q.costs[k] * d("chant.refund");
          if (!done[s] && stamp[s] == ticket)
            cd[s] = (int) Math.ceil(cd[s] * (1 - d("chant.refund")));
        }
        done[s] = true;
      }
      mana = Math.min(maximum, mana + amount);
      return amount;
    }

    int credit(String code, int reached, boolean useful, int fromCycle) {
      if (!useful
          || reached <= 0
          || fromCycle != cycle
          || used.get(index(code))
          || charge >= required) return 0;
      used.set(index(code));
      int grant = Math.min(required - charge, Math.min(code.length(), reached));
      charge += grant;
      return grant;
    }

    void consume() {
      charge = 0;
      used.clear();
      cycle++;
    }
  }
}
