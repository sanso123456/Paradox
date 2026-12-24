package com.example.paradox;

import com.example.paradox.being.Presence;
import com.example.paradox.nihil.Fence;
import com.example.paradox.nihil.Nonbeing;
import com.example.paradox.nihil.Veil;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Paradox.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class ParadoxCommand {
    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        add(event.getDispatcher());
    }

    public static void ensure(MinecraftServer server) {
        CommandDispatcher<CommandSourceStack> d = server.getCommands().getDispatcher();
        if (d.getRoot().getChild(Paradox.MODID) == null) add(d);
    }

    private static void add(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal(Paradox.MODID)
                .requires(s -> s.hasPermission(2))
                .then(Commands.literal("summon").executes(c -> {
                    CommandSourceStack s = c.getSource();
                    Vec3 at = s.getPosition();
                    boolean ok = Presence.summon(s.getLevel(), at.x, Math.floor(at.y), at.z, null);
                    return say(s, ok ? "commands.paradox.summon" : "commands.paradox.already", ok);
                }))
                .then(Commands.literal("end").executes(c -> {
                    boolean ok = Presence.end(c.getSource().getServer());
                    return say(c.getSource(), ok ? "commands.paradox.end" : "commands.paradox.none", ok);
                }))
                .then(Commands.literal("status").executes(c -> {
                    c.getSource().sendSuccess(() -> Component.translatable("commands.paradox.status",
                            Presence.describe(), Nonbeing.size().toString(), Veil.all().size() + " " + Fence.state()), false);
                    return 1;
                })));
    }

    private static int say(CommandSourceStack s, String key, boolean ok) {
        s.sendSuccess(() -> Component.translatable(key), false);
        return ok ? 1 : 0;
    }
}
