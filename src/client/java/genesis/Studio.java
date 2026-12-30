package genesis;

import static genesis.Rite.*;
import static genesis.Cue.*;
import net.minecraft.client.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.Difficulty;
import com.mojang.blaze3d.opengl.GlTexture;
import java.nio.*;
import java.util.UUID;
import java.nio.file.*;
import java.nio.channels.FileChannel;
import java.lang.reflect.*;
import static org.lwjgl.opengl.GL33C.*;

/** Optional camera rail. Only explicitly marked test directories can use the lab branch. */
class Studio {
    static final String mode=lab?System.getProperty("genesis.studio"):"";
    static Method setPos,setRot;
    // Render-only orientation. Never turn the avatar, change packet aim or write a user's F5 setting.
    static void guide(Camera camera,Cast c){
        float t=c.time;
        if(!c.beganGuide){
            c.beganGuide=true;
            c.startYaw=camera.yRot();c.startPitch=camera.xRot();
            if(t>.48&&clock<0)c.release=-2;
        }
        if(c.release==-2)return;
        double dy=Math.IEEEremainder(camera.yRot()-c.startYaw,360);
        double dp=camera.xRot()-c.startPitch;
        if(c.release<0 && dy*dy+dp*dp>25)c.release=t;
        float weight=(ease(0,.94,t)-ease(13.6,14.94,t));
        if(c.release>=0)weight*=1-ease(c.release,c.release+.53,t);
        if(weight<.0001||Vow.data==null)return;
        var to=world(c,Vow.point(t,Vow.GAZE,eyeTrack)).subtract(camera.position());
        float yaw=(float)Math.toDegrees(Math.atan2(-to.x,to.z)),pitch=(float)-Math.toDegrees(Math.atan2(to.y,to.horizontalDistance()));
        double turn=Math.IEEEremainder(yaw-camera.yRot(),360);
        try{
            if(setRot==null){
                setRot=Camera.class.getDeclaredMethod("setRotation",float.class,float.class);
                setRot.setAccessible(true);
            }
            setRot.invoke(camera,(float)(camera.yRot()+turn*weight),camera.xRot()+(pitch-camera.xRot())*weight);
        }catch(ReflectiveOperationException e){c.release=-2;System.err.println(e);}
    }
    static final org.joml.Vector3f eyeTrack=new org.joml.Vector3f(),lookTrack=new org.joml.Vector3f();
    /** Stage coordinates (x right, y away from the front camera, z up) to the world, for a caster of any heading. */
    static net.minecraft.world.phys.Vec3 world(Cast c,org.joml.Vector3f p){
        double a=Math.toRadians(c.yaw);
        return new net.minecraft.world.phys.Vec3(c.origin.x+Math.cos(a)*p.x+Math.sin(a)*p.y,c.origin.y+p.z,c.origin.z+Math.sin(a)*p.x-Math.cos(a)*p.y);
    }
    static void track(Camera camera,Cast c){
        float t=c.time;
        if(Vow.data==null)return;
        // One continuous move. The only cut lies in the dark, while nothing but the point is left.
        Vow.point(t,Vow.EYE,eyeTrack);Vow.point(t,Vow.LOOK,lookTrack);
        if(mode.startsWith("distances")){
            double range=t<5.8||t>=7.6&&t<8.95?50:t<6.6||t>=8.95&&t<9.25?100:200;
            eyeTrack.set(0,-Math.sqrt(range*range-64),8);lookTrack.set(0,0,range==50?57:74);
        }
        if(free!=null){eyeTrack.set(free[0],free[1],free[2]);lookTrack.set(free[3],free[4],free[5]);}
        double shake=still?0:Math.sin(68*t)*.37*(ease(THUNDER-.03,THUNDER+.05,t)-ease(THUNDER+.05,THUNDER+.65,t)+.7*(ease(CRACK,CRACK+.03,t)-ease(CRACK+.03,CRACK+.4,t)));
        try{
            if(setPos==null){
                setPos=Camera.class.getDeclaredMethod("setPosition",double.class,double.class,double.class);
                setRot=Camera.class.getDeclaredMethod("setRotation",float.class,float.class);
                setPos.setAccessible(true);setRot.setAccessible(true);
            }
            boolean back=mc.options.getCameraType()==CameraType.THIRD_PERSON_BACK;
            double mix=free!=null?1:ease(0,back?1.42:.77,t)-ease(back?13.76:14.36,15,t);
            var eye=camera.position();var at=world(c,eyeTrack);var target=world(c,lookTrack);
            if(mix<1){
                // Orbit around the avatar instead of blending through it when
                // entering from the rear camera. The pivot also follows a
                // collision-shortened vanilla camera, including on the way back.
                double dx=eye.x-c.origin.x,dz=eye.z-c.origin.z;
                double tx=at.x-c.origin.x,tz=at.z-c.origin.z;
                double r=Math.hypot(dx,dz),length=r+(Math.hypot(tx,tz)-r)*mix;
                double angle=r<.01?Math.toRadians(camera.yRot()-90):Math.atan2(dz,dx);
                double arc=Math.IEEEremainder(Math.atan2(tz,tx)-angle,Math.PI*2);
                if(back&&arc<-2.76)arc+=Math.PI*2;
                angle+=mix*arc;
                var sight=net.minecraft.world.phys.Vec3.directionFromRotation(camera.xRot(),camera.yRot());
                var from=eye.add(sight.scale(Math.max(1.,r/Math.max(.02,sight.horizontalDistance()))));
                at=new net.minecraft.world.phys.Vec3(c.origin.x+length*Math.cos(angle),
                    eye.y+(at.y-eye.y)*mix,c.origin.z+length*Math.sin(angle));
                target=from.lerp(target,mix);
            }
            var to=target.subtract(at);
            setPos.invoke(camera,at.x,at.y,at.z);
            setRot.invoke(camera,(float)Math.toDegrees(Math.atan2(-to.x,to.z)),
                (float)(-Math.toDegrees(Math.atan2(to.y,to.horizontalDistance()))+shake*mix));
        }catch(ReflectiveOperationException e){System.err.println(e);}
    }
    // Live lab: the clock stands still between requests, so a changed pose or shader is seen at once.
    static float clock=-1;
    static boolean renew;
    static float[] free;
    static final java.util.ArrayDeque<Float> queue=new java.util.ArrayDeque<>();
    static String verdict="",ticket="";
    static void live(Minecraft m){
        wait=0;
        var ask=Path.of("live","go.txt");
        if(!queue.isEmpty()||!Files.exists(ask)){
            if(queue.isEmpty()&&++read>24000)m.stop(); // twenty minutes without a question
            return;
        }
        read=0;
        try{
            float[] other=null;
            for(String line:Files.readAllLines(ask)){
                String[] v=line.trim().split("\\s+");
                switch(v[0]){
                    case "quit"->{Files.delete(ask);m.stop();return;}
                    case "id"->ticket=v[1];
                    case "reload"->renew=true;
                    case "soft"->soft=v[1].equals("1");
                    case "view"->{
                        m.options.setCameraType(v[1].equals("first")?CameraType.FIRST_PERSON:v[1].equals("back")?CameraType.THIRD_PERSON_BACK:CameraType.THIRD_PERSON_FRONT);guide=v[1].equals("first");
                        free=v.length<8?null:new float[6];
                        if(free!=null)for(int j=0;j<6;j++)free[j]=Float.parseFloat(v[j+2]);
                    }
                    case "other"->{ // somebody else's ceremony, seen from here: its place relative to the player, then where to look
                        other=new float[5];for(int j=0;j<5;j++)other[j]=Float.parseFloat(v[j+1]);
                    }
                    case "at"->{for(int j=1;j<v.length;j++)queue.add(Float.parseFloat(v[j]));}
                    case "cmd"->m.player.connection.sendCommand(line.trim().substring(4)); // another place, another hour, somebody to hit
                }
            }
            Files.delete(ask);verdict="ok";
            if(queue.isEmpty()){finish();return;}
            var p=m.player;
            active.clear();
            double[] place={p.getX(),p.getY()-3,p.getZ()};
            if(other!=null){for(int j=0;j<3;j++)place[j]+=other[j];p.setYRot(other[3]);p.yRotO=other[3];p.setXRot(other[4]);p.xRotO=other[4];}
            active.put("live",new Cast(new String[]{"","s","live","0",""+place[0],""+place[1],""+place[2],"0","200",(other==null?p.getUUID():UUID.randomUUID()).toString()}));
            clock=queue.isEmpty()?0:queue.peek();
        }catch(Exception e){System.err.println("[STUDIO] "+e);}
    }
    /** Lab only: name the pass that upset the driver. */
    static void probe(String pass){
        if(clock<0)return;
        for(int e;(e=glGetError())!=0;)System.out.printf("[STUDIO] GL error %x in %s, draw %x read %x%n",e,pass,glCheckFramebufferStatus(GL_DRAW_FRAMEBUFFER),glCheckFramebufferStatus(GL_READ_FRAMEBUFFER));
    }
    static void renew(){
        renew=false;broken=false;
        try(var saved=new Vision.State()){Vision.reload();Vision.initialize();}
        catch(Throwable e){broken=true;verdict="failed "+e;queue.clear();finish();}
    }
    static void finish(){
        try{Files.writeString(Path.of("live","done.tmp"),ticket+" "+verdict+"\n");Files.move(Path.of("live","done.tmp"),Path.of("live","done.txt"),StandardCopyOption.REPLACE_EXISTING);}
        catch(java.io.IOException e){System.err.println(e);}
    }
    /** Interruptions are tried in the middle of the silence, when the most has to be put back. */
    static final int CUT=212;
    static boolean loaded,done;
    static int ticks,wait,count,last=-1,begin=-1,stop=-1,read;
    static ByteBuffer pixels;
    static final double[] marks=mode.startsWith("distances")?new double[]{5.7,6.3,7.2,8.2,9.0,9.35,11.8,12.6}:new double[]{.6,1.6,2.4,3.0,3.3,3.7,4.3,4.8,5.1,5.4,5.9,6.5,7.0,7.5,8.0,8.5,8.85,8.95,9.05,9.15,9.3,9.5,9.7,9.85,10.0,10.15,10.6,11.05,11.2,11.5,12.2,13.2,14.2};
    static void pulse(Minecraft m){
        if(!lab)return;
        if(!loaded && m.gui.screen() instanceof TitleScreen s && m.gui.overlay()==null){
            loaded=true;
            var f=m.createWorldOpenFlows();
            if(Files.isRegularFile(Path.of("saves","GenesisLab","level.dat")))f.openWorld("GenesisLab",m::stop);
            else f.createFreshLevel("GenesisLab",new LevelSettings("GenesisLab",GameType.CREATIVE,
                new LevelSettings.DifficultySettings(Difficulty.PEACEFUL,false,false),true,WorldDataConfiguration.DEFAULT),
                new WorldOptions(1914721L,false,false),WorldPresets::createNormalWorldDimensions,s);
        }
        if(++wait>2800){m.stop();return;}
        if(mode.equals("death") && m.player!=null && m.player.isDeadOrDying()){
            if(!done){done=true;m.player.respawn();System.out.println("[STUDIO] observing death and respawn");}
            return;
        }
        if(m.player==null||m.gui.screen()!=null)return;
        ticks++;
        if(mode.equals("live")&&ticks==40){m.player.getAbilities().flying=true;m.player.connection.sendCommand("tp @s ~ ~3 ~ 0 0");}
        if(mode.equals("live")&&ticks>60){live(m);return;}
        if(ticks==48 && mode.contains("film")){
            var target=m.gameRenderer.mainRenderTarget();
            prepare(target.width*target.height*4);
        }
        if(ticks==20){
            if(mode.startsWith("gentle")){soft=true;still=true;smooth=false;}
            if(mode.contains("guide"))guide=true;
            m.player.connection.sendCommand("time set 11900");
            m.player.connection.sendCommand("weather clear");
            int px=0,pz=0,py=0;
            for(int x=-67;x<67;x++)for(int z=-67;z<67;z++){
                if(!m.level.hasChunk(x>>4,z>>4))continue;
                int h=m.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
                if(h>py){px=x;pz=z;py=h;}
            }
            System.out.println("[STUDIO] summit "+px+" "+py+" "+pz);
            m.player.connection.sendCommand("tp @s "+(px+.5)+" "+(py+.1)+" "+(pz+.5)+" 0 0");
        }
        if(ticks==50) m.options.setCameraType(mode.startsWith("first")?CameraType.FIRST_PERSON:CameraType.THIRD_PERSON_FRONT);
        if(ticks==(mode.startsWith("film")?240:145)){
            System.out.println("[STUDIO] "+mode+" "+m.options.getCameraType()+" location="+m.player.position()+" render="+m.options.renderDistance().get()+" sim="+m.options.simulationDistance().get());
            m.player.connection.sendCommand("genesis test");begin=ticks;
        }
        if(begin>=0){
            int n=ticks-begin;
            if(mode.startsWith("audio")||mode.equals("cancel")){
                if(n==6||n==170||n==209||n==281)m.player.connection.sendCommand("playsound minecraft:block.beacon.ambient master @s ~ ~ ~ 0.6 0.8");
                if(n==CUT && mode.equals("cancel"))m.player.connection.sendCommand("genesis cancel");
            }
            if(n==CUT && mode.equals("dimension"))m.player.connection.sendCommand("execute in minecraft:the_nether run tp @s 0 101 0");
            if(n==CUT && mode.equals("lost"))m.stop();
            if(!guide&&m.options.getCameraType()==CameraType.FIRST_PERSON&&focus()!=null){
                float t=focus().time;
                m.player.setXRot(58-58*ease(1.04,2.34,t)-65*ease(2.75,4.12,t)+65*ease(8.9,10.1,t)+6*ease(12.1,14.12,t));
                m.player.setYRot(180*(ease(1.9,3.0,t)-ease(12.3,13.8,t)));
            }
            // Frozen client: queued motion packets are all replayed at once afterwards.
            if(mode.startsWith("stall")&&(n==14||n==110||n==182||n==222)){
                System.out.println("[STUDIO] stall 1.2s at tick "+n);
                try{Thread.sleep(1200);}catch(InterruptedException e){Thread.currentThread().interrupt();}
            }
            if(mode.equals("death")){
                if(n==CUT)m.player.connection.sendCommand("kill @s");
                if(n==295)m.player.connection.sendCommand("genesis status");
                if(n==301)m.player.connection.sendCommand("attribute @s minecraft:gravity get");
                if(n==323)m.stop();
            }else if(mode.startsWith("bench")){
                if(n==326||n==652) {
                    m.player.setXRot(0);m.player.setYRot(0);
                    m.options.setCameraType(n==326?CameraType.FIRST_PERSON:CameraType.THIRD_PERSON_FRONT);
                    System.out.println("[STUDIO] bench "+m.options.getCameraType()+" location="+m.player.position());
                    m.player.connection.sendCommand("genesis test");
                }
                if(n==980)m.stop();
            }else if(mode.startsWith("check")){
                if(n==48)m.player.connection.sendCommand("genesis cancel");
                if(n==83)m.player.connection.sendCommand("difficulty normal");
                if(n==92)m.player.connection.sendCommand("kill @e[type=minecraft:husk]");
                if(n==100)m.player.connection.sendCommand("summon minecraft:husk ~3 ~ ~ {NoAI:1b,PersistenceRequired:1b}");
                if(n==102)m.player.connection.sendCommand("summon minecraft:husk ~30 ~ ~ {NoAI:1b,PersistenceRequired:1b}");
                if(n==110)m.player.connection.sendCommand("genesis cast");
                if(n==415)m.player.connection.sendCommand("execute positioned 34.5 153 12.5 if entity @e[type=minecraft:husk,distance=..24]");
                if(n==417)m.player.connection.sendCommand("execute positioned 34.5 153 12.5 if entity @e[type=minecraft:husk,distance=24..40]");
                if(n==420)m.player.connection.sendCommand("genesis cast");
                if(n==424)m.player.connection.sendCommand("genesis status");
                if(n==440)m.stop();
            }else if((stop>0 && ticks>stop+24)||n>365)m.stop();
        }
    }
    // An isolated film take produces 249 MB/s at 1080p. Keep filesystem stalls off
    // the render thread and cap the staging pool. This is never started during play.
    static java.util.concurrent.ExecutorService recorder;
    static final java.util.concurrent.ArrayBlockingQueue<ByteBuffer> available=new java.util.concurrent.ArrayBlockingQueue<>(48);
    static volatile Throwable writeFailure;
    static void write(Path path,ByteBuffer src) throws java.io.IOException {
        try(var f=FileChannel.open(path,StandardOpenOption.CREATE,StandardOpenOption.TRUNCATE_EXISTING,StandardOpenOption.WRITE)){
            while(src.hasRemaining()) f.write(src);
        }
    }
    static void prepare(int size){
        recorder=java.util.concurrent.Executors.newSingleThreadExecutor(r->{
            Thread thread=new Thread(r,"Genesis studio output");thread.setDaemon(true);return thread;
        });
        for(int i=0;i<48;i++)available.add(org.lwjgl.BufferUtils.createByteBuffer(size));
    }
    static void ended(Cast c){
        if(recorder!=null){
            recorder.shutdown();
            try{if(!recorder.awaitTermination(60,java.util.concurrent.TimeUnit.SECONDS))throw new IllegalStateException("Film queue timeout");}
            catch(InterruptedException e){Thread.currentThread().interrupt();}
            if(writeFailure!=null)throw new IllegalStateException(writeFailure);
            recorder=null;available.clear();
        }
        stop=ticks;System.out.println("[STUDIO] final camera frames "+count+" player "+mc.player.position());}
    static void capture(GameRenderer r,Cast c){
        if(clock>=0&&c!=null){
            if(queue.isEmpty())return;
            float now=queue.poll();
            grab(r,Path.of("live","%05d.rgba".formatted(Math.round(now*1000))));
            if(broken)verdict="failed while drawing "+now;
            if(queue.isEmpty())finish();else clock=queue.peek();
            return;
        }
        if(!lab||c==null||mode.startsWith("check")||mode.startsWith("bench")||mode.startsWith("stall"))return;
        int i=Math.round(c.time*30);
        if(mode.contains("film")){if(i<=last||i>449)return;last=i;if(mode.contains("tail")&&i<258)return;}
        else if(count>=marks.length || c.time<marks[count])return;
        grab(r,Path.of("takes",mode,"%05d.rgba".formatted(Math.round(c.time*1000))));
        if(count++%30==0)System.out.println("[STUDIO] "+w+"x"+h+" "+c.time+" player "+mc.player.position());
    }
    static int w,h,frame;
    static void grab(GameRenderer r,Path path){
        var target=r.mainRenderTarget();
        w=target.width;h=target.height;
        if(frame==0)frame=glGenFramebuffers();
        if(recorder!=null){
            try{pixels=available.take();}catch(InterruptedException e){Thread.currentThread().interrupt();return;}
            if(pixels.capacity()!=w*h*4)throw new IllegalStateException("Do not resize during a take");
        }else if(pixels==null || pixels.capacity()!=w*h*4)pixels=org.lwjgl.BufferUtils.createByteBuffer(w*h*4);
        int prev=glGetInteger(GL_READ_FRAMEBUFFER_BINDING);
        glBindFramebuffer(GL_READ_FRAMEBUFFER,frame);
        glFramebufferTexture2D(GL_READ_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,((GlTexture)target.getColorTexture()).glId(),0);
        pixels.clear();glReadPixels(0,0,w,h,GL_RGBA,GL_UNSIGNED_BYTE,pixels);
        glBindFramebuffer(GL_READ_FRAMEBUFFER,prev);
        try{
            Files.createDirectories(path.getParent());
            if(recorder==null)write(path,pixels);
            else{
                ByteBuffer copy=pixels;pixels=null;
                recorder.execute(()->{
                    try{write(path,copy);}catch(Throwable error){writeFailure=error;}
                    finally{available.add(copy);}
                });
            }
        }catch(Exception e){throw new IllegalStateException(e);}
    }
}
