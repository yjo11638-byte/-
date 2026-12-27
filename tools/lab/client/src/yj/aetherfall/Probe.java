package yj.aetherfall;

import net.minecraft.client.*;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.core.BlockPos;
import com.mojang.blaze3d.opengl.GlTexture;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.*;
import java.nio.file.*;
import java.nio.channels.FileChannel;
import java.util.*;
import java.io.*;
import static org.lwjgl.opengl.GL33C.*;

public class Probe {
    static String mode=System.getProperty("mage.lab","off");
    static final boolean host=mode.startsWith("party"),guest=mode.startsWith("guest"),party=host||guest,capture=mode.startsWith("take");
    static int tick,wait,last,read,serverTicks,started,slot=-1;
    static boolean loaded,done;
    static ByteBuffer pixels;
    static long base,frames,prev;
    static ArrayList<Double> times=new ArrayList<>();
    static final List<Mob> targets=new ArrayList<>();
    static final Path dir=Path.of("takes",mode);
    static String key;
    static UUID dropped;
    static int chosen,checkpoint;
    static volatile int finale;
    static final List<String> plans=new ArrayList<>(List.of("3333","3333","1111","6111","1112","3111","2111","1113","6113","1121","1131","1311","1116","1211","1331","3311","3113","6131","111","3131","1133","113","331","131","133","13","31","11","1","3"));
    static void log(String msg){System.out.println("[LAB] "+tick+" "+msg);}
    static void cmd(ServerPlayer p,String s){
        p.level().getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack().withSuppressedOutput(),s);
    }
    static void setup(ServerPlayer p){
        ServerLevel l=p.level();
        cmd(p,"difficulty normal");cmd(p,"time set 12500");cmd(p,"weather clear");
        for(Entity m:l.getAllEntities())if(m instanceof Mob mob&&mob.entityTags().contains("afLab"))mob.discard();
        for(int x=-17;x<=17;x++)for(int z=-6;z<=57;z++){
            double r=Math.hypot(x,z-12);
            int band=(int)(r+.5);
            var material=band==6||band==12||band==19||x%8==0&&z%8==0?Blocks.POLISHED_ANDESITE:
                (Math.abs(x)>14?Blocks.DEEPSLATE_TILES:Blocks.POLISHED_DEEPSLATE);
            l.setBlockAndUpdate(new BlockPos(34+x,153,12+z),material.defaultBlockState());
        }
        for(int x:new int[]{-12,12})for(int z=0;z<=35;z+=8){
            for(int h=154;h<160;h++)l.setBlockAndUpdate(new BlockPos(34+x,h,12+z),
                (h==159?Blocks.SEA_LANTERN:h==158||h==154?Blocks.CHISELED_DEEPSLATE:Blocks.POLISHED_BLACKSTONE_BRICKS).defaultBlockState());
        }
        for(int k=0;k<(host?30:3);k++){
            boolean center=k==0;
            Mob mob=center?EntityTypes.RAVAGER.create(l,EntitySpawnReason.COMMAND):EntityTypes.HUSK.create(l,EntitySpawnReason.COMMAND);
            mob.setNoAi(true);mob.setPersistenceRequired();mob.addTag("afLab");
            double off=center?0:(k%2==1?1:-1)*(host?(1+k%6):5.2);
            double z=center?25.5:host?23.5+k/4:27.5;
            mob.setPos(34.5+off,154,z);mob.setYRot(180);
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
            mob.setHealth(1024);l.addFreshEntity(mob);targets.add(mob);
        }
    }
    static void reset(ServerPlayer p,int points){
        p.teleportTo(p.level(),34.5,154.01,12.5,Set.of(),0,1,false);
        Combat.score(p,"job",2);Combat.score(p,"equip",0);
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Armory.weapon(2,1)));
        var b=Mage.books.computeIfAbsent(p.getUUID(),u->Mage.rules.new Book());
        Arrays.fill(b.cd,0);b.mana=100;b.lock=0;b.charge=points;b.used.clear();
        for(var mob:targets)if(mob.isAlive())mob.setHealth(1024);
        Mage.status(p,"","",true);
    }
    static void run(Minecraft m,java.util.function.Consumer<ServerPlayer> action){
        var s=m.getSingleplayerServer();UUID uuid=m.player.getUUID();s.execute(()->{
            ServerPlayer p=s.getPlayerList().getPlayer(uuid);if(p!=null)action.accept(p);
        });
    }
    static void press(int n,boolean state){
        var key=n==8?InputConstants.Type.MOUSE.getOrCreate(3):InputConstants.Type.KEYSYM.getOrCreate(n==0?86:48+n);
        KeyMapping.set(key,state);
        if(state)KeyMapping.click(key);
    }
    static void cast(Minecraft m,String code){
        boolean nativeKeys=m.isWindowActive();
        log("input="+code+" keyEvents="+nativeKeys+" wand="+Spells.wand()+" mode="+Spells.mode+" mana="+Spells.mana+" slot="+m.player.getInventory().getSelectedSlot());
        if(!nativeKeys||party){Spells.send(code);return;}
        if(code.length()>1)press(8,true);
        for(char c:code.toCharArray()){int n=c=='T'?0:c-'0';press(n,true);press(n,false);}
        if(code.length()>1)press(8,false);
    }
    static void stats(Minecraft m){
        run(m,p->{
            var f=Mage.world(p);var b=Mage.books.get(p.getUUID());var w=f.w;
            log("status shots="+w.shots.size()+" fields="+w.fields.size()+" frozen="+w.frozen.size()+" mob_hp="+targets.stream().map(x->""+x.getHealth()).toList()+" pos="+p.position()+" charge="+b.charge+" mana="+b.mana+" cd="+Arrays.toString(b.cd)+" admission="+b.mode);
        });
    }
    public static void step(Minecraft m){
        if(mode.equals("off")||mode.equals("smoke")||!Files.exists(Path.of(".mage-lab"))||done)return;
        if(!loaded&&m.gui.screen() instanceof TitleScreen&&m.gui.overlay()==null&&!guest){
            loaded=true;
            if(m.options.fullscreen().get())m.options.fullscreen().set(false);
            m.options.renderDistance().set(9);m.options.simulationDistance().set(5);
            m.createWorldOpenFlows().openWorld("GenesisLab",m::stop);
        }
        if(++wait>(mode.equals("verifycycle")?6000:party?4200:2350)){log("timeout");m.stop();done=true;return;}
        if(guest&&tick>20&&m.level==null){log("guest closed after disconnect");done=true;m.stop();return;}
        if(m.player==null||m.gui.screen()!=null||m.level==null)return;
        tick++;
        if(tick==4){
            if(!guest)run(m,p->{setup(p);reset(p,0);});
            m.options.setCameraType(CameraType.FIRST_PERSON);
        }
        if(party){party(m);return;}
        if(tick==23)run(m,p->{
            for(Entity e:p.level().getAllEntities()){
                if(e instanceof Mob mob&&mob.entityTags().contains("afLab")&&!targets.contains(mob))mob.discard();
                if(e instanceof net.minecraft.world.entity.item.ItemEntity||e instanceof ExperienceOrb)e.discard();
            }
        });
        if(tick==36){if(Spells.mode){}else cast(m,"T");}
        if(tick==50){log("client mode="+Spells.mode+" focus="+m.isWindowActive()+" scales="+m.options.guiScale().get()+" chunks="+m.options.renderDistance().get());stats(m);}
        if(tick==60&&!Spells.mode)Spells.send("T");
        if(mode.equals("verifycycle")){
            if(tick>=80&&tick%10==0&&finale==0)run(m,p->{
                var b=Mage.books.get(p.getUUID());
                if(tick<checkpoint||!Mage.world(p).w.casts.isEmpty())return;
                if(b.charge==50){
                    log("cycle ready score="+b.charge+" used="+b.used.cardinality()+" casts="+chosen+" mana="+b.mana);
                    finale=tick;
                    m.execute(()->Spells.send("7"));
                    return;
                }
                for(String code:List.copyOf(plans)){
                    if(chosen<2&&!code.equals("3333"))break;
                    var q=Mage.rules.new Plan(code);
                    if(!b.reject(q,0).isEmpty())continue;
                    plans.remove(code);
                    for(var mob:targets)if(mob.isAlive())mob.setHealth(1024);
                    log("cycle cast="+code+" score="+b.charge+" used="+b.used.cardinality()+" mana="+b.mana+" price="+q.price);
                    chosen++;checkpoint=tick+45;
                    m.execute(()->Spells.send(code));break;
                }
                if(tick%200==0)log("cycle progress="+b.charge+" used="+b.used.cardinality()+" remaining="+plans.size());
            });
            if(finale>0&&tick==finale+310)run(m,p->{
                var b=Mage.books.get(p.getUUID());
                log("cycle finish score="+b.charge+" used="+b.used.cardinality()+" cycle="+b.cycle+" cd7="+genesis.Authority.cooldown(p)+" y="+p.getY());
            });
            if(finale>0&&tick>finale+320)finish(m);
            return;
        }
        if(tick==70){if(m.isWindowActive()){
            press(8,true);for(int j:new int[]{6,3,3,3}){press(j,true);press(j,false);}
            log("held buffer="+Spells.buffer);
        }}
        if(tick==102){
            if(Spells.composing)press(8,false);else cast(m,"6333");
        }
        if(tick==126||tick==150||tick==216||tick==320||tick==393||tick==480||tick==560||tick==670||tick==900||tick==1005)stats(m);
        if(tick==130)cast(m,"6");
        if(tick==165)run(m,p->reset(p,0));
        if(tick==183)cast(m,"21");
        if(tick==250)run(m,p->reset(p,0));
        if(tick==264)cast(m,"3333");
        if(tick==335){m.options.setCameraType(CameraType.THIRD_PERSON_BACK);run(m,p->reset(p,0));}
        if(tick>=338&&tick<=350)m.player.setYRot((tick-338)*1.24f);
        if(tick==354)cast(m,"5454");
        if(tick>=386&&tick<=415){double v=(tick-386)/29.;m.player.setYRot((float)(14.88+180*v*v*(3-2*v)));}
        if(tick==418)m.options.setCameraType(CameraType.FIRST_PERSON);
        if(tick==472)m.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if(tick==500)run(m,p->reset(p,0));
        if(tick==507)m.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        if(tick>=505&&tick<=515)m.player.setYRot((tick-505)*-2.35f);
        if(tick==520)cast(m,"424");
        if(tick==590){m.options.setCameraType(CameraType.THIRD_PERSON_BACK);run(m,p->reset(p,0));}
        if(tick==607)cast(m,"6333");
        if(tick==675){m.options.setCameraType(CameraType.THIRD_PERSON_FRONT);run(m,p->reset(p,50));}
        if(tick==700)cast(m,"7");
        if(tick==1010){cast(m,"7");stats(m);}
        if(mode.startsWith("verify")){
            if(tick==1015)run(m,p->reset(p,0));
            if(tick==1034)cast(m,"5555");
            if(tick==1066||tick==1144||tick==1188||tick==1325)stats(m);
            if(tick==1100)run(m,p->reset(p,0));
            if(tick==1118)cast(m,"6666");
            if(tick==1150||tick==1194)run(m,p->{
                var w=Mage.world(p).w;
                log("durations="+w.fields.stream().map(f->f.kind+":"+(f.end-f.start)).toList()+" immune="+w.immune.size());
            });
            if(tick==1330)finish(m);
            return;
        }
        if(tick==1030)finish(m);
    }
    static void finish(Minecraft m){
        Collections.sort(times);
        if(!times.isEmpty())log("frameCount="+frames+" fps="+frames*1e9/(System.nanoTime()-base)+" p95_ms="+times.get((int)(times.size()*.95))+" p99_ms="+times.get((int)(times.size()*.99)));
        done=true;m.stop();
    }
    static void party(Minecraft m){
        if(host&&tick==45)run(m,p->{
            try{
                var server=p.level().getServer();
                server.setUsesAuthentication(false);
                server.getConnection().startTcpServerListener(java.net.InetAddress.getLoopbackAddress(),25649);
                log("local test listening");
            }catch(Exception e){e.printStackTrace();}
        });
        if(host&&tick%20==0&&started==0)run(m,p->{
            var list=p.level().getServer().getPlayerList().getPlayers();
            if(list.size()>=4){
                started=tick;
                for(var a:list){reset(a,0);Mage.input(a,"T");}
                log("four connected");
            }
        });
        if(host&&started>0){
            int n=tick-started;
            if(n%120==40&&n<1200){
                String code=n%240==40?"6333":"3333";
                run(m,p->{
                    int j=0;
                    for(var player:p.level().getServer().getPlayerList().getPlayers()){
                        reset(player,0);var b=Mage.books.get(player.getUUID());b.mode=true;
                        player.teleportTo(player.level(),33.75+j*.5,154.1,12.5,Set.of(),(float)(j-1.5)*2,1,false);
                        Mage.input(player,code);j++;
                    }
                    log("wave "+code+" players="+j);
                });
            }
            if(mode.equals("partyfinal")){
                if(n==1240)run(m,p->{
                    var a=p.level().getServer().getPlayerList().getPlayers().stream().filter(q->q!=p).findFirst().orElseThrow();
                    dropped=a.getUUID();reset(a,0);Mage.books.get(dropped).mode=true;
                    Mage.input(a,"6333");
                });
                if(n==1261)run(m,p->{
                    var server=p.level().getServer();
                    var a=server.getPlayerList().getPlayer(dropped);
                    var w=Mage.world(p).w;
                    log("drop before shots="+w.shots.stream().filter(s->s.c.owner.equals(dropped)).count()+" fields="+w.fields.stream().filter(f->f.c.owner.equals(dropped)).count());
                    if(a!=null)a.connection.disconnect(net.minecraft.network.chat.Component.literal("Aetherfall isolated test complete"));
                });
                if(n==1300)run(m,p->{
                    var w=Mage.world(p).w;
                    log("drop after players="+p.level().getServer().getPlayerList().getPlayerCount()+" book="+Mage.books.containsKey(dropped)+" user="+w.users.containsKey(dropped)+" shots="+w.shots.stream().filter(s->s.c.owner.equals(dropped)).count()+" fields="+w.fields.stream().filter(f->f.c.owner.equals(dropped)).count()+" casts="+w.casts.stream().filter(c->c.owner.equals(dropped)).count()+" frozen="+w.frozen.size());
                });
                if(n>=1320)finish(m);
            }else if(n>=1260)finish(m);
        }
        if(guest&&tick>2000)finish(m);
    }
    public static void frame(GameRenderer r){
        if(done||mode.equals("off")||mode.equals("smoke")||tick<45||!Files.exists(Path.of(".mage-lab")))return;
        long now=System.nanoTime();
        if(base==0)base=now;
        if(prev!=0)times.add((now-prev)/1e6);prev=now;frames++;
        if(mode.startsWith("verify")||party||tick==last||(!capture&&tick%4!=0))return;
        last=tick;
        var target=r.mainRenderTarget();int width=target.width,height=target.height;
        if(read==0){
            read=glGenFramebuffers();
            log("recording "+width+"x"+height+" "+mode);
        }
        if(pixels==null||pixels.capacity()!=width*height*4)pixels=org.lwjgl.BufferUtils.createByteBuffer(width*height*4);
        int old=glGetInteger(GL_READ_FRAMEBUFFER_BINDING);
        glBindFramebuffer(GL_READ_FRAMEBUFFER,read);
        glFramebufferTexture2D(GL_READ_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,((GlTexture)target.getColorTexture()).glId(),0);
        pixels.clear();glReadPixels(0,0,width,height,GL_RGBA,GL_UNSIGNED_BYTE,pixels);
        glBindFramebuffer(GL_READ_FRAMEBUFFER,old);
        try{
            Files.createDirectories(dir);
            var file=dir.resolve("%05d.rgba".formatted(tick));
            try(var out=FileChannel.open(file,StandardOpenOption.CREATE,StandardOpenOption.TRUNCATE_EXISTING,StandardOpenOption.WRITE)){
                while(pixels.hasRemaining())out.write(pixels);
            }
        }catch(Exception e){throw new IllegalStateException(e);}
    }
}
