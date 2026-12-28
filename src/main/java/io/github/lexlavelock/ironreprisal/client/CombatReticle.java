package io.github.lexlavelock.ironreprisal.client;

import io.github.lexlavelock.ironreprisal.*;
import io.github.lexlavelock.ironreprisal.GuardNetwork.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;

@EventBusSubscriber(modid = IronReprisal.ID, value = Dist.CLIENT)
public final class CombatReticle {
  static final int WHITE = 0xffffff;
  static final int BASE_OPACITY = 126;
  private static final boolean PARCOOL = ModList.get().isLoaded("parcool");
  private static final ResourceLocation WINDUP =
      ResourceLocation.fromNamespaceAndPath("hackersandslashers", "player_parry");
  private static final WindupSound warning = new WindupSound();
  private static LocalPlayer owner;
  private static Meter meter = new Meter(100, 3, 0);
  private static int blockedUntil, flashUntil, combatUntil, duration;
  private static Cue flash;
  private static SwingGuide guide;
  private static String rangeText = "";
  private static boolean releaseShield;
  private static final ReticleMotion motion = new ReticleMotion();
  private static Item mainItem, offItem;
  private static float aim, previousAim;
  private static int slot, leaving;
  private static int heldSince = -1;
  private static float releasedPulse;
  private static int releasedAt;
  private static final Fade bars = new Fade(), pointer = new Fade();
  private static int awakeUntil;

  private static void bind(LocalPlayer p) {
    if (owner == p) return;
    AttackGlint.clear();
    ShotPreview.reset();
    warning.reset();
    owner = p;
    meter = new Meter(100, 3, 0);
    clearGuide();
    flash = null;
    heldSince = -1;
    releaseShield = false;
    blockedUntil = flashUntil = combatUntil = 0;
    bars.reset();
    pointer.reset();
    awakeUntil = p == null ? 0 : p.tickCount + 80;
  }

  // The bridge uses the parry sample on the hostile channel for mob anticipation.
  // Filter after network delivery so each player has their own volume and cooldown.
  @SubscribeEvent(priority = EventPriority.LOWEST)
  public static void windupSound(PlayLevelSoundEvent.AtPosition e) {
    if (!e.getLevel().isClientSide || e.getSource() != SoundSource.HOSTILE
        || e.getSound() == null || !WINDUP.equals(e.getSound().value().getLocation())
        || e.getNewVolume() <= 0) return;
    float gain = warning.gain(e.getLevel().getGameTime(), SightOptions.warningVolume.get());
    if (gain == 0) e.setCanceled(true);
    else e.setNewVolume(e.getNewVolume() * gain);
  }

  public static void sync(Meter next) {
    bind(Minecraft.getInstance().player);
    if (owner == null) return;
    meter = next;
    blockedUntil = owner.tickCount + next.lockTicks();
  }

  static void impact(Cue cue) {
    bind(Minecraft.getInstance().player);
    if (owner == null || cue == Cue.RAISE || cue == Cue.LOWER || cue == Cue.REJECT) return;
    // One sweep may touch several targets. A nonlethal hit in the same tick mustn't mask a kill.
    if (cue == Cue.HIT && flash == Cue.KILL && flashUntil - duration == owner.tickCount) return;
    flash = cue;
    duration = cue == Cue.KILL ? 12 : cue == Cue.HIT ? 6 : 8;
    flashUntil = owner.tickCount + duration;
    combatUntil = owner.tickCount + 600;
    awakeUntil = owner.tickCount + 80;
    // A surprise hit after the idle fade should still get its full first frame.
    bars.reset();
    pointer.reset();
    if (cue == Cue.BREAK) releaseShield = Hands.guardKeyDown();
  }

  private static boolean broken() {
    return meter.blocks() == 0 || meter.stamina() == 0 || owner.tickCount < blockedUntil;
  }

  @SubscribeEvent
  public static void shield(LivingEntityUseItemEvent.Start e) {
    if (e.getEntity() instanceof LocalPlayer p && p == owner && Loadout.shield(e.getItem())
        && (broken() || releaseShield && Hands.guardKeyDown())) e.setCanceled(true);
  }

