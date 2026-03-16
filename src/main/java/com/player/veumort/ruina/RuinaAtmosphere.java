package com.player.veumort.ruina;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.*;
import org.bukkit.block.Block;
public class RuinaAtmosphere {

    private final JavaPlugin plugin;

    public RuinaAtmosphere(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            World ruina = Bukkit.getWorld("ruins");
            if (ruina == null) return;

            // Sempre noite
            ruina.setTime(18000);

            for (Player player : ruina.getPlayers()) {
                applyEffects(player);
                spawnFog(player);
            }
        }, 0L, 40L);
    }

    private void applyEffects(Player player) {
        // Fraqueza em toda a Ruína
        player.addPotionEffect(new PotionEffect(
                PotionEffectType.WEAKNESS, 60, 0, false, false, false
        ));
    }

    private void spawnFog(Player player) {
        Location loc = player.getLocation();

        // ── Névoa de chão densíssima (simula névoa real que bloqueia visão) ──
        // Usa SQUID_INK em grande quantidade perto do corpo do player
        for (int i = 0; i < 20; i++) {
            double ox = (Math.random() - 0.5) * 10;
            double oz = (Math.random() - 0.5) * 10;
            double oy = Math.random() * 1.4; // até a altura dos olhos

            Location fogLoc = loc.clone().add(ox, oy, oz);
            // Partículas grandes e escuras — bloqueiam a visão próxima
            player.spawnParticle(Particle.SQUID_INK,  fogLoc, 2, 0.4, 0.1, 0.4, 0.0);
            player.spawnParticle(Particle.LARGE_SMOKE, fogLoc, 1, 0.3, 0.05, 0.3, 0.0);
        }

        // ── Névoa de altura média (3–6 blocos) — reduz visibilidade ao longe ──
        for (int i = 0; i < 12; i++) {
            double ox = (Math.random() - 0.5) * 20;
            double oz = (Math.random() - 0.5) * 20;
            double oy = 2.0 + Math.random() * 4.0;
            Location midLoc = loc.clone().add(ox, oy, oz);
            player.spawnParticle(Particle.ASH,       midLoc, 2, 0.6, 0.2, 0.6, 0.008);
            player.spawnParticle(Particle.SQUID_INK, midLoc, 1, 0.4, 0.1, 0.4, 0.0);
        }

        // ── Véu alto — partículas esparsas no ar para dar profundidade ──────
        for (int i = 0; i < 6; i++) {
            double ox = (Math.random() - 0.5) * 30;
            double oz = (Math.random() - 0.5) * 30;
            double oy = 5.0 + Math.random() * 5.0;
            Location hiLoc = loc.clone().add(ox, oy, oz);
            player.spawnParticle(Particle.ASH, hiLoc, 1, 0.5, 0.5, 0.5, 0.005);
        }

        // ── Almas flutuando (atmosfera) ──────────────────────────────────────
        if (Math.random() < 0.5) {
            Location soulLoc = loc.clone().add(
                    (Math.random() - 0.5) * 18,
                    0.5 + Math.random() * 3,
                    (Math.random() - 0.5) * 18);
            player.spawnParticle(Particle.SOUL, soulLoc, 2, 0.1, 0.2, 0.1, 0.02);
        }

        // ── Partículas de portal distantes (etéreo) ──────────────────────────
        if (Math.random() < 0.25) {
            Location portalLoc = loc.clone().add(
                    (Math.random() - 0.5) * 25,
                    Math.random() * 5,
                    (Math.random() - 0.5) * 25);
            player.spawnParticle(Particle.PORTAL, portalLoc, 4, 0.2, 0.5, 0.2, 0.06);
        }

        // Efeito nas ilhas purpur
        Block under = player.getLocation().subtract(0, 1, 0).getBlock();
        if (under.getType() == Material.PURPUR_BLOCK) {
            player.addPotionEffect(new PotionEffect(
                    PotionEffectType.SLOW_FALLING, 200, 0, false, false, true
            ));
            player.addPotionEffect(new PotionEffect(
                    PotionEffectType.JUMP_BOOST, 200, 2, false, false, true
            ));
        }
    }
}