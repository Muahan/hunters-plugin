/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.NamespacedKey
 *  org.bukkit.inventory.ItemStack
 *  org.bukkit.persistence.PersistentDataType
 *  org.bukkit.plugin.Plugin
 */
package com.muahan.hunters.items;

import com.muahan.hunters.HuntersPlugin;
import com.muahan.hunters.items.CustomItem;
import com.muahan.hunters.items.GoldenHeart;
import com.muahan.hunters.items.HuntersTrap;
import com.muahan.hunters.items.SmokeBomb;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

public final class CustomItemRegistry {
    private final HuntersPlugin plugin;
    private final Map<String, CustomItem> byId = new LinkedHashMap<String, CustomItem>();

    public CustomItemRegistry(HuntersPlugin plugin) {
        this.plugin = plugin;
    }

    public void registerDefaults() {
        for (com.muahan.hunters.weapons.GunType type : com.muahan.hunters.weapons.GunType.values()) {
            this.register(new GunItem(this.plugin, type));
        }
        for (HealItem.Kind kind : HealItem.Kind.values()) {
            this.register(new HealItem(this.plugin, kind));
        }
        this.register(new GrappleHook(this.plugin));
        this.register(new KnifeItem(this.plugin));
        this.register(new GoldenHeart(this.plugin));
        this.register(new SmokeBomb(this.plugin));
        this.register(new HuntersTrap(this.plugin));
        for (AmmoBox.Kind kind : AmmoBox.Kind.values()) {
            this.register(new AmmoBox(this.plugin, kind));
        }
        for (com.muahan.hunters.weapons.AttachmentType type : com.muahan.hunters.weapons.AttachmentType.values()) {
            this.register(new AttachmentItem(this.plugin, type));
        }
    }

    public void register(CustomItem item) {
        this.byId.put(item.id(), item);
    }

    public CustomItem byId(String id) {
        return id == null ? null : this.byId.get(id);
    }

    public Collection<CustomItem> all() {
        return this.byId.values();
    }

    public CustomItem fromItem(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return null;
        }
        String id = (String)item.getItemMeta().getPersistentDataContainer().get(new NamespacedKey((Plugin)this.plugin, "custom_item"), PersistentDataType.STRING);
        return this.byId(id);
    }

    public ItemStack create(String id, int amount) {
        CustomItem item = this.byId(id);
        return item == null ? null : item.create(amount);
    }
}

