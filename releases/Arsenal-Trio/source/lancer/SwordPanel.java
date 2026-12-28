package lancer;
final class SwordPanel {
 interface Canvas {
  void box(int x,int y,int w,int h,int color);
  void icon(int id,int x,int y,int size);
  void label(String s,int x,int y,int max,int color,boolean center);
 }
 static final int WHITE=0xffedf7ff, BLUE=0xffffaf53, GOLD=0xffffd38b, MUTED=0xff98b3d3, DIM=0xff637b99, PINK=0xffff978d;
 static final String[] N={"뇌룡빙의","축지용보","백화난창","일점파천","승천용격","천룡멸세","반격"};
 static final String[] D={"뇌룡 빙의 · 창끝 낙뢰와 공속 증가","공중 돌파 · 연속 3회까지","2초 동안 12회 찌른 뒤 관통","최대 2초 충전 후 투척 · 자동 귀환","승룡 · 공중 연격 · 낙하 충격파","천룡과 승천해 신창을 내리꽂는다","적의 공격에 맞춰 창을 세운다"};
 static final String[] tag={"낙뢰","45블록","32블록","150블록","35블록","궁극기","방어"};
 static void draw(Canvas c,int[] m,long gone,String[] keys,boolean open,float mana,double time,String title){
  int rank=m[0],lv=m[1],w=open?416:176,h=open?228:69;
  int[] need={1,5,5,5,5,20},cost={rank==1?0:10,m[12],0,0,0,m[13]};
  int[] duration={rank==1?50:m[16],m[14],120,200,320,m[15]};
  int[] timers={rank==1?m[17]:m[6],m[7],m[9],m[10],m[11],m[8]};
  boolean active=rank>=2 && timers[0]>gone;
  int accent=active?0xffffe593:BLUE;
  c.box(0,0,w,h,open?0xf91a1018:0xd31b1019);
  c.box(0,0,w,1,0xff3c628c);c.box(0,h-1,w,1,0xff33567a);
  for(int x:new int[]{0,w-13}){c.box(x,0,13,1,GOLD);c.box(x,h-1,13,1,GOLD);}
  c.label(title+"  Lv."+lv,8,6,open?126:94,WHITE,false);
  String mp=m[4]+" / "+m[5]+" MP";
  c.label(mp,open?348:135,6,open?105:73,accent,true);
  int len=w-16;
  c.box(8,18,len,4,0xff172e4f);
  int fill=(int)(len*Math.clamp(mana/Math.max(1,m[5]),0,1));
  c.box(8,18,fill,4,0xffbc341a);c.box(8,18,fill,2,active?accent:0xffff9c34);
  for(int i=1;i<10;i++)c.box(8+len*i/10,18,1,4,0x83041328);
  c.box(8,24,len,1,0xff27415c);c.box(8,24,(int)(len*Math.clamp(m[2]/(float)Math.max(m[3],1),0,1)),1,GOLD);
  if(open){
   c.label("창술 일람",208,6,90,GOLD,true);
   c.label("창술 경험치  "+m[2]+" / "+m[3],10,211,170,MUTED,false);
   c.label(keys[6]+" 다시 누르면 닫기",331,211,145,MUTED,true);
  }
  
  for(int i=0;i<6;i++){
   int id=i==0&&rank==1?6:i;
   boolean locked=lv<need[i],on=i==0&&active;
   int left=(int)Math.max(0,timers[i]-gone);
   boolean low=m[4]<cost[i] && !on;
   int color=locked?DIM:on?accent:left>0?MUTED:low?PINK:i==5?GOLD:i==4?0xffff6945:BLUE;
   int x=open?8+i%2*202:8+i*27,y=open?31+i/2*59:30;
   int size=open?36:23,ix=x+(open?7:0),iy=y+(open?9:0);
   if(open){
    c.box(x,y,198,54,on?0xff60271f:i==5?0xff252338:0xff2b1820);
    c.box(x,y,2,54,color);
    c.label(N[id],x+50,y+7,82,WHITE,false);
    c.label(D[id],x+50,y+22,142,MUTED,false);
    String info=(id==0?"유지 4 MP/초":id==6?"방어":i>=2&&i<=4?(duration[i]/20)+"초":cost[i]+" MP")+"  ·  "+tag[id];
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
  if(m.length>20){
   int y=open?203:86;
   c.box(0,y-3,w,8,0xe0120d18);
   for(int i=0;i<5;i++){
    int span=(w-16)/5;
    c.box(8+i*span,y,span-2,3,m[18]>i?(m[18]==5?0xfffff4b2:GOLD):0xff56433c);
   }
   if(!open){
    c.box(0,y+5,w,13,0xdb160f19);
    c.label("용맥 "+m[18]+" / 5",6,y+7,65,GOLD,false);
    String state=m[19]>0?"투창 충전 "+Math.min(100,(m[19]+gone)*100/40)+"%":m[18]==5?"용격 준비":"축지 "+(3-m[20])+"회";
    c.label(state,118,y+7,96,WHITE,true);
   }
  }
  if(!open){
   c.box(0,h,active?123:71,14,0xd31b1019);
   c.label(keys[6]+"  창술 일람",6,h+3,62,MUTED,false);
   if(active)c.label("뇌룡",77,h+3,43,accent,false);
  }
 }
}