package com.muahan.hunters.game;

import com.muahan.hunters.HuntersPlugin;
import com.muahan.hunters.config.MessagesManager;
import com.muahan.hunters.util.TextUtil;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * Kill feed (sag ust) ve kill leader (oldurme lideri) takibi.
 * Kayitlar sureli tutulur; HUD paketi acikken sag ustte cizilir, kapaliyken sohbet mesaji kullanilir.
 */
public final class KillFeedManager {
    public record Entry(String killer, String victim, boolean headshot, long expiresAt) {
        public boolean expired() {
            return System.currentTimeMillis() > this.expiresAt;
        }
    }

        private static final int MAX_ENTRIES = 16;
    private static final int[] STREAK_MILESTONES = {3, 5, 8, 12, 16, 20};

    private final HuntersPlugin plugin;
    private final List<Entry> entries = new ArrayList<>();
    private UUID leaderId;
    private String leaderName;
    private int leaderKills;

    public KillFeedManager(HuntersPlugin plugin) {
        this.plugin = plugin;
    }

    /** Yeni tur basinda cagrilir. */
    public void reset() {
        this.entries.clear();
        this.leaderId = null;
        this.leaderName = null;
        this.leaderKills = 0;
    }

    public UUID leaderId() {
        return this.leaderId;
    }

    public String leaderName() {
        return this.leaderName;
    }

    public int leaderKills() {
        return this.leaderKills;
    }

    public boolean hasLeader() {
        return this.leaderId != null;
    }

    /** En yeni kayit en basta olacak sekilde son kayitlar. */
    public List<Entry> recentEntries(int limit) {
        long now = System.currentTimeMillis();
        this.entries.removeIf(e -> e.expiresAt() < now);
        int from = Math.max(0, this.entries.size() - Math.max(0, limit));
        List<Entry> result = new ArrayList<>(this.entries.subList(from, this.entries.size()));
        Collections.reverse(result);
        return result;
    }

    public void recordKill(Player killer, Player victim, boolean headshot, int killerKillsNow) {
        long expires = System.currentTimeMillis() + this.plugin.getConfigManager().killFeedTtlMs();
        this.push(new Entry(killer.getName(), victim.getName(), headshot, expires));
        MessagesManager messages = this.plugin.getMessages();

        if (this.leaderId == null) {
            this.setLeader(killer, killerKillsNow, false);
        } else if (killer.getUniqueId().equals(this.leaderId)) {
            this.leaderKills = killerKillsNow;
        } else if (killerKillsNow > this.leaderKills) {
            this.setLeader(killer, killerKillsNow, true);
        }

        for (int milestone : STREAK_MILESTONES) {
            if (killerKillsNow == milestone) {
                messages.broadcast("killfeed.streak", TextUtil.tags("player", killer.getName(), "kills", String.valueOf(killerKillsNow)));
                this.plugin.getHudManager().announceNotice(messages.plain("killfeed.streak-hud",
                    TextUtil.tags("player", killer.getName(), "kills", String.valueOf(killerKillsNow))), 4);
                break;
            }
        }

        if (victim.getUniqueId().equals(this.leaderId)) {
            this.electNewLeader(victim.getUniqueId());
        }
    }

    /** Kisisiz olum (dusme, sinir vb.) */
    public void recordDeath(Player victim) {
        this.push(new Entry(null, victim.getName(), false, System.currentTimeMillis() + this.plugin.getConfigManager().killFeedTtlMs()));
        if (victim.getUniqueId().equals(this.leaderId)) {
            this.electNewLeader(victim.getUniqueId());
        }
    }

    /** Oyundan ayrilan oyuncu lider ise yeni lider secilir. */
    public void handleQuit(Player player) {
        if (player.getUniqueId().equals(this.leaderId)) {
            this.electNewLeader(player.getUniqueId());
        }
    }

    private void push(Entry entry) {
        this.entries.add(entry);
        while (this.entries.size() > MAX_ENTRIES) {
            this.entries.remove(0);
        }
    }

    private void setLeader(Player player, int kills, boolean announce) {
        boolean changed = this.leaderId == null || !this.leaderId.equals(player.getUniqueId());
        this.leaderId = player.getUniqueId();
        this.leaderName = player.getName();
        this.leaderKills = Math.max(1, kills);
        if (announce && changed) {
            MessagesManager messages = this.plugin.getMessages();
            messages.broadcast("killfeed.new-leader", TextUtil.tags("player", this.leaderName, "kills", String.valueOf(this.leaderKills)));
            this.plugin.getHudManager().announceNotice(messages.plain("killfeed.new-leader-hud",
                TextUtil.tags("player", this.leaderName, "kills", String.valueOf(this.leaderKills))), 4);
        }
    }

    /** Lider oldugunde/ayrildiginda hayatta olan en cok kill'i olan oyuncuyu lider yapar. */
    private void electNewLeader(UUID excluded) {
        GameManager game = this.plugin.getGameManager();
        Player best = null;
        int bestKills = 0;
        for (Player candidate : game.alivePlayers()) {
            if (candidate.getUniqueId().equals(excluded)) {
                continue;
            }
            int kills = game.killsOf(candidate);
            if (kills > bestKills) {
                best = candidate;
                bestKills = kills;
            }
        }
        if (best == null) {
            this.leaderId = null;
            this.leaderName = null;
            this.leaderKills = 0;
            return;
        }
        boolean wasSomeoneElse = this.leaderId != null && !this.leaderId.equals(best.getUniqueId());
        this.leaderId = best.getUniqueId();
        this.leaderName = best.getName();
        this.leaderKills = bestKills;
        if (wasSomeoneElse) {
            MessagesManager messages = this.plugin.getMessages();
            messages.broadcast("killfeed.new-leader", TextUtil.tags("player", this.leaderName, "kills", String.valueOf(this.leaderKills)));
            this.plugin.getHudManager().announceNotice(messages.plain("killfeed.new-leader-hud",
                TextUtil.tags("player", this.leaderName, "kills", String.valueOf(this.leaderKills))), 4);
        }
    }

    /** Round sonu ozeti icin: en cok kill'i olan oyuncu (lider olmasa bile). */
    public Player topKiller() {
        if (this.leaderId != null) {
            Player online = Bukkit.getPlayer(this.leaderId);
            if (online != null) {
                return online;
            }
        }
        return null;
    }
}
