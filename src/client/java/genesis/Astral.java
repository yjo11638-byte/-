package genesis;

import static java.lang.Math.*;
import static org.lwjgl.opengl.GL33C.*;

import com.mojang.blaze3d.opengl.GlTexture;
import java.nio.*;
import java.util.*;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.BufferUtils;
import yj.aetherfall.MageNet.*;

/**
 * World-space cut surfaces, faceted weapons and orreries. One streaming mesh, one refraction
 * resolve.
 */
public final class Astral {
  static final int LUX = 0xffffd6,
      GOLD = 0xf3b250,
      AMBER = 0xbb6721,
      SEA = 0x69eaff,
      OPAL = 0xcdfcff,
      INDIGO = 0x6153d9,
      VIOLET = 0xc7a6ff,
      NIGHT = 0x0c122a;
  static final Vec3 UP = new Vec3(0, 1, 0), X = new Vec3(1, 0, 0), Z = new Vec3(0, 0, 1);
  static final double TAU = PI * 2;
  static int vao,
      vbo,
      geometry,
      resolve,
      fb,
      copyFb,
      outFb,
      ink,
      copy,
      width,
      height,
      stamp,
      frameTick,
      fieldCount;
  static boolean fault;
  static final Map<Integer, Trace> objects = new LinkedHashMap<>();
  static final float[] lenses = new float[48], shapes = new float[48];
  static final FloatBuffer mesh = BufferUtils.createFloatBuffer(7 * 290000);
  static Vec3 eye;
  static Matrix4f clip;
  static float t, brightness;

  static final class Trace {
    Glyph g;
    Vec3 prior, prevDir;
    long received;
    int tick;
    boolean gone;

    Trace(Glyph glyph, int now) {
      prior = glyph.p();
      prevDir = glyph.dir();
      update(glyph, now);
    }

    void update(Glyph glyph, int now) {
      if (g != null) {
        prior = g.p().distanceTo(glyph.p()) < 5 ? g.p() : glyph.p();
        prevDir = g.dir();
      }
      received = System.nanoTime();
      g = glyph;
      tick = now;
      gone = false;
    }
  }

  public static void receive(Frame frame, int now) {
    stamp = now;
    frameTick = frame.tick();
    for (var s : objects.values())
      if (s.g.kind() < 10 && !s.gone) {
        s.gone = true;
        s.tick = now;
      }
    for (Glyph g : frame.list()) {
      var tr = objects.get(g.id());
      if (tr == null) objects.put(g.id(), new Trace(g, now));
      else tr.update(g, now);
    }
    prune(now);
  }

  static void prune(int tick) {
    objects.values().removeIf(s -> tick - s.tick > (s.gone ? 2 : s.g.kind() >= 10 ? 11 : 12));
  }

  public static void clear() {
    objects.clear();
  }

  static int tex(int format) {
    int id = glGenTextures();
    Vision.bind(0, id);
    glTexImage2D(GL_TEXTURE_2D, 0, format, width, height, 0, GL_RGBA, GL_FLOAT, 0L);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
    return id;
  }

