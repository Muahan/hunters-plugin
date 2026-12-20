package com.muahan.hunters.util;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.LivingEntity;

/** Gorsel efekt yardimcilari (kan, vb.). */
public final class Fx {
    private static final Particle.DustOptions BLOOD = new Particle.DustOptions(Color.fromRGB(150, 0, 0), 1.3f);

    private Fx() {
    }

    public static void blood(LivingEntity entity, double damage, boolean headshot) {
        Location loc = headshot ? entity.getEyeLocation() : entity.getLocation().add(0, entity.getHeight() * 0.65, 0);
        World world = loc.getWorld();
        if (world == null) {
            return;
        }
        int count = (int) Math.min(34, 6 + damage * 3 + (headshot ? 10 : 0));
        world.spawnParticle(Particle.BLOCK, loc, count, 0.25, 0.3, 0.25, 0.1, Material.REDSTONE_BLOCK.createBlockData());
        world.spawnParticle(Particle.DUST, loc, Math.max(3, count / 2), 0.3, 0.35, 0.3, 0, BLOOD);
        if (headshot) {
            world.spawnParticle(Particle.DAMAGE_INDICATOR, loc, 4, 0.2, 0.2, 0.2, 0.1);
        }
    }

    public static void deathBurst(LivingEntity entity) {
        Location loc = entity.getLocation().add(0, entity.getHeight() * 0.5, 0);
        World world = loc.getWorld();
        if (world == null) {
            return;
        }
        world.spawnParticle(Particle.BLOCK, loc, 70, 0.4, 0.6, 0.4, 0.25, Material.REDSTONE_BLOCK.createBlockData());
        world.spawnParticle(Particle.DUST, loc, 40, 0.5, 0.7, 0.5, 0, BLOOD);
    }
}
