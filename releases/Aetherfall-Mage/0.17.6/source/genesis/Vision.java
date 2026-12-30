/*
 * Decompiled with CFR 0.152.
 */
package genesis;

import com.mojang.blaze3d.opengl.GlTexture;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.textures.GpuTexture;
import genesis.Fracture;
import genesis.Rite;
import genesis.Studio;
import genesis.Vow;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.lang.ref.Reference;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL33C;

final class Vision {
    static final ArrayList<Part> parts = new ArrayList();
    static final Map<String, Part> byName = new HashMap<String, Part>();
    static int vao;
    static int vbo;
    static int fb;
    static int output;
    static int hdr;
    static int ink;
    static int w;
    static int h;
    static int ms;
    static int msColor;
    static int msDepth;
    static int depthTex;
    static int warp;
    static int hole;
    static int sky;
    static int mesh;
    static int lens;
    static int program;
    static int modelLoc;
    static int gainLoc;
    static int kindLoc;
    static boolean zeroToOne;
    static boolean logged;
    static long recent;
    static final Vector3f aperture;
    static final float[] flo;
    static final Map<Integer, Map<String, Integer>> locations;
    static final Path workshop;
    static final Vector3f CENTER;
    static final Map<String, Vector3f[]> seeds;
    private static final float[] BITE;
    static final float SPEED = 0.76f;

    Vision() {
    }

    static void release() {
        if (hdr == 0) {
            return;
        }
        GL33C.glDeleteFramebuffers((int)fb);
        GL33C.glDeleteFramebuffers((int)ms);
        GL33C.glDeleteRenderbuffers((int)msColor);
        GL33C.glDeleteRenderbuffers((int)msDepth);
        GL33C.glDeleteTextures((int)hdr);
        GL33C.glDeleteTextures((int)warp);
        GL33C.glDeleteTextures((int)depthTex);
        Fracture.release();
        h = 0;
        w = 0;
        depthTex = 0;
        warp = 0;
        hdr = 0;
        fb = GL33C.glGenFramebuffers();
        ms = GL33C.glGenFramebuffers();
        msColor = GL33C.glGenRenderbuffers();
        msDepth = GL33C.glGenRenderbuffers();
    }

    static int loc(String name) {
        return locations.computeIfAbsent(program, k -> new HashMap()).computeIfAbsent(name, k -> GL33C.glGetUniformLocation((int)program, (CharSequence)k));
    }

    static void i(String n, int v) {
        GL33C.glUniform1i((int)Vision.loc(n), (int)v);
    }

    static void f(String n, float v) {
        GL33C.glUniform1f((int)Vision.loc(n), (float)v);
    }

    static void vec(String n, Vector3f v) {
        GL33C.glUniform3f((int)Vision.loc(n), (float)v.x, (float)v.y, (float)v.z);
    }

    static void mat(String n, Matrix4f m) {
        GL33C.glUniformMatrix4fv((int)Vision.loc(n), (boolean)false, (float[])m.get(flo));
    }

    static byte[] bytes(String file) throws IOException {
        if (workshop != null && Files.isRegularFile(workshop.resolve(file), new LinkOption[0])) {
            return Files.readAllBytes(workshop.resolve(file));
        }
        try (InputStream in = Vision.class.getResourceAsStream("/assets/aetherfall/genesis/" + file);){
            if (in == null) {
                throw new FileNotFoundException(file);
            }
            byte[] byArray = in.readAllBytes();
            return byArray;
        }
    }

    static int shader(int type, String file) throws IOException {
        int s = GL33C.glCreateShader((int)type);
        String code = new String(Vision.bytes(file), StandardCharsets.UTF_8);
        if (code.contains("//PORTAL")) {
            code = code.replace("//PORTAL", new String(Vision.bytes("rift.glsl"), StandardCharsets.UTF_8));
        }
        GL33C.glShaderSource((int)s, (CharSequence)code.replace("//CUES", "const float TEAR=4.85,IGNITE=5.9,CRACK=8.9,POINT=10.3,BANG=11.0;\n"));
        GL33C.glCompileShader((int)s);
        if (GL33C.glGetShaderi((int)s, (int)35713) == 0) {
            throw new IOException(file + " shader error " + GL33C.glGetShaderInfoLog((int)s));
        }
        return s;
    }

    static int compile(String vertex, String frag) throws IOException {
        int p = GL33C.glCreateProgram();
        int a = Vision.shader(35633, vertex);
        int b = Vision.shader(35632, frag);
        GL33C.glAttachShader((int)p, (int)a);
        GL33C.glAttachShader((int)p, (int)b);
        GL33C.glLinkProgram((int)p);
        GL33C.glDeleteShader((int)a);
        GL33C.glDeleteShader((int)b);
        if (GL33C.glGetProgrami((int)p, (int)35714) == 0) {
            throw new IOException(GL33C.glGetProgramInfoLog((int)p));
        }
        return p;
    }

    static void reload() {
        if (vao == 0) {
            return;
        }
        Vision.release();
        Fracture.unload();
        for (int p : new int[]{sky, mesh, lens, hole}) {
            GL33C.glDeleteProgram((int)p);
        }
        GL33C.glDeleteVertexArrays((int)vao);
        GL33C.glDeleteBuffers((int)vbo);
        GL33C.glDeleteTextures((int)ink);
        GL33C.glDeleteFramebuffers((int)fb);
        GL33C.glDeleteFramebuffers((int)output);
        GL33C.glDeleteFramebuffers((int)ms);
        GL33C.glDeleteRenderbuffers((int)msColor);
        GL33C.glDeleteRenderbuffers((int)msDepth);
        parts.clear();
        byName.clear();
        seeds.clear();
        locations.clear();
        vao = 0;
    }

