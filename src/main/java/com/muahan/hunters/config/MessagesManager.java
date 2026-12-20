/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.kyori.adventure.text.Component
 *  net.kyori.adventure.text.minimessage.MiniMessage
 *  net.kyori.adventure.text.minimessage.tag.resolver.TagResolver
 *  org.bukkit.Bukkit
 *  org.bukkit.command.CommandSender
 *  org.bukkit.configuration.Configuration
 *  org.bukkit.configuration.ConfigurationSection
 *  org.bukkit.configuration.file.FileConfiguration
 *  org.bukkit.configuration.file.YamlConfiguration
 *  org.bukkit.entity.Player
 */
package com.muahan.hunters.config;

import com.muahan.hunters.HuntersPlugin;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.Configuration;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

public final class MessagesManager {
    private final HuntersPlugin plugin;
    private final MiniMessage mini = MiniMessage.miniMessage();
    private final Map<String, String> messages = new HashMap<String, String>();
    private FileConfiguration messagesConfig;
    private String language = "tr";
    private Component prefix = Component.empty();

    public MessagesManager(HuntersPlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        this.messages.clear();
        File file = new File(this.plugin.getDataFolder(), "messages.yml");
        if (!file.exists()) {
            this.plugin.saveResource("messages.yml", false);
        }
        this.messagesConfig = YamlConfiguration.loadConfiguration((File)file);
        try (InputStreamReader reader = new InputStreamReader(this.plugin.getResource("messages.yml"), StandardCharsets.UTF_8);){
            this.messagesConfig.setDefaults((Configuration)YamlConfiguration.loadConfiguration((Reader)reader));
        }
        catch (IOException e) {
            this.plugin.getLogger().warning("messages.yml varsayilanlari okunamadi: " + e.getMessage());
        }
        this.language = this.plugin.getConfigManager().language();
        ConfigurationSection section = this.messagesConfig.getConfigurationSection(this.language);
        if (section == null) {
            this.plugin.getLogger().warning("messages.yml icinde '" + this.language + "' bolumu yok, 'tr' kullaniliyor.");
            this.language = "tr";
            section = this.messagesConfig.getConfigurationSection(this.language);
        }
        if (section == null) {
            this.plugin.getLogger().severe("messages.yml icinde gecerli dil bolumu bulunamadi!");
            return;
        }
        String prefixRaw = section.getString("prefix", "");
        this.prefix = prefixRaw.isBlank() ? Component.empty() : this.mini.deserialize(prefixRaw);
        this.collect(section, "");
    }

    private void collect(ConfigurationSection section, String parentKey) {
        for (String key : section.getKeys(false)) {
            String fullKey;
            String string = fullKey = parentKey.isEmpty() ? key : parentKey + "." + key;
            if (section.isString(key)) {
                this.messages.put(fullKey, section.getString(key));
                continue;
            }
            if (!section.isConfigurationSection(key)) continue;
            this.collect(section.getConfigurationSection(key), fullKey);
        }
    }

    public Component raw(String key, TagResolver ... resolvers) {
        String template = this.messages.get(key);
        if (template == null) {
            return Component.text((String)key);
        }
        return this.mini.deserialize(template, resolvers);
    }

    public Component msg(String key, TagResolver ... resolvers) {
        return this.prefix.append(this.raw(key, resolvers));
    }

    public List<Component> rawList(String key, TagResolver ... resolvers) {
        List<String> lines = this.messagesConfig.getStringList(this.language + "." + key);
        ArrayList<Component> result = new ArrayList<Component>(lines.size());
        for (String line : lines) {
            result.add(this.mini.deserialize(line, resolvers));
        }
        return result;
    }

    public void send(CommandSender sender, String key, TagResolver ... resolvers) {
        sender.sendMessage(this.msg(key, resolvers));
    }

    public void sendRaw(CommandSender sender, String key, TagResolver ... resolvers) {
        sender.sendMessage(this.raw(key, resolvers));
    }

    public void sendList(CommandSender sender, String key, TagResolver ... resolvers) {
        for (Component line : this.rawList(key, resolvers)) {
            sender.sendMessage(line);
        }
    }

    public void broadcast(String key, TagResolver ... resolvers) {
        Bukkit.broadcast((Component)this.msg(key, resolvers));
    }

    public void broadcastRaw(String key, TagResolver ... resolvers) {
        Bukkit.broadcast((Component)this.raw(key, resolvers));
    }

    private final java.util.Map<java.util.UUID, Long> lastActionBar = new java.util.HashMap<>();
    private final java.util.Map<java.util.UUID, Component> lastActionBarComponent = new java.util.HashMap<>();

    public void actionBar(Player player, String key, TagResolver ... resolvers) {
        this.actionBar(player, this.raw(key, resolvers));
    }

    /** Gecici (olay) action bar mesaji gonderir. HUD paketi aciksa paket HUD'una eklenir. */
    public void actionBar(Player player, Component component) {
        long now = System.currentTimeMillis();
        this.lastActionBar.put(player.getUniqueId(), now);
        this.lastActionBarComponent.put(player.getUniqueId(), component);
        if (this.plugin.getHudManager() != null && this.plugin.getHudManager().packActive(player)) {
            this.plugin.getHudManager().flush(player);
            return;
        }
        player.sendActionBar(component);
    }

    /** Gecici (olay) action bar mesaji son {@code ms} icinde gosterildi mi? */
    public boolean recentActionBar(Player player, long ms) {
        Long t = this.lastActionBar.get(player.getUniqueId());
        return t != null && System.currentTimeMillis() - t < ms;
    }

    public Component lastActionBar(Player player) {
        return this.lastActionBarComponent.get(player.getUniqueId());
    }

    public void clearActionBar(Player player) {
        this.lastActionBar.remove(player.getUniqueId());
        this.lastActionBarComponent.remove(player.getUniqueId());
    }

    /** MiniMessage mesajini duz metne cevirir (HUD bitmap fontu icin). */
    public String plain(String key, TagResolver ... resolvers) {
        return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(this.raw(key, resolvers));
    }

    public Component prefix() {
        return this.prefix;
    }

    public Map<String, String> all() {
        return Map.copyOf(this.messages);
    }
}

