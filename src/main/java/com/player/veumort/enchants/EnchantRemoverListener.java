package com.player.veumort.ruina;

import com.player.veumort.enchants.CustomEnchant;
import com.player.veumort.enchants.CustomEnchantManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.*;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;

/**
 * Sistema de extração e aplicação de encantamentos via GUI.
 * Sem bigorna, sem comandos — tudo por botão direito + painel.
 *
 * ── EXTRATOR (customModelData = 9003) ───────────────────────────────────────
 *   Receita:  8x Echo Shard + Livro no centro
 *   Uso:      Botão direito → GUI abre
 *             └─ Coloque item no slot central
 *             └─ Selecione um encantamento (aparece na linha de cima)
 *             └─ Confirmar → gasta XP_EXTRAIR níveis de XP
 *             └─ Recebe item sem o encantamento + Livro do encantamento
 *
 * ── LIVRO DE ENCANTAMENTO ───────────────────────────────────────────────────
 *   Uso:      Botão direito → GUI abre
 *             └─ Coloque arma/armadura/ferramenta no slot central
 *             └─ Confirmar → gasta XP_APLICAR níveis de XP
 *             └─ Encantamento aplicado, livro consumido
 */
public class EnchantRemoverListener implements Listener {

    // ── Custos de XP (altere aqui para rebalancear) ───────────────────────────
    private static final int XP_EXTRAIR = 4;
    private static final int XP_APLICAR = 4;

    // ── CustomModelData do extrator ───────────────────────────────────────────
    private static final int EXTRATOR_MODEL = 9003;

    // ── PDC keys ──────────────────────────────────────────────────────────────
    private final NamespacedKey KEY_EXTRATOR;
    private final NamespacedKey KEY_CUSTOM_STORED;

    // ────────────────────────────────────────────────────────────────────────
    // Layout da GUI do EXTRATOR  (45 slots / 5 linhas)
    //
    //   [0 ][1 ][2 ][3 ][4 ][5 ][6 ][7 ][8 ]  ← encantamentos (até 9)
    //   [  ][  ][  ][  ][  ][  ][  ][  ][  ]  ← decoração
    //   [  ][  ][  ][22][  ][  ][  ][  ][  ]  ← slot do item
    //   [  ][  ][  ][  ][  ][  ][  ][  ][  ]  ← decoração
    //   [  ][  ][38][  ][  ][  ][42][  ][  ]  ← cancelar | confirmar
    // ────────────────────────────────────────────────────────────────────────
    private static final int EXT_ITEM_SLOT     = 22;
    private static final int EXT_CANCEL_SLOT   = 38;
    private static final int EXT_CONFIRM_SLOT  = 42;
    private static final int EXT_ENCHANT_START = 0;
    private static final int EXT_SIZE          = 45;

    // ────────────────────────────────────────────────────────────────────────
    // Layout da GUI do LIVRO  (27 slots / 3 linhas)
    //
    //   [  ][  ][  ][  ][4 ][  ][  ][  ][  ]  ← info do encantamento
    //   [  ][  ][  ][  ][13][  ][  ][  ][  ]  ← slot do item
    //   [  ][  ][20][  ][  ][  ][24][  ][  ]  ← cancelar | confirmar
    // ────────────────────────────────────────────────────────────────────────
    private static final int APP_ITEM_SLOT    = 13;
    private static final int APP_CANCEL_SLOT  = 20;
    private static final int APP_CONFIRM_SLOT = 24;
    private static final int APP_INFO_SLOT    = 4;
    private static final int APP_SIZE         = 27;

    // ── Sessões abertas ───────────────────────────────────────────────────────
    private final Map<UUID, ExtratorSession> extratorSessoes = new HashMap<>();
    private final Map<UUID, AplicarSession>  aplicarSessoes  = new HashMap<>();

    // Flag para distinguir fechamentos intencionais de fechamentos pelo Escape
    private final Set<UUID> fechandoIntencionalmente = new HashSet<>();

    private final JavaPlugin plugin;

    // ─────────────────────────────────────────────────────────────────────────
    // Construtor
    // ─────────────────────────────────────────────────────────────────────────

