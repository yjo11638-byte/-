package yj.aetherfall;

import static java.lang.Math.*;
import static yj.aetherfall.ArcaneWorld.*;

import java.util.*;
import net.minecraft.world.phys.*;
import yj.aetherfall.ArcaneWorld.*;

/**
 * A cast keeps the place, direction and geometry reached by its previous step. A later step
 * transforms that live geometry, rather than asking the input buffer for an effect number.
 * A stroke is both the server's swept damage volume and the client's visible cutting edge.
 */
final class Fusion {
  static final int LIVE = 29, HELD = 30;

  static final String[][] NAMES = {
    {},
    {"", "십자단층", "열극의 심장", "검날 회랑", "섬광절단", "양면절개", "정지선"},
    {"", "사건의 지평", "쌍성붕괴", "나선검우", "중력 견인", "심연의 수문", "정지궤도"},
    {"", "삼중파단", "검의 소용돌이", "황금 성좌", "검익돌진", "왕관의 문", "봉인검진"},
    {"", "잔영협격", "추격성", "교차사격", "유성궤적", "잔영회랑", "시간의 발자국"},
    {"", "거울참", "역류하는 문", "쌍문검진", "문턱돌파", "접힌 회랑", "쌍문시계"},
    {"", "지연참", "시계추", "정지검우", "순간의 틈", "시간차 관문", "영겁의 종"}
  };
  static final String[] HERITAGE = {"", "절단면", "인력", "분열검", "잔영", "양문", "시차"};

  static String title(String code) {
    int n = code.length();
    if (n < 2) return Grimoire.NAME[code.charAt(0)-'0'];
    StringBuilder b = new StringBuilder();
    for (int i=0;i<n-2;i++) b.append(HERITAGE[code.charAt(i)-'0']).append(" · ");
    return b.append(NAMES[code.charAt(n-2)-'0'][code.charAt(n-1)-'0']).toString();
  }

  private final ArcaneWorld world;
  private final Cast cast;
  // Last aim *before* each dash, plus the actual displacement after clipping/portal travel.
  private final Vec3[] focus = new Vec3[4], takeoff = new Vec3[4], landing = new Vec3[4];
  private final Field[] source = new Field[4];
  private Vec3 tangent, anchor;
  private double reach = 1;
  private final List<Strike> pending = new ArrayList<>(3);

  Fusion(ArcaneWorld world, Cast c) { this.world = world; cast = c; }
  int skill(int n) { return n < 0 ? 0 : cast.plan.skill[n]; }

  // Snapshot only the input geometry. Pending strikes belong to the original cast.
  void inheritFrom(Fusion other) {
    System.arraycopy(other.focus,0,focus,0,4);
    System.arraycopy(other.takeoff,0,takeoff,0,4);
    System.arraycopy(other.landing,0,landing,0,4);
    System.arraycopy(other.source,0,source,0,4);
    tangent = other.tangent;
    anchor = other.anchor;
    reach = other.reach;
  }

  boolean has(Field f) {
    for (var s : source) if (s == f) return true;
    return false;
  }

  void prepareDash(int n, Vec3 eye) {
    takeoff[n] = eye;
    Vec3 q = world.space.sight(cast.owner, min(16, world.d("s6.range")));
    if (world.space.loaded(q) && world.space.wall(eye,q) > eye.distanceTo(q)
        && !world.space.enemies(around(q,.55)).isEmpty()) focus[n] = q;
  }

  Vec3 deployFromEcho(int n, Vec3 old) {
    if (skill(n-1)!=4) return old;
    Vec3 q=focus[n-1];
    return q!=null && world.space.loaded(q)
        && world.space.wall(old,q)>old.distanceTo(q) ? q : old;
  }

  void remember(int n, Field f, Vec3 at) {
    source[n]=f;
    if (skill(n)==4) landing[n]=at;
  }

  // A repeated field keeps one lifetime, but its newest layer is the one seen and felt.
  static double fieldRadius(ArcaneWorld w,Field f) {
    double base=switch(f.kind) {
      case 2 -> w.d("s2.radius");
      case 5 -> w.d("s5.gateRadius");
      case 6 -> w.d("s6.radius");
      default -> 1;
    };
    return base*(1+min(3,f.layers-1)*(f.kind==5?.20:.10));
  }

  // The latest ingredient bends the incoming axis. Reflection/order matters at depth 3 and 4.
  private void inherit(int k, Vec3 forward, Vec3 site, int n) {
    Vec3 axis=flat(forward);
    if (tangent==null) tangent=axis;
    Vec3 incoming=tangent;
    Vec3 travel=anchor==null ? axis : unit(site.subtract(anchor).multiply(1,0,1),axis);
    tangent=switch(k) {
      case 1 -> turn(incoming, PI/2);
      case 2 -> turn(incoming, -PI*.31);
      case 3 -> turn(incoming, PI/3);
      case 4 -> unit(landing[n].subtract(takeoff[n]).multiply(1,0,1).normalize()
          .add(incoming.scale(.45)),axis);
      case 5 -> unit(travel.scale(2*travel.dot(incoming)).subtract(incoming),axis);
      default -> turn(incoming,-PI*.5);
    };
    // Shear extends a reach, compression shortens it, an echo takes its length from the dash.
    double factor = switch(k) {
      case 1 -> 1.22;
      case 2 -> .76;
      case 3 -> 1.08;
      case 4 -> .78 + .055*min(9,takeoff[n].distanceTo(landing[n]));
      case 5 -> 1.17;
      default -> .92;
    };
    reach=.48*reach+.52*factor;
    anchor=site;
  }

