package lancer;
import static lancer.Client.*;
import static org.lwjgl.opengl.GL33C.*;
import static lancer.Art.ease;
import static lancer.WardView.base;
import static lancer.WardView.cp;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import yj.aetherfall.*;
public final class Astral {
 static final java.util.Map<java.util.UUID,Grip> grips=new java.util.HashMap<>();
 static class Grip {Vector3f hand=new Vector3f(),palm=new Vector3f();long frame=-100;float yaw,scale;}
 static double start=-10,cast=-10;
 static int last[]=new int[8],spell;
 static float charge;
 static boolean was;
 static boolean equipped(Player p){return p!=null&&p.isAlive()&&!p.isSpectator()&&Sidera.is(p.getMainHandItem());}
 static boolean held(){return equipped(mc().player)&&!genesis.Rite.veil()&&!genesis.Rite.blind();}
 static boolean any(){for(var p:mc().level.players())if(equipped(p)&&(p!=mc().player||held())&&!p.isInvisible())return true;return false;}
 static void tick(){
  if(!mc().options.keyUse.isDown())TrioMage.releaseUse();
  if(mc().level==null){grips.clear();charge=0;was=false;return;}
  if(ticks%100==0)grips.values().removeIf(q->frames-q.frame>160);
  boolean on=held()&&TrioMage.battle();
  if(on&&!was)start=now;
  was=on;
  charge+=((on?1:0)-charge)*.32f;
  if(!held()){cast=-10;charge=0;}
  for(int j=1;j<=7;j++){
   int c=TrioMage.cooldown(j);
   if(on&&c>last[j]+1){cast=now;spell=j;}
   last[j]=c;
  }
 }
 static float pulse(){return ease(0,.135,now-cast)*(1-ease(.19,.71,now-cast));}
 static float focus(){return TrioMage.channel()?1:0;}
 static void anchor(net.minecraft.client.model.geom.ModelPart arm,Vector3f dst,int sign,boolean crouch){
  dst.set(sign*.053f,.505f,0).rotateX(arm.xRot).rotateY(arm.yRot).rotateZ(arm.zRot);
  dst.add(arm.x/16,arm.y/16,arm.z/16).mul(1,-1,-1).add(0,crouch?1.376f:1.501f,0);
 }
 public static void animate(HumanoidModel<?> body,AvatarRenderState a){
  if(mc().level==null||broken||!Gl.ready||a.isSpectator||a.isFallFlying||a.isVisuallySwimming||a.deathTime>0)return;
  if(!(mc().level.getEntity(a.id) instanceof Player p)||!equipped(p)||p==mc().player&&!held())return;
  var q=grips.computeIfAbsent(p.getUUID(),id->new Grip());
  int d=p.getMainArm()==HumanoidArm.RIGHT?1:-1;
  var R=d==1?body.rightArm:body.leftArm;var L=d==1?body.leftArm:body.rightArm;
  boolean self=p==mc().player;
  float f=self?charge:0,t=self?pulse():0,c=self?focus():0,b=(float)Math.sin(now*2.64),w=(float)Math.sin(a.walkAnimationPos*.6662f)*Math.min(1,a.walkAnimationSpeed);
  float turn=d*(.12f+.2f*f-.49f*t+.13f*c+.04f*b);
  body.body.yRot=turn;body.body.xRot+=.14f*t;
  R.z=d*5*(float)Math.sin(turn)-1.4f*t;L.z=-d*5*(float)Math.sin(turn)-t;
  R.xRot=-.77f-.42f*f-.51f*t-.35f*c+.045f*b-.21f*w;
  R.yRot=-d*(.29f-.12f*t);R.zRot=d*(.17f+.15f*f);
  if(p.getOffhandItem().isEmpty()){
   L.xRot=-.18f-.95f*f-.53f*t-.41f*c-.05f*b+.3f*w;L.yRot=d*(.12f-.32f*f);L.zRot=-d*(.13f+.22f*f+.14f*c);
  }
  if(!a.isPassenger){float step=d*(1-Math.min(1,a.walkAnimationSpeed))*(.1f+.13f*f);body.leftLeg.xRot-=step;body.rightLeg.xRot+=step;}
  anchor(R,q.hand,-d,a.isCrouching);anchor(L,q.palm,d,a.isCrouching);
  q.yaw=a.bodyRot;q.scale=a.scale;q.frame=frames;
 }
 static void draw(String name,Matrix4f mat,float energy,float alpha){
  if(alpha<.008)return;
  Show.flow(name.equals("zodiac")?19:18,alpha,energy).f("near",0).m("model",mat);Gl.mesh(name,1);
 }
 static void lights(){
  if(!held()||mc().player.isInvisible())return;
  var p=mc().player;
  float y=(float)Math.toRadians(p.getYRot()),d=p.getMainArm()==HumanoidArm.RIGHT?1:-1;
  var src=p.getPosition(partial).add(-.79*d*Math.cos(y)-.8*Math.sin(y),1.97,-.79*d*Math.sin(y)+.8*Math.cos(y));
  Show.lamp(Show.space.at(src),5,.47f,.38f,1,.51f+charge*(.64f+.14f*(float)Math.sin(now*3)+.91f*pulse()));
 }
 static void render(){
  glDisable(GL_CULL_FACE);
  try{
   for(var p:mc().level.players()){
    boolean self=p==mc().player;
    if(!equipped(p)||p.isInvisible()||self&&!held()||p.distanceToSqr(mc().player)>6400)continue;
    boolean first=self&&mc().options.getCameraType().isFirstPerson();
    int d=p.getMainArm()==HumanoidArm.RIGHT?1:-1;
    float f=self?charge:0,t=self?pulse():0,c=self?focus():0,b=(float)Math.sin(now*2.64),r=(float)(now%628.31853);
    var q=grips.get(p.getUUID());boolean linked=!first&&q!=null&&frames-q.frame<=2;
    var root=base(first?mc().gameRenderer.mainCamera().position():p.getPosition(partial),linked?q.yaw:p.getYRot());
    Matrix4f staff;
    if(first){
     root.rotateX((float)Math.toRadians(p.getXRot()));
     staff=cp(root).translate(d*(-.50f+.083f*t),-.49f+.022f*b+.047f*f+.042f*c,.65f+.06f*t).rotateZ(.067f*d).rotateX(.28f+.34f*t).scale(.54f);
    }else{
     if(linked)root.scale(q.scale);
     staff=cp(root).translate(linked?q.hand:new Vector3f(-.5f*d,1,.36f)).rotateZ(d*(.18f-.11f*t+.035f*b)).rotateX(.27f-.22f*f+.91f*t+.045f*b);
    }
    glDepthMask(true);
    draw("sidera",staff,.08f+.31f*f,1);
    var tip=cp(staff).translate(0,1.1f+.02f*b,0);
    draw("polaris",cp(tip).rotateY(1.6f*r+3*t),.21f+.69f*f+t,1);
    glDepthMask(false);
    draw("zodiac",cp(tip).rotateY(.64f*r).rotateZ(r).scale(.164f+.112f*f+.09f*t),.4f,.55f+.42f*f);
    if(f<.01f)continue;
    float opening=1-ease(.12,1.22,now-start);
    if(first&&opening>0)draw("zodiac",cp(tip).rotateZ(-r*1.9f).scale(.3f+.5f*(1-opening)),.35f,.65f*opening);
    if(!first){
     var halo=cp(root).translate(0,1.41f+.05f*b,-.46f);
     draw("zodiac",cp(halo).rotateZ(.32f*r).scale(.91f+.14f*c),.37f,.54f*f);
     draw("zodiac",cp(halo).rotateZ(-.47f*r).scale(.56f),.55f,.63f*f);
     for(int i=0;i<3;i++)draw("polaris",cp(halo).rotateZ(.32f*r+2.0944f*i).translate(.94f,0,0).rotateY(2*r).scale(.57f),.52f,f);
     for(int i=0;i<15;i++){
      float a=r*(.53f+.08f*(i%4))+i*2.4f,v=(r*.36f+i*.274f)%1;
      float rad=.8f+.34f*v+.48f*opening;
      var star=cp(root).rotateY(a).translate(rad,.07f+2.32f*v,0).rotateY(2*r);
      float size=(.046f+.083f*(float)Math.sin(v*3.14159))*(1+.65f*opening);
      draw("polaris",star.scale(size,1.65f*size,size),.49f,f);
     }
     float u=ease(0,1.3,now-start);
     if(u<1)draw("zodiac",cp(root).translate(0,.09f,0).rotateX(1.57f).rotateZ(r).scale(.24f+2.35f*u),.62f,(1-u)*f);
     if(linked&&p.getOffhandItem().isEmpty())draw("zodiac",cp(root).translate(q.palm).translate(0,.06f,.13f).rotateZ(-r*2).scale(.18f+.1f*c+.21f*t),.48f,.84f*f);
    }
    if(t>.02f&&!gentle)draw("zodiac",cp(tip).translate(0,0,.18f).rotateZ(spell*.75f+2*t).scale((first?.41f:.96f)*t),.52f,t*.82f);
   }
  }finally{glDepthMask(false);}
 }
}