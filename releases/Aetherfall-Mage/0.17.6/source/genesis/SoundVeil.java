/*
 * Decompiled with CFR 0.152.
 */
package genesis;

import genesis.Rite;
import java.util.IdentityHashMap;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.ALC;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.EXTEfx;

public final class SoundVeil {
    private static final IdentityHashMap<Object, Voice> channels = new IdentityHashMap();
    private static float multiplier = 1.0f;
    private static float hf = 1.0f;
    private static float listener = 1.0f;
    private static int filter;
    private static long owner;
    private static Object device;
    private static boolean sealed;

    private static boolean same() {
        return owner != 0L && owner == ALC10.alcGetCurrentContext() && device == AL.getCapabilities();
    }

    private static void attach(Voice v) {
        if (filter != 0 && hf < 0.999f) {
            AL10.alSourcei((int)v.id, (int)131077, (int)filter);
            v.attached = true;
        } else if (v.attached) {
            AL10.alSourcei((int)v.id, (int)131077, (int)0);
            v.attached = false;
        }
    }

    public static synchronized void gain(Object channel, int id, int parameter, float value) {
        Voice v = channels.get(channel);
        if (v == null || v.id != id) {
            v = new Voice(id, value);
            channels.put(channel, v);
        }
        v.wanted = value;
        AL10.alSourcef((int)id, (int)parameter, (float)(value * (SoundVeil.same() ? multiplier : 1.0f)));
    }

    public static synchronized void playing(Object channel, int id) {
        Voice v = channels.get(channel);
        if (v == null) {
            v = new Voice(id, AL10.alGetSourcef((int)id, (int)4106));
            channels.put(channel, v);
        }
        if (SoundVeil.same()) {
            AL10.alSourcef((int)id, (int)4106, (float)(v.wanted * multiplier));
            SoundVeil.attach(v);
        }
    }

    public static synchronized void release(Object channel) {
        channels.remove(channel);
    }

    private static void seal(boolean silence) {
        if (silence == sealed) {
            return;
        }
        if (silence) {
            listener = AL10.alGetListenerf((int)4106);
            AL10.alListenerf((int)4106, (float)0.0f);
        } else if (AL10.alGetListenerf((int)4106) == 0.0f) {
            AL10.alListenerf((int)4106, (float)listener);
        }
        sealed = silence;
        System.out.println("[Veil] silence=" + silence + " gain=" + AL10.alGetListenerf((int)4106) + " channels=" + channels.size());
    }

    public static synchronized void apply(float t) {
        boolean quiet;
        if (!SoundVeil.same()) {
            SoundVeil.reset();
            long context = ALC10.alcGetCurrentContext();
            if (context == 0L) {
                return;
            }
            owner = context;
            device = AL.getCapabilities();
            if (ALC.getCapabilities().ALC_EXT_EFX) {
                filter = EXTEfx.alGenFilters();
                if (filter != 0) {
                    EXTEfx.alFilteri((int)filter, (int)32769, (int)1);
                    EXTEfx.alFilterf((int)filter, (int)1, (float)1.0f);
                }
                if (AL10.alGetError() != 0) {
                    if (filter != 0) {
                        EXTEfx.alDeleteFilters((int)filter);
                    }
                    filter = 0;
                }
            }
            System.out.println("[Veil] caster filter=" + (filter != 0) + " channels=" + channels.size());
        }
        float arrival = Rite.ease(0.12, 3.25, t);
        float draw = Rite.ease(6.4, 10.000000190734863, t);
        float back = Rite.ease(11.4, 14.98, t);
        float level = (1.0f - 0.59f * arrival) * (1.0f - draw);
        level += (1.0f - level) * back;
        float high = (1.0f - 0.84f * arrival) * (1.0f - 0.994f * draw);
        high += (1.0f - high) * back;
        boolean bl = quiet = t >= 10.3f && t < 11.0f;
        if (quiet) {
            SoundVeil.seal(true);
        }
        if (Math.abs(high - hf) > 8.0E-4f || high == 1.0f || Math.abs(level - multiplier) > 8.0E-4f || level == 0.0f || level == 1.0f) {
            boolean change = hf != high;
            hf = high;
            multiplier = level;
            if (change && filter != 0) {
                EXTEfx.alFilterf((int)filter, (int)2, (float)hf);
            }
            for (Voice v : channels.values()) {
                if (!AL10.alIsSource((int)v.id)) continue;
                AL10.alSourcef((int)v.id, (int)4106, (float)(v.wanted * multiplier));
                if (!change) continue;
                SoundVeil.attach(v);
            }
        }
        if (!quiet) {
            SoundVeil.seal(false);
        }
    }

    public static synchronized void reset() {
        if (owner == 0L) {
            return;
        }
        try {
            if (SoundVeil.same()) {
                SoundVeil.seal(false);
                for (Voice v : channels.values()) {
                    if (!AL10.alIsSource((int)v.id)) continue;
                    AL10.alSourcef((int)v.id, (int)4106, (float)v.wanted);
                    if (!v.attached) continue;
                    AL10.alSourcei((int)v.id, (int)131077, (int)0);
                }
                if (filter != 0) {
                    EXTEfx.alDeleteFilters((int)filter);
                }
                System.out.println("[Veil] restored channels=" + channels.size() + " listener=" + AL10.alGetListenerf((int)4106));
            }
        }
        catch (Throwable throwable) {
            for (Voice v : channels.values()) {
                v.attached = false;
            }
            filter = 0;
            owner = 0L;
            device = null;
            multiplier = 1.0f;
            hf = 1.0f;
            sealed = false;
            throw throwable;
        }
        for (Voice v : channels.values()) {
            v.attached = false;
        }
        filter = 0;
        owner = 0L;
        device = null;
        multiplier = 1.0f;
        hf = 1.0f;
        sealed = false;
    }

    private static final class Voice {
        final int id;
        float wanted;
        boolean attached;

        Voice(int id, float value) {
            this.id = id;
            this.wanted = value;
        }
    }
}

