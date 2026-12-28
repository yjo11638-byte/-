package genesis;

import static genesis.Astral.*;
import static java.lang.Math.*;
import net.minecraft.world.phys.Vec3;
import yj.aetherfall.MageNet.Glyph;

/**
 * Overload is a per-object finish. All chant geometry, pacing and lens displacements stay intact.
 * The seals, the soul that is passed on and the rest of the guardian are relics that were modelled in Blender.
 */
final class Mantle {
  private static final double TAU = Math.PI * 2;
  static final int INK = 0x100e16, BRASS = 0x975021, SUN = 0xffb53d, EDGE = 0xffefbf;

  private static final int[] METAL = new int[256];
  static {
    for (int v=0; v<METAL.length; v++)
      METAL[v] = v < 80 ? mix(INK,0x482319,v/80.)
          : v < 163 ? mix(0x482319,SUN,(v-80)/83.)
          : mix(SUN,EDGE,(v-163)/92.);
  }

  static int gild(int rgb) {
    int v = ((rgb>>16&255)*77 + (rgb>>8&255)*141 + (rgb&255)*38) >> 8;
    return mix(METAL[v],rgb,.075);
  }

  static void draw(Trace s, Vec3 p, double elapsed, double off) {
    Glyph g = s.g;
    double a = 1-ease(off/4.);
    switch (g.kind()) {
      case 32 -> seal(g,p,elapsed,a);
      case 33 -> burst(g,p,elapsed);
      case 34 -> hand(p,g.dir(),elapsed-1.6*g.flags());
      default -> rest(s,p,elapsed,a);
    }
  }

  /** What the guardian left on the mage: a broken halo behind the head and blades at the shoulders. */
  private static void rest(Trace s, Vec3 p, double elapsed, double a) {
    double d=eye.distanceTo(p);
    if (d<1.8) return;
    Vec3 way=unit(s.prevDir.lerp(s.g.dir(),clamp1(elapsed)).multiply(1,0,1),Z), z=way.dot(eye.subtract(p))<0 ? way.scale(-1) : way, x=UP.cross(z);
    double age=(now-s.born)*2e-8, end=clamp1((14-s.g.left()+elapsed)/14);
    Relics.back(Relics.put("mantle",p.add(0,.03*sin(t*1.3),0),x,UP,z,.80*(1+.012*sin(t*1.8)),SUN,a*ease((d-1.8)/1.2),d>16)
        .open(ease(age/11)).white(1-ease(age/9)).apart(end*end));
  }

  // ---- What is passed on: a shard with the rest of the blow in it leaves the fallen enemy for the next one.
  private static void hand(Vec3 p, Vec3 way, double t) {
    if (t<0 || t>=14) return;
    double far=way.length(), f=ease((t-1.5)/6), size=.60+.018*far;
    Vec3 mid=p.add(way.scale(.5)).add(0,.10*far+.35,0), end=p.add(way);
    if (t<4) { Vec3[] v=toward(p); Relics.put("shards",p,v[0],v[1],v[2],.9,SUN,1,true).apart(.85*(1-ease(t/3.2))).open(ease(t/1.5)).white(.35).lenient(.8,1); }
    if (t>.8 && t<8) {
      for (int i=0;i<=14;i++) link(path(p,mid,end,f-.42*(1-i/14.)),.075*i/14.,.55*i/14.);
      weave(SUN,1.2,SUN,.10,.30);
      for (int i=5;i>=0;i--) {
        double u=f-i*.060;
        if (u<0) continue;
        Vec3 q=path(p,mid,end,u), x=unit(path(p,mid,end,u+.02).subtract(path(p,mid,end,u-.02)),Z), z=unit(eye.subtract(q).subtract(x.scale(eye.subtract(q).dot(x))),UP), y=z.cross(x);
        double roll=t*.9-i*.5;
        Relics.put("soul",q,x,y.scale(cos(roll)).add(z.scale(sin(roll))),z.scale(cos(roll)).subtract(y.scale(sin(roll))),size*(1-.13*i)*ease((t-.8)/1.2),SUN,1-i*.15,i>0).white(i*.10).lenient(.85,1);
      }
    }
    double v=t-7;
    if (v>0) {
      Vec3[] w=toward(end);
      if (v<2.5) star(front(end,.6),.9*(1-v/2.5),EDGE,1-v/2.5);
      Relics.put("shards",front(end,.6),w[0],w[1],w[2],.95,SUN,1,true).open(1).apart(.12+.9*pow(clamp1(v/7),.6)).white(1-v/3).lenient(.6,1);
    }
  }

