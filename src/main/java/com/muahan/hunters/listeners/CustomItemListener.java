/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.entity.Entity
 *  org.bukkit.entity.Player
 *  org.bukkit.entity.Projectile
 *  org.bukkit.event.EventHandler
 *  org.bukkit.event.EventPriority
 *  org.bukkit.event.Listener
 *  org.bukkit.event.entity.EntityDamageByEntityEvent
 *  org.bukkit.event.entity.ProjectileHitEvent
 *  org.bukkit.event.player.PlayerInteractEvent
 *  org.bukkit.event.player.PlayerItemConsumeEvent
 */
package com.muahan.hunters.listeners;

import com.muahan.hunters.HuntersPlugin;
import com.muahan.hunters.items.CustomItem;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;

public final class CustomItemListener
implements Listener {
    private final HuntersPlugin plugin;

    public CustomItemListener(HuntersPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority=EventPriority.LOWEST)
    public void onInteract(PlayerInteractEvent event) {
        CustomItem item = this.plugin.getItemRegistry().fromItem(event.getItem());
        if (item != null) {
            item.onInteract(event);
        }
    }

    @EventHandler(ignoreCancelled=true)
    public void onConsume(PlayerItemConsumeEvent event) {
        CustomItem item = this.plugin.getItemRegistry().fromItem(event.getItem());
        if (item != null) {
            item.onConsume(event);
        }
    }

    @EventHandler(ignoreCancelled=true)
    public void onHitEntity(EntityDamageByEntityEvent event) {
        Entity entity = event.getDamager();
        if (!(entity instanceof Player)) {
            return;
        }
        Player attacker = (Player)entity;
        CustomItem item = this.plugin.getItemRegistry().fromItem(attacker.getInventory().getItemInMainHand());
        if (item != null) {
            item.onHitEntity(event, attacker);
        }
    }

    @EventHandler(ignoreCancelled=true)
    public void onProjectileHit(ProjectileHitEvent event) {
        Projectile projectile = event.getEntity();
        CustomItem item = this.plugin.getItemRegistry().all().stream().filter(custom -> custom.matchesProjectile(projectile)).findFirst().orElse(null);
        if (item != null) {
            item.onProjectileHit(event);
        }
    }
}

