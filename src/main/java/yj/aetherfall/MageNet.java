package yj.aetherfall;

import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** Client sends a four-character intent, never coordinates, power, targets, mana or cooldowns. */
public final class MageNet {
  record Input(String code) implements CustomPacketPayload {
    static final Type<Input> TYPE = new Type<>(Aetherfall.at("chant"));
    static final StreamCodec<FriendlyByteBuf, Input> CODEC =
        StreamCodec.of((b, m) -> b.writeUtf(m.code, 4), b -> new Input(b.readUtf(4)));

    public Type<Input> type() {
      return TYPE;
    }
  }

  // This is sent on demand only. Displayed ranks are data, never client-supplied balances.
  record Ranks(boolean open, String values, String note, double stored, boolean locked)
      implements CustomPacketPayload {
    static final Type<Ranks> TYPE = new Type<>(Aetherfall.at("mage_ranks"));
    static final StreamCodec<FriendlyByteBuf,Ranks> CODEC = StreamCodec.of(
        (b,r) -> {
          b.writeBoolean(r.open); b.writeUtf(r.values); b.writeUtf(r.note); b.writeDouble(r.stored);
          b.writeBoolean(r.locked);
        }, b -> new Ranks(b.readBoolean(),b.readUtf(),b.readUtf(),b.readDouble(),b.readBoolean()));
    public Type<Ranks> type(){return TYPE;}
  }

  record Status(
      boolean mode,
      boolean ignore,
      double mana, double capacity, double regen,
      int charge,
      int[] cd,
      int[] total,
      BitSet used,
      String rules,
      String text,
      String retry,
      int next,
      int surge)
      implements CustomPacketPayload {
    static final Type<Status> TYPE = new Type<>(Aetherfall.at("sigil3"));
    static final StreamCodec<FriendlyByteBuf, Status> CODEC =
        StreamCodec.of(
            (b, m) -> {
              b.writeBoolean(m.mode);
              b.writeBoolean(m.ignore);
              b.writeDouble(m.mana);
              b.writeDouble(m.capacity);
              b.writeDouble(m.regen);
              b.writeVarInt(m.charge);
              for (int k = 1; k <= 7; k++) {
                b.writeVarInt(m.cd[k]);
                b.writeVarInt(m.total[k]);
              }
              b.writeByteArray(m.used.toByteArray());
              b.writeUtf(m.rules, 8192);
              b.writeUtf(m.text, 128);
              b.writeUtf(m.retry, 4);
              b.writeVarInt(m.next);
              b.writeVarInt(m.surge);
            },
            b -> {
              boolean mode = b.readBoolean(), ignore = b.readBoolean();
              double mana = b.readDouble(), capacity = b.readDouble(), regen = b.readDouble();
              int charge = b.readVarInt();
              int[] cd = new int[8], total = new int[8];
              for (int k = 1; k <= 7; k++) {
                cd[k] = b.readVarInt();
                total[k] = b.readVarInt();
              }
              return new Status(
                  mode,
                  ignore,
                  mana, capacity, regen,
                  charge,
                  cd,
                  total,
                  BitSet.valueOf(b.readByteArray(200)),
                  b.readUtf(8192),
                  b.readUtf(128),
                  b.readUtf(4),
                  b.readVarInt(),
                  b.readVarInt());
            });

    public Type<Status> type() {
      return TYPE;
    }
  }

  // Stable IDs allow interpolation, trail reconstruction and an immediate clean cut on teleport.
  // "line" is the Grimoire.index of the steps that led to this object, 0 where none applies,
  // "whole" that of the entire chant it belongs to. Kind 31 is the one body of a long chant: p is its
  // place, dir the way it was thrown, size how far, stage the number of steps reached less one.
  public record Glyph(
      int id,
      int kind,
      int stage,
      int flags,
      int age,
      int left,
      Vec3 p,
      Vec3 dir,
      float size,
      int line,
      int whole) {
    // The high bit is transport metadata. Figure and Lineage see their original chant ID.
    public boolean overloaded() { return (whole & 2048) != 0; }
    public int whole() { return whole & 2047; }
  }

  public record Frame(int tick, int x, int y, int z, List<Glyph> list)
      implements CustomPacketPayload {
    static final Type<Frame> TYPE = new Type<>(Aetherfall.at("orbits4"));
    static final StreamCodec<FriendlyByteBuf, Frame> CODEC =
        StreamCodec.of(Frame::write, Frame::read);

    public Type<Frame> type() {
      return TYPE;
    }

    static void write(FriendlyByteBuf b, Frame f) {
      b.writeVarInt(f.tick);
      b.writeInt(f.x);
      b.writeInt(f.y);
      b.writeInt(f.z);
      b.writeVarInt(f.list.size());
      for (Glyph g : f.list) {
        b.writeVarInt(g.id);
        b.writeByte(g.kind);
        b.writeByte(g.stage | g.flags << 2);
        b.writeVarInt(g.age);
        b.writeVarInt(g.left);
        b.writeShort((int) Math.round((g.p.x - f.x) * 128));
        b.writeShort((int) Math.round((g.p.y - f.y) * 128));
        b.writeShort((int) Math.round((g.p.z - f.z) * 128));
        b.writeShort((int) Math.round(g.dir.x * 256));
        b.writeShort((int) Math.round(g.dir.y * 256));
        b.writeShort((int) Math.round(g.dir.z * 256));
        b.writeShort((int) (g.size * 128));
        b.writeVarInt(g.line);
        b.writeVarInt(g.whole);
      }
    }

    static Frame read(FriendlyByteBuf b) {
      int tick = b.readVarInt(),
          x = b.readInt(),
          y = b.readInt(),
          z = b.readInt(),
          n = b.readVarInt();
      if (n < 0 || n > 4096) throw new IllegalArgumentException("orbits");
      List<Glyph> list = new ArrayList<>(n);
      for (int k = 0; k < n; k++) {
        int id = b.readVarInt(),
            kind = b.readUnsignedByte(),
            bits = b.readUnsignedByte(),
            age = b.readVarInt(),
            left = b.readVarInt();
        Vec3 pos =
            new Vec3(x + b.readShort() / 128., y + b.readShort() / 128., z + b.readShort() / 128.);
        Vec3 dir = new Vec3(b.readShort() / 256., b.readShort() / 256., b.readShort() / 256.);
        list.add(
            new Glyph(
                id,
                kind,
                bits & 3,
                bits >> 2,
                age,
                left,
                pos,
                dir,
                b.readUnsignedShort() / 128f,
                b.readVarInt(),
                b.readVarInt()));
      }
      return new Frame(tick, x, y, z, list);
    }
  }
}
