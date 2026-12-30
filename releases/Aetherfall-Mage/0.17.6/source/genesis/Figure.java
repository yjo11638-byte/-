/*
 * Decompiled with CFR 0.152.
 */
package genesis;

import genesis.Astral;
import genesis.Lineage;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import yj.aetherfall.MageNet;

final class Figure {
    static final int KIND = 31;
    private static final double NEVER = -1.0E9;
    private static final double GATHER = 3.0;
    private static final Tone[] tones = new Tone[1555];
    private static final int IVORY = 16774108;
    private static final double WAIT = 8.0;
    private static final double PULL = 4.4;
    private static int[] c;
    private static Tone tone;
    private static int from;
    private static int sides;
    private static int copyAt;
    private static final double[] act;
    private static final double[] cutX;
    private static final double[] cutY;
    private static double size;
    private static double rho;
    private static double sway;
    private static double turnCos;
    private static double turnSin;
    private static double copyCos;
    private static double copySin;
    private static double copyScale;
    private static double copyDepth;
    private static Vec3 heart;
    private static Vec3 ex;
    private static Vec3 ey;
    private static Vec3 ez;
    private static boolean ghost;
    private static int fine;
    private static double floor;
    private static double footX;
    private static double footZ;
    private static double ux;
    private static double uy;
    private static double uz;
    private static double vx;
    private static double vy;
    private static double vz;
    private static double wx;
    private static double wy;
    private static double wz;
    private static final int MOST = 64;
    private static final Vec3[] mid;
    private static final Vec3[] left;
    private static final Vec3[] right;
    private static final Vec3[] ridge;
    private static final double[] radius;
    private static final double[] girth;
    private static final int[] piece;
    private static int count;
    private static final double[] CUT;
    private static final double[] BULK;
    private static final Vec3[] rimA;
    private static final Vec3[] rimB;
    private static final int[] split;
    private static double pace;
    private static boolean strong;
    private static boolean hole;
    private static double mouth;
    private static final double[] SPIN;
    private static final double[] LEAN;
    static final double SHOW = 0.55;
    private static final int[][] frames;
    private static final int[] LONE;
    private static int brim;
    private static double framed;
    private static boolean exact;

    private Figure() {
    }

    static boolean one(int whole) {
        return whole > 42;
    }

    static Tone tone(int whole) {
        Tone t;
        if (whole < 0 || whole >= tones.length) {
            whole = 0;
        }
        if ((t = tones[whole]) != null) {
            return t;
        }
        int[] c = Lineage.chain(whole);
        t = new Tone();
        int n = c.length;
        int first = n > 0 ? c[0] : 0;
        int last = n > 0 ? c[n - 1] : 0;
        int inner = n > 1 ? c[1] : first;
        int outer = n > 2 ? c[n - 2] : last;
        for (int i = 0; i <= 16; ++i) {
            double v = (double)i / 16.0;
            int h = Figure.blend(Lineage.HUE[first], first == last ? Astral.mix(Lineage.HUE[last], Lineage.RIM[last], 0.25) : Lineage.HUE[last], Astral.ease(v));
            h = Figure.blend(h, Figure.blend(Lineage.HUE[inner], Lineage.HUE[outer], v), 0.34 * Math.sin(Math.PI * v) + 0.06);
            t.hue[i] = h = Figure.vivid(h);
            t.rim[i] = Astral.mix(h, 0xFFFFFF, 0.5);
            t.body[i] = Astral.mix(395284, h, 0.46);
            t.deep[i] = Astral.mix(263437, h, 0.13);
        }
        t.main = t.hue[9];
        t.light = t.rim[9];
        t.metal = Astral.mix(15970896, t.rim[5], 0.42);
        Figure.tones[whole] = t;
        return Figure.tones[whole];
    }

    static int blend(int a, int b, double u) {
        double[] p = Figure.tint(a);
        double[] q = Figure.tint(b);
        double way = q[0] - p[0];
        way -= Math.rint(way);
        double lo = Math.min(p[0], p[0] + way);
        double hi = Math.max(p[0], p[0] + way);
        if (Math.abs(way) > 0.4 || lo < 0.2 && hi > 0.4) {
            return u < 0.5 ? Astral.mix(a, 16774108, 1.5 * u) : Astral.mix(b, 16774108, 1.5 * (1.0 - u));
        }
        double h = p[0] + way * u;
        double s = p[1] + (q[1] - p[1]) * u + 0.12 * Math.sin(Math.PI * u) * Math.min(1.0, Math.abs(way) * 5.0);
        double v = p[2] + (q[2] - p[2]) * u;
        int out = 0;
        for (int k = 0; k < 3; ++k) {
            double f = Math.abs(((h + (double)(3 - k) / 3.0) % 1.0 + 1.0) % 1.0 * 6.0 - 3.0) - 1.0;
            out = out << 8 | (int)Math.round(255.0 * v * (1.0 + (Math.max(0.0, Math.min(1.0, f)) - 1.0) * Math.min(1.0, s)));
        }
        return out;
    }

    private static double[] tint(int c) {
        double r = (double)(c >> 16 & 0xFF) / 255.0;
        double g = (double)(c >> 8 & 0xFF) / 255.0;
        double b = (double)(c & 0xFF) / 255.0;
        double v = Math.max(r, Math.max(g, b));
        double d = v - Math.min(r, Math.min(g, b));
        double h = d < 1.0E-6 ? 0.0 : (v == r ? (g - b) / d : (v == g ? 2.0 + (b - r) / d : 4.0 + (r - g) / d));
        return new double[]{h / 6.0, v < 1.0E-6 ? 0.0 : d / v, v};
    }

    private static int vivid(int c) {
        double r = c >> 16 & 0xFF;
        double g = c >> 8 & 0xFF;
        double b = c & 0xFF;
        double high = Math.max(r, Math.max(g, b));
        double mean = (r + g + b) / 3.0;
        double lift = 250.0 / Math.max(1.0, high);
        double more = 1.26;
        int out = 0;
        for (double q : new double[]{r, g, b}) {
            out = out << 8 | (int)Math.round(Math.max(0.0, Math.min(255.0, (mean + (q - mean) * more) * lift)));
        }
        return out;
    }

    static void dress(int whole, double share) {
        Tone t = Figure.tone(whole);
        Astral.hue = t.main;
        Astral.hueRim = t.light;
        Astral.wash = share;
        Astral.dyed = -1;
    }

    static void hear(Astral.Trace s, MageNet.Glyph g) {
        boolean first;
        double t = (double)System.nanoTime() * 2.0E-8;
        boolean bl = first = s.body == null;
        if (first) {
            s.body = new Body(g, t);
        }
        Body b = s.body;
        int n = b.c.length;
        while (b.reached <= g.stage() && b.reached < n) {
            boolean past = b.reached < g.stage() || first && g.age() > 8;
            double d = b.lit[b.reached] = past ? t - 40.0 : t;
            if (b.reached == n - 1) {
                b.burst = past ? t - 40.0 : (Figure.drawn(b, t) > 0.5 ? t : t + 3.0);
            }
            ++b.reached;
        }
    }

    private static double drawn(Body b, double t) {
        int n = b.c.length;
        if (b.reached != n - 1 || b.c[n - 2] == 1 || b.c[n - 2] == 3) {
            return 0.0;
        }
        return Astral.clamp1((t - b.lit[n - 2] - 8.0 + 4.4) / 4.4);
    }

    private static void plane(double tilt, double roll) {
        double a = Math.cos(roll);
        double b = Math.sin(roll);
        double q = Math.cos(tilt);
        double s = Math.sin(tilt);
        ux = a;
        uy = b;
        uz = 0.0;
        vx = -b * q;
        vy = a * q;
        vz = -s;
        wx = -b * s;
        wy = a * s;
        wz = q;
    }

    private static Vec3 lay(double x, double y, double h, boolean same) {
        return Figure.put(x * ux + y * vx + h * wx, x * uy + y * vy + h * wy, x * uz + y * vz + h * wz, same);
    }

