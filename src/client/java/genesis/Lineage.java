package genesis;

import static genesis.Astral.*;
import static genesis.Astral.TAU;
import static java.lang.Math.*;

import net.minecraft.world.phys.Vec3;

/**
 * What a chant leaves in its spells. Every shape here follows from the digits of the chant alone:
 * the passage in which the remains of one skill turn into the next (36 pairs), the marks of all
 * earlier steps on whatever a step has made, and the seal of the whole chant at its beginning. So
 * each of the 1,554 chants has a look of its own, and none of them is a hand-made exception.
 */
final class Lineage {
  private Lineage() {}

  // One hue per skill, taken from its icon: ice, violet, gold, azure, rose, teal.
  static final int[] HUE = {0xffffff, 0x9fe6ff, 0x9b6cff, 0xffc04a, 0x35a4ff, 0xff8fdc, 0x55f0cb};
  static final int[] RIM = {0xffffff, 0xe9fbff, 0xe4d3ff, 0xffffd6, 0xcdeaff, 0xffe3f6, 0xe2fff5};
  static final int[] BODY = {0x444444, 0x2a6f96, 0x3c1f7c, 0x935b29, 0x12508f, 0x7d2b66, 0x17705f};
  static final int[] DEEP = {0, 0x04101f, 0x0b0519, 0x1d1008, 0x030c20, 0x1b0716, 0x031713};

  private static final int[][] chains = new int[1555][];

  /** The skills behind a number of Grimoire.index, first step first. */
  static int[] chain(int line) {
    if (line < 0 || line >= chains.length) line = 0;
    int[] c = chains[line];
    if (c == null) {
      int n = 0;
      for (int k = line; k > 0; k = (k - 1) / 6) n++;
      c = new int[n];
      for (int k = line; k > 0; k = (k - 1) / 6) c[--n] = 1 + (k - 1) % 6;
      chains[line] = c;
    }
    return c;
  }

  /** The skill whose place this object has taken, 0 for the first step. */
  static int parent(int[] c) {
    return c.length > 1 ? c[c.length - 2] : 0;
  }

  /** Whether all steps so far are the same skill. Those keep the plain look of the skill. */
  static boolean pure(int[] c) {
    for (int k : c) if (k != c[0]) return false;
    return true;
  }

  // ---- Marks: one small emblem per skill, the same figures as on the icons ----------------------

