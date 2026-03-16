package com.player.veumort.ruina;

import com.player.veumort.ruina.islands.BossIsland;
import com.player.veumort.ruina.islands.IslandType;
import com.player.veumort.ruina.islands.SpawnVillage;
import com.player.veumort.ruina.IslandPortal;
import org.bukkit.*;
import org.bukkit.block.Chest;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;
import org.bukkit.inventory.ItemStack;
import org.bukkit.entity.Breeze;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.Arrays;

import java.util.*;

public class RuinaGenerator extends ChunkGenerator {

    private static final int SPAWN_RAIO = 80;

    // Altar da Ruína — ilha especial ao sul (Z negativo)
    public static final int ALTAR_X = 0;
    public static final int ALTAR_Z = -250;
    public static final int ALTAR_RAIO = 50;
    private static final int ALTAR_Y = 62;

    @Override
    public void generateSurface(WorldInfo info, Random random, int chunkX, int chunkZ, ChunkData chunk) {
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int wx = chunkX * 16 + x;
                int wz = chunkZ * 16 + z;
                double distSpawn = Math.sqrt((double)(wx * wx) + (double)(wz * wz));

                IslandType type = getType(wx, wz, distSpawn, random);

                switch (type) {
                    case SPAWN_VILLAGE   -> generateSpawnTerrain(chunk, x, z, wx, wz, random);
                    case GIANT_STONE     -> generateGiantStone(chunk, x, z, wx, wz, random);
                    case BIOME_FRAGMENT  -> generateBiomeFragment(chunk, x, z, random);
                    case CAVE_FRAGMENT   -> generateCaveFragment(chunk, x, z, random);
                    case FLOATING_ROCK   -> generateFloatingRock(chunk, x, z, random);
                    case DEEP_VOID       -> generateDeepFragment(chunk, x, z, random);
                    case EFFECT_ISLAND   -> generateEffectIsland(chunk, x, z, random);
                    case BREEZE_ISLAND   -> generateBreezeIsland(chunk, x, z, random);
                    case ALTAR_ISLAND    -> generateAltarIsland(chunk, x, z, wx, wz, random);
                    case NONE            -> {}
                }
            }
        }

        BossIsland.generate(chunk, chunkX, chunkZ, random);
        SpawnVillage.generate(chunk, chunkX, chunkZ, random);
    }

    // ── Distribuição de ilhas ─────────────────────────────────────────────────

    private IslandType getType(int wx, int wz, double distSpawn, Random random) {
        if (distSpawn < SPAWN_RAIO) return IslandType.SPAWN_VILLAGE;

        double distAltar = Math.sqrt(Math.pow(wx - ALTAR_X, 2) + Math.pow(wz - ALTAR_Z, 2));
        if (distAltar < ALTAR_RAIO) return IslandType.ALTAR_ISLAND;

        double distBoss = Math.sqrt(Math.pow(wx - BossIsland.BOSS_X, 2) + Math.pow(wz - BossIsland.BOSS_Z, 2));
        if (distBoss < BossIsland.RAIO + 30) return IslandType.NONE;

        long gSeed = ((wx / 150L) * 99991L) + ((wz / 150L) * 49999L);
        Random gr = new Random(gSeed);
        int gcx = (wx / 150) * 150 + 40 + gr.nextInt(70);
        int gcz = (wz / 150) * 150 + 40 + gr.nextInt(70);
        if (Math.sqrt(Math.pow(wx - gcx, 2) + Math.pow(wz - gcz, 2)) < 45) {
            return switch (gr.nextInt(5)) {
                case 0 -> IslandType.EFFECT_ISLAND;
                case 1 -> IslandType.BREEZE_ISLAND;
                case 2 -> IslandType.BIOME_FRAGMENT;
                default -> IslandType.GIANT_STONE;
            };
        }

        long mSeed = ((wx / 32L) * 73856093L) ^ ((wz / 32L) * 19349663L);
        Random mr = new Random(mSeed);
        int mcx = (wx / 32) * 32 + mr.nextInt(32);
        int mcz = (wz / 32) * 32 + mr.nextInt(32);
        if (Math.sqrt(Math.pow(wx - mcx, 2) + Math.pow(wz - mcz, 2)) < 10 + mr.nextInt(8)) {
            return switch (mr.nextInt(10)) {
                case 0, 1 -> IslandType.CAVE_FRAGMENT;
                case 2, 3 -> IslandType.EFFECT_ISLAND;
                case 4    -> IslandType.BREEZE_ISLAND;
                case 5, 6 -> IslandType.FLOATING_ROCK;
                default   -> IslandType.BIOME_FRAGMENT;
            };
        }

        long sSeed = ((wx / 16L) * 1234567L) ^ ((wz / 16L) * 7654321L);
        Random sr = new Random(sSeed);
        if (sr.nextInt(4) == 0) {
            int scx = (wx / 16) * 16 + sr.nextInt(16);
            int scz = (wz / 16) * 16 + sr.nextInt(16);
            if (Math.sqrt(Math.pow(wx - scx, 2) + Math.pow(wz - scz, 2)) < 5)
                return IslandType.DEEP_VOID;
        }

        return IslandType.NONE;
    }

    // ── Altar da Ruína ────────────────────────────────────────────────────────

    private void generateAltarIsland(ChunkData chunk, int x, int z, int wx, int wz, Random random) {
        double dist = Math.sqrt(Math.pow(wx - ALTAR_X, 2) + Math.pow(wz - ALTAR_Z, 2));
        if (dist > ALTAR_RAIO) return;

        double edge = dist / ALTAR_RAIO;
        double noise = Math.sin(wx * 0.12) * Math.cos(wz * 0.12) * 5
                + Math.sin(wx * 0.05) * Math.cos(wz * 0.06) * 3;
        int baseY = (int)(ALTAR_Y - edge * 14 + noise);

        if (edge > 0.88 && baseY < ALTAR_Y - 12) return;

        Material surface = switch (random.nextInt(7)) {
            case 0 -> Material.AMETHYST_BLOCK;
            case 1 -> Material.CRYING_OBSIDIAN;
            case 2 -> Material.PURPUR_PILLAR;
            default -> Material.PURPUR_BLOCK;
        };
        chunk.setBlock(x, baseY, z, surface);
        chunk.setBlock(x, baseY - 1, z, Material.DEEPSLATE);
        for (int y = baseY - 2; y >= baseY - 8; y--) chunk.setBlock(x, y, z, Material.DEEPSLATE);
        chunk.setBlock(x, baseY - 9, z, Material.BEDROCK);

        if (edge > 0.75 && edge < 0.88 && random.nextInt(2) == 0) {
            chunk.setBlock(x, baseY + 1, z, Material.AMETHYST_BLOCK);
            if (random.nextInt(3) == 0) chunk.setBlock(x, baseY + 2, z, Material.AMETHYST_CLUSTER);
        }
        if (random.nextInt(8) == 0) chunk.setBlock(x, baseY + 1, z, Material.END_ROD);
        if (random.nextInt(6) == 0 && edge < 0.6) chunk.setBlock(x, baseY + 1, z, Material.AMETHYST_CLUSTER);
        if (random.nextInt(10) == 0 && edge < 0.4) chunk.setBlock(x, baseY + 1, z, Material.SEA_LANTERN);

        if (Math.abs(wx - ALTAR_X) == 9 && Math.abs(wz - ALTAR_Z) == 9) {
            chunk.setBlock(x, baseY - 1, z, Material.BEDROCK);
            for (int h = 0; h <= 10; h++) {
                Material pilar = (h % 2 == 0) ? Material.PURPUR_PILLAR : Material.AMETHYST_BLOCK;
                chunk.setBlock(x, baseY + h, z, pilar);
            }
            chunk.setBlock(x, baseY + 11, z, Material.SEA_LANTERN);
            chunk.setBlock(x, baseY + 12, z, Material.END_ROD);
        }

        if ((Math.abs(wx - ALTAR_X) == 9 && wz == ALTAR_Z) ||
                (wx == ALTAR_X && Math.abs(wz - ALTAR_Z) == 9)) {
            chunk.setBlock(x, baseY - 1, z, Material.BEDROCK);
            for (int h = 0; h <= 5; h++) chunk.setBlock(x, baseY + h, z, Material.PURPUR_PILLAR);
            chunk.setBlock(x, baseY + 6, z, Material.SEA_LANTERN);
        }

        if (Math.abs(wx - ALTAR_X) <= 3 && Math.abs(wz - ALTAR_Z) <= 3) {
            chunk.setBlock(x, baseY - 1, z, Material.BEDROCK);
            chunk.setBlock(x, baseY, z, Material.PURPUR_BLOCK);
        }

        if (wx == ALTAR_X && wz == ALTAR_Z) {
            chunk.setBlock(x, baseY - 1, z, Material.BEDROCK);
            chunk.setBlock(x, baseY, z, Material.BEDROCK);
            chunk.setBlock(x, baseY + 1, z, Material.PURPUR_BLOCK);
            chunk.setBlock(x, baseY + 2, z, Material.PURPUR_PILLAR);
            chunk.setBlock(x, baseY + 3, z, Material.AMETHYST_BLOCK);
            chunk.setBlock(x, baseY + 4, z, Material.PURPUR_PILLAR);
            chunk.setBlock(x, baseY + 5, z, Material.SEA_LANTERN);
            chunk.setBlock(x, baseY + 6, z, Material.VAULT);
        }

        if ((wx == ALTAR_X + 3 && wz == ALTAR_Z + 3) ||
                (wx == ALTAR_X - 3 && wz == ALTAR_Z - 3)) {
            chunk.setBlock(x, baseY, z, Material.PURPUR_BLOCK);
            chunk.setBlock(x, baseY + 1, z, Material.CRAFTING_TABLE);
        }
    }

    // ── Spawn island ──────────────────────────────────────────────────────────

    private void generateSpawnTerrain(ChunkData chunk, int x, int z, int wx, int wz, Random random) {
        double dist = Math.sqrt((double)(wx * wx) + (double)(wz * wz));
        double edge = dist / SPAWN_RAIO;
        int baseY = (int)(52 - edge * 10 + Math.sin(wx * 0.3) * Math.cos(wz * 0.3) * 4);

        Material surface = switch (random.nextInt(8)) {
            case 0 -> Material.GRAVEL;
            case 1 -> Material.CALCITE;
            case 2 -> Material.MUD;
            default -> Material.TUFF;
        };

        chunk.setBlock(x, baseY, z, surface);
        chunk.setBlock(x, baseY - 1, z, Material.STONE);
        chunk.setBlock(x, baseY - 2, z, Material.DEEPSLATE);
        for (int y = baseY - 3; y >= baseY - 7; y--) chunk.setBlock(x, y, z, Material.DEEPSLATE);
        chunk.setBlock(x, baseY - 8, z, Material.BEDROCK);
        placeOres(chunk, x, baseY, z, random);

        if (edge > 0.85 && random.nextInt(4) == 0) chunk.setBlock(x, baseY, z, Material.AIR);
    }

    // ── Ilha Gigante ──────────────────────────────────────────────────────────

    private void generateGiantStone(ChunkData chunk, int x, int z, int wx, int wz, Random random) {
        double noise = Math.sin(wx * 0.15) * Math.cos(wz * 0.15) * 8
                + Math.sin(wx * 0.05) * Math.cos(wz * 0.07) * 12;
        int baseY = (int)(55 + noise);
        setTerrain(chunk, x, baseY, z, random, TerrainStyle.DEAD_STONE);
        placeOres(chunk, x, baseY, z, random);
    }

    // ── Fragmento de Bioma ────────────────────────────────────────────────────

    private void generateBiomeFragment(ChunkData chunk, int x, int z, Random random) {
        int baseY = 50 + random.nextInt(10);
        setTerrain(chunk, x, baseY, z, random, TerrainStyle.values()[random.nextInt(3)]);
        placeOres(chunk, x, baseY, z, random);
        if (random.nextInt(5) == 0) chunk.setBlock(x, baseY + 1, z, Material.WARPED_ROOTS);
        if (random.nextInt(8) == 0) chunk.setBlock(x, baseY + 1, z, Material.MOSS_BLOCK);
    }

    // ── Fragmento de Caverna ──────────────────────────────────────────────────

    private void generateCaveFragment(ChunkData chunk, int x, int z, Random random) {
        int baseY = 45 + random.nextInt(20);
        chunk.setBlock(x, baseY + 3, z, Material.TUFF);
        chunk.setBlock(x, baseY + 2, z, Material.CALCITE);
        chunk.setBlock(x, baseY, z, Material.STONE);
        chunk.setBlock(x, baseY - 1, z, Material.DEEPSLATE);
        chunk.setBlock(x, baseY - 2, z, Material.DEEPSLATE);
        chunk.setBlock(x, baseY - 3, z, Material.DEEPSLATE);
        if (random.nextInt(4) == 0) chunk.setBlock(x, baseY + 1, z, Material.POINTED_DRIPSTONE);
        placeOres(chunk, x, baseY, z, random);
    }

    // ── Ilha Flutuante ────────────────────────────────────────────────────────

    private void generateFloatingRock(ChunkData chunk, int x, int z, Random random) {
        int baseY = 40 + random.nextInt(30);
        chunk.setBlock(x, baseY, z, random.nextBoolean() ? Material.BLACKSTONE : Material.BASALT);
        chunk.setBlock(x, baseY - 1, z, Material.DEEPSLATE);
        chunk.setBlock(x, baseY - 2, z, Material.DEEPSLATE);
        chunk.setBlock(x, baseY - 3, z, Material.STONE);
        if (random.nextInt(5) == 0) chunk.setBlock(x, baseY + 1, z, Material.DEAD_BUSH);
    }

    // ── Fragmento do Vazio ────────────────────────────────────────────────────

    private void generateDeepFragment(ChunkData chunk, int x, int z, Random random) {
        int baseY = -5 + random.nextInt(15);
        chunk.setBlock(x, baseY, z, Material.OBSIDIAN);
        chunk.setBlock(x, baseY - 1, z, Material.CRYING_OBSIDIAN);
        if (random.nextInt(3) == 0) chunk.setBlock(x, baseY + 1, z, Material.AMETHYST_BLOCK);
    }

    // ── Ilha de Efeito ────────────────────────────────────────────────────────

    private void generateEffectIsland(ChunkData chunk, int x, int z, Random random) {
        int baseY = 50 + random.nextInt(15);
        chunk.setBlock(x, baseY, z, Material.PURPUR_BLOCK);
        chunk.setBlock(x, baseY - 1, z, Material.DEEPSLATE);
        chunk.setBlock(x, baseY - 2, z, Material.DEEPSLATE);
        chunk.setBlock(x, baseY - 3, z, Material.STONE);
        if (random.nextInt(5) == 0) chunk.setBlock(x, baseY + 1, z, Material.AMETHYST_CLUSTER);
        if (random.nextInt(8) == 0) chunk.setBlock(x, baseY + 1, z, Material.END_ROD);
        placeOres(chunk, x, baseY, z, random);
    }

    // ── Ilha de Breeze ────────────────────────────────────────────────────────

    private void generateBreezeIsland(ChunkData chunk, int x, int z, Random random) {
        int baseY = 60 + random.nextInt(15);
        Material surface = switch (random.nextInt(4)) {
            case 0 -> Material.COPPER_BLOCK;
            case 1 -> Material.OXIDIZED_COPPER;
            case 2 -> Material.EXPOSED_COPPER;
            default -> Material.WEATHERED_COPPER;
        };
        chunk.setBlock(x, baseY, z, surface);
        chunk.setBlock(x, baseY - 1, z, Material.STONE);
        chunk.setBlock(x, baseY - 2, z, Material.DEEPSLATE);
        chunk.setBlock(x, baseY - 3, z, Material.DEEPSLATE);

        if (random.nextInt(6) == 0) chunk.setBlock(x, baseY + 1, z, Material.LIGHTNING_ROD);
        if (random.nextInt(8) == 0) {
            for (int h = 1; h <= 3; h++) chunk.setBlock(x, baseY + h, z, Material.OXIDIZED_COPPER);
            chunk.setBlock(x, baseY + 4, z, Material.LIGHTNING_ROD);
        }
        placeOres(chunk, x, baseY, z, random);
    }

    // ── Utilitários ───────────────────────────────────────────────────────────

    private enum TerrainStyle { OVERWORLD_DEAD, DEAD_STONE, SOUL_WASTELAND }

    private void setTerrain(ChunkData chunk, int x, int baseY, int z, Random r, TerrainStyle style) {
        switch (style) {
            case OVERWORLD_DEAD -> {
                chunk.setBlock(x, baseY, z, r.nextInt(6) == 0 ? Material.COARSE_DIRT : Material.GRASS_BLOCK);
                chunk.setBlock(x, baseY - 1, z, Material.DIRT);
                chunk.setBlock(x, baseY - 2, z, Material.STONE);
            }
            case DEAD_STONE -> {
                chunk.setBlock(x, baseY, z, r.nextBoolean() ? Material.STONE : Material.DEEPSLATE);
                chunk.setBlock(x, baseY - 1, z, Material.GRAVEL);
                chunk.setBlock(x, baseY - 2, z, Material.TUFF);
            }
            case SOUL_WASTELAND -> {
                chunk.setBlock(x, baseY, z, r.nextBoolean() ? Material.SOUL_SAND : Material.SOUL_SOIL);
                chunk.setBlock(x, baseY - 1, z, Material.BASALT);
                chunk.setBlock(x, baseY - 2, z, Material.BLACKSTONE);
            }
        }
        for (int y = baseY - 3; y >= baseY - 7; y--) chunk.setBlock(x, y, z, Material.DEEPSLATE);
    }

    private void placeOres(ChunkData chunk, int x, int baseY, int z, Random r) {
        int oreY = baseY - 3 - r.nextInt(3);
        if (oreY < 0) return;
        Material ore = switch (r.nextInt(30)) {
            case 0  -> Material.DIAMOND_ORE;
            case 1, 2 -> Material.GOLD_ORE;
            case 3, 4, 5 -> Material.IRON_ORE;
            case 6, 7, 8 -> Material.DEEPSLATE_COAL_ORE;
            case 9  -> Material.EMERALD_ORE;
            case 10 -> Material.ANCIENT_DEBRIS;
            default -> null;
        };
        if (ore != null) chunk.setBlock(x, oreY, z, ore);
    }

    // ── Populator ─────────────────────────────────────────────────────────────

    private static JavaPlugin pluginRef;
    public static void setPlugin(JavaPlugin p) { pluginRef = p; }

    @Override
    public List<BlockPopulator> getDefaultPopulators(World world) {
        return List.of(new RuinaPopulator());
    }

    public static class RuinaPopulator extends BlockPopulator {
        @Override
        public void populate(World world, Random random, Chunk chunk) {
            // Aborta se o plugin não está ativo — evita crash no shutdown
            if (pluginRef == null || !pluginRef.isEnabled()) return;

            int bx = chunk.getX() * 16;
            int bz = chunk.getZ() * 16;

            Random chunkRand = new Random(((long)chunk.getX() * 341873128712L) ^ ((long)chunk.getZ() * 132897987541L));
            boolean colocarChest = chunkRand.nextInt(3) == 0;

            boolean chestPlaced = false;

            for (int i = 0; i < 6; i++) {
                int x = bx + random.nextInt(16);
                int z = bz + random.nextInt(16);
                int y = world.getHighestBlockYAt(x, z);

                Material top = world.getBlockAt(x, y, z).getType();
                if (!top.isSolid() || y < 20 || y > 250) continue;

                double distAltar = Math.sqrt(Math.pow(x - ALTAR_X, 2) + Math.pow(z - ALTAR_Z, 2));
                double distBoss  = Math.sqrt(Math.pow(x - BossIsland.BOSS_X, 2) + Math.pow(z - BossIsland.BOSS_Z, 2));
                boolean zonaNobre = distAltar < ALTAR_RAIO || distBoss < BossIsland.RAIO;

                // Vegetação e árvores — agendadas para evitar física durante populate
                if (!zonaNobre && random.nextInt(6) == 0) {
                    final int fx = x, fy = y + 1, fz = z;
                    final Random fr = new Random(random.nextLong());
                    Bukkit.getScheduler().runTaskLater(pluginRef, () -> {
                        if (!pluginRef.isEnabled()) return;
                        generatePaleTree(world, fx, fy, fz, fr);
                    }, 2L);
                }

                if (!zonaNobre && random.nextInt(5) == 0) {
                    Material veg = switch (random.nextInt(5)) {
                        case 0 -> Material.DEAD_BUSH;
                        case 1 -> Material.WARPED_ROOTS;
                        case 2 -> Material.NETHER_SPROUTS;
                        case 3 -> Material.TWISTING_VINES;
                        default -> Material.WEEPING_VINES;
                    };
                    final int fx = x, fy = y + 1, fz = z;
                    final Material fveg = veg;
                    Bukkit.getScheduler().runTaskLater(pluginRef, () -> {
                        if (!pluginRef.isEnabled()) return;
                        org.bukkit.block.Block vegBlock = world.getBlockAt(fx, fy, fz);
                        if (vegBlock.getType() == Material.AIR) vegBlock.setType(fveg, false);
                    }, 2L);
                }

                if (!chestPlaced && colocarChest && !zonaNobre) {
                    org.bukkit.block.Block cb = world.getBlockAt(x, y + 1, z);
                    if (cb.getType() == Material.AIR) {
                        cb.setType(Material.CHEST, false);
                        chestPlaced = true;

                        final int fx = x, fy = y + 1, fz = z;
                        final RuinaLoot.TipoEstrutura tipo = chunkRand.nextInt(10) < 5
                                ? RuinaLoot.TipoEstrutura.CASA
                                : chunkRand.nextInt(3) == 0
                                ? RuinaLoot.TipoEstrutura.ALTAR
                                : RuinaLoot.TipoEstrutura.TORRE;
                        final long chestSeed = chunkRand.nextLong();
                        final long chestSeedFinal = chestSeed;
                        final RuinaLoot.TipoEstrutura tipoFinal = tipo;
                        Bukkit.getScheduler().runTaskLater(pluginRef, () -> {
                            if (!pluginRef.isEnabled()) return;
                            org.bukkit.block.Block fresh = world.getBlockAt(fx, fy, fz);
                            if (fresh.getType() != Material.CHEST) fresh.setType(Material.CHEST, false);
                            if (!(fresh.getState(false) instanceof org.bukkit.block.Chest chest)) return;
                            if (chest.getInventory().firstEmpty() == -1) return;
                            Random lr = new Random(chestSeedFinal);
                            ItemStack[] loot = RuinaLoot.gerar(tipoFinal, lr);
                            List<Integer> slots = new ArrayList<>();
                            for (int s = 0; s < 27; s++) slots.add(s);
                            Collections.shuffle(slots, lr);
                            for (int li = 0; li < loot.length && li < slots.size(); li++) {
                                if (loot[li] != null)
                                    chest.getInventory().setItem(slots.get(li), loot[li]);
                            }
                            chest.update(true, false);
                        }, 60L);
                    }
                }
            }

            RuinaStructures.tryGenerate(world, chunk.getX(), chunk.getZ(), random);

            // ── Portal de ilha — 25% de chance por chunk ──────────────────────
            Random portalRand = new Random(((long)chunk.getX() * 987654321L) ^ ((long)chunk.getZ() * 123456789L));
            if (portalRand.nextInt(IslandPortal.CHANCE_PORTAL) == 0) {
                int px = bx + 4 + portalRand.nextInt(8);
                int pz = bz + 4 + portalRand.nextInt(8);
                int py = world.getHighestBlockYAt(px, pz);
                Material portalTop = world.getBlockAt(px, py, pz).getType();

                double distAltarP = Math.sqrt(Math.pow(px - ALTAR_X, 2) + Math.pow(pz - ALTAR_Z, 2));
                double distBossP  = Math.sqrt(Math.pow(px - BossIsland.BOSS_X, 2) + Math.pow(pz - BossIsland.BOSS_Z, 2));
                double distSpawnP = Math.sqrt((double)(px * px) + (double)(pz * pz));

                boolean zonaLivre = distAltarP > ALTAR_RAIO + 20
                        && distBossP > BossIsland.RAIO + 20
                        && distSpawnP > SPAWN_RAIO + 20
                        && portalTop.isSolid()
                        && py >= 20 && py <= 220;

                if (zonaLivre) {
                    final int fpx = px, fpy = py, fpz = pz;
                    Bukkit.getScheduler().runTaskLater(pluginRef, () -> {
                        if (!pluginRef.isEnabled()) return;
                        org.bukkit.block.Block base = world.getBlockAt(fpx, fpy + 1, fpz);
                        org.bukkit.block.Block topo = world.getBlockAt(fpx, fpy + 2, fpz);
                        if (base.getType() == Material.AIR && topo.getType() == Material.AIR) {
                            base.setType(Material.CRYING_OBSIDIAN, false);
                            topo.setType(Material.SOUL_LANTERN, false);
                            IslandPortal.registrar(base.getLocation());
                        }
                    }, 80L);
                }
            }

            for (int i = 0; i < 4; i++) {
                int x = bx + random.nextInt(16);
                int z = bz + random.nextInt(16);
                int y = world.getHighestBlockYAt(x, z);
                if (y < 20) continue;
                Material top = world.getBlockAt(x, y, z).getType();
                if (top == Material.COPPER_BLOCK || top == Material.OXIDIZED_COPPER ||
                        top == Material.EXPOSED_COPPER || top == Material.WEATHERED_COPPER) {
                    Location loc = new Location(world, x + 0.5, y + 1, z + 0.5);
                    boolean jaTemBreeze = world.getNearbyEntities(loc, 20, 10, 20)
                            .stream().anyMatch(e -> e instanceof org.bukkit.entity.Breeze);
                    if (!jaTemBreeze) {
                        world.spawn(loc, org.bukkit.entity.Breeze.class, breeze -> {
                            com.player.veumort.ruina.mobs.RuinaMobs.aplicarCustomizacao(breeze);
                            breeze.setRemoveWhenFarAway(true);
                        });
                    }
                    break;
                }
            }
        }

        private void generatePaleTree(World world, int x, int y, int z, Random random) {
            int height = 4 + random.nextInt(4);
            Material log = random.nextBoolean() ? Material.STRIPPED_BIRCH_LOG : Material.STRIPPED_OAK_LOG;
            for (int i = 0; i < height; i++) {
                org.bukkit.block.Block b = world.getBlockAt(x, y + i, z);
                if (b.getType() == Material.AIR) b.setType(log);
            }
            if (height > 5 && random.nextBoolean()) {
                org.bukkit.block.Block b = world.getBlockAt(x + (random.nextBoolean() ? 1 : -1), y + height - 2, z);
                if (b.getType() == Material.AIR) b.setType(log);
            }
        }
    }
}