package genesis;

import java.util.IdentityHashMap;
import static org.lwjgl.openal.AL10.*;
import static org.lwjgl.openal.ALC10.*;
import static org.lwjgl.openal.EXTEfx.*;
import org.lwjgl.openal.ALC;
import org.lwjgl.openal.AL;

/** All fields are guarded by this class. Channel calls come from the sound executor.
 * Never touch Options, category buses, or the system mixer. The three film sources bypass this layer. */
public final class SoundVeil {
    private static final class Voice {
        final int id;
        float wanted;
        boolean attached;
        Voice(int id,float value){this.id=id;wanted=value;}
    }
    private static final IdentityHashMap<Object,Voice> channels=new IdentityHashMap<>();
    private static float multiplier=1, hf=1, listener=1;
    private static int filter;
    private static long owner;
    private static Object device;
    private static boolean sealed;
    private static boolean same(){
        return owner!=0 && owner==alcGetCurrentContext() && device==AL.getCapabilities();
    }
    private static void attach(Voice v){
        // OpenAL copies EFX parameters to the source at attachment, not at filter creation.
        if(filter!=0 && hf<.999f){
            alSourcei(v.id,AL_DIRECT_FILTER,filter);v.attached=true;
        }else if(v.attached){
            alSourcei(v.id,AL_DIRECT_FILTER,AL_FILTER_NULL);v.attached=false;
        }
    }
    public static synchronized void gain(Object channel,int id,int parameter,float value){
        Voice v=channels.get(channel);
        if(v==null||v.id!=id){v=new Voice(id,value);channels.put(channel,v);}
        v.wanted=value;
        alSourcef(id,parameter,value*(same()?multiplier:1));
    }
    public static synchronized void playing(Object channel,int id){
        Voice v=channels.get(channel);
        if(v==null){v=new Voice(id,alGetSourcef(id,AL_GAIN));channels.put(channel,v);}
        if(same()){
            alSourcef(id,AL_GAIN,v.wanted*multiplier);attach(v);
        }
    }
    public static synchronized void release(Object channel){channels.remove(channel);}
    private static void seal(boolean silence){
        if(silence==sealed)return;
        if(silence){
            listener=alGetListenerf(AL_GAIN);
            alListenerf(AL_GAIN,0);
        }else if(alGetListenerf(AL_GAIN)==0) alListenerf(AL_GAIN,listener);
        sealed=silence;
        System.out.println("[Veil] silence="+silence+" gain="+alGetListenerf(AL_GAIN)+" channels="+channels.size());
    }
    public static synchronized void apply(float t){
        if(!same()){
            reset();
            long context=alcGetCurrentContext();
            if(context==0)return;
            owner=context;device=AL.getCapabilities();
            if(ALC.getCapabilities().ALC_EXT_EFX){
                filter=alGenFilters();
                if(filter!=0){
                    alFilteri(filter,AL_FILTER_TYPE,AL_FILTER_LOWPASS);
                    alFilterf(filter,AL_LOWPASS_GAIN,1);
                }
                if(alGetError()!=AL_NO_ERROR){if(filter!=0)alDeleteFilters(filter);filter=0;}
            }
            System.out.println("[Veil] caster filter="+(filter!=0)+" channels="+channels.size());
        }
        float arrival=Rite.ease(.12,3.25,t), draw=Rite.ease(6.4,Cue.POINT-.3,t);
        float back=Rite.ease(Cue.BANG+.4,14.98,t);
        float level=(1-.59f*arrival)*(1-draw);
        level+=(1-level)*back;
        float high=(1-.84f*arrival)*(1-.994f*draw);
        high+=(1-high)*back;
        boolean quiet=t>=Cue.POINT && t<Cue.BANG;
        if(quiet)seal(true);
        if(Math.abs(high-hf)>.0008f||high==1||Math.abs(level-multiplier)>.0008f||level==0||level==1){
            boolean change=hf!=high;
            hf=high;multiplier=level;
            if(change && filter!=0)alFilterf(filter,AL_LOWPASS_GAINHF,hf);
            for(Voice v:channels.values()){
                if(!alIsSource(v.id))continue;
                alSourcef(v.id,AL_GAIN,v.wanted*multiplier);
                if(change)attach(v);
            }
        }
        if(!quiet)seal(false);
    }
    public static synchronized void reset(){
        if(owner==0)return;
        try{
            if(same()){
                seal(false);
                for(Voice v:channels.values())if(alIsSource(v.id)){
                    alSourcef(v.id,AL_GAIN,v.wanted);
                    if(v.attached)alSourcei(v.id,AL_DIRECT_FILTER,AL_FILTER_NULL);
                }
                if(filter!=0)alDeleteFilters(filter);
                System.out.println("[Veil] restored channels="+channels.size()+" listener="+alGetListenerf(AL_GAIN));
            }
        }finally{
            for(Voice v:channels.values())v.attached=false;
            filter=0;owner=0;device=null;hf=multiplier=1;sealed=false;
        }
    }
}
