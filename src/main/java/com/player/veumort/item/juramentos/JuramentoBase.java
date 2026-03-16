package com.player.veumort.item.juramentos;

import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Classe base para todos os Juramentos do Véu.
 * Cada mace estende esta classe e implementa seu próprio comportamento.
 */
public abstract class JuramentoBase implements Listener {

    protected final JavaPlugin plugin;

    public JuramentoBase(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /** Identificador único usado nos comandos. Ex: "travessia" */
    public abstract String getId();

    /** Nome de exibição com formatação. Ex: "§dJuramento da Travessia" */
    public abstract String getNome();

    /** Cria e retorna a Mace Jurada para entregar ao portador. */
    public abstract ItemStack criarMace();

    /** Chamado assim que o juramento é aceito pelo jogador. */
    public abstract void aoAceitar(Player player);

    /** Chamado quando o juramento é quebrado (deserdar ou admin). */
    public abstract void aoQuebrar(Player player);

    /** Verifica se o item fornecido é a mace deste juramento. */
    public abstract boolean ehMaceDesteJuramento(ItemStack item);

    /**
     * Nome do comando que o portador usa para deserdar este juramento.
     * Ex: MaceTravessia retorna "deserdarJuramentoTransitus".
     *
     * Padrão: "deserdarJuramento" + ID com primeira letra maiúscula.
     * Sobrescreva nas subclasses para customizar (ex: nome em latim).
     */
    public String getComandoDeserdar() {
        String id = getId();
        return "deserdarJuramento"
                + Character.toUpperCase(id.charAt(0))
                + id.substring(1);
    }
}