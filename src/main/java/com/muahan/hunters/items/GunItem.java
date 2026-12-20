package com.muahan.hunters.items;

import com.muahan.hunters.HuntersPlugin;
import com.muahan.hunters.util.TextUtil;
import com.muahan.hunters.weapons.AttachmentType;
import com.muahan.hunters.weapons.GunType;
import com.muahan.hunters.weapons.Rarity;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.NamespacedKey;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

public final class GunItem extends CustomItem {
    public static final String LEVEL_KEY = "gun_level";
    public static final String MAG_KEY = "gun_mag";
    public static final String RESERVE_KEY = "gun_reserve";
    public static final String ATTACH_KEY = "gun_attachments";

    private final GunType type;

    public GunItem(HuntersPlugin plugin, GunType type) {
        super(plugin, "hunters:" + type.id());
        this.type = type;
    }

    public GunType type() {
        return this.type;
    }

    public int maxSlots() {
        return Math.max(1, Math.min(9, this.plugin().getConfigManager().attachmentSlots()));
    }

    @Override
    public ItemStack create(int amount) {
        return this.createLevel(1);
    }

    public ItemStack createLevel(int level) {
        Rarity rarity = Rarity.of(level);
        ItemStack item = new ItemStack(this.type.material());
        ItemMeta meta = item.getItemMeta();
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(new NamespacedKey(this.plugin(), LEVEL_KEY), PersistentDataType.INTEGER, rarity.level());
        pdc.set(new NamespacedKey(this.plugin(), MAG_KEY), PersistentDataType.INTEGER, this.type.magSize());
        pdc.set(new NamespacedKey(this.plugin(), RESERVE_KEY), PersistentDataType.INTEGER, this.type.defaultReserve());
        pdc.set(new NamespacedKey(this.plugin(), ATTACH_KEY), PersistentDataType.STRING, "");
        meta.setUnbreakable(true);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_UNBREAKABLE);
        item.setItemMeta(meta);
        item = this.tag(item);
        this.refreshLore(item);
        return item;
    }

    // ------------------------------------------------------------------ yedek mermi

    public int reserveOf(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return 0;
        }
        Integer value = item.getItemMeta().getPersistentDataContainer().get(new NamespacedKey(this.plugin(), RESERVE_KEY), PersistentDataType.INTEGER);
        return value == null ? this.type.defaultReserve() : Math.max(0, value);
    }

    public int reserveCap() {
        return this.type.maxReserve();
    }

    public void setReserve(ItemStack item, int value) {
        if (item == null || !item.hasItemMeta()) {
            return;
        }
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(new NamespacedKey(this.plugin(), RESERVE_KEY), PersistentDataType.INTEGER, Math.max(0, value));
        item.setItemMeta(meta);
    }

    /** Yedek mermi ekler; eklenen miktari dondurur. */
    public int addReserve(ItemStack item, int amount) {
        int current = this.reserveOf(item);
        int cap = this.reserveCap();
        int added = Math.min(Math.max(0, amount), Math.max(0, cap - current));
        if (added > 0) {
            this.setReserve(item, current + added);
            this.refreshLore(item);
        }
        return added;
    }

    // ------------------------------------------------------------------ eklentiler

    public List<AttachmentType> attachments(ItemStack item) {
        List<AttachmentType> list = new ArrayList<>();
        if (item == null || !item.hasItemMeta()) {
            return list;
        }
        String raw = item.getItemMeta().getPersistentDataContainer().get(new NamespacedKey(this.plugin(), ATTACH_KEY), PersistentDataType.STRING);
        if (raw == null || raw.isBlank()) {
            return list;
        }
        for (String part : raw.split(",")) {
            AttachmentType attachment = AttachmentType.byId(part);
            if (attachment != null && !list.contains(attachment)) {
                list.add(attachment);
            }
        }
        return list;
    }

    public void setAttachments(ItemStack item, List<AttachmentType> list) {
        if (item == null || !item.hasItemMeta()) {
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (AttachmentType attachment : list) {
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(attachment.id());
        }
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(new NamespacedKey(this.plugin(), ATTACH_KEY), PersistentDataType.STRING, sb.toString());
        item.setItemMeta(meta);
        int capacity = maxMag(item);
        NamespacedKey key = new NamespacedKey(plugin(), MAG_KEY);
        int loaded = meta.getPersistentDataContainer().getOrDefault(key, PersistentDataType.INTEGER, type.magSize());
        if (loaded > capacity) {
            meta.getPersistentDataContainer().set(key, PersistentDataType.INTEGER, capacity);
            item.setItemMeta(meta);
            setReserve(item, reserveOf(item) + loaded - capacity);
        }
    }

    public boolean attach(ItemStack item, AttachmentType attachment) {
        List<AttachmentType> list = this.attachments(item);
        if (list.contains(attachment) || list.size() >= this.maxSlots()) {
            return false;
        }
        list.add(attachment);
        this.setAttachments(item, list);
        this.refreshLore(item);
        return true;
    }

    public boolean detach(ItemStack item, AttachmentType attachment) {
        List<AttachmentType> list = this.attachments(item);
        if (!list.remove(attachment)) {
            return false;
        }
        this.setAttachments(item, list);
        this.refreshLore(item);
        return true;
    }

    public int maxMag(ItemStack item) {
        double mult = 1.0;
        for (AttachmentType attachment : this.attachments(item)) {
            mult *= attachment.magMult();
        }
        return Math.max(1, (int) Math.round(this.type.magSize() * mult));
    }

    public double damageMultiplier(ItemStack item) {
        double mult = 1.0;
        for (AttachmentType attachment : this.attachments(item)) {
            mult *= attachment.damageMult();
        }
        return mult;
    }

    public double spreadMultiplier(ItemStack item) {
        double mult = 1.0;
        for (AttachmentType attachment : this.attachments(item)) {
            mult *= attachment.spreadMult();
        }
        return mult;
    }

    public double recoilMultiplier(ItemStack item) {
        double mult = 1.0;
        for (AttachmentType attachment : this.attachments(item)) {
            mult *= attachment.recoilMult();
        }
        return mult;
    }

    public double reloadMultiplier(ItemStack item) {
        double mult = 1.0;
        for (AttachmentType attachment : this.attachments(item)) {
            mult *= attachment.reloadMult();
        }
        return mult;
    }

    public double soundMultiplier(ItemStack item) {
        double mult = 1.0;
        for (AttachmentType attachment : this.attachments(item)) {
            mult *= attachment.soundMult();
        }
        return mult;
    }

    /** Silahin adini ve lore'unu PDC degerlerine gore yeniler. */
    public void refreshLore(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return;
        }
        int level = 1;
        int mag = this.type.magSize();
        Integer lv = item.getItemMeta().getPersistentDataContainer().get(new NamespacedKey(this.plugin(), LEVEL_KEY), PersistentDataType.INTEGER);
        if (lv != null) {
            level = lv;
        }
        Rarity rarity = Rarity.of(level);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(TextUtil.line(this.type.displayName() + " Lv." + rarity.level(), rarity.color())
            .decoration(TextDecoration.BOLD, true));
        List<AttachmentType> list = this.attachments(item);
        List<Component> lore = new ArrayList<>();
        lore.add(TextUtil.line(rarity.stars() + "  " + rarity.displayName(), rarity.color()));
        lore.add(Component.empty());
        double dmg = this.type.damage() * rarity.damageMultiplier() * this.damageMultiplier(item);
        String dmgText = this.type.pellets() > 1
            ? String.format("%.1f x %d", dmg, this.type.pellets())
            : String.format("%.1f", dmg);
        lore.add(TextUtil.line("Hasar: " + dmgText, NamedTextColor.GRAY));
        lore.add(TextUtil.line("Kafa vuruşu: x" + this.type.headshotMultiplier(), NamedTextColor.GRAY));
        int maxMag = this.maxMag(item);
        lore.add(TextUtil.line("Şarjör: " + maxMag + (maxMag != this.type.magSize() ? " (taban " + this.type.magSize() + ")" : ""), NamedTextColor.GRAY));
        lore.add(TextUtil.line("Yedek mermi: " + this.reserveOf(item) + " / " + this.reserveCap(), NamedTextColor.GOLD));
        lore.add(TextUtil.line("Menzil: " + this.type.range() + " blok", NamedTextColor.GRAY));
        lore.add(Component.empty());
        if (list.isEmpty()) {
            lore.add(TextUtil.line("Eklenti: yok (" + this.maxSlots() + " yuva)", NamedTextColor.DARK_GRAY));
        } else {
            lore.add(TextUtil.line("Eklentiler (" + list.size() + "/" + this.maxSlots() + "):", NamedTextColor.WHITE));
            for (AttachmentType attachment : list) {
                lore.add(TextUtil.line(" • " + attachment.displayName() + " - " + attachment.description(), attachment.color()));
            }
        }
        lore.add(Component.empty());
        String usage = this.type == GunType.SNIPER
            ? "Sol tık: ateş • Sağ tık: zoom • F: şarjör"
            : "Sol tık: ateş • F: şarjör değiştir";
        lore.add(TextUtil.line(usage, NamedTextColor.DARK_GRAY));
        lore.add(TextUtil.line("Shift + Sağ tık: eklenti menüsü", NamedTextColor.YELLOW));
        meta.lore(lore);
        meta.setUnbreakable(true);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_UNBREAKABLE);
        item.setItemMeta(meta);
        // tag'i koru
        this.tag(item);
    }

    @Override
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Action action = event.getAction();
        if (action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK) {
            if (event.getClickedBlock() != null && this.plugin().getLootManager().isLootChest(event.getClickedBlock())) {
                return;
            }
            event.setCancelled(true);
            if (event.getPlayer().isSneaking()) {
                AttachmentMenu.open(this.plugin(), event.getPlayer(), event.getPlayer().getInventory().getHeldItemSlot());
                return;
            }
            if (this.type == GunType.SNIPER) {
                this.plugin().getWeaponManager().toggleScope(event.getPlayer());
            }
            return;
        }
        if (action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK) {
            event.setCancelled(true);
            this.plugin().getWeaponManager().fire(event.getPlayer(), this);
        }
    }

    /** Yakindan sol tik: yumruk yerine ates et. */
    @Override
    public void onHitEntity(org.bukkit.event.entity.EntityDamageByEntityEvent event, org.bukkit.entity.Player attacker) {
        if (this.plugin().getWeaponManager().isShooting(attacker)) {
            return;
        }
        event.setCancelled(true);
        this.plugin().getWeaponManager().fire(attacker, this);
    }
}
