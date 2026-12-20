/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Bukkit
 *  org.bukkit.OfflinePlayer
 *  org.bukkit.configuration.file.YamlConfiguration
 */
package com.muahan.hunters.stats;

import com.muahan.hunters.HuntersPlugin;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.YamlConfiguration;

public final class StatsManager {
    private final HuntersPlugin plugin;
    private final Map<UUID, Entry> entries = new HashMap<UUID, Entry>();

    public StatsManager(HuntersPlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        this.entries.clear();
        File file = new File(this.plugin.getDataFolder(), "stats.yml");
        if (!file.exists()) {
            return;
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration((File)file);
        for (String key : config.getKeys(false)) {
            UUID uuid;
            try {
                uuid = UUID.fromString(key);
            }
            catch (IllegalArgumentException ignored) {
                continue;
            }
            Entry entry = new Entry();
            entry.name = config.getString(key + ".name", "");
            entry.kills = config.getInt(key + ".kills", 0);
            entry.deaths = config.getInt(key + ".deaths", 0);
            entry.wins = config.getInt(key + ".wins", 0);
            entry.rounds = config.getInt(key + ".rounds", 0);
            this.entries.put(uuid, entry);
        }
    }

    public void save() {
        YamlConfiguration config = new YamlConfiguration();
        for (Map.Entry<UUID, Entry> mapEntry : this.entries.entrySet()) {
            String path = mapEntry.getKey().toString();
            Entry entry = mapEntry.getValue();
            config.set(path + ".name", (Object)entry.name);
            config.set(path + ".kills", (Object)entry.kills);
            config.set(path + ".deaths", (Object)entry.deaths);
            config.set(path + ".wins", (Object)entry.wins);
            config.set(path + ".rounds", (Object)entry.rounds);
        }
        try {
            config.save(new File(this.plugin.getDataFolder(), "stats.yml"));
        }
        catch (IOException e) {
            this.plugin.getLogger().warning("stats.yml kaydedilemedi: " + e.getMessage());
        }
    }

    private Entry entry(UUID uuid) {
        return this.entries.computeIfAbsent(uuid, id -> {
            Entry created = new Entry();
            OfflinePlayer offline = Bukkit.getOfflinePlayer((UUID)id);
            if (offline.getName() != null) {
                created.name = offline.getName();
            }
            return created;
        });
    }

    public void recordKill(UUID player) {
        if (!this.plugin.getConfigManager().statsEnabled()) {
            return;
        }
        ++this.entry((UUID)player).kills;
    }

    public void recordDeath(UUID player) {
        if (!this.plugin.getConfigManager().statsEnabled()) {
            return;
        }
        ++this.entry((UUID)player).deaths;
    }

    public void recordWin(UUID player) {
        if (!this.plugin.getConfigManager().statsEnabled()) {
            return;
        }
        ++this.entry((UUID)player).wins;
    }

    public void recordRound(UUID player) {
        if (!this.plugin.getConfigManager().statsEnabled()) {
            return;
        }
        ++this.entry((UUID)player).rounds;
    }

    public Snapshot snapshot(UUID uuid) {
        Entry entry = this.entries.get(uuid);
        if (entry == null) {
            return null;
        }
        return new Snapshot(entry.name, entry.kills, entry.deaths, entry.wins, entry.rounds);
    }

    public Snapshot findByName(String name) {
        for (Map.Entry<UUID, Entry> mapEntry : this.entries.entrySet()) {
            if (!mapEntry.getValue().name.equalsIgnoreCase(name)) continue;
            return this.snapshot(mapEntry.getKey());
        }
        return null;
    }

    private static final class Entry {
        String name = "";
        int kills;
        int deaths;
        int wins;
        int rounds;

        private Entry() {
        }
    }

    public record Snapshot(String name, int kills, int deaths, int wins, int rounds) {
    }
}

