package com.player.veumort.ruina;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.entity.Breeze;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

public class SafeZone implements Listener, org.bukkit.command.CommandExecutor {

    // ── Configurações da zona segura ──────────────────────────────────────
    private static final String WORLD    = "ruins";
    private static final int    CENTER_X = 0;
    private static final int    CENTER_Z = 0;
    private static final double RAIO     = 18.0;  // raio em blocos

    private final JavaPlugin plugin;
    private boolean ativa = true; // ligada por padrão

    public SafeZone(final JavaPlugin plugin) {
        this.plugin = plugin;
        iniciarLoop();
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  Comando /safezone
    // ─────────────────────────────────────────────────────────────────────────

    @Override
    public boolean onCommand(final org.bukkit.command.CommandSender sender,
                             final org.bukkit.command.Command cmd,
                             final String label, final String[] args) {
        if (!cmd.getName().equalsIgnoreCase("safezone")) return false;
        if (!sender.hasPermission("veumort.admin")) {
            sender.sendMessage("§cSem permissão.");
            return true;
        }

        ativa = !ativa;

        String estado = ativa ? "§aLIGADA" : "§cDESLIGADA";
        sender.sendMessage("§5[Véu] §7Zona Segura: " + estado);
        Bukkit.broadcastMessage("§8[§5Véu§8] §7A Zona Segura do centro foi " +
                (ativa ? "§aativada§7." : "§cdesativada§7."));

        // Som de feedback para todos
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.playSound(p.getLocation(),
                    ativa ? org.bukkit.Sound.BLOCK_BEACON_ACTIVATE
                            : org.bukkit.Sound.BLOCK_BEACON_DEACTIVATE,
                    1.0f, 1.0f);
        }
        return true;
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  Loop principal — empurra mobs pra fora + exibe partículas
    // ─────────────────────────────────────────────────────────────────────────

    private void iniciarLoop() {
        new BukkitRunnable() {
            int tick = 0;

            public void run() {
                if (!ativa) return;
                World world = Bukkit.getWorld(WORLD);
                if (world == null) return;

                // ── A cada tick: empurra mobs que entraram na zona ────────
                for (Entity entity : world.getNearbyEntities(
                        new Location(world, CENTER_X, 64, CENTER_Z),
                        RAIO + 5, 60, RAIO + 5)) {

                    if (!(entity instanceof Monster) && !(entity instanceof Breeze)) continue;
                    if (dentroDaZona(entity.getLocation())) {
                        empurrarParaFora((LivingEntity) entity);
                    }
                }

                // ── A cada 10 ticks (~0.5s): partículas no anel do chão ──
                if (tick % 10 == 0) {
                    exibirParticulasBorda(world);
                }

                // ── A cada 60 ticks (3s): partícula central sutil ────────
                if (tick % 60 == 0) {
                    exibirParticulasCentro(world);
                }

                // ── Notifica players que entram na zona ───────────────────
                if (tick % 20 == 0) {
                    for (Player player : world.getPlayers()) {
                        if (dentroDaZona(player.getLocation())) {
                            player.sendActionBar(Component.text(
                                    "§a✦ §7Você está na §aZona Segura §7— os mobs não podem entrar aqui."));
                        }
                    }
                }

                tick++;
                if (tick > 1200) tick = 0;
            }
        }.runTaskTimer((Plugin) plugin, 20L, 1L);
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  Empurra mob para fora da zona
    // ─────────────────────────────────────────────────────────────────────────

    private void empurrarParaFora(final LivingEntity mob) {
        Location mobLoc = mob.getLocation();

        // Vetor do centro até o mob
        double dx = mobLoc.getX() - CENTER_X;
        double dz = mobLoc.getZ() - CENTER_Z;
        double dist = Math.sqrt(dx * dx + dz * dz);

        if (dist < 0.1) {
            // Exatamente no centro — empurra em direção aleatória
            dx = (Math.random() - 0.5) * 2;
            dz = (Math.random() - 0.5) * 2;
            dist = 1.0;
        }

        // Normaliza e aplica velocidade de saída
        double force = 1.2;
        Vector vel = new Vector((dx / dist) * force, 0.3, (dz / dist) * force);
        mob.setVelocity(vel);

        // Teleporta direto pra borda se o mob for muito teimoso (já estava muito dentro)
        if (dist < RAIO * 0.5) {
            double safeX = CENTER_X + (dx / dist) * (RAIO + 3);
            double safeZ = CENTER_Z + (dz / dist) * (RAIO + 3);
            int safeY = mob.getWorld().getHighestBlockYAt((int) safeX, (int) safeZ);
            mob.teleport(new Location(mob.getWorld(), safeX, safeY + 1, safeZ));
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  Partículas no anel da borda (chão)
    // ─────────────────────────────────────────────────────────────────────────

    private void exibirParticulasBorda(final World world) {
        if (world.getPlayers().isEmpty()) return;

        // Cor verde suave para a zona segura
        Particle.DustOptions dustVerde = new Particle.DustOptions(Color.fromRGB(80, 220, 120), 1.0f);
        Particle.DustOptions dustBranco = new Particle.DustOptions(Color.fromRGB(200, 255, 210), 0.6f);

        int pontos = 64; // quantos pontos no círculo
        for (int i = 0; i < pontos; i++) {
            double angle = (2.0 * Math.PI * i) / pontos;
            double px = CENTER_X + RAIO * Math.cos(angle);
            double pz = CENTER_Z + RAIO * Math.sin(angle);

            // Coloca a partícula no bloco do chão nessa posição
            int groundY = world.getHighestBlockYAt((int) px, (int) pz);
            Location loc = new Location(world, px, groundY + 0.1, pz);

            // Partícula principal (verde)
            world.spawnParticle(Particle.DUST, loc, 1, 0, 0, 0, 0, dustVerde);

            // A cada 4 pontos, adiciona um brilho branco pulsante
            if (i % 4 == 0) {
                world.spawnParticle(Particle.DUST, loc.clone().add(0, 0.15, 0),
                        1, 0, 0, 0, 0, dustBranco);
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  Partículas centrais sutis (atmosfera)
    // ─────────────────────────────────────────────────────────────────────────

    private void exibirParticulasCentro(final World world) {
        if (world.getPlayers().isEmpty()) return;

        int groundY = world.getHighestBlockYAt(CENTER_X, CENTER_Z);
        Location centro = new Location(world, CENTER_X + 0.5, groundY + 0.5, CENTER_Z + 0.5);

        world.spawnParticle(Particle.HAPPY_VILLAGER, centro, 5, RAIO * 0.3, 1.5, RAIO * 0.3, 0);
        world.spawnParticle(Particle.GLOW, centro, 3, RAIO * 0.4, 0.5, RAIO * 0.4, 0.01);
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  Cancela dano a players dentro da zona
    // ─────────────────────────────────────────────────────────────────────────

    @EventHandler(priority = EventPriority.HIGH)
    public void onDamage(final EntityDamageByEntityEvent e) {
        if (!ativa) return;
        // Player sendo atacado dentro da zona segura
        if (!(e.getEntity() instanceof Player victim)) return;
        if (!victim.getWorld().getName().equals(WORLD)) return;
        if (!dentroDaZona(victim.getLocation())) return;

        e.setCancelled(true);

        // Empurra o atacante pra fora se for mob
        if (e.getDamager() instanceof LivingEntity attacker
                && (attacker instanceof Monster || attacker instanceof Breeze)) {
            empurrarParaFora(attacker);
        }

        // Avisa o player apenas uma vez por segmento de tempo (sem spam)
        victim.playSound(victim.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.6f, 1.2f);
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  Helper
    // ─────────────────────────────────────────────────────────────────────────

    public static boolean dentroDaZona(final Location loc) {
        if (loc.getWorld() == null) return false;
        if (!loc.getWorld().getName().equals(WORLD)) return false;
        double dx = loc.getX() - CENTER_X;
        double dz = loc.getZ() - CENTER_Z;
        return (dx * dx + dz * dz) <= (RAIO * RAIO);
    }
}