    static void initialize() throws IOException {
        Vow.load();
        Fracture.load();
        sky = Vision.compile("quad.vert", "sky.frag");
        mesh = Vision.compile("metal.vert", "metal.frag");
        lens = Vision.compile("quad.vert", "lens.frag");
        hole = Vision.compile("quad.vert", "hole.frag");
        byte[] data = Vision.bytes("temple.bin");
        ByteBuffer b = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        ByteBuffer vertices = BufferUtils.createByteBuffer((int)data.length);
        int count = b.getInt();
        for (int j = 0; j < count; ++j) {
            byte[] name = new byte[32];
            b.get(name);
            Part part = new Part(new String(name, StandardCharsets.US_ASCII).trim(), b.getInt(), new Vector3f(b.getFloat(), b.getFloat(), b.getFloat()), vertices.position() / 40, b.getInt());
            if (!part.name.equals("rock")) {
                Vision.soften(b, b.position(), part.count);
            }
            if (j == 0 || part.parent >= 0) {
                Vector3f[] g = new Vector3f[Math.max(18, part.count / 346)];
                for (int k = 0; k < g.length; ++k) {
                    int a = b.position() + 40 * (int)((long)(k + 29) * 2654435761L % (long)part.count);
                    g[k] = new Vector3f(b.getFloat(a), b.getFloat(a + 4), b.getFloat(a + 8));
                }
                seeds.put(part.name, g);
            }
            vertices.put(data, b.position(), part.count * 40);
            b.position(b.position() + part.count * 40);
            parts.add(part);
            byName.put(part.name, part);
        }
        vertices.flip();
        vao = GL33C.glGenVertexArrays();
        GL33C.glBindVertexArray((int)vao);
        vbo = GL33C.glGenBuffers();
        GL33C.glBindBuffer((int)34962, (int)vbo);
        GL33C.glBufferData((int)34962, (ByteBuffer)vertices, (int)35044);
        Reference.reachabilityFence(vertices);
        for (int a = 0; a < 3; ++a) {
            GL33C.glEnableVertexAttribArray((int)a);
            GL33C.glVertexAttribPointer((int)a, (int)(a == 2 ? 4 : 3), (int)5126, (boolean)false, (int)40, (long)((long)a * 12L));
        }
        BufferedImage img = ImageIO.read(new ByteArrayInputStream(Vision.bytes("firmament.png")));
        int iw = img.getWidth();
        int ih = img.getHeight();
        ByteBuffer texels = BufferUtils.createByteBuffer((int)(iw * ih * 4)).order(ByteOrder.BIG_ENDIAN);
        for (int rgb : img.getRGB(0, 0, iw, ih, null, 0, iw)) {
            texels.putInt(rgb << 8 | 0xFF);
        }
        ink = GL33C.glGenTextures();
        Vision.bind(2, ink);
        int row = GL33C.glGetInteger((int)3314);
        int sp = GL33C.glGetInteger((int)3316);
        int sr = GL33C.glGetInteger((int)3315);
        GL33C.glPixelStorei((int)3314, (int)0);
        GL33C.glPixelStorei((int)3316, (int)0);
        GL33C.glPixelStorei((int)3315, (int)0);
        GL33C.glTexImage2D((int)3553, (int)0, (int)32856, (int)iw, (int)ih, (int)0, (int)6408, (int)5121, (ByteBuffer)texels.flip());
        Reference.reachabilityFence(texels);
        GL33C.glPixelStorei((int)3314, (int)row);
        GL33C.glPixelStorei((int)3316, (int)sp);
        GL33C.glPixelStorei((int)3315, (int)sr);
        System.out.println("[GENESIS] texture stride " + row + " skip " + sp + "," + sr);
        GL33C.glGenerateMipmap((int)3553);
        GL33C.glTexParameteri((int)3553, (int)10241, (int)9987);
        fb = GL33C.glGenFramebuffers();
        output = GL33C.glGenFramebuffers();
        ms = GL33C.glGenFramebuffers();
        msColor = GL33C.glGenRenderbuffers();
        msDepth = GL33C.glGenRenderbuffers();
        h = 4;
        w = 4;
        int tiny = Vision.plate();
        h = 0;
        w = 0;
        GL33C.glBindFramebuffer((int)36009, (int)output);
        Vision.attach(36064, tiny);
        GL33C.glViewport((int)0, (int)0, (int)4, (int)4);
        for (int p : new int[]{hole, lens, sky, mesh}) {
            GL33C.glUseProgram((int)p);
            GL33C.glDrawArrays((int)4, (int)0, (int)3);
        }
        Vision.attach(36064, 0);
        GL33C.glDeleteTextures((int)tiny);
        Rite.smooth = Rite.smooth && GL33C.glGetInteger((int)36183) >= 4;
        zeroToOne = GL.getCapabilities().GL_ARB_clip_control && GL33C.glGetInteger((int)37725) == 37727;
        System.out.println("[GENESIS] " + GL33C.glGetString((int)7937) + " mesh=" + vertices.limit() / 120 + " tris z01=" + zeroToOne);
    }

    static void soften(ByteBuffer b, int start, int count) {
        int v;
        long[] keys = new long[count];
        float[] n = new float[count * 3];
        HashMap<Long, int[]> shared = new HashMap<Long, int[]>(count);
        for (v = 0; v < count; ++v) {
            int o = start + v * 40;
            long k = (long)b.getInt(o) * -7046029254386353131L;
            k = (k ^ k >>> 29 ^ (long)b.getInt(o + 4)) * -4658895280553007687L;
            keys[v] = k = (k ^ k >>> 31 ^ (long)b.getInt(o + 8)) * -7723592293110705685L;
            for (int a = 0; a < 3; ++a) {
                n[v * 3 + a] = b.getFloat(o + 12 + a * 4);
            }
            int[] list = (int[])shared.get(k);
            if (list == null) {
                list = new int[]{1, v, 0, 0, 0, 0, 0};
            } else {
                if (list[0] + 1 == list.length) {
                    list = Arrays.copyOf(list, list.length * 2);
                }
                list[0] = list[0] + 1;
                list[list[0]] = v;
            }
            shared.put(k, list);
        }
        for (v = 0; v < count; ++v) {
            float x = 0.0f;
            float y = 0.0f;
            float z = 0.0f;
            float nx = n[v * 3];
            float ny = n[v * 3 + 1];
            float nz = n[v * 3 + 2];
            int[] list = (int[])shared.get(keys[v]);
            for (int j = 1; j <= list[0]; ++j) {
                int q = list[j] * 3;
                if (!(nx * n[q] + ny * n[q + 1] + nz * n[q + 2] > 0.55f)) continue;
                x += n[q];
                y += n[q + 1];
                z += n[q + 2];
            }
            float l = (float)Math.sqrt(x * x + y * y + z * z);
            if (l < 1.0E-6f) continue;
            int o = start + v * 40 + 12;
            b.putFloat(o, x / l);
            b.putFloat(o + 4, y / l);
            b.putFloat(o + 8, z / l);
        }
    }

