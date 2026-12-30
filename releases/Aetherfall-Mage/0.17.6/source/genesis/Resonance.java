/*
 * Decompiled with CFR 0.152.
 */
package genesis;

import genesis.Rite;
import genesis.SoundVeil;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.ALCapabilities;
import org.lwjgl.system.MemoryUtil;

final class Resonance {
    private static final int RATE = 44100;
    private static final int[] voices = new int[3];
    private static final int[] buffers = new int[3];
    private static long context;
    private static ALCapabilities caps;
    private static String active;
    private static String failed;
    private static boolean paused;
    private static boolean held;
    private static float pitch;
    private static float drift;

    Resonance() {
    }

    private static float ease(float a, float b, float t) {
        return Rite.ease(a, b, t);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static void load(int i, String name) throws IOException {
        try (InputStream stream = Resonance.class.getResourceAsStream("/assets/aetherfall/genesis/" + name + ".wav");){
            if (stream == null) {
                throw new IOException("Missing sound " + name);
            }
            stream.skipNBytes(44L);
            byte[] samples = stream.readAllBytes();
            if (samples.length != 1323000) {
                throw new IOException("Unexpected duration " + name);
            }
            ByteBuffer data = MemoryUtil.memAlloc((int)samples.length);
            try {
                Resonance.buffers[i] = AL10.alGenBuffers();
                Resonance.voices[i] = AL10.alGenSources();
                if (buffers[i] == 0 || voices[i] == 0) {
                    AL10.alGetError();
                    throw new IOException("No available OpenAL source");
                }
                AL10.alBufferData((int)buffers[i], (int)4353, (ByteBuffer)data.put(samples).flip(), (int)44100);
                AL10.alSourcei((int)voices[i], (int)4105, (int)buffers[i]);
                AL10.alSourcef((int)voices[i], (int)4129, (float)0.0f);
                AL10.alSourcei((int)voices[i], (int)514, (int)(i == 1 ? 1 : 0));
                if (AL10.alGetError() != 0) {
                    throw new IOException("OpenAL buffer setup failed");
                }
            }
            finally {
                MemoryUtil.memFree((ByteBuffer)data);
            }
        }
    }

    static void play(Minecraft mc, String id, float sceneSeconds, double x, double y, double z, float yaw, float volume, boolean caster) {
        if (!(id != null && sceneSeconds >= 0.0f && sceneSeconds < 15.0f && volume > 0.0f)) {
            Resonance.end(mc);
            return;
        }
        if (id.equals(failed)) {
            return;
        }
        try {
            long now = ALC10.alcGetCurrentContext();
            if (now == 0L) {
                Resonance.end(mc);
                return;
            }
            if (!id.equals(active) || now != context || AL.getCapabilities() != caps) {
                Resonance.end(mc);
                context = now;
                caps = AL.getCapabilities();
                active = id;
                Resonance.load(0, "origin");
                Resonance.load(1, "veil");
                Resonance.load(2, "height");
                System.out.println("[Genesis] OpenAL voices ready");
                return;
            }
            if (caster) {
                SoundVeil.apply(sceneSeconds);
            } else {
                SoundVeil.reset();
            }
            if (mc.isPaused()) {
                if (!paused) {
                    AL10.alSourcePausev((int[])voices);
                }
                paused = true;
                return;
            }
            float t = sceneSeconds;
            float gain = Math.min(1.0f, volume) * mc.options.getFinalSoundSourceVolume(SoundSource.PLAYERS);
            if (t >= 10.3f && t < 11.0f) {
                if (!held) {
                    AL10.alSourcePausev((int[])voices);
                    held = true;
                }
                for (int v : voices) {
                    AL10.alSourcef((int)v, (int)4106, (float)0.0f);
                }
                return;
            }
            if (!caster) {
                gain *= 0.56f;
            }
            double distance = Math.sqrt(mc.gameRenderer.mainCamera().position().distanceToSqr(x, y, z));
            float far = Resonance.ease(8.0f, 245.0f, (float)distance);
            AL10.alSource3f((int)voices[0], (int)4100, (float)((float)x), (float)((float)y + 1.0f), (float)((float)z));
            AL10.alSourcef((int)voices[0], (int)4106, (float)(gain * (1.0f - 0.68f * far)));
            AL10.alSourcef((int)voices[1], (int)4106, (float)(gain * (1.0f - 0.32f * far)));
            double theta = Math.toRadians(yaw);
            float arc = Resonance.ease(5.6f, 7.6f, t) - Resonance.ease(11.0f, 13.0f, t);
            float close = 1.0f - Resonance.ease(8.9f, 10.3f, t) + Resonance.ease(11.0f, 13.2f, t);
            float lateral = (float)(Math.cos(2.2 * (double)t) * 35.0 * (double)close * (1.0 - 0.66 * (double)arc));
            float depth = (52.0f - 68.0f * arc) * close;
            AL10.alSource3f((int)voices[2], (int)4100, (float)((float)(x + (double)lateral * Math.cos(theta) + (double)depth * Math.sin(theta))), (float)((float)y + (121.0f - 59.0f * arc) * close), (float)((float)(z + (double)lateral * Math.sin(theta) - (double)depth * Math.cos(theta))));
            AL10.alSourcef((int)voices[2], (int)4106, (float)(gain * (1.0f - 0.48f * far)));
            int state = AL10.alGetSourcei((int)voices[0], (int)4112);
            if (state == 4116 && t > 14.7f) {
                return;
            }
            float delta = t - AL10.alGetSourcef((int)voices[0], (int)4132);
            if (state != 4114 || paused || held || Math.abs(delta) > 0.098f) {
                if (state == 4114) {
                    AL10.alSourcePausev((int[])voices);
                }
                for (int voice : voices) {
                    AL10.alSourcef((int)voice, (int)4132, (float)t);
                }
                AL10.alSourcePlayv((int[])voices);
                if (held) {
                    System.out.println("[Veil] collapse resumed at " + t);
                }
                held = false;
                paused = false;
                drift = 0.0f;
            } else {
                float rate;
                drift += (delta - drift) * 0.06f;
                float bend = t < 4.85f ? 0.015f : 0.006f;
                float f = rate = Math.abs(drift) < 0.012f ? 1.0f : 1.0f + Math.clamp(drift * 0.4f, -bend, bend);
                if (Math.abs(rate - pitch) > 0.001f || rate == 1.0f && pitch != 1.0f) {
                    for (int voice : voices) {
                        AL10.alSourcef((int)voice, (int)4099, (float)rate);
                    }
                    pitch = rate;
                }
            }
        }
        catch (Exception | LinkageError ex) {
            Resonance.end(mc);
            failed = id;
            System.err.println("[Genesis] Sound disabled for this cast: " + String.valueOf(ex));
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    static void end(Minecraft mc) {
        failed = null;
        try {
            SoundVeil.reset();
        }
        catch (LinkageError | RuntimeException e) {
            System.err.println("[Veil] release " + String.valueOf(e));
        }
        if (active == null) {
            return;
        }
        try {
            if (context != 0L && ALC10.alcGetCurrentContext() == context && caps == AL.getCapabilities()) {
                for (int v : voices) {
                    if (v == 0 || !AL10.alIsSource((int)v)) continue;
                    AL10.alSourceStop((int)v);
                    AL10.alDeleteSources((int)v);
                }
                for (int b : buffers) {
                    if (b == 0 || !AL10.alIsBuffer((int)b)) continue;
                    AL10.alDeleteBuffers((int)b);
                }
            }
        }
        catch (LinkageError | RuntimeException ex) {
            System.err.println("[Genesis] Audio context released: " + String.valueOf(ex));
        }
        finally {
            Arrays.fill(voices, 0);
            Arrays.fill(buffers, 0);
            context = 0L;
            caps = null;
            active = null;
            paused = false;
            held = false;
            pitch = 1.0f;
            drift = 0.0f;
        }
    }

    static {
        pitch = 1.0f;
    }
}

