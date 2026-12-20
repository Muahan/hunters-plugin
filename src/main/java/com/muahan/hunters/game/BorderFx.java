package com.muahan.hunters.game;

import com.muahan.hunters.HuntersPlugin;
import java.util.Random;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.scheduler.BukkitRunnable;

public final class BorderFx implements Listener {
    private final HuntersPlugin plugin;
    private final Random random = new Random();

    public BorderFx(HuntersPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        new BukkitRunnable() {
            @Override
            public void run() {
                BorderFx.this.fogTick();
            }
        }.runTaskTimer(this.plugin, 20L, 8L);
    }

    private boolean active() {
        GameState state = this.plugin.getGameManager().state();
        return state == GameState.GRACE || state == GameState.ACTIVE;
    }

    private void fogTick() {
        if (!this.active() || !this.plugin.getConfig().getBoolean("border.fog", true)) {
            return;
        }
        World world = this.plugin.getConfigManager().gameWorld();
        if (world == null) {
            return;
        }
        BorderManager border = plugin.getGameManager().borderManager();
        Location c = border.center(world);
        double half = border.size() / 2.0;
        boolean shrinking = this.plugin.getGameManager().borderManager().isShrinking();
        Color color = shrinking ? Color.fromRGB(255, 150, 150) : Color.fromRGB(215, 220, 232);
        Particle.DustOptions dust = new Particle.DustOptions(color, 3.4f);
        for (Player p : this.plugin.getGameManager().alivePlayers()) {
            if (p.getWorld() != world) {
                continue;
            }
            Location l = p.getLocation();
            double px = l.getX() - c.getX();
            double pz = l.getZ() - c.getZ();
            double[] dist = {half - px, half + px, half - pz, half + pz};
            for (int wall = 0; wall < 4; wall++) {
                if (Math.abs(dist[wall]) > 22.0) {
                    continue;
                }
                for (int i = 0; i < 26; i++) {
                    double along = (this.random.nextDouble() - 0.5) * 36.0;
                    double y = l.getY() - 3 + this.random.nextDouble() * 12.0;
                    // duvarin icinde ince, disinda kalin sis
                    double depth = (this.random.nextDouble() - 0.35) * 5.0;
                    double x;
                    double z;
                    switch (wall) {
                        case 0 -> { x = c.getX() + half + depth; z = l.getZ() + along; }
                        case 1 -> { x = c.getX() - half - depth; z = l.getZ() + along; }
                        case 2 -> { x = l.getX() + along; z = c.getZ() + half + depth; }
                        default -> { x = l.getX() + along; z = c.getZ() - half - depth; }
                    }
                    if (Math.abs((wall < 2 ? pz : px) + along) > half) continue;
                    p.spawnParticle(Particle.DUST, x, y, z, 1, 0, 0, 0, 0, dust);
                }
            }
        }
    }

}
