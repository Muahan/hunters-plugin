/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Material
 *  org.bukkit.configuration.file.YamlConfiguration
 *  org.bukkit.entity.Player
 *  org.bukkit.inventory.EquipmentSlot
 *  org.bukkit.inventory.ItemStack
 */
package com.muahan.hunters.kit;

import com.muahan.hunters.HuntersPlugin;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public final class KitManager {
    private final HuntersPlugin plugin;
    private final List<ItemStack> items = new ArrayList<ItemStack>();

    public KitManager(HuntersPlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        this.items.clear();
        File file = new File(this.plugin.getDataFolder(), "kit.yml");
        if (!file.exists()) {
            this.plugin.saveResource("kit.yml", false);
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration((File)file);
        for (String line : config.getStringList("items")) {
            ItemStack item = this.parse(line);
            if (item == null) continue;
            this.items.add(item);
        }
    }

    private ItemStack parse(String line) {
        if (line == null || line.isBlank()) {
            return null;
        }
        String[] parts = line.trim().split("\\s+");
        String id = parts[0];
        int amount = 1;
        if (parts.length > 1) {
            try {
                amount = Math.max(1, Integer.parseInt(parts[1]));
            }
            catch (NumberFormatException numberFormatException) {
                // empty catch block
            }
        }
        if (id.contains(":")) {
            ItemStack custom = this.plugin.getItemRegistry().create(id, amount);
            if (custom == null) {
                this.plugin.getLogger().warning("kit.yml: bilinmeyen ozel item: " + id);
            }
            return custom;
        }
        Material material = Material.matchMaterial((String)id);
        if (material == null) {
            this.plugin.getLogger().warning("kit.yml: bilinmeyen material: " + id);
            return null;
        }
        return new ItemStack(material, amount);
    }

    public void apply(Player player) {
        if (!this.plugin.getConfigManager().kitEnabled()) {
            return;
        }
        for (ItemStack item : this.items) {
            ItemStack clone = item.clone();
            EquipmentSlot slot = clone.getType().getEquipmentSlot();
            if (slot == null) {
                player.getInventory().addItem(new ItemStack[]{clone});
                continue;
            }
            switch (slot) {
                case HEAD: {
                    player.getInventory().setHelmet(clone);
                    break;
                }
                case CHEST: {
                    player.getInventory().setChestplate(clone);
                    break;
                }
                case LEGS: {
                    player.getInventory().setLeggings(clone);
                    break;
                }
                case FEET: {
                    player.getInventory().setBoots(clone);
                    break;
                }
                case HAND: {
                    player.getInventory().setItemInMainHand(clone);
                    break;
                }
                case OFF_HAND: {
                    player.getInventory().setItemInOffHand(clone);
                }
            }
        }
    }

    public void applyToAll(Iterable<Player> players) {
        for (Player player : players) {
            this.apply(player);
        }
    }
}

