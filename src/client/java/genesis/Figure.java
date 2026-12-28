package genesis;

import static genesis.Astral.*;
import static genesis.Astral.TAU;
import static java.lang.Math.*;

import net.minecraft.world.phys.Vec3;
import yj.aetherfall.MageNet.Glyph;

/**
 * The one body of a chant of three or four steps. It is there from the first word to the last: the
 * first skill is its heart, the second turns around the heart, the third reaches out of the body and
 * the fourth encloses it. Every later skill also acts on all that is already there. A cut parts the
 * body, a singularity winds it up, swords drive it into points, a dash sweeps it back into wings, a
 * gate repeats it inside itself and a clock moves it in beats. One run of colour goes from the heart
 * to the tips, whatever skill a part comes from. Before the last step all of it falls into a single
 * point and breaks out of there in its final form.
 */
final class Figure {
  private Figure() {}

  static final int KIND = 31;
  private static final double NEVER = -1e9, GATHER = 3.;

  /** Whether the chant with this number is long enough to be seen as one body. */
  static boolean one(int whole) {
    return whole > 42; // 6 single skills and 36 pairs come first
  }

  // ---- Colour: one run from the heart to the tips --------------------------------------------------

  static final class Tone {
    final int[] deep = new int[17], body = new int[17], hue = new int[17], rim = new int[17];
    int main, light, metal;
  }

  private static final Tone[] tones = new Tone[1555];

  /** The first skill gives the colour of the heart, the last one that of the tips. The others lean it. */
  static Tone tone(int whole) {
    if (whole < 0 || whole >= tones.length) whole = 0;
    Tone t = tones[whole];
    if (t != null) return t;
    int[] c = Lineage.chain(whole);
    t = new Tone();
    int n = c.length, first = n > 0 ? c[0] : 0, last = n > 0 ? c[n - 1] : 0;
    int inner = n > 1 ? c[1] : first, outer = n > 2 ? c[n - 2] : last;
    for (int i = 0; i <= 16; i++) {
      double v = i / 16.;
      int h = blend(Lineage.HUE[first], first == last ? mix(Lineage.HUE[last], Lineage.RIM[last], .25) : Lineage.HUE[last], ease(v));
      h = blend(h, blend(Lineage.HUE[inner], Lineage.HUE[outer], v), .34 * sin(PI * v) + .06);
      t.hue[i] = h = vivid(h);
      t.rim[i] = mix(h, 0xffffff, .50);
      t.body[i] = mix(0x060814, h, .46);
      t.deep[i] = mix(0x04050d, h, .13);
    }
    t.main = t.hue[9];
    t.light = t.rim[9];
    t.metal = mix(GOLD, t.rim[5], .42);
    return tones[whole] = t;
  }

  private static final int IVORY = 0xfff3dc;

  /** From one hue to another along the circle of colours. Where green lies between, by way of ivory. */
  static int blend(int a, int b, double u) {
    double[] p = tint(a), q = tint(b);
    double way = q[0] - p[0];
    way -= rint(way);
    double lo = min(p[0], p[0] + way), hi = max(p[0], p[0] + way);
    if (abs(way) > .40 || lo < .20 && hi > .40) return u < .5 ? mix(a, IVORY, 1.5 * u) : mix(b, IVORY, 1.5 * (1 - u));
    double h = p[0] + way * u, s = p[1] + (q[1] - p[1]) * u + .12 * sin(PI * u) * min(1, abs(way) * 5), v = p[2] + (q[2] - p[2]) * u;
    int out = 0;
    for (int k = 0; k < 3; k++) {
      double f = abs((((h + (3 - k) / 3.) % 1 + 1) % 1) * 6 - 3) - 1;
      out = out << 8 | (int) round(255 * v * (1 + (max(0, min(1, f)) - 1) * min(1, s)));
    }
    return out;
  }

  /** Hue, saturation and value from 0 to 1. */
  private static double[] tint(int c) {
    double r = (c >> 16 & 255) / 255., g = (c >> 8 & 255) / 255., b = (c & 255) / 255., v = max(r, max(g, b)), d = v - min(r, min(g, b));
    double h = d < 1e-6 ? 0 : v == r ? (g - b) / d : v == g ? 2 + (b - r) / d : 4 + (r - g) / d;
    return new double[] {h / 6, v < 1e-6 ? 0 : d / v, v};
  }

  /** Two hues that meet halfway turn grey. This gives the mixture its strength back. */
  private static int vivid(int c) {
    double r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255, high = max(r, max(g, b)), mean = (r + g + b) / 3;
    double lift = 250 / max(1, high), more = 1.26;
    int out = 0;
    for (double q : new double[] {r, g, b}) out = out << 8 | (int) round(max(0, min(255, (mean + (q - mean) * more) * lift)));
    return out;
  }

  /** Everything drawn until wash(0, 0) belongs to the body of this chant. */
  static void dress(int whole, double share) {
    Tone t = tone(whole);
    hue = t.main;
    hueRim = t.light;
    wash = share;
    dyed = -1;
  }

  // ---- What the client remembers of a body ---------------------------------------------------------

  static final class Body {
    final int[] c;
    final Tone tone;
    final double[] lit = {NEVER, NEVER, NEVER, NEVER};
    /** The eye it was thrown from, and its own axes: to the right, up, and towards that eye. */
    final Vec3 hand, x, y, z;
    int reached;
    double burst = NEVER, seen, born, open;
    Vec3 home, sounded, room, low, high;
    double probed = -1e9, shut = -1e9, step, stepped = -1e9;
    int probe;
    double depth = 9, lift;

    Body(Glyph g, double t) {
      c = Lineage.chain(g.whole());
      tone = tone(g.whole());
      Vec3 dir = unit(g.dir(), Z), flat = unit(dir.multiply(1, 0, 1), Z);
      hand = g.p().subtract(dir.scale(g.size()));
      z = unit(flat.scale(-1).add(0, max(-.35, min(.35, -.5 * dir.y)), 0), Z);
      x = unit(UP.cross(z), X);
      y = z.cross(x);
      boolean late = g.age() > 8;
      double way = max(.01, g.size()), near = min(2.4, way);
      home = late ? g.p() : hand.add(dir.scale(near));
      open = late ? 1 : max(.17, min(1, near / max(way, 8)));
      seen = t;
      born = t - g.age();
    }
  }

  /** A packet with news of the body: how far the chant has come. */
  static void hear(Trace s, Glyph g) {
    double t = System.nanoTime() * 2.e-8;
    boolean first = s.body == null;
    if (first) s.body = new Body(g, t);
    Body b = s.body;
    int n = b.c.length;
    for (; b.reached <= g.stage() && b.reached < n; b.reached++) {
      boolean past = b.reached < g.stage() || first && g.age() > 8;
      b.lit[b.reached] = past ? t - 40 : t;
      if (b.reached == n - 1) b.burst = past ? t - 40 : drawn(b, t) > .5 ? t : t + GATHER;
    }
  }

  /** A step that sets something up is followed by the next one after eight ticks. */
  private static final double WAIT = 8, PULL = 4.4;

  /** How far the body has been drawn into its point before the last step is spoken. */
  private static double drawn(Body b, double t) {
    int n = b.c.length;
    if (b.reached != n - 1 || b.c[n - 2] == 1 || b.c[n - 2] == 3) return 0;
    return clamp1((t - b.lit[n - 2] - WAIT + PULL) / PULL);
  }

  // ---- Laying out: plane, body, world ---------------------------------------------------------------