  /** At q, "out" and "along" are unit vectors, h is the height of the emblem in blocks. */
  static void mark(int k, Vec3 q, Vec3 out, Vec3 along, double h, double a) {
    if (a < .012) return;
    int hue = HUE[k], rim = RIM[k];
    switch (k) {
      case 1 -> { // a slanted cut with a hot core
        Vec3 u = along.scale(1.25 * h).add(out.scale(.52 * h));
        Vec3 v = out.scale(.11 * h).subtract(along.scale(.045 * h));
        tri(q.add(u), q.add(v), q.subtract(u), hue, a, 1.35);
        tri(q.add(u), q.subtract(v), q.subtract(u), BODY[k], a, 1.3);
        taper(q.subtract(u.scale(.85)), q.add(u.scale(.95)), .012 * h, .03 * h, rim, a, 2.);
      }
      case 2 -> { // a dark core inside its ring, with one trailing arm
        for (int j = 0; j < 8; j++)
          tri(q, q.add(polar(out, along, j * TAU / 8, .3 * h)), q.add(polar(out, along, (j + 1) * TAU / 8, .3 * h)), DEEP[k], a * .96, 1);
        arc(q, out, along, .34 * h, 0, TAU, .035 * h, rim, a, 14);
        for (int j = 0; j <= 9; j++) {
          double v = j / 9.;
          link(q.add(polar(out, along, 1.1 + 2.7 * v, h * (.4 + .5 * v))), .07 * h * sin(PI * (.12 + .88 * v)), a * (1 - .5 * v));
        }
        weave(hue, 1.6);
      }
      case 3 -> { // a sword, point outward
        Vec3 tip = q.add(out.scale(.92 * h)), heel = q.subtract(out.scale(.22 * h));
        Vec3 w = along.scale(.12 * h);
        tri(tip, heel.add(w), heel, rim, a, 1.35);
        tri(tip, heel.subtract(w), heel, BODY[k], a, 1.5);
        ray(heel.add(along.scale(.34 * h)), heel.subtract(along.scale(.34 * h)), .035 * h, hue, a);
        taper(heel, q.subtract(out.scale(.7 * h)), .04 * h, .02 * h, hue, a, 1.3);
      }
      case 4 -> { // two chevrons that run along the line
        for (int j = 0; j < 2; j++) {
          Vec3 nose = q.add(along.scale((.62 - .62 * j) * h));
          for (int s = -1; s <= 1; s += 2)
            taper(nose, nose.subtract(along.scale(.6 * h)).add(out.scale(.62 * s * h)), .075 * h, .02 * h, j == 0 ? rim : hue, a, 1.7);
        }
      }
      case 5 -> { // two linked hoops
        for (int s = -1; s <= 1; s += 2) {
          Vec3 c = q.add(along.scale(.33 * s * h)).add(out.scale(.12 * s * h));
          for (int j = 0; j <= 14; j++)
            link(c.add(polar(out, along.scale(.52), j * TAU / 14, .62 * h)), .04 * h, a);
          weave(s < 0 ? hue : rim, 1.7);
        }
      }
      default -> { // an hour mark with a pearl
        taper(q.subtract(out.scale(.62 * h)), q.add(out.scale(.55 * h)), .05 * h, .085 * h, hue, a, 1.6);
        kite(q.add(out.scale(.84 * h)), out.scale(.2 * h), along.scale(.12 * h), GOLD, rim, a);
        ray(q.subtract(out.scale(.62 * h)).add(along.scale(.42 * h)), q.subtract(out.scale(.62 * h)).subtract(along.scale(.42 * h)), .03 * h, hue, a);
      }
    }
  }

  static final int[] COUNT = {0, 5, 5, 8, 9, 8, 12};

  /** A closed band of marks around c. Its line, rhythm and direction belong to the skill. */
  static void band(int k, Vec3 c, Vec3 x, Vec3 y, double r, double h, double turn, double a, boolean fine) {
    if (a < .012 || r < .02) return;
    int n = COUNT[k], hue = HUE[k];
    // A wide ring that stands right before the eye is drawn with a finer pen.
    double pen = r < 1.5 ? 1 : min(1, .22 + max(0, c.distanceTo(eye) - 1) / 9), thin = max(.0035, .045 * h * pen);
    if (k == 6) turn = tick(turn * 12 / TAU) * TAU / 12; // the clock moves in beats
    if (k == 4) turn *= 1.6;
    switch (k) {
      case 1 -> { // blades that overlap like a shutter
        for (int j = 0; j < 3; j++) {
          double from = turn + j * TAU / 3;
          for (int i = 0; i <= 18; i++) {
            double v = i / 18.;
            link(c.add(polar(x, y, from + v * 2.7, r + h * (1.1 * v - .55))), min(.055, .16 * h) * pen * sin(PI * v), a);
          }
          weave(hue, 1.75, hue, min(.12, .4 * h) * pen, .3);
        }
        return;
      }
      case 2 -> {
        for (int j = 0; j < 5; j++) {
          double from = turn + j * TAU / 5;
          for (int i = 0; i <= 14; i++) {
            double v = i / 14.;
            link(c.add(polar(x, y, from - v * 1.35, r - h * .55 * v)), min(.05, .13 * h) * pen * pow(1 - v, .7), a * (1 - .6 * v));
          }
          weave(hue, 1.7, hue, min(.1, .3 * h) * pen, .3);
        }
      }
      case 5 -> arc(c, x, y, r, 0, TAU, thin, hue, a * .55, fine ? 48 : 24);
      case 6 -> {
        arc(c, x, y, r - .62 * h, 0, TAU, thin, hue, a * .9, fine ? 48 : 24);
        if (fine)
          for (int j = 0; j < 48; j++)
            if (j % 4 != 0) {
              Vec3 d = polar(x, y, turn + j * TAU / 48, 1);
              ray(c.add(d.scale(r - .62 * h)), c.add(d.scale(r - .28 * h)), .018 * h, GOLD, a * .8);
            }
      }
      default -> {
        arc(c, x, y, r - .42 * h, 0, TAU, thin, hue, a * .85, fine ? 48 : 24);
        if (k == 3 && fine) arc(c, x, y, r - .72 * h, 0, TAU, thin * .6, GOLD, a * .6, 48);
      }
    }
    for (int j = 0; j < n; j++) {
      double u = turn + j * TAU / n;
      Vec3 out = polar(x, y, u, 1), along = polar(x, y, u + PI / 2, 1);
      if (k == 6 && !fine && j % 3 != 0) continue;
      mark(k, c.add(out.scale(r)), out, along, k == 6 && j % 3 != 0 ? h * .72 : h, a);
    }
  }

