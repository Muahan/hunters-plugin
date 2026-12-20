package com.muahan.hunters.loot;

import com.muahan.hunters.HuntersPlugin;
import com.muahan.hunters.config.ConfigManager;
import com.muahan.hunters.items.CustomItem;
import com.muahan.hunters.items.GunItem;
import java.io.File;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.Lidded;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

/**
 * Loot sandiklari: 3 tur (Normal / Nadir / Efsanevi), parlar, ses yayar.
 * Sag tikla envanter acilmaz; sandik acilir ve itemler yere sacilir.
 */
public final class LootManager implements Listener {
    private static final double CHEST_SPACING = 15.0;

    private record Pos(UUID world, int x, int y, int z) {
    }

    private static final class ChestInfo {
        Pos pos;
        java.util.Set<UUID> viewers = new java.util.HashSet<>();
        LootTier tier;
        Location location;
        boolean opened;
        boolean airdrop;
        BlockDisplay glow;
        int index;
    }

    private record LootEntry(String itemId, int min, int max, int weight) {
    }

    private final HuntersPlugin plugin;
    private final Random random = new Random();
    private final Map<LootTier, List<LootEntry>> pools = new EnumMap<>(LootTier.class);
    private final Map<LootTier, int[]> itemCounts = new EnumMap<>(LootTier.class);
    private final Map<LootTier, int[]> gunLevelWeights = new EnumMap<>(LootTier.class);
    private final List<LootEntry> airdropBonus = new ArrayList<>();
    private final Map<Pos, ChestInfo> chests = new HashMap<>();
    private BukkitTask effectsTask;
    private BukkitTask visibilityTask;
    private int counter;