    private static Vec3 put(double x, double y, double z, boolean same) {
        if (brim > 0) {
            double q = 1.0 + ((!exact && (brim == 2 || brim == 6) ? 1.08 : Figure.rim(brim, Math.atan2(y, x), pace)) - 1.0) * framed;
            x *= q;
            y *= q;
        }
        block7: for (int j = from + 1; j <= c.length; ++j) {
            if (j == copyAt) {
                double q = (x * copyCos - y * copySin) * copyScale;
                y = (x * copySin + y * copyCos) * copyScale;
                x = q;
                z = z * copyScale + copyDepth;
            }
            if (j == c.length) break;
            double m = act[j];
            if (m < 0.002) continue;
            switch (c[j]) {
                case 1: {
                    boolean up;
                    if (same) {
                        up = (sides >> j & 1) != 0;
                    } else {
                        up = y * cutX[j] - x * cutY[j] >= 0.0;
                        sides = up ? sides | 1 << j : sides & ~(1 << j);
                    }
                    double q = up ? m : -m;
                    double slip = 0.105 * q;
                    double part = 0.058 * q;
                    x += slip * cutX[j] - part * cutY[j];
                    y += slip * cutY[j] + part * cutX[j];
                    continue block7;
                }
                case 2: {
                    double r = Math.sqrt(x * x + y * y);
                    double u = m * 2.3 * Math.exp(-1.75 * r);
                    double co = Math.cos(u);
                    double si = Math.sin(u);
                    double q = 1.0 - 0.07 * m;
                    double a = (x * co - y * si) * q;
                    y = (x * si + y * co) * q;
                    x = a;
                    z -= m * 0.2 * Math.exp(-3.2 * r);
                    continue block7;
                }
                case 3: {
                    double sum = Math.abs(x) + Math.abs(y);
                    if (!(sum > 1.0E-5)) continue block7;
                    double k = 1.0 + m * (1.13 * Math.sqrt(x * x + y * y) / sum - 1.0);
                    x *= k;
                    y *= k;
                    continue block7;
                }
                case 4: {
                    double w = Math.abs(x);
                    y += m * w * (0.17 + 0.09 * sway);
                    z -= m * w * w * (0.34 - 0.16 * sway);
                    continue block7;
                }
                case 5: {
                    double k = 1.0 - 0.15 * m;
                    x *= k;
                    y *= k;
                    z *= k;
                    continue block7;
                }
                default: {
                    double k = 1.0 - 0.1 * m;
                    x *= k;
                    y *= k;
                    z *= k;
                }
            }
        }
        rho = Math.sqrt(x * x + y * y + 0.5 * z * z);
        double a = (x * turnCos - y * turnSin) * size;
        y = (x * turnSin + y * turnCos) * size;
        double px = Figure.ex.x * a + Figure.ey.x * y + Figure.ez.x * (z *= size);
        double py = Figure.ex.y * a + Figure.ey.y * y + Figure.ez.y * z;
        double pz = Figure.ex.z * a + Figure.ey.z * y + Figure.ez.z * z;
        double under = Figure.heart.y - floor + py;
        if (under < 0.05) {
            px -= footX * (under - 0.05) * 0.92;
            pz -= footZ * (under - 0.05) * 0.92;
            py -= under - 0.05 - 0.012 * z;
        }
        return new Vec3(Figure.heart.x + px, Figure.heart.y + py, Figure.heart.z + pz);
    }

    private static int shade(double r) {
        return (int)Math.max(0.0, Math.min(16.0, r * 14.5));
    }

    private static void rib(double x, double y, double h, double dx, double dy, double dh, double w) {
        if (count == 64) {
            return;
        }
        Figure.mid[Figure.count] = Figure.lay(x, y, h, false);
        Figure.radius[Figure.count] = rho;
        Figure.piece[Figure.count] = sides;
        Figure.girth[Figure.count] = w * size;
        if (!ghost && w > 0.0) {
            Figure.left[Figure.count] = Figure.lay(x + dx * w, y + dy * w, h + dh * w, true);
            Figure.right[Figure.count] = Figure.lay(x - dx * w * 0.74, y - dy * w * 0.74, h - dh * w * 0.74, true);
        } else {
            Figure.left[Figure.count] = Figure.right[Figure.count] = mid[count];
        }
        ++count;
    }

    private static void dot(double x, double y, double h) {
        Figure.rib(x, y, h, 0.0, 0.0, 0.0, 0.0);
    }

    private static void hull(double a, double glint) {
        int m = count;
        count = 0;
        if (m < 2 || a < 0.012) {
            return;
        }
        if (ghost) {
            Figure.stroke(mid, m, Figure.thread(), 0.0, a, Figure.tone.hue, 1.5, 0.0, 0.0, false);
            return;
        }
        if (Astral.mesh.remaining() < 980 * m) {
            return;
        }
        Vec3 r0 = null;
        Vec3 m0 = null;
        Vec3 h0 = null;
        Vec3 l0 = null;
        int deep0 = 0;
        int mean0 = 0;
        int lit0 = 0;
        int body0 = 0;
        for (int j = 0; j < m; ++j) {
            Vec3 p = mid[j];
            Vec3 l = left[j];
            Vec3 r = right[j];
            Vec3 q = l.subtract(r);
            double w = q.length() * 0.575;
            double v = (double)j / (double)(m - 1);
            Vec3 t = Astral.unit(mid[Math.min(m - 1, j + 1)].subtract(mid[Math.max(0, j - 1)]), Astral.UP);
            Vec3 face = (q = Astral.unit(q, Astral.right(p))).cross(t);
            if (face.dot(Astral.eye.subtract(p)) < 0.0) {
                face = face.scale(-1.0);
            }
            Vec3 mm = p.add(face.scale(w * 0.42)).subtract(q.scale(w * 0.08));
            Vec3 h = p.add(face.scale(w * 0.16)).add(q.scale(w * 0.52));
            double spark = Math.pow(Math.max(0.0, 1.0 - Math.abs(v - glint) * 2.8), 2.0);
            double sheen = Math.pow(Math.max(0.0, Math.cos(4.6 * v - 5.0 * glint + 1.3)), 6.0);
            int i = Figure.shade(radius[j]);
            int deep = Figure.tone.deep[i];
            int body = Figure.tone.body[i];
            int hue = Figure.tone.hue[i];
            int mean = Astral.mix(body, hue, 0.2 + 0.35 * spark);
            int lit = Astral.mix(Astral.mix(body, hue, 0.74), Figure.tone.rim[i], Math.min(1.0, 0.14 + 0.38 * sheen + 0.7 * spark));
            if (j > 0 && piece[j] == piece[j - 1]) {
                Astral.facet(r0, r, mm, deep0, deep, mean, a, 0.95);
                Astral.facet(mm, m0, r0, mean, mean0, deep0, a, 0.95);
                Astral.facet(m0, mm, h, lit0, lit, mean, a, 1.05);
                Astral.facet(h, h0, m0, mean, mean0, lit0, a, 1.05);
                Astral.facet(h0, h, l, body0, body, deep, a, 0.9);
                Astral.facet(l, l0, h0, deep, deep0, body0, a, 0.9);
            }
            r0 = r;
            m0 = mm;
            h0 = h;
            l0 = l;
            deep0 = deep;
            mean0 = mean;
            lit0 = lit;
            body0 = body;
            Figure.ridge[j] = mm;
        }
        Figure.stroke(left, m, 0.0018 * size, 0.04, a, Figure.tone.rim, 1.42, 0.022 * size, fine > 1 ? 0.34 : 0.0, false);
        if (fine < 1) {
            return;
        }
        Figure.stroke(right, m, 0.0012 * size, 0.024, a * 0.9, Figure.tone.hue, 1.38, 0.0, 0.0, false);
        if (fine > 1) {
            Figure.stroke(ridge, m, 6.0E-4 * size, 0.02, a * 0.8, Figure.tone.rim, 1.2, 0.0, 0.0, false);
        }
    }

    private static double thread() {
        return Math.max(0.0022 * size, 0.0012 * heart.distanceTo(Astral.eye));
    }

    private static void wire(double w, double a, double glow, boolean loop) {
        int m = count;
        count = 0;
        if (ghost) {
            Figure.stroke(mid, m, Figure.thread(), 0.0, a, Figure.tone.hue, 1.5, 0.0, 0.0, loop);
        } else {
            Figure.stroke(mid, m, w * size, 0.0, a, Figure.tone.rim, 1.38, 0.022 * size, fine > 0 ? glow : 0.0, loop);
        }
    }

    private static void stroke(Vec3[] q, int m, double base, double share, double a, int[] run, double gain, double spread, double glow, boolean loop) {
        if (m < 2 || a < 0.012 || Astral.mesh.remaining() < 126 * m) {
            return;
        }
        Vec3 before = null;
        for (int j = 0; j < m; ++j) {
            Vec3 back;
            Vec3 p = q[j];
            Vec3 vec3 = j > 0 && piece[j] == piece[j - 1] ? q[j - 1] : (back = loop && j == 0 ? q[m - 2] : p);
            Vec3 on = j < m - 1 && piece[j] == piece[j + 1] ? q[j + 1] : (loop && j == m - 1 ? q[1] : p);
            Vec3 side = Astral.unit(on.subtract(back).cross(Astral.eye.subtract(p)), before == null ? Astral.UP : before);
            if (before != null && side.dot(before) < 0.0) {
                side = side.scale(-1.0);
            }
            if (j > 0 && piece[j] == piece[j - 1]) {
                Vec3 o = q[j - 1];
                double w = base + share * girth[j];
                double v = base + share * girth[j - 1];
                int k = run[Figure.shade(radius[j])];
                int l = run[Figure.shade(radius[j - 1])];
                Vec3 pl = p.add(side.scale(w));
                Vec3 pr = p.subtract(side.scale(w));
                Vec3 ol = o.add(before.scale(v));
                Vec3 or = o.subtract(before.scale(v));
                Figure.band(pl, ol, or, pr, k, l, a, a, a, a, gain);
                if (glow > 0.0) {
                    double b = a * glow;
                    double e = spread;
                    double f = spread;
                    if (share > 0.0) {
                        e *= Math.min(1.0, girth[j] * 50.0 / size);
                        f *= Math.min(1.0, girth[j - 1] * 50.0 / size);
                    }
                    int kk = Figure.tone.hue[Figure.shade(radius[j])];
                    int ll = Figure.tone.hue[Figure.shade(radius[j - 1])];
                    Figure.band(pl, ol, ol.add(before.scale(f)), pl.add(side.scale(e)), kk, ll, b, b, 0.0, 0.0, gain);
                    Figure.band(pr, or, or.subtract(before.scale(f)), pr.subtract(side.scale(e)), kk, ll, b, b, 0.0, 0.0, gain);
                }
            }
            before = side;
        }
    }

