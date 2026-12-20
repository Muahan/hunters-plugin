package com.muahan.hunters.items;

import com.muahan.hunters.HuntersPlugin;
import com.muahan.hunters.util.TextUtil;
import java.util.List;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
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

/** Yedek mermi kutusu: sag tiklayinca envanterdeki bir silaha yedek mermi ekler. */
public final class AmmoBox extends CustomItem {
    public enum Kind {
        SMALL("ammo_box", "Mermi Kutusu", Material.IRON_INGOT, NamedTextColor.WHITE, 24,
            "Bir silaha +24 yedek mermi ekler"),
        LARGE("ammo_box_large", "Büyük Mermi Kutusu", Material.GOLD_INGOT, NamedTextColor.GOLD, 60,
            "Bir silaha +60 yedek mermi ekler");

        final String id;
        final String name;
        final Material material;
        final TextColor color;
        final int refill;
        final String description;

        Kind(String id, String name, Material material, TextColor color, int refill, String description) {
            this.id = id;
            this.name = name;
            this.material = material;
            this.color = color;
            this.refill = refill;
            this.description = description;
        }
    }

    private final Kind kind;

    public AmmoBox(HuntersPlugin plugin, Kind kind) {
        super(plugin, "hunters:" + kind.id);
        this.kind = kind;
    }

    public Kind kind() {
        return this.kind;
    }

    @Override
    public ItemStack create(int amount) {
        ItemStack item = new ItemStack(this.kind.material, Math.max(1, amount));
        ItemMeta meta = item.getItemMeta();
        meta.displayName(TextUtil.line(this.kind.name, this.kind.color));
        meta.lore(List.of(
            TextUtil.line(this.kind.description, NamedTextColor.GRAY),
            TextUtil.line("Maksimum yedek mermi: silahın kapasitesi kadar", NamedTextColor.DARK_GRAY),
            TextUtil.line("Sağ tık: envanterdeki silaha uygula", NamedTextColor.YELLOW)));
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
        if (event.getClickedBlock() != null && this.plugin().getLootManager().isLootChest(event.getClickedBlock())) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (!this.plugin().getGameManager().isAliveParticipant(player) && !player.hasPermission("hunters.admin")) {
            return;
        }
        if (this.plugin().getFlightManager().isInFlight(player)) {
            return;
        }
        int gunSlot = AttachmentMenu.findGunSlot(this.plugin(), player);
        if (gunSlot < 0) {
            this.plugin().getMessages().actionBar(player, "items.ammo-no-gun");
            return;
        }
        ItemStack gunStack = player.getInventory().getItem(gunSlot);
        if (!(this.plugin().getItemRegistry().fromItem(gunStack) instanceof GunItem gun)) {
            return;
        }
        int current = gun.reserveOf(gunStack);
        int cap = gun.reserveCap();
        if (current >= cap) {
            this.plugin().getMessages().actionBar(player, "items.ammo-full",
                TextUtil.tags("reserve", String.valueOf(current), "cap", String.valueOf(cap)));
            player.playSound(player.getLocation(), Sound.BLOCK_DISPENSER_FAIL, 0.6f, 1.4f);
            return;
        }
        int added = gun.addReserve(gunStack, this.kind.refill);
        player.getInventory().setItem(gunSlot, gunStack);
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (this.matches(hand)) {
            hand.setAmount(hand.getAmount() - 1);
            player.getInventory().setItemInMainHand(hand.getAmount() <= 0 ? null : hand);
        }
        player.playSound(player.getLocation(), Sound.ITEM_ARMOR_EQUIP_IRON, 0.9f, 1.1f);
        player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.7f, 1.5f);
        Location loc = player.getLocation().add(0, 1.0, 0);
        player.getWorld().spawnParticle(Particle.CRIT, loc, 8, 0.3, 0.3, 0.3, 0.05);
        this.plugin().getMessages().actionBar(player, "items.ammo-added", TextUtil.tags(
            "amount", String.valueOf(added),
            "reserve", String.valueOf(gun.reserveOf(gunStack)),
            "cap", String.valueOf(gun.reserveCap()),
            "name", gun.type().displayName()));
    }
}
