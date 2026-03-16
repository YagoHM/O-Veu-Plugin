package com.player.veumort.ruina.soul;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.*;

public class GhostManager implements Listener {

    private final JavaPlugin plugin;
    private final List<String> knownPlayers;
    private final Map<Location, Long> recentGhostLocs;

    public GhostManager(final JavaPlugin plugin) {
        this.knownPlayers   = new ArrayList<>();
        this.recentGhostLocs = new HashMap<>();
        this.plugin = plugin;
        this.carregarNomesConhecidos();
        this.iniciarLoop();
    }

    private void carregarNomesConhecidos() {
        Bukkit.getScheduler().runTaskAsynchronously((Plugin) plugin, () -> {
            for (OfflinePlayer op : Bukkit.getOfflinePlayers()) {
                if (op.getName() != null) {
                    knownPlayers.add(op.getName());
                }
            }
        });
    }

    @EventHandler
    public void onJoin(final PlayerJoinEvent e) {
        String name = e.getPlayer().getName();
        if (!knownPlayers.contains(name)) knownPlayers.add(name);
    }

    private void iniciarLoop() {
        new BukkitRunnable() {
            public void run() {
                World ruins = Bukkit.getWorld("ruins");
                if (ruins == null) return;

                List<Player> players = ruins.getPlayers();
                if (players.isEmpty()) return;

                long now = System.currentTimeMillis();
                // Remove locais de ecos com mais de 45s (era 60s — rotação mais rápida)
                recentGhostLocs.entrySet().removeIf(en -> now - en.getValue() > 45_000L);

                for (Player player : players) {
                    // ── Eco de fantasma — 75% de chance (era 40%) ──────────────
                    if (Math.random() < 0.75) spawnEco(player);

                    // ── Vislumbre — 50% de chance (era 20%) ────────────────────
                    if (Math.random() < 0.50) spawnVislumbre(player);

                    // ── Eco duplo — 25% extra de chance de um segundo eco ───────
                    if (Math.random() < 0.25) spawnEco(player);
                }
            }
        }.runTaskTimer((Plugin) plugin, 100L, 30L); // era 60 ticks → agora 30 (2x mais frequente)
    }

    private void spawnEco(final Player nearPlayer) {
        Random r = new Random();
        double angle = r.nextDouble() * 2.0 * Math.PI;
        double dist  = 6.0 + r.nextDouble() * 18.0; // começa mais perto (era 8)
        int x = (int)(nearPlayer.getX() + dist * Math.cos(angle));
        int z = (int)(nearPlayer.getZ() + dist * Math.sin(angle));
        World world = nearPlayer.getWorld();
        int y = world.getHighestBlockYAt(x, z) + 1;
        Location ghostLoc = new Location(world, x + 0.5, y, z + 0.5);

        for (Location prev : recentGhostLocs.keySet()) {
            if (prev.distanceSquared(ghostLoc) < 16.0) return; // distância mínima menor (era 25)
        }
        recentGhostLocs.put(ghostLoc, System.currentTimeMillis());

        String ghostName = pickGhostName(nearPlayer.getName());
        if (r.nextBoolean()) spawnStaticGhost(nearPlayer, ghostLoc, ghostName);
        else                  spawnMovingGhost(nearPlayer, ghostLoc, ghostName);
    }

    private void spawnStaticGhost(final Player viewer, final Location loc, final String name) {
        new BukkitRunnable() {
            int tick = 0;
            public void run() {
                if (!viewer.isOnline() || tick > 80) { cancel(); return; } // dura um pouco mais (era 60)
                renderGhostShape(viewer, loc, tick);
                if (tick % 20 == 0) {
                    viewer.playSound(loc, Sound.AMBIENT_SOUL_SAND_VALLEY_MOOD,
                            0.4f, 0.8f + (float)(Math.random() * 0.4));
                }
                tick++;
            }
        }.runTaskTimer((Plugin) plugin, 0L, 1L);

        Bukkit.getScheduler().runTaskLater((Plugin) plugin, () -> {
            if (viewer.isOnline())
                viewer.sendActionBar(Component.text("§7§o... " + name + " ..."));
        }, 10L);
    }

