package lancer;

import static org.lwjgl.openal.AL10.*;
import static org.lwjgl.openal.AL11.*;
import static org.lwjgl.openal.EXTEfx.*;

import it.unimi.dsi.fastutil.objects.Object2FloatMap;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.ALC10;
import org.lwjgl.system.MemoryUtil;

/** Own 48 kHz sounds inside Minecraft's audio context: placed in the world, with distance, room echo and bus ducking. */
final class Voice {
    private Voice() {}
    private static final String[] NAMES = {"barrage","javelin","rise","swing1", "swing2", "swing3", "swing4", "swing5", "hit1", "hit2", "hit3", "aura_on", "aura_off", "aura_loop", "dash", "wave", "draw", "far_boom", "level"}, SCORE = {"ult_low", "ult_main", "ult_air"};
    private static final Map<String, Integer> buffers = new HashMap<>();
    private static final int[] pool = new int[20], score = new int[3];
    private static final float[] level = new float[20];
    private static final Vec3[] where = new Vec3[20];
    private static int hum, slot, reverb, turn, casting = -1;
    private static float humGain;
    private static long context;
    private static boolean broken, paused;
    private static final SoundSource[] BUS = {SoundSource.MUSIC, SoundSource.RECORDS, SoundSource.AMBIENT, SoundSource.WEATHER, SoundSource.BLOCKS, SoundSource.NEUTRAL, SoundSource.HOSTILE};
    private static final float[] own = new float[BUS.length], put = new float[BUS.length];
    private static Object2FloatMap<SoundSource> gains;

    private static boolean ready() {
        if (broken) return false;
        long c = ALC10.alcGetCurrentContext(); if (c == 0) return false; if (c == context) return true;
        context = c; buffers.clear(); casting = -1; hum = 0; slot = 0;
        try {
            alGetError(); for (String n : NAMES) load(n); for (String n : SCORE) load(n);
            for (int i = 0; i < pool.length; i++) pool[i] = source(); for (int i = 0; i < 3; i++) { score[i] = source(); alSourcei(score[i], AL_BUFFER, buffers.get(SCORE[i])); } alSourcei(score[2], AL_SOURCE_RELATIVE, AL_TRUE);
            hum = source(); alSourcei(hum, AL_BUFFER, buffers.get("aura_loop")); alSourcei(hum, AL_LOOPING, AL_TRUE); humGain = 0;
            if (ALC10.alcIsExtensionPresent(ALC10.alcGetContextsDevice(c), "ALC_EXT_EFX")) {
                reverb = alGenEffects(); alEffecti(reverb, AL_EFFECT_TYPE, AL_EFFECT_REVERB); slot = alGenAuxiliaryEffectSlots(); room(1.4f); for (int s : pool) alSource3i(s, AL_AUXILIARY_SEND_FILTER, slot, 0, AL_FILTER_NULL);
            }
            int e = alGetError(); if (e != 0) throw new IllegalStateException("OpenAL " + e); System.out.println("[Lancer] sound ready, room echo " + (slot != 0)); return true;
        } catch (Exception | LinkageError e) { broken = true; System.err.println("[Lancer] sound off: " + e); return false; }
    }
    private static int source() { int s = alGenSources(); alSourcef(s, AL_ROLLOFF_FACTOR, 0); return s; }
    private static void load(String n) throws java.io.IOException {
        byte[] w = Rig.bytes("sounds/" + n + ".wav"); int ch = w[22] & 255, rate = w[24] & 255 | (w[25] & 255) << 8 | (w[26] & 255) << 16; ByteBuffer d = MemoryUtil.memAlloc(w.length - 44);
        try { int b = alGenBuffers(); alBufferData(b, ch == 1 ? AL_FORMAT_MONO16 : AL_FORMAT_STEREO16, d.put(w, 44, w.length - 44).flip(), rate); buffers.put(n, b); } finally { MemoryUtil.memFree(d); }
    }
    /** Open field: short and faint. Under a roof: long and close. */
    private static void room(float decay) { if (slot == 0) return; alEffectf(reverb, AL_REVERB_DECAY_TIME, decay); alEffectf(reverb, AL_REVERB_GAIN, decay > 1.6f ? .32f : .12f); alEffectf(reverb, AL_REVERB_GAINHF, .6f); alAuxiliaryEffectSloti(slot, AL_EFFECTSLOT_EFFECT, reverb); }

