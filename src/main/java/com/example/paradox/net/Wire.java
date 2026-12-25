package com.example.paradox.net;

import com.example.paradox.nihil.Keep;
import com.example.paradox.Paradox;
import com.example.paradox.being.Axiom;
import com.example.paradox.being.Presence;
import com.example.paradox.nihil.Veil;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.List;

public final class Wire {
    private static final String PROTOCOL = "1";
    @Keep private static SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(Paradox.MODID, "main"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private Wire() {}

    public static void register() {
        CHANNEL.registerMessage(0, ScenePacket.class, ScenePacket::encode, ScenePacket::decode, ScenePacket::handle);
        CHANNEL.registerMessage(1, ErasePacket.class, ErasePacket::encode, ErasePacket::decode, ErasePacket::handle);
    }

    private static void to(ServerPlayer p, Object packet) {
        if (!com.example.paradox.nihil.Origin.calledByUs()) return;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), packet);
    }

    public static void scene(MinecraftServer server) {
        if (server == null) return;
        Axiom.View v = Axiom.view();
        int[] veiled = Veil.all().stream().mapToInt(Item::getId).toArray();
        for (ServerPlayer p : Presence.players(server)) {
            boolean here = v.active() && Axiom.where(p.serverLevel().dimension().location().toString()) == v.where();
            to(p, new ScenePacket(here, Presence.holds(p), (int) v.age(), v.x(), v.y(), v.z(),
                    v.aimX(), v.aimY(), v.aimZ(), (int) Math.min(100000, v.age() - v.hit()), veiled));
        }
    }

    public static void erased(ServerLevel level, List<ErasePacket.Trace> traces) {
        if (!com.example.paradox.nihil.Origin.calledByUs()) return;
        for (ServerPlayer p : level.players()) to(p, new ErasePacket(false, traces));
    }

    public static void mark(ServerLevel level, ServerPlayer who) {
        ErasePacket.Trace t = new ErasePacket.Trace(-1, null, who.getX(), who.getY(), who.getZ(), 0.6F, 1.8F);
        for (ServerPlayer p : level.players()) to(p, new ErasePacket(false, List.of(t)));
    }

    public static void denied(MinecraftServer server, Axiom.View v) {
        if (!com.example.paradox.nihil.Origin.calledByUs()) return;
        if (server == null) return;
        for (ServerPlayer p : Presence.players(server)) {
            if (Axiom.where(p.serverLevel().dimension().location().toString()) == v.where()) to(p, new ErasePacket(true, List.of()));
        }
    }
}
