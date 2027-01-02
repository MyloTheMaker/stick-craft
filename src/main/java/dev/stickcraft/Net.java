package dev.stickcraft;

import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.UUID;

public final class Net {
    private Net() {}

    /** What an Act or a Doing is about. */
    public static final int MOVE = 0, EMOTE = 1, DESKTOP = 2, REWARD = 3, SLAM = 4, WALL = 5, CAST = 6, POWER = 7, CHOOSE = 8, GRAB = 9, VIEW = 10;

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String name) { return new CustomPacketPayload.Type<>(StickCraft.id(name)); }

    /** What somebody looks like, as a share code; empty = an ordinary player. To the server: what I look like (the id doesn't matter). */
    public record Look(UUID who, String code, int power) implements CustomPacketPayload {
        public static final Type<Look> TYPE = Net.type("look");
        public static final StreamCodec<RegistryFriendlyByteBuf, Look> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Look::who, ByteBufCodecs.stringUtf8(160), Look::code, ByteBufCodecs.INT, Look::power, Look::new);
        @Override public Type<Look> type() { return TYPE; }
    }
    /** Which powers I have (see Powers), and which one is on. */
    public record Known(int bits, int active) implements CustomPacketPayload {
        public static final Type<Known> TYPE = Net.type("known");
        public static final StreamCodec<RegistryFriendlyByteBuf, Known> CODEC = StreamCodec.composite(ByteBufCodecs.INT, Known::bits, ByteBufCodecs.INT, Known::active, Known::new);
        @Override public Type<Known> type() { return TYPE; }
    }
    /** I'm doing something. */
    public record Act(int what, int arg) implements CustomPacketPayload {
        public static final Type<Act> TYPE = Net.type("act");
        public static final StreamCodec<RegistryFriendlyByteBuf, Act> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Act::what, ByteBufCodecs.VAR_INT, Act::arg, Act::new);
        @Override public Type<Act> type() { return TYPE; }
    }
    /** Something that was done on the desktop, or through it in the world. See DeskServer. */
    public record Desk(int what, int slot, net.minecraft.core.BlockPos at, String id) implements CustomPacketPayload {
        public static final Type<Desk> TYPE = Net.type("desk");
        public static final StreamCodec<RegistryFriendlyByteBuf, Desk> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Desk::what, ByteBufCodecs.VAR_INT, Desk::slot, net.minecraft.core.BlockPos.STREAM_CODEC, Desk::at, ByteBufCodecs.stringUtf8(256), Desk::id, Desk::new);
        @Override public Type<Desk> type() { return TYPE; }
    }
    /** Somebody is doing something, for the looks of it. */
    public record Doing(int entity, int what, int arg) implements CustomPacketPayload {
        public static final Type<Doing> TYPE = Net.type("doing");
        public static final StreamCodec<RegistryFriendlyByteBuf, Doing> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Doing::entity, ByteBufCodecs.VAR_INT, Doing::what, ByteBufCodecs.VAR_INT, Doing::arg, Doing::new);
        @Override public Type<Doing> type() { return TYPE; }
    }

    /** To you: whether you're out in the world now. */
    public record Went(boolean ok) implements CustomPacketPayload {
        public static final Type<Went> TYPE = Net.type("went");
        public static final StreamCodec<RegistryFriendlyByteBuf, Went> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Went::ok, Went::new);
        @Override public Type<Went> type() { return TYPE; }
    }

    /** A choice on a staff's screen. See Staffs.set. */
    public record Staff(boolean off, int what, String text) implements CustomPacketPayload {
        public static final Type<Staff> TYPE = Net.type("staff");
        public static final StreamCodec<RegistryFriendlyByteBuf, Staff> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Staff::off, ByteBufCodecs.VAR_INT, Staff::what, ByteBufCodecs.stringUtf8(256), Staff::text, Staff::new);
        @Override public Type<Staff> type() { return TYPE; }
    }

    static void register(RegisterPayloadHandlersEvent e) {
        var r = e.registrar("5");
        r.playBidirectional(Look.TYPE, Look.CODEC, (m, c) -> {
            if (c.player() instanceof ServerPlayer p) Sticks.setLook(p, m.code);
            else if (FMLEnvironment.dist.isClient()) dev.stickcraft.client.ClientNet.look(m);
        });
        r.playToServer(Act.TYPE, Act.CODEC, (m, c) -> { if (c.player() instanceof ServerPlayer p) Sticks.act(p, m.what, m.arg); });
        r.playToServer(Desk.TYPE, Desk.CODEC, (m, c) -> { if (c.player() instanceof ServerPlayer p) DeskServer.handle(p, m); });
        r.playToServer(Staff.TYPE, Staff.CODEC, (m, c) -> { if (c.player() instanceof ServerPlayer p) dev.stickcraft.item.Staffs.set(p, m.off ? net.minecraft.world.InteractionHand.OFF_HAND : net.minecraft.world.InteractionHand.MAIN_HAND, m.what, m.text); });
        r.playToClient(Known.TYPE, Known.CODEC, (m, c) -> dev.stickcraft.client.ClientNet.known(m));
        r.playToClient(Went.TYPE, Went.CODEC, (m, c) -> dev.stickcraft.client.ClientNet.went(m.ok()));
        r.playToClient(Doing.TYPE, Doing.CODEC, (m, c) -> dev.stickcraft.client.ClientNet.doing(m));
    }

    public static void show(Entity e, int what, int arg) { if (!e.level().isClientSide) PacketDistributor.sendToPlayersTrackingEntity(e, new Doing(e.getId(), what, arg)); }
}
