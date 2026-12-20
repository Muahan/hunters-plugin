package com.muahan.hunters.game;

import com.muahan.hunters.HuntersPlugin;
import io.papermc.paper.entity.TeleportFlag;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

/**
 * Oyun basinda oyuncular havadaki bir ucakta bekler, SHIFT ile istedikleri zaman atlar.
 * Atladiktan sonra serbest dusus + (yere yaklasinca ya da shift ile) parasut.
 */
public final class FlightManager {
    private static final class Air {
        boolean chute;
        int ticks;
    }

    private final HuntersPlugin plugin;
    private final Random random = new Random();
    private final Map<UUID, ArmorStand> seats = new HashMap<>();
    private final Map<UUID, Air> airborne = new HashMap<>();
    private final Map<UUID, Integer> seatIndex = new HashMap<>();
    private final List<BlockDisplay> parts = new ArrayList<>();
    private BukkitTask flightTask;
    private BukkitTask airTask;
    private Runnable onEnd;
    private Location planePos;
    private Vector direction;
    private double speed;
    private int totalTicks;
    private int elapsed;

    public FlightManager(HuntersPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean isInFlight(Player player) {
        return this.seats.containsKey(player.getUniqueId());
    }

    public boolean isAirborne(Player player) {
        return this.airborne.containsKey(player.getUniqueId());
    }

    public boolean isFlightActive() {
        return this.flightTask != null;
    }

    /** Ucusun kalan orani (0-1). */
    public float flightProgressRemaining() {
        if (this.totalTicks <= 0) {
            return 0f;
        }
        return Math.max(0f, Math.min(1f, 1f - (float) this.elapsed / this.totalTicks));
    }

    public void start(World world, List<Player> players, Runnable onEnd) {
        this.cleanup();
        this.onEnd = onEnd;
        double half = this.plugin.getConfigManager().borderStartSize() / 2.0 + 30.0;
        double angle = this.random.nextDouble() * Math.PI * 2.0;
        this.direction = new Vector(Math.cos(angle), 0, Math.sin(angle));
        double y = Math.min(world.getMaxHeight() - 12.0, this.plugin.getConfig().getDouble("flight.height", 200.0));
        double cx = this.plugin.getConfigManager().borderCenterX();
        double cz = this.plugin.getConfigManager().borderCenterZ();
        float yaw = (float) Math.toDegrees(Math.atan2(-this.direction.getX(), this.direction.getZ()));
        this.planePos = new Location(world, cx - this.direction.getX() * half, y, cz - this.direction.getZ() * half, yaw, 0f);
        this.speed = this.plugin.getConfig().getDouble("flight.speed", 0.35);
        this.totalTicks = (int) Math.ceil(half * 2.0 / this.speed);
        this.elapsed = 0;
        this.spawnPlane();

        int n = players.size();
        for (int i = 0; i < n; i++) {
            Player player = players.get(i);
            Location seat = this.seatLocation(i, n);
            ArmorStand stand = world.spawn(seat, ArmorStand.class, as -> {
                as.setInvisible(true);
                as.setGravity(false);
                as.setMarker(true);
                as.setSmall(true);
                as.setBasePlate(false);
                as.setSilent(true);
                as.setInvulnerable(true);
                as.setPersistent(false);
            });
            player.teleport(seat);
            player.setInvulnerable(true);
            player.setFallDistance(0f);
            stand.addPassenger(player);
            this.seats.put(player.getUniqueId(), stand);
            this.seatIndex.put(player.getUniqueId(), i);
            player.playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_FLAP, 0.8f, 1.2f);
        }

        final int count = n;
        this.flightTask = new BukkitRunnable() {
            @Override
            public void run() {
                FlightManager.this.flightTick(count);
            }
        }.runTaskTimer(this.plugin, 1L, 1L);
        this.airTask = new BukkitRunnable() {
            @Override
            public void run() {
                FlightManager.this.airTick();
            }
        }.runTaskTimer(this.plugin, 1L, 1L);
    }

    private Location seatLocation(int index, int total) {
        double ang = index * (Math.PI * 2.0 / Math.max(1, total));
        double r = 2.6;
        return this.planePos.clone().add(Math.cos(ang) * r, -2.6, Math.sin(ang) * r);
    }