    public LootManager(HuntersPlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        this.pools.clear();
        File file = new File(this.plugin.getDataFolder(), "loot.yml");
        if (!file.exists()) {
            this.plugin.saveResource("loot.yml", false);
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        for (LootTier tier : LootTier.values()) {
            String key = tier.name().toLowerCase(Locale.ROOT);
            List<LootEntry> list = new ArrayList<>();
            for (String line : config.getStringList("tiers." + key)) {
                LootEntry entry = this.parse(line);
                if (entry != null) {
                    list.add(entry);
                }
            }
            this.pools.put(tier, list);
            int min = Math.max(1, config.getInt("items-per-chest." + key + ".min", 3));
            int max = Math.max(min, config.getInt("items-per-chest." + key + ".max", 4));
            this.itemCounts.put(tier, new int[]{min, max});
            List<Integer> weights = config.getIntegerList("gun-levels." + key);
            int[] arr = new int[]{100, 0, 0, 0, 0};
            if (weights.size() == 5) {
                for (int i = 0; i < 5; i++) {
                    arr[i] = Math.max(0, weights.get(i));
                }
            }
            this.gunLevelWeights.put(tier, arr);
        }
        this.airdropBonus.clear();
        for (String line : config.getStringList("airdrop-bonus")) {
            LootEntry entry = this.parse(line);
            if (entry != null) {
                this.airdropBonus.add(entry);
            }
        }
    }

    private LootEntry parse(String line) {
        if (line == null || line.isBlank()) {
            return null;
        }
        String[] parts = line.trim().split("\\s+");
        String itemId = parts[0];
        int min = 1;
        int max = 1;
        if (parts.length > 1) {
            try {
                if (parts[1].contains("-")) {
                    String[] range = parts[1].split("-", 2);
                    min = Integer.parseInt(range[0]);
                    max = Integer.parseInt(range[1]);
                } else {
                    min = max = Integer.parseInt(parts[1]);
                }
            } catch (NumberFormatException ex) {
                min = max = 1;
            }
        }
        int weight = 10;
        if (parts.length > 2) {
            try {
                weight = Math.max(1, Integer.parseInt(parts[2]));
            } catch (NumberFormatException ex) {
                weight = 10;
            }
        }
        if (min > max) {
            int tmp = min;
            min = max;
            max = tmp;
        }
        if (!itemId.contains(":") && Material.matchMaterial(itemId) == null) {
            this.plugin.getLogger().warning("loot.yml: bilinmeyen material: " + itemId);
            return null;
        }
        if (itemId.contains(":") && this.plugin.getItemRegistry().byId(itemId) == null) {
            this.plugin.getLogger().warning("loot.yml: bilinmeyen ozel item: " + itemId);
            return null;
        }
        return new LootEntry(itemId, min, max, weight);
    }

    private Pos pos(Block block) {
        return new Pos(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ());
    }

    public boolean isLootChest(Block block) {
        return block != null && this.chests.containsKey(this.pos(block));
    }

    // ------------------------------------------------------------------ spawn

    public void populateRound(World world) {
        this.clearRound();
        ConfigManager config = this.plugin.getConfigManager();
        List<Location> spots = this.plugin.getScatterManager().scatterLocations(world, config.chestsPerRound(), CHEST_SPACING);
        for (Location spot : spots) {
            Block block = spot.getBlock();
            Block below = block.getRelative(BlockFace.DOWN);
            if (block.isLiquid() || !block.getType().isAir() || below.isLiquid() || below.getType().isAir()) {
                continue;
            }
            LootTier tier = LootTier.weighted(this.random, config.commonWeight(), config.rareWeight(), config.epicWeight());
            this.placeChest(block, tier);
        }
        this.startEffects();
    }

    /** Airdrop sandigi: Efsanevi sandik gorunumu + acilinca bonus havuzu. */
    public void placeAirdropChest(Block block) {
        this.placeChest(block, LootTier.EPIC, true);
    }

    public void placeChest(Block block, LootTier tier) {
        this.placeChest(block, tier, false);
    }

    public void placeChest(Block block, LootTier tier, boolean airdrop) {
        block.setType(tier.chestMaterial(), false);
        BlockData data = block.getBlockData();
        if (data instanceof Directional directional) {
            // BlockDisplay sandik modeli her zaman KUZEY yonlu cizilir; ust uste binen kapagi onlemek icin ayni yon.
            directional.setFacing(BlockFace.NORTH);
            block.setBlockData(directional, false);
        }
        ChestInfo info = new ChestInfo();
        info.pos = this.pos(block);
        info.tier = tier;
        info.airdrop = airdrop;
        info.location = block.getLocation();
        info.index = this.chests.size();
        final BlockData finalData = block.getBlockData();
        info.glow = block.getWorld().spawn(block.getLocation(), BlockDisplay.class, d -> {
            d.setBlock(finalData);
            d.setGlowing(true);
            d.setVisibleByDefault(false);
            d.setGlowColorOverride(tier.color());
            d.setViewRange(2.0f);
            d.setPersistent(false);
            d.setInvulnerable(true);
            d.setTransformation(new Transformation(new Vector3f(-0.002f, -0.002f, -0.002f), new AxisAngle4f(),
                new Vector3f(1.004f, 1.004f, 1.004f), new AxisAngle4f()));
        });
        this.chests.put(info.pos, info);
        if (this.effectsTask == null) {
            this.startEffects();
        }
    }

    private void startEffects() {
        if (this.effectsTask != null) {
            this.effectsTask.cancel();
        }
        this.counter = 0;
        this.effectsTask = new BukkitRunnable() {
            @Override
            public void run() {
                LootManager.this.effectsTick();
            }
        }.runTaskTimer(this.plugin, 10L, 10L);
        if (this.visibilityTask != null) {
            this.visibilityTask.cancel();
        }
        this.visibilityTask = new BukkitRunnable() {
            @Override
            public void run() {
                LootManager.this.visibilityTick();
            }
        }.runTaskTimer(this.plugin, 5L, 5L);
    }

    private void effectsTick() {
        this.counter++;
        for (ChestInfo info : this.chests.values()) {
            if (info.opened) {
                continue;
            }
            Location base = info.location.clone().add(0.5, 0, 0.5);
            World world = base.getWorld();
            boolean strong = info.tier != LootTier.COMMON;
            int height = info.tier == LootTier.EPIC ? 9 : 5;
            for (int i = 0; i < height; i++) {
                Location p = base.clone().add(0, 1.0 + i * 0.7, 0);
                world.spawnParticle(Particle.DUST, p, 1, 0.06, 0.04, 0.06, 0, info.tier.dust(1.1f), strong);
            }
            if (info.tier == LootTier.EPIC) {
                world.spawnParticle(Particle.END_ROD, base.clone().add(0, 1.3, 0), 1, 0.3, 0.4, 0.3, 0.01);
            } else if (info.tier == LootTier.RARE) {
                world.spawnParticle(Particle.ELECTRIC_SPARK, base.clone().add(0, 1.2, 0), 1, 0.3, 0.3, 0.3, 0.02);
            }
            if ((this.counter + info.index) % 8 == 0) {
                world.playSound(base, info.tier.ambientSound(), SoundCategory.BLOCKS, info.tier.ambientVolume(), info.tier.ambientPitch());
            }
        }
    }

    /** Parlama yalnizca menzildeki ve (ayara gore) gorus hatti acik oyunculara gosterilir. */
    private void visibilityTick() {
        boolean through = this.plugin.getConfig().getBoolean("loot.glow-through-walls", false);
        double range = this.plugin.getConfig().getDouble("loot.glow-range", 40.0);
        double rangeSq = range * range;
        for (Player player : Bukkit.getOnlinePlayers()) {
            Location eye = player.getEyeLocation();
            for (ChestInfo info : this.chests.values()) {
                if (info.opened || info.glow == null) {
                    continue;
                }
                boolean visible = false;
                if (info.location.getWorld() == eye.getWorld()) {
                    Location center = info.location.clone().add(0.5, 0.5, 0.5);
                    double distSq = center.distanceSquared(eye);
                    if (distSq <= rangeSq) {
                        visible = through || this.hasLineOfSight(eye, center, info);
                    }
                }
                boolean has = info.viewers.contains(player.getUniqueId());
                if (visible && !has) {
                    player.showEntity(this.plugin, info.glow);
                    info.viewers.add(player.getUniqueId());
                } else if (!visible && has) {
                    player.hideEntity(this.plugin, info.glow);
                    info.viewers.remove(player.getUniqueId());
                }
            }
        }
    }

    private boolean hasLineOfSight(Location eye, Location center, ChestInfo info) {
        Vector to = center.toVector().subtract(eye.toVector());
        double dist = to.length();
        if (dist < 1.0E-3) {
            return true;
        }
        var result = eye.getWorld().rayTraceBlocks(eye, to.normalize(), dist, org.bukkit.FluidCollisionMode.NEVER, true);
        return result == null || (result.getHitBlock() != null && result.getHitBlock().equals(info.location.getBlock()));
    }

    // ------------------------------------------------------------------ opening

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Block block = event.getClickedBlock();
        if (block == null) {
            return;
        }
        ChestInfo info = this.chests.get(this.pos(block));
        if (info == null) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (info.opened) {
            return;
        }
        if (!this.plugin.getGameManager().isAliveParticipant(player) && !player.hasPermission("hunters.admin")) {
            return;
        }
        this.open(info, player);
    }

