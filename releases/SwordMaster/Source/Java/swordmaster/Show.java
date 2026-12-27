package swordmaster;

import static org.lwjgl.opengl.GL33C.*;
import static swordmaster.Art.ease;
import static swordmaster.Client.pulse;

import com.mojang.blaze3d.opengl.GlTexture;
import com.mojang.blaze3d.textures.GpuTexture;
import java.io.IOException;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryUtil;

/** One frame of everything the mod draws, between Minecraft's world and its HUD. */
final class Show {
    private Show() {}
    // --- space ----------------------------------------------------------------------------------------------------
    record Space(Vec3 o, float yaw) {
        Vector3f at(Vec3 p) { return dir(new Vector3f((float) (p.x - o.x), (float) (p.y - o.y), (float) (p.z - o.z))); }
        Vector3f at(double x, double y, double z) { return dir(new Vector3f((float) (x - o.x), (float) (y - o.y), (float) (z - o.z))); }
        Vector3f dir(Vector3f v) { return v.rotateY((float) Math.toRadians(yaw)); }
        Matrix4f place(Vec3 base, Matrix4f turn) { var p = at(base); return new Matrix4f().translation(p).rotateY((float) Math.toRadians(yaw)).mul(turn); }
    }
    private static Space space; private static Client.Cast cast; private static float t, time, scale; private static final Matrix4f clip = new Matrix4f(), inv = new Matrix4f(); private static final Vector3f eye = new Vector3f();
    private static final Vector3f sunDir = new Vector3f(), sunCol = new Vector3f(), skyCol = new Vector3f(), ground = new Vector3f(), cloudCol = new Vector3f(); private static float cloudY;
    private static float drain, dim; private static int w, h;