  /** One beat per unit: a quick step, then rest. */
  static double tick(double v) {
    double f = floor(v), u = v - f;
    return f + ease(u / .34) + .12 * sin(PI * clamp1((u - .30) / .22));
  }

  // ---- The seal of the whole chant, drawn as it is spoken ----------------------------------------

  /** One ring per step from the inside out, in the order in which they are spoken. */
  static void seal(int[] c, Vec3 at, Vec3 dir, double t, double life) {
    if (c.length < 2) return;
    Vec3 side = unit(dir.cross(UP), X), up = unit(side.cross(dir), UP);
    double leave = ease((t - life * .62) / (life * .38));
    Vec3 p = at.add(dir.scale(2.45 + .5 * leave));
    for (int j = 0; j < c.length; j++) {
      double u = clamp1((t - 1.6 * j) / 3.2);
      if (u <= 0) break;
      double grow = 1 - pow(1 - u, 3), a = ease(u * 1.6) * (1 - leave);
      double r = (.44 + .185 * j) * (.62 + .38 * grow) * (1 + .22 * leave), spin = (j % 2 == 0 ? 1 : -1) * (.9 * (1 - grow) + .035 * t);
      band(c[j], p, side, up, r, .125, spin + .35 * j, a * .92, true);
      if (u < 1) arc(p, side, up, r, 0, TAU, .02 * (1 - u), RIM[c[j]], a * (1 - u), 40);
    }
  }

  // ---- The passage from one skill to the next ----------------------------------------------------

  static final int STRIPS = 12, JOINTS = 13;
  // The outline of a sword from the pommel to the point: the place along it and its half width.
  private static final double[] CUT = {0, .03, .05, .17, .185, .215, .23, .36, .5, .64, .77, .88, .96, 1};
  private static final double[] BULK = {.2, .6, .3, .26, 2.5, 2.5, .95, 1, .97, .92, .86, .74, .42, 0};
  private static final Vec3[] spine = new Vec3[JOINTS + 1], wide = new Vec3[JOINTS + 1];
  private static final double[] half = new double[JOINTS + 1];
  private static final Vec3[] wake = new Vec3[JOINTS + 1];

  /** The axes a form is laid out on. d: direction of the step. n: towards the eye. */
  record Stage(Vec3 c, Vec3 d, Vec3 side, Vec3 lift, Vec3 x, Vec3 y, Vec3 n, Vec3 f, Vec3 s, boolean fan) {}

  static Stage stage(Vec3 c, Vec3 d, boolean fan) {
    Vec3 side = unit(d.cross(UP), X), x = right(c);
    Vec3 f = unit(d.multiply(1, 0, 1), Z);
    return new Stage(c, d, side, unit(side.cross(d), UP), x, rise(c, x), unit(eye.subtract(c), Z), f, unit(f.cross(UP), X), fan);
  }

  // Result of form(): a point of a strip, the way its face is wide, its half width.
  private static Vec3 at, across;
  private static double girth;

