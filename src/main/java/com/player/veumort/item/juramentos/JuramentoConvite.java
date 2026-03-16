package com.player.veumort.item.juramentos;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Gerencia os convites pendentes de juramento.
 *
 * Fluxo:
 *  1. Admin usa /juramento <player> <tipo>
 *  2. Convite é enviado com som narrativo
 *  3. Player usa /aceitar ou /aceitarJuramento manualmente
 *  4. Juramento é concedido e a mace é despertada
 *
 * Convites expiram em 60 segundos.
 */
public class JuramentoConvite implements Listener {

    private static final long EXPIRACAO_TICKS = 1200L; // 60 segundos

    private final JavaPlugin plugin;
    private final Map<UUID, String> convitesPendentes = new HashMap<>();

    public JuramentoConvite(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Envio de convite
    // ─────────────────────────────────────────────────────────────────────────

    public void enviarConvite(Player player, JuramentoBase juramento) {
        convitesPendentes.put(player.getUniqueId(), juramento.getId());

        // ── Som de chamado do Véu ─────────────────────────────────────────────
        player.playSound(player.getLocation(), Sound.BLOCK_PORTAL_TRIGGER,   0.6f, 0.4f);
        player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_AMBIENT, 0.5f, 0.6f);

        // ── Mensagem narrativa ────────────────────────────────────────────────
        player.sendMessage(legacy(""));
        player.sendMessage(legacy("        §5§l✦ O VÉU TE CHAMA ✦"));
        player.sendMessage(legacy(""));
        player.sendMessage(legacy("  §7O Véu reconheceu sua essência e te oferece o"));
        player.sendMessage(legacy("  §d" + juramento.getNome() + "§7."));
        player.sendMessage(legacy(""));
        player.sendMessage(legacy("  §8\"Se aceitar, uma mace será despertada em suas mãos.\""));
        player.sendMessage(legacy("  §8\"Se falhar, o Véu a retomará.\""));
        player.sendMessage(legacy(""));
        player.sendMessage(legacy("  §7Para aceitar, use: §d/aceitarJuramento"));
        player.sendMessage(legacy("  §8Este convite expira em §760 segundos§8."));
        player.sendMessage(legacy(""));

        // ── Timer de expiração ────────────────────────────────────────────────
        UUID uid = player.getUniqueId();
        String idConvite = juramento.getId();

        new BukkitRunnable() {
            @Override public void run() {
                if (idConvite.equals(convitesPendentes.get(uid))) {
                    convitesPendentes.remove(uid);
                    Player p = plugin.getServer().getPlayer(uid);
                    if (p != null && p.isOnline()) {
                        p.sendMessage(legacy("§8[Véu] §7O chamado do Véu se desfez. O convite expirou."));
                        p.playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_DEATH, 0.4f, 0.5f);
                    }
                }
            }
        }.runTaskLater(plugin, EXPIRACAO_TICKS);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Consultas
    // ─────────────────────────────────────────────────────────────────────────

    public boolean temConvite(Player player)      { return convitesPendentes.containsKey(player.getUniqueId()); }
    public String  getConviteId(Player player)    { return convitesPendentes.get(player.getUniqueId()); }
    public void    removerConvite(Player player)  { convitesPendentes.remove(player.getUniqueId()); }

    // ─────────────────────────────────────────────────────────────────────────

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        convitesPendentes.remove(event.getPlayer().getUniqueId());
    }

    private Component legacy(String s) {
        return LegacyComponentSerializer.legacySection()
                .deserialize(s).decoration(TextDecoration.ITALIC, false);
    }
}