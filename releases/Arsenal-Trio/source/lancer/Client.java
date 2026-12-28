package lancer;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import net.minecraft.client.Camera;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

/** Entry points of the client hooks: input, messages, clock, camera, HUD. Everything here runs on the render thread. */
public final class Client {
    static boolean fullArmor;
    private Client() {}
    // --- settings -------------------------------------------------------------------------------------------------
    static boolean cinema = true, shake = true, lens = true, gentle, lessBass, metrics;
    static float volume = .85f; static int quality = 2;
    private static final String TEMPLATE = """
        # AETHERFALL : SWORD MASTER  /  클라이언트 설정 (게임을 다시 시작하면 적용)
        # 3인칭에서 천룡멸세을 쓸 때 카메라가 스스로 움직입니다
        cinematicCamera=true
        # 화면 흔들림
        cameraShake=true
        # 시야각 변화
        fovEffects=true
        # 밝은 빛과 섬광을 줄입니다
        reduceFlashes=false
        # 0.0 ~ 1.0
        volume=0.85
        # 저음을 줄입니다
        reduceBass=false
        fullArmor=false
        # low, medium, high
        quality=high
        # 천룡멸세이 끝나면 프레임 기록을 로그에 남깁니다
        metrics=true
        """;
    private static void settings() {
        Path f = Minecraft.getInstance().gameDirectory.toPath().resolve("config/lancer-client.properties"); var p = new Properties();
        try { if (Files.notExists(f)) { Files.createDirectories(f.getParent()); Files.writeString(f, TEMPLATE); } try (var r = Files.newBufferedReader(f)) { p.load(r); } } catch (IOException | RuntimeException e) { System.err.println("[Lancer] client settings: " + e); }
        fullArmor = Boolean.parseBoolean(p.getProperty("fullArmor")); cinema = !"false".equals(p.getProperty("cinematicCamera")); shake = !"false".equals(p.getProperty("cameraShake")); lens = !"false".equals(p.getProperty("fovEffects")); gentle = "true".equals(p.getProperty("reduceFlashes")); lessBass = "true".equals(p.getProperty("reduceBass")); metrics = !"false".equals(p.getProperty("metrics"));
        try { float v = Float.parseFloat(p.getProperty("volume", "0.85")); volume = Float.isFinite(v) ? Math.clamp(v, 0, 1) : .85f; } catch (NumberFormatException e) { volume = .85f; }
        quality = switch (p.getProperty("quality", "high").strip()) { case "low" -> 0; case "medium" -> 1; default -> 2; };
    }

    // --- what is going on -----------------------------------------------------------------------------------------
    static final class Cast {
        final UUID who; final int id, seed; final Vec3 origin; final float yaw; final boolean test; float time; double sync; long seen; boolean boomed; int flip;
        final double[] ms = new double[20000]; int n; long last; final float[] ring = new float[48 * 4], fan = new float[48 * 4];
        Cast(UUID w, int id, Vec3 o, float yaw, int seed, boolean test) { who = w; this.id = id; origin = o; this.yaw = yaw; this.seed = seed; this.test = test; survey(); }
        boolean mine() { var p = Minecraft.getInstance().player; return p != null && p.getUUID().equals(who); }
        Vec3 out(double left, double up, double ahead) { double a = -Math.toRadians(yaw), c = Math.cos(a), s = Math.sin(a); return origin.add(c * left + s * ahead, up, -s * left + c * ahead); }
        /** Ground heights and colours around the feet and under the coming cut, so that dust and rocks look like the place. */
        private void survey() {
            var lv = Minecraft.getInstance().level; var r = new java.util.Random(seed);
            for (int k = 0; k < 2; k++) for (int i = 0; i < 48; i++) {
                double x, z; if (k == 0) { double a = i * 2.39996, d = 2.2 + 26 * Math.sqrt((i + .5) / 48); x = Math.sin(a) * d; z = Math.cos(a) * d; } else { double a = (r.nextDouble() - .5) * 2.1, d = 5 + 58 * Math.pow((i + .5) / 48, .8); x = Math.sin(a) * d; z = Math.cos(a) * d; }
                Vec3 w = out(x, 0, z); var p = net.minecraft.core.BlockPos.containing(w).mutable(); int top = p.getY() + 7; double y = 0; int col = 0x6b6f66;
                for (int h = top; h > top - 20; h--) { p.setY(h); var st = lv.getBlockState(p); if (!st.isAir() && !st.getCollisionShape(lv, p).isEmpty()) { y = h + 1 - origin.y; col = st.getMapColor(lv, p).col; break; } }
                float[] a = k == 0 ? ring : fan; a[i * 4] = (float) x; a[i * 4 + 1] = (float) y; a[i * 4 + 2] = (float) z; a[i * 4 + 3] = col;
            }
        }
        void frame() {
            long t = System.nanoTime(); if (last != 0 && !Minecraft.getInstance().isPaused() && n < ms.length) ms[n++] = (t - last) * 1e-6; last = t; time = (float) Math.clamp(now - sync, 0, 17.999);
        }
        void report(String why) {
            if (!metrics || n < 2) return; double[] s = Arrays.copyOf(ms, n); double sum = Arrays.stream(s).sum(), peak = 0; int w = 0; for (int i = 0; i < n; i++) { double q = 0; int c = 0; for (int j = i; j < n && q < 500; j++) { q += ms[j]; c++; } if (q >= 500) { double f = c * 1000 / q; if (w++ == 0 || f < peak) peak = f; } }
            Arrays.sort(s); System.out.printf(Locale.ROOT, "[Lancer] cast %d %s frames=%d seconds=%.2f avg_fps=%.1f worst_half_second_fps=%.1f p95_ms=%.2f p99_ms=%.2f max_ms=%.2f%n", id, why, n, sum / 1000, n * 1000 / sum, peak, s[(int) (n * .95)], s[(int) (n * .99)], s[n - 1]);
        }
    }
    record Hit(double time, Vec3 at, Vector3f dir, int step, int flags, int seed, float steel) {}
    record Wave(double time, Vec3 at, Vector3f dir, float yaw, float pitch, float roll, int seed,int skill) {}
    record Ghost(double time, float life, float[] skin, Vec3 at, org.joml.Matrix4f turn, int tier) {}
    record Rupture(double time, Vec3 from, Vec3 to, int seed, String steps) {}
    static final Map<UUID, Body> bodies = new LinkedHashMap<>();
    static final Map<UUID, int[]> known = new LinkedHashMap<>();        // tier, level, flags
    static final Map<UUID, Cast> casts = new LinkedHashMap<>();
    static final List<Hit> hits = new ArrayList<>(); static final List<Wave> waves = new ArrayList<>(); static final List<Ghost> ghosts = new ArrayList<>(); static final List<Rupture> ruptures = new ArrayList<>();
    static double now; static long frames, ticks; static float partial, dt; private static long lastNano; private static Object world; private static boolean configured;
    record Move(int id,double start,Vec3 a,Vec3 b,float charge,boolean empowered,boolean thunder,float yaw){}
    static final java.util.Map<UUID,Move> moves=new java.util.HashMap<>();
    static final java.util.ArrayList<Move> sparks=new java.util.ArrayList<>();
    static boolean drawing;
    static int[] me = new int[21]; private static long meAt;                 // tier level xp need mp max aura dash ult
    private static String dashSteps=""; private static Vec3 dashTo, dashFrom; private static int dashStep = -1; private static double atkSent = -9, noticeAt = -99; private static int noticeTier, noticeLevel, combo; private static KeyMapping release,book; private static final KeyMapping[] tech=new KeyMapping[3];
    private static double recoil = -9; private static float recoilSize;