  @SubscribeEvent(priority = EventPriority.LOWEST)
  public static void attack(InputEvent.InteractionKeyMappingTriggered e) {
    MeleeAim.attack(e);
  }

  @SubscribeEvent
  public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
    bind(null);
  }

  private static void clearGuide() {
    guide = null;
    heldSince = leaving = -1;
    releasedPulse = 0;
    aim = previousAim = 0;
    mainItem = offItem = null;
    motion.reset();
  }

  private static boolean visible(Minecraft mc) {
    return owner != null && owner.isAlive() && !owner.isSpectator() && !owner.isScoping()
        && !mc.options.hideGui && !mc.getDebugOverlay().showDebugScreen()
        && mc.getCameraEntity() == owner && !mc.options.getCameraType().isMirrored()
        && mc.screen == null;
  }

  static boolean bow(ItemStack stack) {
    if (stack.isEmpty()) return false;
    if (stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem
        || stack.is(Tags.Items.TOOLS_BOW) || stack.is(Tags.Items.TOOLS_CROSSBOW)) return true;
    UseAnim use = stack.getUseAnimation();
    return use == UseAnim.BOW || use == UseAnim.CROSSBOW;
  }

  // An idle offhand bow shouldn't suppress a sword. A loaded crossbow already has a shot guide.
  private static boolean ranged(LocalPlayer player) {
    ItemStack main = player.getMainHandItem(), off = player.getOffhandItem();
    return bow(main) || (bow(off) && (main.isEmpty() || CrossbowItem.isCharged(off)
        || player.isUsingItem() && player.getUsedItemHand() == InteractionHand.OFF_HAND));
  }

  @SubscribeEvent(priority = EventPriority.LOWEST)
  public static void tick(ClientTickEvent.Post e) {
    var mc = Minecraft.getInstance();
    bind(mc.player);
    AttackGlint.prune(mc.level);
    if (owner == null) return;
    if (!Hands.guardKeyDown()) releaseShield = false;
    if (!visible(mc) || !SightOptions.enabled.get() || Hands.usingAbility(owner) || ranged(owner)) {
      clearGuide();
      return;
    }
    if (!MeleeAim.melee(owner)) {
      // Don't flash the vanilla plus for a single scroll step across a block.
      if (leaving < 0) leaving = owner.tickCount;
      if (owner.tickCount - leaving >= 2) clearGuide();
      return;
    }
    if (owner.swinging || mc.hitResult instanceof EntityHitResult ||
        mc.gameMode != null && mc.gameMode.isDestroying())
      combatUntil = Math.max(combatUntil, owner.tickCount + 160);
    if (owner.getMainHandItem().isEmpty() &&
        (!SightOptions.hands.get() || owner.tickCount >= combatUntil)) {
      clearGuide();
      return;
    }
    var main = owner.getMainHandItem().getItem();
    var off = owner.getOffhandItem().getItem();
    boolean swapped = guide == null || owner.getInventory().selected != slot
        || mainItem != main || offItem != off || leaving >= 0;
    slot = owner.getInventory().selected;
    mainItem = main;
    offItem = off;
    leaving = -1;
    SwingGuide current = MeleeAim.sample(owner);
    var window = mc.getWindow();
    motion.tick(owner.tickCount, current.span(window.getGuiScaledWidth(), window.getGuiScaledHeight(),
        mc.options.fov().get(), SightOptions.scale.get()), current.ready());
    boolean waiting = !Hands.raised() && (current.charging()
        || (mc.options.keyAttack.isDown() && current.ready() < 1));
    if (swapped) {
      heldSince = -1;
      releasedPulse = 0;
    }
    if (!waiting && heldSince >= 0) {
      releasedPulse = pulse(owner.tickCount, 0);
      releasedAt = owner.tickCount;
      heldSince = -1;
    } else if (waiting && heldSince < 0) heldSince = owner.tickCount;
    previousAim = aim;
    aim += ((current.target() ? 1f : 0f) - aim) * .35f;
    if (swapped || owner.swinging || current.charging() || current.target()
        || Hands.raised())
      awakeUntil = owner.tickCount + 80;
    if (swapped || current.target() || current.charging() || Hands.raised())
      combatUntil = Math.max(combatUntil, owner.tickCount + 160);
    bars.show(owner.tickCount < awakeUntil);
    pointer.show(owner.tickCount < combatUntil);
    if (!SightOptions.reach.get()) rangeText = "";
    else if (rangeText.isEmpty() || guide == null || guide.reach() != current.reach())
      rangeText = java.math.BigDecimal.valueOf(current.reach()).setScale(2,
          java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    guide = current;
  }

  private static final class Fade {
    private float from, to;
    private long changed;

    void reset() {
      from = to = 1;
    }

    void show(boolean visible) {
      float next = visible ? 1 : 0;
      if (next == to) return;
      from = value();
      to = next;
      changed = net.minecraft.Util.getMillis();
    }

    float value() {
      if (from == to) return to;
      float elapsed = net.minecraft.Util.getMillis() - changed;
      return Mth.lerp(Math.clamp(elapsed / (to == 0 ? 320 : 150), 0f, 1f), from, to);
    }
  }

  // A weapon can play the block animation without being an equipped shield.
  private static boolean shieldItem(ItemStack stack) {
    return !stack.isEmpty() && (stack.getItem() instanceof ShieldItem
        || stack.canPerformAction(ItemAbilities.SHIELD_BLOCK));
  }

  @SubscribeEvent(priority = EventPriority.LOW)
  public static void render(RenderGuiLayerEvent.Pre e) {
    if (!e.getName().equals(VanillaGuiLayers.CROSSHAIR)) return;
    var mc = Minecraft.getInstance();
    if (mc.player != owner || !visible(mc) || !SightOptions.enabled.get()) return;
    // The vanilla crosshair would otherwise return as soon as item use starts.
    // ShotPreview renders in world space and stays independent of this HUD layer.
    if (ranged(owner)) {
      e.setCanceled(true);
      return;
    }
    if (Hands.usingAbility(owner)) return;
    var g = e.getGuiGraphics();
    int x = g.guiWidth() / 2, y = g.guiHeight() / 2;
    boolean up = Hands.raised();
    float visibility = up || broken() ? 1 : bars.value();
    boolean points = SightOptions.guard.get()
        && (shieldItem(owner.getOffhandItem()) || shieldItem(owner.getMainHandItem()));
    boolean stamina = SightOptions.guard.get() && !PARCOOL && up && meter.stamina() < 100;
    if (guide != null || up) {
      e.setCanceled(true);
      float partial = Mth.clamp(mc.getTimer().getGameTimeDeltaPartialTick(true), 0, 1);
      float handoff = leaving < 0 ? 1 : Mth.clamp(1 - (owner.tickCount - leaving + partial) / 2, 0, 1);
      visibility *= handoff;
      float flashWeight = SightOptions.feedback.get() && owner.tickCount < flashUntil
          ? Mth.sqrt((flashUntil - owner.tickCount - partial) / duration) : 0;
      boolean strike = flashWeight > 0 && (flash == Cue.HIT || flash == Cue.KILL || flash == Cue.HURT);
      // Only damage uses color. A guard or parry brightens the same white strokes.
      int tint = strike ? lerpWhite(flash == Cue.KILL ? 0xe11b1b : 0x8c1a14, flashWeight) : WHITE;
      boolean aimed = guide != null && guide.target();
      float focus = Mth.lerp(partial, previousAim, aim);
      BladeSight.Ink ink = g::fill;
      int opacity = Math.round((BASE_OPACITY + 46 * flashWeight) * (up ? 1 : pointer.value() * handoff));
      if (opacity > 0) {
        int dx = 0, dy = 0;
        if (strike && SightOptions.shake.get()) {
          double phase = (duration - flashUntil + owner.tickCount) * Math.PI / 4;
          int offset = flashWeight > .707f ? 2 : 1;
          dx = Math.round((float) Math.sin(phase)) * offset;
          dy = Math.round((float) Math.cos(phase)) * offset;
        }
        BladeSight.center(ink, x + dx, y + dy, alpha(tint, opacity), focus, aimed,
            strike ? flashWeight : 0);
      }
      if (guide != null) {
        if (visibility > 0 && SightOptions.bars.get()) {
          int span = Math.round(motion.width(owner.tickCount, partial));
          float ready = up ? 1 : motion.fill(owner.tickCount, partial);
          float recovery = .55f * (1 - ready);
          float strength = visibility * (1 + Math.max(recovery, .42f * flashWeight));
          float pulse = 1 + pulse(owner.tickCount, partial);
          int shade = lerpWhite(tint, 1 - recovery * .25f);
          // A two-pixel bar straddles a seam. Center it on the thin strokes at even GUI scales.
          g.pose().pushPose();
          g.pose().translate(0, .5f, 0);
          BladeSight.range(ink, x, y, span, shade, strength, ready, pulse, SightOptions.ends.get());
          g.pose().popPose();
        }
        if (visibility > 0 && SightOptions.reach.get())
          g.drawString(mc.font, rangeText, x - mc.font.width(rangeText) / 2,
              y + (stamina ? 15 : 9), 0x9fffffff, false);
      }
    }
    if (points) shields(g, x, y - 14, up);
    if (stamina) bar(g, x, y + 10, meter.stamina() / 100f, .75f);
  }

  private static int lerpWhite(int rgb, float amount) {
    int r = Math.round(Mth.lerp(amount, 255, (rgb >> 16) & 255));
    int g = Math.round(Mth.lerp(amount, 255, (rgb >> 8) & 255));
    int b = Math.round(Mth.lerp(amount, 255, rgb & 255));
    return r << 16 | g << 8 | b;
  }

  private static float pulse(int tick, float partial) {
    float tail = releasedPulse * Mth.clamp(1 - (tick - releasedAt + partial) / 3, 0, 1);
    if (heldSince < 0) return tail;
    float wave = Mth.sin((tick - heldSince + partial) * Mth.PI / 18);
    return Math.max(tail, .9f * wave * wave);
  }

  private static int alpha(int color, int strength) {
    return (color & 0xffffff) | (strength << 24);
  }

  private static void pair(GuiGraphics g, int x, int y, int start, int end, int height, int color) {
    if (end <= start) return;
    g.fill(x - end + 1, y, x - start + 1, y + height, color);
    g.fill(x + start, y, x + end, y + height, color);
  }

  private static void bar(GuiGraphics g, int x, int y, float progress, float opacity) {
    // Center the standalone guard stamina display on the same pixel as the crosshair.
    int left = x - 10, right = x + 11;
    int fill = Math.round(21 * Mth.clamp(progress, 0, 1));
    if (progress < 1) fill = Math.min(fill, 20);
    if (fill > 0)
      g.fill(left, y, left + fill, y + 2, alpha(WHITE, Math.round(204 * opacity)));
    int track = left + fill + (fill > 0 ? 1 : 0);
    if (track < right)
      g.fill(track, y, right, y + 2, alpha(WHITE, Math.round(56 * opacity)));
  }

  private static void shields(GuiGraphics g, int x, int y, boolean guarding) {
    // Each pixel belongs to exactly one part of the shield, so the rim never stacks alpha.
    int rim = alpha(WHITE, guarding ? 90 : 49);
    int bevel = alpha(WHITE, guarding ? 64 : 32);
    int face = alpha(WHITE, guarding ? 31 : 15);
    int spent = alpha(WHITE, guarding ? 26 : 16);
    for (int i = 0; i < 3; ++i) {
      int cx = x + (i - 1) * 8;
      boolean full = i < meter.blocks();
      int ink = full ? rim : spent;
      g.fill(cx - 2, y, cx + 3, y + 1, ink);
      pair(g, cx, y + 1, 2, 3, 3, ink);
      pair(g, cx, y + 4, 1, 2, 1, ink);
      g.fill(cx, y + 5, cx + 1, y + 6, ink);
      if (full) {
        // The bevel catches light at the top left, leaving the right half in shade.
        g.fill(cx - 1, y + 1, cx + 1, y + 2, bevel);
        g.fill(cx - 1, y + 2, cx, y + 4, bevel);
        g.fill(cx + 1, y + 1, cx + 2, y + 4, face);
        g.fill(cx, y + 2, cx + 1, y + 5, face);
      }
    }
  }
}