    private static void band(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int ad, int bc, double fa, double fb, double fc, double fd, double gain) {
        Astral.vertex(a, ad, fa, gain);
        Astral.vertex(b, bc, fb, gain);
        Astral.vertex(c, bc, fc, gain);
        Astral.vertex(c, bc, fc, gain);
        Astral.vertex(d, ad, fd, gain);
        Astral.vertex(a, ad, fa, gain);
    }

    private static int joints(int n) {
        return ghost || fine == 0 ? Math.max(4, n / 2) : n;
    }

    private static void sickles(int n, double r0, double r1, double sweep, double w, double spin, double cant, double g, double a) {
        int J = Figure.joints(15);
        for (int i = 0; i < n; ++i) {
            for (int j = 0; j <= J; ++j) {
                double v = (double)j / (double)J;
                double u = spin + (double)i * (Math.PI * 2) / (double)n + sweep * g * v;
                double r = r0 + (r1 - r0) * Math.pow(v, 1.25);
                double half = w * Math.pow(Math.max(0.0, Math.sin(Math.PI * Math.pow(v, 0.74))), 0.85) + 6.0E-4;
                double e = u - cant;
                Figure.rib(r * Math.cos(u), r * Math.sin(u), 0.0, Math.cos(e), Math.sin(e), cant * 0.7, half);
            }
            Figure.hull(a, Figure.glint(i, n));
        }
    }

    private static void sword(double x0, double y0, double h0, double x1, double y1, double h1, double w, double g, double a, double glint) {
        double l = Math.hypot(x1 - x0, y1 - y0);
        double dx = -(y1 - y0) / Math.max(1.0E-6, l);
        double dy = (x1 - x0) / Math.max(1.0E-6, l);
        for (int j = 0; j < CUT.length; ++j) {
            double v = CUT[j] * g;
            Figure.rib(x0 + (x1 - x0) * v, y0 + (y1 - y0) * v, h0 + (h1 - h0) * v, dx, dy, 0.0, w * BULK[j] * (0.3 + 0.7 * g));
        }
        Figure.hull(a, glint);
        if (ghost || fine < 2) {
            return;
        }
        double v = 0.2 * g;
        Figure.jewel(x0 + (x1 - x0) * v, y0 + (y1 - y0) * v, h0 + (h1 - h0) * v + 0.012, (x1 - x0) / l, (y1 - y0) / l, w * 1.5, w * 0.8, a);
    }

    private static void jewel(double x, double y, double h, double ox, double oy, double high, double wide, double a) {
        if (ghost) {
            return;
        }
        Vec3 p = Figure.lay(x, y, h, false);
        int i = Figure.shade(rho);
        Vec3 u = Figure.lay(x + ox * high, y + oy * high, h, true).subtract(p);
        Vec3 v = Figure.lay(x - oy * wide, y + ox * wide, h, true).subtract(p);
        Astral.gem(p, u, v, Figure.tone.deep[i], Figure.tone.hue[i], a);
        Astral.taper(p.subtract(v), p.add(u), v.length() * 0.11, 0.001, Figure.tone.rim[i], a, 1.8);
        Astral.taper(p.add(v), p.subtract(u), v.length() * 0.11, 0.001, Figure.tone.metal, a, 1.7);
    }

    private static void feather(double x0, double y0, double h0, double xc, double yc, double x1, double y1, double h1, double w, double g, double a, double glint) {
        int J = Figure.joints(12);
        for (int j = 0; j <= J; ++j) {
            double v = (double)j / (double)J;
            double q = v * g;
            double p = 1.0 - q;
            double x = p * p * x0 + 2.0 * p * q * xc + q * q * x1;
            double y = p * p * y0 + 2.0 * p * q * yc + q * q * y1;
            double tx = p * (xc - x0) + q * (x1 - xc);
            double ty = p * (yc - y0) + q * (y1 - yc);
            double l = Math.max(1.0E-6, Math.hypot(tx, ty));
            Figure.rib(x, y, h0 + (h1 - h0) * q, -ty / l, tx / l, 0.25, w * Math.pow(Math.max(0.0, Math.sin(Math.PI * Math.pow(v, 0.81))), 0.81) + 4.0E-4);
        }
        Figure.hull(a, glint);
    }

    private static void hoop(double r, double w, double a, double glow) {
        int J = ghost ? 32 : (fine > 0 ? 60 : 30);
        for (int j = 0; j <= J; ++j) {
            Figure.dot(r * Math.cos((double)j * (Math.PI * 2) / (double)J), r * Math.sin((double)j * (Math.PI * 2) / (double)J), 0.0);
        }
        Figure.wire(w, a, glow, true);
    }

    private static void bow(double r, double u, double span, double w, double a, double glow) {
        int J = Figure.joints(18);
        for (int j = 0; j <= J; ++j) {
            Figure.dot(r * Math.cos(u + span * (double)j / (double)J), r * Math.sin(u + span * (double)j / (double)J), 0.0);
        }
        Figure.wire(w, a, glow, false);
    }

    private static void notch(double u, double r0, double r1, double w0, double w1, int ink, double a) {
        if (ghost) {
            return;
        }
        Vec3 p = Figure.lay(r0 * Math.cos(u), r0 * Math.sin(u), 0.0, false);
        Vec3 q = Figure.lay(r1 * Math.cos(u), r1 * Math.sin(u), 0.0, true);
        Astral.taper(p, q, w0 * size, w1 * size, ink, a, 1.6);
    }

    private static void window(int m, double a) {
        if (ghost || a < 0.02) {
            return;
        }
        for (int j = 1; j < m; ++j) {
            if (split[j] != split[j - 1]) continue;
            Astral.patch(rimA[j - 1], rimA[j], rimB[j], rimB[j - 1], Figure.tone.deep[8], -a * 0.94, -a * 0.94, -a * 0.94, -a * 0.94, 0.7);
        }
    }

    private static void almond(double x0, double y0, double x1, double y1, double h, double w, double thick, double power, double g, double a, double glint) {
        double d;
        double q;
        double v;
        int j;
        double s;
        int side;
        int J = Figure.joints(13);
        double l = Math.max(1.0E-6, Math.hypot(x1 - x0, y1 - y0));
        double tx = (x1 - x0) / l;
        double ty = (y1 - y0) / l;
        for (side = 0; side < 2; ++side) {
            s = side == 0 ? 1.0 : -1.0;
            for (j = 0; j <= J; ++j) {
                v = (double)j / (double)J;
                q = w * Math.pow(Math.max(0.0, Math.sin(Math.PI * Math.pow(v, power))), 0.85) * s * g;
                d = v * g * l;
                Figure.rib(x0 + tx * d - ty * q, y0 + ty * d + tx * q, h, -ty * s, tx * s, 0.0, thick * (0.25 + 0.75 * Math.sin(Math.PI * v)));
            }
            for (j = 0; j < count; ++j) {
                (side == 0 ? Figure.rimA : Figure.rimB)[j] = mid[j];
                Figure.split[j] = piece[j];
            }
            int m = count;
            if (side == 1) {
                Figure.window(m, a);
            }
            count = 0;
        }
        for (side = 0; side < 2; ++side) {
            s = side == 0 ? 1.0 : -1.0;
            for (j = 0; j <= J; ++j) {
                v = (double)j / (double)J;
                q = w * Math.pow(Math.max(0.0, Math.sin(Math.PI * Math.pow(v, power))), 0.85) * s * g;
                d = v * g * l;
                Figure.rib(x0 + tx * d - ty * q, y0 + ty * d + tx * q, h, -ty * s, tx * s, 0.0, thick * (0.25 + 0.75 * Math.sin(Math.PI * v)));
            }
            Figure.hull(a, glint);
        }
    }

    private static double glint(int i, int n) {
        double v = (pace * 0.045 + (double)i / (double)Math.max(1, n)) % 1.0;
        return v * 1.8 - 0.4;
    }