  private static int[] c;
  private static Tone tone;
  private static int from, sides, copyAt;
  private static final double[] act = new double[4], cutX = new double[4], cutY = new double[4];
  private static double size, rho, sway, turnCos, turnSin, copyCos, copySin, copyScale, copyDepth;
  private static Vec3 heart, ex, ey, ez;
  private static boolean ghost;
  private static int fine;
  /** How far below the heart the ground is, and the level way towards the caster. */
  private static double floor;
  private static double footX, footZ;
  // The plane of a part: two axes and the normal, in the axes of the body.
  private static double ux, uy, uz, vx, vy, vz, wx, wy, wz;

  /** tilt: how far the plane leans back from the caster. roll: its turn within the picture. */
  private static void plane(double tilt, double roll) {
    double a = cos(roll), b = sin(roll), q = cos(tilt), s = sin(tilt);
    ux = a;
    uy = b;
    uz = 0;
    vx = -b * q;
    vy = a * q;
    vz = -s;
    wx = -b * s;
    wy = a * s;
    wz = q;
  }

  private static Vec3 lay(double x, double y, double h, boolean same) {
    return put(x * ux + y * vx + h * wx, x * uy + y * vy + h * wy, x * uz + y * vz + h * wz, same);
  }

  /** From the body to the world, through all that later steps do to this part. */
  private static Vec3 put(double x, double y, double z, boolean same) {
    if (brim > 0) {
      double q = 1 + ((!exact && (brim == 2 || brim == 6) ? 1.08 : rim(brim, atan2(y, x), pace)) - 1) * framed;
      x *= q;
      y *= q;
    }
    for (int j = from + 1; j <= c.length; j++) {
      if (j == copyAt) {
        double q = (x * copyCos - y * copySin) * copyScale;
        y = (x * copySin + y * copyCos) * copyScale;
        x = q;
        z = z * copyScale + copyDepth;
      }
      if (j == c.length) break;
      double m = act[j];
      if (m < .002) continue;
      switch (c[j]) {
        case 1 -> { // the halves slide apart along the cut
          boolean up;
          if (same) up = (sides >> j & 1) != 0;
          else {
            up = y * cutX[j] - x * cutY[j] >= 0;
            sides = up ? sides | 1 << j : sides & ~(1 << j);
          }
          double q = up ? m : -m, slip = .105 * q, part = .058 * q;
          x += slip * cutX[j] - part * cutY[j];
          y += slip * cutY[j] + part * cutX[j];
        }
        case 2 -> { // wound up, most of all near the heart, and drawn into a funnel
          double r = sqrt(x * x + y * y), u = m * 2.3 * exp(-1.75 * r), co = cos(u), si = sin(u), q = 1 - .07 * m;
          double a = (x * co - y * si) * q;
          y = (x * si + y * co) * q;
          x = a;
          z -= m * .20 * exp(-3.2 * r);
        }
        case 3 -> { // driven to four points: every curve becomes straight edges, as of a cut stone
          double sum = abs(x) + abs(y);
          if (sum > 1e-5) {
            double k = 1 + m * (1.13 * sqrt(x * x + y * y) / sum - 1);
            x *= k;
            y *= k;
          }
        }
        case 4 -> { // swept back like wings that beat
          double w = abs(x);
          y += m * w * (.17 + .09 * sway);
          z -= m * w * w * (.34 - .16 * sway);
        }
        case 5 -> {
          double k = 1 - .15 * m;
          x *= k;
          y *= k;
          z *= k;
        }
        default -> {
          double k = 1 - .10 * m;
          x *= k;
          y *= k;
          z *= k;
        }
      }
    }
    rho = sqrt(x * x + y * y + .5 * z * z);
    double a = (x * turnCos - y * turnSin) * size;
    y = (x * turnSin + y * turnCos) * size;
    z *= size;
    double px = ex.x * a + ey.x * y + ez.x * z, py = ex.y * a + ey.y * y + ez.y * z, pz = ex.z * a + ey.z * y + ez.z * z;
    double under = heart.y - floor + py;
    if (under < .05) { // what would be in the ground lies on it, spread out towards the caster
      px -= footX * (under - .05) * .92;
      pz -= footZ * (under - .05) * .92;
      py -= under - .05 - .012 * z;
    }
    return new Vec3(heart.x + px, heart.y + py, heart.z + pz);
  }

  // ---- The material: enamel with a ridge, a lit edge and the colour of its place in the body ----------

  private static final int MOST = 64;
  private static final Vec3[] mid = new Vec3[MOST], left = new Vec3[MOST], right = new Vec3[MOST], ridge = new Vec3[MOST];
  private static final double[] radius = new double[MOST], girth = new double[MOST];
  private static final int[] piece = new int[MOST];
  private static int count;

  private static int shade(double r) {
    return (int) max(0, min(16, r * 14.5));
  }

  /** One joint of a blade: a point of the plane, the way its face is wide there, its half width. */
  private static void rib(double x, double y, double h, double dx, double dy, double dh, double w) {
    if (count == MOST) return;
    mid[count] = lay(x, y, h, false);
    radius[count] = rho;
    piece[count] = sides;
    girth[count] = w * size;
    if (!ghost && w > 0) {
      left[count] = lay(x + dx * w, y + dy * w, h + dh * w, true);
      right[count] = lay(x - dx * w * .74, y - dy * w * .74, h - dh * w * .74, true);
    } else left[count] = right[count] = mid[count];
    count++;
  }

  /** A point of a bare line. */
  private static void dot(double x, double y, double h) {
    rib(x, y, h, 0, 0, 0, 0);
  }

  /** The collected joints as a blade. What a cut has parted is not joined again. */
  private static void hull(double a, double glint) {
    int m = count;
    count = 0;
    if (m < 2 || a < .012) return;
    if (ghost) {
      stroke(mid, m, thread(), 0, a, tone.hue, 1.5, 0, 0, false);
      return;
    }
    if (mesh.remaining() < 7 * 140 * m) return;
    Vec3 r0 = null, m0 = null, h0 = null, l0 = null;
    int deep0 = 0, mean0 = 0, lit0 = 0, body0 = 0;
    for (int j = 0; j < m; j++) {
      Vec3 p = mid[j], l = left[j], r = right[j], q = l.subtract(r);
      double w = q.length() * .575, v = (double) j / (m - 1);
      Vec3 t = unit(mid[min(m - 1, j + 1)].subtract(mid[max(0, j - 1)]), UP);
      q = unit(q, right(p));
      Vec3 face = q.cross(t);
      if (face.dot(eye.subtract(p)) < 0) face = face.scale(-1);
      Vec3 mm = p.add(face.scale(w * .42)).subtract(q.scale(w * .08)), h = p.add(face.scale(w * .16)).add(q.scale(w * .52));
      double spark = pow(max(0, 1 - abs(v - glint) * 2.8), 2), sheen = pow(max(0, cos(4.6 * v - 5 * glint + 1.3)), 6);
      int i = shade(radius[j]), deep = tone.deep[i], body = tone.body[i], hue = tone.hue[i];
      int mean = mix(body, hue, .20 + .35 * spark), lit = mix(mix(body, hue, .74), tone.rim[i], min(1, .14 + .38 * sheen + .7 * spark));
      if (j > 0 && piece[j] == piece[j - 1]) {
        facet(r0, r, mm, deep0, deep, mean, a, .95);
        facet(mm, m0, r0, mean, mean0, deep0, a, .95);
        facet(m0, mm, h, lit0, lit, mean, a, 1.05);
        facet(h, h0, m0, mean, mean0, lit0, a, 1.05);
        facet(h0, h, l, body0, body, deep, a, .9);
        facet(l, l0, h0, deep, deep0, body0, a, .9);
      }
      r0 = r;
      m0 = mm;
      h0 = h;
      l0 = l;
      deep0 = deep;
      mean0 = mean;
      lit0 = lit;
      body0 = body;
      ridge[j] = mm;
    }
    stroke(left, m, .0018 * size, .040, a, tone.rim, 1.42, .022 * size, fine > 1 ? .34 : 0, false);
    if (fine < 1) return;
    stroke(right, m, .0012 * size, .024, a * .9, tone.hue, 1.38, 0, 0, false);
    if (fine > 1) stroke(ridge, m, .0006 * size, .020, a * .8, tone.rim, 1.2, 0, 0, false);
  }

