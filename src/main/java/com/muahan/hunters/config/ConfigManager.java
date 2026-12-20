/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Bukkit
 *  org.bukkit.Location
 *  org.bukkit.World
 *  org.bukkit.configuration.file.FileConfiguration
 *  org.bukkit.plugin.java.JavaPlugin
 */
package com.muahan.hunters.config;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public final class ConfigManager {
    private final JavaPlugin plugin;
    private String language = "tr";
    private World gameWorld;
    private Location lobbyLocation;
    private boolean lobbySet;
    private int minPlayers = 2;
    private int maxPlayers = 24;
    private int countdownSeconds = 15;
    private int gracePeriodSeconds = 30;
    private int intermissionSeconds = 20;
    private boolean autoNextRound = true;
    private double minScatterDistance = 40.0;
    private int maxScatterAttempts = 60;
    private double borderCenterX;
    private double borderCenterZ;
    private double borderStartSize = 400.0;
    private int borderWarningDistance = 5;
    private final List<BorderPhase> borderPhases = new ArrayList<BorderPhase>();
    private int chestsPerRound = 40;
    private int commonWeight = 60;
    private int rareWeight = 30;
    private int epicWeight = 10;
    private boolean kitEnabled = true;
    private boolean scoreboardEnabled = true;
    private boolean statsEnabled = true;
    // silah eklentileri
    private int attachmentSlots = 3;
    // airdrop
    private boolean airdropEnabled = true;
    private int airdropFirstDelaySeconds = 75;
    private int airdropIntervalSeconds = 120;
    private int airdropMaxDrops = 3;
    private int airdropFallHeight = 45;
    private double airdropFallSpeed = 0.55;
    // kill feed
    private boolean killFeedEnabled = true;
    private int killFeedLines = 5;
    private long killFeedTtlMs = 8000L;
    // resource pack HUD
    private boolean hudEnabled = true;
    private int hudPort = 8123;
    private String hudPublicUrl = "";
    private boolean hudRequired = false;
    private int hudPackFormat = 75;
    // minimap
    private boolean minimapEnabled = true;
    private double minimapRange = 64.0;

    public ConfigManager(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        this.plugin.reloadConfig();
        FileConfiguration c = this.plugin.getConfig();
        this.language = c.getString("language", "tr");
        this.gameWorld = this.resolveWorld(c.getString("world", "world"));
        this.lobbySet = c.getBoolean("lobby.set", false);
        this.lobbyLocation = this.readLocation(c, "lobby");
        this.minPlayers = c.getInt("game.min-players", 2);
        this.maxPlayers = c.getInt("game.max-players", 24);
        this.countdownSeconds = c.getInt("game.countdown-seconds", 15);
        this.gracePeriodSeconds = c.getInt("game.grace-period-seconds", 30);
        this.intermissionSeconds = c.getInt("game.intermission-seconds", 20);
        this.autoNextRound = c.getBoolean("game.auto-next-round", true);
        this.minScatterDistance = c.getDouble("game.scatter.min-distance-between-players", 40.0);
        this.maxScatterAttempts = c.getInt("game.scatter.max-attempts-per-player", 60);
        this.borderCenterX = c.getDouble("border.center-x", 0.0);
        this.borderCenterZ = c.getDouble("border.center-z", 0.0);
        this.borderStartSize = c.getDouble("border.start-size", 400.0);
        this.borderWarningDistance = c.getInt("border.warning-distance", 5);
        this.borderPhases.clear();
        for (Map map : c.getMapList("border.phases")) {
            this.borderPhases.add(new BorderPhase(ConfigManager.num(map.get("delay"), 0), ConfigManager.num(map.get("new-size"), 100), ConfigManager.num(map.get("duration"), 30), map.get("damage") instanceof Number dn ? dn.doubleValue() : 1.0));
        }
        this.chestsPerRound = c.getInt("loot.chests-per-round", 40);
        this.commonWeight = c.getInt("loot.tier-weights.common", 60);
        this.rareWeight = c.getInt("loot.tier-weights.rare", 30);
        this.epicWeight = c.getInt("loot.tier-weights.epic", 10);
        this.kitEnabled = c.getBoolean("kit.enabled", true);
        this.scoreboardEnabled = c.getBoolean("scoreboard.enabled", true);
        this.statsEnabled = c.getBoolean("stats.enabled", true);
        this.attachmentSlots = Math.max(1, Math.min(9, c.getInt("attachments.max-slots", 3)));
        this.airdropEnabled = c.getBoolean("airdrop.enabled", true);
        this.airdropFirstDelaySeconds = Math.max(5, c.getInt("airdrop.first-delay-seconds", 75));
        this.airdropIntervalSeconds = Math.max(10, c.getInt("airdrop.interval-seconds", 120));
        this.airdropMaxDrops = Math.max(0, c.getInt("airdrop.max-drops-per-round", 3));
        this.airdropFallHeight = Math.max(10, c.getInt("airdrop.fall-height", 45));
        this.airdropFallSpeed = Math.max(0.1, Math.min(3.0, c.getDouble("airdrop.fall-speed", 0.55)));
        this.killFeedEnabled = c.getBoolean("killfeed.enabled", true);
        this.killFeedLines = Math.max(1, Math.min(10, c.getInt("killfeed.lines", 5)));
        this.killFeedTtlMs = Math.max(1000L, c.getLong("killfeed.duration-seconds", 8L) * 1000L);
        this.hudEnabled = c.getBoolean("hud.enabled", true);
        this.hudPort = Math.max(1024, Math.min(65535, c.getInt("hud.port", 8123)));
        this.hudPublicUrl = c.getString("hud.public-url", "");
        if (this.hudPublicUrl == null) {
            this.hudPublicUrl = "";
        }
        this.hudRequired = c.getBoolean("hud.required", false);
        this.hudPackFormat = Math.max(1, c.getInt("hud.pack-format", 75));
        this.minimapEnabled = c.getBoolean("minimap.enabled", true);
        this.minimapRange = Math.max(16.0, Math.min(512.0, c.getDouble("minimap.range", 64.0)));
    }

    private static int num(Object value, int fallback) {
        int n;
        if (value instanceof Number) {
            Number number = (Number)value;
            n = number.intValue();
        } else {
            n = fallback;
        }
        return n;
    }

    private World resolveWorld(String name) {
        World world;
        World world2 = world = name == null ? null : Bukkit.getWorld((String)name);
        if (world == null && !Bukkit.getWorlds().isEmpty()) {
            world = (World)Bukkit.getWorlds().get(0);
        }
        return world;
    }

    private Location readLocation(FileConfiguration c, String path) {
        World world = this.resolveWorld(c.getString(path + ".world", "world"));
        return new Location(world, c.getDouble(path + ".x"), c.getDouble(path + ".y"), c.getDouble(path + ".z"), (float)c.getDouble(path + ".yaw"), (float)c.getDouble(path + ".pitch"));
    }

    public void setLobbyLocation(Location location) {
        this.lobbyLocation = location.clone();
        this.lobbySet = true;
        FileConfiguration c = this.plugin.getConfig();
        c.set("lobby.set", (Object)true);
        c.set("lobby.world", (Object)(location.getWorld() == null ? "world" : location.getWorld().getName()));
        c.set("lobby.x", (Object)location.getX());
        c.set("lobby.y", (Object)location.getY());
        c.set("lobby.z", (Object)location.getZ());
        c.set("lobby.yaw", (Object)location.getYaw());
        c.set("lobby.pitch", (Object)location.getPitch());
        this.plugin.saveConfig();
    }

    public void setBorderCenter(Location location) {
        this.borderCenterX = location.getX();
        this.borderCenterZ = location.getZ();
        FileConfiguration c = this.plugin.getConfig();
        c.set("border.center-x", (Object)location.getX());
        c.set("border.center-z", (Object)location.getZ());
        this.plugin.saveConfig();
    }

    public String language() {
        return this.language;
    }

    public World gameWorld() {
        return this.gameWorld;
    }

    public Location lobbyLocation() {
        return this.lobbyLocation == null ? null : this.lobbyLocation.clone();
    }

    public boolean lobbySet() {
        return this.lobbySet;
    }

    public int minPlayers() {
        return this.minPlayers;
    }

    public int maxPlayers() {
        return this.maxPlayers;
    }

    public int countdownSeconds() {
        return this.countdownSeconds;
    }

    public int gracePeriodSeconds() {
        return this.gracePeriodSeconds;
    }

    public int intermissionSeconds() {
        return this.intermissionSeconds;
    }

    public boolean autoNextRound() {
        return this.autoNextRound;
    }

    public double minScatterDistance() {
        return this.minScatterDistance;
    }

    public int maxScatterAttempts() {
        return this.maxScatterAttempts;
    }

    public double borderCenterX() {
        return this.borderCenterX;
    }

    public double borderCenterZ() {
        return this.borderCenterZ;
    }

    public double borderStartSize() {
        return this.borderStartSize;
    }

    public int borderWarningDistance() {
        return this.borderWarningDistance;
    }

    public List<BorderPhase> borderPhases() {
        return List.copyOf(this.borderPhases);
    }

    public int chestsPerRound() {
        return this.chestsPerRound;
    }

    public int commonWeight() {
        return this.commonWeight;
    }

    public int rareWeight() {
        return this.rareWeight;
    }

    public int epicWeight() {
        return this.epicWeight;
    }

    public boolean kitEnabled() {
        return this.kitEnabled;
    }

    public boolean scoreboardEnabled() {
        return this.scoreboardEnabled;
    }

    public boolean statsEnabled() {
        return this.statsEnabled;
    }

    public int attachmentSlots() {
        return this.attachmentSlots;
    }

    public boolean airdropEnabled() {
        return this.airdropEnabled;
    }

    public int airdropFirstDelaySeconds() {
        return this.airdropFirstDelaySeconds;
    }

    public int airdropIntervalSeconds() {
        return this.airdropIntervalSeconds;
    }

    public int airdropMaxDrops() {
        return this.airdropMaxDrops;
    }

    public int airdropFallHeight() {
        return this.airdropFallHeight;
    }

    public double airdropFallSpeed() {
        return this.airdropFallSpeed;
    }

    public boolean killFeedEnabled() {
        return this.killFeedEnabled;
    }

    public int killFeedLines() {
        return this.killFeedLines;
    }

    public long killFeedTtlMs() {
        return this.killFeedTtlMs;
    }

    public boolean hudEnabled() {
        return this.hudEnabled;
    }

    public int hudPort() {
        return this.hudPort;
    }

    public String hudPublicUrl() {
        return this.hudPublicUrl == null ? "" : this.hudPublicUrl;
    }

    public boolean hudRequired() {
        return this.hudRequired;
    }

    public int hudPackFormat() {
        return this.hudPackFormat;
    }

    public boolean minimapEnabled() {
        return this.minimapEnabled;
    }

    public double minimapRange() {
        return this.minimapRange;
    }

    public boolean hudActive() {
        return this.hudEnabled && this.minimapSupported();
    }

    /** 1.21.11 (resource pack format 75+) core shader HUD destegi. */
    private boolean minimapSupported() {
        return this.hudPackFormat >= 75;
    }

    public record BorderPhase(int delaySeconds, int newSize, int durationSeconds, double damage) {
    }
}

