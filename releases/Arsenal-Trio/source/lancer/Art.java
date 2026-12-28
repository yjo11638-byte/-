package lancer;

/** Numbers both sides agree on. Times in seconds of the baked clips. */
final class Art {
    private Art() {}
    static float flight(double t){return ease(0,.72,t)*(1-ease(1.94,2.4,t));}
    static float ascent(double t){return 64*ease(9,11.2,t)*(1-ease(15.5,17.65,t));}
    static int blades(int id){return id==1?3:id==2?5:1;}
    static int delay(int id,int j){return id==1?j*3:id==2?2*Math.abs(j-2):0;}
    static float angle(int id,int j){return id==2?(j-2)*14:0;}
    static float tilt(int id,int j){return id==2?(j-2)*-7:0;}
    static int travel(int type){return switch(type){case 1->24;case 2->25;case 3->36;default->15;};}
    static float range(int type){return switch(type){case 1->84;case 2->70;case 3->28;default->24;};}
    static float front(int type,double seconds){if(type==3)return 28*ease(0,1,1-Math.abs(seconds-.9)/.9);return range(type)*Math.clamp((float)seconds*20/travel(type),0f,1f);}
    static float half(int type,float distance){return switch(type){
        case 1->1.3f+1.25f*ease(0,24,distance);
        case 2->1.45f+2.25f*ease(0,23,distance);
        case 3->1.5f+5f*ease(0,24,distance);
        default->1.5f;
    };}
    /** clip, damage factor, first and last moment the edge is live, earliest moment the next cut may start, forward step. */
    record Cut(String clip, float factor, float from, float to, float chain, float lunge, float roll) {}
    static final Cut[] CUTS = {
        null,
        new Cut("atk1", 1.00f, .150f, .310f, .37f, .16f, 0),
        new Cut("atk2", 1.10f, .120f, .300f, .37f, .16f, -42),
        new Cut("atk3", 1.30f, .170f, .335f, .42f, .40f, 0),
        new Cut("atk4", 1.50f, .200f, .530f, .58f, .20f, 0),
        new Cut("atk5", 2.20f, .370f, .480f, .80f, .30f, 90),
        new Cut("aura", 0f, 0, 0, .55f, 0, 0)
    };
    static String motion(int step,int skill){
        return switch(skill){case 1->"cross";case 2->"fan";case 3->"orbit";default->CUTS[step].clip();};
    }
    static final int GUARD = 6, GUARD_TICKS = 10;
    static final float REACH = 1.06f, AURA_REACH = 1.75f;       // hit length of the blade relative to the steel
    static final int CAST = 360, IMPACT = 300, DASH_TICKS = 12;
    static final double DASH_DISTANCE=45, DASH_HALF=3.5;
    static net.minecraft.world.phys.Vec3 dashAt(net.minecraft.world.phys.Vec3 start,net.minecraft.world.phys.Vec3 end,String steps,double progress){
        double u=Math.clamp(progress,0.,1.);
        if(steps.isEmpty()||u>=1)return start.lerp(end,u);
        int n=(int)Math.ceil(u*steps.length()),height=0;
        for(int i=0;i<n;i++)height+=Math.clamp(steps.charAt(i)-'a',0,10);
        var p=start.lerp(end,u);
        return new net.minecraft.world.phys.Vec3(p.x,start.y+height*.1,p.z);
    }
    static final double PLANE = 1.12;                            // height of the world cut above the caster's feet
    static final String[] TITLE = {"", "창술사", "용창기사", "창성","창신"};
    static final String[] SWORD = {"", "흑철장창", "뇌룡창", "황룡언월창","신창 · 천룡파황"};

    static int rank(int level) { return level>=20?4:level >= 10 ? 3 : level >= 5 ? 2 : 1; }
    static int need(int level) { return (int) Math.round(40 * Math.pow(level, 1.3)); }
    static int mana(int level) { return 100 + 10 * level; }
    static float ease(double a, double b, double s) {
        double x = Math.clamp((s - a) / (b - a), 0, 1);
        return (float) (x * x * (3 - 2 * x));
    }
    /** Length of the energy blade over the cast, in blocks. */
    static final float[] SPAN_T = {3.92f, 4f, 4.5f, 5f, 5.5f, 6f, 6.5f, 7f, 7.5f, 8f, 8.5f};
    static final float[] SPAN = {1.2f, 3, 9, 22, 43, 63, 72, 50, 25, 7, 1.2f};
    static float span(float t) {
        if (t <= SPAN_T[0]) return SPAN[0];
        for (int i = 1; i < SPAN.length; i++) if (t <= SPAN_T[i]) {
            float u = (t - SPAN_T[i - 1]) / (SPAN_T[i] - SPAN_T[i - 1]);
            u = u * u * (3 - 2 * u) * .55f + u * .45f;           // each step lands with a small push
            return SPAN[i - 1] + (SPAN[i] - SPAN[i - 1]) * u;
        }
        return SPAN[SPAN.length - 1];
    }
}
