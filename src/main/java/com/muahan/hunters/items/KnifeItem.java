package com.muahan.hunters.items;

import com.muahan.hunters.HuntersPlugin;
import com.muahan.hunters.util.Fx;
import com.muahan.hunters.util.TextUtil;
import java.util.List;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Vector;

/** Hizli saldiran bicak; arkadan vurusta buyuk hasar. */
public final class KnifeItem extends CustomItem {
    private static final double BASE_DAMAGE = 5.0;
    private static final double BACKSTAB_DAMAGE = 11.0;

    public KnifeItem(HuntersPlugin plugin) {
        super(plugin, "hunters:knife");
    }

    @Override
    public ItemStack create(int amount) {
        ItemStack item = new ItemStack(Material.IRON_SWORD, 1);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(TextUtil.line("Bıçak", NamedTextColor.WHITE));
        meta.lore(List.of(
            TextUtil.line("Hızlı saldırı • hasar: 5", NamedTextColor.GRAY),
            TextUtil.line("Arkadan vuruş: 11 hasar", NamedTextColor.RED)));
        meta.addAttributeModifier(Attribute.ATTACK_SPEED,
            new AttributeModifier(new NamespacedKey(this.plugin(), "knife_speed"), -1.2, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        item.setItemMeta(meta);
        return this.tag(item);
    }

    @Override
    public void onHitEntity(EntityDamageByEntityEvent event, Player attacker) {
        if (!(event.getEntity() instanceof LivingEntity target)) {
            return;
        }
        Vector a = attacker.getLocation().getDirection().setY(0);
        Vector t = target.getLocation().getDirection().setY(0);
        boolean backstab = a.lengthSquared() > 1.0E-4 && t.lengthSquared() > 1.0E-4 && a.normalize().dot(t.normalize()) > 0.5;
        event.setDamage(backstab ? BACKSTAB_DAMAGE : BASE_DAMAGE);
        if (backstab) {
            Fx.blood(target, BACKSTAB_DAMAGE, true);
            attacker.playSound(attacker.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, 1.0f, 0.8f);
            this.plugin().getMessages().actionBar(attacker, "combat.backstab");
        }
    }
}
