package io.github.lexlavelock.ironreprisal;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.registries.*;

@Mod(IronReprisal.ID)
public final class IronReprisal {
  public static final String ID = "iron_reprisal";

  public static ResourceLocation key(String path) {
    return ResourceLocation.fromNamespaceAndPath(ID, path);
  }

  private static final DeferredRegister<MobEffect> EFFECTS =
      DeferredRegister.create(Registries.MOB_EFFECT, ID);
  public static final DeferredHolder<MobEffect, MobEffect> STAGGER =
      EFFECTS.register("stagger", Stagger::new);

  public IronReprisal(IEventBus bus, ModContainer container) {
    EFFECTS.register(bus);
    Impact.register(bus);
    bus.addListener(GuardNetwork::register);
    container.registerConfig(ModConfig.Type.SERVER, Rules.spec, "iron_reprisal-server.toml");
    container.registerConfig(ModConfig.Type.CLIENT, SightOptions.spec, "iron_reprisal-client.toml");
  }

  private static final class Stagger extends MobEffect {
    Stagger() {
      super(MobEffectCategory.HARMFUL, 0xe1ad65);
      addAttributeModifier(
          Attributes.MOVEMENT_SPEED,
          key("stagger"),
          -1,
          AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
      return true;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
      if (entity instanceof Mob mob && !mob.level().isClientSide) {
        if (!mob.getNavigation().isDone()) mob.getNavigation().stop();
        mob.setAggressive(false);
      }
      return true;
    }
  }
}