    private void spawnMovingGhost(final Player viewer, final Location start, final String name) {
        Random r = new Random();
        double moveAngle = r.nextDouble() * 2.0 * Math.PI;
        Vector dir = new Vector(Math.cos(moveAngle) * 0.15, 0.0, Math.sin(moveAngle) * 0.15);

        new BukkitRunnable() {
            int tick = 0;
            Location current = start.clone();
            public void run() {
                if (!viewer.isOnline() || tick > 50) { cancel(); return; } // era 40
                renderGhostShape(viewer, current, tick);
                current.add(dir);
                if (tick % 12 == 0)
                    viewer.playSound(current, Sound.ENTITY_ENDERMAN_STARE, 0.25f, 0.5f);
                tick++;
            }
        }.runTaskTimer((Plugin) plugin, 0L, 1L);
    }

    private void renderGhostShape(final Player viewer, final Location base, final int tick) {
        float alpha = (float)(Math.sin(tick * 0.1) * 0.5 + 0.5);
        if (alpha < 0.1f) return;

        Particle.DustOptions dust = new Particle.DustOptions(Color.fromRGB(160, 200, 255), 0.6f);

        // Pernas
        for (double leg : new double[]{ -0.2, 0.2 }) {
            viewer.spawnParticle(Particle.DUST, base.clone().add(leg, 0.2, 0), 1, 0.05, 0.1, 0.05, 0, dust);
            viewer.spawnParticle(Particle.DUST, base.clone().add(leg, 0.6, 0), 1, 0.05, 0.1, 0.05, 0, dust);
        }
        // Corpo
        for (double bodyY = 0.9; bodyY <= 1.6; bodyY += 0.25) {
            viewer.spawnParticle(Particle.DUST, base.clone().add(0, bodyY, 0), 1, 0.15, 0.05, 0.05, 0, dust);
        }
        // Braços
        for (double arm : new double[]{ -0.35, 0.35 }) {
            viewer.spawnParticle(Particle.DUST, base.clone().add(arm, 1.1, 0), 1, 0.05, 0.1, 0.05, 0, dust);
            viewer.spawnParticle(Particle.DUST, base.clone().add(arm, 1.4, 0), 1, 0.05, 0.05, 0.05, 0, dust);
        }
        // Cabeça
        viewer.spawnParticle(Particle.DUST, base.clone().add(0, 1.85, 0), 2, 0.12, 0.12, 0.12, 0, dust);

        if (tick % 8 == 0)
            viewer.spawnParticle(Particle.SOUL, base.clone().add(0, 1.0, 0), 1, 0.2, 0.2, 0.2, 0.02);
    }

    private void spawnVislumbre(final Player viewer) {
        Random r = new Random();
        double angle = r.nextDouble() * 2.0 * Math.PI;
        double dist  = 12.0 + r.nextDouble() * 22.0; // um pouco mais perto
        int x = (int)(viewer.getX() + dist * Math.cos(angle));
        int z = (int)(viewer.getZ() + dist * Math.sin(angle));
        int y = viewer.getWorld().getHighestBlockYAt(x, z) + 1;
        Location loc = new Location(viewer.getWorld(), x + 0.5, y, z + 0.5);

        new BukkitRunnable() {
            int tick = 0;
            public void run() {
                if (!viewer.isOnline() || tick > 20) { cancel(); return; } // era 15
                Particle.DustOptions dust = new Particle.DustOptions(Color.fromRGB(100, 130, 200), 0.5f);
                viewer.spawnParticle(Particle.DUST, loc.clone().add(0, 1, 0), 3, 0.1, 0.8, 0.1, 0, dust);
                viewer.spawnParticle(Particle.SOUL_FIRE_FLAME, loc.clone().add(0, 0.5, 0), 1, 0.1, 0.3, 0.1, 0.01);
                tick++;
            }
        }.runTaskTimer((Plugin) plugin, 0L, 1L);

        viewer.playSound(loc, Sound.ENTITY_ENDERMAN_TELEPORT, 0.2f, 0.3f);
    }

    private String pickGhostName(final String exclude) {
        List<String> options = new ArrayList<>(knownPlayers);
        options.remove(exclude);
        if (options.isEmpty()) return "???";
        return options.get(new Random().nextInt(options.size()));
    }
}