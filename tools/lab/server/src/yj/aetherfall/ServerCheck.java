package yj.aetherfall;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.DamageTypeTags;

public class ServerCheck {
    @GameTest
    public void dedicated(GameTestHelper h){
        var l=h.getLevel();
        var server=l.getServer();
        var cmds=server.getCommands().getDispatcher().getRoot();
        h.assertTrue(cmds.getChild("genesis")!=null&&cmds.getChild("mage")!=null&&cmds.getChild("genesis").getChild("fill")!=null&&cmds.getChild("mage").getChild("stats")!=null,"commands");
        var type=l.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(Battlefield.TYPE);
        h.assertTrue(type.is(DamageTypeTags.BYPASSES_COOLDOWN)&&type.is(DamageTypeTags.BYPASSES_ARMOR)&&type.is(DamageTypeTags.NO_KNOCKBACK),"arcane tags");
        var p=h.makeMockServerPlayerInLevel();
        for(int x=0;x<6;x++)for(int z=0;z<8;z++)h.setBlock(x,0,z,Blocks.STONE);
        for(int y=1;y<5;y++)h.setBlock(2,y,4,Blocks.STONE);
        Vec3 at=Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(2,1,1)));
        p.setPos(at);p.setXRot(1);p.setYRot(0);
        Combat.score(p,"lv",1);Combat.score(p,"job",2);
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Armory.weapon(2,1)));
        h.assertTrue(Mage.equipped(p),"relic");
        var w=Mage.world(p);
        var b=Mage.rules.new Book();b.mode=true;
        var id=p.getUUID();Mage.books.put(id,b);
        h.assertTrue(w.w.cast(id,b,"4").isEmpty(),"blink accepted");
        double distance=p.position().distanceTo(at);
        h.assertTrue(distance>=1&&distance<=2.3,"wall rejected: "+distance);
        h.assertTrue(!w.w.cast(id,b,"4").isEmpty(),"cooldown");
        h.assertTrue(Mage.ultimate(p)==0,"empty ultimate");
        int priorMana=(int)b.mana, priorWait=b.cd[4];
        b.ultimateCd=37;
        h.assertTrue(Mage.fill(p)==1 && b.charge==50 && b.ultimateCd==37 && b.cd[4]==priorWait && (int)b.mana==priorMana,"full without resetting cooldowns");
        b.charge=b.ultimateCd=0;
        h.assertTrue(!w.loaded(at.add(6000,0,0)),"chunk not force-loaded");
        h.assertTrue(!w.safe(id,at.add(6000,0,0)),"unloaded safety");
        w.leave(id);
        w = Mage.world(p);
        w.w.users.put(id,b);
        var g=b.growth;
        g.free=java.math.BigInteger.valueOf(151);
        g.invest(Growth.Stat.transfer,java.math.BigInteger.valueOf(50));
        g.invest(Growth.Stat.seal,java.math.BigInteger.ONE);
        g.invest(Growth.Stat.echo,java.math.BigInteger.valueOf(100));
        var mob=net.minecraft.world.entity.EntityTypes.HUSK;
        var first=h.spawn(mob,1,1,2);
        var second=h.spawn(mob,1,1,3);
        var boss=h.spawn(mob,1,1,6);
        first.addTag("afSummoned");
        second.addTag("afMinion");
        boss.addTag("afBoss");
        first.setHealth(4);first.setAbsorptionAmount(2);
        double hp=first.getHealth()+first.getAbsorptionAmount();
        second.setHealth(3);boss.setHealth(20);
        var base=new Impact.Spell(1,false);
        var src=w.impact.source(p);
        w.impact.hit(p,first,src,42,base,1);
        double expected=20-((42-hp)*.5-3)*.5;
        System.out.println("[Growth] minion chain boss="+boss.getHealth()+" expected="+expected+" bank="+g.stored);
        h.assertTrue(!first.isAlive()&&!second.isAlive()&&Math.abs(boss.getHealth()-expected)<.001&&g.stored==0,"single residual chain");
        h.assertTrue(g.free.signum()==0,"summons never pay points");
        w.impact.hit(p,boss,src,boss.getHealth()+20,base,2);
        h.assertTrue(g.free.intValueExact()==5,"boss growth reward");
        h.assertTrue(Math.abs(g.stored-10)<.001,"stored excess");
        var next=h.spawn(mob,1,1,7);
        var release=new Impact.Spell(1,false);
        next.setInvulnerable(true);
        h.assertTrue(!w.impact.hit(p,next,src,1,release,1)&&g.stored==10,"rejected target cannot burn bank");
        next.setInvulnerable(false);
        w.impact.hit(p,next,src,1,release,1);
        h.assertTrue(next.getHealth()==9&&g.stored==0,"bank released exactly once");
        w.impact.hit(p,next,src,1,new Impact.Spell(1,false),1);
        var key=new Impact.Key(id,next.getUUID());
        h.assertTrue(w.impact.seals.get(key).mask==1&&next.getHealth()==8,"duplicate blocked");
        w.impact.mark(p,next,release,2);
        h.assertTrue(w.impact.seals.get(key).mask==3,"second seal");
        w.impact.mark(p,next,release,4);
        h.assertTrue(!next.isAlive()&&!w.impact.seals.containsKey(key)&&g.stored==9,"seal burst can transfer once");
        h.assertTrue(g.free.intValueExact()==6,"ordinary growth reward");
        System.out.println("[Trio] fill, minions 0, boss 5 and regular kill 1 verified");
        var legacy=java.util.UUID.randomUUID();
        try {
          java.nio.file.Files.createDirectories(Mage.save);
          var file=Mage.save.resolve(legacy+".dat");
          try(var out=new java.io.DataOutputStream(java.nio.file.Files.newOutputStream(file))) {
            out.writeInt(4);out.writeDouble(77.25);out.writeInt(21);out.writeBoolean(true);
            for(int i=1;i<=6;i++){out.writeInt(i);out.writeInt(2*i);}
            var flags=new java.util.BitSet();flags.set(1554);out.write(flags.toByteArray());
          }
          var converted=Mage.restore(legacy);
          h.assertTrue(converted.mana==77.25 && converted.charge==21 && converted.ignore &&
              converted.cd[4]==4 && converted.used.get(1554) && converted.capacity()==100 &&
              java.nio.file.Files.exists(Mage.save.resolve(legacy+".v4.bak")),"v4 migration");
        } catch (java.io.IOException e) {throw new RuntimeException(e);}
        Mage.complete(p,5);
        h.assertTrue(b.surge==300 && b.ultimateCd==100,"post cinematic clocks");
        Mage.persist(id,b);
        var saved=Mage.restore(id);
        h.assertTrue(saved.surge==300 && saved.ultimateCd==100&&saved.growth.stored==9&&saved.growth.ratio==.5,"ledger reload");
        System.out.println("[Growth] bank, rejected target, seal, clocks, persistence passed");
        b.surge=0;
        w.leave(id);
        h.assertTrue(w.w.fields.isEmpty()&&w.w.casts.isEmpty(),"cleanup");
        for(int j=1;j<=10;j++)if(j!=2){
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Armory.weapon(j,1)));
            Combat.score(p,"job",j);Combat.clear(id);Combat.score(p,"normal",0);
            h.assertTrue(!Mage.equipped(p),"wrong job");Combat.use(p,0);
            h.assertTrue(Combat.states.containsKey(id),"job "+j);
        }
        System.out.println("[DEDICATED] "+server.getClass().getName()+" displacement="+distance+" commands, arcane tags, cooldown, unload and 9 other jobs OK");
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Armory.weapon(2,1)));
        Combat.score(p,"job",2);Combat.clear(id);
        var n=server.getLevel(net.minecraft.world.level.Level.NETHER);
        p.setPos(at);Mage.world(p);b.mode=true;b.mana=100;b.lock=0;
        h.assertTrue(w.w.cast(id,b,"6333").isEmpty(),"cast before teleport");
        h.assertTrue(w.w.fields.size()==1&&!w.w.casts.getFirst().queue.isEmpty(),"stasis pending");
        h.assertTrue(n!=null&&p.teleportTo(n,0.5,84,0.5,java.util.Set.of(),0,0,false),"nether");
        var other=Mage.world(p);
        h.assertTrue(w.w.fields.isEmpty()&&w.w.casts.isEmpty()&&w.w.shots.isEmpty(),"level switch leak");
        p.teleportTo(l,at.x,at.y,at.z,java.util.Set.of(),0,0,false);
        w=Mage.world(p);b.mana=100;b.lock=0;java.util.Arrays.fill(b.cd,0);
        h.assertTrue(w.w.cast(id,b,"63").isEmpty(),"before death");
        var field=w.w.fields.getFirst();var cast=field.c;
        System.out.println("[DEDICATED] before ack transitioning="+p.isChangingDimension()+" before kill invulnerable="+p.isInvulnerableTo(l,p.damageSources().genericKill()));
        p.hasChangedDimension(); // test-mock-player has no client to acknowledge the dimension transition
        p.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
        p.kill(l);
        System.out.println("[DEDICATED] killed="+p.isDeadOrDying()+" cancelled="+cast.dead+" scheduled="+cast.queue.size()+" fieldEnd="+field.end);
        h.assertTrue(p.isDeadOrDying(),"fixture player must die");
        h.assertTrue(cast.dead&&cast.queue.isEmpty()&&field.end<=w.w.now+20,"death cancellation");
        System.out.println("[DEDICATED] dimension teleport and player death verified");
        h.succeed();
    }
}
