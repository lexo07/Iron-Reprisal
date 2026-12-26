package io.github.lexlavelock.ironreprisal.client;

import com.google.gson.*;
import com.mojang.logging.LogUtils;
import io.github.lexlavelock.ironreprisal.IronReprisal;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipFile;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.*;
import net.minecraft.server.packs.repository.*;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.world.flag.FeatureFlagSet;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/** Optional client audio. Only declared Ogg entries are visible to the game. */
@EventBusSubscriber(modid = IronReprisal.ID, value = Dist.CLIENT)
public final class LocalSounds {
  private record Source(Path archive, String folder) implements Pack.ResourcesSupplier {
    public PackResources openPrimary(PackLocationInfo info) {
      return new Bank(info, this);
    }

    public PackResources openFull(PackLocationInfo info, Pack.Metadata meta) {
      return openPrimary(info);
    }
  }

  @SubscribeEvent
  public static void add(AddPackFindersEvent e) {
    if (e.getPackType() != PackType.CLIENT_RESOURCES) return;
    Path config = FMLPaths.CONFIGDIR.get().resolve("iron_reprisal/local-audio.json");
    if (!Files.isRegularFile(config)) return;
    try {
      JsonObject options = JsonParser.parseString(Files.readString(config)).getAsJsonObject();
      if (options.has("enabled") && !options.get("enabled").getAsBoolean()) return;
      Path file = Path.of(options.get("archive").getAsString());
      String dir = options.get("folder").getAsString();
      if (!Files.isRegularFile(file) || !dir.matches("[a-zA-Z0-9_/-]+"))
        throw new IOException("Check the audio archive and folder");
      Source src = new Source(file, dir.endsWith("/") ? dir : dir + "/");
      e.addRepositorySource(
          consumer -> {
            var title = Component.literal("Iron Reprisal local sounds");
            var info =
                new PackLocationInfo(
                    "iron_reprisal/local_audio", title, PackSource.BUILT_IN, Optional.empty());
            consumer.accept(
                new Pack(
                    info,
                    src,
                    new Pack.Metadata(
                        title, PackCompatibility.COMPATIBLE, FeatureFlagSet.of(), List.of(), true),
                    new PackSelectionConfig(true, Pack.Position.TOP, true)));
          });
    } catch (IOException | RuntimeException err) {
      LogUtils.getLogger().warn("Iron Reprisal is using the built-in sounds. {}", err.getMessage());
    }
  }

  static final class Bank extends AbstractPackResources {
    private final Map<ResourceLocation, IoSupplier<InputStream>> resources = new LinkedHashMap<>();
    private ZipFile zip;
    private final JsonObject sounds = new JsonObject();

    Bank(PackLocationInfo info, Source src) {
      super(info);
      try {
        zip = new ZipFile(src.archive.toFile());
        group(src, "block", "block_", 1, 5);
        group(src, "metal", "block_", 2, 5);
        group(src, "parry", "parry_", 1, 6);
        group(src, "perfect_tool", "perfect_tool_", 1, 6);
        group(src, "perfect_shield", "perfect_shield_", 1, 5);
        group(src, "fall_parry", "fall_parry", 0, 0);
        byte[] json = sounds.toString().getBytes(StandardCharsets.UTF_8);
        resources.put(IronReprisal.key("sounds.json"), () -> new ByteArrayInputStream(json));
        LogUtils.getLogger().info("Iron Reprisal loaded {} local recordings", resources.size() - 1);
      } catch (IOException err) {
        close();
        resources.clear();
        LogUtils.getLogger().warn("Could not open local sounds", err);
      }
    }

    private void group(Source src, String name, String prefix, int first, int last) {
      var list = new JsonArray();
      for (int i = first; i <= last; i++) {
        String stem = prefix + (i == 0 ? "" : Integer.toString(i));
        var entry = zip.getEntry(src.folder + stem + ".ogg");
        if (entry == null || entry.getSize() < 4 || entry.getSize() > 8000000) continue;
        resources.put(IronReprisal.key("sounds/" + stem + ".ogg"), () -> zip.getInputStream(entry));
        list.add(IronReprisal.key(stem).toString());
      }
      if (!list.isEmpty()) {
        var group = new JsonObject();
        group.addProperty("replace", true);
        group.addProperty("subtitle", "subtitles.iron_reprisal." + name);
        group.add("sounds", list);
        sounds.add(name, group);
      }
    }

    public IoSupplier<InputStream> getRootResource(String... path) {
      return null;
    }

    public IoSupplier<InputStream> getResource(PackType type, ResourceLocation id) {
      return type == PackType.CLIENT_RESOURCES ? resources.get(id) : null;
    }

    public Set<String> getNamespaces(PackType type) {
      return type == PackType.CLIENT_RESOURCES ? Set.of(IronReprisal.ID) : Set.of();
    }

    public void listResources(PackType type, String namespace, String path, ResourceOutput sink) {
      if (type == PackType.CLIENT_RESOURCES && IronReprisal.ID.equals(namespace))
        resources.forEach(
            (k, v) -> {
              if (k.getPath().startsWith(path.isEmpty() ? "" : path + "/")) sink.accept(k, v);
            });
    }

    public void close() {
      if (zip != null)
        try {
          zip.close();
        } catch (IOException ignored) {
        }
    }
  }
}
