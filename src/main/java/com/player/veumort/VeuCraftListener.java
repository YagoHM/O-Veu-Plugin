package com.player.veumort;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class VeuCraftListener implements Listener {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private final NamespacedKey stampKey;

    public VeuCraftListener(JavaPlugin plugin) {
        this.stampKey = new NamespacedKey(plugin, "veu_stamped");
    }

    // ── Item dropado no chão e pego pelo player ───────────────────────────────

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent e) {
        if (!(e.getEntity() instanceof Player player)) return;
        ItemStack item = e.getItem().getItemStack();
        stamparSeVeuItem(item, player);
    }

    // ── Item clicado de um baú ou inventário ──────────────────────────────────

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player player)) return;
        if (e.getCurrentItem() == null) return;

        ItemStack item = e.getCurrentItem();
        stamparSeVeuItem(item, player);
    }

    // ── Lógica de stamp ───────────────────────────────────────────────────────

    private void stamparSeVeuItem(ItemStack item, Player player) {
        if (item == null || !item.hasItemMeta()) return;

        ItemMeta meta = item.getItemMeta();

        // Só itens do Véu (customModelData = 9001)
        if (!meta.hasCustomModelData() || meta.getCustomModelData() != 9001) return;

        // Já foi stampado → não stampa de novo
        if (meta.getPersistentDataContainer().has(stampKey, PersistentDataType.BYTE)) return;

        String data = LocalDate.now().format(FMT);
        String nome = player.getName();

        List<Component> lore = meta.lore() != null
                ? new ArrayList<>(meta.lore())
                : new ArrayList<>();

        // Adiciona separador + linha de origem
        lore.add(Component.empty());
        lore.add(
                Component.text("Obtido na Ruína por ", NamedTextColor.DARK_GRAY)
                        .decoration(TextDecoration.ITALIC, true)
                        .append(Component.text(nome, NamedTextColor.GRAY)
                                .decoration(TextDecoration.ITALIC, true))
        );
        lore.add(
                Component.text(data, NamedTextColor.DARK_GRAY)
                        .decoration(TextDecoration.ITALIC, true)
        );

        meta.lore(lore);

        // Marca como stampado para não repetir
        meta.getPersistentDataContainer().set(stampKey, PersistentDataType.BYTE, (byte) 1);

        item.setItemMeta(meta);
    }
}