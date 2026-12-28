package yj.aetherfall;

import java.util.*;
import java.nio.file.*;
import java.io.*;
import net.minecraft.world.phys.*;
import static yj.aetherfall.ArcaneWorld.*;
import static java.lang.Math.*;

/** Offline probe. No access to skill ids, rendering, prices or events when comparing outcomes. */
public final class Outcomes implements Space {
  static final Grimoire rules = new Grimoire(Grimoire.DEFAULT);
  static final UUID hero = new UUID(1,0);
  static final Vec3 start = new Vec3(0,1.62,0);
  static final Vec3 ahead = new Vec3(0,0,1);
  final ArcaneWorld w = new ArcaneWorld(rules,this);
  final Grimoire.Book book = rules.new Book();
  final Body[] mobs;
  final double[] hp;
  Vec3 eye = start;
  final StringBuilder events = new StringBuilder();
  int count, hits;
  final boolean crowd;
  Outcomes(int trial) {
    crowd=trial>0;
    mobs=new Body[trial==2?19:trial==1?11:1];
    hp=new double[mobs.length];
    add(0,0,trial==2?7:12,trial==0?.95:0,trial==0?1.1:.62);
    if(trial==1){
      add(1,2.8,12,0,.45);add(2,-2.7,11.5,0,.45);
      add(3,1.5,15.6,0,.45);add(4,-1.8,8.2,0,.45);
      add(5,-.8,4.2,0,.45);add(6,4.2,14,0,.45);
      add(7,-5,12,0,.45);add(8,3.3,9,0,.45);
      add(9,0,18,0,.45);add(10,-4,8,0,.45);
    }else if(trial==2){
      for(int i=1;i<=18;i++){
        double angle=i*2.39996322973,r=2.5+i%5;
        add(i,cos(angle)*r,7+sin(angle)*r,.45,.32);
      }
    }
    book.mode=true;
  }
  void add(int id,double x,double z,double resist,double r){
    mobs[id]=new Body(new UUID(0,id),new AABB(x-r,.05,z-r,x+r,2.15,z+r),resist,true);
  }
  int num(UUID uuid){return (int)uuid.getLeastSignificantBits();}
  public Aim aim(UUID uuid){
    Vec3 vec=unit(mobs[0].center().subtract(eye),ahead);
    return new Aim(eye,vec,Vec3.ZERO,false);
  }
  public Vec3 sight(UUID id,double reach){
    Vec3 dir=aim(id).look();
    return eye.add(dir.scale(min(reach,eye.distanceTo(mobs[0].center()))));
  }
  public double wall(Vec3 a, Vec3 b){
    return b.y<0&&a.y>=0?a.y/(a.y-b.y)*a.distanceTo(b):Double.POSITIVE_INFINITY;
  }
  public boolean loaded(Vec3 p){return true;}
  public boolean safe(UUID id,Vec3 p){return p.y>=1.619;}
  public Vec3 gatePoint(UUID id, Vec3 eye){return new Vec3(eye.x,max(eye.y,1.62),eye.z);}
  public boolean open(Vec3 c,double r){return true;}
  public boolean move(UUID id,Vec3 to,double angle){eye=to;return true;}
  public boolean damage(UUID id,UUID target,double amount){
    hits++;
    if(trace)System.out.printf("  t%d dmg%d: %.1f",w.now,num(target),amount);
    hp[num(target)]+=amount;
    return true;
  }
  public Collection<Body> enemies(AABB box){
    var out=new ArrayList<Body>();
    for(Body b:mobs)if(b.box().intersects(box))out.add(b);
    return out;
  }
  public double pull(Body mob,Vec3 offset){
    mob=mobs[num(mob.id())];
    offset=offset.multiply(1,0,1);
    mobs[num(mob.id())]=new Body(mob.id(),mob.box().move(offset),mob.resistance(),true);
    return offset.length();
  }
  public boolean pushed(Body b){return false;}
  public boolean transport(Body mob, Vec3 to,double rotation){pull(mob,to.subtract(mob.center()));return true;}
  public boolean engaged(UUID id){return true;}
  final HashMap<Integer,String> last = new HashMap<>();
  static String pt(Vec3 v){return round(v.x*4)+","+round(v.y*4)+","+round(v.z*4);}
  void record(int k,String data){
    if(!data.equals(last.put(k,data)))events.append(w.now/4).append('/').append(k).append('/').append(data).append('|');
  }
  boolean trace = false;
  // One additional, optional output for the local guide. The measurements above never
  // consume this stream. Coordinates are in 1/20 of a block, with z pointing forward.
  StringBuilder geometry;
  static long q(double x){return Math.round(x*20);}
  public void effect(Flash f){
    if(geometry==null)return;
    int k=f.kind();
    if((k>=11 && k<=16) || k==24 || k==29 || k==30){
      if(!geometry.isEmpty())geometry.append(',');
      geometry.append('[').append(w.now).append(',').append(f.stage()).append(',').append(k)
          .append(',').append(q(f.p().x)).append(',').append(q(f.p().z))
          .append(',').append(q(f.dir().x)).append(',').append(q(f.dir().z))
          .append(',').append(f.how()).append(']');
    }
  }
  String run(String code){
    String error=w.cast(hero,book,code);
    if(!error.isEmpty())throw new AssertionError(code+error);
    var cast=w.casts.getFirst();
    for(int t=0;t<270;t++){
      book.tick();w.tick();
      if(trace && t<58){
        var h=w.shots.stream().filter(x->x.kind==3).findFirst();
        System.out.print("   t"+t+" stage="+cast.reached+" primary="+pt(mobs[0].center())+" blades="+w.shots.size());
        if(h.isPresent())System.out.print(" first="+pt(h.get().p)+" -> "+pt(h.get().goal)+" d="+h.get().delay);
        if(!w.shots.isEmpty())System.out.print("   pos="+pt(w.shots.getFirst().p));
        System.out.println();
      }
      if(t%4==3||t==269){
        record(-1,pt(eye));
        for(int i=0;i<mobs.length;i++)
          record(i,pt(mobs[i].center())+","+round(hp[i])+","+w.frozen.containsKey(mobs[i].id()));
      }
      if(t>=4&&t%4==3&&w.casts.isEmpty()&&w.shots.isEmpty()&&w.frozen.isEmpty()&&w.fields.isEmpty())break;
    }
    if(!w.casts.isEmpty()||!w.fields.isEmpty()||!w.shots.isEmpty()||!w.frozen.isEmpty())throw new AssertionError("cleanup "+code);
    count=cast.reached;
    return events.toString();
  }
  public static void main(String[] args)throws Exception{
    Locale.setDefault(Locale.ROOT);
    if(args.length>1 && !args[1].equals("map")){Outcomes lab=new Outcomes(Integer.parseInt(args[1]));lab.trace=true;lab.run(args[0]);return;}
    PrintWriter paths=args.length>1?new PrintWriter(Files.newBufferedWriter(Path.of(args[0]+".paths"))):null;
    Map<String,List<String>> groups=new LinkedHashMap<>();
    int[] reached=new int[3],empty=new int[3];double[] sums=new double[3];
    try(PrintWriter csv=new PrintWriter(Files.newBufferedWriter(Path.of(args[0])))){
      csv.println("code,mp,boss,pack,flank,depth1,depth2,depth3,group,hits1,hits2,hits3");
      for(int k=1;k<=1554;k++){
        String code=Grimoire.code(k);
        StringBuilder log=new StringBuilder();
        String row=code+","+rules.new Plan(code).price,depth="",hits="";
        for(int i=0;i<3;i++){
          Outcomes lab=new Outcomes(i);
          if(i==0 && paths!=null)lab.geometry=new StringBuilder();
          log.append(lab.run(code)).append("\n");
          if(lab.geometry!=null)paths.println(code+"\t["+lab.geometry+"]");
          double total=Arrays.stream(lab.hp).sum();
          row+=String.format(",%.2f",total);
          depth+=","+lab.count;
          hits+=","+lab.hits;
          if(k>6){
            sums[i]+=total;
            if(lab.count==code.length())reached[i]++;
            if(total<.001)empty[i]++;
          }
        }
        var list=groups.computeIfAbsent(log.toString(),a->new ArrayList<>());
        list.add(code);
        csv.println(row+depth+","+list.getFirst()+hits);
      }
    }
    if(paths!=null)paths.close();
    var same=groups.values().stream().filter(l->l.size()>1).toList();
    System.out.println("reached "+Arrays.toString(reached)+" zero "+Arrays.toString(empty)+" sum "+Arrays.toString(sums));
    System.out.println("outcomes "+groups.size()+" duplicate_groups "+same.size()+" members "+same.stream().mapToInt(List::size).sum());
    same.stream().sorted((a,b)->b.size()-a.size()).limit(4).forEach(l->System.out.println(l.subList(0,min(l.size(),12))+" ("+l.size()+")"));
  }
}