  /**
   * Point v of strip i when the twelve strips together show skill k: the lips of a cut, the arms of
   * a singularity, a ring of blades, a pair of wings, the leaves of a gate, the teeth of a clock.
   * "m" runs from 0 to 1 while the form is taken, "twin" doubles it where a skill follows itself.
   */
  private static void form(int k, int i, double v, Stage o, double m, double time, boolean twin) {
    double late = 1 - m;
    switch (k) {
      case 1 -> {
        boolean second = twin && i % 2 == 1;
        int seg = twin ? i / 2 : i % 6, lip = twin ? (seg % 2 == 0 ? 1 : -1) : i < 6 ? 1 : -1;
        double tilt = second ? -.98 : .44, l = twin ? 3.2 : 3.;
        Vec3 a = polar(o.side, o.lift, tilt, 1), b = polar(o.side, o.lift, tilt + PI / 2, 1);
        double s = -1 + 2 * (seg + 1.06 * v) / 6 + (lip * .35 + .2) * late, q = max(0, 1 - s * s);
        at = a.scale(s * l).add(b.scale(l * q * (.13 + lip * .062))).subtract(o.d.scale(.34 * l * s * s));
        across = b.scale(lip);
        girth = .064 * l * pow(q, .7) + .004;
      }
      case 2 -> { // six long arms and six short ones inside them, all sharp at both ends
        Vec3 axis = UP.subtract(o.f.scale(.22)).add(o.s.scale(.24)).normalize();
        Vec3 e = unit(axis.cross(new Vec3(.61, .13, .78)), X), g = axis.cross(e);
        boolean lesser = i % 2 == 1;
        double size = twin ? 1.8 : 3.05, w = pow(v, .85);
        double r = size * (lesser ? .74 - .40 * w : 1.06 - .58 * w) * (1 + .45 * late);
        double u = (i / 2) * TAU / 6 + (lesser ? .7 + 1.5 * w : 2.25 * w) + .10 * time + 2.1 * late;
        at = polar(e, g, u, r).add(axis.scale(.07 * size * (1 - v) * (lesser ? -1 : 1)));
        if (twin) at = at.add(polar(e, g, .09 * time + (i % 4 < 2 ? 0 : PI), 1.5));
        across = polar(e, g, u + .8, .78).add(axis.scale(.62)); // canted like the blades of a turbine
        girth = size * (lesser ? .058 : .085) * pow(sin(PI * pow(v, .8)), .85);
      }
      case 3 -> {
        double x = v * 13;
        int q = min(12, (int) x);
        double s = CUT[q] + (CUT[q + 1] - CUT[q]) * (x - q), g = BULK[q] + (BULK[q + 1] - BULK[q]) * (x - q);
        if (o.fan) { // a volley that points where it will fly
          Vec3 row = o.side.scale((i % 6 - 2.5) * .62).add(o.lift.scale(.35 + .52 * (i / 6) - .1 * abs(i % 6 - 2.5)));
          at = row.scale(1 + .6 * late).add(o.d.scale(2.2 * s - .9 - 1.6 * late));
          across = unit(o.d.cross(o.n), o.side);
          girth = .062 * g;
        } else { // a fan of swords over the victim, long and short in turn
          boolean big = i % 2 == 0;
          double u = toRadians(-14 + 208 * (i + .5) / 12), l = big ? 2.5 : 1.9;
          Vec3 out = polar(o.side, o.lift, u, 1).subtract(o.d.scale(.2)).normalize();
          at = out.scale((big ? 3.7 : 3.05) * (1 + .4 * late) - l * s);
          across = polar(o.side, o.lift, u + PI / 2, 1);
          girth = (big ? .078 : .060) * g;
        }
      }
      case 4 -> {
        int w = i < 6 ? 1 : -1, j = i % 6;
        double q = j / 5., open = .25 + .75 * m, z = twin ? 1.12 : 1.32;
        boolean low = twin && j >= 3; // four wings
        if (twin) q = (j % 3) / 2.;
        Vec3 out = o.s.scale(w);
        double span = (1.7 + .45 * sin(PI * q) - .3 * q) * z * open, high = ((low ? -.45 : 1.62) - (low ? 1.3 : 2.) * q) * z * (.4 + .6 * m);
        Vec3 root = out.scale(.2 + .24 * q).add(0, .15 - .28 * q - (low ? .25 : 0), 0).subtract(o.f.scale(.15));
        Vec3 tip = root.add(out.scale(span)).add(0, high, 0).subtract(o.f.scale(.4 + .7 * late + .6 * q));
        Vec3 ctrl = root.add(out.scale(span * (.52 + .23 * q))).add(0, high * .17 - .3 * z, 0).subtract(o.f.scale(.12 + .4 * q));
        at = Regalia.bez(root, ctrl, tip, v);
        across = unit(UP.add(out.scale(-.35)).subtract(o.f.scale(.2)), UP);
        girth = z * (.18 - .055 * q) * pow(max(0, sin(PI * pow(v, .81))), .81);
      }
      case 5 -> {
        boolean outer = twin && i % 2 == 1;
        double r = (outer ? 2.3 : 1.62) * (1 + .55 * late) * (1 + .15 * (v - .5)), step = twin ? TAU / 6 : TAU / 12;
        double u = (twin ? i / 2 : i) * step + step * 1.28 * v + (outer ? -1 : 1) * (1.7 * late + .05 * time);
        at = polar(o.s, UP, u, r).subtract(o.f.scale(outer ? .35 : 0));
        across = polar(o.s, UP, u, 1);
        girth = r * (twin ? .062 : .088) * pow(max(0, sin(PI * v)), .7); // like the leaves of an iris
      }
      default -> {
        boolean inner = twin && i % 2 == 1;
        double r = inner ? 2.4 : 3.8, step = twin ? TAU / 6 : TAU / 12, q = clamp1((v - .7) / .3);
        double beat = (1 - tick(m * 4) / 4) * 1.9;
        double u = (twin ? i / 2 : i) * step + step * .86 * min(1, v / .7) + .05 * q + (inner ? 1 : -1) * beat;
        r *= .94 + .18 * q * q + .16 * late;
        at = polar(o.x, o.y, u, r);
        across = polar(o.x, o.y, u - 1.2 * q, 1);
        girth = 3.6 * (q > 0 ? .031 * (1 - q) + .001 : .008 + .023 * ease(v / .7));
      }
    }
  }

