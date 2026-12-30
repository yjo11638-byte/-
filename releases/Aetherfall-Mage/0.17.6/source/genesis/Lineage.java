/*
 * Decompiled with CFR 0.152.
 */
package genesis;

import genesis.Astral;
import genesis.Regalia;
import net.minecraft.world.phys.Vec3;

final class Lineage {
    static final int[] HUE = new int[]{0xFFFFFF, 10479359, 10185983, 16760906, 3515647, 16748508, 5632203};
    static final int[] RIM = new int[]{0xFFFFFF, 15334399, 14996479, 0xFFFFD6, 13495039, 16770038, 14876661};
    static final int[] BODY = new int[]{0x444444, 2781078, 3940220, 9657129, 1200271, 8203110, 1536095};
    static final int[] DEEP = new int[]{0, 266271, 722201, 1904648, 199712, 1771286, 202515};
    private static final int[][] chains = new int[1555][];
    static final int[] COUNT = new int[]{0, 5, 5, 8, 9, 8, 12};
    static final int STRIPS = 12;
    static final int JOINTS = 13;
    private static final double[] CUT = new double[]{0.0, 0.03, 0.05, 0.17, 0.185, 0.215, 0.23, 0.36, 0.5, 0.64, 0.77, 0.88, 0.96, 1.0};
    private static final double[] BULK = new double[]{0.2, 0.6, 0.3, 0.26, 2.5, 2.5, 0.95, 1.0, 0.97, 0.92, 0.86, 0.74, 0.42, 0.0};
    private static final Vec3[] spine = new Vec3[14];
    private static final Vec3[] wide = new Vec3[14];
    private static final double[] half = new double[14];
    private static final Vec3[] wake = new Vec3[14];
    private static Vec3 at;
    private static Vec3 across;
    private static double girth;

    private Lineage() {
    }

    static int[] chain(int line) {
        int[] c;
        if (line < 0 || line >= chains.length) {
            line = 0;
        }
        if ((c = chains[line]) == null) {
            int n = 0;
            int k = line;
            while (k > 0) {
                ++n;
                k = (k - 1) / 6;
            }
            c = new int[n];
            k = line;
            while (k > 0) {
                c[--n] = 1 + (k - 1) % 6;
                k = (k - 1) / 6;
            }
            Lineage.chains[line] = c;
        }
        return c;
    }

    static int parent(int[] c) {
        return c.length > 1 ? c[c.length - 2] : 0;
    }

    static boolean pure(int[] c) {
        for (int k : c) {
            if (k == c[0]) continue;
            return false;
        }
        return true;
    }

    static void mark(int k, Vec3 q, Vec3 out, Vec3 along, double h, double a) {
        if (a < 0.012) {
            return;
        }
        int hue = HUE[k];
        int rim = RIM[k];
        switch (k) {
            case 1: {
                Vec3 u = along.scale(1.25 * h).add(out.scale(0.52 * h));
                Vec3 v = out.scale(0.11 * h).subtract(along.scale(0.045 * h));
                Astral.tri(q.add(u), q.add(v), q.subtract(u), hue, a, 1.35);
                Astral.tri(q.add(u), q.subtract(v), q.subtract(u), BODY[k], a, 1.3);
                Astral.taper(q.subtract(u.scale(0.85)), q.add(u.scale(0.95)), 0.012 * h, 0.03 * h, rim, a, 2.0);
                break;
            }
            case 2: {
                int j;
                for (j = 0; j < 8; ++j) {
                    Astral.tri(q, q.add(Astral.polar(out, along, (double)j * (Math.PI * 2) / 8.0, 0.3 * h)), q.add(Astral.polar(out, along, (double)(j + 1) * (Math.PI * 2) / 8.0, 0.3 * h)), DEEP[k], a * 0.96, 1.0);
                }
                Astral.arc(q, out, along, 0.34 * h, 0.0, Math.PI * 2, 0.035 * h, rim, a, 14);
                for (j = 0; j <= 9; ++j) {
                    double v = (double)j / 9.0;
                    Astral.link(q.add(Astral.polar(out, along, 1.1 + 2.7 * v, h * (0.4 + 0.5 * v))), 0.07 * h * Math.sin(Math.PI * (0.12 + 0.88 * v)), a * (1.0 - 0.5 * v));
                }
                Astral.weave(hue, 1.6);
                break;
            }
            case 3: {
                Vec3 tip = q.add(out.scale(0.92 * h));
                Vec3 heel = q.subtract(out.scale(0.22 * h));
                Vec3 w = along.scale(0.12 * h);
                Astral.tri(tip, heel.add(w), heel, rim, a, 1.35);
                Astral.tri(tip, heel.subtract(w), heel, BODY[k], a, 1.5);
                Astral.ray(heel.add(along.scale(0.34 * h)), heel.subtract(along.scale(0.34 * h)), 0.035 * h, hue, a);
                Astral.taper(heel, q.subtract(out.scale(0.7 * h)), 0.04 * h, 0.02 * h, hue, a, 1.3);
                break;
            }
            case 4: {
                for (int j = 0; j < 2; ++j) {
                    Vec3 nose = q.add(along.scale((0.62 - 0.62 * (double)j) * h));
                    for (int s = -1; s <= 1; s += 2) {
                        Astral.taper(nose, nose.subtract(along.scale(0.6 * h)).add(out.scale(0.62 * (double)s * h)), 0.075 * h, 0.02 * h, j == 0 ? rim : hue, a, 1.7);
                    }
                }
                break;
            }
            case 5: {
                for (int s = -1; s <= 1; s += 2) {
                    Vec3 c = q.add(along.scale(0.33 * (double)s * h)).add(out.scale(0.12 * (double)s * h));
                    for (int j = 0; j <= 14; ++j) {
                        Astral.link(c.add(Astral.polar(out, along.scale(0.52), (double)j * (Math.PI * 2) / 14.0, 0.62 * h)), 0.04 * h, a);
                    }
                    Astral.weave(s < 0 ? hue : rim, 1.7);
                }
                break;
            }
            default: {
                Astral.taper(q.subtract(out.scale(0.62 * h)), q.add(out.scale(0.55 * h)), 0.05 * h, 0.085 * h, hue, a, 1.6);
                Astral.kite(q.add(out.scale(0.84 * h)), out.scale(0.2 * h), along.scale(0.12 * h), 15970896, rim, a);
                Astral.ray(q.subtract(out.scale(0.62 * h)).add(along.scale(0.42 * h)), q.subtract(out.scale(0.62 * h)).subtract(along.scale(0.42 * h)), 0.03 * h, hue, a);
            }
        }
    }