    static void bind(int slot, int id) {
        GL33C.glActiveTexture((int)(33984 + slot));
        GL33C.glBindTexture((int)3553, (int)id);
    }

    static void attach(int attachment, int tex) {
        GL33C.glFramebufferTexture2D((int)36009, (int)attachment, (int)3553, (int)tex, (int)0);
    }

    static int plate() {
        int id = GL33C.glGenTextures();
        Vision.bind(0, id);
        GL33C.glTexImage2D((int)3553, (int)0, (int)34842, (int)w, (int)h, (int)0, (int)6408, (int)5126, (long)0L);
        GL33C.glTexParameteri((int)3553, (int)10241, (int)9987);
        GL33C.glTexParameteri((int)3553, (int)10240, (int)9729);
        GL33C.glTexParameteri((int)3553, (int)10242, (int)33071);
        GL33C.glTexParameteri((int)3553, (int)10243, (int)33071);
        GL33C.glTexParameteri((int)3553, (int)33085, (int)6);
        GL33C.glGenerateMipmap((int)3553);
        return id;
    }

    static void target(int width, int height) {
        if (w == width && h == height) {
            return;
        }
        w = width;
        h = height;
        if (hdr != 0) {
            GL33C.glDeleteTextures((int)hdr);
            GL33C.glDeleteTextures((int)warp);
            GL33C.glDeleteTextures((int)depthTex);
            Fracture.release();
        }
        depthTex = GL33C.glGenTextures();
        Vision.bind(0, depthTex);
        GL33C.glTexImage2D((int)3553, (int)0, (int)36012, (int)w, (int)h, (int)0, (int)6402, (int)5126, (long)0L);
        GL33C.glTexParameteri((int)3553, (int)10241, (int)9728);
        GL33C.glTexParameteri((int)3553, (int)10240, (int)9728);
        GL33C.glTexParameteri((int)3553, (int)33085, (int)0);
        warp = Vision.plate();
        hdr = Vision.plate();
        Vision.attach(36064, hdr);
        if (Rite.smooth) {
            GL33C.glBindFramebuffer((int)36009, (int)ms);
            int original = GL33C.glGetInteger((int)36007);
            GL33C.glBindRenderbuffer((int)36161, (int)msColor);
            GL33C.glRenderbufferStorageMultisample((int)36161, (int)4, (int)34842, (int)w, (int)h);
            GL33C.glFramebufferRenderbuffer((int)36009, (int)36064, (int)36161, (int)msColor);
            GL33C.glBindRenderbuffer((int)36161, (int)msDepth);
            GL33C.glRenderbufferStorageMultisample((int)36161, (int)4, (int)36012, (int)w, (int)h);
            GL33C.glFramebufferRenderbuffer((int)36009, (int)36096, (int)36161, (int)msDepth);
            GL33C.glBindRenderbuffer((int)36161, (int)original);
            Rite.smooth = GL33C.glCheckFramebufferStatus((int)36009) == 36053;
            GL33C.glBindFramebuffer((int)36009, (int)fb);
        }
        System.out.println("[GENESIS] MSAA4 " + Rite.smooth);
    }

    static void use(int p, float time) {
        program = p;
        GL33C.glUseProgram((int)program);
        Vision.f("t", time);
        Vision.i("soft", Rite.soft ? 1 : 0);
        Vision.i("ink", 2);
    }

    static Matrix4f local(CameraRenderState cam, Rite.Cast c) {
        Vec3 offset = c.origin.subtract(cam.pos);
        return new Matrix4f().translation((float)offset.x, (float)offset.y, (float)offset.z).rotateY((float)(-Math.toRadians(c.yaw))).rotateX(-1.5707964f);
    }

    static Vector3f project(Matrix4f clip, Vector3f p, float radius) {
        Vector4f u = new Vector4f((Vector3fc)p, 1.0f).mul((Matrix4fc)clip);
        return new Vector3f(u.x / u.w * 0.5f + 0.5f, u.y / u.w * 0.5f + 0.5f, u.w <= 0.001f ? -1.0f : radius / u.w);
    }

    static float surge(Rite.Cast c) {
        return c.radius * (float)Math.pow(Math.clamp((c.time - 11.0f) / 1.75f, 0.0f, 1.0f), 0.78);
    }

    static float swallowed(float t) {
        return t < 10.3f ? Vow.smooth(t, 20) : (t < 11.0f ? 1.0f : 1.0f - Rite.ease(11.1, 12.15, t));
    }

    static Vector3f well(float t) {
        return Vow.point(t, 3, new Vector3f());
    }

    static Vector3f sun(float t) {
        return Vision.well(t).lerp((Vector3fc)CENTER, Vision.swallowed(t));
    }

    static float solar(float t) {
        return t < 10.3f ? Vow.smooth(t, 6) * (1.0f - Vision.swallowed(t)) : 0.0f;
    }