    // --- targets ---------------------------------------------------------------------------------------------------
    private static Gl.Target A, B, D, E, V, W; private static Gl.Target[] glow = new Gl.Target[0]; private static int energy, multi, multiColor, multiDepth, out; private static int samples = -1; private static long used;
    private static void size(int nw, int nh) {
        int s = Client.quality == 0 ? 0 : Client.quality == 1 ? 2 : 4; if (nw == w && nh == h && s == samples && A != null) return; free(); w = nw; h = nh; samples = s;
        A = new Gl.Target(w, h, GL_RGBA16F, true); B = new Gl.Target(w, h, GL_RGBA16F, true); D = new Gl.Target(w, h, GL_DEPTH_COMPONENT32F, false); E = new Gl.Target(w, h, GL_DEPTH_COMPONENT32F, false); int k = Client.quality == 0 ? 3 : 2; V = new Gl.Target(Math.max(1, w / k), Math.max(1, h / k), GL_RGBA16F, true); W = new Gl.Target(Math.max(1, w / 2), Math.max(1, h / 2), GL_RGBA16F, true);
        A.use(); glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_TEXTURE_2D, D.tex, 0);
        energy = glGenFramebuffers(); glBindFramebuffer(GL_DRAW_FRAMEBUFFER, energy); glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, A.tex, 0); glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_TEXTURE_2D, E.tex, 0);
        multi = glGenFramebuffers(); multiColor = glGenRenderbuffers(); multiDepth = glGenRenderbuffers(); glBindFramebuffer(GL_DRAW_FRAMEBUFFER, multi); glBindRenderbuffer(GL_RENDERBUFFER, multiColor); glRenderbufferStorageMultisample(GL_RENDERBUFFER, samples, GL_RGBA16F, w, h); glFramebufferRenderbuffer(GL_DRAW_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_RENDERBUFFER, multiColor);
        glBindRenderbuffer(GL_RENDERBUFFER, multiDepth); glRenderbufferStorageMultisample(GL_RENDERBUFFER, samples, GL_DEPTH_COMPONENT32F, w, h); glFramebufferRenderbuffer(GL_DRAW_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_RENDERBUFFER, multiDepth); if (glCheckFramebufferStatus(GL_DRAW_FRAMEBUFFER) != GL_FRAMEBUFFER_COMPLETE) throw new IllegalStateException("multisample target");
        out = glGenFramebuffers(); int n = Math.clamp((int) (Math.log(h / 2.0 / 6) / Math.log(2)), 3, 7); glow = new Gl.Target[n]; for (int i = 0; i < n; i++) glow[i] = new Gl.Target(Math.max(1, w >> i + 1), Math.max(1, h >> i + 1), GL_RGBA16F, true);
        System.out.println("[SwordMaster] targets " + w + "x" + h + " msaa " + samples + " glow " + n);
    }
    private static void free() { if (A == null) return; for (var x : new Gl.Target[]{A, B, D, E, V, W}) x.free(); for (var g : glow) g.free(); glDeleteFramebuffers(energy); glDeleteFramebuffers(multi); glDeleteFramebuffers(out); glDeleteRenderbuffers(multiColor); glDeleteRenderbuffers(multiDepth); A = null; }

    // --- lights ----------------------------------------------------------------------------------------------------
    private record Light(Vector3f at, float reach, Vector3f color) {}
    private static final List<Light> lamps = new ArrayList<>(); private static final float[] lampAt = new float[24], lampCol = new float[18]; private static int lampCount;
    private static void lamp(Vector3f p, float reach, float r, float g, float b, float power) { if (power > .004f) lamps.add(new Light(p, reach, new Vector3f(r, g, b).mul(power))); }
    private static void sortLamps() { lamps.sort((a, b) -> Float.compare(b.color.length() * b.reach * b.reach / (4 + b.at.distanceSquared(eye)), a.color.length() * a.reach * a.reach / (4 + a.at.distanceSquared(eye)))); lampCount = Math.min(6, lamps.size()); for (int i = 0; i < lampCount; i++) { var l = lamps.get(i); lampAt[i * 4] = l.at.x; lampAt[i * 4 + 1] = l.at.y; lampAt[i * 4 + 2] = l.at.z; lampAt[i * 4 + 3] = l.reach; lampCol[i * 3] = l.color.x; lampCol[i * 3 + 1] = l.color.y; lampCol[i * 3 + 2] = l.color.z; } }

    private static float lin(int c, int s) { return (float) Math.pow((c >> s & 255) / 255.0, 2.2); }
    private static void sky(GameRenderer r) {
        var probe = r.mainCamera().attributeProbe(); float pt = Client.partial; double a = Math.toRadians(probe.getValue(EnvironmentAttributes.SUN_ANGLE, pt)); int s = probe.getValue(EnvironmentAttributes.SKY_COLOR, pt), c = probe.getValue(EnvironmentAttributes.CLOUD_COLOR, pt), f = probe.getValue(EnvironmentAttributes.FOG_COLOR, pt);
        float up = (float) Math.cos(a), day = ease(-.10, .25, up); var world = new Vector3f((float) -Math.sin(a), Math.max(Math.abs(up), .12f), .28f).normalize(); space.dir(sunDir.set(world)); float rain = Minecraft.getInstance().level.getRainLevel(pt);
        sunCol.set(1.f, .93f - .25f * (1 - ease(.05, .5, up)), .84f - .5f * (1 - ease(.05, .5, up))).mul(1.55f * day * (1 - .75f * rain)).add(.045f * (1 - day), .06f * (1 - day), .10f * (1 - day)); skyCol.set(lin(s, 16) + lin(f, 16), lin(s, 8) + lin(f, 8), lin(s, 0) + lin(f, 0)).mul(.42f).add(.012f, .015f, .022f); ground.set(skyCol).mul(.40f, .42f, .30f).add(new Vector3f(sunCol).mul(.055f, .06f, .035f)); cloudCol.set(lin(c, 16), lin(c, 8), lin(c, 0)); cloudY = probe.getValue(EnvironmentAttributes.CLOUD_HEIGHT, pt) + 4;
    }
    private static Gl.Program use(String n) { var p = Gl.programs.get(n); glUseProgram(p.id); return p.m("clip", clip).m("inv", inv).v("eye", eye).f("t", t).f("time", time).v("res", w, h).i("soft", Client.gentle ? 1 : 0).f("near", 0); }
    private static Gl.Program lit(Gl.Program p) { return p.v("sunDir", sunDir).v("sunCol", sunCol).v("skyCol", skyCol).v("groundCol", ground).fv("lightPos", lampAt, 4).fv("lightCol", lampCol, 3).i("lights", lampCount).f("drain", drain).f("dim", dim); }

    // --- the frame -------------------------------------------------------------------------------------------------
    static void frame(GameRenderer r, Matrix4f projection) throws IOException {
        cast = Client.focus(); boolean any = cast != null || !Client.hits.isEmpty() || !Client.waves.isEmpty() || !Client.ruptures.isEmpty() || !Client.ghosts.isEmpty(); for (Body b : Client.bodies.values()) any |= b.who != null && b.visible;
        if (!any && Gl.ready) { if (A != null && Client.frames - used > 1200) { try (var s = new Gl.Saved()) { free(); } } return; }
        var main = r.mainRenderTarget(); GpuTexture mc = main.getColorTexture(), md = main.getDepthTexture(); if (!(mc instanceof GlTexture color) || !(md instanceof GlTexture depth)) { Client.broken = true; System.err.println("[SwordMaster] needs the OpenGL backend (options.txt preferredGraphicsBackend:\"opengl\")"); return; }
        used = Client.frames;
        try (var saved = new Gl.Saved()) {
            if (!Gl.ready) { Gl.load(); return; }
            size(main.width, main.height); var state = r.gameRenderState().levelRenderState.cameraRenderState; Vec3 cam = state.pos;
            if (cast != null) { space = new Space(cast.origin, cast.yaw); t = cast.time; time = t + cast.seed % 97; scale = 1; } else { space = new Space(new Vec3(Math.floor(cam.x / 64) * 64, Math.floor(cam.y / 64) * 64, Math.floor(cam.z / 64) * 64), 0); t = 0; time = (float) (Client.now % 900); }
            eye.set(space.at(cam)); clip.set(projection).mul(state.viewRotationMatrix).mul(new Matrix4f().rotateY((float) Math.toRadians(-space.yaw)).translate(-eye.x, -eye.y, -eye.z)); clip.invert(inv);
            Gl.bind(Gl.DETAIL, Gl.detail); glActiveTexture(GL_TEXTURE0 + Gl.NOISE); glBindTexture(GL_TEXTURE_3D, Gl.noise); sky(r); glDepthMask(true);
            plan(); world(color.glId(), depth.glId()); Studio.probe("world", A.fbo, w, h); solids(); Studio.probe("solids", A.fbo, w, h); cut(); Studio.probe("cut", A.fbo, w, h); volumes(); Studio.probe("volumes", A.fbo, w, h); energies(); Studio.probe("energies", A.fbo, w, h); bends(); Studio.probe("bends", W.fbo, W.w, W.h); bloom(); finish(color.glId());
        }
    }
    private static boolean within; private static float open, line, ringR, flash; private static Vector3f blade, mouth; private static Body caster;
    /** All numbers of the choreography that more than one pass needs. */
    private static void plan() {
        lamps.clear(); drain = 0; dim = 1; open = line = 0; ringR = 0; flash = 0; caster = cast == null ? null : Client.bodies.get(cast.who); within = caster != null && caster.who != null && caster.first; blade = new Vector3f(0, 1.2f, .3f); mouth = new Vector3f(.24f, .78f, .1f); float soft = Client.gentle ? .45f : 1;
        if (caster != null && caster.who != null) { blade = space.at(caster.bone(Rig.SWORD, 0, 0, -.7f)); mouth = space.at(caster.bone(Rig.SCABBARD, 0, 0, 0)); }
        if (cast != null) {
            drain = .30f * ease(0, 1.3, t) * (1 - ease(1.5, 1.7, t)) + .92f * ease(6.8, 8.5, t) * (1 - .62f * ease(11.0, 11.2, t)) * (1 - ease(12.4, 14.5, t)); if (!cast.mine()) drain *= 1 - .8f * ease(50, 170, eye.length());     // onlookers far away keep their colours
            dim = 1 - .20f * ease(0, 1.4, t) * (1 - ease(1.5, 1.6, t)) - .42f * ease(1.55, 2.4, t) * (1 - ease(7.5, 8.4, t)) - .58f * ease(7.6, 8.7, t) * (1 - ease(11.0, 11.12, t)) - .38f * ease(11.02, 11.2, t) * (1 - ease(12.3, 14.4, t));
            open = ease(11.0, 11.05, t) * (.30f * ease(11.0, 11.10, t) + .70f * (1 - (float) Math.exp(-Math.max(0, t - 11.05) * 5.5))) * (1 - ease(12.05, 14.1, t)); line = (.42f * ease(9.62, 9.75, t) + .28f * ease(10.3, 10.75, t) + .75f * ease(10.70, 10.90, t)) * (1 - ease(11.02, 11.18, t));
            flash = (.75f * pulse(t, 1.5f, 6) + .80f * pulse(t, 11.02f, 5) + .30f * pulse(t, 9.57f, 18)) * soft; ringR = t > 1.5f && t < 3.3f ? 33 * (1 - (float) Math.exp(-(t - 1.5f) * 2.5f)) : t > 11.25f && t < 13 ? 62 * (1 - (float) Math.exp(-(t - 11.25f) * 2.2f)) : 0;
            float col = ease(1.5, 2.1, t) * (1 - ease(6.8, 8.3, t)), press = ease(6.6, 8.3, t) * (1 - ease(8.35, 8.6, t)), seat = ease(8.2, 8.5, t) * (1 - ease(9.5, 9.55, t));
            lamp(new Vector3f(0, 3.5f, 0), 11, .06f, .28f, 1f, col * 2.3f + flash * 3.5f); lamp(new Vector3f(0, 17, 0), 26, .03f, .2f, 1f, col * 1.2f); lamp(blade, 3.2f, .30f, .72f, 1f, 1.5f * ease(3.9, 5, t) * (1 - ease(8.2, 8.5, t)) + 3.2f * press + 1.6f * pulse(t, 9.53f, 9)); lamp(mouth, .8f, .30f, .80f, 1f, seat * (1.3f + .5f * (float) Math.sin(time * 11)) + 2.6f * ease(10.7, 10.98, t) * (1 - ease(11.3, 12.5, t)));
        }
        double now = Client.now;
        for (Body b : Client.bodies.values()) if (b.who != null && b.visible && b.glow > .01f && b != caster) lamp(space.at(b.bone(Rig.SWORD, 0, 0, -.8f)), 2.2f, .05f, .30f, 1f, b.glow * (.75f + .10f * (float) Math.sin(time * 9)));
        for (var q : Client.hits) if (q.step() != 7) lamp(space.at(q.at()), 1.6f, q.steel() > .5f ? 1f : .3f, .62f, q.steel() > .5f ? .3f : 1f, 2.4f * (float) Math.exp(-(now - q.time()) * 17) * soft);
        for (var q : Client.waves) lamp(space.at(wave(q)), 2.4f, .06f, .35f, 1f, 1.4f * (1 - ease(.45, .8, now - q.time())));
        for (var q : Client.ruptures) { float u = (float) (now - q.time()); lamp(space.at(q.from()).add(0, 1, 0), 2.6f, .06f, .35f, 1f, 2.2f * (float) Math.exp(-u * 7) * soft); lamp(space.at(q.to()).add(0, 1, 0), 2.6f, .06f, .35f, 1f, 2.2f * pulse(u, .22f, 7) * soft); }
        sortLamps();
    }
    private static Vec3 wave(Client.Wave q) { double u = Math.min(Client.now - q.time(), .75) * 32; return q.at().add(q.dir().x * u, q.dir().y * u, q.dir().z * u); }
    /** Vanilla frame to linear light, with sky, cloud, fissures and coloured light on the blocks. */
    private static void world(int color, int depth) {
        A.use(); glEnable(GL_DEPTH_TEST); glDepthFunc(GL_ALWAYS); Gl.bind(Gl.COLOR, color); Gl.bind(Gl.DEPTH, depth); boolean c = cast != null; var p = lit(use("atmosphere")).i("sky", c ? 1 : 0).v("cloudCol", cloudCol);
        p.f("glow", c ? (ease(1.6, 3.2, t) * (1 - ease(6.8, 8.2, t)) * .75f + flash * .5f) : 0).f("haze", c ? .55f * ease(1.6, 3.5, t) * (1 - ease(7, 8.4, t)) + .35f * ease(11.1, 12, t) * (1 - ease(13, 14.6, t)) : 0).f("cracks", c && t > 1.5f ? 30 * (1 - (float) Math.exp(-(t - 1.5f) * 3.2f)) : 0);
        p.f("crackLit", c ? (ease(1.5, 1.6, t) * (.55f + .7f * pulse(t, 1.5f, 2.2f)) * (1 - ease(7.9, 8.4, t)) + .40f * pulse(t, 9.54f, 5) + .65f * pulse(t, 11.03f, 1.4f)) : 0).f("wake", c ? .9f * (1 - ease(12.5, 14.6, t)) : 0).f("pull", c && t > 6.5f && t < 9 ? 1 : 0);
        p.f("hole", c && t > 2.6f ? 230 * ease(2.6, 5.6, t) * (1 - ease(11.8, 14.6, t)) : 0).f("split", c ? ease(11, 11.35, t) * (1 - ease(12.2, 14.5, t)) : 0).f("clouds", c ? ease(1.45, 1.7, t) * (1 - ease(14.3, 14.7, t)) : 0).f("cloudY", (float) (cloudY - space.o.y)).f("riftLit", open * 1.25f + (c ? .10f * line : 0)).f("cutY", (float) Art.PLANE).f("ring", ringR); Gl.quad();
        Gl.bind(Gl.DEPTH, D.tex); glDepthFunc(GL_GEQUAL);
    }

    // --- things with a surface -------------------------------------------------------------------------------------
    private record Look(float seam, float eyes, float channel, float heat, float shell, float len, float gain, float sheath) {}
    private static Look look(Body b) {
        var c = Client.casts.get(b.id); float s = b.tier == 1 ? 0 : b.tier == 2 ? .16f : .42f, breathe = .85f + .15f * (float) Math.sin(Client.now * 2.1), ch = b.tier == 1 ? 0 : b.tier == 2 ? .30f : .60f;
        if (c == null) { float after = b.act != null && b.act.step == Body.DASH ? 1 : 0; return new Look((s + b.glow * .9f + after * .6f) * breathe, b.tier == 3 ? .02f + .25f * b.glow : 0, ch * breathe + b.glow * 1.0f, b.glow * .25f, b.glow, b.reach() * 1.10f, b.glow * .55f, 0); }
        float q = c.time, len = Art.span(q), up = ease(3.92, 4.3, q) * (1 - (b.seated() ? ease(.9, .2, b.slide()) : 0)), rel = ease(1.45, 1.6, q) * (1 - ease(6.6, 8.3, q));
        if (q > 8.4f) up = 0; float drawn = ease(9.5, 9.55, q) * (1 - ease(9.9, 10.9, q));
        return new Look(.42f + .5f * ease(.3, 1.4, q) * (1 - ease(1.5, 1.6, q)) + 1.5f * rel + .6f * pulse(q, 11, 1.5f), .03f + .5f * rel + 1.0f * ease(8.80, 8.95, q) * (1 - ease(9.3, 9.6, q)) + .5f * drawn, .6f + 1.0f * ease(3.6, 5, q) * (1 - ease(9.8, 11, q)) + .9f * drawn, Math.max(ease(6.4, 8.2, q) * (1 - ease(8.6, 9, q)), drawn * .8f), .35f * ease(.8, 1.5, q) * (1 - ease(1.5, 1.6, q)) + rel, len, up, ease(8.0, 8.5, q) * (1 - ease(9.45, 9.55, q)) + ease(10.65, 10.95, q) * (1 - ease(11.4, 12.6, q)));
    }
    private static void solids() {
        List<Body> list = new ArrayList<>(); for (Body b : Client.bodies.values()) if (b.who != null && b.visible && b.at.distanceToSqr(space.o.x + 0, space.o.y, space.o.z) < 1e9 && space.at(b.at).distance(eye) < 250) list.add(b); boolean rocks = cast != null && (t > 1.5f && t < 8.6f || t > 9.5f && t < 14.5f); if (list.isEmpty() && !rocks) { copyDepth(); return; }
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, multi); glViewport(0, 0, w, h); glDepthFunc(GL_ALWAYS); Gl.bind(Gl.COLOR, A.tex); use("blit").i("mode", 0); Gl.quad(); glDepthFunc(GL_GEQUAL); if (samples > 0) glEnable(GL_MULTISAMPLE);
        for (Body b : list) {
            float d = space.at(b.at).distance(eye); String lod = b.first || d < 13 ? "" : d < 42 ? ".1" : ".2", small = b.first || d < 20 ? "" : ".1"; var k = look(b); var p = lit(use("blade")).i("skinned", 1).i("shells", 0).m("model", space.place(b.base, b.turn)).fv("bone", b.skin, 16).fv("show", b.shown(), 1);
            float sky = .10f + .90f * b.sky; p.v("sunCol", new Vector3f(sunCol).mul(b.sky)).v("skyCol", new Vector3f(skyCol).mul(sky)).v("groundCol", new Vector3f(ground).mul(sky)).v("lampCol", .62f * b.lamp, .40f * b.lamp, .20f * b.lamp).f("near", b.first ? .9f : 0).f("ghost", 0).f("clearing", b.first ? .20f : 0).f("fade", cast != null ? .35f + .65f * dim : 1).f("seam", k.seam).f("eyes", k.eyes).f("channel", k.channel).f("heat", k.heat);
            Gl.mesh("knight_" + b.tier + lod, 1); Gl.mesh("sword_" + b.tier + small, 1); Gl.mesh("scabbard_" + b.tier + small, 1);
        }
        if (rocks) rocks(); glDisable(GL_MULTISAMPLE);
        glBindFramebuffer(GL_READ_FRAMEBUFFER, multi); glBindFramebuffer(GL_DRAW_FRAMEBUFFER, A.fbo); glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, GL_COLOR_BUFFER_BIT, GL_NEAREST); glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, GL_DEPTH_BUFFER_BIT, GL_NEAREST); copyDepth();
    }
    private static void copyDepth() { glBindFramebuffer(GL_READ_FRAMEBUFFER, D.fbo); glBindFramebuffer(GL_DRAW_FRAMEBUFFER, E.fbo); glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, GL_DEPTH_BUFFER_BIT, GL_NEAREST); }
    private static int detail(int n) { float d = eye.length(); return Math.max(1, (int) (n * (d < 30 ? 1 : d < 80 ? .6f : d < 150 ? .3f : .12f) * (Client.quality == 0 ? .5f : 1))); }
    private static void rocks() {
        var p = lit(use("debris")).i("kind", 0).i("skinned", 0).i("shells", 0); var r = new Random(cast.seed); int n = detail(40);
        if (t < 8.6f) for (int i = 0; i < 40; i++) {                                  // lifted by the pressure, dropped when it is called back
            int s = r.nextInt(48); float size = .10f + .52f * (float) Math.pow(r.nextFloat(), 2.2), rise = 1.92f + r.nextFloat() * 1.1f, top = 1.2f + r.nextFloat() * 15, a0 = r.nextFloat() * 6.28f, sp = .4f + r.nextFloat() * 1.3f, dr = 6.50f + r.nextFloat() * .35f; if (i >= n) continue;
            float gx = cast.ring[s * 4], gy = cast.ring[s * 4 + 1], gz = cast.ring[s * 4 + 2]; float y, u = ease(rise, rise + 2.4, t); if (t < rise) { if (t < 1.75f) continue; y = gy - size * .6f + .04f * (float) Math.sin(t * 60 + i); } else y = gy - size * .6f + top * u * (1 + .05f * (float) Math.sin(t * 1.7f + i));
            float out = 1, th = .20f * Math.max(0, Math.min(t, dr) - rise) * (1 - .4f * u); if (t > dr) { float f = t - dr; y = Math.max(gy + size * .35f, y - 9.5f * f * f); out = 1 - ease(7.9, 8.5, t); } if (out <= 0) continue; float cs = (float) Math.cos(th), sn = (float) Math.sin(th), turn = y > gy + size * .4f ? t : dr + .7f;
            rock(p, i, s < 0 ? null : cast.ring, s, gx * cs + gz * sn, y, -gx * sn + gz * cs, size * out, new Quaternionf().rotateXYZ(a0 + turn * sp, a0 * 2 + turn * sp * .6f, 0), t > 1.6f && t < 6.9f ? .8f * u : .1f);
        }
        float u = t - 1.5f; if (u > 0 && u < 1.7f) for (int i = 0; i < detail(34); i++) { float a = r.nextFloat() * 6.28f, v = 7 + 15 * r.nextFloat(), vy = 4 + 9 * r.nextFloat(), q = .5f + r.nextFloat(), y = vy * u - 9.5f * u * u; if (y < -.1f) continue; rock(p, i, cast.ring, i, (float) Math.sin(a) * (q + v * u), y, (float) Math.cos(a) * (q + v * u), .04f + .15f * r.nextFloat(), new Quaternionf().rotateXYZ(u * 9 + i, u * 7, 0), .3f); }
        if (t > 11.2f) for (int i = 0; i < detail(64); i++) {                          // the ground answers late, farther places later
            int s = r.nextInt(48); float gx = cast.fan[s * 4], gy = cast.fan[s * 4 + 1], gz = cast.fan[s * 4 + 2], born = 11.27f + gz * .0105f + .12f * r.nextFloat(), vx = (r.nextFloat() - .5f) * 7, vy = 6 + 9 * r.nextFloat(), vz = 3 + 8 * r.nextFloat(), size = .08f + .46f * (float) Math.pow(r.nextFloat(), 2), q = t - born; if (q < 0 || q > 3) continue; float y = gy + vy * q - 8.5f * q * q; if (y < gy - size) continue;
            rock(p, i, cast.fan, s, gx + vx * q + (r.nextFloat() - .5f) * 2, y, gz + vz * q, size, new Quaternionf().rotateXYZ(q * (3 + i % 5), q * 4, i), .5f * (float) Math.exp(-q));
        }
        u = t - 9.52f; if (u > 0 && u < 1) for (int i = 0; i < 12; i++) { float a = 3.14f + (r.nextFloat() - .5f) * 2.2f, v = 3 + 5 * r.nextFloat(), y = (2 + 4 * r.nextFloat()) * u - 9.5f * u * u; if (y > -.05f) rock(p, i, cast.ring, i, -.12f + (float) Math.sin(a) * v * u, y, -.45f + (float) Math.cos(a) * v * u, .025f + .07f * r.nextFloat(), new Quaternionf().rotateXYZ(u * 12 + i, u * 9, 0), .4f); }
    }
    private static void rock(Gl.Program p, int i, float[] site, int s, float x, float y, float z, float size, Quaternionf q, float gain) {
        int c = (int) site[s % 48 * 4 + 3]; p.v("tint", lin(c, 16) * .8f + .02f, lin(c, 8) * .8f + .02f, lin(c, 0) * .8f + .02f).f("seed", i * .37f).f("gain", gain).m("model", new Matrix4f().translationRotateScale(x, y, z, q.x, q.y, q.z, q.w, size, size, size)); Gl.mesh("rock_%02d".formatted(i % 15), 1);
    }

    // --- the cut ---------------------------------------------------------------------------------------------------
    private static final float GAP = .082f;
    private static void cut() {
        if (cast == null || t < 9.6f || t > 14.9f) return; float slip = .16f * ease(9.66, 9.95, t) * (1 - ease(10.98, 11.05, t)) + 1.5f * open, gap = GAP * open + .00045f * ease(9.66, 9.95, t) * (1 - ease(11, 11.03, t)), scar = .9f * ease(11.6, 12.6, t) * (1 - ease(13.4, 14.8, t));
        glDisable(GL_DEPTH_TEST); B.use(); Gl.bind(Gl.COLOR, A.tex); use("cut").f("gap", gap).f("slide", slip).f("cutY", (float) Art.PLANE).f("split", Math.max(ease(9.66, 9.95, t) * (1 - ease(11, 11.4, t)) * .8f, open * 2.2f)); Gl.quad();
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, energy); glViewport(0, 0, w, h); Gl.bind(Gl.COLOR, B.tex); float soft = Client.gentle ? .45f : 1; use("rift").f("gap", open > .002f ? GAP * open : 0).f("cutY", (float) Art.PLANE).f("line", line).f("lineLen", 6 + 200 * ease(9.60, 9.86, t)).f("power", (.80f + .45f * pulse(t, 11.0f, 5)) * (within ? .72f : 1) * soft * (1 - .5f * ease(12.4, 14, t))).f("scar", scar); Gl.quad();
        // from here on the near half of the picture is what the plane left in front of the wound
        glEnable(GL_DEPTH_TEST);
    }
    // --- ray marched aura ------------------------------------------------------------------------------------------
    private static float bodyOfAura;
    private static void volumes() {
        bodyOfAura = 0; float rise = 0, girth = 0, gain = 0, pr = 0, pa = 0;
        if (cast != null) { rise = 106 * (float) Math.pow(ease(1.70, 3.15, t), .8) * (1 - ease(6.55, 8.15, t)); float held = ease(3.95, 4.9, t); girth = 11.8f * ease(1.55, 2.4, t) * (1 + .15f * held) * (1 - .90f * ease(6.6, 8.1, t)); gain = (1.0f - .88f * held + .45f * ease(6.7, 7.6, t)) * (1 - ease(7.9, 8.3, t)); pa = ease(6.45, 7.0, t) * (1 - ease(8.25, 8.5, t)); pr = 11 - 8.6f * ease(6.6, 8.2, t); }
        boolean v = rise > 1 && gain > .01f, c = pa > .01f; if (!v && !c) return; bodyOfAura = 1; glDisable(GL_DEPTH_TEST); V.use(); glClearColor(0, 0, 0, 0); glClear(GL_COLOR_BUFFER_BIT); glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
        if (v) { use("volume").f("rise", rise).f("girth", girth).f("gain", gain).f("pull", ease(6.4, 7.0, t)).f("spin", time * .55f).f("inside", within ? 1 : 0).i("steps", Client.quality == 0 ? 26 : Client.quality == 1 ? 38 : 54); Gl.quad(); } if (c) { use("compression").v("centre", blade).f("radius", pr).f("amount", pa).f("turn", time * 2.2f).f("inside", within ? 1 : 0); Gl.quad(); }
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, energy); glViewport(0, 0, w, h); Gl.bind(Gl.COLOR, V.tex); use("blit").i("mode", 1); Gl.quad(); glDisable(GL_BLEND); glEnable(GL_DEPTH_TEST);
    }

    // --- light without a surface --------------------------------------------------------------------------------------
    private static FloatBuffer rib; private static int ribs;
    private static void vertex(Vector3f p, float a, float b, float c, float d) { if (rib.remaining() < 7) return; rib.put(p.x).put(p.y).put(p.z).put(a).put(b).put(c).put(d); ribs++; }
    private static void quad(Vector3f a0, Vector3f a1, Vector3f b0, Vector3f b1, float ua, float ub, float v0, float v1, float sa, float sb, float k) { vertex(a0, ua, v0, sa, k); vertex(a1, ua, v1, sa, k); vertex(b1, ub, v1, sb, k); vertex(a0, ua, v0, sa, k); vertex(b1, ub, v1, sb, k); vertex(b0, ub, v0, sb, k); }
    private static void bolt(Vector3f a, Vector3f b, float jag, float width, float light, long seed, int fork) {
        int n = 17; var r = new Random(seed * 31 + (long) (time * 17) * 7919L); r.nextInt(); float len = a.distance(b); if (len < 1e-3 || light < .01f) return; if (within) { float n0 = Math.min(a.distance(eye), b.distance(eye)); if (len > 1.5f && n0 < 6) { width *= .12f + .10f * n0; light *= .6f; } } light *= .45f + .75f * r.nextFloat(); var p = new Vector3f[n]; p[0] = a; p[n - 1] = b;
        for (int step = n - 1; step > 1; step /= 2) for (int i = 0; i + step < n; i += step) { float j = jag * len * step / (n - 1); p[i + step / 2] = new Vector3f(p[i]).lerp(p[i + step], .4f + .2f * r.nextFloat()).add((r.nextFloat() - .5f) * j, (r.nextFloat() - .5f) * j, (r.nextFloat() - .5f) * j); }
        Vector3f pl = null, pr = null; for (int i = 0; i < n; i++) { var tan = new Vector3f(p[Math.min(n - 1, i + 1)]).sub(p[Math.max(0, i - 1)]); var side = tan.cross(new Vector3f(p[i]).sub(eye)).normalize(width * (1 - .75f * i / n) + .0012f * p[i].distance(eye)); if (!side.isFinite()) side.set(0, width, 0); var l = new Vector3f(p[i]).sub(side); var q = new Vector3f(p[i]).add(side); if (i > 0) quad(pl, pr, l, q, 0, 0, -1, 1, light * (1 - .5f * (i - 1f) / n), light * (1 - .5f * (float) i / n), 3); pl = l; pr = q; }
        for (int f = 0; f < fork; f++) { int i = 3 + r.nextInt(n - 6); var e = new Vector3f(p[i + 2]).sub(p[i - 1]).normalize(len * (.18f + .25f * r.nextFloat())).add((r.nextFloat() - .5f) * len * .35f, (r.nextFloat() - .5f) * len * .35f, (r.nextFloat() - .5f) * len * .35f).add(p[i]); if (e.isFinite()) bolt(new Vector3f(p[i]), e, jag, width * .6f, light * .6f, seed + 17 + f, 0); }
    }
    private static void trails() {
        double now = Client.now; for (Body b : Client.bodies.values()) { Body.Edge o = null; Vector3f oh = null, ot = null; for (var e : b.trail) { float life = e.kind() == 0 ? .15f : e.kind() == 1 ? .30f : 1.05f, age = (float) ((now - e.time()) / life); var hh = space.at(e.hx(), e.hy(), e.hz()); var tt = space.at(e.tx(), e.ty(), e.tz()); if (o != null && !e.cut() && age < 1 && e.kind() == o.kind()) { float oa = Math.min(1, (float) ((now - o.time()) / life)); quad(oh, ot, hh, tt, oa, Math.max(age, 0), 0, 1, o.speed(), e.speed(), e.kind()); } o = e; oh = hh; ot = tt; } }
    }
    private static Vector3f ring(double a, double r, double y) { return new Vector3f((float) (Math.sin(a) * r), (float) y, (float) (Math.cos(a) * r)); }
    private static void arcs() {
        for (Body b : Client.bodies.values()) if (b.who != null && b.visible && !Client.casts.containsKey(b.id) && b.glow > .4f) { int n = b.tier == 3 ? 2 : 1; for (int i = 0; i < n; i++) { var r = new Random((long) (time * 9) * 31 + i + b.id.hashCode()); if (r.nextFloat() > .55f) continue; float s = .2f + .7f * r.nextFloat(), e = s + .25f + .2f * r.nextFloat(); bolt(space.at(b.bone(Rig.SWORD, .02f, 0, -s)), space.at(b.bone(Rig.SWORD, -.03f, .02f, -e)), .5f, .006f, b.glow * 1.1f, i + 40, 0); } }
        for (var q : Client.hits) { float u = (float) (Client.now - q.time()); if (u < .16f && q.steel() < .9f && q.step() != 7) { var c = space.at(q.at()); for (int i = 0; i < 3; i++) { var r = new Random(q.seed() + i); bolt(c, new Vector3f(c).add((r.nextFloat() - .5f) * 1.5f, (r.nextFloat() - .4f) * 1.4f, (r.nextFloat() - .5f) * 1.5f), .6f, .012f, 1.6f * (1 - u / .16f), q.seed() + i, 1); } } }
        for (var q : Client.ruptures) { float u = (float) (Client.now - q.time()); if (u < .35f) { var a = space.at(q.from()).add(0, 1, 0); var b = space.at(q.to()).add(0, 1, 0); for (int i = 0; i < 4; i++) { var o = new Vector3f((float) Math.sin(i * 2) * .5f, (float) Math.cos(i * 3) * .6f, (float) Math.cos(i * 2) * .5f); bolt(new Vector3f(a).add(o), new Vector3f(b).add(o), .10f, .016f, 1.3f * (1 - u / .35f), q.seed() + i, 1); } } }
        if (cast == null) return; int k = detail(12); long s = cast.seed;
        float col = ease(1.6, 2.2, t) * (1 - ease(6.4, 7.2, t)) * (1 - .45f * ease(4, 5, t)); if (col > .02f) for (int i = 0; i < k; i++) { var r = new Random(s + i * 97L + (long) (time * 5 + i * .37f) * 13); float a = r.nextFloat() * 6.28f, y = (float) Math.pow(r.nextFloat(), 1.6) * 62 * ease(1.7, 3, t), g = 3.0f + 6.5f * r.nextFloat(), dy = 5 + 13 * r.nextFloat(); bolt(ring(a, g, y + .2), ring(a + .5 + r.nextFloat(), g * 1.1, y + dy), .55f, .045f + .05f * r.nextFloat(), 1.5f * col, i + 100, 2); }
        if (col > .02f) for (int i = 0; i < k / 2; i++) { var r = new Random(s + i * 57L + (long) (time * 6 + i * .61f) * 17); float a = r.nextFloat() * 6.28f, g = 5 + 15 * r.nextFloat(); bolt(ring(a, 1.2 + r.nextFloat(), .15), ring(a + (r.nextFloat() - .5) * .9, g, .25), .35f, .03f, 1.3f * col, i + 200, 2); }
        if (caster != null && caster.who != null) {
            float len = Art.span(t), up = ease(4.1, 4.8, t) * (1 - ease(7.6, 7.9, t)); if (up > .02f) for (int i = 0; i < 7; i++) { var r = new Random(s + i * 71L + (long) (time * 8 + i * .43f) * 23); float a = .1f + .75f * r.nextFloat(), q = len * .035f + .05f; var p0 = space.at(caster.bone(Rig.SWORD, (r.nextFloat() - .5f) * q * 2, (r.nextFloat() - .5f) * q, -len * a)); var p1 = space.at(caster.bone(Rig.SWORD, (r.nextFloat() - .5f) * q * 5, (r.nextFloat() - .5f) * q * 5, -len * Math.min(1, a + .08f + .12f * r.nextFloat()))); bolt(p0, p1, .5f, .010f + .0009f * len, 1.6f * up, i + 300, 1); }
            if (up > .02f) for (int i = 0; i < 3; i++) { var r = new Random(s + i * 37L + (long) (time * 11) * 29); var p0 = space.at(caster.bone(Rig.SWORD, 0, 0, -len)); bolt(p0, new Vector3f(p0).add((r.nextFloat() - .5f) * len * .3f, (r.nextFloat() - .1f) * len * .22f, (r.nextFloat() - .5f) * len * .3f), .55f, .01f + .001f * len, 1.5f * up, i + 330, 1); }
            float in = ease(6.6, 7.2, t) * (1 - ease(8.1, 8.4, t)); if (in > .02f) for (int i = 0; i < 6; i++) { var r = new Random(s + i * 11L + (long) (time * 9 + i * .29f) * 41); float g = 2 + 7 * r.nextFloat() * (1 - ease(6.6, 8.3, t) * .7f); var e = new Vector3f(r.nextFloat() - .5f, r.nextFloat() * .8f - .1f, r.nextFloat() - .5f).normalize(g).add(blade); e.y = Math.max(e.y, .1f); bolt(blade, e, .5f, .018f, 1.5f * in, i + 400, 1); }
            float leak = ease(8.2, 8.5, t) * (1 - ease(9.45, 9.5, t)) * .5f + ease(10.7, 10.95, t) * (1 - ease(11.1, 11.8, t)); if (leak > .02f) for (int i = 0; i < 2; i++) { var r = new Random(s + i * 19L + (long) (time * 8 + i * .5f) * 43); if (r.nextFloat() < .5f) bolt(new Vector3f(mouth), new Vector3f(mouth).add((r.nextFloat() - .5f) * .4f, .1f + .22f * r.nextFloat(), (r.nextFloat() - .2f) * .4f), .6f, .0035f, 1.3f * leak, i + 500, 0); }
        }
        float rift = open; if (rift > .05f) for (int i = 0; i < k; i++) { var r = new Random(s + i * 131L + (long) (time * 9 + i * .31f) * 47); float a = (r.nextFloat() - .5f) * 1.9f, g = 4 + 60 * r.nextFloat() * r.nextFloat(), y = GAP * rift * g * (r.nextBoolean() ? 1 : -1) * .85f; bolt(ring(a, g, Art.PLANE + y), ring(a + (r.nextFloat() - .5) * .35, g * (1 + .3 * r.nextFloat()), Art.PLANE - y * (r.nextFloat() - .3)), .4f, .02f + g * .0012f, 1.6f * rift, i + 600, 1); }
    }
    private static Gl.Program flow(int mode, float gain, float heat) { return use("flow").i("mode", mode).f("gain", gain).f("heat", heat).f("pull", 0).f("len", 1).i("skinned", 0).i("shells", 0); }
    private static void energies() {
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, energy); glViewport(0, 0, w, h); glEnable(GL_DEPTH_TEST); glDepthFunc(GL_GEQUAL); double now = Client.now; float soft = Client.gentle ? .5f : 1; glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
        if (cast != null) { hardLight(); glEnable(GL_BLEND); glDepthMask(false); if (t > 1.5f && t < 4.5f) motes(9, detail(260), 1, t - 1.5f, cast.ring); if (t > 11.2f && t < 14.8f) motes(10, detail(340), 1.15f, t - 11.17f, cast.fan); }
        glEnable(GL_BLEND); glDepthMask(false); for (var g : Client.ghosts) { float u = (float) ((now - g.time()) / g.life()); if (u < 0 || u > 1) continue; use("blade").i("skinned", 1).i("shells", 0).m("model", space.place(g.at(), g.turn())).fv("bone", g.skin(), 16).fv("show", Body.SHOW_ALL, 1).f("ghost", (1 - u) * .8f); Gl.mesh("knight_" + g.tier() + ".2", 1); Gl.mesh("sword_" + g.tier() + ".1", 1); }
        for (Body b : Client.bodies.values()) {
            if (b.who == null || !b.visible) continue; float d = space.at(b.at).distance(eye); if (d > 250) continue; var k = look(b); var m = space.place(b.base, b.turn); boolean lead = b == caster; var lag = new Vector3f(-b.vx, 0, -b.vz).mul(.035f); if (lag.length() > .4f) lag.normalize(.4f); space.dir(lag); int lay = d < 20 ? 12 : d < 60 ? 6 : 3; float near = b.first ? .9f : 0;
            if (k.shell > .02f && d < 90 && !b.first) { flow(0, k.shell * (lead ? .22f : .15f) * 12 / lay * soft, .1f).i("skinned", 1).i("shells", lay).m("model", m).fv("bone", b.skin, 16).fv("show", Body.SHOW_ALL, 1).f("grow", lead ? .20f : .11f).v("drift", lag.x, .10f * k.shell, lag.z).v("axis", 0, 1, 0); Gl.mesh("knight_" + b.tier + ".2", lay); }
            if (d < 90 && (k.shell > .02f || k.heat > .3f) && !(b.seated() && b.slide() < .3f)) { flow(0, (k.shell * .30f + k.heat * .4f) * 12 / lay * soft, .25f + k.heat * .5f).f("near", near).i("skinned", 1).i("shells", lay).m("model", m).fv("bone", b.skin, 16).fv("show", b.shown(), 1).f("grow", .055f + .03f * k.heat).v("drift", lag.x * .5f, .02f, lag.z * .5f).v("axis", 0, 0, 1); Gl.mesh("sword_" + b.tier + ".1", lay); }
            if (k.sheath > .02f && d < 60) { flow(0, k.sheath * .22f * (.8f + .3f * (float) Math.sin(time * 13)) * soft, .6f).f("near", near).i("skinned", 1).i("shells", 7).m("model", m).fv("bone", b.skin, 16).fv("show", Body.SHOW_ALL, 1).f("grow", .035f).v("drift", 0, .02f, 0).v("axis", 0, 1, .3f); Gl.mesh("scabbard_" + b.tier + ".1", 7); }
            if (k.gain > .01f) { float fat = (b.first ? 1.15f * (float) Math.pow(Math.min(k.len, 3.6), .9) : (1.15f + 1.7f * ease(1.5, 12, k.len)) * (float) Math.pow(k.len, .9)) * (1 - .30f * k.heat); var c = Client.casts.get(b.id); flow(1, k.gain * soft * (c == null ? .55f : b.first ? .45f : 1), k.heat).f("near", near).f("len", k.len).f("pull", c != null ? ease(6.4, 6.7, c.time) : 0).m("model", new Matrix4f(m).mul(b.bones[Rig.SWORD]).translate(0, 0, -Rig.HILT).scale(fat, fat, k.len)); Gl.mesh("aura_blade", 1); }
            if (d < 50 && (b.glow > .05f || b.tier == 3) && !b.first && !lead) { var o = space.at(b.at); use("mote").i("mode", 8).f("gain", .25f + b.glow).f("seed", b.id.hashCode() & 255).v("body", o).v("dir", new Vector3f(lag).mul(4)); Gl.emptyInstances((int) ((b.tier == 3 ? 14 : 0) + 46 * b.glow)); }
        }
        shocks(soft); if (rib == null) rib = MemoryUtil.memAllocFloat(7 * 60000); rib.clear(); ribs = 0; trails(); int swept = ribs; arcs(); if (ribs > 0) { glBindVertexArray(Gl.ribbonVao); glBindBuffer(GL_ARRAY_BUFFER, Gl.ribbonVbo); rib.flip(); glBufferData(GL_ARRAY_BUFFER, rib, GL_STREAM_DRAW); use("trail").f("gain", soft); glDrawArrays(GL_TRIANGLES, 0, ribs); ribSwept = swept; } else ribSwept = 0;
        for (var q : Client.hits) if (q.step() != 7) { var dd = space.dir(new Vector3f(q.dir())); use("mote").i("mode", 7).f("gain", 1).f("seed", q.seed()).f("age", (float) (now - q.time())).f("girth", q.steel()).v("centre", space.at(q.at())).v("dir", dd); Gl.emptyInstances(q.step() == 5 ? 64 : 34); }
        if (cast != null) {
            if (t > .05f && t < 1.7f) motes(0, detail(280), .9f * (1 - ease(1.45, 1.6, t)), t, null); if (t > 1.5f && t < 4) motes(1, detail(900), 1.2f, t - 1.5f, null); if (t > 1.8f && t < 7.4f) motes(2, detail(900), ease(1.8, 2.8, t) * (1 - ease(6.4, 7.3, t)) * .9f, t, null); if (t > 6.3f && t < 8.5f) motes(3, detail(1100), ease(6.3, 6.9, t) * (1 - ease(8.2, 8.45, t)), t, null);
            if (t > 9.6f && t < 12.4f) motes(4, detail(900), ease(9.62, 9.9, t) * .8f, t, null); if (t > 11 && t < 14) motes(5, detail(1700), 1.1f, t - 11, null); if (t > 12.05f) motes(6, detail(3200), .85f * (1 - ease(14.4, 15, t)), t - 12.05f, null); ember();
        }
        glDepthMask(true); glDisable(GL_BLEND);
    }
    private static int ribSwept;
    private static void motes(int mode, int n, float gain, float age, float[] site) { var p = use("mote").i("mode", mode).f("gain", gain * (Client.gentle ? .6f : 1)).f("seed", cast.seed % 991).f("age", age).f("girth", 11 * (1 - .4f * ease(4, 5, t))).f("cutY", (float) Art.PLANE).f("open", Math.max(0, t - 11.04f)).v("centre", blade).v("sunCol", sunCol).v("skyCol", skyCol).f("drain", drain).f("dim", dim); if (site != null) p.fv("site", site, 4); Gl.emptyInstances(n); }
    /** Crystals and splinters: opaque or glassy, with depth. */
    private static void hardLight() {
        glDepthMask(true); var r = new Random(cast.seed + 5);
        if (t > 8.70f && t < 9.62f) {                                                    // the one crystal whose landing starts the cut
            float u = Math.clamp((t - 8.72f) / .78f, 0, 1), x = mouth.x + .07f, z = mouth.z + .16f, y = mouth.y - .02f - (mouth.y - .04f) * u * u, s = .030f * ease(8.70, 8.76, t) * (1 - ease(9.5, 9.62, t)); use("debris").i("kind", 1).f("gain", 1.8f).f("seed", 1).v("sunDir", sunDir).i("skinned", 0).i("shells", 0).m("model", new Matrix4f().translation(x, y, z).rotateY(u * 5).rotateX(.5f + u * 3).scale(s)); Gl.mesh("crystal_0", 1);
        }
        if (t > 3.2f && t < 8.2f || t > 12) for (int i = 0; i < detail(t > 12 ? 60 : 26); i++) {
            float a = r.nextFloat() * 6.28f, q = r.nextFloat(), s = .03f + .08f * r.nextFloat(), x, y, z; if (t > 12) { float born = 12 + r.nextFloat() * 1.3f, u = t - born, g = 1.5f + 26 * (float) Math.sqrt(q); if (u < 0) continue; x = (float) Math.sin(a) * g; z = (float) Math.cos(a) * g; y = 5 + 12 * r.nextFloat() - 3.4f * u - 1.1f * u * u; if (y < .05f) continue; s *= .7f * (1 - ease(14.2, 14.9, t)); }
            else { float len = Art.span(t), up = ease(3.9, 4.8, t) * (1 - ease(6.8, 7.8, t)), g = (.5f + 1.8f * q) * (.4f + len * .05f); if (up < .02f || caster == null || caster.who == null) { r.nextFloat(); continue; } float along = len * (.08f + .9f * r.nextFloat()); a += time * (1.3f + q); var p = space.at(caster.bone(Rig.SWORD, (float) Math.cos(a) * g, (float) Math.sin(a) * g, -along)); x = p.x; y = p.y; z = p.z; s *= up * (.7f + len * .05f); }
            use("debris").i("kind", 1).f("gain", 1).f("seed", i).v("sunDir", sunDir).i("skinned", 0).i("shells", 0).m("model", new Matrix4f().translation(x, y, z).rotateXYZ(a * 3 + time * 1.7f, a + time * 2.1f, i).scale(s)); Gl.mesh("crystal_" + i % 4, 1);
        }
        if (t > 11 && t < 14.2f) {
            glBindFramebuffer(GL_READ_FRAMEBUFFER, energy); glBindFramebuffer(GL_DRAW_FRAMEBUFFER, B.fbo); glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, GL_COLOR_BUFFER_BIT, GL_NEAREST); glBindFramebuffer(GL_DRAW_FRAMEBUFFER, energy); Gl.bind(Gl.COLOR, B.tex); var p = use("debris").i("kind", 2).v("sunDir", sunDir).i("skinned", 0).i("shells", 0); glEnable(GL_BLEND); glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
            for (int i = 0; i < detail(96); i++) {
                float a = (r.nextFloat() - .5f) * 2.0f, g = 3.5f + 66 * (float) Math.pow(r.nextFloat(), 1.7), born = 11.0f + .012f * g * r.nextFloat() + .25f * r.nextFloat() * r.nextFloat(), side = r.nextBoolean() ? 1 : -1, life = 1.5f + 1.4f * r.nextFloat(), vy = side * (1.5f + g * .10f) * (.5f + r.nextFloat()), vr = 2 + 9 * r.nextFloat(), s = (.10f + .55f * r.nextFloat() * r.nextFloat()) * (.6f + g * .045f), sp = 1 + 3 * r.nextFloat(), u = t - born; if (u < 0 || u > life) continue; float dr = (1 - (float) Math.exp(-1.5f * u)) / 1.5f, y = (float) Art.PLANE + side * GAP * g * .85f * Math.min(1, u * 6 + .2f) + vy * dr - 1.1f * u * u, f = ease(0, .10, u) * (1 - ease(life * .55, life, u)); g += vr * dr;
                p.f("gain", f * .92f).f("seed", i).m("model", new Matrix4f().translation((float) Math.sin(a) * g, y, (float) Math.cos(a) * g).rotateXYZ(i + u * sp, i * 2 + u * sp * .7f, u * .4f).scale(s, s, s * .8f)); Gl.mesh("shard_" + i % 6, 1);
            } glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
        }
    }
    private static void shocks(float soft) {
        double now = Client.now; var p = use("shock").i("skinned", 0).i("shells", 0);
        for (var q : Client.waves) { float u = (float) (now - q.time()), g = 1.75f; if (u > .8f) continue; var c = space.at(wave(q)); p.i("mode", 1).f("age", u).f("gain", 1.35f * soft * ease(0, .05, u) * (1 - ease(.5, .8, u))).m("model", new Matrix4f().translation(c).rotateY((float) Math.toRadians(space.yaw - q.yaw())).rotateX((float) Math.toRadians(q.pitch())).rotateZ((float) Math.toRadians(-q.roll())).translate(0, 0, -g * .8f).scale(g, g * 1.6f, g)); Gl.mesh("crescent", 1); }
        if (cast == null) return; float u = t - 1.5f;
        if (u > 0 && u < 2) { float R = 31 * (1 - (float) Math.exp(-u * 2.6f)) + .4f; p.i("mode", 0).f("age", u).f("gain", 1.5f * soft * (float) Math.exp(-u * 1.9f)).m("model", new Matrix4f().scaling(R, .8f + 3.4f * (1 - (float) Math.exp(-u * 2)), R)); Gl.mesh("band", 1); }
        u = t - 9.53f; if (u > 0 && u < .6f) { float R = 5.5f * (1 - (float) Math.exp(-u * 6)); p.i("mode", 0).f("age", u).f("gain", .8f * soft * (float) Math.exp(-u * 6)).m("model", new Matrix4f().translation(-.1f, 0, -.3f).scale(R, .7f, R)); Gl.mesh("band", 1); }
        u = t - 11.25f; if (u > 0 && u < 1.8f) { float R = 58 * (1 - (float) Math.exp(-u * 2.2f)); p.i("mode", 0).f("age", u).f("gain", .8f * soft * ease(0, .14, u) * (float) Math.exp(-u * 1.7f)).m("model", new Matrix4f().scaling(R, 2.2f + 4 * u, R)); Gl.mesh("band", 1); }
        for (int i = 0; i < 2; i++) { u = t - 11.10f - .11f * i; float life = 1.25f; if (u < 0 || u > life) continue; float R = 4.5f + (i == 0 ? 60 : 44) * u, z = 3 + (i == 0 ? 165 : 120) * (float) Math.pow(u, 1.12); p.i("mode", 1).f("age", u).f("gain", (i == 0 ? 1.15f : .5f) * soft * ease(0, .04, u) * (1 - ease(.55, life, u)) * (within ? .4f : 1)).m("model", new Matrix4f().translation(0, (float) Art.PLANE, z - R).scale(R * 1.1f, R * 1.4f, R)); Gl.mesh("crescent", 1); }
        u = t - 11.2f; if (u > 0 && u < .9f) { float R = 10 + 190 * ease(0, .8, u); p.i("mode", 2).f("age", u).f("gain", .8f * soft * (1 - u / .9f)).m("model", new Matrix4f().translation(0, (float) Art.PLANE, 0).scale(R, 1, R)); Gl.mesh("cut_fan", 1); }
    }
    /** The last spark on the scabbard. */
    private static void ember() { if (t < 12.4f) return; float g = ease(12.4, 13, t) * (1 - ease(14.55, 14.85, t)); if (g < .01f) return; use("mote").i("mode", 8).f("gain", g * .9f).f("seed", 3).v("body", mouth.x, mouth.y - .5f, mouth.z).v("dir", 0, 0, 0); Gl.emptyInstances(7); }

    // --- refraction, glow, output -------------------------------------------------------------------------------------
    private static void bends() {
        W.use(); glClearColor(0, 0, 0, 0); glClear(GL_COLOR_BUFFER_BIT); glDisable(GL_DEPTH_TEST); glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE); double now = Client.now;
        if (cast != null) {
            float col = bodyOfAura * ease(1.6, 2.4, t) * (1 - ease(7.4, 8.3, t)), lens = ease(6.6, 7.6, t) * (1 - ease(8.4, 8.6, t)) * .9f + .25f * ease(8.5, 8.6, t) * (1 - ease(9.4, 9.5, t)); if (col > .01f || lens > .01f) { Gl.bind(Gl.AUX, bodyOfAura > 0 ? V.tex : 0); use("distortion").i("mode", 2).f("column", col * (within ? .3f : 1)).f("lens", lens * (within ? .08f : 1)).v("centre", t < 8.4f ? blade : mouth).f("radius", 1.5f); Gl.quad(); }
            shell(0, 1, 0, 1.5f, 44, .045f, 1.5f); shell(.1f, 1.1f, .8f, 9.565f, 30, .018f, 5); shell(0, 1.1f, 2, 11.03f, 95, .050f, 2.0f); shell(0, 1.1f, 6, 11.25f, 150, .055f, 1.9f);
        }
        for (var q : Client.hits) if (q.step() == 5 || q.steel() < .5f) { float u = (float) (now - q.time()); if (u < .4f) { var c = space.at(q.at()); ring(c, 9 * u + .15f, .10f + u, .010f * (float) Math.exp(-u * 9)); } } for (var q : Client.ruptures) { float u = (float) (now - q.time()); if (u < .6f) ring(space.at(q.from()).add(0, 1, 0), 14 * u + .3f, .25f + u, .016f * (float) Math.exp(-u * 6)); float v = u - .2f; if (v > 0 && v < .6f) ring(space.at(q.to()).add(0, 1, 0), 16 * v + .3f, .25f + v, .020f * (float) Math.exp(-v * 6)); }
        if (ribSwept > 0) { glBindVertexArray(Gl.ribbonVao); use("drag").v("res", W.w, W.h).f("gain", 1); glDrawArrays(GL_TRIANGLES, 0, ribSwept); } glDisable(GL_BLEND);
    }
    private static void shell(float x, float y, float z, float at, float speed, float amount, float fall) { float u = t - at; if (u > 0 && u < 2.2f) ring(new Vector3f(x, y, z), .4f + speed * (1 - (float) Math.exp(-u * 1.4f)) / 1.4f, .5f + speed * u * .10f, amount * (float) Math.exp(-u * fall)); }
    private static void ring(Vector3f c, float radius, float width, float amount) { use("distortion").i("mode", 1).v("centre", c).f("radius", radius).f("width", width).f("amount", amount); Gl.quad(); }
    private static void bloom() {
        glDisable(GL_DEPTH_TEST); int n = glow.length; for (int i = 0; i < n; i++) { var s = i == 0 ? A : glow[i - 1]; glow[i].use(); Gl.bind(Gl.COLOR, s.tex); use("bloom").i("mode", i == 0 ? 0 : 1).v("texel", 1f / s.w, 1f / s.h); Gl.quad(); }
        glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE); for (int i = n - 1; i > 0; i--) { glow[i - 1].use(); Gl.bind(Gl.COLOR, glow[i].tex); use("bloom").i("mode", 2).v("texel", 1f / glow[i].w, 1f / glow[i].h).f("gain", .78f); Gl.quad(); } glDisable(GL_BLEND);
    }
    private static float shoulder;
    private static void finish(int color) {
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, out); glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, color, 0); glViewport(0, 0, w, h); Gl.bind(Gl.COLOR, A.tex); Gl.bind(Gl.AUX, glow[0].tex); Gl.bind(Gl.BEND, W.tex); shoulder = cast != null ? ease(0, 1, t) * (1 - ease(14, 15, t)) : 0;
        use("final").f("glowGain", .11f).f("vignette", cast != null ? .55f * ease(0, 1.3, t) * (1 - .4f * ease(1.5, 2, t)) * (1 - ease(12.5, 14.8, t)) + .35f * ease(7.5, 8.6, t) * (1 - ease(11, 11.1, t)) : 0).f("exposure", 1).f("shoulder", shoulder); glColorMask(true, true, true, false); Gl.quad(); glColorMask(true, true, true, true); glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, 0, 0);
    }
}