    static void band(int k, Vec3 c, Vec3 x, Vec3 y, double r, double h, double turn, double a, boolean fine) {
        int j;
        if (a < 0.012 || r < 0.02) {
            return;
        }
        int n = COUNT[k];
        int hue = HUE[k];
        double pen = r < 1.5 ? 1.0 : Math.min(1.0, 0.22 + Math.max(0.0, c.distanceTo(Astral.eye) - 1.0) / 9.0);
        double thin = Math.max(0.0035, 0.045 * h * pen);
        if (k == 6) {
            turn = Lineage.tick(turn * 12.0 / (Math.PI * 2)) * (Math.PI * 2) / 12.0;
        }
        if (k == 4) {
            turn *= 1.6;
        }
        switch (k) {
            case 1: {
                for (int j2 = 0; j2 < 3; ++j2) {
                    double from = turn + (double)j2 * (Math.PI * 2) / 3.0;
                    for (int i = 0; i <= 18; ++i) {
                        double v = (double)i / 18.0;
                        Astral.link(c.add(Astral.polar(x, y, from + v * 2.7, r + h * (1.1 * v - 0.55))), Math.min(0.055, 0.16 * h) * pen * Math.sin(Math.PI * v), a);
                    }
                    Astral.weave(hue, 1.75, hue, Math.min(0.12, 0.4 * h) * pen, 0.3);
                }
                return;
            }
            case 2: {
                for (j = 0; j < 5; ++j) {
                    double from = turn + (double)j * (Math.PI * 2) / 5.0;
                    for (int i = 0; i <= 14; ++i) {
                        double v = (double)i / 14.0;
                        Astral.link(c.add(Astral.polar(x, y, from - v * 1.35, r - h * 0.55 * v)), Math.min(0.05, 0.13 * h) * pen * Math.pow(1.0 - v, 0.7), a * (1.0 - 0.6 * v));
                    }
                    Astral.weave(hue, 1.7, hue, Math.min(0.1, 0.3 * h) * pen, 0.3);
                }
                break;
            }
            case 5: {
                Astral.arc(c, x, y, r, 0.0, Math.PI * 2, thin, hue, a * 0.55, fine ? 48 : 24);
                break;
            }
            case 6: {
                Astral.arc(c, x, y, r - 0.62 * h, 0.0, Math.PI * 2, thin, hue, a * 0.9, fine ? 48 : 24);
                if (!fine) break;
                for (j = 0; j < 48; ++j) {
                    if (j % 4 == 0) continue;
                    Vec3 d = Astral.polar(x, y, turn + (double)j * (Math.PI * 2) / 48.0, 1.0);
                    Astral.ray(c.add(d.scale(r - 0.62 * h)), c.add(d.scale(r - 0.28 * h)), 0.018 * h, 15970896, a * 0.8);
                }
                break;
            }
            default: {
                Astral.arc(c, x, y, r - 0.42 * h, 0.0, Math.PI * 2, thin, hue, a * 0.85, fine ? 48 : 24);
                if (k != 3 || !fine) break;
                Astral.arc(c, x, y, r - 0.72 * h, 0.0, Math.PI * 2, thin * 0.6, 15970896, a * 0.6, 48);
            }
        }
        for (j = 0; j < n; ++j) {
            double u = turn + (double)j * (Math.PI * 2) / (double)n;
            Vec3 out = Astral.polar(x, y, u, 1.0);
            Vec3 along = Astral.polar(x, y, u + 1.5707963267948966, 1.0);
            if (k == 6 && !fine && j % 3 != 0) continue;
            Lineage.mark(k, c.add(out.scale(r)), out, along, k == 6 && j % 3 != 0 ? h * 0.72 : h, a);
        }
    }

