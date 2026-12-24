package com.example.paradox.mixin;

import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = ItemStack.class, priority = Integer.MAX_VALUE)
public abstract class StackMark {
}
