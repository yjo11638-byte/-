package yj.aetherfall;

import static org.junit.jupiter.api.Assertions.*;
import java.math.BigInteger;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import yj.aetherfall.Growth.Stat;

class GrowthTest {
  final Grimoire g = new Grimoire(Grimoire.DEFAULT);
  static void add(Grimoire.Book b, Stat stat, int n) {
    if (n == 0) return;
    var amount = BigInteger.valueOf(n);
    b.growth.free=b.growth.free.add(amount);
    assertTrue(b.growth.invest(stat,amount));
  }

  @Test void curves() throws Exception {
    StringBuilder out=new StringBuilder("each,mp,regen_s,power,normal_s6_ticks,surge_s6_ticks,echo_pct,transfer_pct,seal,affordable_overloaded,final_ult\n");
    for(int n : new int[]{0,1,10,25,50,100,150,250,500,1000,10000}) {
      var b=g.new Book();
      for(var stat:Stat.values()) add(b,stat,n);
      var r=b.growth;
      b.cd[6]=g.new Plan("6").cool[6];
      int normal=b.remaining(6,b.cd[6]);
      b.surge();b.charge=50;
      int affordable=0;
      for(int i=1;i<=1554;i++) if(b.price(g.new Plan(Grimoire.code(i)))<=b.capacity()) affordable++;
      int ticks=0;
      while(b.cd[6]>0){b.tick(); ticks++;}
      b.surge();
      out.append(String.format(Locale.ROOT,"%d,%.0f,%.3f,%.2f,%d,%d,%d,%.3f,%.1f,%d,%.2f%n",
          n,b.capacity(),20*b.regen(),r.power,normal,ticks,n,100*r.ratio,r.seal,affordable,
          b.boost()*r.power*g.d("ultimate.damage")));
    }
    Files.writeString(Path.of("build/growth.csv"),out);
  }

  @Test void sustained() throws Exception {
    StringBuilder log=new StringBuilder("spirit_and_haste,paid,charge,tick50,mana_left,orders\n");
    int fastest=300;
    String[] codes={"1111","3333","1131","3111","1113","1311","1133","3131","3311","3313","1331","1333","3331","1313","3113","3133","111","113","311","131","333","133","331","313","11","33","13","31","1","3"};
    for(int level:new int[]{0,25,50,100,250,500,1000,2000,5000,10000}){
      ArcaneTest a=new ArcaneTest();
      var lab=a.new Lab();
      var b=lab.b;
      add(b,Stat.spirit,level);
      add(b,Stat.haste,level);
      b.mana=b.capacity();
      b.surge();
      b.ultimateCd=100;
      Set<String> paid=new LinkedHashSet<>();
      int tick=0;
      while(tick<300 && (b.charge<50 || b.ultimateCd>0)){
        // One command every six ticks at most. Ignore all spells that have been used.
        if(tick%6==0) for(String s:codes) {
          if(paid.contains(s)) continue;
          if(lab.w.cast(ArcaneTest.HERO,b,s).isEmpty()){paid.add(s);break;}
        }
        lab.run(1);
        tick++;
      }
      int reached=b.charge==50 && b.ultimateCd==0 ? tick : -1;
      if(reached>0) fastest=Math.min(fastest,reached);
      log.append(level+","+paid.size()+","+b.charge+","+reached+","+(int)b.mana+","+String.join(" ",paid)+"\n");
    }
    Files.writeString(Path.of("build/rotation.csv"),log);
    assertTrue(fastest<300);
  }

