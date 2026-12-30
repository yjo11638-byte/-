/*
 * Decompiled with CFR 0.152.
 */
package genesis;

import com.mojang.blaze3d.opengl.GlTexture;
import com.mojang.blaze3d.pipeline.RenderTarget;
import genesis.Rite;
import genesis.Vision;
import genesis.Vow;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.FileAttribute;
import java.util.ArrayDeque;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.WorldOpenFlows;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL33C;

class Studio {
    static final String mode;
    static Method setPos;
    static Method setRot;
    static final Vector3f eyeTrack;
    static final Vector3f lookTrack;
    static float clock;
    static boolean renew;
    static float[] free;
    static final ArrayDeque<Float> queue;
    static String verdict;
    static String ticket;
    static final int CUT = 212;
    static boolean loaded;
    static boolean done;
    static int ticks;
    static int wait;
    static int count;
    static int last;
    static int begin;
    static int stop;
    static int read;
    static ByteBuffer pixels;
    static final double[] marks;
    static ExecutorService recorder;
    static final ArrayBlockingQueue<ByteBuffer> available;
    static volatile Throwable writeFailure;
    static int w;
    static int h;
    static int frame;

    Studio() {
    }

    static void guide(Camera camera, Rite.Cast c) {
        float t = c.time;
        if (!c.beganGuide) {
            c.beganGuide = true;
            c.startYaw = camera.yRot();
            c.startPitch = camera.xRot();
            if ((double)t > 0.48 && clock < 0.0f) {
                c.release = -2.0f;
            }
        }
        if (c.release == -2.0f) {
            return;
        }
        double dy = Math.IEEEremainder(camera.yRot() - c.startYaw, 360.0);
        double dp = camera.xRot() - c.startPitch;
        if (c.release < 0.0f && dy * dy + dp * dp > 25.0) {
            c.release = t;
        }
        float weight = Rite.ease(0.0, 0.94, t) - Rite.ease(13.6, 14.94, t);
        if (c.release >= 0.0f) {
            weight *= 1.0f - Rite.ease(c.release, (double)c.release + 0.53, t);
        }
        if ((double)weight < 1.0E-4 || Vow.data == null) {
            return;
        }
        Vec3 to = Studio.world(c, Vow.point(t, 13, eyeTrack)).subtract(camera.position());
        float yaw = (float)Math.toDegrees(Math.atan2(-to.x, to.z));
        float pitch = (float)(-Math.toDegrees(Math.atan2(to.y, to.horizontalDistance())));
        double turn = Math.IEEEremainder(yaw - camera.yRot(), 360.0);
        try {
            if (setRot == null) {
                setRot = Camera.class.getDeclaredMethod("setRotation", Float.TYPE, Float.TYPE);
                setRot.setAccessible(true);
            }
            setRot.invoke((Object)camera, Float.valueOf((float)((double)camera.yRot() + turn * (double)weight)), Float.valueOf(camera.xRot() + (pitch - camera.xRot()) * weight));
        }
        catch (ReflectiveOperationException e) {
            c.release = -2.0f;
            System.err.println(e);
        }
    }

    static Vec3 world(Rite.Cast c, Vector3f p) {
        double a = Math.toRadians(c.yaw);
        return new Vec3(c.origin.x + Math.cos(a) * (double)p.x + Math.sin(a) * (double)p.y, c.origin.y + (double)p.z, c.origin.z + Math.sin(a) * (double)p.x - Math.cos(a) * (double)p.y);
    }

