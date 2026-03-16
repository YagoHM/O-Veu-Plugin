package com.player.veumort.ruina;

import org.bukkit.Bukkit;
import com.player.veumort.ruina.soul.SoulManager;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Chest;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public class RuinaCommands implements CommandExecutor {

    private final JavaPlugin plugin;

    public RuinaCommands(final JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(final CommandSender sender, final Command cmd,
                             final String label, final String[] args) {

        // ── /ruinareset ────────────────────────────────────────────────────
        if (cmd.getName().equalsIgnoreCase("ruinareset")) {
            if (!sender.hasPermission("veumort.admin")) {
                sender.sendMessage("§cSem permissão.");
                return true;
            }
            sender.sendMessage("§eApagando a Ruína...");
            final World ruins = Bukkit.getWorld("ruins");
            if (ruins != null) {
                final World fallback = Bukkit.getWorlds().get(0);
                ruins.getPlayers().forEach(p -> {
                    p.teleport(fallback.getSpawnLocation());
                    p.sendMessage("§8O Véu está se recompondo...");
                });
                Bukkit.unloadWorld(ruins, false);
            }
            Bukkit.getScheduler().runTaskAsynchronously((Plugin) plugin, () -> {
                deleteFolder(new File(Bukkit.getWorldContainer(), "ruins"));
                Bukkit.getScheduler().runTask((Plugin) plugin, () -> {
                    IslandPortal.limpar();
                    com.player.veumort.WorldManager.getOrCreate(plugin);
                    sender.sendMessage("§aRuína recriada!");
                });
            });
            return true;
        }

        // ── /ruinabaus ─────────────────────────────────────────────────────
        if (cmd.getName().equalsIgnoreCase("ruinabaus")) {
            if (!sender.hasPermission("veumort.admin")) {
                sender.sendMessage("§cSem permissão.");
                return true;
            }
            resetarBaus(sender);
            return true;
        }

        // ── /ruinatirar <player> ───────────────────────────────────────────
        if (cmd.getName().equalsIgnoreCase("ruinatirar")) {
            if (!sender.hasPermission("veumort.admin")) {
                sender.sendMessage("§cSem permissão.");
                return true;
            }
            if (args.length == 0) {
                sender.sendMessage("§cUso: /ruinatirar <player>");
                return true;
            }
            org.bukkit.entity.Player alvo = Bukkit.getPlayer(args[0]);
            if (alvo == null || !alvo.isOnline()) {
                sender.sendMessage("§cPlayer '§f" + args[0] + "§c' não encontrado ou offline.");
                return true;
            }
            if (!alvo.getWorld().getName().equals("ruins")) {
                sender.sendMessage("§c" + alvo.getName() + " não está na Ruína.");
                return true;
            }
            World overworld = Bukkit.getWorlds().get(0);
            alvo.teleport(overworld.getSpawnLocation());
            alvo.setBedSpawnLocation(null, true);
            alvo.sendMessage("§5[Véu] §7Você foi removido da Ruína por um administrador.");
            alvo.playSound(alvo.getLocation(), org.bukkit.Sound.BLOCK_END_PORTAL_SPAWN, 1.5f, 1.2f);
            sender.sendMessage("§8[Véu] §f" + alvo.getName() + " §7foi removido da Ruína.");
            return true;
        }


        // ── /veudarCoracao <player> ────────────────────────────────────────
        if (cmd.getName().equalsIgnoreCase("veudarCoracao")) {
            if (!sender.hasPermission("veumort.admin")) {
                sender.sendMessage("§cSem permissão.");
                return true;
            }
            if (args.length == 0) {
                sender.sendMessage("§cUso: /veudarCoracao <player>");
                return true;
            }
            org.bukkit.entity.Player alvo = Bukkit.getPlayer(args[0]);
            if (alvo == null) {
                sender.sendMessage("§cPlayer não encontrado.");
                return true;
            }
            SoulManager.addHeart(alvo);
            sender.sendMessage("§8[Véu] §7+1 coração para §f" + alvo.getName()
                    + " §7(agora: §b" + SoulManager.getHearts(alvo) + "§7)");
            alvo.playSound(alvo.getLocation(), org.bukkit.Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 0.8f);
            return true;
        }

        // ── /veutiraCoracao <player> ───────────────────────────────────────
        if (cmd.getName().equalsIgnoreCase("veutiraCoracao")) {
            if (!sender.hasPermission("veumort.admin")) {
                sender.sendMessage("§cSem permissão.");
                return true;
            }
            if (args.length == 0) {
                sender.sendMessage("§cUso: /veutiraCoracao <player>");
                return true;
            }
            org.bukkit.entity.Player alvo = Bukkit.getPlayer(args[0]);
            if (alvo == null) {
                sender.sendMessage("§cPlayer não encontrado.");
                return true;
            }
            if (SoulManager.getHearts(alvo) <= 1) {
                sender.sendMessage("§c" + alvo.getName() + " já está no mínimo (1 coração).");
                return true;
            }
            SoulManager.removeHeart(alvo);
            sender.sendMessage("§8[Véu] §7-1 coração de §f" + alvo.getName()
                    + " §7(agora: §b" + SoulManager.getHearts(alvo) + "§7)");
            alvo.playSound(alvo.getLocation(), org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, 1.0f, 0.5f);
            return true;
        }


        // ── /veuessencia <player> ─────────────────────────────────────────
        if (cmd.getName().equalsIgnoreCase("veuessencia")) {
            if (!sender.hasPermission("veumort.admin")) {
                sender.sendMessage("§cSem permissão.");
                return true;
            }
            if (args.length == 0) {
                sender.sendMessage("§cUso: /veuessencia <player>");
                return true;
            }
            org.bukkit.entity.Player alvo = Bukkit.getPlayer(args[0]);
            if (alvo == null) {
                sender.sendMessage("§cPlayer não encontrado ou offline.");
                return true;
            }
            int coracoes = SoulManager.getHearts(alvo);
            double hpMax = coracoes * 2.0;
            sender.sendMessage("§8[Véu] §fEssência de §7" + alvo.getName() + "§f:");
            sender.sendMessage("  §b" + coracoes + " §7coração(ões)  §8(§f" + hpMax + " §7HP máx)");
            return true;
        }

        return false;
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  Reset de baús
    // ─────────────────────────────────────────────────────────────────────────

    private void resetarBaus(final CommandSender sender) {
        final World ruins = Bukkit.getWorld("ruins");
        if (ruins == null) {
            sender.sendMessage("§cMundo 'ruins' não encontrado.");
            return;
        }

        sender.sendMessage("§e[Véu] Escaneando baús nos chunks carregados...");

        Bukkit.getScheduler().runTaskAsynchronously((Plugin) plugin, () -> {
            final Chunk[] chunks = ruins.getLoadedChunks();
            final List<Block> baus = new ArrayList<>();

            for (Chunk chunk : chunks) {
                for (BlockState state : chunk.getTileEntities()) {
                    if (state instanceof Chest) {
                        baus.add(state.getBlock());
                    }
                }
            }

            // Agora preenche no thread principal
            Bukkit.getScheduler().runTask((Plugin) plugin, () -> {
                final Random r = new Random();
                int count = 0;

                for (Block block : baus) {
                    BlockState state = block.getState();
                    if (!(state instanceof Chest chest)) continue;

                    chest.getInventory().clear();

                    // Determina tier pelo Y do baú:
                    // y alto (>90) = ALTAR (melhor), y médio = TORRE, y baixo = CASA
                    final RuinaLoot.TipoEstrutura tipo;
                    int by = block.getY();
                    if (by > 90) tipo = RuinaLoot.TipoEstrutura.ALTAR;
                    else if (by > 60) tipo = RuinaLoot.TipoEstrutura.TORRE;
                    else tipo = RuinaLoot.TipoEstrutura.CASA;

                    final ItemStack[] loot = RuinaLoot.gerar(tipo, r);

                    // Distribui os itens em slots aleatórios (como gerado originalmente)
                    final List<Integer> slots = new ArrayList<>();
                    for (int i = 0; i < chest.getInventory().getSize(); i++) slots.add(i);
                    Collections.shuffle(slots, r);

                    for (int i = 0; i < loot.length && i < slots.size(); i++) {
                        chest.getInventory().setItem(slots.get(i), loot[i]);
                    }

                    chest.update();
                    count++;
                }

                final int total = count;
                sender.sendMessage("§8[Véu] §f" + total + " §7baú(s) resetados nos chunks carregados.");
                sender.sendMessage("§8Dica: chunks não carregados serão resetados quando os players chegarem perto.");

                // Broadcast para players na Ruína
                for (var p : ruins.getPlayers()) {
                    p.sendMessage("§8[§5Véu§8] §7Os fragmentos da Ruína foram renovados...");
                }
            });
        });
    }

    private void deleteFolder(final File folder) {
        if (!folder.exists()) return;
        final File[] files = folder.listFiles();
        if (files != null) {
            for (final File f : files) {
                if (f.isDirectory()) deleteFolder(f);
                else f.delete();
            }
        }
        folder.delete();
    }
}