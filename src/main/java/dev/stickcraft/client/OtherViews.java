package dev.stickcraft.client;

import net.minecraft.client.Minecraft;
import java.lang.reflect.Method;

/** Mods with a camera of their own keep it at rest: here the world is seen from the side. Only for now, their settings files stay as they are. */
final class OtherViews {
    private OtherViews() {}
    private static Object shoulder, back; private static Method is, set;
    static {
        for (String n : new String[]{"ShoulderSurfing", "IShoulderSurfing"}) try {
            Class<?> c = Class.forName("com.github.exopandora.shouldersurfing.api.client." + n); shoulder = c.getMethod("getInstance").invoke(null);
            Class<?> i = Class.forName("com.github.exopandora.shouldersurfing.api.client.IShoulderSurfing"); is = i.getMethod("isShoulderSurfing");
            for (Method m : i.getMethods()) if (m.getName().equals("changePerspective") && m.getParameterCount() == 1) { set = m; for (Object o : m.getParameterTypes()[0].getEnumConstants()) if (o.toString().equals("THIRD_PERSON_BACK")) back = o; }
            break;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) { set = null; }
    }
    private static Method config; private static java.lang.reflect.Field enabled;
    static { try { config = Class.forName("com.github.leawind.thirdperson.ThirdPerson").getMethod("getConfig"); enabled = config.getReturnType().getField("is_mod_enabled"); } catch (ReflectiveOperationException | LinkageError e) { enabled = null; } }

    static void quiet(int tick) {
        try { if (set != null && back != null && (boolean) is.invoke(shoulder)) { set.invoke(shoulder, back); Minecraft.getInstance().options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); } }
        catch (ReflectiveOperationException | LinkageError | RuntimeException e) { dev.stickcraft.StickCraft.LOG.warn("Shoulder Surfing keeps its view", e); set = null; }
        try { if (enabled != null && enabled.getBoolean(config.invoke(null))) enabled.setBoolean(config.invoke(null), false); }
        catch (ReflectiveOperationException | LinkageError | RuntimeException e) { dev.stickcraft.StickCraft.LOG.warn("Leawind's Third Person keeps its view", e); enabled = null; }
    }
}
