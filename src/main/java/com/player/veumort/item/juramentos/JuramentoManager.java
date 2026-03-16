package com.player.veumort.item.juramentos;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.*;

/**
 * Gerenciador central dos Juramentos do Véu.
 *
 * ── Suporte a múltiplos juramentos por player ────────────────────────────────
 *   Um jogador pode carregar N maces simultaneamente (uma por juramento).
 *
 * ── Persistência ─────────────────────────────────────────────────────────────
 *   Os juramentos são salvos em plugins/VeuPlugin/juramentos.yml.
 *   Salvamento ocorre a cada modificação; carregamento no onEnable.
 *
 * ── Verificação pós-reload ───────────────────────────────────────────────────
 *   verificarMacesOnline() / verificarMacesDoPlayer() restauram maces
 *   ausentes do inventário de players com juramento registrado.
 */
public class JuramentoManager {

    private static JavaPlugin plugin;
    private static File       dataFile;

    /** Todas as instâncias registradas (id -> JuramentoBase). */
    private static final Map<String, JuramentoBase> instancias = new LinkedHashMap<>();

    /**
     * Juramentos ativos por jogador.
     * UUID -> Set de IDs de juramentos (suporta múltiplos por player).
     */
    private static final Map<UUID, Set<String>> juramentosAtivos = new HashMap<>();

    private JuramentoManager() {}

    // ─────────────────────────────────────────────────────────────────────────
    // Setup
    // ─────────────────────────────────────────────────────────────────────────

    public static void init(JavaPlugin p) {
        plugin   = p;
        dataFile = new File(p.getDataFolder(), "juramentos.yml");
        carregarDados();
    }

