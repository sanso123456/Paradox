package com.example.paradox.mixin;

import net.minecraft.world.level.entity.EntityTickList;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = EntityTickList.class, priority = Integer.MAX_VALUE)
public abstract class TickListMark {
}
