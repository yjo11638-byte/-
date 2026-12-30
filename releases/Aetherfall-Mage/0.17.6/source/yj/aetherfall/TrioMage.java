package yj.aetherfall;
import lancer.SkillBook;
import net.minecraft.client.gui.GuiGraphicsExtractor;
public final class TrioMage {
    public static boolean held(){return GrimoireScreen.allowed(2)&&Spells.installed && Spells.wand();}
    public static boolean battle(){return held()&&Spells.active();}
    public static boolean channel(){return battle()&&Spells.composing;}
    public static int cooldown(int i){return Spells.cd!=null&&Spells.cd.length>i?Spells.cd[i]:0;}
    private static boolean latch;
    private static long lastFire;
    public static void releaseUse(){latch=false;}
    public static boolean useStaff(){
        var m=net.minecraft.client.Minecraft.getInstance();
        if(!held()||!Sidera.is(m.player.getMainHandItem()))return false;
        if(latch)return true;
        if(Spells.composing){Spells.cancel();latch=true;return true;}
        if(m.hitResult!=null&&m.hitResult.getType()!=net.minecraft.world.phys.HitResult.Type.MISS)return false;
        latch=true;Spells.send("T");return true;
    }
    public static boolean fire(){
        if(!battle()||!Sidera.is(net.minecraft.client.Minecraft.getInstance().player.getMainHandItem()))return false;
        long time=System.nanoTime();
        if(!channel()&&cooldown(1)==0&&time-lastFire>250000000L){lastFire=time;Spells.send("1");}
        return true;
    }
    static String key(int n){
        var b=Spells.binding[n];
        return b==null?"-":b.getTranslatedKeyMessage().getString();
    }
    public static boolean draw(GuiGraphicsExtractor g){
        var rules=Spells.rules;
        if(rules==null||Spells.cd==null||Spells.cd.length<8)return false;
        int[] cost=new int[7], left=new int[7];
        String[] keys=new String[7];
        for(int i=1;i<=7;i++){
            keys[i-1]=key(i);
            left[i-1]=Spells.cd[i];
            if(i<7)cost[i-1]=rules.price(rules.i("s"+i+".mana"),Spells.surge>0,Spells.capacity);
        }
        String hint=key(8)+" + 1~6 조합   ·   "+key(10)+" 추천";
        String pending=Spells.composing?Spells.buffer:(Spells.clock<Spells.retryUntil?Spells.retry:"");
        if(!Spells.active())hint=key(0)+(Sidera.is(net.minecraft.client.Minecraft.getInstance().player.getMainHandItem())?" 또는 허공 우클릭  전투 모드":"  전투 모드 켜기");
        else if(pending!=null&&!pending.isEmpty()){
            int sum=rules.new Plan(pending).price;
            hint="영창  "+pending+"    "+rules.price(sum,Spells.surge>0,Spells.capacity)+" MP   ·   우클릭 취소";
        }else if(Spells.feedback>0&&Spells.message!=null&&!Spells.message.isBlank())hint=Spells.message;
        else if(Spells.tips&&Spells.suggest!=null&&!Spells.suggest.isBlank())hint="추천 주문   "+Spells.suggest;
        else if(Spells.surge>0)hint="창세 강화   "+((Spells.surge+19)/20)+"초";
        SkillBook.render(g,2,"마법사",keys,cost,left,new int[7],0,(int)Spells.mana,(int)Spells.capacity,
            Spells.charge,rules.required,"창세",hint,Spells.active(),false);
        return true;
    }
}