package com.player.veumort;

import com.player.veumort.ruina.DeathInsurance;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.EnderDragon;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.player.PlayerBedEnterEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

public class LimboListener implements Listener {

    private static final String RUINS = "ruins";
    private final JavaPlugin plugin;

    public LimboListener(final JavaPlugin plugin) {
        this.plugin = plugin;
    }

    // ── Cai no void dentro da Ruína → mata o player ───────────────────────
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerMove(final PlayerMoveEvent e) {
        final Player player = e.getPlayer();
        if (!player.getWorld().getName().equals(RUINS)) return;
        if (player.getGameMode() == GameMode.CREATIVE ||
                player.getGameMode() == GameMode.SPECTATOR) return;
        if (player.getLocation().getY() < 0.0) {
            player.setHealth(0.0);
        }
    }

    // ── Morte por mob/ambiente na Ruína ────────────────────────────────────
    @EventHandler
    public void onPlayerDeath(final PlayerDeathEvent e) {
        final Player player = e.getEntity();
        if (!player.getWorld().getName().equals(RUINS)) return;
        if (player.getKiller() != null) return;

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_WITHER_DEATH, 1.0f, 0.5f);
        player.getWorld().spawnParticle(Particle.SOUL, player.getLocation(), 30, 1.0, 2.0, 1.0, 0.1);
        player.sendMessage("\u00a78A Ru\u00edna te consumiu... mas o V\u00e9u te mant\u00e9m aqui.");

        DeathInsurance.consumirSeguro(player);

        e.setKeepInventory(false);
        e.getDrops().removeIf(item -> {
            if (item == null) return true;
            if (item.hasItemMeta() && item.getItemMeta().hasCustomModelData()) {
                final int cmd = item.getItemMeta().getCustomModelData();
                if (cmd >= 9001 && cmd <= 9004) {
                    player.getInventory().addItem(item);
                    return true;
                }
            }
            return false;
        });
        e.setDroppedExp(0);
    }

    // ── Respawn depois de morte por mob na Ruína ───────────────────────────
    @EventHandler
    public void onRespawn(final PlayerRespawnEvent e) {
        final Player player = e.getPlayer();
        if (player.getKiller() != null) return;

        final var deathLoc = player.getLastDeathLocation();
        if (deathLoc == null || deathLoc.getWorld() == null) return;
        if (!deathLoc.getWorld().getName().equals(RUINS)) return;

        final World ruins = Bukkit.getWorld(RUINS);
        if (ruins == null) return;

        e.setRespawnLocation(new Location(ruins, 0.5, 65.0, 0.5));
        player.sendMessage("\u00a78O V\u00e9u te mant\u00e9m preso...");
        org.bukkit.Bukkit.getScheduler().runTaskLater((Plugin) plugin, () -> {
            DeathInsurance.devolverItensSalvos(player);
        }, 5L);
    }

    // ── BLOQUEIA dormir na Ruína — evita bug do ciclo dia/noite ───────────
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onBedEnter(final PlayerBedEnterEvent e) {
        if (!e.getPlayer().getWorld().getName().equals(RUINS)) return;
        e.setCancelled(true);
        e.getPlayer().sendMessage("\u00a78O V\u00e9u n\u00e3o tem descanso.");
    }

    // ── Bloqueia spawn de EnderDragon na Ruína ────────────────────────────
    @EventHandler
    public void onDragonSpawn(final CreatureSpawnEvent e) {
        if (!(e.getEntity() instanceof EnderDragon)) return;
        if (!e.getEntity().getWorld().getName().equals(RUINS)) return;
        e.setCancelled(true);
    }

    // ── Queda na Ruína não causa dano de queda ────────────────────────────
    @EventHandler
    public void onRuinsDamage(final EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player player)) return;
        if (!player.getWorld().getName().equals(RUINS)) return;
        if (e.getCause() == EntityDamageEvent.DamageCause.FALL) {
            e.setCancelled(true);
        }
    }

    // ── Bloqueia renomear mace no bigorna ─────────────────────────────────
    @EventHandler
    public void onAnvilRename(final PrepareAnvilEvent e) {
        final AnvilInventory inv = e.getInventory();
        final ItemStack item = inv.getItem(0);
        if (item == null || !item.hasItemMeta()) return;
        final int cmd = item.getItemMeta().getCustomModelData();
        if (cmd >= 9001 && cmd <= 9004) {
            String renameText = inv.getRenameText();
            if (renameText != null && !renameText.isEmpty()) {
                e.setResult(null);
            }
        }
    }
}