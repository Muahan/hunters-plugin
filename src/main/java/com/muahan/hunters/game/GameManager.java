/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.kyori.adventure.text.Component
 *  net.kyori.adventure.text.minimessage.tag.resolver.TagResolver
 *  net.kyori.adventure.title.Title
 *  org.bukkit.Bukkit
 *  org.bukkit.Color
 *  org.bukkit.FireworkEffect
 *  org.bukkit.FireworkEffect$Type
 *  org.bukkit.GameMode
 *  org.bukkit.Location
 *  org.bukkit.Sound
 *  org.bukkit.World
 *  org.bukkit.command.CommandSender
 *  org.bukkit.entity.Firework
 *  org.bukkit.entity.Player
 *  org.bukkit.inventory.meta.FireworkMeta
 *  org.bukkit.plugin.Plugin
 *  org.bukkit.scheduler.BukkitTask
 */
package com.muahan.hunters.game;

import com.muahan.hunters.HuntersPlugin;
import com.muahan.hunters.config.ConfigManager;
import com.muahan.hunters.config.MessagesManager;
import com.muahan.hunters.game.BorderManager;
import com.muahan.hunters.game.GameState;
import com.muahan.hunters.game.ScatterManager;
import com.muahan.hunters.util.PlayerUtil;
import com.muahan.hunters.util.TextUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

public final class GameManager {
    private static final Set<Integer> COUNTDOWN_BROADCAST_SECONDS = Set.of(Integer.valueOf(10), Integer.valueOf(5), Integer.valueOf(4), Integer.valueOf(3), Integer.valueOf(2), Integer.valueOf(1));
    private static final int ENDING_DELAY_TICKS = 100;
    private final HuntersPlugin plugin;
    private final ScatterManager scatterManager;
    private final BorderManager borderManager;
    private GameState state = GameState.LOBBY;
    private int round;
    private final Set<UUID> participants = new HashSet<UUID>();
    private final Set<UUID> alive = new HashSet<UUID>();
    private final Map<UUID, Integer> kills = new HashMap<UUID, Integer>();
    private BukkitTask countdownTask;
    private BukkitTask graceTask;
    private BukkitTask intermissionTask;
    private int countdownRemaining;
    private int graceRemaining;
    private int intermissionRemaining;

    public GameManager(HuntersPlugin plugin, ScatterManager scatterManager) {
        this.plugin = plugin;
        this.scatterManager = scatterManager;
        this.borderManager = new BorderManager(plugin);
    }

    private int graceTotal() {
        return this.plugin.getConfigManager().gracePeriodSeconds();
    }

    public GameState state() {
        return this.state;
    }

    public int round() {
        return this.round;
    }

    public boolean isBusy() {
        return this.state != GameState.LOBBY && this.state != GameState.INTERMISSION;
    }

    public boolean isRunning() {
        return this.state == GameState.SCATTERING || this.state == GameState.GRACE || this.state == GameState.ACTIVE || this.state == GameState.ENDING;
    }

    public boolean isParticipant(Player player) {
        return player != null && this.participants.contains(player.getUniqueId());
    }

    public boolean isAliveParticipant(Player player) {
        return player != null && this.alive.contains(player.getUniqueId());
    }

    public int aliveCount() {
        return this.alive.size();
    }

    public int participantCount() {
        return this.participants.size();
    }

    public int killsOf(Player player) {
        return player == null ? 0 : this.kills.getOrDefault(player.getUniqueId(), 0);
    }

    public List<Player> alivePlayers() {
        ArrayList<Player> result = new ArrayList<Player>();
        for (UUID uuid : this.alive) {
            Player player = Bukkit.getPlayer((UUID)uuid);
            if (player == null) continue;
            result.add(player);
        }
        return result;
    }

    public BorderManager borderManager() {
        return this.borderManager;
    }

    public int countdownRemaining() {
        return Math.max(0, this.countdownRemaining);
    }

    public int graceRemaining() {
        return Math.max(0, this.graceRemaining);
    }

    public int intermissionRemaining() {
        return Math.max(0, this.intermissionRemaining);
    }

    public void startRound(CommandSender initiator) {
        if (this.isBusy()) {
            this.plugin.getMessages().send(initiator, "game.already-running", new TagResolver[0]);
            return;
        }
        if (this.plugin.getRoundCleaner().isBusy()) {
            this.plugin.getMessages().send(initiator, "game.map-cleaning", new TagResolver[0]);
            return;
        }
        ConfigManager config = this.plugin.getConfigManager();
        List<Player> eligible = this.eligiblePlayers();
        if (eligible.size() < config.minPlayers()) {
            this.plugin.getMessages().send(initiator, "game.not-enough-players", TextUtil.tags("count", String.valueOf(eligible.size()), "needed", String.valueOf(config.minPlayers())));
            return;
        }
        ++this.round;
        this.state = GameState.STARTING;
        this.participants.clear();
        eligible.stream().limit(config.maxPlayers()).forEach(p -> this.participants.add(p.getUniqueId()));
        this.countdownRemaining = config.countdownSeconds();
        this.plugin.getMessages().broadcast("game.countdown", TextUtil.tags("round", String.valueOf(this.round), "seconds", String.valueOf(this.countdownRemaining)));
        this.countdownTask = Bukkit.getScheduler().runTaskTimer((Plugin)this.plugin, this::tickCountdown, 20L, 20L);
    }

