package io.github.lexlavelock.ironreprisal;

import com.google.gson.*;
import com.mojang.logging.LogUtils;
import java.util.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.*;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

@EventBusSubscriber(modid = "iron_reprisal")
public final class ShieldProfiles {
  public static final int MAX_COST = 500;

  public enum Weight {
    LIGHT(4, 12, 8, 36, 2, 8, .55, 2.5),
    STANDARD(6, 18, 12, 50, 3, 11, .70, 2.7),
    TOWER(7, 21, 16, 70, 4, 15, .86, 2.9);
    public final int hit, duration, cost, cooldown, stagger;
    public final float damage;
    public final double push, reach;

    Weight(
        int hit,
        int duration,
        int cost,
        int cooldown,
        float damage,
        int stagger,
        double push,
        double reach) {
      this.hit = hit;
      this.duration = duration;
      this.cost = cost;
      this.cooldown = cooldown;
      this.damage = damage;
      this.stagger = stagger;
      this.push = push;
      this.reach = reach;
    }

    public boolean tower() {
      return this == TOWER;
    }

    // The sampled clips make contact after 4 or 5 source ticks. Both views use this clock.
    public float rate() {
      return (tower() ? 5f : 4f) / hit;
    }
  }

  public enum Material {
    WOOD,
    METAL,
    STONE,
    MAGIC
  }

  public enum Grip {
    BUILTIN,
    FLAT,
    NATIVE
  }

  public record Profile(
      Weight weight,
      Material material,
      Grip grip,
      int stamina,
      int cooldown,
      float damage,
      int stagger,
      double knockback,
      double reach,
      boolean enabled) {}

  private record Rule(
      ResourceLocation id,
      ResourceLocation item,
      TagKey<Item> tag,
      int priority,
      Weight weight,
      Material material,
      Grip grip,
      Integer stamina,
      Integer cooldown,
      Float damage,
      Integer stagger,
      Double knockback,
      Double reach,
      Boolean enabled) {
    boolean matches(ItemStack stack, ResourceLocation key) {
      return item != null ? item.equals(key) : stack.is(tag);
    }
  }

  private static volatile List<Rule> rules = List.of();

  private static TagKey<Item> tag(String key) {
    return TagKey.create(Registries.ITEM, ResourceLocation.parse(key));
  }

  private static final TagKey<Item> TOWER = tag("spartanshieldsunofficial:tower_shields"),
      BASIC = tag("spartanshieldsunofficial:basic_shields");
  private static final Set<String> KEYS =
      Set.of(
          "item",
          "tag",
          "priority",
          "weight",
          "material",
          "grip",
          "stamina",
          "cooldown",
          "damage",
          "stagger",
          "knockback",
          "reach",
          "enabled");

  @SubscribeEvent
  public static void register(AddReloadListenerEvent e) {
    e.addListener(
        new SimpleJsonResourceReloadListener(new Gson(), "iron_reprisal/shields") {
          @Override
          protected void apply(
              Map<ResourceLocation, JsonElement> data,
              ResourceManager manager,
              ProfilerFiller profiler) {
            var list = new ArrayList<Rule>();
            data.forEach(
                (id, elem) -> {
                  try {
                    list.add(parse(id, elem.getAsJsonObject()));
                  } catch (RuntimeException ex) {
                    LogUtils.getLogger()
                        .warn("[Iron Reprisal] Ignoring profile {}: {}", id, ex.getMessage());
                  }
                });
            list.sort(
                Comparator.comparingInt(Rule::priority)
                    .thenComparing(r -> r.item() != null)
                    .thenComparing(r -> r.id().toString()));
            rules = List.copyOf(list);
            LogUtils.getLogger().info("[Iron Reprisal] Loaded {} shield profiles", list.size());
          }
        });
  }

