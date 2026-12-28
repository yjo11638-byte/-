package lancer;

import java.util.ArrayDeque;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** One armoured swordsman on this client: which clip plays, how it blends with walking and aiming, the cape, the trail. */
final class Body {
    static final int ULT = 7, DASH = 9, DRAW = 10;
    static final class Act {
        final String clip; final int step, seed; final double start; double hold,freeze; boolean lunged;
        Act(String clip, int step, int seed, double start) { this.clip = clip; this.step = step; this.seed = seed; this.start = start; }
    }
    /** A moment of the edge: hilt and tip in world coordinates. */
    record Edge(double time, double hx, double hy, double hz, double tx, double ty, double tz, int kind, float speed, boolean cut) {}

    private static boolean[] above, chest;
    private static int root, pelvis, spine, chestBone, neck, head;
    private static int[] legs, cape;
    static float[] SHOW_ALL, SHOW_FIRST, SHOW_HANDS, SHOW_RIGHT; boolean casting; private boolean lone;
    /** In the first person only the parts that belong in the picture; during the cast hands, sword and scabbard. */
    float[] shown() { return !first ? SHOW_ALL : !casting ? act != null && act.step == DRAW ? SHOW_HANDS : SHOW_FIRST : lone ? SHOW_RIGHT : SHOW_HANDS; }
    // where the rig is carried around the eye during the cast: time, left, up, ahead, and how far it is tipped up into view (degrees)
    private static final float[][] CARRY = {{0, 0, -1.42f, .10f, 0}, {.8f, 0, -1.57f, -.12f, 50}, {1.4f, 0, -1.57f, -.12f, 50}, {2, 0, -1.55f, .02f, 48}, {4, 0, -1.55f, .02f, 48}, {5, .10f, -1.95f, .55f, 0}, {5.8f, .02f, -2.12f, .67f, 0}, {6.5f, .02f, -2.12f, .67f, 0}, {7, .03f, -1.68f, .43f, 0}, {7.5f, .05f, -1.60f, .28f, 0}, {7.8f, 0, -1.78f, -.10f, 0}, {8, 0, -1.62f, -.05f, 12}, {8.2f, -.10f, -1.41f, -.25f, 62}, {8.5f, -.15f, -1.33f, -.32f, 78}, {9.5f, -.15f, -1.33f, -.32f, 78}, {9.6f, 0, -1.41f, -.30f, 0}, {9.7f, .12f, -1.34f, .06f, 0}, {9.95f, .32f, -1.28f, .28f, 0}, {10.25f, .28f, -1.40f, .26f, 0}, {10.5f, .02f, -1.78f, -.15f, 0}, {10.7f, 0, -1.68f, -.05f, 5}, {10.9f, -.04f, -1.46f, -.36f, 56}, {12, -.04f, -1.46f, -.36f, 54}, {13.4f, 0, -1.42f, .10f, 0}, {15, 0, -1.42f, .10f, 0}};
    private static float[] carry(float t) { int i = 1; while (i < CARRY.length - 1 && t > CARRY[i][0]) i++; float[] a = CARRY[i - 1], b = CARRY[i], r = new float[4]; float w = Art.ease(a[0], b[0], t); for (int k = 0; k < 4; k++) r[k] = a[k + 1] + (b[k + 1] - a[k + 1]) * w; return r; }
    static int count;
    static void learn() {
        if (above != null) return;
        Rig.load(); int n = Rig.N; root = Rig.index.get("Root"); pelvis = Rig.index.get("Pelvis"); spine = Rig.index.get("Spine"); chestBone = Rig.index.get("Chest"); neck = Rig.index.get("Neck"); head = Rig.index.get("Head");
        above = new boolean[n]; chest = new boolean[n];
        for (int i = 0; i < n; i++) { above[i] = i == spine || Rig.parent[i] >= 0 && above[Rig.parent[i]]; chest[i] = i == chestBone || Rig.parent[i] >= 0 && chest[Rig.parent[i]]; }
        legs = new int[]{Rig.index.get("Thigh.L"), Rig.index.get("Shin.L"), Rig.index.get("Foot.L"), Rig.index.get("Thigh.R"), Rig.index.get("Shin.R"), Rig.index.get("Foot.R")};
        cape = new int[15]; int k = 0; for (String c : new String[]{"C", "L", "R"}) for (int i = 1; i <= 5; i++) cape[k++] = Rig.index.get("Cape" + c + i);
        count = n; SHOW_ALL = new float[60]; SHOW_FIRST = new float[60]; SHOW_HANDS = new float[60]; SHOW_RIGHT = new float[60];
        for (int i = 0; i < 60; i++) { SHOW_ALL[i] = 1; String b = i < n ? Rig.names[i] : ""; SHOW_FIRST[i] = i < n && (b.startsWith("UpperArm") || b.startsWith("Forearm") || b.startsWith("Hand") || b.startsWith("Index") || b.startsWith("Middle") || b.startsWith("Ring") || b.startsWith("Pinky") || b.startsWith("Thumb") || b.equals("Sword")) ? 1 : 0; SHOW_HANDS[i] = b.equals("Scabbard") ? 1 : SHOW_FIRST[i]; SHOW_RIGHT[i] = b.endsWith(".L") || b.equals("Scabbard") ? 0 : SHOW_HANDS[i]; }
    }