    static void track(Camera camera, Rite.Cast c) {
        float t = c.time;
        if (Vow.data == null) {
            return;
        }
        Vow.point(t, 7, eyeTrack);
        Vow.point(t, 10, lookTrack);
        if (mode.startsWith("distances")) {
            double range = (double)t < 5.8 || (double)t >= 7.6 && (double)t < 8.95 ? 50.0 : ((double)t < 6.6 || (double)t >= 8.95 && (double)t < 9.25 ? 100.0 : 200.0);
            eyeTrack.set(0.0, -Math.sqrt(range * range - 64.0), 8.0);
            lookTrack.set(0.0f, 0.0f, range == 50.0 ? 57.0f : 74.0f);
        }
        if (free != null) {
            eyeTrack.set(free[0], free[1], free[2]);
            lookTrack.set(free[3], free[4], free[5]);
        }
        double shake = Rite.still ? 0.0 : Math.sin(68.0f * t) * 0.37 * ((double)(Rite.ease(11.320000381469727, 11.400000381469727, t) - Rite.ease(11.400000381469727, 12.000000381469727, t)) + 0.7 * (double)(Rite.ease(8.9f, 8.929999618530273, t) - Rite.ease(8.929999618530273, 9.299999618530274, t)));
        try {
            if (setPos == null) {
                setPos = Camera.class.getDeclaredMethod("setPosition", Double.TYPE, Double.TYPE, Double.TYPE);
                setRot = Camera.class.getDeclaredMethod("setRotation", Float.TYPE, Float.TYPE);
                setPos.setAccessible(true);
                setRot.setAccessible(true);
            }
            double mix = free != null ? 1.0 : (double)(Rite.ease(0.0, 0.83, t) - Rite.ease(14.37, 15.0, t));
            Vec3 eye = camera.position();
            Vec3 at = Studio.world(c, eyeTrack);
            Vec3 to = Studio.world(c, lookTrack).subtract(at);
            setPos.invoke((Object)camera, eye.x + (at.x - eye.x) * mix, eye.y + (at.y - eye.y) * mix, eye.z + (at.z - eye.z) * mix);
            double turn = Math.IEEEremainder(Math.toDegrees(Math.atan2(-to.x, to.z)) - (double)camera.yRot(), 360.0);
            setRot.invoke((Object)camera, Float.valueOf((float)((double)camera.yRot() + turn * mix)), Float.valueOf((float)((double)camera.xRot() + (-Math.toDegrees(Math.atan2(to.y, to.horizontalDistance())) + shake - (double)camera.xRot()) * mix)));
        }
        catch (ReflectiveOperationException e) {
            System.err.println(e);
        }
    }

    static void live(Minecraft m) {
        wait = 0;
        Path ask = Path.of("live", "go.txt");
        if (!queue.isEmpty() || !Files.exists(ask, new LinkOption[0])) {
            if (queue.isEmpty() && ++read > 24000) {
                m.stop();
            }
            return;
        }
        read = 0;
        try {
            float[] other = null;
            block20: for (String line : Files.readAllLines(ask)) {
                String[] v = line.trim().split("\\s+");
                switch (v[0]) {
                    case "quit": {
                        Files.delete(ask);
                        m.stop();
                        return;
                    }
                    case "id": {
                        ticket = v[1];
                        break;
                    }
                    case "reload": {
                        renew = true;
                        break;
                    }
                    case "soft": {
                        Rite.soft = v[1].equals("1");
                        break;
                    }
                    case "view": {
                        int j;
                        m.options.setCameraType(v[1].equals("first") ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_FRONT);
                        Rite.guide = v[1].equals("first");
                        float[] fArray = free = v.length < 8 ? null : new float[6];
                        if (free == null) break;
                        for (j = 0; j < 6; ++j) {
                            Studio.free[j] = Float.parseFloat(v[j + 2]);
                        }
                        continue block20;
                    }
                    case "other": {
                        int j;
                        other = new float[5];
                        for (j = 0; j < 5; ++j) {
                            other[j] = Float.parseFloat(v[j + 1]);
                        }
                        continue block20;
                    }
                    case "at": {
                        int j;
                        for (j = 1; j < v.length; ++j) {
                            queue.add(Float.valueOf(Float.parseFloat(v[j])));
                        }
                        break;
                    }
                }
            }
            Files.delete(ask);
            verdict = "ok";
            LocalPlayer p = m.player;
            Rite.active.clear();
            double[] place = new double[]{p.getX(), p.getY() - 3.0, p.getZ()};
            if (other != null) {
                for (int j = 0; j < 3; ++j) {
                    int n = j;
                    place[n] = place[n] + (double)other[j];
                }
                p.setYRot(other[3]);
                p.yRotO = other[3];
                p.setXRot(other[4]);
                p.xRotO = other[4];
            }
            Rite.active.put("live", new Rite.Cast(new String[]{"", "s", "live", "0", "" + place[0], "" + place[1], "" + place[2], "0", "200", (other == null ? p.getUUID() : UUID.randomUUID()).toString()}));
            clock = queue.isEmpty() ? 0.0f : queue.peek().floatValue();
        }
        catch (Exception e) {
            System.err.println("[STUDIO] " + String.valueOf(e));
        }
    }

    static void probe(String pass) {
        int e;
        if (clock < 0.0f) {
            return;
        }
        while ((e = GL33C.glGetError()) != 0) {
            System.out.printf("[STUDIO] GL error %x in %s, draw %x read %x%n", e, pass, GL33C.glCheckFramebufferStatus((int)36009), GL33C.glCheckFramebufferStatus((int)36008));
        }
    }

