package dev.stickcraft.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;

/** How a staff looks and flies. Colors are 0xRRGGBB, or -1 for what it's made of. */
public record StaffLook(int rod, int holder, int glow, int finish, int flight) {
    public static final StaffLook PLAIN = new StaffLook(-1, -1, -1, 0, 0);
    public static final String[] FINISH = {"plain", "rainbow", "shining", "pulse"}, FLIGHT = {"auto", "float", "ride", "surf", "charge", "rotor"};
    public static final Codec<StaffLook> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.INT.optionalFieldOf("rod", -1).forGetter(StaffLook::rod), Codec.INT.optionalFieldOf("holder", -1).forGetter(StaffLook::holder), Codec.INT.optionalFieldOf("glow", -1).forGetter(StaffLook::glow), Codec.INT.optionalFieldOf("finish", 0).forGetter(StaffLook::finish), Codec.INT.optionalFieldOf("flight", 0).forGetter(StaffLook::flight)).apply(i, StaffLook::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, StaffLook> STREAM = StreamCodec.composite(ByteBufCodecs.INT, StaffLook::rod, ByteBufCodecs.INT, StaffLook::holder, ByteBufCodecs.INT, StaffLook::glow, ByteBufCodecs.VAR_INT, StaffLook::finish, ByteBufCodecs.VAR_INT, StaffLook::flight, StaffLook::new);
    public StaffLook {
        rod = rod < 0 ? -1 : rod & 0xFFFFFF; holder = holder < 0 ? -1 : holder & 0xFFFFFF; glow = glow < 0 ? -1 : glow & 0xFFFFFF; finish = Mth.clamp(finish, 0, FINISH.length - 1); flight = Mth.clamp(flight, 0, FLIGHT.length - 1);
    }
    public int get(int part) { return part == 0 ? rod : part == 1 ? holder : glow; }
    public StaffLook with(int part, int c) { return new StaffLook(part == 0 ? c : rod, part == 1 ? c : holder, part == 2 ? c : glow, finish, flight); }
    /** What that part looks like right now, or -1. */
    public int now(int part, double seconds) {
        int c = get(part);
        if (finish == 1) return Mth.hsvToRgb((float) Mth.positiveModulo(seconds * 0.18 + part * 0.12, 1), 0.72f, 1) & 0xFFFFFF;
        if (finish != 3) return c;
        double k = 0.72 + 0.28 * Math.sin(seconds * 3.2); int q = c < 0 ? 0xFFFFFF : c; return (int) ((q >> 16 & 255) * k) << 16 | (int) ((q >> 8 & 255) * k) << 8 | (int) ((q & 255) * k);
    }
    public String code() { return rod + "," + holder + "," + glow + "," + finish + "," + flight; }
    public static StaffLook parse(String s) { String[] p = s.split(","); if (p.length != 5) return null; try { return new StaffLook(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]), Integer.parseInt(p[4])); } catch (NumberFormatException e) { return null; } }
}
