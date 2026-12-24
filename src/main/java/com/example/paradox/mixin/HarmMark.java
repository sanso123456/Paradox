package com.example.paradox.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = {LivingEntity.class, Player.class, ServerPlayer.class}, priority = Integer.MAX_VALUE)
public abstract class HarmMark {
}
