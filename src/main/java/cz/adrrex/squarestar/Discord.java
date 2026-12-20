package cz.adrrex.squarestar;

import com.google.gson.*;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Most chatu hra ⇄ Discord bez externích knihoven.
 * hra → Discord: webhook (jméno + avatar hráče).  Discord → hra: bot čte nové zprávy z jednoho kanálu každé 3 s.
 * Nastavení v config.yml: discord.webhook, discord.token (bot, s povoleným Message Content Intent), discord.channel (ID kanálu).
 */
public final class Discord implements Listener {
    private final SquareStar pl; private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private String webhook = "", token = "", channel = "", last = null; private boolean poll;

    public Discord(SquareStar pl) {
        this.pl = pl; FileConfiguration c = pl.getConfig(); boolean dirty = false;
        for (String k : new String[]{"webhook", "token", "channel"}) if (!c.contains("discord." + k)) { c.set("discord." + k, ""); dirty = true; }
        if (dirty) pl.saveConfig();
        webhook = c.getString("discord.webhook", "").trim(); token = c.getString("discord.token", "").trim(); channel = c.getString("discord.channel", "").trim();
        poll = !token.isEmpty() && !channel.isEmpty();
        if (webhook.isEmpty() && !poll) { pl.getLogger().info("Discord most vypnutý (vyplň discord.webhook / token / channel v config.yml)"); return; }
        Bukkit.getPluginManager().registerEvents(this, pl);
        if (poll) Bukkit.getScheduler().runTaskTimerAsynchronously(pl, this::fetch, 60, 60);
        send("Server", "🟢 **SquareStar** je online!");
        pl.getLogger().info("Discord most zapnut" + (poll ? " (obousměrně)" : " (jen hra → Discord)"));
    }
    public void shutdown() { if (!webhook.isEmpty()) try { post("Server", "🔴 **SquareStar** se vypíná.", null); } catch (Exception ignored) {} }

    private static String clean(String s) { return s.replace("@everyone", "@\u200beveryone").replace("@here", "@\u200bhere"); }
    private void send(String name, String text) { send(name, text, null); }
    private void send(String name, String text, String avatar) {
        if (webhook.isEmpty()) return;
        Bukkit.getScheduler().runTaskAsynchronously(pl, () -> { try { post(name, text, avatar); } catch (Exception ex) { pl.getLogger().warning("Discord webhook: " + ex.getMessage()); } });
    }
    private void post(String name, String text, String avatar) throws Exception {
        JsonObject o = new JsonObject(); o.addProperty("username", name.length() > 32 ? name.substring(0, 32) : name); o.addProperty("content", clean(text.length() > 1900 ? text.substring(0, 1900) : text));
        if (avatar != null) o.addProperty("avatar_url", avatar);
        JsonObject am = new JsonObject(); am.add("parse", new JsonArray()); o.add("allowed_mentions", am);
        http.send(HttpRequest.newBuilder(URI.create(webhook)).header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(o.toString())).build(), HttpResponse.BodyHandlers.discarding());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void chat(AsyncChatEvent e) {
        String t = PlainTextComponentSerializer.plainText().serialize(e.message()); if (t.isBlank()) return;
        send(e.getPlayer().getName(), t, "https://mc-heads.net/avatar/" + e.getPlayer().getName() + "/64");
    }
    @EventHandler public void join(PlayerJoinEvent e) { send("Server", "➕ **" + e.getPlayer().getName() + "** se připojil"); }
    @EventHandler public void quit(PlayerQuitEvent e) { send("Server", "➖ **" + e.getPlayer().getName() + "** odešel"); }
    @EventHandler public void death(PlayerDeathEvent e) { var m = e.deathMessage(); if (m != null) send("Server", "💀 " + PlainTextComponentSerializer.plainText().serialize(m)); }

    private void fetch() {
        try {
            String url = "https://discord.com/api/v10/channels/" + channel + "/messages?limit=" + (last == null ? 1 : 20) + (last == null ? "" : "&after=" + last);
            HttpResponse<String> r = http.send(HttpRequest.newBuilder(URI.create(url)).header("Authorization", "Bot " + token).header("User-Agent", "SquareStar (squarestar.netlify.app, 1)").build(), HttpResponse.BodyHandlers.ofString());
            if (r.statusCode() != 200) { if (r.statusCode() == 401 || r.statusCode() == 403) pl.getLogger().warning("Discord bot: HTTP " + r.statusCode() + " (zkontroluj token a práva bota na kanálu)"); return; }
            JsonArray a = JsonParser.parseString(r.body()).getAsJsonArray(); if (a.isEmpty()) return;
            if (last == null) { last = a.get(0).getAsJsonObject().get("id").getAsString(); return; }   // první spuštění: nepřehrávat starou historii
            for (int i = a.size() - 1; i >= 0; i--) {                       // Discord vrací od nejnovější
                JsonObject m = a.get(i).getAsJsonObject(); String id = m.get("id").getAsString(); if (id.compareTo(last) > 0 || id.length() > last.length()) last = id;
                JsonObject au = m.getAsJsonObject("author"); if ((au.has("bot") && au.get("bot").getAsBoolean()) || m.has("webhook_id")) continue;
                String txt = m.get("content").getAsString().replaceAll("[\\r\\n]+", " ").trim(); if (txt.isEmpty()) continue;
                String name = m.has("member") && m.getAsJsonObject("member").has("nick") && !m.getAsJsonObject("member").get("nick").isJsonNull() ? m.getAsJsonObject("member").get("nick").getAsString()
                        : au.has("global_name") && !au.get("global_name").isJsonNull() ? au.get("global_name").getAsString() : au.get("username").getAsString();
                String line = "&9&l[Discord] &f" + name + "&8: &7" + (txt.length() > 200 ? txt.substring(0, 200) + "…" : txt);
                Bukkit.getScheduler().runTask(pl, () -> Bukkit.getOnlinePlayers().forEach(p -> U.msg(p, line)));
            }
        } catch (Exception ex) { /* síť může chvíli nejít */ }
    }
}
