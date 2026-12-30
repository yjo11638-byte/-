/*
 * Decompiled with CFR 0.152.
 */
package genesis;

import com.mojang.blaze3d.opengl.GlTexture;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.textures.GpuTexture;
import genesis.Figure;
import genesis.FusionEdges;
import genesis.Lineage;
import genesis.Mantle;
import genesis.Regalia;
import genesis.Relics;
import genesis.Rite;
import genesis.Vision;
import java.nio.FloatBuffer;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL33C;
import yj.aetherfall.MageNet;

public final class Astral {
    static final int LUX = 0xFFFFD6;
    static final int GOLD = 15970896;
    static final int AMBER = 12281633;
    static final int SEA = 6941439;
    static final int OPAL = 0xCDFCFF;
    static final int INDIGO = 6378457;
    static final int VIOLET = 13084415;
    static final int NIGHT = 791082;
    static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);
    static final Vec3 X = new Vec3(1.0, 0.0, 0.0);
    static final Vec3 Z = new Vec3(0.0, 0.0, 1.0);
    static final double TAU = Math.PI * 2;
    static int vao;
    static int vbo;
    static int geometry;
    static int resolve;
    static int fb;
    static int copyFb;
    static int outFb;
    static int ink;
    static int copy;
    static int width;
    static int height;
    static int fieldCount;
    static boolean fault;
    static boolean multisample;
    static boolean gilded;
    static boolean passGold;
    static int smoothFb;
    static int smoothColor;
    static int depths;
    static final float[] origins;
    static final float[] planes;
    static final float[] transform;
    static final long epoch;
    static long now;
    static double crossing;
    static int blades;
    static int strikes;
    static int complexity;
    static final Map<Integer, Trace> objects;
    static final float[] lenses;
    static final float[] shapes;
    static final float[] masses;
    static final float[] extras;
    static final float[] lows;
    static final float[] highs;
    static final float[] cores;
    static final float[] coreLows;
    static final float[] coreHighs;
    static int coreCount;
    static final float[] nearLow;
    static final float[] nearHigh;
    static double nearAt;
    static double nearShut;
    static double nearStep;
    static double nearStepped;
    static final float[] washes;
    static int hue;
    static int hueRim;
    static int dyed;
    static int dye;
    static double wash;
    static int passing;
    static int passWhole;
    static final int[] bound;
    static final double[] reach;
    static int massCount;
    static final FloatBuffer mesh;
    static Vec3 eye;
    static double shy;
    static Matrix4f clip;
    static float t;
    static float brightness;
    static float exposure;
    static final Vec3[] line;
    static final double[] wide;
    static final double[] veil;
    static int links;
    static final double REACH = 12.0;
    static final double FREE = -1.0E9;

    public static void receive(MageNet.Frame frame, int now) {
        for (Trace s : objects.values()) {
            if (s.g.kind() >= 10 && s.g.kind() != 32 && s.g.kind() != 35 && s.g.kind() != 31 || s.gone) continue;
            s.gone = true;
            s.tick = now;
            s.retired = System.nanoTime();
        }
        for (MageNet.Glyph g : frame.list()) {
            if (g.kind() == 27) {
                if (g.stage() <= 0) continue;
                objects.put(Integer.MIN_VALUE + g.id(), new Trace(g, now));
                continue;
            }
            Trace tr = objects.get(g.id());
            if (tr == null) {
                tr = new Trace(g, now);
                objects.put(g.id(), tr);
                if (g.kind() == 28) {
                    tr.mate = objects.get(g.id() + 1);
                }
            } else {
                tr.update(g, now);
            }
            if (g.kind() != 31) continue;
            Figure.hear(tr, g);
        }
        Astral.prune(now);
    }

    static void prune(int tick) {
        objects.values().removeIf(s -> tick - s.tick > (s.gone ? (s.one && s.g.kind() == 31 ? 10 : 6) : (s.g.kind() == 33 ? 26 : (s.g.kind() >= 10 && s.g.kind() != 31 && s.g.kind() != 32 && s.g.kind() != 35 ? 17 : 50))));
    }

    public static void clear() {
        objects.clear();
    }

    static int tex(int format) {
        int id = GL33C.glGenTextures();
        Vision.bind(0, id);
        GL33C.glTexImage2D((int)3553, (int)0, (int)format, (int)width, (int)height, (int)0, (int)6408, (int)5126, (long)0L);
        GL33C.glTexParameteri((int)3553, (int)10241, (int)9729);
        GL33C.glTexParameteri((int)3553, (int)10240, (int)9729);
        GL33C.glTexParameteri((int)3553, (int)10242, (int)33071);
        GL33C.glTexParameteri((int)3553, (int)10243, (int)33071);
        return id;
    }

    static void buffer(int target, int tex, int dep) {
        GL33C.glBindFramebuffer((int)36009, (int)target);
        GL33C.glFramebufferTexture2D((int)36009, (int)36064, (int)3553, (int)tex, (int)0);
        GL33C.glFramebufferTexture2D((int)36009, (int)36096, (int)3553, (int)dep, (int)0);
    }

    static void prepare(int w, int h) throws Exception {
        if (vao == 0) {
            geometry = Vision.compile("lattice.vert", "lattice.frag");
            resolve = Vision.compile("quad.vert", "refraction.frag");
            Relics.load();
            fb = GL33C.glGenFramebuffers();
            copyFb = GL33C.glGenFramebuffers();
            outFb = GL33C.glGenFramebuffers();
            smoothFb = GL33C.glGenFramebuffers();
            smoothColor = GL33C.glGenRenderbuffers();
            depths = GL33C.glGenRenderbuffers();
            vao = GL33C.glGenVertexArrays();
            vbo = GL33C.glGenBuffers();
            GL33C.glBindVertexArray((int)vao);
            GL33C.glBindBuffer((int)34962, (int)vbo);
            GL33C.glEnableVertexAttribArray((int)0);
            GL33C.glEnableVertexAttribArray((int)1);
            GL33C.glVertexAttribPointer((int)0, (int)3, (int)5126, (boolean)false, (int)28, (long)0L);
            GL33C.glVertexAttribPointer((int)1, (int)4, (int)5126, (boolean)false, (int)28, (long)12L);
            System.out.println("[Astral] loaded lattice + refraction");
        }
        if (width != w || height != h) {
            width = w;
            height = h;
            GL33C.glDeleteTextures((int)ink);
            GL33C.glDeleteTextures((int)copy);
            ink = Astral.tex(34842);
            GL33C.glTexParameteri((int)3553, (int)10241, (int)9987);
            GL33C.glTexParameteri((int)3553, (int)33085, (int)Math.min(5, 31 - Integer.numberOfLeadingZeros(Math.max(w, h))));
            GL33C.glGenerateMipmap((int)3553);
            copy = Astral.tex(32856);
            GL33C.glTexParameteri((int)3553, (int)10241, (int)9987);
            GL33C.glTexParameteri((int)3553, (int)33085, (int)4);
            GL33C.glGenerateMipmap((int)3553);
            multisample = Rite.smooth && (long)w * (long)h <= 4200000L && GL33C.glGetInteger((int)36183) >= 4;
            int old = GL33C.glGetInteger((int)36007);
            if (multisample) {
                GL33C.glBindRenderbuffer((int)36161, (int)smoothColor);
                GL33C.glRenderbufferStorageMultisample((int)36161, (int)4, (int)34842, (int)w, (int)h);
                GL33C.glBindFramebuffer((int)36009, (int)smoothFb);
                GL33C.glFramebufferRenderbuffer((int)36009, (int)36064, (int)36161, (int)smoothColor);
                GL33C.glBindRenderbuffer((int)36161, (int)depths);
                GL33C.glRenderbufferStorageMultisample((int)36161, (int)4, (int)36012, (int)w, (int)h);
                GL33C.glFramebufferRenderbuffer((int)36009, (int)36096, (int)36161, (int)depths);
                boolean bl = multisample = GL33C.glCheckFramebufferStatus((int)36009) == 36053;
            }
            if (!multisample) {
                GL33C.glBindRenderbuffer((int)36161, (int)depths);
                GL33C.glRenderbufferStorage((int)36161, (int)36012, (int)w, (int)h);
            }
            GL33C.glBindRenderbuffer((int)36161, (int)old);
            System.out.println("[Astral] " + w + "x" + h + " MSAA4=" + multisample);
        }
    }

    public static void draw(GameRenderer renderer, Matrix4f projection, int tick, boolean gentle) {
        GlTexture color;
        GpuTexture gpuTexture;
        RenderTarget target;
        block30: {
            block29: {
                if (fault) {
                    return;
                }
                if (!objects.isEmpty()) {
                    Astral.prune(tick);
                }
                if (objects.isEmpty() && vao != 0) {
                    return;
                }
                target = renderer.mainRenderTarget();
                gpuTexture = target.getColorTexture();
                if (!(gpuTexture instanceof GlTexture)) break block29;
                color = (GlTexture)gpuTexture;
                gpuTexture = target.getDepthTexture();
                if (gpuTexture instanceof GlTexture) break block30;
            }
            return;
        }
        GlTexture depth = (GlTexture)gpuTexture;
        CameraRenderState cam = renderer.gameRenderState().levelRenderState.cameraRenderState;
        eye = cam.pos;
        clip = new Matrix4f((Matrix4fc)projection).mul((Matrix4fc)cam.viewRotationMatrix);
        now = System.nanoTime();
        t = (float)(now - epoch) / 1.0E9f;
        brightness = (gentle |= Rite.soft) ? 0.64f : 1.0f;
        mesh.clear();
        fieldCount = 0;
        massCount = 0;
        coreCount = 0;
        Relics.clear();
        try (Vision.State save = new Vision.State();){
            Astral.prepare(target.width, target.height);
            boolean preheat = objects.isEmpty();
            if (preheat) {
                Astral.tri(eye.add(Z), eye.add(X), eye.add(UP), 0xFFFFD6, 0.0, 0.0);
                Relics.put("link", eye.add(Z.scale(9.0)), X, UP, Z, 1.0, 0xFFFFD6, 1.0, false);
            }
            crossing = 0.0;
            passing = 0;
            passGold = false;
            blades = 0;
            strikes = 0;
            Mantle.bursts = 0;
            Mantle.seals = 0;
            for (Trace s : objects.values()) {
                if (s.g.kind() != 3 || s.gone) continue;
                ++blades;
            }
            complexity = objects.size();
            for (Trace s : objects.values()) {
                if (s.g.kind() < 2 || s.g.kind() > 6 || s.g.kind() == 3) continue;
                Astral.render(s);
            }
            for (Trace s : objects.values()) {
                if (s.g.kind() != 31) continue;
                Astral.render(s);
            }
            for (Trace s : objects.values()) {
                if (s.g.kind() < 10 || s.g.kind() == 31) continue;
                Astral.render(s);
            }
            for (Trace s : objects.values()) {
                if (s.g.kind() != 1 && s.g.kind() != 3) continue;
                Astral.render(s);
            }
            if (mesh.position() == 0 && fieldCount == 0 && crossing == 0.0 && Relics.none()) {
                return;
            }
            GL33C.glViewport((int)0, (int)0, (int)width, (int)height);
            Astral.buffer(outFb, color.glId(), 0);
            Astral.buffer(copyFb, copy, 0);
            GL33C.glBindFramebuffer((int)36008, (int)outFb);
            GL33C.glBlitFramebuffer((int)0, (int)0, (int)width, (int)height, (int)0, (int)0, (int)width, (int)height, (int)16384, (int)9728);
            Astral.buffer(fb, ink, 0);
            if (multisample) {
                GL33C.glBindFramebuffer((int)36009, (int)smoothFb);
                GL33C.glEnable((int)32925);
            } else {
                GL33C.glFramebufferRenderbuffer((int)36009, (int)36096, (int)36161, (int)depths);
            }
            if (preheat) {
                GL33C.glViewport((int)0, (int)0, (int)4, (int)4);
            }
            Vision.bind(2, depth.glId());
            GL33C.glClearBufferfv((int)6144, (int)0, (float[])new float[]{0.0f, 0.0f, 0.0f, 0.0f});
            Vision.bind(3, Vision.ink);
            Matrix4f inverse = new Matrix4f((Matrix4fc)clip).invert();
            int src = GL33C.glGetInteger((int)32969);
            int dst = GL33C.glGetInteger((int)32968);
            int sa = GL33C.glGetInteger((int)32971);
            int da = GL33C.glGetInteger((int)32970);
            GL33C.glDepthMask((boolean)false);
            GL33C.glEnable((int)3042);
            GL33C.glBlendFunc((int)1, (int)771);
            Relics.draw(Relics.behind, clip, inverse, cam.viewRotationMatrix, width, height, t, brightness);
            GL33C.glBindVertexArray((int)vao);
            GL33C.glBindBuffer((int)34962, (int)vbo);
            mesh.flip();
            GL33C.glBufferData((int)34962, (FloatBuffer)mesh, (int)35040);
            GL33C.glUseProgram((int)geometry);
            GL33C.glUniform1i((int)GL33C.glGetUniformLocation((int)geometry, (CharSequence)"depthMap"), (int)2);
            GL33C.glUniform1i((int)GL33C.glGetUniformLocation((int)geometry, (CharSequence)"ink"), (int)3);
            GL33C.glUniform1i((int)GL33C.glGetUniformLocation((int)geometry, (CharSequence)"masses"), (int)massCount);
            GL33C.glUniform4fv((int)GL33C.glGetUniformLocation((int)geometry, (CharSequence)"mass"), (float[])masses);
            GL33C.glUniform4fv((int)GL33C.glGetUniformLocation((int)geometry, (CharSequence)"low"), (float[])lows);
            GL33C.glUniform4fv((int)GL33C.glGetUniformLocation((int)geometry, (CharSequence)"high"), (float[])highs);
            GL33C.glUniform1i((int)GL33C.glGetUniformLocation((int)geometry, (CharSequence)"cores"), (int)coreCount);
            GL33C.glUniform4fv((int)GL33C.glGetUniformLocation((int)geometry, (CharSequence)"core"), (float[])cores);
            GL33C.glUniform4fv((int)GL33C.glGetUniformLocation((int)geometry, (CharSequence)"coreLow"), (float[])coreLows);
            GL33C.glUniform4fv((int)GL33C.glGetUniformLocation((int)geometry, (CharSequence)"coreHigh"), (float[])coreHighs);
            GL33C.glUniform4fv((int)GL33C.glGetUniformLocation((int)geometry, (CharSequence)"nearLow"), (float[])nearLow);
            GL33C.glUniform4fv((int)GL33C.glGetUniformLocation((int)geometry, (CharSequence)"nearHigh"), (float[])nearHigh);
            GL33C.glUniform2f((int)GL33C.glGetUniformLocation((int)geometry, (CharSequence)"extent"), (float)width, (float)height);
            GL33C.glUniform1f((int)GL33C.glGetUniformLocation((int)geometry, (CharSequence)"t"), (float)t);
            GL33C.glUniformMatrix4fv((int)GL33C.glGetUniformLocation((int)geometry, (CharSequence)"vp"), (boolean)false, (float[])clip.get(transform));
            GL33C.glUniformMatrix4fv((int)GL33C.glGetUniformLocation((int)geometry, (CharSequence)"viewRay"), (boolean)false, (float[])inverse.get(transform));
            GL33C.glDrawArrays((int)4, (int)0, (int)(mesh.remaining() / 7));
            Relics.draw(Relics.before, clip, inverse, cam.viewRotationMatrix, width, height, t, brightness);
            GL33C.glDisable((int)3042);
            GL33C.glBlendFuncSeparate((int)src, (int)dst, (int)sa, (int)da);
            if (multisample) {
                GL33C.glDisable((int)32925);
                GL33C.glBindFramebuffer((int)36008, (int)smoothFb);
                GL33C.glBindFramebuffer((int)36009, (int)fb);
                GL33C.glBlitFramebuffer((int)0, (int)0, (int)width, (int)height, (int)0, (int)0, (int)width, (int)height, (int)16384, (int)9728);
            }
            if (preheat) {
                GL33C.glBindFramebuffer((int)36009, (int)copyFb);
                Vision.bind(0, color.glId());
            } else {
                GL33C.glBindFramebuffer((int)36009, (int)outFb);
                Vision.bind(0, copy);
                if (massCount > 0) {
                    GL33C.glGenerateMipmap((int)3553);
                }
            }
            Vision.bind(1, ink);
            GL33C.glGenerateMipmap((int)3553);
            Vision.bind(2, depth.glId());
            GL33C.glUseProgram((int)resolve);
            GL33C.glUniform1i((int)GL33C.glGetUniformLocation((int)resolve, (CharSequence)"scene"), (int)0);
            GL33C.glUniform1i((int)GL33C.glGetUniformLocation((int)resolve, (CharSequence)"fx"), (int)1);
            GL33C.glUniform1i((int)GL33C.glGetUniformLocation((int)resolve, (CharSequence)"zmap"), (int)2);
            GL33C.glUniform1i((int)GL33C.glGetUniformLocation((int)resolve, (CharSequence)"count"), (int)fieldCount);
            GL33C.glUniform4fv((int)GL33C.glGetUniformLocation((int)resolve, (CharSequence)"centers"), (float[])lenses);
            GL33C.glUniform4fv((int)GL33C.glGetUniformLocation((int)resolve, (CharSequence)"kinds"), (float[])shapes);
            GL33C.glUniform4fv((int)GL33C.glGetUniformLocation((int)resolve, (CharSequence)"origin"), (float[])origins);
            GL33C.glUniform4fv((int)GL33C.glGetUniformLocation((int)resolve, (CharSequence)"axis"), (float[])planes);
            GL33C.glUniform4fv((int)GL33C.glGetUniformLocation((int)resolve, (CharSequence)"extra"), (float[])extras);
            GL33C.glUniform4fv((int)GL33C.glGetUniformLocation((int)resolve, (CharSequence)"low"), (float[])lows);
            GL33C.glUniform4fv((int)GL33C.glGetUniformLocation((int)resolve, (CharSequence)"high"), (float[])highs);
            GL33C.glUniform1i((int)GL33C.glGetUniformLocation((int)resolve, (CharSequence)"ink"), (int)3);
            GL33C.glUniformMatrix4fv((int)GL33C.glGetUniformLocation((int)resolve, (CharSequence)"viewRay"), (boolean)false, (float[])inverse.get(transform));
            GL33C.glUniformMatrix4fv((int)GL33C.glGetUniformLocation((int)resolve, (CharSequence)"vp"), (boolean)false, (float[])clip.get(transform));
            GL33C.glUniform4fv((int)GL33C.glGetUniformLocation((int)resolve, (CharSequence)"wash"), (float[])washes);
            GL33C.glUniform1i((int)GL33C.glGetUniformLocation((int)resolve, (CharSequence)"passing"), (int)passing);
            int own = passGold ? 16758077 : (Figure.one(passWhole) ? Figure.tone((int)Astral.passWhole).main : Lineage.HUE[passing]);
            GL33C.glUniform3f((int)GL33C.glGetUniformLocation((int)resolve, (CharSequence)"passHue"), (float)((float)(own >> 16 & 0xFF) / 255.0f), (float)((float)(own >> 8 & 0xFF) / 255.0f), (float)((float)(own & 0xFF) / 255.0f));
            GL33C.glUniform1f((int)GL33C.glGetUniformLocation((int)resolve, (CharSequence)"dash"), (float)((float)crossing));
            GL33C.glUniform1f((int)GL33C.glGetUniformLocation((int)resolve, (CharSequence)"t"), (float)t);
            GL33C.glUniform1f((int)GL33C.glGetUniformLocation((int)resolve, (CharSequence)"gentle"), (float)(gentle ? 0.22f : 1.0f));
            GL33C.glDrawArrays((int)4, (int)0, (int)3);
            Astral.buffer(outFb, 0, 0);
        }
        catch (Throwable e) {
            fault = true;
            e.printStackTrace();
        }
    }

    static void lens(Vec3 p, double radius, int kind, double strength, double aspect, double tilt, Vec3 dir, double age) {
        if (fieldCount >= 12) {
            return;
        }
        Vec3 q = p.subtract(eye);
        Vector4f u = clip.transform(new Vector4f((float)q.x, (float)q.y, (float)q.z, 1.0f));
        if (radius < 0.008 || strength < 0.003 || (double)u.w < 0.22 || (double)Math.abs(u.x) > (double)u.w + radius * 2.0 || (double)Math.abs(u.y) > (double)u.w + radius * 2.0) {
            return;
        }
        int n = fieldCount++ * 4;
        Astral.origins[n] = (float)q.x;
        Astral.origins[n + 1] = (float)q.y;
        Astral.origins[n + 2] = (float)q.z;
        Astral.origins[n + 3] = (float)radius;
        Astral.planes[n] = (float)dir.x;
        Astral.planes[n + 1] = (float)dir.y;
        Astral.planes[n + 2] = (float)dir.z;
        Astral.planes[n + 3] = (float)age;
        Astral.lenses[n] = u.x / u.w * 0.5f + 0.5f;
        Astral.lenses[n + 1] = u.y / u.w * 0.5f + 0.5f;
        Astral.lenses[n + 2] = (float)(radius * Astral.heightFov() / (double)u.w);
        Astral.lenses[n + 3] = u.z / u.w;
        Astral.shapes[n] = kind;
        Astral.shapes[n + 1] = (float)strength;
        Astral.shapes[n + 2] = (float)aspect;
        Astral.shapes[n + 3] = (float)tilt;
        Astral.extras[n + 3] = 0.0f;
        Astral.extras[n + 2] = 0.0f;
        Astral.extras[n + 1] = 0.0f;
        Astral.extras[n] = 0.0f;
        Astral.washes[n] = (float)(hue >> 16 & 0xFF) / 255.0f;
        Astral.washes[n + 1] = (float)(hue >> 8 & 0xFF) / 255.0f;
        Astral.washes[n + 2] = (float)(hue & 0xFF) / 255.0f;
        Astral.washes[n + 3] = gilded ? -1.0f - (float)wash : (float)wash;
    }

    static void wash(int skill, double share) {
        hue = Lineage.HUE[skill];
        hueRim = Lineage.RIM[skill];
        wash = skill == 0 ? 0.0 : share;
        dyed = -1;
    }

    static int dye(int color) {
        if (color == dyed) {
            return dye;
        }
        dyed = color;
        double light = (0.3 * (double)(color >> 16 & 0xFF) + 0.55 * (double)(color >> 8 & 0xFF) + 0.15 * (double)(color & 0xFF)) / 255.0;
        int full = light < 0.72 ? Astral.mix(0, hue, light / 0.72) : Astral.mix(hue, hueRim, (light - 0.72) / 0.28);
        dye = Astral.mix(color, full, wash);
        return dye;
    }

    static double heightFov() {
        return 0.5 * Math.sqrt(clip.m01() * clip.m01() + clip.m11() * clip.m11() + clip.m21() * clip.m21());
    }

    static Vec3 unit(Vec3 v, Vec3 fallback) {
        return v.lengthSqr() > 1.0E-5 ? v.normalize() : fallback;
    }

    static Vec3 polar(Vec3 x, Vec3 y, double a, double r) {
        return x.scale(Math.cos(a) * r).add(y.scale(Math.sin(a) * r));
    }

    static double clamp1(double v) {
        return Math.min(1.0, Math.max(0.0, v));
    }

    static void vertex(Vec3 p, int color, double alpha, double gain) {
        double z;
        double y;
        double x;
        double d;
        if (mesh.remaining() < 7) {
            return;
        }
        if (wash > 0.0) {
            color = Astral.dye(color);
        }
        if (gilded) {
            color = Mantle.gild(color);
        }
        if ((d = (x = p.x - Astral.eye.x) * x + (y = p.y - Astral.eye.y) * y + (z = p.z - Astral.eye.z) * z) < shy * shy) {
            alpha *= Astral.ease((Math.sqrt(d) - 0.3) / (shy - 0.3));
        }
        float g = (float)(gain * (double)brightness * (double)exposure / 255.0);
        mesh.put((float)x).put((float)y).put((float)z);
        mesh.put((float)(color >> 16 & 0xFF) * g).put((float)(color >> 8 & 0xFF) * g).put((float)(color & 0xFF) * g).put((float)alpha);
    }

    static void tri(Vec3 a, Vec3 b, Vec3 c, int color, double opacity, double light) {
        if (mesh.remaining() < 21) {
            return;
        }
        Astral.vertex(a, color, opacity, light);
        Astral.vertex(b, color, opacity, light);
        Astral.vertex(c, color, opacity, light);
    }

    static void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color, double alpha, double gain) {
        Astral.tri(a, b, c, color, alpha, gain);
        Astral.tri(c, d, a, color, alpha, gain);
    }

    static void taper(Vec3 a, Vec3 b, double r, double end, int color, double alpha, double gain) {
        Vec3 side = Astral.unit(b.subtract(a).cross(eye.subtract(a)), UP);
        Astral.quad(a.add(side.scale(r)), b.add(side.scale(end)), b.subtract(side.scale(end)), a.subtract(side.scale(r)), color, alpha, gain);
    }

    static void ray(Vec3 a, Vec3 b, double r, int c, double alpha) {
        Astral.taper(a, b, r, r, c, alpha, 1.65);
    }

    static void link(Vec3 p, double half, double alpha) {
        if (links == line.length || links > 0 && p.distanceToSqr(line[links - 1]) < 1.0E-9) {
            return;
        }
        Astral.line[Astral.links] = p;
        Astral.wide[Astral.links] = half;
        Astral.veil[Astral.links++] = alpha;
    }

    static void patch(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color, double fa, double fb, double fc, double fd, double gain) {
        Astral.vertex(a, color, fa, gain);
        Astral.vertex(b, color, fb, gain);
        Astral.vertex(c, color, fc, gain);
        Astral.vertex(c, color, fc, gain);
        Astral.vertex(d, color, fd, gain);
        Astral.vertex(a, color, fa, gain);
    }

    static void weave(int color, double gain, int halo, double spread, double glow) {
        int n = links;
        links = 0;
        if (n < 2 || mesh.remaining() < 126 * n) {
            return;
        }
        boolean loop = n > 3 && line[0].distanceToSqr(line[n - 1]) < 1.0E-6;
        Vec3 last = null;
        Vec3 before = null;
        for (int i = 0; i < n; ++i) {
            Vec3 from;
            Vec3 p = line[i];
            Vec3 vec3 = i > 0 ? line[i - 1] : (from = loop ? line[n - 2] : p);
            Vec3 to = i < n - 1 ? line[i + 1] : (loop ? line[1] : p);
            Vec3 side = Astral.unit(to.subtract(from).cross(eye.subtract(p)), last == null ? UP : last);
            if (last != null && side.dot(last) < 0.0) {
                side = side.scale(-1.0);
            }
            if (i > 0) {
                Vec3 q = line[i - 1];
                double w = wide[i];
                double v = wide[i - 1];
                double a = veil[i];
                double b = veil[i - 1];
                Vec3 pl = p.add(side.scale(w));
                Vec3 pr = p.subtract(side.scale(w));
                Vec3 ql = q.add(before.scale(v));
                Vec3 qr = q.subtract(before.scale(v));
                Astral.patch(pl, ql, qr, pr, color, a, b, b, a, gain);
                if (glow > 0.0) {
                    double e = spread * Math.min(1.0, w * 60.0);
                    double f = spread * Math.min(1.0, v * 60.0);
                    Astral.patch(pl, ql, ql.add(before.scale(f)), pl.add(side.scale(e)), halo, a *= glow, b *= glow, 0.0, 0.0, gain);
                    Astral.patch(pr, qr, qr.subtract(before.scale(f)), pr.subtract(side.scale(e)), halo, a, b, 0.0, 0.0, gain);
                }
            }
            last = before = side;
        }
    }

    static void weave(int color, double gain) {
        Astral.weave(color, gain, color, 0.0, 0.0);
    }

    static void arc(Vec3 p, Vec3 x, Vec3 y, double r, double from, double span, double width, int c, double alpha, int steps) {
        steps = Math.min(steps, line.length - 1);
        for (int j = 0; j <= steps; ++j) {
            Astral.link(p.add(Astral.polar(x, y, from + (double)j * span / (double)steps, r)), width, alpha);
        }
        Astral.weave(c, 1.65);
    }

    static void ring(Vec3 p, Vec3 x, Vec3 y, double radius, double thickness, int c, double alpha) {
        Astral.arc(p, x, y, radius, 0.0, Math.PI * 2, thickness, c, alpha, radius > 2.0 ? 80 : 48);
    }

    static double ease(double x) {
        x = Astral.clamp1(x);
        return x * x * (3.0 - 2.0 * x);
    }

    static double hash(double k) {
        double s = Math.sin(k * 91.371 + 3.5) * 41452.58;
        return s - Math.floor(s);
    }

    static Vec3 right(Vec3 p) {
        return Astral.unit(eye.subtract(p).cross(UP), X);
    }

    static Vec3 rise(Vec3 p, Vec3 x) {
        return Astral.unit(x.cross(eye.subtract(p)), UP);
    }

    static void ribbon(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int front, int back, double f, double g, double l) {
        if (mesh.remaining() < 42) {
            return;
        }
        Astral.vertex(a, front, f, l);
        Astral.vertex(b, front, f, l);
        Astral.vertex(c, back, g, 1.0);
        Astral.vertex(c, back, g, 1.0);
        Astral.vertex(d, back, g, 1.0);
        Astral.vertex(a, front, f, l);
    }

    static void sheet(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int front, int back, double f, double g, double l, double[] cuts) {
        if (mesh.remaining() < 42 * cuts.length) {
            return;
        }
        for (int k = 1; k < cuts.length; ++k) {
            double u = cuts[k - 1];
            double v = cuts[k];
            int near = Astral.mix(front, back, u);
            int away = Astral.mix(front, back, v);
            double o = f + (g - f) * u;
            double q = f + (g - f) * v;
            double m = l + (1.0 - l) * u;
            double n = l + (1.0 - l) * v;
            Vec3 a1 = a.lerp(d, u);
            Vec3 b1 = b.lerp(c, u);
            Vec3 a2 = a.lerp(d, v);
            Vec3 b2 = b.lerp(c, v);
            Astral.vertex(a1, near, o, m);
            Astral.vertex(b1, near, o, m);
            Astral.vertex(b2, away, q, n);
            Astral.vertex(b2, away, q, n);
            Astral.vertex(a2, away, q, n);
            Astral.vertex(a1, near, o, m);
        }
    }

    static double[] crowd(Vec3 a, Vec3 b, Vec3 mass, double least, int parts) {
        double at = 0.5;
        double grain = 1000.0;
        if (mass != null) {
            Vec3 from = Astral.beside(a, mass);
            Vec3 way = Astral.beside(b, mass).subtract(from);
            double width = Math.max(0.001, way.length());
            at = Astral.clamp1(-from.dot(way) / (width * width));
            grain = Math.max(least, from.add(way.scale(at)).length() / width);
        }
        double[] cuts = new double[parts + 1];
        double lo = Astral.wane(-at / grain);
        double hi = Astral.wane((1.0 - at) / grain);
        for (int k = 1; k < parts; ++k) {
            cuts[k] = at + grain * Math.sinh(lo + (hi - lo) * (double)k / (double)parts);
        }
        cuts[parts] = 1.0;
        return cuts;
    }

    static double wane(double v) {
        return Math.signum(v) * Math.log(Math.abs(v) + Math.sqrt(v * v + 1.0));
    }

    static Vec3 beside(Vec3 p, Vec3 mass) {
        Vec3 q = p.subtract(eye);
        Vec3 c = mass.subtract(eye);
        return q.scale(c.lengthSqr() / Math.max(0.001, q.dot(c))).subtract(c);
    }

    static int mix(int a, int b, double u) {
        int c = 0;
        for (int k = 0; k < 24; k += 8) {
            int from = a >> k & 0xFF;
            int to = b >> k & 0xFF;
            c |= (int)Math.round((double)from + (double)(to - from) * u) << k;
        }
        return c;
    }

    static void kite(Vec3 p, Vec3 u, Vec3 v, int enamel, int rim, double a) {
        Vec3 left = p.subtract(v);
        Vec3 right = p.add(v);
        Vec3 top = p.add(u);
        Vec3 foot = p.subtract(u);
        Astral.tri(top, left, foot, enamel, a, 0.83);
        Astral.tri(top, right, foot, rim, a, 1.44);
        Astral.taper(left, top, v.length() * 0.1, 0.001, 0xFFFFD6, 0.96 * a, 1.8);
        Astral.taper(right, foot, v.length() * 0.11, 0.001, rim, 0.96 * a, 1.8);
    }

    static void star(Vec3 p, double r, int c, double a) {
        Vec3 x = Astral.right(p);
        Vec3 y = Astral.rise(p, x);
        for (int i = 0; i < 4; ++i) {
            double u = (double)i * Math.PI * 0.5;
            Astral.taper(p, p.add(Astral.polar(x, y, u, r * (i % 2 == 0 ? 1.5 : 0.88))), r * 0.056, 5.0E-4, c, a * 0.76, 2.3);
            Astral.taper(p, p.add(Astral.polar(x, y, u, r * 0.49)), r * 0.113, 0.001, 0xFFFFD6, a, 2.2);
        }
    }

    static void inlay(Vec3 p, Vec3 x, Vec3 y, double r, double w, int n, double ang, double a, int color) {
        for (int j = 0; j < n; ++j) {
            double u = ang + (double)j * (Math.PI * 2) / (double)n;
            Vec3 at = Astral.polar(x, y, u, r);
            Vec3 v = Astral.polar(x, y, u + 1.5707963267948966, w * 0.38);
            Astral.kite(p.add(at), at.scale(w / r), v, 12281633, color, a);
        }
    }

    static void trail(Trace s, Vec3 p, double a, double scale, int color, boolean cut) {
        if (s.samples == 0 || a < 0.015) {
            return;
        }
        int count = Math.min(s.samples, complexity > 170 ? 3 : (cut ? 4 : 6));
        double reach = Math.min(cut ? 6.0 : 4.85, p.distanceTo(s.trail[count - 1]) + 0.002);
        double len = 0.0;
        Astral.link(p, scale * 0.128, a * 0.72);
        Vec3 prev = p;
        for (int i = 0; i < count; ++i) {
            Vec3 end = s.trail[i];
            double dist = end.distanceTo(prev);
            if (dist < 0.01) continue;
            double f = Astral.clamp1(1.0 - (len += dist) / reach);
            Astral.link(end, scale * f * 0.128, a * f * 0.72);
            prev = end;
            if (f < 0.01) break;
        }
        Astral.weave(0xFFFFD6, 1.62, color, scale, 0.55);
    }

    static void sword(Trace s, Vec3 p, Vec3 dir, double a, int gen, boolean held, double distance, double age, double off) {
        int k;
        boolean plain;
        int tint = gen == 0 ? 16760385 : (gen == 1 ? 16760919 : (gen == 2 ? 7458815 : 10333183));
        boolean bl = plain = s.one || Lineage.pure(s.chain);
        if (s.one) {
            tint = Figure.tone((int)s.g.whole()).hue[Math.min(15, 4 + 4 * gen)];
        } else if (!plain) {
            tint = Lineage.HUE[Lineage.parent(s.chain)];
        }
        double l = (gen == 0 ? 1.17 : (gen == 1 ? 0.85 : (gen == 2 ? 0.7 : 0.59))) * Math.min(1.0, distance * 0.59);
        if (held && gen > 0) {
            l *= 0.96 + 0.1 * Astral.hash(s.g.id() + 1);
        }
        double unveil = held ? 0.21 + 0.79 * Astral.ease((age - 0.21 * Astral.hash(s.g.id())) / 3.6) : 1.0;
        Vec3 n = Astral.unit(eye.subtract(p), X);
        Vec3 x = Astral.unit(dir.cross(n), Astral.right(p));
        if (!held) {
            if (plain) {
                Astral.trail(s, p, a, l * (gen == 0 ? 0.105 : 0.076), tint, false);
            } else {
                Lineage.wake(s.chain, s.trail, s.samples, p, dir, l, a, blades < 40 && distance < 34.0);
            }
        }
        if (off > 0.0) {
            return;
        }
        Vec3 z = Astral.unit(dir.cross(x), UP);
        x = Astral.polar(x, z, 0.2 + 0.43 * Math.sin((double)s.g.id() * 2.412 + (held ? 0.0 : (double)t * 1.4)), 1.0);
        z = Astral.unit(dir.cross(x), UP);
        double h = l * unveil;
        if (held) {
            p = p.subtract(dir.scale(l * (1.0 - unveil) * 0.38));
        }
        Vec3 tip = p.add(dir.scale(0.92 * h));
        Vec3 heel = p.subtract(dir.scale(0.4 * h));
        Vec3 pom = p.subtract(dir.scale(0.85 * h));
        Vec3 mid = p.subtract(dir.scale(0.14 * h));
        if (distance > 47.0 || complexity > 180 || mesh.remaining() < 3300) {
            Astral.taper(heel, tip, 0.082 * l, 0.002, tint, a, 1.85);
            Astral.taper(pom, heel, 0.026 * l, 0.032 * l, 15970896, a, 1.35);
            Astral.ray(heel.add(x.scale(0.21 * l)), heel.subtract(x.scale(0.21 * l)), 0.02 * l, 15970896, a);
            return;
        }
        Vec3 ridge = mid.add(z.scale(0.061 * l));
        Vec3 base = heel.add(z.scale(0.045 * l));
        double e = 0.22 + 0.78 * Astral.ease((distance - 0.8) / 7.0);
        boolean fine = distance < 15.0 && blades < 90;
        Astral.bar(pom, heel, 0.031 * l, 0.045 * l, 2767462, 263695, a, 1.1);
        for (k = -1; k <= 1; k += 2) {
            Vec3 out = x.scale((double)k);
            Vec3 wing = x.scale((double)k * l);
            Vec3 shoulder = mid.add(wing.scale(0.113));
            Vec3 root = heel.add(wing.scale(0.07));
            int low = k == 1 ? 2505312 : 329231;
            int high = k == 1 ? 8823498 : 1713479;
            Astral.facet(shoulder, tip, ridge, low, k == 1 ? 14281983 : 5075108, high, a, 1.0);
            Astral.facet(shoulder, root, base, low, k == 1 ? 5992338 : 1317424, k == 1 ? 12832994 : 4017522, a, 0.98);
            Astral.facet(base, ridge, shoulder, k == 1 ? 12832994 : 4017522, high, low, a, 0.98);
            Astral.hem(shoulder, tip, out, 0.018 * l * e, fine ? 0.062 * l : 0.0, tint, a, 1.35);
            Astral.hem(root, shoulder, out, 0.015 * l * e, fine ? 0.062 * l : 0.0, tint, a, 1.32);
            Vec3 guard = heel.add(wing.scale(0.19)).subtract(dir.scale(0.038 * h));
            Vec3 spur = heel.add(wing.scale(0.35)).add(dir.scale(0.22 * h));
            Vec3 knot = heel.add(wing.scale(0.19)).add(dir.scale(0.065 * h));
            Astral.facet(heel, guard, knot, 5121547, 12281633, 15970896, a, 1.05);
            Astral.facet(knot, guard, spur, 9062934, 15970896, 0xFFFFD6, a, 1.4);
            Astral.bar(heel, guard, 0.042 * l, 0.024 * l, 15970896, 7025936, a, 1.3);
            Astral.bar(guard, spur, 0.027 * l * (0.45 + 0.55 * e), 0.001, 0xFFFFD6, 12281633, a, 1.6);
            Astral.taper(root, knot, 0.024 * l * e, 0.009 * l * e, 0xFFFFD6, a, 1.45);
            Astral.bar(knot, knot.add(wing.scale(0.055)).add(dir.scale(0.23 * h)), 0.021 * l, 0.0, 0xFFFFD6, 12281633, a, 1.3);
            Astral.taper(pom.add(wing.scale(0.024)), heel.add(wing.scale(0.036)), 0.008 * l * e, 0.013 * l * e, 15970896, a, 1.6);
        }
        Astral.taper(base, ridge, 0.022 * l * e, 0.02 * l * e, 15970896, a, 1.23);
        Astral.taper(ridge, tip, 0.019 * l * e, 0.001, gen > 1 ? 0xCDFCFF : 0xFFFFD6, a, 1.43);
        Astral.gem(heel.add(n.scale(0.06 * l)), dir.scale(0.135 * l), x.scale(0.067 * l), 1712736, 0xCDFCFF, a);
        Astral.gem(pom, dir.scale(0.108 * l), x.scale(0.046 * l), 7025936, 0xFFFFD6, a);
        if (fine) {
            Regalia.hilt(heel, tip, x, dir, n, l, a, gen, age);
        }
        if (fine) {
            Astral.sheen(heel, tip, x, l, ((double)t * 0.62 + Astral.hash(s.g.id() + 7)) % 1.7 - 0.15, a * 0.85);
        }
        if (held) {
            Vec3 tail = pom.subtract(dir.scale((0.28 + Astral.hash(s.g.id()) * 0.48) * l));
            Astral.taper(pom, tail, 0.012 * l * e, 0.0, tint, 0.7 * a, 1.25);
            if (gen == 0 && blades < 100) {
                Astral.ring(heel, x, z, 0.23 * l, 0.009 * l * e, 15970896, a * 0.8);
                Astral.star(pom, 0.1 * l, tint, a);
            }
        } else {
            for (k = 0; k < 5; ++k) {
                Astral.link(pom.subtract(dir.scale(0.425 * (double)k * l)), 0.026 * l * e * (1.0 - (double)k / 4.0), 0.63 * a * (1.0 - (double)k / 4.0));
            }
            Astral.weave(15970896, 1.42, tint, 0.07 * l, 0.5);
        }
    }

    static void facet(Vec3 a, Vec3 b, Vec3 c, int ca, int cb, int cc, double alpha, double gain) {
        if (mesh.remaining() < 21) {
            return;
        }
        Astral.vertex(a, ca, alpha, gain);
        Astral.vertex(b, cb, alpha, gain);
        Astral.vertex(c, cc, alpha, gain);
    }

    static void bar(Vec3 a, Vec3 b, double r, double end, int lit, int dark, double alpha, double gain) {
        Vec3 side = Astral.unit(b.subtract(a).cross(eye.subtract(a)), UP);
        if (side.y < 0.0) {
            side = side.scale(-1.0);
        }
        Vec3 au = a.add(side.scale(r));
        Vec3 ad = a.subtract(side.scale(r));
        Vec3 bu = b.add(side.scale(end));
        Vec3 bd = b.subtract(side.scale(end));
        Astral.facet(au, bu, bd, lit, lit, dark, alpha, gain);
        Astral.facet(bd, ad, au, dark, dark, lit, alpha, gain);
    }

    static void hem(Vec3 a, Vec3 b, Vec3 out, double w, double spread, int color, double alpha, double gain) {
        Astral.taper(a, b, w, w * 0.15, color, alpha, gain);
        if (spread > 0.0 && mesh.remaining() >= 42) {
            Astral.patch(a, b, b.add(out.scale(spread * 0.35)), a.add(out.scale(spread)), color, alpha * 0.5, alpha * 0.34, 0.0, 0.0, gain);
        }
    }

    static void gem(Vec3 p, Vec3 u, Vec3 v, int dark, int light, double a) {
        Vec3 left = p.subtract(v);
        Vec3 right = p.add(v);
        Vec3 top = p.add(u);
        Vec3 foot = p.subtract(u);
        Vec3 table = p.add(u.scale(0.18)).add(v.scale(0.12));
        Astral.facet(top, left, table, light, dark, light, a, 1.2);
        Astral.facet(left, foot, table, dark, dark, light, a, 0.9);
        Astral.facet(foot, right, table, dark, light, light, a, 1.05);
        Astral.facet(right, top, table, light, light, light, a, 1.35);
    }

    static void sheen(Vec3 heel, Vec3 tip, Vec3 x, double l, double u, double a) {
        if (u < -0.1 || u > 1.05 || mesh.remaining() < 84) {
            return;
        }
        Vec3[] left = new Vec3[3];
        Vec3[] right = new Vec3[3];
        for (int k = 0; k < 3; ++k) {
            double v = Astral.clamp1(u + 0.075 * (double)(k - 1));
            double w = Astral.clamp1(v + 0.1);
            left[k] = heel.lerp(tip, v).subtract(x.scale(l * (v < 0.2 ? 0.07 + 0.21 * v : 0.14 * (1.0 - v))));
            right[k] = heel.lerp(tip, w).add(x.scale(l * (w < 0.2 ? 0.07 + 0.21 * w : 0.14 * (1.0 - w))));
        }
        Astral.patch(left[1], right[1], right[0], left[0], 0xCDFCFF, a *= Math.sin(Math.PI * Astral.clamp1((u + 0.1) / 1.15)), a, 0.0, 0.0, 1.7);
        Astral.patch(left[1], right[1], right[2], left[2], 0xCDFCFF, a, a, 0.0, 0.0, 1.7);
    }

    static void slash(Trace s, Vec3 p, Vec3 dir, double r, double a, boolean orbit, double age, double off) {
        int j;
        Vec3 pole;
        Vec3 axis = Astral.unit(dir.cross(UP), X);
        Vec3 up = Astral.unit(axis.cross(dir), UP);
        double theta = orbit ? 0.2 : (double)((s.g.id() & 1) == 0 ? 1 : -1) * (0.4 + 0.18 * Astral.hash(s.g.id()));
        Vec3 x = Astral.polar(axis, up, theta, 1.0);
        Vec3 y = Astral.polar(axis, up, theta + 1.5707963267948966, 1.0);
        a *= 1.0 - Astral.ease(off / 4.0);
        double f = r * (orbit ? 1.04 : 1.39);
        if (!orbit && complexity < 96 && fieldCount < 10) {
            double u;
            if (s.wake == null && age >= 1.48 && age < 4.5 && p.distanceToSqr(eye) > 12.0) {
                s.wake = p;
                s.wakeAxis = x;
                s.cutTime = now;
            }
            if (s.wake != null && (u = (double)(now - s.cutTime) * 1.0E-9 / 0.49) < 1.0) {
                double power = (1.0 - Astral.ease((u - 0.11) / 0.89)) * Astral.ease(u / 0.16) * Astral.clear(s.wake, f);
                Astral.lens(s.wake, f * 1.4, 10, power, u, 0.0, s.wakeAxis, age);
            }
        }
        if (a < 0.006) {
            return;
        }
        double open = orbit ? 0.0 : Astral.clear(p, f);
        Astral.lens(p, f, 1, a * open, 0.0, theta, x, age);
        Vec3 tail = dir.scale(-r * (orbit ? 0.61 : 1.12));
        Object object = pole = orbit || Astral.bends(p, f) ? Astral.pole(p) : null;
        int steps = pole != null ? 96 : (Astral.distanceLOD(p) ? 22 : 48);
        int parts = pole != null ? 8 : 1;
        double[] cuts = Astral.crowd(p.subtract(x.scale(f)), p.add(x.scale(f)), pole, 0.02, steps);
        Vec3[] edge = new Vec3[steps + 1];
        Vec3[] back = new Vec3[steps + 1];
        Vec3[] mist = new Vec3[steps + 1];
        Vec3[] foil = new Vec3[steps + 1];
        double[] mass = new double[steps + 1];
        double least = 1.0E9;
        int middle = 0;
        for (int j2 = 0; j2 <= steps; ++j2) {
            double miss;
            double m;
            double v = 2.0 * cuts[j2] - 1.0;
            mass[j2] = m = 1.0 - v * v;
            edge[j2] = p.add(x.scale(v * f)).add(tail.scale(v * v)).add(y.scale(f * (0.23 * m - 0.08)));
            back[j2] = edge[j2].subtract(y.scale(f * m * 0.19)).add(tail.scale(0.54 * m));
            mist[j2] = back[j2].add(tail.scale(1.5 * m)).subtract(y.scale(0.2 * m));
            foil[j2] = edge[j2].add(y.scale(0.19 * m));
            double d = miss = pole == null ? 1.0E9 : Astral.beside(edge[j2], pole).length();
            if (!(miss < least)) continue;
            least = miss;
            middle = j2;
        }
        double[] haze = Astral.crowd(back[middle], mist[middle], pole, 0.05, parts);
        double[] gap = Astral.crowd(edge[middle], back[middle], pole, 0.05, parts);
        double[] shine = Astral.crowd(edge[middle], foil[middle], pole, 0.05, parts);
        for (j = 1; j <= steps; ++j) {
            int i = j - 1;
            Astral.sheet(back[j], back[i], mist[i], mist[j], 2787268, 6378457, a * 0.52, 0.0, 1.08, haze);
            Astral.sheet(edge[j], edge[i], back[i], back[j], 329754, 663362, -a * 0.985, -a * 0.96, 0.5, gap);
            Astral.sheet(edge[j], edge[i], foil[i], foil[j], 0xCDFCFF, 6941439, a * 0.76, 0.0, 1.55, shine);
            if (j % 4 != 1 || pole != null) continue;
            Astral.taper(edge[j], edge[j].add(tail.scale(mass[j] * (1.1 + 0.76 * Astral.hash(j)))), 0.015 * mass[j], 0.0, 0xCDFCFF, a * 0.62, 1.45);
        }
        if (open > 0.01 && age > 0.4) {
            for (int k = 2; k > 0; --k) {
                Vec3 lag = dir.scale(-0.62 * (double)k * Math.min(1.0, age));
                for (int j3 = 0; j3 <= steps; ++j3) {
                    Astral.link(edge[j3].add(lag), 0.012 * Math.sqrt(mass[j3]), a * 0.42 / (double)k * mass[j3] * open);
                }
                Astral.weave(k == 1 ? 6941439 : 6378457, 1.5);
            }
        }
        for (j = 0; j <= steps; ++j) {
            Astral.link(back[j], 0.016 * Math.sqrt(mass[j]), a * 0.92);
        }
        Astral.weave(6941439, 1.95, 6941439, 0.045, 0.3);
        for (j = 0; j <= steps; ++j) {
            Astral.link(edge[j], 0.029 * Math.sqrt(mass[j]), a);
        }
        Astral.weave(0xFFFFD6, 2.38, 0xCDFCFF, 0.05, 0.45);
        if (open > 0.03) {
            Regalia.shear(p, dir, x, y, f, a * open, age);
        }
        if (!orbit) {
            Astral.trail(s, p, a * 0.45 * open, 0.18, 6941439, true);
        }
        Astral.star(p.add(y.scale(0.15 * f)), 0.22, 0xCDFCFF, a);
        if (s.chain.length > 1 && !s.one) {
            double share = wash;
            wash = 0.0;
            Lineage.echoes(s.chain, p, dir, x, y, f, r, a * Math.max(open, orbit ? 1.0 : 0.0), age, orbit);
            wash = share;
        }
    }

    static boolean distanceLOD(Vec3 p) {
        return p.distanceToSqr(eye) > 1296.0 || complexity > 160;
    }

    static double open(Vec3 p, Vec3 dir, double far) {
        return p.distanceTo(Astral.hit(p, dir, far).getLocation());
    }

    static BlockHitResult hit(Vec3 p, Vec3 dir, double far) {
        return Minecraft.getInstance().level.clip(new ClipContext(p, p.add(dir.scale(far)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
    }

    static double stopped(Vec3 q, double spare) {
        double far = q.distanceTo(eye);
        if (far < 0.3) {
            return -1.0E9;
        }
        BlockHitResult h = Astral.hit(eye, q.subtract(eye).scale(1.0 / far), far);
        return h.getLocation().distanceTo(eye) > far - spare ? -1.0E9 : (double)(h.getBlockPos().getY() + 1);
    }

    static double bare(Vec3 p, Vec3 low, Vec3 high, double size, int j) {
        Vec3 x = Astral.unit(p.subtract(eye).cross(UP), X);
        Vec3 y = Astral.unit(x.cross(p.subtract(eye)), UP);
        Vec3 q = Astral.polar(x, y, (double)j * 2.39996, size * Math.sqrt(((double)(j * 7 % 13) + 0.5) / 13.0));
        q = new Vec3(Math.max(low.x + 0.2, Math.min(high.x - 0.2, q.x)), Math.max(low.y + 0.2, Math.min(high.y - 0.2, q.y)), Math.max(low.z + 0.2, Math.min(high.z - 0.2, q.z))).add(p);
        return Astral.stopped(q, 0.3);
    }

    static void nearby(Vec3 to, double t) {
        int j;
        if (t - nearAt > 0.0 && t - nearAt < 0.5) {
            return;
        }
        double far = 4.2;
        Vec3 low = new Vec3(-Astral.open(eye, X.reverse(), far), -Astral.open(eye, UP.reverse(), far), -Astral.open(eye, Z.reverse(), far));
        Vec3 high = new Vec3(Astral.open(eye, X, far), Astral.open(eye, UP, far), Astral.open(eye, Z, far));
        Vec3 ahead = Astral.unit(to.subtract(eye), Z).scale(1.5);
        int n = j = t - nearAt > 5.0 || t < nearAt ? 15 : 3;
        while (j > 0) {
            Vec3 x = Astral.unit(ahead.cross(UP), X);
            Vec3 y = Astral.unit(x.cross(ahead), UP);
            Vec3 q = ahead.add(Astral.polar(x, y, (t * 7.0 + (double)j) * 2.39996, 1.4 * Astral.hash(t * 3.0 + (double)j))).scale(1.2);
            q = new Vec3(Math.max(low.x + 0.1, Math.min(high.x - 0.1, q.x)), Math.max(low.y + 0.1, Math.min(high.y - 0.1, q.y)), Math.max(low.z + 0.1, Math.min(high.z - 0.1, q.z)));
            double top = Astral.stopped(eye.add(q), 0.05);
            if (top != -1.0E9) {
                if (top > Astral.eye.y - 0.3) {
                    nearShut = t;
                } else if (top > nearStep || t - nearStepped > 10.0) {
                    nearStep = top;
                    nearStepped = t;
                }
            }
            --j;
        }
        if (t < nearAt) {
            nearStepped = 0.0;
            nearShut = 0.0;
        }
        nearAt = t;
        double[] v = new double[]{low.x, t - nearStepped < 12.0 ? Math.max(low.y, nearStep + 0.1 - Astral.eye.y) : low.y, low.z, t - nearShut > 8.0 ? far : 0.0};
        double[] w = new double[]{high.x, high.y, high.z, 0.0};
        for (int i = 0; i < 4; ++i) {
            Astral.nearLow[i] = (float)v[i];
            Astral.nearHigh[i] = (float)w[i];
        }
    }

    static void shine(Vec3 p, Vec3 low, Vec3 high, double reach, double strength) {
        if (coreCount * 4 >= cores.length || strength < 0.01) {
            return;
        }
        int n = coreCount++ * 4;
        Vec3 q = p.subtract(eye);
        double[] at = new double[]{q.x, q.y, q.z, strength};
        double[] a = new double[]{low.x, low.y, low.z, reach};
        double[] b = new double[]{high.x, high.y, high.z, 0.0};
        for (int i = 0; i < 4; ++i) {
            Astral.cores[n + i] = (float)at[i];
            Astral.coreLows[n + i] = (float)a[i];
            Astral.coreHighs[n + i] = (float)b[i];
        }
    }

    static double caught(Trace s, Vec3 p) {
        double size = 0.0;
        double room = 5.0;
        double dt = Math.min(0.1, (double)(now - s.eased) * 1.0E-9);
        s.eased = now;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            if (s.low == null) {
                s.low = new Vec3(-Astral.open(p, X.reverse(), 5.0), -Astral.open(p, UP.reverse(), 5.0), -Astral.open(p, Z.reverse(), 5.0));
                s.high = new Vec3(Astral.open(p, X, 5.0), Astral.open(p, UP, 5.0), Astral.open(p, Z, 5.0));
            }
            for (int k = 0; k < 3; ++k) {
                Vec3 q = p.add(0.0, k == 0 ? -Math.min(1.0, -s.low.y - 0.1) : (k == 1 ? 0.0 : Math.min(1.9, s.high.y - 0.1)), 0.0);
                double near = q.distanceTo(eye);
                double far = Astral.open(q, Astral.unit(q.subtract(eye), Z), 64.0);
                double w = far / Math.max(0.01, near + far);
                int n = k;
                s.depth[n] = s.depth[n] + (w - s.depth[k]) * (s.outline > 0.1 ? 1.0 - Math.exp(-12.0 * dt) : 1.0);
            }
            for (Entity e2 : mc.level.getEntities((Entity)null, AABB.ofSize((Vec3)p, (double)8.0, (double)8.0, (double)8.0), e -> e.isAlive() && e instanceof LivingEntity)) {
                AABB box = e2.getBoundingBox();
                double away = box.getCenter().distanceTo(p);
                if (e2 == mc.player && mc.options.getCameraType().isFirstPerson()) continue;
                if (e2 instanceof Player) {
                    room = Math.min(room, away - 1.1);
                    continue;
                }
                if (!(away < 1.9)) continue;
                size = Math.max(size, away + 0.5 * Math.hypot(Math.max(box.getXsize(), box.getZsize()), box.getYsize()));
            }
        }
        s.room = Math.max(0.0, room);
        return s.outline += (size - s.outline) * (1.0 - Math.exp(-9.0 * dt));
    }

    static boolean bends(Vec3 p, double size) {
        Vec3 q = p.subtract(eye);
        for (int n = 0; n < massCount * 4; n += 4) {
            Vec3 c = new Vec3((double)masses[n], (double)masses[n + 1], (double)masses[n + 2]);
            double near = c.length();
            double far = q.dot(c) / Math.max(near, 0.001);
            if (!(far > near - size) || !(far > 0.1) || !(q.scale(near / far).distanceTo(c) < (double)(14.0f * masses[n + 3]) + size * near / far)) continue;
            return true;
        }
        return false;
    }

    static Vec3 pole(Vec3 p) {
        Vec3 best = null;
        double least = 1.0E9;
        for (int n = 0; n < massCount * 4; n += 4) {
            double miss;
            Vec3 c = eye.add((double)masses[n], (double)masses[n + 1], (double)masses[n + 2]);
            double d = miss = p.subtract(eye).dot(c.subtract(eye)) <= 0.0 ? 1.0E8 : Astral.beside(p, c).length();
            if (!(miss < least)) continue;
            least = miss;
            best = c;
        }
        return least < 1.0E8 ? best : null;
    }

    static double clear(Vec3 p, double size) {
        Vec3 q = p.subtract(eye);
        double open = 1.0;
        for (int n = 0; n < massCount * 4; n += 4) {
            Vec3 c = new Vec3((double)masses[n], (double)masses[n + 1], (double)masses[n + 2]);
            double near = c.length();
            double far = q.dot(c) / Math.max(near, 0.001);
            if (far <= near) continue;
            double rs = masses[n + 3];
            double miss = q.scale(near / far).distanceTo(c) - size * near / far;
            open *= 1.0 - Astral.clamp1((far - near) / 1.2) * Astral.clamp1((8.0 * rs - miss) / (5.0 * rs + 0.001));
        }
        return open;
    }

    static int holder(Vec3 p) {
        for (int i = 0; i < massCount; ++i) {
            if (!(p.distanceTo(eye.add((double)masses[i * 4], (double)masses[i * 4 + 1], (double)masses[i * 4 + 2])) < reach[i])) continue;
            return i;
        }
        return -1;
    }

    static void flare(int held, int id, double a, double u) {
        int n = held * 4;
        double rs = masses[n + 3];
        double turn = Astral.hash(id) * (Math.PI * 2);
        if (bound[held] >= 0) {
            int k = bound[held] * 4;
            Astral.extras[k] = (float)Math.min(1.3, (double)extras[k] + 0.9 * a);
        }
        Vec3 core = eye.add((double)masses[n], (double)masses[n + 1], (double)masses[n + 2]);
        Vec3 x = Astral.right(core);
        Vec3 y = Astral.rise(core, x);
        Vec3 rim = core.add(Astral.polar(x, y, turn, 2.7 * rs));
        Astral.star(rim, 1.15 * (1.0 - 0.72 * u), 0xFFFFD6, a);
        for (int sign = -1; sign < 2; sign += 2) {
            double sweep = (double)sign * (0.5 + 1.5 * u);
            Astral.arc(core, x, y, 2.72 * rs, turn, sweep, 0.03 * (1.0 - u) + 0.006, 0xFFFFD6, a, 18);
            Astral.arc(core, x, y, rs * (2.9 + 3.4 * u), turn, 0.8 * sweep, 0.02 * (1.0 - u) + 0.004, 15970896, 0.8 * a, 18);
        }
        for (int j = 0; j < 9; ++j) {
            double lean = turn + (Astral.hash(id + j * 7) - 0.5) * 1.9;
            double far = rs * (2.9 + (2.2 + 4.0 * Astral.hash(j + id)) * u);
            Vec3 way = Astral.polar(x, y, lean, 1.0);
            Astral.taper(core.add(way.scale(far + rs * 1.7 * u * (1.0 - u) + 0.02)), core.add(way.scale(far)), 0.018 * (1.0 - u), 0.0, j % 3 == 0 ? 0xCDFCFF : 15970896, a, 1.9);
        }
    }

    static void gravity(Trace s, Vec3 p, Vec3 dir, double r, double a, double age, double left, double off) {
        Vec3 f = Astral.unit(dir.multiply(1.0, 0.0, 1.0), Z);
        Vec3 side = Astral.unit(f.cross(UP), X);
        Vec3 axis = UP.subtract(f.scale(0.22)).add(side.scale(0.24)).normalize();
        if (off > 0.0) {
            double u = Astral.clamp1(off / 5.5);
            Vec3 gaze = eye.subtract(p);
            Vec3 front = p.add(gaze.scale(Math.min(0.6, (s.outline + 0.25) / Math.max(0.1, gaze.length()))));
            Astral.star(front, 2.6 * (1.0 - u) * (1.0 - u) + 0.1, 13084415, a * 0.8);
            Astral.star(front, 1.7 * (1.0 - u) + 0.1, 0xFFFFD6, a);
            for (int j = 0; j < (s.one ? 0 : 14); ++j) {
                Vec3 way = Astral.polar(Astral.right(p), Astral.rise(p, Astral.right(p)), (double)j * 2.4 + Astral.hash(j), 1.0);
                double from = r * (0.1 + 0.55 * u) * (0.7 + 0.5 * Astral.hash(j + 3));
                double to = from + r * 0.42 * u * (1.0 - u);
                Astral.taper(front.add(way.scale(to)), front.add(way.scale(from)), 0.022 * (1.0 - u), 0.0, j % 3 == 0 ? 15970896 : 0xCDFCFF, a * (1.0 - u), 1.9);
            }
            Astral.lens(p, r * 0.75, 7, a, 1.0 - Math.pow(1.0 - u, 2.4), 1.0, UP, age);
            return;
        }
        double grow = 1.0 - Math.pow(1.0 - Astral.clamp1(age / 7.0), 3.0);
        double fold = 1.0 - Math.pow(1.0 - Astral.clamp1(left / 6.0), 2.6);
        double rs = r * 0.058 * (grow + 0.2 * Math.sin(Math.PI * Astral.clamp1(age / 10.0))) * fold;
        if (s.one) {
            rs *= Astral.ease((p.distanceTo(eye) - 1.1) / 1.2);
        }
        if (age < 6.0) {
            Astral.lens(p, r * 0.75, 7, 0.8 * a * Math.sin(Math.PI * Astral.clamp1(age / 6.0)), 1.0 - Astral.ease(age / 6.0), 1.0, UP, age);
        }
        if (rs > 0.02) {
            double outline = Astral.caught(s, p);
            double hold = outline > 0.1 ? Math.min(s.room, outline * 1.45 + 0.3) : 0.0;
            int field = fieldCount;
            Astral.lens(p, rs * 12.0, 2, a, Astral.ease((age - 1.0) / 9.0) * fold, Math.min(11.0, outline / rs), axis, age);
            if (massCount < 4 && s.low != null) {
                Astral.bound[Astral.massCount] = fieldCount > field ? field : -1;
                Astral.reach[Astral.massCount] = Math.max(1.2, outline + 0.2);
                if (fieldCount > field) {
                    Astral.extras[field * 4 + 1] = massCount + 1;
                    Astral.extras[field * 4 + 2] = (float)s.depth[1];
                    Astral.extras[field * 4 + 3] = (float)s.depth[2];
                }
                int n = massCount++ * 4;
                Astral.lows[n] = (float)s.low.x;
                Astral.lows[n + 1] = (float)s.low.y;
                Astral.lows[n + 2] = (float)s.low.z;
                Astral.lows[n + 3] = (float)hold;
                Astral.highs[n] = (float)s.high.x;
                Astral.highs[n + 1] = (float)s.high.y;
                Astral.highs[n + 2] = (float)s.high.z;
                Astral.highs[n + 3] = (float)s.depth[0];
                Astral.masses[n] = (float)(p.x - Astral.eye.x);
                Astral.masses[n + 1] = (float)(p.y - Astral.eye.y);
                Astral.masses[n + 2] = (float)(p.z - Astral.eye.z);
                Astral.masses[n + 3] = (float)rs;
            }
        }
        if (s.one) {
            return;
        }
        Vec3 e = Astral.unit(axis.cross(new Vec3(0.61, 0.13, 0.78)), X);
        Vec3 g = axis.cross(e);
        boolean far = Astral.distanceLOD(p);
        Regalia.debris(p, axis, e, g, r, a * Astral.ease(age / 6.0), age, fold);
        int streams = far ? 7 : 17;
        int joints = far ? 7 : 20;
        for (int j = 0; j < streams; ++j) {
            double u;
            double head = (age * (0.021 + 0.009 * Astral.hash(j + 5)) + Astral.hash(j + 21)) % 1.0;
            double rise = (Astral.hash(j * 3 + 1) - 0.5) * 0.62;
            double reach = r * (0.42 + 0.4 * Astral.hash(j + 40)) * fold;
            double strength = 0.85 * a * Math.sqrt(Math.sin(Math.PI * head)) * Astral.ease(age / 5.0);
            for (int k = 0; k < joints && !((u = head - 0.34 * (double)k / ((double)joints - 1.0)) < 0.0); ++k) {
                double rad = reach * Math.pow(1.0 - u, 0.8) + rs * 2.9;
                double turn = (double)j * 2.4 + 6.4 * u * u + 1.6 * u;
                Vec3 q = p.add(Astral.polar(e, g, turn, rad)).add(axis.scale(rise * reach * (1.0 - u) * (1.0 - u)));
                double tip = 1.0 - (double)k / ((double)joints - 1.0);
                double girth = Math.sin(Math.PI * Math.pow(tip, 1.7)) + 0.12 * tip;
                Astral.link(q, (0.006 + 0.015 * Astral.hash(j + 9)) * girth, strength * tip);
            }
            int tint = j % 4 == 0 ? 0xCDFCFF : (j % 4 == 1 ? 15970896 : 13084415);
            Astral.weave(head > 0.6 ? 15970896 : tint, 1.7, tint, 0.06, 0.45);
        }
    }

    static void portal(Trace s, Vec3 p, Vec3 dir, double r, double a, boolean out, double age, int flags, boolean one) {
        int j;
        Vec3 forward = Astral.unit(dir.multiply(1.0, 0.0, 1.0), Z);
        Vec3 x = Astral.unit(forward.cross(UP), X);
        int tint = out ? 6941439 : 13084415;
        double open = Astral.ease(age / 8.0);
        double unit = r * (0.1 + 0.9 * open + 0.06 * Math.sin(Math.PI * open));
        double u = (double)(out ? -1 : 1) * (0.008 * age + 1.45 * open);
        int index = fieldCount;
        Astral.lens(p, unit, 5, a, out ? -1.0 : 1.0, u, forward, age);
        int whole = s.g.whole();
        if (one) {
            s.framed = s.framed + ((double)(Figure.apart(whole, p) ? 1 : 0) - s.framed) * (1.0 - Math.exp(-5.0 * Math.min(0.1, (double)(now - s.eased) * 1.0E-9)));
            s.eased = now;
        }
        if (fieldCount > index && one) {
            int[] frame = Figure.frame(whole);
            Astral.extras[4 * index + 1] = 1.0f;
            Astral.extras[4 * index + 2] = (float)((double)frame[0] + Math.min(0.99, s.framed));
            Astral.extras[4 * index + 3] = frame[2];
        } else if (fieldCount > index) {
            int inherited = flags >> 2 & 1 | flags >> 3 & 6;
            float f = Astral.extras[4 * index] = (flags & 1) == 0 ? (float)inherited : (float)(-inherited);
        }
        if (unit < 0.12 || a < 0.01) {
            return;
        }
        if (one) {
            Astral.ring(p, x, UP, unit * 1.025, 0.012, tint, a * (1.0 - s.framed));
            Astral.ring(p, x, UP, unit * 1.105, 0.005, tint, a * 0.8 * (1.0 - s.framed));
            Astral.wash(0, 0.0);
            Figure.mouth(whole, p, x, forward, unit, a, open, age, s.framed);
            return;
        }
        Regalia.lintel(p, forward, x, unit, a, open, tint, age);
        Astral.ring(p, x, UP, unit * 1.025, 0.019, tint, a);
        for (j = 0; j < 8; ++j) {
            double k = u + (double)j * (Math.PI * 2) / 8.0;
            Vec3 pos = Astral.polar(x, UP, k, unit);
            Vec3 tangent = Astral.polar(x, UP, k + 1.5707963267948966, unit);
            Vec3 middle = p.add(pos.scale(1.124));
            Vec3 outer = p.add(pos.scale(1.29));
            for (int side = -1; side <= 1; side += 2) {
                Vec3 tip = p.add(Astral.polar(x, UP, k + (double)side * 0.35, unit * 1.124)).subtract(forward.scale(0.08));
                Vec3 inner = p.add(pos.scale(1.068)).add(tangent.scale((double)side * 0.076));
                Astral.tri(outer, tip, middle, 5190689, a, 1.05);
                Astral.tri(inner, tip, middle, 791082, a, 1.0);
                Astral.taper(inner, tip, 0.012 * unit, 0.003, 15970896, a, 1.32);
                Astral.taper(outer, tip, 0.018 * unit, 0.001, side == 1 ? 15970896 : 12281633, a, 1.36);
            }
            Astral.kite(middle, pos.scale(0.114), tangent.scale(0.044), 5649512, tint, a);
            Astral.taper(outer, outer.add(pos.scale(j % 2 == 0 ? 0.22 : 0.082)), 0.021 * unit, 0.001, 15970896, a, 1.5);
            if (j % 2 != 0) continue;
            Astral.star(middle, unit * 0.083, tint, a * 0.8);
        }
        if (Astral.distanceLOD(p)) {
            return;
        }
        for (j = -1; j <= 1; j += 2) {
            Vec3 center = p.add(forward.scale((double)j * unit * 0.126));
            for (int k = 0; k < 4; ++k) {
                Astral.arc(center, x, UP, unit * 0.958, (double)k * Math.PI / 2.0 - u * 1.5, 1.31, 0.011 * unit, tint, a * 0.7, 19);
            }
        }
        for (int k = 0; k < 25; ++k) {
            double v = (age * 0.021 + Astral.hash(123 + k)) % 1.0;
            double ang = 2.4 * (double)k + v * 0.49;
            Vec3 pos = p.add(Astral.polar(x, UP, ang, (1.52 - 0.53 * v) * unit)).add(forward.scale((0.5 - v) * 0.4));
            Astral.taper(pos, pos.add(Astral.polar(x, UP, ang + 1.4, 0.15 * v)), 0.017 * unit, 0.0, tint, a * Math.sin(Math.PI * v), 1.7);
        }
    }

    static void stasis(Vec3 p, double r, double a, double age, int quiet) {
        int j;
        Vec3 q;
        double u;
        double progress = Astral.ease(age / 5.8);
        double v = r * (0.24 + 0.76 * progress + 0.045 * Math.sin(Math.PI * progress));
        double unlock = 1.0 - Astral.ease(age / 9.0);
        int index = fieldCount;
        Astral.lens(p, v, 6, a, unlock, 0.0, UP, age);
        if (fieldCount > index) {
            Astral.extras[4 * index] = quiet;
        }
        if (quiet > 0) {
            return;
        }
        if (a < 0.01 || v < 0.2) {
            return;
        }
        Vec3 x = Astral.right(p);
        Vec3 y = Astral.rise(p, x);
        double theta = -0.88 * unlock;
        Regalia.escapement(p, x, y, v, a, unlock);
        for (int k = 0; k < 12; ++k) {
            u = theta + (double)k * (Math.PI * 2) / 12.0;
            Vec3 n = Astral.polar(x, y, u, v);
            Vec3 m = Astral.polar(x, y, u + 1.5707963267948966, v);
            q = p.add(n.scale(1.01));
            boolean major = k % 3 == 0;
            Astral.kite(q, n.scale(major ? 0.16 : 0.067), m.scale(major ? 0.042 : 0.021), 7618842, 15970896, a);
            Astral.kite(q, n.scale(major ? 0.119 : 0.043), m.scale(major ? 0.022 : 0.011), 791082, 0xCDFCFF, a);
            if (!major) continue;
            Astral.star(q, 0.17 * v, 0xCDFCFF, 0.9 * a);
            for (int j2 = -1; j2 <= 1; j2 += 2) {
                Vec3 branch = q.add(n.scale(0.02)).add(m.scale(0.09 * (double)j2));
                Astral.taper(q.add(n.scale(0.106)), branch, 0.016 * v, 0.001, 15970896, a, 1.65);
                Astral.taper(branch, branch.add(m.scale(0.19 * (double)j2)).subtract(n.scale(0.04)), 0.007 * v, 0.001, 0xFFFFD6, a, 1.45);
            }
        }
        for (j = 0; j < 2; ++j) {
            u = (j == 0 ? 1.123 : 2.38) + theta * (j == 0 ? 4.2 : 1.0);
            double reach = j == 0 ? 0.766 : 0.522;
            Vec3 v1 = Astral.polar(x, y, u, v);
            Vec3 v2 = Astral.polar(x, y, u + 1.5707963267948966, v);
            Vec3 mid = p.add(v1.scale(reach - 0.11));
            Astral.taper(p.add(v1.scale(0.08)), mid, 0.002 * v, 0.007 * v, 15970896, a * 0.93, 1.4);
            Astral.kite(mid, v1.scale(0.118), v2.scale(0.02), 12281633, 0xFFFFD6, a * 0.95);
        }
        if (Astral.distanceLOD(p)) {
            return;
        }
        for (j = -1; j <= 1; j += 2) {
            Vec3 z = Astral.unit(eye.subtract(p), Z);
            Vec3 u2 = Astral.polar(x, y, (double)j * 0.45, 1.0);
            Vec3 v1 = Astral.polar(Astral.polar(x, y, (double)j * 0.45 + 1.5707963267948966, 1.0), z, (double)j * 0.85 + theta * 0.28, 1.0);
            for (int k = 0; k < 2; ++k) {
                Astral.arc(p, u2, v1, v * 0.992, Math.PI * (double)k + 0.045, 2.82, 0.008, 6941439, 0.42 * a, 48);
            }
        }
        for (int i = 0; i < 32; ++i) {
            double phi = (double)i * 2.4 + theta;
            double rise = Astral.hash(i + 31) * 1.6 - 0.8;
            q = p.add(Astral.polar(X, Z, phi, v * Math.sqrt(1.0 - rise * rise) * (0.57 + Astral.hash(i) * 0.4))).add(0.0, rise * v, 0.0);
            double l = (0.046 + 0.134 * Astral.hash(i + 53)) * v / 5.0;
            Vec3 d = Astral.unit(p.subtract(q), UP);
            Astral.kite(q, d.scale(l), Astral.unit(d.cross(UP), x).scale(l * 0.31), 3768238, 0xCDFCFF, a * 0.81);
        }
    }

    static void phantom(Vec3 p, Vec3 dir, double a, double age, boolean one) {
        Vec3 f = Astral.unit(dir.multiply(1.0, 0.0, 1.0), Z);
        Vec3 x = Astral.unit(f.cross(UP), X);
        Vec3 base = p.add(0.0, -0.71 + 0.031 * Math.sin(age * 0.16), 0.0);
        double fizzle = 1.0 - Astral.ease(age / 10.0);
        Astral.lens(base, 1.26, 4, a, 0.0, 0.0, f, age);
        if (!one) {
            Regalia.wings(base.add(0.0, 0.22, 0.0), f, x, a * 0.85, 0.86, true, age);
        }
        int n = Astral.distanceLOD(p) ? 10 : 22;
        double[] wy = new double[]{-0.86, -0.6, -0.11, 0.23, 0.45, 0.53, 0.7, 0.93, 1.055};
        double[] widths = new double[]{0.44, 0.348, 0.203, 0.3, 0.398, 0.22, 0.245, 0.17, 0.004};
        double[] depth = new double[]{0.39, 0.28, 0.16, 0.2, 0.204, 0.185, 0.229, 0.185, 0.021};
        Vec3[] before = null;
        for (int k = 0; k <= n; ++k) {
            int j;
            Vec3[] row = new Vec3[wy.length];
            double u = (double)k * (Math.PI * 2) / (double)n;
            for (j = 0; j < wy.length; ++j) {
                double pleat;
                double drag = Math.pow(Math.max(0.0, 0.5 - wy[j]) * 0.73, 2.0);
                double d = pleat = j < 4 ? 1.0 + 0.1 * Math.sin(u * 8.0 + age * 0.145) : 1.0;
                double seam = j == 0 ? 0.12 * Math.sin(u * 4.0 + age * 0.12) : (j == 8 ? 0.025 : 0.0);
                row[j] = base.add(Astral.polar(x.scale(widths[j] * pleat), f.scale(depth[j]), u, 1.0)).add(0.0, wy[j] + seam, 0.0).subtract(f.scale(drag * (0.29 + 0.13 * Math.sin(age * 0.14 + u * 3.0) + 0.48 * fizzle))).add(x.scale(drag * 0.08 * Math.cos(u * 4.0 + age * 0.2)));
            }
            if (before != null) {
                for (j = 0; j < wy.length - 1; ++j) {
                    int shade = j >= 5 ? 726581 : (k % 2 == 0 ? 1455960 : 1057603);
                    Astral.ribbon(row[j + 1], before[j + 1], before[j], row[j], shade, j == 0 ? 3443637 : 791082, a * 0.79, j == 0 ? a * 0.2 : a * 0.69, 1.2);
                    if ((k % 3 != 0 || j >= 4) && (k % 5 != 0 || j < 5)) continue;
                    Astral.taper(row[j + 1], row[j], 0.007, 0.003, j > 4 ? 15970896 : 6941439, a * 0.78, 1.65);
                }
                for (int j2 : new int[]{0, 4, 5, 7}) {
                    Astral.ray(row[j2], before[j2], j2 == 4 ? 0.016 : 0.007, j2 == 4 || j2 == 7 ? 15970896 : 6941439, a * 0.87);
                }
            }
            before = row;
        }
        for (int s : new int[]{-1, 1}) {
            Vec3 mid;
            Vec3 shoulder = base.add(x.scale((double)s * 0.32)).add(0.0, 0.403, 0.0);
            Vec3 elbow = shoulder.add(x.scale((double)s * 0.105)).add(0.0, -0.276, 0.0).subtract(f.scale(0.045));
            Vec3 hand = elbow.add(f.scale(0.28)).add(x.scale(s > 0 ? 0.135 : -0.18)).add(0.0, s > 0 ? 0.157 : -0.215, 0.0);
            Vec3 pearl = shoulder.add(0.0, 0.053, 0.0).add(f.scale(0.052));
            Astral.kite(pearl, UP.scale(0.125), x.scale(0.066), 12281633, 15970896, a);
            Astral.taper(pearl, base.add(f.scale(0.243)).add(0.0, 0.29, 0.0), 0.015, 0.006, 15970896, a, 1.35);
            for (int j = 0; j < 3; ++j) {
                Vec3 root = shoulder.add(x.scale(0.079 * (double)s * (double)j)).add(0.0, -0.05 * (double)j, 0.0);
                Vec3 tip = base.add(x.scale((double)s * (0.55 + 0.149 * (double)j + 0.055 * Math.sin(0.23 * age + (double)j)))).add(0.0, -0.77 + 0.1 * (double)j, 0.0).subtract(f.scale(0.32 + 0.12 * (double)j));
                mid = root.lerp(tip, 0.58).add(x.scale((double)s * (0.12 + 0.03 * (double)j))).add(0.0, 0.083 * Math.cos(0.14 * age + (double)j), 0.0);
                Vec3 bend = root.lerp(tip, 0.48).subtract(x.scale(0.058 * (double)s));
                Astral.ribbon(root, mid, tip, bend, 2453916, 1319486, a * 0.72, a * 0.26, 1.0);
                Astral.taper(root, mid, 0.012, 0.008, 0xCDFCFF, a * 0.8, 1.4);
                Astral.taper(mid, tip, 0.008, 0.0, 6941439, a * 0.8, 1.4);
            }
            if (s > 0) {
                Astral.star(hand, 0.213, 15970896, a * 0.84);
            }
            Astral.taper(shoulder, elbow, 0.13, 0.086, 1061468, a * 0.87, 1.2);
            Astral.taper(elbow, hand, 0.11, 0.052, 3570856, a * 0.8, 1.15);
            Astral.taper(shoulder, elbow, 0.015, 0.004, 15970896, a, 1.5);
            Astral.taper(elbow, hand, 0.012, 0.004, 6941439, a, 1.7);
            Astral.kite(hand, UP.scale(0.082), x.scale(0.041), 15970896, 0xFFFFD6, a);
            for (int k = 0; k < 3; ++k) {
                Vec3 top = shoulder.add(x.scale((double)(s * k) * 0.086)).add(0.0, -0.053 * (double)k, 0.0);
                Vec3 end = top.subtract(f.scale(0.58 + (double)k * 0.16 + fizzle * 0.64)).add(0.0, -0.44 - 0.24 * (double)k, 0.0);
                mid = top.lerp(end, 0.5).add(x.scale((double)s * (0.13 + 0.09 * (double)k))).add(0.0, 0.05 * Math.sin(age * 0.2 + (double)k), 0.0);
                Astral.taper(top, mid, 0.05, 0.083, 4102344, a * 0.62, 1.0);
                Astral.taper(mid, end, 0.083, 0.002, 3239321, a * 0.54, 1.0);
                Astral.taper(top, mid, 0.016, 0.008, k == 0 ? 15970896 : 0xCDFCFF, a, 1.55);
                Astral.taper(mid, end, 0.008, 0.0, k == 0 ? 15970896 : 0xCDFCFF, a, 1.55);
            }
        }
        Vec3 halo = base.add(0.0, 0.764, 0.0).subtract(f.scale(0.22));
        Astral.ring(halo, x, UP, 0.358, 0.012, 15970896, 0.89 * a);
        Astral.arc(halo, x, UP, 0.437, 0.15, 2.8415926535897933, 0.008, 0xCDFCFF, a * 0.85, 38);
        for (int k = -2; k <= 2; ++k) {
            Vec3 spoke = Astral.polar(x, UP, (double)k * 0.37 + 1.5707963267948966, 1.0);
            Astral.taper(halo.add(spoke.scale(0.4)), halo.add(spoke.scale(0.66 - (double)Math.abs(k) * 0.054)), 0.021, 0.0, 15970896, a, 1.4);
        }
        Astral.inlay(halo, x, UP, 0.37, 0.054, 9, (double)t * 0.54, a, 0xCDFCFF);
        Astral.kite(base.add(f.scale(0.238)).add(0.0, 0.72, 0.0), UP.scale(0.137), x.scale(0.036), 15970896, 0xFFFFD6, a);
        Vec3 root = base.add(0.0, -0.856, 0.0);
        Astral.ring(root, X, Z, 0.54, 0.012, 0xCDFCFF, 0.85 * a);
        Astral.inlay(root, X, Z, 0.57, 0.105, 8, -age * 0.024, a, 15970896);
        for (int j = 0; j < 13; ++j) {
            double u = (double)j * 2.4 + age * 0.021;
            double g = (Astral.hash(67 + j) + age * 0.024) % 1.0;
            Vec3 q = root.add(Astral.polar(X, Z, u, 0.46 + 0.24 * g)).add(0.0, 2.0 * g, 0.0);
            Astral.taper(q, q.add(0.0, 0.105, 0.0), 0.012, 0.0, 6941439, a * Math.sin(Math.PI * g), 1.8);
        }
    }

    static void fracture(Vec3 p, double r, double a, double u, int id, boolean stasis) {
        Vec3 x = Astral.right(p);
        Vec3 y = Astral.rise(p, x);
        Vec3 n = Astral.unit(eye.subtract(p), Z);
        int count = stasis ? 52 : 11;
        for (int j = 0; j < count; ++j) {
            double s = (double)id * 0.19 + (double)j;
            double ang = Astral.hash(s) * (Math.PI * 2);
            double delta = Astral.hash(s + 17.0);
            double twist = Astral.hash(s * 3.0) * 0.8 - 0.4;
            Vec3 v = Astral.polar(x, y, ang, 1.0).add(n.scale(twist));
            Vec3 side = Astral.polar(x, y, ang + 1.5707963267948966, 1.0);
            double rad = r * (stasis ? 0.67 + delta * 0.31 : 0.16 + delta * 0.84);
            double f = stasis ? 0.93 + 0.65 * u : u;
            Vec3 q = p.add(v.scale(rad * f)).add(0.0, -u * u * (stasis ? 1.15 : 0.28), 0.0);
            double size = (0.02 + 0.083 * Astral.hash(s + 45.0)) * r;
            Vec3 e = Astral.polar(v, side, twist * (1.0 + u * 7.0), size);
            Vec3 w = Astral.polar(v, side, twist * (1.0 + u * 7.0) + 1.5707963267948966, size * 0.34);
            if (stasis) {
                Astral.tri(q.add(e), q.add(w), q.subtract(e), 5340346, a * 0.64, 1.2);
                Astral.tri(q.add(e), q.subtract(w), q.subtract(e), 1189434, a * 0.67, 0.71);
                Astral.taper(q.subtract(e), q.add(w), 0.008, 0.016, j % 4 == 0 ? 15970896 : 0xCDFCFF, a, 1.65);
                Astral.taper(q.add(w), q.add(e), 0.017, 0.001, 0xFFFFD6, a, 1.57);
            }
            Astral.taper(q, q.subtract(v.scale(size * 1.74)), stasis ? 0.016 : 0.034, 0.0, j % 3 == 0 ? 15970896 : 0xCDFCFF, a, 1.86);
        }
    }

    static void crown(Vec3 p, double a, double u, int stage) {
        Vec3 x = Astral.right(p);
        Vec3 y = Astral.rise(p, x);
        Vec3 n = Astral.unit(eye.subtract(p), Z);
        for (int j = 0; j < fieldCount; ++j) {
            int o = j * 4;
            if (shapes[o] != 6.0f || !(p.distanceToSqr(eye.add((double)origins[o], (double)origins[o + 1], (double)origins[o + 2])) < (double)(origins[o + 3] * origins[o + 3]))) continue;
            Astral.star(p.add(0.0, 0.35, 0.0), 0.22, 0xCDFCFF, 0.36 * a);
            return;
        }
        double r = 2.03 + (double)stage * 0.45 + u * 0.57;
        Astral.lens(p, r, 9, a, stage, 0.17 * (double)stage + 0.16 * u, y, 12.0 * u);
        Vec3 center = p.add(0.0, 0.04, 0.0).subtract(n.scale(0.72));
        Regalia.diadem(center, x, y, r, a, u, stage);
        for (int j = -1; j <= 1; j += 2) {
            double start = 1.5707963267948966 + (double)j * 0.04;
            Astral.arc(center, x, y, r, start, (double)j * 1.31 * u, 0.019, 15970896, a, 38);
            Astral.arc(center, x, y, r * 0.96, start, (double)j * 1.51 * u, 0.009, 0xCDFCFF, a * 0.72, 38);
            Astral.arc(center, x, y, r * 1.13, start + (double)j * 0.07, (double)j * 0.72 * u, 0.007, 12281633, a * 0.9, 27);
            for (int b = 0; b < 4; ++b) {
                double ang = start + (double)j * (0.104 + 0.318 * (double)b);
                Vec3 spoke = Astral.polar(x, y, ang, r);
                Vec3 tan = Astral.polar(x, y, ang + (double)j * Math.PI / 2.0, r);
                double reveal = Astral.ease(u * 2.0 - (double)b * 0.155);
                Vec3 root = center.add(spoke);
                Vec3 tip = root.add(spoke.scale((0.27 - 0.016 * (double)b) * reveal)).add(tan.scale(0.21 * reveal));
                Vec3 mid = root.add(spoke.scale(0.112 * reveal)).add(tan.scale(0.025));
                double opacity = reveal * a;
                Astral.tri(root, mid, tip, 4728613, opacity, 1.06);
                Astral.taper(root, tip, 0.017 * r, 0.001, 15970896, opacity, 1.45);
                Astral.taper(mid, tip, 0.009 * r, 0.0, 0xCDFCFF, opacity, 1.38);
                Astral.taper(root, root.subtract(spoke.scale(0.087)), 0.012, 0.004, 15970896, opacity, 1.74);
                if (stage < 2) continue;
                Vec3 feather = tip.add(tan.scale(0.122)).add(spoke.scale(0.13 * reveal));
                Astral.taper(mid, feather, 0.046, 0.001, 12281633, opacity * 0.93, 1.48);
                Vec3 knot = mid.lerp(feather, 0.5).add(spoke.scale(0.032));
                Astral.taper(mid, knot, 0.025, 0.013, 0xFFFFD6, opacity, 1.72);
                Astral.taper(knot, feather, 0.012, 0.001, 15970896, opacity, 1.56);
                if (b % 2 != 0) continue;
                Astral.star(tip, 0.19, 0xCDFCFF, opacity);
            }
        }
        Vec3 peak = center.add(y.scale(r * 1.06));
        Astral.kite(peak, y.scale(r * 0.324 * u), x.scale(0.069 * r), 9724211, 0xFFFFD6, a);
        Astral.star(peak, r * 0.19, 15970896, a);
        if (stage > 1) {
            Astral.ring(peak, x, y, 0.122 * r, 0.009, 15970896, a * 0.9);
            Astral.inlay(peak, x, y, 0.135 * r, 0.059 * r, 6, u * 0.29, a, 0xCDFCFF);
            for (int j = 0; j < 12; ++j) {
                double v = Astral.hash(j + 12);
                double theta = Math.PI * 2 * (double)j / 12.0 + 0.17 * (double)stage;
                Vec3 point = p.add(Astral.polar(X, Z, theta, r * 0.81)).add(0.0, -0.64, 0.0);
                Astral.taper(point, point.add(0.0, r * u * v, 0.0), 0.023, 0.001, 15970896, a * 0.8, 1.76);
            }
        }
    }

    static void streak(Vec3 p, Vec3 delta, double a, double u) {
        Vec3 end = p.add(delta);
        if (end.distanceTo(eye) < 1.4) {
            crossing = Math.max(crossing, a * (1.0 - Astral.ease((u - 0.61) / 0.39)));
        }
        if (delta.length() > 13.0 || delta.length() < 0.25) {
            return;
        }
        Vec3 dir = delta.normalize();
        Vec3 x = Astral.unit(dir.cross(UP), X);
        Vec3 y = Astral.unit(x.cross(dir), UP);
        int joints = 34;
        for (int k = 0; k < 8; ++k) {
            Vec3 last = null;
            Vec3 lastSide = null;
            double lastPower = 0.0;
            for (int j = 0; j <= joints; ++j) {
                double f = u * 0.83 + (1.0 - u * 0.83) * (double)j / (double)joints;
                double l = Math.sin(Math.PI * f);
                Vec3 v = Astral.polar(x, y, (double)k * 2.4 + f * 5.0 + u * 1.69, 0.27 + 0.55 * l);
                Vec3 q = p.lerp(end, f).add(0.0, -0.86 + 0.49 * l, 0.0).add(v);
                Vec3 side = q.add(v.scale(l * 0.71));
                double power = 0.46 * a * l * Math.min(1.0, (double)j / 9.0);
                if (last != null) {
                    Astral.patch(q, last, lastSide, side, k % 2 == 0 ? 3509196 : 6941439, power, lastPower, 0.0, 0.0, 1.36);
                }
                double tail = Math.min(1.0, (double)j / 9.0);
                Astral.link(q, 0.015 * l * tail, a * tail);
                last = q;
                lastSide = side;
                lastPower = power;
            }
            Astral.weave(k % 3 == 0 ? 15970896 : 0xCDFCFF, 1.62, k % 3 == 0 ? 12281633 : 6941439, 0.045, 0.4);
        }
        if (eye.distanceTo(end) > 1.8) {
            Vec3 arrival = end.add(0.0, -0.66, 0.0);
            for (int j = 0; j < 10; ++j) {
                double angle = (double)j * (Math.PI * 2) / 10.0 + u * 0.5;
                Vec3 spoke = Astral.polar(x, y, angle, 0.58 + 0.73 * u);
                Astral.kite(arrival.add(spoke), spoke.scale(0.23), Astral.polar(x, y, angle + 1.5707963267948966, 0.061), 2508145, j % 2 == 0 ? 0xCDFCFF : 15970896, a);
                Astral.taper(arrival.add(spoke), arrival.add(spoke.scale(1.42)).subtract(dir.scale(1.8 * a)), 0.018, 0.001, 6941439, 0.77 * a, 1.7);
            }
            Regalia.wings(arrival, dir, x, a, u, false, u * 9.0);
            Astral.lens(arrival, 2.48, 11, a, u, 0.0, dir, u * 9.0);
            Astral.ring(end.add(0.0, -0.74, 0.0), x, y, u * 0.88, 0.024, 6941439, 0.82 * a);
            Astral.fracture(end.add(0.0, -0.69, 0.0), 1.26, a, u, 22, false);
        }
    }

    static void event(Trace s, Vec3 p, Vec3 dir, double elapsed, double distance) {
        MageNet.Glyph g = s.g;
        int k = g.kind();
        int id = g.id();
        int before = Lineage.parent(s.chain);
        if (k == 29 || k == 30) {
            FusionEdges.draw(g, s.chain, elapsed);
            return;
        }
        if (s.one && (k == 27 || k == 28 || k == 13)) {
            return;
        }
        if (k == 27) {
            Lineage.seal(s.chain, g.p(), g.dir().normalize(), elapsed, 10.5 + (double)s.chain.length);
            return;
        }
        if (k == 28) {
            if (before == 3 && s.chain[s.chain.length - 1] == 3) {
                return;
            }
            Vec3 axis = s.mate == null ? Z : Astral.unit(s.mate.g.dir(), Z);
            double u = elapsed / 14.5;
            if (u < 1.0) {
                Lineage.passage(s.chain, g.p(), g.p().add(g.dir()), axis, (g.flags() & 4) != 0, 0.74, u, elapsed);
            }
            return;
        }
        double life = k == 26 ? 15.0 : (k == 13 ? 12.0 : (k == 20 ? 8.8 : (k == 24 ? 16.0 : 10.0)));
        double f = Astral.clamp1(elapsed / life);
        double a = 1.0 - Astral.ease(f);
        double u = 1.0 - Math.pow(1.0 - f, 3.0);
        if (a < 0.01) {
            return;
        }
        Vec3 x = Astral.right(p);
        Vec3 y = Astral.rise(p, x);
        switch (k) {
            case 20: {
                if (strikes++ >= 12 || distance < 1.2) {
                    return;
                }
                double fall = a / (1.0 + 0.17 * (double)strikes) * (s.one ? Astral.ease((distance - 1.4) / 3.6) : 1.0);
                int held = Astral.holder(p);
                if (held >= 0) {
                    Astral.flare(held, id, fall, u);
                    return;
                }
                Vec3 impact = p.add(Astral.unit(eye.subtract(p), Z).scale(Math.min(1.14, distance * 0.138)));
                Astral.star(impact, 1.04 * (1.0 - u * 0.78), 0xFFFFD6, fall);
                Vec3 cut = Astral.polar(x, y, 0.52 + Astral.hash(id) * 1.84, 1.0);
                for (int sign : new int[]{-1, 1}) {
                    Vec3 d = cut.scale((double)sign * (0.4 + u * 1.21));
                    Astral.taper(impact, impact.add(d), 0.043 * fall, 0.0, 0xFFFFD6, fall, 1.88);
                    Astral.taper(impact, impact.add(d).add(y.scale(0.06 * (double)sign)), 0.073 * fall, 0.0, 15970896, fall * 0.48, 1.5);
                }
                if (strikes <= 4) {
                    Astral.fracture(impact, 1.88, fall, u, id, false);
                }
                if (strikes > 2) break;
                Astral.lens(p, 2.2, 8, fall, u, -0.52 - Astral.hash(id) * 1.84, dir, elapsed);
                break;
            }
            case 24: {
                double was = crossing;
                Astral.streak(p, g.dir(), a, u);
                if (!(crossing > was)) break;
                passing = before;
                passWhole = g.whole();
                passGold = gilded;
                break;
            }
            case 26: {
                Astral.lens(p, 5.0, 7, a, u, 0.0, UP, elapsed);
                Astral.fracture(p, 5.0, a, u, id, true);
                for (int j = 0; j < 6; ++j) {
                    double angle = (double)j * (Math.PI * 2) / 6.0 + 0.16 * u;
                    Astral.arc(p, x, y, 4.38 + u * 2.78, angle, 0.69, 0.014 + 0.025 * (1.0 - u), j % 2 == 0 ? 0xCDFCFF : 15970896, a * 0.91, 18);
                }
                break;
            }
            case 13: {
                if (distance < 2.25 || before != 0 && before != 3) break;
                Astral.crown(p, a, u, g.stage());
                break;
            }
            case 11: {
                if (!(distance > 2.0)) break;
                Astral.star(p, 0.62 * a, 0xCDFCFF, a);
                break;
            }
            case 25: {
                if (distance < 1.5) {
                    crossing = Math.max(crossing, a);
                    break;
                }
                Astral.fracture(p, 1.85, a, u, id, false);
                break;
            }
            case 12: 
            case 15: 
            case 16: {
                if (!(distance > 2.0)) break;
                Astral.star(p, a * 0.81, 0xCDFCFF, a);
            }
        }
    }

    static void render(Trace s) {
        gilded = s.g.overloaded();
        try {
            if (s.g.kind() == 31) {
                Figure.draw(s, Figure.yields(s));
            } else {
                Astral.drawTrace(s);
            }
        }
        finally {
            gilded = false;
        }
    }

    private static void drawTrace(Trace s) {
        MageNet.Glyph g = s.g;
        double elapsed = Math.max(0.0, (double)(now - s.received) * 2.0E-8);
        double off = s.gone ? Math.max(0.001, (double)(now - s.retired) * 2.0E-8) : 0.0;
        double dt = Astral.clamp1(elapsed);
        Vec3 p = s.prior.lerp(g.p(), dt);
        Vec3 dir = Astral.unit(s.prevDir.lerp(g.dir(), dt), Z);
        double distance = p.distanceTo(eye);
        if (distance > 112.0) {
            return;
        }
        if (g.kind() >= 32 && g.kind() <= 35) {
            Mantle.draw(s, p, elapsed, off);
            return;
        }
        if (g.kind() >= 10) {
            int before = Lineage.parent(s.chain);
            if (s.one) {
                Figure.dress(g.whole(), 0.8);
            } else if (before != 0 && g.kind() < 27 && !Lineage.pure(s.chain)) {
                Astral.wash(before, 0.5);
            }
            Astral.event(s, p, dir, elapsed, distance);
            Astral.wash(0, 0.0);
            return;
        }
        if (distance < 0.12) {
            return;
        }
        double age = (double)(g.age() - 1) + Math.min(4.0, elapsed);
        double a = 1.0 - Astral.ease(off / 5.5);
        if (g.kind() == 2) {
            a *= Astral.ease((age + 1.0) / 2.0);
        } else if (g.kind() != 1 && g.kind() != 3) {
            a *= Astral.ease((age + 1.0) / 3.5) * Astral.ease(((double)(g.left() + 1) - Math.min(4.0, elapsed)) / 5.0);
        }
        if (a < 0.009) {
            return;
        }
        boolean held = (g.flags() & 3) != 0;
        int[] c = s.chain;
        if (s.one) {
            Figure.dress(g.whole(), g.kind() == 3 ? 0.62 : 0.8);
        } else if (c.length > 1 && !Lineage.pure(c)) {
            Astral.wash(Lineage.parent(c), g.kind() == 3 ? 0.3 : 0.52);
        }
        switch (g.kind()) {
            case 1: {
                Astral.slash(s, p, dir, g.size(), s.one ? a * Math.max(0.15, Astral.ease((distance - 1.8) / 4.2)) : a, (g.flags() & 4) != 0, age, off);
                break;
            }
            case 2: {
                Astral.gravity(s, p, dir, g.size(), a, age, (double)(g.left() + 1) - Math.min(4.0, elapsed), off);
                break;
            }
            case 3: {
                double weight = Astral.clamp1((double)(blades - 6) / 26.0);
                exposure = (float)((1.0 - 0.32 * weight) * (g.stage() == 0 ? 0.95 : 0.72 + 0.19 * Astral.hash((double)g.id() + 3.0)));
                Astral.sword(s, p, dir, a, g.stage(), held, distance, age, off);
                exposure = 1.0f;
                break;
            }
            case 4: {
                Astral.phantom(p, dir, a * Astral.ease((double)g.left() / 13.0), age, s.one);
                break;
            }
            case 5: {
                Astral.portal(s, p, dir, g.size(), a, (g.flags() & 8) != 0, age, g.flags(), s.one);
                break;
            }
            case 6: {
                Astral.stasis(p, g.size(), a, age, !s.one ? 0 : (g.stage() == Lineage.chain(g.whole()).length - 1 ? 1 : 2));
            }
        }
        Astral.wash(0, 0.0);
        if (!s.one && g.kind() != 1 && g.kind() != 3) {
            Lineage.rings(c, p, dir, g.size(), a, age);
        }
    }

    static {
        origins = new float[48];
        planes = new float[48];
        transform = new float[16];
        epoch = System.nanoTime();
        objects = new LinkedHashMap<Integer, Trace>();
        lenses = new float[48];
        shapes = new float[48];
        masses = new float[16];
        extras = new float[48];
        lows = new float[16];
        highs = new float[16];
        cores = new float[24];
        coreLows = new float[24];
        coreHighs = new float[24];
        nearLow = new float[4];
        nearHigh = new float[4];
        washes = new float[48];
        dyed = -1;
        bound = new int[4];
        reach = new double[4];
        mesh = BufferUtils.createFloatBuffer((int)2030000);
        shy = 1.6;
        exposure = 1.0f;
        line = new Vec3[128];
        wide = new double[128];
        veil = new double[128];
    }

    static final class Trace {
        MageNet.Glyph g;
        Vec3 prior;
        Vec3 prevDir;
        Vec3 wake;
        Vec3 wakeAxis;
        long cutTime;
        long received;
        long born = System.nanoTime();
        int tick;
        boolean gone;
        final Vec3[] trail = new Vec3[6];
        int samples;
        long retired;
        long eased = System.nanoTime();
        int[] chain = new int[0];
        boolean one;
        Figure.Body body;
        Trace mate;
        double outline;
        double room;
        double framed;
        final double[] depth = new double[]{0.8, 0.8, 0.8};
        Vec3 low;
        Vec3 high;

        Trace(MageNet.Glyph glyph, int now) {
            this.prior = glyph.p();
            this.prevDir = glyph.dir();
            this.update(glyph, now);
        }

        void update(MageNet.Glyph glyph, int now) {
            if (this.g != null) {
                double dist = this.g.p().distanceTo(glyph.p());
                boolean cut = dist > 4.5;
                this.prior = cut ? glyph.p() : this.g.p();
                Vec3 vec3 = this.prevDir = cut ? glyph.dir() : this.g.dir();
                if (cut) {
                    this.samples = 0;
                } else if ((glyph.kind() == 3 || glyph.kind() == 1) && dist > 0.02) {
                    System.arraycopy(this.trail, 0, this.trail, 1, Math.min(this.samples, this.trail.length - 1));
                    this.trail[0] = this.prior;
                    this.samples = Math.min(this.trail.length, this.samples + 1);
                }
            }
            this.received = System.nanoTime();
            if (this.g == null || this.g.line() != glyph.line()) {
                this.chain = Lineage.chain(glyph.line());
            }
            this.one = Figure.one(glyph.whole());
            this.g = glyph;
            this.tick = now;
            this.gone = false;
        }
    }
}