    private static void core(int k, double g, double a) {
        Figure.plane(0.0, 0.0);
        switch (k) {
            case 1: {
                double s = 0.33 * g;
                double co = Math.cos(1.12);
                double si = Math.sin(1.12);
                Figure.almond(-s * co, -s * si, s * co, s * si, 0.0, 0.085, 0.026, 1.0, 1.0, a, Figure.glint(0, 1));
                break;
            }
            case 2: {
                int j;
                if (hole) {
                    return;
                }
                Figure.plane(0.35, 0.2);
                Vec3 p = Figure.lay(0.0, 0.0, 0.0, false);
                double r = 0.135 * g;
                for (j = 0; j < 28; ++j) {
                    Astral.tri(p, Figure.lay(r * Math.cos((double)j * (Math.PI * 2) / 28.0), r * Math.sin((double)j * (Math.PI * 2) / 28.0), 0.0, true), Figure.lay(r * Math.cos((double)(j + 1) * (Math.PI * 2) / 28.0), r * Math.sin((double)(j + 1) * (Math.PI * 2) / 28.0), 0.0, true), 131848, a, 1.0);
                }
                Figure.hoop(r * 1.04, 0.0075, a, 0.6);
                for (j = 0; j < 3; ++j) {
                    Figure.bow(r * (1.35 + 0.22 * (double)j), pace * (0.11 - 0.02 * (double)j) + 2.1 * (double)j, 2.2, 0.0035, a * 0.8, 0.4);
                }
                break;
            }
            case 3: {
                Figure.sword(0.0, 0.4, 0.0, 0.0, -0.42, 0.0, 0.052, g, a, Figure.glint(0, 1));
                break;
            }
            case 4: {
                for (int s = -1; s <= 1; s += 2) {
                    Figure.feather(0.015 * (double)s, 0.02, 0.0, 0.14 * (double)s, 0.2, 0.36 * (double)s, 0.27, -0.06, 0.04, g, a, Figure.glint(0, 3));
                    Figure.feather(0.015 * (double)s, 0.0, 0.004, 0.14 * (double)s, 0.08, 0.33 * (double)s, 0.08, -0.05, 0.034, g, a, Figure.glint(1, 3));
                    Figure.feather(0.01 * (double)s, -0.03, 0.008, 0.05 * (double)s, -0.18, 0.15 * (double)s, -0.38, -0.04, 0.03, g, a, Figure.glint(2, 3));
                }
                Figure.jewel(0.0, 0.02, 0.02, 0.0, 1.0, 0.105 * g, 0.036 * g, a);
                break;
            }
            case 5: {
                double r;
                double d = r = mouth > 0.0 ? mouth : 0.215 * g;
                if (mouth <= 0.0 && !ghost) {
                    Vec3 p = Figure.lay(0.0, 0.0, 0.0, false);
                    for (int j = 0; j < 28; ++j) {
                        Vec3 q = Figure.lay(r * Math.cos((double)j * (Math.PI * 2) / 28.0), r * Math.sin((double)j * (Math.PI * 2) / 28.0), 0.0, true);
                        Vec3 o = Figure.lay(r * Math.cos((double)(j + 1) * (Math.PI * 2) / 28.0), r * Math.sin((double)(j + 1) * (Math.PI * 2) / 28.0), 0.0, true);
                        Astral.patch(p, q, o, p, Figure.tone.deep[4], -a * 0.95, -a * 0.95, -a * 0.95, -a * 0.95, 0.7);
                    }
                }
                Figure.hoop(r, 0.0095, a, 0.5);
                Figure.hoop(r * 1.13, 0.004, a * 0.9, 0.3);
                for (int j = 0; j < 8; ++j) {
                    double u = (double)j * (Math.PI * 2) / 8.0 + pace * 0.03;
                    Figure.jewel(r * 1.1 * Math.cos(u), r * 1.1 * Math.sin(u), 0.008, Math.cos(u), Math.sin(u), 0.05 * g, 0.02 * g, a);
                }
                break;
            }
            default: {
                double r = 0.235 * g;
                Figure.hoop(r, 0.0085, a, 0.45);
                Figure.hoop(r * 0.8, 0.0035, a * 0.8, 0.0);
                for (int j = 0; j < 12; ++j) {
                    Figure.notch((double)j * (Math.PI * 2) / 12.0, r * 0.82, r * (j % 3 == 0 ? 1.12 : 0.96), 0.004, 0.006, j % 3 == 0 ? Figure.tone.metal : Figure.tone.rim[4], a);
                }
                Figure.hand(pace * 0.1, -0.05 * g, 0.2 * g, 0.013, a);
                Figure.hand(pace * 0.1 / 6.0 + 1.9, -0.04 * g, 0.14 * g, 0.016, a);
                Figure.jewel(0.0, 0.0, 0.02, 0.0, 1.0, 0.03, 0.024, a);
            }
        }
    }

    private static void hand(double u, double r0, double r1, double w, double a) {
        double co = Math.sin(u);
        double si = Math.cos(u);
        double[] at = new double[]{0.0, 0.08, 0.2, 0.55, 0.66, 0.76, 0.84, 0.92, 1.0};
        double[] half = new double[]{0.9, 1.3, 0.55, 0.42, 0.5, 1.7, 1.25, 0.5, 0.0};
        for (int j = 0; j < at.length; ++j) {
            double r = r0 + (r1 - r0) * at[j];
            Figure.rib(r * co, r * si, 0.012, -si, co, 0.0, w * half[j] + 4.0E-4);
        }
        Figure.hull(a, Figure.glint(0, 1));
    }

    private static void orbit(int k, double g, double a, double w) {
        double r = 0.6 + 0.4 * g;
        double lean = hole ? 1.16 : 1.02;
        Figure.plane(lean, 0.3);
        switch (k) {
            case 1: {
                Figure.sickles(3, 0.36 * r, 0.6 * r, 2.35, 0.062, 2.0 * w, 0.0, g, a);
                break;
            }
            case 2: {
                Figure.hoop(0.3 * r, 0.006, a, 0.5);
                Figure.sickles(9, 0.64 * r, 0.31 * r, 1.9, 0.024, 1.5 * w, 0.5, g, a);
                if (fine <= 0) break;
                Figure.hoop(0.66 * r, 0.0025, a * 0.7, 0.0);
                break;
            }
            case 3: {
                int n = 10;
                for (int j = 0; j < n; ++j) {
                    double u = (double)j * (Math.PI * 2) / (double)n + w;
                    double q = 0.33 * r;
                    double p = (0.33 + 0.31 * g) * r;
                    Figure.sword(q * Math.cos(u), q * Math.sin(u), 0.0, p * Math.cos(u), p * Math.sin(u), 0.02, 0.022, g, a, Figure.glint(j, n));
                }
                Figure.hoop(0.385 * r, 0.004, a * 0.9, 0.3);
                break;
            }
            case 4: {
                int n = 13;
                for (int j = 0; j < n; ++j) {
                    double u = (double)j * (Math.PI * 2) / (double)n + w;
                    double q = 0.37 * r;
                    double p = 0.62 * r;
                    double v = u + 0.78 * g;
                    Figure.feather(q * Math.cos(u), q * Math.sin(u), 0.0, 0.6 * r * Math.cos(u + 0.26), 0.6 * r * Math.sin(u + 0.26), p * Math.cos(v), p * Math.sin(v), 0.03, 0.036, 1.0, a, Figure.glint(j, n));
                }
                break;
            }
            case 5: {
                for (int i = 0; i < 2; ++i) {
                    Figure.plane(i == 0 ? 1.12 : -0.92, i == 0 ? 0.55 + 0.5 * w : -0.45 - 0.5 * w);
                    double q = (i == 0 ? 0.58 : 0.48) * r;
                    Figure.hoop(q, 0.01, a, 0.45);
                    Figure.hoop(q * 0.92, 0.0032, a * 0.8, 0.0);
                    for (int j = 0; j < 4; ++j) {
                        double u = (double)j * (Math.PI * 2) / 4.0 + (i == 0 ? 1.6 : -1.6) * w;
                        Figure.jewel(q * 0.96 * Math.cos(u), q * 0.96 * Math.sin(u), 0.006, -Math.sin(u), Math.cos(u), 0.072 * g, 0.028 * g, a);
                    }
                }
                break;
            }
            default: {
                double q = 0.5 * r;
                Figure.hoop(q, 0.0085, a, 0.4);
                Figure.hoop(q * 0.84, 0.004, a * 0.9, 0.0);
                int n = 20;
                for (int j = 0; j < n; ++j) {
                    double u = (double)j * (Math.PI * 2) / (double)n + w;
                    Figure.tooth(u, q, q * 1.17, Math.PI * 2 / (double)n * 0.27, a * g);
                    if (fine <= 0) continue;
                    Figure.notch(u + Math.PI * 2 / (double)n / 2.0, q * 0.87, q * 0.96, 0.003, 0.003, Figure.tone.metal, a * 0.9);
                }
            }
        }
    }

    private static void tooth(double u, double r0, double r1, double half, double a) {
        if (ghost) {
            return;
        }
        Vec3 p = Figure.lay(r0 * Math.cos(u - half), r0 * Math.sin(u - half), 0.0, false);
        Vec3 q = Figure.lay(r0 * Math.cos(u + half), r0 * Math.sin(u + half), 0.0, true);
        int i = Figure.shade(rho);
        Vec3 s = Figure.lay(r1 * Math.cos(u + half * 0.55), r1 * Math.sin(u + half * 0.55), 0.0, true);
        Vec3 t = Figure.lay(r1 * Math.cos(u - half * 0.55), r1 * Math.sin(u - half * 0.55), 0.0, true);
        Astral.facet(p, q, s, Figure.tone.body[i], Figure.tone.deep[i], Figure.tone.hue[i], a, 1.0);
        Astral.facet(s, t, p, Figure.tone.hue[i], Figure.tone.rim[i], Figure.tone.body[i], a, 1.0);
        Astral.taper(t, s, 0.0045 * size, 0.0045 * size, Figure.tone.rim[i], a, 1.6);
        Astral.taper(p, t, 0.003 * size, 0.003 * size, Figure.tone.hue[i], a, 1.5);
        Astral.taper(q, s, 0.003 * size, 0.003 * size, Figure.tone.hue[i], a, 1.5);
    }