  static Vec3 flat(Vec3 a) { return unit(a.multiply(1,0,1),new Vec3(0,0,1)); }

  /** One per actual stage, even when a volley gives rise to many descendants. */
  void link(Event e,Vec3 at,Vec3 axis) {
    int n=e.step;
    int a=skill(n-1), b=skill(n);
    if (n==0) { inherit(b,axis,at,n); return; }
    Vec3 p=e.p;
    Field gate=b==5 ? source[n] : a==5 ? source[n-1] : null;
    if (gate!=null) gate.infusion=b==5?a:-b;
    Vec3 center = b==4 ? p : at;
    if (b==5) center=gate.exit;
    if (a==4 && b!=4 && b!=5) center=deployFromEcho(n,at);
    if (a==5 && b!=5 && b!=4) center=gate.exit;
    Field clock=b==6 ? source[n] : a==6 ? source[n-1] : null;
    if (clock==null && e.trigger==Trigger.STASIS)
      for(int j=n-2;j>=0;j--)
        if(skill(j)==6 && source[j]!=null && source[j].holds(e.p)) {
          clock=source[j];
          break;
        }
    Strike strike=new Strike(n,center,clock);
    double r=world.d("link.radius")*reach*.74;
    Vec3 t=tangent;
    // Keep a real branch of the preceding figure. A portal carries its other mouth and a
    // dash carries its wake. A cut, a whirl, a crown and a clock carry different axes.
    if (a==4) {
      strike.path(takeoff[n-1],landing[n-1],.36);
      strike.bridge(landing[n-1],center,.34);
    }
    if (b==4) {
      strike.path(takeoff[n],landing[n],.42);
      strike.bridge(p,landing[n],.36);
    }
    if (gate!=null) {
      // Separate mouths. There is deliberately no beam through the intervening terrain.
      strike.figure(gate.p,turn(t,PI),r*.76,b==5?a:b,true);
      strike.figure(gate.exit,t,r,b==5?a:b,false);
    } else {
      if (a!=4 && b!=4) strike.bridge(p,at,.49);
      if (a==3 && b!=3) {
        for(int i=0;i<3;i++) {
          Vec3 ray=turn(t,i*2*PI/3);
          Vec3 tip=center.add(ray.scale(r*1.16));
          strike.path(center,tip,.34);
        }
      } else if(a==1) {
        strike.diameter(center,t,r*1.42,.43);
      } else if(a==2) {
        strike.spiral(center,t,r*.97,-1);
      } else if(a==6) {
        strike.diameter(center,t,r*.88,.44);
      }
      strike.figure(b==4?at:center,turn(t,a==b?PI/2:PI*.28),r,b,false);
    }
    if (n>1 && anchor!=null && gate==null && b!=4 && a!=4)
      strike.bridge(center,anchor,.38);
    // From here on, the next child inherits the deformed basis, not the caster's current yaw.
    inherit(b,axis,b==4?at:center,n);
    if (strike.segments.isEmpty() || world.r.v("link.damage",n)<=0) return;
    if (clock!=null && clock.active() && !clock.released && world.now<clock.releaseAt()) {
      pending.add(strike);
      strike.show(HELD);
    } else strike.resolve();
  }

  boolean heldBy(Field f) {
    for (Strike s:pending) if(s.clock==f) return true;
    return false;
  }
  boolean waiting() {return !pending.isEmpty();}
  void clear() {pending.clear();}
  void tick() {
    pending.removeIf(s -> {
      Field f=s.clock;
      if (cast.dead || !world.space.loaded(f.p) || !f.active()) return true;
      if (!f.released && world.now<f.releaseAt()) return false;
      s.resolve();
      return true;
    });
  }

  record Segment(Vec3 start,Vec3 end,double width) {
    Vec3 nearest(Vec3 p) {
      Vec3 delta=end.subtract(start);
      double t=p.subtract(start).dot(delta)/max(1e-8,delta.lengthSqr());
      return start.add(delta.scale(clamp(t,0,1)));
    }
  }