    static void renew() {
        renew = false;
        Rite.broken = false;
        try (Vision.State saved = new Vision.State();){
            Vision.reload();
            Vision.initialize();
        }
        catch (Throwable e) {
            Rite.broken = true;
            verdict = "failed " + String.valueOf(e);
            queue.clear();
            Studio.finish();
        }
    }

    static void finish() {
        try {
            Files.writeString(Path.of("live", "done.tmp"), (CharSequence)(ticket + " " + verdict + "\n"), new OpenOption[0]);
            Files.move(Path.of("live", "done.tmp"), Path.of("live", "done.txt"), StandardCopyOption.REPLACE_EXISTING);
        }
        catch (IOException e) {
            System.err.println(e);
        }
    }

    static void pulse(Minecraft m) {
        Screen screen;
        if (!Rite.lab) {
            return;
        }
        if (!loaded && (screen = m.gui.screen()) instanceof TitleScreen) {
            TitleScreen s = (TitleScreen)screen;
            if (m.gui.overlay() == null) {
                loaded = true;
                WorldOpenFlows f = m.createWorldOpenFlows();
                if (Files.isRegularFile(Path.of("saves", "GenesisLab", "level.dat"), new LinkOption[0])) {
                    f.openWorld("GenesisLab", () -> ((Minecraft)m).stop());
                } else {
                    f.createFreshLevel("GenesisLab", new LevelSettings("GenesisLab", GameType.CREATIVE, new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT), new WorldOptions(1914721L, false, false), WorldPresets::createNormalWorldDimensions, (Screen)s);
                }
            }
        }
        if (++wait > 2800) {
            m.stop();
            return;
        }
        if (mode.equals("death") && m.player != null && m.player.isDeadOrDying()) {
            if (!done) {
                done = true;
                m.player.respawn();
                System.out.println("[STUDIO] observing death and respawn");
            }
            return;
        }
        if (m.player == null || m.gui.screen() != null) {
            return;
        }
        if (mode.equals("live") && ++ticks == 40) {
            m.player.getAbilities().flying = true;
            m.player.connection.sendCommand("tp @s ~ ~3 ~ 0 0");
        }
        if (mode.equals("live") && ticks > 60) {
            Studio.live(m);
            return;
        }
        if (ticks == 48 && mode.contains("film")) {
            RenderTarget target = m.gameRenderer.mainRenderTarget();
            Studio.prepare(target.width * target.height * 4);
        }
        if (ticks == 20) {
            if (mode.startsWith("gentle")) {
                Rite.soft = true;
                Rite.still = true;
                Rite.smooth = false;
            }
            if (mode.contains("guide")) {
                Rite.guide = true;
            }
            m.player.connection.sendCommand("time set 11900");
            m.player.connection.sendCommand("weather clear");
            int px = 0;
            int pz = 0;
            int py = 0;
            for (int x = -67; x < 67; ++x) {
                for (int z = -67; z < 67; ++z) {
                    int h;
                    if (!m.level.hasChunk(x >> 4, z >> 4) || (h = m.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z)) <= py) continue;
                    px = x;
                    pz = z;
                    py = h;
                }
            }
            System.out.println("[STUDIO] summit " + px + " " + py + " " + pz);
            m.player.connection.sendCommand("tp @s " + ((double)px + 0.5) + " " + ((double)py + 0.1) + " " + ((double)pz + 0.5) + " 0 0");
        }
        if (ticks == 50) {
            m.options.setCameraType(mode.startsWith("first") ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_FRONT);
        }
        if (ticks == (mode.startsWith("film") ? 240 : 145)) {
            System.out.println("[STUDIO] " + mode + " " + String.valueOf(m.options.getCameraType()) + " location=" + String.valueOf(m.player.position()) + " render=" + String.valueOf(m.options.renderDistance().get()) + " sim=" + String.valueOf(m.options.simulationDistance().get()));
            m.player.connection.sendCommand("genesis test");
            begin = ticks;
        }
        if (begin >= 0) {
            int n = ticks - begin;
            if (mode.startsWith("audio") || mode.equals("cancel")) {
                if (n == 6 || n == 170 || n == 209 || n == 281) {
                    m.player.connection.sendCommand("playsound minecraft:block.beacon.ambient master @s ~ ~ ~ 0.6 0.8");
                }
                if (n == 212 && mode.equals("cancel")) {
                    m.player.connection.sendCommand("genesis cancel");
                }
            }
            if (n == 212 && mode.equals("dimension")) {
                m.player.connection.sendCommand("execute in minecraft:the_nether run tp @s 0 101 0");
            }
            if (n == 212 && mode.equals("lost")) {
                m.stop();
            }
            if (!Rite.guide && m.options.getCameraType() == CameraType.FIRST_PERSON && Rite.focus() != null) {
                float t = Rite.focus().time;
                m.player.setXRot(58.0f - 58.0f * Rite.ease(1.04, 2.34, t) - 65.0f * Rite.ease(2.75, 4.12, t) + 65.0f * Rite.ease(8.9, 10.1, t) + 6.0f * Rite.ease(12.1, 14.12, t));
                m.player.setYRot(180.0f * (Rite.ease(1.9, 3.0, t) - Rite.ease(12.3, 13.8, t)));
            }
            if (mode.startsWith("stall") && (n == 14 || n == 110 || n == 182 || n == 222)) {
                System.out.println("[STUDIO] stall 1.2s at tick " + n);
                try {
                    Thread.sleep(1200L);
                }
                catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            if (mode.equals("death")) {
                if (n == 212) {
                    m.player.connection.sendCommand("kill @s");
                }
                if (n == 295) {
                    m.player.connection.sendCommand("genesis status");
                }
                if (n == 301) {
                    m.player.connection.sendCommand("attribute @s minecraft:gravity get");
                }
                if (n == 323) {
                    m.stop();
                }
            } else if (mode.startsWith("bench")) {
                if (n == 326 || n == 652) {
                    m.player.setXRot(0.0f);
                    m.player.setYRot(0.0f);
                    m.options.setCameraType(n == 326 ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_FRONT);
                    System.out.println("[STUDIO] bench " + String.valueOf(m.options.getCameraType()) + " location=" + String.valueOf(m.player.position()));
                    m.player.connection.sendCommand("genesis test");
                }
                if (n == 980) {
                    m.stop();
                }
            } else if (mode.startsWith("check")) {
                if (n == 48) {
                    m.player.connection.sendCommand("genesis cancel");
                }
                if (n == 83) {
                    m.player.connection.sendCommand("difficulty normal");
                }
                if (n == 92) {
                    m.player.connection.sendCommand("kill @e[type=minecraft:husk]");
                }
                if (n == 100) {
                    m.player.connection.sendCommand("summon minecraft:husk ~3 ~ ~ {NoAI:1b,PersistenceRequired:1b}");
                }
                if (n == 102) {
                    m.player.connection.sendCommand("summon minecraft:husk ~30 ~ ~ {NoAI:1b,PersistenceRequired:1b}");
                }
                if (n == 110) {
                    m.player.connection.sendCommand("genesis cast");
                }
                if (n == 415) {
                    m.player.connection.sendCommand("execute positioned 34.5 153 12.5 if entity @e[type=minecraft:husk,distance=..24]");
                }
                if (n == 417) {
                    m.player.connection.sendCommand("execute positioned 34.5 153 12.5 if entity @e[type=minecraft:husk,distance=24..40]");
                }
                if (n == 420) {
                    m.player.connection.sendCommand("genesis cast");
                }
                if (n == 424) {
                    m.player.connection.sendCommand("genesis status");
                }
                if (n == 440) {
                    m.stop();
                }
            } else if (stop > 0 && ticks > stop + 24 || n > 365) {
                m.stop();
            }
        }
    }

