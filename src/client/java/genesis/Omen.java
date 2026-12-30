package genesis;

import static genesis.Astral.*;
import static java.lang.Math.*;

import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import yj.aetherfall.MageNet.Glyph;

/**
 * What the two fields add to a fight. A broken shield over an enemy: it is weakened, and whoever strikes it strikes
 * harder. A clock behind it: what it loses while time stands still is counted and comes a second time. Stones around a
 * singularity: the harm it has swallowed, which it gives back when it closes. All of them were modelled in Blender.
 */
final class Omen {
  private static final double TAU = Math.PI * 2;
  private static final int BLOOD = 0xff2f4c, HOUR = 0x35e6b8, ABYSS = 0x8f55ff, FROST = 0xdffff4, DAWN = 0xeadcff;
  /** How many of each there are in this picture. The later ones are drawn with less. */
  private static int wards, clocks, blows, novas;

  static void begin() { wards = clocks = blows = novas = 0; }

  static void draw(Trace s, Vec3 p, double elapsed, double off) {
    switch (s.g.kind()) {
      case 36 -> ward(s, place(s.g, 1600000000, p), elapsed, off);
      case 37 -> clock(s, place(s.g, 1700000000, p), elapsed, off);
      case 38 -> nova(s.g, p, elapsed);
      default -> strike(s.g, p, elapsed);
    }
  }

  /** The middle of the enemy, as it moves in this picture and not as the server last told it. */
  private static Vec3 place(Glyph g, int from, Vec3 p) {
    var mc = Minecraft.getInstance();
    var e = mc.level == null ? null : mc.level.getEntity(g.id() + from);
    return e == null ? p : e.getPosition(mc.getDeltaTracker().getGameTimeDeltaPartialTick(false)).add(0, .5 * e.getBbHeight(), 0);
  }

  /** In a long chant everything takes part of its colours. */
  private static int hue(Glyph g, int own) {
    return Figure.one(g.whole()) ? mix(own, Figure.tone(g.whole()).main, .45) : own;
  }

  // ---- The broken shield: it swings before the enemy whole, a star strikes it, and it stays in two halves.
  private static void ward(Trace s, Vec3 p, double elapsed, double off) {
    Glyph g = s.g;
    double d = p.distanceTo(eye), h = g.dir().y;
    if (d > 56 || ++wards > 40) return;
    double wait = min(elapsed, 5), age = g.age() + wait, left = g.left() + 1 - wait, end = clamp1(off / 6);
    double size = (.150 + .055 * min(4.5, h)) * min(2.3, max(1, d / 11));
    double a = ease((d - 1.4) / 1.6) * ease(age / 1.6) * (1 - end * end) * (left < 16 && off <= 0 ? .66 + .34 * cos(t * 21) : 1);
    Vec3 q = p.add(0, .5 * h + 1.20 * size + .17 + .03 * sin(t * 1.9 + g.id()), 0);
    Vec3[] v = Mantle.turned(Mantle.toward(q), .30 * sin(t * 1.1 + g.id() * .7), 0);
    boolean light = d > 9 || wards > 6;
    double hit = age - 3.4, white = hit < 0 ? .25 : 1 - ease(hit / 6), fall = .85 * end;
    if (d > 24 || wards > 14) {
      Relics.put("ward", q, v[0], v[1], v[2], size, BLOOD, a, true).white(white).apart(fall).lenient(.88, .9);
      return;
    }
    double x = clamp1(hit / 4.5), gap = .135 * (1 - pow(1 - x, 3)) * (1 + .95 * sin(PI * x)) + .010 * sin(t * 2.3 + g.id()) * x, large = size * (1 + .55 * (1 - ease(age / 2.6)));
    for (int e : new int[] {-1, 1}) {
      Vec3[] w = Mantle.turned(v, 0, -e * 1.25 * gap);
      Relics.put(e < 0 ? "wardl" : "wardr", q.add(v[0].scale(e * gap * size)), w[0], w[1], w[2], large, BLOOD, a, light).white(white).apart(fall).lenient(.88, .9);
    }
    double far = 1 - ease((age - 1.3) / 2.1);
    Vec3[] w = Mantle.turned(v, 0, 1.7 * far);
    Relics.put("wardc", q.add(v[2].scale(size * (.05 + 3.2 * far))), w[0], w[1], w[2], size * (1 + .5 * far), BLOOD, a * ease(age / 1.2), light)
        .white(max(white, far)).apart(fall).lenient(.86, 1.1);
    if (hit > 0 && hit < 3 && wards <= 6) star(Mantle.front(q, .3), size * 3.2 * (1 - hit / 3), 0xffb9c2, a * (1 - hit / 3));
  }