    static double tick(double v) {
        double f = Math.floor(v);
        double u = v - f;
        return f + Astral.ease(u / 0.34) + 0.12 * Math.sin(Math.PI * Astral.clamp1((u - 0.3) / 0.22));
    }

    static void seal(int[] c, Vec3 at, Vec3 dir, double t, double life) {
        double u;
        if (c.length < 2) {
            return;
        }
        Vec3 side = Astral.unit(dir.cross(Astral.UP), Astral.X);
        Vec3 up = Astral.unit(side.cross(dir), Astral.UP);
        double leave = Astral.ease((t - life * 0.62) / (life * 0.38));
        Vec3 p = at.add(dir.scale(2.45 + 0.5 * leave));
        for (int j = 0; j < c.length && !((u = Astral.clamp1((t - 1.6 * (double)j) / 3.2)) <= 0.0); ++j) {
            double grow = 1.0 - Math.pow(1.0 - u, 3.0);
            double a = Astral.ease(u * 1.6) * (1.0 - leave);
            double r = (0.44 + 0.185 * (double)j) * (0.62 + 0.38 * grow) * (1.0 + 0.22 * leave);
            double spin = (double)(j % 2 == 0 ? 1 : -1) * (0.9 * (1.0 - grow) + 0.035 * t);
            Lineage.band(c[j], p, side, up, r, 0.125, spin + 0.35 * (double)j, a * 0.92, true);
            if (!(u < 1.0)) continue;
            Astral.arc(p, side, up, r, 0.0, Math.PI * 2, 0.02 * (1.0 - u), RIM[c[j]], a * (1.0 - u), 40);
        }
    }

    static Stage stage(Vec3 c, Vec3 d, boolean fan) {
        Vec3 side = Astral.unit(d.cross(Astral.UP), Astral.X);
        Vec3 x = Astral.right(c);
        Vec3 f = Astral.unit(d.multiply(1.0, 0.0, 1.0), Astral.Z);
        return new Stage(c, d, side, Astral.unit(side.cross(d), Astral.UP), x, Astral.rise(c, x), Astral.unit(Astral.eye.subtract(c), Astral.Z), f, Astral.unit(f.cross(Astral.UP), Astral.X), fan);
    }

