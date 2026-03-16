package com.player.veumort.ruina.islands;

import com.player.veumort.ruina.mobs.RuinaBoss;
import com.player.veumort.ruina.mobs.RuinaMobs;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.boss.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.generator.ChunkGenerator.ChunkData;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;

public class BossIsland implements Listener {

    private final JavaPlugin plugin;
    private final RuinaBoss ruinaBoss;

    public static final int BOSS_X = 500;
    public static final int BOSS_Z = 0;
    public static final int RAIO = 70;

    // Ilha fica 20 blocos acima das outras pra não misturar
    private static final int BASE_Y = 75;

    private boolean desafioAtivo = false;
    private final List<UUID> guardioes = new ArrayList<>();

    // Bossbar do desafio
    private BossBar guardioesBar;
    // Bossbar de cooldown/status
    private BossBar cooldownBar;

    // Players que já estão na ilha (para não re-disparar)
    private final Set<UUID> playersNaIlha = new HashSet<>();

    public BossIsland(JavaPlugin plugin, RuinaBoss ruinaBoss) {
        this.plugin = plugin;
        this.ruinaBoss = ruinaBoss;
        iniciarCooldownDisplay();
        iniciarVerificacaoEntrada();
        iniciarUltimoGuardiaoLoop();
    }

    // ── Verificação de entrada — a cada 1s, não por movimento ────────────────

    private void iniciarVerificacaoEntrada() {
        new BukkitRunnable() {
            @Override
            public void run() {
                World ruins = Bukkit.getWorld("ruins");
                if (ruins == null) return;

                for (Player p : ruins.getPlayers()) {
                    if (p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR) continue;
                    boolean dentro = dist2d(p.getX(), p.getZ(), BOSS_X, BOSS_Z) < RAIO + 10;

                    if (dentro && playersNaIlha.add(p.getUniqueId())) {
                        // Entrou agora
                        if (!desafioAtivo && ruinaBoss.podeSpawnar()) {
                            iniciarDesafio(ruins);
                        }
                    } else if (!dentro) {
                        playersNaIlha.remove(p.getUniqueId());
                    }
                }
            }
        }.runTaskTimer(plugin, 0L, 20L);
    }

    // ── Último guardião: destacar quando só resta 1 ───────────────────────────

