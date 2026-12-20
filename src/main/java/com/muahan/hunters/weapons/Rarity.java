package com.muahan.hunters.weapons;

import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;

/** Silah nadirligi: Lv.1 - Lv.5 */
public enum Rarity {
    LV1("Sıradan", NamedTextColor.GRAY, Color.fromRGB(0xAAAAAA), 1.00, 1.00),
    LV2("Yaygın", NamedTextColor.GREEN, Color.fromRGB(0x55FF55), 1.12, 0.95),
    LV3("Nadir", NamedTextColor.AQUA, Color.fromRGB(0x55FFFF), 1.25, 0.90),
    LV4("Destansı", NamedTextColor.LIGHT_PURPLE, Color.fromRGB(0xFF55FF), 1.40, 0.85),
    LV5("Efsanevi", NamedTextColor.GOLD, Color.fromRGB(0xFFAA00), 1.60, 0.80);

    private final String displayName;
    private final TextColor color;
    private final Color bukkitColor;
    private final double damageMultiplier;
    private final double reloadMultiplier;

    Rarity(String displayName, TextColor color, Color bukkitColor, double damageMultiplier, double reloadMultiplier) {
        this.displayName = displayName;
        this.color = color;
        this.bukkitColor = bukkitColor;
        this.damageMultiplier = damageMultiplier;
        this.reloadMultiplier = reloadMultiplier;
    }

    public String displayName() { return displayName; }
    public TextColor color() { return color; }
    public Color bukkitColor() { return bukkitColor; }
    public double damageMultiplier() { return damageMultiplier; }
    public double reloadMultiplier() { return reloadMultiplier; }
    public int level() { return ordinal() + 1; }

    public String stars() {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= 5; i++) {
            sb.append(i <= level() ? '★' : '☆');
        }
        return sb.toString();
    }

    public static Rarity of(int level) {
        Rarity[] all = values();
        return all[Math.max(0, Math.min(all.length - 1, level - 1))];
    }
}
