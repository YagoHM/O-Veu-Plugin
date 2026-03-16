package com.player.veumort.ruina;

import com.player.veumort.ruina.mobs.RuinaMobs;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;

/**
 * Gerencia o Trial Spawner customizado da Ruína:
 * — Mobs spawnam ao jogador se aproximar (ProximitySpawner)
 * — Mobs mortos dropam Trial Key (normal) com chance, Ominous Key raramente
 * — Vault e Ominous Vault funcionam com as keys respectivas
 */
public class TrialChamberListener implements Listener {

    private final JavaPlugin plugin;
    private final Random rng = new Random();

    // Rastreia quais Trial Spawners já foram ativados (por localização)
    private final Set<String> spawnersAtivados = new HashSet<>();
    // Rastreia quais mobs foram gerados pelo Trial Spawner (para dar a key no drop)
    private final Set<UUID> mobsDoTrial = new HashSet<>();

    public TrialChamberListener(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Ao se aproximar de um Trial Spawner: spawna mobs corrompidos
    // ─────────────────────────────────────────────────────────────────────────

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent e) {
        // Só processa se mudou de bloco
        if (e.getFrom().getBlockX() == e.getTo().getBlockX()
                && e.getFrom().getBlockZ() == e.getTo().getBlockZ()) return;

        Player player = e.getPlayer();
        if (!player.getWorld().getName().equals("ruins")) return;

        Location loc = player.getLocation();
        World world = loc.getWorld();

        // Varre blocos próximos (raio 12) em busca de Trial Spawner
        for (int dx = -12; dx <= 12; dx += 3) {
            for (int dy = -3; dy <= 3; dy++) {
                for (int dz = -12; dz <= 12; dz += 3) {
                    Block b = world.getBlockAt(
                            loc.getBlockX() + dx,
                            loc.getBlockY() + dy,
                            loc.getBlockZ() + dz
                    );
                    if (b.getType() != Material.TRIAL_SPAWNER) continue;

                    String key = b.getX() + "," + b.getY() + "," + b.getZ();
                    if (spawnersAtivados.contains(key)) continue;

                    // Ativa o spawner: spawna 3-5 mobs ao redor
                    spawnersAtivados.add(key);
                    ativarSpawner(world, b.getX(), b.getY(), b.getZ());

                    // Reseta após 5 minutos para poder reativar
                    Bukkit.getScheduler().runTaskLater(plugin, () ->
                            spawnersAtivados.remove(key), 20L * 300);
                }
            }
        }
    }

    private void ativarSpawner(World world, int x, int y, int z) {
        // Efeitos visuais no spawner
        world.spawnParticle(Particle.SOUL, x + 0.5, y + 1.5, z + 0.5, 30, 0.5, 0.5, 0.5, 0.05);
        world.playSound(new Location(world, x, y, z), Sound.BLOCK_TRIAL_SPAWNER_SPAWN_MOB, 1.5f, 0.8f);

        int count = 3 + rng.nextInt(3); // 3-5 mobs
        for (int i = 0; i < count; i++) {
            double ox = (rng.nextDouble() - 0.5) * 8;
            double oz = (rng.nextDouble() - 0.5) * 8;
            Location spawnLoc = new Location(world, x + ox, y + 1, z + oz);

            // Tipo de mob: mistura de mobs da Ruína
            EntityType tipo = switch (rng.nextInt(6)) {
                case 0 -> EntityType.BREEZE;
                case 1 -> EntityType.WITHER_SKELETON;
                case 2 -> EntityType.STRAY;
                case 3 -> EntityType.HUSK;
                case 4 -> EntityType.BOGGED;
                default -> EntityType.SKELETON;
            };

            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                try {
                    LivingEntity mob = (LivingEntity) world.spawnEntity(spawnLoc, tipo);
                    RuinaMobs.aplicarCustomizacao(mob);
                    mob.setRemoveWhenFarAway(false); // persiste até morrer
                    mobsDoTrial.add(mob.getUniqueId());

                    // Partículas de spawn individuais
                    world.spawnParticle(Particle.SOUL_FIRE_FLAME,
                            mob.getLocation().add(0, 1, 0), 15, 0.3, 0.5, 0.3, 0.05);
                } catch (Exception ignored) {}
            }, (long)(i * 10 + rng.nextInt(5)));
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Ao morrer: mobs do Trial dropam Trial Key
    // ─────────────────────────────────────────────────────────────────────────

    @EventHandler
    public void onEntityDeath(EntityDeathEvent e) {
        LivingEntity entity = e.getEntity();
        if (!mobsDoTrial.contains(entity.getUniqueId())) return;
        mobsDoTrial.remove(entity.getUniqueId());

        // Drop da Trial Key normal — 40%
        if (rng.nextInt(10) < 4) {
            e.getDrops().add(RuinaLoot.trialKey(false));
        }

        // Drop da Ominous Trial Key — 8%
        if (rng.nextInt(12) == 0) {
            e.getDrops().add(RuinaLoot.trialKey(true));
        }
    }
}