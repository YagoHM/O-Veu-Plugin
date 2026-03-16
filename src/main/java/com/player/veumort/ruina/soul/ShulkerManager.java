package com.player.veumort.ruina.soul;

import com.player.veumort.VeuItems;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

/**
 * Shulker Box na Ruína:
 * - NÃO pode ser crafteada normalmente.
 * - Obtida via "Fragmentação de Essência": combinar 16 Shards da Essência
 *   numa crafting table especial (a do spawn da Ruína).
 * - A shulker obtida é roxa (tema da Ruína).
 *
 * Além disso, controla:
 * - Itens roxos (Purple tier) que caem de mobs com baixa chance.
 */
public class ShulkerManager implements Listener {

    private final JavaPlugin plugin;

    public ShulkerManager(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    // ── Bloqueia craft normal de shulker box ──────────────────────────────────

    @EventHandler
    public void onCraft(CraftItemEvent e) {
        ItemStack result = e.getRecipe().getResult();
        if (result.getType().name().contains("SHULKER_BOX")) {
            if (!(e.getWhoClicked() instanceof Player player)) return;
            e.setCancelled(true);
            player.sendMessage("§8Shulker Boxes não podem ser forjadas normalmente.");
            player.sendMessage("§8Procure a mesa de crafting especial nas §5Ruínas§8.");
        }
    }

    // ── Craft especial via crafting table do spawn ────────────────────────────
    // Detectado quando o player usa a crafting table do altar da Ruína
    // O craft usa 16 Shards da Essência

    @EventHandler
    public void onSpecialCraft(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (e.getClickedBlock() == null) return;
        if (e.getClickedBlock().getType() != Material.CRAFTING_TABLE) return;

        Player player = e.getPlayer();

        // Só funciona dentro da Ruína
        if (!player.getWorld().getName().equals("ruins")) return;

        // Verifica se está snekando e segurando um shard (shift+clique = "inspecionar receita")
        if (!player.isSneaking()) return;
        if (!isShard(player.getInventory().getItemInMainHand())) return;

        e.setCancelled(true);

        int shards = contarShards(player);
        if (shards < 16) {
            player.sendMessage("§5❖ §lFragmentar Essência §8— §7Shulker Box da Ruína");
            player.sendMessage("  §5• §f16x Shard da Essência §7(você tem: §f" + shards + "§7)");
            player.sendMessage("  §8Segure um Shard e use §5Shift + Clique§8 na crafting table.");
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.5f);
            return;
        }

        removerShards(player, 16);

        ItemStack shulker = criarShulker();
        player.getInventory().addItem(shulker);

        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 0.8f);
        player.sendTitle("§5Shulker da Essência", "§8Forjada com fragmentos...", 5, 50, 10);
        player.getWorld().spawnParticle(Particle.WITCH,
                player.getLocation().add(0, 1, 0), 20, 0.5, 0.5, 0.5, 0.1);
    }

    // ── Cria a Shulker Box roxa customizada ───────────────────────────────────

    public static ItemStack criarShulker() {
        ItemStack item = new ItemStack(Material.PURPLE_SHULKER_BOX);
        ItemMeta meta = item.getItemMeta();

        meta.displayName(
                Component.text("Shulker ", NamedTextColor.DARK_PURPLE)
                        .decoration(TextDecoration.BOLD, true)
                        .append(Component.text("da Essência", NamedTextColor.LIGHT_PURPLE)
                                .decoration(TextDecoration.BOLD, false))
        );

        meta.lore(List.of(
                Component.empty(),
                Component.text("Forjada com fragmentos de almas.", NamedTextColor.DARK_GRAY)
                        .decoration(TextDecoration.ITALIC, true),
                Component.text("Carrega memórias de quem já não existe.", NamedTextColor.DARK_GRAY)
                        .decoration(TextDecoration.ITALIC, true),
                Component.empty(),
                Component.text("✦ Item da Ruína", NamedTextColor.DARK_PURPLE)
                        .decoration(TextDecoration.ITALIC, false)
        ));

        meta.setCustomModelData(9001);
        item.setItemMeta(meta);
        return item;
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private boolean isShard(ItemStack item) {
        if (item == null || item.getType() != Material.ECHO_SHARD) return false;
        if (!item.hasItemMeta()) return false;
        ItemMeta meta = item.getItemMeta();
        if (!meta.hasCustomModelData() || meta.getCustomModelData() != 9001) return false;
        if (meta.displayName() == null) return false;
        String nome = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
                .plainText().serialize(meta.displayName());
        return nome.contains("Ess");
    }

    private int contarShards(Player player) {
        int count = 0;
        for (ItemStack item : player.getInventory().getContents())
            if (isShard(item)) count += item.getAmount();
        return count;
    }

    private void removerShards(Player player, int amount) {
        int restante = amount;
        for (ItemStack item : player.getInventory().getContents()) {
            if (restante <= 0) break;
            if (!isShard(item)) continue;
            if (item.getAmount() <= restante) { restante -= item.getAmount(); item.setAmount(0); }
            else { item.setAmount(item.getAmount() - restante); restante = 0; }
        }
    }
}