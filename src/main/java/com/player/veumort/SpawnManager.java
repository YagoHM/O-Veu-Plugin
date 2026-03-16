package com.player.veumort;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

/**
 * Gerencia dois contextos de spawn completamente separados:
 *
 *  - Spawn da Ruína   → só usado quando o player morre DENTRO de "ruins"
 *  - Spawn do Overworld → o spawn real do player fora da Ruína (cama, ponto de spawn)
 *
 * Quando o player SAI da Ruína, o spawn da Ruína é descartado.
 * Quando o player morre no Overworld, ele vai para o spawn do Overworld, nunca para a Ruína.
 */
public class SpawnManager implements Listener {

    private static final String RUINS = "ruins";

    // ── Chaves PDC ────────────────────────────────────────────────────────
    // Spawn do overworld salvo antes de entrar na ruína
    private final NamespacedKey KEY_OW_WORLD;
    private final NamespacedKey KEY_OW_X;
    private final NamespacedKey KEY_OW_Y;
    private final NamespacedKey KEY_OW_Z;

    private final JavaPlugin plugin;

    public SpawnManager(final JavaPlugin plugin) {
        this.plugin = plugin;
        KEY_OW_WORLD = new NamespacedKey(plugin, "ow_spawn_world");
        KEY_OW_X     = new NamespacedKey(plugin, "ow_spawn_x");
        KEY_OW_Y     = new NamespacedKey(plugin, "ow_spawn_y");
        KEY_OW_Z     = new NamespacedKey(plugin, "ow_spawn_z");
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  Ao entrar na Ruína — salva spawn do overworld, limpa bed spawn
    // ─────────────────────────────────────────────────────────────────────────

    @EventHandler
    public void onWorldChange(final PlayerChangedWorldEvent e) {
        final Player player = e.getPlayer();
        final String from = e.getFrom().getName();
        final String to   = player.getWorld().getName();

        if (!from.equals(RUINS) && to.equals(RUINS)) {
            // ── Entrando na Ruína ─────────────────────────────────────────
            // Salva o spawn atual do overworld no PDC
            salvarSpawnOverworld(player, e.getFrom());

            // Limpa o bed spawn para que a Ruína use apenas o spawn central
            // (os listeners da Ruína já redirecionam o respawn internamente)
            player.setBedSpawnLocation(null, true);

        } else if (from.equals(RUINS) && !to.equals(RUINS)) {
            // ── Saindo da Ruína ───────────────────────────────────────────
            // Limpa qualquer bed spawn que tenha sido setado dentro da Ruína
            player.setBedSpawnLocation(null, true);

            // Restaura o spawn do overworld salvo (se tiver)
            Location owSpawn = carregarSpawnOverworld(player);
            if (owSpawn != null) {
                player.setBedSpawnLocation(owSpawn, true);
            }
            // Limpa o PDC — não precisa mais guardar
            limparSpawnOverworld(player);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  No join — limpa bed spawn se apontar pra Ruína (segurança extra)
    // ─────────────────────────────────────────────────────────────────────────

    @EventHandler
    public void onJoin(final PlayerJoinEvent e) {
        final Player player = e.getPlayer();

        // Se o player está no overworld e o bed spawn aponta pra Ruína, limpa
        new BukkitRunnable() {
            public void run() {
                if (!player.isOnline()) return;
                if (player.getWorld().getName().equals(RUINS)) return;

                Location bed = player.getBedSpawnLocation();
                if (bed != null && bed.getWorld() != null
                        && bed.getWorld().getName().equals(RUINS)) {
                    player.setBedSpawnLocation(null, true);
                    // Tenta restaurar o overworld spawn salvo
                    Location owSpawn = carregarSpawnOverworld(player);
                    if (owSpawn != null) {
                        player.setBedSpawnLocation(owSpawn, true);
                        limparSpawnOverworld(player);
                    }
                }
            }
        }.runTaskLater((Plugin) plugin, 10L);
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  PDC helpers
    // ─────────────────────────────────────────────────────────────────────────

    private void salvarSpawnOverworld(final Player player, final World fromWorld) {
        // Usa o bed spawn atual se tiver; senão usa o spawn do mundo de origem
        Location spawn = player.getBedSpawnLocation();

        // Só salva se o spawn for do mundo de origem (overworld), não da Ruína
        if (spawn == null || spawn.getWorld() == null
                || spawn.getWorld().getName().equals(RUINS)) {
            spawn = fromWorld.getSpawnLocation();
        }

        var pdc = player.getPersistentDataContainer();
        pdc.set(KEY_OW_WORLD, PersistentDataType.STRING, spawn.getWorld().getName());
        pdc.set(KEY_OW_X,     PersistentDataType.DOUBLE,  spawn.getX());
        pdc.set(KEY_OW_Y,     PersistentDataType.DOUBLE,  spawn.getY());
        pdc.set(KEY_OW_Z,     PersistentDataType.DOUBLE,  spawn.getZ());
    }

    private Location carregarSpawnOverworld(final Player player) {
        var pdc = player.getPersistentDataContainer();
        if (!pdc.has(KEY_OW_WORLD, PersistentDataType.STRING)) return null;

        String worldName = pdc.get(KEY_OW_WORLD, PersistentDataType.STRING);
        Double x = pdc.get(KEY_OW_X, PersistentDataType.DOUBLE);
        Double y = pdc.get(KEY_OW_Y, PersistentDataType.DOUBLE);
        Double z = pdc.get(KEY_OW_Z, PersistentDataType.DOUBLE);

        if (worldName == null || x == null || y == null || z == null) return null;

        World world = Bukkit.getWorld(worldName);
        if (world == null) return null;

        return new Location(world, x, y, z);
    }

    private void limparSpawnOverworld(final Player player) {
        var pdc = player.getPersistentDataContainer();
        pdc.remove(KEY_OW_WORLD);
        pdc.remove(KEY_OW_X);
        pdc.remove(KEY_OW_Y);
        pdc.remove(KEY_OW_Z);
    }
}