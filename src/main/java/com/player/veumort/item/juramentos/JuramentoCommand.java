package com.player.veumort.item.juramentos;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Executor de todos os comandos do sistema de Juramentos.
 *
 * ── Comandos admin (requer OP) ────────────────────────────────────────────────
 *  /juramento <player> <tipo>           — envia convite de juramento
 *  /verificarjuramento [player]         — lista todos os juramentos ativos
 *  /resetcooldown [player]              — zera cooldowns de skills
 *  /quebrarjuramento <player> <tipo>    — força remoção; dá "Juramento Quebrado"
 *
 * ── Comandos do portador ──────────────────────────────────────────────────────
 *  /aceitarjuramento                    — aceita o convite pendente
 *  /deserdarJuramento<Tipo>             — abre mão do juramento específico
 *    Ex: /deserdarJuramentoTransitus    (definido em MaceTravessia)
 *
 * ── Roteamento de /deserdar ───────────────────────────────────────────────────
 *  O onCommand detecta automaticamente qual juramento corresponde ao comando
 *  chamado, consultando JuramentoBase#getComandoDeserdar() de cada instância.
 *  Não é necessário um case fixo para cada mace futura.
 */
public class JuramentoCommand implements CommandExecutor, TabCompleter {

    private final JavaPlugin              plugin;
    private final JuramentoConvite        convite;
    private final JuramentoPlayerListener playerListener;

    public JuramentoCommand(JavaPlugin plugin, JuramentoConvite convite,
                            JuramentoPlayerListener playerListener) {
        this.plugin         = plugin;
        this.convite        = convite;
        this.playerListener = playerListener;
    }

    // ─────────────────────────────────────────────────────────────────────────

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        String nome = cmd.getName().toLowerCase();