  private static Vec3 path(Vec3 a, Vec3 b, Vec3 c, double u) {
    u=clamp1(u);
    return a.scale((1-u)*(1-u)).add(b.scale(2*u*(1-u))).add(c.scale(u*u));
  }

  // ---- Seals. Every different spell leaves a medal before the target, two of them hang on one chain. The third one
  // closes it: the medals run together in one point and what comes out of it is made of the three spells.
  static int seals, bursts;

  private static final String[] NAME={"","rift","hole","arms","wings","gate","dial","dawn"};
  /** Size of the relic on a medal. */
  private static final double[] SMALL={0,.50,.55,.42,.44,.50,.62,.38};
  /** In the fused seal: size, depth, turn while it opens, turn while it stands. */
  private static final double[][] SEAT={{},{.90,.10,-2.6,-.085},{.92,.02,1.2,.030},{1.05,-.16,1.4,.028},{1.60,-.24,0,0},{1.06,0,-1.1,-.016},{1,.03,1.0,0},{1.02,-.36,.8,.010}};

  /** The stones are deeper in colour than the light of the spells. */
  private static final int[] STONE={0xffffff,0x63c8ff,0x8f55ff,0xffa62e,0x2b93ff,0xff62c4,0x35e6b8,0xffe3a6};

  private static int hue(int k) { return STONE[k]; }

  private static double reach(Vec3 girth) { return min(2.6,max(.72,.36*girth.y+.28*girth.x+.12)); }

  /** Before the body and not in it. */
  private static Vec3 front(Vec3 p, double wide) {
    Vec3 to=eye.subtract(p);
    double d=max(.01,to.length());
    return p.add(to.scale(min(.45*d,.62*wide+.22)/d));
  }

  /** Right, up and out of something that looks at the eye. */
  private static Vec3[] toward(Vec3 p) {
    Vec3 z=unit(eye.subtract(p),Z), x=unit(UP.cross(z),X);
    return new Vec3[] {x,z.cross(x),z};
  }

  /** The same frame turned about its up and then about what it shows. */
  private static Vec3[] turned(Vec3[] v, double yaw, double roll) {
    Vec3 x=v[0].scale(cos(yaw)).subtract(v[2].scale(sin(yaw))), z=v[0].scale(sin(yaw)).add(v[2].scale(cos(yaw)));
    return new Vec3[] {x.scale(cos(roll)).add(v[1].scale(sin(roll))),v[1].scale(cos(roll)).subtract(x.scale(sin(roll))),z};
  }

  private static void seal(Glyph g, Vec3 p, double elapsed, double a) {
    int mask=g.line(), first=g.flags()&7;
    double d=p.distanceTo(eye);
    if (Integer.bitCount(mask)==0 || first==0 || d>52 || ++seals>24) return;
    double r=reach(g.dir()), age=g.age()+min(elapsed,5), m=(.24+.06*r)*min(2.2,max(1,d/11)), at=PI/2+.05*sin(t*1.7+g.id());
    Vec3 q=front(p,g.dir().x);
    Vec3[] v=toward(q);
    a*=ease((d-1.6)/2.);
    boolean two=Integer.bitCount(mask)==2, light=d>8||seals>4;
    if (two) {
      int other=Integer.numberOfTrailingZeros(mask&~(1<<first-1))+1, n=max(4,(int)round(r*TAU/3/(m*.80)));
      double in=ease(age/3.5), pitch=r*TAU/3/n;
      for (int i=1;i<n;i++) {
        double u=(double)i/n;
        if (u>in*1.05) break;
        Vec3 out=polar(v[0],v[1],at+u*TAU/3,1), x=out.cross(v[2]), y=i%2==0 ? out : v[2];
        Relics.put("link",q.add(out.scale(r)).subtract(v[2].scale(m*.10)),x,y,x.cross(y),pitch/1.18,mix(hue(first),hue(other),u),a,light).white(1-ease(age/6-u*.4)).lenient(.86,1.1);
      }
      medal(other,q.add(polar(v[0],v[1],at+TAU/3,r)),v,m,a,age,0,light,g.id());
    }
    medal(first,q.add(polar(v[0],v[1],at,r)),v,m,a,two?20:age,0,light,g.id()+3);
  }

