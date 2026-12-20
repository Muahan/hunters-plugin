package com.muahan.hunters.weapons;

import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;

/**
 * Silah eklentileri. Sandiklardan ve airdrop'tan cikar, menuden silaha takilir.
 * Carpanlar silahin taban degerlerine uygulanir; 1.0 = degisiklik yok.
 */
public enum AttachmentType {
    SCOPE("scope", "Dürbün", Material.SPYGLASS, NamedTextColor.AQUA, 1.00, 1.00, 0.65, 1.00, 1.00, 1.00,
        "Saçılmayı %35 azaltır"),
    SUPPRESSOR("suppressor", "Susturucu", Material.PRISMARINE_SHARD, NamedTextColor.GRAY, 1.00, 1.00, 1.00, 0.65, 1.00, 0.55,
        "Geri tepmeyi %35, silah sesini %45 azaltır"),
    EXTENDED_MAG("extended_mag", "Genişletilmiş Şarjör", Material.BUNDLE, NamedTextColor.YELLOW, 1.50, 1.00, 1.00, 1.00, 1.00, 1.00,
        "Şarjör kapasitesini %50 artırır"),
    LASER("laser", "Lazer Nişangah", Material.BREEZE_ROD, NamedTextColor.RED, 1.00, 1.00, 0.75, 1.00, 1.00, 1.00,
        "Saçılmayı %25 azaltır"),
    GRIP("grip", "Tutamak", Material.NETHERITE_SCRAP, NamedTextColor.LIGHT_PURPLE, 1.00, 0.85, 0.90, 0.60, 1.00, 1.00,
        "Geri tepmeyi %40 azaltır, şarjör değiştirmeyi %15 hızlandırır"),
    POWER_CORE("power_core", "Güç Çekirdeği", Material.NETHER_STAR, NamedTextColor.GOLD, 1.00, 1.10, 1.00, 1.00, 1.15, 1.00,
        "Hasarı %15 artırır, şarjör değiştirmeyi %10 yavaşlatır");

    private final String id;
    private final String displayName;
    private final Material material;
    private final TextColor color;
    private final double magMult;
    private final double reloadMult;
    private final double spreadMult;
    private final double recoilMult;
    private final double damageMult;
    private final double soundMult;
    private final String description;

    AttachmentType(String id, String displayName, Material material, TextColor color, double magMult, double reloadMult,
                   double spreadMult, double recoilMult, double damageMult, double soundMult, String description) {
        this.id = id;
        this.displayName = displayName;
        this.material = material;
        this.color = color;
        this.magMult = magMult;
        this.reloadMult = reloadMult;
        this.spreadMult = spreadMult;
        this.recoilMult = recoilMult;
        this.damageMult = damageMult;
        this.soundMult = soundMult;
        this.description = description;
    }

    public String id() { return this.id; }
    public String displayName() { return this.displayName; }
    public Material material() { return this.material; }
    public TextColor color() { return this.color; }
    public double magMult() { return this.magMult; }
    public double reloadMult() { return this.reloadMult; }
    public double spreadMult() { return this.spreadMult; }
    public double recoilMult() { return this.recoilMult; }
    public double damageMult() { return this.damageMult; }
    public double soundMult() { return this.soundMult; }
    public String description() { return this.description; }

    public String customItemId() {
        return "hunters:attachment_" + this.id;
    }

    public static AttachmentType byId(String id) {
        if (id == null) {
            return null;
        }
        for (AttachmentType type : values()) {
            if (type.id.equalsIgnoreCase(id.trim())) {
                return type;
            }
        }
        return null;
    }
}
