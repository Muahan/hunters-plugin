package com.muahan.hunters.game;

import com.muahan.hunters.HuntersPlugin;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.Item;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

/** Tur boyunca degisen bloklari kaydeder ve tur sonunda haritayi eski haline getirir. */
public final class RoundCleaner implements Listener {
    private static final int BLOCKS_PER_TICK = 600;

    private record Pos(World world, int x, int y, int z) {
    }

    private final HuntersPlugin plugin;
    private final Map<Pos, BlockData> original = new LinkedHashMap<>();
    private BukkitTask restoreTask;
    private boolean tracking;

    public RoundCleaner(HuntersPlugin plugin) {
        this.plugin = plugin;
    }

    public void begin() {
        this.finishRestoreNow();
        this.original.clear();
        this.tracking = true;
    }

    public boolean isBusy() {
        return this.restoreTask != null;
    }

    /** Takibi durdurur; bloklari tick basina belirli sayida geri yukler. */
    public void restoreGradually() {
        this.tracking = false;
        if (this.original.isEmpty()) {
            return;
        }
        final Deque<Map.Entry<Pos, BlockData>> queue = new ArrayDeque<>();
        for (Map.Entry<Pos, BlockData> e : this.original.entrySet()) {
            queue.add(Map.entry(e.getKey(), e.getValue()));
        }
        this.original.clear();
        this.restoreTask = new BukkitRunnable() {
            @Override
            public void run() {
                int n = 0;
                while (!queue.isEmpty() && n < BLOCKS_PER_TICK) {
                    Map.Entry<Pos, BlockData> e = queue.poll();
                    RoundCleaner.this.apply(e.getKey(), e.getValue());
                    n++;
                }
                if (queue.isEmpty()) {
                    RoundCleaner.this.restoreTask = null;
                    this.cancel();
                }
            }
        }.runTaskTimer(this.plugin, 1L, 1L);
    }

    public void restoreNow() {
        this.tracking = false;
        this.finishRestoreNow();
        for (Map.Entry<Pos, BlockData> e : this.original.entrySet()) {
            this.apply(e.getKey(), e.getValue());
        }
        this.original.clear();
    }

    private void finishRestoreNow() {
        if (this.restoreTask != null) {
            this.restoreTask.cancel();
            this.restoreTask = null;
        }
    }

    private void apply(Pos pos, BlockData data) {
        pos.world().getBlockAt(pos.x(), pos.y(), pos.z()).setBlockData(data, false);
    }

    /** Yerdeki itemler, oklar, tnt vb. */
    public void cleanEntities(World world) {
        if (world == null) {
            return;
        }
        for (Entity e : world.getEntities()) {
            if (e instanceof Item || e instanceof Projectile || e instanceof ExperienceOrb
                || e instanceof TNTPrimed || e instanceof FallingBlock) {
                e.remove();
            }
        }
    }

    private void record(Block block) {
        if (!this.tracking || block == null) {
            return;
        }
        Pos pos = new Pos(block.getWorld(), block.getX(), block.getY(), block.getZ());
        this.original.putIfAbsent(pos, block.getBlockData().clone());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        this.record(event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (!this.tracking) {
            return;
        }
        BlockState replaced = event.getBlockReplacedState();
        Pos pos = new Pos(replaced.getWorld(), replaced.getX(), replaced.getY(), replaced.getZ());
        this.original.putIfAbsent(pos, replaced.getBlockData().clone());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        for (Block b : event.blockList()) {
            this.record(b);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        for (Block b : event.blockList()) {
            this.record(b);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent event) {
        this.record(event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onIgnite(BlockIgniteEvent event) {
        this.record(event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFlow(BlockFromToEvent event) {
        this.record(event.getToBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        this.record(event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        this.record(event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onChange(EntityChangeBlockEvent event) {
        this.record(event.getBlock());
    }
}
