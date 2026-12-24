package com.example.paradox.mixin.client;

import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = CreativeModeInventoryScreen.class, priority = Integer.MAX_VALUE)
public abstract class TooltipMark {
}
