package lancer;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.MetadataSectionType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.repository.RepositorySource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.world.flag.FeatureFlagSet;

/** Icons, item models and key names, offered to the client as an always-on resource pack read from this jar. */
public final class Shelf {
    private Shelf() {}
    private static final List<String> FILES = List.of("items/sword_4.json","models/item/sword_4.json","textures/item/sword_4.png","items/sword_1.json", "items/sword_2.json", "items/sword_3.json", "models/item/sword_1.json", "models/item/sword_2.json", "models/item/sword_3.json", "textures/item/sword_1.png", "textures/item/sword_2.png", "textures/item/sword_3.png", "lang/en_us.json", "lang/ko_kr.json", "textures/gui/crest0.png", "textures/gui/crest1.png", "textures/gui/crest2.png", "textures/gui/crest3.png", "textures/gui/crest4.png", "textures/gui/crest5.png", "textures/gui/crest6.png");

    public static void attach(PackRepository r) {
        try {
            Field f = PackRepository.class.getDeclaredField("sources"); f.setAccessible(true);
            @SuppressWarnings("unchecked") var old = (Set<RepositorySource>) f.get(r);
            if (old.stream().noneMatch(s -> s.getClass().getName().equals("net.minecraft.client.resources.ClientPackSource"))) return;
            var all = new LinkedHashSet<>(old); all.add(out -> out.accept(pack())); f.set(r, all);
        } catch (ReflectiveOperationException | RuntimeException e) { System.err.println("[Lancer] item icons unavailable: " + e); }
    }
    private static Pack pack() {
        var info = new PackLocationInfo("lancer", Component.literal("Red Sun Lancer"), PackSource.BUILT_IN, Optional.empty());
        var in = new Jar(info);
        return new Pack(info, new Pack.ResourcesSupplier() {
            @Override public PackResources openPrimary(PackLocationInfo i) { return in; }
            @Override public PackResources openFull(PackLocationInfo i, Pack.Metadata m) { return in; }
        }, new Pack.Metadata(Component.literal("창신 아이콘"), PackCompatibility.COMPATIBLE, FeatureFlagSet.of(), List.of()), new PackSelectionConfig(true, Pack.Position.TOP, false));
    }
    private record Jar(PackLocationInfo location) implements PackResources {
        private static IoSupplier<InputStream> open(String path) {
            String full = "/assets/lancer/" + path;
            return Shelf.class.getResource(full) == null ? null : () -> { InputStream s = Shelf.class.getResourceAsStream(full); if (s == null) throw new IOException(full); return s; };
        }
        @Override public IoSupplier<InputStream> getRootResource(String... path) {
            return path.length == 1 && path[0].equals("pack.mcmeta") ? () -> new java.io.ByteArrayInputStream("{\"pack\":{\"description\":\"Red Sun Lancer\",\"pack_format\":1}}".getBytes(StandardCharsets.UTF_8)) : null;
        }
        @Override public IoSupplier<InputStream> getResource(PackType type, Identifier id) { return type == PackType.CLIENT_RESOURCES && id.getNamespace().equals("lancer") && FILES.contains(id.getPath()) ? open(id.getPath()) : null; }
        @Override public void listResources(PackType type, String namespace, String directory, ResourceOutput out) {
            if (type != PackType.CLIENT_RESOURCES || !namespace.equals("lancer")) return;
            for (String f : FILES) if (f.startsWith(directory + "/")) out.accept(Identifier.fromNamespaceAndPath(namespace, f), open(f));
        }
        @Override public Set<String> getNamespaces(PackType type) { return type == PackType.CLIENT_RESOURCES ? Set.of("lancer") : Set.of(); }
        @Override public <T> T getMetadataSection(MetadataSectionType<T> type) { return null; }
        @Override public void close() {}
    }
}