    private static float master() { return Client.volume * Minecraft.getInstance().options.getFinalSoundSourceVolume(SoundSource.PLAYERS); }
    private static float far(Vec3 p, float ref) { double d = Math.sqrt(Minecraft.getInstance().gameRenderer.mainCamera().position().distanceToSqr(p)); return (float) (1 / (1 + Math.pow(d / ref, 1.5))); }
    static void play(String name, Vec3 at, float gain, float pitch) {
        if (!ready() || gain <= 0) return;
        int k = -1; for (int i = 0; i < pool.length && k < 0; i++) { int j = (turn + i) % pool.length; if (alGetSourcei(pool[j], AL_SOURCE_STATE) != AL_PLAYING) k = j; } if (k < 0) k = turn % pool.length; turn = k + 1;
        int s = pool[k]; alSourceStop(s); alSourcei(s, AL_BUFFER, buffers.get(name)); alSourcef(s, AL_PITCH, pitch); alSource3f(s, AL_POSITION, (float) at.x, (float) at.y, (float) at.z); level[k] = gain; where[k] = at; float ref = name.equals("far_boom") ? 160 : 14; alSourcef(s, AL_GAIN, gain * master() * far(at, ref)); alSourcePlay(s);
    }
    static void stage(float skylight) { if (ready() && slot != 0 && Client.frames % 40 == 0) room(skylight > .5f ? 1.1f : 2.6f); }
    /** The hum of an active aura near the listener. */
    static void hum(Vec3 at, float gain) {
        if (hum == 0 && gain <= 0 || !ready()) return; humGain += (gain - humGain) * .12f; int st = alGetSourcei(hum, AL_SOURCE_STATE);
        if (humGain < .01f && gain <= 0) { if (st == AL_PLAYING) alSourceStop(hum); return; }
        if (at != null) alSource3f(hum, AL_POSITION, (float) at.x, (float) at.y + 1, (float) at.z); alSourcef(hum, AL_GAIN, humGain * .30f * master() * (at == null ? 1 : far(at, 9))); if (st != AL_PLAYING) alSourcePlay(hum);
    }
    /** Three layers of the ultimate run on one clock and follow the cast. */
    static void score(Client.Cast c) {
        if (!ready()) return;
        if (c == null) { if (casting != -1) { alSourceStopv(score); casting = -1; duck(0, 0); gains = null; } return; }
        boolean still = Minecraft.getInstance().isPaused(); if (still) { if (!paused) alSourcePausev(score); paused = true; return; }
        float t = c.time, m = master(), d = far(c.origin, 120), near = far(c.origin, 60); if (casting != c.id) { casting = c.id; alSourceStopv(score); capture(); }
        Vec3 at = c.origin.add(0, 1.2, 0); for (int i = 0; i < 2; i++) alSource3f(score[i], AL_POSITION, (float) at.x, (float) at.y, (float) at.z);
        alSourcef(score[0], AL_GAIN, m * d * (Client.lessBass ? .22f : 1)); alSourcef(score[1], AL_GAIN, m * d); alSourcef(score[2], AL_GAIN, m * near * .9f);
        duck(Art.ease(0, 1.4, t) * (1 - Art.ease(16.2, 18, t)) * .82f, Math.max(Art.ease(8.2, 8.6, t) * (1 - Art.ease(9.5, 9.7, t)), Art.ease(14.4, 14.7, t) * (1 - Art.ease(15.1, 15.8, t))));
        int st = alGetSourcei(score[1], AL_SOURCE_STATE); if (st == AL_STOPPED && t > 17.7f || t >= 17.98f) return; float off = t - alGetSourcef(score[1], AL_SEC_OFFSET);
        if (st != AL_PLAYING || paused || Math.abs(off) > .13f || t > 9.0f && t < 9.4f && Math.abs(off) > .02f) { alSourcePausev(score); for (int s : score) alSourcef(s, AL_SEC_OFFSET, t); alSourcePlayv(score); paused = false; }
    }
    // The world grows quiet through temporary gains; the player's sliders are never touched.
    @SuppressWarnings("unchecked") private static void capture() {
        try { var f = SoundManager.class.getDeclaredField("soundEngine"); var g = SoundEngine.class.getDeclaredField("gainBySource"); f.setAccessible(true); g.setAccessible(true); gains = (Object2FloatMap<SoundSource>) g.get(f.get(Minecraft.getInstance().getSoundManager())); for (int i = 0; i < BUS.length; i++) own[i] = put[i] = gains.getFloat(BUS[i]); }
        catch (ReflectiveOperationException | RuntimeException e) { gains = null; }
    }
    private static void duck(float dim, float mute) {
        if (gains == null) return; var sm = Minecraft.getInstance().getSoundManager();
        for (int i = 0; i < BUS.length; i++) { float is = gains.getFloat(BUS[i]); if (is != put[i]) own[i] = is; float to = own[i] * (1 - dim) * (1 - .97f * mute); if (to != is && (Math.abs(to - is) > .004f || dim == 0 && mute == 0)) { sm.updateCategoryVolume(BUS[i], to); put[i] = to; } }
    }
}