    private void iniciarUltimoGuardiaoLoop() {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (guardioes.size() != 1) return;
                World ruins = Bukkit.getWorld("ruins");
                if (ruins == null) return;

                UUID uid = guardioes.get(0);
                ruins.getEntities().stream()
                        .filter(e -> e.getUniqueId().equals(uid) && e instanceof LivingEntity)
                        .map(e -> (LivingEntity) e)
                        .findFirst()
                        .ifPresent(g -> {
                            // Pulsação de partículas no último guardião
                            g.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME,
                                    g.getLocation().add(0, 1.5, 0), 8, 0.3, 0.5, 0.3, 0.05);
                            // Glow para todos verem
                            g.setGlowing(true);
                            // Mensagem de coordenadas a cada 3s para players perto
                            ruins.getPlayers().stream()
                                    .filter(p -> dist2d(p.getX(), p.getZ(), BOSS_X, BOSS_Z) < RAIO + 30)
                                    .forEach(p -> p.sendActionBar(
                                            "§c⚠ Último guardião: §f" + (int)g.getX() + ", " + (int)g.getY() + ", " + (int)g.getZ()
                                    ));
                        });
            }
        }.runTaskTimer(plugin, 0L, 60L); // a cada 3s
    }

    // ── Bossbar de cooldown ───────────────────────────────────────────────────

    private void iniciarCooldownDisplay() {
        cooldownBar = Bukkit.createBossBar("§7...", BarColor.YELLOW, BarStyle.SOLID);

        new BukkitRunnable() {
            @Override
            public void run() {
                World ruins = Bukkit.getWorld("ruins");
                if (ruins == null) return;

                // Oculta a bossbar de cooldown durante desafio ativo
                if (desafioAtivo) {
                    ruins.getPlayers().forEach(cooldownBar::removePlayer);
                    return;
                }

                if (ruinaBoss.podeSpawnar()) {
                    cooldownBar.setTitle("§a✦ O Ilusório pode ser invocado");
                    cooldownBar.setColor(BarColor.GREEN);
                    cooldownBar.setProgress(1.0);
                } else {
                    long seg = ruinaBoss.tempoRestante();
                    cooldownBar.setTitle(String.format("§c✦ O Ilusório descansa — §c%02d:%02d", seg / 60, seg % 60));
                    cooldownBar.setColor(BarColor.RED);
                    cooldownBar.setProgress(Math.max(0.01, seg / 3600.0));
                }

                // Apenas players perto da ilha veem o cooldown
                for (Player p : ruins.getPlayers()) {
                    boolean perto = dist2d(p.getX(), p.getZ(), BOSS_X, BOSS_Z) < RAIO + 50;
                    boolean temBar = cooldownBar.getPlayers().contains(p);
                    if (perto && !temBar) cooldownBar.addPlayer(p);
                    else if (!perto && temBar) cooldownBar.removePlayer(p);
                }
            }
        }.runTaskTimer(plugin, 0L, 20L);
    }

    // ── Geração do terreno — ilha elevada e mais bonita ───────────────────────

    public static void generate(ChunkData chunk, int chunkX, int chunkZ, Random random) {
        int cx = chunkX * 16;
        int cz = chunkZ * 16;

        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int wx = cx + x;
                int wz = cz + z;
                double dist = dist2d(wx, wz, BOSS_X, BOSS_Z);
                if (dist > RAIO) continue;

                double edge = dist / RAIO;
                // Terreno irregular com ondas
                double noise = Math.sin(wx * 0.18) * Math.cos(wz * 0.18) * 5
                        + Math.sin(wx * 0.07) * Math.cos(wz * 0.09) * 4;
                int baseY = (int)(BASE_Y - edge * 10 + noise);

                // Borda: cai gradualmente
                if (edge > 0.88) {
                    baseY -= (int)((edge - 0.88) * 30);
                    if (baseY < BASE_Y - 18) continue; // queda abrupta na borda
                }

                // Superfície — mistura de materiais escuros
                Material surface = switch (random.nextInt(8)) {
                    case 0 -> Material.CRYING_OBSIDIAN;
                    case 1 -> Material.BLACKSTONE;
                    case 2 -> Material.BASALT;
                    case 3 -> Material.CHISELED_DEEPSLATE;
                    default -> Material.DEEPSLATE;
                };
                chunk.setBlock(x, baseY, z, surface);
                for (int y = baseY - 1; y >= baseY - 8; y--) chunk.setBlock(x, y, z, Material.DEEPSLATE);
                // Núcleo de bedrock
                chunk.setBlock(x, baseY - 9, z, Material.BEDROCK);

                // Decoração
                if (dist < 55 && random.nextInt(10) == 0) chunk.setBlock(x, baseY + 1, z, Material.SOUL_LANTERN);
                if (dist < 50 && random.nextInt(14) == 0) chunk.setBlock(x, baseY + 1, z, Material.AMETHYST_CLUSTER);
                if (dist > 30 && random.nextInt(8) == 0) chunk.setBlock(x, baseY + 1, z, Material.CRYING_OBSIDIAN);

                // Muralha na borda
                if (edge > 0.80 && edge < 0.87 && random.nextInt(2) == 0) {
                    chunk.setBlock(x, baseY + 1, z, Material.BLACKSTONE_WALL);
                    if (random.nextInt(5) == 0) chunk.setBlock(x, baseY + 2, z, Material.BLACKSTONE_WALL);
                }

                // ── Altar central ─────────────────────────────────────────────
                // Plataforma de ouro 7x7 ao redor do centro
                if (dist < 7) {
                    chunk.setBlock(x, baseY - 1, z, Material.BEDROCK);
                    chunk.setBlock(x, baseY, z, Material.GOLD_BLOCK);
                }

                // Pilares nos 4 cantos exatos (±4, ±4)
                if ((Math.abs(wx - BOSS_X) == 4 && Math.abs(wz - BOSS_Z) == 4)) {
                    chunk.setBlock(x, baseY - 1, z, Material.BEDROCK);
                    for (int h = 0; h <= 6; h++) chunk.setBlock(x, baseY + h, z, Material.GOLD_BLOCK);
                    chunk.setBlock(x, baseY + 7, z, Material.GLOWSTONE);
                    chunk.setBlock(x, baseY + 8, z, Material.SEA_LANTERN);
                }

                // Meio dos lados (±4, 0) e (0, ±4) — pilaretes menores
                if ((Math.abs(wx - BOSS_X) == 4 && wz == BOSS_Z) ||
                        (wx == BOSS_X && Math.abs(wz - BOSS_Z) == 4)) {
                    chunk.setBlock(x, baseY - 1, z, Material.BEDROCK);
                    for (int h = 0; h <= 3; h++) chunk.setBlock(x, baseY + h, z, Material.GOLD_BLOCK);
                    chunk.setBlock(x, baseY + 4, z, Material.GLOWSTONE);
                }

                // Centro exato
                if (wx == BOSS_X && wz == BOSS_Z) {
                    chunk.setBlock(x, baseY - 1, z, Material.BEDROCK);
                    chunk.setBlock(x, baseY, z, Material.BEDROCK);
                    chunk.setBlock(x, baseY + 1, z, Material.GOLD_BLOCK);
                    chunk.setBlock(x, baseY + 2, z, Material.CRYING_OBSIDIAN);
                    chunk.setBlock(x, baseY + 3, z, Material.AMETHYST_BLOCK);
                    chunk.setBlock(x, baseY + 4, z, Material.GOLD_BLOCK);
                    chunk.setBlock(x, baseY + 5, z, Material.GLOWSTONE);
                    chunk.setBlock(x, baseY + 6, z, Material.SEA_LANTERN);
                }

                // Escadarias de pedra até o altar (caminhos a cada 90°)
                if (wx == BOSS_X && wz > BOSS_Z && dist < RAIO * 0.7) {
                    if (random.nextInt(3) == 0) chunk.setBlock(x, baseY + 1, z, Material.DEEPSLATE_TILES);
                }
            }
        }
    }

    // ── Inicia o desafio ──────────────────────────────────────────────────────

    private synchronized void iniciarDesafio(World world) {
        if (desafioAtivo) return;
        desafioAtivo = true;
        guardioes.clear();

        Random r = new Random();
        // Spawna 8 guardiões em círculo ao redor do altar
        for (int i = 0; i < 8; i++) {
            double angle = (2 * Math.PI / 8) * i;
            double distSpawn = 22 + r.nextInt(10);
            int gx = (int)(BOSS_X + distSpawn * Math.cos(angle));
            int gz = (int)(BOSS_Z + distSpawn * Math.sin(angle));
            int gy = world.getHighestBlockYAt(gx, gz);
            if (gy < BASE_Y - 5) gy = BASE_Y; // fallback se não achar bloco

            WitherSkeleton g = (WitherSkeleton) world.spawnEntity(
                    new Location(world, gx + 0.5, gy + 1, gz + 0.5), EntityType.WITHER_SKELETON);
            RuinaMobs.aplicarCustomizacao(g);
            g.getAttribute(Attribute.GENERIC_MAX_HEALTH).setBaseValue(250.0);
            g.setHealth(250.0);
            g.getAttribute(Attribute.GENERIC_SCALE).setBaseValue(1.8);
            g.setCustomName("§cGuardião da Ruína §7[" + (i + 1) + "/8]");
            g.setCustomNameVisible(true);
            g.setRemoveWhenFarAway(false);
            guardioes.add(g.getUniqueId());
        }

        // Bossbar do desafio
        guardioesBar = Bukkit.createBossBar(
                "§c⚔ Guardiões §7— §c8 §7restantes", BarColor.RED, BarStyle.SEGMENTED_12);
        world.getPlayers().forEach(guardioesBar::addPlayer);

        world.getPlayers().forEach(p -> {
            p.sendTitle("§c⚠ Guardiões Acordaram", "§8Derrote todos para invocar O Ilusório", 20, 80, 20);
            p.playSound(p.getLocation(), Sound.ENTITY_WITHER_SPAWN, 1f, 0.5f);
        });
    }

    // ── Morte de guardião ─────────────────────────────────────────────────────

    @EventHandler
    public void onGuardiaoDeath(EntityDeathEvent e) {
        UUID id = e.getEntity().getUniqueId();
        if (!guardioes.remove(id)) return; // retorna false se não estava na lista

        int restantes = guardioes.size();

        // Dropa armadura garantida (além dos drops normais)
        EntityEquipment eq = e.getEntity().getEquipment();
        if (eq != null) {
            if (eq.getHelmet() != null) e.getDrops().add(eq.getHelmet().clone());
            if (eq.getChestplate() != null) e.getDrops().add(eq.getChestplate().clone());
        }

        // Atualiza bossbar
        if (guardioesBar != null) {
            if (restantes > 0) {
                guardioesBar.setTitle("§c⚔ Guardiões §7— §c" + restantes + " §7restantes");
                guardioesBar.setProgress(Math.max(0.01, restantes / 8.0));
            } else {
                guardioesBar.setTitle("§4Todos os Guardiões foram derrotados!");
                guardioesBar.setProgress(0.01);
            }
        }

        // Alerta de último guardião
        if (restantes == 1) {
            e.getEntity().getWorld().getPlayers().stream()
                    .filter(p -> dist2d(p.getX(), p.getZ(), BOSS_X, BOSS_Z) < RAIO + 40)
                    .forEach(p -> {
                        p.sendTitle("§e1 Guardião Restante!", "§8Procure a luz da alma", 10, 60, 10);
                        p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 0.5f);
                    });
        }

        // Todos mortos → spawna boss
        if (restantes <= 0) {
            if (guardioesBar != null) { guardioesBar.removeAll(); guardioesBar = null; }
            desafioAtivo = false;

            World world = e.getEntity().getWorld();
            world.getPlayers().forEach(p -> {
                p.sendTitle("§5§lO Ilusório Desperta", "§8A névoa engrossa...", 20, 120, 20);
                p.playSound(p.getLocation(), Sound.ENTITY_ILLUSIONER_CAST_SPELL, 2f, 0.5f);
            });
            ruinaBoss.spawnBoss(world);
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private static double dist2d(double x1, double z1, double x2, double z2) {
        return Math.sqrt(Math.pow(x1 - x2, 2) + Math.pow(z1 - z2, 2));
    }
}