  /** A thin line that is still seen from afar. */
  private static double thread() {
    return max(.0022 * size, .0012 * heart.distanceTo(eye));
  }

  /** The collected joints as a line of this half width. */
  private static void wire(double w, double a, double glow, boolean loop) {
    int m = count;
    count = 0;
    if (ghost) stroke(mid, m, thread(), 0, a, tone.hue, 1.5, 0, 0, loop);
    else stroke(mid, m, w * size, 0, a, tone.rim, 1.38, .022 * size, fine > 0 ? glow : 0, loop);
  }

  /** One mitred line whose colour follows its way through the body, thin at its ends if share is set. */
  private static void stroke(Vec3[] q, int m, double base, double share, double a, int[] run, double gain, double spread, double glow, boolean loop) {
    if (m < 2 || a < .012 || mesh.remaining() < 7 * 18 * m) return;
    Vec3 before = null;
    for (int j = 0; j < m; j++) {
      Vec3 p = q[j];
      Vec3 back = j > 0 && piece[j] == piece[j - 1] ? q[j - 1] : loop && j == 0 ? q[m - 2] : p;
      Vec3 on = j < m - 1 && piece[j] == piece[j + 1] ? q[j + 1] : loop && j == m - 1 ? q[1] : p;
      Vec3 side = unit(on.subtract(back).cross(eye.subtract(p)), before == null ? UP : before);
      if (before != null && side.dot(before) < 0) side = side.scale(-1);
      if (j > 0 && piece[j] == piece[j - 1]) {
        Vec3 o = q[j - 1];
        double w = base + share * girth[j], v = base + share * girth[j - 1];
        int k = run[shade(radius[j])], l = run[shade(radius[j - 1])];
        Vec3 pl = p.add(side.scale(w)), pr = p.subtract(side.scale(w)), ol = o.add(before.scale(v)), or = o.subtract(before.scale(v));
        band(pl, ol, or, pr, k, l, a, a, a, a, gain);
        if (glow > 0) {
          double b = a * glow, e = spread, f = spread;
          if (share > 0) { // no glow around a point
            e *= min(1, girth[j] * 50 / size);
            f *= min(1, girth[j - 1] * 50 / size);
          }
          int kk = tone.hue[shade(radius[j])], ll = tone.hue[shade(radius[j - 1])];
          band(pl, ol, ol.add(before.scale(f)), pl.add(side.scale(e)), kk, ll, b, b, 0, 0, gain);
          band(pr, or, or.subtract(before.scale(f)), pr.subtract(side.scale(e)), kk, ll, b, b, 0, 0, gain);
        }
      }
      before = side;
    }
  }

  private static void band(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int ad, int bc, double fa, double fb, double fc, double fd, double gain) {
    vertex(a, ad, fa, gain);
    vertex(b, bc, fb, gain);
    vertex(c, bc, fc, gain);
    vertex(c, bc, fc, gain);
    vertex(d, ad, fd, gain);
    vertex(a, ad, fa, gain);
  }

  // ---- Shapes that several skills share ---------------------------------------------------------------

  private static int joints(int n) {
    return ghost || fine == 0 ? max(4, n / 2) : n;
  }

  /** Curved blades that chase each other from one radius to another. */
  private static void sickles(int n, double r0, double r1, double sweep, double w, double spin, double cant, double g, double a) {
    int J = joints(15);
    for (int i = 0; i < n; i++) {
      for (int j = 0; j <= J; j++) {
        double v = (double) j / J, u = spin + i * TAU / n + sweep * g * v, r = r0 + (r1 - r0) * pow(v, 1.25);
        double half = w * pow(max(0, sin(PI * pow(v, .74))), .85) + .0006, e = u - cant;
        rib(r * cos(u), r * sin(u), 0, cos(e), sin(e), cant * .7, half);
      }
      hull(a, glint(i, n));
    }
  }

  /** The outline of a sword from the pommel to the point: the place along it and its half width. */
  private static final double[] CUT = {0, .03, .05, .17, .185, .215, .23, .36, .5, .64, .77, .88, .96, 1};
  private static final double[] BULK = {.2, .7, .3, .28, 2.9, 2.9, 1, 1.04, 1, .95, .88, .76, .44, 0};

  private static void sword(double x0, double y0, double h0, double x1, double y1, double h1, double w, double g, double a, double glint) {
    double l = hypot(x1 - x0, y1 - y0), dx = -(y1 - y0) / max(1e-6, l), dy = (x1 - x0) / max(1e-6, l);
    for (int j = 0; j < CUT.length; j++) {
      double v = CUT[j] * g;
      rib(x0 + (x1 - x0) * v, y0 + (y1 - y0) * v, h0 + (h1 - h0) * v, dx, dy, 0, w * BULK[j] * (.3 + .7 * g));
    }
    hull(a, glint);
    if (ghost || fine < 2) return;
    double v = .2 * g;
    jewel(x0 + (x1 - x0) * v, y0 + (y1 - y0) * v, h0 + (h1 - h0) * v + .012, (x1 - x0) / l, (y1 - y0) / l, w * 1.5, w * .8, a);
  }

  /** A cut stone. (ox, oy) is its long way. */
  private static void jewel(double x, double y, double h, double ox, double oy, double high, double wide, double a) {
    if (ghost) return;
    Vec3 p = lay(x, y, h, false);
    int i = shade(rho);
    Vec3 u = lay(x + ox * high, y + oy * high, h, true).subtract(p), v = lay(x - oy * wide, y + ox * wide, h, true).subtract(p);
    gem(p, u, v, tone.deep[i], tone.hue[i], a);
    taper(p.subtract(v), p.add(u), v.length() * .11, .001, tone.rim[i], a, 1.8);
    taper(p.add(v), p.subtract(u), v.length() * .11, .001, tone.metal, a, 1.7);
  }

  private static void feather(double x0, double y0, double h0, double xc, double yc, double x1, double y1, double h1, double w, double g, double a, double glint) {
    int J = joints(12);
    for (int j = 0; j <= J; j++) {
      double v = (double) j / J, q = v * g, p = 1 - q;
      double x = p * p * x0 + 2 * p * q * xc + q * q * x1, y = p * p * y0 + 2 * p * q * yc + q * q * y1;
      double tx = p * (xc - x0) + q * (x1 - xc), ty = p * (yc - y0) + q * (y1 - yc), l = max(1e-6, hypot(tx, ty));
      rib(x, y, h0 + (h1 - h0) * q, -ty / l, tx / l, .25, w * pow(max(0, sin(PI * pow(v, .81))), .81) + .0004);
    }
    hull(a, glint);
  }

  private static void hoop(double r, double w, double a, double glow) {
    int J = ghost ? 32 : fine > 0 ? 60 : 30;
    for (int j = 0; j <= J; j++) dot(r * cos(j * TAU / J), r * sin(j * TAU / J), 0);
    wire(w, a, glow, true);
  }

  /** Part of a circle. */
  private static void bow(double r, double u, double span, double w, double a, double glow) {
    int J = joints(18);
    for (int j = 0; j <= J; j++) dot(r * cos(u + span * j / J), r * sin(u + span * j / J), 0);
    wire(w, a, glow, false);
  }

  /** A short mark across a ring. */
  private static void notch(double u, double r0, double r1, double w0, double w1, int ink, double a) {
    if (ghost) return;
    Vec3 p = lay(r0 * cos(u), r0 * sin(u), 0, false), q = lay(r1 * cos(u), r1 * sin(u), 0, true);
    taper(p, q, w0 * size, w1 * size, ink, a, 1.6);
  }

