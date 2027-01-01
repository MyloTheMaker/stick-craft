package dev.stickcraft.desktop;

import java.io.ByteArrayInputStream;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;

/** Plays Minecraft's sounds, which the game has written out as .wav (Java can't read .ogg by itself). Silent without them. */
final class Synth {
    private Synth() {}
    static volatile boolean muted;
    private static final Map<String, short[]> ALL = new ConcurrentHashMap<>();
    private static final ThreadPoolExecutor POOL = new ThreadPoolExecutor(8, 8, 5, TimeUnit.SECONDS, new ArrayBlockingQueue<>(3), r -> { Thread t = new Thread(r, "sound"); t.setDaemon(true); return t; }, new ThreadPoolExecutor.DiscardPolicy());

    private static short[] load(String name) {
        byte[] b = Assets.bytes("sounds/" + name + ".wav");
        if (b == null) return new short[0];
        try (AudioInputStream in = AudioSystem.getAudioInputStream(new ByteArrayInputStream(b))) {
            int ch = in.getFormat().getChannels(); double step = in.getFormat().getSampleRate() / 44100;
            byte[] raw = in.readAllBytes(); int n = raw.length / 2 / ch;
            short[] out = new short[(int) (n / step)];
            for (int i = 0; i < out.length; i++) { int k = Math.min(n - 1, (int) (i * step)) * ch * 2; out[i] = (short) (raw[k] & 255 | raw[k + 1] << 8); }
            return out;
        } catch (Exception e) { return new short[0]; }
    }

    static void play(String name, double pitch, double vol) {
        if (muted) return;
        POOL.execute(() -> {
            short[] s = ALL.computeIfAbsent(name, Synth::load);
            if (s.length == 0) return;
            byte[] b = new byte[(int) (s.length / pitch) * 2];
            for (int i = 0; i < b.length / 2; i++) { int v = (int) Math.max(-32768, Math.min(32767, s[Math.min(s.length - 1, (int) (i * pitch))] * vol)); b[i * 2] = (byte) v; b[i * 2 + 1] = (byte) (v >> 8); }
            try (SourceDataLine l = AudioSystem.getSourceDataLine(new AudioFormat(44100, 16, 1, true, false))) { l.open(); l.start(); l.write(b, 0, b.length); l.drain(); }
            catch (Exception | Error e) { muted = true; }
        });
    }
    private static final int[] SCALE = {0, 2, 4, 7, 9};
    static void note(int step) { play("note/harp", Math.pow(2, (SCALE[Math.floorMod(step, 5)] + 12 * Math.floorDiv(step, 5) - 12) / 12.0), 0.9); }
}
