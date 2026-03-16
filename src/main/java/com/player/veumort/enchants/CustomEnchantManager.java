package com.player.veumort.enchants;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;

public class CustomEnchantManager {

    private static JavaPlugin plugin;

    public static void init(JavaPlugin p) {
        plugin = p;
    }

    // ── Chave PDC por encantamento ────────────────────────────────────────────

    public static NamespacedKey keyFor(CustomEnchant enchant) {
        return new NamespacedKey(plugin, enchant.getPdcKey());
    }

    // ── Adicionar encantamento ────────────────────────────────────────────────

    public static void addEnchant(ItemStack item, CustomEnchant enchant, int level) {
        if (item == null || !item.hasItemMeta()) return;
        if (level < 1 || level > enchant.getMaxLevel()) return;

        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(keyFor(enchant), PersistentDataType.INTEGER, level);
        atualizarLore(meta);
        item.setItemMeta(meta);
    }

    // ── Consultar nível ───────────────────────────────────────────────────────

    public static int getLevel(ItemStack item, CustomEnchant enchant) {
        if (item == null || !item.hasItemMeta()) return 0;
        PersistentDataContainer pdc = item.getItemMeta().getPersistentDataContainer();
        Integer val = pdc.get(keyFor(enchant), PersistentDataType.INTEGER);
        return val != null ? val : 0;
    }

    public static boolean hasEnchant(ItemStack item, CustomEnchant enchant) {
        return getLevel(item, enchant) > 0;
    }

    // ── Atualizar lore com encantamentos ──────────────────────────────────────

    private static void atualizarLore(ItemMeta meta) {
        List<Component> lore = meta.lore() != null
                ? new ArrayList<>(meta.lore())
                : new ArrayList<>();

        // Remove linhas antigas de encantamentos customizados para evitar duplicatas
        lore.removeIf(c -> {
            String plain = PlainTextComponentSerializer.plainText().serialize(c);
            for (CustomEnchant e : CustomEnchant.values()) {
                if (plain.contains(e.getDisplayName())) return true;
            }
            return false;
        });

        PersistentDataContainer pdc = meta.getPersistentDataContainer();

        // Adiciona linha para cada encantamento ativo
        for (CustomEnchant enchant : CustomEnchant.values()) {
            Integer level = pdc.get(keyFor(enchant), PersistentDataType.INTEGER);
            if (level == null || level <= 0) continue;

            lore.add(
                    Component.text("✦ " + enchant.getDisplayName() + " " + toRoman(level),
                                    NamedTextColor.DARK_PURPLE)
                            .decoration(TextDecoration.ITALIC, false)
            );
        }

        meta.lore(lore);
    }

    // ── Remover encantamento ──────────────────────────────────────────────────

    public static void removeEnchant(ItemStack item, CustomEnchant enchant) {
        if (item == null || !item.hasItemMeta()) return;
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().remove(keyFor(enchant));
        atualizarLore(meta);
        item.setItemMeta(meta);
    }

    // ── Utilitários ───────────────────────────────────────────────────────────

    private static String toRoman(int n) {
        return switch (n) {
            case 1  -> "I";
            case 2  -> "II";
            case 3  -> "III";
            case 4  -> "IV";
            case 5  -> "V";
            default -> String.valueOf(n);
        };
    }
}