package com.player.veumort.ruina.soul;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Gerencia a Essência de cada player.
 * Essência = corações — cada morte por player remove 1 da vítima.
 * Matar um player com mais de 1 coração concede +1 coração ao killer.
 * Mínimo: 1 coração. Máximo: 20 corações (expansível via kill).
 *
 * ── Bugs corrigidos ────────────────────────────────────────────────────────
 * 1) addHeart agora cura +2 HP ao ganhar o coração (antes só aumentava o max
 *    mas o coração ficava vazio — nenhuma mudança visual).
 * 2) getHearts não retorna mais MAX por padrão: jogadores novos começam com
 *    HEARTS_START (5). Antes, como todos tinham 10/10, addHeart era sempre
 *    clampado para 10 e nunca surtia efeito.
 */
public class SoulManager {

    private static final String KEY          = "soul_hearts";
    public  static final int    MIN_HEARTS   = 1;
    public  static final int    MAX_HEARTS   = 50;   // limite superior expansível
    private static final int    HEARTS_START = 10;    // corações iniciais de todo jogador

    private static NamespacedKey key;
    private static JavaPlugin    plugin;

    public static void init(JavaPlugin p) {
        plugin = p;
        key    = new NamespacedKey(p, KEY);
    }

    // ── Getter / Setter ───────────────────────────────────────────────────────

    public static int getHearts(Player player) {
        // Bug corrigido: antes retornava MAX_HEARTS (10) por padrão,
        // impossibilitando o gain de corações já que addHeart era clampado.
        if (!player.getPersistentDataContainer().has(key, PersistentDataType.INTEGER))
            return HEARTS_START;
        return player.getPersistentDataContainer().get(key, PersistentDataType.INTEGER);
    }

    public static void setHearts(Player player, int hearts) {
        int clamped = Math.max(MIN_HEARTS, Math.min(MAX_HEARTS, hearts));
        player.getPersistentDataContainer().set(key, PersistentDataType.INTEGER, clamped);
        applyMaxHealth(player, clamped);
    }

    /**
     * Adiciona 1 coração ao player SE houver espaço abaixo do MAX.
     * Também cura +2 HP (preenche o coração ganho imediatamente).
     *
     * Bug corrigido: antes só aumentava maxHealth mas não curava,
     * então o coração novo ficava vazio e o player não via diferença.
     */
    public static void addHeart(Player player) {
        int atual = getHearts(player);
        if (atual >= MAX_HEARTS) return; // já no máximo, nada a fazer
        setHearts(player, atual + 1);    // aumenta maxHealth via applyMaxHealth

        // Cura o coração recém-ganho (2 HP = 1 coração)
        AttributeInstance attr = player.getAttribute(Attribute.GENERIC_MAX_HEALTH);
        if (attr != null) {
            double novaVida = Math.min(player.getHealth() + 2.0, attr.getValue());
            player.setHealth(novaVida);
        }
    }

    /**
     * Remove 1 coração do player, nunca abaixo do mínimo de 1.
     * Não cura nem dana — apenas ajusta o teto máximo de HP.
     */
    public static void removeHeart(Player player) {
        setHearts(player, getHearts(player) - 1);
    }

    // ── Aplica max health real no player ──────────────────────────────────────

    public static void applyMaxHealth(Player player, int hearts) {
        AttributeInstance attr = player.getAttribute(Attribute.GENERIC_MAX_HEALTH);
        if (attr == null) return;
        double newMax = hearts * 2.0; // 1 coração = 2 HP
        attr.setBaseValue(newMax);
        // Se HP atual excede o novo máximo, corta para evitar HP inválido
        if (player.getHealth() > newMax) {
            player.setHealth(newMax);
        }
    }

    // ── Atualiza ao entrar no servidor ────────────────────────────────────────

    public static void syncOnJoin(Player player) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) applyMaxHealth(player, getHearts(player));
        }, 5L);
    }

    // ── Display na barra de vida ──────────────────────────────────────────────

    public static Component buildEssenceDisplay(Player player) {
        int hearts = getHearts(player);
        return Component.text(String.valueOf(hearts), NamedTextColor.AQUA)
                .decoration(TextDecoration.BOLD, true);
    }
}