    private void open(ChestInfo info, Player player) {
        info.opened = true;
        if (info.glow != null) {
            info.glow.remove();
            info.glow = null;
        }
        Block block = info.location.getBlock();
        BlockState state = block.getState();
        if (state instanceof Lidded lidded) {
            lidded.open();
        }
        World world = block.getWorld();
        Location origin = info.location.clone().add(0.5, 1.05, 0.5);
        Sound open = info.tier == LootTier.EPIC ? Sound.BLOCK_ENDER_CHEST_OPEN : Sound.BLOCK_CHEST_OPEN;
        world.playSound(origin, open, 1.0f, 1.0f);
        world.spawnParticle(Particle.DUST, origin, 30, 0.35, 0.3, 0.35, 0, info.tier.dust(1.6f));
        if (info.tier == LootTier.EPIC) {
            world.spawnParticle(Particle.TOTEM_OF_UNDYING, origin, 30, 0.4, 0.5, 0.4, 0.3);
            world.playSound(origin, Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.2f);
        } else if (info.tier == LootTier.RARE) {
            world.spawnParticle(Particle.FIREWORK, origin, 15, 0.3, 0.4, 0.3, 0.08);
        }
        List<ItemStack> items = info.airdrop ? this.rollAirdrop() : this.roll(info.tier);
        if (info.airdrop && this.plugin.getAirdropManager() != null) {
            this.plugin.getAirdropManager().onChestOpened(info.location);
        }
        for (int i = 0; i < items.size(); i++) {
            final ItemStack stack = items.get(i);
            Bukkit.getScheduler().runTaskLater(this.plugin, () -> this.dropItem(world, origin, stack), 3L + i * 3L);
        }
    }

