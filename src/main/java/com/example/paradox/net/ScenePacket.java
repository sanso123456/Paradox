package com.example.paradox.net;

import com.example.paradox.client.Stage;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record ScenePacket(boolean active, boolean held, int age, double x, double y, double z,
                          double aimX, double aimY, double aimZ, int since, int[] veiled) {

    public static void encode(ScenePacket p, FriendlyByteBuf b) {
        b.writeBoolean(p.active);
        b.writeBoolean(p.held);
        b.writeVarInt(p.age);
        b.writeDouble(p.x);
        b.writeDouble(p.y);
        b.writeDouble(p.z);
        b.writeDouble(p.aimX);
        b.writeDouble(p.aimY);
        b.writeDouble(p.aimZ);
        b.writeVarInt(p.since);
        b.writeVarInt(p.veiled.length);
        for (int i : p.veiled) b.writeVarInt(i);
    }

    public static ScenePacket decode(FriendlyByteBuf b) {
        boolean active = b.readBoolean(), held = b.readBoolean();
        int age = b.readVarInt();
        double x = b.readDouble(), y = b.readDouble(), z = b.readDouble();
        double ax = b.readDouble(), ay = b.readDouble(), az = b.readDouble();
        int since = b.readVarInt();
        int[] veiled = new int[Math.min(4096, b.readVarInt())];
        for (int i = 0; i < veiled.length; i++) veiled[i] = b.readVarInt();
        return new ScenePacket(active, held, age, x, y, z, ax, ay, az, since, veiled);
    }

    public static void handle(ScenePacket p, Supplier<NetworkEvent.Context> c) {
        c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Stage.told(p)));
        c.get().setPacketHandled(true);
    }
}
