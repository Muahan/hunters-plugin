/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.kyori.adventure.text.Component
 *  net.kyori.adventure.text.TextComponent
 *  net.kyori.adventure.text.minimessage.tag.resolver.TagResolver
 *  org.bukkit.Bukkit
 *  org.bukkit.entity.Player
 *  org.bukkit.plugin.Plugin
 *  org.bukkit.scheduler.BukkitTask
 *  org.bukkit.scoreboard.Criteria
 *  org.bukkit.scoreboard.DisplaySlot
 *  org.bukkit.scoreboard.Objective
 *  org.bukkit.scoreboard.Score
 *  org.bukkit.scoreboard.Scoreboard
 *  org.bukkit.scoreboard.ScoreboardManager
 *  org.bukkit.scoreboard.Team
 */
package com.muahan.hunters.scoreboard;

import com.muahan.hunters.HuntersPlugin;
import com.muahan.hunters.config.MessagesManager;
import com.muahan.hunters.game.GameManager;
import com.muahan.hunters.util.TextUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.ScoreboardManager;
import org.bukkit.scoreboard.Team;

public final class SidebarManager {
    private static final String[] ENTRIES = new String[]{"\u00a70\u00a70", "\u00a70\u00a71", "\u00a70\u00a72", "\u00a70\u00a73", "\u00a70\u00a74", "\u00a70\u00a75", "\u00a70\u00a76", "\u00a70\u00a77"};
    private final HuntersPlugin plugin;
    private final Map<UUID, Scoreboard> boards = new HashMap<UUID, Scoreboard>();
    private BukkitTask task;

    public SidebarManager(HuntersPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        this.stop();
        if (!this.plugin.getConfigManager().scoreboardEnabled()) {
            return;
        }
        this.task = Bukkit.getScheduler().runTaskTimer((Plugin)this.plugin, this::updateAll, 20L, 20L);
    }

    public void stop() {
        if (this.task != null) {
            this.task.cancel();
            this.task = null;
        }
        ScoreboardManager manager = Bukkit.getScoreboardManager();
        for (Map.Entry<UUID, Scoreboard> entry : this.boards.entrySet()) {
            Player player = Bukkit.getPlayer((UUID)entry.getKey());
            if (player == null || manager == null) continue;
            player.setScoreboard(manager.getMainScoreboard());
        }
        this.boards.clear();
    }