  // ---- The wound clock: an hour lights up for every twelfth of its health that the enemy loses. When time goes on
  // the hands run back, the clock falls into the body and breaks out of it as a second blow.
  private static double span(Glyph g) { return min(3.4, .34 * g.dir().y + .30 * g.dir().x + .20); }

  private static void clock(Trace s, Vec3 p, double elapsed, double off) {
    Glyph g = s.g;
    double dt = min(.1, (now - s.eased) * 1e-9), d = p.distanceTo(eye);
    s.eased = now;
    s.framed += (g.flags() - s.framed) * (1 - exp(-8 * dt));
    if (s.framed < .04 || d > 48 || ++clocks > 26) return;
    double left = g.left() + 1 - min(elapsed, 5), r = span(g), back = clamp1((20 - left) / 20), in = 1 - pow(clamp1((5 - left) / 5), 2.6), end = clamp1(off / 6);
    double a = ease((d - 1.3) / 1.8) * (1 - end), fresh = clamp1(g.flags() - s.framed);
    Vec3 q = p.add(unit(p.subtract(eye), Z).scale(.5 * g.dir().x + .26)).add(0, .08 * g.dir().y, 0);
    Vec3[] v = Mantle.toward(q);
    boolean light = d > 11 || clocks > 4;
    int hue = hue(g, HOUR);
    double turn = PI / 2 - TAU * s.framed / 12 + TAU * 3 * back * back * back;
    var face = Mantle.turned(v, 0, .55 * TAU * back * back * back);
    Relics.back(Relics.put("clock", q, face[0], face[1], face[2], r, hue, a, light).open(ease(s.framed / .7) * in).white(max(.55 * fresh, max(1 - ease(s.framed / 1.1), 1 - in))).lit(s.framed + .02)
        .apart(.8 * end).lenient(.62, 1.1));
    if (clocks > 14) return;
    for (int k = 0; k < 2; k++) {
      var w = Mantle.turned(v, 0, k == 0 ? turn : 2.2 + .27 * turn);
      Relics.back(Relics.put(k == 0 ? "handl" : "hands", q.add(v[2].scale(.05 * r)), w[0], w[1], w[2], r, hue, a, light).open(ease(s.framed / .7) * in).white(.7 * back * back).apart(.8 * end).lenient(.62, 1.1));
    }
  }

  private static void strike(Glyph g, Vec3 p, double t) {
    double d = p.distanceTo(eye), r = span(g), w = .45 + .55 * g.flags() / 15.;
    if (t >= 15 || d > 72) return;
    boolean full = ++blows <= 5, clock = blows <= 8; // a whole pack at once is a storm of splinters
    double near = ease((d - 1.4) / 2.4), u = clamp1(t / 13), out = 1 - pow(1 - u, 2.6);
    int hue = hue(g, HOUR);
    Vec3 q = Mantle.front(p, g.dir().x);
    Vec3[] v = Mantle.turned(Mantle.toward(q), .25 * sin(g.id()), -.9 * out);
    if (t < 3.2) star(q, (.9 + 1.5 * w) * (1 - t / 3.2), FROST, near * (1 - t / 3.2));
    if (clock) Relics.put("clock", q, v[0], v[1], v[2], r * (.92 + .45 * out), hue, near * (1 - pow(u, 3)), !full || d > 14).lit(12 * w).white(1 - t / 3.6).apart(.02 + .90 * pow(u, .72)).lenient(.5, 1.6);
    Relics.put("shards", q, v[0], v[1], v[2], r * (.8 + .5 * w), hue, near, true).white(1 - t / 3).apart(.10 + .88 * pow(u, .55)).lenient(.5, 1.6);
    if (blows > 3) return;
    wash(6, .9);
    lens(p, r * (1.3 + w), 7, near * pow(1 - u, 1.6), out, 1, UP, t);
    wash(0, 0);
  }

  // ---- What a singularity has swallowed: up to fifteen stones that circle it. They fall into the point as it closes.
  static double load(Trace s) {
    double dt = min(.1, (now - s.weighed) * 1e-9);
    s.weighed = now;
    return s.load += ((s.g.flags() >> 2) - s.load) * (1 - exp(-6 * dt));
  }

