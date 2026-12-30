/*
 * Decompiled with CFR 0.152.
 */
package yj.aetherfall;

import genesis.Authority;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ScoreHolder;
import yj.aetherfall.Aetherfall;
import yj.aetherfall.ArcaneWorld;
import yj.aetherfall.Fusion;
import yj.aetherfall.Grimoire;
import yj.aetherfall.Impact;
import yj.aetherfall.Mage;
import yj.aetherfall.MageNet;

final class Battlefield
implements ArcaneWorld.Space {
    static final ResourceKey<DamageType> TYPE = ResourceKey.create((ResourceKey)Registries.DAMAGE_TYPE, (Identifier)Aetherfall.at("arcane"));
    final ServerLevel level;
    final Impact impact = new Impact(this);
    final Grimoire g;
    final ArcaneWorld w;
    final ArrayList<ArcaneWorld.Flash> flashes = new ArrayList();
    final ArrayList<MageNet.Glyph> gestures = new ArrayList();
    final Set<UUID> viewing = new HashSet<UUID>();
    final Set<UUID> bossPause = new HashSet<UUID>();
    final Map<UUID, Integer> combatUntil = new HashMap<UUID, Integer>();
    final Map<UUID, ServerPlayer> heroes = new HashMap<UUID, ServerPlayer>();
    long sent;
    long bytes;
    long simNanos;
    static final int BODY = -500000000;
    int eventId = -1000000000;

    boolean inBattle(UUID id) {
        return this.combatUntil.getOrDefault(id, 0) > this.w.now || this.w.casts.stream().anyMatch(c -> c.owner.equals(id)) || this.w.echoes.stream().anyMatch(e -> e.parent.owner.equals(id)) || this.w.fields.stream().anyMatch(f -> f.c.owner.equals(id));
    }

    Battlefield(ServerLevel l, Grimoire g) {
        this.level = l;
        this.g = g;
        this.w = new ArcaneWorld(g, this);
    }

    ServerPlayer player(UUID id) {
        return this.heroes.get(id);
    }

    @Override
    public ArcaneWorld.Aim aim(UUID id) {
        ServerPlayer p = this.player(id);
        Vec3 front = ArcaneWorld.turn(new Vec3(0.0, 0.0, 1.0), -Math.toRadians(p.getYRot()));
        Input keys = p.getLastClientInput();
        Vec3 move = front.scale((double)((keys.forward() ? 1 : 0) - (keys.backward() ? 1 : 0))).add(ArcaneWorld.side(front).scale((double)((keys.right() ? 1 : 0) - (keys.left() ? 1 : 0))));
        return new ArcaneWorld.Aim(p.getEyePosition(), p.getLookAngle(), move.normalize(), p.isPassenger() || p.entityTags().contains("afRooted"));
    }

    @Override
    public boolean loaded(Vec3 p) {
        return this.level.isInWorldBounds(BlockPos.containing((Position)p)) && this.level.getWorldBorder().isWithinBounds(p) && this.level.getChunkSource().getChunkNow((int)Math.floor(p.x) >> 4, (int)Math.floor(p.z) >> 4) != null;
    }

    boolean loadedBox(AABB box) {
        if (!this.level.getWorldBorder().isWithinBounds(box)) {
            return false;
        }
        for (int x = (int)Math.floor(box.minX) >> 4; x <= (int)Math.floor(box.maxX) >> 4; ++x) {
            for (int z = (int)Math.floor(box.minZ) >> 4; z <= (int)Math.floor(box.maxZ) >> 4; ++z) {
                if (this.level.getChunkSource().getChunkNow(x, z) != null) continue;
                return false;
            }
        }
        return true;
    }

    @Override
    public double wall(Vec3 a, Vec3 b) {
        BlockHitResult h;
        if (!this.loaded(a)) {
            return 0.0;
        }
        if (!this.loadedBox(new AABB(a, b))) {
            int steps = (int)Math.ceil(a.distanceTo(b) * 2.0);
            for (int n = 1; n <= steps; ++n) {
                if (this.loaded(a.lerp(b, (double)n / (double)steps))) continue;
                b = a.lerp(b, ((double)n - 1.0) / (double)steps);
                BlockHitResult hit = this.level.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
                return a.distanceTo(hit.getLocation());
            }
        }
        return (h = this.level.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()))).getType() == HitResult.Type.MISS ? Double.POSITIVE_INFINITY : a.distanceTo(h.getLocation());
    }

    @Override
    public Vec3 spellSight(UUID id, double range, int skill) {
        Vec3 end;
        if (skill == 1 || skill == 5 || this.g.d("s3.assist") == 0.0) {
            return this.sight(id, range);
        }
        ArcaneWorld.Aim a = this.aim(id);
        Vec3 start = a.eye();
        Vec3 look = a.look();
        double reach = Math.min(range, Math.max(0.0, this.wall(start, start.add(look.scale(range))) - 0.08));
        Vec3 chosen = end = start.add(look.scale(reach));
        double pad = this.g.d("s3.assist");
        double best = Double.POSITIVE_INFINITY;
        for (ArcaneWorld.Body b : this.enemies(new AABB(start, end).inflate(pad))) {
            Entity entity;
            double at = b.center().subtract(start).dot(look);
            if (at <= 0.0 || at > reach || start.distanceTo(b.center()) > range + 0.05) continue;
            double exact = ArcaneWorld.clip(b.box(), start, end);
            Vec3 ray = start.add(look.scale(at));
            double gap = Math.sqrt(b.box().distanceToSqr(ray));
            if (!Double.isFinite(exact) && gap > Math.min(pad, 0.38 + at * 0.083)) continue;
            double score = Double.isFinite(exact) ? exact : range + 1.0 + gap * 10.0 + 0.015 * at;
            if (score >= best || this.wall(start, b.center()) <= start.distanceTo(b.center())) continue;
            Vec3 dest = b.center();
            if (skill == 3 && (entity = this.level.getEntity(b.id())) instanceof LivingEntity) {
                Vec3 ahead;
                LivingEntity target = (LivingEntity)entity;
                Vec3 travel = target.getDeltaMovement().multiply(1.0, 0.0, 1.0).scale(Math.min(7.0, at / this.g.d("s3.speed")));
                if (travel.length() > 1.2) {
                    travel = travel.normalize().scale(1.2);
                }
                if (start.distanceTo(ahead = dest.add(travel)) <= range && this.loaded(ahead) && this.wall(start, ahead) > start.distanceTo(ahead)) {
                    dest = ahead;
                }
            }
            best = score;
            chosen = dest;
        }
        return chosen;
    }

    @Override
    public Vec3 sight(UUID id, double range) {
        ArcaneWorld.Aim a = this.aim(id);
        Vec3 end = a.eye().add(a.look().scale(range));
        double first = Math.min(range, Math.max(0.0, this.wall(a.eye(), end) - 0.08));
        for (ArcaneWorld.Body b : this.enemies(new AABB(a.eye(), end).inflate(0.1))) {
            double t = ArcaneWorld.clip(b.box(), a.eye(), end);
            if (!(t < first)) continue;
            first = Math.min(first, t + 0.35);
        }
        return a.eye().add(a.look().scale(first));
    }

    boolean clear(Entity p, AABB box) {
        if (!(this.loadedBox(box) && this.loaded(box.getBottomCenter()) && this.loaded(box.getCenter().add(0.0, box.getYsize() * 0.5, 0.0)) && this.level.noBlockCollision(p, box))) {
            return false;
        }
        Vec3 floor = box.getBottomCenter().add(0.0, 0.05, 0.0);
        if (!Double.isFinite(this.wall(floor, new Vec3(floor.x, (double)this.level.getMinY(), floor.z)))) {
            return false;
        }
        return !this.level.getBlockState(BlockPos.containing((Position)floor)).liquid() && !this.level.getBlockState(BlockPos.containing((Position)floor.add(0.0, -0.1, 0.0))).is((Object)Blocks.LAVA);
    }

    @Override
    public boolean safe(UUID id, Vec3 eye) {
        ServerPlayer p = this.player(id);
        if (p == null) {
            return false;
        }
        return this.clear((Entity)p, p.getBoundingBox().move(eye.subtract(p.getEyePosition())));
    }

    @Override
    public Vec3 gatePoint(UUID id, Vec3 eye) {
        ServerPlayer p = this.player(id);
        if (p == null || !this.loaded(eye)) {
            return null;
        }
        if (this.safe(id, eye)) {
            return eye;
        }
        BlockHitResult ray = this.level.clip(new ClipContext(eye, eye.add(0.0, (double)(-p.getEyeHeight()) - 0.02, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, (Entity)p));
        if (ray.getType() == HitResult.Type.MISS || ray.getDirection() != Direction.UP) {
            return null;
        }
        Vec3 above = ray.getLocation().add(0.0, (double)p.getEyeHeight() + 0.001, 0.0);
        if (this.wall(eye, above) <= eye.distanceTo(above)) {
            return null;
        }
        return this.safe(id, above) ? above : null;
    }

    @Override
    public boolean open(Vec3 center, double radius) {
        AABB box = ArcaneWorld.around(center, radius);
        return this.loadedBox(box) && this.level.noBlockCollision(null, new AABB(box.minX, center.y - 0.15, box.minZ, box.maxX, center.y + 0.25, box.maxZ));
    }

    @Override
    public boolean move(UUID id, Vec3 eye, double rot) {
        ServerPlayer p = this.player(id);
        if (p == null || p.isPassenger() || !this.safe(id, eye)) {
            return false;
        }
        Vec3 dest = eye.add(0.0, (double)(-p.getEyeHeight()), 0.0);
        Vec3 v = ArcaneWorld.turn(p.getDeltaMovement(), rot);
        double fall = p.fallDistance;
        if (!p.teleportTo(this.level, dest.x, dest.y, dest.z, Set.of(), p.getYRot() - (float)Math.toDegrees(rot), p.getXRot(), false)) {
            return false;
        }
        p.fallDistance = fall;
        p.setDeltaMovement(v);
        p.hurtMarked = true;
        return true;
    }

    @Override
    public boolean busy(UUID owner) {
        ServerPlayer p = this.player(owner);
        return p != null && Authority.busy(p);
    }

    @Override
    public boolean damage(UUID owner, UUID victim, double amount) {
        Grimoire.Book book = this.w.users.get(owner);
        if (book == null) {
            return false;
        }
        Impact.Spell spell = new Impact.Spell(book.power * (1.0 - this.g.d("resist.magic")) * book.boost(), book.surge > 0);
        return this.apply(owner, victim, amount, spell, 0);
    }

    @Override
    public boolean damage(ArcaneWorld.Cast c, UUID victim, double amount, int skills) {
        return !c.dead && this.apply(c.owner, victim, amount, c.spell, skills);
    }

    private boolean apply(UUID owner, UUID victim, double amount, Impact.Spell spell, int skills) {
        LivingEntity target;
        Entity entity;
        ServerPlayer p = this.player(owner);
        return p != null && (entity = this.level.getEntity(victim)) instanceof LivingEntity && this.impact.hit(p, target = (LivingEntity)entity, this.impact.source(p), amount * spell.scale, spell, skills);
    }

    @Override
    public void mark(ArcaneWorld.Cast c, UUID victim, int skill) {
        Entity entity;
        if (!c.dead && c.book.growth.seal > 0.0 && (entity = this.level.getEntity(victim)) instanceof LivingEntity) {
            LivingEntity m = (LivingEntity)entity;
            this.impact.mark(this.player(c.owner), m, c.spell, 1 << skill - 1);
        }
    }

    double resistance(LivingEntity m) {
        Set tags = m.entityTags();
        if (tags.contains("afGiant") || m instanceof EnderDragon || m.getBbWidth() > 3.0f) {
            return this.g.d("resist.giant");
        }
        if (tags.contains("afFastBoss")) {
            return this.g.d("resist.fast");
        }
        if (tags.contains("afBoss") || m instanceof WitherBoss || m.getMaxHealth() >= 150.0f) {
            return this.g.d("resist.boss");
        }
        if (tags.contains("afElite")) {
            return this.g.d("resist.elite");
        }
        return 0.0;
    }

    static boolean combatant(LivingEntity m) {
        Set t = m.entityTags();
        return !t.contains("afDummy") && !t.contains("afSummon") && !t.contains("afMinion") && !t.contains("afSummoned") && !(m instanceof OwnableEntity) && m.isAlive() && !m.isInvulnerable();
    }

    @Override
    public Collection<ArcaneWorld.Body> enemies(AABB area) {
        ArrayList<ArcaneWorld.Body> bodies = new ArrayList<ArcaneWorld.Body>();
        for (LivingEntity m : this.level.getEntitiesOfClass(LivingEntity.class, area, e -> (e instanceof Enemy || e.entityTags().contains("afBoss")) && !(e instanceof Player) && e.isAlive() && !e.isRemoved() && !e.isInvulnerable() && !e.isSpectator())) {
            if (this.heroes.values().stream().anyMatch(p -> p.isAlliedTo((Entity)m))) continue;
            bodies.add(new ArcaneWorld.Body(m.getUUID(), m.getBoundingBox(), this.resistance(m), Battlefield.combatant(m)));
        }
        return bodies;
    }

    @Override
    public double pull(ArcaneWorld.Body body, Vec3 offset) {
        Entity e = this.level.getEntity(body.id());
        if (e == null || !this.loadedBox(e.getBoundingBox().move(offset))) {
            return 0.0;
        }
        Vec3 old = e.position();
        e.move(MoverType.SELF, offset);
        return Math.min(offset.length(), old.distanceTo(e.position()));
    }

    /*
     * Enabled force condition propagation
     * Lifted jumps to return sites
     */
    @Override
    public boolean pushed(ArcaneWorld.Body b) {
        Entity m = this.level.getEntity(b.id());
        if (!(m instanceof LivingEntity)) return false;
        LivingEntity e = (LivingEntity)m;
        if (e.hurtTime <= 0) return false;
        if (!(e.getDeltaMovement().horizontalDistanceSqr() > 0.025)) return false;
        return true;
    }

    @Override
    public boolean transport(ArcaneWorld.Body b, Vec3 to, double rot) {
        Entity m = this.level.getEntity(b.id());
        if (m == null || m.isPassenger() || !this.clear(m, b.box().move(to.subtract(b.center())))) {
            return false;
        }
        Vec3 pos = m.position().add(to.subtract(b.center()));
        Vec3 v = ArcaneWorld.turn(m.getDeltaMovement(), rot);
        m.teleportTo(pos.x, pos.y, pos.z);
        m.setDeltaMovement(v);
        m.hurtMarked = true;
        return true;
    }

    @Override
    public boolean engaged(ArcaneWorld.Body b) {
        Mob m;
        Entity entity = this.level.getEntity(b.id());
        return entity instanceof Mob && (m = (Mob)entity).isAlive() && (m.getTarget() != null || m.getLastHurtByMob() != null || m.hurtTime > 0 || m.entityTags().contains("afBoss"));
    }

    @Override
    public boolean engaged(UUID id) {
        ServerPlayer p = this.player(id);
        if (p == null) {
            return false;
        }
        if (this.combatUntil.getOrDefault(id, 0) > this.w.now || p.hurtTime > 0) {
            return true;
        }
        return !this.level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(24.0), e -> e.getTarget() == p).isEmpty();
    }

    @Override
    public boolean threatened(UUID id, Vec3 a, Vec3 b) {
        ServerPlayer p = this.player(id);
        if (p == null) {
            return false;
        }
        AABB oldBox = p.getBoundingBox().move(a.subtract(p.getEyePosition())).inflate(0.1);
        AABB newBox = p.getBoundingBox().move(b.subtract(p.getEyePosition())).inflate(0.1);
        for (Projectile projectile : this.level.getEntitiesOfClass(Projectile.class, ArcaneWorld.around(a, 28.0), v -> {
            Mob m;
            Entity patt0$temp = v.getOwner();
            return patt0$temp instanceof Mob && (m = (Mob)patt0$temp).getTarget() == p && Battlefield.combatant((LivingEntity)m);
        })) {
            Vec3 end;
            Vec3 first = projectile.position();
            double hit = ArcaneWorld.clip(oldBox, first, end = first.add(projectile.getDeltaMovement().scale((double)this.g.i("contribution.windowTicks"))));
            if (!Double.isFinite(hit) || !(hit < this.wall(first, end)) || Double.isFinite(ArcaneWorld.clip(newBox, first, end))) continue;
            return true;
        }
        for (Mob m : this.level.getEntitiesOfClass(Mob.class, ArcaneWorld.around(a, 7.0), e -> e.getTarget() == this.player(id) && Battlefield.combatant((LivingEntity)e))) {
            double reach = Math.max(2.5, (double)(m.getBbWidth() * 2.0f + 1.0f));
            if (!m.swinging && p.hurtTime <= 0 && (p.getLastHurtByMob() != m || p.tickCount - p.getLastHurtByMobTimestamp() > this.g.i("contribution.windowTicks")) || !(m.distanceToSqr(a) < ArcaneWorld.sq(reach)) || !(m.distanceToSqr(b) > ArcaneWorld.sq(reach))) continue;
            return true;
        }
        return false;
    }

    @Override
    public void report(UUID id, String text) {
        if (this.heroes.containsKey(id)) {
            Mage.status(this.player(id), text, "", false);
        }
    }

    @Override
    public void effect(ArcaneWorld.Flash f) {
        if (this.flashes.size() < 128) {
            this.flashes.add(f);
        } else if (f.kind() == 33 || f.kind() == 34) {
            for (int i = this.flashes.size() - 1; i >= 0; --i) {
                if (this.flashes.get(i).kind() != 20) continue;
                this.flashes.set(i, f);
                break;
            }
        }
    }

    void tick() {
        long begin = System.nanoTime();
        for (ServerPlayer p : this.level.players()) {
            this.heroes.put(p.getUUID(), p);
            if (!p.isSpectator() && p.isAlive() && !this.w.fields.isEmpty()) {
                this.w.walk(p.getUUID());
                continue;
            }
            this.w.previous.remove(p.getUUID());
        }
        this.w.tick();
        this.impact.sync(this.gestures);
        for (ServerPlayer actor : this.level.players()) {
            Grimoire.Book b = this.w.users.get(actor.getUUID());
            if (b == null || !b.mode || b.surge <= 0 || !actor.isAlive()) continue;
            Vec3 rear = ArcaneWorld.unit(actor.getLookAngle().multiply(1.0, 0.0, 1.0), new Vec3(0.0, 0.0, 1.0)).scale(-0.46);
            this.gestures.add(new MageNet.Glyph(-1500000000 + actor.getId(), 35, 0, 0, this.w.now, b.surge, actor.getEyePosition().add(rear).add(0.0, 0.17, 0.0), rear.normalize().scale(-1.0), 1.0f, 0, 2048));
        }
        this.combatUntil.values().removeIf(t -> t <= this.w.now);
        for (UUID id : List.copyOf(this.bossPause)) {
            if (this.w.frozen.containsKey(id)) continue;
            this.pause(id, false);
            this.bossPause.remove(id);
        }
        for (UUID id : this.w.frozen.keySet()) {
            Mob mob;
            Entity entity;
            if (this.bossPause.contains(id) || !((entity = this.level.getEntity(id)) instanceof Mob) || !(mob = (Mob)entity).entityTags().contains("afBoss")) continue;
            this.pause(id, true);
            this.bossPause.add(id);
        }
        this.sync();
        this.simNanos += System.nanoTime() - begin;
    }

    void pause(UUID id, boolean value) {
        ServerScoreboard board = this.level.getScoreboard();
        Objective key = board.getObjective("af_stasis");
        if (key != null) {
            board.getOrCreatePlayerScore(ScoreHolder.forNameOnly((String)id.toString()), key).set(value ? 1 : 0);
        }
    }

    void gesture(ServerPlayer actor, String code) {
        int skill = code.charAt(0) - 48;
        this.gestures.add(new MageNet.Glyph(actor.getId(), 27, code.length() - 1, skill, 0, 12, actor.getEyePosition(), actor.getLookAngle(), 1.0f, Grimoire.index(code), Grimoire.index(code) | (this.w.users.get((Object)actor.getUUID()).surge > 0 ? 2048 : 0)));
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    void sync() {
        if (this.w.shots.isEmpty() && this.w.fields.isEmpty() && this.w.bodies.isEmpty() && this.flashes.isEmpty() && this.gestures.isEmpty() && this.viewing.isEmpty()) {
            return;
        }
        ArrayList<MageNet.Glyph> all = new ArrayList<MageNet.Glyph>(this.gestures);
        this.gestures.clear();
        for (ArcaneWorld.Shot shot : this.w.shots) {
            all.add(new MageNet.Glyph(shot.id, shot.kind, shot.gen, (shot.locked ? 1 : 0) | (shot.delay > 0 ? 2 : 0) | (shot.orbit != null ? 4 : 0), this.w.now - shot.born, shot.delay, shot.p, shot.dir, shot.kind == 1 ? (float)this.g.d("s1.halfWidth") : 1.0f, shot.c.line[shot.step], shot.c.visual()));
        }
        for (ArcaneWorld.Field field : this.w.fields) {
            if (field.end < this.w.now) continue;
            float rad = (float)Fusion.fieldRadius(this.w, field);
            all.add(new MageNet.Glyph(field.id, field.kind, field.step, (field.start > this.w.now ? 2 : 0) | field.gateFlags(), this.w.now - field.born, field.end - this.w.now, field.p, field.forward, rad, field.c.line[field.step], field.c.visual()));
            if (field.kind != 5) continue;
            all.add(new MageNet.Glyph(-field.id, 5, field.step, (field.start > this.w.now ? 10 : 8) | field.gateFlags(), this.w.now - field.born, field.end - this.w.now, field.exit, field.out, rad, field.c.line[field.step], field.c.visual()));
        }
        for (ArcaneWorld.Cast cast : this.w.bodies) {
            all.add(new MageNet.Glyph(-500000000 - cast.id, 31, Math.max(0, cast.reached - 1), (cast.carrier != null ? 1 : 0) | (cast.held ? 2 : 0) | (cast.overloaded ? 4 : 0), this.w.now - cast.born, cast.rest(), cast.heart, cast.way, (float)cast.far, cast.line[Math.max(0, cast.reached - 1)], cast.visual()));
        }
        for (ArcaneWorld.Flash flash : this.flashes) {
            all.add(new MageNet.Glyph(this.eventId--, flash.kind(), flash.stage(), flash.how(), 0, 8, flash.p(), flash.dir(), 1.0f, flash.line(), flash.whole()));
        }
        this.flashes.clear();
        for (ServerPlayer serverPlayer : this.level.players()) {
            double max = Math.min(200.0, this.g.d("fx.distance"));
            List<MageNet.Glyph> list = all.stream().filter(a -> a.p().distanceToSqr(p.position()) <= max * max).limit(4096L).toList();
            UUID id = serverPlayer.getUUID();
            if (list.isEmpty()) {
                if (!this.viewing.remove(id)) {
                    continue;
                }
            } else {
                if (this.viewing.contains(id) && this.w.now % 4 != 0 && list.stream().allMatch(a -> a.kind() == 32 || a.kind() == 35 || a.kind() == 31 && (a.flags() & 1) == 0 && a.age() > 1 || a.kind() <= 6 && a.age() > 1 && (a.kind() != 1 && a.kind() != 3 || (a.flags() & 1) != 0))) continue;
                this.viewing.add(id);
            }
            BlockPos pos = serverPlayer.blockPosition();
            MageNet.Frame packet = new MageNet.Frame(this.w.now, pos.getX(), pos.getY(), pos.getZ(), list);
            Aetherfall.send(serverPlayer, packet);
            ++this.sent;
            if (!Boolean.getBoolean("aetherfall.metrics")) continue;
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            try {
                MageNet.Frame.CODEC.encode((Object)buf, (Object)packet);
                this.bytes += (long)buf.readableBytes();
            }
            finally {
                buf.release();
            }
        }
    }

    void leave(UUID id) {
        this.impact.clear(id);
        this.w.cancel(id, false);
        this.viewing.remove(id);
        this.heroes.remove(id);
        this.combatUntil.remove(id);
    }
}

