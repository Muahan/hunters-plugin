/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.kyori.adventure.text.Component
 *  net.kyori.adventure.text.TextComponent
 *  net.kyori.adventure.text.format.TextColor
 *  net.kyori.adventure.text.format.TextDecoration
 *  net.kyori.adventure.text.minimessage.tag.resolver.TagResolver
 *  org.bukkit.Location
 *  org.bukkit.Material
 *  org.bukkit.Sound
 *  org.bukkit.block.BlockFace
 *  org.bukkit.command.CommandSender
 *  org.bukkit.entity.Player
 *  org.bukkit.event.block.Action
 *  org.bukkit.event.player.PlayerInteractEvent
 *  org.bukkit.inventory.EquipmentSlot
 *  org.bukkit.inventory.ItemStack
 *  org.bukkit.inventory.meta.ItemMeta
 */
package com.muahan.hunters.items;

import com.muahan.hunters.HuntersPlugin;
import com.muahan.hunters.game.GameManager;
import com.muahan.hunters.items.CustomItem;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.BlockFace;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class HuntersTrap
extends CustomItem {
    public HuntersTrap(HuntersPlugin plugin) {
        super(plugin, "hunters:trap");
    }

    @Override
    public ItemStack create(int amount) {
        ItemStack item = new ItemStack(Material.TRIPWIRE_HOOK, amount);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(((TextComponent)Component.text((String)"Avc\u0131 Tuza\u011f\u0131").color(TextColor.color((int)0xCC4444))).decoration(TextDecoration.ITALIC, false));
        meta.lore(List.of((TextComponent)((TextComponent)Component.text((String)"Sa\u011f t\u0131kla: yere gizli tuzak kurar.").color(TextColor.color((int)0xAAAAAA))).decoration(TextDecoration.ITALIC, false), (TextComponent)((TextComponent)Component.text((String)"Basan d\u00fc\u015fman yava\u015flar ve hasar al\u0131r.").color(TextColor.color((int)0x666666))).decoration(TextDecoration.ITALIC, false)));
        item.setItemMeta(meta);
        return this.tag(item);
    }

    @Override
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) {
            return;
        }
        Player player = event.getPlayer();
        GameManager game = this.plugin().getGameManager();
        if (!game.isAliveParticipant(player)) {
            return;
        }
        event.setCancelled(true);
        ItemStack item = event.getItem();
        if (item == null) {
            return;
        }
        Location location = event.getClickedBlock().getRelative(BlockFace.UP).getLocation().add(0.5, 0.0, 0.5);
        this.plugin().getTrapManager().place(player, location);
        item.setAmount(item.getAmount() - 1);
        player.playSound(player.getLocation(), Sound.BLOCK_TRIPWIRE_CLICK_ON, 1.0f, 0.6f);
        this.plugin().getMessages().send((CommandSender)player, "items.trap-placed", new TagResolver[0]);
    }
}

