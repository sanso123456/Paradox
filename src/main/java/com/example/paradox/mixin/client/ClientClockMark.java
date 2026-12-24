package com.example.paradox.mixin.client;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = Minecraft.class, priority = Integer.MAX_VALUE)
public abstract class ClientClockMark {
}
