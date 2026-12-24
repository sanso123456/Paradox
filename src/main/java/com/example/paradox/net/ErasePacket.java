package com.example.paradox.net;

import com.example.paradox.client.Stage;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

public record ErasePacket(boolean denied, List<Trace> traces) {
    public record Trace(int net, UUID id, double x, double y, double z, float w, float h) {}

    public static void encode(ErasePacket p, FriendlyByteBuf b) {
        b.writeBoolean(p.denied);
        b.writeVarInt(p.traces.size());
        for (Trace t : p.traces) {
            b.writeInt(t.net);
            b.writeBoolean(t.id != null);
            if (t.id != null) b.writeUUID(t.id);
            b.writeDouble(t.x);
            b.writeDouble(t.y);
            b.writeDouble(t.z);
            b.writeFloat(t.w);
            b.writeFloat(t.h);
        }
    }

    public static ErasePacket decode(FriendlyByteBuf b) {
        boolean denied = b.readBoolean();
        int n = Math.min(4096, b.readVarInt());
        List<Trace> l = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            int net = b.readInt();
            UUID id = b.readBoolean() ? b.readUUID() : null;
            l.add(new Trace(net, id, b.readDouble(), b.readDouble(), b.readDouble(), b.readFloat(), b.readFloat()));
        }
        return new ErasePacket(denied, l);
    }

    public static void handle(ErasePacket p, Supplier<NetworkEvent.Context> c) {
        c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Stage.erased(p)));
        c.get().setPacketHandled(true);
    }
}