    private static void form(int k, int i, double v, Stage o, double m, double time, boolean twin) {
        double late = 1.0 - m;
        switch (k) {
            case 1: {
                int seg;
                boolean second = twin && i % 2 == 1;
                int n = seg = twin ? i / 2 : i % 6;
                int lip = twin ? (seg % 2 == 0 ? 1 : -1) : (i < 6 ? 1 : -1);
                double tilt = second ? -0.98 : 0.44;
                double l = twin ? 3.2 : 3.0;
                Vec3 a = Astral.polar(o.side, o.lift, tilt, 1.0);
                Vec3 b = Astral.polar(o.side, o.lift, tilt + 1.5707963267948966, 1.0);
                double s = -1.0 + 2.0 * ((double)seg + 1.06 * v) / 6.0 + ((double)lip * 0.35 + 0.2) * late;
                double q = Math.max(0.0, 1.0 - s * s);
                at = a.scale(s * l).add(b.scale(l * q * (0.13 + (double)lip * 0.062))).subtract(o.d.scale(0.34 * l * s * s));
                across = b.scale((double)lip);
                girth = 0.064 * l * Math.pow(q, 0.7) + 0.004;
                break;
            }
            case 2: {
                Vec3 axis = Astral.UP.subtract(o.f.scale(0.22)).add(o.s.scale(0.24)).normalize();
                Vec3 e = Astral.unit(axis.cross(new Vec3(0.61, 0.13, 0.78)), Astral.X);
                Vec3 g = axis.cross(e);
                boolean lesser = i % 2 == 1;
                double size = twin ? 1.8 : 3.05;
                double w = Math.pow(v, 0.85);
                double r = size * (lesser ? 0.74 - 0.4 * w : 1.06 - 0.58 * w) * (1.0 + 0.45 * late);
                double u = (double)(i / 2) * (Math.PI * 2) / 6.0 + (lesser ? 0.7 + 1.5 * w : 2.25 * w) + 0.1 * time + 2.1 * late;
                at = Astral.polar(e, g, u, r).add(axis.scale(0.07 * size * (1.0 - v) * (double)(lesser ? -1 : 1)));
                if (twin) {
                    at = at.add(Astral.polar(e, g, 0.09 * time + (i % 4 < 2 ? 0.0 : Math.PI), 1.5));
                }
                across = Astral.polar(e, g, u + 0.8, 0.78).add(axis.scale(0.62));
                girth = size * (lesser ? 0.058 : 0.085) * Math.pow(Math.sin(Math.PI * Math.pow(v, 0.8)), 0.85);
                break;
            }
            case 3: {
                double x = v * 13.0;
                int q = Math.min(12, (int)x);
                double s = CUT[q] + (CUT[q + 1] - CUT[q]) * (x - (double)q);
                double g = BULK[q] + (BULK[q + 1] - BULK[q]) * (x - (double)q);
                if (o.fan) {
                    Vec3 row = o.side.scale(((double)(i % 6) - 2.5) * 0.62).add(o.lift.scale(0.35 + 0.52 * (double)(i / 6) - 0.1 * Math.abs((double)(i % 6) - 2.5)));
                    at = row.scale(1.0 + 0.6 * late).add(o.d.scale(2.2 * s - 0.9 - 1.6 * late));
                    across = Astral.unit(o.d.cross(o.n), o.side);
                    girth = 0.062 * g;
                    break;
                }
                boolean big = i % 2 == 0;
                double u = Math.toRadians(-14.0 + 208.0 * ((double)i + 0.5) / 12.0);
                double l = big ? 2.5 : 1.9;
                Vec3 out = Astral.polar(o.side, o.lift, u, 1.0).subtract(o.d.scale(0.2)).normalize();
                at = out.scale((big ? 3.7 : 3.05) * (1.0 + 0.4 * late) - l * s);
                across = Astral.polar(o.side, o.lift, u + 1.5707963267948966, 1.0);
                girth = (big ? 0.078 : 0.06) * g;
                break;
            }
            case 4: {
                boolean low;
                int w = i < 6 ? 1 : -1;
                int j = i % 6;
                double q = (double)j / 5.0;
                double open = 0.25 + 0.75 * m;
                double z = twin ? 1.12 : 1.32;
                boolean bl = low = twin && j >= 3;
                if (twin) {
                    q = (double)(j % 3) / 2.0;
                }
                Vec3 out = o.s.scale((double)w);
                double span = (1.7 + 0.45 * Math.sin(Math.PI * q) - 0.3 * q) * z * open;
                double high = ((low ? -0.45 : 1.62) - (low ? 1.3 : 2.0) * q) * z * (0.4 + 0.6 * m);
                Vec3 root = out.scale(0.2 + 0.24 * q).add(0.0, 0.15 - 0.28 * q - (low ? 0.25 : 0.0), 0.0).subtract(o.f.scale(0.15));
                Vec3 tip = root.add(out.scale(span)).add(0.0, high, 0.0).subtract(o.f.scale(0.4 + 0.7 * late + 0.6 * q));
                Vec3 ctrl = root.add(out.scale(span * (0.52 + 0.23 * q))).add(0.0, high * 0.17 - 0.3 * z, 0.0).subtract(o.f.scale(0.12 + 0.4 * q));
                at = Regalia.bez(root, ctrl, tip, v);
                across = Astral.unit(Astral.UP.add(out.scale(-0.35)).subtract(o.f.scale(0.2)), Astral.UP);
                girth = z * (0.18 - 0.055 * q) * Math.pow(Math.max(0.0, Math.sin(Math.PI * Math.pow(v, 0.81))), 0.81);
                break;
            }
            case 5: {
                boolean outer = twin && i % 2 == 1;
                double r = (outer ? 2.3 : 1.62) * (1.0 + 0.55 * late) * (1.0 + 0.15 * (v - 0.5));
                double step = twin ? 1.0471975511965976 : 0.5235987755982988;
                double u = (double)(twin ? i / 2 : i) * step + step * 1.28 * v + (double)(outer ? -1 : 1) * (1.7 * late + 0.05 * time);
                at = Astral.polar(o.s, Astral.UP, u, r).subtract(o.f.scale(outer ? 0.35 : 0.0));
                across = Astral.polar(o.s, Astral.UP, u, 1.0);
                girth = r * (twin ? 0.062 : 0.088) * Math.pow(Math.max(0.0, Math.sin(Math.PI * v)), 0.7);
                break;
            }
            default: {
                boolean inner = twin && i % 2 == 1;
                double r = inner ? 2.4 : 3.8;
                double step = twin ? 1.0471975511965976 : 0.5235987755982988;
                double q = Astral.clamp1((v - 0.7) / 0.3);
                double beat = (1.0 - Lineage.tick(m * 4.0) / 4.0) * 1.9;
                double u = (double)(twin ? i / 2 : i) * step + step * 0.86 * Math.min(1.0, v / 0.7) + 0.05 * q + (double)(inner ? 1 : -1) * beat;
                at = Astral.polar(o.x, o.y, u, r *= 0.94 + 0.18 * q * q + 0.16 * late);
                across = Astral.polar(o.x, o.y, u - 1.2 * q, 1.0);
                girth = 3.6 * (q > 0.0 ? 0.031 * (1.0 - q) + 0.001 : 0.008 + 0.023 * Astral.ease(v / 0.7));
            }
        }
    }