    private void dropItem(World world, Location origin, ItemStack stack) {
        Item drop = world.dropItem(origin, stack);
        drop.setVelocity(new Vector((this.random.nextDouble() - 0.5) * 0.3, 0.28 + this.random.nextDouble() * 0.12,
            (this.random.nextDouble() - 0.5) * 0.3));
        drop.setPickupDelay(12);
        drop.setGlowing(true);
        Component name = stack.hasItemMeta() && stack.getItemMeta().hasDisplayName()
            ? stack.getItemMeta().displayName()
            : Component.text(stack.getType().name().toLowerCase(Locale.ROOT).replace('_', ' '), NamedTextColor.WHITE);
        if (stack.getAmount() > 1) {
            name = name.append(Component.text(" x" + stack.getAmount(), NamedTextColor.GRAY));
        }
        drop.customName(name);
        drop.setCustomNameVisible(true);
        world.playSound(origin, Sound.ENTITY_ITEM_PICKUP, 0.5f, 1.4f);
    }

    // ------------------------------------------------------------------ rolling

    private List<ItemStack> roll(LootTier tier) {
        List<LootEntry> pool = this.pools.get(tier);
        List<ItemStack> result = new ArrayList<>();
        if (pool == null || pool.isEmpty()) {
            return result;
        }
        int[] counts = this.itemCounts.getOrDefault(tier, new int[]{3, 4});
        int itemCount = counts[0] + this.random.nextInt(counts[1] - counts[0] + 1);
        List<LootEntry> remaining = new ArrayList<>(pool);
        for (int i = 0; i < itemCount && !remaining.isEmpty(); i++) {
            LootEntry entry = this.pickWeighted(remaining);
            remaining.remove(entry);
            ItemStack item = this.create(entry, tier);
            if (item != null) {
                result.add(item);
            }
        }
        return result;
    }

    /** Airdrop sandigi: Efsanevi havuz + loot.yml 'airdrop-bonus' garantili ekstralar. */
    private List<ItemStack> rollAirdrop() {
        List<ItemStack> result = new ArrayList<>(this.roll(LootTier.EPIC));
        for (LootEntry entry : this.airdropBonus) {
            ItemStack item = this.create(entry, LootTier.EPIC);
            if (item != null) {
                result.add(item);
            }
        }
        return result;
    }

    private LootEntry pickWeighted(List<LootEntry> entries) {
        int total = entries.stream().mapToInt(LootEntry::weight).sum();
        int roll = this.random.nextInt(Math.max(1, total));
        int cumulative = 0;
        for (LootEntry entry : entries) {
            cumulative += entry.weight();
            if (roll < cumulative) {
                return entry;
            }
        }
        return entries.get(entries.size() - 1);
    }

    private ItemStack create(LootEntry entry, LootTier tier) {
        int amount = entry.min() == entry.max() ? entry.min() : entry.min() + this.random.nextInt(entry.max() - entry.min() + 1);
        if (entry.itemId().contains(":")) {
            CustomItem custom = this.plugin.getItemRegistry().byId(entry.itemId());
            if (custom instanceof GunItem gun) {
                return gun.createLevel(this.rollGunLevel(tier));
            }
            return custom == null ? null : custom.create(amount);
        }
        Material material = Material.matchMaterial(entry.itemId());
        return material == null ? null : new ItemStack(material, amount);
    }

    private int rollGunLevel(LootTier tier) {
        int[] weights = this.gunLevelWeights.getOrDefault(tier, new int[]{100, 0, 0, 0, 0});
        int total = 0;
        for (int w : weights) {
            total += w;
        }
        if (total <= 0) {
            return 1;
        }
        int roll = this.random.nextInt(total);
        int cumulative = 0;
        for (int i = 0; i < weights.length; i++) {
            cumulative += weights[i];
            if (roll < cumulative) {
                return i + 1;
            }
        }
        return 1;
    }

    // ------------------------------------------------------------------ cleanup / protection

    public void clearRound() {
        if (this.effectsTask != null) {
            this.effectsTask.cancel();
            this.effectsTask = null;
        }
        if (this.visibilityTask != null) {
            this.visibilityTask.cancel();
            this.visibilityTask = null;
        }
        for (ChestInfo info : this.chests.values()) {
            if (info.glow != null) {
                info.glow.remove();
            }
            Block block = info.location.getBlock();
            Material type = block.getType();
            if (type == Material.CHEST || type == Material.TRAPPED_CHEST || type == Material.ENDER_CHEST) {
                block.setType(Material.AIR, false);
            }
        }
        this.chests.clear();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (this.chests.containsKey(this.pos(event.getBlock()))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(b -> this.chests.containsKey(this.pos(b)));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(b -> this.chests.containsKey(this.pos(b)));
    }
}