    public EnchantRemoverListener(JavaPlugin plugin) {
        this.plugin            = plugin;
        this.KEY_EXTRATOR      = new NamespacedKey(plugin, "enchant_extrator");
        this.KEY_CUSTOM_STORED = new NamespacedKey(plugin, "custom_enchant_stored");
        registrarReceita();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Receita de craft do Extrator
    // ─────────────────────────────────────────────────────────────────────────

    private void registrarReceita() {
        ShapedRecipe recipe = new ShapedRecipe(
                new NamespacedKey(plugin, "enchant_extrator"), criarExtrator());
        recipe.shape("SSS", "SBS", "SSS");
        recipe.setIngredient('S', Material.ECHO_SHARD);
        recipe.setIngredient('B', Material.BOOK);
        try { Bukkit.addRecipe(recipe); } catch (Exception ignored) {}
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Fábricas de item
    // ─────────────────────────────────────────────────────────────────────────

    /** Cria o item Extrator de Encantamento. */
    public ItemStack criarExtrator() {
        ItemStack item = new ItemStack(Material.BOOK);
        ItemMeta  meta = item.getItemMeta();
        meta.displayName(comp("§b✦ Extrator de Encantamento"));
        meta.lore(List.of(
                comp("§8Forjado com a essência do Véu."),
                comp("§7Clique direito para abrir o painel.")
        ));
        meta.setCustomModelData(EXTRATOR_MODEL);
        meta.getPersistentDataContainer().set(KEY_EXTRATOR, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    /**
     * Cria um Livro de CustomEnchant.
     * A chave do encantamento fica armazenada no PDC para ser lida depois.
     */
    private ItemStack criarLivroCustom(CustomEnchant ce, int level) {
        ItemStack              livro = new ItemStack(Material.ENCHANTED_BOOK);
        EnchantmentStorageMeta lm    = (EnchantmentStorageMeta) livro.getItemMeta();
        lm.displayName(comp("§5✦ " + ce.getDisplayName() + " " + toRoman(level)));
        lm.lore(List.of(
                comp("§8Encantamento da Ruína."),
                comp("§7Clique direito para aplicar em uma ferramenta.")
        ));
        lm.getPersistentDataContainer().set(
                KEY_CUSTOM_STORED, PersistentDataType.STRING, ce.name() + ":" + level);
        livro.setItemMeta(lm);
        return livro;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Identificadores
    // ─────────────────────────────────────────────────────────────────────────

    public boolean isExtrator(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) return false;
        ItemMeta m = item.getItemMeta();
        return m.hasCustomModelData()
                && m.getCustomModelData() == EXTRATOR_MODEL
                && m.getPersistentDataContainer().has(KEY_EXTRATOR, PersistentDataType.BYTE);
    }

    private boolean isLivroCustomStored(ItemStack item) {
        if (item == null || item.getType() != Material.ENCHANTED_BOOK || !item.hasItemMeta())
            return false;
        return item.getItemMeta().getPersistentDataContainer()
                .has(KEY_CUSTOM_STORED, PersistentDataType.STRING);
    }

    private boolean isLivroVanillaComEnchant(ItemStack item) {
        if (item == null || item.getType() != Material.ENCHANTED_BOOK || !item.hasItemMeta())
            return false;
        if (isLivroCustomStored(item)) return false;
        return !((EnchantmentStorageMeta) item.getItemMeta()).getStoredEnchants().isEmpty();
    }

    /** Qualquer arma, armadura ou ferramenta que aceita encantamentos. */
    private boolean isEquipavel(ItemStack item) {
        if (item == null) return false;
        String n = item.getType().name();
        return n.endsWith("_SWORD")      || n.endsWith("_AXE")
                || n.endsWith("_PICKAXE")    || n.endsWith("_SHOVEL")
                || n.endsWith("_HOE")        || n.endsWith("_HELMET")
                || n.endsWith("_CHESTPLATE") || n.endsWith("_LEGGINGS")
                || n.endsWith("_BOOTS")      || n.equals("BOW")
                || n.equals("CROSSBOW")      || n.equals("TRIDENT")
                || n.equals("SHIELD")        || n.equals("FISHING_ROD")
                || n.equals("ELYTRA")        || n.equals("SHEARS")
                || n.equals("FLINT_AND_STEEL");
    }

    private boolean temEncantamento(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        if (!item.getItemMeta().getEnchants().isEmpty()) return true;
        for (CustomEnchant ce : CustomEnchant.values())
            if (CustomEnchantManager.hasEnchant(item, ce)) return true;
        return false;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Evento: botão direito abre o painel
    // ─────────────────────────────────────────────────────────────────────────

    @EventHandler
    public void onRightClick(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR
                && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        Player    player = e.getPlayer();
        ItemStack item   = e.getItem();
        if (item == null || item.getType().isAir()) return;

        if (isExtrator(item)) {
            e.setCancelled(true);
            abrirGuiExtrator(player);

        } else if (isLivroCustomStored(item) || isLivroVanillaComEnchant(item)) {
            e.setCancelled(true);
            // FIX: guarda o slot exato do livro para consumo posterior sem ambiguidade
            abrirGuiAplicar(player, item, player.getInventory().getHeldItemSlot());
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // GUI do Extrator — abertura e atualização
    // ─────────────────────────────────────────────────────────────────────────

    private void abrirGuiExtrator(Player player) {
        Inventory gui = Bukkit.createInventory(null, EXT_SIZE,
                legacy("§5§l✦ Extrator de Encantamento"));

        preencherGlass(gui, Material.GRAY_STAINED_GLASS_PANE, EXT_SIZE);
        gui.setItem(EXT_ITEM_SLOT,    slot("§aColoque o item aqui", Material.PURPLE_STAINED_GLASS_PANE));
        gui.setItem(EXT_CANCEL_SLOT,  botao(Material.RED_STAINED_GLASS_PANE,
                "§cCancelar", "§7Fecha e devolve o item."));
        gui.setItem(EXT_CONFIRM_SLOT, botao(Material.GRAY_STAINED_GLASS_PANE,
                "§7Confirmar", "§7Coloque um item primeiro."));

        extratorSessoes.put(player.getUniqueId(), new ExtratorSession(gui, null, null));
        player.openInventory(gui);
    }

    private void atualizarGuiExtrator(Player player) {
        ExtratorSession session = extratorSessoes.get(player.getUniqueId());
        if (session == null) return;

        Inventory gui     = session.gui();
        ItemStack noSlot  = getItemReal(gui, EXT_ITEM_SLOT);
        String    selecao = session.enchantSelecionado();

        // Limpa linha de encantamentos
        for (int i = EXT_ENCHANT_START; i < EXT_ENCHANT_START + 9; i++)
            gui.setItem(i, glassVazio(Material.GRAY_STAINED_GLASS_PANE));

        if (noSlot == null || !temEncantamento(noSlot)) {
            gui.setItem(EXT_CONFIRM_SLOT, botao(Material.GRAY_STAINED_GLASS_PANE,
                    "§7Confirmar", "§7Coloque um item com encantamento."));
            extratorSessoes.put(player.getUniqueId(),
                    new ExtratorSession(gui, noSlot, null));
            return;
        }

        List<EnchantEntry> lista = coletarEncantamentos(noSlot);

        for (int i = 0; i < Math.min(lista.size(), 9); i++) {
            EnchantEntry entry  = lista.get(i);
            boolean      sel    = entry.chave().equals(selecao);
            Material     mat    = sel ? Material.ENCHANTED_BOOK : Material.BOOK;
            String       prefix = sel ? "§a§l" : "§e";
            String       suffix = sel ? " §a✔" : "";
            gui.setItem(EXT_ENCHANT_START + i, botao(mat,
                    prefix + entry.nome() + suffix,
                    "§7Clique para selecionar.",
                    "§7Custo: §c" + XP_EXTRAIR + " níveis de XP"));
        }

        extratorSessoes.put(player.getUniqueId(),
                new ExtratorSession(gui, noSlot, selecao));

        if (selecao != null) {
            gui.setItem(EXT_CONFIRM_SLOT, botao(Material.GREEN_STAINED_GLASS_PANE,
                    "§aConfirmar",
                    "§7O encantamento selecionado será extraído.",
                    "§7Custo: §c" + XP_EXTRAIR + " níveis de XP"));
        } else {
            gui.setItem(EXT_CONFIRM_SLOT, botao(Material.YELLOW_STAINED_GLASS_PANE,
                    "§eSelecione um encantamento",
                    "§7Clique num encantamento acima."));
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // GUI do Livro — abertura e atualização
    // ─────────────────────────────────────────────────────────────────────────

    // FIX: heldSlot armazena de qual slot o livro veio para consumo preciso
    private void abrirGuiAplicar(Player player, ItemStack livro, int heldSlot) {
        Inventory gui = Bukkit.createInventory(null, APP_SIZE,
                legacy("§5§l✦ Aplicar Encantamento"));

        preencherGlass(gui, Material.GRAY_STAINED_GLASS_PANE, APP_SIZE);
        gui.setItem(APP_INFO_SLOT,    botaoEnchantInfo(livro));
        gui.setItem(APP_ITEM_SLOT,    slot("§aColoque a ferramenta aqui", Material.PURPLE_STAINED_GLASS_PANE));
        gui.setItem(APP_CANCEL_SLOT,  botao(Material.RED_STAINED_GLASS_PANE,
                "§cCancelar", "§7Fecha e devolve o item."));
        gui.setItem(APP_CONFIRM_SLOT, botao(Material.GRAY_STAINED_GLASS_PANE,
                "§7Confirmar", "§7Coloque um item equipável primeiro."));

        aplicarSessoes.put(player.getUniqueId(), new AplicarSession(gui, livro, null, heldSlot));
        player.openInventory(gui);
    }

    private void atualizarGuiAplicar(Player player) {
        AplicarSession session = aplicarSessoes.get(player.getUniqueId());
        if (session == null) return;

        Inventory gui    = session.gui();
        ItemStack noSlot = getItemReal(gui, APP_ITEM_SLOT);

        aplicarSessoes.put(player.getUniqueId(),
                new AplicarSession(gui, session.livro(), noSlot, session.heldSlot()));

        if (noSlot == null) {
            gui.setItem(APP_CONFIRM_SLOT, botao(Material.GRAY_STAINED_GLASS_PANE,
                    "§7Confirmar", "§7Coloque um item equipável."));
            return;
        }

        if (!isEquipavel(noSlot)) {
            gui.setItem(APP_CONFIRM_SLOT, botao(Material.RED_STAINED_GLASS_PANE,
                    "§cItem inválido",
                    "§7Este item não aceita encantamentos.",
                    "§7Use armas, armaduras ou ferramentas."));
            return;
        }

        String motivo = verificarIncompatibilidade(session.livro(), noSlot);
        if (motivo != null) {
            gui.setItem(APP_CONFIRM_SLOT, botao(Material.RED_STAINED_GLASS_PANE,
                    "§cIncompatível", "§7" + motivo));
            return;
        }

        gui.setItem(APP_CONFIRM_SLOT, botao(Material.GREEN_STAINED_GLASS_PANE,
                "§aConfirmar",
                "§7O encantamento será aplicado.",
                "§7Custo: §c" + XP_APLICAR + " níveis de XP"));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Eventos de clique no inventário
    // ─────────────────────────────────────────────────────────────────────────

    @EventHandler
    public void onInventoryClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player player)) return;
        UUID uuid = player.getUniqueId();

        // ── GUI do Extrator ───────────────────────────────────────────────────
        ExtratorSession exSession = extratorSessoes.get(uuid);
        if (exSession != null && e.getView().getTopInventory().equals(exSession.gui())) {
            int slot = e.getRawSlot();

            // Cliques no inventário do player (parte inferior) — deixa passar livremente,
            // mas bloqueia shift-click pra não autofill em slots errados da GUI
            if (slot >= EXT_SIZE) {
                if (e.getClick() == ClickType.SHIFT_LEFT || e.getClick() == ClickType.SHIFT_RIGHT) {
                    e.setCancelled(true);
                }
                return;
            }

            if (slot == EXT_ITEM_SLOT) {
                // Bloqueia double-click no slot do item (coletaria itens similares)
                if (e.getClick() == ClickType.DOUBLE_CLICK
                        || e.getClick() == ClickType.SHIFT_LEFT
                        || e.getClick() == ClickType.SHIFT_RIGHT) {
                    e.setCancelled(true);
                    return;
                }
                Bukkit.getScheduler().runTaskLater(plugin,
                        () -> atualizarGuiExtrator(player), 1L);
                return;
            }

            // Cancela qualquer interação em outros slots da GUI superior
            e.setCancelled(true);

            // FIX: bloqueia double-click mesmo nos slots de glass
            if (e.getClick() == ClickType.DOUBLE_CLICK) return;

            if (slot >= EXT_ENCHANT_START && slot < EXT_ENCHANT_START + 9) {
                ItemStack noSlot = getItemReal(exSession.gui(), EXT_ITEM_SLOT);
                if (noSlot == null) return;

                List<EnchantEntry> lista = coletarEncantamentos(noSlot);
                int idx = slot - EXT_ENCHANT_START;
                if (idx >= lista.size()) return;

                String novaChave = lista.get(idx).chave();
                String atual     = exSession.enchantSelecionado();
                extratorSessoes.put(uuid, new ExtratorSession(
                        exSession.gui(), noSlot,
                        novaChave.equals(atual) ? null : novaChave));
                atualizarGuiExtrator(player);
                return;
            }

            if (slot == EXT_CANCEL_SLOT)  { cancelarExtrator(player); return; }
            if (slot == EXT_CONFIRM_SLOT) { confirmarExtracao(player); }
            return;
        }

        // ── GUI do Livro ──────────────────────────────────────────────────────
        AplicarSession appSession = aplicarSessoes.get(uuid);
        if (appSession != null && e.getView().getTopInventory().equals(appSession.gui())) {
            int slot = e.getRawSlot();

            // Cliques no inventário do player (parte inferior) — deixa passar,
            // bloqueia apenas shift-click pra não autofill na GUI
            if (slot >= APP_SIZE) {
                if (e.getClick() == ClickType.SHIFT_LEFT || e.getClick() == ClickType.SHIFT_RIGHT) {
                    e.setCancelled(true);
                }
                return;
            }

            if (slot == APP_ITEM_SLOT) {
                // Bloqueia double-click no slot do item
                if (e.getClick() == ClickType.DOUBLE_CLICK
                        || e.getClick() == ClickType.SHIFT_LEFT
                        || e.getClick() == ClickType.SHIFT_RIGHT) {
                    e.setCancelled(true);
                    return;
                }
                Bukkit.getScheduler().runTaskLater(plugin,
                        () -> atualizarGuiAplicar(player), 1L);
                return;
            }

            e.setCancelled(true);

            if (e.getClick() == ClickType.DOUBLE_CLICK) return;

            if (slot == APP_CANCEL_SLOT)  { cancelarAplicar(player); return; }
            if (slot == APP_CONFIRM_SLOT) { confirmarAplicacao(player); }
        }
    }

    /** Impede arrastar itens para slots protegidos das GUIs. */
    @EventHandler
    public void onInventoryDrag(InventoryDragEvent e) {
        if (!(e.getWhoClicked() instanceof Player player)) return;
        UUID uuid = player.getUniqueId();

        ExtratorSession exSession  = extratorSessoes.get(uuid);
        AplicarSession  appSession = aplicarSessoes.get(uuid);
        if (exSession == null && appSession == null) return;

        int tamanho = (exSession != null) ? EXT_SIZE : APP_SIZE;
        boolean arrastouNaGui = e.getRawSlots().stream().anyMatch(s -> s < tamanho);
        if (arrastouNaGui) e.setCancelled(true);
    }

    /**
     * FIX: distingue fechamento intencional (cancelar/confirmar) de fechamento
     * pelo Escape. Só devolve o item se foi o Escape.
     */
    @EventHandler
    public void onInventoryClose(InventoryCloseEvent e) {
        if (!(e.getPlayer() instanceof Player player)) return;
        UUID uuid = player.getUniqueId();

        // Se o fechamento foi iniciado por nós, apenas limpa o flag — o método
        // chamador (cancelar/confirmar) já tratou o item corretamente.
        if (fechandoIntencionalmente.remove(uuid)) return;

        // Fechou pelo Escape → devolve o item do slot se houver
        ExtratorSession exSession = extratorSessoes.remove(uuid);
        if (exSession != null)
            devolverItemDoSlot(player, exSession.gui(), EXT_ITEM_SLOT);

        AplicarSession appSession = aplicarSessoes.remove(uuid);
        if (appSession != null)
            devolverItemDoSlot(player, appSession.gui(), APP_ITEM_SLOT);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Lógica de confirmação
    // ─────────────────────────────────────────────────────────────────────────

    private void confirmarExtracao(Player player) {
        ExtratorSession session = extratorSessoes.get(player.getUniqueId());
        if (session == null) return;

        if (session.enchantSelecionado() == null) {
            player.sendMessage(comp("§cSelecione um encantamento primeiro."));
            return;
        }

        ItemStack itemNoSlot = getItemReal(session.gui(), EXT_ITEM_SLOT);
        if (itemNoSlot == null) {
            player.sendMessage(comp("§cNenhum item no slot."));
            return;
        }

        if (player.getLevel() < XP_EXTRAIR) {
            player.sendMessage(comp("§cVocê precisa de §e" + XP_EXTRAIR + " níveis de XP§c para extrair."));
            return;
        }

        String    chave = session.enchantSelecionado();
        ItemStack livroResult;

        if (chave.startsWith("custom:")) {
            CustomEnchant ce    = CustomEnchant.valueOf(chave.substring(7));
            int           level = CustomEnchantManager.getLevel(itemNoSlot, ce);
            CustomEnchantManager.removeEnchant(itemNoSlot, ce);
            livroResult = criarLivroCustom(ce, level);

        } else {
            Enchantment ench  = Enchantment.getByKey(NamespacedKey.minecraft(chave));
            int         level = (ench != null) ? itemNoSlot.getItemMeta().getEnchantLevel(ench) : 1;
            ItemMeta    m     = itemNoSlot.getItemMeta();
            if (ench != null) m.removeEnchant(ench);
            itemNoSlot.setItemMeta(m);

            ItemStack              novoLivro = new ItemStack(Material.ENCHANTED_BOOK);
            EnchantmentStorageMeta lm        = (EnchantmentStorageMeta) novoLivro.getItemMeta();
            if (ench != null) lm.addStoredEnchant(ench, level, true);
            novoLivro.setItemMeta(lm);
            livroResult = novoLivro;
        }

        player.setLevel(player.getLevel() - XP_EXTRAIR);
        session.gui().setItem(EXT_ITEM_SLOT, null);
        extratorSessoes.remove(player.getUniqueId());
        fecharIntencional(player);

        player.getInventory().addItem(itemNoSlot);
        player.getInventory().addItem(livroResult);
        efeitos(player);
        player.sendMessage(comp("§a✦ Encantamento extraído com sucesso!"));
    }

    private void confirmarAplicacao(Player player) {
        AplicarSession session = aplicarSessoes.get(player.getUniqueId());
        if (session == null) return;

        ItemStack itemNoSlot = getItemReal(session.gui(), APP_ITEM_SLOT);
        if (itemNoSlot == null || !isEquipavel(itemNoSlot)) {
            player.sendMessage(comp("§cColoque um item equipável no slot."));
            return;
        }

        String motivo = verificarIncompatibilidade(session.livro(), itemNoSlot);
        if (motivo != null) {
            player.sendMessage(comp("§cIncompatível: §7" + motivo));
            return;
        }

        if (player.getLevel() < XP_APLICAR) {
            player.sendMessage(comp("§cVocê precisa de §e" + XP_APLICAR + " níveis de XP§c para aplicar."));
            return;
        }

        // Aplica encantamento(s)
        ItemStack livro = session.livro();
        if (isLivroCustomStored(livro)) {
            String   stored = livro.getItemMeta().getPersistentDataContainer()
                    .get(KEY_CUSTOM_STORED, PersistentDataType.STRING);
            String[] p      = stored.split(":");
            try {
                CustomEnchant ce       = CustomEnchant.valueOf(p[0]);
                int           level    = Integer.parseInt(p[1]);
                int           nivelAtual = CustomEnchantManager.getLevel(itemNoSlot, ce);
                CustomEnchantManager.addEnchant(itemNoSlot, ce, Math.max(level, nivelAtual));
            } catch (Exception ex) {
                player.sendMessage(comp("§cLivro corrompido."));
                return;
            }
        } else {
            EnchantmentStorageMeta sm   = (EnchantmentStorageMeta) livro.getItemMeta();
            ItemMeta               meta = itemNoSlot.getItemMeta();
            sm.getStoredEnchants().forEach((ench, lvl) -> meta.addEnchant(ench, lvl, true));
            itemNoSlot.setItemMeta(meta);
        }

        player.setLevel(player.getLevel() - XP_APLICAR);

        // FIX: consome o livro pelo slot exato onde estava quando abriu a GUI,
        // evitando remover o livro errado se o player tiver vários encantados.
        consumirDaSlotExato(player, session.heldSlot(), livro);

        session.gui().setItem(APP_ITEM_SLOT, null);
        aplicarSessoes.remove(player.getUniqueId());
        fecharIntencional(player);

        player.getInventory().addItem(itemNoSlot);
        efeitos(player);
        player.sendMessage(comp("§a✦ Encantamento aplicado com sucesso!"));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Cancelar
    // ─────────────────────────────────────────────────────────────────────────

    private void cancelarExtrator(Player player) {
        ExtratorSession session = extratorSessoes.remove(player.getUniqueId());
        if (session != null) devolverItemDoSlot(player, session.gui(), EXT_ITEM_SLOT);
        fecharIntencional(player);
    }

    private void cancelarAplicar(Player player) {
        AplicarSession session = aplicarSessoes.remove(player.getUniqueId());
        if (session != null) devolverItemDoSlot(player, session.gui(), APP_ITEM_SLOT);
        fecharIntencional(player);
    }

    /** Marca que o próximo fechamento é intencional e fecha o inventário. */
    private void fecharIntencional(Player player) {
        fechandoIntencionalmente.add(player.getUniqueId());
        player.closeInventory();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Verificação de compatibilidade
    // ─────────────────────────────────────────────────────────────────────────

    /** Retorna null se compatível, ou mensagem de erro se não. */
    private String verificarIncompatibilidade(ItemStack livro, ItemStack alvo) {
        if (isLivroCustomStored(livro)) return null; // custom só precisa ser equipável

        EnchantmentStorageMeta sm       = (EnchantmentStorageMeta) livro.getItemMeta();
        ItemMeta               alvoMeta = alvo.getItemMeta();

        for (Map.Entry<Enchantment, Integer> entry : sm.getStoredEnchants().entrySet()) {
            Enchantment ench = entry.getKey();
            if (!ench.canEnchantItem(alvo))
                return formatarEnchant(ench.getKey().getKey()) + " não é compatível com este item.";

            for (Enchantment existente : alvoMeta.getEnchants().keySet()) {
                if (existente.conflictsWith(ench) || ench.conflictsWith(existente))
                    return formatarEnchant(ench.getKey().getKey()) + " conflita com encantamento existente.";
            }
        }
        return null;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Utilitários privados
    // ─────────────────────────────────────────────────────────────────────────

    private List<EnchantEntry> coletarEncantamentos(ItemStack item) {
        List<EnchantEntry> lista = new ArrayList<>();
        if (item == null || !item.hasItemMeta()) return lista;
        item.getItemMeta().getEnchants().forEach((ench, lvl) ->
                lista.add(new EnchantEntry(
                        ench.getKey().getKey(),
                        formatarEnchant(ench.getKey().getKey()) + " " + toRoman(lvl))));
        for (CustomEnchant ce : CustomEnchant.values()) {
            int lvl = CustomEnchantManager.getLevel(item, ce);
            if (lvl > 0)
                lista.add(new EnchantEntry(
                        "custom:" + ce.name(),
                        "✦ " + ce.getDisplayName() + " " + toRoman(lvl)));
        }
        return lista;
    }

    /** Retorna o item no slot ou null se for placeholder de vidro. */
    private ItemStack getItemReal(Inventory gui, int slot) {
        ItemStack item = gui.getItem(slot);
        if (item == null || item.getType().isAir()) return null;
        if (item.getType() == Material.GRAY_STAINED_GLASS_PANE
                || item.getType() == Material.PURPLE_STAINED_GLASS_PANE) return null;
        return item;
    }

    private void devolverItemDoSlot(Player player, Inventory gui, int slot) {
        ItemStack item = getItemReal(gui, slot);
        if (item != null) {
            gui.setItem(slot, null);
            player.getInventory().addItem(item);
        }
    }

    /**
     * FIX: consome o livro do slot exato onde estava na hora de abrir a GUI.
     * Garante que nunca remove o livro errado quando o player tem vários.
     * Só faz fallback por tipo se o slot foi substituído por algum motivo.
     */
    private void consumirDaSlotExato(Player player, int heldSlot, ItemStack alvo) {
        PlayerInventory inv  = player.getInventory();
        ItemStack       curr = inv.getItem(heldSlot);

        // Slot original ainda tem o livro correto?
        if (curr != null && curr.getType() == alvo.getType()
                && temMesmoPdc(curr, alvo)) {
            if (curr.getAmount() > 1) curr.setAmount(curr.getAmount() - 1);
            else inv.setItem(heldSlot, null);
            return;
        }

        // Fallback: busca pelo PDC exato (para livros custom) ou por tipo (vanilla)
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack c = inv.getItem(i);
            if (c == null || c.getType() != alvo.getType()) continue;
            if (!temMesmoPdc(c, alvo)) continue;
            if (c.getAmount() > 1) c.setAmount(c.getAmount() - 1);
            else inv.setItem(i, null);
            return;
        }
    }

    /**
     * Verifica se dois livros encantados têm o mesmo conteúdo de PDC relevante.
     * Para livros custom: compara a string KEY_CUSTOM_STORED.
     * Para vanilla: considera iguais (mesmo tipo basta para o fallback).
     */
    private boolean temMesmoPdc(ItemStack a, ItemStack b) {
        if (!a.hasItemMeta() || !b.hasItemMeta()) return true;
        String pdcA = a.getItemMeta().getPersistentDataContainer()
                .get(KEY_CUSTOM_STORED, PersistentDataType.STRING);
        String pdcB = b.getItemMeta().getPersistentDataContainer()
                .get(KEY_CUSTOM_STORED, PersistentDataType.STRING);
        if (pdcA == null && pdcB == null) return true;  // ambos vanilla
        return Objects.equals(pdcA, pdcB);
    }

    private void preencherGlass(Inventory gui, Material mat, int tamanho) {
        ItemStack g = glassVazio(mat);
        for (int i = 0; i < tamanho; i++) gui.setItem(i, g);
    }

    private ItemStack glassVazio(Material mat) {
        ItemStack item = new ItemStack(mat);
        ItemMeta  m    = item.getItemMeta();
        m.displayName(Component.empty());
        m.lore(Collections.emptyList());
        item.setItemMeta(m);
        return item;
    }

    private ItemStack slot(String nome, Material mat) {
        return botao(mat, nome);
    }

    private ItemStack botao(Material mat, String... linhas) {
        ItemStack item = new ItemStack(mat);
        ItemMeta  m    = item.getItemMeta();
        if (linhas.length > 0) m.displayName(comp(linhas[0]));
        if (linhas.length > 1) {
            List<Component> lore = new ArrayList<>();
            for (int i = 1; i < linhas.length; i++) lore.add(comp(linhas[i]));
            m.lore(lore);
        }
        item.setItemMeta(m);
        return item;
    }

    private ItemStack botaoEnchantInfo(ItemStack livro) {
        if (isLivroCustomStored(livro)) {
            String stored = livro.getItemMeta().getPersistentDataContainer()
                    .get(KEY_CUSTOM_STORED, PersistentDataType.STRING);
            try {
                String[] p   = stored.split(":");
                CustomEnchant ce  = CustomEnchant.valueOf(p[0]);
                int           lvl = Integer.parseInt(p[1]);
                return botao(Material.ENCHANTED_BOOK,
                        "§5✦ " + ce.getDisplayName() + " " + toRoman(lvl),
                        "§8Encantamento da Ruína",
                        "§7Custo: §c" + XP_APLICAR + " níveis de XP");
            } catch (Exception ex) {
                return botao(Material.ENCHANTED_BOOK, "§cLivro inválido");
            }
        }
        EnchantmentStorageMeta sm    = (EnchantmentStorageMeta) livro.getItemMeta();
        List<String>           linhas = new ArrayList<>();
        linhas.add("§eEncantamentos do livro:");
        sm.getStoredEnchants().forEach((ench, lvl) ->
                linhas.add("§7- " + formatarEnchant(ench.getKey().getKey()) + " " + toRoman(lvl)));
        linhas.add("§7Custo: §c" + XP_APLICAR + " níveis de XP");
        return botao(Material.ENCHANTED_BOOK, linhas.toArray(new String[0]));
    }

    private void efeitos(Player player) {
        player.getWorld().playSound(player.getLocation(),
                Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1f, 1.2f);
        player.getWorld().spawnParticle(Particle.ENCHANT,
                player.getLocation().add(0, 1, 0), 30, 0.5, 0.5, 0.5);
    }

    private Component comp(String texto) {
        return LegacyComponentSerializer.legacySection()
                .deserialize(texto)
                .decoration(TextDecoration.ITALIC, false);
    }

    private Component legacy(String texto) {
        return LegacyComponentSerializer.legacySection().deserialize(texto);
    }

    private String formatarEnchant(String key) {
        String s = key.replace("_", " ").toLowerCase();
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private String toRoman(int n) {
        return switch (n) {
            case 1 -> "I"; case 2 -> "II"; case 3 -> "III";
            case 4 -> "IV"; case 5 -> "V"; default -> String.valueOf(n);
        };
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Records internos
    // ─────────────────────────────────────────────────────────────────────────

    private record ExtratorSession(
            Inventory gui,
            ItemStack itemNoSlot,
            String    enchantSelecionado
    ) {}

    private record AplicarSession(
            Inventory gui,
            ItemStack livro,
            ItemStack itemNoSlot,
            int       heldSlot            // slot exato do livro no inventário do player
    ) {}

    private record EnchantEntry(String chave, String nome) {}
}