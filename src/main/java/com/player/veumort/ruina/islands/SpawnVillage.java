package com.player.veumort.ruina.islands;

import com.player.veumort.ruina.RuinaLoot;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.generator.ChunkGenerator.ChunkData;
import org.bukkit.inventory.Inventory;
import java.util.Random;

public class SpawnVillage {

    public static void generate(ChunkData chunk, int chunkX, int chunkZ, Random random) {
        int cx = chunkX * 16;
        int cz = chunkZ * 16;
        if (Math.abs(cx) > 64 || Math.abs(cz) > 64) return;

        // Casa 1 — casa de aldeão destruída
        if (inRange(cx, cz, -32, -32, 0, 0)) {
            gerarCasa(chunk, localX(cx, 2), 52, localZ(cz, 2), random, false);
        }
        // Casa 2 — só paredes restantes
        if (inRange(cx, cz, 0, -32, 32, 0)) {
            gerarCasa(chunk, localX(cx, 4), 52, localZ(cz, 4), random, true);
        }
        // Torre central
        if (inRange(cx, cz, -16, -16, 16, 16)) {
            gerarTorre(chunk, localX(cx, 8), 52, localZ(cz, 8), random);
        }
        // Poço abandonado
        if (inRange(cx, cz, 16, -16, 32, 0)) {
            gerarPoco(chunk, localX(cx, 2), 52, localZ(cz, 2), random);
        }
        // Altar central
        if (inRange(cx, cz, -8, -8, 8, 8)) {
            gerarAltar(chunk, localX(cx, 8), 52, localZ(cz, 8), random);
        }
        // Ruas de paralelepípedo entre as casas
        gerarRua(chunk, cx, cz, random);
    }

    private static void gerarCasa(ChunkData chunk, int x, int y, int z, Random random, boolean apenasParedes) {
        Material parede = random.nextBoolean() ? Material.COBBLESTONE : Material.STONE_BRICKS;
        Material quebrado = Material.CRACKED_STONE_BRICKS;
        int largura = 5 + random.nextInt(3);
        int profundidade = 4 + random.nextInt(3);
        int altura = 3 + random.nextInt(2);

        // Chão cinza
        for (int i = 0; i < largura; i++) {
            for (int j = 0; j < profundidade; j++) {
                Material chao = random.nextInt(6) == 0 ? Material.GRAVEL : Material.STONE_BRICKS;
                set(chunk, x + i, y - 1, z + j, chao);
            }
        }

        // Paredes com buracos
        for (int i = 0; i < largura; i++) {
            for (int h = 0; h < altura; h++) {
                if (random.nextInt(6) != 0) set(chunk, x + i, y + h, z, h > altura - 2 ? quebrado : parede);
                if (random.nextInt(6) != 0) set(chunk, x + i, y + h, z + profundidade - 1, h > altura - 2 ? quebrado : parede);
            }
        }
        for (int j = 0; j < profundidade; j++) {
            for (int h = 0; h < altura; h++) {
                if (random.nextInt(6) != 0) set(chunk, x, y + h, z + j, h > altura - 2 ? quebrado : parede);
                if (random.nextInt(6) != 0) set(chunk, x + largura - 1, y + h, z + j, h > altura - 2 ? quebrado : parede);
            }
        }

        // Teto (só se não for só paredes)
        if (!apenasParedes) {
            for (int i = 1; i < largura - 1; i++) {
                for (int j = 1; j < profundidade - 1; j++) {
                    if (random.nextInt(3) != 0) set(chunk, x + i, y + altura, z + j, quebrado);
                }
            }
        }

        // Detalhes internos
        if (random.nextInt(3) == 0) set(chunk, x + 2, y, z + 2, Material.SOUL_LANTERN);
        if (random.nextInt(4) == 0) set(chunk, x + 1, y, z + 1, Material.DEAD_BUSH);
    }

    private static void gerarTorre(ChunkData chunk, int x, int y, int z, Random random) {
        int altura = 8 + random.nextInt(5);
        for (int h = 0; h < altura; h++) {
            for (int i = -1; i <= 1; i++) {
                for (int j = -1; j <= 1; j++) {
                    if (i == 0 && j == 0) continue;
                    Material mat = h > altura - 4 ? Material.CRACKED_STONE_BRICKS : Material.STONE_BRICKS;
                    if (random.nextInt(7) != 0) set(chunk, x + i, y + h, z + j, mat);
                }
            }
        }
        // Escada interna
        for (int h = 0; h < altura; h += 2) {
            set(chunk, x, y + h, z, Material.STONE_BRICK_STAIRS);
        }
        // Ameias no topo
        for (int i = -2; i <= 2; i++) {
            if (i % 2 == 0) set(chunk, x + i, y + altura, z - 2, Material.STONE_BRICK_WALL);
        }
    }

    private static void gerarPoco(ChunkData chunk, int x, int y, int z, Random random) {
        // Borda do poço
        for (int i = -1; i <= 1; i++) {
            set(chunk, x + i, y, z - 1, Material.COBBLESTONE_WALL);
            set(chunk, x + i, y, z + 1, Material.COBBLESTONE_WALL);
        }
        set(chunk, x - 1, y, z, Material.COBBLESTONE_WALL);
        set(chunk, x + 1, y, z, Material.COBBLESTONE_WALL);

        // Profundidade com água escura
        for (int h = 1; h <= 4; h++) {
            set(chunk, x, y - h, z, h == 4 ? Material.SOUL_SAND : Material.AIR);
        }
        set(chunk, x, y - 1, z, Material.WATER);
    }

    private static void gerarAltar(ChunkData chunk, int x, int y, int z, Random random) {
        // Plataforma elevada
        for (int i = -2; i <= 2; i++) {
            for (int j = -2; j <= 2; j++) {
                set(chunk, x + i, y, z + j, Material.CHISELED_STONE_BRICKS);
            }
        }
        set(chunk, x, y + 1, z, Material.CRYING_OBSIDIAN);
        set(chunk, x, y + 2, z, Material.SOUL_LANTERN);

        // Pilares nos cantos
        for (int[] corner : new int[][]{{-2,-2},{2,-2},{-2,2},{2,2}}) {
            set(chunk, x + corner[0], y + 1, z + corner[1], Material.STONE_BRICK_WALL);
            set(chunk, x + corner[0], y + 2, z + corner[1], Material.STONE_BRICK_WALL);
        }
    }

    private static void gerarRua(ChunkData chunk, int cx, int cz, Random random) {
        // Rua horizontal passando pelo centro
        for (int x = 0; x < 16; x++) {
            int lx = Math.floorMod(x - cx, 16);
            if (lx >= 0 && lx < 16) {
                Material mat = random.nextInt(5) == 0 ? Material.GRAVEL : Material.STONE_SLAB;
                set(chunk, lx, 51, 8, mat);
            }
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private static boolean inRange(int cx, int cz, int x1, int z1, int x2, int z2) {
        return cx >= x1 && cx < x2 && cz >= z1 && cz < z2;
    }

    private static int localX(int worldCX, int offset) {
        return Math.floorMod(-worldCX + offset, 16);
    }

    private static int localZ(int worldCZ, int offset) {
        return Math.floorMod(-worldCZ + offset, 16);
    }

    private static void set(ChunkData chunk, int x, int y, int z, Material mat) {
        if (x >= 0 && x < 16 && z >= 0 && z < 16 && y >= -64 && y < 256) {
            chunk.setBlock(x, y, z, mat);
        }
    }
}