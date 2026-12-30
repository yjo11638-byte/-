package genesis;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.ALCapabilities;
import org.lwjgl.system.MemoryUtil;
import static org.lwjgl.openal.AL10.*;
import static org.lwjgl.openal.AL11.AL_SEC_OFFSET;
import static org.lwjgl.openal.ALC10.alcGetCurrentContext;

/** Render-thread control of three coherent, non-looping voices in Minecraft's own context. */
final class Resonance {
    private static final int RATE = 44100;
    private static final int[] voices = new int[3], buffers = new int[3];
    private static long context;
    private static ALCapabilities caps;
    private static String active, failed;
    private static boolean paused,held;
    private static float pitch=1,drift;
    private static float ease(float a,float b,float t){return Rite.ease(a,b,t);}

    private static final byte[][] samplesByStem=new byte[3][];
    private static final String[] names={"origin","veil","height"};
    private static byte[] samples(int i) throws IOException {
        if(samplesByStem[i]!=null)return samplesByStem[i];
        String name=names[i];
        try (var stream = Resonance.class.getResourceAsStream("/assets/aetherfall/genesis/"+name+".wav")) {
            if (stream == null) throw new IOException("Missing sound "+name);
            stream.skipNBytes(44); // fixed PCM16 mono header, see Atelier/Sound/mix.py
            byte[] samples = stream.readAllBytes();
            if (samples.length != RATE*30) throw new IOException("Unexpected duration "+name);
            return samplesByStem[i]=samples;
        }
    }

    /** Decode once while the scene loads. Only plain PCM is cached: device
     * buffers, filters and voices are still created and released per cast. */
    static void prepare() {
        try {
            for(int i=0;i<3;i++)samples(i);
        }catch(IOException ex){System.err.println("[Genesis] Sound preload skipped: "+ex);}
    }

    private static void load(int i) throws IOException {
            byte[] samples=samples(i);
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

    static void play(Minecraft mc, String id, float sceneSeconds, double x, double y, double z, float yaw, float volume, boolean caster) {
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
                for(int i=0;i<3;i++)load(i);
                System.out.println("[Genesis] OpenAL voices ready");
                return;                      // reading took time that this frame's clock knows nothing of: begin with the next one
            }
            if(caster)SoundVeil.apply(sceneSeconds);else SoundVeil.reset();
            if (mc.isPaused()) {
                if (!paused) alSourcePausev(voices);
                paused = true;
                return;
            }
            float t = sceneSeconds;
            float gain = Math.min(1f, volume)*mc.options.getFinalSoundSourceVolume(SoundSource.PLAYERS);
            if(t >= Cue.HUSH && t < Cue.BANG){
                if(!held){alSourcePausev(voices);held=true;}
                for (int v:voices)alSourcef(v,AL_GAIN,0);
                return;
            }
            if(!caster)gain*=.56f;
            double distance = Math.sqrt(mc.gameRenderer.mainCamera().position().distanceToSqr(x, y, z));
            float far = ease(8f, 245f, (float)distance);
            alSource3f(voices[0], AL_POSITION, (float)x, (float)y+1, (float)z);
            alSourcef(voices[0], AL_GAIN, gain*(1-.68f*far));
            alSourcef(voices[1], AL_GAIN, gain*(1-.32f*far));
            // Air and bronze move from the wing roots to the disk and into the caster's hand.
            double theta=Math.toRadians(yaw);
            float arc=ease(5.6f,7.6f,t)-ease(Cue.BANG,13.f,t);
            float close=1-ease(Cue.CRACK,Cue.POINT,t)+ease(Cue.BANG,13.2f,t);
            float lateral=(float)(Math.cos(2.2*t)*35*close*(1-.66*arc));
            float depth=(52-68*arc)*close;
            alSource3f(voices[2],AL_POSITION,(float)(x+lateral*Math.cos(theta)+depth*Math.sin(theta)),
                (float)y+(121-59*arc)*close,(float)(z+lateral*Math.sin(theta)-depth*Math.cos(theta)));
            alSourcef(voices[2],AL_GAIN,gain*(1-.48f*far));

            int state = alGetSourcei(voices[0], AL_SOURCE_STATE);
            if (state == AL_STOPPED && t > 14.7f) return;
            float delta = t - alGetSourcef(voices[0], AL_SEC_OFFSET);
            // Start together, including a late join. Resync large stalls, never seek per frame.
            if (state != AL_PLAYING || paused || held || Math.abs(delta) > .098f) {
                if (state == AL_PLAYING) alSourcePausev(voices);
                // Avoid dropping the entire leading transient on slower renderers.
                float offset=held&&t>=Cue.BANG&&t<Cue.BANG+.062f?Cue.BANG:t;
                for (int voice : voices) alSourcef(voice, AL_SEC_OFFSET, offset);
                alSourcePlayv(voices);
                if(held)System.out.println("[Veil] collapse resumed at "+t);
                held=false;
                paused = false;
                drift=0;
            } else {
                // The picture follows the server's clock, the voices their own. A jump would be heard, and so would a held
                // chord that bends: walk the difference off by a tenth of a semitone, a little faster before the chord enters.
                drift+=(delta-drift)*.06f;
                float bend=t<Cue.TEAR?.015f:.006f,rate=Math.abs(drift)<.012f?1:1+Math.clamp(drift*.4f,-bend,bend);
                if(Math.abs(rate-pitch)>.001f||rate==1&&pitch!=1){
                    for(int voice:voices)alSourcef(voice,AL_PITCH,rate);
                    pitch=rate;
                }
            }
        } catch (Exception | LinkageError ex) {
            end(mc);
            failed = id;
            System.err.println("[Genesis] Sound disabled for this cast: "+ex);
        }
    }

    static void end(Minecraft mc) {
        failed = null;
        try{ SoundVeil.reset(); }catch(RuntimeException|LinkageError e){System.err.println("[Veil] release "+e);}
        if(active==null)return;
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
            held = false;
            pitch=1;
            drift=0;
        }
    }
}
