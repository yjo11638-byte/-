package yj.aetherfall;

import static yj.aetherfall.ArcaneWorld.*;
import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;

/** One ledger per dimension. Direct casts, echoes and Genesis use the same resolution order. */
public final class Impact {
  private final Battlefield f;
  Impact(Battlefield f) { this.f = f; }

  public static final class Spell {
    final double scale;
    final boolean gold;
    boolean spent;
    // A sustained field may touch the same target on every tick.
    final Map<UUID,Integer> applied = new HashMap<>();
    Spell(double scale, boolean gold) { this.scale = scale; this.gold = gold; }
  }

  private static final class Sample {
    final LivingEntity target;
    double excess;
    Sample(LivingEntity target) { this.target = target; }
  }
  private static final ThreadLocal<Sample> ACTIVE = new ThreadLocal<>();
  public static void observe(LivingEntity target, float overflow) {
    var s = ACTIVE.get();
    if (s != null && target == s.target) s.excess = overflow;
  }

  DamageSource source(ServerPlayer p) {
    return new DamageSource(f.level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE)
        .getOrThrow(Battlefield.TYPE), p);
  }

  /** The skill whose returned damage is being dealt: 2 or 6. It only chooses the look of the number. */
  static int returning;

  /** What comes back out of a singularity or a stillness is exactly a share of the health that was lost before. */
  boolean burst(ServerPlayer p, LivingEntity m, double lost, Spell spell, int skill) {
    returning = skill;
    return hit(p, m, new DamageSource(f.level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(Battlefield.WOUND), p), lost, spell, 0);
  }

  private static boolean enemy(LivingEntity m) {
    return m instanceof Enemy || m.entityTags().contains("afBoss");
  }

  boolean hit(ServerPlayer p, LivingEntity m, DamageSource source, double amount, Spell spell, int bits) {
    if (p == null || !p.isAlive() || p.level() != f.level || !m.isAlive() || m.isInvulnerable() || m.isAlliedTo(p)
        || !(amount > 0) || ACTIVE.get() != null) return false;
    var b = Mage.books.get(p.getUUID());
    if (b == null || !enemy(m))
      return m.hurtServer(f.level,source,(float)Math.min(Float.MAX_VALUE,amount));
    var g = b.growth;
    boolean direct = bits != 0;
    boolean claim = direct && !spell.spent && g.ratio > 0;
    double reserve = claim ? g.stored : 0;
    if (claim) g.stored = 0;
    boolean confirmed = false;
    try {
      double rest = deal(p,m,source,amount + reserve);
      if (rest < 0) return false;
      confirmed = true;
      if (direct) spell.spent = true;
      if (rest > 0 && g.ratio > 0) transfer(p,m,g,rest,spell.gold);
      if (direct && g.seal > 0 && m.isAlive()) mark(p,m,spell,bits);
      return true;
    } finally {
      if (!confirmed && claim) g.stored += reserve;
    }
  }

  // -1 means the attack was rejected. Zero includes a surviving target and exact lethal damage.
  private double deal(ServerPlayer p, LivingEntity m, DamageSource src, double amount) {
    boolean eligible=Battlefield.combatant(m);
    boolean elite=m.entityTags().contains("afBoss") || m.getMaxHealth()>=150;
    double hp = m.getHealth() + m.getAbsorptionAmount();
    float input = (float)Math.min(Float.MAX_VALUE,amount);
    if (!(input > 0)) return -1;
    Sample sample = new Sample(m);
    ACTIVE.set(sample);
    try {
      if (!m.hurtServer(f.level,src,input) || hp <= m.getHealth()+m.getAbsorptionAmount()) return -1;
    } finally {
      ACTIVE.remove();
    }
    if(eligible && m.isDeadOrDying()) MageRanks.reward(p,elite);
    f.combatUntil.put(p.getUUID(), f.w.now + 100);
    if (f.w.striking != null) f.effect(f.w.striking.mark(m.getBoundingBox().getCenter()));
    return m.isAlive() ? 0 : Math.max(0, Math.min(sample.excess, Math.min(amount, input) - hp));
  }

  // Only the unspent remainder moves, once, to the nearest valid enemy. No second power multiplier.
  private void transfer(ServerPlayer p, LivingEntity from, Growth g, double rest, boolean gold) {
    Set<UUID> seen = new HashSet<>();
    seen.add(from.getUUID());
    DamageSource src = source(p);
    int hop = 0;
    while (rest > 0) {
      double packet = rest * g.ratio;
      if (!(packet > 0)) return;
      Vec3 start = from.getBoundingBox().getCenter();
      var targets = f.enemies(around(start,12)).stream()
          .filter(b -> !seen.contains(b.id()) && b.center().distanceToSqr(start) <= 144)
          .sorted(Comparator.comparingDouble((Body b) -> b.center().distanceToSqr(start)).thenComparing(Body::id)).toList();
      LivingEntity next = null;
      for (Body body : targets) {
        if (!(f.level.getEntity(body.id()) instanceof LivingEntity target) || !target.isAlive()
            || target.isAlliedTo(p) || !seen.add(body.id())) continue;
        double remainder = deal(p,target,src,packet);
        if (remainder < 0) continue;
        f.effect(new Flash(34, start, body.center().subtract(start), 0, 0, Math.min(3, hop++), gold ? 2048 : 0));
        if (f.w.striking == null) f.effect(new Flash(20, body.center(), UP, 0, 0, 0, gold ? 2048 : 0));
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

  record Key(UUID owner, UUID target) {}
  static final class Seal {
    final int id;
    int mask, first, last, since;   // the skills that left the first and the newest mark, and when
    boolean gold;
    Seal(int id) { this.id=id; }
    boolean add(int bit) {
      last = Integer.numberOfTrailingZeros(bit) + 1;
      if (mask == 0) first = last;
      mask |= bit;
      return Integer.bitCount(mask) == 3;
    }
  }
  final Map<Key,Seal> seals = new HashMap<>();

  void mark(ServerPlayer p, LivingEntity m, Spell spell, int bits) {
    if (p == null || !p.isAlive() || !m.isAlive() || !enemy(m) || m.isAlliedTo(p)) return;
    var b = Mage.books.get(p.getUUID());
    if (b == null || b.growth.seal == 0) return;
    UUID target=m.getUUID();
    int fresh = bits & ~spell.applied.getOrDefault(target,0);
    if (fresh == 0) return;
    spell.applied.merge(target,bits,(a,v) -> a|v);
    Key key = new Key(p.getUUID(),target);
    while (fresh != 0 && m.isAlive()) {
      int bit = Integer.lowestOneBit(fresh);
      fresh ^= bit;
      var seal = seals.computeIfAbsent(key, k -> new Seal(f.eventId--));
      if ((seal.mask & bit) != 0) continue;
      seal.gold = spell.gold;
      seal.since = f.w.now;
      if (!seal.add(bit)) continue;
      seals.remove(key);
      // The 7-bit spell set uses line, never the visual chant ID.
      f.effect(new Flash(33,m.getBoundingBox().getCenter(),girth(m),2,seal.mask,seal.first|seal.last<<3,spell.gold?2048:0));
      hit(p,m,source(p),b.growth.seal * spell.scale,spell,0);
    }
  }

  /** Width and height of the target, so that the drawing fits around it. */
  private static Vec3 girth(LivingEntity m) { return new Vec3(m.getBbWidth(), m.getBbHeight(), 0); }

  void clear(UUID owner) { seals.keySet().removeIf(k -> k.owner.equals(owner)); }
  void sync(List<MageNet.Glyph> list) {
    seals.entrySet().removeIf(entry -> {
      var key = entry.getKey();
      var s = entry.getValue();
      if (!(f.level.getEntity(key.target) instanceof LivingEntity m) || !m.isAlive()
          || m.isRemoved() || !f.heroes.containsKey(key.owner)) return true;
      list.add(new MageNet.Glyph(s.id,32,Integer.bitCount(s.mask)-1,s.first,f.w.now-s.since,0,
          m.getBoundingBox().getCenter(),girth(m),1,s.mask,s.gold?2048:0));
      return false;
    });
  }
}
