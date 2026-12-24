package com.example.paradox.mixin;

import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = {ServerLevel.class, ChunkMap.class}, priority = Integer.MAX_VALUE)
public abstract class WorldMark {
}