    /** Registra uma instância de JuramentoBase para uso no sistema. */
    public static void registerInstancia(JuramentoBase base) {
        instancias.put(base.getId().toLowerCase(), base);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Consultas
    // ─────────────────────────────────────────────────────────────────────────

    public static JuramentoBase getInstancia(String id) {
        return instancias.get(id.toLowerCase());
    }

    public static Collection<JuramentoBase> getTodasInstancias() {
        return Collections.unmodifiableCollection(instancias.values());
    }

    /** Verifica se o player possui especificamente este juramento. */
    public static boolean temJuramento(Player player, String id) {
        Set<String> set = juramentosAtivos.get(player.getUniqueId());
        return set != null && set.contains(id.toLowerCase());
    }

    /** Verifica se o player possui pelo menos um juramento. */
    public static boolean temAlgumJuramento(Player player) {
        Set<String> set = juramentosAtivos.get(player.getUniqueId());
        return set != null && !set.isEmpty();
    }

    /**
     * Retorna o ID do primeiro juramento ativo.
     * Mantido para compatibilidade com código legado.
     */
    public static String getJuramentoId(Player player) {
        Set<String> set = juramentosAtivos.get(player.getUniqueId());
        if (set == null || set.isEmpty()) return null;
        return set.iterator().next();
    }

    /**
     * Retorna a instância do primeiro juramento ativo.
     * Mantido para compatibilidade com código legado.
     */
    public static JuramentoBase getJuramento(Player player) {
        String id = getJuramentoId(player);
        return id != null ? instancias.get(id) : null;
    }

    /** Retorna todos os IDs de juramentos ativos do player (imutável). */
    public static Set<String> getJuramentosIds(Player player) {
        Set<String> set = juramentosAtivos.get(player.getUniqueId());
        return set != null
                ? Collections.unmodifiableSet(set)
                : Collections.emptySet();
    }

    /** Retorna todas as instâncias de juramentos ativos do player. */
    public static List<JuramentoBase> getJuramentos(Player player) {
        Set<String> ids = juramentosAtivos.getOrDefault(player.getUniqueId(), Collections.emptySet());
        List<JuramentoBase> result = new ArrayList<>();
        for (String id : ids) {
            JuramentoBase jur = instancias.get(id);
            if (jur != null) result.add(jur);
        }
        return result;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Modificação
    // ─────────────────────────────────────────────────────────────────────────

    /** Concede um juramento ao player. Permite múltiplos juramentos. */
    public static void conceder(Player player, JuramentoBase juramento) {
        juramentosAtivos
                .computeIfAbsent(player.getUniqueId(), k -> new LinkedHashSet<>())
                .add(juramento.getId().toLowerCase());
        salvarDados();
    }

    /** Remove um juramento específico do player. */
    public static void remover(Player player, String juramentoId) {
        Set<String> set = juramentosAtivos.get(player.getUniqueId());
        if (set != null) {
            set.remove(juramentoId.toLowerCase());
            if (set.isEmpty()) juramentosAtivos.remove(player.getUniqueId());
        }
        salvarDados();
    }

    /** Remove todos os juramentos do player. */
    public static void removerTodos(Player player) {
        juramentosAtivos.remove(player.getUniqueId());
        salvarDados();
    }

    /**
     * Remove o primeiro juramento ativo do player.
     * Mantido para compatibilidade com código legado.
     */
    public static void remover(Player player) {
        String id = getJuramentoId(player);
        if (id != null) remover(player, id);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Persistência
    // ─────────────────────────────────────────────────────────────────────────

    /** Salva todos os juramentos ativos em juramentos.yml. */
    public static void salvarDados() {
        if (plugin == null || dataFile == null) return;
        plugin.getDataFolder().mkdirs();

        FileConfiguration cfg = new YamlConfiguration();
        for (Map.Entry<UUID, Set<String>> entry : juramentosAtivos.entrySet()) {
            if (!entry.getValue().isEmpty()) {
                cfg.set("players." + entry.getKey(), new ArrayList<>(entry.getValue()));
            }
        }
        try {
            cfg.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().warning("[Juramentos] Falha ao salvar juramentos.yml: " + e.getMessage());
        }
    }

    /** Carrega juramentos do arquivo (chamado no onEnable). */
    public static void carregarDados() {
        if (dataFile == null || !dataFile.exists()) return;

        FileConfiguration cfg = YamlConfiguration.loadConfiguration(dataFile);
        if (!cfg.isConfigurationSection("players")) return;

        for (String uuidStr : cfg.getConfigurationSection("players").getKeys(false)) {
            try {
                UUID         uuid = UUID.fromString(uuidStr);
                List<String> ids  = cfg.getStringList("players." + uuidStr);
                if (!ids.isEmpty()) {
                    juramentosAtivos.put(uuid, new LinkedHashSet<>(ids));
                }
            } catch (IllegalArgumentException ignored) {
                plugin.getLogger().warning("[Juramentos] UUID inválido ignorado: " + uuidStr);
            }
        }

        plugin.getLogger().info("[Juramentos] " + juramentosAtivos.size() + " jogador(es) com juramento(s) carregado(s).");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Verificação pós-reload
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Verifica todos os players ONLINE e restaura maces ausentes.
     * Chamado no onEnable após registrar todas as instâncias.
     */
    public static void verificarMacesOnline() {
        int total = 0;
        for (Player player : Bukkit.getOnlinePlayers()) {
            total += verificarMacesDoPlayer(player);
        }
        if (total > 0) {
            plugin.getLogger().info("[Juramentos] " + total + " mace(s) restaurada(s) a players online.");
        }
    }

    /**
     * Verifica e restaura maces ausentes de um player específico.
     *
     * @return Quantidade de maces restauradas.
     */
    public static int verificarMacesDoPlayer(Player player) {
        Set<String> ids = juramentosAtivos.getOrDefault(player.getUniqueId(), Collections.emptySet());
        if (ids.isEmpty()) return 0;

        int restauradas = 0;
        for (String id : ids) {
            JuramentoBase jur = instancias.get(id);
            if (jur == null) continue; // juramento registrado no yml mas não no código

            boolean temMace = false;
            for (ItemStack item : player.getInventory().getContents()) {
                if (jur.ehMaceDesteJuramento(item)) { temMace = true; break; }
            }

            if (!temMace) {
                player.getInventory().addItem(jur.criarMace());
                player.sendMessage(legacy(
                        "§8[Véu] §7O Véu restaurou sua mace §5" + jur.getNome() + "§7 após o reload."));
                restauradas++;
            }
        }
        return restauradas;
    }

    // ─────────────────────────────────────────────────────────────────────────

    private static Component legacy(String s) {
        return LegacyComponentSerializer.legacySection()
                .deserialize(s).decoration(TextDecoration.ITALIC, false);
    }
}