package yj.aetherfall;

import java.math.BigInteger;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** The server owns the ledger. Button clicks send the same small requests as the chat commands. */
final class StatBook extends Screen {
  static final int W=438,H=252;
  static final int INK=0xf90b111d, GOLD=0xffefc577, LIGHT=0xfffff6df, DIM=0xffa1b0c7, COOL=0xff91d6e9;
  static final int[] STEPS={1,10,100};
  static final Growth.Stat[] STATS=Growth.Stat.values();
  static final String[] EXPLANATIONS={
      "최대 마나와 초당 마나 회복량", "모든 마법의 피해 배율", "일반 마법과 영창의 회복 속도",
      "마지막 융합 단계의 추가 발동 확률", "처치 시 전달하거나 저장할 초과 피해", "서로 다른 세 마법이 만든 폭발 피해"
  };
  final BigInteger[] level=new BigInteger[6];
  final String[] before=new String[6],after=new String[6];
  BigInteger free;
  double stored;
  boolean locked;
  String note="";
  int tick, until,step, confirm;
  StatBook(){super(Component.literal("마법사 전용 능력치"));}
  static void receive(MageNet.Ranks msg) {
    var mc=Minecraft.getInstance();
    if(mc.player==null || mc.level==null)return;
    StatBook ui;
    if(mc.gui.screen() instanceof StatBook current)ui=current;
    else if(msg.open())ui=new StatBook();
    else return;
    String[] values=msg.values().split(" ");
    ui.free=new BigInteger(values[0]);
    for(int i=0;i<6;i++)ui.level[i]=new BigInteger(values[i+1]);
    ui.locked=msg.locked();
    ui.stored=msg.stored();
    if(!msg.note().isEmpty()){ui.note=msg.note();ui.until=ui.tick+55;}
    if(msg.open() || !msg.note().isEmpty())ui.confirm=0;
    ui.refresh();
    if(mc.gui.screen()!=ui)mc.gui.setScreen(ui);
  }
  static String n(BigInteger v) {
    String s=v.toString();
    return s.length()<8?s:s.substring(0,1)+"."+s.substring(1,3)+"e"+(s.length()-1);
  }
  static String fmt(double d) {
    return String.format(Locale.ROOT,d>=100000?"%.2g":"%.2f",d).replaceFirst("\\.00$","").replaceFirst("(\\.\\d)0$","$1");
  }
  static String effect(Growth.Stat stat, BigInteger value) {
    Growth g=new Growth(Spells.rules);
    g.free=value;
    if(value.signum()>0)g.invest(stat,value);
    return switch(stat) {
      case spirit -> "+"+fmt(g.mana)+"  /  +"+fmt(g.regen);
      case power -> "×"+fmt(g.power);
      case haste -> "×"+fmt(g.haste);
      case echo -> n(value)+"%";
      case transfer -> fmt(100*g.ratio)+"%";
      case seal -> "+"+fmt(g.seal);
    };
  }
  void refresh(){
    for(int i=0;i<6;i++){
      before[i]=effect(STATS[i],level[i]);
      after[i]=effect(STATS[i],level[i].add(BigInteger.valueOf(STEPS[step])));
    }
  }
  public boolean isPauseScreen(){return false;}
  public void tick(){
    tick++;
    var mc=Minecraft.getInstance();
    if(mc.player==null || !mc.player.isAlive())onClose();
    else if(tick%20==0)Spells.send("N");
  }
  float scale(){return Math.min(1.55f,Math.min((width-8f)/W,(height-8f)/H));}
  int x(double x){return (int)((x-width/2.)/scale()+W/2.);}
  int y(double y){return (int)((y-height/2.)/scale()+H/2.);}
  static boolean inside(int mx,int my,int x,int y,int w,int h){return mx>=x && my>=y && mx<x+w && my<y+h;}
  boolean can(){return !locked && free.compareTo(BigInteger.valueOf(STEPS[step]))>=0;}
  void send(String command){var p=Minecraft.getInstance().player;if(p!=null)p.connection.sendCommand("mage "+command);}
  public boolean mouseClicked(MouseButtonEvent event, boolean twice){
    if(event.button()!=0)return false;
    int mx=x(event.x()),my=y(event.y());
    if(inside(mx,my,403,9,25,20)){onClose();return true;}
    for(int i=0;i<3;i++) if(inside(mx,my,267+37*i,11,34,17)){
      step=i;refresh();confirm=0;return true;
    }
    for(int i=0;i<6;i++) if(inside(mx,my,166+i/3*212,79+i%3*45,42,21)){
      if(can())send("invest "+STATS[i].name()+" "+STEPS[step]);
      confirm=0;return true;
    }
    if(!locked&&inside(mx,my,345,218,80,22)){
      if(confirm>tick){send("refund");confirm=0;}else confirm=tick+55;
      return true;
    }
    confirm=0;return true;
  }
  void draw(GuiGraphicsExtractor g,String s,int x,int y,int color,int width){
    var pose=g.pose();
    pose.pushMatrix();pose.translate((float)x,(float)y);
    float k=Math.min(1,(float)width/Math.max(1,font.width(s)));
    pose.scale(k,k);g.text(font,s,0,0,color,false);pose.popMatrix();
  }
  void button(GuiGraphicsExtractor g,int mx,int my,int x,int y,int w,int h,String label,boolean selected,boolean enabled){
    boolean over=inside(mx,my,x,y,w,h)&&enabled;
    int line=enabled?(selected||over?GOLD:0xff605540):0xff2b3444;
    g.fill(x,y,x+w,y+h,line);
    g.fill(x+1,y+1,x+w-1,y+h-1,over?0xff594124:selected?0xff352918:0xff111a29);
    draw(g,label,x+Math.max(2,(w-font.width(label))/2),y+(h-8)/2,enabled?LIGHT:0xff677386,w-4);
  }
  public void extractBackground(GuiGraphicsExtractor g,int x,int y,float t){}
  public void extractRenderState(GuiGraphicsExtractor g,int px,int py,float t){
    int mx=x(px),my=y(py);
    g.fillGradient(0,0,width,height,0x6812192e,0xa4050810);
    var pose=g.pose();pose.pushMatrix();
    pose.translate((width-W*scale())/2f,(height-H*scale())/2f);pose.scale(scale(),scale());
    g.fill(0,0,W,H,0xff887144);g.fill(1,1,W-1,H-1,INK);
    g.fill(6,36,W-6,37,0xff504530);
    draw(g,"마법사  /  별빛의 서약",14,15,LIGHT,110);
    draw(g,"잔여 포인트   "+n(free),135,15,GOLD,118);
    for(int i=0;i<3;i++)button(g,mx,my,267+i*37,11,34,17,"+"+STEPS[i],i==step,true);
    button(g,mx,my,403,9,25,20,"×",false,true);
    for(int col=0;col<2;col++) {
      int x=13+col*212;
      draw(g,col==0?"기본 능력치":"특화 능력치",x+2,47,col==0?COOL:GOLD,90);
      g.fill(x,61,x+200,62,col==0?0xff396171:0xff725733);
    }
    for(int i=0;i<6;i++) {
      int x=13+i/3*212,y=67+i%3*45,accent=i<3?COOL:GOLD;
      g.fill(x,y,x+200,y+42,0xff121e2d);
      AstralHud.icon(g,new int[]{2,1,6,4,5,3}[i],x+5,y+8,24);
      draw(g,STATS[i].title,x+34,y+5,LIGHT,58);
      draw(g,"Lv. "+n(level[i]),x+96,y+5,accent,50);
      draw(g,EXPLANATIONS[i],x+34,y+17,DIM,114);
      draw(g,before[i]+"  >  "+after[i],x+34,y+29,accent,115);
      button(g,mx,my,x+153,y+12,42,21,"+"+STEPS[step],false,can());
    }
    g.fill(13,206,425,207,0xff3b3c40);
    draw(g,"전이 저장량  "+fmt(stored)+"     /     일반 적  +"+Spells.rules.i("growth.kill")+"     보스  +"+Spells.rules.i("growth.eliteKill"),15,216,DIM,319);
    String status=locked?"전투와 남은 마법이 끝나면 투자할 수 있습니다.":until>tick?note:"오른쪽 수치는 투자 후 예상 효과입니다.";
    draw(g,status,15,231,locked?GOLD:COOL,317);
    button(g,mx,my,345,218,80,22,confirm>tick?"회수 확정":"전체 회수",confirm>tick,!locked);
    pose.popMatrix();
  }
}