  /** The strips do not leave all at once. How they queue up belongs to the skill that is coming. */
  private static double lag(int k, int i) {
    return switch (k) {
      case 1 -> abs(i % 6 - 2.5) / 2.5;
      case 2 -> i / 11.;
      case 3 -> abs(i - 5.5) / 5.5;
      case 4 -> i % 6 / 5.;
      case 5 -> (i < 6 ? i : 11 - i) / 5.;
      default -> i / 11.;
    };
  }

  /** Colour along a strip: the oldest step at one end, the newest at the other. */
  static int fade(int[] palette, int[] c, double v) {
    double q = clamp1(v) * (c.length - 1);
    int k = min((int) q, c.length - 2);
    return mix(palette[c[k]], palette[c[k + 1]], ease(q - k));
  }

  /**
   * from: what is left of the step before. to: where the new step stands. The strips of the old
   * form peel off, cross over and lock into the new one.
   */
  static void passage(int[] c, Vec3 from, Vec3 to, Vec3 dir, boolean fan, double a, double u, double time) {
    if (c.length < 2 || a < .01) return;
    int one = c[c.length - 2], two = c[c.length - 1];
    double reach = from.distanceTo(to), scale = .94 + .07 * c.length;
    if (min(from.distanceTo(eye), to.distanceTo(eye)) > 72) return;
    boolean twin = one == two, light = distanceLOD(to) || mesh.remaining() < 7 * 40000;
    // A passage to or from the viewer's own place must not stand in the viewer's way.
    boolean mine = to.distanceTo(eye) < 2.4;
    shy = mine || from.distanceTo(eye) < 2.4 ? 6 : 3;
    // Wings belong to the back of a figure, not to its eyes.
    if (one == 4) from = from.add(0, -.52, 0);
    if (two == 4) to = to.add(0, -.42, 0);
    Stage o = stage(from, dir, false), z = stage(to, dir, fan);
    int joints = light ? 5 : JOINTS;
    double enter = ease(u / .07), leave = 1 - ease((u - .6) / .4);
    a *= enter * leave;
    double glint = u * 2.1 - .35;
    if (one == 1) window(o, twin, (1 - ease((u - .12) / .3)) * a, u);
    if (two == 1 && !twin) window(z, false, ease((u - .42) / .18) * a, u);
    for (int i = 0; i < STRIPS; i++) {
      double m = ease((u - .06 - .17 * lag(two, i)) / .40), arch = sin(PI * m), same = 0;
      // Of the two sides of the old strip the one nearer to the new front comes to the front, all along it.
      for (int j = 1; j < joints; j += 2) {
        form(one, i, (double) j / joints, o, 1, time, false);
        Vec3 w = across;
        form(two, i, (double) j / joints, z, m, time, twin);
        same += w.dot(across);
      }
      for (int j = 0; j <= joints; j++) {
        double v = (double) j / joints;
        form(one, i, v, o, 1, time, false);
        Vec3 p = at.scale(scale), w = same < 0 ? across.scale(-1) : across;
        double g = girth * scale;
        form(two, i, v, z, m, time, twin);
        Vec3 q = at.scale(scale);
        double h = girth * scale;
        // On the way the strips swing around the new centre instead of cutting through it.
        Vec3 way = p.lerp(q, m), swing = z.n.cross(way).scale(.42 * arch * (two == 2 || two == 5 ? 1.5 : two == 6 ? -1 : .8));
        Vec3 heart = from.lerp(to, m).add(0, arch * min(2.4, reach * .11), 0);
        spine[j] = heart.add(way.scale(1 + .16 * arch)).add(swing);
        wide[j] = unit(w.lerp(across, m), z.side);
        half[j] = (g + (h - g) * m) * (1 + .35 * arch);
      }
      leaf(c, joints, mine && two == 4 ? a * (1 - ease((m - .12) / .34)) : a, glint - .5 * lag(two, i), m, light);
    }
    // The moment the last strip locks.
    double lock = clamp1((u - .5) / .28);
    if (lock > 0 && lock < 1 && two != 5 && to.distanceTo(eye) > 2)
      star(to.add(z.n.scale(.4)), (.95 - .5 * lock) * scale, RIM[two], (1 - lock) * a);
    shy = 1.6;
  }

