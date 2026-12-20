package com.muahan.hunters.loot;

import java.util.Random;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;

public enum LootTier {
    COMMON("Normal", Material.CHEST, Color.fromRGB(0xFFFFFF), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.7f, 1.6f),
    RARE("Nadir", Material.TRAPPED_CHEST, Color.fromRGB(0x33CCFF), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1.0f, 1.2f),
    EPIC("Efsanevi", Material.ENDER_CHEST, Color.fromRGB(0xFFAA00), Sound.BLOCK_BEACON_AMBIENT, 1.5f, 1.6f);

    private final String displayName;
    private final Material chestMaterial;
    private final Color color;
    private final Sound ambientSound;
    private final float ambientVolume;
    private final float ambientPitch;

    LootTier(String displayName, Material chestMaterial, Color color, Sound ambientSound, float volume, float pitch) {
        this.displayName = displayName;
        this.chestMaterial = chestMaterial;
        this.color = color;
        this.ambientSound = ambientSound;
        this.ambientVolume = volume;
        this.ambientPitch = pitch;
    }

    public String displayName() { return displayName; }
    public Material chestMaterial() { return chestMaterial; }
    public Color color() { return color; }
    public Sound ambientSound() { return ambientSound; }
    public float ambientVolume() { return ambientVolume; }
    public float ambientPitch() { return ambientPitch; }
    public Particle.DustOptions dust(float size) { return new Particle.DustOptions(color, size); }

    public static LootTier weighted(Random random, int commonWeight, int rareWeight, int epicWeight) {
        int total = Math.max(1, commonWeight + rareWeight + epicWeight);
        int roll = random.nextInt(total);
        if (roll < commonWeight) {
            return COMMON;
        }
        if (roll < commonWeight + rareWeight) {
            return RARE;
        }
        return EPIC;
    }
}
