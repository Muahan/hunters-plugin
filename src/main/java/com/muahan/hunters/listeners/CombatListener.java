package com.muahan.hunters.listeners;

import com.muahan.hunters.HuntersPlugin;
import com.muahan.hunters.items.CustomItem;
import com.muahan.hunters.items.GunItem;
import com.muahan.hunters.util.Fx;
import com.muahan.hunters.util.TextUtil;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;

/** Kan partikulleri, ok kafa vurusu, silah yeniden doldurma (F) ve slot degisimi. */
public final class CombatListener implements Listener {
    private static final double ARROW_HEADSHOT_MULTIPLIER = 1.5;
    private final HuntersPlugin plugin;

    public CombatListener(HuntersPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player victim) || !this.plugin.getGameManager().isAliveParticipant(victim)) {
            return;
        }
        double dmg = event.getFinalDamage();
        if (dmg <= 0.0) {
            return;
        }
        if (event instanceof EntityDamageByEntityEvent byEntity && byEntity.getDamager() instanceof Player shooter) {
            ItemStack held = shooter.getInventory().getItemInMainHand();
            CustomItem custom = this.plugin.getItemRegistry().fromItem(held);
            if (custom instanceof GunItem) {
                return; // silah kendi efektini uygular
            }
        }
        Fx.blood(victim, dmg, false);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onArrowHit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof AbstractArrow arrow) || !(arrow.getShooter() instanceof Player shooter)) {
            return;
        }
        if (!(event.getEntity() instanceof LivingEntity target) || target == shooter) {
            return;
        }
        boolean head = arrow.getLocation().getY() >= target.getBoundingBox().getMaxY() - 0.5;
        if (!head) {
            return;
        }
        event.setDamage(event.getDamage() * ARROW_HEADSHOT_MULTIPLIER);
        Fx.blood(target, event.getDamage(), true);
        shooter.playSound(shooter.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, 1.0f, 1.0f);
        shooter.playSound(shooter.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 0.6f);
        this.plugin.getMessages().actionBar(shooter, "combat.headshot",
            TextUtil.tags("damage", String.format("%.1f", event.getDamage())));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent event) {
        // F tusu: ana elde silah varken (veya ikincil elde) sarjor degistir; esya takasini engelle
        CustomItem main = this.plugin.getItemRegistry().fromItem(event.getPlayer().getInventory().getItemInMainHand());
        CustomItem off = this.plugin.getItemRegistry().fromItem(event.getOffHandItem());
        if (main instanceof GunItem || off instanceof GunItem) {
            event.setCancelled(true);
            this.plugin.getWeaponManager().reload(event.getPlayer());
        }
    }

    @EventHandler
    public void onHeld(PlayerItemHeldEvent event) {
        this.plugin.getWeaponManager().cancelReload(event.getPlayer());
        this.plugin.getWeaponManager().unscope(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        this.plugin.getWeaponManager().cancelReload(event.getPlayer());
        this.plugin.getWeaponManager().unscope(event.getPlayer());
    }
}
