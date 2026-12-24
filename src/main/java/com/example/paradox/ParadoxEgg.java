package com.example.paradox;

import com.example.paradox.being.Presence;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

public class ParadoxEgg extends Item {
    public ParadoxEgg(Properties p) {
        super(p);
    }

    @Override
    public InteractionResult useOn(UseOnContext c) {
        if (!(c.getLevel() instanceof ServerLevel level) || !(c.getPlayer() instanceof ServerPlayer player)) {
            return InteractionResult.SUCCESS;
        }
        BlockPos at = c.getClickedPos();
        if (!Presence.summon(level, at.getX() + 0.5, at.getY() + 1.0, at.getZ() + 0.5, player)) return InteractionResult.FAIL;
        if (!player.getAbilities().instabuild) c.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }

    @Override
    public Component getName(ItemStack stack) {
        return Ripple.text("Paradox");
    }
}