    public void tryAutoStart() {
        if (this.state != GameState.LOBBY && this.state != GameState.INTERMISSION) {
            return;
        }
        if (this.plugin.getRoundCleaner().isBusy()) {
            Bukkit.getScheduler().runTaskLater((Plugin)this.plugin, this::tryAutoStart, 20L);
            return;
        }
        if (this.eligiblePlayers().size() >= this.plugin.getConfigManager().minPlayers()) {
            this.startRound((CommandSender)Bukkit.getConsoleSender());
        }
    }

    private List<Player> eligiblePlayers() {
        ArrayList<Player> result = new ArrayList<Player>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getGameMode() != GameMode.SURVIVAL && player.getGameMode() != GameMode.ADVENTURE) continue;
            result.add(player);
        }
        return result;
    }

    private void tickCountdown() {
        --this.countdownRemaining;
        MessagesManager messages = this.plugin.getMessages();
        if (this.countdownRemaining <= 0) {
            GameManager.cancelTask(this.countdownTask);
            this.countdownTask = null;
            this.beginScatter();
            return;
        }
        if (COUNTDOWN_BROADCAST_SECONDS.contains(this.countdownRemaining) && this.countdownRemaining <= this.plugin.getConfigManager().countdownSeconds()) {
            messages.broadcast("game.countdown", TextUtil.tags("round", String.valueOf(this.round), "seconds", String.valueOf(this.countdownRemaining)));
        }
        if (this.countdownRemaining <= 5) {
            Component title = messages.raw("game.countdown-title", TextUtil.tags("seconds", String.valueOf(this.countdownRemaining)));
            Component sub = messages.raw("game.countdown-title-sub");
            for (UUID uuid : this.participants) {
                Player player = Bukkit.getPlayer((UUID)uuid);
                if (player == null) continue;
                this.plugin.getHudManager().showTitle(player, title, sub, 1);
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1.0f, 1.2f);
            }
        }
    }

    private void beginScatter() {
        this.state = GameState.SCATTERING;
        World world = this.plugin.getConfigManager().gameWorld();
        if (world == null) {
            this.plugin.getLogger().severe("Oyun dunyasi bulunamadi, tur iptal ediliyor!");
            this.stopRound(null);
            return;
        }
        ArrayList<Player> starters = new ArrayList<Player>();
        for (UUID uuid : this.participants) {
            Player player = Bukkit.getPlayer((UUID)uuid);
            if (player == null || !player.isOnline()) continue;
            starters.add(player);
        }
        this.alive.clear();
        this.kills.clear();
        this.plugin.getRoundCleaner().begin();
        this.plugin.resetGrapple();
        this.plugin.getMovementManager().reset();
        this.plugin.getWeaponManager().clear();
        this.plugin.getKillFeedManager().reset();
        this.plugin.getAirdropManager().clear();
        for (Player player : starters) {
            PlayerUtil.reset(player);
            this.alive.add(player.getUniqueId());
        }
        this.plugin.getKitManager().applyToAll(starters);
        this.plugin.getLootManager().populateRound(world);
        this.borderManager.setup(world);
        MessagesManager messages = this.plugin.getMessages();
        messages.broadcast("game.flight-start", new TagResolver[0]);
        Component startTitle = messages.raw("game.start-title");
        Component startSub = messages.raw("game.start-title-sub");
        for (Player player2 : starters) {
            this.plugin.getHudManager().showTitle(player2, startTitle, startSub, 4);
        }
        this.plugin.getFlightManager().start(world, starters, this::beginGrace);
    }

    private void beginGrace() {
        if (this.state != GameState.SCATTERING) {
            return;
        }
        this.graceRemaining = this.graceTotal();
        this.state = GameState.GRACE;
        MessagesManager messages = this.plugin.getMessages();
        messages.broadcast("game.grace-start", TextUtil.tags("seconds", String.valueOf(this.graceRemaining)));
        this.graceTask = Bukkit.getScheduler().runTaskTimer((Plugin)this.plugin, this::tickGrace, 20L, 20L);
        this.checkVictory();
    }

    private void tickGrace() {
        --this.graceRemaining;
        if (this.graceRemaining <= 0) {
            GameManager.cancelTask(this.graceTask);
            this.graceTask = null;
            this.state = GameState.ACTIVE;
            this.plugin.getMessages().broadcast("game.grace-end", new TagResolver[0]);
            this.borderManager.start(this.plugin.getConfigManager().gameWorld());
            this.plugin.getRevealManager().start();
            this.plugin.getAirdropManager().startRound(this.plugin.getConfigManager().gameWorld());
        }
    }

    public void handleDeath(Player victim, Player killer) {
        if (!this.alive.remove(victim.getUniqueId())) {
            return;
        }
        com.muahan.hunters.util.Fx.deathBurst(victim);
        MessagesManager messages = this.plugin.getMessages();
        int aliveCount = this.alive.size();
        if (killer != null && !killer.equals((Object)victim)) {
            this.kills.merge(killer.getUniqueId(), 1, Integer::sum);
            this.plugin.getStatsManager().recordKill(killer.getUniqueId());
            boolean headshot = this.plugin.getWeaponManager().consumeHeadshot(victim);
            this.plugin.getKillFeedManager().recordKill(killer, victim, headshot, this.killsOf(killer));
            messages.broadcast("game.player-killed", TextUtil.tags("killer", killer.getName(), "victim", victim.getName(), "alive", String.valueOf(aliveCount)));
        } else {
            this.plugin.getKillFeedManager().recordDeath(victim);
            messages.broadcast("game.player-died", TextUtil.tags("victim", victim.getName(), "alive", String.valueOf(aliveCount)));
        }
        this.plugin.getStatsManager().recordDeath(victim.getUniqueId());
        Bukkit.getScheduler().runTask((Plugin)this.plugin, () -> {
            victim.spigot().respawn();
            victim.setGameMode(GameMode.SPECTATOR);
            messages.send((CommandSender)victim, "game.eliminated", new TagResolver[0]);
        });
        this.checkVictory();
    }

    public void handleQuit(Player player) {
        this.plugin.getKillFeedManager().handleQuit(player);
        if (this.state == GameState.STARTING) {
            this.participants.remove(player.getUniqueId());
            this.checkCountdownStillValid();
            return;
        }
        if (!this.alive.remove(player.getUniqueId())) {
            this.participants.remove(player.getUniqueId());
            return;
        }
        this.plugin.getMessages().broadcast("game.player-left", TextUtil.tags("player", player.getName(), "alive", String.valueOf(this.alive.size())));
        this.checkVictory();
    }

    private void checkVictory() {
        if (this.state != GameState.GRACE && this.state != GameState.ACTIVE) {
            return;
        }
        if (this.alive.size() > 1) {
            return;
        }
        Player winner = this.alive.isEmpty() ? null : Bukkit.getPlayer((UUID)this.alive.iterator().next());
        this.endRound(winner);
    }

    public void endRound(Player winner) {
        if (this.state == GameState.ENDING || this.state == GameState.LOBBY || this.state == GameState.INTERMISSION) {
            return;
        }
        this.state = GameState.ENDING;
        GameManager.cancelTask(this.countdownTask);
        this.countdownTask = null;
        GameManager.cancelTask(this.graceTask);
        this.graceTask = null;
        this.borderManager.stop();
        this.plugin.getRevealManager().stop();
        this.plugin.getFlightManager().cleanup();
        this.plugin.getAirdropManager().clear();
        MessagesManager messages = this.plugin.getMessages();
        if (winner != null) {
            this.plugin.getStatsManager().recordWin(winner.getUniqueId());
            messages.broadcast("game.win-broadcast", TextUtil.tags("winner", winner.getName(), "kills", String.valueOf(this.killsOf(winner))));
            Component winTitle = messages.raw("game.win-title", TextUtil.tags("winner", winner.getName()));
            Component winSub = messages.raw("game.win-title-sub", TextUtil.tags("round", String.valueOf(this.round)));
            for (Player player : Bukkit.getOnlinePlayers()) {
                this.plugin.getHudManager().showTitle(player, winTitle, winSub, 5);
                player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
            }
            this.spawnVictoryFireworks(winner.getLocation());
        } else {
            messages.broadcast("game.draw", new TagResolver[0]);
        }
        for (UUID uuid : this.participants) {
            this.plugin.getStatsManager().recordRound(uuid);
        }
        this.plugin.getStatsManager().save();
        Bukkit.getScheduler().runTaskLater((Plugin)this.plugin, this::finishRound, 100L);
    }

    private void spawnVictoryFireworks(Location location) {
        World world = location.getWorld();
        if (world == null) {
            return;
        }
        for (int i = 0; i < 3; ++i) {
            Bukkit.getScheduler().runTaskLater((Plugin)this.plugin, () -> world.spawn(location, Firework.class, firework -> {
                FireworkMeta meta = firework.getFireworkMeta();
                meta.addEffect(FireworkEffect.builder().with(FireworkEffect.Type.BALL_LARGE).withColor(Color.ORANGE).withFade(Color.RED).flicker(true).build());
                meta.setPower(1);
                firework.setFireworkMeta(meta);
            }), (long)i * 15L);
        }
    }

    private void finishRound() {
        ConfigManager config = this.plugin.getConfigManager();
        Location lobby = config.lobbyLocation();
        World world = config.gameWorld();
        Location fallback = world == null ? null : world.getSpawnLocation();
        for (UUID uuid : this.participants) {
            Player player = Bukkit.getPlayer((UUID)uuid);
            if (player == null) continue;
            PlayerUtil.reset(player);
            PlayerUtil.teleportToLobby(player, lobby, fallback);
        }
        this.participants.clear();
        this.alive.clear();
        this.kills.clear();
        this.cleanupMap(false);
        this.plugin.getKillFeedManager().reset();
        if (config.autoNextRound()) {
            this.state = GameState.INTERMISSION;
            this.intermissionRemaining = config.intermissionSeconds();
            this.plugin.getMessages().broadcast("game.round-end", TextUtil.tags("round", String.valueOf(this.round), "seconds", String.valueOf(this.intermissionRemaining)));
            this.intermissionTask = Bukkit.getScheduler().runTaskTimer((Plugin)this.plugin, this::tickIntermission, 20L, 20L);
        } else {
            this.state = GameState.LOBBY;
        }
    }

    private void tickIntermission() {
        --this.intermissionRemaining;
        if (this.intermissionRemaining <= 0) {
            GameManager.cancelTask(this.intermissionTask);
            this.intermissionTask = null;
            this.tryAutoStart();
        }
    }

    public void stopRound(CommandSender initiator) {
        if (!this.isBusy()) {
            this.plugin.getMessages().send(initiator, "game.no-game", new TagResolver[0]);
            return;
        }
        this.cancelAllTasks();
        this.plugin.getRevealManager().stop();
        this.plugin.getFlightManager().cleanup();
        this.plugin.getAirdropManager().clear();
        this.plugin.getKillFeedManager().reset();
        ConfigManager config = this.plugin.getConfigManager();
        this.borderManager.reset(config.gameWorld());
        Location lobby = config.lobbyLocation();
        World world = config.gameWorld();
        Location fallback = world == null ? null : world.getSpawnLocation();
        for (UUID uuid : this.participants) {
            Player player = Bukkit.getPlayer((UUID)uuid);
            if (player == null) continue;
            PlayerUtil.reset(player);
            PlayerUtil.teleportToLobby(player, lobby, fallback);
        }
        this.participants.clear();
        this.alive.clear();
        this.kills.clear();
        this.cleanupMap(true);
        this.state = GameState.LOBBY;
        this.plugin.getMessages().broadcast("game.stopped", new TagResolver[0]);
    }

    private void checkCountdownStillValid() {
        if (this.state != GameState.STARTING) {
            return;
        }
        if (this.eligiblePlayers().size() < this.plugin.getConfigManager().minPlayers()) {
            GameManager.cancelTask(this.countdownTask);
            this.countdownTask = null;
            this.participants.clear();
            this.state = GameState.LOBBY;
            this.plugin.getMessages().broadcast("game.countdown-cancelled", new TagResolver[0]);
        }
    }

    public void shutdown() {
        this.cancelAllTasks();
        this.borderManager.stop();
        this.plugin.getRevealManager().stop();
        this.plugin.getFlightManager().cleanup();
        this.plugin.getAirdropManager().clear();
        this.cleanupMap(true);
        this.participants.clear();
        this.alive.clear();
        this.kills.clear();
        this.state = GameState.LOBBY;
    }

    /** Loot sandiklari, tuzaklar, yerdeki itemler ve degisen bloklar temizlenir. */
    private void cleanupMap(boolean immediate) {
        this.plugin.getLootManager().clearRound();
        this.plugin.getTrapManager().clear();
        this.plugin.getWeaponManager().clear();
        this.plugin.getRoundCleaner().cleanEntities(this.plugin.getConfigManager().gameWorld());
        if (immediate) {
            this.plugin.getRoundCleaner().restoreNow();
        } else {
            this.plugin.getRoundCleaner().restoreGradually();
        }

    }

    private void cancelAllTasks() {
        GameManager.cancelTask(this.countdownTask);
        this.countdownTask = null;
        GameManager.cancelTask(this.graceTask);
        this.graceTask = null;
        GameManager.cancelTask(this.intermissionTask);
        this.intermissionTask = null;
    }

    private static void cancelTask(BukkitTask task) {
        if (task != null) {
            task.cancel();
        }
    }
}