    static Minecraft mc() { return Minecraft.getInstance(); }
    static Cast focus() { Cast best = null; double d = 256 * 256; if (mc().player == null) return null; for (Cast c : casts.values()) { if (c.mine()) return c; double q = c.origin.distanceToSqr(mc().player.position()); if (q < d) { best = c; d = q; } } return best; }
    static Body self() { return mc().player == null ? null : bodies.get(mc().player.getUUID()); }
    static boolean wields() { var p = mc().player; return p != null && me[0] > 0 && !p.isSpectator() && p.isAlive() && Order.swordRank(p.getMainHandItem()) > 0; }
    static boolean filming() { var c = casts.get(mc().player == null ? null : mc().player.getUUID()); return Studio.rail() || c != null && cinema && !mc().options.getCameraType().isFirstPerson(); }

    // --- messages -------------------------------------------------------------------------------------------------
    /** Network thread or render thread. */
    public static boolean inbound(ClientboundCustomPayloadPacket packet) {
        String[] a = Wire.open(packet.payload()); if (a == null) return false;
        mc().execute(() -> { try { handle(a); } catch (RuntimeException e) { System.err.println("[Lancer] ignored message " + a[0] + ": " + e); } }); return true;
    }
    private static float f(String s) { return (float) Wire.num(s); }
    private static Vec3 v(String[] a, int i) { return new Vec3(Wire.num(a[i]), Wire.num(a[i + 1]), Wire.num(a[i + 2])); }
    private static void handle(String[] a) {
        if (mc().level == null) return;
        switch (a[0]) {
            case "p" -> {
                UUID id = Wire.uuid(a[1]); int flags = Integer.parseInt(a[4]); int[] k = {Math.clamp(Integer.parseInt(a[2]), 1, 3), Integer.parseInt(a[3]), flags}; known.put(id, k);
                if ((flags & 1) == 0) { bodies.remove(id); return; } var b = bodies.get(id); boolean fresh = b == null; if (fresh) { b = new Body(id); bodies.put(id, b); b.play("draw", Body.DRAW, 0, now, .01f); if (mc().level.getPlayerByUUID(id) instanceof Entity e) Voice.play("draw", e.position().add(0, 1, 0), .6f, 1); }
                b.tier = k[0]; b.level = k[1]; boolean on = (flags & 2) != 0; if(on&&!b.aura)b.unfurled=now; if (on != b.aura && !fresh) Voice.play(on ? "aura_on" : "aura_off", b.at.add(0, 1, 0), .8f, 1); b.aura = on; if(!on)b.flight=-1;
            }
            case "bolt" -> {Vec3 pt=v(a,1);sparks.add(new Move(4,now,pt,pt,1,false,false,0));Voice.play("hit3",pt,.56f,1.43f);}
            case "art" -> {
                UUID uid=Wire.uuid(a[1]); int n=Integer.parseInt(a[2]);
                var q=new Move(n,now,v(a,3),v(a,6),f(a[9]),a[10].equals("1"),a[11].equals("1"),f(a[12]));
                moves.put(uid,q);var b=bodies.get(uid);
                if(b!=null)b.play(Art.motion(1,n),n==1?2:n==2?5:4,12,now,.06f);
                Voice.play(n==1?"barrage":n==2?"javelin":"rise",q.a(),.94f,1f);
            }
            case "me" -> { for (int i = 0; i < Math.min(me.length,a.length-1); i++) me[i] = Integer.parseInt(a[i + 1]); meAt = ticks; }
            case "a" -> { var b = bodies.get(Wire.uuid(a[1])); int s = Math.clamp(Integer.parseInt(a[2]), 1, 6); if (b == null) return; int skill=a.length>4?Math.clamp(Integer.parseInt(a[4]),0,3):0;
                if(skill==0 && own(b) && b.act != null && b.act.step == s && now - b.act.start < .45)return;
                if(skill==0)swing(b,s,Integer.parseInt(a[3]));
                else {
                    b.play(Art.motion(s,skill),s,Integer.parseInt(a[3]),now,.078f);
                    Voice.play("swing"+s,b.at.add(0,1,0),.76f,skill==2?.74f:skill==3?.83f:1.10f);
                    if(own(b))combo=0;
                } }
            case "fly" -> {
                var b=bodies.get(Wire.uuid(a[1]));
                if(b!=null){
                    b.flight=Integer.parseInt(a[2]); b.seek=Integer.parseInt(a[3]);
                    b.mark=v(a,4); b.launch=now;
                    Voice.play("swing2",b.at.add(0,1,0),.32f,1.28f);
                }
            }
            case "h" -> hit(Wire.uuid(a[1]), v(a, 3), Integer.parseInt(a[6]), Integer.parseInt(a[7]));
            case "w" -> { float y = f(a[5]), p = f(a[6]); waves.add(new Wave(now+(a.length>10?Integer.parseInt(a[10])*.05:0), v(a, 2), Vec3.directionFromRotation(p, y).toVector3f(), y, p, f(a[7]), Integer.parseInt(a[8]),a.length>9?Integer.parseInt(a[9]):0)); if(waves.size()==1||waves.get(waves.size()-2).seed()!=Integer.parseInt(a[8])){
                    int style=a.length>9?Integer.parseInt(a[9]):0;
                    Voice.play("wave",v(a,2),style>0?.84f:.55f,style==1?1.18f:style==2?.79f:style==3?.62f:1f);
                    if(style>0)Voice.play("far_boom",v(a,2),style==3?.54f:.36f,style==1?1.28f:style==2?1.02f:.82f);
                    if(style>0&&mc().player!=null&&mc().player.getUUID().equals(Wire.uuid(a[1])))kick(style==3?.64f:.38f);
                } }
            case "d" -> {
                var b = bodies.get(Wire.uuid(a[1])); Vec3 from = v(a, 2), to = v(a, 5); int seed = Integer.parseInt(a[8]); String path=a.length>9?a[9]:"";
                ruptures.add(new Rupture(now,from,to,seed,path)); Voice.play("dash",from,.88f,.86f);
                if (b != null) { b.play("dash", Body.DASH, seed, now, .04f); if (own(b)) { dashFrom = from; dashTo = to; dashSteps=path; dashStep = 0; kick(.6f); } }
            }
            case "u" -> {
                UUID id = Wire.uuid(a[1]); int cast = Integer.parseInt(a[2]); double s = Math.clamp(Integer.parseInt(a[3]), 0, 360) * .05; var c = casts.get(id);
                if (c == null || c.id != cast) { if (casts.size() > 7) return; c = new Cast(id, cast, v(a, 4), f(a[7]), Integer.parseInt(a[8]), a[9].equals("1")); c.sync = now - s; casts.put(id, c); var b = bodies.get(id); if (b != null) b.play("ult", Body.ULT, c.seed, now - s, .35f); Studio.began(c); }
                double e = now - c.sync - s; if (Math.abs(e) > .16) c.sync = now - s; else c.sync += .3 * e; c.seen = ticks;
            }
            case "x" -> { var c = casts.get(Wire.uuid(a[1])); if (c != null && c.id == Integer.parseInt(a[2])) finish(c, a[3]); }
            case "n" -> { noticeTier = Integer.parseInt(a[1]); noticeLevel = Integer.parseInt(a[2]); noticeAt = now; Voice.play("level", mc().player.position(), .7f, 1); }
            default -> { }
        }
    }
    private static boolean own(Body b) { return mc().player != null && b.id.equals(mc().player.getUUID()); }
    private static void finish(Cast c, String why) {
        casts.remove(c.who); c.report(why); var b = bodies.get(c.who); if (b != null && b.act != null && b.act.step == Body.ULT) { if (why.equals("complete")) b.play("draw", Body.DRAW, 0, now, .10f); else b.stop(.3f); }
        if (casts.isEmpty()) Voice.score(null); Studio.ended(c, why);
    }
    private static void swing(Body b, int step, int seed) {
        b.play(Art.CUTS[step].clip(), step, seed, now, step==2?.115f:.085f); if (step <= 5) Voice.play("swing" + step, b.at.add(0, 1.2, 0), b.aura ? .75f : .6f, .96f + (seed & 7) * .011f); if (own(b)) combo = step <= 5 ? step : 0;
    }
    private static void hit(UUID who, Vec3 at, int step, int flags) {
        var b = bodies.get(who); Vec3 from = b == null ? at : b.at.add(0, 1.2, 0); Vec3 d = at.subtract(from); if (d.lengthSqr() < 1e-4) d = new Vec3(0, 1, 0); d = d.normalize(); boolean aura = step >= 7 || b != null && b.aura;
        hits.add(new Hit(now, at, new Vector3f((float) d.x, (float) d.y + .25f, (float) d.z).normalize(), step, flags, (int) (now * 977) & 0xffff, aura ? .25f : b != null && b.tier > 1 ? .7f : 1)); if (hits.size() > 40) hits.removeFirst();
        if((flags&16)!=0){Voice.play("hit3",at,.53f,1.48f);if(mc().player!=null&&mc().player.getUUID().equals(who))kick(.21f);}
        if (step != 7) Voice.play("hit" + (1 + (int) (now * 61) % 3), at, step == 5 ? 1 : .75f, step == 5 ? .86f : step == 8 ? 1.15f : 1);
        if (b != null && b.act != null && b.act.step == step && step <= 5) { double stop = step == 5 ? .11 : step == 3 ? .075 : .055; if ((flags & 1) != 0) stop += .025; if(!b.special() && b.act.hold==0 && b.time(now)<Art.CUTS[step].to()+.04f){
                b.act.freeze=now; b.act.hold=Math.min(.044,stop*.46);
            } if (own(b)) kick(step == 5 ? 1.5f : .7f); }
    }
    static void kick(float size) { recoil = now; recoilSize = size; }

