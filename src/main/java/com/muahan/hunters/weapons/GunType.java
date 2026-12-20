package com.muahan.hunters.weapons;

import org.bukkit.Material;

/**
 * Silah tipleri. Degerler Lv.1 taban degerleridir; seviye carpani Rarity icindedir.
 * Hasar birimi: yarim kalp (20 = 10 kalp).
 */
public enum GunType {
    //          id         isim                 material                dmg  pel spread range cd  mag reload hs   recoil falloff
    PISTOL("pistol", "Tabanca", Material.STONE_HOE, 5.0, 1, 0.8, 55, 8, 12, 36, 1.7, 1.2, false, 1, 48),
    SMG("smg", "Hafif Makineli", Material.WOODEN_HOE, 3.0, 1, 3.0, 40, 10, 30, 44, 1.5, 0.8, false, 3, 90),
    RIFLE("rifle", "Tüfek", Material.IRON_HOE, 6.0, 1, 1.5, 70, 6, 24, 50, 1.75, 1.0, false, 1, 72),
    SHOTGUN("shotgun", "Pompalı", Material.GOLDEN_HOE, 2.0, 8, 7.0, 20, 24, 5, 55, 1.3, 4.0, true, 1, 20),
    SNIPER("sniper", "Keskin Nişancı", Material.NETHERITE_HOE, 11.0, 1, 2.5, 150, 40, 5, 60, 2.2, 5.0, false, 1, 20);

    private final String id;
    private final String displayName;
    private final Material material;
    private final double damage;
    private final int pellets;
    private final double spreadDeg;
    private final int range;
    private final int cooldownTicks;
    private final int magSize;
    private final int reloadTicks;
    private final double headshotMultiplier;
    private final double recoil;
    private final boolean falloff;
    private final int burst;
    private final int defaultReserve;

    GunType(String id, String displayName, Material material, double damage, int pellets, double spreadDeg,
            int range, int cooldownTicks, int magSize, int reloadTicks, double headshotMultiplier,
            double recoil, boolean falloff, int burst, int defaultReserve) {
        this.id = id;
        this.displayName = displayName;
        this.material = material;
        this.damage = damage;
        this.pellets = pellets;
        this.spreadDeg = spreadDeg;
        this.range = range;
        this.cooldownTicks = cooldownTicks;
        this.magSize = magSize;
        this.reloadTicks = reloadTicks;
        this.headshotMultiplier = headshotMultiplier;
        this.recoil = recoil;
        this.falloff = falloff;
        this.burst = burst;
        this.defaultReserve = defaultReserve;
    }

    public String id() { return id; }
    public String displayName() { return displayName; }
    public Material material() { return material; }
    public double damage() { return damage; }
    public int pellets() { return pellets; }
    public double spreadDeg() { return spreadDeg; }
    public int range() { return range; }
    public int cooldownTicks() { return cooldownTicks; }
    public int magSize() { return magSize; }
    public int reloadTicks() { return reloadTicks; }
    public double headshotMultiplier() { return headshotMultiplier; }
    public double recoil() { return recoil; }
    public boolean falloff() { return falloff; }
    public int burst() { return burst; }

    public int defaultReserve() {
        return this.defaultReserve;
    }

    /** Yedek mermi kapasitesi (varsayilanin 2 kati). */
    public int maxReserve() {
        return this.defaultReserve * 2;
    }

    public static GunType byId(String id) {
        for (GunType type : values()) {
            if (type.id.equalsIgnoreCase(id)) {
                return type;
            }
        }
        return null;
    }
}