  private static final Vec3[] rimA = new Vec3[MOST], rimB = new Vec3[MOST];
  private static final int[] split = new int[MOST];

  /** The sky of another place between two edges that were kept in rimA and rimB. */
  private static void window(int m, double a) {
    if (ghost || a < .02) return;
    for (int j = 1; j < m; j++)
      if (split[j] == split[j - 1]) patch(rimA[j - 1], rimA[j], rimB[j], rimB[j - 1], tone.deep[8], -a * .94, -a * .94, -a * .94, -a * .94, .7);
  }

  /** Two edges around an opening: from the middle line (x, y) out to both sides. */
  private static void almond(double x0, double y0, double x1, double y1, double h, double w, double thick, double power, double g, double a, double glint) {
    int J = joints(13);
    double l = max(1e-6, hypot(x1 - x0, y1 - y0)), tx = (x1 - x0) / l, ty = (y1 - y0) / l;
    for (int side = 0; side < 2; side++) {
      double s = side == 0 ? 1 : -1;
      for (int j = 0; j <= J; j++) {
        double v = (double) j / J, q = w * pow(max(0, sin(PI * pow(v, power))), .85) * s * g, d = v * g * l;
        rib(x0 + tx * d - ty * q, y0 + ty * d + tx * q, h, -ty * s, tx * s, 0, thick * (.25 + .75 * sin(PI * v)));
      }
      for (int j = 0; j < count; j++) {
        (side == 0 ? rimA : rimB)[j] = mid[j];
        split[j] = piece[j];
      }
      int m = count;
      if (side == 1) window(m, a);
      count = 0;
    }
    for (int side = 0; side < 2; side++) { // the edges lie over the sky
      double s = side == 0 ? 1 : -1;
      for (int j = 0; j <= J; j++) {
        double v = (double) j / J, q = w * pow(max(0, sin(PI * pow(v, power))), .85) * s * g, d = v * g * l;
        rib(x0 + tx * d - ty * q, y0 + ty * d + tx * q, h, -ty * s, tx * s, 0, thick * (.25 + .75 * sin(PI * v)));
      }
      hull(a, glint);
    }
  }

  private static double pace;

  /** The light that runs along the parts. It is one wave for the whole body. */
  private static double glint(int i, int n) {
    double v = (pace * .045 + (double) i / max(1, n)) % 1;
    return v * 1.8 - .4;
  }

  // ---- The heart: the first skill -----------------------------------------------------------------------

  private static boolean strong; // spoken in the state after the ultimate
  private static boolean hole; // a singularity stands at the heart
  private static double mouth; // radius of a gate that stands there, else 0

  private static void core(int k, double g, double a) {
    plane(0, 0);
    switch (k) {
      case 1 -> { // a slit in the world, open like the eye of a cat
        double s = .33 * g, co = cos(1.12), si = sin(1.12);
        almond(-s * co, -s * si, s * co, s * si, 0, .085, .026, 1, 1, a, glint(0, 1));
      }
      case 2 -> { // a black sun
        if (hole) return;
        plane(.35, .2);
        Vec3 p = lay(0, 0, 0, false);
        double r = .135 * g;
        for (int j = 0; j < 28; j++)
          tri(p, lay(r * cos(j * TAU / 28), r * sin(j * TAU / 28), 0, true), lay(r * cos((j + 1) * TAU / 28), r * sin((j + 1) * TAU / 28), 0, true), 0x020308, a, 1);
        hoop(r * 1.04, .0075, a, .6);
        for (int j = 0; j < 3; j++) bow(r * (1.35 + .22 * j), pace * (.11 - .02 * j) + 2.1 * j, 2.2, .0035, a * .8, .4);
      }
      case 3 -> sword(0, .40, 0, 0, -.42, 0, .052, g, a, glint(0, 1)); // one great sword, point down
      case 4 -> { // a bird of light
        for (int s = -1; s <= 1; s += 2) {
          feather(.015 * s, .02, 0, .14 * s, .20, .36 * s, .27, -.06, .040, g, a, glint(0, 3));
          feather(.015 * s, 0, .004, .14 * s, .08, .33 * s, .08, -.05, .034, g, a, glint(1, 3));
          feather(.010 * s, -.03, .008, .05 * s, -.18, .15 * s, -.38, -.04, .030, g, a, glint(2, 3));
        }
        jewel(0, .02, .02, 0, 1, .105 * g, .036 * g, a);
      }
      case 5 -> { // a mouth into another place
        double r = mouth > 0 ? mouth : .215 * g;
        if (mouth <= 0 && !ghost) {
          Vec3 p = lay(0, 0, 0, false);
          for (int j = 0; j < 28; j++) {
            Vec3 q = lay(r * cos(j * TAU / 28), r * sin(j * TAU / 28), 0, true), o = lay(r * cos((j + 1) * TAU / 28), r * sin((j + 1) * TAU / 28), 0, true);
            patch(p, q, o, p, tone.deep[4], -a * .95, -a * .95, -a * .95, -a * .95, .7);
          }
        }
        hoop(r, .0095, a, .5);
        hoop(r * 1.13, .0040, a * .9, .3);
        for (int j = 0; j < 8; j++) {
          double u = j * TAU / 8 + pace * .03;
          jewel(r * 1.10 * cos(u), r * 1.10 * sin(u), .008, cos(u), sin(u), .050 * g, .020 * g, a);
        }
      }
      default -> { // a small clock
        double r = .235 * g;
        hoop(r, .0085, a, .45);
        hoop(r * .80, .0035, a * .8, 0);
        for (int j = 0; j < 12; j++) notch(j * TAU / 12, r * .82, r * (j % 3 == 0 ? 1.12 : .96), .004, .006, j % 3 == 0 ? tone.metal : tone.rim[4], a);
        hand(pace * .10, -.05 * g, .20 * g, .013, a);
        hand(pace * .10 / 6 + 1.9, -.04 * g, .14 * g, .016, a);
        jewel(0, 0, .02, 0, 1, .030, .024, a);
      }
    }
  }

  /** A clock hand with a spade before its point. */
  private static void hand(double u, double r0, double r1, double w, double a) {
    double co = sin(u), si = cos(u); // clockwise from the top
    double[] at = {0, .08, .2, .55, .66, .76, .84, .92, 1}, half = {.9, 1.3, .55, .42, .5, 1.7, 1.25, .5, 0};
    for (int j = 0; j < at.length; j++) {
      double r = r0 + (r1 - r0) * at[j];
      rib(r * co, r * si, .012, -si, co, 0, w * half[j] + .0004);
    }
    hull(a, glint(0, 1));
  }

  // ---- Around the heart: the second skill ---------------------------------------------------------------

