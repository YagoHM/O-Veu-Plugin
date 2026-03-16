package com.player.veumort.item.juramentos;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.ArrayList;
/**
 * Gerencia o ciclo de vida das Maces Juradas.
 *
 * ── Regras de guarda ──────────────────────────────────────────────────────────
 *  • A mace NÃO pode ser colocada em baús, barris, shulkers, hoppers ou
 *    qualquer contêiner externo.
 *  • O portador NÃO pode largar a mace manualmente no chão (Q).
 *  • Hoppers e outros meios automáticos são bloqueados.
 *
 * ── Regras de morte ───────────────────────────────────────────────────────────
 *  • Qualquer morte (natural OU PvP) preserva a mace e o juramento.
 *  • A mace é removida dos drops e devolvida no respawn.
 *  • A única forma de perder a mace é via /deserdarJuramento<tipo>
 *    ou pelo comando admin /quebrarJuramento.
 *
 * ── Verificação no join ───────────────────────────────────────────────────────
 *  • Ao entrar no servidor, verifica e restaura maces ausentes.
 */
public class JuramentoPlayerListener implements Listener {

    private final JavaPlugin plugin;

    /**
     * UUIDs de Item entities droppados pelo /deserdar — não devem ser re-concedidos.
     * Removidos automaticamente após 5s (tempo suficiente para o drop se afastar).
     */
    private final Set<UUID> itemsDeserdados = new HashSet<>();

    /**
     * Maces guardadas temporariamente durante morte.
     * UUID do portador → lista de maces (um player pode ter múltiplas).
     */
    private final Map<UUID, List<ItemStack>> macesGuardadas = new HashMap<>();

    public JuramentoPlayerListener(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /** Registra um item droppado pelo /deserdar para não ser re-concedido. */
    public void registrarItemDeserdado(UUID itemUUID) {
        itemsDeserdados.add(itemUUID);
        // Remove após 5 segundos (100 ticks) — tempo suficiente para o player se afastar
        Bukkit.getScheduler().runTaskLater(plugin, () -> itemsDeserdados.remove(itemUUID), 100L);
    }

    // ── Morte — sempre preserva a mace ───────────────────────────────────────

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();

        if (!JuramentoManager.temAlgumJuramento(player)) return;

        List<JuramentoBase> juramentos = JuramentoManager.getJuramentos(player);
        if (juramentos.isEmpty()) return;

        List<ItemStack> macesParaGuardar = new ArrayList<>();

        // Remove as maças APENAS da lista de drops, sem tocar no inventário
        for (JuramentoBase juramento : juramentos) {
            event.getDrops().removeIf(item -> {
                if (juramento.ehMaceDesteJuramento(item)) {
                    macesParaGuardar.add(item.clone()); // salva pra devolver
                    return true; // remove dos drops
                }
                return false;
            });
        }

        if (!macesParaGuardar.isEmpty()) {
            macesGuardadas.put(player.getUniqueId(), macesParaGuardar);
            player.sendMessage(legacy("§8[Véu] §7Suas maças aguardam seu retorno..."));
        }
    }

    // ── Respawn — devolve todas as maces guardadas ────────────────────────────

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        List<ItemStack> maces = macesGuardadas.remove(player.getUniqueId());
        if (maces == null || maces.isEmpty()) return;

