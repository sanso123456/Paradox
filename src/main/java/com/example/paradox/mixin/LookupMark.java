package com.example.paradox.mixin;

import net.minecraft.world.level.entity.EntityLookup;
import net.minecraft.world.level.entity.LevelEntityGetterAdapter;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = {LevelEntityGetterAdapter.class, EntityLookup.class}, priority = Integer.MAX_VALUE)
public abstract class LookupMark {
}
