/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.kyori.adventure.text.Component
 *  net.kyori.adventure.text.TextComponent
 *  net.kyori.adventure.text.format.TextColor
 *  net.kyori.adventure.text.format.TextDecoration
 *  org.bukkit.Location
 *  org.bukkit.Material
 *  org.bukkit.Particle
 *  org.bukkit.Sound
 *  org.bukkit.World
 *  org.bukkit.entity.Entity
 *  org.bukkit.entity.Player
 *  org.bukkit.entity.Projectile
 *  org.bukkit.entity.Snowball
 *  org.bukkit.event.block.Action
 *  org.bukkit.event.entity.ProjectileHitEvent
 *  org.bukkit.event.player.PlayerInteractEvent
 *  org.bukkit.inventory.EquipmentSlot
 *  org.bukkit.inventory.ItemStack
 *  org.bukkit.inventory.meta.ItemMeta
 *  org.bukkit.plugin.Plugin
 *  org.bukkit.potion.PotionEffect
 *  org.bukkit.potion.PotionEffectType
 *  org.bukkit.projectiles.ProjectileSource
 *  org.bukkit.scheduler.BukkitRunnable
 *  org.bukkit.util.Vector
 */
package com.muahan.hunters.items;

import com.muahan.hunters.HuntersPlugin;
import com.muahan.hunters.game.GameManager;
import com.muahan.hunters.items.CustomItem;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Snowball;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.projectiles.ProjectileSource;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

public final class SmokeBomb
extends CustomItem {
    private static final int COOLDOWN_SECONDS = 3;
    private static final int CLOUD_DURATION_TICKS = 160;
    private static final double BLINDNESS_RADIUS = 4.0;
    private static final int BLINDNESS_SECONDS = 6;

    public SmokeBomb(HuntersPlugin plugin) {
        super(plugin, "hunters:smoke_bomb");
    }

    @Override
    public ItemStack create(int amount) {
        ItemStack item = new ItemStack(Material.SNOWBALL, amount);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(((TextComponent)Component.text((String)"Duman Bombas\u0131").color(TextColor.color((int)0x888888))).decoration(TextDecoration.ITALIC, false));
        meta.lore(List.of((TextComponent)((TextComponent)Component.text((String)"F\u0131rlat: sis bulutu olu\u015fturur,").color(TextColor.color((int)0xAAAAAA))).decoration(TextDecoration.ITALIC, false), (TextComponent)((TextComponent)Component.text((String)"i\u00e7indeki d\u00fc\u015fmanlar k\u00f6r olur.").color(TextColor.color((int)0xAAAAAA))).decoration(TextDecoration.ITALIC, false)));
        item.setItemMeta(meta);
        return this.tag(item);
    }

    @Override
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Player player = event.getPlayer();
        GameManager game = this.plugin().getGameManager();
        if (!game.isAliveParticipant(player)) {
            return;
        }
        event.setCancelled(true);
        if (!this.consumeCooldown(player, 3)) {
            return;
        }
        ItemStack item = event.getItem();
        if (item == null) {
            return;
        }
        item.setAmount(item.getAmount() - 1);
        Snowball snowball = (Snowball)player.getWorld().spawn(player.getEyeLocation(), Snowball.class);
        snowball.setShooter((ProjectileSource)player);
        Vector direction = player.getEyeLocation().getDirection();
        snowball.setVelocity(direction.multiply(1.5));
        this.tagProjectile((Projectile)snowball);
        player.playSound(player.getLocation(), Sound.ENTITY_SNOWBALL_THROW, 1.0f, 0.7f);
    }

    @Override
    public void onProjectileHit(ProjectileHitEvent event) {
        Player p;
        final Location center = event.getEntity().getLocation();
        final World world = center.getWorld();
        if (world == null) {
            return;
        }
        world.playSound(center, Sound.ENTITY_GENERIC_EXTINGUISH_FIRE, 1.5f, 0.8f);
        GameManager game = this.plugin().getGameManager();
        ProjectileSource projectileSource = event.getEntity().getShooter();
        Player thrower = projectileSource instanceof Player ? (p = (Player)projectileSource) : null;
        for (Entity entity : world.getNearbyEntities(center, 4.0, 4.0, 4.0)) {
            if (!(entity instanceof Player)) continue;
            Player player = (Player)entity;
            if (thrower != null && player.equals((Object)thrower) || !game.isAliveParticipant(player)) continue;
            player.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 120, 0));
            player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 120, 0));
        }
        new BukkitRunnable(){
            int ticks = 0;

            public void run() {
                if (this.ticks >= 160) {
                    this.cancel();
                    return;
                }
                this.ticks += 5;
                world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, center.clone().add(0.0, 0.5, 0.0), 12, 1.8, 1.0, 1.8, 0.01);
                world.spawnParticle(Particle.SMOKE, center.clone().add(0.0, 1.0, 0.0), 20, 2.2, 1.4, 2.2, 0.02);
            }
        }.runTaskTimer((Plugin)this.plugin(), 0L, 5L);
    }
}