    private void spawnPlane() {
        World world = this.planePos.getWorld();
        this.addPart(world, Material.WHITE_CONCRETE, -0.5f, -0.5f, -3.5f, 1f, 1f, 7f);
        this.addPart(world, Material.ORANGE_CONCRETE, -0.4f, -0.4f, 3.5f, 0.8f, 0.8f, 0.8f);
        this.addPart(world, Material.LIGHT_GRAY_CONCRETE, -5f, -0.1f, -0.8f, 10f, 0.2f, 1.6f);
        this.addPart(world, Material.RED_CONCRETE, -5f, -0.1f, -0.8f, 0.8f, 0.22f, 1.6f);
        this.addPart(world, Material.RED_CONCRETE, 4.2f, -0.1f, -0.8f, 0.8f, 0.22f, 1.6f);
        this.addPart(world, Material.LIGHT_GRAY_CONCRETE, -2f, 0f, -3.5f, 4f, 0.15f, 1.1f);
        this.addPart(world, Material.RED_CONCRETE, -0.1f, 0.5f, -3.5f, 0.2f, 1.5f, 1.2f);
        this.addPart(world, Material.LIGHT_BLUE_STAINED_GLASS, -0.35f, 0.5f, 0.6f, 0.7f, 0.45f, 1.5f);
    }

    private void addPart(World world, Material material, float tx, float ty, float tz, float sx, float sy, float sz) {
        BlockDisplay display = world.spawn(this.planePos, BlockDisplay.class, d -> {
            d.setBlock(material.createBlockData());
            d.setPersistent(false);
            d.setViewRange(4.0f);
            d.setTransformation(new Transformation(new Vector3f(tx, ty, tz), new AxisAngle4f(), new Vector3f(sx, sy, sz), new AxisAngle4f()));
        });
        this.parts.add(display);
    }

    private void flightTick(int originalCount) {
        this.elapsed++;
        this.planePos.add(this.direction.getX() * this.speed, 0, this.direction.getZ() * this.speed);
        for (BlockDisplay part : this.parts) {
            part.teleport(this.planePos);
        }
        World world = this.planePos.getWorld();
        if (this.elapsed % 3 == 0) {
            Location tail = this.planePos.clone().subtract(this.direction.clone().multiply(3.6));
            world.spawnParticle(Particle.CLOUD, tail, 3, 0.2, 0.2, 0.2, 0.01);
        }
        Iterator<Map.Entry<UUID, ArmorStand>> it = this.seats.entrySet().iterator();
        int index = 0;
        List<UUID> toJump = new ArrayList<>();
        while (it.hasNext()) {
            Map.Entry<UUID, ArmorStand> entry = it.next();
            Player player = Bukkit.getPlayer(entry.getKey());
            ArmorStand stand = entry.getValue();
            if (player == null || !player.isOnline() || player.getVehicle() != stand) {
                toJump.add(entry.getKey());
                continue;
            }
            Location seat = this.seatLocation(this.seatIndex.getOrDefault(entry.getKey(), index), Math.max(originalCount, 1));
            index++;
            stand.teleport(seat, PlayerTeleportEvent.TeleportCause.PLUGIN, TeleportFlag.EntityState.RETAIN_PASSENGERS);
        }
        for (UUID uuid : toJump) {
            this.jump(uuid);
        }
        if (this.seats.isEmpty() || this.elapsed >= this.totalTicks) {
            List<UUID> rest = new ArrayList<>(this.seats.keySet());
            for (UUID uuid : rest) {
                this.jump(uuid);
            }
            this.removePlane();
            if (this.flightTask != null) {
                this.flightTask.cancel();
                this.flightTask = null;
            }
            Runnable callback = this.onEnd;
            this.onEnd = null;
            if (callback != null) {
                callback.run();
            }
        }
    }

    private void jump(UUID uuid) {
        ArmorStand stand = this.seats.remove(uuid);
        if (stand != null) {
            stand.eject();
            stand.remove();
        }
        Player player = Bukkit.getPlayer(uuid);
        if (player == null || !player.isOnline()) {
            return;
        }
        player.setInvulnerable(false);
        player.setFallDistance(0f);
        this.airborne.put(uuid, new Air());
        player.playSound(player.getLocation(), Sound.ITEM_ELYTRA_FLYING, 1.0f, 1.0f);
        this.plugin.getMessages().send(player, "game.jumped");
    }

