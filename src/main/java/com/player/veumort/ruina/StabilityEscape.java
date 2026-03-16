package com.player.veumort.ruina;

import com.player.veumort.ruina.soul.PurpleItems;
import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;

/**
 * Matar 2 players DIFERENTES na Ruína garante a estabilidade do Véu
 * e liberta o assassino imediatamente, com recompensa aleatória.
 */
public class StabilityEscape implements Listener {

    private static final String WORLD = "ruins";

    private final JavaPlugin plugin;
    // killer UUID → conjunto de vítimas únicas mortas na Ruína
    private final Map<UUID, Set<UUID>> matouNaRuina = new HashMap<>();
    // players já em processo de saída (evita acionamento duplo)
    private final Set<UUID> saindoEstabilidade = new HashSet<>();

    public StabilityEscape(final JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onPlayerDeath(final PlayerDeathEvent e) {
        Player victim = e.getEntity();

        // Só conta dentro da Ruína
        if (!victim.getWorld().getName().equals(WORLD)) return;

        Player killer = victim.getKiller();
        if (killer == null) return;
        // Suicídio não conta
        if (killer.getUniqueId().equals(victim.getUniqueId())) return;
        // Killer também deve estar na Ruína
        if (!killer.getWorld().getName().equals(WORLD)) return;
        // Não processar quem já está saindo
        if (saindoEstabilidade.contains(killer.getUniqueId())) return;

        Set<UUID> mortos = matouNaRuina.computeIfAbsent(
                killer.getUniqueId(), k -> new HashSet<>());
        mortos.add(victim.getUniqueId());

        // Feedback de progresso ao killer
        int falta = 2 - mortos.size();
        if (falta > 0) {
            killer.sendMessage("§8[§5Véu§8] §7O Véu sentiu o ceifamento. " +
                    "§5Mais " + falta + " §7alma(s) para a estabilidade.");
        } else {
            // Condição cumprida
            matouNaRuina.remove(killer.getUniqueId());
            executarSaidaEstabilidade(killer);
        }
    }

    private void executarSaidaEstabilidade(final Player player) {
        saindoEstabilidade.add(player.getUniqueId());

        // ── Recompensa aleatória — item roxo da Ruína ─────────────────────
        Random r = new Random();
        ItemStack recompensa = PurpleItems.randomDrop(r);
        Map<Integer, ItemStack> sobrou = player.getInventory().addItem(recompensa);
        for (ItemStack resto : sobrou.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), resto);
        }

        // ── Mensagem para o próprio player ───────────────────────────────
        player.sendTitle(
                "§5✦ Estabilidade Garantida",
                "§8O Véu reconhece seu papel.",
                10, 80, 20
        );
        player.sendMessage("");
        player.sendMessage("§5✦ §fO Véu reconhece seu papel na manutenção da estabilidade.");
        player.sendMessage("§7Como recompensa por garantir a estabilidade, você foi liberto.");
        player.sendMessage("");

        // ── Sons e partículas ────────────────────────────────────────────
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 2.0f, 0.8f);
        player.playSound(player.getLocation(), Sound.ENTITY_WITHER_DEATH, 0.6f, 1.5f);
        player.getWorld().spawnParticle(Particle.SOUL,
                player.getLocation().add(0, 1, 0), 40, 0.6, 1.2, 0.6, 0.05);
        player.getWorld().spawnParticle(Particle.PORTAL,
                player.getLocation().add(0, 1, 0), 60, 0.6, 1.2, 0.6, 0.3);

        // ── Broadcast global ─────────────────────────────────────────────
        String broadcast = "§8[§5Véu§8] §f" + player.getName()
                + " §7saiu das Ruínas — e garantiu a §5estabilidade do Véu§7.";
        Bukkit.broadcastMessage(broadcast);
        for (Player online : Bukkit.getOnlinePlayers()) {
            online.playSound(online.getLocation(),
                    Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.5f, 0.7f);
        }

        // ── Notificação para quem está na Ruína ───────────────────────────
        World ruins = Bukkit.getWorld(WORLD);
        if (ruins != null) {
            for (Player outro : ruins.getPlayers()) {
                if (outro.getUniqueId().equals(player.getUniqueId())) continue;
                outro.sendTitle(
                        "§f" + player.getName() + " saiu",
                        "§8O Véu foi estabilizado.",
                        10, 70, 20
                );
                outro.playSound(outro.getLocation(),
                        Sound.BLOCK_END_PORTAL_SPAWN, 0.8f, 1.4f);
            }
        }

        // ── Teleporte após pequena animação (3s) ─────────────────────────
        new BukkitRunnable() {
            int tick = 0;
            public void run() {
                if (!player.isOnline()) { saindoEstabilidade.remove(player.getUniqueId()); cancel(); return; }

                // Animação de partículas em espiral durante a espera
                double ang = tick * 0.3;
                double rad = 1.2 - tick * 0.02;
                if (rad > 0) {
                    player.getWorld().spawnParticle(Particle.SOUL,
                            player.getLocation().add(rad * Math.cos(ang), 1.0, rad * Math.sin(ang)),
                            2, 0.05, 0.1, 0.05, 0.01);
                }

                if (tick == 30) { // ~1.5s — aviso
                    player.sendActionBar(
                            net.kyori.adventure.text.Component.text("§5§lO Véu te liberta..."));
                }

                if (tick >= 60) { // 3s — teleporta
                    cancel();
                    saindoEstabilidade.remove(player.getUniqueId());
                    if (!player.isOnline()) return;

                    World overworld = Bukkit.getWorlds().get(0);
                    player.teleport(overworld.getSpawnLocation());
                    player.playSound(player.getLocation(), Sound.BLOCK_END_PORTAL_SPAWN, 1.5f, 1.2f);
                    player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 2.0f, 1.0f);
                    player.sendTitle(
                            "§f✦ Liberto",
                            "§8O Véu te deixou ir.",
                            20, 80, 20
                    );
                }
                tick++;
            }
        }.runTaskTimer((Plugin) plugin, 0L, 1L);
    }
}