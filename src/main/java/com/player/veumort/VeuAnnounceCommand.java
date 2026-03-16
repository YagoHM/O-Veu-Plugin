package com.player.veumort;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * /veuanuncio <mensagem>
 *
 * Envia uma mensagem [Véu] em roxo para todos os players online,
 * acompanhada de um som de alerta.
 *
 * Permissão: veumort.admin  (ou op)
 */
public class VeuAnnounceCommand implements CommandExecutor {

    @Override
    public boolean onCommand(final CommandSender sender,
                             final Command cmd,
                             final String label,
                             final String[] args) {

        if (!cmd.getName().equalsIgnoreCase("veuanuncio")) return false;

        if (!sender.hasPermission("veumort.admin") && !sender.isOp()) {
            sender.sendMessage("§cVocê não tem permissão para usar este comando.");
            return true;
        }

        if (args.length == 0) {
            sender.sendMessage("§cUso: /veuanuncio <mensagem>");
            return true;
        }

        // Junta todos os args em uma única string, suportando & para cores
        String rawMsg = String.join(" ", args)
                .replace("&0", "§0").replace("&1", "§1").replace("&2", "§2")
                .replace("&3", "§3").replace("&4", "§4").replace("&5", "§5")
                .replace("&6", "§6").replace("&7", "§7").replace("&8", "§8")
                .replace("&9", "§9").replace("&a", "§a").replace("&b", "§b")
                .replace("&c", "§c").replace("&d", "§d").replace("&e", "§e")
                .replace("&f", "§f").replace("&l", "§l").replace("&o", "§o")
                .replace("&n", "§n").replace("&m", "§m").replace("&k", "§k")
                .replace("&r", "§r");

        // ── Linha separadora e mensagem formatada ─────────────────────────
        String separador = "§5§m──────────────────────────────§r";
        String linha1    = separador;
        String linha2    = "  §5§l✦ §5[§dVéu§5] §r§f" + rawMsg;
        String linha3    = separador;

        Bukkit.broadcastMessage("");
        Bukkit.broadcastMessage(linha1);
        Bukkit.broadcastMessage(linha2);
        Bukkit.broadcastMessage(linha3);
        Bukkit.broadcastMessage("");

        // ── Som tocado para cada player online ────────────────────────────
        for (Player p : Bukkit.getOnlinePlayers()) {
            // Som principal — chamada de atenção
            p.playSound(p.getLocation(), Sound.BLOCK_BELL_USE,           1.5f, 0.6f);
            // Eco roxo do Véu
            p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.2f, 0.5f);
            // Leve whoosh misterioso
            p.playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT,  0.6f, 0.3f);
        }

        // Confirmação para quem enviou (se for console/command block, não toca som)
        sender.sendMessage("§5[Véu] §7Anúncio enviado para §f" +
                Bukkit.getOnlinePlayers().size() + "§7 player(s).");

        return true;
    }
}