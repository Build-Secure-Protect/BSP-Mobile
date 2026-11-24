package com.mrgregles.bsp_mobile.network;

import com.mrgregles.bsp_mobile.construct.BuildOverlay;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Server to a player with the build overlay on (MB-19f): {@link BuildOverlay.Data} for a construct, or {@code on} false to clear it. */
public record OverlayPacket(long shipId, boolean on, BuildOverlay.Data data) {
    public static final int MAX_VECTORS = 256;
    private static final Vec3 NAN = new Vec3(Double.NaN, Double.NaN, Double.NaN);

    public static OverlayPacket of(long shipId, BuildOverlay.Data data) {
        return new OverlayPacket(shipId, true, data);
    }

    public static OverlayPacket off(long shipId) {
        return new OverlayPacket(shipId, false, new BuildOverlay.Data(NAN, NAN, NAN, List.of(), null, 0, false));
    }

    private static void writeVec(FriendlyByteBuf buf, Vec3 v) {
        buf.writeDouble(v.x);
        buf.writeDouble(v.y);
        buf.writeDouble(v.z);
    }

    private static Vec3 readVec(FriendlyByteBuf buf) {
        return new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeLong(shipId);
        buf.writeBoolean(on);
        writeVec(buf, data.mass());
        writeVec(buf, data.lift());
        writeVec(buf, data.buoyancy());
        int n = Math.min(MAX_VECTORS, data.vectors().size());
        buf.writeVarInt(n);
        for (int i = 0; i < n; i++) {
            BuildOverlay.Vector v = data.vectors().get(i);
            buf.writeDouble(v.x());
            buf.writeDouble(v.y());
            buf.writeDouble(v.z());
            buf.writeFloat((float) v.dx());
            buf.writeFloat((float) v.dy());
            buf.writeFloat((float) v.dz());
            buf.writeFloat((float) v.share());
        }
        buf.writeBoolean(data.net() != null);
        if (data.net() != null) {
            writeVec(buf, data.net());
        }
        buf.writeFloat((float) data.apart());
        buf.writeBoolean(data.unbalanced());
    }

    public static OverlayPacket decode(FriendlyByteBuf buf) {
        long id = buf.readLong();
        boolean on = buf.readBoolean();
        Vec3 mass = readVec(buf), lift = readVec(buf), buoyancy = readVec(buf);
        int n = Math.max(0, Math.min(MAX_VECTORS, buf.readVarInt()));
        List<BuildOverlay.Vector> vectors = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            vectors.add(new BuildOverlay.Vector(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat()));
        }
        Vec3 net = buf.readBoolean() ? readVec(buf) : null;
        float apart = buf.readFloat();
        boolean unbalanced = buf.readBoolean();
        return new OverlayPacket(id, on, new BuildOverlay.Data(mass, lift, buoyancy, vectors, net, apart, unbalanced));
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.mrgregles.bsp_mobile.client.BuildOverlayRenderer.accept(this));
        ctx.get().setPacketHandled(true);
    }
}
