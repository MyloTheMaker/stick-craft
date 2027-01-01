package dev.stickcraft.desktop;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** What you picked in the menu, which tips you've had, and your records. Kept in settings.txt. */
final class Settings {
    boolean sound = true, windows = true, icons = true, numbers, tips = true;
    int bestCoins; final Set<String> had = new HashSet<>();
    private File file;

    static Settings load(File f) {
        Settings s = new Settings(); s.file = f;
        try { for (String l : Files.readAllLines(f.toPath())) { int i = l.indexOf('='); if (i < 0) continue; String v = l.substring(i + 1); switch (l.substring(0, i)) { case "sound" -> s.sound = v.equals("true"); case "windows" -> s.windows = v.equals("true"); case "icons" -> s.icons = v.equals("true"); case "numbers" -> s.numbers = v.equals("true"); case "tips" -> s.tips = v.equals("true"); case "coins" -> s.bestCoins = Integer.parseInt(v); case "had" -> { for (String q : v.split(",")) s.had.add(q); } default -> {} } } } catch (Exception e) { /* the first time */ }
        return s;
    }
    void save() {
        if (file == null) return;
        try { Files.write(file.toPath(), new ArrayList<>(List.of("sound=" + sound, "windows=" + windows, "icons=" + icons, "numbers=" + numbers, "tips=" + tips, "coins=" + bestCoins, "had=" + String.join(",", had)))); } catch (Exception e) { System.err.println("Couldn't keep your settings: " + e); }
    }
}