    private static void limbs(int k, double g, double a, double w) {
        Figure.plane(0.0, 0.0);
        double r = 0.55 + 0.45 * g;
        switch (k) {
            case 1: {
                Figure.sickles(2, 0.36 * r, 1.08 * r, 2.5, 0.125, -1.6 * w + 0.5, 0.0, g, a);
                Figure.sickles(2, 0.5 * r, 0.92 * r, 1.7, 0.04, -1.6 * w + 0.5 + 1.35, 0.0, g, a);
                break;
            }
            case 2: {
                Figure.sickles(5, 1.1 * r, 0.36 * r, 1.95, 0.078, -0.8 * w, 0.75, g, a);
                break;
            }
            case 3: {
                for (int j = 0; j < 8; ++j) {
                    boolean big = j % 2 == 0;
                    double u = 1.5707963267948966 + (double)j * (Math.PI * 2) / 8.0;
                    double q = 0.42 * r;
                    double p = q + (big ? 0.7 : 0.44) * g;
                    Figure.sword(q * Math.cos(u), q * Math.sin(u), 0.0, p * Math.cos(u), p * Math.sin(u), big ? -0.1 : -0.04, big ? 0.046 : 0.034, g, a, Figure.glint(j, 8));
                }
                break;
            }
            case 4: {
                double beat = 0.5 + 0.5 * sway;
                for (int s = -1; s <= 1; s += 2) {
                    double l;
                    double u;
                    double q;
                    int j;
                    for (j = 6; j >= 0; --j) {
                        q = (double)j / 6.0;
                        u = 1.1 - (1.62 - 0.16 * beat) * q + 0.1 * beat;
                        l = (1.12 - 0.2 * q + 0.05 * Math.sin(Math.PI * q)) * (0.45 + 0.55 * g);
                        double x0 = (double)s * (0.15 + 0.12 * q);
                        double y0 = 0.12 - 0.2 * q;
                        double x1 = (double)s * l * Math.cos(u);
                        double y1 = l * Math.sin(u) - 0.06;
                        double mx = x0 + (x1 - x0) * 0.5 - (double)s * 0.02;
                        double my = y0 + (y1 - y0) * 0.5 + 0.17 - 0.1 * q;
                        Figure.feather(x0, y0, -0.01 * (double)j, mx, my, x1, y1, -0.2 - 0.05 * q, 0.07 - 0.022 * q, g, a, Figure.glint(j, 7));
                    }
                    for (j = 0; j < 4; ++j) {
                        q = (double)j / 3.0;
                        u = 1.0 - 1.35 * q;
                        l = 0.56 * (0.45 + 0.55 * g);
                        Figure.feather((double)s * 0.13, 0.1 - 0.14 * q, 0.03, (double)s * (0.13 + l * 0.4 * Math.cos(u)), 0.16 - 0.14 * q + l * 0.5 * Math.sin(u), (double)s * l * Math.cos(u) * 1.1, l * Math.sin(u), -0.05, 0.044, g, a, Figure.glint(j, 4));
                    }
                }
                break;
            }
            case 5: {
                for (int j = 0; j < 6; ++j) {
                    double u = 1.5707963267948966 + (double)j * (Math.PI * 2) / 6.0 + 0.35 * w;
                    double q = 0.4 * r;
                    double p = q + 0.68 * g;
                    Figure.almond(q * Math.cos(u), q * Math.sin(u), p * Math.cos(u), p * Math.sin(u), -0.02, 0.155, 0.026, 0.86, 1.0, a, Figure.glint(j, 6));
                    Figure.jewel((p + 0.03) * Math.cos(u), (p + 0.03) * Math.sin(u), 0.0, Math.cos(u), Math.sin(u), 0.055 * g, 0.02 * g, a);
                }
                break;
            }
            default: {
                double q = 0.93 * r;
                Figure.hoop(q, 0.0045, a * 0.9, 0.35);
                for (int j = 0; j < 12; ++j) {
                    double u = (double)j * (Math.PI * 2) / 12.0;
                    boolean big = j % 3 == 0;
                    Figure.jewel(q * Math.cos(u), q * Math.sin(u), 0.004, Math.cos(u), Math.sin(u), (big ? 0.105 : 0.052) * g, (big ? 0.034 : 0.018) * g, a);
                    if (fine <= 0 || ghost) continue;
                    for (int i = 1; i < 5; ++i) {
                        Figure.notch(u + (double)i * (Math.PI * 2) / 60.0, q * 0.965, q * 1.0, 0.0022, 0.0022, Figure.tone.metal, a * 0.8);
                    }
                }
                Figure.hand(0.42 + 6.0 * w, -0.18 * r, 1.04 * r, 0.034, a);
                Figure.hand(2.82 + w, -0.14 * r, 0.74 * r, 0.044, a);
                Figure.hand(4.52 - 3.0 * w, -0.24 * r, 0.9 * r, 0.014, a);
            }
        }
    }

    private static void crown(int k, double g, double a, double w) {
        Figure.plane(0.0, 0.0);
        double r = 0.72 + 0.28 * g;
        switch (k) {
            case 1: {
                Figure.sickles(4, 1.0 * r, 1.24 * r, 1.45, 0.052, 1.2 * w + 0.3, 0.0, g, a);
                break;
            }
            case 2: {
                Figure.sickles(8, 1.3 * r, 1.0 * r, 1.25, 0.03, 1.4 * w, 0.6, g, a);
                break;
            }
            case 3: {
                for (int j = 0; j < 12; ++j) {
                    double u = 1.5707963267948966 + ((double)j + 0.5) * (Math.PI * 2) / 12.0;
                    double q = (1.62 - 0.3 * g) * r;
                    double p = q - (j % 2 == 0 ? 0.4 : 0.3);
                    Figure.sword(q * Math.cos(u), q * Math.sin(u), -0.03, p * Math.cos(u), p * Math.sin(u), 0.0, 0.028, 1.0, a, Figure.glint(j, 12));
                }
                Figure.hoop(1.12 * r, 0.004, a * 0.8, 0.3);
                break;
            }
            case 4: {
                for (int s = -1; s <= 1; s += 2) {
                    for (int i = 0; i < 3; ++i) {
                        double u = i == 0 ? 1.18 : (i == 1 ? 0.3 : -0.62);
                        for (int j = 0; j < 3; ++j) {
                            double q = u + 0.17 * (double)(1 - j) + 0.05 * sway;
                            double l = 1.34 - 0.13 * (double)j;
                            double o = 0.86;
                            Figure.feather((double)s * o * r * Math.cos(q - 0.1), o * r * Math.sin(q - 0.1), -0.04, (double)s * 1.1 * r * Math.cos(q - 0.02), 1.1 * r * Math.sin(q - 0.02), (double)s * l * r * Math.cos(q + 0.13), l * r * Math.sin(q + 0.13), -0.14, 0.036, g, a, Figure.glint(i, 3));
                        }
                    }
                }
                break;
            }
            case 5: {
                Figure.hoop(1.09 * r, 0.0125, a, 0.5);
                Figure.hoop(1.22 * r, 0.006, a, 0.35);
                for (int j = 0; j < 8; ++j) {
                    double u = (double)j * (Math.PI * 2) / 8.0 + 0.4 * w;
                    Figure.jewel(1.155 * r * Math.cos(u), 1.155 * r * Math.sin(u), 0.006, Math.cos(u), Math.sin(u), (j % 2 == 0 ? 0.165 : 0.095) * g, (j % 2 == 0 ? 0.048 : 0.034) * g, a);
                    Figure.bow(1.155 * r, u + 0.12, 0.5453981633974483, 0.0055, a * 0.8, 0.0);
                }
                break;
            }
            default: {
                Figure.hoop(1.06 * r, 0.006, a, 0.3);
                Figure.hoop(1.22 * r, 0.01, a, 0.45);
                for (int j = 0; j < 60; ++j) {
                    double u = (double)j * (Math.PI * 2) / 60.0;
                    if (j % 5 != 0) {
                        Figure.notch(u, 1.075 * r, 1.12 * r, 0.0028, 0.0028, Figure.tone.metal, a * 0.9);
                        continue;
                    }
                    Figure.jewel(1.14 * r * Math.cos(u), 1.14 * r * Math.sin(u), 0.004, Math.cos(u), Math.sin(u), (j % 15 == 0 ? 0.125 : 0.07) * g, (j % 15 == 0 ? 0.038 : 0.02) * g, a);
                }
            }
        }
    }

    private static void part(int j, double g, double a, double w) {
        from = j;
        sides = 0;
        count = 0;
        switch (j) {
            case 0: {
                Figure.core(c[0], g, a);
                break;
            }
            case 1: {
                Figure.orbit(c[1], g, a, w);
                break;
            }
            case 2: {
                Figure.limbs(c[2], g, a, w);
                break;
            }
            default: {
                Figure.crown(c[3], g, a, w);
            }
        }
    }

    static double span(int[] c) {
        return c[c.length - 1] == 6 ? (c.length == 3 ? 4.1 : 3.5) : (c.length == 3 ? 4.0 : 4.3);
    }

    static boolean yields(Astral.Trace s) {
        if (s.body == null) {
            return false;
        }
        for (Astral.Trace o : Astral.objects.values()) {
            if (o == s || o.g.kind() != 31 || o.gone || o.g.id() >= s.g.id() || o.body == null || !(o.body.home.distanceTo(s.body.home) < 3.5)) continue;
            return true;
        }
        return false;
    }

