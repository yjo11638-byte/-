package yj.aetherfall;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;

/** Who the people of the towns are to look at and to listen to. The figures themselves are made in Blender (art/folk.py). */
public final class Folk {
   /** One figure: sex is f, m, or g and b for children; hold is what the right hand does; name is empty for those who are many. */
   record One(String id, int town, char sex, String hold, String name) {
   }

   static final Map<String, One> ALL = new LinkedHashMap<>();
   static final Map<String, One> NAMED = new HashMap<>();
   private static final List<List<One>> PLAIN = new ArrayList<>();

   static {
      for (int i = 0; i < 7; i++) {
         PLAIN.add(new ArrayList<>());
      }
      try (BufferedReader in = new BufferedReader(new InputStreamReader(Folk.class.getResourceAsStream("/assets/aetherfall/folk/people.txt"), StandardCharsets.UTF_8))) {
         for (String line; (line = in.readLine()) != null;) {
            String[] part = line.split(" ", 5);
            One one = new One(part[0], Integer.parseInt(part[1]), part[2].charAt(0), part[3], part.length > 4 ? part[4] : "");
            ALL.put(one.id, one);
            if (one.name.isEmpty()) {
               PLAIN.get(one.town).add(one);
            } else {
               NAMED.put(one.name, one);
            }
         }
      } catch (IOException failure) {
         throw new IllegalStateException("people of the towns", failure);
      }
   }

   private Folk() {
   }

   static void start() {
      EntityTrackingEvents.START_TRACKING.register((entity, player) -> {
         if (entity instanceof Villager who && who.entityTags().contains("afTown")) {
            Aetherfall.send(player, new Face(who.getId(), look(who).id));
         }
      });
   }

   /** Tells a client which figure stands for someone of a town: tags and towns are not known there. */
   record Face(int entity, String look) implements CustomPacketPayload {
      static final CustomPacketPayload.Type<Face> TYPE = new CustomPacketPayload.Type<>(Aetherfall.at("face"));
      static final StreamCodec<FriendlyByteBuf, Face> CODEC = StreamCodec.of((buf, m) -> {
         buf.writeVarInt(m.entity);
         buf.writeUtf(m.look, 32);
      }, buf -> new Face(buf.readVarInt(), buf.readUtf(32)));

      @Override
      public CustomPacketPayload.Type<Face> type() {
         return TYPE;
      }
   }

   private static int dice(UUID who, int salt) {
      long h = (who.getMostSignificantBits() ^ who.getLeastSignificantBits() * 31) + salt * 0x9E3779B97F4A7C15L;
      h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
      h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
      return (int)((h ^ h >>> 31) >>> 33);
   }

   /** Someone without a name; now and then a guest from another town. */
   static One plain(UUID who, int town) {
      List<One> home = PLAIN.get(dice(who, 1) % 5 == 0 ? dice(who, 2) % PLAIN.size() : town);
      return home.get(dice(who, 3) % home.size());
   }

   static One named(LivingEntity who) {
      return who.hasCustomName() ? NAMED.get(who.getCustomName().getString()) : null;
   }

   /** As the server sees it. */
   static One look(AbstractVillager who) {
      One one = named(who);
      if (one != null) {
         return one;
      }
      if (who instanceof Villager villager && who.entityTags().contains("afTown")) {
         BlockPos at = who.blockPosition();
         Towns.Site site = Towns.within(at.getX(), at.getZ());
         double best = Double.MAX_VALUE;
         for (Towns.Site other : site == null ? Towns.sites() : new Towns.Site[0]) {
            double apart = other.town() < 7 ? other.apart(at.getX(), at.getZ()) : Double.MAX_VALUE;
            if (apart < best) {
               best = apart;
               site = other;
            }
         }
         return plain(who.getUUID(), site == null || site.town() > 6 ? 0 : site.town());
      }
      return stranger(who);
   }

   /** The people of ordinary villages: their trade can still be told from their clothes. */
   static One stranger(AbstractVillager who) {
      if (!(who instanceof Villager villager)) {
         return ALL.get("jamil");
      }
      VillagerData data = villager.getVillagerData();
      String id = switch (data.profession().unwrapKey().map(key -> key.identifier().getPath()).orElse("")) {
         case "farmer" -> "luminar_b";
         case "fisherman" -> "niko";
         case "fletcher" -> "teo";
         case "leatherworker" -> "brit";
         case "weaponsmith" -> "rodan";
         case "armorer" -> "greta";
         case "toolsmith" -> "hagen";
         case "mason" -> "bolin";
         case "butcher" -> "hanna";
         case "cleric" -> "fiona";
         case "cartographer" -> "nadia";
         case "librarian" -> "luminar_c";
         case "shepherd" -> "lily";
         default -> null;
      };
      if (id != null) {
         return ALL.get(id);
      }
      return plain(who.getUUID(), switch (data.type().unwrapKey().map(key -> key.identifier().getPath()).orElse("")) {
         case "snow", "taiga" -> 1;
         case "jungle", "swamp" -> 2;
         case "desert", "savanna" -> 3;
         default -> 0;
      });
   }

   // ---- voices ----------------------------------------------------------------------------------------------------

   static String tongue(One one) {
      return "folk." + (one.sex == 'm' || one.sex == 'b' ? "man" : "woman");
   }

   static float pitch(One one, float own) {
      return own * (one.sex == 'g' || one.sex == 'b' ? 1.35F : 1);
   }

   public static SoundEvent voice(AbstractVillager who) {
      return Aetherfall.sound(tongue(look(who)));
   }

   public static SoundEvent word(boolean yes) {
      return Aetherfall.sound(yes ? "folk.yes" : "folk.no");
   }

   static void hum(AbstractVillager who, float loud) {
      One one = look(who);
      who.playSound(Aetherfall.sound(tongue(one)), loud, pitch(one, who.getVoicePitch()));
   }
}
