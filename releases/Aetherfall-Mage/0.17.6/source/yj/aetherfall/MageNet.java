/*
 * Decompiled with CFR 0.152.
 */
package yj.aetherfall;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;
import yj.aetherfall.Aetherfall;

public final class MageNet {

    public record Frame(int tick, int x, int y, int z, List<Glyph> list) implements CustomPacketPayload
    {
        static final CustomPacketPayload.Type<Frame> TYPE = new CustomPacketPayload.Type(Aetherfall.at("orbits4"));
        static final StreamCodec<FriendlyByteBuf, Frame> CODEC = StreamCodec.of(Frame::write, Frame::read);

        public CustomPacketPayload.Type<Frame> type() {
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
                b.writeShort((int)Math.round((g.p.x - (double)f.x) * 128.0));
                b.writeShort((int)Math.round((g.p.y - (double)f.y) * 128.0));
                b.writeShort((int)Math.round((g.p.z - (double)f.z) * 128.0));
                b.writeShort((int)Math.round(g.dir.x * 256.0));
                b.writeShort((int)Math.round(g.dir.y * 256.0));
                b.writeShort((int)Math.round(g.dir.z * 256.0));
                b.writeShort((int)(g.size * 128.0f));
                b.writeVarInt(g.line);
                b.writeVarInt(g.whole);
            }
        }

        static Frame read(FriendlyByteBuf b) {
            int tick = b.readVarInt();
            int x = b.readInt();
            int y = b.readInt();
            int z = b.readInt();
            int n = b.readVarInt();
            if (n < 0 || n > 4096) {
                throw new IllegalArgumentException("orbits");
            }
            ArrayList<Glyph> list = new ArrayList<Glyph>(n);
            for (int k = 0; k < n; ++k) {
                int id = b.readVarInt();
                short kind = b.readUnsignedByte();
                short bits = b.readUnsignedByte();
                int age = b.readVarInt();
                int left = b.readVarInt();
                Vec3 pos = new Vec3((double)x + (double)b.readShort() / 128.0, (double)y + (double)b.readShort() / 128.0, (double)z + (double)b.readShort() / 128.0);
                Vec3 dir = new Vec3((double)b.readShort() / 256.0, (double)b.readShort() / 256.0, (double)b.readShort() / 256.0);
                list.add(new Glyph(id, kind, bits & 3, bits >> 2, age, left, pos, dir, (float)b.readUnsignedShort() / 128.0f, b.readVarInt(), b.readVarInt()));
            }
            return new Frame(tick, x, y, z, list);
        }
    }

    public record Glyph(int id, int kind, int stage, int flags, int age, int left, Vec3 p, Vec3 dir, float size, int line, int whole) {
        private final int whole;

        public boolean overloaded() {
            return (this.whole & 0x800) != 0;
        }

        public int whole() {
            return this.whole & 0x7FF;
        }
    }

    record Status(boolean mode, boolean ignore, double mana, double capacity, double regen, int charge, int[] cd, int[] total, BitSet used, String rules, String text, String retry, int next, int surge) implements CustomPacketPayload
    {
        static final CustomPacketPayload.Type<Status> TYPE = new CustomPacketPayload.Type(Aetherfall.at("sigil3"));
        static final StreamCodec<FriendlyByteBuf, Status> CODEC = StreamCodec.of((b, m) -> {
            b.writeBoolean(m.mode);
            b.writeBoolean(m.ignore);
            b.writeDouble(m.mana);
            b.writeDouble(m.capacity);
            b.writeDouble(m.regen);
            b.writeVarInt(m.charge);
            for (int k = 1; k <= 7; ++k) {
                b.writeVarInt(m.cd[k]);
                b.writeVarInt(m.total[k]);
            }
            b.writeByteArray(m.used.toByteArray());
            b.writeUtf(m.rules, 8192);
            b.writeUtf(m.text, 128);
            b.writeUtf(m.retry, 4);
            b.writeVarInt(m.next);
            b.writeVarInt(m.surge);
        }, b -> {
            boolean mode = b.readBoolean();
            boolean ignore = b.readBoolean();
            double mana = b.readDouble();
            double capacity = b.readDouble();
            double regen = b.readDouble();
            int charge = b.readVarInt();
            int[] cd = new int[8];
            int[] total = new int[8];
            for (int k = 1; k <= 7; ++k) {
                cd[k] = b.readVarInt();
                total[k] = b.readVarInt();
            }
            return new Status(mode, ignore, mana, capacity, regen, charge, cd, total, BitSet.valueOf(b.readByteArray(200)), b.readUtf(8192), b.readUtf(128), b.readUtf(4), b.readVarInt(), b.readVarInt());
        });

        public CustomPacketPayload.Type<Status> type() {
            return TYPE;
        }
    }

    record Ranks(boolean open, String values, String note, double stored, boolean locked) implements CustomPacketPayload
    {
        static final CustomPacketPayload.Type<Ranks> TYPE = new CustomPacketPayload.Type(Aetherfall.at("mage_ranks"));
        static final StreamCodec<FriendlyByteBuf, Ranks> CODEC = StreamCodec.of((b, r) -> {
            b.writeBoolean(r.open);
            b.writeUtf(r.values);
            b.writeUtf(r.note);
            b.writeDouble(r.stored);
            b.writeBoolean(r.locked);
        }, b -> new Ranks(b.readBoolean(), b.readUtf(), b.readUtf(), b.readDouble(), b.readBoolean()));

        public CustomPacketPayload.Type<Ranks> type() {
            return TYPE;
        }
    }

    record Input(String code) implements CustomPacketPayload
    {
        static final CustomPacketPayload.Type<Input> TYPE = new CustomPacketPayload.Type(Aetherfall.at("chant"));
        static final StreamCodec<FriendlyByteBuf, Input> CODEC = StreamCodec.of((b, m) -> b.writeUtf(m.code, 4), b -> new Input(b.readUtf(4)));

        public CustomPacketPayload.Type<Input> type() {
            return TYPE;
        }
    }
}