    private void airTick() {
        Iterator<Map.Entry<UUID, Air>> it = this.airborne.entrySet().iterator();
        double chuteHeight = this.plugin.getConfig().getDouble("flight.chute-height", 45.0);
        while (it.hasNext()) {
            Map.Entry<UUID, Air> entry = it.next();
            Player player = Bukkit.getPlayer(entry.getKey());
            Air air = entry.getValue();
            if (player == null || !player.isOnline() || !this.plugin.getGameManager().isAliveParticipant(player)) {
                it.remove();
                continue;
            }
            air.ticks++;
            Location loc = player.getLocation();
            World world = loc.getWorld();
            if ((player.isOnGround() && air.ticks > 10) || loc.getBlock().isLiquid()) {
                this.land(player);
                it.remove();
                continue;
            }
            double ground = world.getHighestBlockYAt(loc);
            double height = loc.getY() - ground;
            Vector look = loc.getDirection();
            Vector horizontal = new Vector(look.getX(), 0, look.getZ());
            if (horizontal.lengthSquared() > 1.0E-4) {
                horizontal.normalize();
            }
            if (!air.chute && (height <= chuteHeight || (player.isSneaking() && air.ticks > 15))) {
                air.chute = true;
                player.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 1200, 0, false, false));
                player.playSound(player.getLocation(), Sound.ENTITY_BAT_TAKEOFF, 1.0f, 0.8f);
                player.playSound(player.getLocation(), Sound.ITEM_ARMOR_EQUIP_ELYTRA, 1.0f, 1.0f);
                this.plugin.getMessages().actionBar(player, "game.chute-open");
            }
            Vector velocity;
            if (air.chute) {
                velocity = horizontal.multiply(0.32);
                velocity.setY(-0.13);
                if (air.ticks % 2 == 0) {
                    this.canopy(player);
                }
            } else {
                double dive = Math.max(-0.4, Math.min(1.0, loc.getPitch() / 70.0));
                double hs = dive >= 0 ? 0.25 + 0.6 * dive : 0.15;
                double vy = dive >= 0 ? -0.7 - 0.8 * dive : -0.5;
                velocity = horizontal.multiply(hs);
                velocity.setY(vy);
                if (air.ticks % 4 == 0) {
                    world.spawnParticle(Particle.CLOUD, loc, 2, 0.3, 0.3, 0.3, 0.02);
                }
            }
            player.setVelocity(velocity);
            player.setFallDistance(0f);
        }
        if (this.airborne.isEmpty() && this.flightTask == null && this.airTask != null) {
            this.airTask.cancel();
            this.airTask = null;
        }
    }

    private void canopy(Player player) {
        Location center = player.getLocation().add(0, 2.7, 0);
        Particle.DustOptions dust = new Particle.DustOptions(Color.WHITE, 1.2f);
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4.0;
            Location p = center.clone().add(Math.cos(a) * 1.3, 0, Math.sin(a) * 1.3);
            player.getWorld().spawnParticle(Particle.DUST, p, 1, 0, 0, 0, 0, dust);
        }
    }

    private void land(Player player) {
        player.removePotionEffect(PotionEffectType.SLOW_FALLING);
        player.setFallDistance(0f);
        player.setNoDamageTicks(30);
        player.playSound(player.getLocation(), Sound.BLOCK_GRASS_STEP, 1.0f, 0.7f);
        player.getWorld().spawnParticle(Particle.CLOUD, player.getLocation(), 12, 0.5, 0.1, 0.5, 0.05);
        this.plugin.getMessages().actionBar(player, "game.landed");
    }

    private void removePlane() {
        for (BlockDisplay part : this.parts) {
            part.remove();
        }
        this.parts.clear();
    }

    /** Tum ucus durumunu temizler; oyuncular yerinde birakilir. */
    public void cleanup() {
        if (this.flightTask != null) {
            this.flightTask.cancel();
            this.flightTask = null;
        }
        if (this.airTask != null) {
            this.airTask.cancel();
            this.airTask = null;
        }
        for (Map.Entry<UUID, ArmorStand> entry : this.seats.entrySet()) {
            entry.getValue().eject();
            entry.getValue().remove();
            Player p = Bukkit.getPlayer(entry.getKey());
            if (p != null) {
                p.setInvulnerable(false);
            }
        }
        this.seats.clear();
        this.seatIndex.clear();
        for (UUID uuid : this.airborne.keySet()) {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null) {
                p.removePotionEffect(PotionEffectType.SLOW_FALLING);
            }
        }
        this.airborne.clear();
        this.removePlane();
        this.onEnd = null;
        this.totalTicks = 0;
        this.elapsed = 0;
    }

}
