package com.example.paradox.mixin;

import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = ServerGamePacketListenerImpl.class, priority = Integer.MAX_VALUE)
public abstract class HandMark {
}
