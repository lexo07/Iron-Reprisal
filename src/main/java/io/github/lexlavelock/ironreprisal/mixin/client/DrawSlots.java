package io.github.lexlavelock.ironreprisal.mixin.client;

import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
import punchy.client.state.HandEquipStateMachine;

@Pseudo
@Mixin(value = HandEquipStateMachine.class, remap = false)
public interface DrawSlots {
  @Accessor("instance")
  static HandEquipStateMachine iron$machine() { throw new AssertionError(); }

  @Accessor("initialized") boolean iron$ready();
  @Accessor("renderedMain") ItemStack iron$main();
  @Accessor("renderedOff") ItemStack iron$off();
}
