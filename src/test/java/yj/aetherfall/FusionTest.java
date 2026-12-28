package yj.aetherfall;

import static org.junit.jupiter.api.Assertions.*;
import static yj.aetherfall.ArcaneTest.*;
import static yj.aetherfall.ArcaneWorld.*;
import java.util.*;
import net.minecraft.world.phys.*;
import org.junit.jupiter.api.Test;

/** Regressions in actual server decisions, never the names or colours of the recipes. */
class FusionTest {
  private ArcaneTest.Lab lab() { return new ArcaneTest().new Lab(); }

  @Test void timeBanksTheWholeDescentAndDoesNotChargeForBreakingIt() {
    var t=lab();
    var c=t.cast("6333");
    t.run(17);
    assertEquals(4,c.reached);
    assertEquals(60,t.w.shots.size());
    assertEquals(0,t.damage,.001);
    assertTrue(c.fusion.waiting());
    int cd=t.b.cd[6];double mp=t.b.mana;
    assertEquals("",t.w.cast(HERO,t.b,"6"));
    assertEquals(mp,t.b.mana,.001);
    assertEquals(cd,t.b.cd[6]);
    t.run(1);
    assertFalse(c.fusion.waiting());
    assertTrue(t.damage>=210);
    t.run(8);
    assertEquals(412.8+210,t.damage,.01);
  }

  @Test void aClockWithoutAProjectileCanBeReleasedExactlyOnce() {
    var t=lab();
    var c=t.cast("66");
    t.run(10);
    assertTrue(c.fusion.waiting());
    assertTrue(t.w.shots.isEmpty());
    assertEquals(0,t.damage);
    assertEquals("",t.w.cast(HERO,t.b,"6"));
    assertNotEquals("",t.w.cast(HERO,t.b,"6"));
    t.run(1);
    assertEquals(45,t.damage,.01);
    t.run(100);
    assertEquals(1,t.hits);
  }

  @Test void noTimeDebtSurvivesCancellationDeathOrUnload() {
    for(int mode=0;mode<3;mode++){
      var t=lab();
      var c=t.cast("266");
      t.run(18);
      assertTrue(c.fusion.waiting());
      if(mode==2)t.edge=5;
      else t.w.cancel(HERO,mode==1);
      t.run(120);
      assertFalse(c.fusion.waiting());
      assertEquals(0,t.damage,.01);
      assertTrue(t.w.casts.isEmpty() && t.w.fields.isEmpty() && t.w.frozen.isEmpty());
    }
  }

  @Test void timeDoesNotTurnACompletelyMissedAttackIntoAHit() {
    var t=lab();
    t.empty=true;
    var c=t.cast("1666");
    t.run(50);
    assertEquals(1,c.reached);
    assertEquals(0,t.hits);
    assertTrue(c.finished && !c.fusion.waiting());
  }

  @Test void dashRemembersTheTargetItPassedWithoutSeekingThroughAWall() {
    for(String code:List.of("42","46","466","4426","4666")){
      var t=lab();
      var c=t.cast(code);
      t.run(140);
      assertEquals(code.length(),c.reached,code);
      assertTrue(t.damage>0,code);
      assertTrue(t.damage<=210.001,code);
    }
    var t=lab();
    t.wall=10;
    t.cast("466");
    t.run(140);
    assertEquals(0,t.damage,.01);
  }

  @Test void repeatedGatesLetTheirOwnersProjectilesReturnButOtherGatesDoNot() {
    for(String code:List.of("5","55")){
      var t=lab();
      t.cast(code);
      t.run(18);
      var gate=t.w.fields.getFirst();
      var cross=t.w.gate(gate.exit.subtract(LOOK),gate.exit.add(LOOK),false,t.b,HERO);
      assertEquals(code.equals("55"),cross!=null);
      if(cross!=null) assertTrue(cross.reverse());
      assertNull(t.w.gate(gate.exit.subtract(LOOK),gate.exit.add(LOOK),false,t.b,MOB));
    }
  }

  @Test void aMergedFieldRetainsItsLatestStageAndCollisionRadius() {
    for(String code:List.of("222","555","666")){
      var t=lab();
      var c=t.cast(code);
      var f=t.w.fields.getFirst();
      double original=Fusion.fieldRadius(t.w,f);
      t.run(19);
      assertEquals(1,t.w.fields.size());
      assertEquals(2,f.step);
      assertEquals(3,f.layers);
      assertEquals(Grimoire.index(code),c.line[f.step]);
      assertTrue(Fusion.fieldRadius(t.w,f)>original);
    }
  }

  @Test void eachParentChangesASubsequentGateAndEachChildCanImprintItInReverse() {
    for(int k=1;k<=6;k++){
      var t=lab();
      t.cast(""+k+"5");t.run(25);
      var f=t.w.fields.stream().filter(a->a.kind==5).findFirst().orElseThrow();
      assertEquals(k,f.infusion);
      int bits=f.gateFlags();
      assertTrue(bits>=0 && bits<64 && (bits&10)==0);
      assertEquals(k, ((bits>>2)&1)|((bits>>3)&6));
      if(k==5)continue;
      t=lab();
      t.cast("5"+k);t.run(13);
      f=t.w.fields.stream().filter(a->a.kind==5).findFirst().orElseThrow();
      assertEquals(-k,f.infusion);
      assertEquals(1,f.gateFlags()&1);
    }
  }

  /** A dash used to leave the finished body behind the caster, or around the caster's own head. */
  @Test void theBodyOfALongChantStaysBeforeTheEyesAfterADash() {
    int seen=0;
    for(double far:new double[]{5,8,12,17,24})
      for(int k=1;k<=1554;k++){
        String code=Grimoire.code(k);
        if(code.length()<3 || !code.contains("4"))continue;
        var t=lab();
        t.target=ZERO.add(0,0,far);
        var c=t.cast(code);
        int end=-1;
        for(int i=0;i<150 && (end<0 || i<=end+16);i++){
          t.run(1);
          if(end<0 && c.reached==code.length())end=i;
          if(end<0 || i<end+2)continue;
          Vec3 v=c.heart.subtract(t.eye);
          assertTrue(v.z>1.4 && v.z>.6*v.length(),code+" with the enemy at "+far+": "+v);
        }
        if(end>=0)seen++;
      }
    assertTrue(seen>3700,""+seen);
  }

  /** What is struck by a long chant glows in the colours of that chant. */
  @Test void aHitTellsWhichLongChantItBelongsTo() {
    var t=lab();
    var c=t.cast("1354");
    t.run(30);
    assertEquals(c.whole(),c.mark(ZERO).whole());
    assertEquals(Grimoire.index("1354"),c.whole());
    var two=lab().cast("13");
    assertEquals(0,two.mark(ZERO).whole());
    assertNull(t.w.striking);
  }
}
