/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.command.CommandExecutor
 *  org.bukkit.command.PluginCommand
 *  org.bukkit.command.TabCompleter
 *  org.bukkit.event.Listener
 *  org.bukkit.plugin.Plugin
 *  org.bukkit.plugin.PluginManager
 *  org.bukkit.plugin.java.JavaPlugin
 */
package com.muahan.hunters;

import com.muahan.hunters.commands.HuntersCommand;
import com.muahan.hunters.config.ConfigManager;
import com.muahan.hunters.config.MessagesManager;
import com.muahan.hunters.game.GameManager;
import com.muahan.hunters.game.ScatterManager;
import com.muahan.hunters.game.TrapManager;
import com.muahan.hunters.items.CustomItemRegistry;
import com.muahan.hunters.kit.KitManager;
import com.muahan.hunters.listeners.CustomItemListener;
import com.muahan.hunters.listeners.GameListener;
import com.muahan.hunters.listeners.ProtectionListener;
import com.muahan.hunters.loot.LootManager;
import com.muahan.hunters.scoreboard.SidebarManager;
import com.muahan.hunters.stats.StatsManager;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

public final class HuntersPlugin
extends JavaPlugin {
    private ConfigManager configManager;
    private MessagesManager messages;
    private GameManager gameManager;
    private ScatterManager scatterManager;
    private TrapManager trapManager;
    private CustomItemRegistry itemRegistry;
    private KitManager kitManager;
    private LootManager lootManager;
    private StatsManager statsManager;
    private SidebarManager sidebarManager;
    private com.muahan.hunters.weapons.WeaponManager weaponManager;
    private com.muahan.hunters.game.FlightManager flightManager;
    private com.muahan.hunters.game.RevealManager revealManager;
    private com.muahan.hunters.game.RoundCleaner roundCleaner;
    private com.muahan.hunters.game.HudManager hudManager;
    private com.muahan.hunters.game.KillFeedManager killFeedManager;
    private com.muahan.hunters.game.AirdropManager airdropManager;
    private com.muahan.hunters.movement.MovementManager movementManager;

    public void onEnable() {
        this.migrateConfigs();
        this.saveDefaultConfig();
        this.configManager = new ConfigManager(this);
        this.configManager.load();
        this.messages = new MessagesManager(this);
        this.messages.load();
        this.weaponManager = new com.muahan.hunters.weapons.WeaponManager(this);
        this.flightManager = new com.muahan.hunters.game.FlightManager(this);
        this.revealManager = new com.muahan.hunters.game.RevealManager(this);
        this.roundCleaner = new com.muahan.hunters.game.RoundCleaner(this);
        this.movementManager = new com.muahan.hunters.movement.MovementManager(this);
        this.hudManager = new com.muahan.hunters.game.HudManager(this);
        this.killFeedManager = new com.muahan.hunters.game.KillFeedManager(this);
        this.airdropManager = new com.muahan.hunters.game.AirdropManager(this);
        this.itemRegistry = new CustomItemRegistry(this);
        this.itemRegistry.registerDefaults();
        this.kitManager = new KitManager(this);
        this.kitManager.load();
        this.lootManager = new LootManager(this);
        this.lootManager.load();
        this.statsManager = new StatsManager(this);
        this.statsManager.load();
        this.scatterManager = new ScatterManager(this);
        this.trapManager = new TrapManager(this);
        this.gameManager = new GameManager(this, this.scatterManager);
        this.sidebarManager = new SidebarManager(this);
        this.sidebarManager.start();
        this.movementManager.start();
        this.hudManager.start();
        PluginCommand command = this.getCommand("hunters");
        if (command != null) {
            HuntersCommand executor = new HuntersCommand(this);
            command.setExecutor((CommandExecutor)executor);
            command.setTabCompleter((TabCompleter)executor);
        }
        PluginManager pluginManager = this.getServer().getPluginManager();
        pluginManager.registerEvents((Listener)new GameListener(this), (Plugin)this);
        pluginManager.registerEvents((Listener)new ProtectionListener(this), (Plugin)this);
        pluginManager.registerEvents((Listener)new CustomItemListener(this), (Plugin)this);
        pluginManager.registerEvents((Listener)this.lootManager, (Plugin)this);
        pluginManager.registerEvents((Listener)this.roundCleaner, (Plugin)this);
        pluginManager.registerEvents((Listener)this.movementManager, (Plugin)this);
        pluginManager.registerEvents((Listener)this.hudManager, (Plugin)this);
        pluginManager.registerEvents((Listener)new com.muahan.hunters.items.AttachmentMenu(this, 0), (Plugin)this);
        com.muahan.hunters.game.BorderFx borderFx = new com.muahan.hunters.game.BorderFx(this);
        pluginManager.registerEvents((Listener)borderFx, (Plugin)this);
        borderFx.start();
        pluginManager.registerEvents((Listener)new com.muahan.hunters.listeners.CombatListener(this), (Plugin)this);
        this.getLogger().info("Hunters v" + this.getPluginMeta().getVersion() + " etkinlestirildi.");
    }

    public void onDisable() {
        com.muahan.hunters.game.Ragdoll.clearAll();
        if (this.gameManager != null) {
            this.gameManager.shutdown();
        }
        if (this.sidebarManager != null) {
            this.sidebarManager.stop();
        }
        if (this.movementManager != null) {
            this.movementManager.stop();
        }
        if (this.hudManager != null) {
            this.hudManager.stop();
        }
        if (this.statsManager != null) {
            this.statsManager.save();
        }
        this.getLogger().info("Hunters devre disi birakildi.");
    }

    public void reloadAll() {
        this.configManager.load();
        this.messages.load();
        this.kitManager.load();
        this.lootManager.load();
        this.sidebarManager.start();
        if (this.hudManager != null) {
            this.hudManager.reloadPack();
        }
    }

    private static final String RESOURCE_MARKER = "# hunters-config-version: 3";

    /** Eski surum config dosyalarini yedekleyip yenilerini olusturur (lobi/dunya ayarlari korunur). */
    private void migrateConfigs() {
        java.io.File dir = this.getDataFolder();
        dir.mkdirs();
        for (String name : new String[]{"loot.yml", "kit.yml", "messages.yml"}) {
            java.io.File file = new java.io.File(dir, name);
            if (!file.exists()) {
                continue;
            }
            try {
                java.util.List<String> lines = java.nio.file.Files.readAllLines(file.toPath(), java.nio.charset.StandardCharsets.UTF_8);
                if (!lines.isEmpty() && lines.get(0).trim().equals(RESOURCE_MARKER)) {
                    continue;
                }
                java.io.File backup = new java.io.File(dir, name + ".bak");
                java.nio.file.Files.move(file.toPath(), backup.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                this.getLogger().warning(name + " eski surumdu; yedeklendi (" + backup.getName() + ") ve yenisi olusturuldu.");
            } catch (java.io.IOException ex) {
                this.getLogger().warning(name + " tasinamadi: " + ex.getMessage());
            }
        }
        java.io.File cfg = new java.io.File(dir, "config.yml");
        if (!cfg.exists()) {
            return;
        }
        org.bukkit.configuration.file.YamlConfiguration old = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(cfg);
        int oldVersion = old.getInt("config-version", 1);
        if (oldVersion >= 3) {
            return;
        }
        try {
            java.io.File backup = new java.io.File(dir, "config.yml.v" + oldVersion + ".bak");
            java.nio.file.Files.move(cfg.toPath(), backup.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            this.saveResource("config.yml", false);
            java.util.List<String> lines = new java.util.ArrayList<>(java.nio.file.Files.readAllLines(cfg.toPath(), java.nio.charset.StandardCharsets.UTF_8));
            String[][] keep = {
                {"", "language"}, {"", "world"},
                {"lobby", "set"}, {"lobby", "world"}, {"lobby", "x"}, {"lobby", "y"}, {"lobby", "z"}, {"lobby", "yaw"}, {"lobby", "pitch"},
                {"border", "center-x"}, {"border", "center-z"}};
            for (String[] k : keep) {
                String path = k[0].isEmpty() ? k[1] : k[0] + "." + k[1];
                if (old.isSet(path)) {
                    replaceYamlValue(lines, k[0], k[1], String.valueOf(old.get(path)));
                }
            }
            java.nio.file.Files.write(cfg.toPath(), lines, java.nio.charset.StandardCharsets.UTF_8);
            this.getLogger().warning("config.yml eski surumdu; yedeklendi (" + backup.getName() + "). Lobi/dunya ayarlari tasindi.");
        } catch (java.io.IOException ex) {
            this.getLogger().warning("config.yml tasinamadi: " + ex.getMessage());
        }
    }

    private static void replaceYamlValue(java.util.List<String> lines, String section, String key, String value) {
        int i = 0;
        String indent = "";
        if (!section.isEmpty()) {
            while (i < lines.size() && !lines.get(i).equals(section + ":")) {
                i++;
            }
            indent = "  ";
        }
        for (; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.startsWith(indent + key + ":")) {
                lines.set(i, indent + key + ": " + value);
                return;
            }
            if (!section.isEmpty() && i > 0 && !line.isEmpty() && !line.startsWith(" ") && !line.startsWith("#") && !line.equals(section + ":")) {
                return;
            }
        }
    }

    public void resetGrapple() {
        com.muahan.hunters.items.CustomItem item = this.itemRegistry.byId("hunters:grapple");
        if (item instanceof com.muahan.hunters.items.GrappleHook hook) {
            hook.reset();
        }
    }

    public com.muahan.hunters.weapons.WeaponManager getWeaponManager() {
        return this.weaponManager;
    }

    public com.muahan.hunters.game.FlightManager getFlightManager() {
        return this.flightManager;
    }

    public com.muahan.hunters.game.RevealManager getRevealManager() {
        return this.revealManager;
    }

    public com.muahan.hunters.game.RoundCleaner getRoundCleaner() {
        return this.roundCleaner;
    }

    public com.muahan.hunters.movement.MovementManager getMovementManager() {
        return this.movementManager;
    }

    public ConfigManager getConfigManager() {
        return this.configManager;
    }

    public MessagesManager getMessages() {
        return this.messages;
    }

    public GameManager getGameManager() {
        return this.gameManager;
    }

    public ScatterManager getScatterManager() {
        return this.scatterManager;
    }

    public TrapManager getTrapManager() {
        return this.trapManager;
    }

    public CustomItemRegistry getItemRegistry() {
        return this.itemRegistry;
    }

    public KitManager getKitManager() {
        return this.kitManager;
    }

    public LootManager getLootManager() {
        return this.lootManager;
    }

    public StatsManager getStatsManager() {
        return this.statsManager;
    }

    public com.muahan.hunters.game.HudManager getHudManager() {
        return this.hudManager;
    }

    public com.muahan.hunters.game.KillFeedManager getKillFeedManager() {
        return this.killFeedManager;
    }

    public com.muahan.hunters.game.AirdropManager getAirdropManager() {
        return this.airdropManager;
    }
}

