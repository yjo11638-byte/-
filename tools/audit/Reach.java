package yj.aetherfall;
import java.util.*;
import static java.lang.Math.*;
/** What the ten ways to the ultimate do in the four scenes.   -Dset=key=factor,key=factor changes rules, every other number stays. */
final class Reach {
  static String text() {
    String t = Grimoire.DEFAULT;
    for (String kv : System.getProperty("set", "").trim().split("[,\\s]+")) {
      if (kv.isBlank()) continue;
      String[] a = kv.split("=");
      double by = Double.parseDouble(a[1]);
      t += "\n" + a[0] + "=" + String.join(", ", Arrays.stream(Grimoire.numbers(Grimoire.read(t).getProperty(a[0]))).mapToObj(x -> String.format(Locale.ROOT, "%.4f", x * by)).toList()) + "\n";
    }
    return t;
  }
  public static void main(String[] args) {
    Locale.setDefault(Locale.ROOT);
    int fights = Integer.parseInt(args[0]);
    var b = new StringBuilder(System.getProperty("name", "") + "  ");
    for (int scene = 0; scene < 4; scene++) {
      var cases = new ArrayList<Fight.Case>();
      cases.add(new Fight.Case(scene, false, 10, 0, 0));
      for (int k = 1; k < fights; k++) cases.add(new Fight.Case(scene, k % 3 == 0, 14, .125, 500 + k));
      double rate = 0, time = 0, early = 0, held = 0, calm = 0, back = 0; int n = 0;
      for (var way : Combo.WAYS) {
        if (way.round()) continue;
        int[] list = Fight.codes(Fight.order(way));
        for (var r : cases.parallelStream().map(c -> Fight.play(list, c)).toList()) if (r.done()) { rate += r.hurt() / r.time(); time += r.time(); early += r.early(); back += r.back() / r.hurt(); held += r.held(); calm += r.calm(); n++; }
      }
      b.append(String.format("| %s %6.1f /s  %4.1f s to 50  first15 %6.0f  held %2.0f%%  back %2.0f%% ", Arena.SCENE[scene], rate / n, time / n, early / n, 100 * held / n, 100 * back / n));
    }
    System.out.println(b);
  }
}
