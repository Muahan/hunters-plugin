package com.muahan.hunters.items;

import com.muahan.hunters.HuntersPlugin;
import com.muahan.hunters.util.TextUtil;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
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
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

/** 4 kullanim hakki olan, her 20 sn'de 2 hak yenilenen kanca. */
public final class GrappleHook extends CustomItem {
    private static final class State {
        int charges;
        long nextRegenAt;
        long lastUse;
    }

    private final Map<UUID, State> states = new HashMap<>();
    private final Map<UUID, BukkitTask> pulling = new HashMap<>();

    public GrappleHook(HuntersPlugin plugin) {
        super(plugin, "hunters:grapple");
    }

    @Override
    public ItemStack create(int amount) {
        ItemStack item = new ItemStack(Material.LEAD, 1);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(TextUtil.line("Kanca", NamedTextColor.YELLOW));
        meta.lore(List.of(
            TextUtil.line("Sağ tık: baktığın noktaya kendini çek", NamedTextColor.GRAY),
            TextUtil.line("4 hak • her 20 sn'de 2 hak yenilenir", NamedTextColor.GRAY),
            TextUtil.line("Çekilirken shift: bırak", NamedTextColor.DARK_GRAY)));
        item.setItemMeta(meta);
        return this.tag(item);
    }

    private int maxCharges() {
        return this.plugin().getConfig().getInt("grapple.max-charges", 4);
    }

    private long regenMs() {
        return this.plugin().getConfig().getInt("grapple.regen-seconds", 20) * 1000L;
    }

    private State state(Player player) {
        State s = this.states.computeIfAbsent(player.getUniqueId(), id -> {
            State fresh = new State();
            fresh.charges = this.maxCharges();
            return fresh;
        });
        long now = System.currentTimeMillis();
        int max = this.maxCharges();
        int amount = this.plugin().getConfig().getInt("grapple.regen-amount", 2);
        while (s.charges < max && s.nextRegenAt > 0 && now >= s.nextRegenAt) {
            s.charges = Math.min(max, s.charges + amount);
            s.nextRegenAt = s.charges < max ? s.nextRegenAt + this.regenMs() : 0L;
        }
        if (s.charges >= max) {
            s.nextRegenAt = 0L;
        }
        return s;
    }

    public int charges(Player player) {
        return this.state(player).charges;
    }

    public int maxChargesPublic() {
        return this.maxCharges();
    }

    /** Sonraki yenilenmeye kalan saniye; dolu ise -1. */
    public int secondsUntilRegen(Player player) {
        State s = this.state(player);
        if (s.nextRegenAt <= 0L) {
            return -1;
        }
        return (int) Math.ceil((s.nextRegenAt - System.currentTimeMillis()) / 1000.0);
    }

    public void reset() {
        this.states.clear();
        for (BukkitTask task : this.pulling.values()) {
            task.cancel();
        }
        this.pulling.clear();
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
        if (this.plugin().getFlightManager().isInFlight(player) || this.plugin().getFlightManager().isAirborne(player)) {
            return;
        }
        State s = this.state(player);
        long now = System.currentTimeMillis();
        if (now - s.lastUse < 400) {
            return;
        }
        if (s.charges <= 0) {
            this.plugin().getMessages().actionBar(player, "items.grapple-empty",
                TextUtil.tags("seconds", String.valueOf(Math.max(1, this.secondsUntilRegen(player)))));
            player.playSound(player.getLocation(), Sound.BLOCK_DISPENSER_FAIL, 0.8f, 1.2f);
            return;
        }
        double range = this.plugin().getConfig().getDouble("grapple.range", 45.0);
        Location eye = player.getEyeLocation();
        RayTraceResult hit = player.getWorld().rayTraceBlocks(eye, eye.getDirection(), range, FluidCollisionMode.NEVER, true);
        if (hit == null) {
            this.plugin().getMessages().actionBar(player, "items.grapple-miss");
            player.playSound(player.getLocation(), Sound.BLOCK_DISPENSER_FAIL, 0.6f, 1.6f);
            return;
        }
        s.charges--;
        s.lastUse = now;
        if (s.nextRegenAt <= 0L) {
            s.nextRegenAt = now + this.regenMs();
        }
        this.pull(player, hit.getHitPosition());
    }

    private void pull(Player player, Vector anchor) {
        UUID uuid = player.getUniqueId();
        BukkitTask previous = this.pulling.remove(uuid);
        if (previous != null) {
            previous.cancel();
        }
        double speed = this.plugin().getConfig().getDouble("grapple.speed", 0.95);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_FISHING_BOBBER_THROW, 1.0f, 0.7f);
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_CROSSBOW_SHOOT, 0.8f, 1.4f);
        Particle.DustOptions rope = new Particle.DustOptions(Color.fromRGB(0xC8C8C8), 0.7f);
        BukkitTask task = new BukkitRunnable() {
            int ticks = 0;

            @Override
            public void run() {
                if (!player.isOnline() || player.isDead()) {
                    GrappleHook.this.pulling.remove(uuid);
                    this.cancel();
                    return;
                }
                Location body = player.getLocation().add(0, 1.0, 0);
                Vector to = anchor.clone().subtract(body.toVector());
                double dist = to.length();
                boolean release = this.ticks > 4 && player.isSneaking();
                if (dist < 2.3 || this.ticks > 50 || release) {
                    Vector finish = player.getVelocity().multiply(0.5);
                    finish.setY(release ? 0.1 : 0.38);
                    if (!release && dist < 2.3) {
                        finish.add(to.clone().normalize().multiply(0.2));
                    }
                    player.setVelocity(finish);
                    player.setFallDistance(0f);
                    player.playSound(player.getLocation(), Sound.BLOCK_CHAIN_BREAK, 0.8f, 1.3f);
                    GrappleHook.this.pulling.remove(uuid);
                    this.cancel();
                    return;
                }
                player.setVelocity(to.clone().normalize().multiply(speed));
                player.setFallDistance(0f);
                Location hand = player.getEyeLocation().add(0, -0.4, 0);
                Vector line = anchor.clone().subtract(hand.toVector());
                double length = Math.min(line.length(), 60.0);
                line.normalize();
                for (double d = 0.5; d < length; d += 1.0) {
                    Location p = hand.clone().add(line.clone().multiply(d));
                    player.getWorld().spawnParticle(Particle.DUST, p, 1, 0, 0, 0, 0, rope);
                }
                this.ticks++;
            }
        }.runTaskTimer(this.plugin(), 0L, 1L);
        this.pulling.put(uuid, task);
    }
}
