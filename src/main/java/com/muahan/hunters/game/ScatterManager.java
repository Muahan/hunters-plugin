/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Location
 *  org.bukkit.Material
 *  org.bukkit.World
 *  org.bukkit.block.Block
 */
package com.muahan.hunters.game;

import com.muahan.hunters.HuntersPlugin;
import com.muahan.hunters.config.ConfigManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

public final class ScatterManager {
    private final HuntersPlugin plugin;
    private final Random random = new Random();

    public ScatterManager(HuntersPlugin plugin) {
        this.plugin = plugin;
    }

    public List<Location> scatterLocations(World world, int count) {
        return this.scatterLocations(world, count, this.plugin.getConfigManager().minScatterDistance());
    }

    public List<Location> scatterLocations(World world, int count, double minDistance) {
        ConfigManager config = this.plugin.getConfigManager();
        double radius = Math.max(10.0, config.borderStartSize() / 2.0 - 10.0);
        double centerX = config.borderCenterX();
        double centerZ = config.borderCenterZ();
        int maxAttempts = config.maxScatterAttempts();
        ArrayList<Location> result = new ArrayList<Location>(count);
        for (int i = 0; i < count; ++i) {
            Location found = null;
            for (int attempt = 0; attempt < maxAttempts && found == null; ++attempt) {
                Location candidate = this.randomSurfaceLocation(world, centerX, centerZ, radius);
                if (candidate == null) continue;
                boolean tooClose = false;
                for (Location taken : result) {
                    if (!(taken.distanceSquared(candidate) < minDistance * minDistance)) continue;
                    tooClose = true;
                    break;
                }
                if (tooClose) continue;
                found = candidate;
            }
            if (found == null && (found = this.randomSurfaceLocation(world, centerX, centerZ, radius)) == null) {
                found = world.getSpawnLocation();
            }
            result.add(found);
        }
        return result;
    }

    private Location randomSurfaceLocation(World world, double centerX, double centerZ, double radius) {
        double angle = this.random.nextDouble() * Math.PI * 2.0;
        double distance = Math.sqrt(this.random.nextDouble()) * radius;
        int x = (int)Math.round(centerX + Math.cos(angle) * distance);
        int z = (int)Math.round(centerZ + Math.sin(angle) * distance);
        Block block = world.getHighestBlockAt(x, z);
        Material type = block.getType();
        if (block.isLiquid() || type == Material.LAVA || type == Material.FIRE || type == Material.CACTUS || type == Material.MAGMA_BLOCK || type == Material.POINTED_DRIPSTONE || type == Material.SWEET_BERRY_BUSH) {
            return null;
        }
        if (block.getY() <= world.getMinHeight()) {
            return null;
        }
        return block.getLocation().add(0.5, 1.0, 0.5);
    }
}