  static void buffer(int target, int tex, int dep) {
    glBindFramebuffer(GL_DRAW_FRAMEBUFFER, target);
    glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, tex, 0);
    glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_TEXTURE_2D, dep, 0);
  }

  static void prepare(int w, int h) throws Exception {
    if (vao == 0) {
      geometry = Vision.compile("lattice.vert", "lattice.frag");
      resolve = Vision.compile("quad.vert", "refraction.frag");
      fb = glGenFramebuffers();
      copyFb = glGenFramebuffers();
      outFb = glGenFramebuffers();
      vao = glGenVertexArrays();
      vbo = glGenBuffers();
      glBindVertexArray(vao);
      glBindBuffer(GL_ARRAY_BUFFER, vbo);
      glEnableVertexAttribArray(0);
      glEnableVertexAttribArray(1);
      glVertexAttribPointer(0, 3, GL_FLOAT, false, 28, 0L);
      glVertexAttribPointer(1, 4, GL_FLOAT, false, 28, 12L);
      System.out.println("[Astral] loaded lattice + refraction");
    }
    if (width != w || height != h) {
      width = w;
      height = h;
      glDeleteTextures(ink);
      glDeleteTextures(copy);
      ink = tex(GL_RGBA16F);
      copy = tex(GL_RGBA8);
    }
  }

  public static void draw(GameRenderer renderer, Matrix4f projection, int tick, boolean gentle) {
    if (fault || objects.isEmpty()) return;
    prune(tick);
    if (objects.isEmpty()) return;
    var target = renderer.mainRenderTarget();
    if (!(target.getColorTexture() instanceof GlTexture color)
        || !(target.getDepthTexture() instanceof GlTexture depth)) return;
    var cam = renderer.gameRenderState().levelRenderState.cameraRenderState;
    eye = cam.pos;
    clip = new Matrix4f(projection).mul(cam.viewRotationMatrix);
    t = (System.nanoTime() % 1000000000000L) / 1e9f;
    brightness = gentle ? .66f : 1;
    mesh.clear();
    fieldCount = 0;
    try (var save = new Vision.State()) {
      prepare(target.width, target.height);
      for (Trace s : objects.values()) if (s.g.kind() != 1 && s.g.kind() != 3) render(s, tick);
      for (Trace s : objects.values()) if (s.g.kind() == 1 || s.g.kind() == 3) render(s, tick);
      glViewport(0, 0, width, height);
      buffer(outFb, color.glId(), 0);
      buffer(copyFb, copy, 0);
      glBindFramebuffer(GL_READ_FRAMEBUFFER, outFb);
      glBlitFramebuffer(0, 0, width, height, 0, 0, width, height, GL_COLOR_BUFFER_BIT, GL_NEAREST);
      buffer(fb, ink, depth.glId());
      glClearBufferfv(GL_COLOR, 0, new float[] {0, 0, 0, 0});
      glBindVertexArray(vao);
      glBindBuffer(GL_ARRAY_BUFFER, vbo);
      mesh.flip();
      glBufferData(GL_ARRAY_BUFFER, mesh, GL_STREAM_DRAW);
      glUseProgram(geometry);
      glUniformMatrix4fv(glGetUniformLocation(geometry, "vp"), false, clip.get(new float[16]));
      int src = glGetInteger(GL_BLEND_SRC_RGB),
          dst = glGetInteger(GL_BLEND_DST_RGB),
          sa = glGetInteger(GL_BLEND_SRC_ALPHA),
          da = glGetInteger(GL_BLEND_DST_ALPHA);
      glEnable(GL_DEPTH_TEST);
      glDepthFunc(GL_GEQUAL);
      glDepthMask(false);
      glEnable(GL_BLEND);
      glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
      glDrawArrays(GL_TRIANGLES, 0, mesh.remaining() / 7);
      glDisable(GL_BLEND);
      glBlendFuncSeparate(src, dst, sa, da);
      glDisable(GL_DEPTH_TEST);
      buffer(fb, ink, 0);
      glBindFramebuffer(GL_DRAW_FRAMEBUFFER, outFb);
      Vision.bind(0, copy);
      Vision.bind(1, ink);
      Vision.bind(2, depth.glId());
      glUseProgram(resolve);
      glUniform1i(glGetUniformLocation(resolve, "scene"), 0);
      glUniform1i(glGetUniformLocation(resolve, "fx"), 1);
      glUniform1i(glGetUniformLocation(resolve, "zmap"), 2);
      glUniform1i(glGetUniformLocation(resolve, "count"), fieldCount);
      glUniform4fv(glGetUniformLocation(resolve, "centers"), lenses);
      glUniform4fv(glGetUniformLocation(resolve, "kinds"), shapes);
      glUniform1f(glGetUniformLocation(resolve, "t"), t);
      glUniform1f(glGetUniformLocation(resolve, "gentle"), gentle ? .32f : 1);
      glDrawArrays(GL_TRIANGLES, 0, 3);
      buffer(outFb, 0, 0);
    } catch (Throwable e) {
      fault = true;
      e.printStackTrace();
    }
  }

  static void lens(Vec3 p, double radius, int kind, double strength, double aspect, double tilt) {
    if (fieldCount >= 12) return;
    Vec3 q = p.subtract(eye);
    Vector4f u = clip.transform(new Vector4f((float) q.x, (float) q.y, (float) q.z, 1));
    if (u.w < .24 || abs(u.x) > 2 * u.w || abs(u.y) > 2 * u.w) return;
    int n = fieldCount++ * 4;
    lenses[n] = u.x / u.w * .5f + .5f;
    lenses[n + 1] = u.y / u.w * .5f + .5f;
    lenses[n + 2] = (float) (radius * heightFov() / u.w);
    lenses[n + 3] = u.z / u.w;
    shapes[n] = kind;
    shapes[n + 1] = (float) strength;
    shapes[n + 2] = (float) aspect;
    shapes[n + 3] = (float) tilt;
  }

  static double heightFov() {
    return .5 * sqrt(clip.m01() * clip.m01() + clip.m11() * clip.m11() + clip.m21() * clip.m21());
  }

  static Vec3 unit(Vec3 v, Vec3 fallback) {
    return v.lengthSqr() > .00001 ? v.normalize() : fallback;
  }

  static Vec3 polar(Vec3 x, Vec3 y, double a, double r) {
    return x.scale(cos(a) * r).add(y.scale(sin(a) * r));
  }

  static double clamp1(double v) {
    return min(1, max(0, v));
  }

  static void vertex(Vec3 p, int color, double alpha, double gain) {
    float g = (float) (gain * brightness / 255.);
    mesh.put((float) (p.x - eye.x)).put((float) (p.y - eye.y)).put((float) (p.z - eye.z));
    mesh.put((color >> 16 & 255) * g)
        .put((color >> 8 & 255) * g)
        .put((color & 255) * g)
        .put((float) alpha);
  }

  static void tri(Vec3 a, Vec3 b, Vec3 c, int color, double opacity, double light) {
    if (mesh.remaining() < 21) return;
    vertex(a, color, opacity, light);
    vertex(b, color, opacity, light);
    vertex(c, color, opacity, light);
  }

  static void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color, double alpha, double gain) {
    tri(a, b, c, color, alpha, gain);
    tri(c, d, a, color, alpha, gain);
  }

  static void taper(Vec3 a, Vec3 b, double r, double end, int color, double alpha, double gain) {
    Vec3 side = unit(b.subtract(a).cross(eye.subtract(a)), UP);
    quad(
        a.add(side.scale(r)),
        b.add(side.scale(end)),
        b.subtract(side.scale(end)),
        a.subtract(side.scale(r)),
        color,
        alpha,
        gain);
  }

  static void ray(Vec3 a, Vec3 b, double r, int c, double alpha) {
    taper(a, b, r, r, c, alpha, 1.65);
  }

  static void arc(
      Vec3 p,
      Vec3 x,
      Vec3 y,
      double r,
      double from,
      double span,
      double width,
      int c,
      double alpha,
      int steps) {
    Vec3 prev = p.add(polar(x, y, from, r));
    for (int j = 1; j <= steps; j++) {
      double a = from + j * span / steps;
      Vec3 q = p.add(polar(x, y, a, r));
      taper(prev, q, width, width, c, alpha, 1.65);
      prev = q;
    }
  }

  static void ring(Vec3 p, Vec3 x, Vec3 y, double radius, double thickness, int c, double alpha) {
    arc(p, x, y, radius, 0, TAU, thickness, c, alpha, radius > 2 ? 80 : 48);
  }

  static void clock(
      Vec3 p, Vec3 x, Vec3 y, double radius, int c, double alpha, double angular, int n) {
    ring(p, x, y, radius, .012, c, alpha);
    for (int k = 0; k < n; k++) {
      double a = angular + k * TAU / n, u = k % 6 == 0 ? .12 : k % 3 == 0 ? .06 : .027;
      Vec3 v = polar(x, y, a, radius);
      taper(p.add(v.scale(1 - u)), p.add(v), .005, .014, k % 6 == 0 ? GOLD : c, alpha, 1.9);
      if (k % 6 == 0) arc(p, x, y, radius * .94, a + .035, 5.1 / n, .009, c, alpha * .7, 7);
    }
  }

  static void glint(Vec3 p, double r, int c, double alpha) {
    Vec3 x = unit(eye.subtract(p).cross(UP), X);
    Vec3 y = unit(x.cross(eye.subtract(p)), UP);
    for (int k = 0; k < 4; k++)
      taper(
          p,
          p.add(polar(x, y, k * PI / 2, k % 2 == 0 ? r : r * 1.35)),
          r * .12,
          .001,
          c,
          alpha,
          2.65);
  }

  static void sword(
      Vec3 p, Vec3 dir, double alpha, int gen, boolean suspended, int id, double distance) {
    Vec3 x = unit(dir.cross(eye.subtract(p)), X), z = unit(dir.cross(x), UP);
    x = polar(x, z, sin(id * 13.14 + t * .98) * .45, 1);
    z = unit(dir.cross(x), UP);
    double l = (gen == 0 ? 1.05 : gen == 1 ? 1.08 : gen == 2 ? .90 : .74) * (distance < 2 ? .5 : 1);
    int edge = gen == 1 ? GOLD : gen == 2 ? VIOLET : gen == 3 ? SEA : GOLD,
        gem = suspended ? OPAL : LUX;
    Vec3 tip = p.add(dir.scale(.82 * l)),
        grip = p.subtract(dir.scale(.46 * l)),
        pommel = p.subtract(dir.scale(.81 * l));
    Vec3 facet = p.subtract(dir.scale(.21 * l)), v = x.scale(.082 * l), ridge = z.scale(.058 * l);
    if (!suspended)
      taper(
          grip,
          p.subtract(dir.scale(l * (gen == 0 ? 3.3 : 1.95))),
          .066 * l,
          .001,
          edge,
          .42 * alpha,
          1.7);
    if (distance > 45 || mesh.remaining() < 1000) {
      taper(grip, tip, .075 * l, .003, gem, .9 * alpha, 2);
      return;
    }
    taper(pommel, grip, .024 * l, .032 * l, AMBER, alpha, 1.3);
    for (int k = -1; k <= 1; k += 2) {
      Vec3 flank = facet.add(v.scale(k)), heel = grip.add(v.scale(k * .77));
      tri(flank, tip, facet.add(ridge), k < 0 ? edge : gem, .94 * alpha, k < 0 ? .70 : 1.13);
      quad(heel, flank, facet.add(ridge), grip, k < 0 ? gem : edge, .94 * alpha, 1);
      taper(flank, tip, .014, .003, gem, alpha, 2.2);
      Vec3 hook = grip.add(x.scale(.25 * k * l)).add(dir.scale(.126 * l));
      Vec3 mid = grip.add(x.scale(.151 * k * l)).subtract(dir.scale(.014 * l));
      tri(grip, mid, hook, edge, alpha, 1.6);
      taper(heel, mid, .032 * l, .026 * l, GOLD, alpha, 1.5);
      taper(mid, hook, .031 * l, 0, gem, alpha, 1.8);
      taper(heel, p.add(x.scale(k * .012)), .024, 0, NIGHT, .85 * alpha, 1);
    }
    ray(grip, facet.add(ridge), .011, LUX, .87 * alpha);
    glint(grip, .095 * l, edge, alpha);
    if (suspended) {
      glint(pommel, .073 * l, OPAL, alpha);
      taper(pommel, pommel.subtract(dir.scale(.65 * l)), .011, .001, SEA, .52 * alpha, 1.7);
    }
  }

  static void slash(Vec3 p, Vec3 dir, double r, double alpha, boolean orbit, int id) {
    Vec3 x = unit(dir.cross(UP), X), y = unit(x.cross(dir), UP);
    double tilt = orbit ? .08 : .27 * sin(id * 7.79);
    x = polar(x, y, tilt, 1);
    lens(p, r, 1, .85 * alpha, 1, tilt);
    for (int k = 0; k < 28; k++) {
      double a = k / 14. - 1, b = (k + 1) / 14. - 1;
      Vec3 l = p.add(x.scale(a * r)).subtract(dir.scale(a * a * r * .7)),
          h = p.add(x.scale(b * r)).subtract(dir.scale(b * b * r * .7));
      Vec3 w = dir.scale(.55 * (1 - a * a)), v = dir.scale(.55 * (1 - b * b));
      quad(l, h, h.subtract(v), l.subtract(w), NIGHT, .79 * alpha, 1);
      ray(l, h, .027, OPAL, alpha);
      taper(l.subtract(w), h.subtract(v), .012, .012, SEA, .86 * alpha, 1.85);
      ray(l.add(0, .08, 0), h.add(0, .08, 0), .006, LUX, alpha * .8);
      if (k % 3 == 0)
        taper(l, l.subtract(dir.scale(2.1 * (1 - a * a))), .047, .001, SEA, .5 * alpha, 1.4);
    }
    glint(p, .23, LUX, alpha);
  }

  static void gravity(Vec3 p, double r, double a, double age) {
    double m = r * .52;
    lens(p, m, 2, a, 1, 0);
    Vec3 x = unit(eye.subtract(p).cross(UP), X), y = unit(x.cross(eye.subtract(p)), UP);
    for (int j = 0; j < 3; j++) {
      double u = j * PI / 3 + t * .13;
      Vec3 ex = polar(X, Z, u, 1),
          ey = polar(polar(X, Z, u + PI / 2, 1), UP, (j - 1) * .45 + .24, 1);
      for (int k = 0; k < 3; k++)
        arc(
            p,
            ex,
            ey,
            m * (.45 + .18 * j),
            t * (.65 + j * .25) + 2.1 * k,
            1.56,
            .015,
            j == 0 ? GOLD : VIOLET,
            .80 * a,
            27);
    }
    for (int j = 0; j < 18; j++) {
      double f = (t * .42 + j * .618) % 1;
      Vec3 v =
          polar(X, Z, j * 2.4 - t - f * 2, m * (1 - f)).add(0, sin(j * 31.) * m * .43 * (1 - f), 0);
      Vec3 q = p.add(v);
      taper(q, q.add(v.yRot(.12f).subtract(v)), .033, .008, INDIGO, a, 1.85);
    }
    for (int j = 0; j < 48; j++)
      tri(
          p,
          p.add(polar(x, y, j * TAU / 48, .19 * m)),
          p.add(polar(x, y, (j + 1) * TAU / 48, .19 * m)),
          0x02020a,
          a,
          .75);
    ring(p, x, y, m * .196, .023, LUX, a);
  }

  static void portal(Vec3 p, Vec3 dir, double r, double a, boolean out) {
    Vec3 forward = unit(dir.multiply(1, 0, 1), Z), x = unit(forward.cross(UP), X);
    int tint = out ? SEA : VIOLET;
    double speed = out ? -t : t;
    lens(p, r, 5, a, abs(forward.dot(eye.subtract(p).normalize())), 0);
    clock(p, x, UP, r * 1.06, tint, a, speed * .23, 60);
    ring(p, x, UP, r * .94, .026, LUX, a * .82);
    for (int k = 0; k < 4; k++) {
      arc(p, x, UP, r * 1.16, k * PI / 2 - speed * .24, 1.34, .014, GOLD, a, 24);
      glint(p.add(polar(x, UP, k * PI / 2 - speed * .24, r * 1.16)), .131, GOLD, a);
    }
    for (int k = 1; k <= 6; k++)
      arc(
          p.add(forward.scale(k * .12)),
          x,
          UP,
          r * (1 - k * .11),
          speed * (1. + .1 * k) + k,
          4.,
          .018,
          tint,
          .52 * a,
          47);
  }

  static void stasis(Vec3 p, double r, double a) {
    lens(p, r, 6, a, 1, 0);
    Vec3 x = unit(eye.subtract(p).cross(UP), X), y = unit(x.cross(eye.subtract(p)), UP);
    clock(p, x, y, r * .96, SEA, .8 * a, .0, 72);
    clock(p.add(0, -min(1.33, r * .5), 0), X, Z, r * .94, OPAL, .63 * a, t * .04, 60);
    for (int j = 0; j < 3; j++) {
      Vec3 v = polar(X, Z, t * .07 + j * PI / 3, 1);
      for (int n = 0; n < 2; n++) arc(p, v, UP, r, .20 + n * PI, .75 * PI, .012, SEA, .4 * a, 46);
    }
    for (int k = 0; k < 12; k++) {
      double u = k * TAU / 12;
      Vec3 q = p.add(polar(x, y, u, r * .83));
      glint(q, k % 3 == 0 ? .19 : .10, GOLD, .98 * a);
    }
    for (double u : new double[] {.85, 2.25}) {
      Vec3 v = polar(x, y, u, r), w = polar(x, y, u + PI / 2, .065);
      Vec3 q = p.add(v.scale(u > 2 ? .73 : .51)), m = p.add(v.scale(.34));
      taper(p.add(v.scale(.14)), m, .007, .047, OPAL, a * .62, 1.3);
      taper(m, q, .047, .003, OPAL, a * .84, 1.45);
    }
  }

  static void phantom(Vec3 p, Vec3 dir, double a) {
    Vec3 x = unit(dir.cross(UP), X);
    for (int k = 0; k < 9; k++) {
      double v = k / 8., f = 1 - v;
      Vec3 q = p.subtract(dir.scale(v * .93));
      int tint = k == 0 ? OPAL : SEA;
      Vec3 neck = q.add(0, -.22, 0), hip = q.add(0, -.88, 0);
      taper(q.add(0, .19, 0), neck, .16, .13, tint, .4 * a * f, 1);
      taper(neck, hip, .29, .16, tint, .26 * a * f, 1);
      for (int s = -1; s <= 1; s += 2) {
        Vec3 arm = neck.add(x.scale(.24 * s)),
            hand = hip.add(x.scale(.33 * s)).add(dir.scale(.22 * s));
        taper(arm, hand, .078, .045, tint, .65 * a * f, 1.26);
        taper(
            hip.add(x.scale(.11 * s)),
            hip.add(x.scale(.18 * s)).add(0, -.70, 0).add(dir.scale(.15 * s)),
            .11,
            .047,
            tint,
            .55 * a * f,
            1.1);
      }
    }
    for (int k = 0; k < 7; k++)
      taper(
          p.add(x.scale(sin(k * 13) * .36)).add(0, -1.5, 0),
          p.add(x.scale(sin(k * 13) * .36)).add(0, .15, 0),
          .016,
          .0,
          SEA,
          .88 * a,
          2.);
  }

  static void render(Trace s, int tick) {
    Glyph g = s.g;
    double dt = clamp1((System.nanoTime() - s.received) / 5e7);
    Vec3 p = s.prior.lerp(g.p(), dt), dir = unit(s.prevDir.lerp(g.dir(), dt), Z);
    double distance = p.distanceTo(eye),
        age = g.age() + dt,
        fade = s.gone ? clamp1(1 - (tick - s.tick + dt) * .44) : 1;
    if (distance < .12 || distance > 112 || fade == 0) return;
    boolean held = (g.flags() & 3) > 0;
    if (g.kind() <= 6 && g.kind() != 1 && g.kind() != 3)
      fade *= clamp1(age / 4.) * clamp1(g.left() / 5.);
    if (g.kind() >= 10) {
      double u = clamp1((tick - s.tick + dt) / 10), a = 1 - u, r = u * (2 - u);
      switch (g.kind()) {
        case 20 -> {
          glint(p, .68 * a, LUX, a);
          ring(p, X, Z, r * .88, .018, GOLD, a);
        }
        case 24 -> {
          if (g.dir().length() > 12) return;
          for (int j = 0; j < 7; j++) {
            Vec3 q = p.add(0, -.23 * j, 0);
            Vec3 e = q.add(g.dir());
            if (q.subtract(eye).dot(e.subtract(eye)) > 0)
              taper(q, e, .021, .004, SEA, a * .47, 1.3);
          }
        }
        case 26 -> {
          ring(p, X, Z, r * 7, .08, OPAL, a);
          ring(p, X, Z, r * 5, .022, GOLD, a);
        }
        case 13 -> {
          if (distance > 2) {
            ring(p, X, Z, r * 2, .019, GOLD, a * .65);
            glint(p, .25 * a, LUX, a);
          }
        }
        case 25, 12, 16, 15 -> glint(p, a * .45, OPAL, a);
      }
      return;
    }
    switch (g.kind()) {
      case 1 -> slash(p, dir, g.size(), fade, (g.flags() & 4) != 0, g.id());
      case 2 -> gravity(p, g.size(), fade, age);
      case 3 ->
          sword(
              p,
              dir,
              fade * (held ? .90 : 1),
              held ? Math.min(3, g.stage() + 1) : g.stage(),
              held,
              g.id(),
              distance);
      case 4 -> phantom(p, dir, fade * clamp1(g.left() / 22.));
      case 5 ->
          portal(p, dir, g.size() * (held ? clamp1(age / 8.) : 1), fade, (g.flags() & 8) != 0);
      case 6 -> stasis(p, g.size(), fade);
    }
  }
}
