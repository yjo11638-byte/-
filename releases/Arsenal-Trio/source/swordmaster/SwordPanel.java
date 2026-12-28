package swordmaster;
final class SwordPanel {
 interface Canvas {
  void box(int x,int y,int w,int h,int color);
  void icon(int id,int x,int y,int size);
  void label(String s,int x,int y,int max,int color,boolean center);
 }
 static final int WHITE=0xffedf7ff, BLUE=0xff78dcff, GOLD=0xffffd38b, MUTED=0xff98b3d3, DIM=0xff637b99, PINK=0xffff978d;
 static final String[] N={"오러 해방","섬광보","파천삼절","창룡칠섬","무극검역","천섬","반격"};
 static final String[] D={"네 자루의 검이 주변 적을 자동 공격","전방으로 돌진하며 경로를 벤다","교차베기 후 수평 참격으로 마무리","일곱 검기가 부채꼴로 펼쳐진다","검기가 퍼졌다 돌아오며 두 번 벤다","지면에서 시전하는 최후의 가로베기","적의 공격에 맞춰 검을 세운다"};
 static final String[] tag={"16블록","돌진","78블록","70블록","반경 28블록","궁극기","방어"};
 static void draw(Canvas c,int[] m,long gone,String[] keys,boolean open,float mana,double time,String title){
  int rank=m[0],lv=m[1],w=open?416:176,h=open?228:69;
  int[] need={1,5,5,5,5,10},cost={rank==1?0:10,m[12],14,24,32,m[13]};
  int[] duration={rank==1?50:m[16],m[14],60,120,180,m[15]};
  int[] timers={rank==1?m[17]:m[6],m[7],m[9],m[10],m[11],m[8]};
  boolean active=rank>=2 && timers[0]>gone;
  int accent=active?0xff63f4ff:BLUE;
  c.box(0,0,w,h,open?0xf9091326:0xd3081123);
  c.box(0,0,w,1,0xff3c628c);c.box(0,h-1,w,1,0xff33567a);
  for(int x:new int[]{0,w-13}){c.box(x,0,13,1,GOLD);c.box(x,h-1,13,1,GOLD);}
  c.label(title+"  Lv."+lv,8,6,open?126:94,WHITE,false);
  String mp=m[4]+" / "+m[5]+" MP";
  c.label(mp,open?348:135,6,open?105:73,accent,true);
  int len=w-16;
  c.box(8,18,len,4,0xff172e4f);
  int fill=(int)(len*Math.clamp(mana/Math.max(1,m[5]),0,1));
  c.box(8,18,fill,4,0xff1360c8);c.box(8,18,fill,2,active?accent:0xff45aeff);
  for(int i=1;i<10;i++)c.box(8+len*i/10,18,1,4,0x83041328);
  c.box(8,24,len,1,0xff27415c);c.box(8,24,(int)(len*Math.clamp(m[2]/(float)Math.max(m[3],1),0,1)),1,GOLD);
  if(open){
   c.label("검술 일람",208,6,90,GOLD,true);
   c.label("검술 경험치  "+m[2]+" / "+m[3],10,211,170,MUTED,false);
   c.label(keys[6]+" 다시 누르면 닫기",331,211,145,MUTED,true);
  }
  
  for(int i=0;i<6;i++){
   int id=i==0&&rank==1?6:i;
   boolean locked=lv<need[i],on=i==0&&active;
   int left=(int)Math.max(0,timers[i]-gone);
   boolean low=m[4]<cost[i] && !on;
   int color=locked?DIM:on?accent:left>0?MUTED:low?PINK:i==5?GOLD:i==4?0xffb9a4ff:BLUE;
   int x=open?8+i%2*202:8+i*27,y=open?31+i/2*59:30;
   int size=open?36:23,ix=x+(open?7:0),iy=y+(open?9:0);
   if(open){
    c.box(x,y,198,54,on?0xff123d60:i==5?0xff252338:0xff10223b);
    c.box(x,y,2,54,color);
    c.label(N[id],x+50,y+7,82,WHITE,false);
    c.label(D[id],x+50,y+22,142,MUTED,false);
    String info=(id==0?"유지 4 MP/초":id==6?"방어":cost[i]+" MP")+"  ·  "+tag[id];
    c.label(info,x+50,y+38,92,color,false);
    c.label(keys[i],x+163,y+7,63,color,true);
   }
   c.box(ix-1,iy-1,size+2,size+2,color);
   c.icon(id,ix,iy,size);
   if(locked||low||left>0&&!on)c.box(ix,iy,size,size,locked?0xcd071224:0x96061225);
   String sec=((left+19)/20)+"초";
   String status=locked?"Lv."+need[i]:on?sec:left>0?sec:low?"MP 부족":"준비";
   if(open)c.label(status,x+168,y+38,46,color,true);
   else{
    if(locked||left>0||low){
     if(on)c.box(ix,iy+12,size,11,0xca042246);
     c.label(locked?status:left>0?sec:"MP",ix+11,iy+(on?13:8),22,low&&left==0&&!locked?PINK:WHITE,true);
    }
    c.label(keys[i],ix+11,56,25,color,true);
   }
   if(left>0&&!locked){
    float fraction=Math.clamp(left/(float)Math.max(1,duration[i]),0,1);
    c.box(ix,iy+size-2,size,2,0xff13233e);
    c.box(ix,iy+size-2,Math.round(size*(on?fraction:1-fraction)),2,on?accent:GOLD);
   }
   if(on){
    int pos=(int)((time*20)%size);
    c.box(ix+pos,iy-1,Math.min(4,size-pos),2,WHITE);
   }
  }
  if(!open){
   c.box(0,h,active?123:71,14,0xd3081123);
   c.label(keys[6]+"  검술 일람",6,h+3,62,MUTED,false);
   if(active)c.label("이기어검",77,h+3,43,accent,false);
  }
 }
}