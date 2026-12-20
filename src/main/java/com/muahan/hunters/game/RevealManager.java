package com.muahan.hunters.game;

import com.muahan.hunters.HuntersPlugin;
import com.muahan.hunters.util.TextUtil;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

/** Alan kuculdugunda periyodik olarak hayattaki oyuncularin yerini acik eder. */
public final class RevealManager {
    private final HuntersPlugin plugin;
    private BukkitTask task;
    private int countdown;
    private boolean active;

    public RevealManager(HuntersPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        this.stop();
        this.countdown = this.interval();
        this.task = new BukkitRunnable() {
            @Override
            public void run() {
                RevealManager.this.tick();
            }
        }.runTaskTimer(this.plugin, 20L, 20L);
    }

    public void stop() {
        if (this.task != null) {
            this.task.cancel();
            this.task = null;
        }
        this.active = false;
    }

    public boolean isActive() {
        return this.active;
    }

    public int secondsUntilReveal() {
        return this.active ? Math.max(0, this.countdown) : -1;
    }

    private int interval() {
        return Math.max(10, this.plugin.getConfig().getInt("reveal.interval-seconds", 40));
    }

    private void tick() {
        if (!this.plugin.getConfig().getBoolean("reveal.enabled", true)) {
            return;
        }
        World world = this.plugin.getConfigManager().gameWorld();
        if (world == null) {
            return;
        }
        double threshold = this.plugin.getConfig().getDouble("reveal.size-threshold", 90.0);
        if (plugin.getGameManager().borderManager().size() > threshold) {
            this.active = false;
            this.countdown = this.interval();
            return;
        }
        this.active = true;
        this.countdown--;
        if (this.countdown == 5 || this.countdown == 10) {
            this.plugin.getMessages().broadcast("game.reveal-warning", TextUtil.tags("seconds", String.valueOf(this.countdown)));
            for (Player p : this.plugin.getGameManager().alivePlayers()) {
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 1.0f, 1.2f);
            }
        }
        if (this.countdown <= 0) {
            this.reveal();
            this.countdown = this.interval();
        }
    }

    private void reveal() {
        int seconds = this.plugin.getConfig().getInt("reveal.glow-seconds", 6);
        this.plugin.getMessages().broadcast("game.reveal", TextUtil.tags("seconds", String.valueOf(seconds)));
        for (Player p : this.plugin.getGameManager().alivePlayers()) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, seconds * 20, 0, false, false));
            p.playSound(p.getLocation(), Sound.BLOCK_BELL_USE, 1.5f, 0.8f);
            p.playSound(p.getLocation(), Sound.ENTITY_WARDEN_NEARBY_CLOSE, 0.8f, 1.0f);
            this.plugin.getMessages().actionBar(p, "game.reveal-self");
        }
        final Particle.DustOptions dust = new Particle.DustOptions(Color.fromRGB(255, 60, 60), 1.6f);
        final int totalTicks = seconds * 20;
        new BukkitRunnable() {
            int ticks = 0;

            @Override
            public void run() {
                if (!RevealManager.this.plugin.getGameManager().isRunning() || this.ticks >= totalTicks) {
                    this.cancel();
                    return;
                }
                for (Player p : RevealManager.this.plugin.getGameManager().alivePlayers()) {
                    Location base = p.getLocation();
                    World w = base.getWorld();
                    for (int y = 0; y < 36; y += 3) {
                        w.spawnParticle(Particle.DUST, base.clone().add(0, 2 + y, 0), 1, 0, 0, 0, 0, dust, true);
                    }
                }
                this.ticks += 5;
            }
        }.runTaskTimer(this.plugin, 0L, 5L);
    }
}
