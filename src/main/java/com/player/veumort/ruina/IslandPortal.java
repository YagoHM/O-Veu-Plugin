package com.player.veumort.ruina;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;

/**
 * ── Portais de Ilha ────────────────────────────────────────────────────────
 *
 * Portais são gerados automaticamente nas ilhas pelo RuinaPopulator (25%).
 *
 * Estrutura física gerada:
 *   - CRYING_OBSIDIAN no chão  ← player clica aqui
 *   - SOUL_LANTERN em cima     ← visual
 *
 * Uso: botão direito no CRYING_OBSIDIAN registrado
 *   → delay 3s → teleporta para o portal mais próximo
 *
 * Cooldown: 30s por player.
 * Cancela se o player se mover durante os 3s.
 */
public class IslandPortal implements Listener {

    private static final String WORLD       = "ruins";
    private static final long   COOLDOWN_MS = 30_000L;

    /** 1 em CHANCE ilhas populadas recebe portal. */
    public static final int CHANCE_PORTAL = 4;

    // Lista de localizações dos blocos de portal (Crying Obsidian)
    private static final List<Location> portais     = new ArrayList<>();
    private static final Map<UUID, Long> cooldowns   = new HashMap<>();
    private static final Set<UUID>       teleportando = new HashSet<>();

    private final JavaPlugin plugin;

    public IslandPortal(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    // ── Chamado pelo RuinaPopulator ao gerar a ilha ───────────────────────────

    public static void registrar(Location loc) {
        for (Location ex : portais) {
            if (ex.getWorld() != null && ex.getWorld().equals(loc.getWorld())
                    && ex.distance(loc) < 10) return; // já tem um perto
        }
        portais.add(loc.clone());
    }

    // ── Limpa ao resetar a ruína ──────────────────────────────────────────────

    public static void limpar() {
        portais.clear();
        cooldowns.clear();
        teleportando.clear();
    }

    // ── Botão direito no Crying Obsidian ──────────────────────────────────────

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        Player player = e.getPlayer();
        if (!player.getWorld().getName().equals(WORLD)) return;

        Block block = e.getClickedBlock();
        if (block == null || block.getType() != Material.CRYING_OBSIDIAN) return;
        if (!isRegistrado(block.getLocation())) return;

        e.setCancelled(true);
        tentarUsar(player, block.getLocation());
    }

    // ── Lógica de uso ─────────────────────────────────────────────────────────

    private void tentarUsar(Player player, Location origem) {
        if (teleportando.contains(player.getUniqueId())) {
            player.sendActionBar(Component.text("Portal já ativo...", NamedTextColor.GRAY));
            return;
        }

        // Cooldown
        Long ult = cooldowns.get(player.getUniqueId());
        if (ult != null) {
            long restante = (COOLDOWN_MS - (System.currentTimeMillis() - ult)) / 1000;
            if (restante > 0) {
                player.sendMessage("§8[Portal] §7Recarga: §c" + restante + "s");
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.5f);
                return;
            }
        }

        // Portal de destino mais próximo
        Location destino = getPortalMaisProximo(origem, player.getWorld());
        if (destino == null) {
            player.sendMessage("§8[Portal] §7Nenhum outro portal disponível.");
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.5f);
            return;
        }

        Location chegada = destino.clone().add(0.5, 1, 0.5);

        teleportando.add(player.getUniqueId());
        player.sendTitle("§5Portal", "§8Não se mova...", 5, 70, 10);
        player.playSound(player.getLocation(), Sound.BLOCK_END_PORTAL_SPAWN, 1.5f, 0.5f);

        Location posInicial = player.getLocation().clone();

        new BukkitRunnable() {
            int ticks = 0;

            @Override
            public void run() {
                if (!player.isOnline() || !player.getWorld().getName().equals(WORLD)) {
                    teleportando.remove(player.getUniqueId());
                    cancel();
                    return;
                }

                // Cancela se moveu
                if (player.getLocation().distanceSquared(posInicial) > 2.25) {
                    teleportando.remove(player.getUniqueId());
                    player.sendMessage("§c[Portal] §7Cancelado — você se moveu.");
                    player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.3f);
                    cancel();
                    return;
                }

                // Partículas
                player.getWorld().spawnParticle(Particle.PORTAL,
                        player.getLocation().clone().add(0, 1, 0),
                        6, 0.3, 0.5, 0.3, 0.12);

                // Contagem regressiva a cada segundo
                int seg = 3 - (ticks / 20);
                if (ticks % 20 == 0 && seg > 0) {
                    player.sendActionBar(Component.text(
                            "§5✦ " + seg + "s §7para o portal..."));
                    player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME,
                            0.7f, 0.6f + (ticks / 20f) * 0.2f);
                }

                // Teleporta após 3s (60 ticks)
                if (ticks >= 60) {
                    teleportando.remove(player.getUniqueId());
                    cooldowns.put(player.getUniqueId(), System.currentTimeMillis());
                    cancel();

                    player.getWorld().spawnParticle(Particle.PORTAL,
                            player.getLocation().clone().add(0, 1, 0),
                            20, 0.4, 0.8, 0.4, 0.2);
                    player.getWorld().playSound(player.getLocation(),
                            Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 0.7f);

                    player.teleport(chegada);

                    player.getWorld().spawnParticle(Particle.PORTAL,
                            chegada, 20, 0.4, 0.8, 0.4, 0.2);
                    player.getWorld().playSound(chegada,
                            Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.3f);

                    player.sendActionBar(Component.text("§5✦ §7Transportado."));
                }

                ticks++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private boolean isRegistrado(Location loc) {
        for (Location p : portais) {
            if (p.getWorld() != null && p.getWorld().equals(loc.getWorld())
                    && p.getBlockX() == loc.getBlockX()
                    && p.getBlockY() == loc.getBlockY()
                    && p.getBlockZ() == loc.getBlockZ()) return true;
        }
        return false;
    }

    private Location getPortalMaisProximo(Location origem, World world) {
        Location melhor = null;
        double melhorDist = Double.MAX_VALUE;
        for (Location p : portais) {
            if (p.getWorld() == null || !p.getWorld().equals(world)) continue;
            if (p.distance(origem) < 5) continue; // exclui o próprio portal
            double dist = p.distance(origem);
            if (dist < melhorDist) {
                melhorDist = dist;
                melhor = p;
            }
        }
        return melhor;
    }

    public static List<Location> getPortais() {
        return Collections.unmodifiableList(portais);
    }
}