/*
 * Decompiled with CFR 0.152.
 */
package yj.aetherfall;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import yj.aetherfall.ArcaneWorld;
import yj.aetherfall.Battlefield;
import yj.aetherfall.Grimoire;
import yj.aetherfall.Growth;
import yj.aetherfall.Mage;
import yj.aetherfall.MageNet;
import yj.aetherfall.MageRanks;

public final class Impact {
    private final Battlefield f;
    private static final ThreadLocal<Sample> ACTIVE = new ThreadLocal();
    final Map<Key, Seal> seals = new HashMap<Key, Seal>();

    Impact(Battlefield f) {
        this.f = f;
    }

    public static void observe(LivingEntity target, float overflow) {
        Sample s = ACTIVE.get();
        if (s != null && target == s.target) {
            s.excess = overflow;
        }
    }

    DamageSource source(ServerPlayer p) {
        return new DamageSource((Holder)this.f.level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(Battlefield.TYPE), (Entity)p);
    }

    private static boolean enemy(LivingEntity m) {
        return m instanceof Enemy || m.entityTags().contains("afBoss");
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    boolean hit(ServerPlayer p, LivingEntity m, DamageSource source, double amount, Spell spell, int bits) {
        double reserve;
        if (p == null || !p.isAlive() || p.level() != this.f.level || !m.isAlive() || m.isInvulnerable() || m.isAlliedTo((Entity)p) || !(amount > 0.0) || ACTIVE.get() != null) {
            return false;
        }
        Grimoire.Book b = Mage.books.get(p.getUUID());
        if (b == null || !Impact.enemy(m)) {
            return m.hurtServer(this.f.level, source, (float)Math.min(3.4028234663852886E38, amount));
        }
        Growth g = b.growth;
        boolean direct = bits != 0;
        boolean claim = direct && !spell.spent && g.ratio > 0.0;
        double d = reserve = claim ? g.stored : 0.0;
        if (claim) {
            g.stored = 0.0;
        }
        boolean confirmed = false;
        try {
            double rest = this.deal(p, m, source, amount + reserve);
            if (rest < 0.0) {
                boolean bl = false;
                return bl;
            }
            confirmed = true;
            if (direct) {
                spell.spent = true;
            }
            if (rest > 0.0 && g.ratio > 0.0) {
                this.transfer(p, m, g, rest, spell.gold);
            }
            if (direct && g.seal > 0.0 && m.isAlive()) {
                this.mark(p, m, spell, bits);
            }
            boolean bl = true;
            return bl;
        }
        finally {
            if (!confirmed && claim) {
                g.stored += reserve;
            }
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private double deal(ServerPlayer p, LivingEntity m, DamageSource src, double amount) {
        boolean eligible = Battlefield.combatant(m);
        boolean elite = m.entityTags().contains("afBoss") || m.getMaxHealth() >= 150.0f;
        double hp = m.getHealth() + m.getAbsorptionAmount();
        float input = (float)Math.min(3.4028234663852886E38, amount);
        if (!(input > 0.0f)) {
            return -1.0;
        }
        Sample sample = new Sample(m);
        ACTIVE.set(sample);
        try {
            if (!m.hurtServer(this.f.level, src, input) || hp <= (double)(m.getHealth() + m.getAbsorptionAmount())) {
                double d = -1.0;
                return d;
            }
        }
        finally {
            ACTIVE.remove();
        }
        if (eligible && m.isDeadOrDying()) {
            MageRanks.reward(p, elite);
        }
        this.f.combatUntil.put(p.getUUID(), this.f.w.now + 100);
        if (this.f.w.striking != null) {
            this.f.effect(this.f.w.striking.mark(m.getBoundingBox().getCenter()));
        }
        return m.isAlive() ? 0.0 : Math.max(0.0, Math.min(sample.excess, Math.min(amount, (double)input) - hp));
    }

    private void transfer(ServerPlayer p, LivingEntity from, Growth g, double rest, boolean gold) {
        HashSet<UUID> seen = new HashSet<UUID>();
        seen.add(from.getUUID());
        DamageSource src = this.source(p);
        int hop = 0;
        while (rest > 0.0) {
            double packet = rest * g.ratio;
            if (!(packet > 0.0)) {
                return;
            }
            Vec3 start = from.getBoundingBox().getCenter();
            List<ArcaneWorld.Body> targets = this.f.enemies(ArcaneWorld.around(start, 12.0)).stream().filter(b -> !seen.contains(b.id()) && b.center().distanceToSqr(start) <= 144.0).sorted(Comparator.comparingDouble(b -> b.center().distanceToSqr(start)).thenComparing(ArcaneWorld.Body::id)).toList();
            LivingEntity next = null;
            for (ArcaneWorld.Body body : targets) {
                double remainder;
                LivingEntity target;
                Entity entity = this.f.level.getEntity(body.id());
                if (!(entity instanceof LivingEntity) || !(target = (LivingEntity)entity).isAlive() || target.isAlliedTo((Entity)p) || !seen.add(body.id()) || (remainder = this.deal(p, target, src, packet)) < 0.0) continue;
                this.f.effect(new ArcaneWorld.Flash(34, start, body.center().subtract(start), 0, 0, Math.min(3, hop++), gold ? 2048 : 0));
                if (this.f.w.striking == null) {
                    this.f.effect(new ArcaneWorld.Flash(20, body.center(), ArcaneWorld.UP, 0, 0, 0, gold ? 2048 : 0));
                }
                next = target;
                rest = remainder;
                break;
            }
            if (next == null) {
                g.stored = Math.min(Double.MAX_VALUE, g.stored + packet);
                return;
            }
            from = next;
        }
    }

    void mark(ServerPlayer p, LivingEntity m, Spell spell, int bits) {
        if (p == null || !p.isAlive() || !m.isAlive() || !Impact.enemy(m) || m.isAlliedTo((Entity)p)) {
            return;
        }
        Grimoire.Book b = Mage.books.get(p.getUUID());
        if (b == null || b.growth.seal == 0.0) {
            return;
        }
        UUID target = m.getUUID();
        int fresh = bits & ~spell.applied.getOrDefault(target, 0).intValue();
        if (fresh == 0) {
            return;
        }
        spell.applied.merge(target, bits, (a, v) -> a | v);
        Key key = new Key(p.getUUID(), target);
        while (fresh != 0 && m.isAlive()) {
            int bit = Integer.lowestOneBit(fresh);
            fresh ^= bit;
            Seal seal = this.seals.computeIfAbsent(key, k -> new Seal(this.f.eventId--));
            if ((seal.mask & bit) != 0) continue;
            seal.gold = spell.gold;
            seal.since = this.f.w.now;
            if (!seal.add(bit)) continue;
            this.seals.remove(key);
            this.f.effect(new ArcaneWorld.Flash(33, m.getBoundingBox().getCenter(), Impact.girth(m), 2, seal.mask, seal.first | seal.last << 3, spell.gold ? 2048 : 0));
            this.hit(p, m, this.source(p), b.growth.seal * spell.scale, spell, 0);
        }
    }

    private static Vec3 girth(LivingEntity m) {
        return new Vec3((double)m.getBbWidth(), (double)m.getBbHeight(), 0.0);
    }

    void clear(UUID owner) {
        this.seals.keySet().removeIf(k -> k.owner.equals(owner));
    }

    void sync(List<MageNet.Glyph> list) {
        this.seals.entrySet().removeIf(entry -> {
            LivingEntity m;
            Key key = (Key)entry.getKey();
            Seal s = (Seal)entry.getValue();
            Entity patt0$temp = this.f.level.getEntity(key.target);
            if (!(patt0$temp instanceof LivingEntity) || !(m = (LivingEntity)patt0$temp).isAlive() || m.isRemoved() || !this.f.heroes.containsKey(key.owner)) {
                return true;
            }
            list.add(new MageNet.Glyph(s.id, 32, Integer.bitCount(s.mask) - 1, s.first, this.f.w.now - s.since, 0, m.getBoundingBox().getCenter(), Impact.girth(m), 1.0f, s.mask, s.gold ? 2048 : 0));
            return false;
        });
    }

    private static final class Sample {
        final LivingEntity target;
        double excess;

        Sample(LivingEntity target) {
            this.target = target;
        }
    }

    public static final class Spell {
        final double scale;
        final boolean gold;
        boolean spent;
        final Map<UUID, Integer> applied = new HashMap<UUID, Integer>();

        Spell(double scale, boolean gold) {
            this.scale = scale;
            this.gold = gold;
        }
    }

    record Key(UUID owner, UUID target) {
    }

    static final class Seal {
        final int id;
        int mask;
        int first;
        int last;
        int since;
        boolean gold;

        Seal(int id) {
            this.id = id;
        }

        boolean add(int bit) {
            this.last = Integer.numberOfTrailingZeros(bit) + 1;
            if (this.mask == 0) {
                this.first = this.last;
            }
            this.mask |= bit;
            return Integer.bitCount(this.mask) == 3;
        }
    }
}

