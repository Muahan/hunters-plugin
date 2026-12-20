/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.kyori.adventure.text.minimessage.tag.resolver.TagResolver
 *  org.bukkit.GameMode
 *  org.bukkit.command.CommandSender
 *  org.bukkit.entity.Entity
 *  org.bukkit.entity.Player
 *  org.bukkit.entity.Projectile
 *  org.bukkit.event.EventHandler
 *  org.bukkit.event.EventPriority
 *  org.bukkit.event.Listener
 *  org.bukkit.event.entity.EntityDamageByEntityEvent
 *  org.bukkit.event.entity.EntityDamageEvent
 *  org.bukkit.event.entity.PlayerDeathEvent
 *  org.bukkit.event.player.PlayerJoinEvent
 *  org.bukkit.event.player.PlayerQuitEvent
 *  org.bukkit.projectiles.ProjectileSource
 */
package com.muahan.hunters.listeners;

import com.muahan.hunters.HuntersPlugin;
import com.muahan.hunters.config.ConfigManager;
import com.muahan.hunters.config.MessagesManager;
import com.muahan.hunters.game.GameManager;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.GameMode;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.projectiles.ProjectileSource;

public final class GameListener
implements Listener {
    private final HuntersPlugin plugin;

    public GameListener(HuntersPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        GameManager game = this.plugin.getGameManager();
        ConfigManager config = this.plugin.getConfigManager();
        MessagesManager messages = this.plugin.getMessages();
        switch (game.state()) {
            case LOBBY: 
            case INTERMISSION: {
                if (config.lobbySet()) {
                    player.teleport(config.lobbyLocation());
                }
                game.tryAutoStart();
                break;
            }
            case STARTING: 
            case SCATTERING: 
            case GRACE: 
            case ACTIVE: 
            case ENDING: {
                player.setGameMode(GameMode.SPECTATOR);
                messages.send((CommandSender)player, "game.join-spectator", new TagResolver[0]);
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        this.plugin.getGameManager().handleQuit(event.getPlayer());
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        GameManager game = this.plugin.getGameManager();
        if (!game.isAliveParticipant(victim)) {
            return;
        }
        event.deathMessage(null);
        com.muahan.hunters.game.Ragdoll.spawn(this.plugin, victim);
        game.handleDeath(victim, victim.getKiller());
    }

    @EventHandler(ignoreCancelled=true)
    public void onDamage(EntityDamageEvent event) {
        Entity entity = event.getEntity();
        if (!(entity instanceof Player)) {
            return;
        }
        Player player = (Player)entity;
        GameManager game = this.plugin.getGameManager();
        switch (game.state()) {
            case LOBBY: 
            case INTERMISSION: 
            case STARTING: {
                event.setCancelled(true);
                break;
            }
            case GRACE: {
                EntityDamageByEntityEvent damageEvent;
                if (!(event instanceof EntityDamageByEntityEvent) || this.resolveAttacker((damageEvent = (EntityDamageByEntityEvent)event).getDamager()) == null || !game.isAliveParticipant(player)) break;
                event.setCancelled(true);
                break;
            }
        }
    }

    private Player resolveAttacker(Entity damager) {
        Projectile projectile;
        ProjectileSource shooter;
        if (damager instanceof Player) {
            Player player = (Player)damager;
            return player;
        }
        if (damager instanceof Projectile && (shooter = (projectile = (Projectile)damager).getShooter()) instanceof Player) {
            Player player = (Player)shooter;
            return player;
        }
        return null;
    }
}