    private static double lag(int k, int i) {
        return switch (k) {
            case 1 -> Math.abs((double)(i % 6) - 2.5) / 2.5;
            case 2 -> (double)i / 11.0;
            case 3 -> Math.abs((double)i - 5.5) / 5.5;
            case 4 -> (double)(i % 6) / 5.0;
            case 5 -> (double)(i < 6 ? i : 11 - i) / 5.0;
            default -> (double)i / 11.0;
        };
    }

    static int fade(int[] palette, int[] c, double v) {
        double q = Astral.clamp1(v) * (double)(c.length - 1);
        int k = Math.min((int)q, c.length - 2);
        return Astral.mix(palette[c[k]], palette[c[k + 1]], Astral.ease(q - (double)k));
    }

    static void passage(int[] c, Vec3 from, Vec3 to, Vec3 dir, boolean fan, double a, double u, double time) {
        if (c.length < 2 || a < 0.01) {
            return;
        }
        int one = c[c.length - 2];
        int two = c[c.length - 1];
        double reach = from.distanceTo(to);
        double scale = 0.94 + 0.07 * (double)c.length;
        if (Math.min(from.distanceTo(Astral.eye), to.distanceTo(Astral.eye)) > 72.0) {
            return;
        }
        boolean twin = one == two;
        boolean light = Astral.distanceLOD(to) || Astral.mesh.remaining() < 280000;
        boolean mine = to.distanceTo(Astral.eye) < 2.4;
        double d = Astral.shy = mine || from.distanceTo(Astral.eye) < 2.4 ? 6.0 : 3.0;
        if (one == 4) {
            from = from.add(0.0, -0.52, 0.0);
        }
        if (two == 4) {
            to = to.add(0.0, -0.42, 0.0);
        }
        Stage o = Lineage.stage(from, dir, false);
        Stage z = Lineage.stage(to, dir, fan);
        int joints = light ? 5 : 13;
        double enter = Astral.ease(u / 0.07);
        double leave = 1.0 - Astral.ease((u - 0.6) / 0.4);
        a *= enter * leave;
        double glint = u * 2.1 - 0.35;
        if (one == 1) {
            Lineage.window(o, twin, (1.0 - Astral.ease((u - 0.12) / 0.3)) * a, u);
        }
        if (two == 1 && !twin) {
            Lineage.window(z, false, Astral.ease((u - 0.42) / 0.18) * a, u);
        }
        for (int i = 0; i < 12; ++i) {
            int j;
            double m = Astral.ease((u - 0.06 - 0.17 * Lineage.lag(two, i)) / 0.4);
            double arch = Math.sin(Math.PI * m);
            double same = 0.0;
            for (j = 1; j < joints; j += 2) {
                Lineage.form(one, i, (double)j / (double)joints, o, 1.0, time, false);
                Vec3 w = across;
                Lineage.form(two, i, (double)j / (double)joints, z, m, time, twin);
                same += w.dot(across);
            }
            for (j = 0; j <= joints; ++j) {
                double v = (double)j / (double)joints;
                Lineage.form(one, i, v, o, 1.0, time, false);
                Vec3 p = at.scale(scale);
                Vec3 w = same < 0.0 ? across.scale(-1.0) : across;
                double g = girth * scale;
                Lineage.form(two, i, v, z, m, time, twin);
                Vec3 q = at.scale(scale);
                double h = girth * scale;
                Vec3 way = p.lerp(q, m);
                Vec3 swing = z.n.cross(way).scale(0.42 * arch * (two == 2 || two == 5 ? 1.5 : (two == 6 ? -1.0 : 0.8)));
                Vec3 heart = from.lerp(to, m).add(0.0, arch * Math.min(2.4, reach * 0.11), 0.0);
                Lineage.spine[j] = heart.add(way.scale(1.0 + 0.16 * arch)).add(swing);
                Lineage.wide[j] = Astral.unit(w.lerp(across, m), z.side);
                Lineage.half[j] = (g + (h - g) * m) * (1.0 + 0.35 * arch);
            }
            Lineage.leaf(c, joints, mine && two == 4 ? a * (1.0 - Astral.ease((m - 0.12) / 0.34)) : a, glint - 0.5 * Lineage.lag(two, i), m, light);
        }
        double lock = Astral.clamp1((u - 0.5) / 0.28);
        if (lock > 0.0 && lock < 1.0 && two != 5 && to.distanceTo(Astral.eye) > 2.0) {
            Astral.star(to.add(z.n.scale(0.4)), (0.95 - 0.5 * lock) * scale, RIM[two], (1.0 - lock) * a);
        }
        Astral.shy = 1.6;
    }

