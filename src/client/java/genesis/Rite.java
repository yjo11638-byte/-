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
import static genesis.Cue.*;

public final class Rite {
    static final Minecraft mc=Minecraft.getInstance();
    static final boolean lab=System.getProperty("genesis.studio")!=null && Files.isRegularFile(Path.of(".genesis-lab"));
    static final Map<String,Cast> active=new LinkedHashMap<>();
    /** Ceremonies that are over. Their hole is still in the sky. */
    static final ArrayList<Cast> echoes=new ArrayList<>();
    static boolean smooth=true,soft, still=true, film=true, guide=false, metrics=true, broken;
    static boolean frameGuardian=true, weatherShield=true, isolated, cinemaHud=true;
    static float volume=.85f;
    static Object level;
    static long tick;
    static float ease(double a,double b,double s){
        double x=Math.clamp((s-a)/(b-a),0,1);
        return (float)(x*x*(3-2*x));
    }
    static {
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler,client)->shutdown());
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STOPPING.register(client->shutdown());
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
                    # optional 1st-person tracking for the caster. Look around to disengage.
                    firstPersonGuide=false
                    # Frame the guardian for this caster. Moving the mouse releases the first person guide.
                    guardianFocus=true
                    # Temporarily clear the caster's hotbar, chat feed and crosshair during the guided shot.
                    # A level-up title waits until the shot releases. F1 is never modified.
                    hideCinematicHud=true
                    hideRainDuringGenesis=true
                    # Set true for shader packs that supply incompatible scene depth.
                    isolatedDepth=false
                    volume=0.85
                    metrics=true
                    """);
            }
            try(var in=Files.newInputStream(file)){p.load(in);}
            smooth=Boolean.parseBoolean(p.getProperty("smoothEdges","true"));
            soft=Boolean.parseBoolean(p.getProperty("reduceFlashes","false"));
            still=Boolean.parseBoolean(p.getProperty("reduceShake","true"));
            film=Boolean.parseBoolean(p.getProperty("cinematicCamera","true"));
            guide=Boolean.parseBoolean(p.getProperty("firstPersonGuide","false"));
            frameGuardian=Boolean.parseBoolean(p.getProperty("guardianFocus","true"));
            cinemaHud=Boolean.parseBoolean(p.getProperty("hideCinematicHud","true"));
            weatherShield=Boolean.parseBoolean(p.getProperty("hideRainDuringGenesis","true"));
            isolated=Boolean.parseBoolean(p.getProperty("isolatedDepth","false"));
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
        float startYaw,startPitch,release=-1;
        boolean beganGuide,impact,over;
        long proof;
        Cast(String[] a){
            id=a[2]; who=UUID.fromString(a[9]);
            origin=new Vec3(Double.parseDouble(a[4]),Double.parseDouble(a[5]),Double.parseDouble(a[6]));
            yaw=Float.parseFloat(a[7]);radius=Math.clamp(Float.parseFloat(a[8]),150,250);
            if(!Double.isFinite(origin.lengthSqr()) || !Float.isFinite(yaw+radius))throw new IllegalArgumentException();
        }
        boolean mine(){return mc.player!=null && who.equals(mc.player.getUUID());}
        void frame(){
            if(Studio.clock>=0){time=Studio.clock;return;}
            long now=System.nanoTime();
            if(last!=0&&!mc.isPaused()&&frames<samples.length)samples[frames++]=(now-last)*1e-6;
            last=now;
            if(!mc.isPaused()){
                double t=(now*1e-9-sync);
                time=(float)Math.clamp(t,0,over?CLOSED:impact?END:BANG-.002);
                if(lab&&Studio.mode.contains("film"))time=Math.clamp(Math.round(time*30),Math.max(0,Studio.last),Math.min(Studio.last+1,impact?450:Math.round(BANG*30)-1))/30f;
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
    static void shutdown(){
        Resonance.end(mc);
        active.clear();echoes.clear();
        level=null;
    }
    static void remove(String id){
        var old=active.remove(id);
        if(old!=null){
            old.report();if(lab)Studio.ended(old);
            if(old.impact&&old.time>END-.8f&&level==mc.level){old.over=true;if(echoes.size()>=8)echoes.removeFirst();echoes.add(old);}
        }
        if(active.isEmpty() || old!=null&&old.mine())Resonance.end(mc);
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
            if(seconds>=BANG && !cast.impact){
                cast.impact=true;cast.sync=now-seconds;cast.time=(float)seconds;
                System.out.println("[Genesis] collapse tick="+a[3]+" caster="+cast.mine());
            }
            double correction=now-cast.sync-seconds;
            if(cast.sync==0||Math.abs(correction)>.14){cast.sync=now-seconds;cast.time=(float)seconds;}
            else cast.sync+=.3*correction;
        }catch(RuntimeException invalid){System.err.println("[GENESIS] Ignored malformed event");}
        return true;
    }
    public static void pulse(Minecraft m){
        if(!m.isPaused())tick++;
        if(level!=m.level){
            Resonance.end(mc);
            if(Vision.hdr!=0)Vision.release();
            level=m.level;
            for(String id:List.copyOf(active.keySet()))remove(id);
            echoes.clear();
        }
        echoes.removeIf(c->c.time>=CLOSED-.01f);
        if(!active.isEmpty())for(Cast c:List.copyOf(active.values()))
            if(Studio.clock<0&&tick-c.seen>40||m.player==null||c.mine()&&!m.player.isAlive())remove(c.id);
        if(!active.isEmpty()&&tick-Vision.recent>9)Resonance.end(mc);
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
            float t=c.time,g=ease(.25,2.9,t)-ease(BANG+.3,14.91,t),open=ease(5.6,7.3,t)-ease(8.4,9.7,t),lift=ease(8.1,9.9,t)-ease(BANG-.1,BANG+.2,t);
            float turn=ease(2.9,4.9,t)-ease(6.1,7.3,t);
            float drop=ease(BANG-.15,BANG+.03,t)-ease(BANG+.1,BANG+1.7,t);
            p.rightArm.xRot=-.29f*g-1.48f*lift-.35f*turn+.14f*drop;
            p.rightArm.yRot=.18f*lift;
            p.leftArm.yRot=-.14f*open;
            p.body.yRot=-.16f*lift+.06f*drop;
            p.leftArm.xRot=-.31f*g;
            p.rightArm.zRot=.12f*g+.76f*open;
            p.leftArm.zRot=-p.rightArm.zRot;
            p.head.xRot+=-.12f*g-.10f*turn+.16f*drop;
        }
    }
    public static void gesture(PoseStack p){
        Cast c=focus();if(c==null||!c.mine())return;
        float t=c.time,up=ease(8.1,9.9,t)-ease(BANG-.1,BANG+.2,t);
        float gesture=ease(.27,1.65,t)-ease(2.48,3.58,t);
        float open=ease(5.6,7.3,t)-ease(8.4,9.7,t);
        // It sinks out of the view before the picture cracks, and comes back when there is a world again.
        float away=ease(CRACK-.5,CRACK-.03,t)-ease(BANG+.55,BANG+1.25,t);
        float watch=ease(1.56,2.82,t)-ease(7.6,8.39,t)+ease(10.71,11.4,t)-ease(12.6,13.9,t);
        p.translate(-.15f*up+.08f*open+.06f*watch,.10f*gesture+.17f*up-1.3f*away-.19f*watch,-.09f*up);
        p.mulPose(new Quaternionf().rotateX(-.16f*gesture+.14f*up));
        p.mulPose(new Quaternionf().rotateZ(.21f*up));
    }
    public static void dolly(Camera cam){
        for(var c:active.values())c.frame();
        for(var c:echoes)c.frame();
        var c=focus();
        if(c==null||!c.mine()||broken)return;
        var type=mc.options.getCameraType();
        if(type==CameraType.THIRD_PERSON_FRONT && (film||lab)
            || type==CameraType.THIRD_PERSON_BACK && film && frameGuardian && !soft) Studio.track(cam,c);
        if(type==CameraType.FIRST_PERSON && (guide || frameGuardian && !lab) && film && !soft)Studio.guide(cam,c);
        else if(c.beganGuide) c.release=-2;
    }
    public static boolean inFrame(){
        if(active.isEmpty()||!cinemaHud||broken||!film||soft||mc.gui.screen()!=null)return false;
        var c=focus();
        if(c==null||!c.mine()||c.time<.15f||c.time>=14.96f)return false;
        var type=mc.options.getCameraType();
        if(type==CameraType.THIRD_PERSON_FRONT)return true;
        if(type==CameraType.THIRD_PERSON_BACK)return frameGuardian;
        return (guide||frameGuardian)&&c.release==-1;
    }
    public static boolean maskRain(){
        var c=focus();
        return weatherShield && !broken && c!=null && c.mine() && c.time>.12f && c.time<14.8f;
    }
    public static boolean veil(){
        var c=focus();return !broken&&c!=null&&c.time>.84f&&c.time<14.61f;
    }
    public static boolean blind(){
        var c=focus();return !broken&&c!=null&&c.mine()&&c.time>=CRACK-.02f&&c.time<BANG+.55f;
    }
    public static void draw(GameRenderer r,org.joml.Matrix4f projection){
        if(!broken && Vision.vao==0 && r.mainRenderTarget().getColorTexture() instanceof com.mojang.blaze3d.opengl.GlTexture){
            try(var saved=new Vision.State()){
                Vision.initialize();
                if(volume>0)Resonance.prepare();
            }
            catch(Throwable e){broken=true;e.printStackTrace();}
        }
        var c=focus();
        if(!broken&&!echoes.isEmpty())try{for(var e:echoes)Vision.linger(r,e,projection);}
        catch(Throwable e){broken=true;e.printStackTrace();}
        if(c==null){if(Vision.hdr!=0&&tick-Vision.recent>180)Vision.release();return;}
        if(broken&&!Studio.renew)return;
        Vision.recent=tick;
        try{
            if(Studio.renew)Studio.renew();
            if(c.time>END){Vision.linger(r,c,projection);return;} // only the still studio looks past the end this way
            if(Studio.clock<0)Resonance.play(mc,c.id,c.time,c.origin.x,c.origin.y+4,c.origin.z,c.yaw,volume,c.mine());
            if(lab&&Studio.mode.equals("fault")&&c.time>=Studio.CUT/20f)
                throw new IllegalStateException("Studio simulated render failure");
            Vision.paint(r,c,active.values(),projection);
        }catch(Throwable e){broken=true;Resonance.end(mc);e.printStackTrace();}
    }
    public static void after(GameRenderer r){if(lab)Studio.capture(r,focus());}
}
