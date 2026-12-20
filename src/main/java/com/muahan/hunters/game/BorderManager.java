package com.muahan.hunters.game;

import com.muahan.hunters.HuntersPlugin;
import com.muahan.hunters.config.ConfigManager;
import com.muahan.hunters.util.TextUtil;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

public final class BorderManager {
    private final HuntersPlugin plugin;
    private BukkitTask task;
    private int phaseIndex;
    private int waitRemaining;
    private int waitTotal = 1;
    private int shrinkRemaining;
    private int shrinkTotal = 1;
    private boolean warned;
    private boolean finished;

    public BorderManager(HuntersPlugin plugin) {
        this.plugin = plugin;
    }

    public void setup(World world) {
        if (world == null) {
            return;
        }
        ConfigManager config = this.plugin.getConfigManager();
        x = config.borderCenterX();
        z = config.borderCenterZ();
        size = Math.max(1, config.borderStartSize());
        damage = Math.max(0, plugin.getConfig().getDouble("border.initial-damage", 0.5));
    }

    // Oyun alanı dünya sınırından bağımsızdır. Zaman birimi 4 tick.
    private double x, z, size, damage, fromX, fromZ, fromSize, toX, toZ, toSize;
    private int pulse;
    private List<ConfigManager.BorderPhase> round = List.of();
    public Location center(World world) { return new Location(world, x, 0, z); }
    public double size() { return size; }
    public boolean outside(Location pos) {
        return Math.max(Math.abs(pos.getX()-x), Math.abs(pos.getZ()-z)) > size/2;
    }

    public void start(World world) {
        stop();
        if (world == null) return;
        setup(world);
        round = List.copyOf(plugin.getConfigManager().borderPhases());
        phaseIndex = pulse = 0;
        finished = round.isEmpty();
        if (!finished) beginWait(round.getFirst());
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 4L, 4L);
    }

    private void beginWait(ConfigManager.BorderPhase phase) {
        this.waitRemaining = Math.max(0, phase.delaySeconds()) * 5;
        this.waitTotal = Math.max(1, waitRemaining);
        this.shrinkRemaining = 0;
        this.warned = false;
        if (this.waitRemaining <= 50) {
            this.warned = true;
            this.broadcastWarning(phase);
        }
    }

    public void stop() {
        if (this.task != null) {
            this.task.cancel();
            this.task = null;
        }
    }

    public void reset(World world) {
        this.stop();
        this.shrinkRemaining = 0;
        this.waitRemaining = 0;
        this.finished = false;
        this.setup(world);
    }

    private void tick() {
        World world = plugin.getConfigManager().gameWorld();
        if (world == null) return;
        if (!finished) advance();
        // Son faz bittikten sonra da dışarıda hasar devam eder.
        if (++pulse % 5 != 0 || damage <= 0) return;
        for (Player player : List.copyOf(plugin.getGameManager().alivePlayers())) {
            if (player.getWorld() == world && outside(player.getLocation())
                    && !plugin.getFlightManager().isInFlight(player) && !plugin.getFlightManager().isAirborne(player)) {
                player.damage(damage);
            }
        }
    }

    private void advance() {
        var phase = round.get(phaseIndex);
        if (waitRemaining > 0) {
            waitRemaining--;
            if (!warned && waitRemaining <= 50) {
                warned = true;
                broadcastWarning(phase);
            }
            if (waitRemaining > 0) return;
        }
        if (shrinkRemaining == 0) {
            fromX = x; fromZ = z; fromSize = size;
            toSize = Math.max(1, phase.newSize());
            double distance = Math.max(0, plugin.getConfig().getDouble("border.move-distance", 24));
            if (toSize < size) distance = Math.min(distance, (size-toSize)/2);
            double angle = ThreadLocalRandom.current().nextDouble(2*Math.PI);
            toX = x + Math.cos(angle)*distance;
            toZ = z + Math.sin(angle)*distance;
            damage = Math.max(0, phase.damage());
            shrinkTotal = shrinkRemaining = Math.max(1, phase.durationSeconds()) * 5;
            plugin.getMessages().broadcast("game.border-shrinking", TextUtil.tags("size", String.valueOf(phase.newSize())));
            for (Player p : plugin.getGameManager().alivePlayers())
                p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.6f, 1.2f);
            return;
        }
        double t = 1.0 - (--shrinkRemaining / (double)shrinkTotal);
        x = fromX + (toX-fromX)*t;
        z = fromZ + (toZ-fromZ)*t;
        size = fromSize + (toSize-fromSize)*t;
        if (shrinkRemaining == 0) {
            if (++phaseIndex < round.size()) beginWait(round.get(phaseIndex));
            else finished = true;
        }
    }

    private void broadcastWarning(ConfigManager.BorderPhase phase) {
        this.plugin.getMessages().broadcast("game.border-shrink-warning", TextUtil.tags("seconds", String.valueOf(Math.min(10, phase.delaySeconds()))));
        for (Player p : this.plugin.getGameManager().alivePlayers()) {
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 0.8f);
        }
    }

    public int secondsUntilNextShrink() {
        return (waitRemaining+4)/5;
    }

    public boolean isShrinking() {
        return this.shrinkRemaining > 0;
    }

    public int shrinkSecondsRemaining() {
        return (shrinkRemaining+4)/5;
    }

    public boolean hasNextPhase() {
        return !this.finished && this.phaseIndex < round.size();
    }

    /** Siradaki (ya da kuculmekte olan) fazin hedef capi. */
    public int targetSize() {
        List<ConfigManager.BorderPhase> phases = round;
        if (phases.isEmpty()) {
            return 0;
        }
        return phases.get(Math.min(this.phaseIndex, phases.size() - 1)).newSize();
    }

    /** Bossbar ilerlemesi: bekleme sirasinda kalan oran, kuculurken kalan oran. */
    public float progress() {
        if (this.shrinkRemaining > 0) {
            return this.shrinkRemaining / (float) Math.max(1, this.shrinkTotal);
        }
        if (this.waitRemaining > 0) {
            return this.waitRemaining / (float) Math.max(1, this.waitTotal);
        }
        return 0f;
    }
}