    static float glimpse(float t, Vector3f eye) {
        if (eye.y >= 36.0f || Vision.aperture.y <= 36.0f) {
            return 1.0f;
        }
        float k = (36.0f - eye.y) / (Vision.aperture.y - eye.y);
        float x = eye.x + (Vision.aperture.x - eye.x) * k;
        float z = eye.z + (Vision.aperture.z - eye.z) * k;
        return Rite.ease(11.0, 17.0, Math.abs(z - Vow.sample(t, 1))) * Rite.ease(11.0, 17.0, Math.abs(z - Vow.sample(t, 2))) * (1.0f - Rite.ease(0.45, 0.8, Math.abs(x) / Vow.sample(t, 0)));
    }

    static void paint(GameRenderer r, Rite.Cast c, Collection<Rite.Cast> all, Matrix4f projection) throws IOException {
        GlTexture color;
        GpuTexture gpuTexture;
        RenderTarget main;
        block21: {
            block20: {
                main = r.mainRenderTarget();
                gpuTexture = main.getColorTexture();
                if (!(gpuTexture instanceof GlTexture)) break block20;
                color = (GlTexture)gpuTexture;
                gpuTexture = main.getDepthTexture();
                if (gpuTexture instanceof GlTexture) break block21;
            }
            if (!logged) {
                System.err.println("[GENESIS] OpenGL is required for the effect");
            }
            logged = true;
            return;
        }
        GlTexture depth = (GlTexture)gpuTexture;
        try (State ignored = new State();){
            if (vao == 0) {
                Vision.initialize();
            }
            GL33C.glBindFramebuffer((int)36009, (int)fb);
            Vision.target(main.width, main.height);
            GL33C.glBindVertexArray((int)vao);
            GL33C.glViewport((int)0, (int)0, (int)w, (int)h);
            Vision.bind(0, color.glId());
            Vision.bind(1, depth.glId());
            Vision.bind(2, ink);
            CameraRenderState cam = r.gameRenderState().levelRenderState.cameraRenderState;
            Matrix4f vp = new Matrix4f((Matrix4fc)projection).mul((Matrix4fc)cam.viewRotationMatrix);
            Matrix4f frame = Vision.local(cam, c);
            Matrix4f clip = new Matrix4f((Matrix4fc)vp).mul((Matrix4fc)frame);
            Vector3f eye = new Matrix4f((Matrix4fc)frame).invert().getTranslation(new Vector3f());
            float t = c.time;
            if (Rite.smooth) {
                GL33C.glBindFramebuffer((int)36009, (int)ms);
                GL33C.glEnable((int)32925);
            } else {
                Vision.attach(36096, depthTex);
            }
            GL33C.glEnable((int)2929);
            GL33C.glDepthMask((boolean)true);
            GL33C.glDepthFunc((int)519);
            Vision.use(sky, t);
            Vision.i("heroLayer", c.mine() && (Rite.isolated || Rite.maskRain()) ? 1 : 0);
            Vow.gate(t);
            Vision.vec("eye", eye);
            Vision.mat("inverseClip", new Matrix4f((Matrix4fc)clip).invert());
            Vision.f("limit", c.radius);
            Vision.i("original", 0);
            Vision.i("depthMap", 1);
            GL33C.glDrawArrays((int)4, (int)0, (int)3);
            Vision.bind(1, 0);
            GL33C.glEnable((int)2929);
            GL33C.glDepthFunc((int)518);
            GL33C.glDepthMask((boolean)true);
            Studio.probe("sky");
            Vision.use(mesh, t);
            Vision.i("remap", zeroToOne ? 0 : 1);
            modelLoc = Vision.loc("model");
            gainLoc = Vision.loc("gain");
            kindLoc = Vision.loc("kind");
            for (Rite.Cast cast : all) {
                Matrix4f space = Vision.local(cam, cast);
                Vision.mat("clip", new Matrix4f((Matrix4fc)vp).mul((Matrix4fc)space));
                Vector3f pos = space.invert().getTranslation(new Vector3f());
                Vision.vec("eye", pos);
                Vision.f("t", cast.time);
                Vision.stage(cast, pos, cast == c);
            }
            GL33C.glDisable((int)2929);
            if (Rite.smooth) {
                boolean near;
                GL33C.glBindFramebuffer((int)36008, (int)ms);
                GL33C.glBindFramebuffer((int)36009, (int)fb);
                boolean bl = near = Vision.solar(t) > 0.3f;
                if (near) {
                    Vision.attach(36096, depthTex);
                }
                GL33C.glBlitFramebuffer((int)0, (int)0, (int)w, (int)h, (int)0, (int)0, (int)w, (int)h, (int)(0x4000 | (near ? 256 : 0)), (int)9728);
            }
            Studio.probe("scene");
            Vision.attach(36096, 0);
            GL33C.glDepthMask((boolean)false);
            GL33C.glBindFramebuffer((int)36009, (int)output);
            int image = hdr;
            if (Vision.solar(t) > 0.3f) {
                Vision.attach(36064, warp);
                Vision.bind(0, hdr);
                Vision.bind(1, depthTex);
                Vision.use(hole, t);
                Vision.i("hdr", 0);
                Vision.i("depthMap", 1);
                Vision.mat("clip", clip);
                Vision.mat("inverseClip", new Matrix4f((Matrix4fc)clip).invert());
                Vision.vec("eye", eye);
                Vision.vec("hole", Vision.sun(t));
                Vision.vec("axis", Vow.point(t, 16, new Vector3f()).normalize());
                Vision.f("solar", Vision.solar(t));
                Vision.f("spread", Rite.ease(6.15f, 8.000000095367431, t));
                Vision.f("pixel", 2.0f / (cam.projectionMatrix.m11() * (float)h));
                Vision.f("turn", Vow.smooth(t, 19) * 0.76f);
                Vision.f("haste", (Vow.smooth(t + 0.02f, 19) - Vow.smooth(t - 0.02f, 19)) * 25.0f * 0.76f);
                GL33C.glDrawArrays((int)4, (int)0, (int)3);
                Vision.bind(1, 0);
                image = warp;
            }
            float px = 0.5f * cam.projectionMatrix.m11();
            Vector3f pit = Vision.project(clip, Vision.sun(t), Vision.solar(t) * px);
            boolean torn = Fracture.draw(c, pit);
            Studio.probe("crack");
            Vision.attach(36064, color.glId());
            Vision.bind(0, image);
            GL33C.glGenerateMipmap((int)3553);
            Vision.use(lens, t);
            Vision.i("hdr", 0);
            Vision.f("aspect", (float)w / (float)h);
            Vision.i("field", 3);
            Vision.i("torn", torn ? 1 : 0);
            if (torn) {
                GL33C.glUniform2f((int)Vision.loc("origin"), (float)Fracture.origin.x, (float)Fracture.origin.y);
            }
            Vision.vec("focus", Vision.project(clip, t < 10.3f ? Vision.sun(t) : CENTER, px));
            Vision.vec("visor", Vision.project(clip, aperture, px));
            Vision.vec("eclipse", pit);
            Vision.f("seen", Vision.glimpse(t, eye));
            Vision.mat("inverseClip", new Matrix4f((Matrix4fc)clip).invert());
            Vision.vec("eye", eye);
            Vision.vec("core", CENTER);
            Vision.f("shell", Vision.surge(c));
            GL33C.glDrawArrays((int)4, (int)0, (int)3);
            Studio.probe("lens");
            Vision.attach(36064, 0);
            if (!logged) {
                System.out.printf("[GENESIS] target %dx%d GL status=%x%n", w, h, GL33C.glGetError());
                logged = true;
            }
        }
    }

