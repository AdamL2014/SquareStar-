package cz.adrrex.squarestar;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Automatický překlad CZ ⇄ EN (bezplatný Google Translate endpoint, bez klíče).
 * Volat jen mimo hlavní vlákno (chat je asynchronní). Výsledky se pamatují, ať se stejná věta nepřekládá znovu.
 */
public final class Translate {
    /** výsledek: přeložený text + jazyk originálu (cs/en/…) */
    public record Res(String text, String src) {}
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(1500)).build();
    private static final Map<String, Res> CACHE = java.util.Collections.synchronizedMap(new LinkedHashMap<>(256, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Res> e) { return size() > 800; }
    });
    private Translate() {}

    /** přeloží do jazyka "cs" nebo "en"; při chybě vrátí null (zpráva se pak ukáže beze změny) */
    public static Res to(String text, String target) {
        if (text == null || text.isBlank() || text.length() > 400) return null;
        String key = target + "|" + text;
        Res c = CACHE.get(key);
        if (c != null) return c;
        try {
            String url = "https://translate.googleapis.com/translate_a/single?client=gtx&dt=t&sl=auto&tl=" + target + "&q=" + URLEncoder.encode(text, StandardCharsets.UTF_8);
            HttpResponse<String> r = HTTP.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMillis(2500)).header("User-Agent", "Mozilla/5.0").build(), HttpResponse.BodyHandlers.ofString());
            if (r.statusCode() != 200) return null;
            JsonArray root = JsonParser.parseString(r.body()).getAsJsonArray();
            StringBuilder sb = new StringBuilder();
            for (var part : root.get(0).getAsJsonArray()) { var a = part.getAsJsonArray(); if (!a.get(0).isJsonNull()) sb.append(a.get(0).getAsString()); }
            String src = root.size() > 2 && !root.get(2).isJsonNull() ? root.get(2).getAsString() : "?";
            Res res = new Res(sb.toString(), src);
            CACHE.put(key, res);
            return res;
        } catch (Exception e) { return null; }
    }
    /** stojí za překlad? (ne příkazy, odkazy, čísla a jednoslovné „gg“, „lol“…) */
    public static boolean worth(String plain) {
        String t = plain.trim();
        return t.length() >= 4 && t.chars().filter(Character::isLetter).count() >= 3 && !t.startsWith("http") && t.contains(" ") || t.length() >= 8;
    }
}
