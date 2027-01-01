package dev.stickcraft;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Things for the server to do in a while, or every tick until they say they're done. */
public final class Later {
    private Later() {}
    private static final class Job { int wait; BooleanSupplier run; }
    private static final List<Job> JOBS = new ArrayList<>();

    public static void in(int ticks, Runnable r) { every(ticks, () -> { r.run(); return true; }); }
    /** run says true when it's finished. */
    public static void every(int delay, BooleanSupplier run) { Job j = new Job(); j.wait = delay; j.run = run; JOBS.add(j); }

    static void tick() {
        for (Job j : new ArrayList<>(JOBS)) if (--j.wait < 0) {
            boolean done = true;
            try { done = j.run.getAsBoolean(); } catch (RuntimeException e) { StickCraft.LOG.error("A delayed task failed", e); }
            if (done) JOBS.remove(j);
        }
    }
    static void clear() { JOBS.clear(); }
}
