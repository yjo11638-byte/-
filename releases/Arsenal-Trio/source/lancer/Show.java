package lancer;

import static org.lwjgl.opengl.GL33C.*;
import static lancer.Art.ease;
import static lancer.Client.pulse;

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
        System.out.println("[Lancer] targets " + w + "x" + h + " msaa " + samples + " glow " + n);
    }
    private static void free() { releaseStill(); if (A == null) return; for (var x : new Gl.Target[]{A, B, D, E, V, W}) x.free(); for (var g : glow) g.free(); glDeleteFramebuffers(energy); glDeleteFramebuffers(multi); glDeleteFramebuffers(out); glDeleteRenderbuffers(multiColor); glDeleteRenderbuffers(multiDepth); A = null; }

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
        var main = r.mainRenderTarget(); GpuTexture mc = main.getColorTexture(), md = main.getDepthTexture(); if (!(mc instanceof GlTexture color) || !(md instanceof GlTexture depth)) { Client.broken = true; System.err.println("[Lancer] needs the OpenGL backend (options.txt preferredGraphicsBackend:\"opengl\")"); return; }
        used = Client.frames;
        try (var saved = new Gl.Saved()) {
            if (!Gl.ready) { Gl.load(); return; }
            size(main.width, main.height); var state = r.gameRenderState().levelRenderState.cameraRenderState; Vec3 cam = state.pos;
            if (cast != null) { space = new Space(cast.origin, cast.yaw); t = cast.time; time = t + cast.seed % 97; scale = 1; } else { space = new Space(new Vec3(Math.floor(cam.x / 64) * 64, Math.floor(cam.y / 64) * 64, Math.floor(cam.z / 64) * 64), 0); t = 0; time = (float) (Client.now % 900); }
            eye.set(space.at(cam)); clip.set(projection).mul(state.viewRotationMatrix).mul(new Matrix4f().rotateY((float) Math.toRadians(-space.yaw)).translate(-eye.x, -eye.y, -eye.z)); clip.invert(inv);
            Gl.bind(Gl.DETAIL, Gl.detail); glActiveTexture(GL_TEXTURE0 + Gl.NOISE); glBindTexture(GL_TEXTURE_3D, Gl.noise); sky(r); glDepthMask(true);
            plan(); world(color.glId(), depth.glId()); Studio.probe("world", A.fbo, w, h); solids(); Studio.probe("solids", A.fbo, w, h); Studio.probe("cut", A.fbo, w, h); Studio.probe("volumes", A.fbo, w, h); energies(); Studio.probe("energies", A.fbo, w, h); bends(); Studio.probe("bends", W.fbo, W.w, W.h); bloom(); finish(color.glId());
        }
    }
    private static boolean within; private static float open, line, ringR, flash; private static Vector3f blade, mouth; private static Body caster;
    /** All numbers of the choreography that more than one pass needs. */
    private static void plan() {
        lamps.clear(); drain = 0; dim = 1; open = line = 0; ringR = 0; flash = 0; caster = cast == null ? null : Client.bodies.get(cast.who); within = caster != null && caster.who != null && caster.first; blade = new Vector3f(0, 1.2f, .3f); mouth = new Vector3f(.24f, .78f, .1f); float soft = Client.gentle ? .45f : 1;
        if (caster != null && caster.who != null) { blade = space.at(caster.bone(Rig.SWORD, 0, 0, -.7f)); mouth = space.at(caster.bone(Rig.SCABBARD, 0, 0, 0)); }
        if (cast != null) {
            drain = .30f * ease(0, 1.3, t) * (1 - ease(1.5, 1.7, t)) + .92f * ease(6.8, 8.5, t) * (1 - .62f * ease(11.0, 11.2, t)) * (1 - ease(12.4, 14.5, t)); if (!cast.mine()) drain *= 1 - .8f * ease(50, 170, eye.length());     // onlookers far away keep their colours
            flash=pulse(t,15.05f,6)*soft;
            dim=1-.71f*ease(0,3,t)*(1-ease(15,17.9,t));
            ringR=100*ease(15,16.46,t)*(1-ease(16.75,17.91,t));
            lamp(new Vector3f(0,3,0),25,1,.49f,.09f,flash*4+.22f);
        }
        double now = Client.now;
        for (Body b : Client.bodies.values()) if (b.who != null && b.visible && b.glow > .01f && b != caster) lamp(space.at(b.bone(Rig.SWORD, 0, 0, -.8f)), 2.2f, .05f, .30f, 1f, b.glow * (.75f + .10f * (float) Math.sin(time * 9)));
        for (var q : Client.hits) if (q.step() != 7) lamp(space.at(q.at()), 1.6f, q.steel() > .5f ? 1f : .3f, .62f, q.steel() > .5f ? .3f : 1f, 2.4f * (float) Math.exp(-(now - q.time()) * 17) * soft);
        for (var q : Client.waves) if(q.time()<=now)lamp(space.at(wave(q)), q.skill()==0?3.4f:9f, .06f, .35f, 1f, 1.65f * (1 - ease(.45, q.skill()==0?.8:1.45, now - q.time())));
        for (var q : Client.ruptures) { float u = (float) (now - q.time()); lamp(space.at(q.from()).add(0, 1, 0), 2.6f, .06f, .35f, 1f, 2.2f * (float) Math.exp(-u * 7) * soft); lamp(space.at(q.to()).add(0, 1, 0), 2.6f, .06f, .35f, 1f, 2.2f * pulse(u, Art.DASH_TICKS*.05f, 7) * soft); }
        sortLamps();
    }
    private static Vec3 wave(Client.Wave q) { double u = Art.front(q.skill(),Client.now-q.time()); return q.at().add(q.dir().x * u, q.dir().y * u, q.dir().z * u); }
    /** Vanilla frame to linear light, with sky, cloud, fissures and coloured light on the blocks. */
    private static void world(int color, int depth) {
        A.use(); glEnable(GL_DEPTH_TEST); glDepthFunc(GL_ALWAYS); Gl.bind(Gl.COLOR, color); Gl.bind(Gl.DEPTH, depth); boolean c = cast != null; var p = lit(use("atmosphere")).i("sky", c ? 1 : 0).v("cloudCol", cloudCol);
        p.f("glow",flash).f("haze",c?.21f*(1-ease(15,18,t)):0).f("cracks",ringR)
         .f("crackLit",c?1-ease(16.25,17.86,t):0).f("wake",0).f("pull",0).i("style",0)
         .f("hole",0).f("split",0).f("clouds",c?ease(0,3,t)*(1-ease(15,18,t)):0).f("cloudY",(float)(cloudY-space.o.y)).f("riftLit",0).f("cutY",1).f("ring",ringR);Gl.quad();
        Gl.bind(Gl.DEPTH, D.tex); glDepthFunc(GL_GEQUAL);
    }

    // --- things with a surface -------------------------------------------------------------------------------------
    private record Look(float seam, float eyes, float channel, float heat, float shell, float len, float gain, float sheath) {}
    private static Look look(Body b) {
        var c = Client.casts.get(b.id); float s = b.tier == 1 ? 0 : b.tier == 2 ? .16f : .42f, breathe = .85f + .15f * (float) Math.sin(Client.now * 2.1), ch = b.tier == 1 ? 0 : b.tier == 2 ? .30f : .60f;
        if(c==null && b.special()){
            float age=b.time(Client.now);var cut=Art.CUTS[b.act.step];
            float fire=ease(0,cut.from(),age)*(1-ease(cut.to(),cut.to()+.18,age));
            float energy=Math.max(b.glow,fire);
            return new Look(.5f+energy,0,1.15f*energy,.18f+.5f*energy,.72f*energy,1.26f+1.48f*energy,energy,0);
        }
        if(c==null && b.act!=null && b.act.step==Body.DASH){
            float charge=ease(0,.10,b.time(Client.now))*(1-ease(.58,.74,b.time(Client.now)));
            return new Look(.65f+charge,.03f,1.1f,.45f,charge*.57f,1.3f+2.32f*charge,Math.max(charge,b.glow),0);
        }
        if (c == null) { float after = b.act != null && b.act.step == Body.DASH ? 1 : 0; return new Look((s + b.glow * .9f + after * .6f) * breathe, b.tier == 3 ? .02f + .25f * b.glow : 0, ch * breathe + b.glow * 1.0f, b.glow * .25f, b.glow, b.reach() * 1.10f, b.glow * .87f, 0); }
        return new Look(.5f,.04f,.6f,.16f,.19f,1,0,0);
    }
    private static void solids() {
        List<Body> list = new ArrayList<>(); for (Body b : Client.bodies.values()) if (b.who != null && b.visible && b.at.distanceToSqr(space.o.x + 0, space.o.y, space.o.z) < 1e9 && space.at(b.at).distance(eye) < 250) list.add(b); boolean rocks=cast!=null&&t>15&&t<17.9f; if (list.isEmpty() && !rocks) { copyDepth(); return; }
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, multi); glViewport(0, 0, w, h); glDepthFunc(GL_ALWAYS); Gl.bind(Gl.COLOR, A.tex); use("blit").i("mode", 0); Gl.quad(); glDepthFunc(GL_GEQUAL); if (samples > 0) glEnable(GL_MULTISAMPLE);
        for (Body b : list) {
            float d = space.at(b.at).distance(eye); String lod = b.first || d < 13 ? "" : d < 42 ? ".1" : ".2", small = b.first || d < 20 ? "" : ".1"; var k = look(b); var p = lit(use("blade")).i("skinned", 1).i("shells", 0).m("model", space.place(b.base, b.turn)).fv("bone", b.skin, 16).fv("show", b.shown(), 1);
            float sky = .10f + .90f * b.sky; p.v("sunCol", new Vector3f(sunCol).mul(b.sky)).v("skyCol", new Vector3f(skyCol).mul(sky)).v("groundCol", new Vector3f(ground).mul(sky)).v("lampCol", .62f * b.lamp, .40f * b.lamp, .20f * b.lamp).f("near", b.first ? .9f : 0).f("ghost", 0).f("clearing", b.first ? .20f : 0).f("fade", cast != null ? .35f + .65f * dim : 1).f("seam", k.seam).f("eyes", k.eyes).f("channel", k.channel).f("heat", k.heat);
            String bodyMesh = "knight_" + b.tier + lod;
            if (!Client.fullArmor && b.who != null) {
                var skin = b.who.getSkin();
                var gpu = net.minecraft.client.Minecraft.getInstance().getTextureManager().getTexture(skin.body().texturePath()).getTexture();
                if (gpu instanceof com.mojang.blaze3d.opengl.GlTexture tex) {
                    Gl.bind(Gl.AUX, tex.glId());
                    p.i("avatarSkin", Gl.AUX);
                    bodyMesh = skin.model().name().equals("SLIM") ? "avatar_slim" : "avatar_wide";
                }
            }
            Gl.mesh(bodyMesh, 1); var move=Client.moves.get(b.id);double elapsed=move==null?-1:Client.now-move.start();
            if(!(move!=null&&move.id()==2&&elapsed>.2&&elapsed<1.78)&&!(b==caster&&t>12.64&&t<17.15))Gl.mesh("sword_"+(b.level>=20?4:b.tier)+small,1); 
        }
        if(rocks){float stamp=t;t-=4;rocks();t=stamp;} glDisable(GL_MULTISAMPLE);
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
    private static final float GAP = .125f;
    private static void cut() {
        if (cast == null || t < 9.6f || t > 14.9f) return; float slip = .16f * ease(9.66, 9.95, t) * (1 - ease(10.98, 11.05, t)) + 2.25f * open, gap = GAP * open + .00045f * ease(9.66, 9.95, t) * (1 - ease(11, 11.03, t)), scar = .9f * ease(11.6, 12.6, t) * (1 - ease(13.4, 14.8, t));
        glDisable(GL_DEPTH_TEST); B.use(); Gl.bind(Gl.COLOR, A.tex); use("cut").f("gap", gap).f("slide", slip).f("cutY", (float) Art.PLANE).f("split", Math.max(ease(9.66, 9.95, t) * (1 - ease(11, 11.4, t)) * .8f, open * 2.2f)); Gl.quad();
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, energy); glViewport(0, 0, w, h); Gl.bind(Gl.COLOR, B.tex); float soft = Client.gentle ? .45f : 1; use("rift").f("gap", open > .002f ? GAP * open : 0).f("cutY", (float) Art.PLANE).f("line", line).f("lineLen", 6 + 320 * ease(9.60, 9.86, t)).f("power", (.84f + 1.35f * pulse(t, 11.0f, 7)) * (within ? .72f : 1) * soft * (1 - .5f * ease(12.4, 14, t))).f("scar", scar); Gl.quad();
        // from here on the near half of the picture is what the plane left in front of the wound
        glEnable(GL_DEPTH_TEST);
    }
    // --- ray marched aura ------------------------------------------------------------------------------------------
    private static float bodyOfAura;
    private static void volumes() {
        bodyOfAura = 0; float rise = 0, girth = 0, gain = 0, pr = 0, pa = 0;
        if (cast != null) { rise = 168 * (float) Math.pow(ease(1.70, 3.15, t), .8) * (1 - ease(6.55, 8.15, t)); float held = ease(3.95, 4.9, t); girth = 21f * ease(1.55, 2.4, t) * (1 + .15f * held) * (1 - .90f * ease(6.6, 8.1, t)); gain = (1.0f - .88f * held + .45f * ease(6.7, 7.6, t)) * (1 - ease(7.9, 8.3, t)); pa = ease(6.45, 7.0, t) * (1 - ease(8.25, 8.5, t)); pr = 19 - 16.6f * ease(6.6, 8.2, t); }
        boolean v = rise > 1 && gain > .01f, c = pa > .01f; if (!v && !c) return; bodyOfAura = 1; glDisable(GL_DEPTH_TEST); V.use(); glClearColor(0, 0, 0, 0); glClear(GL_COLOR_BUFFER_BIT); glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
        if (v) { use("volume").f("rise", rise).f("girth", girth).f("gain", gain).f("pull", ease(6.4, 7.0, t)).f("spin", time * .55f).f("inside", within ? 1 : 0).i("steps", Client.quality == 0 ? 26 : Client.quality == 1 ? 38 : 54); Gl.quad(); } if (c) { use("compression").v("centre", blade).f("radius", pr).f("amount", pa).f("turn", time * 2.2f).f("inside", within ? 1 : 0); Gl.quad(); }
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, energy); glViewport(0, 0, w, h); Gl.bind(Gl.COLOR, V.tex); use("blit").i("mode", 1); Gl.quad(); glDisable(GL_BLEND); glEnable(GL_DEPTH_TEST);
    }

    // --- light without a surface --------------------------------------------------------------------------------------
    private static FloatBuffer rib; private static int ribs;
    private static void vertex(Vector3f p, float a, float b, float c, float d) { if (rib.remaining() < 7) return; rib.put(p.x).put(p.y).put(p.z).put(a).put(b).put(c).put(d); ribs++; }
    private static void quad(Vector3f a0, Vector3f a1, Vector3f b0, Vector3f b1, float ua, float ub, float v0, float v1, float sa, float sb, float k) { if(rib.remaining()<42)return; vertex(a0, ua, v0, sa, k); vertex(a1, ua, v1, sa, k); vertex(b1, ub, v1, sb, k); vertex(a0, ua, v0, sa, k); vertex(b1, ub, v1, sb, k); vertex(b0, ub, v0, sb, k); }
    private static void bolt(Vector3f a, Vector3f b, float jag, float width, float light, long seed, int fork) {
        int n = 17; var r = new Random(seed * 31 + (long) (time * 17) * 7919L); r.nextInt(); float len = a.distance(b); if (len < 1e-3 || light < .01f) return; if (within) { float n0 = Math.min(a.distance(eye), b.distance(eye)); if (len > 1.5f && n0 < 6) { width *= .12f + .10f * n0; light *= .6f; } } light *= .45f + .75f * r.nextFloat(); var p = new Vector3f[n]; p[0] = a; p[n - 1] = b;
        for (int step = n - 1; step > 1; step /= 2) for (int i = 0; i + step < n; i += step) { float j = jag * len * step / (n - 1); p[i + step / 2] = new Vector3f(p[i]).lerp(p[i + step], .4f + .2f * r.nextFloat()).add((r.nextFloat() - .5f) * j, (r.nextFloat() - .5f) * j, (r.nextFloat() - .5f) * j); }
        Vector3f pl = null, pr = null; for (int i = 0; i < n; i++) { var tan = new Vector3f(p[Math.min(n - 1, i + 1)]).sub(p[Math.max(0, i - 1)]); var side = tan.cross(new Vector3f(p[i]).sub(eye)).normalize(width * (1 - .75f * i / n) + .0012f * p[i].distance(eye)); if (!side.isFinite()) side.set(0, width, 0); var l = new Vector3f(p[i]).sub(side); var q = new Vector3f(p[i]).add(side); if (i > 0) quad(pl, pr, l, q, 0, 0, -1, 1, light * (1 - .5f * (i - 1f) / n), light * (1 - .5f * (float) i / n), 3); pl = l; pr = q; }
        for (int f = 0; f < fork; f++) { int i = 3 + r.nextInt(n - 6); var e = new Vector3f(p[i + 2]).sub(p[i - 1]).normalize(len * (.18f + .25f * r.nextFloat())).add((r.nextFloat() - .5f) * len * .35f, (r.nextFloat() - .5f) * len * .35f, (r.nextFloat() - .5f) * len * .35f).add(p[i]); if (e.isFinite()) bolt(new Vector3f(p[i]), e, jag, width * .6f, light * .6f, seed + 17 + f, 0); }
    }
    private static void trails() {
        double now = Client.now; for (Body b : Client.bodies.values()) { Body.Edge o = null; Vector3f oh = null, ot = null; for (var e : b.trail) { float life = e.kind() == 0 ? .21f : e.kind() == 1 ? .36f : 1.05f, age = (float) ((now - e.time()) / life); var hh = space.at(e.hx(), e.hy(), e.hz()); var tt = space.at(e.tx(), e.ty(), e.tz()); if (o != null && !e.cut() && age < 1 && e.kind() == o.kind()) { float oa = Math.min(1, (float) ((now - o.time()) / life)); quad(oh, ot, hh, tt, oa, Math.max(age, 0), 0, 1, o.speed(), e.speed(), e.kind()); } o = e; oh = hh; ot = tt; } }
    }
    private static Vector3f ring(double a, double r, double y) { return new Vector3f((float) (Math.sin(a) * r), (float) y, (float) (Math.cos(a) * r)); }
        // Curved energy surfaces in world coordinates. Draw once per cast for shared motifs.
    private static void seal(Vector3f c,float radius,float thick,float phase,float power,int count,float length,float tilt){
        if(power<.015f||radius<.06f)return;
        int segments=Math.max(6,72/count);
        for(int j=0;j<count;j++){
            Vector3f l=null,r=null;float last=0;
            for(int i=0;i<=segments;i++){
                float u=i/(float)segments,a=phase+(j+u*length)*6.2831853f/count;
                float w=thick*(length==1?1:.15f+.85f*(float)Math.sin(u*Math.PI));
                float y=tilt*(float)Math.sin(2*a+phase);
                var x=ring(a,radius-w,y-.3*w).add(c);var z=ring(a,radius+w,y+.3*w).add(c);
                float light=power*(length==1?1:(float)Math.sin(u*Math.PI));
                if(i>0)quad(l,r,x,z,(i-1f)/segments,u,-1,1,last,light,5);
                l=x;r=z;last=light;
            }
        }
    }
    private static void ray(Vector3f start,Vector3f end,float width,float power,int type){
        var edge=new Vector3f(end).sub(start).cross(new Vector3f(eye).sub(start));
        if(edge.lengthSquared()<1e-7f)return;
        edge.normalize(width);
        quad(new Vector3f(start).sub(edge),new Vector3f(start).add(edge),new Vector3f(end).fma(-.025f,edge),new Vector3f(end).fma(.025f,edge),0,1,-1,1,power,power*.32f,type);
    }
    // Tapered strips, with UV measured along the moving cutting edge.
    private static void corona(Vector3f c,Vector3f x,Vector3f y,float r,float w,float phase,float span,float energy,int kind){
        Vector3f a=null,b=null;
        for(int i=0;i<=56;i++){
            float s=i/56f,t=phase+s*span,k=(float)Math.sin(Math.PI*s);
            var d=new Vector3f(x).mul((float)Math.cos(t)).fma((float)Math.sin(t),y);
            var inner=new Vector3f(c).fma(r-w*k,d);
            var outer=new Vector3f(c).fma(r+w*k,d);
            if(i>0)quad(a,b,inner,outer,(i-1)/56f,s,-1,1,energy,energy,kind);
            a=inner;b=outer;
        }
    }
    private static void spearWake(Vector3f start,Vector3f d,float dist,float radius,float age,float power,int strands){
        if(dist<.12f||power<.01f)return;
        var x=new Vector3f(d).cross(Math.abs(d.y)>.96?new Vector3f(1,0,0):new Vector3f(0,1,0)).normalize();
        var y=new Vector3f(d).cross(x);
        float span=Math.min(dist,strands==5?100:21);
        var tip=new Vector3f(start).fma(dist,d);
        for(int k=0;k<strands;k++){
            Vector3f l=null,r=null;
            for(int j=0;j<=64;j++){
                float f=j/64f,a=k*6.283185f/strands+age*9-f*(strands==5?18:10);
                float taper=(float)Math.sin(Math.PI*f);
                var out=new Vector3f(x).mul((float)Math.cos(a)).fma((float)Math.sin(a),y);
                var pivot=new Vector3f(tip).fma(-f*span,d).fma(radius*taper*(1-.36f*f),out);
                float w=radius*(.06f+.18f*taper);
                var left=new Vector3f(pivot).fma(-w,out);var right=new Vector3f(pivot).fma(w,out);
                if(j>0)quad(l,r,left,right,(j-1f)/64,f,-1,1,power*(1-f*.6f),power*(1-f*.6f),13);
                l=left;r=right;
            }
        }
        ray(tip,new Vector3f(tip).fma(-span,d),radius*.23f,power,5);
        for(int i=0;i<3;i++){
            float f=.2f+i*.23f;
            var ring=new Vector3f(tip).fma(-span*f,d);
            corona(ring,x,y,radius*(1.35f-.19f*i),radius*.058f,age*4+i,5.96f,power,13);
        }
    }
    private static void relic(String key,Matrix4f pose,float energy){
        if(energy<.008f)return;
        if(key.equals("dragon")||key.equals("jaw")||key.equals("fin")||key.equals("talon")||key.equals("vertebra")){
            flow(5,energy,0).i("dragonMesh",key.equals("dragon")?2:0).m("model",pose);
            Gl.mesh(key,1);
            if(key.equals("dragon")&&!closeShot)relic("jaw",new Matrix4f(pose).translate(0,-.91f,0).rotateX(.15f+.11f*(float)Math.sin(time*6)),energy);
            return;
        }
        flow(3,energy,.45f).m("model",pose);Gl.mesh(key,1);
    }
    private static void snake(Matrix4f head,float power){
        if(power<.01f)return;
        relic("dragon",head,power);
        Matrix4f prev=new Matrix4f(head).scale(.78f);
        for(int i=1;i<=15;i++){
            float s=i/15f;
            var next=new Matrix4f(head).translate(s*1.58f*(float)Math.sin(time*6+s*7),s*.62f*(float)Math.cos(s*8+time*4),-i*1.03f).scale(.78f-.49f*s);
            link(prev,next,power);prev=next;
        }
        relic("fin",new Matrix4f(prev).scale(1.54f),power);
    }
    private static void link(Matrix4f prev,Matrix4f next,float power){
        flow(5,power,0).i("dragonMesh",1).m("model",next).m("nextJoint",prev);
        Gl.mesh("vertebra",1);
    }
    private static void lance(Vector3f a,Vector3f b,float width,float gain){
        var d=new Vector3f(b).sub(a);float n=d.length();if(n<.04f)return;
        relic("equinox",new Matrix4f().translation(a).rotate(new Quaternionf().rotationTo(new Vector3f(0,0,-1),d.normalize())).scale(width,width,n),gain);
    }
    private static final float[][] coils={{0,0,8},{0,0,0},{-6,7,-6},{-14,9,-7},{-18,1,-5},{-17,-9,-3},{-8,-13,-4},{4,-10,-9},{13,1,-7},{22,3,-6},{29,-2,-4},{26,-10,0},{16,-12,1},{7,-8,-2},{-9,-6,-14},{-24,-9,-15},{-32,-5,-13},{-29,1,-16},{-18,-1,-22},{9,-4,-20},{28,0,-16},{32,10,-13},{24,13,-10},{17,10,-9}};
    private static Vector3f knot(int k){return new Vector3f(coils[Math.max(0,Math.min(coils.length-1,k))]);}
    private static Vector3f spine(float clock,float s){
        float u=clock-6,theta=1.57f+u*1.94f-s*.0268f;
        float r=35+6*(float)Math.sin(s*.064f+clock*2);
        var q=new Vector3f(r*(float)Math.cos(theta),14+34*(1-ease(6,8.6,clock))+.14f*s+4*(float)Math.sin(theta*2),r*(float)Math.sin(theta));
        float mount=ease(8.56,9.45,clock);
        float angle=s*.074f-(clock-9)*1.26f,rad=17*ease(-9,42,s);
        var seat=new Vector3f(rad*(float)Math.sin(angle),Art.ascent(clock)-4-.076f*s+2*(float)Math.sin(angle*2)*ease(0,45,s),-s*(1-ease(0,28,s))+rad*(float)Math.cos(angle)-1.8f);
        float mix=ease(6.09,6.55,clock);
        if(mix>0){
            float p=s/8.69f;int i=(int)Math.floor(p);float f=p-i;
            var path=knot(i).lerp(knot(i+1),f*f*(3-2*f)).add(knot(i+1).sub(knot(i-1)).mul(.5f*f*(1-f)*(1-f))).add(knot(i+2).sub(knot(i)).mul(.5f*f*f*(f-1)));
            path.add(0,36+1.13f*(float)Math.sin(clock*3-s*.12),0);
            q.lerp(path,mix);
        }
        return q.lerp(seat,mount).lerp(new Vector3f(0,65,1),ease(11.86,12.86,clock));
    }
    private static boolean closeShot;
    private static Matrix4f joint(float clock,float s,float fade){
        var dir=spine(clock,s-.5f).sub(spine(clock,s+.5f));
        if(dir.lengthSquared()<.00001)dir.set(0,0,1);
        dir.normalize();
        var up=Math.abs(dir.y)>.997f?new Vector3f(0,0,1):new Vector3f(0,1,0);
        float r=fade*(3.54f-1.72f*ease(28,163,s))*(1-.38f*ease(153,200,s));
        r*=1-.34f*ease(8.56,9.55,clock);
        return new Matrix4f().translation(spine(clock,s)).rotate(new Quaternionf().lookAlong(new Vector3f(dir).negate(),up).conjugate())
            .rotateZ(.117f*(float)Math.sin(s*.055f+clock*2)).scale(r);
    }
    static float[] portrait(float t){
        float u=ease(6.55,8.56,t);
        return new float[]{6-9*u,35,52-6*u,0,36,0,46};
    }
    private static void beast(float clock,float gain){
        float fade=ease(5.84,6.5,clock)*(1-ease(11.55,12.18,clock));
        if(fade<.01)return;
        glDepthMask(true);
        var prev=joint(clock,0,fade);
        for(int i=1;i<=74;i++){
            var next=joint(clock,i*2.7f,fade);
            flow(5,gain*fade,0).i("dragonMesh",1).m("model",next).m("nextJoint",prev);
            Gl.mesh("vertebra",1);
            if(i==7||i==36)for(int j:new int[]{-1,1})
                relic("talon",new Matrix4f(prev).scale(j,1,1).translate(.52f,-.4f,0).rotateX(.38f*(float)Math.sin(clock*4+i+j)).scale(1.48f),gain*fade);
            prev=next;
        }
        relic("fin",new Matrix4f(prev).scale(2.65f),gain*fade);
        var frame=joint(clock,0,1).scale(.91f*fade);
        if(clock>=6.55f&&clock<8.56f){
            frame=new Matrix4f().translation(spine(clock,0)).rotateY(.13f-.21f*ease(6.55,8.56,clock)).rotateX(.235f+.035f*(float)Math.sin(clock*5)).scale(3.14f);
            for(int side:new int[]{-1,1})relic("talon",new Matrix4f().translation(side*8,28,5).scale(side*4f,4f,4f),gain);
        }
        closeShot=true;
        try{relic("dragon",frame,fade*gain);}finally{closeShot=false;}
        float roar=pulse(clock,7.52f,2.65f);
        relic("jaw",new Matrix4f(frame).translate(0,-.91f,0).rotateX(.082f+.74f*roar+.047f*(float)Math.sin(clock*7)),fade*gain);
        glDepthMask(false);
    }
    private static void heaven(float clock,float soft){
        beast(clock,soft);
        float grow=ease(11.78,13.78,clock),drop=ease(14,14.72,clock)*.9f+.1f*ease(14.95,15,clock);
        float fade=grow*(1-ease(15.58,17.26,clock));
        if(fade>.002){
            var tip=new Vector3f(0,57-60*drop,6);
            lance(new Vector3f(tip).add(0,180*grow,0),tip,115*grow,soft*fade);
            for(int j=0;j<2;j++)for(int k=0;k<38;k++){
                float a=clock*2.7f+k*.33f+j*3.14159f;
                var point=ring(a,6*grow,52*grow+2.68*k*grow).add(tip);
                relic("vertebra",new Matrix4f().translation(point).rotateY(a+1.57f).rotateX(-.94f).scale(1.33f*grow,1.33f*grow,2.26f*grow),soft*fade);
            }
        }
    }
    private static void heavenTrails(float clock){
        if(clock>6.55&&clock<8.56){
            for(int j=0;j<16;j++){
                float ang=j*2.4f;
                var start=spine(clock,j*10+6).add(0,0,4.2f);
                var end=new Vector3f(start).add(23*(float)Math.cos(ang),21*(float)Math.sin(ang),5);
                bolt(start,end,.49f,.39f,3.7f,211+j,3);
            }
        }
        if(clock>2&&clock<14.8){
            for(int j=0;j<11;j++){
                double a=j*2.4;float strike=pulse(clock,2.6f+j*1.08f,5);
                bolt(ring(a,42,87),ring(a+.12,36,2),2,.6f,strike*2,j*7,0);
            }
        }
        if(clock>12&&clock<15.3){
            for(int i=0;i<9;i++){
                float y=14+i*16;
                float e=ease(12,13.7,clock)*(1-ease(14.1+i*.05,15.24,clock));
                seal(new Vector3f(0,y,6),9+i*2.3f,.62f,clock*3+i,e,5,.85f,3);
            }
        }
        float u=clock-15;
        if(u>=0){
            for(int j=0;j<5;j++){
                float age=u-j*.11f;
                if(age<0)continue;
                float radius=101*ease(0,1.38,age);
                seal(new Vector3f(0,.65f+j*.36f,0),radius,1.75f-j*.17f,age*3,1.45f*(1-ease(.57,1.8,age)),1,1,1.2f);
            }
            var rng=new Random(710);
            for(int i=0;i<127;i++){
                double a=i*2.4;float v=rng.nextFloat();
                var foot=ring(a,2+11*v,.15);var top=ring(a,4+26*v,133*(1-v)*ease(0,.4,u));
                ray(foot,top,1.2f,1-ease(.21,1.8,u),13);
            }
        }
    }
    private static void arts(Client.Move q,float u,boolean mesh,float soft){
        if(u<0)return;
        Vector3f a=space.at(q.a()).add(0,1.35f,0),b=space.at(q.b());
        Vector3f d=new Vector3f(b).sub(a);if(d.lengthSquared()<.00001)d.set(0,0,1);d.normalize();
        var x=new Vector3f(-d.z,0,d.x);if(x.lengthSquared()<.001)x.set(1,0,0);x.normalize();
        var y=new Vector3f(x).cross(d);
        float g=soft*(q.empowered()?1.42f:1)*(q.thunder()?1.23f:1);
        if(q.id()==1){
            for(int i=0;i<106;i++){
                float age=u-i*.0176f;
                if(age<0||age>.23)continue;
                float f=(float)Math.sin(age*13.65),r=.32f+(i%8)*.27f;
                var dir=new Vector3f(x).mul((float)Math.cos(i*2.4)).fma((float)Math.sin(i*2.4),y);
                var tip=new Vector3f(a).lerp(b,.25f+.75f*ease(0,.14,age)).fma(r,dir);
                var tail=new Vector3f(tip).fma(-6*f,d);
                if(mesh)lance(tail,tip,4,g*f*.78f);else{
                    ray(tail,tip,.15f,g*f,13);
                    ray(tip,new Vector3f(a).fma(.19f,dir),.12f*f,g*f*.91f,13);
                    if(q.thunder()&&i%6==0)bolt(tip,new Vector3f(tip).add(1.4f,5,0),1,.08f,g*f,i,0);
                }
            }
            if(!mesh&&u>1.74)spearWake(a,d,a.distance(b)*ease(1.74,2,u),3,u,g*(1-ease(2,2.4,u)),3);
            if(mesh&&q.thunder())snake(new Matrix4f().translation(a).rotate(new Quaternionf().rotationTo(new Vector3f(0,0,1),d)).translate(0,1,-3).scale(1.3f),g*(1-ease(1.84,2.21,u)));
        }else if(q.id()==2){
            float flight=Math.clamp((u-.2f)/.7f,0f,1f),back=ease(1.22,1.8,u),length=5+7*q.charge();
            var tip=new Vector3f(a).lerp(b,flight-back);
            float energy=g*ease(.04,.22,u)*(1-ease(1.65,1.8,u));
            if(mesh){
                var tumble=new Vector3f(d).rotateAxis(back*12.56637f,x.x,x.y,x.z);
                lance(new Vector3f(tip).fma(-length,tumble),tip,length,energy);
                if(q.thunder())snake(new Matrix4f().translation(tip).rotate(new Quaternionf().rotationTo(new Vector3f(0,0,1),d)).scale(1.39f),energy);
            }else{
                spearWake(a,d,a.distance(tip),1+3*q.charge(),u,energy,3);
                for(int j=0;j<5;j++){
                    float f=(j+1)*.16f,age=u-(.2f+f*.7f);
                    if(age>0&&age<.57)corona(new Vector3f(a).lerp(b,f),x,y,9*ease(0,.57,age),.55f,u,6.28f,g*(1-ease(.13,.56,age)),13);
                }
                if(u>1)for(int i=0;i<4;i++)seal(b,(6+14*q.charge())*ease(1,1.52,u),.59f,u+i,g*(1-ease(1.22,1.89,u)),1,1,i*1.2f);
            }
        }else if(q.id()==3){
            float h=(b.y-a.y+1.35f)*Art.flight(u),spin=u*6;
            var pos=new Vector3f(a).add(0,h,0);
            if(mesh){
                Matrix4f lastScale=null;for(int j=0;j<=26;j++){
                    float z=spin-j*.27f;
                    var p=ring(z,4.6,h-j*Math.min(.6,Math.max(0,h)/26)).add(a);
                    if(p.y<a.y-2)continue;
                    float e=g*(1-ease(2,2.41,u));
                    var part=new Matrix4f().translation(p).rotateY(z+1.57f).rotateX(-.35f);
                    if(j==0)relic("dragon",new Matrix4f(part).scale(1.25f),e);
                    part.scale(.87f-.51f*ease(13,26,j));
                    if(lastScale!=null&&e>.01f)link(lastScale,part,e);
                    if(j==26)relic("fin",new Matrix4f(part).scale(1.5f),e);
                    lastScale=part;
                }
            }else{
                for(int i=0;i<6;i++)seal(pos,3+i*2.5f,.56f,spin+i*2,g*(1-ease(1.98,2.4,u)),3,.78f,i*.75f);
                if(u>1.92)ray(new Vector3f(b).add(0,6,0),pos,1.3f,g*(1-ease(2.4,2.8,u)),5);
                if(u>2.4){
                    for(int i=0;i<48;i++){
                        float k=(u-2.4f)*1.3f;
                        var src=ring(i*2.4,3+26*k,-1.1).add(a);
                        var dst=ring(i*2.4,5+28*k,13*k*(1-k)*(1+i%4)-1.1).add(a);
                        ray(src,dst,.13f,g*(1-ease(.23,.96,k)),13);
                    }
                }
                if(u>=2.4)for(int i=0;i<4;i++)seal(new Vector3f(a).add(0,-.84f,0),35*ease(2.4,3.1,u),.73f,spin+i,g*(1-ease(2.64,3.2,u)),1,1,i);
            }
        }
    }
    private static void martial(){
        if(cast!=null)heavenTrails(t);
        var seen=new java.util.HashSet<Integer>();
        for(var q:Client.waves){
            float u=(float)(Client.now-q.time());
            if(u<0||u>(q.skill()==0?.82f:2.16f))continue;
            int id=q.skill();boolean main=seen.add(q.seed());
            var origin=space.at(q.at());
            if(origin.distanceSquared(eye)>225*225)continue;
            float life=Art.travel(id)*.05f;
            float fade=id==0?1-ease(.32,.76,u):1-ease(life-.06,life+.42,u),power=ease(0,.055,u)*fade;
            float advance=Art.front(id,u);
            float scaleFx=id==0?1:1+2.4f*ease(0,20,advance);
            if(id==1||id==2){
                Vector3f aim=space.dir(new Vector3f(q.dir())).normalize();
                spearWake(origin,aim,advance,id==1?2.45f:1.72f,u,power,id==1?3:2);
                continue;
            }
            if(id==3){
                if(!main)continue;
                float rad=advance;
                float turn=ease(.8,1.04,u);
                float radius=28*ease(0,.86,u)*(1-ease(1.64,2.,u));
                if(rad<.1f)continue;
                for(int tooth=0;tooth<24;tooth++){
                    double theta=tooth*Math.PI/12+u*.32;
                    var root=ring(theta,rad,-1.1).add(origin);
                    var high=ring(theta+.085,rad*(u>.9?.83:1.09),3+5*Math.sin(u*Math.PI/1.8)).add(origin);
                    ray(root,high,.46f,power,5);
                    ray(root,high,.09f,power,6);
                }
                var axis=new Vector3f(1,0,0);
                for(int j=0;j<3;j++){
                    float a=j*2.0944f+u*1.9f;
                    var tangent=new Vector3f(axis).rotateY(a);
                    var slope=new Vector3f(0,.39f+.25f*turn,1).normalize().rotateY(a);
                    corona(origin,tangent,slope,rad,1.34f,u*5+j*2.09f,4.8f,power,12);
                    corona(origin,tangent,slope,rad*.94f, .24f,u*5+j*2.09f+.4f,4.2f,power*.8f,12);
                }
                seal(origin,radius,.22f,u*.5f,.72f*power,1,1,0);
                for(int j=0;j<32;j++){
                    double a=j*Math.PI/16;
                    var root=ring(a,radius,-1).add(origin);
                    var top=ring(a,radius,1.5+4*turn+2*Math.cos(4*a)).add(origin);
                    ray(root,top,.145f,power*(.35f+turn*.6f),6);
                }
                var floor=new Vector3f(origin).add(0,-1.12f,0);
                seal(floor,rad,.39f,0,1.18f*fade,1,1,0);
                seal(floor,rad*.87f,.08f,-u*2.2f,.8f*fade,12,.81f,0);
                seal(origin,rad,.91f,u*6,1.32f*fade,3,.94f,.83f);
                seal(floor,rad*.62f,.18f,-u*1.9f,1.05f*fade,24,.78f,.16f);
                seal(floor,rad*.55f,.11f,u,.86f*fade,1,1,0);
                seal(origin,rad*.78f,.38f,-u*5,.86f*fade,6,.87f,1.15f);
                seal(origin,rad*.92f,.15f,-u*6,.9f*fade,5,.69f,.56f);
                var rng=new Random(q.seed());
                Vector3f tip0=null,foot0=null;
                for(int j=0;j<=112;j++){
                    double a=j*Math.PI/56;
                    float waveHeight=(float)(.78+.38*Math.sin(6*a+u*8)+.22*Math.sin(13*a-u*17));
                    var foot=ring(a,rad,-.64).add(origin);
                    var tip=ring(a+.19,rad*.88,waveHeight*scaleFx*1.55).add(origin);
                    if(j>0)quad(foot0,tip0,foot,tip,(j-1f)/112,j/112f,0,1,fade,fade,7);
                    tip0=tip;foot0=foot;
                    float rr=rad*(.72f+.31f*rng.nextFloat());
                    var ember=ring(a,rr,rng.nextFloat()*2.7*scaleFx-1).add(origin);
                    ray(ember,new Vector3f(ember).add(.12f,.18f+rng.nextFloat()*.38f,0),.021f,fade,8);
                }
                for(int j=0;j<24;j++){
                    double a=j*Math.PI/12+q.seed()*.1;
                    var foot=ring(a,rad*.94,.01).add(floor);
                    var tip=ring(a+.16,rad*(1.02+.09*Math.sin(j)),(1.25+.65*Math.cos(j*5))*scaleFx*1.7*ease(.04,.38,u)).add(floor);
                    ray(foot,tip,.103f,fade,6);
                }
                continue;
            }
            var dir=space.dir(new Vector3f(q.dir())).normalize();
            var side=new Vector3f(-dir.z,0,dir.x);
            if(side.lengthSquared()<1e-6f)side.set(1,0,0);else side.normalize();
            var up=new Vector3f(side).cross(dir).negate();
            float roll=(float)Math.toRadians(q.roll());
            var arm=side.mul((float)Math.cos(roll)).fma((float)Math.sin(roll),up);
            var normal=new Vector3f(arm).cross(dir);
            if(id!=0&&main){
                seal(new Vector3f(origin).add(0,-1.07f,0),.4f+9.4f*ease(0,.66,u),.245f,u*4,.78f*fade,6,.87f,.03f);
            }
            var c=space.at(wave(q));
            float half=Art.half(id,advance)*1.17f;
            if(id==1){
                if(main){
                    for(int j=0;j<4;j++){
                        float phase=j*1.5708f+u*3;
                        corona(c,arm,normal,half*.77f,.54f,phase,1.32f,power,10);
                        corona(c,arm,normal,half*.88f,.14f,phase+.3f,1.14f,power,10);
                    }
                }
                if(q.roll()==0){
                    for(int j=-1;j<=1;j++){
                        var center=new Vector3f(c).fma(.6f*j,normal);
                        corona(center.fma(-half*1.85f,dir),dir,arm,half*1.85f, j==0?1.5f:.16f,-.64f,1.28f,power,10);
                    }
                }
            }
            if(id==2){
                // Each wave carries a braided wake back along its own flight path.
                for(int j=0;j<3;j++){
                    Vector3f left=null,right=null;
                    for(int n=0;n<=36;n++){
                        float v=n/36f,a=j*2.0944f+v*8-u*7;
                        float spread=half*(.12f+.44f*v);
                        var point=new Vector3f(c).fma(-Math.min(advance,24)*v,dir)
                            .fma(spread*(float)Math.sin(a),arm).fma(spread*(float)Math.cos(a),normal);
                        var delta=new Vector3f(arm).mul((float)Math.cos(a)).fma(-(float)Math.sin(a),normal).mul(.65f*(1-v));
                        var l=new Vector3f(point).sub(delta);var r=new Vector3f(point).add(delta);
                        if(n>0)quad(left,right,l,r,(n-1)/36f,v,-1,1,power*(1-v),power*(1-v),11);
                        left=l;right=r;
                    }
                }
            }
            var rng=new Random(13*q.seed()+(long)(q.yaw()*16+roll*62));
            Vector3f oldEdge=null,oldTail=null;
            for(int j=0;j<=42;j++){
                float h=j/21f-1,cur=1-h*h;
                float wobble=(float)Math.sin(h*7+roll*2+u*18);
                var edge=new Vector3f(c).fma(half*h,arm).fma(-half*.52f*h*h,dir)
                    .fma(id==2?.1f*(float)Math.sin(h*4+u*14):0,normal);
                float reach=Math.min(u*48,scaleFx*(id==2?3.6f:5.3f)*(.28f+.68f*cur+.15f*wobble));
                var tail=new Vector3f(edge).fma(-reach,dir).fma(.38f*h,arm).fma(.32f*wobble,normal);
                if(j>0)quad(oldEdge,oldTail,edge,tail,(j-1f)/42,j/42f,0,1,power,power,7);
                oldEdge=edge;oldTail=tail;
                if(rng.nextFloat()<.49f){
                    var particle=new Vector3f(edge).lerp(tail,rng.nextFloat()).fma((rng.nextFloat()-.5f)*1.35f,normal);
                    ray(particle,new Vector3f(particle).fma(-.12f-rng.nextFloat()*.6f,dir).fma(.14f*h,arm),.013f+rng.nextFloat()*.032f,power,8);
                }
            }
            for(int lane=-1;lane<=1;lane++){
                Vector3f l=null,r=null;
                for(int i=0;i<=26;i++){
                    float h=i/13f-1,curve=1-h*h;
                    var mid=new Vector3f(c).fma(half*h,arm).fma(-half*(.52f*h*h+.24f*Math.abs(lane)),dir)
                        .fma(lane*scaleFx*(.1f+.105f*curve)+(id==2?.10f*(float)Math.sin(h*4+u*14):0),normal);
                    float width=scaleFx*(lane==0?.81f:.136f)*curve+.003f;
                    var x=new Vector3f(mid).fma(-width,dir).fma(-width*.33f,normal);
                    var z=new Vector3f(mid).fma(width*.21f,dir).fma(width*.33f,normal);
                    float p=power*(lane==0?1.25f:.56f);
                    if(i>0)quad(l,r,x,z,(i-1f)/26,i/26f,-1,1,p,p,4);
                    l=x;r=z;
                    if(lane==0&&i%9==1){
                        var aft=new Vector3f(mid).fma(-Math.min(u*29,2.4f+curve*3),dir).fma(.28f*h,arm);
                        ray(mid,new Vector3f(mid).lerp(aft,.19f+.34f*rng.nextFloat()),.051f,p*.66f,6);
                    }
                }
            }
            if(id==1){
                float linger=ease(.015,.11,u)*(1-ease(.36,1.05,u));
                var focus=new Vector3f(origin).fma(8.5f,dir);
                for(int sign:new int[]{-1,1})ray(focus,new Vector3f(focus).fma(sign*(4.45f+u*4),arm),.18f,linger,5);
            }
            if(id==2&&u<1.15f)bolt(c,new Vector3f(c).fma(-Math.min(12,u*38),dir),.19f,.081f,power,q.seed()+(long)q.yaw(),0);
        }
        int count=0;
        for(var hit:Client.hits){
            float u=(float)(Client.now-hit.time());
            if(u<0||u>.34f||hit.step()==7||++count>12)continue;
            var c=space.at(hit.at());var random=new Random(hit.seed());
            float power=1-ease(.035,.34,u);
            for(int j=0;j<11;j++){
                var d=new Vector3f(random.nextFloat()-.5f,random.nextFloat()-.42f,random.nextFloat()-.5f);
                if(d.lengthSquared()<.001f)continue;
                d.normalize((.68f+random.nextFloat()*1.31f)*ease(0,.22,u));
                ray(new Vector3f(c).fma(.58f*ease(0,.34,u),d),new Vector3f(c).add(d),.055f,power,j%3==0?6:5);
            }
        }
    }

    private static void arcs() {
        for (Body b : Client.bodies.values()) if (b.who != null && b.visible && !Client.casts.containsKey(b.id) && b.glow > .4f) { int n = b.tier == 3 ? 2 : 1; for (int i = 0; i < n; i++) { var r = new Random((long) (time * 9) * 31 + i + b.id.hashCode()); if (r.nextFloat() > .55f) continue; float s = .2f + .7f * r.nextFloat(), e = s + .25f + .2f * r.nextFloat(); bolt(space.at(b.bone(Rig.SWORD, .02f, 0, -s)), space.at(b.bone(Rig.SWORD, -.03f, .02f, -e)), .5f, .006f, b.glow * 1.1f, i + 40, 0); } }
        for (var q : Client.hits) { float u = (float) (Client.now - q.time()); if (u < .16f && q.steel() < .9f && q.step() != 7) { var c = space.at(q.at()); for (int i = 0; i < 3; i++) { var r = new Random(q.seed() + i); bolt(c, new Vector3f(c).add((r.nextFloat() - .5f) * 1.5f, (r.nextFloat() - .4f) * 1.4f, (r.nextFloat() - .5f) * 1.5f), .6f, .012f, 1.6f * (1 - u / .16f), q.seed() + i, 1); } } }
        for (var q : Client.ruptures) { float u = (float) (Client.now - q.time()); if (u < .35f) { var a = space.at(q.from()).add(0, 1, 0); var b = space.at(Art.dashAt(q.from(),q.to(),q.steps(),u/.6)).add(0, 1, 0); for (int i = 0; i < 4; i++) { var o = new Vector3f((float) Math.sin(i * 2) * .5f, (float) Math.cos(i * 3) * .6f, (float) Math.cos(i * 2) * .5f); bolt(new Vector3f(a).add(o), new Vector3f(b).add(o), .10f, .016f, 1.3f * (1 - u / .35f), q.seed() + i, 1); } } }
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
    private static Gl.Program flow(int mode, float gain, float heat) { return use("flow").i("dragonMesh",0).i("mode", mode).f("gain", gain).f("heat", heat).f("pull", 0).f("len", 1).i("skinned", 0).i("shells", 0); }
    private static Gl.Target still,stillDepth;
    private static Client.Cast stopped;
    private static void releaseStill(){
        if(still!=null){still.free();stillDepth.free();still=null;stillDepth=null;}
        stopped=null;
    }
    // Only the local third-person cinematic has a locked camera for this interval.
    private static void chronostasis(){
        if(cast==null||t<9.74f||t>=11f||!cast.mine()||within||!Client.filming()||Studio.rail()){
            if(still!=null)releaseStill();return;
        }
        boolean capture=stopped!=cast;
        if(capture){
            releaseStill();
            still=new Gl.Target(w,h,GL_RGBA16F,true);stillDepth=new Gl.Target(w,h,GL_DEPTH_COMPONENT32F,false);
            still.use();glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER,GL_DEPTH_ATTACHMENT,GL_TEXTURE_2D,stillDepth.tex,0);
            if(glCheckFramebufferStatus(GL_DRAW_FRAMEBUFFER)!=GL_FRAMEBUFFER_COMPLETE){releaseStill();A.use();return;}
            stopped=cast;
        }
        glBindFramebuffer(GL_READ_FRAMEBUFFER,capture?A.fbo:still.fbo);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER,capture?still.fbo:A.fbo);
        glBlitFramebuffer(0,0,w,h,0,0,w,h,GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT,GL_NEAREST);
        A.use();
    }
    private static void sentries(Body b,float soft){ double now=Client.now;
        Matrix4f base=new Matrix4f().translation(space.at(b.at)).rotateY((float)Math.toRadians(space.yaw-b.yaw));
        float age=(float)(now-b.launch);
        if(b.who!=null && b.flight>=0 && age<.30f){
            var target=b.who.level().getEntity(b.seek);
            if(target!=null)b.mark=target.getBoundingBox().getCenter();
        }
        for(int i=0;i<4;i++){
            int side=(i%2==0?1:-1), outer=i/2;
            float lift=ease(.02+.08*i,.55+.08*i,now-b.unfurled);
            float f=i==b.flight && age>=0 && age<.59f ? age/.30f : -1;
            if(lift<.01 || (b.first && f<0))continue;
            Vector3f home=base.transformPosition(new Vector3f(side*(.78f+.58f*outer)*lift,
                1.12f+.34f*outer+.36f*lift+.09f*(float)Math.sin(time*2.8+i*1.7),-.55f-.18f*outer));
            Vector3f aim=base.transformDirection(new Vector3f(side*(.16f+.24f*outer),-1,.11f)).normalize();
            Vector3f pos=new Vector3f(home);
            if(f>=0){
                float u=f<=1?ease(0,1.12,f)/ease(0,1.12,1):1-ease(1,1.97,f);
                Vector3f goal=space.at(b.mark), dir=new Vector3f(goal).sub(home);
                float arc=4*u*(1-u), radius=Math.min(1.75f,dir.length()*.28f);
                Vector3f bend=base.transformDirection(new Vector3f(side*radius*(f<=1?1:-.5f),radius,0));
                pos.lerp(goal,u).fma(arc,bend);
                dir.fma(4-8*u,bend);
                if(dir.lengthSquared()>.001f){
                    aim.lerp(dir.normalize(),ease(0,.25,f)*(1-ease(1.45,1.94,f)));
                    if(aim.lengthSquared()<.001f)aim.set(0,0,1);
                    aim.normalize(); pos.fma(-.68f*u,aim);
                }
                if(b.first && pos.distance(eye)<1.25f)continue;
            }
            flow(3,b.glow*lift*soft*(f>=0?1.3f:.72f),.1f).f("near",0)
                .m("model",new Matrix4f().translation(pos).rotate(new Quaternionf().rotationTo(new Vector3f(0,0,-1),aim)).scale(2.18f,2.18f,1.65f*lift));
            Gl.mesh("sky_edge",1);
        }
    }
    private static void pinions(Matrix4f placement,float age,float glow,float motion,float soft){
        float bloom=ease(0,.46,age),flare=ease(.05,.38,age)*(1-ease(.38,1.1,age));
        float spread=(.031f+.015f*flare-.006f*motion)*bloom*(.33f+.67f*glow);
        if(spread<.002f)return;
        var center=new Matrix4f(placement).translate(0,1.46f,-.36f-.08f*motion);
        float brightness=glow*soft;
        flow(4,brightness*(.34f+.36f*flare),0).m("model",new Matrix4f(center).translate(0,.35f,-.47f).rotateZ(age*.36f).scale(spread*.78f));
        Gl.mesh("vault",1);
        for(int side:new int[]{-1,1}){
            float beat=.11f*(float)Math.sin(age*3.1f)+.035f*flare-.14f*motion;
            var wing=new Matrix4f(center).scale(1f,.77f,1f).rotateY(side*(.32f+.46f*motion+.66f*(1-bloom))).rotateZ(side*beat).scale(spread);
            flow(4,brightness*(.65f+.32f*flare),0).m("model",wing);
            Gl.mesh("pinion_"+side,1);
        }
    }
    private static void chronocut(){
        for(var q:Client.ruptures){
            float u=(float)(Client.now-q.time());if(u<0||u>1.54f)continue;
            var start=space.at(q.from());var end=space.at(q.to());
            var dir=new Vector3f(end).sub(start);dir.y=0;
            if(dir.lengthSquared()<.1f)continue;
            dir.normalize();var side=new Vector3f(-dir.z,0,dir.x);
            float duration=Art.DASH_TICKS*.05f;
            float lead=Math.min(1,u/duration),detonate=ease(duration,duration+.09,u);
            float glow=ease(.0,.05,u)*(1-ease(.68,1.52,u));
            float crack=(float)Math.exp(-Math.abs(u-duration-.05)*11);
            var head=space.at(Art.dashAt(q.from(),q.to(),q.steps(),lead)).add(0,1.07f,0);
            for(int lane=-1;lane<=1;lane++){
                Vector3f left=null,right=null;
                for(int j=0;j<=48;j++){
                    float progress=lead*j/48f;
                    var point=space.at(Art.dashAt(q.from(),q.to(),q.steps(),progress)).add(0,1.07f,0);
                    float shape=(float)Math.sin(progress*Math.PI);
                    float x=lane*(.2f+shape*(2.8f+.65f*detonate));
                    point.fma(x,side).add(0,x*.17f,0);
                    float breadth=(lane==0?.25f+.46f*crack:.13f+.16f*crack)*(.27f+.73f*shape);
                    var a=new Vector3f(point).fma(-breadth,side).add(0,-breadth*.65f,0);
                    var b=new Vector3f(point).fma(breadth,side).add(0,breadth*.65f,0);
                    if(j>0)quad(left,right,a,b,(j-1)/48f,j/48f,-1,1,glow,glow,5);
                    left=a;right=b;
                    if(lane!=0 && j%2==1){
                        var r=new Random(q.seed()+j*9137L+lane*41L);
                        float amount=r.nextFloat();
                        var mote=new Vector3f(point).fma(-x*amount,side).add(0,-x*.17f*amount+r.nextFloat()*.9f-.3f+1.55f*detonate*r.nextFloat(),0);
                        ray(mote,new Vector3f(mote).fma(-.38f-r.nextFloat()*1.27f,dir).add(0,.23f*detonate,0),.014f+.037f*r.nextFloat(),glow*(.74f+crack),8);
                    }
                }
            }
            for(int sign:new int[]{1,-1}){
                Vector3f prevSpine=null,prevEdge=null;
                for(int n=0;n<=64;n++){
                    float f=lead*n/64f,swell=(float)Math.sin(f*Math.PI);
                    float breadth=sign*(.09f+swell*(2.85f+.68f*detonate));
                    var spine=space.at(Art.dashAt(q.from(),q.to(),q.steps(),f)).add(0,1.07f,0);
                    var edge=new Vector3f(spine).fma(breadth,side).add(0,breadth*.17f,0);
                    if(n>0)quad(prevSpine,prevEdge,spine,edge,(n-1)/64f,n/64f,0,1,glow,glow,9);
                    prevSpine=spine;prevEdge=edge;
                }
            }
            for(int sign:new int[]{1,-1}){
                Vector3f a=null,b=null;
                for(int j=0;j<=28;j++){
                    float f=j/28f,spread=sign*f*3.65f;
                    var c=new Vector3f(head).fma(spread,side).fma(-f*f*2.7f,dir).add(0,.17f*spread,0);
                    var x=new Vector3f(c).fma(-.6f*(1-f),dir).add(0,-.28f,0);
                    var y=new Vector3f(c).fma(.42f*(1-f),dir).add(0,.18f,0);
                    if(j>0)quad(a,b,x,y,(j-1)/28f,f,-1,1,glow,glow,4);
                    a=x;b=y;
                }
            }
            if(detonate>0)seal(head,detonate*3.8f,.13f,u*2,crack,8,.8f,.33f);
        }
        if(cast==null||t<9.58||t>12.55)return;
        float wait=ease(9.58,9.8,t)*(1-ease(11,11.12,t));
        float release=ease(11,11.06,t)*(1-ease(11.21,12.53,t));
        var rand=new Random(cast.seed);
        for(int j=0;j<94;j++){
            float x=rand.nextFloat()*72-36,z=rand.nextFloat()*74+1;
            float y=(float)Art.PLANE+rand.nextFloat()*7-3;
            float drift=Math.max(0,t-11);
            var point=new Vector3f(x*(1+drift*.54f),y+(y-1)*drift*2,z+drift*29);
            var d=new Vector3f(.12f,.18f,0).rotateZ(j*1.73f+drift*7);
            ray(point,new Vector3f(point).add(d).fma(release*.47f,new Vector3f(x,y,z)),.041f+.001f*z,.63f*wait+1.2f*release,8);
        }
        if(release>.001){
            seal(new Vector3f(0,.14f,0),2+122*ease(11,12.38,t),.72f,0,release,1,1,0);
            ray(new Vector3f(-165,(float)Art.PLANE,32),new Vector3f(165,(float)Art.PLANE,32),.58f,1.7f*release,5);
        }
    }

    private static void energies() {
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, energy); glViewport(0, 0, w, h); glEnable(GL_DEPTH_TEST); glDepthFunc(GL_GEQUAL); double now = Client.now; float soft = Client.gentle ? .5f : 1; glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
        glEnable(GL_BLEND);glDepthMask(false);
        if(cast!=null)heaven(t,soft);
        for(var q:Client.moves.values())arts(q,(float)(now-q.start()),true,soft);
        for (var g : Client.ghosts) { float u = (float) ((now - g.time()) / g.life()); if (u < 0 || u > 1) continue; use("blade").i("skinned", 1).i("shells", 0).m("model", space.place(g.at(), g.turn())).fv("bone", g.skin(), 16).fv("show", Body.SHOW_ALL, 1).f("ghost", (1 - u) * .8f); if (Client.fullArmor) Gl.mesh("knight_" + g.tier() + ".2", 1); Gl.mesh("sword_" + g.tier() + ".1", 1); }
        for (Body b : Client.bodies.values()) {
            if (b.who == null || !b.visible) continue; float d = space.at(b.at).distance(eye); if (d > 250) continue; var k = look(b); var m = space.place(b.base, b.turn); boolean lead = b == caster; var lag = new Vector3f(-b.vx, 0, -b.vz).mul(.035f); if (lag.length() > .4f) lag.normalize(.4f); space.dir(lag); int lay = d < 20 ? 12 : d < 60 ? 6 : 3; float near = b.first ? .9f : 0;
            if(!lead&&d<90&&b.aura){
                float age=(float)(now-b.unfurled),gain=b.glow*soft;
                var center=space.at(b.at);
                Matrix4f lastRing=null;for(int i=0;i<22;i++){
                    float angle=age*3-i*.238f;
                    float emerge=ease(0,1.35,age);
                    var at=ring(angle,3.7-2.58*emerge,emerge*(2.3-.085*i)-.45*(1-emerge)).add(center);
                    if(b.first&&at.distance(eye)<1.5f){lastRing=null;continue;}
                    var part=new Matrix4f().translation(at).rotateY(angle+1.57f);
                    float e=gain*(1-.48f*emerge),size=1-.5f*emerge;
                    if(i==0)relic("dragon",new Matrix4f(part).scale(.59f*size),e);
                    part.scale((.32f-.19f*ease(12,21,i))*size);
                    if(lastRing!=null&&e>.01f)link(lastRing,part,e);
                    if(i==21)relic("fin",new Matrix4f(part).scale(1.52f),e);
                    lastRing=part;
                }
            }
            if (k.shell > .02f && d < 90 && !b.first) { flow(0, k.shell * (lead ? .22f : .15f) * 12 / lay * soft, .1f).i("skinned", 1).i("shells", lay).m("model", m).fv("bone", b.skin, 16).fv("show", Body.SHOW_ALL, 1).f("grow", lead ? .32f : .16f).v("drift", lag.x, .10f * k.shell, lag.z).v("axis", 0, 1, 0); Gl.mesh(Client.fullArmor ? "knight_" + b.tier + ".2" : b.who.getSkin().model().name().equals("SLIM") ? "avatar_slim" : "avatar_wide", lay); }
            if (d < 90 && (k.shell > .02f || k.heat > .3f) && !(b.seated() && b.slide() < .3f)) { flow(0, (k.shell * .30f + k.heat * .4f) * 12 / lay * soft, .25f + k.heat * .5f).f("near", near).i("skinned", 1).i("shells", lay).m("model", m).fv("bone", b.skin, 16).fv("show", b.shown(), 1).f("grow", .055f + .03f * k.heat).v("drift", lag.x * .5f, .02f, lag.z * .5f).v("axis", 0, 0, 1); Gl.mesh("sword_" + b.tier + ".1", lay); }
            if (false) { flow(0, k.sheath * .22f * (.8f + .3f * (float) Math.sin(time * 13)) * soft, .6f).f("near", near).i("skinned", 1).i("shells", 7).m("model", m).fv("bone", b.skin, 16).fv("show", Body.SHOW_ALL, 1).f("grow", .035f).v("drift", 0, .02f, 0).v("axis", 0, 1, .3f); Gl.mesh("scabbard_" + b.tier + ".1", 7); }
            if(k.gain>.01f && b.glow>.02f && !lead){
                flow(2,b.glow*.68f*soft,0).f("near",near).m("model",new Matrix4f(m).mul(b.bones[Rig.SWORD]).translate(0,0,-Rig.HILT).scale(2.6f,2.6f,Math.max(2.8f,k.len*1.85f)));
                Gl.mesh("sky_edge",1);
            }
            if(k.gain>.01f && Client.casts.containsKey(b.id)){
                // Keep the tip fixed to the weapon axis. Only the aura facets turn toward the shot.
                Matrix4f frame=new Matrix4f(m).mul(b.bones[Rig.SWORD]).translate(0,0,-Rig.HILT);
                Vector3f view=new Matrix4f(frame).invert().transformPosition(new Vector3f(eye));
                float roll=(float)Math.atan2(-view.x,view.y)+.22f*(float)Math.sin(t*2.2);
                float width=b.first?Math.min(3.6f,k.len):k.len;
                float gain=k.gain*soft*(b.first?.58f:1f);
                glDepthMask(true);
                flow(3,gain,k.heat).f("near",near).f("len",k.len).f("pull",ease(6.4,7.7,t))
                    .m("model",frame.rotateZ(roll).scale(width,width,k.len));
                Gl.mesh("equinox",1);
                glDepthMask(false);
            } else if (k.gain > .01f) { float fat = (b.first ? 1.15f * (float) Math.pow(Math.min(k.len, 3.6), .9) : (1.15f + 1.7f * ease(1.5, 12, k.len)) * (float) Math.pow(k.len, .9)) * (1 - .30f * k.heat); var c = Client.casts.get(b.id); flow(2, k.gain * soft * (c == null ? .55f : b.first ? .45f : 1), k.heat).f("near", near).f("len", k.len).f("pull", c != null ? ease(6.4, 6.7, c.time) : 0).m("model", new Matrix4f(m).mul(b.bones[Rig.SWORD]).translate(0, 0, -Rig.HILT).scale(fat, fat, k.len)); Gl.mesh("sky_edge", 1); }
            if (d < 50 && (b.glow > .05f || b.tier == 3) && !b.first && !lead) { var o = space.at(b.at); use("mote").i("mode", 8).f("gain", .25f + b.glow).f("seed", b.id.hashCode() & 255).v("body", o).v("dir", new Vector3f(lag).mul(4)); Gl.emptyInstances((int) ((b.tier == 3 ? 14 : 0) + 46 * b.glow)); }
        }
        if (rib == null) rib = MemoryUtil.memAllocFloat(7 * 60000); rib.clear(); ribs = 0; trails(); int swept = ribs; chronocut();
        for(var q:Client.moves.values())arts(q,(float)(now-q.start()),false,1);
        var hero=Client.self();
        if(hero!=null&&hero.who!=null&&hero.visible){
            var tip=space.at(hero.bone(Rig.SWORD,0,0,-Rig.TIP));
            if(Client.drawing&&Client.me[19]>0){
                float z=Math.min(1,Client.me[19]/40f);
                for(int i=0;i<23;i++){
                    float r=1-((float)(now*1.8+i*.217)%1);
                    var end=ring(i*2.4,r*2,(float)Math.cos(i)*r).add(tip);
                    ray(end,tip,.025f,z,13);
                }
                seal(tip,.16f+z*.29f,.056f,time*5,z,3,.82f,.14f);
            }
            if(Client.me[18]==5){
                var o=space.at(hero.at);
                for(int j=0;j<5;j++){
                    var a=ring(j*1.257+time*1.3,.8,.42+.25*Math.sin(time*4+j)).add(o);
                    bolt(tip,a,.31f,.022f,.61f,j,0);
                }
            }
        }
        for(var q:Client.sparks){
            var hit=space.at(q.a());bolt(new Vector3f(hit).add(0,18,0),hit,1.6f,.15f,1-ease(.06,.46,now-q.start()),31,0);
        }
        for(var b:Client.bodies.values())if(b.aura&&now-b.unfurled<1.2){
            var at=space.at(b.at);bolt(new Vector3f(at).add(0,48,0),at,2.4f,.31f,1-ease(.3,1.15,now-b.unfurled),66,0);
        }
        martial(); if (ribs > 0) { glBindVertexArray(Gl.ribbonVao); glBindBuffer(GL_ARRAY_BUFFER, Gl.ribbonVbo); rib.flip(); glBufferData(GL_ARRAY_BUFFER, rib, GL_STREAM_DRAW); use("trail").f("gain", soft); glDrawArrays(GL_TRIANGLES, 0, ribs); ribSwept = swept; } else ribSwept = 0;
        for (var q : Client.hits) if (q.step() != 7) { var dd = space.dir(new Vector3f(q.dir())); use("mote").i("mode", 7).f("gain", 1).f("seed", q.seed()).f("age", (float) (now - q.time())).f("girth", q.steel()).v("centre", space.at(q.at())).v("dir", dd); Gl.emptyInstances(q.step() == 5 ? 64 : 34); }
        if(cast!=null&&t>15&&t<17.8f)motes(5,detail(1350),1-ease(15.7,17.8,t),t-4,null);
        glDepthMask(true); glDisable(GL_BLEND);
    }
    private static int ribSwept;
    private static void motes(int mode, int n, float gain, float age, float[] site) { var p = use("mote").i("mode", mode).f("gain", gain * (Client.gentle ? .6f : 1)).f("seed", cast.seed % 991).f("age", age).f("girth", 19 * (1 - .4f * ease(4, 5, t))).f("cutY", (float) Art.PLANE).f("open", Math.max(0, t - 11.04f)).v("centre", blade).v("sunCol", sunCol).v("skyCol", skyCol).f("drain", drain).f("dim", dim); if (site != null) p.fv("site", site, 4); Gl.emptyInstances(n); }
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
        for (var q : Client.waves) { float u = (float) (now - q.time()), g = q.skill()==0?1.75f:2.05f; if(q.skill()!=0)continue; if (u > .8f) continue; var c = space.at(wave(q)); p.i("mode", 1).f("age", u).f("gain", (q.skill()==0?1.35f:2.1f) * soft * ease(0, .05, u) * (1 - ease(.5, .8, u))).m("model", new Matrix4f().translation(c).rotateY((float) Math.toRadians(space.yaw - q.yaw())).rotateX((float) Math.toRadians(q.pitch())).rotateZ((float) Math.toRadians(-q.roll())).translate(0, 0, -g * .8f).scale(g, g * 1.6f, g)); Gl.mesh("crescent", 1); }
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
            shell(0,1,0,15,111,.036f,1.64f);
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
