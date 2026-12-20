package com.muahan.hunters.game;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import org.joml.Matrix4f;

/** Client-interpolated, cosmetic death effect. Never drops equipment. */
public final class Ragdoll extends BukkitRunnable {
    private static final Set<Ragdoll> active = new HashSet<>();
    private final List<Display> pieces = new ArrayList<>();
    private final Location origin;
    private final float yaw;
    private final Vector impulse;
    private int age;

    private Ragdoll(Player player) {
        origin = player.getLocation();
        impulse = player.getVelocity().setY(0);
        if (impulse.lengthSquared() < .001) impulse.copy(origin.getDirection().setY(0).multiply(-1));
        if (impulse.lengthSquared() < .001) impulse.setZ(1);
        impulse.normalize();
        yaw = (float)Math.atan2(impulse.getX(), impulse.getZ());
        origin.setYaw(0); origin.setPitch(0);
    }

    public static void spawn(Plugin plugin, Player player) {
        Ragdoll body = new Ragdoll(player);
        try {
            body.create(player);
            body.runTaskTimer(plugin, 1, 1);
            active.add(body);
        } catch (RuntimeException error) {
            body.clear();
            plugin.getLogger().warning("Ragdoll: " + error.getMessage());
        }
    }

    private void create(Player player) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        meta.setPlayerProfile(player.getPlayerProfile());
        head.setItemMeta(meta);
        pieces.add(origin.getWorld().spawn(origin, ItemDisplay.class, d -> d.setItemStack(head)));
        for (Material mat : List.of(Material.CYAN_CONCRETE, Material.TERRACOTTA, Material.TERRACOTTA,
                Material.BLUE_TERRACOTTA, Material.BLUE_TERRACOTTA)) {
            pieces.add(origin.getWorld().spawn(origin, BlockDisplay.class, d -> d.setBlock(mat.createBlockData())));
        }
        for (Display d : pieces) {
            d.setPersistent(false); d.setGravity(false); d.setInvulnerable(true);
        }
        pose(0);
    }

    private void pose(float t) {
        float angle = t * 1.57f;
        float jump = .32f * (float)Math.sin(t * Math.PI);
        for (int i = 0; i < pieces.size(); i++) {
            Display d = pieces.get(i);
            boolean arm = i == 2 || i == 3;
            float side = i < 2 ? 0 : (i % 2 == 0 ? 1 : -1);
            float x = side * (arm ? .39f + .19f*t : .14f + .08f*t);
            float y = i == 0 ? .76f : i == 1 ? .22f : arm ? .19f : -.44f;
            Matrix4f m = new Matrix4f().rotateY(yaw).translate(0, .89f - .62f*t + jump, .62f*t)
                .rotateX(angle).translate(x,y,0).rotateZ(side*t*(arm ? .68f : .24f));
            if (i == 0) m.rotateY(.4f*t);
            else m.scale(i == 1 ? .5f : .24f, arm ? .66f : .72f,.28f).translate(-.5f,-.5f,-.5f);
            d.setInterpolationDelay(0); d.setInterpolationDuration(1); d.setTransformationMatrix(m);
        }
    }

    @Override public void run() {
        if (++age >= 120 || pieces.stream().anyMatch(d -> !d.isValid())) { clear(); return; }
        if (age <= 12) {
            origin.add(0, .08, 0);
            var floor = origin.getWorld().rayTraceBlocks(origin, new Vector(0,-1,0), .08 + age*.065);
            origin.setY(floor == null ? origin.getY() - .08 - age*.065 : floor.getHitPosition().getY());
            for (Display d : pieces) d.teleport(origin);
            pose(Math.min(1f,age/10f));
        }
    }
    private void clear() {
        if (active.remove(this)) cancel();
        pieces.forEach(Entity::remove);
    }
    public static void clearAll() { List.copyOf(active).forEach(Ragdoll::clear); }
}
