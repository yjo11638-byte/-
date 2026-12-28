package genesis;

import static genesis.Astral.*;
import static java.lang.Math.*;
import net.minecraft.world.phys.Vec3;

/** Engraved, swept surfaces for the six ordinary spells. Everything is built in
 * world space and uses Astral's shared depth, exposure and gravity pass. */
final class Regalia {
  private Regalia() {}
  static final int ONYX=0x080b1c, BLUE=0x1e4481, BRASS=0x935b29, PALE=0xffdc94;
  static Vec3 bez(Vec3 a,Vec3 b,Vec3 c,double u) {
    return a.lerp(b,u).lerp(b.lerp(c,u),u);
  }

  // Two curved faces with a polished ridge and a thinner trailing edge.
  static void vane(Vec3 base,Vec3 control,Vec3 tip,Vec3 lift,double width,
                   double a,int shadow,int enamel,int edge,int n,double time) {
    if(a<=.012||mesh.remaining()<n*210)return;
    Vec3 prev=base,left=base,right=base;
    double previous=0;
    for(int j=1;j<=n;j++){
      double u=(double)j/n;
      double thick=width*pow(max(0.,sin(PI*pow(u,.81))),.81);
      Vec3 spine=bez(base,control,tip,u);
      Vec3 tangent=unit(control.subtract(base).lerp(tip.subtract(control),u),UP);
      Vec3 across=unit(lift.subtract(tangent.scale(lift.dot(tangent))),right(spine));
      Vec3 face=unit(across.cross(tangent),UP);
      if(face.dot(eye.subtract(spine))<0)face=face.scale(-1);
      Vec3 l=spine.add(across.scale(thick)), r=spine.subtract(across.scale(thick*.62));
      Vec3 mid=spine.add(face.scale(thick*.43));
      double sheen=pow(max(0,cos(5.3*u-time)),7.);
      int lit=mix(enamel,edge,.11+.55*sheen);
      facet(prev,left,l,enamel,shadow,shadow,a,.86);
      facet(prev,l,mid,enamel,shadow,lit,a,.94);
      facet(prev,mid,r,shadow,shadow,enamel,a,.83);
      facet(prev,r,right,shadow,enamel,shadow,a,.93);
      taper(left,l,previous*.061,thick*.061,edge,a*.95,1.62);
      taper(prev,mid,previous*.039,thick*.039,PALE,a*.89,1.42);
      if(n>5)taper(right,r,previous*.032,thick*.032,edge,a*.74,1.2);
      prev=mid;left=l;right=r;previous=thick;
    }
  }

  static void shear(Vec3 p,Vec3 d,Vec3 x,Vec3 y,double span,double a,double age) {
    if(distanceLOD(p)||a<.01)return;
    // Peel off splinters from the seam, with a single light running along its spine.
    double phase=ease(age/5.);
    for(int j=0;j<15;j++){
      double s=hash(51+j*3)*1.86-.93, m=1.-s*s;
      int side=(j&1)==0?1:-1;
      double drift=(age*.095+hash(75+j))%1.;
      double h=(.052+.111*hash(11+j))*span*m;
      Vec3 root=p.add(x.scale(s*span)).add(y.scale((.23*m-.08)*span)).subtract(d.scale(.807*s*s*span));
      Vec3 end=root.add(y.scale(span*(side*(.054+.35*drift)*m-.06*m)))
          .subtract(d.scale((.12+.8*drift)*span*m)).add(x.scale(span*.094*drift));
      Vec3 axis=x.scale(.66).add(y.scale(side*drift*.73)).subtract(d.scale(.47));
      double b=a*sin(PI*drift)*.89;
      gem(end,axis.scale(h),y.scale(h*.29),NIGHT,j%4==0?PALE:SEA,b);
      taper(end,end.add(axis.scale(h*2.45)),.006*span,0.,OPAL,b*.67,1.8);
    }
    for(int k=0;k<2;k++){
      for(int j=0;j<=31;j++){
        double q=j/31., u=2*q-1, m=1-u*u;
        double z=(.2*m-.075)+m*(k==0?.165:-.318)+m*.032*cos(4.*u+phase*2.5);
        link(p.add(x.scale(span*u)).add(y.scale(span*z)).subtract(d.scale(span*(.755*u*u+.25*k))),
           .0058*span*m,a*m*(.37+.22*sin(8*q-phase*PI)));
      }
      weave(k==0?PALE:SEA,1.86,SEA,.033*span,.33);
    }
    double q=phase*1.74-.87;
    star(p.add(x.scale(span*q)).add(y.scale(span*(.15-.23*q*q))).subtract(d.scale(span*.8*q*q)),
      .154*span*sin(PI*phase),OPAL,a);
  }