  /** Small marks give way before they reach the eye. */
  private static double clear(Vec3 q) {
    return ease((q.distanceTo(eye) - 2) / 4);
  }

  /** The sky of another place between the lips of a cut. */
  private static void window(Stage o, boolean both, double a, double u) {
    if (a < .01) return;
    double l = 3., gap = .062 * (1 + 1.6 * u);
    Vec3 e = polar(o.side, o.lift, .44, 1), b = polar(o.side, o.lift, .44 + PI / 2, 1), top = null, low = null;
    for (int j = 0; j <= 24; j++) {
      double s = j / 12. - 1, q = 1 - s * s;
      Vec3 mid = o.c.add(e.scale(s * l)).add(b.scale(l * q * .13)).subtract(o.d.scale(.34 * l * s * s));
      Vec3 h = mid.add(b.scale(l * q * gap)), k = mid.subtract(b.scale(l * q * gap));
      if (top != null) patch(top, h, k, low, 0x0a1f42, -a * .96, -a * .96, -a * .96, -a * .96, .6);
      top = h;
      low = k;
    }
  }

  /** The collected strip as a blade of enamel: a polished ridge, a dark hollow and a bright edge. */
  private static void leaf(int[] c, int n, double a, double glint, double m, boolean light) {
    Vec3 r0 = null, m0 = null, h0 = null, l0 = null;
    int deep0 = 0, mean0 = 0, lit0 = 0, body0 = 0, hue = 0, rim = 0;
    for (int j = 0; j <= n; j++) {
      double v = (double) j / n, w = half[j];
      Vec3 p = spine[j], t = unit(spine[min(n, j + 1)].subtract(spine[max(0, j - 1)]), UP);
      Vec3 q = unit(wide[j].subtract(t.scale(wide[j].dot(t))), right(p));
      Vec3 face = q.cross(t);
      if (face.dot(eye.subtract(p)) < 0) face = face.scale(-1);
      Vec3 l = p.add(q.scale(w)), r = p.subtract(q.scale(w * .74));
      Vec3 mid = p.add(face.scale(w * .42)).subtract(q.scale(w * .08)), h = p.add(face.scale(w * .16)).add(q.scale(w * .52));
      double spark = pow(max(0, 1 - abs(v - glint) * 2.8), 2), sheen = pow(max(0, cos(4.6 * v - 5 * glint + 1.3)), 6);
      double age = v * .55 + .45 * m; // the new colour spreads along the strip
      hue = fade(HUE, c, age);
      rim = fade(RIM, c, age);
      int body = fade(BODY, c, age), deep = fade(DEEP, c, age);
      int mean = mix(body, hue, .10 + .35 * spark), lit = mix(mix(body, hue, .62), rim, min(1, .12 + .38 * sheen + .7 * spark));
      if (m0 != null) {
        facet(r0, r, mid, deep0, deep, mean, a, .95);
        facet(mid, m0, r0, mean, mean0, deep0, a, .95);
        facet(m0, mid, h, lit0, lit, mean, a, 1);
        facet(h, h0, m0, mean, mean0, lit0, a, 1);
        facet(h0, h, l, body0, body, deep, a, .9);
        facet(l, l0, h0, deep, deep0, body0, a, .9);
      }
      r0 = r;
      m0 = mid;
      h0 = h;
      l0 = l;
      deep0 = deep;
      mean0 = mean;
      lit0 = lit;
      body0 = body;
      wide[j] = q;
      wake[j] = mid;
    }
    for (int j = 0; j <= n; j++) link(spine[j].add(wide[j].scale(half[j])), .007 + .042 * half[j], a);
    weave(rim, 1.6, hue, .085, light ? 0 : .34);
    if (light) return;
    for (int j = 0; j <= n; j++) link(spine[j].subtract(wide[j].scale(half[j] * .74)), .005 + .024 * half[j], a * .9);
    weave(hue, 1.45);
    for (int j = 0; j <= n; j++) link(wake[j], min(half[j], .003 + .022 * half[j]), a * .8);
    weave(LUX, 1.4);
  }