    static void draw(String name, Matrix4f m, float strength, int kind) {
        if (strength < 0.002f) {
            return;
        }
        Part p = byName.get(name);
        GL33C.glUniformMatrix4fv((int)modelLoc, (boolean)false, (float[])m.get(flo));
        GL33C.glUniform1f((int)gainLoc, (float)strength);
        GL33C.glUniform1i((int)kindLoc, (int)kind);
        GL33C.glDrawArrays((int)4, (int)p.first, (int)p.count);
    }

    static float sn(double x) {
        return (float)Math.sin(x);
    }

    static float cs(double x) {
        return (float)Math.cos(x);
    }

    static Matrix4f at(float x, float y, float z) {
        return new Matrix4f().translation(x, y, z);
    }

    static void hand(Rite.Cast c, float dist) {
        float pulse;
        float t = c.time;
        float show = Rite.ease(1.56, 2.64, t) - Rite.ease(9.45, 10.1, t);
        if (show + (pulse = Rite.ease(11.01, 11.22, t) - Rite.ease(11.25, 12.370000000000001, t)) < 0.002f || dist > 58.0f) {
            return;
        }
        float lock = Rite.ease(5.9f, 7.6, t) - Rite.ease(9.35, 10.0, t);
        float tiny = 0.375f * show + 0.57f * pulse;
        float recoil = Rite.ease(8.9f, 9.199999618530274, t) - Rite.ease(9.249999618530273, 10.0, t);
        Matrix4f palm = Vision.at(-0.35f, -1.46f, 4.69f - 0.5f * (1.0f - Rite.ease(1.5, 3.3, t)));
        Matrix4f armature = new Matrix4f((Matrix4fc)palm).rotateY(0.18f * t + 0.75f * Vision.swallowed(t));
        Vision.draw("cipher", new Matrix4f((Matrix4fc)armature).scale(tiny), 0.69f * show + 0.38f * pulse, 0);
        if (lock > 0.001f) {
            Vision.draw("sun", new Matrix4f((Matrix4fc)palm).scale(0.095f * lock), 0.96f, 1);
            Vision.draw("disk", new Matrix4f((Matrix4fc)palm).rotateY(-0.27f).rotateX(0.29f).rotateZ(t * 1.8f).scale(0.113f * lock), 0.54f * lock, 0);
            for (int j = 0; j < 3; ++j) {
                float phase = (float)j * 1.047198f;
                Vision.draw("orbit", new Matrix4f((Matrix4fc)palm).rotateY(0.12f * t + 0.62f * Vision.cs(phase) * lock).rotateX((0.48f + phase) * lock).rotateZ(t * 0.32f + (float)j).scale((0.272f + 0.05f * (float)j) * lock), lock * 0.53f, 0);
            }
        }
        if (dist < 16.0f && show > 0.01f) {
            for (int side : new int[]{-1, 1}) {
                Matrix4f s = new Matrix4f((Matrix4fc)palm).translate(0.76f * (float)side * show, -0.13f, -0.145f + 0.09f * recoil).rotateZ((float)(-side) * 0.38f);
                Vision.draw("cipher", s.rotateY(-0.35f * t * (float)side).scale(0.17f * show), 0.46f * show, 0);
                for (int k = 0; k < 4; ++k) {
                    float u = ((float)k + 0.45f) * 0.25f;
                    Vision.draw("relic", new Matrix4f((Matrix4fc)palm).translate((0.42f + 0.146f * u) * (float)side * show, -0.11f * u, -0.145f * u).rotateY((float)side * 1.24f).rotateZ(t).scale(0.018f * show), 0.62f * show, 0);
                }
            }
        }
    }

    static void shed(Part p, Matrix4f m, float gone, int lod) {
        Vector3f[] grains = seeds.get(p.name);
        if (grains == null || gone <= 0.0f) {
            return;
        }
        Vision.f("dissolve", 0.0f);
        Vision.f("reveal", 1.0f);
        for (int j = 0; j < grains.length; j += lod == 2 ? 3 : 1) {
            Vector3f s = grains[j];
            float phase = 0.11f + 0.59f * s.z / 197.0f + 0.09f * Vision.sn(s.x * 0.12f) + 0.052f * Vision.cs((double)j * 17.1);
            float a = (gone - phase) / 0.315f;
            if (a <= 0.0f || a >= 1.0f) continue;
            float size = (0.67f + 0.53f * Vision.cs((double)j * 4.21)) * Vision.sn(Math.PI * (double)a);
            Matrix4f q = new Matrix4f((Matrix4fc)m).translate((Vector3fc)s).translate(a * (0.13f * s.x + 6.0f * Vision.sn(j * 4)), a * 16.0f * Vision.cs(j), a * (28.0f + 13.0f * Vision.cs((double)j * 3.4))).rotateY((float)j * 0.841f + a * 3.0f).rotateZ((float)j * 2.67f + a).scale(size, size, 1.83f * size);
            Vision.draw("relic", q, 1.4f * (1.0f - a), 0);
        }
        Vision.f("dissolve", gone);
    }

