package dev.stickcraft.open;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.fml.ModList;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/** An open world, the way it stands on the list. Whatever comes from there was written by strangers: nothing in it is trusted. */
public record Listing(String id, String address, String title, String host, String mode, boolean ask, boolean closed, Map<String, String> mods, long time) {
    /** Only worlds behind the relay. That way nobody can send people somewhere else, and nobody's own address gets on the list. */
    private static final Pattern ADDRESS = Pattern.compile("[a-z0-9][a-z0-9.-]{0,100}\\.e4mc\\.link(:\\d{1,5})?"), ID = Pattern.compile("[a-f0-9]{8,32}"), MOD = Pattern.compile("[a-z][a-z0-9_]{1,63}"), NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
    public static final int MOST = 4000;

    private static Map<String, String> mine;
    /** The mods both sides need: those that add anything to the game. Looks, maps and faster graphics are everybody's own business. Each with a short mark for its version. */
    public static synchronized Map<String, String> mine() {
        if (mine != null) return mine;
        Set<String> adds = new HashSet<>(); for (var r : BuiltInRegistries.REGISTRY) for (var k : r.keySet()) adds.add(k.getNamespace());
        Map<String, String> all = new TreeMap<>();
        for (var m : ModList.get().getMods()) if (adds.contains(m.getModId()) && !Set.of("minecraft", "neoforge", "essential", "e4mc").contains(m.getModId())) all.put(m.getModId(), mark(m.getVersion().toString()));
        return mine = all;
    }
    public static String mark(String version) { return String.format("%04x", version.hashCode() & 0xFFFF); }
    public static String name(String mod) { return ModList.get().getModContainerById(mod).map(m -> m.getModInfo().getDisplayName()).orElse(mod); }

    public static String pack(Map<String, String> mods) {
        // the names, a zero, and two bytes for each version: a pack of 250 mods has to fit in one note
        var out = new ByteArrayOutputStream();
        try (var z = new DeflaterOutputStream(out, new java.util.zip.Deflater(9))) { z.write(String.join("\n", mods.keySet()).getBytes(StandardCharsets.UTF_8)); z.write(0); for (String v : mods.values()) { int n = Integer.parseInt(v, 16); z.write(n >> 8); z.write(n); } }
        catch (java.io.IOException e) { throw new IllegalStateException(e); }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray());
    }
    /** Null if that isn't a list of mods. */
    public static Map<String, String> unpack(String s) {
        try (var z = new InflaterInputStream(new ByteArrayInputStream(Base64.getUrlDecoder().decode(s)))) {
            byte[] d = z.readNBytes(200000); if (z.read() >= 0) return null; // somebody is trying something
            int end = 0; while (end < d.length && d[end] != 0) end++;
            String[] names = new String(d, 0, end, StandardCharsets.UTF_8).split("\n"); if (d.length != end + 1 + names.length * 2) return null;
            Map<String, String> m = new TreeMap<>(); for (int i = 0; i < names.length; i++) { if (!MOD.matcher(names[i]).matches()) return null; m.put(names[i], String.format("%02x%02x", d[end + 1 + i * 2], d[end + 2 + i * 2])); }
            return m;
        } catch (java.io.IOException | IllegalArgumentException e) { return null; }
    }

    /** Plain letters, one line, not too long. */
    public static String clean(String s, int most) { String t = s.replaceAll("\u00a7.", "").replaceAll("[\\p{C}\\p{Zl}\\p{Zp}]", "").strip(); return t.length() > most ? t.substring(0, most) : t; }

    public String write() {
        JsonObject o = new JsonObject(); o.addProperty("id", id);
        if (closed) { o.addProperty("closed", true); return o.toString(); }
        o.addProperty("at", address); o.addProperty("title", clean(title, 32)); o.addProperty("host", host); o.addProperty("mode", mode); o.addProperty("ask", ask); o.addProperty("mods", pack(mods));
        return o.toString();
    }
    /** Null if it's not one of ours, or not right. */
    public static Listing read(String json, long time) {
        try {
            if (json.length() > 5000) return null; JsonObject o = JsonParser.parseString(json).getAsJsonObject(); String id = o.get("id").getAsString(); if (!ID.matcher(id).matches()) return null;
            if (o.has("closed")) return new Listing(id, "", "", "", "", false, true, Map.of(), time);
            String at = o.get("at").getAsString(), host = o.get("host").getAsString(), title = clean(o.get("title").getAsString(), 32), mode = o.get("mode").getAsString(); Map<String, String> mods = unpack(o.get("mods").getAsString());
            if (!ADDRESS.matcher(at).matches() || !NAME.matcher(host).matches() || mods == null || !Set.of("survival", "creative", "adventure").contains(mode)) return null;
            return new Listing(id, at, title.isEmpty() ? host : title, host, mode, o.get("ask").getAsBoolean(), false, mods, time);
        } catch (RuntimeException e) { return null; }
    }
    /** The newest of each, without those that are closed, or too old. */
    public static List<Listing> newest(Collection<Listing> all, long now) {
        Map<String, Listing> by = new LinkedHashMap<>(); for (Listing l : all) if (l != null) by.merge(l.id, l, (a, b) -> b.time >= a.time ? b : a);
        List<Listing> out = new ArrayList<>(); Set<String> at = new HashSet<>();
        by.values().stream().filter(l -> !l.closed && now - l.time < 260).sorted((a, b) -> Long.compare(b.time, a.time)).forEach(l -> { if (out.size() < 200 && at.add(l.address)) out.add(l); }); return out;
    }

    /** What's different: + they have it and you don't, - you have it and they don't, ~ another version. */
    public record Difference(List<String> missing, List<String> extra, List<String> other) { public boolean none() { return missing.isEmpty() && extra.isEmpty() && other.isEmpty(); } }
    public Difference against(Map<String, String> mine) {
        var d = new Difference(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        mods.forEach((k, v) -> { String m = mine.get(k); if (m == null) d.missing.add(k); else if (!m.equals(v)) d.other.add(k); }); mine.forEach((k, v) -> { if (!mods.containsKey(k)) d.extra.add(k); }); return d;
    }
}