  // ---- What stays visible while the object lives -------------------------------------------------

  /** Rings of all earlier steps around a field, the latest one innermost. */
  static void rings(int[] c, Vec3 p, Vec3 dir, double size, double a, double age) {
    if (c.length < 2 || a < .02 || p.distanceToSqr(eye) > 48 * 48) return;
    int k = c[c.length - 1];
    Vec3 f = unit(dir.multiply(1, 0, 1), Z), s = unit(f.cross(UP), X), x = right(p), y = rise(p, x);
    boolean fine = p.distanceToSqr(eye) < 26 * 26 && mesh.remaining() > 7 * 60000;
    for (int j = 0; j < c.length - 1; j++) {
      int old = c[c.length - 2 - j];
      double born = ease((age - 5 - 2 * j) / 6.), turn = (j % 2 == 0 ? 1 : -1) * (.028 - .004 * j) * age + 1.3 * (1 - born) + j;
      if (born <= 0) continue;
      double b = a * born * (.95 - .14 * j);
      switch (k) {
        case 2 -> { // in the plane of the disk
          Vec3 axis = UP.subtract(f.scale(.22)).add(s.scale(.24)).normalize();
          Vec3 e = unit(axis.cross(new Vec3(.61, .13, .78)), X), g = axis.cross(e);
          band(old, p, e, g, (3.05 + .68 * j) * (1.35 - .35 * born), .46, turn, b, fine);
        }
        case 4 -> { // under the feet of the echo, and behind its head
          Vec3 foot = p.add(0, -1.52, 0);
          band(old, foot, X, Z, (.86 + .33 * j) * (.6 + .4 * born), .24, turn, b, fine);
          band(old, p.add(0, .08 + .05 * j, 0).subtract(f.scale(.30 + .10 * j)), s, UP, .62 + .27 * j, .19, -turn, b, false);
        }
        case 5 -> // around the mouth
            band(old, p.subtract(f.scale(.08 * j)), s, UP, size * (1.62 + .27 * j) * (1.25 - .25 * born), .30, turn, b, fine);
        case 6 -> { // tilted around the dome like the rings of an armillary
          double lean = .30 + .46 * j;
          Vec3 u = polar(x, y, .5 + 1.9 * j, 1), v = polar(x, y, .5 + 1.9 * j + PI / 2, 1);
          Vec3 n = unit(eye.subtract(p), Z), w = v.scale(cos(lean)).add(n.scale(sin(lean)));
          band(old, p, u, w, size * (1.07 + .075 * j) * (.85 + .15 * born), .62, turn, b, fine);
        }
        default -> {}
      }
    }
  }