    static void chips(float t) {
        float gap = Vow.sample(t, 0);
        for (int k = 0; k < BITE.length; ++k) {
            float s = t - BITE[k];
            if (s <= 0.0f || s > 1.15f) continue;
            for (int j = 0; j < 15; ++j) {
                int side = k == 0 ? 1 : (k == 1 || k == 2 ? -1 : (j & 1) * 2 - 1);
                float a = Vision.sn((double)j * 12.9898 + (double)k * 78.23);
                float b = Vision.sn((double)j * 39.35 + (double)k * 11.7);
                float d = Vision.sn((double)j * 7.13 + (double)k * 3.3);
                float edge = Vow.sample(BITE[k], 0) + (gap - Vow.sample(BITE[k], 0)) * 0.3f;
                float x = (float)side * (edge + 5.0f + 5.0f * a + s * (14.0f + 16.0f * Math.abs(b)));
                float y = 33.0f - s * (16.0f + 15.0f * Math.abs(a));
                float z = Vow.sample(BITE[k], 0 + (side < 0 ? 1 : 2)) + 13.0f * d + s * (9.0f + 13.0f * b) - 24.0f * s * s;
                float size = (0.35f + 0.85f * Math.abs(a * d)) * (1.0f - Rite.ease(0.55, 1.15, s)) * Rite.ease(0.0, 0.05, s);
                if (!(size > 0.02f)) continue;
                Vision.draw("rock", Vision.at(x, y, z).rotateX((float)j + 7.0f * s * b).rotateY((float)j * 0.7f + 6.0f * s * a).scale(size, size * 0.62f, size * 1.5f), 1.25f, 0);
            }
        }
    }

