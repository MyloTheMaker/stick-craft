package dev.stickcraft.open;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.stickcraft.Config;
import dev.stickcraft.StickCraft;
import net.neoforged.fml.loading.FMLEnvironment;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Where open worlds are written down: a public notice board on the internet (ntfy), which forgets everything by itself. Nothing is sent or read unless somebody opens a world or looks at the list. */
public final class Board {
    private Board() {}
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NEVER).build();
    /** On test machines: a board of their own. */
    static boolean testing() { return !FMLEnvironment.production && System.getProperty("stickcraft.board") != null; }
    private static URI at(String more) { String s = Config.OPEN_BOARD.get(); while (s.endsWith("/")) s = s.substring(0, s.length() - 1); return URI.create(s + "/" + (testing() ? System.getProperty("stickcraft.board") : "stickcraft-open-worlds-1211") + more); }
    private static HttpRequest.Builder ask(String more) { return HttpRequest.newBuilder(at(more)).timeout(Duration.ofSeconds(12)).header("User-Agent", "StickCraft"); }

    /** True if it's up. */
    static CompletableFuture<Boolean> put(Listing l) {
        try { return HTTP.sendAsync(ask("").POST(HttpRequest.BodyPublishers.ofString(l.write())).build(), HttpResponse.BodyHandlers.discarding()).handle((r, e) -> { if (e != null || r.statusCode() != 200) StickCraft.LOG.warn("The list of open worlds didn't take it: {}", e != null ? e.toString() : r.statusCode()); return e == null && r.statusCode() == 200; }); }
        catch (IllegalArgumentException e) { return CompletableFuture.completedFuture(false); }
    }
    /** Everything that's open right now. Fails if the board can't be reached. */
    public static CompletableFuture<List<Listing>> get() {
        try {
            return HTTP.sendAsync(ask("/json?poll=1&since=5m").GET().build(), HttpResponse.BodyHandlers.ofLines()).thenApply(r -> {
                if (r.statusCode() != 200) throw new IllegalStateException("" + r.statusCode());
                List<Listing> all = new ArrayList<>();
                r.body().limit(3000).forEach(s -> { try { JsonObject o = JsonParser.parseString(s).getAsJsonObject(); if (o.has("message")) all.add(Listing.read(o.get("message").getAsString(), o.get("time").getAsLong())); } catch (RuntimeException e) { /* not ours */ } });
                return Listing.newest(all, System.currentTimeMillis() / 1000);
            });
        } catch (IllegalArgumentException e) { return CompletableFuture.failedFuture(e); }
    }
}