  private static void orbit(int k, double g, double a, double w) {
    double r = .6 + .4 * g, lean = hole ? 1.16 : 1.02;
    plane(lean, .30);
    switch (k) {
      case 1 -> sickles(3, .36 * r, .60 * r, 2.35, .062, 2.0 * w, 0, g, a);
      case 2 -> {
        hoop(.30 * r, .0060, a, .5);
        sickles(9, .64 * r, .31 * r, 1.9, .024, 1.5 * w, .5, g, a);
        if (fine > 0) hoop(.66 * r, .0025, a * .7, 0);
      }
      case 3 -> {
        int n = 10;
        for (int j = 0; j < n; j++) {
          double u = j * TAU / n + w, q = .33 * r, p = (.33 + .31 * g) * r;
          sword(q * cos(u), q * sin(u), 0, p * cos(u), p * sin(u), .02, .022, g, a, glint(j, n));
        }
        hoop(.385 * r, .0040, a * .9, .3);
      }
      case 4 -> {
        int n = 13;
        for (int j = 0; j < n; j++) {
          double u = j * TAU / n + w, q = .37 * r, p = .62 * r, v = u + .78 * g;
          feather(q * cos(u), q * sin(u), 0, .60 * r * cos(u + .26), .60 * r * sin(u + .26), p * cos(v), p * sin(v), .03, .036, 1, a, glint(j, n));
        }
      }
      case 5 -> {
        for (int i = 0; i < 2; i++) {
          plane(i == 0 ? 1.12 : -.92, i == 0 ? .55 + .5 * w : -.45 - .5 * w);
          double q = (i == 0 ? .58 : .48) * r;
          hoop(q, .0100, a, .45);
          hoop(q * .92, .0032, a * .8, 0);
          for (int j = 0; j < 4; j++) {
            double u = j * TAU / 4 + (i == 0 ? 1.6 : -1.6) * w;
            jewel(q * .96 * cos(u), q * .96 * sin(u), .006, -sin(u), cos(u), .072 * g, .028 * g, a);
          }
        }
      }
      default -> {
        double q = .50 * r;
        hoop(q, .0085, a, .4);
        hoop(q * .84, .0040, a * .9, 0);
        int n = 20;
        for (int j = 0; j < n; j++) {
          double u = j * TAU / n + w;
          tooth(u, q, q * 1.17, TAU / n * .27, a * g);
          if (fine > 0) notch(u + TAU / n / 2, q * .87, q * .96, .003, .003, tone.metal, a * .9);
        }
      }
    }
  }

  /** One tooth of a wheel. */
  private static void tooth(double u, double r0, double r1, double half, double a) {
    if (ghost) return;
    Vec3 p = lay(r0 * cos(u - half), r0 * sin(u - half), 0, false), q = lay(r0 * cos(u + half), r0 * sin(u + half), 0, true);
    int i = shade(rho);
    Vec3 s = lay(r1 * cos(u + half * .55), r1 * sin(u + half * .55), 0, true), t = lay(r1 * cos(u - half * .55), r1 * sin(u - half * .55), 0, true);
    facet(p, q, s, tone.body[i], tone.deep[i], tone.hue[i], a, 1);
    facet(s, t, p, tone.hue[i], tone.rim[i], tone.body[i], a, 1);
    taper(t, s, .0045 * size, .0045 * size, tone.rim[i], a, 1.6);
    taper(p, t, .0030 * size, .0030 * size, tone.hue[i], a, 1.5);
    taper(q, s, .0030 * size, .0030 * size, tone.hue[i], a, 1.5);
  }

  // ---- What reaches out of the body: the third skill ------------------------------------------------------

  private static void limbs(int k, double g, double a, double w) {
    plane(0, 0);
    double r = .55 + .45 * g;
    switch (k) {
      case 1 -> { // two great scythes and two thin ones between them
        sickles(2, .36 * r, 1.08 * r, 2.5, .125, -1.6 * w + .5, 0, g, a);
        sickles(2, .50 * r, .92 * r, 1.7, .040, -1.6 * w + .5 + 1.35, 0, g, a);
      }
      case 2 -> sickles(5, 1.10 * r, .36 * r, 1.95, .078, -.8 * w, .75, g, a);
      case 3 -> {
        for (int j = 0; j < 8; j++) {
          boolean big = j % 2 == 0;
          double u = PI / 2 + j * TAU / 8, q = .42 * r, p = q + (big ? .70 : .44) * g;
          sword(q * cos(u), q * sin(u), 0, p * cos(u), p * sin(u), big ? -.10 : -.04, big ? .046 : .034, g, a, glint(j, 8));
        }
      }
      case 4 -> {
        double beat = .5 + .5 * sway;
        for (int s = -1; s <= 1; s += 2) {
          for (int j = 6; j >= 0; j--) {
            double q = j / 6., u = 1.10 - (1.62 - .16 * beat) * q + .10 * beat, l = (1.12 - .20 * q + .05 * sin(PI * q)) * (.45 + .55 * g);
            double x0 = s * (.15 + .12 * q), y0 = .12 - .20 * q, x1 = s * l * cos(u), y1 = l * sin(u) - .06;
            double mx = x0 + (x1 - x0) * .50 - s * .02, my = y0 + (y1 - y0) * .50 + .17 - .10 * q;
            feather(x0, y0, -.01 * j, mx, my, x1, y1, -.20 - .05 * q, .070 - .022 * q, g, a, glint(j, 7));
          }
          for (int j = 0; j < 4; j++) { // the short ones that cover their roots
            double q = j / 3., u = 1.0 - 1.35 * q, l = .56 * (.45 + .55 * g);
            feather(s * .13, .10 - .14 * q, .03, s * (.13 + l * .4 * cos(u)), .16 - .14 * q + l * .5 * sin(u), s * l * cos(u) * 1.1, l * sin(u), -.05, .044, g, a, glint(j, 4));
          }
        }
      }
      case 5 -> { // six windows that open like petals
        for (int j = 0; j < 6; j++) {
          double u = PI / 2 + j * TAU / 6 + .35 * w, q = .40 * r, p = q + .68 * g;
          almond(q * cos(u), q * sin(u), p * cos(u), p * sin(u), -.02, .155, .026, .86, 1, a, glint(j, 6));
          jewel((p + .03) * cos(u), (p + .03) * sin(u), 0, cos(u), sin(u), .055 * g, .020 * g, a);
        }
      }
      default -> { // three hands and the hours
        double q = .93 * r;
        hoop(q, .0045, a * .9, .35);
        for (int j = 0; j < 12; j++) {
          double u = j * TAU / 12;
          boolean big = j % 3 == 0;
          jewel(q * cos(u), q * sin(u), .004, cos(u), sin(u), (big ? .105 : .052) * g, (big ? .034 : .018) * g, a);
          if (fine > 0 && !ghost) for (int i = 1; i < 5; i++) notch(u + i * TAU / 60, q * .965, q * 1.0, .0022, .0022, tone.metal, a * .8);
        }
        hand(.42 + 6 * w, -.18 * r, 1.04 * r, .034, a);
        hand(.42 + 2.4 + w, -.14 * r, .74 * r, .044, a);
        hand(.42 + 4.1 - 3 * w, -.24 * r, .90 * r, .014, a);
      }
    }
  }

  // ---- What encloses it: the fourth skill -------------------------------------------------------------------