  static void motes(Trace s, Vec3 p, Vec3 axis, double r, double a, double left) {
    if (s.load < .05) return;
    double d = p.distanceTo(eye), base = r * .058 * (1 + .5 * s.load / 15), hold = pow(clamp1(left / 6), 1.4);
    Vec3 e = unit(axis.cross(new Vec3(.61, .13, .78)), X), k = axis.cross(e);
    int hue = hue(s.g, ABYSS), rim = mix(hue, 0xffffff, .45);
    a *= ease((d - 1.2) / 2.2);
    for (int j = 0; j < 15 && j < s.load; j++) {
      double in = clamp1((s.load - j) / .85), orbit = base * (3.3 + 1.7 * hash(j + .5)), far = hold * (orbit + (.8 * r - orbit) * pow(1 - ease(in), 1.5));
      double turn = j * 2.39996 + t * (2.1 - .8 * hash(j + .5)) + 2.6 * (1 - in) + 4.2 * pow(1 - hold, 1.5), rise = hold * (hash(j + 9.) - .5) * .62 * base;
      Vec3 way = polar(e, k, turn + PI / 2, 1).subtract(polar(e, k, turn, .9 * (1 - in) + .8 * (1 - hold))).normalize();
      Vec3 q = p.add(polar(e, k, turn, far)).add(axis.scale(rise)), z = unit(eye.subtract(q).subtract(way.scale(eye.subtract(q).dot(way))), UP);
      double show = a * ease(in * 2);
      Relics.put("mote", q, way, z.cross(way), z, base * (.44 + .16 * hash(j + 3)) * (.6 + .4 * hold), hue, show, d > 9).white(max(1 - in, 1 - hold)).lenient(.93, .5);
      Vec3 last = q;
      for (int i = 1; i <= 5; i++) {
        Vec3 o = p.add(polar(e, k, turn - .15 * i, far * (1 + .035 * i * (1 + 3 * (1 - hold))))).add(axis.scale(rise));
        taper(o, last, .020 * base * (6 - i), .020 * base * (7 - i), i < 3 ? rim : hue, show * .55 * (1 - i / 6.), 1.6);
        last = o;
      }
    }
    if (left >= 7) return;
    // Everything around is drawn into the one point.
    double pull = 1 - clamp1(left / 7), weight = clamp1(s.load / 9);
    Vec3 x = right(p), y = rise(p, x);
    for (int j = 0; j < 30; j++) {
      double u = (hash(j + 3) + pull * 1.35) % 1, far = r * .85 * pow(1 - u, 1.3), turn = j * 2.39996 + 1.5 * u;
      Vec3 q = p.add(polar(x, y, turn, far)), o = p.add(polar(x, y, turn - .14, far + r * .20 * sin(PI * u)));
      taper(q, o, .0030 * r, 0, j % 3 == 0 ? rim : hue, a * pull * (.35 + .65 * weight) * sin(PI * min(1, u * 1.1)), 1.9);
    }
    star(Mantle.front(p, .5), (.5 + 1.1 * weight) * pull, DAWN, a * pull);
  }

  /** The one point breaks open. */
  private static void nova(Glyph g, Vec3 p, double t) {
    double d = p.distanceTo(eye), w = clamp1(g.dir().y / 15), size = g.dir().x * (.36 + .38 * w);
    if (t >= 24 || d > 110) return;
    boolean full = ++novas <= 2;
    double near = .30 + .70 * ease((d - 1.5) / (1 + .8 * size)), grow = 1 - pow(1 - clamp1(t / 3.4), 3), u = clamp1((t - 3) / 14), out = 1 - pow(1 - clamp1(t / 13), 3);
    int hue = hue(g, ABYSS), rim = mix(hue, 0xffffff, .5);
    Vec3[] v = Mantle.turned(new Vec3[] {X, UP, Z}, hash(g.id()) * TAU + .035 * t, 0);
    Relics.put("nova", p, v[0], v[1], v[2], size * (.20 + .80 * grow), hue, near, !full || d > 40).deep().white(1 - ease(t / 6.5)).apart(pow(u, 1.25)).lenient(.55, .5 * size);
    Relics.put("shards", p, v[0], v[1], v[2], size * .95, hue, near, true).white(1 - ease(t / 5)).apart(.10 + .88 * pow(clamp1(t / 15), .5)).lenient(.55, .5 * size);
    Vec3 q = Mantle.front(p, .8);
    if (t < 4) star(q, (1.6 + 2.6 * w) * (1 - t / 4), DAWN, near * (1 - t / 4));
    // A wave over the ground as far as the pull has reached.
    if (t < 13) {
      double far = g.dir().x * (.12 + .88 * out), thin = pow(1 - clamp1(t / 13), 1.4);
      Vec3 floor = p.add(0, -.55, 0);
      ring(floor, X, Z, far, .085 * thin + .004, rim, near * thin);
      ring(floor, X, Z, far * .90, .030 * thin + .002, GOLD, near * thin * .8);
      for (int j = 0; j < 24; j++) {
        double at = j * TAU / 24 + hash(j) * .2, l = far * (.10 + .16 * hash(j + 7)) * thin;
        Vec3 way = polar(X, Z, at, 1);
        taper(floor.add(way.scale(far)), floor.add(way.scale(far - l)).add(0, .02, 0), .055 * thin, 0, j % 3 == 0 ? GOLD : hue, near * thin, 1.7);
      }
    }
    if (full) lens(p, g.dir().x * (.75 + .35 * w), 7, near * pow(1 - clamp1(t / 13), 1.5), out, 1, UP, t);
  }
}
