package com.example.paradox.mixin.client;

import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = GameRenderer.class, priority = Integer.MAX_VALUE)
public abstract class FrameMark {
}
