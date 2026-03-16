package com.player.veumort.ruina;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

/**
 * ── Seguro de Morte ────────────────────────────────────────────────────────
 *
 * Item consumível que dropa dos mobs da Ruína com ~6% de chance.
 *
 * Ao morrer com ele no inventário:
 *  - Consome o seguro automaticamente
 *  - Salva METADE do inventário de forma aleatória
 *  - Garante que pelo menos 1 peça de armadura e 1 ferramenta sejam salvas
 *  - Previne spawn kill (armadura equipada é prioridade)
 *  - Itens salvos são devolvidos após o respawn
 *
 * Uso no código:
 *  1. Antes da morte: DeathInsurance.consumirSeguro(player) → boolean
 *  2. Após respawn:   DeathInsurance.devolverItensSalvos(player)
 */
public class DeathInsurance {

    public static final int CUSTOM_MODEL = 9015;
    private static final String WORLD = "ruins";

    // Guarda os itens salvos por UUID enquanto o player está morto/respawnando
    private static final Map<UUID, List<ItemStack>> itensSalvos = new HashMap<>();

    // ── Cria o item ───────────────────────────────────────────────────────────

    public static ItemStack criar() {
        ItemStack item = new ItemStack(Material.TOTEM_OF_UNDYING);
        ItemMeta meta = item.getItemMeta();

        meta.displayName(
                Component.text("✦ Seguro ", NamedTextColor.GOLD)
                        .decoration(TextDecoration.BOLD, true)
                        .append(Component.text("de Morte", NamedTextColor.YELLOW)
                                .decoration(TextDecoration.BOLD, false))
        );

        meta.lore(List.of(
                Component.empty(),
                Component.text("Ao morrer na Ruína, preserva", NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, true),
                Component.text("metade do seu inventário.", NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, true),
                Component.empty(),
                Component.text("✔ Garante 1 armadura + 1 ferramenta", NamedTextColor.GREEN)
                        .decoration(TextDecoration.ITALIC, false),
                Component.text("✔ Previne perda total", NamedTextColor.GREEN)
                        .decoration(TextDecoration.ITALIC, false),
                Component.empty(),
                Component.text("Consumível — use uma vez", NamedTextColor.DARK_GRAY)
                        .decoration(TextDecoration.ITALIC, true),
                Component.text("✦ Item da Ruína", NamedTextColor.DARK_PURPLE)
                        .decoration(TextDecoration.ITALIC, false)
        ));

        meta.setCustomModelData(CUSTOM_MODEL);
        item.setItemMeta(meta);
        return item;
    }

    // ── Verifica se é um Seguro de Morte ─────────────────────────────────────

    public static boolean isSeguro(ItemStack item) {
        if (item == null || item.getType() != Material.TOTEM_OF_UNDYING) return false;
        ItemMeta meta = item.getItemMeta();
        return meta != null && meta.hasCustomModelData()
                && meta.getCustomModelData() == CUSTOM_MODEL;
    }

    // ── Consome o seguro e salva os itens ────────────────────────────────────
    // Retorna true se o seguro foi consumido, false se não tinha.

    public static boolean consumirSeguro(Player player) {
        if (!player.getWorld().getName().equals(WORLD)) return false;

        // Procura o seguro no inventário
        ItemStack[] contents = player.getInventory().getContents();
        int slotSeguro = -1;
        for (int i = 0; i < contents.length; i++) {
            if (isSeguro(contents[i])) {
                slotSeguro = i;
                break;
            }
        }

        if (slotSeguro == -1) return false;

        // Consome o seguro
        ItemStack seguro = contents[slotSeguro];
        if (seguro.getAmount() > 1) seguro.setAmount(seguro.getAmount() - 1);
        else player.getInventory().setItem(slotSeguro, new ItemStack(Material.AIR));

        // Calcula itens a salvar
        List<ItemStack> salvos = calcularItensSalvos(player);
        itensSalvos.put(player.getUniqueId(), salvos);

        // Remove os itens salvos do inventário ANTES da morte processar os drops
        // (para que não caiam no chão)
        removerDoInventario(player, salvos);

        // Feedback
        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.5f);
        player.sendMessage("§6[Seguro] §7Metade dos seus itens foi preservada!");

