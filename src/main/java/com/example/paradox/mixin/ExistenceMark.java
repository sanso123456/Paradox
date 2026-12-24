package com.example.paradox.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = {Entity.class, LivingEntity.class}, priority = Integer.MAX_VALUE)
public abstract class ExistenceMark {
}