  static void debris(Vec3 p,Vec3 n,Vec3 x,Vec3 y,double r,double a,double age,double fold) {
    if(distanceLOD(p)||a<.01)return;
    // Bleached edges face the horizon. Each stone winds into the disk once per cycle.
    for(int j=0;j<13;j++){
      double u=(hash(28+j)+age*(.012+.011*hash(83+j)))%1.;
      double h=(.87-.61*pow(u,.63))*fold*r;
      double w=r*(.014+.022*hash(36+j))*sin(PI*u)*fold;
      if(w<.005)continue;
      double angle=j*2.39996+u*2.+pow(u,3)*6.;
      Vec3 radius=polar(x,y,angle,1),tangent=polar(x,y,angle+PI*.5,1);
      Vec3 c=p.add(radius.scale(h)).add(n.scale((hash(20+j)-.5)*h*.69));
      Vec3 v=polar(n,tangent,u*9.+j,w*1.95);
      Vec3 k=polar(n,tangent,u*9.+j+PI*.5,w*.94);
      Vec3 b=c.add(radius.scale(w*.75)),d=c.subtract(radius.scale(w*.63));
      Vec3 s=c.add(v),f=c.subtract(v.scale(.6)),l=c.add(k),g=c.subtract(k);
      facet(b,s,l,ONYX,0x47345b,ONYX,a,.78);
      facet(b,l,f,NIGHT,0x604674,NIGHT,a,.95);
      facet(b,f,g,ONYX,NIGHT,0x644964,a,.89);
      facet(b,g,s,ONYX,0x523a79,NIGHT,a,.93);
      facet(d,l,s,VIOLET,NIGHT,BRASS,a,1.02);
      facet(d,g,f,PALE,0x403462,ONYX,a,1.04);
      taper(l,d,w*.049,w*.11,PALE,a,1.63);
      taper(d,s,w*.097,.001,VIOLET,a,1.6);
    }
  }

  // The guard forks toward the tip. Only leading blades get the second tier.
  static void hilt(Vec3 heel,Vec3 tip,Vec3 x,Vec3 dir,Vec3 n,double l,double alpha,int gen,double age){
    if(blades>62||complexity>135||mesh.remaining()<5500)return;
    Vec3 h=heel.add(n.scale(l*.058));
    double s=ease((age+.74)/3.9);
    for(int sign=-1;sign<=1;sign+=2){
      Vec3 out=x.scale(sign);
      Vec3 b=h.add(out.scale(.083*l));
      Vec3 k=h.add(out.scale(.34*l*s)).subtract(dir.scale(l*.14));
      Vec3 e=h.add(out.scale(.34*l*s)).add(dir.scale(.44*l*s));
      vane(b,k,e,dir,.051*l,alpha,ONYX,BRASS,PALE,5,age*.11);
      if(gen==0&&blades<24){
        vane(b,h.add(out.scale(.33*l)).add(dir.scale(.049*l)),h.add(out.scale(.15*l)).add(dir.scale(.603*l)),
             out,.042*l,alpha,NIGHT,BLUE,LUX,5,age*.14);
      }
      taper(h.add(out.scale(.039*l)),tip.lerp(h,.31).add(out.scale(.026*l)),l*.011,0,ONYX,alpha,1.);
    }
    gem(h,dir.scale(.148*l),x.scale(.087*l),NIGHT,gen==0?GOLD:SEA,alpha);
  }

