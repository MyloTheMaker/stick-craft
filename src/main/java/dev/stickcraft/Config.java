package dev.stickcraft;

import net.neoforged.neoforge.common.ModConfigSpec;

/** config/stickcraft-client.toml is yours; stickcraft-server.toml belongs to the world and counts for everyone in it. */
public final class Config {
    private Config() {}
    private static final ModConfigSpec.Builder C = new ModConfigSpec.Builder(), S = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue VIEW_DISTANCE = C.translation("stickcraft.configuration.viewDistance").defineInRange("viewDistance", 15, 8, 30);
    public static final ModConfigSpec.IntValue VIEW_TILT = C.translation("stickcraft.configuration.viewTilt").defineInRange("viewTilt", 5, 0, 25);
    public static final ModConfigSpec.BooleanValue TRAILS = C.translation("stickcraft.configuration.trails").define("trails", true);

    /** Whose moves your stick figure makes. */
    public enum Moves implements net.neoforged.neoforge.common.TranslatableEnum { OURS, MIX, THEIRS; @Override public net.minecraft.network.chat.Component getTranslatedName() { return net.minecraft.network.chat.Component.translatable("stickcraft.configuration.otherMoves." + name().toLowerCase(java.util.Locale.ROOT)); } }
    public static final ModConfigSpec.EnumValue<Moves> OTHER_MOVES = C.translation("stickcraft.configuration.otherMoves").defineEnum("otherMoves", Moves.MIX);
    /** The public list of open worlds: any ntfy server. */
    public static final ModConfigSpec.ConfigValue<String> OPEN_BOARD = C.translation("stickcraft.configuration.openBoard").define("openBoard", "https://ntfy.sh", o -> o instanceof String q && q.startsWith("https://") && q.length() < 200);

    public static final ModConfigSpec.BooleanValue PARKOUR = S.translation("stickcraft.configuration.parkour").define("parkour", true);
    public static final ModConfigSpec.BooleanValue POWERS = S.translation("stickcraft.configuration.powers").define("powers", true);
    public static final ModConfigSpec.BooleanValue GRABBING = S.translation("stickcraft.configuration.grabbing").define("grabbing", true);
    public static final ModConfigSpec.BooleanValue MOB_LANES = S.translation("stickcraft.configuration.mobLanes").define("mobLanes", true);
    public static final ModConfigSpec.BooleanValue DESKTOP_WORLD = S.translation("stickcraft.configuration.desktopWorld").define("desktopWorld", true);
    public static final ModConfigSpec.BooleanValue DESKTOP_REWARDS = S.translation("stickcraft.configuration.desktopRewards").define("desktopRewards", true);
    public static final ModConfigSpec.IntValue FIST_BONUS = S.translation("stickcraft.configuration.fistBonus").defineInRange("fistBonus", 3, 0, 20);

    static final ModConfigSpec CLIENT = C.build(), SERVER = S.build();
    /** What counts in this world, or the usual before it's known. */
    public static boolean is(ModConfigSpec.BooleanValue v) { return !SERVER.isLoaded() || v.get(); }
}
