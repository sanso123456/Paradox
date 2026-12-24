package com.example.paradox.mixin.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = {ClientLevel.class, EntityRenderDispatcher.class}, priority = Integer.MAX_VALUE)
public abstract class WorldMark {
}
