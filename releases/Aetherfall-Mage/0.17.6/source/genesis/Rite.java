/*
 * Decompiled with CFR 0.152.
 */
package genesis;

import com.mojang.blaze3d.opengl.GlTexture;
import com.mojang.blaze3d.vertex.PoseStack;
import genesis.Resonance;
import genesis.Studio;
import genesis.Vision;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.attribute.FileAttribute;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;

public final class Rite {
    static final Minecraft mc = Minecraft.getInstance();
    static final boolean lab = System.getProperty("genesis.studio") != null && Files.isRegularFile(Path.of(".genesis-lab", new String[0]), new LinkOption[0]);
    static final Map<String, Cast> active = new LinkedHashMap<String, Cast>();
    static boolean smooth = true;
    static boolean soft;
    static boolean still;
    static boolean film;
    static boolean guide;
    static boolean metrics;
    static boolean broken;
    static boolean frameGuardian;
    static boolean weatherShield;
    static boolean isolated;
    static float volume;
    static Object level;
    static long tick;

    static float ease(double a, double b, double s) {
        double x = Math.clamp((s - a) / (b - a), 0.0, 1.0);
        return (float)(x * x * (3.0 - 2.0 * x));
    }

    static void shutdown() {
        Resonance.end(mc);
        active.clear();
        level = null;
    }

    static void remove(String id) {
        Cast old = active.remove(id);
        if (old != null) {
            old.report();
            if (lab) {
                Studio.ended(old);
            }
        }
        if (active.isEmpty() || old != null && old.mine()) {
            Resonance.end(mc);
        }
    }

    public static boolean accept(Component c) {
        String s = c.getStyle().getInsertion();
        if (s == null) {
            s = c.getString();
        }
        if (!s.startsWith("@pg1|")) {
            return false;
        }
        try {
            String[] a = s.split("\\|");
            if (a[1].equals("x")) {
                Rite.remove(a[2]);
                return true;
            }
            if (!a[1].equals("s") || a.length != 10 || Rite.mc.level == null) {
                return true;
            }
            double seconds = (double)Math.clamp((long)Integer.parseInt(a[3]), 0, 300) * 0.05;
            if (active.size() >= 8 && !active.containsKey(a[2])) {
                return true;
            }
            Cast cast = active.computeIfAbsent(a[2], k -> new Cast(a));
            cast.seen = tick;
            double now = (double)System.nanoTime() * 1.0E-9;
            if (seconds >= 11.0 && !cast.impact) {
                cast.impact = true;
                cast.sync = now - seconds;
                cast.time = (float)seconds;
                System.out.println("[Genesis] collapse tick=" + a[3] + " caster=" + cast.mine());
            }
            double correction = now - cast.sync - seconds;
            if (cast.sync == 0.0 || Math.abs(correction) > 0.14) {
                cast.sync = now - seconds;
                cast.time = (float)seconds;
            } else {
                cast.sync += 0.3 * correction;
            }
        }
        catch (RuntimeException invalid) {
            System.err.println("[GENESIS] Ignored malformed event");
        }
        return true;
    }

    public static void pulse(Minecraft m) {
        if (!m.isPaused()) {
            ++tick;
        }
        if (level != m.level) {
            Resonance.end(mc);
            if (Vision.hdr != 0) {
                Vision.release();
            }
            level = m.level;
            for (String id : List.copyOf(active.keySet())) {
                Rite.remove(id);
            }
        }
        if (!active.isEmpty()) {
            for (Cast c : List.copyOf(active.values())) {
                if (!(Studio.clock < 0.0f && tick - c.seen > 40L || m.player == null) && (!c.mine() || m.player.isAlive())) continue;
                Rite.remove(c.id);
            }
        }
        if (!active.isEmpty() && tick - Vision.recent > 9L) {
            Resonance.end(mc);
        }
        if (lab) {
            Studio.pulse(m);
        }
    }

    static Cast focus() {
        Cast best = null;
        double d = Double.POSITIVE_INFINITY;
        if (Rite.mc.player == null) {
            return null;
        }
        for (Cast c : active.values()) {
            if (c.mine()) {
                return c;
            }
            double r = c.origin.distanceToSqr(Rite.mc.player.position());
            if (!(r < d)) continue;
            best = c;
            d = r;
        }
        return best;
    }

