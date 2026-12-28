package lancer;

import java.util.Locale;
import java.util.UUID;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.DiscardedPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Messages travel as the path of a custom payload channel, so nothing has to be registered and a peer
 * without the mod drops them silently.
 *
 * server to client
 *   p/uuid/tier/level/flags                     who is a sword master (flags: 1 wielding, 2 aura)
 *   me/tier/level/xp/need/mp/max/aura/dash/ult  own status, times in ticks
 *   a/uuid/step/seed                            attack 1-5, 6 = guard
 *   h/uuid/entity/x/y/z/step/flags              confirmed hit (flags: 1 kill, 2 counter, 4 cut)
 *   w/uuid/x/y/z/yaw/pitch/roll/seed            sword wave
 *   d/uuid/x/y/z/x/y/z/seed                     flash step
 *   u/uuid/cast/age/x/y/z/yaw/seed/demo         ultimate, repeated every ten ticks
 *   x/uuid/cast/reason                          ultimate over
 *   n/tier/level                                rank or level gained
 * client to server
 *   atk   aura   dash   ult
 */
final class Wire {
    static final String NS = "lancer";
    private Wire() {}

    static DiscardedPayload pack(Object... parts) {
        var b = new StringBuilder();
        for (Object o : parts) {
            if (!b.isEmpty()) b.append('/');
            switch (o) {
                case Float f -> b.append(String.format(Locale.ROOT, "%.3f", f));
                case Double d -> b.append(String.format(Locale.ROOT, "%.3f", d));
                case Boolean z -> b.append(z ? 1 : 0);
                default -> b.append(o.toString().toLowerCase(Locale.ROOT));
            }
        }
        return new DiscardedPayload(Identifier.fromNamespaceAndPath(NS, b.toString()));
    }
    static String[] open(CustomPacketPayload payload) {
        return payload instanceof DiscardedPayload d && d.id().getNamespace().equals(NS) ? d.id().getPath().split("/") : null;
    }
    static void to(ServerPlayer p, Object... parts) {
        if (p.connection != null && p.connection.isAcceptingMessages()) p.connection.send(new ClientboundCustomPayloadPacket(pack(parts)));
    }
    /** Everybody in the same world who could see it. */
    static void around(ServerPlayer who, double range, Object... parts) {
        var packet = new ClientboundCustomPayloadPacket(pack(parts));
        for (ServerPlayer p : ((ServerLevel) who.level()).players())
            if (p == who || p.distanceToSqr(who) < range * range) p.connection.send(packet);
    }
    static double num(String s) {
        double d = Double.parseDouble(s);
        if (!Double.isFinite(d)) throw new NumberFormatException(s);
        return d;
    }
    static UUID uuid(String s) { return UUID.fromString(s); }
}
