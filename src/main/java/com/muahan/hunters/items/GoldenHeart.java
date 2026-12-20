/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.kyori.adventure.text.Component
 *  net.kyori.adventure.text.TextComponent
 *  net.kyori.adventure.text.format.TextColor
 *  net.kyori.adventure.text.format.TextDecoration
 *  net.kyori.adventure.text.minimessage.tag.resolver.TagResolver
 *  org.bukkit.Material
 *  org.bukkit.Sound
 *  org.bukkit.entity.Player
 *  org.bukkit.event.block.Action
 *  org.bukkit.event.player.PlayerInteractEvent
 *  org.bukkit.inventory.EquipmentSlot
 *  org.bukkit.inventory.ItemStack
 *  org.bukkit.inventory.meta.ItemMeta
 *  org.bukkit.potion.PotionEffect
 *  org.bukkit.potion.PotionEffectType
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
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public final class GoldenHeart
extends CustomItem {
    private static final int COOLDOWN_SECONDS = 8;
    private static final int ABSORPTION_SECONDS = 15;
    private static final int REGENERATION_SECONDS = 8;

    public GoldenHeart(HuntersPlugin plugin) {
        super(plugin, "hunters:golden_heart");
    }

    @Override
    public ItemStack create(int amount) {
        ItemStack item = new ItemStack(Material.GLISTERING_MELON_SLICE, amount);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(((TextComponent)Component.text((String)"Alt\u0131n Kalp").color(TextColor.color((int)16766720))).decoration(TextDecoration.ITALIC, false));
        meta.lore(List.of((TextComponent)((TextComponent)Component.text((String)"Sa\u011f t\u0131kla: 4 ekstra can + h\u0131zl\u0131 iyile\u015fme.").color(TextColor.color((int)0xAAAAAA))).decoration(TextDecoration.ITALIC, false)));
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
        Player player = event.getPlayer();
        GameManager game = this.plugin().getGameManager();
        if (!game.isAliveParticipant(player)) {
            return;
        }
        event.setCancelled(true);
        if (!this.consumeCooldown(player, 8)) {
            return;
        }
        ItemStack item = event.getItem();
        if (item == null) {
            return;
        }
        item.setAmount(item.getAmount() - 1);
        player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 300, 1));
        player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 160, 1));
        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1.0f, 1.5f);
        this.plugin().getMessages().actionBar(player, "items.golden-heart-used", new TagResolver[0]);
    }
}