  private static void crown(int k, double g, double a, double w) {
    plane(0, 0);
    double r = .72 + .28 * g;
    switch (k) {
      case 1 -> sickles(4, 1.00 * r, 1.24 * r, 1.45, .052, 1.2 * w + .3, 0, g, a);
      case 2 -> sickles(8, 1.30 * r, 1.00 * r, 1.25, .030, 1.4 * w, .6, g, a);
      case 3 -> { // blades on all sides that point at the heart
        for (int j = 0; j < 12; j++) {
          double u = PI / 2 + (j + .5) * TAU / 12, q = (1.62 - .30 * g) * r, p = q - (j % 2 == 0 ? .40 : .30);
          sword(q * cos(u), q * sin(u), -.03, p * cos(u), p * sin(u), 0, .028, 1, a, glint(j, 12));
        }
        hoop(1.12 * r, .0040, a * .8, .3);
      }
      case 4 -> { // three more pairs of wings
        for (int s = -1; s <= 1; s += 2)
          for (int i = 0; i < 3; i++) {
            double u = i == 0 ? 1.18 : i == 1 ? .30 : -.62;
            for (int j = 0; j < 3; j++) {
              double q = u + .17 * (1 - j) + .05 * sway, l = 1.34 - .13 * j, o = .86;
              feather(s * o * r * cos(q - .10), o * r * sin(q - .10), -.04, s * 1.10 * r * cos(q - .02), 1.10 * r * sin(q - .02),
                  s * l * r * cos(q + .13), l * r * sin(q + .13), -.14, .036, g, a, glint(i, 3));
            }
          }
      }
      case 5 -> {
        hoop(1.09 * r, .0125, a, .5);
        hoop(1.22 * r, .0060, a, .35);
        for (int j = 0; j < 8; j++) {
          double u = j * TAU / 8 + .4 * w;
          jewel(1.155 * r * cos(u), 1.155 * r * sin(u), .006, cos(u), sin(u), (j % 2 == 0 ? .165 : .095) * g, (j % 2 == 0 ? .048 : .034) * g, a);
          bow(1.155 * r, u + .12, TAU / 8 - .24, .0055, a * .8, 0);
        }
      }
      default -> {
        hoop(1.06 * r, .0060, a, .3);
        hoop(1.22 * r, .0100, a, .45);
        for (int j = 0; j < 60; j++) {
          double u = j * TAU / 60;
          if (j % 5 != 0) notch(u, 1.075 * r, 1.12 * r, .0028, .0028, tone.metal, a * .9);
          else jewel(1.14 * r * cos(u), 1.14 * r * sin(u), .004, cos(u), sin(u), (j % 15 == 0 ? .125 : .070) * g, (j % 15 == 0 ? .038 : .020) * g, a);
        }
      }
    }
  }

  private static void part(int j, double g, double a, double w) {
    from = j;
    sides = 0;
    count = 0;
    switch (j) {
      case 0 -> core(c[0], g, a);
      case 1 -> orbit(c[1], g, a, w);
      case 2 -> limbs(c[2], g, a, w);
      default -> crown(c[3], g, a, w);
    }
  }

  // ---- The whole ------------------------------------------------------------------------------------------------

  // How fast each skill turns. All parts of one body share the mean of its skills.
  private static final double[] SPIN = {0, .060, .042, .020, .030, .024, .036};
  private static final double[] LEAN = {.44, -.98, 1.30};

  /** Radius of the body in blocks, and what it never falls below so that it can hold its target. */
  /** How much of the light shows through a creature that stands inside of the figure. */
  static final double SHOW = .55;

  static double span(int[] c) {
    return c[c.length - 1] == 6 ? c.length == 3 ? 4.1 : 3.5 : c.length == 3 ? 4.0 : 4.3;
  }

  /** An older body stands back where a newer one has come to the same place. */
  static boolean yields(Trace s) {
    if (s.body == null) return false;
    for (Trace o : objects.values())
      if (o != s && o.g.kind() == KIND && !o.gone && o.g.id() < s.g.id() && o.body != null && o.body.home.distanceTo(s.body.home) < 3.5) return true;
    return false;
  }

  static void draw(Trace s, boolean yields) {
    Body b = s.body;
    Glyph g = s.g;
    if (b == null || b.c.length < 3) return;
    double t = now * 2.e-8, dt = max(0, min(4, t - b.seen));
    b.seen = t;
    c = b.c;
    tone = b.tone;
    int n = c.length, last = c[n - 1];
    boolean rides = (g.flags() & 1) != 0, held = (g.flags() & 2) != 0;
    Vec3 goal = s.prior.lerp(g.p(), clamp1((now - s.received) * 2.e-8));
    double soft = 1 - exp(-.62 * dt);
    b.home = rides ? goal : b.home.lerp(goal, soft);
    double want = rides ? max(.17, min(.60, b.home.distanceTo(b.hand) / 15)) : held && b.reached < n ? .20 : 1;
    b.open += (want - b.open) * soft;
    double distance = b.home.distanceTo(eye);
    if (distance > 100) return;

    // One breath for all parts: every step draws them in a little, the last one into a point.
    double k = 1, point = drawn(b, t), v = t - b.burst;
    if (b.reached == n && v < 0) point = 1 + v / GATHER;
    if (b.reached < n || v < 0) k = 1 - .90 * point * point;
    else k = v < 2.6 ? .10 + 1.10 * (1 - pow(1 - v / 2.6, 2.2)) : 1 + .20 * exp(-.42 * (v - 2.6)) * cos(.62 * (v - 2.6));
    for (int j = 1; j < min(b.reached, n - 1); j++) {
      double u = t - b.lit[j];
      if (u < 8) k *= 1 - .15 * sin(PI * clamp1(u / 2.4)) + .08 * sin(PI * clamp1((u - 2.4) / 4.5));
    }
    double off = s.gone ? (now - s.retired) * 2.e-8 : 0, a = ease((t - b.born + .4) / 2.4);
    if (off > 0) {
      k *= 1 - .96 * ease(off / 6.5);
      a *= 1 - ease((off - 5) / 3.);
      point = max(point, ease(off / 6.5) * .6);
    }
    if (b.reached == n) a *= 1 - .40 * ease((v - 26) / 18);
    if (yields) a *= .30;
    if (!held && !rides) a *= ease((distance - .5) / 1.1); // it may pass the eye on its way back before it
    if (a < .012) return;

    boolean deep = false;
    for (int j = 0; j < b.reached; j++) deep |= c[j] == 2;
    double full = span(c) * ((g.flags() & 4) != 0 ? 1.16 : 1), least = last == 6 && b.reached == n ? full : deep ? 3.0 : held ? 1.0 : 2.1;
    size = max(min(least, .85 * distance), min(full, .42 * distance)) * b.open * k;
    // The ground below, and a little more room above it where nothing else marks the middle.
    if (b.sounded == null || b.sounded.distanceToSqr(b.home) > .04) {
      b.sounded = b.home;
      b.depth = net.minecraft.client.Minecraft.getInstance().level == null ? 9 : open(b.home, UP.reverse(), 9);
    }
    boolean bound = deep;
    for (int j = 0; j < b.reached; j++) bound |= c[j] == 5 || c[j] == 6;
    b.lift += ((bound || rides || held ? 0 : max(0, min(1.0, .42 * full - b.depth))) - b.lift) * soft;
    heart = b.home.add(0, b.lift, 0);
    floor = b.home.y - b.depth;
    if (b.room == null || b.room.distanceToSqr(heart) > .04) {
      b.room = heart;
      b.low = new Vec3(-open(heart, X.reverse(), 6), -open(heart, UP.reverse(), 6), -open(heart, Z.reverse(), 6));
      b.high = new Vec3(open(heart, X, 6), open(heart, UP, 6), open(heart, Z, 6));
    }
    // The light shows through creatures only. A block in the way of a ray stops it for a while, a low one only down there.
    if (t - b.probed > .5) {
      for (int j = b.probe == 0 ? 13 : 4; j > 0; j--) {
        double top = bare(heart, b.low, b.high, 1.1 * size, b.probe++);
        if (top == FREE) continue;
        if (top > heart.y - .1) b.shut = t;
        else if (top > b.step || t - b.stepped > 10) {
          b.step = top;
          b.stepped = t;
        }
      }
      b.probed = t;
      nearby(heart, t);
    }
    Vec3 low = t - b.stepped < 12 ? new Vec3(b.low.x, max(b.low.y, b.step + .1 - heart.y), b.low.z) : b.low;
    shine(heart, low, b.high, 1.15 * size, SHOW * a * ease((t - b.shut - 8) / 4));
    Vec3 foot = unit(b.z.multiply(1, 0, 1), Z);
    footX = foot.x;
    footZ = foot.z;
    double roll = .9 * point * point;
    turnCos = cos(roll);
    turnSin = sin(roll);
    ex = b.x;
    ey = b.y;
    ez = b.z;
    boolean far = distance > 34 || complexity > 150 || mesh.remaining() < 7 * 90000;
    fine = far ? 0 : distance > 22 || mesh.remaining() < 7 * 150000 ? 1 : 2;
    shy = 3.2;

    // One rhythm.
    double turning = 0;
    boolean clock = false;
    for (int j = 0; j < n; j++) {
      turning += SPIN[c[j]] / n;
      clock |= c[j] == 6 && j < b.reached;
    }
    pace = t - b.born;
    if (clock) pace = 5 * Lineage.tick(pace / 5);
    sway = sin(pace * .23);
    double w = turning * pace;

    int cuts = 0;
    for (int j = 0; j < n; j++) {
      boolean end = j == n - 1;
      act[j] = j < b.reached ? ease((t - (end ? b.burst + 1.2 : b.lit[j] + 1.5)) / (end ? 3.6 : 5)) : 0;
      if (c[j] == 1 && j > 0) {
        double u = LEAN[min(cuts++, 2)];
        cutX[j] = cos(u);
        cutY[j] = sin(u);
      }
    }
    if (off > 0 && last == 1) act[n - 1] *= 1 + 2.4 * ease(off / 7); // it ends in two halves
    hole = false;
    for (int i = 0; i < massCount; i++)
      hole |= heart.distanceTo(eye.add(masses[i * 4], masses[i * 4 + 1], masses[i * 4 + 2])) < .8;
    mouth = 0;
    for (Trace o : objects.values())
      if (o.g.kind() == 5 && !o.gone && o.g.whole() == g.whole() && o.g.p().distanceTo(heart) < .8) mouth = 1.12 * o.g.size() / max(.3, size);

    strong = (g.flags() & 4) != 0;
    dressed(b, t, a, point, v);
    for (int j = 0; j < b.reached; j++)
      if (c[j] == 5) {
        tunnel(g, t, a);
        break;
      }
    copyAt = -1;
    for (int j = n - 1; j >= 0; j--) {
      boolean lit = j < b.reached && (j < n - 1 || v > 0);
      double age = j < b.reached ? t - (j == n - 1 ? b.burst : b.lit[j]) : 0;
      if (lit) {
        echoes(b, j, a, w);
        ghost = false;
        double grown = clamp1(age / (j == n - 1 ? 3.4 : 5.2)), rise = 1 - pow(1 - grown, 3);
        Vec3 was = heart;
        if (j == 0 && mouth <= 0) heart = heart.add(unit(eye.subtract(heart), Z).scale(min(1.5, .22 * distance) * min(1, b.open * 1.4)));
        part(j, rise, a * ease(age / 1.6), w);
        heart = was;
        if (c[j] == 1 && j > 0 && act[j] > .01) seam(j, a, age);
      } else if (point < .9) {
        // What is still to come shows as a thin drawing.
        ghost = true;
        part(j, 1, a * .44 * (1 - point), w);
        ghost = false;
      }
    }
    copyAt = -1;
    shy = 1.6;
  }