    private static double clear(Vec3 q) {
        return Astral.ease((q.distanceTo(Astral.eye) - 2.0) / 4.0);
    }

    private static void window(Stage o, boolean both, double a, double u) {
        if (a < 0.01) {
            return;
        }
        double l = 3.0;
        double gap = 0.062 * (1.0 + 1.6 * u);
        Vec3 e = Astral.polar(o.side, o.lift, 0.44, 1.0);
        Vec3 b = Astral.polar(o.side, o.lift, 2.0107963267948965, 1.0);
        Vec3 top = null;
        Vec3 low = null;
        for (int j = 0; j <= 24; ++j) {
            double s = (double)j / 12.0 - 1.0;
            double q = 1.0 - s * s;
            Vec3 mid = o.c.add(e.scale(s * l)).add(b.scale(l * q * 0.13)).subtract(o.d.scale(0.34 * l * s * s));
            Vec3 h = mid.add(b.scale(l * q * gap));
            Vec3 k = mid.subtract(b.scale(l * q * gap));
            if (top != null) {
                Astral.patch(top, h, k, low, 663362, -a * 0.96, -a * 0.96, -a * 0.96, -a * 0.96, 0.6);
            }
            top = h;
            low = k;
        }
    }

    private static void leaf(int[] c, int n, double a, double glint, double m, boolean light) {
        int j;
        Vec3 r0 = null;
        Vec3 m0 = null;
        Vec3 h0 = null;
        Vec3 l0 = null;
        int deep0 = 0;
        int mean0 = 0;
        int lit0 = 0;
        int body0 = 0;
        int hue = 0;
        int rim = 0;
        for (j = 0; j <= n; ++j) {
            double v = (double)j / (double)n;
            double w = half[j];
            Vec3 p = spine[j];
            Vec3 t = Astral.unit(spine[Math.min(n, j + 1)].subtract(spine[Math.max(0, j - 1)]), Astral.UP);
            Vec3 q = Astral.unit(wide[j].subtract(t.scale(wide[j].dot(t))), Astral.right(p));
            Vec3 face = q.cross(t);
            if (face.dot(Astral.eye.subtract(p)) < 0.0) {
                face = face.scale(-1.0);
            }
            Vec3 l = p.add(q.scale(w));
            Vec3 r = p.subtract(q.scale(w * 0.74));
            Vec3 mid = p.add(face.scale(w * 0.42)).subtract(q.scale(w * 0.08));
            Vec3 h = p.add(face.scale(w * 0.16)).add(q.scale(w * 0.52));
            double spark = Math.pow(Math.max(0.0, 1.0 - Math.abs(v - glint) * 2.8), 2.0);
            double sheen = Math.pow(Math.max(0.0, Math.cos(4.6 * v - 5.0 * glint + 1.3)), 6.0);
            double age = v * 0.55 + 0.45 * m;
            hue = Lineage.fade(HUE, c, age);
            rim = Lineage.fade(RIM, c, age);
            int body = Lineage.fade(BODY, c, age);
            int deep = Lineage.fade(DEEP, c, age);
            int mean = Astral.mix(body, hue, 0.1 + 0.35 * spark);
            int lit = Astral.mix(Astral.mix(body, hue, 0.62), rim, Math.min(1.0, 0.12 + 0.38 * sheen + 0.7 * spark));
            if (m0 != null) {
                Astral.facet(r0, r, mid, deep0, deep, mean, a, 0.95);
                Astral.facet(mid, m0, r0, mean, mean0, deep0, a, 0.95);
                Astral.facet(m0, mid, h, lit0, lit, mean, a, 1.0);
                Astral.facet(h, h0, m0, mean, mean0, lit0, a, 1.0);
                Astral.facet(h0, h, l, body0, body, deep, a, 0.9);
                Astral.facet(l, l0, h0, deep, deep0, body0, a, 0.9);
            }
            r0 = r;
            m0 = mid;
            h0 = h;
            l0 = l;
            deep0 = deep;
            mean0 = mean;
            lit0 = lit;
            body0 = body;
            Lineage.wide[j] = q;
            Lineage.wake[j] = mid;
        }
        for (j = 0; j <= n; ++j) {
            Astral.link(spine[j].add(wide[j].scale(half[j])), 0.007 + 0.042 * half[j], a);
        }
        Astral.weave(rim, 1.6, hue, 0.085, light ? 0.0 : 0.34);
        if (light) {
            return;
        }
        for (j = 0; j <= n; ++j) {
            Astral.link(spine[j].subtract(wide[j].scale(half[j] * 0.74)), 0.005 + 0.024 * half[j], a * 0.9);
        }
        Astral.weave(hue, 1.45);
        for (j = 0; j <= n; ++j) {
            Astral.link(wake[j], Math.min(half[j], 0.003 + 0.022 * half[j]), a * 0.8);
        }
        Astral.weave(0xFFFFD6, 1.4);
    }