        // Roteamento fixo para comandos conhecidos
        return switch (nome) {
            case "juramento"          -> cmdDarJuramento(sender, args);
            case "aceitarjuramento"   -> cmdAceitar(sender);
            case "verificarjuramento" -> cmdVerificar(sender, args);
            case "resetcooldown"      -> cmdResetCooldown(sender, args);
            case "quebrarjuramento"   -> cmdQuebrar(sender, args);
            default -> {
                // Roteamento dinâmico: /deserdarJuramento<Tipo> de cada mace
                for (JuramentoBase jur : JuramentoManager.getTodasInstancias()) {
                    if (nome.equalsIgnoreCase(jur.getComandoDeserdar())) {
                        yield cmdDeserdar(sender, jur);
                    }
                }
                yield false;
            }
        };
    }

    // ── /juramento <player> <tipo> ────────────────────────────────────────────

    private boolean cmdDarJuramento(CommandSender sender, String[] args) {
        if (!sender.isOp()) {
            sender.sendMessage(legacy("§cVocê não tem permissão para conceder juramentos."));
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage(legacy("§cUso: /juramento <player> <tipo>"));
            sender.sendMessage(legacy("§8Tipos: " + tiposDisponiveis()));
            return true;
        }

        Player alvo = Bukkit.getPlayer(args[0]);
        if (alvo == null) {
            sender.sendMessage(legacy("§cJogador '§7" + args[0] + "§c' não encontrado."));
            return true;
        }

        JuramentoBase jur = JuramentoManager.getInstancia(args[1]);
        if (jur == null) {
            sender.sendMessage(legacy("§cJuramento desconhecido: §7" + args[1]));
            sender.sendMessage(legacy("§8Disponíveis: " + tiposDisponiveis()));
            return true;
        }

        // Com múltiplos juramentos permitidos, a verificação é por tipo específico
        if (JuramentoManager.temJuramento(alvo, jur.getId())) {
            sender.sendMessage(legacy(
                    "§7" + alvo.getName() + " §cjá possui o §d" + jur.getNome() + "§c."));
            return true;
        }

        convite.enviarConvite(alvo, jur);
        sender.sendMessage(legacy(
                "§8[Véu] §7Convite de §d" + jur.getNome() +
                        " §7enviado para §d" + alvo.getName() + "§7."));
        return true;
    }

    // ── /aceitarjuramento ─────────────────────────────────────────────────────

    private boolean cmdAceitar(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(legacy("§cApenas jogadores podem aceitar juramentos."));
            return true;
        }
        if (!convite.temConvite(player)) {
            player.sendMessage(legacy("§8[Véu] §7O Véu ainda não te chamou. Você não possui convite pendente."));
            return true;
        }

        String        id  = convite.getConviteId(player);
        JuramentoBase jur = JuramentoManager.getInstancia(id);

        if (jur == null) {
            player.sendMessage(legacy("§cErro interno: juramento não encontrado."));
            convite.removerConvite(player);
            return true;
        }

        convite.removerConvite(player);
        JuramentoManager.conceder(player, jur);
        jur.aoAceitar(player);
        return true;
    }

    // ── /verificarjuramento [player] ──────────────────────────────────────────

    private boolean cmdVerificar(CommandSender sender, String[] args) {
        Player alvo;
        if (args.length > 0) {
            if (!sender.isOp()) {
                sender.sendMessage(legacy("§cVocê não tem permissão para verificar outros jogadores."));
                return true;
            }
            alvo = Bukkit.getPlayer(args[0]);
            if (alvo == null) {
                sender.sendMessage(legacy("§cJogador não encontrado."));
                return true;
            }
        } else {
            if (!(sender instanceof Player)) {
                sender.sendMessage(legacy("§cEspecifique um jogador."));
                return true;
            }
            alvo = (Player) sender;
        }

        Set<String> ids = JuramentoManager.getJuramentosIds(alvo);
        if (ids.isEmpty()) {
            sender.sendMessage(legacy(
                    "§8[Véu] §7O Véu não reconhece nenhum juramento em §d" + alvo.getName() + "§7."));
        } else {
            sender.sendMessage(legacy("§8[Véu] §d" + alvo.getName() + " §7carrega:"));
            for (String id : ids) {
                JuramentoBase jur = JuramentoManager.getInstancia(id);
                String nome = jur != null ? jur.getNome() : id;
                sender.sendMessage(legacy("  §8✦ §5" + nome));
            }
        }
        return true;
    }

    // ── /resetcooldown [player] ───────────────────────────────────────────────

    private boolean cmdResetCooldown(CommandSender sender, String[] args) {
        if (!sender.isOp()) {
            sender.sendMessage(legacy("§cVocê não tem permissão para isso."));
            return true;
        }

        Player alvo;
        if (args.length > 0) {
            alvo = Bukkit.getPlayer(args[0]);
            if (alvo == null) {
                sender.sendMessage(legacy("§cJogador '§7" + args[0] + "§c' não encontrado."));
                return true;
            }
        } else {
            if (!(sender instanceof Player)) {
                sender.sendMessage(legacy("§cEspecifique um jogador ou use como jogador."));
                return true;
            }
            alvo = (Player) sender;
        }

        boolean resetou = false;
        for (JuramentoBase jur : JuramentoManager.getTodasInstancias()) {
            if (jur instanceof CooldownResettable cr) {
                cr.resetarCooldowns(alvo);
                resetou = true;
            }
        }

        if (resetou) {
            sender.sendMessage(legacy(
                    "§8[Véu] §7Cooldowns de §d" + alvo.getName() + " §7foram zerados."));
            if (!alvo.equals(sender))
                alvo.sendMessage(legacy("§8[Véu] §7Seus cooldowns de skills foram zerados por um administrador."));
        } else {
            sender.sendMessage(legacy(
                    "§8[Véu] §7Nenhum juramento com cooldown encontrado para §d" + alvo.getName() + "§7."));
        }
        return true;
    }

    // ── /quebrarjuramento <player> <tipo> ─────────────────────────────────────
    //
    //  Uso exclusivo de admin. Remove a mace jurada do player e entrega
    //  um "Juramento Quebrado" (mace sem encantamentos, nome cinza).
    //  O juramento fica livre para ser concedido a outro jogador.

    private boolean cmdQuebrar(CommandSender sender, String[] args) {
        if (!sender.isOp()) {
            sender.sendMessage(legacy("§cVocê não tem permissão para isso."));
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage(legacy("§cUso: /quebrarjuramento <player> <tipo>"));
            sender.sendMessage(legacy("§8Tipos: " + tiposDisponiveis()));
            return true;
        }

        Player alvo = Bukkit.getPlayer(args[0]);
        if (alvo == null) {
            sender.sendMessage(legacy("§cJogador '§7" + args[0] + "§c' não encontrado."));
            return true;
        }

        JuramentoBase jur = JuramentoManager.getInstancia(args[1]);
        if (jur == null) {
            sender.sendMessage(legacy("§cJuramento desconhecido: §7" + args[1]));
            sender.sendMessage(legacy("§8Disponíveis: " + tiposDisponiveis()));
            return true;
        }

        if (!JuramentoManager.temJuramento(alvo, jur.getId())) {
            sender.sendMessage(legacy(
                    "§7" + alvo.getName() + " §cnão possui o §d" + jur.getNome() + "§c."));
            return true;
        }

        // Remove a mace jurada do inventário
        ItemStack[] conteudo = alvo.getInventory().getContents();
        boolean removeu = false;
        for (int i = 0; i < conteudo.length; i++) {
            if (jur.ehMaceDesteJuramento(conteudo[i])) {
                alvo.getInventory().setItem(i, null);
                removeu = true;
                break;
            }
        }

        // Chama o hook de quebra (para limpar estados internos como BossBars)
        jur.aoQuebrar(alvo);

        // Remove o juramento do manager
        JuramentoManager.remover(alvo, jur.getId());

        // Entrega o "Juramento Quebrado" ao player
        alvo.getInventory().addItem(criarJuramentoQuebrado(jur));

        // Mensagens
        alvo.sendMessage(legacy(
                "§8[Véu] §7O Véu julgou que você não pode mais carregar o §5" + jur.getNome() + "§7."));
        alvo.sendMessage(legacy(
                "§8[Véu] §7Você recebeu um §8Juramento Quebrado §7como lembrança."));

        sender.sendMessage(legacy(
                "§8[Véu] §7Juramento §d" + jur.getNome() +
                        " §7removido de §d" + alvo.getName() +
                        "§7. O juramento está livre para ser concedido."));

        Bukkit.broadcast(legacy(
                "§8§l[§5Véu§8§l] §d" + alvo.getName() +
                        " §7não soube carregar o peso do §5" + jur.getNome() +
                        "§7. O Véu retomou o que era seu."));

        if (removeu) {
            alvo.getWorld().spawnParticle(
                    org.bukkit.Particle.PORTAL,
                    alvo.getLocation().add(0, 1, 0),
                    40, 0.4, 0.5, 0.4, 0.1);
            alvo.getWorld().playSound(
                    alvo.getLocation(),
                    org.bukkit.Sound.ENTITY_WITHER_AMBIENT,
                    0.6f, 0.4f);
        }

        return true;
    }

    // ── /deserdarJuramento<Tipo> ──────────────────────────────────────────────
    //
    //  Apenas o portador pode usar. Remove o juramento voluntariamente.
    //  A mace é destruída e dropada 3 blocos à frente (efeito dramático).

    private boolean cmdDeserdar(CommandSender sender, JuramentoBase jur) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(legacy("§cApenas o portador pode deserdar seu próprio juramento."));
            return true;
        }

        if (!JuramentoManager.temJuramento(player, jur.getId())) {
            player.sendMessage(legacy(
                    "§8[Véu] §7Você não carrega o §5" + jur.getNome() + "§7."));
            return true;
        }

        // Remove a mace do inventário
        ItemStack maceDropada = null;
        ItemStack[] conteudo = player.getInventory().getContents();
        for (int i = 0; i < conteudo.length; i++) {
            if (jur.ehMaceDesteJuramento(conteudo[i])) {
                maceDropada = conteudo[i].clone();
                player.getInventory().setItem(i, null);
                break;
            }
        }

        // Chama hook de quebra
        jur.aoQuebrar(player);

        // Remove o juramento do manager
        JuramentoManager.remover(player, jur.getId());

        // Dropa a mace 3 blocos à frente (única situação em que a mace vai ao chão)
        if (maceDropada != null) {
            org.bukkit.util.Vector direcao = player.getLocation().getDirection().normalize();
            org.bukkit.Location dropLoc = player.getLocation().add(direcao.multiply(3));
            dropLoc.setY(dropLoc.getY() + 0.5);
            org.bukkit.entity.Item itemDropado = player.getWorld().dropItemNaturally(dropLoc, maceDropada);
            // Marca o item para não ser re-concedido pelo onPickup por 5s
            playerListener.registrarItemDeserdado(itemDropado.getUniqueId());
            player.getWorld().spawnParticle(
                    org.bukkit.Particle.PORTAL, dropLoc, 30, 0.3, 0.3, 0.3, 0.08);
            player.getWorld().playSound(
                    dropLoc, org.bukkit.Sound.ENTITY_ENDERMAN_TELEPORT, 0.8f, 0.5f);
        }

        player.sendMessage(legacy(
                "§8[Véu] §7Você abriu mão do §5" + jur.getNome() + "§7. O Véu não esquece."));

        Bukkit.broadcast(legacy(
                "§8§l[§5Véu§8§l] §d" + player.getName() +
                        " §7deserdou o §5" + jur.getNome() +
                        "§7. O vínculo foi dissolvido§8… §7A mace busca um novo portador."));
        return true;
    }

    // ── Criação do item "Juramento Quebrado" ──────────────────────────────────

    /**
     * Mace simples, sem encantamentos, entregue ao player quando o admin
     * usa /quebrarjuramento. Serve de troféu/lembrança.
     */
    private ItemStack criarJuramentoQuebrado(JuramentoBase jur) {
        ItemStack item = new ItemStack(Material.MACE);
        ItemMeta  meta = item.getItemMeta();

        meta.displayName(legacy("§8Juramento Quebrado"));
        meta.lore(List.of(
                legacy(""),
                legacy("  §8§m                                    "),
                legacy(""),
                legacy("  §8O Véu rejeitou este portador."),
                legacy("  §8Origem: §7" + jur.getNome()),
                legacy(""),
                legacy("  §8§m                                    "),
                legacy("")
        ));

        // Sem encantamentos, sem model data — é uma mace comum com visual diferente
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);

        item.setItemMeta(meta);
        return item;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Tab-complete
    // ─────────────────────────────────────────────────────────────────────────

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String label, String[] args) {
        List<String> res  = new ArrayList<>();
        String       nome = cmd.getName().toLowerCase();

        if (nome.equals("juramento") || nome.equals("quebrarjuramento")) {
            if (args.length == 1)
                Bukkit.getOnlinePlayers().stream()
                        .filter(p -> p.getName().toLowerCase().startsWith(args[0].toLowerCase()))
                        .forEach(p -> res.add(p.getName()));
            else if (args.length == 2)
                JuramentoManager.getTodasInstancias().stream()
                        .filter(j -> j.getId().startsWith(args[1].toLowerCase()))
                        .forEach(j -> res.add(j.getId()));
        }

        if ((nome.equals("verificarjuramento") || nome.equals("resetcooldown")) && args.length == 1)
            Bukkit.getOnlinePlayers().stream()
                    .filter(p -> p.getName().toLowerCase().startsWith(args[0].toLowerCase()))
                    .forEach(p -> res.add(p.getName()));

        return res;
    }

    // ─────────────────────────────────────────────────────────────────────────

    private String tiposDisponiveis() {
        if (JuramentoManager.getTodasInstancias().isEmpty()) return "§cnenhum registrado";
        StringBuilder sb = new StringBuilder();
        JuramentoManager.getTodasInstancias().forEach(j -> {
            if (!sb.isEmpty()) sb.append("§8, ");
            sb.append("§7").append(j.getId());
        });
        return sb.toString();
    }

    private Component legacy(String s) {
        return LegacyComponentSerializer.legacySection()
                .deserialize(s).decoration(TextDecoration.ITALIC, false);
    }
}