    static void draw(Astral.Trace s, boolean yields) {
        int j;
        boolean far;
        int j2;
        Body b = s.body;
        MageNet.Glyph g = s.g;
        if (b == null || b.c.length < 3) {
            return;
        }
        double t = (double)Astral.now * 2.0E-8;
        double dt = Math.max(0.0, Math.min(4.0, t - b.seen));
        b.seen = t;
        c = b.c;
        tone = b.tone;
        int n = c.length;
        int last = c[n - 1];
        boolean rides = (g.flags() & 1) != 0;
        boolean held = (g.flags() & 2) != 0;
        Vec3 goal = s.prior.lerp(g.p(), Astral.clamp1((double)(Astral.now - s.received) * 2.0E-8));
        double soft = 1.0 - Math.exp(-0.62 * dt);
        Vec3 vec3 = b.home = rides ? goal : b.home.lerp(goal, soft);
        double want = rides ? Math.max(0.17, Math.min(0.6, b.home.distanceTo(b.hand) / 15.0)) : (held && b.reached < n ? 0.2 : 1.0);
        b.open += (want - b.open) * soft;
        double distance = b.home.distanceTo(Astral.eye);
        if (distance > 100.0) {
            return;
        }
        double k = 1.0;
        double point = Figure.drawn(b, t);
        double v = t - b.burst;
        if (b.reached == n && v < 0.0) {
            point = 1.0 + v / 3.0;
        }
        k = b.reached < n || v < 0.0 ? 1.0 - 0.9 * point * point : (v < 2.6 ? 0.1 + 1.1 * (1.0 - Math.pow(1.0 - v / 2.6, 2.2)) : 1.0 + 0.2 * Math.exp(-0.42 * (v - 2.6)) * Math.cos(0.62 * (v - 2.6)));
        for (int j3 = 1; j3 < Math.min(b.reached, n - 1); ++j3) {
            double u = t - b.lit[j3];
            if (!(u < 8.0)) continue;
            k *= 1.0 - 0.15 * Math.sin(Math.PI * Astral.clamp1(u / 2.4)) + 0.08 * Math.sin(Math.PI * Astral.clamp1((u - 2.4) / 4.5));
        }
        double off = s.gone ? (double)(Astral.now - s.retired) * 2.0E-8 : 0.0;
        double a = Astral.ease((t - b.born + 0.4) / 2.4);
        if (off > 0.0) {
            k *= 1.0 - 0.96 * Astral.ease(off / 6.5);
            a *= 1.0 - Astral.ease((off - 5.0) / 3.0);
            point = Math.max(point, Astral.ease(off / 6.5) * 0.6);
        }
        if (b.reached == n) {
            a *= 1.0 - 0.4 * Astral.ease((v - 26.0) / 18.0);
        }
        if (yields) {
            a *= 0.3;
        }
        if (!held && !rides) {
            a *= Astral.ease((distance - 0.5) / 1.1);
        }
        if (a < 0.012) {
            return;
        }
        boolean deep = false;
        for (int j4 = 0; j4 < b.reached; ++j4) {
            deep |= c[j4] == 2;
        }
        double full = Figure.span(c) * ((g.flags() & 4) != 0 ? 1.16 : 1.0);
        double least = last == 6 && b.reached == n ? full : (deep ? 3.0 : (held ? 1.0 : 2.1));
        size = Math.max(Math.min(least, 0.85 * distance), Math.min(full, 0.42 * distance)) * b.open * k;
        if (b.sounded == null || b.sounded.distanceToSqr(b.home) > 0.04) {
            b.sounded = b.home;
            b.depth = Minecraft.getInstance().level == null ? 9.0 : Astral.open(b.home, Astral.UP.reverse(), 9.0);
        }
        boolean bound = deep;
        for (j2 = 0; j2 < b.reached; ++j2) {
            bound |= c[j2] == 5 || c[j2] == 6;
        }
        b.lift = b.lift + ((bound || rides || held ? 0.0 : Math.max(0.0, Math.min(1.0, 0.42 * full - b.depth))) - b.lift) * soft;
        heart = b.home.add(0.0, b.lift, 0.0);
        floor = b.home.y - b.depth;
        if (b.room == null || b.room.distanceToSqr(heart) > 0.04) {
            b.room = heart;
            b.low = new Vec3(-Astral.open(heart, Astral.X.reverse(), 6.0), -Astral.open(heart, Astral.UP.reverse(), 6.0), -Astral.open(heart, Astral.Z.reverse(), 6.0));
            b.high = new Vec3(Astral.open(heart, Astral.X, 6.0), Astral.open(heart, Astral.UP, 6.0), Astral.open(heart, Astral.Z, 6.0));
        }
        if (t - b.probed > 0.5) {
            int n2 = j2 = b.probe == 0 ? 13 : 4;
            while (j2 > 0) {
                double top;
                if ((top = Astral.bare(heart, b.low, b.high, 1.1 * size, b.probe++)) != -1.0E9) {
                    if (top > Figure.heart.y - 0.1) {
                        b.shut = t;
                    } else if (top > b.step || t - b.stepped > 10.0) {
                        b.step = top;
                        b.stepped = t;
                    }
                }
                --j2;
            }
            b.probed = t;
            Astral.nearby(heart, t);
        }
        Vec3 low = t - b.stepped < 12.0 ? new Vec3(b.low.x, Math.max(b.low.y, b.step + 0.1 - Figure.heart.y), b.low.z) : b.low;
        Astral.shine(heart, low, b.high, 1.15 * size, 0.55 * a * Astral.ease((t - b.shut - 8.0) / 4.0));
        Vec3 foot = Astral.unit(b.z.multiply(1.0, 0.0, 1.0), Astral.Z);
        footX = foot.x;
        footZ = foot.z;
        double roll = 0.9 * point * point;
        turnCos = Math.cos(roll);
        turnSin = Math.sin(roll);
        ex = b.x;
        ey = b.y;
        ez = b.z;
        boolean bl = far = distance > 34.0 || Astral.complexity > 150 || Astral.mesh.remaining() < 630000;
        fine = far ? 0 : (distance > 22.0 || Astral.mesh.remaining() < 1050000 ? 1 : 2);
        Astral.shy = 3.2;
        double turning = 0.0;
        boolean clock = false;
        for (int j5 = 0; j5 < n; ++j5) {
            turning += SPIN[c[j5]] / (double)n;
            clock |= c[j5] == 6 && j5 < b.reached;
        }
        pace = t - b.born;
        if (clock) {
            pace = 5.0 * Lineage.tick(pace / 5.0);
        }
        sway = Math.sin(pace * 0.23);
        double w = turning * pace;
        int cuts = 0;
        for (int j6 = 0; j6 < n; ++j6) {
            boolean end;
            boolean bl2 = end = j6 == n - 1;
            double d = j6 < b.reached ? Astral.ease((t - (end ? b.burst + 1.2 : b.lit[j6] + 1.5)) / (end ? 3.6 : 5.0)) : (Figure.act[j6] = 0.0);
            if (c[j6] != 1 || j6 <= 0) continue;
            double u = LEAN[Math.min(cuts++, 2)];
            Figure.cutX[j6] = Math.cos(u);
            Figure.cutY[j6] = Math.sin(u);
        }
        if (off > 0.0 && last == 1) {
            int n3 = n - 1;
            act[n3] = act[n3] * (1.0 + 2.4 * Astral.ease(off / 7.0));
        }
        hole = false;
        for (int i = 0; i < Astral.massCount; ++i) {
            hole |= heart.distanceTo(Astral.eye.add((double)Astral.masses[i * 4], (double)Astral.masses[i * 4 + 1], (double)Astral.masses[i * 4 + 2])) < 0.8;
        }
        mouth = 0.0;
        for (Astral.Trace o : Astral.objects.values()) {
            if (o.g.kind() != 5 || o.gone || o.g.whole() != g.whole() || !(o.g.p().distanceTo(heart) < 0.8)) continue;
            mouth = 1.12 * (double)o.g.size() / Math.max(0.3, size);
        }
        strong = (g.flags() & 4) != 0;
        Figure.dressed(b, t, a, point, v);
        for (j = 0; j < b.reached; ++j) {
            if (c[j] != 5) continue;
            Figure.tunnel(g, t, a);
            break;
        }
        copyAt = -1;
        for (j = n - 1; j >= 0; --j) {
            double age;
            boolean lit;
            boolean bl3 = lit = j < b.reached && (j < n - 1 || v > 0.0);
            double d = j < b.reached ? t - (j == n - 1 ? b.burst : b.lit[j]) : (age = 0.0);
            if (lit) {
                Figure.echoes(b, j, a, w);
                ghost = false;
                double grown = Astral.clamp1(age / (j == n - 1 ? 3.4 : 5.2));
                double rise = 1.0 - Math.pow(1.0 - grown, 3.0);
                Vec3 was = heart;
                if (j == 0 && mouth <= 0.0) {
                    heart = heart.add(Astral.unit(Astral.eye.subtract(heart), Astral.Z).scale(Math.min(1.5, 0.22 * distance) * Math.min(1.0, b.open * 1.4)));
                }
                Figure.part(j, rise, a * Astral.ease(age / 1.6), w);
                heart = was;
                if (c[j] != 1 || j <= 0 || !(act[j] > 0.01)) continue;
                Figure.seam(j, a, age);
                continue;
            }
            if (!(point < 0.9)) continue;
            ghost = true;
            Figure.part(j, 1.0, a * 0.44 * (1.0 - point), w);
            ghost = false;
        }
        copyAt = -1;
        Astral.shy = 1.6;
    }

