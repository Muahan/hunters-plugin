/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.NamespacedKey
 *  org.bukkit.command.CommandSender
 *  org.bukkit.entity.Player
 *  org.bukkit.entity.Projectile
 *  org.bukkit.event.entity.EntityDamageByEntityEvent
 *  org.bukkit.event.entity.ProjectileHitEvent
 *  org.bukkit.event.player.PlayerInteractEvent
 *  org.bukkit.event.player.PlayerItemConsumeEvent
 *  org.bukkit.inventory.ItemStack
 *  org.bukkit.inventory.meta.ItemMeta
 *  org.bukkit.persistence.PersistentDataType
 *  org.bukkit.plugin.Plugin
 */
package com.muahan.hunters.items;

import com.muahan.hunters.HuntersPlugin;
import com.muahan.hunters.util.TextUtil;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

public abstract class CustomItem {
    private static final String ITEM_KEY = "custom_item";
    private static final String PROJECTILE_KEY = "custom_projectile";
    private final HuntersPlugin plugin;
    private final String id;
    private final Map<UUID, Long> cooldowns = new HashMap<UUID, Long>();

    protected CustomItem(HuntersPlugin plugin, String id) {
        this.plugin = plugin;
        this.id = id;
    }

    public String id() {
        return this.id;
    }

    protected HuntersPlugin plugin() {
        return this.plugin;
    }

    public abstract ItemStack create(int var1);

    public boolean matches(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return false;
        }
        String value = (String)item.getItemMeta().getPersistentDataContainer().get(new NamespacedKey((Plugin)this.plugin, ITEM_KEY), PersistentDataType.STRING);
        return this.id.equals(value);
    }

    protected ItemStack tag(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(new NamespacedKey((Plugin)this.plugin, ITEM_KEY), PersistentDataType.STRING, this.id);
        item.setItemMeta(meta);
        return item;
    }

    protected void tagProjectile(Projectile projectile) {
        projectile.getPersistentDataContainer().set(new NamespacedKey((Plugin)this.plugin, PROJECTILE_KEY), PersistentDataType.STRING, this.id);
    }

    public boolean matchesProjectile(Projectile projectile) {
        String value = (String)projectile.getPersistentDataContainer().get(new NamespacedKey((Plugin)this.plugin, PROJECTILE_KEY), PersistentDataType.STRING);
        return this.id.equals(value);
    }

    public void onInteract(PlayerInteractEvent event) {
    }

    public void onConsume(PlayerItemConsumeEvent event) {
    }

    public void onHitEntity(EntityDamageByEntityEvent event, Player attacker) {
    }

    public void onProjectileHit(ProjectileHitEvent event) {
    }

    protected boolean consumeCooldown(Player player, int seconds) {
        long readyAt;
        long now = System.currentTimeMillis();
        if (now < (readyAt = this.cooldowns.getOrDefault(player.getUniqueId(), 0L).longValue())) {
            int remaining = (int)Math.ceil((double)(readyAt - now) / 1000.0);
            this.plugin.getMessages().send((CommandSender)player, "items.cooldown", TextUtil.tags("seconds", String.valueOf(remaining)));
            return false;
        }
        this.cooldowns.put(player.getUniqueId(), now + (long)seconds * 1000L);
        return true;
    }
}