    public static void pose(PlayerModel p, AvatarRenderState s) {
        if (Rite.mc.level == null) {
            return;
        }
        for (Cast c : active.values()) {
            Entity e = Rite.mc.level.getEntity(s.id);
            if (e == null || !e.getUUID().equals(c.who)) continue;
            float t = c.time;
            float g = Rite.ease(0.25, 2.9, t) - Rite.ease(11.3, 14.91, t);
            float open = Rite.ease(5.6, 7.3, t) - Rite.ease(8.4, 9.7, t);
            float lift = Rite.ease(8.1, 9.9, t) - Rite.ease(10.9, 11.2, t);
            float turn = Rite.ease(2.9, 4.9, t) - Rite.ease(6.1, 7.3, t);
            float drop = Rite.ease(10.85, 11.03, t) - Rite.ease(11.1, 12.7, t);
            p.rightArm.xRot = -0.29f * g - 1.48f * lift - 0.35f * turn + 0.14f * drop;
            p.rightArm.yRot = 0.18f * lift;
            p.leftArm.yRot = -0.14f * open;
            p.body.yRot = -0.16f * lift + 0.06f * drop;
            p.leftArm.xRot = -0.31f * g;
            p.rightArm.zRot = 0.12f * g + 0.76f * open;
            p.leftArm.zRot = -p.rightArm.zRot;
            p.head.xRot += -0.12f * g - 0.1f * turn + 0.16f * drop;
        }
    }

    public static void gesture(PoseStack p) {
        Cast c = Rite.focus();
        if (c == null || !c.mine()) {
            return;
        }
        float t = c.time;
        float up = Rite.ease(8.1, 9.9, t) - Rite.ease(10.9, 11.2, t);
        float gesture = Rite.ease(0.27, 1.65, t) - Rite.ease(2.48, 3.58, t);
        float open = Rite.ease(5.6, 7.3, t) - Rite.ease(8.4, 9.7, t);
        float away = Rite.ease(8.4f, 8.869999618530274, t) - Rite.ease(11.55, 12.25, t);
        p.translate(-0.15f * up + 0.08f * open, 0.1f * gesture + 0.17f * up - 1.3f * away, -0.09f * up);
        p.mulPose((Quaternionfc)new Quaternionf().rotateX(-0.16f * gesture + 0.14f * up));
        p.mulPose((Quaternionfc)new Quaternionf().rotateZ(0.21f * up));
    }

    public static void dolly(Camera cam) {
        for (Cast c : active.values()) {
            c.frame();
        }
        Cast c = Rite.focus();
        if (c == null || !c.mine() || broken) {
            return;
        }
        CameraType type = Rite.mc.options.getCameraType();
        if (type == CameraType.THIRD_PERSON_FRONT && (film || lab) || type == CameraType.THIRD_PERSON_BACK && film && frameGuardian && !soft) {
            Studio.track(cam, c);
        }
        if (type == CameraType.FIRST_PERSON && (guide || frameGuardian && !lab) && film && !soft) {
            Studio.guide(cam, c);
        } else if (c.beganGuide) {
            c.release = -2.0f;
        }
    }

    public static boolean maskRain() {
        Cast c = Rite.focus();
        return weatherShield && !broken && c != null && c.mine() && c.time > 0.12f && c.time < 14.8f;
    }

    public static boolean veil() {
        Cast c = Rite.focus();
        return !broken && c != null && c.time > 0.84f && c.time < 14.61f;
    }

    public static boolean blind() {
        Cast c = Rite.focus();
        return !broken && c != null && c.mine() && c.time >= 8.879999f && c.time < 11.55f;
    }

    public static void draw(GameRenderer r, Matrix4f projection) {
        Cast c;
        if (!broken && Vision.vao == 0 && r.mainRenderTarget().getColorTexture() instanceof GlTexture) {
            try (Vision.State saved = new Vision.State();){
                Vision.initialize();
            }
            catch (Throwable e) {
                broken = true;
                e.printStackTrace();
            }
        }
        if ((c = Rite.focus()) == null) {
            if (Vision.hdr != 0 && tick - Vision.recent > 180L) {
                Vision.release();
            }
            return;
        }
        if (broken && !Studio.renew) {
            return;
        }
        Vision.recent = tick;
        try {
            if (Studio.renew) {
                Studio.renew();
            }
            if (Studio.clock < 0.0f) {
                Resonance.play(mc, c.id, c.time, c.origin.x, c.origin.y + 4.0, c.origin.z, c.yaw, volume, c.mine());
            }
            if (lab && Studio.mode.equals("fault") && c.time >= 10.6f) {
                throw new IllegalStateException("Studio simulated render failure");
            }
            Vision.paint(r, c, active.values(), projection);
        }
        catch (Throwable e) {
            broken = true;
            Resonance.end(mc);
            e.printStackTrace();
        }
    }

    public static void after(GameRenderer r) {
        if (lab) {
            Studio.capture(r, Rite.focus());
        }
    }