    private static void echoes(Body b, int j, double a, double w) {
        int copies;
        int k = c[j];
        if (j == 0 || k < 4 || fine < 1 || act[j] < 0.02) {
            return;
        }
        ghost = true;
        copyAt = j;
        for (int e = copies = k == 5 ? 1 : 2; e > 0; --e) {
            int i;
            double turn = k == 5 ? Math.PI - w * 2.0 : (k == 6 ? -0.105 * (double)e : 0.0);
            double m = act[j];
            copyCos = Math.cos(turn);
            copySin = Math.sin(turn);
            double d = k == 5 ? 0.46 : (copyScale = k == 4 ? 1.0 + 0.13 * (double)e * m : 1.0);
            copyDepth = k == 4 ? -0.16 * (double)e * m : (k == 5 ? 0.05 : -0.02 * (double)e);
            int n = i = k == 5 ? 0 : 1;
            while (i < j) {
                Figure.part(i, 1.0, a * m * (k == 5 ? 0.75 : 0.52 / (double)e), w);
                ++i;
            }
        }
        copyAt = -1;
        ghost = false;
    }

    private static void seam(int j, double a, double age) {
        from = j;
        sides = 0;
        count = 0;
        Figure.plane(0.0, 0.0);
        double l = 1.42 * (1.0 - Math.pow(1.0 - Astral.clamp1(age / 2.6), 2.0));
        double thin = 0.01 + 0.03 * Math.exp(-0.35 * age);
        for (int i = 0; i <= 20; ++i) {
            double v = -1.0 + (double)i / 10.0;
            double m = 1.0 - v * v;
            Figure.rib(v * l * cutX[j] - 0.1 * m * cutY[j] * l, v * l * cutY[j] + 0.1 * m * cutX[j] * l, 0.03, -cutY[j], cutX[j], 0.0, thin * Math.pow(m, 0.8) + 4.0E-4);
        }
        int m = count;
        count = 0;
        Figure.stroke(mid, m, 8.0E-4 * size, 0.55, a, Figure.tone.rim, 1.6, 0.034 * size, fine > 0 ? 0.42 : 0.0, false);
    }

    private static void dressed(Body b, double t, double a, double point, double v) {
        Vec3 p = heart;
        Vec3 front = p.add(Astral.unit(Astral.eye.subtract(p), Astral.Z).scale(Math.min(1.6, 0.2 * p.distanceTo(Astral.eye))));
        double whole = Math.max(size, Figure.span(c) * b.open * 0.62);
        int light = Figure.tone.rim[2];
        int hue = Figure.tone.hue[3];
        Figure.halo(p, whole * (0.62 + 0.5 * point), hue, a * (0.26 + 0.34 * point));
        if (point > 0.03) {
            Astral.star(front, whole * (0.16 + 0.4 * point), light, a * point);
            for (int j = 0; j < (fine > 0 ? 26 : 10); ++j) {
                double u = (Astral.hash(j + 3) + point * 1.15) % 1.0;
                double r = whole * 1.55 * Math.pow(1.0 - u, 1.3);
                double turn = (double)j * 2.39996 + 1.5 * u;
                Vec3 q = p.add(Astral.polar(ex, ey, turn, r));
                Vec3 o = p.add(Astral.polar(ex, ey, turn - 0.16, r + whole * 0.34 * Math.sin(Math.PI * u)));
                Astral.taper(q, o, 0.013 * whole * 0.25, 0.0, j % 3 == 0 ? Figure.tone.metal : Figure.tone.hue[12], a * point * Math.sin(Math.PI * Math.min(1.0, u * 1.1)), 1.8);
            }
        }
        if (b.reached == c.length && v >= 0.0 && v < 10.0) {
            double far;
            double turn;
            int j;
            double u = v / 10.0;
            double o = 1.0 - Math.pow(1.0 - u, 3.0);
            double f = Math.pow(1.0 - u, 1.7) * a;
            double r = Figure.span(c) * (strong ? 1.25 : 1.0) * Math.max(0.5, Math.min(1.0, 0.1 * p.distanceTo(Astral.eye)));
            Figure.dress(Figure.sum(c), 0.9);
            Astral.lens(p, r * 1.55, 7, f, o, 1.0, Astral.UP, v);
            Astral.wash(0, 0.0);
            Astral.star(front, r * 0.85 * (1.0 - u) * (1.0 - u) + 0.05, light, f);
            Figure.halo(p, r * 1.2, light, f * 0.55 * Math.pow(1.0 - u, 2.0));
            for (j = 0; j < (fine > 0 ? 30 : 12); ++j) {
                turn = (double)j * 2.39996 + 0.3 * Astral.hash(j);
                far = r * (0.25 + 1.45 * o) * (0.65 + 0.5 * Astral.hash(j + 40));
                Vec3 way = Astral.polar(ex, ey, turn, 1.0).add(ez.scale((Astral.hash(j + 9) - 0.5) * 0.8));
                Astral.taper(p.add(way.scale(far)), p.add(way.scale(far - r * 0.55 * (1.0 - o) - 0.05)), 0.016 * r * (1.0 - u) * 0.5, 0.0, j % 3 == 0 ? Figure.tone.metal : Figure.tone.rim[13], f, 1.9);
            }
            Astral.arc(p, ex, ey, r * 1.42 * o, 0.0, Math.PI * 2, 0.02 * (1.0 - u) + 0.003, Figure.tone.rim[14], f, 72);
            Astral.arc(p, ex, ey, r * 1.18 * o, 0.0, Math.PI * 2, 0.01 * (1.0 - u) + 0.002, Figure.tone.metal, f * 0.8, 64);
            if (strong) {
                for (j = 0; j < 12; ++j) {
                    turn = (double)j * (Math.PI * 2) / 12.0 + 0.26;
                    far = r * (0.4 + 1.25 * o);
                    Vec3 q = p.add(Astral.polar(ex, ey, turn, far));
                    Astral.kite(q, Astral.polar(ex, ey, turn, r * 0.2 * (1.0 - u)), Astral.polar(ex, ey, turn + 1.5707963267948966, r * 0.045 * (1.0 - u)), 12281633, 0xFFFFD6, f);
                }
            }
        }
    }

    static int[] frame(int whole) {
        int[] nArray;
        int place;
        int[] f = frames[whole];
        if (f != null) {
            return f;
        }
        int[] all = Lineage.chain(whole);
        int[] o = Arrays.stream(all).filter(k -> k != 5).toArray();
        int n = o.length;
        for (place = 0; place < all.length - 1 && all[place] != 5; ++place) {
        }
        if (n == 0) {
            int[] nArray2 = new int[4];
            nArray2[0] = 5;
            nArray2[1] = 5;
            nArray2[2] = 5;
            nArray = nArray2;
            nArray2[3] = place;
        } else {
            int[] nArray3 = new int[4];
            nArray3[0] = o[n - 1];
            nArray3[1] = o[Math.max(0, n - 2)];
            nArray3[2] = o[0];
            nArray = nArray3;
            nArray3[3] = place;
        }
        Figure.frames[whole] = nArray;
        return nArray;
    }

    static boolean apart(int whole, Vec3 p) {
        for (Astral.Trace o : Astral.objects.values()) {
            if (o.body == null || o.gone || o.g.whole() != whole || !(o.body.home.distanceTo(p) < 1.6)) continue;
            return false;
        }
        return true;
    }

    private static double bell(double x) {
        return Math.exp(-x * x);
    }

    private static double rim(int k, double a, double age) {
        double v = Math.abs(Math.IEEEremainder(a - 1.5707963267948966, Math.PI * 2));
        switch (k) {
            case 1: {
                double s = Math.abs(Math.sin(a - 1.12));
                return 0.92 * (Math.sqrt(0.390625 * s * s + 2.25) - 0.625 * s);
            }
            case 2: {
                double s = (a + 0.012 * age) * 5.0 / (Math.PI * 2);
                return 0.96 + 0.25 * Math.pow(1.0 - (s - Math.floor(s)), 2.2);
            }
            case 3: {
                return 1.31 / (Math.abs(Math.cos(a)) + Math.abs(Math.sin(a)));
            }
            case 4: {
                return 0.94 + 0.44 * Figure.bell((v - 0.8) / 0.22) + 0.22 * Figure.bell((v - 1.48) / 0.16) + 0.24 * Figure.bell((Math.PI - v) / 0.24);
            }
            case 5: {
                return 0.92 + 0.22 * Math.pow(Math.abs(Math.cos(3.0 * (a - 1.5707963267948966))), 0.6);
            }
        }
        return 0.96 + 0.1 * (1.0 - Astral.ease((Math.abs(Math.IEEEremainder(a, 0.5235987755982988)) - 0.095) / 0.045));
    }

