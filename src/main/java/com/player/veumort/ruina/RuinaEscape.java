package com.player.veumort.ruina;

import com.player.veumort.VeuItems;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import java.util.*;
import java.util.stream.Collectors;

public class RuinaEscape implements Listener {

    private final JavaPlugin plugin;

    public static final int ALTAR_X = 0;
    public static final int ALTAR_Z = -250;

    /** Raio ao redor do altar — players dentro escapam juntos. */
    private static final double RAIO_GRUPO = 20.0;

    private final Set<UUID> saindo = new HashSet<>();

    public RuinaEscape(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        Player player = e.getPlayer();
        if (!player.getWorld().getName().equals("ruins")) return;

        Block block = e.getClickedBlock();
        if (block == null) return;

        double distAltar = Math.sqrt(
                Math.pow(block.getX() - ALTAR_X, 2) + Math.pow(block.getZ() - ALTAR_Z, 2));

        // Crafting table → Bússola
        if (block.getType() == Material.CRAFTING_TABLE && distAltar < 10) {
            e.setCancelled(true);
            tentarCraftarBussola(player);
            return;
        }

        // Amethyst block central → Escape
        if (block.getType() == Material.AMETHYST_BLOCK && distAltar < 5) {
            e.setCancelled(true);
            tentarEscape(player, block.getLocation());
        }
    }

    // =========================================================================
    // CRAFT DA BUSSOLA
    // =========================================================================

    private void tentarCraftarBussola(Player player) {
        int shards    = contarShards(player);
        int netherite = contarNetherite(player);

        if (shards < 8 || netherite < 2) {
            player.sendMessage("§8✦ §5Bússola do Véu §8— ingredientes necessários:");
            player.sendMessage("  §5• §f8x Shard da Essência   §7(você tem: §f" + shards + "§7)");
            player.sendMessage("  §5• §f2x Netherite Scrap     §7(você tem: §f" + netherite + "§7)");
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.5f);
            return;
        }

        removerShards(player, 8);
        removerNetherite(player, 2);

        World ruins = player.getWorld();
        ItemStack bussola = RuinaCompass.criar(ruins);
        player.getInventory().addItem(bussola);