    private static final float[] CARRY_FREE = {0, -1.42f, .10f, 0};
    /** Outside the cast the hilt is kept inside a box in front of the eye, so that every cut is seen from the hand. Takes and returns blocks. */
    private static float[] free(float x, float y, float z) { x += CARRY_FREE[0]; y += CARRY_FREE[1]; z += CARRY_FREE[2]; return new float[]{CARRY_FREE[0] + soft(x, -.44f, .38f) - x, CARRY_FREE[1] + soft(y, -.31f, .22f) - y, CARRY_FREE[2] + soft(z, .54f, .88f) - z, 0}; }
    private static float soft(float x, float lo, float hi) { float m = (lo + hi) / 2, h = (hi - lo) / 2, u = (x - m) / h; return m + h * u / (float) Math.cbrt(1 + Math.abs(u * u * u)); }
    /** The arms of the first person view: each runs from the wrist, which stays where the clip put it, down past the lower edge of the picture. */
    private void arms(float[] c) {
        for (int side = 1; side >= -1; side -= 2) {
            String s = side > 0 ? ".L" : ".R"; var U = bones[Rig.index.get("UpperArm" + s)]; var F = bones[Rig.index.get("Forearm" + s)]; var wrist = bones[Rig.index.get("Hand" + s)].getTranslation(new Vector3f()); var elbow = F.getTranslation(new Vector3f()); var shoulder = U.getTranslation(new Vector3f());
            var e = new Vector3f(side * .30f, -.60f, .06f).rotateX((float) Math.toRadians(c[3])).sub(mirrored ? -c[0] : c[0], c[1], c[2]).div(Rig.SCALE); if (mirrored) e.x = -e.x + 0; var dir = e.sub(wrist).normalize(); if (!dir.isFinite()) continue;
            var old = new Vector3f(elbow).sub(wrist); float len = old.length(); var to = new Vector3f(dir).mul(len).add(wrist);
            new Matrix4f().translation(wrist).rotate(new Quaternionf().rotationTo(old.normalize(), dir)).translate(-wrist.x, -wrist.y, -wrist.z).mul(F, F);
            new Matrix4f().translation(to).rotate(new Quaternionf().rotationTo(new Vector3f(shoulder).sub(elbow).normalize(), dir)).translate(-elbow.x, -elbow.y, -elbow.z).mul(U, U);
        }
    }
    private float[] carried;
    final UUID id;
    int tier = 1, level = 1;
    boolean aura, mirrored, first, visible;
    AbstractClientPlayer who;
    Vec3 at = Vec3.ZERO;
    private Vec3 old;
    int flight=-1,seek; double launch=-99; Vec3 mark;
    double unfurled=-20;
    float yaw, view, pitch, speed, vx, vy, vz, air, glow, sky = 1, lamp, eyes;
    private boolean reversing; private float strideRate; private float gait, sprint, phase, aimed, legTurn, lookYaw, lookPitch;
    Act act;
    private final Rig.Pose cur = new Rig.Pose(), a = new Rig.Pose(), b = new Rig.Pose(), from = new Rig.Pose();
    private double fade = -9; private float fadeFor = .1f; private boolean posed;
    final Matrix4f[] bones = Rig.matrices(), scratch = Rig.matrices();
    final float[] skin = new float[60 * 16];
    final ArrayDeque<Edge> trail = new ArrayDeque<>();
    private double lastSample = -1;
    /** Model to world without the position: turn, mirror, scale. The first person view has its own. */
    final Matrix4f turn = new Matrix4f();
    Vec3 base = Vec3.ZERO;
    private final Vector3f[] cloth = new Vector3f[18], clothOld = new Vector3f[18]; private float clothLeft; private boolean clothed;
    private final Vector3f wind = new Vector3f();

