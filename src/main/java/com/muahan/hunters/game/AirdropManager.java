package com.muahan.hunters.game;

import com.muahan.hunters.HuntersPlugin;
import com.muahan.hunters.config.ConfigManager;
import com.muahan.hunters.config.MessagesManager;
import com.muahan.hunters.util.TextUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

/**
 * Airdrop sistemi: aktif tur sirasinda sinir icinde rastgele bir noktaya
 * paraşütlü sandik iner. Sandik Efsanevi airdrop havuzundan item sacar.
 */
public final class AirdropManager {
    /** Minimap ve komutlar icin aktif airdrop kaydi. */
    public static final class Drop {
        private final Location location;
        private final boolean landed;

        Drop(Location location, boolean landed) {
            this.location = location.clone();
            this.landed = landed;
        }

        /** Sandigin yer aldigi blok (iniş sirasinda hedef blok). */
        public Location location() {
            return this.location.clone();
        }

        public boolean landed() {
            return this.landed;
        }
    }

    private final HuntersPlugin plugin;
    private final Random random = new Random();
    private final List<Drop> drops = new ArrayList<>();
    private final List<BlockDisplay> falls = new ArrayList<>();
    private BukkitTask firstTask;
    private BukkitTask intervalTask;
    private int scheduledCount;
    private int landedCount;

    public AirdropManager(HuntersPlugin plugin) {
        this.plugin = plugin;
    }

    // ------------------------------------------------------------------ zamanlama