  /** What a gate, a dash or a clock repeats of the parts inside it, in thin lines. */
  private static void echoes(Body b, int j, double a, double w) {
    int k = c[j];
    if (j == 0 || k < 4 || fine < 1 || act[j] < .02) return;
    ghost = true;
    copyAt = j;
    int copies = k == 5 ? 1 : 2;
    for (int e = copies; e > 0; e--) {
      double turn = k == 5 ? PI - w * 2 : k == 6 ? -.105 * e : 0, m = act[j];
      copyCos = cos(turn);
      copySin = sin(turn);
      copyScale = k == 5 ? .46 : k == 4 ? 1 + .13 * e * m : 1;
      copyDepth = k == 4 ? -.16 * e * m : k == 5 ? .05 : -.02 * e;
      for (int i = k == 5 ? 0 : 1; i < j; i++) part(i, 1, a * m * (k == 5 ? .75 : .52 / e), w);
    }
    copyAt = -1;
    ghost = false;
  }

  /** The bright edge along which a cut has parted the body. */
  private static void seam(int j, double a, double age) {
    from = j;
    sides = 0;
    count = 0;
    plane(0, 0);
    double l = 1.42 * (1 - pow(1 - clamp1(age / 2.6), 2)), thin = .010 + .030 * exp(-.35 * age);
    for (int i = 0; i <= 20; i++) {
      double v = -1 + i / 10., m = 1 - v * v;
      rib(v * l * cutX[j] - .10 * m * cutY[j] * l, v * l * cutY[j] + .10 * m * cutX[j] * l, .03, -cutY[j], cutX[j], 0, thin * pow(m, .8) + .0004);
    }
    int m = count;
    count = 0;
    stroke(mid, m, .0008 * size, .55, a, tone.rim, 1.6, .034 * size, fine > 0 ? .42 : 0, false);
  }

  /** The light of the heart, the pull into the point and the burst out of it. */
  private static void dressed(Body b, double t, double a, double point, double v) {
    Vec3 p = heart, front = p.add(unit(eye.subtract(p), Z).scale(min(1.6, .2 * p.distanceTo(eye))));
    double whole = max(size, span(c) * b.open * .62);
    int light = tone.rim[2], hue = tone.hue[3];
    halo(p, whole * (.62 + .5 * point), hue, a * (.26 + .34 * point));
    if (point > .03) {
      star(front, whole * (.16 + .40 * point), light, a * point);
      for (int j = 0; j < (fine > 0 ? 26 : 10); j++) {
        double u = (hash(j + 3) + point * 1.15) % 1, r = whole * 1.55 * pow(1 - u, 1.3), turn = j * 2.39996 + 1.5 * u;
        Vec3 q = p.add(polar(ex, ey, turn, r)), o = p.add(polar(ex, ey, turn - .16, r + whole * .34 * sin(PI * u)));
        taper(q, o, .013 * whole * .25, 0, j % 3 == 0 ? tone.metal : tone.hue[12], a * point * sin(PI * min(1, u * 1.1)), 1.8);
      }
    }
    if (b.reached == c.length && v >= 0 && v < 10) {
      double u = v / 10, o = 1 - pow(1 - u, 3), f = pow(1 - u, 1.7) * a, r = span(c) * (strong ? 1.25 : 1) * max(.5, min(1, .1 * p.distanceTo(eye)));
      dress(sum(c), .9);
      lens(p, r * 1.55, 7, f, o, 1, UP, v);
      wash(0, 0);
      star(front, r * .85 * (1 - u) * (1 - u) + .05, light, f);
      halo(p, r * 1.2, light, f * .55 * pow(1 - u, 2));
      for (int j = 0; j < (fine > 0 ? 30 : 12); j++) {
        double turn = j * 2.39996 + .3 * hash(j), far = r * (.25 + 1.45 * o) * (.65 + .5 * hash(j + 40));
        Vec3 way = polar(ex, ey, turn, 1).add(ez.scale((hash(j + 9) - .5) * .8));
        taper(p.add(way.scale(far)), p.add(way.scale(far - r * .55 * (1 - o) - .05)), .016 * r * (1 - u) * .5, 0, j % 3 == 0 ? tone.metal : tone.rim[13], f, 1.9);
      }
      arc(p, ex, ey, r * 1.42 * o, 0, TAU, .020 * (1 - u) + .003, tone.rim[14], f, 72);
      arc(p, ex, ey, r * 1.18 * o, 0, TAU, .010 * (1 - u) + .002, tone.metal, f * .8, 64);
      if (strong) for (int j = 0; j < 12; j++) { // a second wreath of light, as of the ultimate
        double turn = j * TAU / 12 + .26, far = r * (.4 + 1.25 * o);
        Vec3 q = p.add(polar(ex, ey, turn, far));
        kite(q, polar(ex, ey, turn, r * .20 * (1 - u)), polar(ex, ey, turn + PI / 2, r * .045 * (1 - u)), AMBER, LUX, f);
      }
    }
  }