    Body(UUID id) { this.id = id; for (int i = 0; i < 18; i++) { cloth[i] = new Vector3f(); clothOld[i] = new Vector3f(); } }

    boolean special(){return act!=null && (act.clip.equals("cross")||act.clip.equals("fan")||act.clip.equals("orbit"));}
    float time(double now) { return act == null ? 0 : (aura && act.step<=5 && !special()?1.25f:1f)*(float) (now - act.start - Math.clamp(now-act.freeze,0.0,act.hold)); }
    void play(String clip, int step, int seed, double start, float fadeIn) {
        if (posed) { from.set(cur); fade = Client.now; fadeFor = fadeIn; }
        act = new Act(clip, step, seed, start); lastSample = -1;
    }
    void stop(float out) { if (act == null) return; if (posed) { from.set(cur); fade = Client.now; fadeFor = out; } act = null; lastSample = -1; }

    /** Advances to this frame. False when the player is not in sight of this client. */
    boolean frame(Minecraft mc, float partial, float dt, Client.Cast cast) {
        if (!(mc.level.getPlayerByUUID(id) instanceof AbstractClientPlayer p) || p.isRemoved()) { who = null; visible = false; return false; }
        who = p; visible = !p.isInvisible() && !p.isSpectator() && p.isAlive(); mirrored = p.getMainArm() == HumanoidArm.LEFT;
        double now = Client.now; Vec3 pos = p.getPosition(partial);
        if (cast != null && pos.distanceToSqr(cast.origin) < 1.5) pos = cast.origin;                 // the feet are planted
        if (old == null || old.distanceToSqr(pos) > 36) { old = pos; clothed = false; trail.clear(); vx = vy = vz = 0; yaw = p.yBodyRot; }
        float k = 1 - (float) Math.exp(-dt * 13);
        if (dt > 1e-5f) { vx += ((float) (pos.x - old.x) / dt - vx) * k; vy += ((float) (pos.y - old.y) / dt - vy) * k; vz += ((float) (pos.z - old.z) / dt - vz) * k; }
        Vec3 shift = pos.subtract(old); old = pos; at = pos; speed = (float) Math.hypot(vx, vz);
        view = p.getViewYRot(partial); pitch = p.getViewXRot(partial);
        first = p == mc.player && mc.options.getCameraType().isFirstPerson() && !Client.filming();

        int step = act == null ? 0 : act.step; boolean fighting = step > 0 && step != DRAW;
        float want = cast != null ? cast.yaw : fighting || first ? view : Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot);
        if (step == DASH && speed > 6) want = (float) Math.toDegrees(Math.atan2(-vx, vz));
        yaw += Mth.wrapDegrees(want - yaw) * (first || cast != null && cast.time > .4f ? 1 : 1 - (float) Math.exp(-dt * (fighting ? 26 : 16)));
        air += ((p.onGround() || p.isPassenger() ? 0 : 1) - air) * (1 - (float) Math.exp(-dt * 11));
        light(mc, dt);

