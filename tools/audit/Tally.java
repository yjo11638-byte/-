package yj.aetherfall;

import java.util.*;

/** Counts what became of shots, passages and chants, in the game and in the calculator alike. */
final class Tally implements ArcaneWorld.Witness {
  static final class Row { int shots, struck, wall, spent; double victims, wide, power, dealt; int close; }
  final TreeMap<String, Row> rows = new TreeMap<>();
  final int[] reached = new int[5], planned = new int[5];
  final TreeMap<String, int[]> passages = new TreeMap<>();

  final List<String> misses = new ArrayList<>();
  Row row(String k) { return rows.computeIfAbsent(k, x -> new Row()); }

  public void shot(ArcaneWorld.Shot s) {
    if (s.hits.isEmpty() && misses.size() < 14) misses.add(String.format(Locale.ROOT, "%s %s step %d from %.1f,%.1f,%.1f to %.1f,%.1f,%.1f dir %.2f,%.2f,%.2f goal %.1f,%.1f,%.1f age %d left %.1f %s wide %.1f",
        s.c.plan.code, s.how, s.step + 1, s.origin.x, s.origin.y, s.origin.z, s.p.x, s.p.y, s.p.z, s.dir.x, s.dir.y, s.dir.z, s.goal.x, s.goal.y, s.goal.z, ArcaneWorld.clock - s.born, s.range, s.stopped_ ? "wall" : "", s.wide));
    for (String k : new String[] {s.kind + " all", s.kind + " " + s.how}) {
      Row r = row(k);
      r.shots++;
      r.power += s.power;
      r.victims += s.hits.size();
      if (!s.hits.isEmpty()) r.struck++;
      else {
        if (s.stopped_) r.wall++; else r.spent++;
        if (s.wide < 1.2) r.close++;
        r.wide += Math.min(8, s.wide);
      }
    }
  }

  public void passage(ArcaneWorld.Cast c, int n, int hits) {
    int[] p = passages.computeIfAbsent("step" + (n + 1), k -> new int[3]);
    p[0]++; p[1] += hits; if (hits == 0) p[2]++;
  }

  public void over(ArcaneWorld.Cast c) {
    if (c.echo) return;
    planned[c.plan.n] += 1;
    reached[c.plan.n] += c.reached == c.plan.n ? 1 : 0;
  }

  String text() {
    var b = new StringBuilder();
    rows.forEach((k, r) -> b.append(String.format(Locale.ROOT, "%-16s shots=%-5d struck=%3d%% victims/shot=%.2f  missed: wall=%d spent=%d by %.1f blocks, close=%d%n",
        k, r.shots, 100 * r.struck / Math.max(1, r.shots), r.victims / Math.max(1, r.shots), r.wall, r.spent, r.wide / Math.max(1, r.shots - r.struck), r.close)));
    passages.forEach((k, p) -> b.append(String.format(Locale.ROOT, "passage %s n=%d victims=%.2f empty=%d%%%n", k, p[0], (double) p[1] / p[0], 100 * p[2] / p[0])));
    for (int n = 1; n < 5; n++) if (planned[n] > 0) b.append("chants of ").append(n).append(": complete ").append(reached[n]).append('/').append(planned[n]).append('\n');
    misses.forEach(m -> b.append("miss ").append(m).append('\n'));
    return b.toString();
  }
}