    // --- input ----------------------------------------------------------------------------------------------------
    private static void send(String what) { var c = mc().getConnection(); if (c != null) c.send(new ServerboundCustomPayloadPacket(Wire.pack(what))); }
    private static boolean rooted() { var p = mc().player; return p != null && casts.containsKey(p.getUUID()); }
    public static boolean attack() { if (!wields()) return false; press(); return true; }
    public static boolean holding(boolean down) { if (!wields()) return false; if (down && now - atkSent > .12) press(); return true; }
    /** The cut starts at once on this screen; the server decides whether it counts. */
    private static void press() {
        var b = self(); if (b == null || rooted() || drawing || b.special() || dashStep >= 0) return; int s = b.act == null ? 0 : b.act.step; float t = b.time(now); boolean open = s == 0 || s == Body.DRAW && t > .35f || s >= 1 && s <= 6 && t >= Art.CUTS[s].chain() || s == Body.DASH && t > .36f;
        if (!open) { if (now - atkSent > .15 && s >= 1 && s <= 6 && t > Art.CUTS[s].chain() - .28f) { atkSent = now; send("atk"); } return; }
        atkSent = now; send("atk"); int next = s >= 1 && s <= 5 || s == 0 && now - lastCut < .5 ? combo % 5 + 1 : 1; swing(b, next, (int) (now * 1000) & 0xffff);
    }
    static void press2() { press(); }
    static boolean dashing() { return dashStep >= 0; }
    /** Standing rooted must not pinch the field of view the way a slowness effect does. */
    public static boolean steady(net.minecraft.client.player.AbstractClientPlayer p) { return p == mc().player && rooted(); }
    static void ult() { send("ult"); }
    private static double lastCut = -9;
    public static boolean use() {
        if (!wields()) return false; var m = mc(); var p = m.player;
        if (!p.isShiftKeyDown()) {
            if (m.hitResult instanceof BlockHitResult h && h.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) { var st = m.level.getBlockState(h.getBlockPos()); var k = st.getBlock(); if (st.getMenuProvider(m.level, h.getBlockPos()) != null || k instanceof DoorBlock || k instanceof TrapDoorBlock || k instanceof FenceGateBlock || k instanceof ButtonBlock || k instanceof LeverBlock || k instanceof BedBlock || k instanceof EntityBlock) return false; }
            if (m.hitResult instanceof EntityHitResult h && !(h.getEntity() instanceof Enemy)) return false;
        }
        if (rooted()) return true; if (p.isShiftKeyDown() && me[0] >= 2) send("dash"); else if (useAt < ticks) { useAt = ticks + 5; send("aura"); } return true;
    }
    private static long useAt;
    public static boolean spearSelected(){
        var p=mc().player;
        return p!=null && (Order.swordRank(p.getMainHandItem())>0 ||
             (!swordmaster.Client.swordSelected() && me[0]>0));
    }
    public static void keys(Options o) {
        try {
            var cat = new KeyMapping.Category(Identifier.fromNamespaceAndPath("lancer", "main")); try { cat = KeyMapping.Category.register(cat.id()); } catch (RuntimeException ignored) { }
            release = new KeyMapping("key.lancer.release", GLFW.GLFW_KEY_R, cat); Field f = Options.class.getDeclaredField("keyMappings"); f.setAccessible(true); KeyMapping[] old = (KeyMapping[]) f.get(o), all = Arrays.copyOf(old, old.length + 5); all[old.length] = release;
            int[] keys={GLFW.GLFW_KEY_Z,GLFW.GLFW_KEY_X,GLFW.GLFW_KEY_G};
            for(int j=0;j<3;j++)all[old.length+1+j]=tech[j]=new KeyMapping("key.lancer.tech"+j,keys[j],cat);
            all[old.length+4]=book=new KeyMapping("key.lancer.book",GLFW.GLFW_KEY_B,cat); f.set(o, all); swordmaster.Client.bind(release,book,tech);
        } catch (ReflectiveOperationException | RuntimeException e) { System.err.println("[Lancer] R key: " + e); }
    }
    private static Field move;
    public static void steer(ClientInput in) {
        if (!rooted() && dashStep < 0 && !Studio.steering()) return;
        try { if (move == null) { move = ClientInput.class.getDeclaredField("moveVector"); move.setAccessible(true); } if (Studio.steering()) { Studio.walk(in, move); return; } in.keyPresses = Input.EMPTY; move.set(in, Vec2.ZERO); } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    public static void tick() {
        var m = mc(); if (!configured) { configured = true; settings(); Body.learn(); } if (!m.isPaused()) ticks++;
        if (world != m.level) { world = m.level; moves.clear();sparks.clear();drawing=false;bodies.clear(); known.clear(); for (Cast c : List.copyOf(casts.values())) finish(c, "world"); hits.clear(); waves.clear(); ghosts.clear(); ruptures.clear(); me = new int[21]; dashStep = -1; Voice.hum(null, 0); }
        boolean selected=spearSelected(); boolean toggle=false;
        while(selected && book!=null && book.consumeClick())toggle=true;
        if(!selected || m.player==null || m.gui.screen()!=null || me[0]==0 || rooted()){
            bookOpen=false; bookStart=-1;
        }else{
            if(toggle){bookOpen=!bookOpen;bookStart=ticks;}
            if(bookStart>=0 && !book.isDown()){
                if(ticks-bookStart>=7)bookOpen=false;
                bookStart=-1;
            }
        }
        Studio.tick(m); if (m.player == null || m.level == null) return;
        moves.values().removeIf(q->now-q.start()>(q.id()==3?3.2:2.42));
        sparks.removeIf(q->now-q.start()>.48);
        boolean can=wields()&&!rooted()&&!m.isPaused()&&m.gui.screen()==null;
        for(int j=0;j<3;j++)while(selected && tech[j]!=null&&tech[j].consumeClick()){
            if(!can)continue;
            if(j==1){if(!drawing){send("draw");drawing=true;}}
            else send(j==0?"cross":"orbit");
        }
        if(drawing&&(!can||!tech[1].isDown())){send(can?"fan":"drop");drawing=false;}
        while (selected && release != null && release.consumeClick()) if (wields() && !rooted()) ult();
        for (Cast c : List.copyOf(casts.values())) if (ticks - c.seen > 50) finish(c, "lost");
        bodies.values().removeIf(b -> b.who == null && m.level.getPlayerByUUID(b.id) == null && !casts.containsKey(b.id));
        var p = m.player; var b = self(); if (b != null && b.act != null && b.act.step <= 5) lastCut = now;
        if (dashStep >= 0) { dashStep++; Vec3 q = Art.dashAt(dashFrom,dashTo,dashSteps,dashStep/(double)Art.DASH_TICKS); p.setPos(q); p.setDeltaMovement(dashStep >= Art.DASH_TICKS ? dashTo.subtract(dashFrom).normalize().scale(.16) : Vec3.ZERO); if(dashStep>=Art.DASH_TICKS){dashStep=-1;Voice.play("draw",dashTo,.76f,.78f);kick(.54f);} }
        else if (b != null && b.act != null && b.act.step >= 1 && b.act.step <= 5 && !b.act.lunged && b.time(now) >= Art.CUTS[b.act.step].from() - .06f) { b.act.lunged = true; if (p.onGround() && !p.isShiftKeyDown()) { double y = Math.toRadians(p.getYRot()), s = Art.CUTS[b.act.step].lunge() * .55; p.setDeltaMovement(p.getDeltaMovement().add(-Math.sin(y) * s, 0, Math.cos(y) * s)); } }
        for (Body o : bodies.values()) if (o.who != null && o.act != null && o.act.step == Body.DASH && o.time(now) < .61f) ghost(o, .55f);
    }
    static void ghost(Body b, float life) { if (b.first) return; ghosts.add(new Ghost(now, life, b.skin.clone(), b.at, new org.joml.Matrix4f(b.turn), b.tier)); if (ghosts.size() > 24) ghosts.removeFirst(); }

    // --- frame clock and camera -------------------------------------------------------------------------------------
    private static Method setPos, setRot;
    public static void camera(Camera cam, float pt) {
        long n = System.nanoTime(); double step = lastNano == 0 ? 0 : (n - lastNano) * 1e-9; lastNano = n; dt = mc().isPaused() ? 0 : (float) Math.min(step, .25); now += mc().isPaused() ? 0 : step; partial = pt; frames++;
        for (Cast c : casts.values()) c.frame(); var focus = focus();
        for (Body b : bodies.values()) { var c = casts.get(b.id); if (c != null && (b.act == null || b.act.step != Body.ULT)) b.play("ult", Body.ULT, c.seed, now - c.time, .2f); b.frame(mc(), pt, dt, c); }
        hits.removeIf(h -> now - h.time > 1.2); waves.removeIf(w -> now - w.time > (w.skill()==0?.85:2.25)); ghosts.removeIf(g -> now - g.time > g.life); ruptures.removeIf(r -> now - r.time > 1.55);
        if (focus != null) { var b = bodies.get(focus.who);  double d = cam.position().distanceTo(focus.origin); if (!focus.boomed && d > 48 && focus.time > 15.1 + d / 340) { focus.boomed = true; Voice.play("far_boom", focus.origin, 1, 1); } }
        try {
            if (setPos == null) { setPos = Camera.class.getDeclaredMethod("setPosition", double.class, double.class, double.class); setRot = Camera.class.getDeclaredMethod("setRotation", float.class, float.class); setPos.setAccessible(true); setRot.setAccessible(true); }
            zoom = 1; boolean rail = Studio.rail(); if (rail) Studio.camera(cam, setPos, setRot); else if (focus != null && focus.mine() && filming()) track(cam, focus);
            float s = shake && !rail && !(focus!=null&&focus.time>=9.72&&focus.time<11) ? tremble(focus, cam) : 0; if (s > .002f) { float a = (float) (now * 37), y = (Mth.sin(a) + .6f * Mth.sin(a * 2.3f + 1)) * s, x = (Mth.sin(a * 1.31f + 2) + .6f * Mth.sin(a * 2.7f)) * s; setRot.invoke(cam, cam.yRot() + y, cam.xRot() + x); }
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private static int echoed; private static void echo(Cast c, Body b) { if (c.time < 9.5f) echoed = 0; else { int k = (int) ((c.time - 9.5f) / .033f); if (k >= echoed && echoed < 5) { echoed = k + 1; ghost(b, .8f); } } }
    private static float tremble(Cast c, Camera cam) {
        float u = (float) (now - recoil), s = u < .3f ? recoilSize * .35f * (float) Math.exp(-u * 16) : 0;
        if (c != null) { float d = (float) cam.position().distanceTo(c.origin), k = 1 / (1 + d * d / 3600), t = c.time; s += k * (1.5f * pulse(t, .82f, 5) + .10f * Art.ease(1.6, 3, t) * (1 - Art.ease(6.2, 7.2, t)) + .05f * Art.ease(7, 8.2, t) * (1 - Art.ease(8.3, 8.5, t)) + .5f * pulse(t, 14.06f, 14) + 2.0f * pulse(t, 15.03f, 3.2f) + 1.1f * pulse(t, 11.27f, 2.4f)); }
        return s;
    }
    static float pulse(float t, float at, float fall) { return t < at ? 0 : (float) (Math.exp(-(t - at) * fall) * Math.min(1, (t - at) / .02f)); }
    private static float zoom = 1;
    public static float fov(float base) {
        if (Studio.rail()) return Studio.fov; if (zoom != 1) return zoom; if (!lens) return base; float k = 1; var b = self(); if (b != null && b.act != null && b.act.step == Body.DASH) { float t = b.time(now); k += .16f * Art.ease(0, .08, t) * (1 - Art.ease(.49, .75, t)); }
        if(b!=null && b.special()){float u=b.time(now),hit=Art.CUTS[b.act.step].from();k+=.09f*Art.ease(hit,hit+.09,u)*(1-Art.ease(hit+.13,hit+.47,u));}
        var c = focus(); if (c != null && c.mine()) { float t = c.time; k += .12f * Art.ease(1.5, 1.8, t) * (1 - Art.ease(6.4, 8, t)) - .13f * Art.ease(8.2, 9.2, t) * (1 - Art.ease(9.5, 9.6, t)) + .20f * Art.ease(11, 11.25, t) * (1 - Art.ease(12, 14, t)); } return Math.min(base * k, 125);
    }
    // Shots of the caster's own film. Left, up, ahead of the caster; then the point looked at; then the field of view.
    private record Shot(float from, float to, float[] a, float[] b, float blend) {}
    private static final Shot[] FILM = {
        new Shot(0,3,new float[]{2,1.25f,3,0,1,0,55},new float[]{-4,.62f,6,0,1.8f,0,65},.3f),
        new Shot(3,6,new float[]{0,1,-4,0,19,34,76},new float[]{3,2,-7,0,33,39,84},.55f),
        new Shot(6,9,new float[]{-16,9,-30,0,28,8,87},new float[]{32,13,-26,0,18,0,80},.4f),
        new Shot(9,11.2f,new float[]{-9,4,-15,0,4,0,71},new float[]{-12,60,-17,0,66,0,67},.21f),
        new Shot(11.2f,12.4f,new float[]{-11,65,16,0,64,0,60},new float[]{-4,65,6,0,65,0,53},0),
        new Shot(12.4f,14,new float[]{42,63,-68,0,90,8,84},new float[]{99,103,-82,0,136,4,92},0),
        new Shot(14,15,new float[]{41,85,-48,0,86,6,87},new float[]{48,28,-55,0,5,6,91},.18f),
        new Shot(15,17.1f,new float[]{52,22,-66,0,17,4,93},new float[]{73,46,-94,0,13,3,91},.13f),
        new Shot(17.1f,18,new float[]{-3,2,6,0,2,0,70},new float[]{-2,1,5,0,1,0,61},0)};
    /** Acts two to four are filmed from whichever side has the clearer view. */
    private static float clear(Cast c, int flip) { float n = 0; for (int i = 1; i <= 3; i++) for (int k = 0; k <= 6; k++) { var s = FILM[i]; float[] q = at(i, s.from + (s.to - s.from) * k / 6f * .85f, flip); Vec3 a = c.out(0, 6, 0), b = c.out(q[0], q[1], q[2]); var hit = mc().level.clip(new net.minecraft.world.level.ClipContext(a, b, net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, mc().player)); n += hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? 1 : (float) (hit.getLocation().distanceTo(a) / b.distanceTo(a)) * .6f; } return n; }
    static float[] film(float t, int flip) {
        if(t>=6.09f&&t<6.55f){
            float f=Art.ease(6.09,6.55,t);
            return new float[]{6,40-4*f,105-53*f,0,36,0,53-7*f};
        }
        if(t>=6.55f&&t<8.56f)return Show.portrait(t);
        if(t>=8.56f&&t<12.65f){
            float u=Art.ease(8.56,10.1,t),v=Art.ease(10.1,12.65,t),h=Art.ascent(t);
            return new float[]{-7-12*u+25*v,h+32-16*u,63-12*u-3*v,0,h+19-25*u,0,53};
        }
        
        int i = 0; while (i < FILM.length - 1 && t >= FILM[i].to) i++; float[] r = at(i, t, flip); var s = FILM[i];
        if (i > 0 && s.blend > 0 && t < s.from + s.blend) { float[] q = at(i - 1, FILM[i - 1].to, flip); float w = Art.ease(s.from, s.from + s.blend, t); for (int k = 0; k < 7; k++) r[k] = q[k] + (r[k] - q[k]) * w; } return r;
    }
    private static float[] at(int i, float t, int flip) { var s = FILM[i]; float u = Math.clamp((t - s.from) / (s.to - s.from), 0, 1); u = i == 7 ? 1 - (1 - u) * (1 - u) * (1 - u) : u * u * (3 - 2 * u) * .6f + u * .4f; float[] r = new float[7]; for (int k = 0; k < 7; k++) { float a = s.a[k] * (k == 0 && i >= 1 && i <= 3 ? flip : 1), b = s.b[k] * (k == 0 && (i == 1 || i == 2) ? flip : 1); r[k] = a + (b - a) * u; } return r; }
    private static void track(Camera cam, Cast c) throws ReflectiveOperationException {
        float t = c.time, w = Art.ease(0, .30, t) * (1 - Art.ease(17.3, 18, t)); if (c.flip == 0) c.flip = clear(c, 1) >= clear(c, -1) ? 1 : -1; float[] s = film(t, c.flip); int side = t>=6.55f&&t<8.56f?1:mc().player.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT ? -1 : 1; Vec3 eye = lift(c.out(s[0] * side, s[1], s[2])), aim = c.out(s[3] * side, s[4], s[5]); float base = mc().options.fov().get();
        point(cam, cam.position().lerp(eye, w), aim, w); zoom = lens ? base + (s[6] - base) * w : base;
    }
    /** Keeps a camera above ground and leaves. */
    static Vec3 lift(Vec3 p) { var lv = mc().level; var q = net.minecraft.core.BlockPos.containing(p); int n = 0; while (n < 24 && !lv.getBlockState(q.above(n)).getCollisionShape(lv, q.above(n)).isEmpty()) n++; return n == 0 ? p : new Vec3(p.x, q.getY() + n + .35, p.z); }
    static void point(Camera cam, Vec3 eye, Vec3 aim, float w) throws ReflectiveOperationException {
        setPos.invoke(cam, eye.x, eye.y, eye.z); Vec3 d = aim.subtract(eye); float y = (float) Math.toDegrees(Math.atan2(-d.x, d.z)), x = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))); setRot.invoke(cam, cam.yRot() + Mth.wrapDegrees(y - cam.yRot()) * w, cam.xRot() + (x - cam.xRot()) * w);
    }
    /** Forces on cloth during the cast. */
    static final class Acts { static void wind(float t, Vector3f f, float yaw) {
        float s = 1 - .85f * Art.ease(0, 1.2, t) * (1 - Art.ease(1.5, 1.55, t)), a = (float) Math.toRadians(-yaw), sn = (float) Math.sin(a), cs = (float) Math.cos(a); f.mul(s);
        float back = 26 * pulse(t, 1.5f, 2.2f) - 15 * pulse(t, 9.52f, 7) + 30 * pulse(t, 15.05f, 2.4f), up = 5.5f * Art.ease(1.6, 2.6, t) * (1 - Art.ease(6.6, 7.6, t)) * (.75f + .25f * (float) Math.sin(t * 9)) + 12 * pulse(t, 1.52f, 3) - 2 * Art.ease(7, 8, t) * (1 - Art.ease(9.4, 9.5, t)); f.add(-sn * back, up, -cs * back);
    } }

