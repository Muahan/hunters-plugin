package com.muahan.hunters.items;

import com.muahan.hunters.HuntersPlugin;
import com.muahan.hunters.util.TextUtil;
import com.muahan.hunters.weapons.AttachmentType;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * Etkilesimli silah eklenti menüsü.
 * Ust pencere: silah + eklenti yuvalari. Alt pencere (oyuncu envanteri):
 * eklentiye tiklayinca silaha takilir, baska bir silaha tiklayinca hedef silah degisir.
 */
public final class AttachmentMenu implements InventoryHolder, Listener {
    public static final int SIZE = 27;
    private static final int GUN_SLOT = 4;
    private static final int SLOT_ROW_START = 9;
    private static final int CLOSE_SLOT = 22;

    private final HuntersPlugin plugin;
    private final int gunSlot;
    private Inventory inventory;
    private int selected = -1;

    public AttachmentMenu(HuntersPlugin plugin, int gunSlot) {
        this.plugin = plugin;
        this.gunSlot = gunSlot;
    }

    public static void open(HuntersPlugin plugin, Player player, int gunSlot) {
        if (gunSlot < 0 || gunSlot >= player.getInventory().getSize()) {
            return;
        }
        ItemStack gunStack = player.getInventory().getItem(gunSlot);
        if (!(plugin.getItemRegistry().fromItem(gunStack) instanceof GunItem)) {
            plugin.getMessages().actionBar(player, "attachments.no-gun");
            return;
        }
        AttachmentMenu menu = new AttachmentMenu(plugin, gunSlot);
        menu.inventory = Bukkit.createInventory(menu, SIZE, TextUtil.line("Silah Atölyesi", NamedTextColor.DARK_GRAY));
        menu.render(player, false);
        player.openInventory(menu.inventory);
    }

    /** Envanterdeki ilk silahin slotu (once sicak cubuk). */
    public static int findGunSlot(HuntersPlugin plugin, Player player) {
        for (int i = 0; i < 9; i++) {
            if (isGun(plugin, player.getInventory().getItem(i))) {
                return i;
            }
        }
        for (int i = 9; i < player.getInventory().getSize(); i++) {
            if (isGun(plugin, player.getInventory().getItem(i))) {
                return i;
            }
        }
        return -1;
    }

    private static boolean isGun(HuntersPlugin plugin, ItemStack stack) {
        if (stack == null || stack.getType().isAir()) {
            return false;
        }
        return plugin.getItemRegistry().fromItem(stack) instanceof GunItem;
    }

    @Override
    public Inventory getInventory() {
        return this.inventory;
    }

