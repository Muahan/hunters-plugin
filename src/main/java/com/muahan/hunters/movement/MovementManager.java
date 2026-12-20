package com.muahan.hunters.movement;

import com.muahan.hunters.HuntersPlugin;
import com.muahan.hunters.game.GameManager;
import com.muahan.hunters.game.GameState;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

/** Parkur gucleri: slide (kayma), roll (takla), climb (duvar tirmanma + ustten atlama). */
public final class MovementManager implements Listener {
    private static final class PState {
        boolean wasOnGround = true;
        int airTicks;
        int lastSprintTick = -100;
        int slideTicks;
        Vector slideDir = new Vector(0, 0, 0);
        long lastSlideMs;
        long lastSneakMs;
        boolean climbing;
        double stamina = -1;
        int cooldown;
        boolean exhausted;
        Location previous;
    }

    private final HuntersPlugin plugin;
    private final Map<UUID, PState> states = new HashMap<>();
    private BukkitTask task;

    public MovementManager(HuntersPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        this.stop();
        this.task = new BukkitRunnable() {
            @Override
            public void run() {
                MovementManager.this.tick();
            }
        }.runTaskTimer(this.plugin, 1L, 1L);
    }

    public void stop() {
        if (this.task != null) {
            this.task.cancel();
            this.task = null;
        }
        this.states.clear();
    }

    public void reset() {
        this.states.clear();
    }

    private int maxStamina() {
        return Math.clamp(plugin.getConfig().getInt("stamina.max", 100), 1, 100000);
    }

    public int staminaOf(Player player) {
        PState s = this.states.get(player.getUniqueId());
        return s == null || s.stamina < 0 ? this.maxStamina() : (int)Math.ceil(s.stamina);
    }

    public int maxStaminaPublic() {
        return this.maxStamina();
    }

    private boolean eligible(Player player) {
        GameManager game = this.plugin.getGameManager();
        GameState state = game.state();
        if (state != GameState.GRACE && state != GameState.ACTIVE) {
            return false;
        }
        return game.isAliveParticipant(player)
            && !this.plugin.getFlightManager().isInFlight(player)
            && !this.plugin.getFlightManager().isAirborne(player);
    }

    private PState state(Player player) {
        return this.states.computeIfAbsent(player.getUniqueId(), id -> new PState());
    }

    private static Vector horizontalLook(Player player) {
        Vector v = player.getLocation().getDirection();
        v.setY(0);
        if (v.lengthSquared() < 1.0E-4) {
            return new Vector(0, 0, 0);
        }
        return v.normalize();
    }

    // ------------------------------------------------------------------ slide

    @EventHandler
    public void onSneak(PlayerToggleSneakEvent event) {
        Player player = event.getPlayer();
        if (!event.isSneaking() || !this.eligible(player)) {
            return;
        }
        PState s = this.state(player);
        long now = System.currentTimeMillis();
        s.lastSneakMs = now;
        int currentTick = Bukkit.getCurrentTick();
        long cooldownMs = this.plugin.getConfig().getInt("parkour.slide-cooldown-ticks", 30) * 50L;
        boolean sprinted = currentTick - s.lastSprintTick <= 6;
        if (!s.exhausted && sprinted && player.isOnGround() && s.slideTicks == 0 && now - s.lastSlideMs >= cooldownMs) {
            Vector dir = horizontalLook(player);
            if (dir.lengthSquared() == 0) {
                return;
            }
            s.slideTicks = 14;
            s.slideDir = dir;
            s.lastSlideMs = now;
            player.playSound(player.getLocation(), Sound.ITEM_ARMOR_EQUIP_LEATHER, 1.0f, 0.7f);
            this.plugin.getMessages().actionBar(player, "parkour.slide");
        }
    }