    private void updateAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            this.render(player);
        }
    }

    private void render(Player player) {
        Scoreboard board = this.boards.computeIfAbsent(player.getUniqueId(), uuid -> this.createBoard());
        player.setScoreboard(board);
        Objective objective = board.getObjective("hunters");
        if (objective == null) {
            return;
        }
        boolean compact = this.plugin.getHudManager().packActive(player)
            && this.plugin.getGameManager().isAliveParticipant(player);
        if (compact) {
            if (objective.getDisplaySlot() != null) board.clearSlot(DisplaySlot.SIDEBAR);
            return;
        }
        if (objective.getDisplaySlot() == null) objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        objective.displayName(this.plugin.getMessages().raw("scoreboard.title", new TagResolver[0]));
        List<Component> lines = this.buildLines(player);
        for (int i = 0; i < ENTRIES.length; ++i) {
            Team team = board.getTeam("line" + i);
            if (team == null) continue;
            team.prefix((Component)(i < lines.size() ? lines.get(i) : Component.empty()));
        }
    }

    private Scoreboard createBoard() {
        ScoreboardManager manager = Bukkit.getScoreboardManager();
        if (manager == null) {
            return null;
        }
        Scoreboard board = manager.getNewScoreboard();
        Objective objective = board.registerNewObjective("hunters", Criteria.DUMMY, this.plugin.getMessages().raw("scoreboard.title", new TagResolver[0]));
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        for (int i = 0; i < ENTRIES.length; ++i) {
            Team team = board.registerNewTeam("line" + i);
            team.addEntry(ENTRIES[i]);
            Score score = objective.getScore(ENTRIES[i]);
            score.setScore(ENTRIES.length - i);
        }
        return board;
    }

    private List<Component> buildLines(Player player) {
        MessagesManager messages = this.plugin.getMessages();
        GameManager game = this.plugin.getGameManager();
        ArrayList<Component> lines = new ArrayList<Component>();
        TextComponent empty = Component.empty();
        switch (game.state()) {
            case LOBBY: {
                lines.add(messages.raw("scoreboard.lobby-players", TextUtil.tags("count", String.valueOf(Bukkit.getOnlinePlayers().size()))));
                lines.add((Component)empty);
                lines.add(messages.raw("scoreboard.waiting", new TagResolver[0]));
                break;
            }
            case STARTING: {
                lines.add(messages.raw("scoreboard.round", TextUtil.tags("round", String.valueOf(game.round()))));
                lines.add(messages.raw("scoreboard.lobby-players", TextUtil.tags("count", String.valueOf(Bukkit.getOnlinePlayers().size()))));
                lines.add((Component)empty);
                lines.add(messages.raw("scoreboard.starting", TextUtil.tags("time", TextUtil.formatClock(game.countdownRemaining()))));
                break;
            }
            case SCATTERING: {
                lines.add(messages.raw("scoreboard.round", TextUtil.tags("round", String.valueOf(game.round()))));
                lines.add(this.aliveLine(game));
                lines.add((Component)empty);
                lines.add(messages.raw("scoreboard.flight", new TagResolver[0]));
                break;
            }
            case GRACE: {
                lines.add(messages.raw("scoreboard.round", TextUtil.tags("round", String.valueOf(game.round()))));
                lines.add(this.aliveLine(game));
                lines.add(this.killsLine(game, player));
                this.addLeaderLine(lines, messages);
                lines.add((Component)empty);
                lines.add(messages.raw("scoreboard.grace", TextUtil.tags("time", TextUtil.formatClock(game.graceRemaining()))));
                break;
            }
            case ACTIVE: {
                lines.add(messages.raw("scoreboard.round", TextUtil.tags("round", String.valueOf(game.round()))));
                lines.add(this.aliveLine(game));
                lines.add(this.killsLine(game, player));
                this.addLeaderLine(lines, messages);
                lines.add((Component)empty);
                if (game.borderManager().isShrinking()) {
                    lines.add(messages.raw("scoreboard.border-shrinking", new TagResolver[0]));
                    break;
                }
                lines.add(messages.raw("scoreboard.border", TextUtil.tags("time", TextUtil.formatClock(game.borderManager().secondsUntilNextShrink()))));
                break;
            }
            case ENDING: {
                lines.add(messages.raw("scoreboard.round", TextUtil.tags("round", String.valueOf(game.round()))));
                lines.add((Component)empty);
                lines.add(messages.raw("scoreboard.ending", new TagResolver[0]));
                break;
            }
            case INTERMISSION: {
                lines.add(messages.raw("scoreboard.round", TextUtil.tags("round", String.valueOf(game.round()))));
                lines.add((Component)empty);
                lines.add(messages.raw("scoreboard.next-round", TextUtil.tags("time", TextUtil.formatClock(game.intermissionRemaining()))));
            }
        }
        if (game.state() == com.muahan.hunters.game.GameState.ACTIVE && this.plugin.getRevealManager().isActive() && lines.size() < ENTRIES.length) {
            lines.add(messages.raw("scoreboard.reveal", TextUtil.tags("time", TextUtil.formatClock(this.plugin.getRevealManager().secondsUntilReveal()))));
        }
        return lines;
    }

    /** Kill leader (oldurme lideri) satiri; henuz kimse oldurmediyse eklenmez. */
    private void addLeaderLine(List<Component> lines, MessagesManager messages) {
        var feed = this.plugin.getKillFeedManager();
        if (feed == null || !feed.hasLeader()) {
            return;
        }
        lines.add(messages.raw("scoreboard.leader", TextUtil.tags(
            "player", feed.leaderName() == null ? "-" : feed.leaderName(),
            "kills", String.valueOf(feed.leaderKills()))));
    }

    private Component aliveLine(GameManager game) {
        return this.plugin.getMessages().raw("scoreboard.alive", TextUtil.tags("alive", game.aliveCount() + "/" + game.participantCount()));
    }

    private Component killsLine(GameManager game, Player player) {
        return this.plugin.getMessages().raw("scoreboard.kills", TextUtil.tags("kills", String.valueOf(game.killsOf(player))));
    }
}