  /** Echoes of all earlier steps behind a cut: one more edge each, with the marks of that skill on it. */
  static void echoes(int[] c, Vec3 p, Vec3 dir, Vec3 x, Vec3 y, double f, double r, double a, double age, boolean orbit) {
    if (c.length < 2 || a < .02) return;
    boolean far = distanceLOD(p);
    Vec3 tail = dir.scale(-r * (orbit ? .61 : 1.12));
    for (int j = 0; j < c.length - 1; j++) {
      int k = c[c.length - 2 - j];
      double lag = (.62 + .66 * j) * min(1, .35 + age * .4), wide = f * (.90 - .13 * j), b = a * (.92 - .16 * j);
      Vec3 at = p.subtract(dir.scale(lag)).add(y.scale(.10 * f * (j + 1) * (j % 2 == 0 ? 1 : -.8)));
      int n = far ? 12 : 26;
      for (int i = 0; i <= n; i++) {
        double v = 2. * i / n - 1, m = 1 - v * v;
        link(at.add(x.scale(v * wide)).add(tail.scale(v * v * .9)).add(y.scale(wide * (.23 * m - .08))), .03 * sqrt(m), b * sqrt(m));
      }
      weave(HUE[k], 1.9, HUE[k], .14, .38);
      if (far) continue;
      int marks = k == 1 ? 3 : 5;
      for (int i = 0; i < marks; i++) {
        double v = 1.5 * (i + .5) / marks - .75, m = 1 - v * v;
        Vec3 q = at.add(x.scale(v * wide)).add(tail.scale(v * v * .9)).add(y.scale(wide * (.23 * m - .08)));
        Vec3 along = unit(x.add(tail.scale(1.8 * v / max(.3, f))), x);
        mark(k, q.subtract(dir.scale(.12)), k == 3 || k == 4 ? along : y, k == 3 ? y : k == 4 ? dir : along, .30, b * clear(q));
      }
    }
  }

  /** The way behind a sword in the colours of all earlier steps, the latest one next to the blade. */
  static void wake(int[] c, Vec3[] trail, int samples, Vec3 p, Vec3 dir, double l, double a, boolean marks) {
    if (samples == 0 || a < .015) return;
    int bands = c.length - 1;
    double whole = 0, reach = 1.7 + 1.35 * bands;
    Vec3 prev = p;
    int band = 0;
    double half = l * .105;
    link(p, half * .30, a * .8);
    for (int i = 0; i < samples && band < bands; i++) {
      Vec3 end = trail[i];
      double dist = end.distanceTo(prev);
      if (dist < .01) continue;
      Vec3 step = end.subtract(prev).scale(1 / dist);
      double done = 0;
      while (band < bands) {
        double border = reach * (band + 1) / bands, left = border - whole;
        if (left > dist - done) {
          whole += dist - done;
          double v = 1 - whole / reach;
          link(end, half * .30 * v, a * .8 * v);
          break;
        }
        done += left;
        whole = border;
        Vec3 q = prev.add(step.scale(done));
        double v = 1 - whole / reach;
        link(q, half * .30 * v, a * .8 * v);
        int k = c[c.length - 2 - band];
        weave(LUX, 1.5, HUE[k], half * 1.5, .75);
        if (marks) {
          Vec3 side = unit(step.cross(eye.subtract(q)), UP);
          mark(k, q, k == 3 ? step.scale(-1) : side, k == 3 ? side : step.scale(-1), .15 * l + .04, a * (.55 + .45 * v) * clear(q));
        }
        if (++band < bands) link(q, half * .30 * max(.05, v), a * .8 * v);
      }
      prev = end;
    }
    if (band < bands) weave(LUX, 1.5, HUE[c[c.length - 2 - band]], half * 1.5, .75);
    links = 0;
  }
}