        return true;
    }

    // ── Devolve os itens salvos após o respawn ────────────────────────────────

    public static void devolverItensSalvos(Player player) {
        List<ItemStack> salvos = itensSalvos.remove(player.getUniqueId());
        if (salvos == null || salvos.isEmpty()) return;

        for (ItemStack item : salvos) {
            if (item == null || item.getType() == Material.AIR) continue;
            Map<Integer, ItemStack> sobrou = player.getInventory().addItem(item);
            for (ItemStack resto : sobrou.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), resto);
            }
        }

        player.sendMessage("§6[Seguro] §7Seus itens foram devolvidos.");
        player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 1f, 1.2f);
    }

    // ── Calcula quais itens salvar ────────────────────────────────────────────

    private static List<ItemStack> calcularItensSalvos(Player player) {
        List<ItemStack> todos = new ArrayList<>();
        List<ItemStack> armaduras = new ArrayList<>();
        List<ItemStack> ferramentas = new ArrayList<>();
        List<ItemStack> outros = new ArrayList<>();

        // Coleta todo o inventário (slots 0-35 + armadura + offhand)
        for (ItemStack item : player.getInventory().getContents()) {
            if (item == null || item.getType() == Material.AIR) continue;
            if (isSeguro(item)) continue; // não salva o próprio seguro

            if (isArmadura(item)) armaduras.add(item.clone());
            else if (isFerramenta(item)) ferramentas.add(item.clone());
            else outros.add(item.clone());
        }
        // Armadura equipada tem prioridade
        for (ItemStack item : player.getInventory().getArmorContents()) {
            if (item == null || item.getType() == Material.AIR) continue;
            if (!armaduras.contains(item)) armaduras.add(0, item.clone()); // prioridade no topo
        }

        // Shuffle nos "outros" para aleatoriedade
        Collections.shuffle(outros);

        // Metade total de todos os itens não-garantidos
        int total = armaduras.size() + ferramentas.size() + outros.size();
        int metade = Math.max(1, total / 2);

        List<ItemStack> salvos = new ArrayList<>();

        // GARANTIAS: pelo menos 1 armadura e 1 ferramenta
        boolean temArmadura = false;
        boolean temFerramenta = false;

        if (!armaduras.isEmpty()) {
            salvos.add(armaduras.get(0));
            temArmadura = true;
        }
        if (!ferramentas.isEmpty()) {
            salvos.add(ferramentas.get(0));
            temFerramenta = true;
        }

        // Preenche até a metade com itens aleatórios dos outros
        // Mistura armaduras restantes, ferramentas restantes e outros
        List<ItemStack> pool = new ArrayList<>();
        if (armaduras.size() > 1) pool.addAll(armaduras.subList(1, armaduras.size()));
        if (ferramentas.size() > 1) pool.addAll(ferramentas.subList(1, ferramentas.size()));
        pool.addAll(outros);
        Collections.shuffle(pool);

        int garantidos = salvos.size();
        int restanteSlots = Math.max(0, metade - garantidos);
        for (int i = 0; i < Math.min(restanteSlots, pool.size()); i++) {
            salvos.add(pool.get(i));
        }

        return salvos;
    }

    // ── Remove itens do inventário (evita double drop) ────────────────────────

    private static void removerDoInventario(Player player, List<ItemStack> salvos) {
        for (ItemStack salvo : salvos) {
            if (salvo == null) continue;
            // Remove da armadura primeiro
            ItemStack[] armor = player.getInventory().getArmorContents();
            for (int i = 0; i < armor.length; i++) {
                if (armor[i] != null && armor[i].isSimilar(salvo)) {
                    armor[i] = new ItemStack(Material.AIR);
                    player.getInventory().setArmorContents(armor);
                    break;
                }
            }
            // Remove do inventário principal
            player.getInventory().remove(salvo);
        }
    }

    // ── Checkers ──────────────────────────────────────────────────────────────

    private static boolean isArmadura(ItemStack item) {
        if (item == null) return false;
        String name = item.getType().name();
        return name.endsWith("_HELMET") || name.endsWith("_CHESTPLATE")
                || name.endsWith("_LEGGINGS") || name.endsWith("_BOOTS");
    }

    private static boolean isFerramenta(ItemStack item) {
        if (item == null) return false;
        String name = item.getType().name();
        return name.endsWith("_SWORD") || name.endsWith("_AXE")
                || name.endsWith("_PICKAXE") || name.endsWith("_SHOVEL")
                || name.endsWith("_HOE") || name.equals("BOW")
                || name.equals("CROSSBOW") || name.equals("TRIDENT")
                || name.equals("SHIELD");
    }
}