    static void rings(int[] c, Vec3 p, Vec3 dir, double size, double a, double age) {
        if (c.length < 2 || a < 0.02 || p.distanceToSqr(Astral.eye) > 2304.0) {
            return;
        }
        int k = c[c.length - 1];
        Vec3 f = Astral.unit(dir.multiply(1.0, 0.0, 1.0), Astral.Z);
        Vec3 s = Astral.unit(f.cross(Astral.UP), Astral.X);
        Vec3 x = Astral.right(p);
        Vec3 y = Astral.rise(p, x);
        boolean fine = p.distanceToSqr(Astral.eye) < 676.0 && Astral.mesh.remaining() > 420000;
        block6: for (int j = 0; j < c.length - 1; ++j) {
            int old = c[c.length - 2 - j];
            double born = Astral.ease((age - 5.0 - (double)(2 * j)) / 6.0);
            double turn = (double)(j % 2 == 0 ? 1 : -1) * (0.028 - 0.004 * (double)j) * age + 1.3 * (1.0 - born) + (double)j;
            if (born <= 0.0) continue;
            double b = a * born * (0.95 - 0.14 * (double)j);
            switch (k) {
                case 2: {
                    Vec3 axis = Astral.UP.subtract(f.scale(0.22)).add(s.scale(0.24)).normalize();
                    Vec3 e = Astral.unit(axis.cross(new Vec3(0.61, 0.13, 0.78)), Astral.X);
                    Vec3 g = axis.cross(e);
                    Lineage.band(old, p, e, g, (3.05 + 0.68 * (double)j) * (1.35 - 0.35 * born), 0.46, turn, b, fine);
                    continue block6;
                }
                case 4: {
                    Vec3 foot = p.add(0.0, -1.52, 0.0);
                    Lineage.band(old, foot, Astral.X, Astral.Z, (0.86 + 0.33 * (double)j) * (0.6 + 0.4 * born), 0.24, turn, b, fine);
                    Lineage.band(old, p.add(0.0, 0.08 + 0.05 * (double)j, 0.0).subtract(f.scale(0.3 + 0.1 * (double)j)), s, Astral.UP, 0.62 + 0.27 * (double)j, 0.19, -turn, b, false);
                    continue block6;
                }
                case 5: {
                    Lineage.band(old, p.subtract(f.scale(0.08 * (double)j)), s, Astral.UP, size * (1.62 + 0.27 * (double)j) * (1.25 - 0.25 * born), 0.3, turn, b, fine);
                    continue block6;
                }
                case 6: {
                    double lean = 0.3 + 0.46 * (double)j;
                    Vec3 u = Astral.polar(x, y, 0.5 + 1.9 * (double)j, 1.0);
                    Vec3 v = Astral.polar(x, y, 0.5 + 1.9 * (double)j + 1.5707963267948966, 1.0);
                    Vec3 n = Astral.unit(Astral.eye.subtract(p), Astral.Z);
                    Vec3 w = v.scale(Math.cos(lean)).add(n.scale(Math.sin(lean)));
                    Lineage.band(old, p, u, w, size * (1.07 + 0.075 * (double)j) * (0.85 + 0.15 * born), 0.62, turn, b, fine);
                    continue block6;
                }
            }
        }
    }

