package com.player.veumort.ruina.soul;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;
import java.util.Random;

/**
 * Itens Roxos — tier de equipamentos especiais que dropam dos mobs da Ruína.
 * Eles têm aparência, nome e lore diferenciados (roxo/dark purple).
 * São mais fortes que os itens do Véu normais, mas ainda não são acessíveis.
 *
 * Drop chance: ~3% dos mobs (muito raro).
 */
public class PurpleItems {

    private static final NamedTextColor COLOR = NamedTextColor.DARK_PURPLE;
    private static final NamedTextColor SUBCOLOR = NamedTextColor.LIGHT_PURPLE;

    // ── Item base ─────────────────────────────────────────────────────────────

    private static ItemStack criar(Material mat, String prefix, String nome, String lore1, String lore2) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();

        meta.displayName(
                Component.text("§" + "§", NamedTextColor.DARK_PURPLE) // placeholder
                        .decoration(TextDecoration.BOLD, false)
        );

        // Usa Component diretamente
        meta.displayName(
                Component.text(prefix + " ", COLOR)
                        .decoration(TextDecoration.BOLD, true)
                        .append(Component.text(nome, SUBCOLOR)
                                .decoration(TextDecoration.BOLD, false))
        );

        meta.lore(List.of(
                Component.empty(),
                Component.text(lore1, NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, true),
                Component.text(lore2, NamedTextColor.DARK_GRAY)
                        .decoration(TextDecoration.ITALIC, true),
                Component.empty(),
                Component.text("✦ Fragmento Roxo", COLOR)
                        .decoration(TextDecoration.ITALIC, false),
                Component.text("★ Item Raro da Ruína", SUBCOLOR)
                        .decoration(TextDecoration.ITALIC, false)
        ));

        meta.setCustomModelData(9002); // 9002 = itens roxos (diferente dos normais 9001)
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack encantar(ItemStack item, Object... pares) {
        for (int i = 0; i < pares.length; i += 2) {
            item.addUnsafeEnchantment((Enchantment) pares[i], (int) pares[i + 1]);
        }
        return item;
    }

    // ── Armas roxas ───────────────────────────────────────────────────────────

    public static ItemStack espadaDaRuina() {
        return encantar(
                criar(Material.NETHERITE_SWORD, "Lâmina", "Fragmentada",
                        "Forjada no núcleo instável da Ruína.",
                        "Cada golpe ressoa além da realidade."),
                Enchantment.SHARPNESS, 8,
                Enchantment.UNBREAKING, 6,
                Enchantment.LOOTING, 5,
                Enchantment.MENDING, 1,
                Enchantment.SWEEPING_EDGE, 4
        );
    }

    public static ItemStack machadoDaRuina() {
        return encantar(
                criar(Material.NETHERITE_AXE, "Machado", "do Vazio",
                        "Carregado de essência ceifada.",
                        "Pesado demais para o mundo real."),
                Enchantment.SHARPNESS, 7,
                Enchantment.EFFICIENCY, 6,
                Enchantment.UNBREAKING, 6,
                Enchantment.MENDING, 1
        );
    }

    public static ItemStack arcoDaRuina() {
        return encantar(
                criar(Material.BOW, "Arco", "Espectal",
                        "As flechas sussurram enquanto voam.",
                        "Disparado por alguém que o Véu consumiu."),
                Enchantment.POWER, 7,
                Enchantment.PUNCH, 4,
                Enchantment.INFINITY, 1,
                Enchantment.UNBREAKING, 5,
                Enchantment.FLAME, 1
        );
    }

    public static ItemStack crossbowDaRuina() {
        return encantar(
                criar(Material.CROSSBOW, "Besta", "Corrompida",
                        "Dispara fragmentos de realidade.",
                        "Nunca falha. Nunca para."),
                Enchantment.QUICK_CHARGE, 3,
                Enchantment.MULTISHOT, 1,
                Enchantment.PIERCING, 4,
                Enchantment.UNBREAKING, 5,
                Enchantment.MENDING, 1
        );
    }

    // ── Armadura roxa ─────────────────────────────────────────────────────────

    public static ItemStack elmoRoxo() {
        return encantar(
                criar(Material.NETHERITE_HELMET, "Elmo", "do Ceifador",
                        "Pertenceu a alguém que a Ruína devorou.",
                        "Ainda carrega a memória do dono."),
                Enchantment.PROTECTION, 7,
                Enchantment.BLAST_PROTECTION, 5,
                Enchantment.UNBREAKING, 6,
                Enchantment.RESPIRATION, 3,
                Enchantment.AQUA_AFFINITY, 1,
                Enchantment.MENDING, 1
        );
    }

    public static ItemStack peitoralRoxo() {
        return encantar(
                criar(Material.NETHERITE_CHESTPLATE, "Peitoral", "do Ceifador",
                        "Rachado mas indestrutível.",
                        "Tecido com fios de realidade esquecida."),
                Enchantment.PROTECTION, 7,
                Enchantment.PROJECTILE_PROTECTION, 6,
                Enchantment.UNBREAKING, 6,
                Enchantment.THORNS, 3,
                Enchantment.MENDING, 1
        );
    }

    public static ItemStack calcaRoxa() {
        return encantar(
                criar(Material.NETHERITE_LEGGINGS, "Calças", "do Ceifador",
                        "Andou por lugares que não existem mais.",
                        "Veloz como um eco."),
                Enchantment.PROTECTION, 7,
                Enchantment.FIRE_PROTECTION, 6,
                Enchantment.SWIFT_SNEAK, 3,
                Enchantment.UNBREAKING, 6,
                Enchantment.MENDING, 1
        );
    }

    public static ItemStack botaRoxa() {
        return encantar(
                criar(Material.NETHERITE_BOOTS, "Botas", "do Ceifador",
                        "Caminham entre os fragmentos sem cair.",
                        "Nunca afundam no vazio."),
                Enchantment.PROTECTION, 7,
                Enchantment.FEATHER_FALLING, 5,
                Enchantment.DEPTH_STRIDER, 3,
                Enchantment.SOUL_SPEED, 4,
                Enchantment.UNBREAKING, 6,
                Enchantment.MENDING, 1
        );
    }

    // ── Ferramentas roxas ─────────────────────────────────────────────────────

    public static ItemStack picaretaRoxa() {
        return encantar(
                criar(Material.NETHERITE_PICKAXE, "Picareta", "do Vazio",
                        "Extrai mais do que minério.",
                        "Cada bloco quebrado ressoa."),
                Enchantment.EFFICIENCY, 7,
                Enchantment.FORTUNE, 5,
                Enchantment.UNBREAKING, 6,
                Enchantment.MENDING, 1
        );
    }

    // ── Drop aleatório ────────────────────────────────────────────────────────

    public static ItemStack randomDrop(Random r) {
        return switch (r.nextInt(9)) {
            case 0 -> espadaDaRuina();
            case 1 -> machadoDaRuina();
            case 2 -> arcoDaRuina();
            case 3 -> crossbowDaRuina();
            case 4 -> elmoRoxo();
            case 5 -> peitoralRoxo();
            case 6 -> calcaRoxa();
            case 7 -> botaRoxa();
            default -> picaretaRoxa();
        };
    }
}