    static void stage(Rite.Cast c, Vector3f eye, boolean primary) {
        float dist = eye.length();
        float t = c.time;
        if (t >= 10.3f && t < 11.0f) {
            return;
        }
        float x = t - 11.0f;
        float late = x / 1.28f;
        float fall = Vision.swallowed(t);
        float gone = Rite.ease(1.35, 2.8, late);
        int lod = !primary || dist > 184.0f ? 2 : (dist > 100.0f ? 1 : 0);
        Vision.f("dissolve", 0.0f);
        Vision.f("reveal", 1.0f);
        Vow.gate(t);
        Vision.vec("pit", t < 11.0f ? Vision.sun(t) : CENTER);
        Vision.f("lit", Rite.ease(5.9f, 7.4, t) * (1.0f - Rite.ease(9.600000190734864, 10.200000190734864, t)));
        Vision.vec("well", Vision.well(t));
        Vision.vec("core", CENTER);
        Vision.vec("pole", Vow.point(t, 16, new Vector3f()).normalize());
        Vision.f("wind", t < 11.0f ? 2.7f * fall * fall : 0.0f);
        Vision.f("swallow", 0.0f);
        float seal = Rite.ease(0.02, 2.47, t) * (1.0f - Rite.ease(9.199999618530274, 9.900000190734863, t)) + Rite.ease(0.05, 0.45, x) * (1.0f - Rite.ease(1.55, 2.85, late));
        if ((double)seal > 0.002) {
            Vision.draw("seal", Vision.at(0.0f, 0.0f, 0.13f).rotateZ(0.135f * t).scale(seal, seal, 1.0f), seal * 0.99f, 5);
            if (lod == 0 && t < 11.0f) {
                float reach = Rite.ease(0.44, 2.39, t);
                if (reach > 0.01f) {
                    Vision.draw("cipher", Vision.at(0.0f, 0.0f, 0.3f + 1.58f * reach).rotateX(1.570796f).rotateY(0.24f * t).scale(6.7f * reach), 0.34f * reach, 0);
                }
                Vision.draw("seal", Vision.at(0.0f, 0.0f, 0.08f + 0.88f * Rite.ease(0.5, 2.0, t)).rotateZ(-0.21f * t).scale(0.149f * seal), 0.37f * seal, 0);
            }
        }
        Vision.hand(c, dist);
        if (late > 1.4f && late < 2.96f) {
            float last = Rite.ease(1.4, 2.05, late) - Rite.ease(2.45, 2.96, late);
            float rise = 1.0f - Rite.ease(0.0, 3.12, late);
            float sink = Rite.ease(1.42, 2.87, late);
            float size = 0.85f + 3.24f * (1.0f - sink);
            Matrix4f end = Vision.at(0.0f, 1.2f, 1.03f + 3.0f * rise + 11.0f * (1.0f - sink)).rotateY(0.41f * (15.0f - t));
            Vision.draw("cipher", end.scale(size * last), last * 0.66f, 0);
            for (int j = 0; j < 26; ++j) {
                float a = (float)j * 2.39996f + 0.29f * t;
                float b = Rite.ease(1.36 + 0.03 * (double)(j % 13), 2.45 + 0.04 * (double)(j % 12), late);
                float d = (1.0f - b) * (4.0f + (float)(j % 11) * 1.73f) + 0.93f;
                float z = (1.0f - b) * (float)(13 + j % 7 * 4) + 0.29f;
                float bright = Vision.sn(Math.PI * (double)b);
                Vision.draw("relic", Vision.at(d * Vision.cs(a), d * Vision.sn(a), z).rotateY(0.42f * Vision.sn(a)).rotateZ((float)j + t).scale(0.24f * bright, 0.24f * bright, (0.62f + (float)(j % 5) * 0.28f) * bright), last * bright, 0);
            }
        }
        if ((double)t > 1.54 && gone < 1.0f && fall < 1.0f) {
            Vision.f("dissolve", gone);
            Vision.f("swallow", fall);
            for (int j = 0; j < Vow.count; ++j) {
                String name;
                boolean grasp;
                Part p = parts.get(j);
                Matrix4f m = Vow.pose(t, j);
                if (primary && p.name.equals("visor")) {
                    m.transformPosition(aperture.set(0.0f, 37.7f, 134.0f));
                }
                boolean bl = grasp = (name = p.name).startsWith("digit") || name.startsWith("hand") || name.startsWith("fore") || name.startsWith("arm");
                int tier = grasp ? 1 : (name.equals("head") || name.equals("visor") ? 2 : (name.startsWith("wing") || name.startsWith("crest") || name.startsWith("train") ? 3 : 0));
                Vision.i("tier", tier);
                Vision.draw(name, m, 1.0f, 4);
                if (!(gone > 0.0f)) continue;
                Vision.shed(p, m, gone, lod);
            }
        }
        Vision.f("dissolve", 0.0f);
        Vision.f("swallow", 0.0f);
        if (t > 3.0f && t < 6.4f && lod < 2) {
            Vision.chips(t);
        }
        if (t > 5.9f && t < 10.3f) {
            Vector3f sun = Vision.well(t);
            Vector3f pole = Vow.point(t, 16, new Vector3f()).normalize();
            float size = Vision.solar(t);
            Vision.f("swallow", fall);
            float clear = dist < 24.0f ? 52.0f : 0.0f;
            Vision.f("clear", clear);
            for (int ring = 0; ring < 4; ++ring) {
                int k = 23 + 4 * ring;
                float radius = Vow.smooth(t, k);
                float amount = radius / (float)(40 + 15 * ring);
                if (amount < 0.002f) continue;
                float phase = Vow.smooth(t, k + 3);
                Matrix4f basis = new Matrix4f().translation((Vector3fc)sun).rotateY(Vow.smooth(t, k + 1)).rotateX(Vow.smooth(t, k + 2)).rotateZ(0.35f * phase);
                Vision.f("runner", 0.65f * phase);
                Vision.draw("orbit", new Matrix4f((Matrix4fc)basis).scale(radius), 0.61f, 6);
                for (int j = 0; j < 10; ++j) {
                    float u = (float)j * 0.628319f + 0.65f * phase;
                    Matrix4f moon = new Matrix4f((Matrix4fc)basis).translate(radius * Vision.cs(u), radius * Vision.sn(u), 0.0f);
                    float near = clear > 0.0f ? Rite.ease(5.0, clear, eye.distance(moon.m30(), moon.m31(), moon.m32())) : 1.0f;
                    Vision.draw("moon", moon.rotateX(phase * 0.9f + (float)j).scale((j % 3 == 0 ? 2.04f : 0.9f) * amount * near), near > 0.02f ? 0.95f : 0.0f, 0);
                }
            }
            Vision.f("swallow", 0.0f);
            if (!primary && size > 0.02f) {
                Matrix4f center = new Matrix4f().translation((Vector3fc)Vision.sun(t));
                Vision.draw("sun", new Matrix4f((Matrix4fc)center).scale(size), 1.0f, 1);
                Vision.draw("disk", center.rotate((Quaternionfc)new Quaternionf().rotationTo((Vector3fc)new Vector3f(0.0f, 0.0f, 1.0f), (Vector3fc)pole)).rotateZ(Vow.smooth(t, 19) * 1.5f).scale(size), 0.87f, 0);
            }
        }
        if (t < 10.3f) {
            int count = lod == 0 ? 84 : (lod == 1 ? 56 : 34);
            for (int j = 0; j < count; ++j) {
                float rz;
                float ry;
                float a = (float)j * 2.399964f + 0.027f * t;
                float up = Rite.ease(0.05 + (double)(j % 11) * 0.087, 2.8 + (double)(j % 5) * 0.41, t);
                float pull = Rite.ease(8.3 + (double)(j % 9) * 0.11, 9.75 + 0.035 * (double)(j % 12), t);
                Vector3f sun = Vision.sun(t);
                float d = (8.0f + (float)(j % 13) * 2.6f) * (1.0f - pull);
                if (Vision.sn(a += 2.5f * pull) < -0.62f && d > 6.0f && t < 3.5f) {
                    up *= Rite.ease(1.7, 3.5, t);
                }
                float grain = up * (0.21f + (0.5f + 0.5f * Vision.sn((double)j * 11.37)) * 0.82f);
                float z = -1.5f + up * (4.0f + (float)(j % 19) * 1.07f + Vision.sn((float)j + t));
                float rx = d * Vision.cs(a) + sun.x * pull;
                if ((grain *= Rite.ease(5.0, 22.0, eye.distance(rx, ry = d * Vision.sn(a) + sun.y * pull, rz = z * (1.0f - pull) + sun.z * pull)) * (1.0f - Rite.ease(0.93, 1.0, pull)) * Rite.ease(1.05 * (double)Vision.solar(t), 1.05 * (double)Vision.solar(t) + 9.0, sun.distance(rx, ry, rz))) < 0.01f) continue;
                Vision.draw("rock", Vision.at(rx, ry, rz).rotateY((float)j + 0.38f * t).rotateX((float)j * 0.14f + 0.2f * t).scale(grain), up, 0);
            }
        }
        Vision.f("swallow", 0.0f);
        if (x > 0.045f && x < 0.3f) {
            Vision.draw("point", new Matrix4f().translation((Vector3fc)CENTER).scale(0.035f + Rite.ease(0.0, 0.3, x) * 2.0f), 1.0f, 3);
        }
        if (x > 0.0f && x < 2.05f) {
            float rad = Vision.surge(c);
            float g = 1.0f - Rite.ease(1.05, 2.0, x);
            int src = GL33C.glGetInteger((int)32969);
            int dst = GL33C.glGetInteger((int)32968);
            int sa = GL33C.glGetInteger((int)32971);
            int da = GL33C.glGetInteger((int)32970);
            GL33C.glEnable((int)3042);
            GL33C.glBlendFunc((int)1, (int)1);
            GL33C.glDepthMask((boolean)false);
            Vision.vec("core", CENTER);
            Vision.f("shell", rad);
            Vision.draw("sun", new Matrix4f().translation((Vector3fc)CENTER).scale(rad * 1.004f), g, 2);
            GL33C.glDepthMask((boolean)true);
            GL33C.glDisable((int)3042);
            GL33C.glBlendFuncSeparate((int)src, (int)dst, (int)sa, (int)da);
        }
        if ((double)x > 0.03 && x < 2.7f) {
            float wave = Vision.surge(c);
            float present = Rite.ease(0.03, 0.24, x) - Rite.ease(1.3, 2.65, x);
            Vision.draw("shock", Vision.at(0.0f, 0.0f, 0.41f).scale(wave * 0.944f), 0.62f * present, 0);
            for (int j = 0; j < (lod == 2 ? 42 : 102); ++j) {
                float a = (float)j * 2.399964f - 0.05f * t;
                float u = Rite.ease(0.02 + (double)(j % 17) * 0.023, 1.6 + (double)(j % 11) * 0.092, x);
                if (u <= 0.0f || u >= 1.0f) continue;
                float d = 16.0f + u * (float)(50 + 7 * (j % 17));
                float s = 0.19f + 0.61f * Vision.sn((double)j * 9.86) * Vision.sn((double)j * 9.86);
                float z = Vision.sn((double)u * Math.PI) * (float)(5 + 2 * (j % 12));
                Vision.draw("rock", Vision.at(d * Vision.cs(a), d * Vision.sn(a), z - 1.0f).rotateZ((float)j + 3.0f * u).rotateX((float)j + 6.0f * u).scale(s * Vision.sn((double)u * Math.PI)), present, 0);
            }
        }
    }