  @Test void timing() {
    var b=g.new Book();
    b.mode=true;
    assertEquals(4,b.credit("1234",4,true,0));
    assertEquals(1.024,b.boost(),1e-10);
    b.charge=50;
    assertEquals(1.3,b.boost());
    b.cd[6]=400;
    b.surge();
    assertEquals(1.95,b.boost(),1e-9);
    double ult=b.boost()*g.d("ultimate.damage");
    b.consume();
    assertEquals(1755,ult,1e-8);
    assertEquals(0,b.charge);
    assertEquals(4,b.credit("1234",4,true,1));
    assertEquals(0,b.credit("1234",4,true,1));
    b.tick();
    assertEquals(398,b.cd[6]);
    b.surge();
    assertEquals(398,b.cd[6]);
    assertEquals(300,b.surge);
    assertEquals(1.536,b.boost(),1e-8);
    b.surge=1;
    b.tick();b.tick();
    assertEquals(395,b.cd[6]);
    add(b,Stat.haste,25);
    for(int i=0;i<4;i++) b.tick();
    assertEquals(390,b.cd[6]);
    assertEquals(312,b.remaining(6,b.cd[6]));
    String old=Grimoire.DEFAULT.replace("rules.version = 18","rules.version = 12").replace("surge.damageMul=1.5","surge.damageMul=2");
    assertEquals(1.5,new Grimoire(Grimoire.upgrade(old)).d("surge.damageMul"));
  }

  @Test void distributionsAndPersistence() throws Exception {
    var b=g.new Book();
    add(b,Stat.echo,275);
    for(int n=0;n<100;n++) assertEquals(n<75?3:2,b.growth.echoes(n).intValueExact());
    var amount=BigInteger.TEN.pow(50);
    b.growth.free=amount;
    assertTrue(b.growth.invest(Stat.power,amount));
    assertFalse(b.growth.invest(Stat.power,BigInteger.ONE));
    var out=new java.io.ByteArrayOutputStream();
    b.growth.save(new java.io.DataOutputStream(out));
    var r=new Growth(g);
    r.load(new java.io.DataInputStream(new java.io.ByteArrayInputStream(out.toByteArray())));
    assertEquals(amount,r.get(Stat.power));
    r.refund();
    assertEquals(amount.add(BigInteger.valueOf(275)),r.free);
    assertEquals(1,r.power);
  }

  @Test void noRecursiveProc() {
    var a=new ArcaneTest();
    var t=a.new Lab();
    add(t.b,Stat.echo,200);
    t.b.charge=25;
    t.b.surge();
    var original=t.cast("1");
    assertEquals(1.725,original.boost,1e-9);
    assertEquals(86,t.b.mana);
    t.b.surge=0;
    t.run(80);
    assertEquals(3,t.hits);
    assertEquals(56*1.725*3,t.damage,1e-5);
    assertTrue(t.w.echoes.isEmpty());
    assertEquals(1,t.b.serial);
    assertEquals(26,t.b.charge);
    var other=a.new Lab();
    add(other.b,Stat.echo,1000000);
    other.cast("3");
    other.w.cancel(ArcaneTest.HERO,false);
    assertTrue(other.w.echoes.isEmpty());
  }

  @Test void everyChant() {
    var a=new ArcaneTest();
    int triggered=0;
    for(int i=1;i<=1554;i++) {
      var t=a.new Lab();
      String code=Grimoire.code(i);
      add(t.b,Stat.spirit,150);
      t.b.mana=t.b.capacity();
      t.b.surge();
      add(t.b,Stat.echo,100);
      var original=t.cast(code);
      t.b.surge=0;
      for(int tick=0;tick<280;tick++) {
        t.run(1);
        for (var e:t.w.casts) if(e.echo) {
          assertEquals(original.visual(),e.visual(),code);
          assertTrue(e.overloaded,code);
          assertEquals(0,e.repeats.signum(),code);
          assertEquals(code.length(),e.reached,code);
          for(int j=0;j+1<code.length();j++) assertEquals(0,e.counts[j],code);
        }
      }
      if (original.reached==code.length()) {
        triggered++;
        assertEquals(2,t.births[code.length()-1],code);
        assertNotNull(original.repeat,code);
        assertEquals(0,original.repeat.left.signum(),code);
      }
      assertEquals(1,t.b.serial,code);
      assertTrue(t.w.echoes.isEmpty()&&t.w.casts.isEmpty()&&t.w.bodies.isEmpty(),code);
    }
    System.out.println("GROWTH 1554 plans, last stages reached="+triggered);
    assertEquals(1554,triggered);
  }
}