    private void render(Player player, boolean refreshOpen) {
        ItemStack gunStack = player.getInventory().getItem(this.gunSlot);
        if (!(this.plugin.getItemRegistry().fromItem(gunStack) instanceof GunItem gun)) {
            player.closeInventory();
            return;
        }
        List<AttachmentType> attached = gun.attachments(gunStack);
        int maxSlots = Math.max(gun.maxSlots(), attached.size());
        int start = SLOT_ROW_START + (9-maxSlots)/2;

        ItemStack filler = named(new ItemStack(Material.BLACK_STAINED_GLASS_PANE), " ", NamedTextColor.DARK_GRAY);
        for (int i = 0; i < SIZE; i++) {
            this.inventory.setItem(i, filler);
        }

        ItemStack display = gunStack.clone();
        List<Component> gunLore = new ArrayList<>();
        if (display.hasItemMeta() && display.getItemMeta().lore() != null) {
            gunLore.addAll(display.getItemMeta().lore());
        }
        gunLore.add(Component.empty());
        gunLore.add(TextUtil.line("Yuva: " + attached.size() + "/" + gun.maxSlots(), NamedTextColor.AQUA));
        gunLore.add(TextUtil.line("» Sağ tık: değiştirilecek parçayı seç", NamedTextColor.YELLOW));
        gunLore.add(TextUtil.line("» Envanterindeki bir eklentiye tıkla: silaha tak", NamedTextColor.YELLOW));
        gunLore.add(TextUtil.line("» Takılı bir eklentiye tıkla: sök ve envantere al", NamedTextColor.YELLOW));
        gunLore.add(TextUtil.line("» Başka bir silaha tıkla: hedef silahı değiştir", NamedTextColor.YELLOW));
        ItemMeta gunMeta = display.getItemMeta();
        gunMeta.lore(gunLore);
        display.setItemMeta(gunMeta);
        this.inventory.setItem(GUN_SLOT, display);

        for (int i = 0; i < Math.min(maxSlots, 9); i++) {
            ItemStack slotItem;
            if (i < attached.size()) {
                AttachmentType type = attached.get(i);
                CustomItem custom = this.plugin.getItemRegistry().byId(type.customItemId());
                slotItem = custom instanceof AttachmentItem attachmentItem ? attachmentItem.create(1) : named(new ItemStack(type.material()), type.displayName(), type.color());
                ItemMeta meta = slotItem.getItemMeta();
                List<Component> lore = new ArrayList<>();
                lore.add(TextUtil.line(type.description(), NamedTextColor.GRAY));
                lore.add(Component.empty());
                lore.add(TextUtil.line("Sol tık: sök", NamedTextColor.RED));
                lore.add(TextUtil.line(selected == i ? "Seçildi • envanterden yeni parça seç" : "Sağ tık: değiştir", NamedTextColor.AQUA));
                meta.setEnchantmentGlintOverride(selected == i);
                meta.lore(lore);
                slotItem.setItemMeta(meta);
            } else {
                slotItem = named(new ItemStack(Material.LIME_STAINED_GLASS_PANE), "Boş yuva " + (i + 1), NamedTextColor.GREEN);
                ItemMeta meta = slotItem.getItemMeta();
                meta.lore(List.of(TextUtil.line("Envanterindeki bir eklentiye tıklayarak doldur", NamedTextColor.GRAY)));
                slotItem.setItemMeta(meta);
            }
            this.inventory.setItem(start + i, slotItem);
        }

        ItemStack close = named(new ItemStack(Material.BARRIER), "Kapat", NamedTextColor.RED);
        this.inventory.setItem(CLOSE_SLOT, close);
    }

    private static ItemStack named(ItemStack item, String name, net.kyori.adventure.text.format.TextColor color) {
        ItemMeta meta = item.getItemMeta();
        meta.displayName(TextUtil.line(name, color));
        item.setItemMeta(meta);
        return item;
    }

    private void refresh(Player player) {
        ItemStack gunStack = player.getInventory().getItem(this.gunSlot);
        if (!(this.plugin.getItemRegistry().fromItem(gunStack) instanceof GunItem)) {
            player.closeInventory();
            return;
        }
        this.render(player, true);
    }