  // ---- The mouth of a gate that stands apart from the body --------------------------------------------------

  private static final int[][] frames = new int[1555][];
  private static final int[] LONE = {5};
  private static int brim; // the skill that gives the outline, or 0
  private static double framed;
  private static boolean exact;

  /** The other skills of the chant make its gate: the last one the outline, the one before what sits on it, the first one the pattern in it. */
  static int[] frame(int whole) {
    int[] f = frames[whole];
    if (f != null) return f;
    int[] all = Lineage.chain(whole), o = java.util.Arrays.stream(all).filter(k -> k != 5).toArray();
    int n = o.length, place = 0;
    while (place < all.length - 1 && all[place] != 5) place++;
    return frames[whole] = n == 0 ? new int[] {5, 5, 5, place} : new int[] {o[n - 1], o[max(0, n - 2)], o[0], place};
  }

  /** Whether the body of this chant stands somewhere else. */
  static boolean apart(int whole, Vec3 p) {
    for (Trace o : objects.values())
      if (o.body != null && !o.gone && o.g.whole() == whole && o.body.home.distanceTo(p) < 1.6) return false;
    return true;
  }

  private static double bell(double x) {
    return exp(-x * x);
  }

  /** The outline as a share of the radius: a slit, a whirl, a cut stone, wings, a flower or a wheel. The same curve as brim in refraction.frag. */
  private static double rim(int k, double a, double age) {
    double v = abs(IEEEremainder(a - PI / 2, TAU));
    switch (k) {
      case 1 -> {
        double s = abs(sin(a - 1.12));
        return .92 * (sqrt(.390625 * s * s + 2.25) - .625 * s);
      }
      case 2 -> {
        double s = (a + .012 * age) * 5 / TAU;
        return .96 + .25 * pow(1 - (s - Math.floor(s)), 2.2);
      }
      case 3 -> {
        return 1.31 / (abs(cos(a)) + abs(sin(a)));
      }
      case 4 -> {
        return .94 + .44 * bell((v - .80) / .22) + .22 * bell((v - 1.48) / .16) + .24 * bell((PI - v) / .24);
      }
      case 5 -> {
        return .92 + .22 * pow(abs(cos(3 * (a - PI / 2))), .6);
      }
      default -> {
        return .96 + .10 * (1 - ease((abs(IEEEremainder(a, TAU / 12)) - .095) / .045));
      }
    }
  }

  static void mouth(int whole, Vec3 p, Vec3 right, Vec3 way, double r, double a, double open, double age, double share) {
    int[] f = frame(whole);
    double distance = p.distanceTo(eye);
    a *= share * (.52 + .48 * clamp1((distance - 2.5) / 5)); // right before the eyes it leaves the word to the body behind it
    if (a < .02) return;
    c = LONE;
    tone = tone(whole);
    from = sides = count = 0;
    copyAt = -1;
    size = r;
    heart = p;
    ex = right;
    ey = UP;
    ez = way.dot(eye.subtract(p)) < 0 ? way.scale(-1) : way;
    turnCos = 1;
    turnSin = 0;
    floor = -1e9; // what is in the ground stays there
    fine = distance > 34 || complexity > 150 || mesh.remaining() < 7 * 90000 ? 0 : distance > 22 || mesh.remaining() < 7 * 150000 ? 1 : 2;
    pace = age;
    sway = sin(age * .23);
    framed = share;
    brim = f[0];
    plane(0, 0);
    exact = true;
    lip(1, .0085, a, .42);
    for (int j = 0; j < f[3]; j++) lip(1.065 + .038 * j, .0028, a * .8, 0); // one line more for every step before it
    exact = false;
    size = r * 1.02;
    crown(f[1], open * share, a, .030 * age);
    brim = 0;
  }

  /** The outline itself, drawn in four parts. */
  private static void lip(double scale, double w, double a, double glow) {
    int J = fine > 0 ? 44 : 20;
    for (int q = 0; q < 4; q++) {
      for (int j = 0; j <= J; j++) {
        double u = (q + (double) j / J) * TAU / 4;
        dot(scale * cos(u), scale * sin(u), 0);
      }
      wire(w, a, glow, false);
    }
  }

  /** The two ends of a gate are one thing with the body: threads of light wind from mouth to mouth. */
  private static void tunnel(Glyph g, double t, double a) {
    for (Trace o : objects.values()) {
      Glyph in = o.g;
      Trace out = in.kind() == 5 && in.id() > 0 && in.whole() == g.whole() && !o.gone ? objects.get(-in.id()) : null;
      if (out == null || out.gone) continue;
      Vec3 p = in.p(), q = out.g.p();
      double r0 = in.size() * .98, r1 = out.g.size() * .98;
      if (p.distanceTo(heart) < 1.6) {
        p = heart;
        r0 = .50 * size;
      } else if (q.distanceTo(heart) < 1.6) {
        q = heart;
        r1 = .50 * size;
      }
      Vec3 way = q.subtract(p), mid = p.add(way.scale(.5));
      double l = way.length();
      if (l < 2 || l > 60) continue;
      Vec3 d = way.scale(1 / l), x = unit(d.cross(UP), X), y = x.cross(d);
      // Whoever looks along it sees mouth and body as one anyway. There it would only be in the way.
      double aside = ease((1 - abs(unit(mid.subtract(eye), Z).dot(d)) - .012) / .10), f = a * aside * ease((in.age() + (now - o.received) * 2.e-8) / 7);
      if (f < .02) continue;
      double thin = max(.011, .0011 * mid.distanceTo(eye));
      int n = fine > 0 ? 12 : 6, m = fine > 0 ? 26 : 14;
      for (int j = 0; j < n; j++) {
        double start = j * TAU / n + .035 * t;
        for (int i = 0; i <= m; i++) {
          double u = i / (double) m, waist = pow(sin(PI * u), 1.3), r = (r0 + (r1 - r0) * u) * (1 - .62 * waist);
          double run = pow(.5 + .5 * sin(TAU * (1.4 * u - .055 * t + hash(j + 11))), 3);
          link(p.add(way.scale(u)).add(polar(x, y, start + 2.6 * u, r)), thin * (.55 + .9 * run), f * (.34 + .62 * run) * min(1, 8 * min(u, 1 - u) + .25));
        }
        weave(j % 3 == 0 ? tone.metal : tone.rim[6], 1.6, tone.hue[8], 5 * thin, .30);
      }
      for (int j = 0; j < 3; j++) { // rings that are drawn through it
        double u = (.028 * t + j / 3.) % 1, r = (r0 + (r1 - r0) * u) * (1 - .62 * pow(sin(PI * u), 1.3));
        arc(p.add(way.scale(u)), x, y, r, 0, TAU, thin * .8, tone.rim[8], f * .8 * sin(PI * u), 40);
      }
    }
  }

  static int sum(int[] c) {
    int k = 0;
    for (int q : c) k = 6 * k + q;
    return k;
  }

  /** A soft round light that faces the eye. */
  private static void halo(Vec3 p, double r, int color, double a) {
    if (a < .01 || mesh.remaining() < 7 * 200) return;
    Vec3 x = right(p), y = rise(p, x);
    for (int j = 0; j < 24; j++) {
      double u = j * TAU / 24, v = (j + 1) * TAU / 24;
      Vec3 m = p.add(polar(x, y, u, r * .42)), o = p.add(polar(x, y, v, r * .42));
      vertex(p, color, a, 1.1);
      vertex(m, color, a * .34, 1.1);
      vertex(o, color, a * .34, 1.1);
      patch(m, o, p.add(polar(x, y, v, r)), p.add(polar(x, y, u, r)), color, a * .34, a * .34, 0, 0, 1.1);
    }
  }
}