    /** Aktif tur baslarken (guvenli sure bitince) cagrilir. */
    public void startRound(World world) {
        this.clear();
        ConfigManager config = this.plugin.getConfigManager();
        if (world == null || !config.airdropEnabled() || config.airdropMaxDrops() <= 0) {
            return;
        }
        MessagesManager messages = this.plugin.getMessages();
        int first = config.airdropFirstDelaySeconds();
        int max = config.airdropMaxDrops();
        int interval = config.airdropIntervalSeconds();
        messages.broadcast("airdrop.incoming-first", TextUtil.tags("seconds", String.valueOf(first)));
        this.firstTask = Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            this.firstTask = null;
            if (!this.isActiveRound()) {
                return;
            }
            this.dropRandom(world);
            if (max > 1) {
                this.intervalTask = new BukkitRunnable() {
                    @Override
                    public void run() {
                        if (!AirdropManager.this.isActiveRound() || AirdropManager.this.scheduledCount >= max) {
                            this.cancel();
                            AirdropManager.this.intervalTask = null;
                            return;
                        }
                        AirdropManager.this.dropRandom(world);
                    }
                }.runTaskTimer(this.plugin, interval * 20L, interval * 20L);
            }
        }, first * 20L);
    }

    private boolean isActiveRound() {
        GameManager game = this.plugin.getGameManager();
        return game != null && (game.state() == GameState.ACTIVE || game.state() == GameState.GRACE);
    }

    /** Tur bitince / iptal edilince cagrilir. */
    public void clear() {
        if (this.firstTask != null) {
            this.firstTask.cancel();
            this.firstTask = null;
        }
        if (this.intervalTask != null) {
            this.intervalTask.cancel();
            this.intervalTask = null;
        }
        for (BlockDisplay display : this.falls) {
            if (display != null && display.isValid()) {
                display.remove();
            }
        }
        // Inen sandiklarin sandik bloklari LootManager tarafindan temizlenir; sadece kayitlari sil.
        this.falls.clear();
        this.drops.clear();
        this.scheduledCount = 0;
        this.landedCount = 0;
    }

    // ------------------------------------------------------------------ birakma

    /** Sinir icinde rastgele uygun bir noktaya airdrop birakir. */
    public void dropRandom(World world) {
        Location borderCenter = plugin.getGameManager().borderManager().center(world);
        double cx = borderCenter.getX();
        double cz = borderCenter.getZ();
        double size = plugin.getGameManager().borderManager().size();
        double radius = Math.max(0.0, size / 2.0 - 1.0);
        for (int attempt = 0; attempt < 12; attempt++) {
            double angle = this.random.nextDouble() * Math.PI * 2.0;
            double dist = radius * Math.sqrt(this.random.nextDouble());
            int x = (int) Math.floor(cx + Math.cos(angle) * dist);
            int z = (int) Math.floor(cz + Math.sin(angle) * dist);
            Block ground = this.findGround(world, x, z);
            if (ground == null) {
                continue;
            }
            this.dropAt(ground.getLocation(), true);
            return;
        }
        // Guvenli nokta bulunamadiysa merkeze yakin bir yere birak
        Block ground = this.findGround(world, (int) Math.floor(cx), (int) Math.floor(cz));
        if (ground != null) {
            this.dropAt(ground.getLocation(), true);
        }
    }

    /** Belirtilen zemin blogunun uzerine airdrop indirir. */
    public Drop dropAt(Location target, boolean announce) {
        World world = target.getWorld();
        if (world == null) {
            return null;
        }
        Block ground = this.resolveGround(target);
        Location landing = ground.getLocation();
        ConfigManager config = this.plugin.getConfigManager();
        double fallHeight = config.airdropFallHeight();
        double fallSpeed = config.airdropFallSpeed();
        Location start = landing.clone().add(0.5, fallHeight, 0.5);

        BlockDisplay crate = world.spawn(start, BlockDisplay.class, d -> {
            d.setBlock(Material.BARREL.createBlockData());
            d.setGlowing(true);
            d.setGlowColorOverride(Color.fromRGB(0xFFAA00));
            d.setViewRange(8.0f);
            d.setPersistent(false);
            d.setInvulnerable(true);
            d.setGravity(false);
            Transformation scale = new Transformation(new Vector3f(-0.35f, 0f, -0.35f), new AxisAngle4f(),
                new Vector3f(0.7f, 0.7f, 0.7f), new AxisAngle4f());
            d.setTransformation(scale);
        });
        BlockDisplay chute = world.spawn(start.clone().add(0, 1.4, 0), BlockDisplay.class, d -> {
            d.setBlock(Material.WHITE_WOOL.createBlockData());
            d.setGlowing(true);
            d.setGlowColorOverride(Color.fromRGB(0xFFDD55));
            d.setViewRange(8.0f);
            d.setPersistent(false);
            d.setInvulnerable(true);
            d.setGravity(false);
            d.setTransformation(new Transformation(new Vector3f(-0.8f, 0f, -0.8f), new AxisAngle4f(),
                new Vector3f(1.6f, 0.12f, 1.6f), new AxisAngle4f()));
        });
        this.falls.add(crate);
        this.falls.add(chute);
        this.scheduledCount++;
        Drop drop = new Drop(landing, false);
        this.drops.add(drop);

        if (announce) {
            MessagesManager messages = this.plugin.getMessages();
            int x = landing.getBlockX();
            int z = landing.getBlockZ();
            messages.broadcast("airdrop.incoming", TextUtil.tags("x", String.valueOf(x), "z", String.valueOf(z)));
            this.plugin.getHudManager().announceBanner(
                messages.plain("airdrop.hud-title"),
                messages.plain("airdrop.hud-sub", TextUtil.tags("x", String.valueOf(x), "z", String.valueOf(z))), 6);
            for (Player player : Bukkit.getOnlinePlayers()) {
                player.playSound(player.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.9f, 1.25f);
                player.playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_FLAP, 0.55f, 0.7f);
            }
        }

        new BukkitRunnable() {
            double y = start.getY();

            @Override
            public void run() {
                if (!crate.isValid() || !chute.isValid()) {
                    this.cancel();
                    return;
                }
                double groundY = landing.getY() + 1.0;
                this.y -= fallSpeed;
                if (this.y <= groundY) {
                    crate.remove();
                    chute.remove();
                    AirdropManager.this.falls.remove(crate);
                    AirdropManager.this.falls.remove(chute);
                    AirdropManager.this.land(drop, landing);
                    this.cancel();
                    return;
                }
                crate.teleport(new Location(world, landing.getX() + 0.5, this.y, landing.getZ() + 0.5, 0f, 0f));
                chute.teleport(new Location(world, landing.getX() + 0.5, this.y + 1.4, landing.getZ() + 0.5, 0f, 0f));
                Location fx = new Location(world, landing.getX() + 0.5, this.y + 0.9, landing.getZ() + 0.5);
                if (AirdropManager.this.random.nextInt(2) == 0) {
                    world.spawnParticle(Particle.CLOUD, fx, 2, 0.25, 0.05, 0.25, 0.01);
                }
                if (AirdropManager.this.random.nextInt(14) == 0) {
                    world.playSound(fx, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.AMBIENT, 0.5f, 1.8f);
                }
            }
        }.runTaskTimer(this.plugin, 1L, 1L);
        return drop;
    }

    private void land(Drop drop, Location landing) {
        World world = landing.getWorld();
        if (world == null) {
            return;
        }
        // Inis noktasindaki zemini yeniden kontrol et (arada degismis olabilir)
        Block ground = this.resolveGround(landing);
        Block block = ground.getRelative(BlockFace.UP);
        if (!block.getType().isAir() && !block.isPassable()) {
            block = landing.getBlock();
        }
        this.plugin.getLootManager().placeAirdropChest(block);
        this.landedCount++;
        this.drops.remove(drop);
        this.drops.add(new Drop(block.getLocation(), true));
        Location fx = block.getLocation().add(0.5, 0.6, 0.5);
        world.spawnParticle(Particle.TOTEM_OF_UNDYING, fx, 40, 0.5, 0.6, 0.5, 0.35);
        world.spawnParticle(Particle.END_ROD, fx, 24, 0.4, 0.8, 0.4, 0.05);
        world.playSound(fx, Sound.ENTITY_GENERIC_EXPLODE, SoundCategory.BLOCKS, 0.9f, 1.3f);
        world.playSound(fx, Sound.ENTITY_PLAYER_LEVELUP, SoundCategory.BLOCKS, 0.9f, 1.1f);
        MessagesManager messages = this.plugin.getMessages();
        messages.broadcast("airdrop.landed", TextUtil.tags(
            "x", String.valueOf(block.getX()), "y", String.valueOf(block.getY()), "z", String.valueOf(block.getZ())));
        this.plugin.getHudManager().announceBanner(
            messages.plain("airdrop.landed-hud-title"),
            messages.plain("airdrop.hud-sub", TextUtil.tags("x", String.valueOf(block.getX()), "z", String.valueOf(block.getZ()))), 4);
    }

    /** Sandik acildiginda minimap kaydini kaldirir. */
    public void onChestOpened(Location location) {
        if (location == null) {
            return;
        }
        this.drops.removeIf(drop -> drop.location().getWorld() == location.getWorld()
            && drop.location().getBlockX() == location.getBlockX()
            && drop.location().getBlockY() == location.getBlockY()
            && drop.location().getBlockZ() == location.getBlockZ());
    }

    public List<Drop> drops() {
        List<Drop> copy = new ArrayList<>(this.drops.size());
        for (Drop drop : this.drops) {
            copy.add(new Drop(drop.location, drop.landed));
        }
        return copy;
    }

    public int landedCount() {
        return this.landedCount;
    }

    public boolean hasActiveDrop() {
        return !this.drops.isEmpty();
    }

    // ------------------------------------------------------------------ zemin bulma

    /** Verilen x,z sutununda ustte 2 blok bosluk olan ilk saglam zemini bulur (yukaridan asagi). */
    private Block findGround(World world, int x, int z) {
        if (!world.isChunkLoaded(x >> 4, z >> 4)) {
            world.getChunkAt(x >> 4, z >> 4);
        }
        int top = Math.min(world.getMaxHeight() - 3, world.getHighestBlockYAt(x, z) + 1);
        for (int y = top; y > world.getMinHeight() + 1; y--) {
            Block block = world.getBlockAt(x, y, z);
            if (block.isLiquid()) {
                return null;
            }
            Block above = block.getRelative(BlockFace.UP);
            Block above2 = above.getRelative(BlockFace.UP);
            if (block.getType().isSolid() && above.isPassable() && above2.isPassable()) {
                return block;
            }
        }
        return null;
    }

    /** Hedef konumun altindaki zemini bulur; zemin zaten uygunsa kendisini dondurur. */
    private Block resolveGround(Location target) {
        Block block = target.getBlock();
        if (block.getType().isSolid() && block.getRelative(BlockFace.UP).isPassable()) {
            return block;
        }
        Block found = this.findGround(target.getWorld(), block.getX(), block.getZ());
        return found == null ? block : found;
    }
}