    static void echoes(int[] c, Vec3 p, Vec3 dir, Vec3 x, Vec3 y, double f, double r, double a, double age, boolean orbit) {
        if (c.length < 2 || a < 0.02) {
            return;
        }
        boolean far = Astral.distanceLOD(p);
        Vec3 tail = dir.scale(-r * (orbit ? 0.61 : 1.12));
        for (int j = 0; j < c.length - 1; ++j) {
            int k = c[c.length - 2 - j];
            double lag = (0.62 + 0.66 * (double)j) * Math.min(1.0, 0.35 + age * 0.4);
            double wide = f * (0.9 - 0.13 * (double)j);
            double b = a * (0.92 - 0.16 * (double)j);
            Vec3 at = p.subtract(dir.scale(lag)).add(y.scale(0.1 * f * (double)(j + 1) * (j % 2 == 0 ? 1.0 : -0.8)));
            int n = far ? 12 : 26;
            for (int i = 0; i <= n; ++i) {
                double v = 2.0 * (double)i / (double)n - 1.0;
                double m = 1.0 - v * v;
                Astral.link(at.add(x.scale(v * wide)).add(tail.scale(v * v * 0.9)).add(y.scale(wide * (0.23 * m - 0.08))), 0.03 * Math.sqrt(m), b * Math.sqrt(m));
            }
            Astral.weave(HUE[k], 1.9, HUE[k], 0.14, 0.38);
            if (far) continue;
            int marks = k == 1 ? 3 : 5;
            for (int i = 0; i < marks; ++i) {
                double v = 1.5 * ((double)i + 0.5) / (double)marks - 0.75;
                double m = 1.0 - v * v;
                Vec3 q = at.add(x.scale(v * wide)).add(tail.scale(v * v * 0.9)).add(y.scale(wide * (0.23 * m - 0.08)));
                Vec3 along = Astral.unit(x.add(tail.scale(1.8 * v / Math.max(0.3, f))), x);
                Lineage.mark(k, q.subtract(dir.scale(0.12)), k == 3 || k == 4 ? along : y, k == 3 ? y : (k == 4 ? dir : along), 0.3, b * Lineage.clear(q));
            }
        }
    }

    static void wake(int[] c, Vec3[] trail, int samples, Vec3 p, Vec3 dir, double l, double a, boolean marks) {
        if (samples == 0 || a < 0.015) {
            return;
        }
        int bands = c.length - 1;
        double whole = 0.0;
        double reach = 1.7 + 1.35 * (double)bands;
        Vec3 prev = p;
        int band = 0;
        double half = l * 0.105;
        Astral.link(p, half * 0.3, a * 0.8);
        for (int i = 0; i < samples && band < bands; ++i) {
            Vec3 end = trail[i];
            double dist = end.distanceTo(prev);
            if (dist < 0.01) continue;
            Vec3 step = end.subtract(prev).scale(1.0 / dist);
            double done = 0.0;
            while (band < bands) {
                double border = reach * (double)(band + 1) / (double)bands;
                double left = border - whole;
                if (left > dist - done) {
                    double v = 1.0 - (whole += dist - done) / reach;
                    Astral.link(end, half * 0.3 * v, a * 0.8 * v);
                    break;
                }
                whole = border;
                Vec3 q = prev.add(step.scale(done += left));
                double v = 1.0 - whole / reach;
                Astral.link(q, half * 0.3 * v, a * 0.8 * v);
                int k = c[c.length - 2 - band];
                Astral.weave(0xFFFFD6, 1.5, HUE[k], half * 1.5, 0.75);
                if (marks) {
                    Vec3 side = Astral.unit(step.cross(Astral.eye.subtract(q)), Astral.UP);
                    Lineage.mark(k, q, k == 3 ? step.scale(-1.0) : side, k == 3 ? side : step.scale(-1.0), 0.15 * l + 0.04, a * (0.55 + 0.45 * v) * Lineage.clear(q));
                }
                if (++band >= bands) continue;
                Astral.link(q, half * 0.3 * Math.max(0.05, v), a * 0.8 * v);
            }
            prev = end;
        }
        if (band < bands) {
            Astral.weave(0xFFFFD6, 1.5, HUE[c[c.length - 2 - band]], half * 1.5, 0.75);
        }
        Astral.links = 0;
    }

    record Stage(Vec3 c, Vec3 d, Vec3 side, Vec3 lift, Vec3 x, Vec3 y, Vec3 n, Vec3 f, Vec3 s, boolean fan) {
    }
}

