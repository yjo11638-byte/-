package genesis;

import com.mojang.blaze3d.vertex.PoseStack;
import java.io.*;
import java.lang.reflect.Method;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

public final class Rite {
    static final Minecraft mc=Minecraft.getInstance();
    static final boolean lab=System.getProperty("genesis.studio")!=null && Files.isRegularFile(Path.of(".genesis-lab"));
    static final Map<String,Cast> active=new LinkedHashMap<>();
    static boolean smooth=true,soft, still=true, film=true, metrics=true, broken;
    static float volume=.85f;
    static Object level;
    static long tick;
    static float ease(double a,double b,double s){
        double x=Math.clamp((s-a)/(b-a),0,1);
        return (float)(x*x*(3-2*x));
    }
    static {
        Properties p=new Properties();
        var file=mc.gameDirectory.toPath().resolve("config/genesis-client.properties");
        try{
            if(!Files.exists(file)){
                Files.createDirectories(file.getParent());
                Files.writeString(file,"""
                    # true limits brightness, removes the impact flash and lens pull
                    reduceFlashes=false
                    reduceShake=true
                    smoothEdges=true
                    # optional camera travel for the caster in FRONT third-person view
                    cinematicCamera=true
                    volume=0.85
                    metrics=true
                    """);
            }
            try(var in=Files.newInputStream(file)){p.load(in);}
            smooth=Boolean.parseBoolean(p.getProperty("smoothEdges","true"));
            soft=Boolean.parseBoolean(p.getProperty("reduceFlashes","false"));
            still=Boolean.parseBoolean(p.getProperty("reduceShake","true"));
            film=Boolean.parseBoolean(p.getProperty("cinematicCamera","true"));
            metrics=Boolean.parseBoolean(p.getProperty("metrics","true"));
            volume=Math.clamp(Float.parseFloat(p.getProperty("volume","0.85")),0,1);
            if(!Float.isFinite(volume))volume=0;
        }catch(Exception e){System.err.println("[GENESIS] Client settings "+e);}
    }
    static final class Cast {
        final String id; final UUID who;
        final Vec3 origin;
        final float yaw, radius;
        final double[] samples=new double[16000];
        int frames;
        long seen, last;
        double sync;
        float time;
        Cast(String[] a){
            id=a[2]; who=UUID.fromString(a[9]);
            origin=new Vec3(Double.parseDouble(a[4]),Double.parseDouble(a[5]),Double.parseDouble(a[6]));
            yaw=Float.parseFloat(a[7]);radius=Math.clamp(Float.parseFloat(a[8]),150,250);
            if(!Double.isFinite(origin.lengthSqr()) || !Float.isFinite(yaw+radius))throw new IllegalArgumentException();
        }
        boolean mine(){return mc.player!=null && who.equals(mc.player.getUUID());}
        void frame(){
            long now=System.nanoTime();
            if(last!=0&&!mc.isPaused()&&frames<samples.length)samples[frames++]=(now-last)*1e-6;
            last=now;
            if(!mc.isPaused()){
                double t=(now*1e-9-sync);
                time=(float)Math.clamp(t,0,15);
                if(lab&&Studio.mode.contains("film"))time=Math.clamp(Math.round(time*30),Math.max(0,Studio.last),Studio.last+1)/30f;
            }else sync=now*1e-9-time;
        }
        void report(){
            if(metrics&&frames>0){
                Arrays.sort(samples,0,frames);
                double sum=Arrays.stream(samples,0,frames).sum();
                System.out.printf(Locale.ROOT,"[GENESIS] client %s time=%.3f frames=%d fps=%.2f p95_ms=%.2f p99_ms=%.2f max_ms=%.2f%n",id,time,frames,frames*1000/sum,samples[(int)(frames*.95)],samples[(int)(frames*.99)],samples[frames-1]);
            }
        }
    }
    static void remove(String id){
        var old=active.remove(id);
        if(old!=null){old.report();if(lab)Studio.ended(old);}
        if(active.isEmpty())Resonance.end(mc);
    }
    public static boolean accept(Component c){
        String s=c.getStyle().getInsertion();
        if(s==null)s=c.getString();
        if(!s.startsWith("@pg1|"))return false;
        try{
            String[] a=s.split("\\|");
            if(a[1].equals("x")){remove(a[2]);return true;}
            if(!a[1].equals("s")||a.length!=10 || mc.level==null)return true;
            double seconds=Math.clamp(Integer.parseInt(a[3]),0,300)*.05;
            if(active.size()>=8 && !active.containsKey(a[2]))return true;
            var cast=active.computeIfAbsent(a[2],k->new Cast(a));
            cast.seen=tick;
            double now=System.nanoTime()*1e-9;
            double correction=now-cast.sync-seconds;
            if(cast.sync==0||Math.abs(correction)>.14){cast.sync=now-seconds;cast.time=(float)seconds;}
            else cast.sync+=.3*correction;
        }catch(RuntimeException invalid){System.err.println("[GENESIS] Ignored malformed event");}
        return true;
    }
    public static void pulse(Minecraft m){
        if(!m.isPaused())tick++;
        if(level!=m.level){
            if(Vision.hdr!=0)Vision.release();
            level=m.level;
            for(String id:List.copyOf(active.keySet()))remove(id);
        }
        if(!active.isEmpty())for(Cast c:List.copyOf(active.values()))
            if(tick-c.seen>40||m.player==null)remove(c.id);
        if(lab)Studio.pulse(m);
    }
    static Cast focus(){
        Cast best=null; double d=Double.POSITIVE_INFINITY;
        if(mc.player==null)return null;
        for(var c:active.values()){
            if(c.mine())return c;
            double r=c.origin.distanceToSqr(mc.player.position());
            if(r<d){best=c;d=r;}
        }
        return best;
    }
    public static void pose(PlayerModel p, AvatarRenderState s){
        if(mc.level==null)return;
        for(Cast c:active.values()){
            var e=mc.level.getEntity(s.id);
            if(e==null||!e.getUUID().equals(c.who))continue;
            float t=c.time,g=ease(.2,2,t)-ease(11.5,14.9,t),open=ease(5.3,7.9,t)-ease(8,9.22,t),lift=ease(7.7,9.25,t)-ease(10,10.46,t);
            p.rightArm.xRot=-.29f*g-1.55f*lift;
            p.leftArm.xRot=-.31f*g;
            p.rightArm.zRot=.12f*g+.76f*open;
            p.leftArm.zRot=-p.rightArm.zRot;
            p.head.xRot-=.12f*g;
        }
    }
    public static void gesture(PoseStack p){
        Cast c=focus();if(c==null||!c.mine())return;
        float t=c.time,up=ease(7.8,9.25,t)-ease(10,10.4,t);
        p.translate(-.24f*up,.23f*up-.07f*(ease(10,10.39,t)-ease(10.45,11.2,t)),0);
        p.mulPose(new Quaternionf().rotateZ(.21f*up));
    }
    public static void dolly(Camera cam){
        for(var c:active.values())c.frame();
        var c=focus();
        if(c!=null && c.mine() && mc.options.getCameraType()==CameraType.THIRD_PERSON_FRONT && (film||lab))Studio.track(cam,c);
    }
    public static boolean veil(){
        var c=focus();return !broken&&c!=null&&c.time>1.42f&&c.time<13.86f;
    }
    public static boolean blind(){
        var c=focus();return !broken&&c!=null&&c.time>=9.29f&&c.time<10.05f;
    }
    public static void draw(GameRenderer r,org.joml.Matrix4f projection){
        if(!broken && Vision.vao==0 && r.mainRenderTarget().getColorTexture() instanceof com.mojang.blaze3d.opengl.GlTexture){
            try(var saved=new Vision.State()){Vision.initialize();}
            catch(Throwable e){broken=true;e.printStackTrace();}
        }
        var c=focus();
        if(c==null){if(Vision.hdr!=0&&tick-Vision.recent>180)Vision.release();return;}
        if(broken)return;
        Vision.recent=tick;
        try{
            Resonance.play(mc,c.id,c.time,c.origin.x,c.origin.y+4,c.origin.z,volume);
            Vision.paint(r,c,active.values(),projection);
        }catch(Throwable e){broken=true;Resonance.end(mc);e.printStackTrace();}
    }
    public static void after(GameRenderer r){if(lab)Studio.capture(r,focus());}
}