  private static void medal(int k, Vec3 p, Vec3[] v, double m, double a, double age, double spin, boolean light, int id) {
    double in=clamp1(age/3.2), size=m*(1+1.7*(1-in)*(1-in)), white=1-ease(age/6.);
    Vec3[] w=turned(v,.40*sin(t*1.5+id*.7)+(1-in)*2.6+spin,0);
    Relics.put("coin",p,w[0],w[1],w[2],size,hue(k),a*in,light).white(white).lenient(.86,1.1);
    Relics.put(NAME[k],p.add(w[2].scale(.06*size)),w[0],w[1],w[2],size*SMALL[k],hue(k),a*in,light).white(white).lenient(.86,1.1);
  }

  private static void burst(Glyph g, Vec3 p, double t) {
    double d=p.distanceTo(eye), r=reach(g.dir()), size=.80*r+.75;
    if (t>=23 || d>80) return;
    boolean full=++bursts<=5;
    int mask=g.line(), first=g.flags()&7, last=g.flags()>>3, middle=Integer.numberOfTrailingZeros(mask&~(1<<first-1)&~(1<<last-1))+1;
    int[] own={first,middle,last};
    double near=ease((d-1.4)/2.6), low=g.dir().y*.5;
    Vec3 q=front(p,g.dir().x).add(0,max(0,1.25*size-low)*.5*ease(t/4),0);
    Vec3[] v=toward(q);
    if (t<3.4) {                                    // gathered
      double u=pow(t/3.4,2.2);
      for (int j=0;j<3;j++) medal(own[j],q.add(polar(v[0],v[1],PI/2+j*TAU/3+u*2.2,r*(1-u))),v,(.24+.06*r)*(1-.55*u),near,20,u*7,!full,j);
      Relics.put("shards",q,v[0],v[1],v[2],size,EDGE,near,true).open(ease(t/1.6)).apart(.75*(1-u)).white(.3+.7*u).lenient(.5,1.6*size);
      return;
    }
    double b=t-3.4, x=clamp1(b/3.4)-1, grow=1+2.4*x*x*x+1.4*x*x, white=.75*(1-ease(b/3.8)), apart=pow(clamp1((b-10)/9),1.5);
    Relics.put("shards",q,v[0],v[1],v[2],size*1.25,hue(last),near,true).apart(.10+.88*pow(clamp1(b/11),.55)).white(white).lenient(.5,1.6*size);
    if (!full) return;
    double yaw=-1.05*(1-ease(b/4.5))+.030*b;
    boolean swords=(mask&4)!=0;
    for (int k : own) {
      double[] seat=SEAT[k];
      Vec3[] w=turned(v,yaw,seat[2]*(1-ease(b/5.5))+seat[3]*b+(k==1 ? .95 : k==7 && swords ? PI/8 : 0));
      double s=size*seat[0]*max(.02,grow);
      Vec3 at=q.add(w[2].scale(seat[1]*size));
      if (k==1) for (int e : new int[] {-1,1})    // two blades that run around the others
        Relics.put(NAME[k],at.subtract(w[0].scale(1.062*s*e)).add(w[1].scale(1.635*s*e)),w[0].scale(e),w[1].scale(e),w[2],s,hue(k),near,d>26).open(ease(b/2.2)).white(white).apart(apart).lenient(.5,1.6*size);
      else Relics.put(NAME[k],at,w[0],w[1],w[2],s,hue(k),near,d>26).open(ease(b/2.2)).white(white).apart(apart).lenient(.5,1.6*size);
    }
  }
}
