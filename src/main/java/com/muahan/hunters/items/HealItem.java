package com.muahan.hunters.items;

import com.muahan.hunters.HuntersPlugin;
import com.muahan.hunters.util.TextUtil;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

/** Bandaj, medkit, adrenalin: kullanim suresi olan ozel iyilestirme itemleri. */
public final class HealItem extends CustomItem {
    public enum Kind {
        BANDAGE("bandage", "Bandaj", Material.PAPER, NamedTextColor.WHITE, 50, 6.0, 15.0, "3 kalp iyileştirir (maks. 7.5 kalp)"),
        MEDKIT("medkit", "Medkit", Material.RED_DYE, NamedTextColor.RED, 100, 20.0, 20.0, "Canı tamamen doldurur"),
        SYRINGE("syringe", "Adrenalin", Material.BLAZE_ROD, NamedTextColor.YELLOW, 25, 2.0, 20.0, "Hız + yenilenme verir");

        final String id;
        final String name;
        final Material material;
        final TextColor color;
        final int channelTicks;
        final double heal;
        final double cap;
        final String description;

        Kind(String id, String name, Material material, TextColor color, int channelTicks, double heal, double cap, String description) {
            this.id = id;
            this.name = name;
            this.material = material;
            this.color = color;
            this.channelTicks = channelTicks;
            this.heal = heal;
            this.cap = cap;
            this.description = description;
        }
    }

    private static final Set<UUID> CHANNELING = new HashSet<>();
    private final Kind kind;

    public HealItem(HuntersPlugin plugin, Kind kind) {
        super(plugin, "hunters:" + kind.id);
        this.kind = kind;
    }

    @Override
    public ItemStack create(int amount) {
        ItemStack item = new ItemStack(this.kind.material, amount);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(TextUtil.line(this.kind.name, this.kind.color));
        meta.lore(List.of(
            TextUtil.line(this.kind.description, NamedTextColor.GRAY),
            TextUtil.line("Sağ tık: kullan (" + String.format("%.1f", this.kind.channelTicks / 20.0) + " sn, kıpırdama)", NamedTextColor.DARK_GRAY)));
        item.setItemMeta(meta);
        return this.tag(item);
    }

    @Override
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (!this.plugin().getGameManager().isAliveParticipant(player) && !player.hasPermission("hunters.admin")) {
            return;
        }
        if (this.plugin().getFlightManager().isInFlight(player) || CHANNELING.contains(player.getUniqueId())) {
            return;
        }
        if (this.kind != Kind.SYRINGE && player.getHealth() >= Math.min(this.kind.cap, player.getMaxHealth())) {
            this.plugin().getMessages().actionBar(player, "items.heal-full");
            return;
        }
        this.startChannel(player);
    }

    private void startChannel(Player player) {
        UUID uuid = player.getUniqueId();
        CHANNELING.add(uuid);
        final Location start = player.getLocation();
        final double startHealth = player.getHealth();
        final int slot = player.getInventory().getHeldItemSlot();
        final int total = this.kind.channelTicks;
        final HealItem self = this;
        new BukkitRunnable() {
            int ticks = 0;

            @Override
            public void run() {
                boolean broken = !player.isOnline() || player.isDead()
                    || player.getInventory().getHeldItemSlot() != slot
                    || !self.matches(player.getInventory().getItemInMainHand())
                    || player.getHealth() < startHealth - 0.01
                    || horizontalDistance(player.getLocation(), start) > 0.8;
                if (broken) {
                    CHANNELING.remove(uuid);
                    if (player.isOnline()) {
                        self.plugin().getMessages().actionBar(player, "items.heal-cancelled");
                        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.7f, 0.7f);
                    }
                    this.cancel();
                    return;
                }
                this.ticks += 2;
                self.plugin().getMessages().actionBar(player, "items.heal-progress",
                    TextUtil.tags("name", self.kind.name, "bar", TextUtil.bar(this.ticks, total, 10)));
                if (this.ticks % 10 == 0) {
                    player.playSound(player.getLocation(), Sound.ITEM_ARMOR_EQUIP_LEATHER, 0.6f, 1.4f);
                }
                if (this.ticks >= total) {
                    CHANNELING.remove(uuid);
                    self.finish(player);
                    this.cancel();
                }
            }
        }.runTaskTimer(this.plugin(), 0L, 2L);
    }

    private void finish(Player player) {
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (!this.matches(hand)) {
            return;
        }
        hand.setAmount(hand.getAmount() - 1);
        player.getInventory().setItemInMainHand(hand.getAmount() <= 0 ? null : hand);
        double cap = Math.min(this.kind.cap, player.getMaxHealth());
        if (player.getHealth() < cap) {
            player.setHealth(Math.min(cap, player.getHealth() + this.kind.heal));
        }
        if (this.kind == Kind.SYRINGE) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 240, 1));
            player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 120, 0));
        }
        Location loc = player.getLocation().add(0, 1.2, 0);
        player.getWorld().spawnParticle(Particle.HEART, loc, 6, 0.4, 0.4, 0.4, 0);
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.6f);
        this.plugin().getMessages().actionBar(player, "items.heal-done", TextUtil.tags("name", this.kind.name));
    }

    private static double horizontalDistance(Location a, Location b) {
        double dx = a.getX() - b.getX();
        double dz = a.getZ() - b.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }
}