        // Agenda para o próximo tick — inventário não está pronto imediatamente
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;
            for (ItemStack mace : maces) {
                player.getInventory().addItem(mace);
            }
            player.sendMessage(legacy("§8[Véu] §7Suas maces retornaram às suas mãos."));
        }, 2L);
    }

    // ── Join — verifica e restaura maces ausentes ─────────────────────────────

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (!JuramentoManager.temAlgumJuramento(player)) return;

        // Pequeno delay para garantir que o inventário carregou completamente
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;
            JuramentoManager.verificarMacesDoPlayer(player);
        }, 5L);
    }

    // ── Impede drop manual da mace jurada (tecla Q) ───────────────────────────

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrop(PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        if (!JuramentoManager.temAlgumJuramento(player)) return;

        for (JuramentoBase jur : JuramentoManager.getJuramentos(player)) {
            if (jur.ehMaceDesteJuramento(event.getItemDrop().getItemStack())) {
                event.setCancelled(true);
                player.sendMessage(legacy("§8[Véu] §7A mace recusa ser abandonada."));
                return;
            }
        }
    }

    // ── Impede colocar mace em baús / qualquer contêiner externo ─────────────

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;

        Inventory topInv = event.getInventory();

        // Inventário do próprio player — sem restrição
        if (topInv.getType() == InventoryType.PLAYER
                || topInv.getType() == InventoryType.CRAFTING) return;

        InventoryAction action = event.getAction();
        ItemStack suspect = null;

        switch (action) {
            // Cursor sendo colocado em slot do contêiner externo
            case PLACE_ALL, PLACE_ONE, PLACE_SOME, SWAP_WITH_CURSOR -> {
                Inventory clicked = event.getClickedInventory();
                if (clicked != null && clicked.equals(topInv)) {
                    suspect = event.getCursor();
                }
            }
            // Shift-click do inventário do player para o contêiner externo
            case MOVE_TO_OTHER_INVENTORY -> {
                Inventory clicked = event.getClickedInventory();
                // Clicou no inventário do player → destino é o contêiner externo
                if (clicked != null && !clicked.equals(topInv)) {
                    suspect = event.getCurrentItem();
                }
            }
            default -> { /* HOTBAR_MOVE_AND_READD, etc. — não relevante */ }
        }

        if (suspect == null || suspect.getType() == org.bukkit.Material.AIR) return;

        for (JuramentoBase jur : JuramentoManager.getTodasInstancias()) {
            if (jur.ehMaceDesteJuramento(suspect)) {
                event.setCancelled(true);
                player.sendMessage(legacy("§8[Véu] §7A mace jurada não pode ser guardada em baús."));
                return;
            }
        }
    }

    /** Bloqueia arrastar a mace para slots de contêiner externo. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;

        Inventory topInv = event.getInventory();
        if (topInv.getType() == InventoryType.PLAYER
                || topInv.getType() == InventoryType.CRAFTING) return;

        ItemStack dragged = event.getOldCursor();
        if (dragged == null || dragged.getType() == org.bukkit.Material.AIR) return;

        for (JuramentoBase jur : JuramentoManager.getTodasInstancias()) {
            if (!jur.ehMaceDesteJuramento(dragged)) continue;

            // Verifica se algum slot arrastado pertence ao contêiner externo
            int topSize = topInv.getSize();
            for (int rawSlot : event.getRawSlots()) {
                if (rawSlot < topSize) {
                    event.setCancelled(true);
                    player.sendMessage(legacy("§8[Véu] §7A mace jurada não pode ser guardada em baús."));
                    return;
                }
            }
        }
    }

    /** Bloqueia hoppers e pistões de mover a mace automaticamente. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInventoryMoveItem(InventoryMoveItemEvent event) {
        ItemStack item = event.getItem();
        for (JuramentoBase jur : JuramentoManager.getTodasInstancias()) {
            if (jur.ehMaceDesteJuramento(item)) {
                event.setCancelled(true);
                return;
            }
        }
    }

    // ── Pickup de mace jurada solta ───────────────────────────────────────────
    //
    //  Nota: com as novas regras a mace NÃO é mais dropada em morte PvP.
    //  Este handler é mantido como segurança caso uma mace apareça no chão
    //  por bug ou edge case (ex: mace do /deserdar sendo pega por outro jogador).

    @EventHandler(priority = EventPriority.HIGH)
    public void onPickup(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;

        // Item droppado pelo /deserdar — bloqueia re-concessão para qualquer player
        if (itemsDeserdados.contains(event.getItem().getUniqueId())) {
            event.setCancelled(true);
            return;
        }

        for (JuramentoBase jur : JuramentoManager.getTodasInstancias()) {
            if (!jur.ehMaceDesteJuramento(event.getItem().getItemStack())) continue;

            // Player já tem este juramento — não pode pegar outra cópia
            if (JuramentoManager.temJuramento(player, jur.getId())) {
                player.sendMessage(legacy("§8[Véu] §7Você já carrega este juramento."));
                event.setCancelled(true);
                return;
            }

            // Player já tem o máximo de juramentos que pode carregar?
            // (sem limite por enquanto — o Véu decide via comando admin)

            // Concede o juramento ao player que pegou a mace
            event.setCancelled(true);
            event.getItem().remove();

            JuramentoManager.conceder(player, jur);
            jur.aoAceitar(player);

            Bukkit.broadcast(legacy(
                    "§8§l[§5Véu§8§l] §d" + player.getName() +
                            " §7se tornou o novo portador do §5" + jur.getNome() + "§7."));
            return;
        }
    }

    // ─────────────────────────────────────────────────────────────────────────

    private Component legacy(String s) {
        return LegacyComponentSerializer.legacySection()
                .deserialize(s).decoration(TextDecoration.ITALIC, false);
    }
}