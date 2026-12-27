package genesis;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Arrays;
import it.unimi.dsi.fastutil.objects.Object2FloatMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundSource;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.ALCapabilities;
import org.lwjgl.system.MemoryUtil;
import static org.lwjgl.openal.AL10.*;
import static org.lwjgl.openal.AL11.AL_SEC_OFFSET;
import static org.lwjgl.openal.ALC10.alcGetCurrentContext;

/** Render-thread control of two coherent, non-looping voices in Minecraft's own context. */
final class Resonance {
    private static final int RATE = 44100;
    private static final int[] voices = new int[2], buffers = new int[2];
    private static long context;
    private static ALCapabilities caps;
    private static String active, failed;
    private static boolean paused, alignedInRest;

    // These are temporary SoundEngine multipliers. Never touch the saved sliders.
    private static final SoundSource[] buses = {
        SoundSource.MUSIC, SoundSource.RECORDS, SoundSource.AMBIENT, SoundSource.WEATHER,
        SoundSource.BLOCKS, SoundSource.PLAYERS, SoundSource.NEUTRAL, SoundSource.HOSTILE
    };
    private static final float[] before = new float[buses.length], applied = new float[buses.length];
    private static Object2FloatMap<SoundSource> gains;

    // MusicManager also animates this map. Track those changes and restore its latest value.
    @SuppressWarnings("unchecked")
    private static void capture(SoundManager manager) throws ReflectiveOperationException {
        var engine = SoundManager.class.getDeclaredField("soundEngine");
        var busGain = SoundEngine.class.getDeclaredField("gainBySource");
        engine.setAccessible(true);
        busGain.setAccessible(true);
        gains = (Object2FloatMap<SoundSource>)busGain.get(engine.get(manager));
        for (int i = 0; i < buses.length; i++)
            before[i] = applied[i] = gains.getFloat(buses[i]);
    }

    private static float ease(float start, float stop, float t) {
        float u = Math.clamp((t - start)/(stop - start), 0f, 1f);
        return u*u*(3 - 2*u);
    }

    private static void duck(SoundManager sound, float t) {
        if (gains == null) return;
        float dim = ease(0,1.88f,t)*(1-ease(12,15,t));
        float rest = ease(8.8f,9.27f,t)*(1-ease(10.04f,11.5f,t));
        for (int i = 0; i < buses.length; ++i) {
            SoundSource bus = buses[i];
            float actual = gains.getFloat(bus);
            if (actual != applied[i]) before[i] = actual;
            float target = before[i]*(1 - dim*(i < 4 ? .97f : .58f))*(1-rest);
            if (target != actual && (Math.abs(target - actual) >= .003f || target == 0 || t == 15)) {
                sound.updateCategoryVolume(bus, target);
                applied[i] = target;
            }
        }
    }

    private static void load(int i, String name) throws IOException {
        try (var stream = Resonance.class.getResourceAsStream("/assets/aetherfall/genesis/"+name+".wav")) {
            if (stream == null) throw new IOException("Missing sound "+name);
            stream.skipNBytes(44); // fixed PCM16 mono header, see Atelier/Sound/mix.py
            byte[] samples = stream.readAllBytes();
            if (samples.length != RATE*30) throw new IOException("Unexpected duration "+name);
            ByteBuffer data = MemoryUtil.memAlloc(samples.length);
            try {
                buffers[i] = alGenBuffers();
                voices[i] = alGenSources();
                if (buffers[i] == 0 || voices[i] == 0) {
                    alGetError();
                    throw new IOException("No available OpenAL source");
                }
                alBufferData(buffers[i], AL_FORMAT_MONO16, data.put(samples).flip(), RATE);
                alSourcei(voices[i], AL_BUFFER, buffers[i]);
                alSourcef(voices[i], AL_ROLLOFF_FACTOR, 0);
                alSourcei(voices[i], AL_SOURCE_RELATIVE, i == 1 ? AL_TRUE : AL_FALSE);
                if (alGetError() != AL_NO_ERROR) throw new IOException("OpenAL buffer setup failed");
            } finally {
                MemoryUtil.memFree(data);
            }
        }
    }

    static void play(Minecraft mc, String id, float sceneSeconds, double x, double y, double z, float volume) {
        if (id == null || !(sceneSeconds >= 0 && sceneSeconds < 15) || !(volume > 0)) {
            end(mc);
            return;
        }
        if (id.equals(failed)) return;
        try {
            long now = alcGetCurrentContext();
            if (now == 0) { end(mc); return; }
            if (!id.equals(active) || now != context || AL.getCapabilities() != caps) {
                end(mc);
                context = now;
                caps = AL.getCapabilities();
                active = id;
                load(0, "origin");
                load(1, "veil");
                capture(mc.getSoundManager());
                System.out.println("[Genesis] OpenAL voices ready");
            }
            if (mc.isPaused()) {
                if (!paused) alSourcePausev(voices);
                paused = true;
                return;
            }
            float t = sceneSeconds;
            float gain = Math.min(1f, volume)*mc.options.getFinalSoundSourceVolume(SoundSource.PLAYERS);
            // Suppress any late audio while server frames are held on the single point.
            if (t >= 9.30f && t < 10f) gain = 0f;
            double distance = Math.sqrt(mc.gameRenderer.mainCamera().position().distanceToSqr(x, y, z));
            float far = ease(8f, 245f, (float)distance);
            alSource3f(voices[0], AL_POSITION, (float)x, (float)y+1, (float)z);
            alSourcef(voices[0], AL_GAIN, gain*(1-.68f*far));
            alSourcef(voices[1], AL_GAIN, gain*(1-.32f*far));
            duck(mc.getSoundManager(), t);
            int state = alGetSourcei(voices[0], AL_SOURCE_STATE);
            if (state == AL_STOPPED && t > 14.7f) return;
            float delta = t - alGetSourcef(voices[0], AL_SEC_OFFSET);
            // Start together, including a late join. Resync large stalls, never seek per frame.
            boolean realign = !alignedInRest && t >= 9.42f && t < 9.91f;
            if (realign) alignedInRest = true;
            if (state != AL_PLAYING || paused || Math.abs(delta) > .145f ||
                    (realign && Math.abs(delta) > .025f)) {
                if (state == AL_PLAYING) alSourcePausev(voices);
                for (int voice : voices) alSourcef(voice, AL_SEC_OFFSET, t);
                alSourcePlayv(voices);
                paused = false;
            }
        } catch (Exception | LinkageError ex) {
            end(mc);
            failed = id;
            System.err.println("[Genesis] Sound disabled for this cast: "+ex);
        }
    }

    static void end(Minecraft mc) {
        failed = null;
        if (active == null) return;
        try {
            if (gains != null) duck(mc.getSoundManager(), 15);
        } catch (RuntimeException ex) {
            System.err.println("[Genesis] Sound bus reset: "+ex);
        } finally {
            gains = null;
        }
        try {
            // A device restart invalidates names. Never delete from a replacement context.
            if (context != 0 && alcGetCurrentContext() == context && caps == AL.getCapabilities()) {
                for (int v : voices) if (v != 0 && alIsSource(v)) {
                    alSourceStop(v);
                    alDeleteSources(v);
                }
                for (int b : buffers) if (b != 0 && alIsBuffer(b)) alDeleteBuffers(b);
            }
        } catch (RuntimeException | LinkageError ex) {
            System.err.println("[Genesis] Audio context released: "+ex);
        } finally {
            Arrays.fill(voices, 0);
            Arrays.fill(buffers, 0);
            context = 0;
            caps = null;
            active = null;
            paused = false;
            alignedInRest = false;
        }
    }
}
