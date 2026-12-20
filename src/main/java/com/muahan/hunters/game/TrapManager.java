/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.kyori.adventure.text.minimessage.tag.resolver.TagResolver
 *  org.bukkit.Bukkit
 *  org.bukkit.Location
 *  org.bukkit.Particle
 *  org.bukkit.Sound
 *  org.bukkit.World
 *  org.bukkit.command.CommandSender
 *  org.bukkit.entity.Entity
 *  org.bukkit.entity.Player
 *  org.bukkit.plugin.Plugin
 *  org.bukkit.potion.PotionEffect
 *  org.bukkit.potion.PotionEffectType
 *  org.bukkit.scheduler.BukkitTask
 */
package com.muahan.hunters.game;

import com.muahan.hunters.HuntersPlugin;
import com.muahan.hunters.game.GameManager;
import com.muahan.hunters.util.TextUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

public final class TrapManager {
    private static final long EXPIRE_MILLIS = 60000L;
    private static final double TRIGGER_RADIUS = 1.3;
    private final HuntersPlugin plugin;
    private final List<Trap> traps = new ArrayList<Trap>();
    private BukkitTask task;

    public TrapManager(HuntersPlugin plugin) {
        this.plugin = plugin;
    }

    public void place(Player owner, Location location) {
        this.traps.add(new Trap(owner.getUniqueId(), location.clone(), System.currentTimeMillis() + 60000L));
        this.start();
    }

    private void start() {
        if (this.task != null) {
            return;
        }
        this.task = Bukkit.getScheduler().runTaskTimer((Plugin)this.plugin, this::tick, 2L, 2L);
    }

    private void tick() {
        if (this.traps.isEmpty()) {
            if (this.task != null) {
                this.task.cancel();
                this.task = null;
            }
            return;
        }
        long now = System.currentTimeMillis();
        Iterator<Trap> iterator = this.traps.iterator();
        block0: while (iterator.hasNext()) {
            Trap trap = iterator.next();
            if (now > trap.expiresAt()) {
                iterator.remove();
                continue;
            }
            World world = trap.location().getWorld();
            if (world == null) {
                iterator.remove();
                continue;
            }
            world.spawnParticle(Particle.CRIT, trap.location().clone().add(0.0, 0.15, 0.0), 2, 0.2, 0.05, 0.2, 0.0);
            GameManager game = this.plugin.getGameManager();
            if (!game.isRunning()) continue;
            for (Entity entity : world.getNearbyEntities(trap.location(), 1.3, 1.2, 1.3)) {
                Player player;
                if (!(entity instanceof Player) || (player = (Player)entity).getUniqueId().equals(trap.owner()) || !game.isAliveParticipant(player)) continue;
                this.trigger(trap, player);
                iterator.remove();
                continue block0;
            }
        }
    }

    private void trigger(Trap trap, Player victim) {
        victim.damage(4.0);
        victim.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 100, 1));
        victim.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 100, 0));
        World world = victim.getWorld();
        world.playSound(victim.getLocation(), Sound.BLOCK_TRIPWIRE_ATTACH, 1.2f, 0.8f);
        this.plugin.getMessages().send((CommandSender)victim, "items.trap-triggered", new TagResolver[0]);
        Player owner = Bukkit.getPlayer((UUID)trap.owner());
        if (owner != null) {
            this.plugin.getMessages().send((CommandSender)owner, "items.trap-caught", TextUtil.tags("player", victim.getName()));
        }
    }

    public void clear() {
        this.traps.clear();
    }

    private record Trap(UUID owner, Location location, long expiresAt) {
    }
}