  static void diadem(Vec3 center,Vec3 x,Vec3 y,double r,double a,double u,int stage){
    if(a<.05||distanceLOD(center)||complexity>130||mesh.remaining()<27000)return;
    // An openwork crescent under the constellation of swords.
    Vec3 normal=unit(eye.subtract(center),Z);
    double z=1.22*u;
    Vec3 dome=center.subtract(normal.scale(.11*r));
    for(int side=-1;side<=1;side+=2){
      for(int j=0;j<7;j++){
        double t=j/6., start=PI*.5+side*(.044+t*1.26);
        double grow=ease(u*2.34-t*1.41);
        Vec3 dir=polar(x,y,start,1), out=polar(x,y,start+side*PI*.5,1);
        Vec3 base=dome.add(dir.scale(r*.91));
        Vec3 mid=base.add(dir.scale(r*.15)).add(out.scale(.136*r*grow));
        Vec3 tip=base.add(dir.scale(r*(.39-.12*t)*grow)).add(out.scale(r*(.13+t*.18)*grow))
            .subtract(normal.scale(.17*r*t));
        vane(base,mid,tip,out,.072*r*grow,a*grow,ONYX,0x895421,PALE,6,z*3.-t*4.);
      }
      arc(dome,x,y,r*.883,PI/2,side*z,.014*r,0x352012,a*.92,36);
      arc(dome,x,y,r*.869,PI/2,side*z,.0035*r,PALE,a,36);
    }
  }

  // Seven flight feathers and five overlapping coverts per side. Bend and
  // camber travel outward after the dash, then the tips fold into the wake.
  static void wings(Vec3 heart,Vec3 f,Vec3 x,double a,double u,boolean echo,double age){
    if(distanceLOD(heart)||a<.026||mesh.remaining()<70000)return;
    double scale=echo?.53:1.;
    double beat=echo?.44+.27*sin(age*.078):ease(u*1.68);
    for(int k=-1;k<=1;k+=2){
      Vec3 out=x.scale(k);
      Vec3 shoulder=heart.add(out.scale(.18)).add(0,.12,0).subtract(f.scale(.15));
      for(int j=6;j>=0;j--){
        double v=j/6., curl=sin(PI*v),delay=ease((u-.118*v)*1.55);
        double open=echo?.9+.1*beat:.37+.72*delay;
        Vec3 root=shoulder.add(out.scale(.23*v)).add(0,-.26*v,0);
        double span=(1.64+.44*curl-.21*v)*scale*open;
        double height=(1.58-2.03*v+.07*sin(2.7*v+age*.09)+beat*.19)*scale;
        Vec3 tip=root.add(out.scale(span)).add(0,height,0)
            .subtract(f.scale(.39+.31*curl+(echo?.43:(1.-beat)*1.3)+v*.68));
        Vec3 control=root.add(out.scale(span*(.52+.23*v))).add(0,height*.17-.28*scale,0)
            .subtract(f.scale(.12+.4*v));
        vane(root,control,tip,UP,scale*(.192-.075*v),a*(1.-.31*v),NIGHT,
            j==0?0x756343:mix(0x266b93,0x14336a,v),j==0?PALE:OPAL,9,age*.25+v*4.);
        // Spines outlast the membrane and trace the actual sweep of the wing.
        for(int i=0;i<=13;i++){
          double q=i/13.;
          Vec3 knot=bez(root,control,tip,q);
          link(knot.add(0,.054*scale*sin(PI*q),0),scale*.013*(1.-q*.72),a*(1.-.3*v));
        }
        weave(j%4==0?GOLD:SEA,1.66,SEA,scale*.065,.27);
        if(j<5){
          Vec3 pin=tip.add(out.scale(.12+.23*beat)).add(0,(.17-.23*v)*scale,0);
          gem(pin,unit(tip.subtract(control),UP).scale(.13*scale),UP.scale(.038*scale),BLUE,j%2==0?LUX:SEA,a*.85);
        }
      }
      for(int j=0;j<5;j++){
        double v=j*.25;
        Vec3 base=shoulder.add(0,-.23*v,0);
        Vec3 tip=base.add(out.scale((.79+.32*sin(PI*v))*scale)).add(0,(.81-.98*v)*scale,0)
            .subtract(f.scale(.33*v));
        Vec3 mid=base.lerp(tip,.58).add(0,-.21*scale,0);
        vane(base,mid,tip,UP,.109*scale,a,ONYX,BLUE,j%2==0?PALE:SEA,6,age*.16+v);
      }
      double angle=.58+.83*beat;
      Vec3 pivot=heart.subtract(f.scale(.285));
      arc(pivot,out,UP,scale*.833,.43,angle,.008*scale,GOLD,.7*a,26);
      arc(pivot,out,UP,scale*.91,1.1,angle*.33,.005*scale,OPAL,.6*a,16);
    }
  }

