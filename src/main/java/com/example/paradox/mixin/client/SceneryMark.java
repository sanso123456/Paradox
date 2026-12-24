package com.example.paradox.mixin.client;

import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = LevelRenderer.class, priority = Integer.MAX_VALUE)
public abstract class SceneryMark {
}