    static void write(Path path, ByteBuffer src) throws IOException {
        try (FileChannel f = FileChannel.open(path, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);){
            while (src.hasRemaining()) {
                f.write(src);
            }
        }
    }

    static void prepare(int size) {
        recorder = Executors.newSingleThreadExecutor(r -> {
            Thread thread = new Thread(r, "Genesis studio output");
            thread.setDaemon(true);
            return thread;
        });
        for (int i = 0; i < 48; ++i) {
            available.add(BufferUtils.createByteBuffer((int)size));
        }
    }

    static void ended(Rite.Cast c) {
        if (recorder != null) {
            recorder.shutdown();
            try {
                if (!recorder.awaitTermination(60L, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Film queue timeout");
                }
            }
            catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            if (writeFailure != null) {
                throw new IllegalStateException(writeFailure);
            }
            recorder = null;
            available.clear();
        }
        stop = ticks;
        System.out.println("[STUDIO] final camera frames " + count + " player " + String.valueOf(Rite.mc.player.position()));
    }

    static void capture(GameRenderer r, Rite.Cast c) {
        if (clock >= 0.0f && c != null) {
            if (queue.isEmpty()) {
                return;
            }
            float now = queue.poll().floatValue();
            Studio.grab(r, Path.of("live", "%05d.rgba".formatted(Math.round(now * 1000.0f))));
            if (Rite.broken) {
                verdict = "failed while drawing " + now;
            }
            if (queue.isEmpty()) {
                Studio.finish();
            } else {
                clock = queue.peek().floatValue();
            }
            return;
        }
        if (!Rite.lab || c == null || mode.startsWith("check") || mode.startsWith("bench") || mode.startsWith("stall")) {
            return;
        }
        int i = Math.round(c.time * 30.0f);
        if (mode.contains("film")) {
            if (i <= last || i > 449) {
                return;
            }
            last = i;
            if (mode.contains("tail") && i < 258) {
                return;
            }
        } else if (count >= marks.length || (double)c.time < marks[count]) {
            return;
        }
        Studio.grab(r, Path.of("takes", mode, "%05d.rgba".formatted(Math.round(c.time * 1000.0f))));
        if (count++ % 30 == 0) {
            System.out.println("[STUDIO] " + w + "x" + h + " " + c.time + " player " + String.valueOf(Rite.mc.player.position()));
        }
    }

    static void grab(GameRenderer r, Path path) {
        RenderTarget target = r.mainRenderTarget();
        w = target.width;
        h = target.height;
        if (frame == 0) {
            frame = GL33C.glGenFramebuffers();
        }
        if (recorder != null) {
            try {
                pixels = available.take();
            }
            catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            if (pixels.capacity() != w * h * 4) {
                throw new IllegalStateException("Do not resize during a take");
            }
        } else if (pixels == null || pixels.capacity() != w * h * 4) {
            pixels = BufferUtils.createByteBuffer((int)(w * h * 4));
        }
        int prev = GL33C.glGetInteger((int)36010);
        GL33C.glBindFramebuffer((int)36008, (int)frame);
        GL33C.glFramebufferTexture2D((int)36008, (int)36064, (int)3553, (int)((GlTexture)target.getColorTexture()).glId(), (int)0);
        pixels.clear();
        GL33C.glReadPixels((int)0, (int)0, (int)w, (int)h, (int)6408, (int)5121, (ByteBuffer)pixels);
        GL33C.glBindFramebuffer((int)36008, (int)prev);
        try {
            Files.createDirectories(path.getParent(), new FileAttribute[0]);
            if (recorder == null) {
                Studio.write(path, pixels);
            } else {
                ByteBuffer copy = pixels;
                pixels = null;
                recorder.execute(() -> {
                    try {
                        Studio.write(path, copy);
                    }
                    catch (Throwable error) {
                        writeFailure = error;
                    }
                    finally {
                        available.add(copy);
                    }
                });
            }
        }
        catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    static {
        double[] dArray;
        mode = Rite.lab ? System.getProperty("genesis.studio") : "";
        eyeTrack = new Vector3f();
        lookTrack = new Vector3f();
        clock = -1.0f;
        queue = new ArrayDeque();
        verdict = "";
        ticket = "";
        last = -1;
        begin = -1;
        stop = -1;
        if (mode.startsWith("distances")) {
            double[] dArray2 = new double[8];
            dArray2[0] = 5.7;
            dArray2[1] = 6.3;
            dArray2[2] = 7.2;
            dArray2[3] = 8.2;
            dArray2[4] = 9.0;
            dArray2[5] = 9.35;
            dArray2[6] = 11.8;
            dArray = dArray2;
            dArray2[7] = 12.6;
        } else {
            double[] dArray3 = new double[33];
            dArray3[0] = 0.6;
            dArray3[1] = 1.6;
            dArray3[2] = 2.4;
            dArray3[3] = 3.0;
            dArray3[4] = 3.3;
            dArray3[5] = 3.7;
            dArray3[6] = 4.3;
            dArray3[7] = 4.8;
            dArray3[8] = 5.1;
            dArray3[9] = 5.4;
            dArray3[10] = 5.9;
            dArray3[11] = 6.5;
            dArray3[12] = 7.0;
            dArray3[13] = 7.5;
            dArray3[14] = 8.0;
            dArray3[15] = 8.5;
            dArray3[16] = 8.85;
            dArray3[17] = 8.95;
            dArray3[18] = 9.05;
            dArray3[19] = 9.15;
            dArray3[20] = 9.3;
            dArray3[21] = 9.5;
            dArray3[22] = 9.7;
            dArray3[23] = 9.85;
            dArray3[24] = 10.0;
            dArray3[25] = 10.15;
            dArray3[26] = 10.6;
            dArray3[27] = 11.05;
            dArray3[28] = 11.2;
            dArray3[29] = 11.5;
            dArray3[30] = 12.2;
            dArray3[31] = 13.2;
            dArray = dArray3;
            dArray3[32] = 14.2;
        }
        marks = dArray;
        available = new ArrayBlockingQueue(48);
    }
}

