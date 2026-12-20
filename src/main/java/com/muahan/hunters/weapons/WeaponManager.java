package com.muahan.hunters.weapons;

import com.muahan.hunters.HuntersPlugin;
import com.muahan.hunters.game.GameManager;
import com.muahan.hunters.items.CustomItem;
import com.muahan.hunters.items.GunItem;
import com.muahan.hunters.util.Fx;
import com.muahan.hunters.util.TextUtil;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.Material;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import java.util.HashSet;
import java.util.Set;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

/** Silah atesleme, sarjor, yeniden doldurma, kafa vurusu. */
public final class WeaponManager {
    private static final class Hit {
        double damage;
        boolean head;
    }

    private final HuntersPlugin plugin;
    private final Random random = new Random();
    private final Map<UUID, Long> lastShot = new HashMap<>();
    private final Map<UUID, Long> recentHeadshots = new HashMap<>();
    private final Map<UUID, BukkitTask> reloading = new HashMap<>();
    private final Set<UUID> scoped = new HashSet<>();
    private final Set<UUID> shooting = new HashSet<>();
    private final NamespacedKey levelKey;
    private final NamespacedKey magKey;

    public WeaponManager(HuntersPlugin plugin) {
        this.plugin = plugin;
        this.levelKey = new NamespacedKey(plugin, GunItem.LEVEL_KEY);
        this.magKey = new NamespacedKey(plugin, GunItem.MAG_KEY);
    }

