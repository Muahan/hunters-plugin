package com.muahan.hunters.game;

import com.muahan.hunters.HuntersPlugin;
import com.muahan.hunters.config.ConfigManager;
import com.muahan.hunters.config.MessagesManager;
import com.muahan.hunters.hud.HudFrame;
import com.muahan.hunters.hud.HudLayout;
import com.muahan.hunters.hud.HudPack;
import com.muahan.hunters.items.CustomItem;
import com.muahan.hunters.items.GrappleHook;
import com.muahan.hunters.items.GunItem;
import com.muahan.hunters.util.TextUtil;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

/**
 * HUD yoneticisi: ust bossbar, alt actionbar HUD'u ve resource pack + core shader
 * tabanli HUD (sag ust minimap + kill feed + kill leader, ust orta banner'lar,
 * alt orta bildirimler). Paket aktifken tum HUD tek actionbar akisindan cizilir.
 */
public final class HudManager implements Listener {
    private final HuntersPlugin plugin;
    private final BossBar bar = BossBar.bossBar(Component.empty(), 1f, BossBar.Color.YELLOW, BossBar.Overlay.PROGRESS);
    private final Set<UUID> shown = new HashSet<>();
    private BukkitTask task;
    private int counter;

    // ---- resource pack HUD
    private static final UUID PACK_ID = UUID.fromString("dabe0f6b-664e-4c41-982c-8ca9fdc48f69");
    private volatile HudPack pack;
    private HttpServer httpServer;
    private ExecutorService httpExecutor;
    private String packUrl;
    private final Set<UUID> packPlayers = new HashSet<>();
    private final Map<UUID, String> lastFrameSig = new HashMap<>();
    private final Map<UUID, Long> lastFrameSent = new HashMap<>();
    private final Set<UUID> hudActiveSent = new HashSet<>();

    // ---- global banner / notice
    private String bannerTitle;
    private String bannerSubtitle;
    private long bannerExpires;
    private String noticeText;
    private long noticeExpires;

    public HudManager(HuntersPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        this.cancelTask();
        this.startPackService();
        this.task = new BukkitRunnable() {
            @Override
            public void run() {
                HudManager.this.tick();
            }
        }.runTaskTimer(this.plugin, 3L, 3L);
    }

    public void stop() {
        this.cancelTask();
        this.hideAll();
        this.stopPackService();
        this.bannerTitle = null;
        this.bannerSubtitle = null;
        this.bannerExpires = 0L;
        this.noticeText = null;
        this.noticeExpires = 0L;
    }

    private void cancelTask() {
        if (this.task != null) {
            this.task.cancel();
            this.task = null;
        }
    }