    static {
        still = true;
        film = true;
        guide = false;
        metrics = true;
        frameGuardian = true;
        weatherShield = true;
        volume = 0.85f;
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> Rite.shutdown());
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> Rite.shutdown());
        Properties p = new Properties();
        Path file = Rite.mc.gameDirectory.toPath().resolve("config/genesis-client.properties");
        try {
            if (!Files.exists(file, new LinkOption[0])) {
                Files.createDirectories(file.getParent(), new FileAttribute[0]);
                Files.writeString(file, (CharSequence)"# true limits brightness, removes the impact flash and lens pull\nreduceFlashes=false\nreduceShake=true\nsmoothEdges=true\n# optional camera travel for the caster in FRONT third-person view\ncinematicCamera=true\n# optional 1st-person tracking for the caster. Look around to disengage.\nfirstPersonGuide=false\n# Frame the guardian for this caster. Moving the mouse releases the first person guide.\nguardianFocus=true\nhideRainDuringGenesis=true\n# Set true for shader packs that supply incompatible scene depth.\nisolatedDepth=false\nvolume=0.85\nmetrics=true\n", new OpenOption[0]);
            }
            try (InputStream in = Files.newInputStream(file, new OpenOption[0]);){
                p.load(in);
            }
            smooth = Boolean.parseBoolean(p.getProperty("smoothEdges", "true"));
            soft = Boolean.parseBoolean(p.getProperty("reduceFlashes", "false"));
            still = Boolean.parseBoolean(p.getProperty("reduceShake", "true"));
            film = Boolean.parseBoolean(p.getProperty("cinematicCamera", "true"));
            guide = Boolean.parseBoolean(p.getProperty("firstPersonGuide", "false"));
            frameGuardian = Boolean.parseBoolean(p.getProperty("guardianFocus", "true"));
            weatherShield = Boolean.parseBoolean(p.getProperty("hideRainDuringGenesis", "true"));
            isolated = Boolean.parseBoolean(p.getProperty("isolatedDepth", "false"));
            metrics = Boolean.parseBoolean(p.getProperty("metrics", "true"));
            volume = Math.clamp(Float.parseFloat(p.getProperty("volume", "0.85")), 0.0f, 1.0f);
            if (!Float.isFinite(volume)) {
                volume = 0.0f;
            }
        }
        catch (Exception e) {
            System.err.println("[GENESIS] Client settings " + String.valueOf(e));
        }
    }

    static final class Cast {
        final String id;
        final UUID who;
        final Vec3 origin;
        final float yaw;
        final float radius;
        final double[] samples = new double[16000];
        int frames;
        long seen;
        long last;
        double sync;
        float time;
        float startYaw;
        float startPitch;
        float release = -1.0f;
        boolean beganGuide;
        boolean impact;
        long proof;

        Cast(String[] a) {
            this.id = a[2];
            this.who = UUID.fromString(a[9]);
            this.origin = new Vec3(Double.parseDouble(a[4]), Double.parseDouble(a[5]), Double.parseDouble(a[6]));
            this.yaw = Float.parseFloat(a[7]);
            this.radius = Math.clamp(Float.parseFloat(a[8]), 150.0f, 250.0f);
            if (!Double.isFinite(this.origin.lengthSqr()) || !Float.isFinite(this.yaw + this.radius)) {
                throw new IllegalArgumentException();
            }
        }

        boolean mine() {
            return Rite.mc.player != null && this.who.equals(Rite.mc.player.getUUID());
        }

        void frame() {
            if (Studio.clock >= 0.0f) {
                this.time = Studio.clock;
                return;
            }
            long now = System.nanoTime();
            if (this.last != 0L && !mc.isPaused() && this.frames < this.samples.length) {
                this.samples[this.frames++] = (double)(now - this.last) * 1.0E-6;
            }
            this.last = now;
            if (!mc.isPaused()) {
                double t = (double)now * 1.0E-9 - this.sync;
                this.time = (float)Math.clamp(t, 0.0, this.impact ? 15.0 : 10.998);
                if (lab && Studio.mode.contains("film")) {
                    this.time = (float)Math.clamp((long)Math.round(this.time * 30.0f), Math.max(0, Studio.last), Math.min(Studio.last + 1, this.impact ? 450 : Math.round(330.0f) - 1)) / 30.0f;
                }
            } else {
                this.sync = (double)now * 1.0E-9 - (double)this.time;
            }
        }

        void report() {
            if (metrics && this.frames > 0) {
                Arrays.sort(this.samples, 0, this.frames);
                double sum = Arrays.stream(this.samples, 0, this.frames).sum();
                System.out.printf(Locale.ROOT, "[GENESIS] client %s time=%.3f frames=%d fps=%.2f p95_ms=%.2f p99_ms=%.2f max_ms=%.2f%n", this.id, Float.valueOf(this.time), this.frames, (double)(this.frames * 1000) / sum, this.samples[(int)((double)this.frames * 0.95)], this.samples[(int)((double)this.frames * 0.99)], this.samples[this.frames - 1]);
            }
        }
    }
}