  // Fixed keystone and paired jambs provide a stable horizon around the
  // counter-rotating portal. The brass ribs sit on both sides of its plane.
  static void lintel(Vec3 p,Vec3 f,Vec3 x,double r,double a,double open,int tint,double age){
    if(distanceLOD(p)||a<.02||mesh.remaining()<58000)return;
    for(int side=-1;side<=1;side+=2){
      Vec3 out=x.scale(side*r);
      Vec3 top=UP.scale(r);
      for(int j=0;j<4;j++){
        double s=j/3.;
        Vec3 base=p.add(out.scale(.84+.18*s)).subtract(top.scale(.69+.22*s));
        Vec3 bend=p.add(out.scale(1.62+.43*s)).add(top.scale(.36+.26*s)).add(f.scale(.128*r));
        Vec3 peak=p.add(out.scale(.05+.47*s)).add(top.scale((1.65-.43*s)*open));
        vane(base,bend,peak,p.subtract(bend),(.101-.013*s)*r,a*.97,ONYX,j%2==0?0x443264:BRASS,
            j==0?PALE:tint,14,age*.056+s*3.1);
        Vec3 root=base.add(out.scale(.03));
        Vec3 toe=p.add(out.scale(.26+.19*s)).subtract(top.scale(1.33-.12*s));
        vane(root,base.subtract(top.scale(.41)),toe,UP,r*.069,a*.91,ONYX,BRASS,tint,7,age*.09+s);
      }
      Vec3 stone=p.add(out.scale(1.36)).add(0,.09*r,0);
      gem(stone,top.scale(.29),out.scale(.107),ONYX,GOLD,a);
      gem(stone,top.scale(.18),out.scale(.065),NIGHT,tint,a);
      for(int j=0;j<=48;j++){
        double u=j/48.;
        double h=(1.25+.118*cos(u*PI*3.))*r;
        Vec3 t=p.add(polar(x.scale(side),UP,-.93+u*2.37,h)).add(f.scale(r*.193*sin(PI*u*3.)));
        link(t,r*.006,a*open);
      }
      weave(tint,1.43,tint,.022*r,.28);
    }
    Vec3 head=p.add(0,1.43*r*open,0);
    gem(head,UP.scale(.38*r),x.scale(.091*r),ONYX,GOLD,a);
    gem(head,UP.scale(.25*r),x.scale(.066*r),BLUE,tint,a);
    star(head,r*.179,tint,a*.85);
  }

  static void escapement(Vec3 p,Vec3 x,Vec3 y,double r,double a,double stop){
    if(distanceLOD(p)||a<.02||mesh.remaining()<46000)return;
    Vec3 n=unit(p.subtract(eye),Z);
    for(int j=0;j<12;j++){
      double theta=Astral.TAU*j/12.-.88*stop;
      Vec3 radial=polar(x,y,theta,r), tangent=polar(x,y,theta+PI*.5,r);
      Vec3 root=p.add(radial.scale(.977));
      for(int side=-1;side<=1;side+=2){
        Vec3 edge=root.add(tangent.scale(.239*side)).subtract(radial.scale(.013));
        Vec3 key=root.add(radial.scale(j%3==0?.214:.108)).add(n.scale(.052*r));
        Vec3 control=root.add(tangent.scale(.072*side)).add(radial.scale(.012));
        vane(edge,control,key,radial,.026*r,a*.87,ONYX,BRASS,j%3==0?PALE:SEA,6,stop*3.+theta);
      }
    }
  }
}