    static {
        aperture = new Vector3f();
        flo = new float[16];
        locations = new HashMap<Integer, Map<String, Integer>>();
        workshop = Rite.lab && System.getProperty("genesis.assets") != null ? Path.of(System.getProperty("genesis.assets"), new String[0]) : null;
        CENTER = new Vector3f(-0.35f, -1.46f, 4.69f);
        seeds = new HashMap<String, Vector3f[]>();
        BITE = new float[]{3.2f, 3.48f, 3.66f, 4.02f, 4.36f, 4.68f, 4.97f, 5.2f};
    }

    record Part(String name, int parent, Vector3f pivot, int first, int count) {
    }

    static class State
    implements AutoCloseable {
        final int read = GL33C.glGetInteger((int)36010);
        final int array = GL33C.glGetInteger((int)34229);
        final int buffer = GL33C.glGetInteger((int)34964);
        final int draw = GL33C.glGetInteger((int)36006);
        final int prog = GL33C.glGetInteger((int)35725);
        final int activeSlot = GL33C.glGetInteger((int)34016);
        final int dep = GL33C.glGetInteger((int)2932);
        final boolean write = GL33C.glGetBoolean((int)2930);
        final int[] switches = new int[]{3042, 2929, 3089, 2884, 36281, 32925};
        final ByteBuffer colors = BufferUtils.createByteBuffer((int)4);
        final int[] tex = new int[4];
        final int[] samp = new int[4];
        final int[] viewport = new int[4];
        final boolean[] enabled = new boolean[this.switches.length];

        State() {
            int j;
            GL33C.glGetIntegerv((int)2978, (int[])this.viewport);
            GL33C.glGetBooleanv((int)3107, (ByteBuffer)this.colors);
            GL33C.glColorMask((boolean)true, (boolean)true, (boolean)true, (boolean)true);
            for (j = 0; j < this.switches.length; ++j) {
                this.enabled[j] = GL33C.glIsEnabled((int)this.switches[j]);
                GL33C.glDisable((int)this.switches[j]);
            }
            for (j = 0; j < 4; ++j) {
                GL33C.glActiveTexture((int)(33984 + j));
                this.tex[j] = GL33C.glGetInteger((int)32873);
                this.samp[j] = GL33C.glGetInteger((int)35097);
                GL33C.glBindSampler((int)j, (int)0);
            }
        }

        @Override
        public void close() {
            int j;
            for (j = 0; j < this.switches.length; ++j) {
                if (this.enabled[j]) {
                    GL33C.glEnable((int)this.switches[j]);
                    continue;
                }
                GL33C.glDisable((int)this.switches[j]);
            }
            for (j = 0; j < 4; ++j) {
                Vision.bind(j, this.tex[j]);
                GL33C.glBindSampler((int)j, (int)this.samp[j]);
            }
            GL33C.glActiveTexture((int)this.activeSlot);
            GL33C.glBindVertexArray((int)this.array);
            GL33C.glBindBuffer((int)34962, (int)this.buffer);
            GL33C.glUseProgram((int)this.prog);
            GL33C.glBindFramebuffer((int)36009, (int)this.draw);
            GL33C.glBindFramebuffer((int)36008, (int)this.read);
            GL33C.glViewport((int)this.viewport[0], (int)this.viewport[1], (int)this.viewport[2], (int)this.viewport[3]);
            GL33C.glColorMask((this.colors.get(0) != 0 ? 1 : 0) != 0, (this.colors.get(1) != 0 ? 1 : 0) != 0, (this.colors.get(2) != 0 ? 1 : 0) != 0, (this.colors.get(3) != 0 ? 1 : 0) != 0);
            GL33C.glDepthMask((boolean)this.write);
            GL33C.glDepthFunc((int)this.dep);
        }
    }
}