    private void hideAll() {
        for (UUID uuid : this.shown) {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null) {
                p.hideBossBar(this.bar);
            }
        }
        this.shown.clear();
    }

    // ================================================================== resource pack servisi

    private void startPackService() {
        this.stopPackService();
        ConfigManager config = this.plugin.getConfigManager();
        if (!config.hudActive()) {
            this.plugin.getLogger().info("HUD resource pack kapali; klasik actionbar/title kullanilacak.");
            return;
        }
        HudPack generated = new HudPack();
        try {
            generated.generate(config.hudPackFormat());
            var folder = plugin.getDataFolder().toPath();
            java.nio.file.Files.createDirectories(folder);
            java.nio.file.Files.write(folder.resolve("pack.zip"), generated.zipBytes());
        } catch (IOException ex) {
            this.plugin.getLogger().warning("HUD resource pack uretilemedi: " + ex.getMessage());
            return;
        }
        if ("external".equalsIgnoreCase(plugin.getConfig().getString("hud.hosting", "internal"))) {
            try {
                var uri = java.net.URI.create(config.hudPublicUrl().trim());
                if (uri.getHost() == null || !("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme())))
                    throw new IllegalArgumentException();
                packUrl = uri.toASCIIString();
                pack = generated;
                plugin.getLogger().info("Harici HUD etkin. pack.zip SHA-1: " + java.util.HexFormat.of().formatHex(generated.sha1()));
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning("pack.zip hazır. Dosyayı yükleyin, hud.public-url girin ve /hunters reload çalıştırın.");
            }
            return;
        }
        this.pack = generated;
        try {
            this.httpServer = HttpServer.create(new InetSocketAddress(config.hudPort()), 0);
            this.httpServer.createContext("/hunters-hud.zip", this::handlePackRequest);
            this.httpServer.createContext("/", this::handlePackRequest);
            this.httpExecutor = Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "Hunters-HudPack");
                t.setDaemon(true);
                return t;
            });
            this.httpServer.setExecutor(this.httpExecutor);
            this.httpServer.start();
        } catch (IOException ex) {
            this.plugin.getLogger().warning("HUD pack HTTP sunucusu " + config.hudPort() + " portunda baslatilamadi: "
                + ex.getMessage() + " (hud.public-url ayarlayabilirsiniz)");
        }
        String publicUrl = config.hudPublicUrl().trim();
        if (!publicUrl.isEmpty()) {
            this.packUrl = publicUrl;
        } else {
            this.packUrl = "http://" + this.resolveHost() + ":" + config.hudPort() + "/hunters-hud.zip";
        }
        this.plugin.getLogger().info("HUD resource pack hazir: " + this.packUrl + " (" + generated.zipBytes().length + " bayt)");
    }

    private String resolveHost() {
        String ip = Bukkit.getIp();
        if (ip != null && !ip.isBlank() && !ip.equals("0.0.0.0") && !ip.equals("::")) {
            return ip;
        }
        try {
            String host = InetAddress.getLocalHost().getHostAddress();
            if (host != null && !host.isBlank()) {
                return host;
            }
        } catch (IOException ignored) {
            // asagidaki yedek adrese dusulur
        }
        return "127.0.0.1";
    }

    private void stopPackService() {
        if (this.httpServer != null) {
            this.httpServer.stop(0);
            this.httpServer = null;
        }
        if (this.httpExecutor != null) {
            this.httpExecutor.shutdownNow();
            this.httpExecutor = null;
        }
        if (this.pack != null) {
            for (Player online : Bukkit.getOnlinePlayers()) online.removeResourcePack(PACK_ID);
        }
        this.pack = null;
        this.packUrl = null;
        this.packPlayers.clear();
        this.lastFrameSig.clear();
        this.lastFrameSent.clear();
        this.hudActiveSent.clear();
    }

    private void handlePackRequest(HttpExchange exchange) {
        try {
            String method = exchange.getRequestMethod();
            if (!method.equalsIgnoreCase("GET") && !method.equalsIgnoreCase("HEAD")) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }
            String path = exchange.getRequestURI().getPath();
            if (!path.equals("/hunters-hud.zip") && !path.equals("/")) {
                exchange.sendResponseHeaders(404, -1);
                return;
            }
            HudPack current = this.pack;
            if (current == null || !current.generated()) {
                exchange.sendResponseHeaders(503, -1);
                return;
            }
            byte[] data = current.zipBytes();
            Headers headers = exchange.getResponseHeaders();
            headers.set("Content-Type", "application/zip");
            headers.set("Cache-Control", "no-cache");
            if (method.equalsIgnoreCase("HEAD")) {
                headers.set("Content-Length", String.valueOf(data.length));
                exchange.sendResponseHeaders(200, -1);
                return;
            }
            exchange.sendResponseHeaders(200, data.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(data);
            }
        } catch (IOException ignored) {
            // istemci baglantiyi kapatmis olabilir
        } finally {
            exchange.close();
        }
    }

    /** Cevrimici tum oyunculara guncel pack'i gonderir (reload sonrasi). */
    public void reloadPack() {
        this.startPackService();
        for (Player player : Bukkit.getOnlinePlayers()) {
            this.sendPack(player);
        }
    }

    public void sendPack(Player player) {
        if (this.pack == null || this.packUrl == null || !player.isOnline()) {
            return;
        }
        String prompt = this.plugin.getMessages().plain("hud.pack-prompt");
        boolean required = this.plugin.getConfigManager().hudRequired();
        try {
            player.addResourcePack(PACK_ID, this.packUrl, this.pack.sha1(), prompt, required);
        } catch (RuntimeException ex) {
            this.plugin.getLogger().warning("Resource pack gonderilemedi (" + player.getName() + "): " + ex.getMessage());
        }
    }

    /** Oyuncuda HUD resource pack'i yuklu mu? */
    public boolean packActive(Player player) {
        return player != null && this.pack != null && this.packPlayers.contains(player.getUniqueId());
    }

    public boolean packEnabled() {
        return this.pack != null;
    }

    // ================================================================== pack olaylari

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (this.pack == null) {
            return;
        }
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            if (player.isOnline()) {
                this.sendPack(player);
            }
        }, 15L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        this.packPlayers.remove(id);
        this.lastFrameSig.remove(id);
        this.lastFrameSent.remove(id);
        this.hudActiveSent.remove(id);
        this.plugin.getMessages().clearActionBar(player);
    }

    @EventHandler
    public void onPackStatus(PlayerResourcePackStatusEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        if (!PACK_ID.equals(event.getID())) return;
        switch (event.getStatus()) {
            case SUCCESSFULLY_LOADED -> {
                if (this.pack == null) {
                    return;
                }
                this.packPlayers.add(id);
                this.lastFrameSig.remove(id);
                this.lastFrameSent.remove(id);
                this.hudActiveSent.remove(id);
                this.flush(player);
            }
            case DECLINED, FAILED_DOWNLOAD, FAILED_RELOAD, INVALID_URL, DISCARDED -> {
                boolean wasActive = this.packPlayers.remove(id);
                this.lastFrameSig.remove(id);
                this.lastFrameSent.remove(id);
                if (this.hudActiveSent.remove(id) || wasActive) {
                    player.sendActionBar(Component.empty());
                }
            }
            default -> {
                // ACCEPTED / DOWNLOADED: yukleme devam ediyor
            }
        }
    }

    // ================================================================== banner / notice / title

    public void announceBanner(String title, String subtitle, int seconds) {
        this.bannerTitle = title == null ? "" : title;
        this.bannerSubtitle = subtitle == null ? "" : subtitle;
        this.bannerExpires = System.currentTimeMillis() + Math.max(1, seconds) * 1000L;
        this.flushAllPackPlayers();
    }

    public void announceNotice(String text, int seconds) {
        this.noticeText = text == null ? "" : text;
        this.noticeExpires = System.currentTimeMillis() + Math.max(1, seconds) * 1000L;
        this.flushAllPackPlayers();
    }

    private void flushAllPackPlayers() {
        if (this.pack == null) {
            return;
        }
        for (UUID id : new ArrayList<>(this.packPlayers)) {
            Player player = Bukkit.getPlayer(id);
            if (player != null) {
                this.flush(player);
            }
        }
    }

    /**
     * Title gosterir. Oyuncuda HUD pack'i yuklu ise /title yerine shader HUD banner'i cizilir.
     */
    public void showTitle(Player player, Component title, Component subtitle, int seconds) {
        if (this.packActive(player)) {
            this.announceBanner(plainOf(title), plainOf(subtitle), seconds);
            return;
        }
        player.showTitle(Title.title(title == null ? Component.empty() : title,
            subtitle == null ? Component.empty() : subtitle));
    }

    private static String plainOf(Component component) {
        return component == null ? "" : PlainTextComponentSerializer.plainText().serialize(component);
    }

    // ================================================================== kare uretimi

    /** Oyuncunun HUD karesini uretip gonderir (yalnizca pack aktifken). */
    public void flush(Player player) {
        if (!this.packActive(player)) {
            return;
        }
        HudFrame frame = this.buildFrame(player);
        String signature = frame.signature();
        long now = System.currentTimeMillis();
        UUID id = player.getUniqueId();
        if (!frame.isEmpty()) {
            String last = this.lastFrameSig.get(id);
            Long sent = this.lastFrameSent.get(id);
            if (signature.equals(last) && sent != null && now - sent < 1000L) {
                return;
            }
            player.sendActionBar(frame.toComponent());
            this.lastFrameSig.put(id, signature);
            this.lastFrameSent.put(id, now);
            this.hudActiveSent.add(id);
        } else if (this.hudActiveSent.remove(id)) {
            player.sendActionBar(Component.empty());
            this.lastFrameSig.remove(id);
            this.lastFrameSent.remove(id);
        }
    }

    private HudFrame buildFrame(Player player) {
        HudFrame frame = new HudFrame();
        ConfigManager config = this.plugin.getConfigManager();
        MessagesManager messages = this.plugin.getMessages();
        GameManager game = this.plugin.getGameManager();
        KillFeedManager feed = this.plugin.getKillFeedManager();
        long now = System.currentTimeMillis();

        boolean inGame = game != null && game.isRunning() && game.state() != GameState.ENDING;
        boolean inRound = inGame && game.isAliveParticipant(player);

        if (!player.isDead() && player.getGameMode() != org.bukkit.GameMode.SPECTATOR) {
            double maxHp = Math.max(1, player.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue());
            int hp = (int) Math.ceil(100 * player.getHealth() / maxHp);
            int bonus = (int) Math.ceil(100 * player.getAbsorptionAmount() / maxHp);
            frame.left(List.of(new HudFrame.Seg("+ HP ", HudLayout.P_WHITE),
                meter(hp, hp <= 25 ? HudLayout.P_RED : HudLayout.P_GREEN),
                new HudFrame.Seg(" " + hp, HudLayout.P_WHITE),
                new HudFrame.Seg(bonus > 0 ? " +" + bonus : "", HudLayout.P_GOLD)), 10);
            if (inRound) {
                var movement = this.plugin.getMovementManager();
                int energy = 100 * movement.staminaOf(player) / Math.max(1, movement.maxStaminaPublic());
                frame.left(List.of(new HudFrame.Seg("  ST ", HudLayout.P_WHITE),
                    meter(energy, HudLayout.P_AQUA), new HudFrame.Seg(" " + energy, HudLayout.P_LIGHT)), 22);
                frame.left(List.of(new HudFrame.Seg("KALAN ", HudLayout.P_LIGHT),
                    new HudFrame.Seg(game.aliveCount() + "   ", HudLayout.P_WHITE),
                    new HudFrame.Seg("⚔ " + game.killsOf(player), HudLayout.P_GOLD)), 38);
            }
        }

        // ---------------- sag ust: minimap + koordinat + kill leader + kill feed
        if (inGame) {
            int y = HudLayout.PANEL_MARGIN;
            if (inRound && config.minimapEnabled()) {
                this.drawMinimap(frame, player, game, feed, config);
                y = HudLayout.PANEL_MARGIN + HudLayout.PANEL_SIZE + 4;
                Location loc = player.getLocation();
                frame.right(List.of(new HudFrame.Seg("X " + loc.getBlockX() + "  Z " + loc.getBlockZ(), HudLayout.P_LIGHT)),
                    HudLayout.PANEL_MARGIN, y, true);
                y += HudLayout.LINE_H;
            }
            if (feed != null && feed.hasLeader()) {
                frame.right(List.of(new HudFrame.Seg("★ " + feed.leaderName() + "  " + feed.leaderKills(), HudLayout.P_GOLD)),
                    HudLayout.PANEL_MARGIN, y, true);
                y += HudLayout.LINE_H;
            }
            if (feed != null && config.killFeedEnabled()) {
                int max = config.killFeedLines();
                for (KillFeedManager.Entry entry : feed.recentEntries(max)) {
                    List<HudFrame.Seg> line = new ArrayList<>(5);
                    if (entry.killer() != null) {
                        line.add(new HudFrame.Seg(entry.killer(), HudLayout.P_WHITE));
                        line.add(new HudFrame.Seg(" ⚔ ", HudLayout.P_RED));
                        line.add(new HudFrame.Seg(entry.victim(), HudLayout.P_LIGHT));
                        if (entry.headshot()) {
                            line.add(new HudFrame.Seg(" ★", HudLayout.P_YELLOW));
                        }
                    } else {
                        line.add(new HudFrame.Seg(entry.victim(), HudLayout.P_GRAY));
                    }
                    frame.right(line, HudLayout.PANEL_MARGIN, y, true);
                    y += HudLayout.LINE_H;
                }
            }
        }

        // ---------------- ust orta: banner (countdown / baslangic / airdrop / zafer)
        if (now < this.bannerExpires && this.bannerTitle != null && !this.bannerTitle.isBlank()) {
            int by = 64;
            frame.bigCenterTop(HudFrame.single(this.bannerTitle, HudLayout.P_GOLD), by, true);
            if (this.bannerSubtitle != null && !this.bannerSubtitle.isBlank()) {
                frame.centerTop(HudFrame.single(this.bannerSubtitle, HudLayout.P_LIGHT), by + HudLayout.BIG_LINE_H + 2, true);
            }
        }

        // ---------------- alt orta: gecici bildirim (kill serisi / yeni lider)
        if (now < this.noticeExpires && this.noticeText != null && !this.noticeText.isBlank()) {
            frame.centerBottom(HudFrame.single(this.noticeText, HudLayout.P_YELLOW), 86, true);
        }

        // ---------------- alt orta: varsayilan HUD veya olay actionbar'i
        List<HudFrame.Seg> bottom = null;
        if (inRound) {
            if (this.plugin.getFlightManager().isInFlight(player)) {
                bottom = HudFrame.fromComponent(messages.raw("hud.jump-hint"));
            } else if (messages.recentActionBar(player, 1400) && messages.lastActionBar(player) != null) {
                bottom = HudFrame.fromComponent(messages.lastActionBar(player));
            } else {
                bottom = HudFrame.fromComponent(this.defaultActionBar(player, messages));
            }
        } else if (messages.recentActionBar(player, 1400) && messages.lastActionBar(player) != null) {
            bottom = HudFrame.fromComponent(messages.lastActionBar(player));
        }
        if (bottom != null && !bottom.isEmpty()) {
            frame.centerBottom(bottom, 64, true);
        }
        return frame;
    }

    private static HudFrame.Seg meter(int percent, int palette) {
        int filled = Math.clamp((percent + 9) / 10, 0, 10);
        return new HudFrame.Seg("▮".repeat(filled) + "▯".repeat(10 - filled), palette);
    }

    private record Sample(int color, int tick) {}
    private final java.util.Map<Long, Sample> surfaces = new java.util.LinkedHashMap<>(4096, .75f, true) {
        protected boolean removeEldestEntry(java.util.Map.Entry<Long,Sample> e) { return size()>8192; }
    };
    private UUID sampledWorld;

    private int terrain(World world, int x, int z) {
        if (!world.isChunkLoaded(x>>4,z>>4)) return 0;
        long key = ((long)x<<32) ^ (z & 0xffffffffL);
        Sample old = surfaces.get(key);
        int tick = Bukkit.getCurrentTick();
        if (old != null && tick-old.tick()<80) return old.color();
        var block = world.getHighestBlockAt(x,z,org.bukkit.HeightMap.WORLD_SURFACE);
        String name = block.getType().name();
        int color = name.contains("WATER") || name.contains("KELP") ? 1
            : name.contains("LEAVES") || name.contains("LOG") ? 2
            : name.contains("GRASS") || name.contains("MOSS") ? 3
            : name.contains("DIRT") || name.contains("WOOD") || name.contains("PLANKS") ? 4
            : name.contains("SAND") ? 5 : name.contains("SNOW") || name.contains("ICE") ? 7
            : name.contains("LAVA") ? 8 : block.getY()<world.getSeaLevel() ? 9 : 6;
        surfaces.put(key,new Sample(color,tick));
        return color;
    }

    private void drawTerrain(HudFrame frame, Player p, double scale, double cx, double cy,
                             double dx, double dz, double half) {
        World w = p.getWorld();
        if (!w.getUID().equals(sampledWorld)) { surfaces.clear(); sampledWorld = w.getUID(); }
        for (int v=-36;v<=36;v+=4) {
            int previous=-1, count=0;
            for (int u=-36;u<=40;u+=4) {
                int color=-1;
                if (u*u+v*v <= 38*38) {
                    color=terrain(w,(int)Math.floor(p.getX()+u/scale),(int)Math.floor(p.getZ()+v/scale));
                }
                if (previous>=0 && (color!=previous || count==3)) {
                    frame.sprite(20+3*previous+count-1,cx-(u-count*4)-4,cy+v);
                    count=0;
                }
                previous=color;
                if (color>=0) count++;
            }
        }
        // Alan kenarlarını ayrı çiz; küçük son fazlarda da görünür kalır.
        double h=Math.max(2,half*scale);
        for (int axis=0;axis<2;axis++) for (int sign : new int[]{-1,1}) {
            double fixed=(axis==0?dx:dz)*scale+sign*h;
            double mid=(axis==0?dz:dx)*scale;
            for (double t=Math.max(-38,mid-h);t<=Math.min(38,mid+h)+0.01;t+=3) {
                if (fixed*fixed+t*t<=38*38)
                    frame.sprite(50,cx-(axis==0?fixed:t)-4,cy+(axis==0?t:fixed));
            }
        }
    }

    private void drawMinimap(HudFrame frame, Player player, GameManager game, KillFeedManager feed, ConfigManager config) {
        int panelLeftFromRight = HudLayout.PANEL_MARGIN + HudLayout.PANEL_SIZE;
        frame.panel(panelLeftFromRight, HudLayout.PANEL_MARGIN);
        World world = player.getWorld();
        double range = Math.max(1.0, config.minimapRange());
        BorderManager area = game.borderManager();
        Location center = area.center(world);
        double half = area.size()/2;
        double dxCenter = center.getX()-player.getX(), dzCenter = center.getZ()-player.getZ();
        if (plugin.getConfig().getBoolean("minimap.auto-zoom",true)) {
            range = Math.max(range, 1.08*Math.hypot(Math.abs(dxCenter)+half,Math.abs(dzCenter)+half));
        }
        double scale = HudLayout.PANEL_RADIUS / range;
        double cx = HudLayout.PANEL_CENTER_FROM_RIGHT + HudLayout.SPRITE_SIZE / 2.0;
        double cy = HudLayout.PANEL_CENTER_Y - HudLayout.SPRITE_SIZE / 2.0;

        drawTerrain(frame, player, scale, cx, cy, dxCenter, dzCenter, half);

        // Airdrop'lar (menzil disindaysa panel kenarina yapisir)
        AirdropManager airdrops = this.plugin.getAirdropManager();
        if (airdrops != null) {
            for (AirdropManager.Drop drop : airdrops.drops()) {
                Location loc = drop.location();
                if (loc.getWorld() != world) {
                    continue;
                }
                double vx = (loc.getX() + 0.5 - player.getX()) * scale;
                double vz = (loc.getZ() + 0.5 - player.getZ()) * scale;
                double len = Math.sqrt(vx * vx + vz * vz);
                if (len > HudLayout.PANEL_RADIUS) {
                    vx *= HudLayout.PANEL_RADIUS / len;
                    vz *= HudLayout.PANEL_RADIUS / len;
                }
                int sprite = drop.landed() ? HudLayout.SPRITE_AIRDROP_LANDED : HudLayout.SPRITE_AIRDROP_FALLING;
                frame.sprite(sprite, cx - vx, cy + vz);
            }
        }
        // Dusmanlar (menzil icinde) - lider altin elmasla isaretlenir
        UUID leaderId = feed == null ? null : feed.leaderId();
        for (Player other : game.alivePlayers()) {
            if (other.equals(player) || other.getWorld() != world) {
                continue;
            }
            double dx = other.getX() - player.getX();
            double dz = other.getZ() - player.getZ();
            if (dx * dx + dz * dz > range * range) {
                continue;
            }
            int sprite = other.getUniqueId().equals(leaderId) ? HudLayout.SPRITE_LEADER : HudLayout.SPRITE_ENEMY;
            frame.sprite(sprite, cx - dx * scale, cy + dz * scale);
        }
        // Kendi oku (kuzey yukari sabit harita; ok yonune doner)
        double yaw = Math.toRadians(player.getLocation().getYaw());
        double fx = -Math.sin(yaw);
        double fz = Math.cos(yaw);
        double bearing = Math.atan2(fx, -fz);
        int dir = (int) Math.round(bearing / (Math.PI * 2.0 / HudLayout.SPRITE_SELF_DIRS));
        dir = ((dir % HudLayout.SPRITE_SELF_DIRS) + HudLayout.SPRITE_SELF_DIRS) % HudLayout.SPRITE_SELF_DIRS;
        frame.sprite(HudLayout.SPRITE_SELF_BASE + dir, cx, cy);
    }

    private Component defaultActionBar(Player p, MessagesManager messages) {
        List<Component> parts = new ArrayList<>();
        ItemStack hand = p.getInventory().getItemInMainHand();
        CustomItem held = this.plugin.getItemRegistry().fromItem(hand);
        if (held instanceof GunItem gun) {
            int[] ammo = this.plugin.getWeaponManager().ammoOf(hand, gun);
            boolean reloading = this.plugin.getWeaponManager().isReloading(p);
            if (this.packActive(p) && !reloading) {
                parts.add(Component.text(gun.type().displayName() + "  ", net.kyori.adventure.text.format.NamedTextColor.WHITE)
                    .append(Component.text(ammo[0] + " / " + ammo[3], net.kyori.adventure.text.format.NamedTextColor.GOLD)));
            } else parts.add(messages.raw(reloading ? "hud.reloading" : "hud.ammo", TextUtil.tags(
                "name", gun.type().displayName() + " Lv." + ammo[2],
                "bar", TextUtil.bar(ammo[0], ammo[1], Math.min(15, ammo[1])),
                "mag", String.valueOf(ammo[0]),
                "max", String.valueOf(ammo[1]),
                "reserve", String.valueOf(ammo[3]),
                "cap", String.valueOf(ammo[4]))));
            if (this.plugin.getWeaponManager().isScoped(p)) {
                parts.add(messages.raw("hud.scoped"));
            }
        }
        CustomItem grappleItem = this.plugin.getItemRegistry().byId("hunters:grapple");
        if (grappleItem instanceof GrappleHook hook && this.hotbarHas(p, hook)) {
            int secs = hook.secondsUntilRegen(p);
            parts.add(messages.raw("hud.grapple", TextUtil.tags(
                "dots", dots(hook.charges(p), hook.maxChargesPublic()),
                "timer", secs < 0 ? "" : "+2 / " + secs + "s")));
        }
        if (!this.packActive(p) && !this.plugin.getFlightManager().isAirborne(p)) {
            int stamina = this.plugin.getMovementManager().staminaOf(p);
            int max = this.plugin.getMovementManager().maxStaminaPublic();
            parts.add(messages.raw("hud.stamina", TextUtil.tags("bar", TextUtil.bar(stamina, max, 10))));
        }
        if (parts.isEmpty()) {
            return Component.empty();
        }
        return Component.join(JoinConfiguration.separator(Component.text("   ")), parts);
    }

    // ================================================================== periyodik tick

    private void tick() {
        GameManager game = this.plugin.getGameManager();
        // Paketli oyuncularin HUD'unu tazele (lobi countdown banner'i dahil)
        if (this.pack != null) {
            for (Player online : Bukkit.getOnlinePlayers()) {
                if (this.packPlayers.contains(online.getUniqueId())) {
                    this.flush(online);
                }
            }
        }
        if (!game.isRunning() || game.state() == GameState.ENDING) {
            this.hideAll();
            return;
        }
        this.counter++;
        boolean updateBar = this.counter % 7 == 0;
        if (updateBar) {
            this.updateBar(game);
        }
        CustomItem grappleItem = this.plugin.getItemRegistry().byId("hunters:grapple");
        var messages = this.plugin.getMessages();
        this.plugin.getWeaponManager().validateScopes();
        for (Player p : game.alivePlayers()) {
            if (this.shown.add(p.getUniqueId())) {
                p.showBossBar(this.bar);
            }
            boolean pack = this.packActive(p);
            if (this.plugin.getFlightManager().isInFlight(p)) {
                if (!pack) {
                    p.sendActionBar(messages.raw("hud.jump-hint"));
                }
                continue;
            }
            if (messages.recentActionBar(p, 1400) || pack) {
                continue;
            }
            Component out = this.defaultActionBar(p, messages);
            if (!out.equals(Component.empty())) {
                p.sendActionBar(out);
            }
        }
        for (UUID uuid : new HashSet<>(this.shown)) {
            Player p = Bukkit.getPlayer(uuid);
            if (p == null || !game.isAliveParticipant(p)) {
                if (p != null) {
                    p.hideBossBar(this.bar);
                }
                this.shown.remove(uuid);
            }
        }
    }

    private boolean hotbarHas(Player p, CustomItem item) {
        for (int i = 0; i < 9; i++) {
            if (item.matches(p.getInventory().getItem(i))) {
                return true;
            }
        }
        return false;
    }

    private static String dots(int charges, int max) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < max; i++) {
            sb.append(i < charges ? '●' : '○');
        }
        return sb.toString();
    }

    private void updateBar(GameManager game) {
        var messages = this.plugin.getMessages();
        BorderManager border = game.borderManager();
        switch (game.state()) {
            case SCATTERING -> {
                this.bar.name(messages.raw("hud.bar-flight"));
                this.bar.color(BossBar.Color.BLUE);
                this.bar.progress(this.plugin.getFlightManager().flightProgressRemaining());
            }
            case GRACE -> {
                int total = Math.max(1, this.plugin.getConfigManager().gracePeriodSeconds());
                this.bar.name(messages.raw("hud.bar-grace", TextUtil.tags("time", TextUtil.formatClock(game.graceRemaining()))));
                this.bar.color(BossBar.Color.GREEN);
                this.bar.progress(Math.max(0f, Math.min(1f, game.graceRemaining() / (float) total)));
            }
            case ACTIVE -> {
                String reveal = this.plugin.getRevealManager().isActive()
                    ? " <dark_gray>|</dark_gray> <red>Konum ifsasi: " + TextUtil.formatClock(this.plugin.getRevealManager().secondsUntilReveal()) + "</red>"
                    : "";
                if (border.isShrinking()) {
                    this.bar.name(messages.raw("hud.bar-shrinking", TextUtil.tags("size", String.valueOf(border.targetSize()))).append(
                        net.kyori.adventure.text.minimessage.MiniMessage.miniMessage().deserialize(reveal)));
                    this.bar.color(BossBar.Color.RED);
                } else if (border.hasNextPhase()) {
                    this.bar.name(messages.raw("hud.bar-next", TextUtil.tags(
                        "time", TextUtil.formatClock(border.secondsUntilNextShrink()),
                        "size", String.valueOf(border.targetSize()))).append(
                        net.kyori.adventure.text.minimessage.MiniMessage.miniMessage().deserialize(reveal)));
                    this.bar.color(BossBar.Color.YELLOW);
                } else {
                    this.bar.name(messages.raw("hud.bar-final").append(
                        net.kyori.adventure.text.minimessage.MiniMessage.miniMessage().deserialize(reveal)));
                    this.bar.color(BossBar.Color.RED);
                }
                this.bar.progress(Math.max(0f, Math.min(1f, border.progress())));
            }
            default -> {
            }
        }
    }
}