    // ------------------------------------------------------------------ roll

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFall(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player) || event.getCause() != EntityDamageEvent.DamageCause.FALL) {
            return;
        }
        if (!this.eligible(player)) {
            return;
        }
        PState s = this.state(player);
        boolean rolled = player.isSneaking() || System.currentTimeMillis() - s.lastSneakMs < 450;
        if (!rolled) {
            return;
        }
        double multiplier = this.plugin.getConfig().getDouble("parkour.roll-damage-multiplier", 0.2);
        double reduced = event.getDamage() * multiplier;
        if (reduced < 1.0) {
            event.setCancelled(true);
        } else {
            event.setDamage(reduced);
        }
        Vector dir = horizontalLook(player);
        Vector push = dir.multiply(0.55);
        push.setY(0.12);
        player.setVelocity(push);
        Location loc = player.getLocation();
        player.getWorld().spawnParticle(Particle.CLOUD, loc, 10, 0.4, 0.1, 0.4, 0.03);
        Block below = loc.clone().subtract(0, 0.2, 0).getBlock();
        if (!below.getType().isAir()) {
            player.getWorld().spawnParticle(Particle.BLOCK, loc, 14, 0.4, 0.1, 0.4, 0.1, below.getBlockData());
        }
        player.playSound(loc, Sound.BLOCK_GRAVEL_BREAK, 1.0f, 0.8f);
        this.plugin.getMessages().actionBar(player, "parkour.roll");
    }

    // ------------------------------------------------------------------ tick

    private boolean wallAhead(Player player, Vector dir) {
        if (dir.lengthSquared() == 0) {
            return false;
        }
        Location base = player.getLocation();
        Block mid = base.clone().add(dir.getX() * 0.75, 0.9, dir.getZ() * 0.75).getBlock();
        Block head = base.clone().add(dir.getX() * 0.75, 1.7, dir.getZ() * 0.75).getBlock();
        return !mid.isPassable() || !head.isPassable();
    }

    private void tick() {
        int currentTick = Bukkit.getCurrentTick();
        int max = this.maxStamina();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!this.eligible(player)) {
                PState gone = this.states.get(player.getUniqueId());
                if (gone != null) {
                    gone.slideTicks = 0;
                    gone.climbing = false;
                }
                continue;
            }
            PState s = this.state(player);
            var cfg = plugin.getConfig();
            s.stamina = s.stamina < 0 ? max : Math.min(max, s.stamina);
            Location pos = player.getLocation();
            boolean moving = s.previous != null && s.previous.getWorld() == pos.getWorld()
                && Math.hypot(pos.getX()-s.previous.getX(), pos.getZ()-s.previous.getZ()) > 0.025;
            s.previous = pos;
            if (s.exhausted && player.isSprinting()) player.setSprinting(false);
            boolean sprint = moving && player.isSprinting() && !s.exhausted;
            if (sprint) s.lastSprintTick = currentTick;
            boolean onGround = player.isOnGround();
            this.tickSlide(player, s, onGround);
            if (s.exhausted) s.climbing = false;
            else this.tickClimb(player, s, onGround, max);
            if (s.climbing || sprint) {
                double cost = s.climbing ? (double)max / Math.max(1, cfg.getInt("parkour.climb-max-ticks", 18))
                    : Math.max(0.01, cfg.getDouble("stamina.sprint-per-second", 10)) / 20;
                s.stamina -= cost;
                s.cooldown = Math.max(0, cfg.getInt("stamina.regen-delay-ticks", 40));
                if (s.stamina < 1e-7) {
                    s.stamina = 0;
                    s.exhausted = true;
                    s.climbing = false;
                    player.setSprinting(false);
                }
            } else if (s.cooldown > 0) {
                s.cooldown--;
            } else {
                s.stamina = Math.min(max, s.stamina + Math.max(0.01, cfg.getDouble("stamina.regen-per-second", 12))/20);
                if (s.stamina >= max * Math.clamp(cfg.getDouble("stamina.resume-percent",20),1,100)/100) s.exhausted = false;
            }
            s.airTicks = onGround ? 0 : s.airTicks + 1;
            s.wasOnGround = onGround;
        }
    }

    private void tickSlide(Player player, PState s, boolean onGround) {
        if (s.slideTicks <= 0) {
            return;
        }
        if (!player.isSneaking() && s.slideTicks < 12) {
            s.slideTicks = 0;
            return;
        }
        double speed = 0.2 + 0.45 * (s.slideTicks / 14.0);
        Vector v = s.slideDir.clone().multiply(speed);
        v.setY(onGround ? Math.min(0, player.getVelocity().getY()) : player.getVelocity().getY());
        player.setVelocity(v);
        Location feet = player.getLocation();
        Block below = feet.clone().subtract(0, 0.2, 0).getBlock();
        if (!below.getType().isAir()) {
            player.getWorld().spawnParticle(Particle.BLOCK, feet, 4, 0.2, 0.05, 0.2, 0.05, below.getBlockData());
        }
        player.getWorld().spawnParticle(Particle.CLOUD, feet, 1, 0.15, 0.02, 0.15, 0.01);
        if (s.slideTicks % 4 == 0) {
            player.playSound(feet, Sound.BLOCK_GRAVEL_STEP, 0.7f, 0.6f);
        }
        s.slideTicks--;
    }

    private void tickClimb(Player player, PState s, boolean onGround, int max) {
        if (onGround) {
            s.climbing = false;
            return;
        }
        Vector dir = horizontalLook(player);
        if (!s.climbing) {
            if (s.wasOnGround && s.stamina > 0 && !player.isSneaking() && this.wallAhead(player, dir)) {
                s.climbing = true;
            } else if (s.airTicks >= 1 && s.airTicks <= 6 && s.stamina > 0 && !player.isSneaking()
                && player.getVelocity().getY() > 0.1 && this.wallAhead(player, dir)) {
                s.climbing = true;
            } else {
                return;
            }
        }
        if (player.isSneaking() || s.stamina <= 0) {
            s.climbing = false;
            return;
        }
        if (!this.wallAhead(player, dir)) {
            Vector vault = dir.clone().multiply(0.38);
            vault.setY(0.32);
            player.setVelocity(vault);
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.7f, 1.4f);
            this.plugin.getMessages().actionBar(player, "parkour.vault");
            s.climbing = false;
            return;
        }
        player.setVelocity(new Vector(dir.getX() * 0.04, 0.38, dir.getZ() * 0.04));
        player.setFallDistance(0f);

        Location chest = player.getLocation().add(dir.getX() * 0.6, 1.0, dir.getZ() * 0.6);
        Block wall = chest.getBlock();
        if (!wall.getType().isAir()) {
            player.getWorld().spawnParticle(Particle.BLOCK, chest, 4, 0.2, 0.2, 0.2, 0.05, wall.getBlockData());
        }
        if (s.airTicks % 3 == 0) {
            player.playSound(player.getLocation(), Sound.BLOCK_LADDER_STEP, 0.8f, 1.0f);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSprint(org.bukkit.event.player.PlayerToggleSprintEvent event) {
        Player p = event.getPlayer();
        if (event.isSprinting() && eligible(p) && state(p).exhausted) event.setCancelled(true);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        this.states.remove(event.getPlayer().getUniqueId());
    }
}