    static void mouth(int whole, Vec3 p, Vec3 right, Vec3 way, double r, double a, double open, double age, double share) {
        int[] f = Figure.frame(whole);
        double distance = p.distanceTo(Astral.eye);
        if ((a *= share * (0.52 + 0.48 * Astral.clamp1((distance - 2.5) / 5.0))) < 0.02) {
            return;
        }
        c = LONE;
        tone = Figure.tone(whole);
        count = 0;
        sides = 0;
        from = 0;
        copyAt = -1;
        size = r;
        heart = p;
        ex = right;
        ey = Astral.UP;
        ez = way.dot(Astral.eye.subtract(p)) < 0.0 ? way.scale(-1.0) : way;
        turnCos = 1.0;
        turnSin = 0.0;
        floor = -1.0E9;
        fine = distance > 34.0 || Astral.complexity > 150 || Astral.mesh.remaining() < 630000 ? 0 : (distance > 22.0 || Astral.mesh.remaining() < 1050000 ? 1 : 2);
        pace = age;
        sway = Math.sin(age * 0.23);
        framed = share;
        brim = f[0];
        Figure.plane(0.0, 0.0);
        exact = true;
        Figure.lip(1.0, 0.0085, a, 0.42);
        for (int j = 0; j < f[3]; ++j) {
            Figure.lip(1.065 + 0.038 * (double)j, 0.0028, a * 0.8, 0.0);
        }
        exact = false;
        size = r * 1.02;
        Figure.crown(f[1], open * share, a, 0.03 * age);
        brim = 0;
    }

    private static void lip(double scale, double w, double a, double glow) {
        int J = fine > 0 ? 44 : 20;
        for (int q = 0; q < 4; ++q) {
            for (int j = 0; j <= J; ++j) {
                double u = ((double)q + (double)j / (double)J) * (Math.PI * 2) / 4.0;
                Figure.dot(scale * Math.cos(u), scale * Math.sin(u), 0.0);
            }
            Figure.wire(w, a, glow, false);
        }
    }

    private static void tunnel(MageNet.Glyph g, double t, double a) {
        for (Astral.Trace o : Astral.objects.values()) {
            int j;
            MageNet.Glyph in = o.g;
            Astral.Trace out = in.kind() == 5 && in.id() > 0 && in.whole() == g.whole() && !o.gone ? Astral.objects.get(-in.id()) : null;
            if (out == null || out.gone) continue;
            Vec3 p = in.p();
            Vec3 q = out.g.p();
            double r0 = (double)in.size() * 0.98;
            double r1 = (double)out.g.size() * 0.98;
            if (p.distanceTo(heart) < 1.6) {
                p = heart;
                r0 = 0.5 * size;
            } else if (q.distanceTo(heart) < 1.6) {
                q = heart;
                r1 = 0.5 * size;
            }
            Vec3 way = q.subtract(p);
            Vec3 mid = p.add(way.scale(0.5));
            double l = way.length();
            if (l < 2.0 || l > 60.0) continue;
            Vec3 d = way.scale(1.0 / l);
            Vec3 x = Astral.unit(d.cross(Astral.UP), Astral.X);
            Vec3 y = x.cross(d);
            double aside = Astral.ease((1.0 - Math.abs(Astral.unit(mid.subtract(Astral.eye), Astral.Z).dot(d)) - 0.012) / 0.1);
            double f = a * aside * Astral.ease(((double)in.age() + (double)(Astral.now - o.received) * 2.0E-8) / 7.0);
            if (f < 0.02) continue;
            double thin = Math.max(0.011, 0.0011 * mid.distanceTo(Astral.eye));
            int n = fine > 0 ? 12 : 6;
            int m = fine > 0 ? 26 : 14;
            for (j = 0; j < n; ++j) {
                double start = (double)j * (Math.PI * 2) / (double)n + 0.035 * t;
                for (int i = 0; i <= m; ++i) {
                    double u = (double)i / (double)m;
                    double waist = Math.pow(Math.sin(Math.PI * u), 1.3);
                    double r = (r0 + (r1 - r0) * u) * (1.0 - 0.62 * waist);
                    double run = Math.pow(0.5 + 0.5 * Math.sin(Math.PI * 2 * (1.4 * u - 0.055 * t + Astral.hash(j + 11))), 3.0);
                    Astral.link(p.add(way.scale(u)).add(Astral.polar(x, y, start + 2.6 * u, r)), thin * (0.55 + 0.9 * run), f * (0.34 + 0.62 * run) * Math.min(1.0, 8.0 * Math.min(u, 1.0 - u) + 0.25));
                }
                Astral.weave(j % 3 == 0 ? Figure.tone.metal : Figure.tone.rim[6], 1.6, Figure.tone.hue[8], 5.0 * thin, 0.3);
            }
            for (j = 0; j < 3; ++j) {
                double u = (0.028 * t + (double)j / 3.0) % 1.0;
                double r = (r0 + (r1 - r0) * u) * (1.0 - 0.62 * Math.pow(Math.sin(Math.PI * u), 1.3));
                Astral.arc(p.add(way.scale(u)), x, y, r, 0.0, Math.PI * 2, thin * 0.8, Figure.tone.rim[8], f * 0.8 * Math.sin(Math.PI * u), 40);
            }
        }
    }

    static int sum(int[] c) {
        int k = 0;
        for (int q : c) {
            k = 6 * k + q;
        }
        return k;
    }

    private static void halo(Vec3 p, double r, int color, double a) {
        if (a < 0.01 || Astral.mesh.remaining() < 1400) {
            return;
        }
        Vec3 x = Astral.right(p);
        Vec3 y = Astral.rise(p, x);
        for (int j = 0; j < 24; ++j) {
            double u = (double)j * (Math.PI * 2) / 24.0;
            double v = (double)(j + 1) * (Math.PI * 2) / 24.0;
            Vec3 m = p.add(Astral.polar(x, y, u, r * 0.42));
            Vec3 o = p.add(Astral.polar(x, y, v, r * 0.42));
            Astral.vertex(p, color, a, 1.1);
            Astral.vertex(m, color, a * 0.34, 1.1);
            Astral.vertex(o, color, a * 0.34, 1.1);
            Astral.patch(m, o, p.add(Astral.polar(x, y, v, r)), p.add(Astral.polar(x, y, u, r)), color, a * 0.34, a * 0.34, 0.0, 0.0, 1.1);
        }
    }

    static {
        act = new double[4];
        cutX = new double[4];
        cutY = new double[4];
        mid = new Vec3[64];
        left = new Vec3[64];
        right = new Vec3[64];
        ridge = new Vec3[64];
        radius = new double[64];
        girth = new double[64];
        piece = new int[64];
        CUT = new double[]{0.0, 0.03, 0.05, 0.17, 0.185, 0.215, 0.23, 0.36, 0.5, 0.64, 0.77, 0.88, 0.96, 1.0};
        BULK = new double[]{0.2, 0.7, 0.3, 0.28, 2.9, 2.9, 1.0, 1.04, 1.0, 0.95, 0.88, 0.76, 0.44, 0.0};
        rimA = new Vec3[64];
        rimB = new Vec3[64];
        split = new int[64];
        SPIN = new double[]{0.0, 0.06, 0.042, 0.02, 0.03, 0.024, 0.036};
        LEAN = new double[]{0.44, -0.98, 1.3};
        frames = new int[1555][];
        LONE = new int[]{5};
    }

    static final class Tone {
        final int[] deep = new int[17];
        final int[] body = new int[17];
        final int[] hue = new int[17];
        final int[] rim = new int[17];
        int main;
        int light;
        int metal;

        Tone() {
        }
    }

    static final class Body {
        final int[] c;
        final Tone tone;
        final double[] lit = new double[]{-1.0E9, -1.0E9, -1.0E9, -1.0E9};
        final Vec3 hand;
        final Vec3 x;
        final Vec3 y;
        final Vec3 z;
        int reached;
        double burst = -1.0E9;
        double seen;
        double born;
        double open;
        Vec3 home;
        Vec3 sounded;
        Vec3 room;
        Vec3 low;
        Vec3 high;
        double probed = -1.0E9;
        double shut = -1.0E9;
        double step;
        double stepped = -1.0E9;
        int probe;
        double depth = 9.0;
        double lift;

        Body(MageNet.Glyph g, double t) {
            this.c = Lineage.chain(g.whole());
            this.tone = Figure.tone(g.whole());
            Vec3 dir = Astral.unit(g.dir(), Astral.Z);
            Vec3 flat = Astral.unit(dir.multiply(1.0, 0.0, 1.0), Astral.Z);
            this.hand = g.p().subtract(dir.scale((double)g.size()));
            this.z = Astral.unit(flat.scale(-1.0).add(0.0, Math.max(-0.35, Math.min(0.35, -0.5 * dir.y)), 0.0), Astral.Z);
            this.x = Astral.unit(Astral.UP.cross(this.z), Astral.X);
            this.y = this.z.cross(this.x);
            boolean late = g.age() > 8;
            double way = Math.max(0.01, (double)g.size());
            double near = Math.min(2.4, way);
            this.home = late ? g.p() : this.hand.add(dir.scale(near));
            this.open = late ? 1.0 : Math.max(0.17, Math.min(1.0, near / Math.max(way, 8.0)));
            this.seen = t;
            this.born = t - (double)g.age();
        }
    }
}

