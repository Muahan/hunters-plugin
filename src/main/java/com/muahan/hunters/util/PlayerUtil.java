/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.GameMode
 *  org.bukkit.Location
 *  org.bukkit.entity.Player
 *  org.bukkit.potion.PotionEffect
 */
package com.muahan.hunters.util;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;

public final class PlayerUtil {
    private PlayerUtil() {
    }

    public static void reset(Player player) {
        player.getInventory().clear();
        player.getInventory().setArmorContents(null);
        player.setGameMode(GameMode.SURVIVAL);
        for (PotionEffect effect : player.getActivePotionEffects()) {
            player.removePotionEffect(effect.getType());
        }
        player.setHealth(20.0);
        player.setFoodLevel(20);
        player.setSaturation(5.0f);
        player.setFireTicks(0);
        player.setExp(0.0f);
        player.setLevel(0);
        player.setFallDistance(0.0f);
        player.setFreezeTicks(0);
        player.setInvulnerable(false);
        player.setGlowing(false);
        player.setAllowFlight(false);
    }

    public static void teleportToLobby(Player player, Location lobbyLocation, Location fallback) {
        Location target;
        Location location = target = lobbyLocation != null ? lobbyLocation : fallback;
        if (target != null && target.getWorld() != null) {
            player.teleport(target);
        }
    }
}