  private final class Strike {
    final int n;
    final Vec3 origin;
    final Field clock;
    final List<Segment> segments=new ArrayList<>(10);
    Strike(int stage,Vec3 at,Field clock) { n=stage; origin=at; this.clock=clock; }
    void bridge(Vec3 a,Vec3 b,double width) {
      if (a.distanceToSqr(b)>.25) path(a,b,width);
    }
    void diameter(Vec3 p,Vec3 v,double len,double width) {
      path(p,p.add(v.scale(len)),width);
      path(p,p.subtract(v.scale(len)),width);
    }
    // Two curved arms formed from three swept segments. Each successive point is visible
    // from the core. A solid wall can truncate the arc but never become its new origin.
    void spiral(Vec3 p,Vec3 axis,double r,int sign) {
      for (int arm=-1;arm<=1;arm+=2) {
        Vec3 q=p;
        for(int i=1;i<=3;i++){
          Vec3 to=p.add(turn(axis,sign*i*.64).scale(r*arm*i/3.));
          if (!clear(p,to)) break;
          if (!path(q,to,.42)) break;
          q=to;
        }
      }
    }

    void figure(Vec3 p,Vec3 v,double r,int type,boolean reflected) {
      switch(type) {
        case 1 -> diameter(p,v,r*1.66,.39);
        case 2 -> spiral(p,v,r*1.18,reflected?-1:1);
        case 3 -> {
          for(int i=-1;i<=1;i++) path(p,p.add(turn(v,i*.88).scale(r*1.45)),.37);
        }
        case 4 -> {
          for(int i=-1;i<=1;i+=2) path(p,p.add(turn(v,i*.73).scale(r*1.23)),.45);
        }
        case 5 -> {
          // Repeating a gate folds a second pair of edges across its thresholds.
          diameter(p,v,r*1.26,.53);
          diameter(p,turn(v,PI*.50),r*.78,.38);
        }
        case 6 -> {
          // The long and short hands point at the inherited hour when the spell breaks.
          path(p,p.add(v.scale(r*1.48)),.54);
          path(p,p.add(turn(v,PI*.68).scale(r*.88)),.57);
          path(p,p.subtract(v.scale(r*.65)),.47);
        }
      }
    }

    boolean clear(Vec3 a,Vec3 b) {
      return world.space.loaded(a) && world.space.loaded(b)
          && world.space.wall(a,b)>a.distanceTo(b);
    }
    boolean path(Vec3 a,Vec3 b,double width) {
      if(!world.space.loaded(a))return false;
      Vec3 d=b.subtract(a);
      double len=d.length(),limit=min(62,world.space.wall(a,b)-.04);
      if (limit<0) return false;
      Vec3 end=len>limit?a.add(d.scale(limit/len)):b;
      if(!world.space.loaded(end)) return false;
      segments.add(new Segment(a,end,world.d("link.radius")*width*.71));
      return len<=limit;
    }
    void show(int kind) {
      for(Segment s:segments)
        world.space.effect(new Flash(kind,s.start,s.end.subtract(s.start),cast,n,
            (int)clamp(round(s.width*8),1,63)));
    }

    void resolve() {
      if (cast.dead || !world.space.loaded(origin)) return;
      if(clock!=null) { // A wall or chunk boundary may have appeared while time stood still.
        List<Segment> old=List.copyOf(segments);
        segments.clear();
        for(Segment s:old) path(s.start,s.end,s.width/(world.d("link.radius")*.71));
      }
      if (segments.isEmpty()) return;
      show(LIVE);
      // One ledger for all branches, both mouths and every sub-segment of a curve.
      // Split the broad phase for remote gates rather than fetching everything between them.
      Set<UUID> seen=new HashSet<>();
      int a=skill(n-1), b=skill(n);
      try { for(Segment s:segments) {
        for(Body body:world.space.enemies(new AABB(s.start,s.end).inflate(s.width))) {
          if(seen.contains(body.id()))continue;
          Vec3 heart=body.center(), near=s.nearest(heart);
          if(body.box().distanceToSqr(near)>s.width*s.width || !clear(near,heart))continue;
          seen.add(body.id());
          world.cuts.merge(world.hit(cast,body,n),world.r.v("link.damage",n),Double::sum);
          if(world.frozen.containsKey(body.id())||body.resistance()>=world.d("s2.immovableResist"))continue;
          // A gravity cut draws victims along the severed path. A gate reverses the
          // normal at the threshold, while a recast pulls tangentially into a tighter orbit.
          if(a==2 || b==2 || a==5 || b==5) {
            Vec3 towards=near.subtract(heart).multiply(1,0,1);
            if(a==2 && b==2) towards=turn(towards,-.9);
            else if(a==5 && b==2) towards=turn(towards,.85);
            else if(b==5) towards=turn(towards,-.5);
            double strength=min(towards.length(),world.d("s2.pullSpeed")*(a==2||b==2?2.6:1.6));
            Vec3 dv=towards.normalize().scale(strength*pow(1-body.resistance(),world.d("s2.resistPower")));
            if(dv.lengthSqr()>.0001 && clear(heart,heart.add(dv))) world.space.pull(body,dv);
          }
        }
      }
      } finally { if (witness != null) witness.passage(cast,n,seen.size()); }
    }
  }
}

