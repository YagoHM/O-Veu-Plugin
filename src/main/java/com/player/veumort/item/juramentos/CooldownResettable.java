package com.player.veumort.item.juramentos;

import org.bukkit.entity.Player;

/**
 * Implementar esta interface em qualquer JuramentoBase que possua
 * cooldowns de skills secundárias resetáveis via /resetcooldown.
 */
public interface CooldownResettable {
    void resetarCooldowns(Player player);
}