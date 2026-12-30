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
    /** A place to look from instead of the caster's: x, y, z, yaw, pitch. Set by the album, used by the lab's camera hook. */
    public static volatile double[] eye;
    static String mode=System.getProperty("mage.lab","off");
    static final boolean host=mode.startsWith("party"),guest=mode.startsWith("guest"),party=host||guest,capture=mode.startsWith("take");
    static int tick,wait,last,read,serverTicks,started,slot=-1;
    static final float[] audienceFrames={4.57f,5.42f,6.47f,7.5f,8.55f,9.43f,10.57f,11.54f,12.46f,13.33f,14.22f};
    static int audienceFrame;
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
        for(Entity m:everything(p))if(m instanceof Mob mob&&mob.entityTags().contains("afLab"))mob.discard();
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
            log("status shots="+w.shots.size()+" fields="+w.fields.size()+" frozen="+w.frozen.size()+" mob_hp="+targets.stream().map(x->""+x.getHealth()).toList()+" pos="+p.position()+" charge="+b.charge+" mana="+b.mana+" cd="+Arrays.toString(b.cd)+" admission="+b.mode+" ultCooldown="+b.ultimateCd+" overload="+b.surge+" busy="+genesis.Authority.busy(p)+" multiplier="+b.boost()+" power="+Mage.power(p)+" echo="+b.growth.get(Growth.Stat.echo)+" manaMax="+b.capacity());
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
        if(++wait>(mode.equals("live")?90000:mode.equals("verifycycle")?6000:party?4200:2350)){log("timeout");m.stop();done=true;return;}
        if(guest&&tick>20&&m.level==null){log("guest closed after disconnect, bodies "+bodies);finish(m);return;}
        if(mode.startsWith("balance")){if(m.player!=null&&m.level!=null)balance(m);return;}
        if(m.player==null||m.gui.screen()!=null && !(m.gui.screen() instanceof StatBook || m.gui.screen() instanceof Journal && !mode.startsWith("balance"))||m.level==null)return;
        tick++;
        if(tick==4){
            if(!guest)run(m,p->{setup(p);reset(p,0);});
            m.options.setCameraType(CameraType.FIRST_PERSON);
        }
        if(party){party(m);return;}
        if(tick==23)run(m,p->{
            for(Entity e:everything(p)){
                if(e instanceof Mob mob&&mob.entityTags().contains("afLab")&&!targets.contains(mob))mob.discard();
                if(e instanceof net.minecraft.world.entity.item.ItemEntity||e instanceof ExperienceOrb)e.discard();
            }
        });
        if(mode.equals("live")){if(tick>40)Live.step(m);return;}
        if(tick==36){if(Spells.mode){}else cast(m,"T");}
        if(tick==50){log("client mode="+Spells.mode+" focus="+m.isWindowActive()+" scales="+m.options.guiScale().get()+" chunks="+m.options.renderDistance().get());stats(m);}
        if(tick==60&&!Spells.mode)Spells.send("T");
        if(mode.startsWith("takeArt")||mode.startsWith("verifyArt")){
            if(tick==64)cast(m,"1");
            if(tick==98||tick==184||tick==252||tick==322||tick==383||tick==555||tick==630)run(m,p->reset(p,0));
            if(tick==110)cast(m,"21");
            if(tick==198)cast(m,"3333");
            if(tick==264)cast(m,"6333");
            if(tick==294)cast(m,"6");
            if(tick==326)m.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            if(tick>=329&&tick<=338)m.player.setYRot((tick-329)*-3.1f);
            if(tick==340)cast(m,"4");
            if(tick>=342&&tick<=374){
                double u=(tick-342)/32.;
                m.player.setYRot((float)(-27.9+55*u*u*(3.-2*u)));
            }
            if(tick==386)m.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            if(tick>=391&&tick<=403)m.player.setYRot((tick-391)*1.36f);
            if(tick==406)cast(m,"5454");
            if(tick>=438&&tick<=470){double v=(tick-438)/32.;m.player.setYRot((float)(16.32+180*v*v*(3-2*v)));}
            if(tick==478)m.options.setCameraType(CameraType.FIRST_PERSON);
            if(tick==569)cast(m,"6");
            if(tick==636)m.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            if(tick==650)cast(m,"6333");
            if(tick==73||tick==144||tick==231||tick==291||tick==306||tick==362||tick==472||tick==587||tick==674||tick==714)stats(m);
            if(tick==719){m.options.setCameraType(CameraType.FIRST_PERSON);run(m,p->reset(p,0));}
            if(tick==734)cast(m,"5");
            if(tick==764)cast(m,"4");
            if(tick==796){m.options.setCameraType(CameraType.THIRD_PERSON_BACK);run(m,p->{reset(p,0);if(cinema)cmd(p,"time set 1000");});}
            if(tick==816)cast(m,"3");
            if(tick==855||tick==946)run(m,p->reset(p,0));
            if(tick==866){m.options.setCameraType(CameraType.FIRST_PERSON);cast(m,"2");}
            if(tick==948)cast(m,"4");
            if(tick>=958&&tick<989){double u=(tick-958)/31.;m.player.setYRot((float)(180*u*u*(3.-2*u)));}
            if(tick==752||tick==785||tick==830||tick==910||tick==995)stats(m);
            if(tick>=1016)finish(m);
            return;
        }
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
    // Real bosses against the real client: level, stats and weapon as a player of that level would have them.
    static Mob boss;static int phase,since,casts;static float before;
    static final Set<Integer> shots=new TreeSet<>();
    static List<Entity> everything(ServerPlayer p){var l=new ArrayList<Entity>();p.level().getAllEntities().forEach(l::add);return l;}
    static void rank(ServerPlayer p,int lv){
        int left=5*(lv-1);
        for(String k:List.of("int","wis","dex","luk","vit","str")){int n=Math.min(10,left);left-=n;Combat.score(p,k,n);}
        int tier=lv>=10?3:lv>=5?2:1;
        Combat.score(p,"lv",lv);Combat.score(p,"job",2);Combat.score(p,"rank2",tier);Combat.score(p,"equip",0);Combat.score(p,"book",1);
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Armory.weapon(2,tier)));
    }
    static void hero(ServerPlayer p,int lv,int points){
        p.teleportTo(p.level(),34.5,154.01,8.5,Set.of(),0,2,false);
        rank(p,lv);
        var b=Mage.books.computeIfAbsent(p.getUUID(),u->Mage.rules.new Book());
        Arrays.fill(b.cd,0);b.mana=100;b.lock=0;b.charge=points;b.used.clear();
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE,6000,4,false,false));
        for(Entity e:everything(p))if(e instanceof Mob||e instanceof net.minecraft.world.entity.item.ItemEntity||e instanceof ExperienceOrb)e.discard();
        targets.clear();boss=null;
        log("hero lv="+lv+" power="+Mage.power(p)+" int="+Combat.score(p,"int")+" wis="+Combat.score(p,"wis"));
        Mage.status(p,"","",true);
    }
    static void summon(ServerPlayer p,int n,double z){
        cmd(p,"execute positioned 34.5 154 "+z+" run function aetherfall:boss/spawn"+n);
        for(Entity e:everything(p))if(e instanceof Mob m&&m.isAlive()&&m.entityTags().contains("afBoss"))boss=m;
        boss.setTarget(p);since=tick;casts=0;before=boss.getHealth();
        log("boss "+boss.getName().getString()+" hp="+boss.getHealth()+"/"+boss.getMaxHealth());
    }
    static void aim(Minecraft m){
        for(Entity e:m.level.entitiesForRendering())if(e instanceof Mob q&&q.isAlive()&&boss!=null&&q.getUUID().equals(boss.getUUID())){
            var d=q.getBoundingBox().getCenter().subtract(m.player.getEyePosition());
            m.player.setYRot((float)Math.toDegrees(Math.atan2(-d.x,d.z)));m.player.setXRot((float)-Math.toDegrees(Math.atan2(d.y,Math.hypot(d.x,d.z))));
        }
    }
    static void balance(Minecraft m){
        tick++;
        if(tick>2600){log("timeout");finish(m);return;}
        if(tick==4){run(m,p->{setup(p);hero(p,1,0);});m.options.setCameraType(CameraType.FIRST_PERSON);}
        if(tick==30)run(m,p->{hero(p,5,0);Armory.sync(p,true);});
        if(tick==52)shots.add(tick);
        if(mode.equals("balanceguide")&&tick>=60&&tick<=100&&tick%20==0&&m.gui.screen() instanceof Journal){ // the other pages of the same screen
            if(tick==100){m.gui.setScreen(null);finish(m);return;}
            ((Journal)m.gui.screen()).guide=tick==80;shots.add(tick+10);
        }
        if(tick==54){
            log("guide open="+(m.gui.screen()!=null?m.gui.screen().getClass().getSimpleName():"none"));
            for(int k=1;k<4;k++){int n=k;new ItemStack(Armory.weapon(2,k)).getTooltipLines(Item.TooltipContext.of(m.level),m.player,net.minecraft.world.item.TooltipFlag.NORMAL).forEach(x->log("tooltip "+n+" | "+x.getString()));}
            if(mode.equals("balance"))m.gui.setScreen(null);
        }
        if(m.gui.screen()!=null)return;
        if(tick==60&&!Spells.mode)cast(m,"T");
        if(tick==66)shots.add(tick);
        if(tick==75&&!Spells.mode)Spells.send("T");
        int[][] card={{4,1},{5,2},{8,6},{13,17}}; // level, boss
        String[][] plan={{"6333","1111","3","1"},{"3333","1111","1"},{"6333","1111","333","1"},{"6333","1111","333","1"}};
        if(tick>=90&&phase<card.length){
            int[] c=card[phase];
            if(boss==null&&since<tick-60&&tick%10==0){since=tick;run(m,p->{hero(p,c[0],0);Mage.books.get(p.getUUID()).mode=true;summon(p,c[1],22.5);});return;}
            if(boss==null)return;
            aim(m);
            int t=tick-since;
            if(t==24||t==44||t==70||t==110||t==160)shots.add(tick);
            if(boss.isAlive()&&t>10&&t%4==0)run(m,p->{
                var b=Mage.books.get(p.getUUID());int active=(int)Mage.world(p).w.casts.stream().filter(q->!q.dead&&q.plan.n>1).count();
                for(String code:plan[phase]){
                    if(!b.reject(Mage.rules.new Plan(code),active).isEmpty())continue;
                    casts++;log("cast "+code+" t="+(tick-since)+" boss="+boss.getHealth()+" mana="+Math.round(b.mana));
                    m.execute(()->Spells.send(code));break;
                }
            });
            if(!boss.isAlive()||t>700){
                log("RESULT lv="+c[0]+" boss="+c[1]+" hp="+before+" dead="+!boss.isAlive()+" seconds="+(t-14)/20.+" casts="+casts);
                boss=null;phase++;since=tick;
            }
            return;
        }
        if(phase==card.length&&tick>since+60){
            phase++;m.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            run(m,p->{hero(p,13,50);Mage.books.get(p.getUUID()).mode=true;summon(p,17,30.5);
                boss.setNoAi(true);log("boss held still for the picture");});
            return;
        }
        if(phase==card.length+1&&boss!=null){
            int t=tick-since;aim(m);
            if(t==10){log("ultimate hp before="+boss.getHealth()+" charge="+Spells.charge);cast(m,"7");}
            if(t==12||t==60||t==150||t==205||t==245||t==252||t==262||t==290)shots.add(tick);
            if(t==245||t==249||t==253||t==257||t==300)log("ultimate t="+t+" hp="+boss.getHealth()+"/"+boss.getMaxHealth()+" y="+m.player.getY());
            if(t==330){run(m,p->log("after charge="+Mage.books.get(p.getUUID()).charge+" cd7="+genesis.Authority.cooldown(p)));}
            if(t==340)finish(m);
        }
    }
    /** Turns the compressed frames back into raw ones when the performance is over. */
    static void unpack()throws Exception{
        var press=net.jpountz.lz4.LZ4Factory.fastestInstance().fastDecompressor();
        List<Path> all;
        try(var files=Files.list(dir)){all=files.filter(f->f.toString().endsWith(".lz4")).sorted().toList();}
        byte[] frame=new byte[pixels.capacity()];
        for(Path f:all){
            press.decompress(Files.readAllBytes(f),0,frame,0,frame.length);
            Files.write(Path.of(f.toString().replace(".lz4","")),frame);Files.delete(f);
        }
        log("unpacked "+all.size());
    }
    static void finish(Minecraft m){
        Collections.sort(times);
        if(!times.isEmpty())log("longest_ms="+times.subList(Math.max(0,times.size()-6),times.size()));
        if(!times.isEmpty())log("frameCount="+frames+" fps="+frames*1e9/(System.nanoTime()-base)+" p95_ms="+times.get((int)(times.size()*.95))+" p99_ms="+times.get((int)(times.size()*.99)));
        for(int k=0;k<600&&unwritten.get()>0;k++)try{Thread.sleep(50);}catch(InterruptedException e){break;}
        if(cinema)try{unpack();}catch(Exception e){e.printStackTrace();}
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
                started=tick+(mode.equals("partyfinal")?200:0);
                for(var a:list){reset(a,0);Mage.input(a,"T");}
                log("four connected");
            }
        });
        if(host&&started>tick){ // one after another, same place, same chant: only level, stats and weapon differ
            int s=tick-started+200,who=s/50;
            if(s%50==5)run(m,p->{var a=p.level().getServer().getPlayerList().getPlayers().get(who);reset(a,0);rank(a,new int[]{1,4,8,13}[who]);Mage.books.get(a.getUUID()).mode=true;});
            if(s%50==10)run(m,p->Mage.input(p.level().getServer().getPlayerList().getPlayers().get(who),"1"));
            if(s%50==45)run(m,p->{
                var a=p.level().getServer().getPlayerList().getPlayers().get(who);double sum=0;int hit=0;
                for(var q:targets)if(q.getHealth()<1024){sum+=1024-q.getHealth();hit++;}
                log("solo "+a.getScoreboardName()+" lv="+Combat.score(a,"lv")+" power="+Mage.books.get(a.getUUID()).power+" hit="+hit+" damage="+sum+" perPower="+sum/Mage.power(a));
            });
        }
        if(host&&started>0&&tick>=started){
            int n=tick-started;
            if(mode.equals("partyrange")){
                if(n==12)run(m,p->{
                    int j=0;
                    reset(p,50);
                    Mage.books.get(p.getUUID()).mode=true;
                    Mage.status(p,"","",true);
                    for(var observer:p.level().getServer().getPlayerList().getPlayers()){
                        if(observer==p)continue;
                        int d=new int[]{50,100,200}[j];
                        float pitch=new float[]{-42,-31,-20}[j++];
                        for(int x=33;x<=35;x++)for(int z=11+d;z<=13+d;z++)
                            p.level().setBlockAndUpdate(new BlockPos(x,153,z),Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                        observer.teleportTo(observer.level(),34.5,154,12.5+d,Set.of(),180,pitch,false);
                        log("observer "+observer.getScoreboardName()+" d="+d);
                    }
                    log("observers="+j+" ready to receive one cast");
                });
                if(n==128)run(m,p->{
                    for(var q:p.level().getServer().getPlayerList().getPlayers())if(q!=p)
                        log("actual "+q.getScoreboardName()+" distance="+p.distanceTo(q)+" at="+q.position());
                });
                if(n==141){m.options.setCameraType(CameraType.THIRD_PERSON_FRONT);cast(m,"7");}
                if(n==270||n==459)stats(m);
                if(n>=491)finish(m);
                return;
            }
            if(mode.equals("partygenesis")){
                if(n==12)run(m,p->{
                    int j=0;
                    for(var observer:p.level().getServer().getPlayerList().getPlayers()){
                        if(observer==p)continue;
                        observer.teleportTo(observer.level(),32.5+2*j,154.1,32.5,Set.of(),180,-48,false);
                        j++;
                    }
                    reset(p,50);Mage.books.get(p.getUUID()).mode=true;
                    Mage.status(p,"","",true);
                    log("observers="+j+" ready to receive one cast");
                });
                if(n==40){m.options.setCameraType(CameraType.THIRD_PERSON_FRONT);cast(m,"7");}
                if(n==154||n==308||n==369)stats(m);
                if(n>=385)finish(m);
                return;
            }
            if(mode.equals("partymerged")){
                if(n==12)run(m,p->{
                    reset(p,50);Mage.books.get(p.getUUID()).mode=true;Mage.status(p,"","",true);
                    double[][] at={{27.5,14.5},{41.5,14.5},{34.5,4.5}};int j=0;
                    for(var a:p.level().getServer().getPlayerList().getPlayers())if(a!=p){
                        reset(a,0);Mage.books.get(a.getUUID()).mode=true;
                        a.teleportTo(a.level(),at[j][0],154.1,at[j][1],Set.of(),0,1,false);j++;
                    }
                    log("friends="+j);
                });
                if(n==40){m.options.setCameraType(CameraType.THIRD_PERSON_FRONT);cast(m,"7");}
                if(n>=26&&n<=326&&n%30==26)run(m,p->{
                    String[] song={"2","6333","5","21","3333","1","6333","4","2","3333","5454"};int k=(n-26)/30,j=0;
                    for(var a:p.level().getServer().getPlayerList().getPlayers())if(a!=p){
                        var b=Mage.books.get(a.getUUID());Arrays.fill(b.cd,0);b.mana=100;b.lock=0;
                        Mage.input(a,song[(k+3*j++)%song.length]);
                    }
                    var w=Mage.world(p).w;log("friends cast "+k+" shots="+w.shots.size()+" fields="+w.fields.size());
                });
                if(n==330||n==369)stats(m);
                if(n>=385)finish(m);
                return;
            }
            if(mode.equals("partychantmerged")){ // four mages at once, each with a long chant of their own
                String[][] song={{"1313","2443","3642","1356"},{"6333","1354","5223","2136"},{"4163","3526","553","2444"},{"6253","1534","3214","4625"},{"213","4443","2222","5454"}};
                double[][] at={{34.5,6.5},{27.5,11.5},{34.5,13.5},{41.5,11.5}};
                if(n%100==40&&n/100<=song.length)run(m,p->{
                    int k=n/100,j=0;var w=Mage.world(p).w;
                    log("chants "+k+" still there: casts="+w.casts.size()+" shots="+w.shots.size()+" fields="+w.fields.size()+" frozen="+w.frozen.size());
                    if(k==song.length)return;
                    var all=new ArrayList<ServerPlayer>(p.level().getServer().getPlayerList().getPlayers());all.remove(p);all.add(0,p);
                    for(var a:all){
                        reset(a,0);Mage.books.get(a.getUUID()).mode=true;
                        a.teleportTo(a.level(),at[j][0],154.1,at[j][1],Set.of(),0,1,false);
                        if(k==3&&j==1)Mage.afterglow(a);
                        Mage.input(a,song[k][j++]);
                    }
                });
                if(n>=560){log("bodies "+bodies);finish(m);}
                return;
            }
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
    static final boolean cinema=mode.startsWith("takeArtCinema");
    static final int[] heard=new int[30];
    static final Set<Integer> bodies=new TreeSet<>();
    static int recorded=-1,poses;
    public static void cues(MageNet.Frame frame){
        if(!Files.exists(Path.of(".mage-lab")))return;
        Album.cues(frame);
        int limit=4;
        for(var g:frame.list()){
            int id=g.kind();
            if(id==31)bodies.add(g.whole());
            if(id==27){
                poses++;
                if(poses==1||poses%10==0)log("received cast gestures="+poses+" entity="+g.id()+" skill="+g.flags());
                continue;
            }
            if(!cinema||id<10||id>=heard.length||limit<1||heard[id]+(id==20?4:2)>tick)continue;
            limit--;heard[id]=tick;
            var player=Minecraft.getInstance().player;
            log("sound "+id+" "+g.stage()+" "+(System.nanoTime()-base)/1e9+" "+(player==null?0:g.p().distanceTo(player.getEyePosition())));
        }
    }
    // The film is compressed without loss by its own thread. Raw frames fill the disk queue and stop the game for seconds.
    record Shot(Path file,java.nio.ByteBuffer data){}
    static final java.util.concurrent.LinkedBlockingQueue<Shot> film=new java.util.concurrent.LinkedBlockingQueue<>();
    static final java.util.concurrent.LinkedBlockingQueue<java.nio.ByteBuffer> spare=new java.util.concurrent.LinkedBlockingQueue<>();
    static final java.util.concurrent.atomic.AtomicInteger unwritten=new java.util.concurrent.atomic.AtomicInteger();
    static int buffers;
    static java.nio.ByteBuffer sheet(int size)throws InterruptedException{
        if(buffers==0){
            var t=new Thread(()->{
                var press=net.jpountz.lz4.LZ4Factory.fastestInstance().fastCompressor();
                var small=org.lwjgl.BufferUtils.createByteBuffer(press.maxCompressedLength(size));
                while(true)try{
                    Shot shot=film.take();
                    small.clear();press.compress(shot.data,small);small.flip();
                    try(var out=FileChannel.open(Path.of(shot.file+".lz4"),StandardOpenOption.CREATE,StandardOpenOption.TRUNCATE_EXISTING,StandardOpenOption.WRITE)){
                        while(small.hasRemaining())out.write(small);
                    }
                    shot.data.clear();spare.add(shot.data);unwritten.decrementAndGet();
                }catch(Exception e){e.printStackTrace();return;}
            },"film");
            t.setDaemon(true);t.start();
        }
        var b=spare.poll();
        if(b!=null)return b;
        if(buffers<160){buffers++;return org.lwjgl.BufferUtils.createByteBuffer(size);}
        return spare.take();
    }
    public static void frame(GameRenderer r){
        if(done||mode.equals("off")||mode.equals("smoke")||tick<45||!Files.exists(Path.of(".mage-lab")))return;
        if(mode.equals("live")){Live.frame(r);return;}
        if(mode.endsWith("range")&&party){
            float age=genesis.Bench.sceneTime();
            if(audienceFrame<audienceFrames.length&&age>=audienceFrames[audienceFrame]){
                Album.out=Path.of(".");
                Album.width=r.mainRenderTarget().width;
                Album.height=r.mainRenderTarget().height;
                Album.shoot(r,"scene"+audienceFrame);
                log("audience frame "+(audienceFrame++)+" age="+age);
            }
            return;
        }
        long now=System.nanoTime();
        if(base==0)base=now;
        if(prev!=0)times.add((now-prev)/1e6);prev=now;frames++;
        int number=cinema?(int)Math.round((now-base)*60.e-9):tick;
        if(mode.startsWith("verify")||party&&!(mode.endsWith("merged")&&tick%(host?10:15)==0)||number==recorded||cinema&&(number&1)!=0||(mode.startsWith("balance")?!shots.contains(tick):!capture&&!party&&tick%4!=0))return;
        recorded=number;
        if(cinema&&tick!=last) log("video "+number);
        last=tick;
        var target=r.mainRenderTarget();int width=target.width,height=target.height;
        if(read==0){
            read=glGenFramebuffers();
            log("recording "+width+"x"+height+" "+mode);
        }
        if(cinema)try{pixels=sheet(width*height*4);}catch(InterruptedException e){return;}
        else if(pixels==null||pixels.capacity()!=width*height*4)pixels=org.lwjgl.BufferUtils.createByteBuffer(width*height*4);
        int old=glGetInteger(GL_READ_FRAMEBUFFER_BINDING);
        glBindFramebuffer(GL_READ_FRAMEBUFFER,read);
        glFramebufferTexture2D(GL_READ_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,((GlTexture)target.getColorTexture()).glId(),0);
        pixels.clear();glReadPixels(0,0,width,height,GL_RGBA,GL_UNSIGNED_BYTE,pixels);
        glBindFramebuffer(GL_READ_FRAMEBUFFER,old);
        try{
            Files.createDirectories(dir);
            var file=dir.resolve("%05d.rgba".formatted(number));
            if(cinema){unwritten.incrementAndGet();film.add(new Shot(file,pixels));return;}
            try(var out=FileChannel.open(file,StandardOpenOption.CREATE,StandardOpenOption.TRUNCATE_EXISTING,StandardOpenOption.WRITE)){
                while(pixels.hasRemaining())out.write(pixels);
            }
        }catch(Exception e){throw new IllegalStateException(e);}
    }
}

