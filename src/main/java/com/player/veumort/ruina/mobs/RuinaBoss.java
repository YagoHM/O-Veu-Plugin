package com.player.veumort.ruina.mobs;

import com.player.veumort.VeuItems;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.boss.*;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.*;

/**
 * ── Balanceamento do Boss ──────────────────────────────────────────────────
 *  HP     : 500 → 200  (ainda sólido, mas um grupo pequeno consegue)
 *  Dano   : 12  → 7    (dói com ferro, mas não one-shot)
 *  Speed  : 0.35 → 0.28 (não persegue tão agressivamente)
 *  Fase 2 : threshold 40% → 30% (menos tempo agressivo)
 *
 *  Skills mantidas — são o que dá identidade ao boss, não o HP inflado.
 */
public class RuinaBoss implements Listener {

    private final JavaPlugin plugin;
    private BossBar bossBar;
    private UUID bossUUID = null;
    private int faseAtual = 1;
    private boolean morreu = false;

    private static final long COOLDOWN_MS = 60 * 60 * 1000;
    private long lastKilled = 0;
    private boolean bossVivo = false;

    /** HP do boss. Mude aqui para ajustar sem procurar no código. */
    private static final double BOSS_HP   = 200.0;
    /** Dano base do boss. */
    private static final double BOSS_DMG  = 7.0;
    /** Velocidade do boss (fase 1). */
    private static final double BOSS_SPD  = 0.28;
    /** Velocidade do boss (fase 2 — enlouquece). */
    private static final double BOSS_SPD2 = 0.38;
    /** % de vida que ativa a fase 2. */
    private static final double FASE2_PCT = 0.30;

    public static final int BOSS_X = 500;
    public static final int BOSS_Z = 0;