    // --- drawing hooks ----------------------------------------------------------------------------------------------
    static boolean broken;
    public static boolean masks(LivingEntityRenderState s) {
        if (broken || !Gl.ready || bodies.isEmpty() || !(s instanceof AvatarRenderState a) || mc().level == null) return false; var e = mc().level.getEntity(a.id); if (e == null) return false; var b = bodies.get(e.getUUID()); return b != null && b.who != null;
    }
    public static boolean hands() { var b = self(); return !broken && Gl.ready && b != null && b.first && b.visible; }
    public static boolean clouds() { var c = focus(); return !broken && Gl.ready && c != null && c.time > 1.45f && c.time < 17.7f; }
    public static void draw(GameRenderer r, org.joml.Matrix4f projection) {
        if (broken) return;
        try { Show.frame(r, projection); } catch (Throwable e) { broken = true; System.err.println("[Lancer] rendering stopped"); e.printStackTrace(); }
        try { sounds(); } catch (RuntimeException e) { System.err.println("[Lancer] sound: " + e); }
    }
    private static void sounds() {
        Voice.score(focus()); Body near = null; double d = 900; Vec3 ear = mc().gameRenderer.mainCamera().position(); for (Body b : bodies.values()) if (b.aura && b.who != null) { double q = b.at.distanceToSqr(ear); if (q < d) { d = q; near = b; } } Voice.hum(near == null ? null : near.at, near == null ? 0 : 1); var s = self(); if (s != null) Voice.stage(s.sky);
    }
    public static void drawn(GameRenderer r) { Studio.shot(r); }
    private static int fadeIn(int rgb, float a) { return Math.clamp((int) (a * 255), 0, 255) << 24 | rgb; }
    private static float uiMana;
    private static boolean bookOpen;
    private static long bookStart=-1;
    public static void hud(GuiGraphicsExtractor g) {
        var m = mc(); if (m.player == null || me[0] == 0 || m.gui.hud.isHidden() || Studio.rail() && !Studio.hud()) return; float age = (float) (now - noticeAt); var font = m.font; int W = g.guiWidth(), H = g.guiHeight();
        if (age >= 0 && age < 4) { float a = Art.ease(0, .35, age) * (1 - Art.ease(3.1, 4, age)); if (a > .03f) { boolean up = noticeLevel == 1 || noticeLevel == 5 || noticeLevel == 10 || noticeLevel==20; int y = H / 4; g.fill(W / 2 - (int) (70 * a), y + 25, W / 2 + (int) (70 * a), y + 26, fadeIn(0x2F8CFF, a)); g.pose().pushMatrix(); g.pose().translate(W / 2f, y); g.pose().scale(2, 2); g.centeredText(font, up ? Art.TITLE[noticeTier] : "Lv. " + noticeLevel, 0, 0, fadeIn(0xDFF3FF, a)); g.pose().popMatrix(); g.centeredText(font, up ? "Lv. " + noticeLevel + "  검의 경지가 올랐습니다" : Art.TITLE[noticeTier], W / 2, y + 31, fadeIn(0x8FCBFF, a)); } }
        if ((!wields() && !bookOpen) || rooted() && filming()) return;
        if(m.gui.screen()!=null)return;
        boolean open=bookOpen;
        float scale=open?Math.min(1.25f,Math.min((W-12)/416f,(H-12)/228f)):Math.min(1f,W/450f);
        if(scale<=0)return;
        if(open)g.fill(0,0,W,H,0x87020713);
        g.pose().pushMatrix();
        try{
            g.pose().translate(open?(W-416*scale)/2:7,open?(H-228*scale)/2:7);
            g.pose().scale(scale,scale);
            uiMana+=(me[4]-uiMana)*Math.clamp(dt*14,0,1);
            String[] keys={"우클릭",open?"웅크리기 + 우클릭":"Shift+우",key(tech[0],"Z"),key(tech[1],"X"),key(tech[2],"G"),key(release,"R"),key(book,"B")};
            SwordPanel.draw(new SwordPanel.Canvas(){
                public void box(int x,int y,int w,int h,int color){if(w>0&&h>0)g.fill(x,y,x+w,y+h,color);}
                public void icon(int id,int x,int y,int n){g.blit(ICONS[id],x,y,x+n,y+n,0f,1f,0f,1f);}
                public void label(String s,int x,int y,int max,int color,boolean center){
                    int w=font.width(s);float sz=Math.min(1f,max/(float)Math.max(1,w));
                    g.pose().pushMatrix();g.pose().translate(x-(center?w*sz*.5f:0),y+4*(1-sz));g.pose().scale(sz,sz);
                    g.text(font,s,0,0,color);g.pose().popMatrix();
                }
            },me,ticks-meAt,keys,open,uiMana,now,Art.TITLE[me[0]]);
        }finally{g.pose().popMatrix();}
    }
    private static final Identifier[] ICONS=java.util.stream.IntStream.range(0,7).mapToObj(i->Identifier.fromNamespaceAndPath("lancer","textures/gui/crest"+i+".png")).toArray(Identifier[]::new);
    private static String key(KeyMapping k,String fallback){return k==null?fallback:k.getTranslatedKeyMessage().getString();}
}