    private void tryAttach(Player player, int sourceSlot, AttachmentType type) {
        ItemStack gunStack = player.getInventory().getItem(this.gunSlot);
        if (!(this.plugin.getItemRegistry().fromItem(gunStack) instanceof GunItem gun)) {
            player.closeInventory();
            return;
        }
        if (gun.attachments(gunStack).contains(type)) {
            this.plugin.getMessages().actionBar(player, "attachments.already-attached",
                TextUtil.tags("attachment", type.displayName()));
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.8f);
            return;
        }
        ItemStack source = player.getInventory().getItem(sourceSlot);
        if (source == null || !(plugin.getItemRegistry().fromItem(source) instanceof AttachmentItem part)
                || part.type() != type || source.getAmount()<1) return;
        List<AttachmentType> parts = gun.attachments(gunStack);
        ItemStack returned = null;
        if (selected >= 0 && selected < parts.size()) {
            AttachmentType old = parts.set(selected, type);
            returned = plugin.getItemRegistry().byId(old.customItemId()).create(1);
            gun.setAttachments(gunStack, parts);
            gun.refreshLore(gunStack);
        } else if (!gun.attach(gunStack, type)) {
            plugin.getMessages().actionBar(player, "attachments.no-slot");
            return;
        }
        selected = -1;
        player.getInventory().setItem(gunSlot, gunStack);
        if (source.getAmount() == 1) player.getInventory().setItem(sourceSlot, returned);
        else {
            source.setAmount(source.getAmount()-1);
            player.getInventory().setItem(sourceSlot,source);
            if (returned != null) for (ItemStack extra : player.getInventory().addItem(returned).values())
                player.getWorld().dropItemNaturally(player.getLocation(),extra);
        }
        player.playSound(player.getLocation(), Sound.ITEM_ARMOR_EQUIP_NETHERITE, 0.8f, 1.4f);
        player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_USE, 0.35f, 1.6f);
        this.plugin.getMessages().actionBar(player, "attachments.attached",
            TextUtil.tags("attachment", type.displayName(), "gun", gun.type().displayName()));
        this.refresh(player);
    }

    private void detach(Player player, int index) {
        ItemStack gunStack = player.getInventory().getItem(this.gunSlot);
        if (!(this.plugin.getItemRegistry().fromItem(gunStack) instanceof GunItem gun)) {
            player.closeInventory();
            return;
        }
        List<AttachmentType> attached = gun.attachments(gunStack);
        if (index < 0 || index >= attached.size()) {
            return;
        }
        AttachmentType type = attached.get(index);
        selected = -1;
        if (!gun.detach(gunStack, type)) {
            return;
        }
        player.getInventory().setItem(this.gunSlot, gunStack);
        CustomItem custom = this.plugin.getItemRegistry().byId(type.customItemId());
        ItemStack item = custom == null ? new ItemStack(type.material()) : custom.create(1);
        java.util.Map<Integer, ItemStack> leftover = player.getInventory().addItem(item);
        for (ItemStack rest : leftover.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), rest);
        }
        player.playSound(player.getLocation(), Sound.ITEM_ARMOR_EQUIP_LEATHER, 0.9f, 1.2f);
        this.plugin.getMessages().actionBar(player, "attachments.detached",
            TextUtil.tags("attachment", type.displayName()));
        this.refresh(player);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof AttachmentMenu menu)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || !(event.isLeftClick() || event.isRightClick())) {
            return;
        }
        int topSize = event.getView().getTopInventory().getSize();
        int raw = event.getRawSlot();
        if (raw < topSize) {
            if (raw == CLOSE_SLOT) {
                player.closeInventory();
                return;
            }
            if (raw >= SLOT_ROW_START && raw < SLOT_ROW_START + 9) {
                ItemStack target = player.getInventory().getItem(menu.gunSlot);
                if (!(plugin.getItemRegistry().fromItem(target) instanceof GunItem gun)) return;
                int count = gun.attachments(target).size();
                int index = raw-SLOT_ROW_START-(9-Math.max(count,gun.maxSlots()))/2;
                if (index < 0 || index >= count) return;
                if (event.isRightClick()) {
                    menu.selected = menu.selected == index ? -1 : index;
                    menu.refresh(player);
                } else menu.detach(player,index);
            }
            return;
        }
        // Oyuncu envanterine tiklandi
        int invSlot = event.getSlot();
        if (invSlot < 0 || invSlot >= player.getInventory().getSize()) {
            return;
        }
        ItemStack clicked = player.getInventory().getItem(invSlot);
        if (clicked == null || clicked.getType().isAir()) {
            return;
        }
        CustomItem custom = this.plugin.getItemRegistry().fromItem(clicked);
        if (custom instanceof AttachmentItem attachment) {
            menu.tryAttach(player, invSlot, attachment.type());
        } else if (custom instanceof GunItem) {
            if (invSlot == menu.gunSlot) {
                return;
            }
            // Elde tutulan silahi degistirmek yerine hedef silahi degistir
            AttachmentMenu next = new AttachmentMenu(this.plugin, invSlot);
            next.inventory = Bukkit.createInventory(next, SIZE, TextUtil.line("Silah Atölyesi", NamedTextColor.DARK_GRAY));
            next.render(player, true);
            Bukkit.getScheduler().runTask(this.plugin, () -> player.openInventory(next.inventory));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof AttachmentMenu) {
            event.setCancelled(true);
        }
    }
}
