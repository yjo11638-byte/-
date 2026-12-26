package genesis;

import static genesis.Rite.*;
import net.minecraft.client.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.Difficulty;
import com.mojang.blaze3d.opengl.GlTexture;
import java.nio.*;
import java.nio.file.*;
import java.nio.channels.FileChannel;
import java.lang.reflect.*;
import static org.lwjgl.opengl.GL33C.*;

/** Optional camera rail. Only explicitly marked test directories can use the lab branch. */
class Studio {
    static final String mode=lab?System.getProperty("genesis.studio"):"";
    static Method setPos,setRot;
    static void track(Camera camera,Cast c){
        double t=c.time;
        // Held low behind the first reveal: the caster stands in the foreground, the being fills the sky.
        double drop=ease(1.72,2.6,t), low=drop-ease(3.72,5.05,t);
        double pull=ease(3.72,5.45,t), fall=ease(8.21,9.26,t);
        // The screen is black from 9.30 to 10.00: relocate there, so the sphere is seen from outside.
        double blast=t<9.62?0:.74+.26*ease(10.0,11.48,t), settle=ease(12.58,14.9,t);
        double span=pull-fall+blast-settle;
        double x=6.2-3.65*ease(0,2,t)+span*(33-8*(t-3)+56*blast);
        double y=10+146*span-4*fall+4*blast+13*blast*(1-settle)+9*(ease(.19,1.9,t)-drop)+23*low;
        double z=5.1+54*span+.08*fall+37*blast*(1-settle)+18*(ease(.19,2.07,t)-drop)-2.6*low;
        double target=1.65+76*span+3.3*fall-3.3*blast-10*blast*(1-settle)-5.8*(ease(.62,1.91,t)-drop)+15*low;
        target-=29.*(ease(8.07,8.75,t)-ease(8.75,9.24,t));
        if(mode.startsWith("distances")){
            double range=t<4.68||t>=7.40&&t<7.61?50:t<4.91||t>=7.61&&t<7.82?100:200;
            x=0; z=8; y=Math.sqrt(range*range-z*z); target=range==50?57:69;
        }
        double a=Math.toRadians(c.yaw),dx=Math.cos(a)*x-Math.sin(a)*y,dz=Math.sin(a)*x+Math.cos(a)*y;
        double shake=still?0:Math.sin(68*t)*.45*(ease(10.32,10.4,t)-ease(10.4,11,t));
        try{
            if(setPos==null){
                setPos=Camera.class.getDeclaredMethod("setPosition",double.class,double.class,double.class);
                setRot=Camera.class.getDeclaredMethod("setRotation",float.class,float.class);
                setPos.setAccessible(true);setRot.setAccessible(true);
            }
            double mix=ease(0,.83,t)-ease(14.37,15,t);
            var eye=camera.position();
            setPos.invoke(camera,eye.x+(c.origin.x+dx-eye.x)*mix,eye.y+(c.origin.y+z-eye.y)*mix,eye.z+(c.origin.z+dz-eye.z)*mix);
            double turn=Math.IEEEremainder(Math.toDegrees(Math.atan2(dx,-dz))-camera.yRot(),360);
            setRot.invoke(camera,(float)(camera.yRot()+turn*mix),(float)(camera.xRot()+(Math.toDegrees(Math.atan2(z-target,Math.hypot(dx,dz)))+shake-camera.xRot())*mix));
        }catch(ReflectiveOperationException e){System.err.println(e);}
    }
    static boolean loaded,done;
    static int ticks,wait,count,last=-1,begin=-1,stop=-1,read;
    static ByteBuffer pixels;
    static final double[] marks=mode.startsWith("distances")?new double[]{4.58,4.80,4.96,7.50,7.70,7.91,10.8,12.29}:new double[]{.53,1.68,2.4,2.86,3.4,3.9,4.5,5.1,5.82,6.6,7.72,8.55,9.04,9.62,10.06,10.31,10.45,10.6,10.75,11.05,11.37,12.36,13.35,14.24};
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
        if(ticks==20){
            if(mode.startsWith("gentle")){soft=true;still=true;smooth=false;}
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
            if(m.options.getCameraType()==CameraType.FIRST_PERSON&&focus()!=null){
                float t=focus().time;
                m.player.setXRot(58-131*ease(1.2,4,t)-5*ease(5,6.5,t)+80*ease(8,9.1,t)+27*ease(10.4,12.1,t));
                m.player.setYRot(180*(ease(1.3,3,t)-ease(5,6.2,t)));
            }
            // Frozen client: queued motion packets are all replayed at once afterwards.
            if(mode.startsWith("stall")&&(n==14||n==110||n==262)){
                System.out.println("[STUDIO] stall 1.2s at tick "+n);
                try{Thread.sleep(1200);}catch(InterruptedException e){Thread.currentThread().interrupt();}
            }
            if(mode.equals("death")){
                if(n==70)m.player.connection.sendCommand("kill @s");
                if(n==122)m.player.connection.sendCommand("genesis status");
                if(n==127)m.player.connection.sendCommand("attribute @s minecraft:gravity get");
                if(n==148)m.stop();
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
    static void ended(Cast c){stop=ticks;System.out.println("[STUDIO] final camera frames "+count+" player "+mc.player.position());}
    static void capture(GameRenderer r,Cast c){
        if(!lab||c==null||mode.startsWith("check")||mode.startsWith("bench")||mode.startsWith("stall"))return;
        int i=Math.round(c.time*30);
        if(mode.contains("film")){if(i<=last||i>449)return;last=i;}
        else if(count>=marks.length || c.time<marks[count])return;
        var target=r.mainRenderTarget();
        int w=target.width,h=target.height;
        if(read==0)read=glGenFramebuffers();
        if(pixels==null || pixels.capacity()!=w*h*4)pixels=org.lwjgl.BufferUtils.createByteBuffer(w*h*4);
        int prev=glGetInteger(GL_READ_FRAMEBUFFER_BINDING);
        glBindFramebuffer(GL_READ_FRAMEBUFFER,read);
        glFramebufferTexture2D(GL_READ_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,((GlTexture)target.getColorTexture()).glId(),0);
        pixels.clear();glReadPixels(0,0,w,h,GL_RGBA,GL_UNSIGNED_BYTE,pixels);
        glBindFramebuffer(GL_READ_FRAMEBUFFER,prev);
        try{
            Path dir=Path.of("takes",mode);
            Files.createDirectories(dir);
            var path=dir.resolve("%05d.rgba".formatted(Math.round(c.time*1000)));
            try(var file=FileChannel.open(path,StandardOpenOption.CREATE,StandardOpenOption.TRUNCATE_EXISTING,StandardOpenOption.WRITE)){
                while(pixels.hasRemaining())file.write(pixels);
            }
            if(count++%30==0)System.out.println("[STUDIO] "+w+"x"+h+" "+c.time+" player "+mc.player.position());
        }catch(Exception e){throw new IllegalStateException(e);}
    }
}