        player.playSound(player.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1f, 1.2f);
        player.sendTitle("§5Bússola do Véu", "§8Forjada. Siga o ponteiro.", 10, 50, 10);
        player.getWorld().spawnParticle(Particle.ENCHANT,
                player.getLocation().add(0, 1, 0), 20, 0.5, 0.5, 0.5, 0.2);
    }

    // =========================================================================
    // ESCAPE COM O CORACAO
    // =========================================================================

    private void tentarEscape(Player player, Location blocoLoc) {
        int shards = contarShards(player);
        ItemStack coracao = getCoracao(player);

        player.sendMessage("§5❖ §lAltar da Ruína §r§8— Portal de Saída");
        player.sendMessage("  §5• §fCoração da Ruína:     "
                + (coracao != null ? "§a✔ §7no inventário" : "§c✘ §7mate O Ilusório"));
        player.sendMessage("  §5• §f64x Shard da Essência: "
                + (shards >= 64 ? "§a✔ " : "§c✘ ") + "§7(" + shards + "/64)");

        if (coracao == null || shards < 64) {
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.5f);
            return;
        }

        if (saindo.contains(player.getUniqueId())) {
            player.sendMessage("§8O portal já está ativo...");
            return;
        }

        // Consome os itens de quem ativou
        if (coracao.getAmount() > 1) coracao.setAmount(coracao.getAmount() - 1);
        else coracao.setAmount(0);
        removerShards(player, 64);

        saindo.add(player.getUniqueId());

        // Coleta players no raio do altar (além de quem ativou)
        List<Player> grupo = player.getWorld().getPlayers().stream()
                .filter(p -> !p.getUniqueId().equals(player.getUniqueId()))
                .filter(p -> p.getGameMode() != GameMode.CREATIVE
                        && p.getGameMode() != GameMode.SPECTATOR)
                .filter(p -> {
                    double dist = Math.sqrt(
                            Math.pow(p.getX() - ALTAR_X, 2) +
                                    Math.pow(p.getZ() - ALTAR_Z, 2));
                    return dist <= RAIO_GRUPO;
                })
                .collect(Collectors.toList());

        // Avisa o grupo que o portal foi aberto
        if (!grupo.isEmpty()) {
            String nomes = grupo.stream().map(Player::getName).collect(Collectors.joining(", "));
            player.sendMessage("§5✦ §7Portal aberto para o grupo: §f" + nomes);
            for (Player membro : grupo) {
                membro.sendTitle("§5O Véu se abre", "§7" + player.getName() + " abriu o portal!", 10, 160, 10);
                membro.playSound(membro.getLocation(), Sound.BLOCK_END_PORTAL_SPAWN, 1.5f, 0.4f);
                saindo.add(membro.getUniqueId());
            }
        }

        ativarPortal(player, blocoLoc, grupo);
    }

    private void ativarPortal(Player ativador, Location blocoLoc, List<Player> grupo) {
        Location centro = blocoLoc.clone().add(0.5, 1.5, 0.5);
        World world = ativador.getWorld();

        // Sons de abertura — mais impactantes
        world.playSound(blocoLoc, Sound.BLOCK_END_PORTAL_SPAWN,     2.5f, 0.4f);
        world.playSound(blocoLoc, Sound.ENTITY_WITHER_SPAWN,        1.5f, 0.5f);
        world.playSound(blocoLoc, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f,  0.6f);

        ativador.sendTitle("§5O Véu se abre", "§8Não se mova...", 10, 200, 10);

        // Lista completa: ativador + grupo
        List<Player> todos = new ArrayList<>();
        todos.add(ativador);
        todos.addAll(grupo);

        new BukkitRunnable() {
            int ticks = 0;

            @Override
            public void run() {
                // Cancela se o ativador saiu do mundo
                if (!ativador.isOnline() || !ativador.getWorld().getName().equals("ruins")) {
                    todos.forEach(p -> saindo.remove(p.getUniqueId()));
                    cancel();
                    return;
                }

                int segundos = 10 - (ticks / 20);
                double angBase = ticks * 0.2;
                double raioP   = 1.0 + ticks * 0.008;

                // Partículas do portal — visíveis para todos na área
                for (int i = 0; i < 8; i++) {
                    double ang    = angBase + (2 * Math.PI / 8) * i;
                    Location ring = centro.clone().add(
                            raioP * Math.cos(ang), 0, raioP * Math.sin(ang));
                    world.spawnParticle(Particle.PORTAL, ring, 3, 0.1, 0.3, 0.1, 0.2);
                    world.spawnParticle(Particle.SOUL,   ring, 1, 0.05, 0.2, 0.05, 0.01);
                }

                // Actionbar e som para todos do grupo
                if (ticks % 20 == 0 && segundos > 0) {
                    for (Player p : todos) {
                        if (!p.isOnline()) continue;
                        p.sendActionBar(net.kyori.adventure.text.Component.text(
                                "§5§l" + segundos + "§7 segundos para sair..."));
                        p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.8f,
                                0.5f + (10 - segundos) * 0.05f);
                    }
                }

                if (ticks >= 200) {
                    cancel();

                    World overworld = Bukkit.getWorlds().get(0);
                    List<String> escaparam = new ArrayList<>();

                    for (Player p : todos) {
                        saindo.remove(p.getUniqueId());
                        if (!p.isOnline()) continue;

                        // Verifica se ainda está perto do altar
                        double distCheck = Math.sqrt(
                                Math.pow(p.getX() - ALTAR_X, 2) +
                                        Math.pow(p.getZ() - ALTAR_Z, 2));

                        if (distCheck > RAIO_GRUPO + 5) {
                            p.sendMessage("§c✦ Você se afastou demais. O portal não te alcançou.");
                            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.3f);
                            continue;
                        }

                        // Teleporta
                        p.teleport(overworld.getSpawnLocation());
                        escaparam.add(p.getName());

                        // Sons de saída — impactantes
                        p.playSound(p.getLocation(), Sound.BLOCK_END_PORTAL_SPAWN,      1.5f, 1.2f);
                        p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE,  2f,  1.0f);
                        p.playSound(p.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.8f, 0.7f);

                        p.sendTitle("§f✦ Você saiu da Ruína", "§8O Véu te deixou ir.", 20, 80, 20);
                    }

                    if (escaparam.isEmpty()) return;

                    // ── Broadcast para o servidor ─────────────────────────────
                    String listaEscapou = String.join("§8, §f", escaparam);
                    String msg = escaparam.size() == 1
                            ? "§8[§5Véu§8] §7" + escaparam.get(0) + " §8rompeu o Véu e §fescapou das Ruínas§8."
                            : "§8[§5Véu§8] §7" + listaEscapou + " §8romperam o Véu e §fescaparam das Ruínas§8.";
                    Bukkit.broadcastMessage(msg);

                    // Som global no servidor (todos ouvem)
                    for (Player online : Bukkit.getOnlinePlayers()) {
                        online.playSound(online.getLocation(),
                                Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.6f, 0.8f);
                    }

                    // Title para quem ainda está nas ruínas
                    World ruins = Bukkit.getWorld("ruins");
                    if (ruins != null) {
                        String titulo = escaparam.size() == 1
                                ? "§f" + escaparam.get(0) + " escapou"
                                : "§f" + escaparam.size() + " players escaparam";
                        for (Player outro : ruins.getPlayers()) {
                            outro.sendTitle(titulo, "§8O Véu foi rompido por um momento.",
                                    10, 60, 20);
                            outro.playSound(outro.getLocation(),
                                    Sound.BLOCK_END_PORTAL_SPAWN, 0.8f, 1.4f);
                        }
                    }
                }

                ticks++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private boolean isShard(ItemStack item) {
        if (item == null) return false;
        if (item.getType() != Material.ECHO_SHARD) return false;
        if (!item.hasItemMeta()) return false;
        ItemMeta meta = item.getItemMeta();
        if (!meta.hasCustomModelData() || meta.getCustomModelData() != 9001) return false;
        if (meta.displayName() == null) return false;
        String nome = PlainTextComponentSerializer.plainText().serialize(meta.displayName());
        return nome.contains("Ess");
    }

    private boolean isCoracao(ItemStack item) {
        if (item == null) return false;
        if (item.getType() != Material.NETHER_STAR) return false;
        if (!item.hasItemMeta()) return false;
        ItemMeta meta = item.getItemMeta();
        if (!meta.hasCustomModelData() || meta.getCustomModelData() != 9001) return false;
        if (meta.displayName() == null) return false;
        String nome = PlainTextComponentSerializer.plainText().serialize(meta.displayName());
        return nome.contains("Ru") || nome.contains("Cora");
    }

    private int contarShards(Player player) {
        int count = 0;
        for (ItemStack item : player.getInventory().getContents())
            if (isShard(item)) count += item.getAmount();
        return count;
    }

    private int contarNetherite(Player player) {
        int count = 0;
        for (ItemStack item : player.getInventory().getContents())
            if (item != null && item.getType() == Material.NETHERITE_SCRAP)
                count += item.getAmount();
        return count;
    }

    private ItemStack getCoracao(Player player) {
        for (ItemStack item : player.getInventory().getContents())
            if (isCoracao(item)) return item;
        return null;
    }

    private void removerShards(Player player, int quantidade) {
        int restante = quantidade;
        for (ItemStack item : player.getInventory().getContents()) {
            if (restante <= 0) break;
            if (!isShard(item)) continue;
            if (item.getAmount() <= restante) { restante -= item.getAmount(); item.setAmount(0); }
            else { item.setAmount(item.getAmount() - restante); restante = 0; }
        }
    }

    private void removerNetherite(Player player, int quantidade) {
        int restante = quantidade;
        for (ItemStack item : player.getInventory().getContents()) {
            if (restante <= 0) break;
            if (item == null || item.getType() != Material.NETHERITE_SCRAP) continue;
            if (item.getAmount() <= restante) { restante -= item.getAmount(); item.setAmount(0); }
            else { item.setAmount(item.getAmount() - restante); restante = 0; }
        }
    }
}