    public RuinaBoss(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean podeSpawnar() {
        return !bossVivo && (System.currentTimeMillis() - lastKilled >= COOLDOWN_MS);
    }

    public long tempoRestante() {
        return Math.max(0, (COOLDOWN_MS - (System.currentTimeMillis() - lastKilled)) / 1000);
    }

    // ── Spawna o boss ─────────────────────────────────────────────────────────

    public void spawnBoss(World world) {
        if (!podeSpawnar()) return;
        bossVivo = true;
        morreu   = false;
        faseAtual = 1;

        int y = world.getHighestBlockYAt(BOSS_X, BOSS_Z);
        Location loc = new Location(world, BOSS_X + 0.5, y + 1, BOSS_Z + 0.5);

        Illusioner boss = (Illusioner) world.spawnEntity(loc, EntityType.ILLUSIONER);
        boss.getAttribute(Attribute.GENERIC_MAX_HEALTH).setBaseValue(BOSS_HP);
        boss.setHealth(BOSS_HP);
        boss.getAttribute(Attribute.GENERIC_ATTACK_DAMAGE).setBaseValue(BOSS_DMG);
        boss.getAttribute(Attribute.GENERIC_MOVEMENT_SPEED).setBaseValue(BOSS_SPD);
        boss.setCustomName("§5§lO Ilusório");
        boss.setCustomNameVisible(true);
        boss.setRemoveWhenFarAway(false);
        boss.setPersistent(true);
        boss.setAI(true);

        // Espada com Sharpness 5 (era 8 — reduzida para combinar com o dano nerfado)
        ItemStack espada = new ItemStack(Material.DIAMOND_SWORD);
        espada.addUnsafeEnchantment(Enchantment.SHARPNESS, 5);
        boss.getEquipment().setItemInMainHand(espada);
        boss.getEquipment().setItemInMainHandDropChance(0.0f);

        bossUUID = boss.getUniqueId();

        bossBar = Bukkit.createBossBar("§5§l✦ O Ilusório", BarColor.PURPLE, BarStyle.SEGMENTED_10);
        bossBar.setProgress(1.0);

        world.getPlayers().forEach(p -> {
            if (dist2d(p.getLocation(), BOSS_X, BOSS_Z) < 120) bossBar.addPlayer(p);
        });

        iniciarLoop(boss);

        world.playSound(loc, Sound.ENTITY_WITHER_SPAWN, 2f, 0.4f);
        world.spawnParticle(Particle.EXPLOSION, loc, 5, 2, 1, 2);
    }

    // ── Loop principal ────────────────────────────────────────────────────────

    private void iniciarLoop(Illusioner boss) {
        new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                if (boss.isDead() || !boss.isValid() || boss.getHealth() <= 0) {
                    if (!morreu) handleBossDeath(boss);
                    cancel();
                    return;
                }

                double pct = boss.getHealth() / BOSS_HP;

                // Atualiza bossbar
                if (bossBar != null) {
                    bossBar.setProgress(Math.max(0.01, Math.min(1.0, pct)));
                    bossBar.setTitle("§5§l✦ O Ilusório  §7" + (int)(pct * 100) + "%");
                    for (Player p : boss.getWorld().getPlayers()) {
                        boolean perto = dist2d(p.getLocation(), BOSS_X, BOSS_Z) < 120;
                        boolean temBar = bossBar.getPlayers().contains(p);
                        if (perto && !temBar) bossBar.addPlayer(p);
                        else if (!perto && temBar) bossBar.removePlayer(p);
                    }
                }

                // Fase 2 — threshold 30% (era 40%)
                if (pct < FASE2_PCT && faseAtual == 1) {
                    faseAtual = 2;
                    boss.getAttribute(Attribute.GENERIC_MOVEMENT_SPEED).setBaseValue(BOSS_SPD2);
                    nearbyPlayers(boss, 80).forEach(p ->
                            p.sendTitle("§4§lFASE 2", "§cO Ilusório enlouquece!", 5, 50, 10));
                    boss.getWorld().playSound(boss.getLocation(), Sound.ENTITY_WITHER_SPAWN, 1.5f, 1.2f);
                }

                // Skills — intervalos maiores que o original para ser mais justo
                if (tick % 140 == 0)  ilusaoEspelhos(boss);   // era 120
                if (tick % 180 == 40) teleporteSombra(boss);  // era 160
                if (tick % 220 == 80) chuvaFlechas(boss);     // era 200
                if (faseAtual == 2 && tick % 200 == 20) explosaoEspiral(boss); // era 180

                // Partículas ambiente
                if (tick % 20 == 0) {
                    boss.getWorld().spawnParticle(Particle.WITCH,
                            boss.getLocation().clone().add(0, 1.5, 0),
                            3, 0.5, 0.8, 0.5, 0.02);
                }

                // Mantém na ilha
                if (dist2d(boss.getLocation(), BOSS_X, BOSS_Z) > 65) {
                    int y = boss.getWorld().getHighestBlockYAt(BOSS_X, BOSS_Z);
                    boss.teleport(new Location(boss.getWorld(), BOSS_X + 0.5, y + 1, BOSS_Z + 0.5));
                }

                tick++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // ── Skills ────────────────────────────────────────────────────────────────

    private void ilusaoEspelhos(Illusioner boss) {
        boss.getWorld().playSound(boss.getLocation(), Sound.ENTITY_ILLUSIONER_CAST_SPELL, 1.5f, 0.8f);
        boss.getWorld().spawnParticle(Particle.WITCH,
                boss.getLocation().add(0, 1, 0), 25, 2, 1, 2, 0.1);
        nearbyPlayers(boss, 15).forEach(p -> {
            p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS,  40, 0, false, false));
            p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,   60, 1, false, false));
        });
    }

    private void teleporteSombra(Illusioner boss) {
        List<Player> alvos = nearbyPlayers(boss, 30);
        if (alvos.isEmpty()) return;
        Player alvo = alvos.get(new Random().nextInt(alvos.size()));
        Location atras = alvo.getLocation().clone().add(
                alvo.getLocation().getDirection().multiply(-2.5));
        atras.setY(alvo.getLocation().getY());
        boss.getWorld().spawnParticle(Particle.PORTAL, boss.getLocation(), 15, 0.5, 1, 0.5, 0.2);
        boss.teleport(atras);
        boss.getWorld().spawnParticle(Particle.PORTAL, atras, 15, 0.5, 1, 0.5, 0.2);
        boss.getWorld().playSound(atras, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 0.6f);
    }

    private void chuvaFlechas(Illusioner boss) {
        boss.getWorld().playSound(boss.getLocation(),
                Sound.ENTITY_ILLUSIONER_PREPARE_MIRROR, 1.5f, 1f);
        nearbyPlayers(boss, 25).forEach(player -> new BukkitRunnable() {
            int shots = 0;
            @Override public void run() {
                if (shots >= 3 || !boss.isValid()) { cancel(); return; } // era 4 flechas
                Location from = boss.getLocation().clone().add(0, 2, 0);
                Vector dir = player.getLocation().clone().add(0, 1, 0).toVector()
                        .subtract(from.toVector()).normalize().add(new Vector(0, 0.12, 0));
                Arrow arrow = boss.getWorld().spawnArrow(from, dir, 1.2f, 2f);
                arrow.setShooter(boss);
                arrow.setDamage(4.0); // era 5.0
                shots++;
            }
        }.runTaskTimer(plugin, 0L, 7L));
    }

    private void explosaoEspiral(Illusioner boss) {
        Location center = boss.getLocation().clone();
        boss.getWorld().playSound(center, Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 1.5f, 0.4f);
        new BukkitRunnable() {
            double angle = 0; int count = 0;
            @Override public void run() {
                if (count >= 40 || !boss.isValid()) { cancel(); return; } // era 50
                double r = count * 0.28;
                Location pl = new Location(center.getWorld(),
                        center.getX() + r * Math.cos(angle),
                        center.getY() + 0.5,
                        center.getZ() + r * Math.sin(angle));
                center.getWorld().spawnParticle(Particle.WITCH, pl, 2, 0.1, 0.1, 0.1, 0.03);
                center.getWorld().getNearbyEntities(pl, 1.2, 1.5, 1.2).forEach(e -> {
                    if (e instanceof Player p) p.damage(4.0, boss); // era 6.0
                });
                angle += Math.PI / 8;
                count++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // ── Morte ─────────────────────────────────────────────────────────────────

    @EventHandler(priority = EventPriority.MONITOR)
    public void onBossDeath(EntityDeathEvent e) {
        if (!(e.getEntity() instanceof Illusioner ill)) return;
        if (bossUUID == null || !ill.getUniqueId().equals(bossUUID)) return;
        if (morreu) return;
        morreu = true;
        handleBossDeath(ill);
        e.getDrops().clear();
        e.setDroppedExp(0);
        adicionarDrops(e.getDrops());
    }

    private void handleBossDeath(LivingEntity boss) {
        if (bossBar != null) { bossBar.removeAll(); bossBar = null; }
        bossUUID = null;
        bossVivo = false;
        faseAtual = 1;
        lastKilled = System.currentTimeMillis();

        Location loc = boss.getLocation();
        World world = loc.getWorld();
        world.strikeLightningEffect(loc);
        world.playSound(loc, Sound.UI_TOAST_CHALLENGE_COMPLETE, 2f, 0.6f);
        world.spawnParticle(Particle.EXPLOSION, loc, 10, 3, 2, 3);

        world.getPlayers().forEach(p ->
                p.sendTitle("§5O Ilusório foi derrotado",
                        "§8Vá ao Altar da Ruína", 20, 100, 20));
    }

    private void adicionarDrops(List<ItemStack> drops) {
        // Itens obrigatórios de saída
        drops.add(VeuItems.livroSaida());
        drops.add(VeuItems.coracao());

        // Livros encantados (rebalanceados — sem níveis absurdos)
        drops.add(livroEncantado(Enchantment.SHARPNESS,  6));
        drops.add(livroEncantado(Enchantment.PROTECTION, 5));
        drops.add(livroEncantado(Enchantment.EFFICIENCY, 5));
        drops.add(livroEncantado(Enchantment.MENDING,    1));
        drops.add(livroEncantado(Enchantment.UNBREAKING, 4));
        if (new Random().nextBoolean())
            drops.add(livroEncantado(Enchantment.FORTUNE, 4));

        // Shards — recompensa generosa
        for (int i = 0; i < 8; i++) drops.add(VeuItems.shard());

        // Itens de colonização e transporte como bônus de boss
        Random r = new Random();
        for (int i = 0; i < 3; i++) drops.add(RuinaMobs.dropColonizacao(r));
        drops.add(new ItemStack(Material.ENDER_PEARL, 3 + r.nextInt(4)));
        drops.add(new ItemStack(Material.WATER_BUCKET));
        drops.add(new ItemStack(Material.LAVA_BUCKET));
        drops.add(new ItemStack(Material.OAK_SAPLING,  4 + r.nextInt(4)));
    }

    // ── Proteções ─────────────────────────────────────────────────────────────

    @EventHandler(priority = EventPriority.HIGH)
    public void onBossDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Illusioner ill)) return;
        if (bossUUID == null || !ill.getUniqueId().equals(bossUUID)) return;
        if (e.getCause() == EntityDamageEvent.DamageCause.VOID ||
                e.getCause() == EntityDamageEvent.DamageCause.BLOCK_EXPLOSION ||
                e.getCause() == EntityDamageEvent.DamageCause.ENTITY_EXPLOSION) {
            e.setCancelled(true);
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private List<Player> nearbyPlayers(Entity e, double range) {
        List<Player> list = new ArrayList<>();
        for (Entity nearby : e.getNearbyEntities(range, range / 2, range)) {
            if (nearby instanceof Player p &&
                    p.getGameMode() != GameMode.CREATIVE &&
                    p.getGameMode() != GameMode.SPECTATOR) list.add(p);
        }
        return list;
    }

    private double dist2d(Location loc, double x, double z) {
        return Math.sqrt(Math.pow(loc.getX() - x, 2) + Math.pow(loc.getZ() - z, 2));
    }

    private ItemStack livroEncantado(Enchantment ench, int level) {
        ItemStack book = new ItemStack(Material.ENCHANTED_BOOK);
        EnchantmentStorageMeta meta = (EnchantmentStorageMeta) book.getItemMeta();
        meta.addStoredEnchant(ench, level, true);
        book.setItemMeta(meta);
        return book;
    }
}