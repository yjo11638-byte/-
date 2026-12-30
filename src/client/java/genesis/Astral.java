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
  static int vao, vbo, geometry, resolve, fb, copyFb, outFb, ink, copy, width, height, fieldCount;
  static boolean fault, multisample, gilded, passGold;
  static int smoothFb, smoothColor, depths;
  static final float[] origins = new float[48], planes = new float[48];
  static final float[] transform = new float[16];
  static final long epoch = System.nanoTime();
  static long now;
  static double crossing;
  static int blades, strikes, complexity;
  static final Map<Integer, Trace> objects = new LinkedHashMap<>();
  static final float[] lenses = new float[48], shapes = new float[48], masses = new float[16];
  // Per lens: flare of a blow, number of its mass, depth of the landscape behind and above it.
  // Per mass: the free space around it, the reach of its grip and the depth below it.
  static final float[] extras = new float[48], lows = new float[16], highs = new float[16];
  // Per finished or growing body of a long chant: centre and strength, then the free space around it and its reach.
  static final float[] cores = new float[24], coreLows = new float[24], coreHighs = new float[24];
  static int coreCount;
  // The free space around the eye: a creature that the caster has dashed into. Its reach is 0 next to a wall.
  static final float[] nearLow = new float[4], nearHigh = new float[4];
  static double nearAt, nearShut, nearStep, nearStepped;
  // The colour that an object has from the step before it: red, green, blue and share.
  static final float[] washes = new float[48];
  static int hue, hueRim, dyed = -1, dye;
  static double wash;
  static int passing; // the skill before the dash that crosses the eye
  static int passWhole; // the chant of that dash, if it is seen as one body
  static final int[] bound = new int[4];
  static final double[] reach = new double[4];
  static int massCount;
  static final FloatBuffer mesh = BufferUtils.createFloatBuffer(7 * 290000);
  static Vec3 eye;
  static double shy = 1.6; // whatever comes nearer to the eye than this fades
  static Matrix4f clip;
  static float t, brightness, exposure = 1;

  static final class Trace {
    Glyph g;
    Vec3 prior, prevDir, wake, wakeAxis;
    long cutTime;
    long received, born = System.nanoTime();
    int tick;
    boolean gone;
    final Vec3[] trail = new Vec3[6];
    int samples;
    long retired, eased = System.nanoTime();
    int[] chain = {};
    boolean one; // part of a chant of three or four steps, which is seen as one body
    Figure.Body body;
    Trace mate; // the birth that belongs to a passage
    double outline, room, framed;
    double load; // what a singularity has swallowed, from 0 to 15
    long weighed = System.nanoTime();
    final double[] depth = {.8, .8, .8};
    Vec3 low, high;

    Trace(Glyph glyph, int now) {
      prior = glyph.p();
      prevDir = glyph.dir();
      update(glyph, now);
    }

    void update(Glyph glyph, int now) {
      if (g != null) {
        double dist = g.p().distanceTo(glyph.p());
        boolean cut = dist > 4.5;
        prior = cut ? glyph.p() : g.p();
        prevDir = cut ? glyph.dir() : g.dir();
        if (cut) samples = 0;
        else if ((glyph.kind() == 3 || glyph.kind() == 1) && dist > .02) {
          System.arraycopy(trail, 0, trail, 1, min(samples, trail.length - 1));
          trail[0] = prior;
          samples = min(trail.length, samples + 1);
        }
      }
      received = System.nanoTime();
      if (g == null || g.line() != glyph.line()) chain = Lineage.chain(glyph.line());
      one = Figure.one(glyph.whole());
      g = glyph;
      tick = now;
      gone = false;
    }
  }

  public static void receive(Frame frame, int now) {
    for (var s : objects.values())
      if ((s.g.kind() < 10 || s.g.kind() == 32 || s.g.kind() >= 35 && s.g.kind() <= 37 || s.g.kind() == Figure.KIND) && !s.gone) {
        s.gone = true;
        s.tick = now;
        s.retired = System.nanoTime();
      }
    for (Glyph g : frame.list()) {
      if (g.kind() == 27) { // a gesture carries the number of the actor
        if (g.stage() > 0) objects.put(Integer.MIN_VALUE + g.id(), new Trace(g, now));
        continue;
      }
      var tr = objects.get(g.id());
      if (tr == null) {
        objects.put(g.id(), tr = new Trace(g, now));
        if (g.kind() == 28) tr.mate = objects.get(g.id() + 1);
      } else tr.update(g, now);
      if (g.kind() == Figure.KIND) Figure.hear(tr, g);
    }
    prune(now);
  }

  static void prune(int tick) {
    objects
        .values()
        .removeIf(
            s ->
                tick - s.tick
                    > (s.gone ? s.one && s.g.kind() == Figure.KIND ? 10 : 6 : s.g.kind() == 33 || s.g.kind() == 38 ? 26 : s.g.kind() >= 10 && s.g.kind() != 31 && s.g.kind() != 32 && (s.g.kind() < 35 || s.g.kind() > 37) ? 17 : 50)); // a server may stand still for a while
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
      Relics.load();
      fb = glGenFramebuffers();
      copyFb = glGenFramebuffers();
      outFb = glGenFramebuffers();
      smoothFb = glGenFramebuffers();
      smoothColor = glGenRenderbuffers();
      depths = glGenRenderbuffers();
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
      glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR);
      glTexParameteri(
          GL_TEXTURE_2D,
          GL_TEXTURE_MAX_LEVEL,
          min(5, 31 - Integer.numberOfLeadingZeros(max(w, h))));
      glGenerateMipmap(GL_TEXTURE_2D);
      copy = tex(GL_RGBA8);
      glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR);
      glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAX_LEVEL, 4);
      glGenerateMipmap(GL_TEXTURE_2D);
      multisample = Rite.smooth && w * (long) h <= 4200000 && glGetInteger(GL_MAX_SAMPLES) >= 4;
      int old = glGetInteger(GL_RENDERBUFFER_BINDING);
      if (multisample) {
        glBindRenderbuffer(GL_RENDERBUFFER, smoothColor);
        glRenderbufferStorageMultisample(GL_RENDERBUFFER, 4, GL_RGBA16F, w, h);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, smoothFb);
        glFramebufferRenderbuffer(
            GL_DRAW_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_RENDERBUFFER, smoothColor);
        glBindRenderbuffer(GL_RENDERBUFFER, depths);
        glRenderbufferStorageMultisample(GL_RENDERBUFFER, 4, GL_DEPTH_COMPONENT32F, w, h);
        glFramebufferRenderbuffer(GL_DRAW_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_RENDERBUFFER, depths);
        multisample = glCheckFramebufferStatus(GL_DRAW_FRAMEBUFFER) == GL_FRAMEBUFFER_COMPLETE;
      }
      if (!multisample) {
        glBindRenderbuffer(GL_RENDERBUFFER, depths);
        glRenderbufferStorage(GL_RENDERBUFFER, GL_DEPTH_COMPONENT32F, w, h);
      }
      glBindRenderbuffer(GL_RENDERBUFFER, old);
      System.out.println("[Astral] " + w + "x" + h + " MSAA4=" + multisample);
    }
  }

  public static void draw(GameRenderer renderer, Matrix4f projection, int tick, boolean gentle) {
    if (fault) return;
    if (!objects.isEmpty()) prune(tick);
    if (objects.isEmpty() && vao != 0) return;
    var target = renderer.mainRenderTarget();
    if (!(target.getColorTexture() instanceof GlTexture color)
        || !(target.getDepthTexture() instanceof GlTexture depth)) return;
    var cam = renderer.gameRenderState().levelRenderState.cameraRenderState;
    eye = cam.pos;
    clip = new Matrix4f(projection).mul(cam.viewRotationMatrix);
    now = System.nanoTime();
    t = (now - epoch) / 1e9f;
    gentle |= Rite.soft;
    brightness = gentle ? .64f : 1;
    mesh.clear();
    fieldCount = 0;
    massCount = 0;
    coreCount = 0;
    Relics.clear();
    try (var save = new Vision.State()) {
      prepare(target.width, target.height);
      boolean preheat = objects.isEmpty();
      if (preheat) {
        tri(eye.add(Z), eye.add(X), eye.add(UP), LUX, 0, 0);
        Relics.put("link", eye.add(Z.scale(9)), X, UP, Z, 1, LUX, 1, false);
      }
      crossing = 0;
      passing = 0;
      passGold = false;
      blades = 0;
      strikes = 0;
      Mantle.seals = Mantle.bursts = 0;
      Omen.begin();
      for (Trace s : objects.values()) if (s.g.kind() == 3 && !s.gone) blades++;
      complexity = objects.size();
      for (Trace s : objects.values())
        if (s.g.kind() >= 2 && s.g.kind() <= 6 && s.g.kind() != 3) render(s);
      for (Trace s : objects.values())
        if (s.g.kind() == Figure.KIND) render(s);
      for (Trace s : objects.values())
        if (s.g.kind() >= 10 && s.g.kind() != Figure.KIND) render(s);
      for (Trace s : objects.values()) if (s.g.kind() == 1 || s.g.kind() == 3) render(s);
      if (mesh.position() == 0 && fieldCount == 0 && crossing == 0 && Relics.none()) return;
      glViewport(0, 0, width, height);
      buffer(outFb, color.glId(), 0);
      buffer(copyFb, copy, 0);
      glBindFramebuffer(GL_READ_FRAMEBUFFER, outFb);
      glBlitFramebuffer(0, 0, width, height, 0, 0, width, height, GL_COLOR_BUFFER_BIT, GL_NEAREST);
      buffer(fb, ink, 0);
      if (multisample) {
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, smoothFb);
        glEnable(GL_MULTISAMPLE);
      } else glFramebufferRenderbuffer(GL_DRAW_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_RENDERBUFFER, depths);
      if (preheat) glViewport(0, 0, 4, 4);
      Vision.bind(2, depth.glId());
      glClearBufferfv(GL_COLOR, 0, new float[] {0, 0, 0, 0});
      Vision.bind(3, Vision.ink);
      var inverse = new Matrix4f(clip).invert();
      int src = glGetInteger(GL_BLEND_SRC_RGB),
          dst = glGetInteger(GL_BLEND_DST_RGB),
          sa = glGetInteger(GL_BLEND_SRC_ALPHA),
          da = glGetInteger(GL_BLEND_DST_ALPHA);
      glDepthMask(false);
      glEnable(GL_BLEND);
      glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
      Relics.draw(Relics.behind, clip, inverse, cam.viewRotationMatrix, width, height, t, brightness);
      glBindVertexArray(vao);
      glBindBuffer(GL_ARRAY_BUFFER, vbo);
      mesh.flip();
      glBufferData(GL_ARRAY_BUFFER, mesh, GL_STREAM_DRAW);
      glUseProgram(geometry);
      glUniform1i(glGetUniformLocation(geometry, "depthMap"), 2);
      glUniform1i(glGetUniformLocation(geometry, "ink"), 3);
      glUniform1i(glGetUniformLocation(geometry, "masses"), massCount);
      glUniform4fv(glGetUniformLocation(geometry, "mass"), masses);
      glUniform4fv(glGetUniformLocation(geometry, "low"), lows);
      glUniform4fv(glGetUniformLocation(geometry, "high"), highs);
      glUniform1i(glGetUniformLocation(geometry, "cores"), coreCount);
      glUniform4fv(glGetUniformLocation(geometry, "core"), cores);
      glUniform4fv(glGetUniformLocation(geometry, "coreLow"), coreLows);
      glUniform4fv(glGetUniformLocation(geometry, "coreHigh"), coreHighs);
      glUniform4fv(glGetUniformLocation(geometry, "nearLow"), nearLow);
      glUniform4fv(glGetUniformLocation(geometry, "nearHigh"), nearHigh);
      glUniform2f(glGetUniformLocation(geometry, "extent"), width, height);
      glUniform1f(glGetUniformLocation(geometry, "t"), t);
      glUniformMatrix4fv(glGetUniformLocation(geometry, "vp"), false, clip.get(transform));
      glUniformMatrix4fv(glGetUniformLocation(geometry, "viewRay"), false, inverse.get(transform));
      glDrawArrays(GL_TRIANGLES, 0, mesh.remaining() / 7);
      Relics.draw(Relics.before, clip, inverse, cam.viewRotationMatrix, width, height, t, brightness);
      glDisable(GL_BLEND);
      glBlendFuncSeparate(src, dst, sa, da);
      if (multisample) {
        glDisable(GL_MULTISAMPLE);
        glBindFramebuffer(GL_READ_FRAMEBUFFER, smoothFb);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, fb);
        glBlitFramebuffer(
            0, 0, width, height, 0, 0, width, height, GL_COLOR_BUFFER_BIT, GL_NEAREST);
      }
      // Warm the actual post shader while loading the world. Discard the warmup render.
      if (preheat) {
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, copyFb);
        Vision.bind(0, color.glId());
      } else {
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, outFb);
        Vision.bind(0, copy);
        // A bent sky is squeezed into thin arcs, which need the smaller images.
        if (massCount > 0) glGenerateMipmap(GL_TEXTURE_2D);
      }
      Vision.bind(1, ink);
      glGenerateMipmap(GL_TEXTURE_2D);
      Vision.bind(2, depth.glId());
      glUseProgram(resolve);
      glUniform1i(glGetUniformLocation(resolve, "scene"), 0);
      glUniform1i(glGetUniformLocation(resolve, "fx"), 1);
      glUniform1i(glGetUniformLocation(resolve, "zmap"), 2);
      glUniform1i(glGetUniformLocation(resolve, "count"), fieldCount);
      glUniform4fv(glGetUniformLocation(resolve, "centers"), lenses);
      glUniform4fv(glGetUniformLocation(resolve, "kinds"), shapes);
      glUniform4fv(glGetUniformLocation(resolve, "origin"), origins);
      glUniform4fv(glGetUniformLocation(resolve, "axis"), planes);
      glUniform4fv(glGetUniformLocation(resolve, "extra"), extras);
      glUniform4fv(glGetUniformLocation(resolve, "low"), lows);
      glUniform4fv(glGetUniformLocation(resolve, "high"), highs);
      glUniform1i(glGetUniformLocation(resolve, "ink"), 3);
      glUniformMatrix4fv(glGetUniformLocation(resolve, "viewRay"), false, inverse.get(transform));
      glUniformMatrix4fv(glGetUniformLocation(resolve, "vp"), false, clip.get(transform));
      glUniform4fv(glGetUniformLocation(resolve, "wash"), washes);
      glUniform1i(glGetUniformLocation(resolve, "passing"), passing);
      int own = passGold ? Mantle.SUN : Figure.one(passWhole) ? Figure.tone(passWhole).main : Lineage.HUE[passing];
      glUniform3f(
          glGetUniformLocation(resolve, "passHue"),
          (own >> 16 & 255) / 255f,
          (own >> 8 & 255) / 255f,
          (own & 255) / 255f);
      glUniform1f(glGetUniformLocation(resolve, "dash"), (float) crossing);
      glUniform1f(glGetUniformLocation(resolve, "t"), t);
      glUniform1f(glGetUniformLocation(resolve, "gentle"), gentle ? .22f : 1);
      glDrawArrays(GL_TRIANGLES, 0, 3);
      buffer(outFb, 0, 0);
    } catch (Throwable e) {
      fault = true;
      e.printStackTrace();
    }
  }

  static void lens(
      Vec3 p,
      double radius,
      int kind,
      double strength,
      double aspect,
      double tilt,
      Vec3 dir,
      double age) {
    if (fieldCount >= 12) return;
    Vec3 q = p.subtract(eye);
    Vector4f u = clip.transform(new Vector4f((float) q.x, (float) q.y, (float) q.z, 1));
    if (radius < .008
        || strength < .003
        || u.w < .22
        || abs(u.x) > u.w + radius * 2
        || abs(u.y) > u.w + radius * 2) return;
    int n = fieldCount++ * 4;
    origins[n] = (float) q.x;
    origins[n + 1] = (float) q.y;
    origins[n + 2] = (float) q.z;
    origins[n + 3] = (float) radius;
    planes[n] = (float) dir.x;
    planes[n + 1] = (float) dir.y;
    planes[n + 2] = (float) dir.z;
    planes[n + 3] = (float) age;
    lenses[n] = u.x / u.w * .5f + .5f;
    lenses[n + 1] = u.y / u.w * .5f + .5f;
    lenses[n + 2] = (float) (radius * heightFov() / u.w);
    lenses[n + 3] = u.z / u.w;
    shapes[n] = kind;
    shapes[n + 1] = (float) strength;
    shapes[n + 2] = (float) aspect;
    shapes[n + 3] = (float) tilt;
    extras[n] = extras[n + 1] = extras[n + 2] = extras[n + 3] = 0;
    washes[n] = (hue >> 16 & 255) / 255f;
    washes[n + 1] = (hue >> 8 & 255) / 255f;
    washes[n + 2] = (hue & 255) / 255f;
    washes[n + 3] = gilded ? -1f - (float)wash : (float) wash;
  }

  /** Everything drawn until wash(0) takes part of its colour from this skill. */
  static void wash(int skill, double share) {
    hue = Lineage.HUE[skill];
    hueRim = Lineage.RIM[skill];
    wash = skill == 0 ? 0 : share;
    dyed = -1;
  }

  /** The same brightness in the borrowed colour. Highlights stay light. */
  static int dye(int color) {
    if (color == dyed) return dye;
    dyed = color;
    double light = (.30 * (color >> 16 & 255) + .55 * (color >> 8 & 255) + .15 * (color & 255)) / 255;
    int full = light < .72 ? mix(0, hue, light / .72) : mix(hue, hueRim, (light - .72) / .28);
    return dye = mix(color, full, wash);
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
    if (mesh.remaining() < 7) return;
    if (wash > 0) color = dye(color);
    if (gilded) color = Mantle.gild(color);
    double x = p.x - eye.x, y = p.y - eye.y, z = p.z - eye.z, d = x * x + y * y + z * z;
    if (d < shy * shy) alpha *= ease((sqrt(d) - .3) / (shy - .3));
    float g = (float) (gain * brightness * exposure / 255.);
    mesh.put((float) x).put((float) y).put((float) z);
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

  // A line of any length is one mitred strip. Loose quads would show teeth at every joint.
  static final Vec3[] line = new Vec3[128];
  static final double[] wide = new double[128], veil = new double[128];
  static int links;

  static void link(Vec3 p, double half, double alpha) {
    if (links == line.length || links > 0 && p.distanceToSqr(line[links - 1]) < 1e-9) return;
    line[links] = p;
    wide[links] = half;
    veil[links++] = alpha;
  }

  static void patch(
      Vec3 a,
      Vec3 b,
      Vec3 c,
      Vec3 d,
      int color,
      double fa,
      double fb,
      double fc,
      double fd,
      double gain) {
    vertex(a, color, fa, gain);
    vertex(b, color, fb, gain);
    vertex(c, color, fc, gain);
    vertex(c, color, fc, gain);
    vertex(d, color, fd, gain);
    vertex(a, color, fa, gain);
  }

  /** Draws the collected line, optionally with a feathered glow of the given width around it. */
  static void weave(int color, double gain, int halo, double spread, double glow) {
    int n = links;
    links = 0;
    if (n < 2 || mesh.remaining() < 126 * n) return;
    boolean loop = n > 3 && line[0].distanceToSqr(line[n - 1]) < 1e-6;
    Vec3 last = null, before = null;
    for (int i = 0; i < n; i++) {
      Vec3 p = line[i],
          from = i > 0 ? line[i - 1] : loop ? line[n - 2] : p,
          to = i < n - 1 ? line[i + 1] : loop ? line[1] : p;
      Vec3 side = unit(to.subtract(from).cross(eye.subtract(p)), last == null ? UP : last);
      if (last != null && side.dot(last) < 0) side = side.scale(-1);
      if (i > 0) {
        Vec3 q = line[i - 1];
        double w = wide[i], v = wide[i - 1], a = veil[i], b = veil[i - 1];
        Vec3 pl = p.add(side.scale(w)), pr = p.subtract(side.scale(w));
        Vec3 ql = q.add(before.scale(v)), qr = q.subtract(before.scale(v));
        patch(pl, ql, qr, pr, color, a, b, b, a, gain);
        if (glow > 0) {
          double e = spread * min(1, w * 60), f = spread * min(1, v * 60);
          a *= glow;
          b *= glow;
          patch(pl, ql, ql.add(before.scale(f)), pl.add(side.scale(e)), halo, a, b, 0, 0, gain);
          patch(
              pr,
              qr,
              qr.subtract(before.scale(f)),
              pr.subtract(side.scale(e)),
              halo,
              a,
              b,
              0,
              0,
              gain);
        }
      }
      last = before = side;
    }
  }

  static void weave(int color, double gain) {
    weave(color, gain, color, 0, 0);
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
    steps = min(steps, line.length - 1);
    for (int j = 0; j <= steps; j++)
      link(p.add(polar(x, y, from + j * span / steps, r)), width, alpha);
    weave(c, 1.65);
  }

  static void ring(Vec3 p, Vec3 x, Vec3 y, double radius, double thickness, int c, double alpha) {
    arc(p, x, y, radius, 0, TAU, thickness, c, alpha, radius > 2 ? 80 : 48);
  }

  static double ease(double x) {
    x = clamp1(x);
    return x * x * (3 - 2 * x);
  }

  static double hash(double k) {
    double s = sin(k * 91.371 + 3.5) * 41452.58;
    return s - floor(s);
  }

  static Vec3 right(Vec3 p) {
    return unit(eye.subtract(p).cross(UP), X);
  }

  static Vec3 rise(Vec3 p, Vec3 x) {
    return unit(x.cross(eye.subtract(p)), UP);
  }

  // Feathered edge, with a separate metal and light falloff on the two sides.
  static void ribbon(
      Vec3 a, Vec3 b, Vec3 c, Vec3 d, int front, int back, double f, double g, double l) {
    if (mesh.remaining() < 42) return;
    vertex(a, front, f, l);
    vertex(b, front, f, l);
    vertex(c, back, g, 1);
    vertex(c, back, g, 1);
    vertex(d, back, g, 1);
    vertex(a, front, f, l);
  }

  /** A ribbon divided across its width, for the places where a singularity can bend it. */
  static void sheet(
      Vec3 a,
      Vec3 b,
      Vec3 c,
      Vec3 d,
      int front,
      int back,
      double f,
      double g,
      double l,
      double[] cuts) {
    if (mesh.remaining() < 42 * cuts.length) return;
    for (int k = 1; k < cuts.length; k++) {
      double u = cuts[k - 1], v = cuts[k];
      int near = mix(front, back, u), away = mix(front, back, v);
      double o = f + (g - f) * u, q = f + (g - f) * v, m = l + (1 - l) * u, n = l + (1 - l) * v;
      Vec3 a1 = a.lerp(d, u), b1 = b.lerp(c, u), a2 = a.lerp(d, v), b2 = b.lerp(c, v);
      vertex(a1, near, o, m);
      vertex(b1, near, o, m);
      vertex(b2, away, q, n);
      vertex(b2, away, q, n);
      vertex(a2, away, q, n);
      vertex(a1, near, o, m);
    }
  }

  /** Cuts from 0 to 1 between a and b, finest where the line of sight through a mass passes. */
  static double[] crowd(Vec3 a, Vec3 b, Vec3 mass, double least, int parts) {
    double at = .5, grain = 1e3; // Without a mass the cuts are even.
    if (mass != null) {
      Vec3 from = beside(a, mass), way = beside(b, mass).subtract(from);
      double width = max(.001, way.length());
      at = clamp1(-from.dot(way) / (width * width));
      grain = max(least, from.add(way.scale(at)).length() / width);
    }
    double[] cuts = new double[parts + 1];
    double lo = wane(-at / grain), hi = wane((1 - at) / grain);
    for (int k = 1; k < parts; k++) cuts[k] = at + grain * sinh(lo + (hi - lo) * k / parts);
    cuts[parts] = 1;
    return cuts;
  }

  /** The inverse of sinh. */
  static double wane(double v) {
    return signum(v) * log(abs(v) + sqrt(v * v + 1));
  }

  /** How far the line of sight to p passes from the singularity. */
  static Vec3 beside(Vec3 p, Vec3 mass) {
    Vec3 q = p.subtract(eye), c = mass.subtract(eye);
    return q.scale(c.lengthSqr() / max(.001, q.dot(c))).subtract(c);
  }

  static int mix(int a, int b, double u) {
    int c = 0;
    for (int k = 0; k < 24; k += 8) {
      int from = a >> k & 255, to = b >> k & 255;
      c |= (int) round(from + (to - from) * u) << k;
    }
    return c;
  }

  static void kite(Vec3 p, Vec3 u, Vec3 v, int enamel, int rim, double a) {
    Vec3 left = p.subtract(v), right = p.add(v), top = p.add(u), foot = p.subtract(u);
    tri(top, left, foot, enamel, a, .83);
    tri(top, right, foot, rim, a, 1.44);
    taper(left, top, v.length() * .10, .001, LUX, .96 * a, 1.8);
    taper(right, foot, v.length() * .11, .001, rim, .96 * a, 1.8);
  }

  static void star(Vec3 p, double r, int c, double a) {
    Vec3 x = right(p), y = rise(p, x);
    for (int i = 0; i < 4; i++) {
      double u = i * PI * .5;
      taper(
          p, p.add(polar(x, y, u, r * (i % 2 == 0 ? 1.5 : .88))), r * .056, .0005, c, a * .76, 2.3);
      taper(p, p.add(polar(x, y, u, r * .49)), r * .113, .001, LUX, a, 2.2);
    }
  }

  static void inlay(
      Vec3 p, Vec3 x, Vec3 y, double r, double w, int n, double ang, double a, int color) {
    for (int j = 0; j < n; j++) {
      double u = ang + j * TAU / n;
      Vec3 at = polar(x, y, u, r);
      Vec3 v = polar(x, y, u + PI / 2, w * .38);
      kite(p.add(at), at.scale(w / r), v, AMBER, color, a);
    }
  }

  static void trail(Trace s, Vec3 p, double a, double scale, int color, boolean cut) {
    if (s.samples == 0 || a < .015) return;
    int count = min(s.samples, complexity > 170 ? 3 : cut ? 4 : 6);
    double reach = min(cut ? 6. : 4.85, p.distanceTo(s.trail[count - 1]) + .002), len = 0;
    link(p, scale * .128, a * .72);
    Vec3 prev = p;
    for (int i = 0; i < count; i++) {
      Vec3 end = s.trail[i];
      double dist = end.distanceTo(prev);
      if (dist < .01) continue;
      double f = clamp1(1 - (len += dist) / reach);
      link(end, scale * f * .128, a * f * .72);
      prev = end;
      if (f < .01) break;
    }
    weave(LUX, 1.62, color, scale, .55);
  }

  // A diamond cross section, dark fuller, gold guard and inlaid grip. Keep a visible edge
  // even if an approaching sword is almost parallel to the camera ray.
  static void sword(
      Trace s,
      Vec3 p,
      Vec3 dir,
      double a,
      int gen,
      boolean held,
      double distance,
      double age,
      double off) {
    int tint = gen == 0 ? 0xffbe41 : gen == 1 ? 0xffc057 : gen == 2 ? 0x71cfff : 0x9dabff;
    boolean plain = s.one || Lineage.pure(s.chain);
    if (s.one) tint = Figure.tone(s.g.whole()).hue[min(15, 4 + 4 * gen)];
    else if (!plain) tint = Lineage.HUE[Lineage.parent(s.chain)];
    double l = (gen == 0 ? 1.17 : gen == 1 ? .85 : gen == 2 ? .70 : .59) * min(1., distance * .59);
    if (held && gen > 0) l *= .96 + .10 * hash(s.g.id() + 1);
    double unveil = held ? (.21 + .79 * ease((age - .21 * hash(s.g.id())) / 3.6)) : 1.;
    Vec3 n = unit(eye.subtract(p), X);
    Vec3 x = unit(dir.cross(n), right(p));
    if (!held)
      if (plain) trail(s, p, a, l * (gen == 0 ? .105 : .076), tint, false);
      else Lineage.wake(s.chain, s.trail, s.samples, p, dir, l, a, blades < 40 && distance < 34);
    if (off > 0) return;
    Vec3 z = unit(dir.cross(x), UP);
    x = polar(x, z, .20 + .43 * sin(s.g.id() * 2.412 + (held ? 0 : t * 1.4)), 1);
    z = unit(dir.cross(x), UP);
    double h = l * unveil;
    if (held) p = p.subtract(dir.scale(l * (1 - unveil) * .38));
    Vec3 tip = p.add(dir.scale(.92 * h)),
        heel = p.subtract(dir.scale(.40 * h)),
        pom = p.subtract(dir.scale(.85 * h));
    Vec3 mid = p.subtract(dir.scale(.14 * h));
    if (distance > 47 || complexity > 180 || mesh.remaining() < 3300) {
      taper(heel, tip, .082 * l, .002, tint, a, 1.85);
      taper(pom, heel, .026 * l, .032 * l, GOLD, a, 1.35);
      ray(heel.add(x.scale(.21 * l)), heel.subtract(x.scale(.21 * l)), .02 * l, GOLD, a);
      return;
    }
    Vec3 ridge = mid.add(z.scale(.061 * l)), base = heel.add(z.scale(.045 * l));
    // Near the eye the lines become finer and the faces carry the light instead.
    double e = .22 + .78 * ease((distance - .8) / 7.);
    boolean fine = distance < 15 && blades < 90;
    bar(pom, heel, .031 * l, .045 * l, 0x2a3a66, 0x04060f, a, 1.1);
    for (int k = -1; k <= 1; k += 2) {
      Vec3 out = x.scale(k),
          wing = x.scale(k * l),
          shoulder = mid.add(wing.scale(.113)),
          root = heel.add(wing.scale(.07));
      // Alternating enamel and polished planes retain the sword's contour in a full volley.
      int low = k == 1 ? 0x263a60 : 0x05060f, high = k == 1 ? 0x86a2ca : 0x1a2547;
      facet(shoulder, tip, ridge, low, k == 1 ? 0xd9ecff : 0x4d70a4, high, a, 1.);
      facet(
          shoulder,
          root,
          base,
          low,
          k == 1 ? 0x5b6f92 : 0x141a30,
          k == 1 ? 0xc3d0e2 : 0x3d4d72,
          a,
          .98);
      facet(base, ridge, shoulder, k == 1 ? 0xc3d0e2 : 0x3d4d72, high, low, a, .98);
      hem(shoulder, tip, out, .018 * l * e, fine ? .062 * l : 0, tint, a, 1.35);
      hem(root, shoulder, out, .015 * l * e, fine ? .062 * l : 0, tint, a, 1.32);
      Vec3 guard = heel.add(wing.scale(.19)).subtract(dir.scale(.038 * h));
      Vec3 spur = heel.add(wing.scale(.35)).add(dir.scale(.22 * h));
      Vec3 knot = heel.add(wing.scale(.19)).add(dir.scale(.065 * h));
      facet(heel, guard, knot, 0x4e260b, AMBER, GOLD, a, 1.05);
      facet(knot, guard, spur, 0x8a4a16, GOLD, LUX, a, 1.4);
      bar(heel, guard, .042 * l, .024 * l, GOLD, 0x6b3510, a, 1.3);
      bar(guard, spur, .027 * l * (.45 + .55 * e), .001, LUX, AMBER, a, 1.6);
      taper(root, knot, .024 * l * e, .009 * l * e, LUX, a, 1.45);
      bar(
          knot,
          knot.add(wing.scale(.055)).add(dir.scale(.23 * h)),
          .021 * l,
          0,
          LUX,
          AMBER,
          a,
          1.3);
      taper(
          pom.add(wing.scale(.024)),
          heel.add(wing.scale(.036)),
          .008 * l * e,
          .013 * l * e,
          GOLD,
          a,
          1.6);
    }
    taper(base, ridge, .022 * l * e, .02 * l * e, GOLD, a, 1.23);
    taper(ridge, tip, .019 * l * e, .001, gen > 1 ? OPAL : LUX, a, 1.43);
    gem(heel.add(n.scale(.06 * l)), dir.scale(.135 * l), x.scale(.067 * l), 0x1a2260, OPAL, a);
    gem(pom, dir.scale(.108 * l), x.scale(.046 * l), 0x6b3510, LUX, a);
    if(fine) Regalia.hilt(heel,tip,x,dir,n,l,a,gen,age);
    if (fine) sheen(heel, tip, x, l, (t * .62 + hash(s.g.id() + 7)) % 1.7 - .15, a * .85);
    if (held) {
      Vec3 tail = pom.subtract(dir.scale((.28 + hash(s.g.id()) * .48) * l));
      taper(pom, tail, .012 * l * e, 0, tint, .7 * a, 1.25);
      if (gen == 0 && blades < 100) {
        ring(heel, x, z, .23 * l, .009 * l * e, GOLD, a * .8);
        star(pom, .10 * l, tint, a);
      }
    } else {
      for (int k = 0; k < 5; k++)
        link(
            pom.subtract(dir.scale(.425 * k * l)),
            .026 * l * e * (1 - k / 4.),
            .63 * a * (1 - k / 4.));
      weave(GOLD, 1.42, tint, .07 * l, .5);
    }
  }

  // Three colours over one face. A flat face looks like paper when it passes near the eye.
  static void facet(Vec3 a, Vec3 b, Vec3 c, int ca, int cb, int cc, double alpha, double gain) {
    if (mesh.remaining() < 21) return;
    vertex(a, ca, alpha, gain);
    vertex(b, cb, alpha, gain);
    vertex(c, cc, alpha, gain);
  }

  /** Like taper, but lit from one side, so the strip looks round. */
  static void bar(
      Vec3 a, Vec3 b, double r, double end, int lit, int dark, double alpha, double gain) {
    Vec3 side = unit(b.subtract(a).cross(eye.subtract(a)), UP);
    if (side.y < 0) side = side.scale(-1);
    Vec3 au = a.add(side.scale(r)), ad = a.subtract(side.scale(r));
    Vec3 bu = b.add(side.scale(end)), bd = b.subtract(side.scale(end));
    facet(au, bu, bd, lit, lit, dark, alpha, gain);
    facet(bd, ad, au, dark, dark, lit, alpha, gain);
  }

  /** A sharp edge whose light falls off to the outside. */
  static void hem(
      Vec3 a, Vec3 b, Vec3 out, double w, double spread, int color, double alpha, double gain) {
    taper(a, b, w, w * .15, color, alpha, gain);
    if (spread > 0 && mesh.remaining() >= 42)
      patch(
          a,
          b,
          b.add(out.scale(spread * .35)),
          a.add(out.scale(spread)),
          color,
          alpha * .5,
          alpha * .34,
          0,
          0,
          gain);
  }

  static void gem(Vec3 p, Vec3 u, Vec3 v, int dark, int light, double a) {
    Vec3 left = p.subtract(v), right = p.add(v), top = p.add(u), foot = p.subtract(u);
    Vec3 table = p.add(u.scale(.18)).add(v.scale(.12));
    facet(top, left, table, light, dark, light, a, 1.2);
    facet(left, foot, table, dark, dark, light, a, .9);
    facet(foot, right, table, dark, light, light, a, 1.05);
    facet(right, top, table, light, light, light, a, 1.35);
  }

  /** A slanted reflection that travels from the hilt to the point. */
  static void sheen(Vec3 heel, Vec3 tip, Vec3 x, double l, double u, double a) {
    if (u < -.1 || u > 1.05 || mesh.remaining() < 84) return;
    Vec3[] left = new Vec3[3], right = new Vec3[3];
    for (int k = 0; k < 3; k++) {
      double v = clamp1(u + .075 * (k - 1)), w = clamp1(v + .10);
      left[k] = heel.lerp(tip, v).subtract(x.scale(l * (v < .2 ? .07 + .21 * v : .14 * (1 - v))));
      right[k] = heel.lerp(tip, w).add(x.scale(l * (w < .2 ? .07 + .21 * w : .14 * (1 - w))));
    }
    a *= sin(PI * clamp1((u + .1) / 1.15));
    patch(left[1], right[1], right[0], left[0], OPAL, a, a, 0, 0, 1.7);
    patch(left[1], right[1], right[2], left[2], OPAL, a, a, 0, 0, 1.7);
  }

  static void slash(
      Trace s, Vec3 p, Vec3 dir, double r, double a, boolean orbit, double age, double off) {
    Vec3 axis = unit(dir.cross(UP), X), up = unit(axis.cross(dir), UP);
    double theta = orbit ? .20 : ((s.g.id() & 1) == 0 ? 1 : -1) * (.40 + .18 * hash(s.g.id()));
    Vec3 x = polar(axis, up, theta, 1), y = polar(axis, up, theta + PI * .5, 1);
    a *= 1 - ease(off / 4.);
    double f = r * (orbit ? 1.04 : 1.39);
    // Keep a short rip at a fixed point on the actual trajectory after the
    // blade leaves. Moving the camera changes the projected cut and its depth.
    if(!orbit&&complexity<96&&fieldCount<10){
      if(s.wake==null&&age>=1.48&&age<4.5&&p.distanceToSqr(eye)>12){
        s.wake=p;s.wakeAxis=x;s.cutTime=now;
      }
      if(s.wake!=null){
        double u=(now-s.cutTime)*1e-9/.49;
        if(u<1.){
          double power=(1.-ease((u-.11)/.89))*ease(u/.16)*clear(s.wake,f);
          lens(s.wake,f*1.4,10,power,u,0,s.wakeAxis,age);
        }
      }
    }
    // This light is flat. The lens of a singularity can not bend it, so it fades there.
    if(a<.006)return;
    double open = orbit ? 0 : clear(p, f);
    lens(p, f, 1, a * open, 0, theta, x, age);
    Vec3 tail = dir.scale(-r * (orbit ? .61 : 1.12));
    // A singularity can wrap the cut around itself. That takes small faces near its axis.
    Vec3 pole = orbit || bends(p, f) ? pole(p) : null;
    int steps = pole != null ? 96 : distanceLOD(p) ? 22 : 48, parts = pole != null ? 8 : 1;
    double[] cuts = crowd(p.subtract(x.scale(f)), p.add(x.scale(f)), pole, .02, steps);
    Vec3[] edge = new Vec3[steps + 1], back = new Vec3[steps + 1];
    Vec3[] mist = new Vec3[steps + 1], foil = new Vec3[steps + 1];
    double[] mass = new double[steps + 1];
    double least = 1e9;
    int middle = 0;
    for (int j = 0; j <= steps; j++) {
      double v = 2 * cuts[j] - 1, m = 1 - v * v;
      mass[j] = m;
      edge[j] = p.add(x.scale(v * f)).add(tail.scale(v * v)).add(y.scale(f * (.23 * m - .08)));
      back[j] = edge[j].subtract(y.scale(f * m * .19)).add(tail.scale(.54 * m));
      mist[j] = back[j].add(tail.scale(1.5 * m)).subtract(y.scale(.20 * m));
      foil[j] = edge[j].add(y.scale(.19 * m));
      double miss = pole == null ? 1e9 : beside(edge[j], pole).length();
      if (miss < least) {
        least = miss;
        middle = j;
      }
    }
    double[] haze = crowd(back[middle], mist[middle], pole, .05, parts),
        gap = crowd(edge[middle], back[middle], pole, .05, parts),
        shine = crowd(edge[middle], foil[middle], pole, .05, parts);
    for (int j = 1; j <= steps; j++) {
      int i = j - 1;
      sheet(back[j], back[i], mist[i], mist[j], 0x2a87c4, INDIGO, a * .52, 0, 1.08, haze);
      // Negative opacity: another sky is seen through the cut.
      sheet(edge[j], edge[i], back[i], back[j], 0x05081a, 0x0a1f42, -a * .985, -a * .96, .5, gap);
      sheet(edge[j], edge[i], foil[i], foil[j], OPAL, SEA, a * .76, 0, 1.55, shine);
      if (j % 4 == 1 && pole == null)
        taper(
            edge[j],
            edge[j].add(tail.scale(mass[j] * (1.1 + .76 * hash(j)))),
            .015 * mass[j],
            0,
            OPAL,
            a * .62,
            1.45);
    }
    // Two fainter edges remain where the blade has just been.
    if (open > .01 && age > .4)
      for (int k = 2; k > 0; k--) {
        Vec3 lag = dir.scale(-.62 * k * min(1, age));
        for (int j = 0; j <= steps; j++)
          link(edge[j].add(lag), .012 * sqrt(mass[j]), a * .42 / k * mass[j] * open);
        weave(k == 1 ? SEA : INDIGO, 1.5);
      }
    for (int j = 0; j <= steps; j++) link(back[j], .016 * sqrt(mass[j]), a * .92);
    weave(SEA, 1.95, SEA, .045, .30);
    for (int j = 0; j <= steps; j++) link(edge[j], .029 * sqrt(mass[j]), a);
    weave(LUX, 2.38, OPAL, .05, .45);
    if(open>.03)Regalia.shear(p,dir,x,y,f,a*open,age);
    if (!orbit) trail(s, p, a * .45 * open, .18, SEA, true);
    star(p.add(y.scale(.15 * f)), .22, OPAL, a);
    if (s.chain.length > 1 && !s.one) {
      double share = wash;
      wash = 0; // the echoes show their own colours
      Lineage.echoes(s.chain, p, dir, x, y, f, r, a * max(open, orbit ? 1 : 0), age, orbit);
      wash = share;
    }
  }

  static boolean distanceLOD(Vec3 p) {
    return p.distanceToSqr(eye) > 36 * 36 || complexity > 160;
  }

  // Reach of the bent light in Schwarzschild radii, as in refraction.frag.
  static final double REACH = 12;

  /** Distance to the nearest solid block along a direction. */
  static double open(Vec3 p, Vec3 dir, double far) {
    return p.distanceTo(hit(p, dir, far).getLocation());
  }

  static net.minecraft.world.phys.BlockHitResult hit(Vec3 p, Vec3 dir, double far) {
    return net.minecraft.client.Minecraft.getInstance()
        .level
        .clip(
            new net.minecraft.world.level.ClipContext(
                p,
                p.add(dir.scale(far)),
                net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE,
                net.minecraft.world.phys.shapes.CollisionContext.empty()));
  }

  static final double FREE = -1e9;

  /** The top of the block on the way from the eye to q, or FREE. */
  static double stopped(Vec3 q, double spare) {
    double far = q.distanceTo(eye);
    if (far < .3) return FREE;
    var h = hit(eye, q.subtract(eye).scale(1 / far), far);
    return h.getLocation().distanceTo(eye) > far - spare ? FREE : h.getBlockPos().getY() + 1;
  }

  /** What stands between the eye and a part of a space around p, the j-th place of a disc of this size: the top of a block, or FREE. */
  static double bare(Vec3 p, Vec3 low, Vec3 high, double size, int j) {
    Vec3 x = unit(p.subtract(eye).cross(UP), X), y = unit(x.cross(p.subtract(eye)), UP);
    Vec3 q = polar(x, y, j * 2.39996, size * sqrt((j * 7 % 13 + .5) / 13));
    q = new Vec3(max(low.x + .2, min(high.x - .2, q.x)), max(low.y + .2, min(high.y - .2, q.y)), max(low.z + .2, min(high.z - .2, q.z))).add(p);
    return stopped(q, .3);
  }

  /** The caster can stand inside of a creature after a dash. Then this one hides nothing either. */
  static void nearby(Vec3 to, double t) {
    if (t - nearAt > 0 && t - nearAt < .5) return;
    double far = 4.2;
    Vec3 low = new Vec3(-open(eye, X.reverse(), far), -open(eye, UP.reverse(), far), -open(eye, Z.reverse(), far)),
        high = new Vec3(open(eye, X, far), open(eye, UP, far), open(eye, Z, far)),
        ahead = unit(to.subtract(eye), Z).scale(1.5);
    for (int j = t - nearAt > 5 || t < nearAt ? 15 : 3; j > 0; j--) {
      Vec3 x = unit(ahead.cross(UP), X), y = unit(x.cross(ahead), UP), q = ahead.add(polar(x, y, (t * 7 + j) * 2.39996, 1.4 * hash(t * 3 + j))).scale(1.2);
      q = new Vec3(max(low.x + .1, min(high.x - .1, q.x)), max(low.y + .1, min(high.y - .1, q.y)), max(low.z + .1, min(high.z - .1, q.z)));
      double top = stopped(eye.add(q), .05);
      if (top == FREE) continue;
      if (top > eye.y - .3) nearShut = t;
      else if (top > nearStep || t - nearStepped > 10) {
        nearStep = top;
        nearStepped = t;
      }
    }
    if (t < nearAt) nearShut = nearStepped = 0;
    nearAt = t;
    double[] v = {low.x, t - nearStepped < 12 ? max(low.y, nearStep + .1 - eye.y) : low.y, low.z, t - nearShut > 8 ? far : 0},
        w = {high.x, high.y, high.z, 0};
    for (int i = 0; i < 4; i++) {
      nearLow[i] = (float) v[i];
      nearHigh[i] = (float) w[i];
    }
  }

  /** Lets the light of a figure show through the creatures that stand inside of it, but not through walls or the floor. */
  static void shine(Vec3 p, Vec3 low, Vec3 high, double reach, double strength) {
    if (coreCount * 4 >= cores.length || strength < .01) return;
    int n = coreCount++ * 4;
    Vec3 q = p.subtract(eye);
    double[] at = {q.x, q.y, q.z, strength}, a = {low.x, low.y, low.z, reach}, b = {high.x, high.y, high.z, 0};
    for (int i = 0; i < 4; i++) {
      cores[n + i] = (float) at[i];
      coreLows[n + i] = (float) a[i];
      coreHighs[n + i] = (float) b[i];
    }
  }

  /** How far the outline of a caught creature extends from the centre, in blocks. */
  static double caught(Trace s, Vec3 p) {
    double size = 0, room = 5;
    double dt = min(.1, (now - s.eased) * 1e-9);
    s.eased = now;
    var mc = net.minecraft.client.Minecraft.getInstance();
    if (mc.level != null) {
      if (s.low == null) {
        s.low =
            new Vec3(-open(p, X.reverse(), 5), -open(p, UP.reverse(), 5), -open(p, Z.reverse(), 5));
        s.high = new Vec3(open(p, X, 5), open(p, UP, 5), open(p, Z, 5));
      }
      for (int k = 0; k < 3; k++) {
        Vec3 q =
            p.add(0, k == 0 ? -min(1, -s.low.y - .1) : k == 1 ? 0 : min(1.9, s.high.y - .1), 0);
        double near = q.distanceTo(eye), far = open(q, unit(q.subtract(eye), Z), 64);
        double w = far / max(.01, near + far);
        s.depth[k] += (w - s.depth[k]) * (s.outline > .1 ? 1 - exp(-12 * dt) : 1);
      }
      for (var e :
          mc.level.getEntities(
              (net.minecraft.world.entity.Entity) null,
              net.minecraft.world.phys.AABB.ofSize(p, 8, 8, 8),
              e -> e.isAlive() && e instanceof net.minecraft.world.entity.LivingEntity)) {
        var box = e.getBoundingBox();
        double away = box.getCenter().distanceTo(p);
        if (e == mc.player && mc.options.getCameraType().isFirstPerson()) continue;
        if (e instanceof net.minecraft.world.entity.player.Player) room = min(room, away - 1.1);
        else if (away < 1.9)
          size = max(size, away + .5 * hypot(max(box.getXsize(), box.getZsize()), box.getYsize()));
      }
    }
    s.room = max(0, room);
    return s.outline += (size - s.outline) * (1 - exp(-9 * dt));
  }

  /** Whether a singularity stands before a shape of this size and bends it. */
  static boolean bends(Vec3 p, double size) {
    Vec3 q = p.subtract(eye);
    for (int n = 0; n < massCount * 4; n += 4) {
      Vec3 c = new Vec3(masses[n], masses[n + 1], masses[n + 2]);
      double near = c.length(), far = q.dot(c) / max(near, .001);
      if (far > near - size
          && far > .1
          && q.scale(near / far).distanceTo(c) < 14 * masses[n + 3] + size * near / far)
        return true;
    }
    return false;
  }

  /** The centre of the singularity that a line of sight to p passes most closely, or null. */
  static Vec3 pole(Vec3 p) {
    Vec3 best = null;
    double least = 1e9;
    for (int n = 0; n < massCount * 4; n += 4) {
      Vec3 c = eye.add(masses[n], masses[n + 1], masses[n + 2]);
      double miss = p.subtract(eye).dot(c.subtract(eye)) <= 0 ? 1e8 : beside(p, c).length();
      if (miss < least) {
        least = miss;
        best = c;
      }
    }
    return least < 1e8 ? best : null;
  }

  /** Share of a flat light that is left where it passes behind a singularity. */
  static double clear(Vec3 p, double size) {
    Vec3 q = p.subtract(eye);
    double open = 1;
    for (int n = 0; n < massCount * 4; n += 4) {
      Vec3 c = new Vec3(masses[n], masses[n + 1], masses[n + 2]);
      double near = c.length(), far = q.dot(c) / max(near, .001);
      if (far <= near) continue;
      double rs = masses[n + 3], miss = q.scale(near / far).distanceTo(c) - size * near / far;
      open *= 1 - clamp1((far - near) / 1.2) * clamp1((8 * rs - miss) / (5 * rs + .001));
    }
    return open;
  }

  /** The singularity that holds this point, or -1. */
  static int holder(Vec3 p) {
    for (int i = 0; i < massCount; i++)
      if (p.distanceTo(eye.add(masses[i * 4], masses[i * 4 + 1], masses[i * 4 + 2])) < reach[i])
        return i;
    return -1;
  }

  /** A blow on a body inside a singularity. Its light escapes along the photon ring. */
  static void flare(int held, int id, double a, double u) {
    int n = held * 4;
    double rs = masses[n + 3], turn = hash(id) * TAU;
    if (bound[held] >= 0) {
      int k = bound[held] * 4;
      extras[k] = (float) min(1.3, extras[k] + .9 * a);
    }
    Vec3 core = eye.add(masses[n], masses[n + 1], masses[n + 2]),
        x = right(core),
        y = rise(core, x);
    Vec3 rim = core.add(polar(x, y, turn, 2.7 * rs));
    star(rim, 1.15 * (1 - .72 * u), LUX, a);
    for (int sign = -1; sign < 2; sign += 2) {
      double sweep = sign * (.5 + 1.5 * u);
      arc(core, x, y, 2.72 * rs, turn, sweep, .03 * (1 - u) + .006, LUX, a, 18);
      arc(
          core,
          x,
          y,
          rs * (2.9 + 3.4 * u),
          turn,
          .8 * sweep,
          .02 * (1 - u) + .004,
          GOLD,
          .8 * a,
          18);
    }
    for (int j = 0; j < 9; j++) {
      double lean = turn + (hash(id + j * 7) - .5) * 1.9,
          far = rs * (2.9 + (2.2 + 4 * hash(j + id)) * u);
      Vec3 way = polar(x, y, lean, 1);
      taper(
          core.add(way.scale(far + rs * 1.7 * u * (1 - u) + .02)),
          core.add(way.scale(far)),
          .018 * (1 - u),
          0,
          j % 3 == 0 ? OPAL : GOLD,
          a,
          1.9);
    }
  }

  static void gravity(
      Trace s, Vec3 p, Vec3 dir, double r, double a, double age, double left, double off) {
    // The disk leans towards the caster and is a solid object from every side.
    Vec3 f = unit(dir.multiply(1, 0, 1), Z), side = unit(f.cross(UP), X);
    Vec3 axis = UP.subtract(f.scale(.22)).add(side.scale(.24)).normalize();
    if (off > 0) {
      double u = clamp1(off / 5.5);
      // The flash leaves the body that was held, or it would burst unseen inside it.
      Vec3 gaze = eye.subtract(p);
      Vec3 front = p.add(gaze.scale(min(.6, (s.outline + .25) / max(.1, gaze.length()))));
      star(front, 2.6 * (1 - u) * (1 - u) + .1, VIOLET, a * .8);
      star(front, 1.7 * (1 - u) + .1, LUX, a);
      for (int j = 0; j < (s.one ? 0 : 14); j++) {
        Vec3 way = polar(right(p), rise(p, right(p)), j * 2.4 + hash(j), 1);
        double from = r * (.10 + .55 * u) * (.7 + .5 * hash(j + 3)),
            to = from + r * .42 * u * (1 - u);
        taper(
            front.add(way.scale(to)),
            front.add(way.scale(from)),
            .022 * (1 - u),
            0,
            j % 3 == 0 ? GOLD : OPAL,
            a * (1 - u),
            1.9);
      }
      lens(p, r * .75, 7, a, 1 - pow(1 - u, 2.4), 1, UP, age);
      return;
    }
    double grow = 1 - pow(1 - clamp1(age / 7.), 3), fold = 1 - pow(1 - clamp1(left / 6.), 2.6);
    // It grows with what it has swallowed.
    double rs = r * .058 * (grow + .20 * sin(PI * clamp1(age / 10.))) * fold * (1 + .5 * Omen.load(s) / 15);
    // Around the caster's own head it would only be darkness. The body of the chant is before the eyes then.
    if (s.one) rs *= ease((p.distanceTo(eye) - 1.1) / 1.2);
    // Space is drawn in before the horizon settles.
    if (age < 6)
      lens(p, r * .75, 7, .8 * a * sin(PI * clamp1(age / 6.)), 1 - ease(age / 6.), 1, UP, age);
    if (rs > .02) {
      double outline = caught(s, p), hold = outline > .1 ? min(s.room, outline * 1.45 + .3) : 0;
      int field = fieldCount;
      lens(p, rs * REACH, 2, a, ease((age - 1) / 9.) * fold, min(11, outline / rs), axis, age);
      if (massCount < 4 && s.low != null) {
        bound[massCount] = fieldCount > field ? field : -1;
        reach[massCount] = max(1.2, outline + .2);
        if (fieldCount > field) {
          extras[field * 4 + 1] = massCount + 1;
          extras[field * 4 + 2] = (float) s.depth[1];
          extras[field * 4 + 3] = (float) s.depth[2];
        }
        int n = massCount++ * 4;
        lows[n] = (float) s.low.x;
        lows[n + 1] = (float) s.low.y;
        lows[n + 2] = (float) s.low.z;
        lows[n + 3] = (float) hold;
        highs[n] = (float) s.high.x;
        highs[n + 1] = (float) s.high.y;
        highs[n + 2] = (float) s.high.z;
        highs[n + 3] = (float) s.depth[0];
        masses[n] = (float) (p.x - eye.x);
        masses[n + 1] = (float) (p.y - eye.y);
        masses[n + 2] = (float) (p.z - eye.z);
        masses[n + 3] = (float) rs;
      }
    }
    Omen.motes(s, p, axis, r, a, left);
    if (s.one) return; // the body of the chant winds around it instead
    // Matter winds down onto the disk. Every stream is one curved line along its own past.
    Vec3 e = unit(axis.cross(new Vec3(.61, .13, .78)), X), g = axis.cross(e);
    boolean far = distanceLOD(p);
    Regalia.debris(p,axis,e,g,r,a*ease(age/6.),age,fold);
    int streams = far ? 7 : 17, joints = far ? 7 : 20;
    for (int j = 0; j < streams; j++) {
      double head = (age * (.021 + .009 * hash(j + 5)) + hash(j + 21)) % 1;
      double rise = (hash(j * 3 + 1) - .5) * .62, reach = r * (.42 + .40 * hash(j + 40)) * fold;
      double strength = .85 * a * sqrt(sin(PI * head)) * ease(age / 5.);
      for (int k = 0; k < joints; k++) {
        double u = head - .34 * k / (joints - 1.);
        if (u < 0) break;
        double rad = reach * pow(1 - u, .8) + rs * 2.9, turn = j * 2.4 + 6.4 * u * u + 1.6 * u;
        Vec3 q = p.add(polar(e, g, turn, rad)).add(axis.scale(rise * reach * (1 - u) * (1 - u)));
        double tip = 1 - k / (joints - 1.);
        // Thin at both ends: a thread of gas, not a comet.
        double girth = sin(PI * pow(tip, 1.7)) + .12 * tip;
        link(q, (.006 + .015 * hash(j + 9)) * girth, strength * tip);
      }
      int tint = j % 4 == 0 ? OPAL : j % 4 == 1 ? GOLD : VIOLET;
      weave(head > .6 ? GOLD : tint, 1.7, tint, .06, .45);
    }
  }

  static void portal(
      Trace s, Vec3 p, Vec3 dir, double r, double a, boolean out, double age, int flags, boolean one) {
    Vec3 forward = unit(dir.multiply(1, 0, 1), Z), x = unit(forward.cross(UP), X);
    int tint = out ? SEA : VIOLET;
    double open = ease(age / 8),
        unit = r * (.1 + .9 * open + .06 * sin(PI * open)),
        u = (out ? -1 : 1) * (.008 * age + 1.45 * open);
    int index=fieldCount;
    lens(p, unit, 5, a, out ? -1 : 1, u, forward, age);
    int whole = s.g.whole();
    if (one) {
      s.framed += ((Figure.apart(whole, p) ? 1 : 0) - s.framed) * (1 - exp(-5 * min(.1, (now - s.eased) * 1e-9)));
      s.eased = now;
    }
    if (fieldCount > index && one) {
      int[] frame = Figure.frame(whole);
      extras[4 * index + 1] = 1;
      extras[4 * index + 2] = (float) (frame[0] + min(.99, s.framed));
      extras[4 * index + 3] = frame[2];
    }
    else if (fieldCount>index) {
      int inherited=((flags>>2)&1)|((flags>>3)&6);
      extras[4*index]=(flags&1)==0?inherited:-inherited;
    }
    if (unit < .12 || a < .01) return;
    if (one) { // where the body of the chant stands in the mouth, it is the frame
      ring(p, x, UP, unit * 1.025, .012, tint, a * (1 - s.framed));
      ring(p, x, UP, unit * 1.105, .005, tint, a * .8 * (1 - s.framed));
      wash(0, 0);
      Figure.mouth(whole, p, x, forward, unit, a, open, age, s.framed);
      return;
    }
    Regalia.lintel(p,forward,x,unit,a,open,tint,age);
    ring(p, x, UP, unit * 1.025, .019, tint, a);
    for (int j = 0; j < 8; j++) {
      double k = u + j * TAU / 8;
      Vec3 pos = polar(x, UP, k, unit), tangent = polar(x, UP, k + PI / 2, unit);
      // Eight tapering leaves float outside the mouth and slide apart as the gate unlocks.
      Vec3 middle = p.add(pos.scale(1.124)), outer = p.add(pos.scale(1.29));
      for (int side = -1; side <= 1; side += 2) {
        Vec3 tip = p.add(polar(x, UP, k + side * .35, unit * 1.124)).subtract(forward.scale(.08));
        Vec3 inner = p.add(pos.scale(1.068)).add(tangent.scale(side * .076));
        tri(outer, tip, middle, 0x4f3421, a, 1.05);
        tri(inner, tip, middle, NIGHT, a, 1.);
        taper(inner, tip, .012 * unit, .003, GOLD, a, 1.32);
        taper(outer, tip, .018 * unit, .001, side == 1 ? GOLD : AMBER, a, 1.36);
      }
      kite(middle, pos.scale(.114), tangent.scale(.044), 0x563468, tint, a);
      taper(outer, outer.add(pos.scale(j % 2 == 0 ? .22 : .082)), .021 * unit, .001, GOLD, a, 1.5);
      if (j % 2 == 0) star(middle, unit * .083, tint, a * .8);
    }
    if (distanceLOD(p)) return;
    for (int j = -1; j <= 1; j += 2) {
      Vec3 center = p.add(forward.scale(j * unit * .126));
      for (int k = 0; k < 4; k++)
        arc(center, x, UP, unit * .958, k * PI / 2 - u * 1.5, 1.31, .011 * unit, tint, a * .7, 19);
    }
    for (int k = 0; k < 25; k++) {
      double v = (age * .021 + hash(123 + k)) % 1, ang = 2.40 * k + v * .49;
      Vec3 pos =
          p.add(polar(x, UP, ang, (1.52 - .53 * v) * unit)).add(forward.scale((.5 - v) * .4));
      taper(
          pos,
          pos.add(polar(x, UP, ang + 1.4, .15 * v)),
          .017 * unit,
          .0,
          tint,
          a * sin(PI * v),
          1.7);
    }
  }

  static void stasis(Vec3 p, double r, double a, double age, int quiet) {
    double progress = ease(age / 5.8), v = r * (.24 + .76 * progress + .045 * sin(PI * progress));
    double unlock = 1 - ease(age / 9.);
    int index = fieldCount;
    lens(p, v, 6, a, unlock, 0, UP, age);
    if (fieldCount > index) extras[4 * index] = quiet;
    if (quiet > 0) return;
    if (a < .01 || v < .2) return;
    Vec3 x = right(p), y = rise(p, x);
    // Tangential blades and dial hands stop together after winding once.
    double theta = -.88 * unlock;
    Regalia.escapement(p,x,y,v,a,unlock);
    for (int k = 0; k < 12; k++) {
      double u = theta + k * TAU / 12;
      Vec3 n = polar(x, y, u, v), m = polar(x, y, u + PI / 2, v), q = p.add(n.scale(1.01));
      boolean major = k % 3 == 0;
      kite(q, n.scale(major ? .16 : .067), m.scale(major ? .042 : .021), 0x74411a, GOLD, a);
      kite(q, n.scale(major ? .119 : .043), m.scale(major ? .022 : .011), NIGHT, OPAL, a);
      if (major) {
        star(q, .17 * v, OPAL, .90 * a);
        for (int j = -1; j <= 1; j += 2) {
          Vec3 branch = q.add(n.scale(.02)).add(m.scale(.09 * j));
          taper(q.add(n.scale(.106)), branch, .016 * v, .001, GOLD, a, 1.65);
          taper(
              branch,
              branch.add(m.scale(.19 * j)).subtract(n.scale(.04)),
              .007 * v,
              .001,
              LUX,
              a,
              1.45);
        }
      }
    }
    // Stopped clock hands. The open centre leaves room for the target.
    for (int j = 0; j < 2; j++) {
      double u = (j == 0 ? 1.123 : 2.38) + theta * (j == 0 ? 4.2 : 1.);
      double reach = j == 0 ? .766 : .522;
      Vec3 v1 = polar(x, y, u, v), v2 = polar(x, y, u + PI * .5, v);
      Vec3 mid = p.add(v1.scale(reach - .11));
      taper(p.add(v1.scale(.08)), mid, .002 * v, .007 * v, GOLD, a * .93, 1.4);
      kite(mid, v1.scale(.118), v2.scale(.02), AMBER, LUX, a * .95);
    }
    if (distanceLOD(p)) return;
    // Two oblique glass meridians wrap away from the face of the clock.
    for (int j = -1; j <= 1; j += 2) {
      Vec3 z = unit(eye.subtract(p), Z), u = polar(x, y, j * .45, 1);
      Vec3 v1 = polar(polar(x, y, j * .45 + PI / 2, 1), z, j * .85 + theta * .28, 1);
      for (int k = 0; k < 2; k++)
        arc(p, u, v1, v * .992, PI * k + .045, 2.82, .008, SEA, .42 * a, 48);
    }
    for (int i = 0; i < 32; i++) {
      double phi = i * 2.40 + theta, rise = hash(i + 31) * 1.6 - .8;
      Vec3 q =
          p.add(polar(X, Z, phi, v * sqrt(1 - rise * rise) * (.57 + hash(i) * .40)))
              .add(0, rise * v, 0);
      double l = (.046 + .134 * hash(i + 53)) * v / 5;
      Vec3 d = unit(p.subtract(q), UP);
      kite(q, d.scale(l), unit(d.cross(UP), x).scale(l * .31), 0x397fae, OPAL, a * .81);
    }
  }

  // Hooded echo woven from overlapping triangular panels. A dark core can be read
  // against the sky, luminous seams remain visible in the darkest caves.
  static void phantom(Vec3 p, Vec3 dir, double a, double age, boolean one) {
    Vec3 f = unit(dir.multiply(1, 0, 1), Z), x = unit(f.cross(UP), X);
    Vec3 base = p.add(0, -.71 + .031 * sin(age * .16), 0);
    double fizzle = 1 - ease(age / 10.);
    lens(base, 1.26, 4, a, 0, 0, f, age);
    if (!one) Regalia.wings(base.add(0,.22,0),f,x,a*.85,.86,true,age);
    int n = distanceLOD(p) ? 10 : 22;
    double[] wy = {-.86, -.60, -.11, .23, .45, .53, .70, .93, 1.055};
    double[] widths = {.44, .348, .203, .30, .398, .22, .245, .17, .004};
    double[] depth = {.39, .28, .16, .20, .204, .185, .229, .185, .021};
    Vec3[] before = null;
    for (int k = 0; k <= n; k++) {
      Vec3[] row = new Vec3[wy.length];
      double u = k * TAU / n;
      for (int j = 0; j < wy.length; j++) {
        double drag = pow(max(0, .5 - wy[j]) * .73, 2);
        double pleat = j < 4 ? 1 + .10 * sin(u * 8 + age * .145) : 1;
        double seam = j == 0 ? .12 * sin(u * 4 + age * .12) : j == 8 ? .025 : 0;
        row[j] =
            base.add(polar(x.scale(widths[j] * pleat), f.scale(depth[j]), u, 1))
                .add(0, wy[j] + seam, 0)
                .subtract(f.scale(drag * (.29 + .13 * sin(age * .14 + u * 3) + .48 * fizzle)))
                .add(x.scale(drag * .08 * cos(u * 4. + age * .20)));
      }
      if (before != null) {
        for (int j = 0; j < wy.length - 1; j++) {
          int shade = j >= 5 ? 0x0b1635 : k % 2 == 0 ? 0x163758 : 0x102343;
          ribbon(
              row[j + 1],
              before[j + 1],
              before[j],
              row[j],
              shade,
              j == 0 ? 0x348bb5 : NIGHT,
              a * .79,
              j == 0 ? a * .2 : a * .69,
              1.2);
          if ((k % 3 == 0 && j < 4) || k % 5 == 0 && j >= 5)
            taper(row[j + 1], row[j], .007, .003, j > 4 ? GOLD : SEA, a * .78, 1.65);
        }
        for (int j : new int[] {0, 4, 5, 7})
          ray(row[j], before[j], j == 4 ? .016 : .007, j == 4 || j == 7 ? GOLD : SEA, a * .87);
      }
      before = row;
    }
    for (int s : new int[] {-1, 1}) {
      Vec3 shoulder = base.add(x.scale(s * .32)).add(0, .403, 0);
      Vec3 elbow = shoulder.add(x.scale(s * .105)).add(0, -.276, 0).subtract(f.scale(.045));
      Vec3 hand =
          elbow.add(f.scale(.28)).add(x.scale(s > 0 ? .135 : -.18)).add(0, s > 0 ? .157 : -.215, 0);
      Vec3 pearl = shoulder.add(0, .053, 0).add(f.scale(.052));
      kite(pearl, UP.scale(.125), x.scale(.066), AMBER, GOLD, a);
      taper(pearl, base.add(f.scale(.243)).add(0, .29, 0), .015, .006, GOLD, a, 1.35);
      for (int j = 0; j < 3; j++) {
        Vec3 root = shoulder.add(x.scale(.079 * s * j)).add(0, -.05 * j, 0);
        Vec3 tip =
            base.add(x.scale(s * (.55 + .149 * j + .055 * sin(.23 * age + j))))
                .add(0, -.77 + .10 * j, 0)
                .subtract(f.scale(.32 + .12 * j));
        Vec3 mid =
            root.lerp(tip, .58)
                .add(x.scale(s * (.12 + .03 * j)))
                .add(0, .083 * cos(.14 * age + j), 0);
        Vec3 bend = root.lerp(tip, .48).subtract(x.scale(.058 * s));
        ribbon(root, mid, tip, bend, 0x25719c, 0x14223e, a * .72, a * .26, 1.);
        taper(root, mid, .012, .008, OPAL, a * .8, 1.4);
        taper(mid, tip, .008, 0, SEA, a * .8, 1.4);
      }
      if (s > 0) star(hand, .213, GOLD, a * .84);
      taper(shoulder, elbow, .13, .086, 0x10325c, a * .87, 1.2);
      taper(elbow, hand, .11, .052, 0x367ca8, a * .8, 1.15);
      taper(shoulder, elbow, .015, .004, GOLD, a, 1.5);
      taper(elbow, hand, .012, .004, SEA, a, 1.7);
      kite(hand, UP.scale(.082), x.scale(.041), GOLD, LUX, a);
      for (int k = 0; k < 3; k++) {
        Vec3 top = shoulder.add(x.scale(s * k * .086)).add(0, -.053 * k, 0);
        Vec3 end = top.subtract(f.scale(.58 + k * .16 + fizzle * .64)).add(0, -.44 - .24 * k, 0);
        Vec3 mid =
            top.lerp(end, .5).add(x.scale(s * (.13 + .09 * k))).add(0, .05 * sin(age * .2 + k), 0);
        taper(top, mid, .05, .083, 0x3e98c8, a * .62, 1.);
        taper(mid, end, .083, .002, 0x316d99, a * .54, 1.);
        taper(top, mid, .016, .008, k == 0 ? GOLD : OPAL, a, 1.55);
        taper(mid, end, .008, .0, k == 0 ? GOLD : OPAL, a, 1.55);
      }
    }
    Vec3 halo = base.add(0, .764, 0).subtract(f.scale(.22));
    ring(halo, x, UP, .358, .012, GOLD, .89 * a);
    arc(halo, x, UP, .437, .15, PI - .30, .008, OPAL, a * .85, 38);
    for (int k = -2; k <= 2; k++) {
      Vec3 spoke = polar(x, UP, k * .37 + PI / 2, 1);
      taper(
          halo.add(spoke.scale(.40)),
          halo.add(spoke.scale(.66 - abs(k) * .054)),
          .021,
          0,
          GOLD,
          a,
          1.4);
    }
    inlay(halo, x, UP, .37, .054, 9, t * .54, a, OPAL);
    kite(base.add(f.scale(.238)).add(0, .72, 0), UP.scale(.137), x.scale(.036), GOLD, LUX, a);
    Vec3 root = base.add(0, -.856, 0);
    ring(root, X, Z, .54, .012, OPAL, .85 * a);
    inlay(root, X, Z, .57, .105, 8, -age * .024, a, GOLD);
    for (int j = 0; j < 13; j++) {
      double u = j * 2.4 + age * .021, g = (hash(67 + j) + age * .024) % 1.;
      Vec3 q = root.add(polar(X, Z, u, .46 + .24 * g)).add(0, 2 * g, 0);
      taper(q, q.add(0, .105, 0), .012, .0, SEA, a * sin(PI * g), 1.8);
    }
  }

  static void fracture(Vec3 p, double r, double a, double u, int id, boolean stasis) {
    Vec3 x = right(p), y = rise(p, x), n = unit(eye.subtract(p), Z);
    int count = stasis ? 52 : 11;
    for (int j = 0; j < count; j++) {
      double s = id * .19 + j,
          ang = hash(s) * TAU,
          delta = hash(s + 17),
          twist = hash(s * 3) * .8 - .4;
      Vec3 v = polar(x, y, ang, 1).add(n.scale(twist));
      Vec3 side = polar(x, y, ang + PI / 2, 1);
      double rad = r * (stasis ? .67 + delta * .31 : .16 + delta * .84);
      double f = stasis ? .93 + .65 * u : u;
      Vec3 q = p.add(v.scale(rad * f)).add(0, -u * u * (stasis ? 1.15 : .28), 0);
      double size = (.02 + .083 * hash(s + 45)) * r;
      Vec3 e = polar(v, side, twist * (1 + u * 7.), size);
      Vec3 w = polar(v, side, twist * (1 + u * 7.) + PI / 2, size * .34);
      if (stasis) {
        tri(q.add(e), q.add(w), q.subtract(e), 0x517cba, a * .64, 1.2);
        tri(q.add(e), q.subtract(w), q.subtract(e), 0x12263a, a * .67, .71);
        taper(q.subtract(e), q.add(w), .008, .016, j % 4 == 0 ? GOLD : OPAL, a, 1.65);
        taper(q.add(w), q.add(e), .017, .001, LUX, a, 1.57);
      }
      taper(
          q,
          q.subtract(v.scale(size * 1.74)),
          stasis ? .016 : .034,
          .0,
          j % 3 == 0 ? GOLD : OPAL,
          a,
          1.86);
    }
  }

  static void crown(Vec3 p, double a, double u, int stage) {
    Vec3 x = right(p), y = rise(p, x), n = unit(eye.subtract(p), Z);
    for (int j = 0; j < fieldCount; j++) {
      int o = j * 4;
      if (shapes[o] == 6
          && p.distanceToSqr(eye.add(origins[o], origins[o + 1], origins[o + 2]))
              < origins[o + 3] * origins[o + 3]) {
        // Leave the suspended formation legible against the clock face.
        star(p.add(0, .35, 0), .22, OPAL, .36 * a);
        return;
      }
    }
    double r = 2.03 + (stage * .45) + u * .57;
    lens(p, r, 9, a, stage, .17 * stage + .16 * u, y, 12 * u);
    Vec3 center = p.add(0, .04, 0).subtract(n.scale(.72));
    Regalia.diadem(center,x,y,r,a,u,stage);
    for (int j = -1; j <= 1; j += 2) {
      double start = PI / 2 + j * .04;
      arc(center, x, y, r, start, j * 1.31 * u, .019, GOLD, a, 38);
      arc(center, x, y, r * .96, start, j * 1.51 * u, .009, OPAL, a * .72, 38);
      arc(center, x, y, r * 1.13, start + j * .07, j * .72 * u, .007, AMBER, a * .9, 27);
      for (int b = 0; b < 4; b++) {
        double ang = start + j * (.104 + .318 * b);
        Vec3 spoke = polar(x, y, ang, r);
        Vec3 tan = polar(x, y, ang + j * PI / 2, r);
        double reveal = ease(u * 2 - b * .155);
        Vec3 root = center.add(spoke),
            tip = root.add(spoke.scale((.27 - .016 * b) * reveal)).add(tan.scale(.21 * reveal));
        Vec3 mid = root.add(spoke.scale(.112 * reveal)).add(tan.scale(.025));
        double opacity = reveal * a;
        tri(root, mid, tip, 0x482725, opacity, 1.06);
        taper(root, tip, .017 * r, .001, GOLD, opacity, 1.45);
        taper(mid, tip, .009 * r, .0, OPAL, opacity, 1.38);
        taper(root, root.subtract(spoke.scale(.087)), .012, .004, GOLD, opacity, 1.74);
        if (stage >= 2) {
          Vec3 feather = tip.add(tan.scale(.122)).add(spoke.scale(.13 * reveal));
          taper(mid, feather, .046, .001, AMBER, opacity * .93, 1.48);
          Vec3 knot = mid.lerp(feather, .5).add(spoke.scale(.032));
          taper(mid, knot, .025, .013, LUX, opacity, 1.72);
          taper(knot, feather, .012, .001, GOLD, opacity, 1.56);
          if (b % 2 == 0) star(tip, .19, OPAL, opacity);
        }
      }
    }
    Vec3 peak = center.add(y.scale(r * 1.06));
    kite(peak, y.scale(r * .324 * u), x.scale(.069 * r), 0x946133, LUX, a);
    star(peak, r * .19, GOLD, a);
    if (stage > 1) {
      ring(peak, x, y, .122 * r, .009, GOLD, a * .9);
      inlay(peak, x, y, .135 * r, .059 * r, 6, u * .29, a, OPAL);
      for (int j = 0; j < 12; j++) {
        double v = hash(j + 12), theta = TAU * j / 12 + .17 * stage;
        Vec3 point = p.add(polar(X, Z, theta, r * .81)).add(0, -.64, 0);
        taper(point, point.add(0, r * u * v, 0), .023, .001, GOLD, a * .80, 1.76);
      }
    }
  }

  static void streak(Vec3 p, Vec3 delta, double a, double u) {
    Vec3 end = p.add(delta);
    if (end.distanceTo(eye) < 1.4) crossing = max(crossing, a*(1-ease((u-.61)/.39)));
    if (delta.length() > 13 || delta.length() < .25) return;
    Vec3 dir = delta.normalize(), x = unit(dir.cross(UP), X), y = unit(x.cross(dir), UP);
    int joints = 34;
    for (int k = 0; k < 8; k++) {
      Vec3 last = null, lastSide = null;
      double lastPower = 0;
      for (int j = 0; j <= joints; j++) {
        double f = u * .83 + (1 - u * .83) * j / joints, l = sin(PI * f);
        Vec3 v = polar(x, y, k * 2.4 + f * 5. + u * 1.69, .27 + .55 * l);
        Vec3 q = p.lerp(end, f).add(0, -.86 + .49 * l, 0).add(v);
        Vec3 side = q.add(v.scale(l * .71));
        double power = .46 * a * l * min(1, j / 9.);
        if (last != null)
          patch(q, last, lastSide, side, k % 2 == 0 ? 0x358bcc : SEA, power, lastPower, 0, 0, 1.36);
        // The tail of each line thins out as it catches up with the traveller.
        double tail = min(1, j / 9.);
        link(q, .015 * l * tail, a * tail);
        last = q;
        lastSide = side;
        lastPower = power;
      }
      weave(k % 3 == 0 ? GOLD : OPAL, 1.62, k % 3 == 0 ? AMBER : SEA, .045, .4);
    }
    if (eye.distanceTo(end) > 1.8) {
      Vec3 arrival = end.add(0, -.66, 0);
      for (int j = 0; j < 10; j++) {
        double angle = j * TAU / 10 + u * .5;
        Vec3 spoke = polar(x, y, angle, .58 + .73 * u);
        kite(
            arrival.add(spoke),
            spoke.scale(.23),
            polar(x, y, angle + PI / 2, .061),
            0x264571,
            j % 2 == 0 ? OPAL : GOLD,
            a);
        taper(
            arrival.add(spoke),
            arrival.add(spoke.scale(1.42)).subtract(dir.scale(1.8 * a)),
            .018,
            .001,
            SEA,
            .77 * a,
            1.7);
      }
      Regalia.wings(arrival,dir,x,a,u,false,u*9.);
      lens(arrival,2.48,11,a,u,0,dir,u*9.);
      ring(end.add(0, -.74, 0), x, y, u * .88, .024, SEA, .82 * a);
      fracture(end.add(0, -.69, 0), 1.26, a, u, 22, false);
    }
  }

  static void event(Trace s, Vec3 p, Vec3 dir, double elapsed, double distance) {
    Glyph g = s.g;
    int k = g.kind(), id = g.id(), before = Lineage.parent(s.chain);
    if (k == 29 || k == 30) {
      FusionEdges.draw(g, s.chain, elapsed);
      return;
    }
    if (s.one && (k == 27 || k == 28 || k == 13)) return; // the body of the chant tells it
    if (k == 27) {
      Lineage.seal(s.chain, g.p(), g.dir().normalize(), elapsed, 10.5 + s.chain.length);
      return;
    }
    if (k == 28) {
      if (before == 3 && s.chain[s.chain.length - 1] == 3) return; // swords out of swords have their crown
      Vec3 axis = s.mate == null ? Z : unit(s.mate.g.dir(), Z);
      double u = elapsed / 14.5;
      if (u < 1) Lineage.passage(s.chain, g.p(), g.p().add(g.dir()), axis, (g.flags() & 4) != 0, .74, u, elapsed);
      return;
    }
    double life = k == 26 ? 15 : k == 13 ? 12 : k == 20 ? 8.8 : k == 24 ? 16 : 10;
    double f = clamp1(elapsed / life), a = 1 - ease(f), u = 1 - pow(1 - f, 3);
    if (a < .01) return;
    Vec3 x = right(p), y = rise(p, x);
    switch (k) {
      case 20 -> {
        if (strikes++ >= 12 || distance < 1.2) return;
        double fall = a / (1 + .17 * strikes) * (s.one ? ease((distance - 1.4) / 3.6) : 1);
        int held = holder(p);
        if (held >= 0) {
          flare(held, id, fall, u);
          return;
        }
        Vec3 impact = p.add(unit(eye.subtract(p), Z).scale(min(1.14, distance * .138)));
        star(impact, 1.04 * (1. - u * .78), LUX, fall);
        Vec3 cut = polar(x, y, .52 + hash(id) * 1.84, 1);
        for (int sign : new int[] {-1, 1}) {
          Vec3 d = cut.scale(sign * (.4 + u * 1.21));
          taper(impact, impact.add(d), .043 * fall, 0, LUX, fall, 1.88);
          taper(
              impact,
              impact.add(d).add(y.scale(.06 * sign)),
              .073 * fall,
              0,
              GOLD,
              fall * .48,
              1.5);
        }
        if (strikes <= 4) fracture(impact, 1.88, fall, u, id, false);
        if (strikes <= 2) lens(p, 2.2, 8, fall, u, -.52 - hash(id) * 1.84, dir, elapsed);
      }
      case 24 -> {
        double was = crossing;
        streak(p, g.dir(), a, u);
        if (crossing > was) {
          passing = before;
          passWhole = g.whole();
          passGold = gilded;
        }
      }
      case 26 -> {
        lens(p, 5., 7, a, u, 0, UP, elapsed);
        fracture(p, 5, a, u, id, true);
        for (int j = 0; j < 6; j++) {
          double angle = j * TAU / 6 + .16 * u;
          arc(
              p,
              x,
              y,
              4.38 + u * 2.78,
              angle,
              .69,
              .014 + .025 * (1 - u),
              j % 2 == 0 ? OPAL : GOLD,
              a * .91,
              18);
        }
      }
      case 13 -> {
        if (distance < 2.25 || before != 0 && before != 3) break;
        crown(p, a, u, g.stage());
      }
      case 11 -> {
        if (distance > 2) star(p, .62 * a, OPAL, a);
      }
      case 25 -> {
        if (distance < 1.5) crossing = max(crossing, a);
        else fracture(p, 1.85, a, u, id, false);
      }
      case 12, 16, 15 -> {
        if (distance > 2) star(p, a * .81, OPAL, a);
      }
    }
  }

  static void render(Trace s) {
    gilded = s.g.overloaded();
    try {
      if (s.g.kind() == Figure.KIND) Figure.draw(s, Figure.yields(s));
      else drawTrace(s);
    } finally {
      gilded = false;
    }
  }

  private static void drawTrace(Trace s) {
    Glyph g = s.g;
    double elapsed = max(0, (now - s.received) * 2.e-8),
        off = s.gone ? max(.001, (now - s.retired) * 2.e-8) : 0;
    double dt = clamp1(elapsed);
    Vec3 p = s.prior.lerp(g.p(), dt), dir = unit(s.prevDir.lerp(g.dir(), dt), Z);
    double distance = p.distanceTo(eye);
    if (distance > 112) return;
    if (g.kind() >= 32 && g.kind() <= 35) {
      Mantle.draw(s,p,elapsed,off);
      return;
    }
    if (g.kind() >= 36 && g.kind() <= 39) {
      Omen.draw(s,p,elapsed,off);
      return;
    }
    if (g.kind() >= 10) {
      int before = Lineage.parent(s.chain);
      if (s.one) Figure.dress(g.whole(), .8);
      else if (before != 0 && g.kind() < 27 && !Lineage.pure(s.chain)) wash(before, .5);
      event(s, p, dir, elapsed, distance);
      wash(0, 0);
      return;
    }
    if (distance < .12) return;
    double age = g.age() - 1 + min(4, elapsed), a = 1 - ease(off / 5.5);
    if (g.kind() == 2) a *= ease((age + 1) / 2.);
    else if (g.kind() != 1 && g.kind() != 3) {
      a *= ease((age + 1) / 3.5) * ease((g.left() + 1 - min(4, elapsed)) / 5.);
    }
    if (a < .009) return;
    boolean held = (g.flags() & 3) != 0;
    int[] c = s.chain;
    if (s.one) Figure.dress(g.whole(), g.kind() == 3 ? .62 : .80);
    else if (c.length > 1 && !Lineage.pure(c)) wash(Lineage.parent(c), g.kind() == 3 ? .30 : .52);
    switch (g.kind()) {
      // Stopped in time right before the eyes, a cut of a long chant would hide the whole figure.
      case 1 -> slash(s, p, dir, g.size(), s.one ? a * max(.15, ease((distance - 1.8) / 4.2)) : a, (g.flags() & 4) != 0, age, off);
      case 2 -> gravity(s, p, dir, g.size(), a, age, g.left() + 1 - min(4, elapsed), off);
      case 3 -> {
        double weight = clamp1((blades - 6) / 26.);
        exposure =
            (float)
                ((1. - .32 * weight) * (g.stage() == 0 ? .95 : (.72 + .19 * hash(g.id() + 3.))));
        sword(s, p, dir, a, g.stage(), held, distance, age, off);
        exposure = 1;
      }
      case 4 -> phantom(p, dir, a * ease(g.left() / 13.), age, s.one);
      case 5 -> portal(s, p, dir, g.size(), a, (g.flags() & 8) != 0, age, g.flags(), s.one);
      case 6 -> stasis(p, g.size(), a, age, !s.one ? 0 : g.stage() == Lineage.chain(g.whole()).length - 1 ? 1 : 2);
    }
    wash(0, 0);
    if (!s.one && g.kind() != 1 && g.kind() != 3) Lineage.rings(c, p, dir, g.size(), a, age);
  }
}
