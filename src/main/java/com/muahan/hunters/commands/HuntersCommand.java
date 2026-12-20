/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.kyori.adventure.text.minimessage.tag.resolver.TagResolver
 *  org.bukkit.Bukkit
 *  org.bukkit.Location
 *  org.bukkit.command.Command
 *  org.bukkit.command.CommandExecutor
 *  org.bukkit.command.CommandSender
 *  org.bukkit.command.TabCompleter
 *  org.bukkit.entity.Player
 *  org.bukkit.inventory.ItemStack
 *  org.jetbrains.annotations.NotNull
 */
package com.muahan.hunters.commands;

import com.muahan.hunters.HuntersPlugin;
import com.muahan.hunters.config.MessagesManager;
import com.muahan.hunters.items.CustomItem;
import com.muahan.hunters.stats.StatsManager;
import com.muahan.hunters.util.TextUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

public final class HuntersCommand
implements CommandExecutor,
TabCompleter {
    private static final Set<String> ADMIN_SUBCOMMANDS = Set.of("start", "stop", "setlobby", "setcenter", "items", "gun", "testchest", "reload", "airdrop", "attachment", "ammo");
    private static final List<String> SUBCOMMANDS = List.of("start", "stop", "setlobby", "setcenter", "stats", "items", "gun", "testchest", "reload", "airdrop", "attachment", "ammo");
    private final HuntersPlugin plugin;

    public HuntersCommand(HuntersPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, String[] args) {
        MessagesManager messages = this.plugin.getMessages();
        if (args.length == 0) {
            messages.sendList(sender, "command.help", new TagResolver[0]);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "start": {
                if (!this.checkAdmin(sender)) break;
                this.plugin.getGameManager().startRound(sender);
                break;
            }
            case "stop": {
                if (!this.checkAdmin(sender)) break;
                this.plugin.getGameManager().stopRound(sender);
                break;
            }
            case "setlobby": {
                if (!this.checkAdmin(sender)) break;
                this.handleSetLobby(sender);
                break;
            }
            case "setcenter": {
                if (!this.checkAdmin(sender)) break;
                this.handleSetCenter(sender);
                break;
            }
            case "stats": {
                this.handleStats(sender, args);
                break;
            }
            case "gun": {
                if (!this.checkAdmin(sender)) break;
                this.handleGun(sender, args);
                break;
            }
            case "testchest": {
                if (!this.checkAdmin(sender)) break;
                this.handleTestChest(sender, args);
                break;
            }
            case "airdrop": {
                if (!this.checkAdmin(sender)) break;
                this.handleAirdrop(sender, args);
                break;
            }
            case "attachment": {
                if (!this.checkAdmin(sender)) break;
                this.handleAttachment(sender, args);
                break;
            }
            case "ammo": {
                if (!this.checkAdmin(sender)) break;
                this.handleAmmo(sender, args);
                break;
            }
            case "items": {
                if (!this.checkAdmin(sender)) break;
                this.handleItems(sender);
                break;
            }
            case "reload": {
                if (!this.checkAdmin(sender)) break;
                this.plugin.reloadAll();
                this.plugin.getMessages().send(sender, "common.reloaded", new TagResolver[0]);
                break;
            }
            default: {
                messages.send(sender, "common.unknown-subcommand", new TagResolver[0]);
            }
        }
        return true;
    }

    private boolean checkAdmin(CommandSender sender) {
        if (!sender.hasPermission("hunters.admin")) {
            this.plugin.getMessages().send(sender, "common.no-permission", new TagResolver[0]);
            return false;
        }
        return true;
    }

    private void handleSetLobby(CommandSender sender) {
        if (!(sender instanceof Player)) {
            this.plugin.getMessages().send(sender, "common.player-only", new TagResolver[0]);
            return;
        }
        Player player = (Player)sender;
        Location location = player.getLocation();
        this.plugin.getConfigManager().setLobbyLocation(location);
        this.plugin.getMessages().send(sender, "command.lobby-set", TextUtil.tags("x", String.valueOf(location.getBlockX()), "y", String.valueOf(location.getBlockY()), "z", String.valueOf(location.getBlockZ())));
    }

    private void handleSetCenter(CommandSender sender) {
        if (!(sender instanceof Player)) {
            this.plugin.getMessages().send(sender, "common.player-only", new TagResolver[0]);
            return;
        }
        Player player = (Player)sender;
        Location location = player.getLocation();
        this.plugin.getConfigManager().setBorderCenter(location);
        this.plugin.getMessages().send(sender, "command.center-set", TextUtil.tags("x", String.valueOf(location.getBlockX()), "z", String.valueOf(location.getBlockZ())));
    }

    private void handleStats(CommandSender sender, String[] args) {
        StatsManager.Snapshot snapshot;
        MessagesManager messages = this.plugin.getMessages();
        StatsManager stats = this.plugin.getStatsManager();
        if (args.length >= 2) {
            Player online;
            snapshot = stats.findByName(args[1]);
            if (snapshot == null && (online = Bukkit.getPlayerExact((String)args[1])) != null) {
                snapshot = stats.snapshot(online.getUniqueId());
            }
            if (snapshot == null) {
                messages.send(sender, "stats.not-found", TextUtil.tags("player", args[1]));
                return;
            }
        } else if (sender instanceof Player) {
            Player player = (Player)sender;
            snapshot = stats.snapshot(player.getUniqueId());
            if (snapshot == null) {
                snapshot = new StatsManager.Snapshot(player.getName(), 0, 0, 0, 0);
            }
        } else {
            messages.send(sender, "common.player-only", new TagResolver[0]);
            return;
        }
        messages.sendRaw(sender, "stats.header", TextUtil.tags("player", snapshot.name()));
        messages.sendRaw(sender, "stats.kills", TextUtil.tags("value", String.valueOf(snapshot.kills())));
        messages.sendRaw(sender, "stats.deaths", TextUtil.tags("value", String.valueOf(snapshot.deaths())));
        messages.sendRaw(sender, "stats.wins", TextUtil.tags("value", String.valueOf(snapshot.wins())));
        messages.sendRaw(sender, "stats.rounds", TextUtil.tags("value", String.valueOf(snapshot.rounds())));
    }

    private void handleGun(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            this.plugin.getMessages().send(sender, "common.player-only", new TagResolver[0]);
            return;
        }
        com.muahan.hunters.weapons.GunType type = args.length >= 2 ? com.muahan.hunters.weapons.GunType.byId(args[1]) : null;
        if (type == null) {
            sender.sendMessage(net.kyori.adventure.text.Component.text("Kullanım: /hunters gun <pistol|smg|rifle|shotgun|sniper> [1-5]"));
            return;
        }
        int level = 1;
        if (args.length >= 3) {
            try {
                level = Math.max(1, Math.min(5, Integer.parseInt(args[2])));
            } catch (NumberFormatException ignored) {
                level = 1;
            }
        }
        CustomItem item = this.plugin.getItemRegistry().byId("hunters:" + type.id());
        if (item instanceof com.muahan.hunters.items.GunItem gun) {
            player.getInventory().addItem(new ItemStack[]{gun.createLevel(level)});
            this.plugin.getMessages().send((CommandSender)player, "items.given", new TagResolver[0]);
        }
    }

    private void handleTestChest(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            this.plugin.getMessages().send(sender, "common.player-only", new TagResolver[0]);
            return;
        }
        com.muahan.hunters.loot.LootTier tier = com.muahan.hunters.loot.LootTier.COMMON;
        if (args.length >= 2) {
            try {
                tier = com.muahan.hunters.loot.LootTier.valueOf(args[1].toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                tier = com.muahan.hunters.loot.LootTier.COMMON;
            }
        }
        org.bukkit.block.Block target = player.getLocation().add(player.getLocation().getDirection().setY(0).normalize().multiply(2)).getBlock();
        this.plugin.getLootManager().placeChest(target, tier);
    }

    private void handleAirdrop(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            this.plugin.getMessages().send(sender, "common.player-only", new TagResolver[0]);
            return;
        }
        Location target = player.getLocation();
        if (args.length >= 4) {
            try {
                target = new Location(player.getWorld(), Double.parseDouble(args[1]), Double.parseDouble(args[2]), Double.parseDouble(args[3]));
            } catch (NumberFormatException ignored) {
                player.sendMessage(net.kyori.adventure.text.Component.text("Kullanim: /hunters airdrop [x y z]"));
                return;
            }
        }
        if (target.getWorld() == null) {
            return;
        }
        if (!target.getBlock().getType().isAir()) {
            target = target.add(0, 1, 0);
        }
        com.muahan.hunters.game.AirdropManager.Drop drop = this.plugin.getAirdropManager().dropAt(target, true);
        if (drop == null) {
            player.sendMessage(net.kyori.adventure.text.Component.text("Airdrop birakilamadi (uygun zemin yok)."));
            return;
        }
        this.plugin.getMessages().send((CommandSender)player, "command.airdrop-called", TextUtil.tags(
            "x", String.valueOf(drop.location().getBlockX()),
            "z", String.valueOf(drop.location().getBlockZ())));
    }

    private void handleAttachment(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            this.plugin.getMessages().send(sender, "common.player-only", new TagResolver[0]);
            return;
        }
        com.muahan.hunters.weapons.AttachmentType type = args.length >= 2
            ? com.muahan.hunters.weapons.AttachmentType.byId(args[1]) : null;
        if (type == null) {
            java.util.List<String> ids = new ArrayList<>();
            for (com.muahan.hunters.weapons.AttachmentType t : com.muahan.hunters.weapons.AttachmentType.values()) {
                ids.add(t.id());
            }
            sender.sendMessage(net.kyori.adventure.text.Component.text("Kullanim: /hunters attachment <" + String.join("|", ids) + ">"));
            return;
        }
        CustomItem item = this.plugin.getItemRegistry().byId(type.customItemId());
        if (item != null) {
            player.getInventory().addItem(new ItemStack[]{item.create(1)});
            this.plugin.getMessages().send((CommandSender)player, "items.given", new TagResolver[0]);
        }
    }

    private void handleAmmo(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            this.plugin.getMessages().send(sender, "common.player-only", new TagResolver[0]);
            return;
        }
        boolean large = args.length >= 2 && (args[1].equalsIgnoreCase("large") || args[1].equalsIgnoreCase("buyuk") || args[1].equalsIgnoreCase("big"));
        int amount = 1;
        if (args.length >= 3) {
            try {
                amount = Math.max(1, Math.min(64, Integer.parseInt(args[2])));
            } catch (NumberFormatException ignored) {
                amount = 1;
            }
        }
        CustomItem item = this.plugin.getItemRegistry().byId(large ? "hunters:ammo_box_large" : "hunters:ammo_box");
        if (item != null) {
            player.getInventory().addItem(new ItemStack[]{item.create(amount)});
            this.plugin.getMessages().send((CommandSender)player, "items.given", new TagResolver[0]);
        }
    }

    private void handleItems(CommandSender sender) {
        if (!(sender instanceof Player)) {
            this.plugin.getMessages().send(sender, "common.player-only", new TagResolver[0]);
            return;
        }
        Player player = (Player)sender;
        for (CustomItem item : this.plugin.getItemRegistry().all()) {
            player.getInventory().addItem(new ItemStack[]{item.create(1)});
        }
        this.plugin.getMessages().send((CommandSender)player, "items.given", new TagResolver[0]);
    }

    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, String[] args) {
        if (args.length == 1) {
            String input = args[0].toLowerCase(Locale.ROOT);
            ArrayList<String> result = new ArrayList<String>();
            for (String sub : SUBCOMMANDS) {
                if (ADMIN_SUBCOMMANDS.contains(sub) && !sender.hasPermission("hunters.admin") || !sub.startsWith(input)) continue;
                result.add(sub);
            }
            return result;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("stats")) {
            return null;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("gun")) {
            ArrayList<String> guns = new ArrayList<String>();
            for (com.muahan.hunters.weapons.GunType t : com.muahan.hunters.weapons.GunType.values()) {
                guns.add(t.id());
            }
            return guns;
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("gun")) {
            return List.of("1", "2", "3", "4", "5");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("testchest")) {
            return List.of("common", "rare", "epic");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("attachment")) {
            ArrayList<String> ids = new ArrayList<String>();
            for (com.muahan.hunters.weapons.AttachmentType t : com.muahan.hunters.weapons.AttachmentType.values()) {
                ids.add(t.id());
            }
            return ids;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("ammo")) {
            return List.of("small", "large");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("airdrop")) {
            return List.of();
        }
        return List.of();
    }
}

