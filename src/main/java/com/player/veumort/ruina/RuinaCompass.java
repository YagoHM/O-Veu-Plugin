package com.player.veumort.ruina;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.CompassMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

public class RuinaCompass implements Listener {

    private static final int ALTAR_X = 500;
    private static final int ALTAR_Z = 0;

    private final JavaPlugin plugin;

    public RuinaCompass(JavaPlugin plugin) {
        this.plugin = plugin;
        iniciarLoop();
    }

    // ── Loop que atualiza a bússola a cada 2s para quem está segurando ────────
    // Necessário porque a Location do lodestone precisa de uma World instanciada.
    // A world "ruins" pode ser criada depois do item, então não dá pra fixar
    // a location na criação — atualizamos dinamicamente.

    private void iniciarLoop() {
        new BukkitRunnable() {
            @Override
            public void run() {
                World ruins = Bukkit.getWorld("ruins");
                if (ruins == null) return;

                for (Player player : ruins.getPlayers()) {
                    ItemStack mao = player.getInventory().getItemInMainHand();
                    ItemStack offhand = player.getInventory().getItemInOffHand();

                    atualizarBussola(mao, ruins);
                    atualizarBussola(offhand, ruins);
                }
            }
        }.runTaskTimer(plugin, 20L, 40L); // a cada 2 segundos
    }

    // ── Atualiza quando troca de slot também ─────────────────────────────────

    @EventHandler
    public void onSlotChange(PlayerItemHeldEvent e) {
        Player player = e.getPlayer();
        if (!player.getWorld().getName().equals("ruins")) return;

        World ruins = player.getWorld();

        // Lê o item do novo slot
        ItemStack proximo = player.getInventory().getItem(e.getNewSlot());
        atualizarBussola(proximo, ruins);
    }

    // ── Aplica CompassMeta com lodestone apontando pro altar ─────────────────

    private void atualizarBussola(ItemStack item, World ruins) {
        if (!isBussolaVeu(item)) return;

        CompassMeta meta = (CompassMeta) item.getItemMeta();

        // Pega Y real do topo do altar (ou usa altura fixa se não carregar)
        int y = ruins.getHighestBlockYAt(ALTAR_X, ALTAR_Z);

        Location alvo = new Location(ruins, ALTAR_X + 0.5, y, ALTAR_Z + 0.5);

        // setLodestoneTracked(false) = aponta pro local SEM precisar de um
        // bloco lodestone físico no mundo
        meta.setLodestone(alvo);
        meta.setLodestoneTracked(false);

        item.setItemMeta(meta);
    }

    // ── Verifica se é a Bússola do Véu ───────────────────────────────────────

    public static boolean isBussolaVeu(ItemStack item) {
        if (item == null) return false;
        if (item.getType() != Material.COMPASS) return false;
        if (!item.hasItemMeta()) return false;
        if (!(item.getItemMeta() instanceof CompassMeta meta)) return false;
        return meta.hasCustomModelData() && meta.getCustomModelData() == 9001;
    }

    // ── Cria a bússola já com lodestone configurado ───────────────────────────
    // Chamado pelo RuinaEscape ao dar o item ao player.

    public static ItemStack criar(World ruins) {
        ItemStack item = new ItemStack(Material.COMPASS);
        CompassMeta meta = (CompassMeta) item.getItemMeta();

        meta.setDisplayName("§5§lBússola da Ruína");
        meta.setLore(java.util.List.of(
                "§8Aponta em direção ao §Ilusório§8.",
                "",
                "§7Siga o ponteiro para encontrar a saída.",
                "§5✦ Item da Ruína"
        ));
        meta.setCustomModelData(9001);

        // Define lodestone já na criação se a world estiver disponível
        if (ruins != null) {
            int y = ruins.getHighestBlockYAt(ALTAR_X, ALTAR_Z);
            meta.setLodestone(new Location(ruins, ALTAR_X + 0.5, y, ALTAR_Z + 0.5));
            meta.setLodestoneTracked(false);
        }

        item.setItemMeta(meta);
        return item;
    }
}