        move(now, dt);
        if (act != null) {
            var clip = Rig.clips.get(act.clip); float t = cast != null && step == ULT ? cast.time : time(now);
            if (step != ULT && t > clip.length()) stop(.28f);
            else { Rig.sample(clip, Math.max(0, t), b); under(step, t, clip.length()); cur.set(b); }
        }
        if (act == null) cur.set(a);
        else if(step>=1 && step<=5){
            float duration=Rig.clips.get(act.clip).length();
            float recovery=Art.ease(Math.max(Art.CUTS[step].to()+.045f,duration-.17f),duration,time(now));
            if(recovery>0)cur.mix(a,recovery);
        }
        if(p==mc.player&&Client.drawing&&Client.me[19]>0&&cast==null){
            float tension=Art.ease(0,9,Client.me[19]);
            Rig.sample(Rig.clips.get("fan"),.10f,b);
            cur.mix(b,tension);
        }
        if (posed && now - fade < fadeFor) { float w = Art.ease(0, fadeFor, now - fade); b.set(from).mix(cur, w); cur.set(b); }
        posed = true;
        Rig.world(cur, bones); look(step, dt);
        place(mc, cast, partial); cape(dt, shift, cast); skins(); edges(now, cast);
        float g = aura ? 1 : 0; glow += (g - glow) * (1 - (float) Math.exp(-dt * (aura ? 7 : 3)));
        return true;
    }
    private void light(Minecraft mc, float dt) {
        var e = net.minecraft.core.BlockPos.containing(at.x, at.y + 1.2, at.z); float s = mc.level.getBrightness(net.minecraft.world.level.LightLayer.SKY, e) / 15f, l = mc.level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, e) / 15f, k = 1 - (float) Math.exp(-dt * 6);
        sky += (s * s - sky) * k; lamp += (l * l - lamp) * k;
    }
    /** Standing, walking, running and falling, into pose a. */
    private void move(double now, float dt) {
        Rig.sample(Rig.clips.get("idle"), (float) (now % 600), a);
        float mv = Art.ease(.25, 1.4, speed) * (first ? .02f : 1), run = Art.ease(4.4, 5.54, speed); float blend=1-(float)Math.exp(-dt*7.2f);
        gait+=(mv-gait)*blend; sprint+=(run-sprint)*blend; mv=gait; run=sprint;
        double heading = Math.toDegrees(Math.atan2(-vx, vz)); float off = Mth.wrapDegrees((float) heading - yaw); if(speed>.28f)reversing=Math.abs(off)>(reversing?87:110);
        boolean back=reversing; if (back) off = Mth.wrapDegrees(off + 180);
        legTurn += (Math.clamp(off, -62, 62) * mv - legTurn) * (1 - (float) Math.exp(-dt * 10));
        if(mv<.01f)strideRate=0;
        if (mv > .001f) {
            float cadence=(back?-1:1)*Mth.lerp(run,Math.min(1.72f,speed/2.65f),Math.min(2.15f,speed/3.12f));
            strideRate+=(cadence-strideRate)*(1-(float)Math.exp(-dt*14));
            phase+=dt*strideRate; phase -= (float) Math.floor(phase);
            Rig.sample(Rig.clips.get("walk"), phase * .9166f, b); Rig.sample(Rig.clips.get("run"), phase * .6f, cur); b.mix(cur, run); a.mix(b, mv);
            var q = new Quaternionf().rotateY((float) Math.toRadians(-legTurn)); keepTorso(a, () -> a.q[pelvis].premul(q));
        }
        if (air > .01f && !first) { Rig.sample(Rig.clips.get("air"), (float) (now % 600), b); a.mix(b, air); }
    }
    /** Runs a change of the lower body and turns the spine so that the torso keeps its direction. */
    private static void keepTorso(Rig.Pose p, Runnable change) {
        var held = new Quaternionf(p.q[root]).mul(p.q[pelvis]).mul(p.q[spine]); change.run();
        p.q[spine].set(new Quaternionf(p.q[root]).mul(p.q[pelvis]).conjugate().mul(held));
    }
    /** While a cut plays the legs go on walking. */
    private void under(int step, float t, float len) {
        float w = step == ULT || step == DASH || step == 4 ? 0 : Math.max(Art.ease(.5, 2.4, speed), air * .8f); if(special())w*=.24f; if (step == DRAW) w *= .5f; if (step == 3 || step == 5) w *= .8f; w *= 1 - .3f * Art.ease(0, .1, t) * (1 - Art.ease(len - .2, len, t)); if (w < .01f) return;
        float u = w;
        keepTorso(b, () -> { b.q[pelvis].slerp(a.q[pelvis], u); b.p[pelvis].lerp(a.p[pelvis], u); for (int i : legs) b.q[i].slerp(a.q[i], u); });
    }
    /** The torso bends toward the target as the server's hit test does, the head follows the eyes. */
    private void look(int step, float dt) {
        float w = first ? 0 : step >= 1 && step <= 5 ? 1 : step == Art.GUARD ? .5f : step == ULT || step == DASH ? 0 : .22f;
        aimed += (Rig.aim(pitch) * w - aimed) * (1 - (float) Math.exp(-dt * 22));
        if (Math.abs(aimed) > .002f) {
            var full = new Matrix4f().translation(0, Rig.WAIST, 0).rotateX(aimed).translate(0, -Rig.WAIST, 0); var half = new Matrix4f().translation(0, Rig.WAIST, 0).rotateX(aimed * .5f).translate(0, -Rig.WAIST, 0);
            for (int i = 0; i < count; i++) if (chest[i] || i == Rig.SWORD && cur.seated < .5f) full.mul(bones[i], bones[i]); else if (above[i]) half.mul(bones[i], bones[i]);
        }
        boolean free = step == 0 || step == DRAW || step == Art.GUARD; float k = 1 - (float) Math.exp(-dt * 14);
        lookYaw += ((free ? Math.clamp(Mth.wrapDegrees(view - yaw), -72, 72) : 0) - lookYaw) * k; lookPitch += ((free ? Math.clamp(pitch - (float) Math.toDegrees(aimed), -60, 60) : 0) - lookPitch) * k;
        if (Math.abs(lookYaw) + Math.abs(lookPitch) > .2f) for (int i : new int[]{neck, head}) {
            var j = bones[i].getTranslation(new Vector3f()); var r = new Matrix4f().translation(j).rotateY((float) Math.toRadians(-lookYaw * .5f)).rotateX((float) Math.toRadians(lookPitch * .5f)).translate(-j.x, -j.y, -j.z); if (i == neck) r.mul(bones[neck], bones[neck]); r.mul(bones[head], bones[head]);
        }
    }
    private void place(Minecraft mc, Client.Cast cast, float partial) {
        turn.identity(); base = cast==null?at:at.add(0,Art.ascent(cast.time),0); casting = cast != null; lone = casting && cast.time > 9.58f && cast.time < 10.38f;
        if (first) {
            // the same rig, seen from its own eyes: carried a little higher so that hands and hilt stay in the picture
            var cam = mc.gameRenderer.mainCamera(); float free = cast == null ? 1 : 0; var hilt = bones[Rig.SWORD].getTranslation(new Vector3f()).mul(Rig.SCALE); float[] c = carried = cast == null ? free(hilt.x, hilt.y, hilt.z) : carry(cast.time); base = cam.position();
            float step = act == null ? Art.ease(.3, 4, speed) * (1 - air) : 0; if (cast == null) { c[0] += step * .016f * (float) Math.sin(phase * Math.PI * 2); c[1] -= step * .018f * Math.abs((float) Math.cos(phase * Math.PI * 2)) + air * .03f; } arms(c);
            turn.rotateY((float) Math.toRadians(-(cast == null ? view : yaw))).rotateX((float) Math.toRadians(pitch * .92f * free)).rotateX((float) Math.toRadians(-c[3])).translate(mirrored ? -c[0] : c[0], c[1], c[2]);
        } else turn.rotateY((float) Math.toRadians(-yaw));
        turn.scale(mirrored ? -Rig.SCALE : Rig.SCALE, Rig.SCALE, Rig.SCALE);
    }
    Vec3 world(Vector3f model) { var v = turn.transformPosition(model, new Vector3f()); return base.add(v.x, v.y, v.z); }
    Vec3 bone(int i, float x, float y, float z) { return world(bones[i].transformPosition(x, y, z, new Vector3f())); }
    boolean seated() { return cur.seated > .5f; }
    float slide() { return cur.slide; }

    // --- cape: three strips of five links, position based, in blocks around the feet --------------------------------
    private void cape(float dt, Vec3 shift, Client.Cast cast) {
        var C = bones[chestBone].mul(Rig.inverse[chestBone], new Matrix4f()); var body = new Matrix4f(turn); if (first) body.identity().rotateY((float) Math.toRadians(-yaw)).scale(Rig.SCALE);
        var P = new Matrix4f(body).mul(C); var rest = new Vector3f[18];
        for (int s = 0; s < 3; s++) for (int i = 0; i <= 5; i++) {
            int bone = cape[s * 5 + Math.min(i, 4)]; var h = Rig.rest[bone].getTranslation(new Vector3f()); if (i == 5) { var g = Rig.rest[cape[s * 5 + 3]].getTranslation(new Vector3f()); h.add(new Vector3f(h).sub(g)); } rest[s * 6 + i] = h;
        }
        if (!clothed) { for (int i = 0; i < 18; i++) { P.transformPosition(rest[i], cloth[i]); clothOld[i].set(cloth[i]); } clothed = true; }
        for (int i = 0; i < 18; i++) if (i % 6 != 0) { cloth[i].sub((float) shift.x, (float) shift.y, (float) shift.z); clothOld[i].sub((float) shift.x, (float) shift.y, (float) shift.z); }
        double now = Client.now; float gust = .55f + .45f * (float) Math.sin(now * 1.1), up = .9f * glow, fx = (float) Math.sin(now * .7) * .8f, fz = (float) Math.cos(now * .53) * .8f; Vector3f f = wind.set(fx * gust, up, fz * gust);
        if (cast != null) Client.Acts.wind(cast.time, f, cast.yaw);
        var back = body.transformDirection(0, 0, -1, new Vector3f()).normalize(); var pel = body.transformPosition(bones[pelvis].getTranslation(new Vector3f())); var chestAt = P.transformPosition(0, 1.30f, 0, new Vector3f()); var feet = body.transformPosition(0, .10f, 0, new Vector3f());
        clothLeft = Math.min(clothLeft + dt, .05f);
        while (clothLeft >= 1 / 120f) {
            clothLeft -= 1 / 120f; float h2 = 1 / 14400f;
            for (int i = 0; i < 18; i++) {
                if (i % 6 == 0) { P.transformPosition(rest[i], cloth[i]); clothOld[i].set(cloth[i]); continue; }
                var c = cloth[i]; var o = clothOld[i]; float n = (float) Math.sin(now * 3.1 + i * 1.9 + c.y * 4) * .5f, dx = (c.x - o.x) * .982f, dy = (c.y - o.y) * .982f, dz = (c.z - o.z) * .982f; o.set(c);
                c.add(dx + (f.x * (1 + n) + back.x * .6f) * h2 * 3, dy + (-9.8f * .75f + f.y * 3 * (1 + n)) * h2, dz + (f.z * (1 + n) + back.z * .6f) * h2 * 3);
            }
            for (int it = 0; it < 4; it++) {
                for (int s = 0; s < 3; s++) for (int i = 0; i < 5; i++) link(s * 6 + i, s * 6 + i + 1, rest, i == 0);
                for (int i = 1; i <= 5; i++) { link(i, 6 + i, rest, false); link(i, 12 + i, rest, false); }
                for (int i = 0; i < 18; i++) if (i % 6 != 0) {
                    var c = cloth[i]; // stay behind the back and the legs
                    var axis = c.y > pel.y ? new Vector3f(pel).lerp(chestAt, Math.clamp((c.y - pel.y) / Math.max(chestAt.y - pel.y, .1f), 0, 1)) : new Vector3f(feet).lerp(pel, Math.clamp((c.y - feet.y) / Math.max(pel.y - feet.y, .1f), 0, 1));
                    float d = (c.x - axis.x) * back.x + (c.z - axis.z) * back.z, min = c.y > pel.y ? .165f : .15f; if (d < min) c.add(back.x * (min - d), 0, back.z * (min - d));
                    if (c.y < .04f) { c.y = .04f; clothOld[i].lerp(c, .4f); }
                }
            }
        }
        var inv = new Matrix4f(body).invert();
        for (int s = 0; s < 3; s++) for (int i = 0; i < 5; i++) {
            int bone = cape[s * 5 + i]; var p0 = inv.transformPosition(cloth[s * 6 + i], new Vector3f()); var p1 = inv.transformPosition(cloth[s * 6 + i + 1], new Vector3f());
            var d0 = C.transformDirection(new Vector3f(rest[s * 6 + i + 1]).sub(rest[s * 6 + i])).normalize(); var d1 = p1.sub(p0).normalize(); if (!d1.isFinite()) d1.set(d0);
            var q = new Quaternionf().rotationTo(d0, d1).mul(C.getUnnormalizedRotation(new Quaternionf())); scratch[bone].translationRotate(p0.x, p0.y, p0.z, q).translate(-rest[s * 6 + i].x, -rest[s * 6 + i].y, -rest[s * 6 + i].z);
        }
    }
    private void link(int i, int j, Vector3f[] rest, boolean pinned) {
        var p = cloth[i]; var q = cloth[j]; float want = rest[i].distance(rest[j]) * Rig.SCALE, d = p.distance(q); if (d < 1e-5f) return; float e = (d - want) / d; if (j - i > 5 && d < want * 1.15f && d > want * .75f) return;
        float x = (q.x - p.x) * e, y = (q.y - p.y) * e, z = (q.z - p.z) * e; if (pinned) q.sub(x, y, z); else { p.add(x * .5f, y * .5f, z * .5f); q.sub(x * .5f, y * .5f, z * .5f); }
    }
    private void skins() {
        var m = new Matrix4f(); boolean[] cloth = new boolean[count]; for (int i : cape) cloth[i] = true;
        for (int i = 0; i < count; i++) { if (cloth[i]) m.set(scratch[i]); else bones[i].mul(Rig.inverse[i], m); m.get(skin, i * 16); }
    }

    // --- the path of the edge, resampled between frames so that fast cuts stay round ----------------------------------
    private final Rig.Pose sub = new Rig.Pose(); private final Matrix4f[] subBones = Rig.matrices();
    float reach() { if(act!=null&&act.step==DASH)return 3.55f;return special()?Art.AURA_REACH:Mth.lerp(glow, Art.REACH * .86f, Art.AURA_REACH); }
    private void edges(double now, Client.Cast cast) {
        while (!trail.isEmpty() && now - trail.peekFirst().time > 1.4) trail.pollFirst();
        if (act == null || act.step == DRAW || act.step == Art.GUARD) { lastSample = -1; return; }
        int step = act.step; float t = step == ULT ? cast == null ? -1 : cast.time : time(now), lo, hi; int kind = aura || special() ? 1 : 0;
        if (step == ULT) { lo = 9.585f; hi = 9.69f; kind = 2; } else if (step == DASH) { lo = .085f; hi = .61f; kind = 1; } else { lo = Art.CUTS[step].from() - .035f; hi = Art.CUTS[step].to() + .035f; }
        if (t < lo || t > hi + .1f) { if (t < lo) lastSample = -1; return; }
        double prev = lastSample < 0 ? lo : lastSample; if (t <= prev) return; lastSample = Math.min(t, hi); if (prev >= hi) return;
        var clip = Rig.clips.get(act.clip); var h = new Vector3f(); var e = new Vector3f(); float end = (float) Math.min(t, hi), reach = step == ULT ? 1.06f : reach();
        // difference between the drawn sword and the pure clip, so that the ribbon grows out of the visible blade
        Rig.blade(clip, end, first ? 0 : pitch, 1, sub, subBones, h, e); var drawnH = bones[Rig.SWORD].transformPosition(0, 0, -Rig.HILT, new Vector3f()).mul(Rig.SCALE); var drawnT = bones[Rig.SWORD].transformPosition(0, 0, -Rig.TIP, new Vector3f()).mul(Rig.SCALE); drawnH.sub(h); drawnT.sub(e);
        int n = Math.clamp((int) Math.ceil((end - prev) * 300), 1, 40); Vector3f last = null;
        for (int i = 1; i <= n; i++) {
            float s = (float) (prev + (end - prev) * i / n); Rig.blade(clip, s, first ? 0 : pitch, 1, sub, subBones, h, e); h.add(drawnH); e.add(drawnT); if (first && carried != null) { float[] c = step == ULT ? carry(s) : free(h.x, h.y, h.z); h.add(c[0] - carried[0], c[1] - carried[1], c[2] - carried[2]); e.add(c[0] - carried[0], c[1] - carried[1], c[2] - carried[2]); } e.sub(h).mul(reach).add(h); var hw = world(h.div(Rig.SCALE)); var tw = world(e.div(Rig.SCALE));
            float v = last == null ? 1 : Math.clamp((float) (last.distance((float) (tw.x - at.x), (float) (tw.y - at.y), (float) (tw.z - at.z)) * n / Math.max(end - prev, 1e-3) / 14), .1f, 1); last = new Vector3f((float) (tw.x - at.x), (float) (tw.y - at.y), (float) (tw.z - at.z));
            trail.add(new Edge(now - (t - s), hw.x, hw.y, hw.z, tw.x, tw.y, tw.z, kind, v * Art.ease(lo, lo + .05, s) * (1 - .6f * Art.ease(hi - .05, hi, s)), prev == lo && i == 1));
        }
    }
}