    public int levelOf(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return 1;
        }
        Integer value = item.getItemMeta().getPersistentDataContainer().get(this.levelKey, PersistentDataType.INTEGER);
        return value == null ? 1 : value;
    }

    private int magOf(ItemStack item, GunType type) {
        Integer value = item.getItemMeta().getPersistentDataContainer().get(this.magKey, PersistentDataType.INTEGER);
        return value == null ? type.magSize() : value;
    }

    private void setMag(Player player, ItemStack item, int mag) {
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(this.magKey, PersistentDataType.INTEGER, mag);
        item.setItemMeta(meta);
        player.getInventory().setItemInMainHand(item);
    }

    public boolean isReloading(Player player) {
        return this.reloading.containsKey(player.getUniqueId());
    }

    public void cancelReload(Player player) {
        BukkitTask task = this.reloading.remove(player.getUniqueId());
        if (task != null) {
            task.cancel();
            player.setExp(0f);
        }
    }

    public void clear() {
        for (BukkitTask task : this.reloading.values()) {
            task.cancel();
        }
        this.reloading.clear();
        this.lastShot.clear();
        this.recentHeadshots.clear();
        for (UUID id : new HashSet<>(this.scoped)) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                this.unscope(p);
            }
        }
        this.scoped.clear();
    }

    private boolean canUse(Player player) {
        GameManager game = this.plugin.getGameManager();
        if (this.plugin.getFlightManager().isInFlight(player)) {
            return false;
        }
        return game.isAliveParticipant(player) || player.hasPermission("hunters.admin");
    }

    public boolean isShooting(Player player) {
        return this.shooting.contains(player.getUniqueId());
    }

    /** Oldurulen oyuncunun son vurusu kafa vurusu muydu? (kill feed yildizi icin) */
    public boolean consumeHeadshot(Player victim) {
        Long at = this.recentHeadshots.remove(victim.getUniqueId());
        return at != null && System.currentTimeMillis() - at <= 1500L;
    }

    public boolean isScoped(Player player) {
        return this.scoped.contains(player.getUniqueId());
    }

    /** Sol tik: atesle (SMG icin 3'lu seri). */
    public void fire(Player player, GunItem gun) {
        if (!this.canUse(player)) {
            return;
        }
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (!gun.matches(hand) || this.isReloading(player)) {
            return;
        }
        GunType type = gun.type();
        UUID uuid = player.getUniqueId();
        long now = System.currentTimeMillis();
        if (now - this.lastShot.getOrDefault(uuid, 0L) < type.cooldownTicks() * 50L - 15L) {
            return;
        }
        this.lastShot.put(uuid, now);
        this.shootOnce(player, gun);
        for (int i = 1; i < type.burst(); i++) {
            Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                if (player.isOnline() && !this.isReloading(player) && gun.matches(player.getInventory().getItemInMainHand())) {
                    this.shootOnce(player, gun);
                }
            }, 2L * i);
        }
    }

    private void shootOnce(Player player, GunItem gun) {
        ItemStack hand = player.getInventory().getItemInMainHand();
        GunType type = gun.type();
        int level = this.levelOf(hand);
        Rarity rarity = Rarity.of(level);
        int mag = this.magOf(hand, type);
        if (mag <= 0) {
            player.playSound(player.getLocation(), Sound.BLOCK_DISPENSER_FAIL, 0.8f, 1.5f);
            this.reload(player);
            return;
        }
        mag--;
        this.setMag(player, hand, mag);
        hand = player.getInventory().getItemInMainHand();
        boolean scopedNow = type == GunType.SNIPER && this.isScoped(player);
        double spreadDeg = (scopedNow ? 0.05 : type.spreadDeg()) * gun.spreadMultiplier(hand);
        double damageMult = gun.damageMultiplier(hand);
        double recoilMult = gun.recoilMultiplier(hand);
        double soundMult = gun.soundMultiplier(hand);

        World world = player.getWorld();
        Location eye = player.getEyeLocation();
        Vector base = eye.getDirection().normalize();
        double perShot = type.damage() * rarity.damageMultiplier() * damageMult;
        Map<LivingEntity, Hit> hits = new LinkedHashMap<>();
        Particle.DustOptions tracer = new Particle.DustOptions(rarity.bukkitColor(), 0.55f);

        for (int i = 0; i < type.pellets(); i++) {
            Vector dir = this.spread(base, spreadDeg);
            RayTraceResult result = world.rayTrace(eye, dir, type.range(), FluidCollisionMode.NEVER, true, 0.12,
                entity -> this.isTarget(entity, player));
            double distance = type.range();
            if (result != null) {
                distance = eye.toVector().distance(result.getHitPosition());
                Entity hitEntity = result.getHitEntity();
                if (hitEntity instanceof LivingEntity living) {
                    double damage = perShot;
                    if (type.falloff()) {
                        double near = type.range() * 0.4;
                        double factor = distance <= near ? 1.0 : Math.max(0.3, 1.0 - (distance - near) / (type.range() - near) * 0.7);
                        damage *= factor;
                    }
                    boolean head = result.getHitPosition().getY() >= living.getBoundingBox().getMaxY() - 0.5;
                    Hit hit = hits.computeIfAbsent(living, k -> new Hit());
                    hit.damage += head ? damage * type.headshotMultiplier() : damage;
                    hit.head |= head;
                } else if (result.getHitBlock() != null) {
                    world.spawnParticle(Particle.BLOCK, result.getHitPosition().toLocation(world), 6, 0.1, 0.1, 0.1, 0,
                        result.getHitBlock().getBlockData());
                }
            }
            if (type.pellets() == 1 || i % 3 == 0) {
                this.drawTracer(world, eye, dir, distance, tracer, type == GunType.SNIPER);
            }
        }

        this.muzzle(player, eye, base, type, soundMult);
        for (Map.Entry<LivingEntity, Hit> entry : hits.entrySet()) {
            this.applyHit(player, entry.getKey(), entry.getValue(), type, base);
        }

        Location look = player.getLocation();
        player.setRotation(look.getYaw(), (float) Math.max(-90.0, look.getPitch() - type.recoil() * recoilMult * (scopedNow ? 0.4 : 1.0)));
        if (mag == 0) {
            this.reload(player);
        }
    }

    private boolean isTarget(Entity entity, Player shooter) {
        if (entity == shooter || !(entity instanceof LivingEntity) || entity instanceof ArmorStand) {
            return false;
        }
        if (entity instanceof Player other) {
            return other.getGameMode() == GameMode.SURVIVAL || other.getGameMode() == GameMode.ADVENTURE;
        }
        return true;
    }

    private Vector spread(Vector base, double degrees) {
        if (degrees <= 0.0) {
            return base.clone();
        }
        double radians = Math.toRadians(degrees);
        Vector dir = base.clone();
        dir.add(new Vector(this.random.nextGaussian(), this.random.nextGaussian(), this.random.nextGaussian())
            .multiply(Math.tan(radians) / 2.0));
        return dir.normalize();
    }

    private void drawTracer(World world, Location eye, Vector dir, double distance, Particle.DustOptions dust, boolean sniper) {
        Location start = eye.clone().add(dir.clone().multiply(1.2)).add(0, -0.15, 0);
        double step = sniper ? 1.5 : 1.0;
        Vector stepVec = dir.clone().multiply(step);
        Location point = start.clone();
        for (double d = 1.2; d < distance; d += step) {
            world.spawnParticle(Particle.DUST, point, 1, 0, 0, 0, 0, dust);
            if (sniper) {
                world.spawnParticle(Particle.END_ROD, point, 1, 0, 0, 0, 0);
            }
            point.add(stepVec);
        }
    }

    private void muzzle(Player player, Location eye, Vector dir, GunType type, double soundMult) {
        World world = player.getWorld();
        Location muzzle = eye.clone().add(dir.clone().multiply(1.0)).add(0, -0.2, 0);
        int puffs = (int) Math.max(1, Math.round(2 * soundMult));
        world.spawnParticle(Particle.FLAME, muzzle, puffs, 0.03, 0.03, 0.03, 0.02);
        world.spawnParticle(Particle.SMOKE, muzzle, puffs, 0.03, 0.03, 0.03, 0.01);
        Location at = player.getLocation();
        float vol = (float) Math.max(0.05, Math.min(1.0, soundMult));
        float pitch = soundMult < 0.99 ? 1.08f : 1.0f;
        switch (type) {
            case PISTOL -> world.playSound(at, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 1.0f * vol, 1.7f * pitch);
            case SMG -> world.playSound(at, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 0.8f * vol, 2.0f * pitch);
            case RIFLE -> {
                world.playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 0.35f * vol, 2.0f * pitch);
                world.playSound(at, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 1.0f * vol, 1.3f * pitch);
            }
            case SHOTGUN -> {
                world.playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 0.8f * vol, 1.3f * pitch);
                world.playSound(at, Sound.BLOCK_PISTON_EXTEND, 0.6f * vol, 1.8f * pitch);
            }
            case SNIPER -> {
                world.playSound(at, Sound.ENTITY_WARDEN_SONIC_BOOM, 0.6f * vol, 1.9f * pitch);
                world.playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 0.7f * vol, 1.4f * pitch);
            }
        }
    }

    private void applyHit(Player shooter, LivingEntity target, Hit hit, GunType type, Vector dir) {
        Vector oldVelocity = target.getVelocity();
        target.setNoDamageTicks(0);
        if (hit.head && target instanceof Player victim) {
            this.recentHeadshots.put(victim.getUniqueId(), System.currentTimeMillis());
        }
        this.shooting.add(shooter.getUniqueId());
        try {
            target.damage(hit.damage, shooter);
        } finally {
            this.shooting.remove(shooter.getUniqueId());
        }
        if (type == GunType.SHOTGUN) {
            target.setVelocity(oldVelocity.add(dir.clone().setY(0).normalize().multiply(0.3)).setY(oldVelocity.getY() + 0.1));
        } else {
            target.setVelocity(oldVelocity);
        }
        Fx.blood(target, hit.damage, hit.head);
        if (hit.head) {
            shooter.playSound(shooter.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, 1.0f, 1.0f);
            shooter.playSound(shooter.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 0.6f);
            this.plugin.getMessages().actionBar(shooter, "combat.headshot",
                TextUtil.tags("damage", String.format("%.1f", hit.damage)));
            if (target instanceof Player victim) {
                victim.playSound(victim.getLocation(), Sound.ENTITY_PLAYER_HURT, 1.0f, 0.6f);
            }
        } else {
            shooter.playSound(shooter.getLocation(), Sound.ENTITY_ARROW_HIT_PLAYER, 0.6f, 1.3f);
        }
    }

    public void reload(Player player) {
        if (!this.canUse(player) || this.isReloading(player)) {
            return;
        }
        ItemStack hand = player.getInventory().getItemInMainHand();
        CustomItem custom = this.plugin.getItemRegistry().fromItem(hand);
        if (!(custom instanceof GunItem gun)) {
            return;
        }
        GunType type = gun.type();
        int maxMag = gun.maxMag(hand);
        if (this.magOf(hand, type) >= maxMag) {
            return;
        }
        if (gun.reserveOf(hand) <= 0) {
            this.plugin.getMessages().actionBar(player, "weapon.no-reserve");
            player.playSound(player.getLocation(), Sound.BLOCK_DISPENSER_FAIL, 0.7f, 1.2f);
            return;
        }
        Rarity rarity = Rarity.of(this.levelOf(hand));
        this.unscope(player);
        int total = Math.max(6, (int) Math.round(type.reloadTicks() * rarity.reloadMultiplier() * gun.reloadMultiplier(hand)));
        UUID uuid = player.getUniqueId();
        int slot = player.getInventory().getHeldItemSlot();
        player.playSound(player.getLocation(), Sound.BLOCK_IRON_TRAPDOOR_OPEN, 0.8f, 1.5f);
        BukkitTask task = new BukkitRunnable() {
            int ticks = 0;

            @Override
            public void run() {
                if (!player.isOnline() || player.getInventory().getHeldItemSlot() != slot
                    || !gun.matches(player.getInventory().getItemInMainHand())) {
                    WeaponManager.this.reloading.remove(uuid);
                    if (player.isOnline()) {
                        player.setExp(0f);
                    }
                    this.cancel();
                    return;
                }
                this.ticks += 2;
                player.setExp(Math.min(0.999f, this.ticks / (float) total));
                if (this.ticks >= total) {
                    WeaponManager.this.reloading.remove(uuid);
                    ItemStack current = player.getInventory().getItemInMainHand();
                    int magNow = WeaponManager.this.magOf(current, type);
                    int fullMag = gun.maxMag(current);
                    int reserve = gun.reserveOf(current);
                    int take = Math.min(Math.max(0, fullMag - magNow), reserve);
                    if (take > 0) {
                        gun.setReserve(current, reserve - take);
                        WeaponManager.this.setMag(player, current, magNow + take);
                        gun.refreshLore(player.getInventory().getItemInMainHand());
                    }
                    player.setExp(0f);
                    player.playSound(player.getLocation(), Sound.BLOCK_IRON_TRAPDOOR_CLOSE, 0.9f, 1.8f);
                    player.playSound(player.getLocation(), Sound.ITEM_CROSSBOW_LOADING_END, 0.8f, 1.2f);
                    this.cancel();
                }
            }
        }.runTaskTimer(this.plugin, 0L, 2L);
        this.reloading.put(uuid, task);
    }

    // ------------------------------------------------------------------ scope / HUD

    public void toggleScope(Player player) {
        if (!this.canUse(player)) {
            return;
        }
        if (this.isScoped(player)) {
            this.unscope(player);
            player.playSound(player.getLocation(), Sound.ITEM_SPYGLASS_STOP_USING, 1.0f, 1.0f);
            return;
        }
        if (this.isReloading(player)) {
            return;
        }
        this.scoped.add(player.getUniqueId());
        player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, PotionEffect.INFINITE_DURATION, 4, false, false, false));
        player.sendEquipmentChange(player, EquipmentSlot.HEAD, new ItemStack(Material.CARVED_PUMPKIN));
        player.playSound(player.getLocation(), Sound.ITEM_SPYGLASS_USE, 1.0f, 1.0f);
    }

    public void unscope(Player player) {
        if (!this.scoped.remove(player.getUniqueId())) {
            return;
        }
        player.removePotionEffect(PotionEffectType.SLOWNESS);
        ItemStack helmet = player.getInventory().getHelmet();
        player.sendEquipmentChange(player, EquipmentSlot.HEAD, helmet == null ? new ItemStack(Material.AIR) : helmet);
    }

    /** Elde sniper yoksa zoom'u kapatir (HUD tick'inden cagrilir). */
    public void validateScopes() {
        for (UUID id : new HashSet<>(this.scoped)) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) {
                this.scoped.remove(id);
                continue;
            }
            CustomItem custom = this.plugin.getItemRegistry().fromItem(p.getInventory().getItemInMainHand());
            if (!(custom instanceof GunItem g) || g.type() != GunType.SNIPER) {
                this.unscope(p);
            }
        }
    }

    /** {sarjor, maksSarjor, seviye, yedekMermi, yedekKapasite} */
    public int[] ammoOf(ItemStack hand, GunItem gun) {
        return new int[]{this.magOf(hand, gun.type()), gun.maxMag(hand), this.levelOf(hand), gun.reserveOf(hand), gun.reserveCap()};
    }
}