  private static Rule parse(ResourceLocation id, JsonObject j) {
    for (var k : j.keySet())
      if (!KEYS.contains(k)) throw new IllegalArgumentException("unknown field " + k);
    if (j.has("item") == j.has("tag"))
      throw new IllegalArgumentException("provide exactly one item or tag");
    if (j.has("enabled") && !j.getAsJsonPrimitive("enabled").isBoolean())
      throw new IllegalArgumentException("expected a boolean");
    var damage = decimal(j, "damage", 0, 50);
    return new Rule(
        id,
        j.has("item") ? ResourceLocation.parse(j.get("item").getAsString()) : null,
        j.has("tag") ? tag(j.get("tag").getAsString()) : null,
        j.has("priority") ? integer(j, "priority", -10000, 10000) : 0,
        choice(j, "weight", Weight.class),
        choice(j, "material", Material.class),
        choice(j, "grip", Grip.class),
        integer(j, "stamina", 1, MAX_COST),
        integer(j, "cooldown", 1, 1200),
        damage == null ? null : damage.floatValue(),
        integer(j, "stagger", 0, 100),
        decimal(j, "knockback", 0, 2),
        decimal(j, "reach", .5, 6),
        j.has("enabled") ? j.get("enabled").getAsBoolean() : null);
  }

  private static <T extends Enum<T>> T choice(JsonObject j, String key, Class<T> type) {
    return j.has(key)
        ? Enum.valueOf(type, j.get(key).getAsString().toUpperCase(Locale.ROOT))
        : null;
  }

  private static Double decimal(JsonObject j, String k, double lo, double hi) {
    if (!j.has(k)) return null;
    var number = j.getAsJsonPrimitive(k);
    if (!number.isNumber()) throw new IllegalArgumentException("expected number for " + k);
    double v = number.getAsDouble();
    if (!Double.isFinite(v) || v < lo || v > hi)
      throw new IllegalArgumentException("out of range " + k);
    return v;
  }

  private static Integer integer(JsonObject j, String k, int lo, int hi) {
    var v = decimal(j, k, lo, hi);
    if (v == null) return null;
    if (v != Math.rint(v)) throw new IllegalArgumentException("expected integer for " + k);
    return v.intValue();
  }

  public static Material infer(ResourceLocation key) {
    String path = key.getPath();
    if (key.equals(ResourceLocation.withDefaultNamespace("shield"))
        || path.matches(".*(wood|oak|spruce|birch|plank|bamboo|leather|hide).*"))
      return Material.WOOD;
    if (path.matches(
        ".*(magic|arcane|mana|crystal|amethyst|enchanted|elementium|rune|runic|spectral|ethereal|ender|soul|terrasteel).*"))
      return Material.MAGIC;
    if (path.matches(".*(stone|obsidian|slate|granite|basalt|rock).*")) return Material.STONE;
    return Material.METAL;
  }

  // Read server-side tags at use time. Reload swaps a whole rule list, and an in-flight
  // bash keeps its immutable profile until recovery ends.
  public static Profile resolve(ItemStack stack) {
    ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
    String path = key.getPath();
    boolean basic = stack.is(BASIC);
    Weight w =
        stack.is(TOWER) || path.contains("tower_shield") || path.contains("greatshield")
            ? Weight.TOWER
            : basic || path.contains("buckler") ? Weight.LIGHT : Weight.STANDARD;
    Material material = infer(key);
    Grip grip = basic ? Grip.FLAT : Grip.BUILTIN;
    Integer cost = null, cd = null, stun = null;
    Double push = null, reach = null;
    Float dmg = null;
    boolean enabled = true;
    for (Rule r : rules)
      if (r.matches(stack, key)) {
        if (r.weight != null) w = r.weight;
        if (r.material != null) material = r.material;
        if (r.grip != null) grip = r.grip;
        if (r.stamina != null) cost = r.stamina;
        if (r.cooldown != null) cd = r.cooldown;
        if (r.stagger != null) stun = r.stagger;
        if (r.damage != null) dmg = r.damage;
        if (r.knockback != null) push = r.knockback;
        if (r.reach != null) reach = r.reach;
        if (r.enabled != null) enabled = r.enabled;
      }
    int recovery =
        cd != null
            ? cd
            : w == Weight.LIGHT || !ModList.get().isLoaded("spartanshieldsunofficial")
                ? w.cooldown
                : Math.max(w.cooldown, SpartanSupport.cooldown(w.tower()));
    return new Profile(
        w,
        material,
        grip,
        cost == null ? w.cost : cost,
        Math.max(w.duration, recovery),
        dmg == null ? w.damage : dmg,
        stun == null ? w.stagger : stun,
        push == null ? w.push : push,
        reach == null ? w.reach : reach,
        enabled);
  }
}
