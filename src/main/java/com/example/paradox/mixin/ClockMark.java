package com.example.paradox.mixin;

import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = MinecraftServer.class, priority = Integer.MAX_VALUE)
public abstract class ClockMark {
}
