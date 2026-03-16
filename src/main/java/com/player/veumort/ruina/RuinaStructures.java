package com.player.veumort.ruina;

import com.player.veumort.VeuItems;
import com.player.veumort.ruina.mobs.RuinaMobs;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;

/**
 * Gera estruturas vanilla corrompidas flutuando na Ruína.
 * Chamado pelo RuinaGenerator durante geração de chunks.
 *
 * Tipos: DUNGEON, DESERT_TEMPLE, TRIAL_CHAMBER, STRONGHOLD
 * - Todos os portais estão desligados / bloqueados.
 * - Loot melhorado com itens do Véu.
 * - Mobs mais fortes via RuinaMobs.aplicarCustomizacao().
 */
public class RuinaStructures {

    public enum StructureType {
        DUNGEON, DESERT_TEMPLE, TRIAL_CHAMBER, STRONGHOLD_FRAGMENT
    }

    private static JavaPlugin plugin;
    public static void setPlugin(JavaPlugin p) { plugin = p; }

    // ── Ponto de entrada: decide se spawna estrutura no chunk ─────────────────

    public static void tryGenerate(World world, int chunkX, int chunkZ, Random random) {
        // Usa seed determinística para consistência entre reloads
        long seed = ((long) chunkX * 987654321L) ^ ((long) chunkZ * 123456789L);
        Random r = new Random(seed);

        // ~1 em cada 18 chunks ganha uma estrutura
        if (r.nextInt(18) != 0) return;

        int wx = chunkX * 16 + 4 + r.nextInt(8);
        int wz = chunkZ * 16 + 4 + r.nextInt(8);

        // Zona de exclusão do altar e boss island
        double distAltar = Math.sqrt(Math.pow(wx - RuinaGenerator.ALTAR_X, 2)
                + Math.pow(wz - RuinaGenerator.ALTAR_Z, 2));
        double distBoss  = Math.sqrt(Math.pow(wx - 500, 2) + Math.pow(wz, 2));
        if (distAltar < 80 || distBoss < 80) return;

        // Altura base: pega o topo da ilha + 2 para flutuar levemente acima
        int baseY = world.getHighestBlockYAt(wx, wz);
        if (baseY < 20 || baseY > 200) return;
        int structY = baseY + 1;

        StructureType type = StructureType.values()[r.nextInt(StructureType.values().length)];

        if (plugin != null) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                switch (type) {
                    case DUNGEON            -> gerarDungeon(world, wx, structY, wz, r);
                    case DESERT_TEMPLE      -> gerarDesertTemple(world, wx, structY, wz, r);
                    case TRIAL_CHAMBER      -> gerarTrialChamber(world, wx, structY, wz, r);
                    case STRONGHOLD_FRAGMENT-> gerarStrongholdFragment(world, wx, structY, wz, r);
                }
            });
        }
    }

    // =========================================================================
    // DUNGEON — sala de masmorra com spawner e baús
    // =========================================================================

    private static void gerarDungeon(World world, int x, int y, int z, Random r) {
        // Plataforma flutuante de cobblestone / mossy cobblestone
        int w = 9, h = 5, d = 9;
        for (int dx = 0; dx < w; dx++) {
            for (int dz = 0; dz < d; dz++) {
                Material floor = r.nextInt(3) == 0 ? Material.MOSSY_COBBLESTONE : Material.COBBLESTONE;
                setBlock(world, x + dx, y - 1, z + dz, Material.COBBLESTONE);
                setBlock(world, x + dx, y - 2, z + dz, Material.STONE);
                // Paredes
                for (int dy = 0; dy < h; dy++) {
                    boolean borda = dx == 0 || dx == w-1 || dz == 0 || dz == d-1;
                    if (borda) {
                        Material wall = r.nextInt(4) == 0 ? Material.MOSSY_COBBLESTONE : Material.COBBLESTONE;
                        setBlock(world, x + dx, y + dy, z + dz, wall);
                    } else if (dy == 0) {
                        setBlock(world, x + dx, y + dy, z + dz, floor);
                    } else if (dy == h - 1) {
                        Material ceil = r.nextInt(5) == 0 ? Material.AIR : Material.COBBLESTONE;
                        setBlock(world, x + dx, y + dy, z + dz, ceil);
                    }
                }
            }
        }

        // Spawner no centro
        Block spawnerBlock = world.getBlockAt(x + 4, y + 1, z + 4);
        spawnerBlock.setType(Material.SPAWNER);
        if (spawnerBlock.getState() instanceof CreatureSpawner spawner) {
            EntityType mobType = r.nextBoolean() ? EntityType.ZOMBIE : EntityType.SKELETON;
            spawner.setSpawnedType(mobType);
            spawner.setDelay(20);
            spawner.setMinSpawnDelay(20);
            spawner.setMaxSpawnDelay(60);
            spawner.setSpawnCount(2);
            spawner.setMaxNearbyEntities(6);
            spawner.update(true, false);
        }

        // 2 baús com loot
        colocarChestAgendado(world, x + 1, y + 1, z + 1, RuinaLoot.TipoEstrutura.TORRE, r.nextLong());
        colocarChestAgendado(world, x + 7, y + 1, z + 7, RuinaLoot.TipoEstrutura.ALTAR, r.nextLong());

        // Tochas de alma nas paredes
        setBlock(world, x + 0, y + 2, z + 4, Material.SOUL_WALL_TORCH);
        setBlock(world, x + 8, y + 2, z + 4, Material.SOUL_WALL_TORCH);
        setBlock(world, x + 4, y + 2, z + 0, Material.SOUL_WALL_TORCH);
        setBlock(world, x + 4, y + 2, z + 8, Material.SOUL_WALL_TORCH);

        // Spawn mobs corrompidos imediatos
        agendarSpawnMob(world, x + 4, y + 1, z + 2, 3, r);
    }

    // =========================================================================
    // DESERT TEMPLE — pirâmide corrompida sem TNT, portais bloqueados
    // =========================================================================

    private static void gerarDesertTemple(World world, int x, int y, int z, Random r) {
        int size = 13;

        // Base da pirâmide
        for (int layer = 0; layer < 5; layer++) {
            int s = size - layer * 2;
            int off = layer;
            for (int dx = 0; dx < s; dx++) {
                for (int dz = 0; dz < s; dz++) {
                    boolean borda = dx == 0 || dx == s-1 || dz == 0 || dz == s-1;
                    Material mat = borda
                            ? (r.nextInt(5) == 0 ? Material.CRACKED_STONE_BRICKS : Material.SANDSTONE)
                            : (layer == 0 ? Material.SANDSTONE : Material.AIR);
                    if (borda || layer == 0)
                        setBlock(world, x + off + dx, y + layer, z + off + dz, mat);
                }
            }
        }

        // Topo da pirâmide
        setBlock(world, x + 6, y + 5, z + 6, Material.BLUE_TERRACOTTA);
        setBlock(world, x + 6, y + 6, z + 6, Material.BLUE_TERRACOTTA);

        // Câmara subterrânea (abaixo da base, flutuante)
        int cx = x + 4, cy = y - 4, cz = z + 4;
        for (int dx = 0; dx < 5; dx++) {
            for (int dz = 0; dz < 5; dz++) {
                for (int dy = 0; dy < 4; dy++) {
                    boolean borda = dx == 0 || dx == 4 || dz == 0 || dz == 4 || dy == 0 || dy == 3;
                    if (borda) setBlock(world, cx + dx, cy + dy, cz + dz, Material.SANDSTONE);
                }
            }
        }

        // !! PORTAL DO NETHER bloqueado com obsidiana sem fire
        // (Sem acender = portal desligado)
        for (int h = 0; h < 5; h++) {
            setBlock(world, cx + 2, cy + h, cz + 2, Material.OBSIDIAN);
        }
        setBlock(world, cx + 1, cy, cz + 2, Material.OBSIDIAN);
        setBlock(world, cx + 3, cy, cz + 2, Material.OBSIDIAN);
        setBlock(world, cx + 1, cy + 4, cz + 2, Material.OBSIDIAN);
        setBlock(world, cx + 3, cy + 4, cz + 2, Material.OBSIDIAN);
        // Tampa com crying obsidian para indicar que está corrompido/selado
        setBlock(world, cx + 2, cy + 5, cz + 2, Material.CRYING_OBSIDIAN);

        // 4 baús nos cantos da câmara (loot rico)
        colocarChestAgendado(world, cx + 1, cy + 1, cz + 1, RuinaLoot.TipoEstrutura.ALTAR, r.nextLong());
        colocarChestAgendado(world, cx + 3, cy + 1, cz + 1, RuinaLoot.TipoEstrutura.ALTAR, r.nextLong());
        colocarChestAgendado(world, cx + 1, cy + 1, cz + 3, RuinaLoot.TipoEstrutura.TORRE, r.nextLong());
        colocarChestAgendado(world, cx + 3, cy + 1, cz + 3, RuinaLoot.TipoEstrutura.TORRE, r.nextLong());

        agendarSpawnMob(world, cx + 2, cy + 1, cz + 2, 4, r);
    }

    // =========================================================================
    // TRIAL CHAMBER — sala de câmara de trial corrompida
    // =========================================================================

    private static void gerarTrialChamber(World world, int x, int y, int z, Random r) {
        // Sala principal de tuff
        int w = 15, h = 7, d = 15;
        for (int dx = 0; dx < w; dx++) {
            for (int dz = 0; dz < d; dz++) {
                setBlock(world, x + dx, y - 1, z + dz, Material.TUFF_BRICKS);
                setBlock(world, x + dx, y - 2, z + dz, Material.TUFF);
                for (int dy = 0; dy < h; dy++) {
                    boolean borda = dx == 0 || dx == w-1 || dz == 0 || dz == d-1 || dy == h-1;
                    if (borda) {
                        Material mat = r.nextInt(6) == 0
                                ? Material.CHISELED_TUFF_BRICKS : Material.TUFF_BRICKS;
                        setBlock(world, x + dx, y + dy, z + dz, mat);
                    } else if (dy == 0) {
                        setBlock(world, x + dx, y + dy, z + dz, Material.TUFF_BRICKS);
                    }
                }
            }
        }

        // Trial Spawner no centro — configurado para Breeze via scheduler
        Block ts = world.getBlockAt(x + 7, y + 1, z + 7);
        ts.setType(Material.TRIAL_SPAWNER);
        if (plugin != null) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                Block tsb = world.getBlockAt(x + 7, y + 1, z + 7);
                if (tsb.getState() instanceof org.bukkit.block.CreatureSpawner spawner) {
                    spawner.setSpawnedType(EntityType.BREEZE);
                    spawner.setSpawnCount(2);
                    spawner.setMaxNearbyEntities(4);
                    spawner.setMinSpawnDelay(100);
                    spawner.setMaxSpawnDelay(200);
                    spawner.setRequiredPlayerRange(8);
                    spawner.update(true, false);
                }
            }, 5L);
        }

        // Vault (recompensa) — bloqueado com crying obsidian ao redor
        // para indicar que está corrompido (VAULT é o bloco do trial)
        setBlock(world, x + 7, y + 1, z + 3, Material.VAULT);
        // Cerca o vault com grades para não poder pegar facilmente
        setBlock(world, x + 6, y + 1, z + 3, Material.IRON_BARS);
        setBlock(world, x + 8, y + 1, z + 3, Material.IRON_BARS);
        setBlock(world, x + 7, y + 2, z + 3, Material.IRON_BARS);
        setBlock(world, x + 7, y + 1, z + 2, Material.IRON_BARS);

        // Pilares internos decorativos
        for (int[] pilar : new int[][]{{3,3},{3,11},{11,3},{11,11}}) {
            for (int dy = 0; dy < h - 1; dy++) {
                setBlock(world, x + pilar[0], y + dy, z + pilar[1], Material.CHISELED_TUFF);
            }
            setBlock(world, x + pilar[0], y + h - 1, z + pilar[1], Material.SEA_LANTERN);
        }

        // Baús com loot bom
        colocarChestAgendado(world, x + 2, y + 1, z + 7,  RuinaLoot.TipoEstrutura.ALTAR, r.nextLong());
        colocarChestAgendado(world, x + 12, y + 1, z + 7, RuinaLoot.TipoEstrutura.ALTAR, r.nextLong());

        // Armadilhas de lança (tripwire + arrow dispensers simulados com partículas)
        // Não conseguimos colocar dispensadores programados facilmente, então só mobs
        agendarSpawnMob(world, x + 7, y + 1, z + 7, 5, r);
    }

    // =========================================================================
    // STRONGHOLD FRAGMENT — biblioteca + sala de portal selado
    // =========================================================================

    private static void gerarStrongholdFragment(World world, int x, int y, int z, Random r) {
        // Corredor principal
        for (int dx = 0; dx < 16; dx++) {
            for (int dy = 0; dy < 5; dy++) {
                boolean borda = dx == 0 || dx == 15 || dy == 0 || dy == 4;
                if (borda) setBlock(world, x + dx, y + dy, z + 3, Material.STONE_BRICKS);
                if (borda) setBlock(world, x + dx, y + dy, z + 4, Material.AIR);
                if (borda) setBlock(world, x + dx, y + dy, z + 5, Material.STONE_BRICKS);
            }
            if (r.nextInt(8) == 0) setBlock(world, x + dx, y + 1, z + 4, Material.COBWEB);
        }

        // Sala da biblioteca
        int lx = x + 8, lz = z - 2;
        for (int dx = 0; dx < 9; dx++) {
            for (int dz = 0; dz < 9; dz++) {
                for (int dy = 0; dy < 6; dy++) {
                    boolean borda = dx == 0 || dx == 8 || dz == 0 || dz == 8 || dy == 0 || dy == 5;
                    if (borda) setBlock(world, lx + dx, y + dy, lz + dz,
                            r.nextInt(6) == 0 ? Material.CRACKED_STONE_BRICKS : Material.STONE_BRICKS);
                }
            }
        }
        // Estantes de livros
        for (int bx2 = 1; bx2 <= 7; bx2++) {
            setBlock(world, lx + bx2, y + 1, lz + 1, Material.BOOKSHELF);
            setBlock(world, lx + bx2, y + 2, lz + 1, Material.BOOKSHELF);
            if (bx2 % 2 == 0) setBlock(world, lx + bx2, y + 3, lz + 1, Material.BOOKSHELF);
        }
        setBlock(world, lx + 4, y + 1, lz + 4, Material.LECTERN); // pedestal

        // Sala do portal do End — SELADO
        int px = x + 1, pz = z + 7;
        for (int dx = 0; dx < 11; dx++) {
            for (int dz = 0; dz < 11; dz++) {
                for (int dy = 0; dy < 6; dy++) {
                    boolean borda = dx == 0 || dx == 10 || dz == 0 || dz == 10 || dy == 0 || dy == 5;
                    if (borda) setBlock(world, px + dx, y + dy, pz + dz, Material.STONE_BRICKS);
                }
            }
        }

        // Frame do portal do End — SEM portal ativo (sem END_PORTAL, só END_PORTAL_FRAME)
        // Frames sem olho = portal desligado
        for (int i = 0; i < 3; i++) {
            setBlock(world, px + 3 + i, y + 1, pz + 3, Material.END_PORTAL_FRAME);
            setBlock(world, px + 3 + i, y + 1, pz + 7, Material.END_PORTAL_FRAME);
            setBlock(world, px + 3, y + 1, pz + 4 + i, Material.END_PORTAL_FRAME);
            setBlock(world, px + 7, y + 1, pz + 4 + i, Material.END_PORTAL_FRAME);
        }
        // Lava no centro ao invés de portal (visual, não funcional)
        for (int dx = 1; dx <= 3; dx++)
            for (int dz = 1; dz <= 3; dz++)
                setBlock(world, px + 3 + dx - 1, y + 1, pz + 4 + dz - 1, Material.LAVA);

        // Silverfish spawner
        Block sf = world.getBlockAt(px + 5, y + 1, pz + 5);
        sf.setType(Material.SPAWNER);
        if (sf.getState() instanceof CreatureSpawner sp) {
            sp.setSpawnedType(EntityType.SILVERFISH);
            sp.setSpawnCount(3);
            sp.update(true, false);
        }

        // Baús com loot rico
        colocarChestAgendado(world, lx + 4, y + 1, lz + 7, RuinaLoot.TipoEstrutura.ALTAR, r.nextLong());
        colocarChestAgendado(world, px + 2, y + 1, pz + 2, RuinaLoot.TipoEstrutura.ALTAR, r.nextLong());
        colocarChestAgendado(world, px + 8, y + 1, pz + 2, RuinaLoot.TipoEstrutura.TORRE, r.nextLong());

        agendarSpawnMob(world, lx + 4, y + 1, lz + 5, 3, r);
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private static void setBlock(World world, int x, int y, int z, Material mat) {
        if (y < -64 || y > 320) return;
        world.getBlockAt(x, y, z).setType(mat, false);
    }

    /** Coloca chest e agenda preenchimento com delay seguro. */
    private static void colocarChestAgendado(World world, int x, int y, int z,
                                             RuinaLoot.TipoEstrutura tipo, long seed) {
        world.getBlockAt(x, y, z).setType(Material.CHEST, false);
        if (plugin == null) return;
        final int fx = x, fy = y, fz = z;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Block fresh = world.getBlockAt(fx, fy, fz);
            if (fresh.getType() != Material.CHEST) fresh.setType(Material.CHEST, false);
            if (!(fresh.getState(false) instanceof org.bukkit.block.Chest chest)) return;
            Random lr = new Random(seed);
            ItemStack[] loot = RuinaLoot.gerar(tipo, lr);
            List<Integer> slots = new ArrayList<>();
            for (int s = 0; s < 27; s++) slots.add(s);
            Collections.shuffle(slots, lr);
            for (int i = 0; i < loot.length && i < slots.size(); i++) {
                if (loot[i] != null) chest.getInventory().setItem(slots.get(i), loot[i]);
            }
            chest.update(true, false);
        }, 60L);
    }

    /** Spawna mobs corrompidos na área com delay. */
    private static void agendarSpawnMob(World world, int x, int y, int z, int count, Random r) {
        if (plugin == null) return;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            for (int i = 0; i < count; i++) {
                double ox = (r.nextDouble() - 0.5) * 6;
                double oz = (r.nextDouble() - 0.5) * 6;
                Location loc = new Location(world, x + ox, y, z + oz);
                EntityType type = switch (r.nextInt(5)) {
                    case 0 -> EntityType.WITHER_SKELETON;
                    case 1 -> EntityType.STRAY;
                    case 2 -> EntityType.HUSK;
                    case 3 -> EntityType.ZOMBIE;
                    default -> EntityType.SKELETON;
                };
                LivingEntity mob = (LivingEntity) world.spawnEntity(loc, type);
                RuinaMobs.aplicarCustomizacao(mob);
                mob.setRemoveWhenFarAway(true);
            }
        }, 5L);
    }

}