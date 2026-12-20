package com.muahan.hunters.items;

import com.muahan.hunters.HuntersPlugin;
import com.muahan.hunters.util.TextUtil;
import com.muahan.hunters.weapons.AttachmentType;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** Sandiktan cikan silah eklentisi. Sag tik (veya Shift+Sag tik) eklenti menusunu acar. */
public final class AttachmentItem extends CustomItem {
    private final AttachmentType type;

    public AttachmentItem(HuntersPlugin plugin, AttachmentType type) {
        super(plugin, type.customItemId());
        this.type = type;
    }

    public AttachmentType type() {
        return this.type;
    }

    @Override
    public ItemStack create(int amount) {
        ItemStack item = new ItemStack(this.type.material(), Math.max(1, amount));
        ItemMeta meta = item.getItemMeta();
        meta.displayName(TextUtil.line("Eklenti: " + this.type.displayName(), this.type.color()));
        meta.lore(List.of(
            TextUtil.line(this.type.description(), NamedTextColor.GRAY),
            Component.empty(),
            TextUtil.line("Sağ tık: silahına tak (eklenti menüsü)", NamedTextColor.YELLOW),
            TextUtil.line("Menüde eklentiye tıklayarak tak, takılı eklentiye tıklayarak sök", NamedTextColor.DARK_GRAY)));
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
            this.plugin().getMessages().actionBar(player, "attachments.no-gun");
            return;
        }
        AttachmentMenu.open(this.plugin(), player, gunSlot);
    }
}
