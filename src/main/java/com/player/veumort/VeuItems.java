package com.player.veumort;

import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import java.util.List;

public class VeuItems {

    private static final NamedTextColor VEU_COLOR = NamedTextColor.DARK_PURPLE;

    public static void init(org.bukkit.plugin.java.JavaPlugin plugin) {
        // Reservado para inicialização futura se necessário
    }

    // ── Base ──────────────────────────────────────────────────────────────────
    public static ItemStack removedorEncantamento() {
        ItemStack item = criar(Material.ECHO_SHARD, "do Esquecimento",
                "Remove um encantamento de qualquer item.");
        return item;
    }

    public static ItemStack criar(Material material, String nomeItem, String descricao) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();

        meta.displayName(
                Component.text("Véu ", VEU_COLOR, TextDecoration.BOLD)
                        .append(Component.text(nomeItem, NamedTextColor.GRAY)
                                .decoration(TextDecoration.BOLD, false))
        );

        meta.lore(List.of(
                Component.text(""),
                Component.text(descricao, NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, true),
                Component.text(""),
                Component.text("✦ Item da Ruína", NamedTextColor.DARK_PURPLE).decoration(TextDecoration.ITALIC, false)
        ));

        meta.setCustomModelData(9001);
        item.setItemMeta(meta);
        return item;
    }

    // Adiciona encantamentos além do limite vanilla
    private static ItemStack encantar(ItemStack item, Object... pares) {
        for (int i = 0; i < pares.length; i += 2) {
            Enchantment ench = (Enchantment) pares[i];
            int nivel = (int) pares[i + 1];
            item.addUnsafeEnchantment(ench, nivel);
        }
        return item;
    }

    // ── Armas ─────────────────────────────────────────────────────────────────

    public static ItemStack espada() {
        ItemStack item = criar(Material.NETHERITE_SWORD, "da Ruína",
                "Cada golpe ecoa além da realidade.");
        return encantar(item,
                Enchantment.SHARPNESS, 6,
                Enchantment.UNBREAKING, 5,
                Enchantment.LOOTING, 4,
                Enchantment.MENDING, 1
        );
    }

    public static ItemStack machado() {
        ItemStack item = criar(Material.NETHERITE_AXE, "Fragmentado",
                "Pesado demais para o mundo real.");
        return encantar(item,
                Enchantment.SHARPNESS, 5,
                Enchantment.EFFICIENCY, 5,
                Enchantment.UNBREAKING, 4,
                Enchantment.MENDING, 1
        );
    }

    public static ItemStack arco() {
        ItemStack item = criar(Material.BOW, "do Eco",
                "As flechas sussurram ao voar.");
        return encantar(item,
                Enchantment.POWER, 6,
                Enchantment.PUNCH, 3,
                Enchantment.INFINITY, 1,
                Enchantment.UNBREAKING, 4
        );
    }

    // ── Armaduras ─────────────────────────────────────────────────────────────

    public static ItemStack elmo() {
        ItemStack item = criar(Material.NETHERITE_HELMET, "Desgastado",
                "Usado por alguém que a Ruína consumiu.");
        return encantar(item,
                Enchantment.PROTECTION, 6,
                Enchantment.BLAST_PROTECTION, 4,
                Enchantment.UNBREAKING, 5,
                Enchantment.RESPIRATION, 3,
                Enchantment.MENDING, 1
        );
    }

    public static ItemStack peitoral() {
        ItemStack item = criar(Material.NETHERITE_CHESTPLATE, "Rompido",
                "Rachado mas ainda protege.");
        return encantar(item,
                Enchantment.PROTECTION, 6,
                Enchantment.PROJECTILE_PROTECTION, 5,
                Enchantment.UNBREAKING, 5,
                Enchantment.MENDING, 1
        );
    }

    public static ItemStack calca() {
        ItemStack item = criar(Material.NETHERITE_LEGGINGS, "Corrompida",
                "Tecida com fios de realidade esquecida.");
        return encantar(item,
                Enchantment.PROTECTION, 6,
                Enchantment.FIRE_PROTECTION, 5,
                Enchantment.SWIFT_SNEAK, 3,
                Enchantment.UNBREAKING, 5,
                Enchantment.MENDING, 1
        );
    }

    public static ItemStack bota() {
        ItemStack item = criar(Material.NETHERITE_BOOTS, "Perdida",
                "Andou por lugares que não existem mais.");
        return encantar(item,
                Enchantment.PROTECTION, 6,
                Enchantment.FEATHER_FALLING, 5,
                Enchantment.DEPTH_STRIDER, 3,
                Enchantment.SOUL_SPEED, 3,
                Enchantment.UNBREAKING, 5,
                Enchantment.MENDING, 1
        );
    }

    // ── Itens especiais ───────────────────────────────────────────────────────

    public static ItemStack picareta() {
        ItemStack item = criar(Material.NETHERITE_PICKAXE, "da Ruptura",
                "Quebra mais do que pedra.");
        return encantar(item,
                Enchantment.EFFICIENCY, 6,
                Enchantment.FORTUNE, 4,
                Enchantment.UNBREAKING, 5,
                Enchantment.MENDING, 1
        );
    }

    public static ItemStack fragmento() {
        return criar(Material.ECHO_SHARD, "do Eco",
                "Guarda o som de algo que não existe mais.");
    }

    public static ItemStack cristal() {
        return criar(Material.AMETHYST_SHARD, "Corrompido",
                "Brilha com uma luz que não deveria existir.");
    }

    public static ItemStack livro() {
        return criar(Material.BOOK, "das Memórias",
                "Páginas em branco. Alguém já escreveu aqui.");
    }

    public static ItemStack pocao() {
        return criar(Material.GLASS_BOTTLE, "do Esquecimento",
                "Vazia. Mas você sente algo dentro.");
    }

    public static ItemStack escudo() {
        ItemStack item = criar(Material.SHIELD, "Rompido",
                "Protege, mas já foi partido uma vez.");
        return encantar(item,
                Enchantment.UNBREAKING, 5,
                Enchantment.MENDING, 1
        );
    }

    public static ItemStack shard() {
        return criar(Material.ECHO_SHARD, "da Essência",
                "Um fragmento de algo que já existiu. Junte o suficiente.");
    }

    public static ItemStack coracao() {
        return criar(Material.NETHER_STAR, "da Ruína",
                "O núcleo da dimensão. Ainda pulsa.");
    }

    public static ItemStack livroSaida() {
        ItemStack item = new ItemStack(Material.WRITTEN_BOOK);
        org.bukkit.inventory.meta.BookMeta meta = (org.bukkit.inventory.meta.BookMeta) item.getItemMeta();
        meta.setTitle("\u00a75O Caminho de Volta");
        meta.setAuthor("\u00a78Desconhecido");

        meta.addPage(
                "\u00a78Encontrei este lugar\n" +
                        "depois de morrer.\n\n" +
                        "O V\u00e9u me descartou aqui.\n\n" +
                        "Mas existe uma sa\u00edda."
        );
        meta.addPage(
                "\u00a78Tudo come\u00e7a com\n" +
                        "\u00a75O Ilusor\u00edo\u00a78.\n\n" +
                        "Ele guarda o n\u00FAcleo\n" +
                        "desta dimens\u00e3o.\n\n" +
                        "Derrote-o.\n" +
                        "O Cora\u00e7\u00e3o da Ru\u00edna\n" +
                        "cair\u00e1 com ele."
        );
        meta.addPage(
                "\u00a78Com o Cora\u00e7\u00e3o\n" +
                        "em m\u00e3os, v\u00e1 ao\n" +
                        "\u00a75Altar da Ru\u00edna\u00a78.\n\n" +
                        "Fica ao norte\n" +
                        "do spawn.\n\n" +
                        "A b\u00FAss\u00F3la do V\u00e9u\n" +
                        "aponta o caminho."
        );
        meta.addPage(
                "\u00a78No altar, use o\n" +
                        "Cora\u00e7\u00e3o no bloco\n" +
                        "de ametista.\n\n" +
                        "O V\u00e9u se abre.\n\n" +
                        "N\u00e3o se mova.\n\n" +
                        "\u00a77Dez segundos.\n" +
                        "\u00a78Depois, voc\u00ea sai."
        );

        item.setItemMeta(meta);
        return item;
    }
}