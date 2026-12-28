package genesis;

import static genesis.Astral.*;
import static genesis.Astral.TAU;
import static java.lang.Math.*;
import net.minecraft.world.phys.Vec3;
import yj.aetherfall.MageNet.Glyph;

/** World-space inlay along the exact, wall-clipped paths sent by the simulation.
 * 29 is the impact, 30 is the glass cast of a path before time is released. */
final class FusionEdges {
  private FusionEdges() {}

  static void draw(Glyph g, int[] chain, double age) {
    if (chain.length<2 || mesh.remaining()<3900) return;
    boolean ice=g.kind()==30;
    int parent=chain[chain.length-2], child=chain[chain.length-1];
    Vec3 from=g.p(), delta=g.dir();
    double length=delta.length(), u=age/(ice?16:12.5);
    if (u>=1 || length<.08) return;
    Vec3 along=delta.scale(1/length), side=unit(along.cross(UP),X);
    Vec3 nearest=from.add(along.scale(clamp(eye.subtract(from).dot(along),0,length)));
    double distance=eye.distanceTo(nearest);
    if(distance>65)return;
    // The section that would cross the local near plane leaves the reticle clear.
    double d0=from.distanceTo(eye),d1=from.add(delta).distanceTo(eye);
    if(distance<1.2) {
      double gap=sqrt(1.44-distance*distance),on=along.dot(nearest.subtract(from));
      if(d0<d1) {double trim=min(length,on+gap);from=from.add(along.scale(trim));length-=trim;}
      else length=max(0,on-gap);
    }
    if(length<.12)return;
    boolean cheap=distance>32 || complexity>140;
    boolean gravity=parent==2 || child==2;
    int a=Lineage.HUE[parent], b=Lineage.HUE[child], metal=Lineage.RIM[child];
    boolean one=Figure.one(g.whole());
    if(one){ // the colours of the one body
      Figure.Tone q=Figure.tone(g.whole());
      a=q.hue[3];b=q.hue[12];metal=q.rim[12];
    }
    int enamel=ice?0x40769a:mix(a,b,.57),rim=ice?0xc4f9ff:metal;
    double f=ease(min(1,u*(ice?5:7))), pulse=ice?.32:.72;
    double strength=pulse*(1-ease((u-(ice?.66:.20))/(ice?.34:.8)))*(.8+.08*g.stage());
    strength*=ease((distance-.95)/2.55)*(cheap?.65:1);
    double half=min(g.flags()/8.,3), radius=half*(ice?.68:.91);
    double extent=length*(ice?.4+.6*f:.50+.50*f);
    Vec3 tip=from.add(along.scale(extent)), offset=side.scale(.045+.024*g.stage());
    if(strength<.006)return;
    // An ivory bevel over a translucent, tapered core; no extra particle entities.
    Vec3 mid=from.lerp(tip,.58);
    Vec3 top=mid.add(UP.scale(ice?.12:.18*(1-u)));
    tri(from,tip,top.add(offset),enamel,.54*strength,1.4);
    tri(from,top.subtract(offset),tip,one?Figure.tone(g.whole()).body[6]:Lineage.BODY[parent],.62*strength,1.25);
    taper(from,tip,.011,.033,rim,strength,2.05);
    if(cheap)return;
    double drift=ice?min(.42,u):u, apex=(gravity?1-ease(drift):ease(drift*1.6));
    Vec3 shuttle=from.lerp(tip,.06+apex*.87);
    kite(shuttle,along.scale(min(.28,length*.19)),side.scale(.088),a,rim,strength*.88);
    for(int sign:new int[]{-1,1}) {
      // A travelling wave opens out to the collision width, then folds into the edge.
      for(int i=0;i<=8;i++) {
        double t=i*.125, envelope=sin(t*PI);
        double w=radius*envelope*(.11+.46*f)*(.6+.4*cos(TAU*(t-apex)));
        if(child==1)w*=1.6;
        Vec3 q=from.lerp(tip,t).add(side.scale(sign*w));
        double twist=gravity?sign*.35*sin(t*PI+drift*TAU):.08;
        q=q.add(0,envelope*twist,0);
        link(q,.004+.014*envelope,strength*(.28+.47*envelope));
      }
      weave(sign>0?enamel:rim,1.5,enamel,.095,.27);
    }
    if(ice || child==6 || parent==6) {
      for(int j=1;j<5;j++) {
        Vec3 q=from.lerp(tip,j*.20);
        double h=.05+.085*(j%2);
        ray(q.add(side.scale(h)),q.subtract(side.scale(h)),.015,j%2==0?GOLD:rim,strength);
      }
    } else if (one) {
      return;
    } else if (length>2 && (child==3||parent==3)) {
      Lineage.mark(3,tip,along,side,.32,strength);
    } else if (length>2 && child==5) {
      ring(tip,side,UP,.21,.016,rim,strength*.7);
    }
  }
}
