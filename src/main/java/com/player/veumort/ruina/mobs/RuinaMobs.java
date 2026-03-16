package com.player.veumort.ruina.mobs;

import com.player.veumort.VeuItems;
import com.player.veumort.ruina.DeathInsurance;
import com.player.veumort.ruina.MobSack;
import com.player.veumort.ruina.soul.PurpleItems;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;

public class RuinaMobs implements Listener {

    private static final String WORLD = "ruins";
    private final JavaPlugin plugin;
    private static final Set<UUID> endermanPacificos = new HashSet<>();
    // Mobs especiais (montados, com lança, etc.) — drop bônus ao morrer
    private static final Set<UUID> mobsEspeciais = new HashSet<>();

    public RuinaMobs(final JavaPlugin plugin) {
        this.plugin = plugin;
        this.iniciarSpawnLoop();
    }

    private void iniciarSpawnLoop() {
        new BukkitRunnable() {
            public void run() {
                World world = Bukkit.getWorld(WORLD);
                if (world == null) return;
                for (Player player : world.getPlayers()) {
                    if (player.getGameMode() == GameMode.CREATIVE ||
                            player.getGameMode() == GameMode.SPECTATOR) continue;
                    long nearby = player.getNearbyEntities(22, 15, 22).stream()
                            .filter(e -> e instanceof Monster || e instanceof Breeze).count();
                    if (nearby >= 10L) continue;
                    int toSpawn = 1 + new Random().nextInt(3);
                    for (int i = 0; i < toSpawn; i++) spawnMobPerto(player);
                    if (new Random().nextInt(20) == 0) spawnMobPassivo(player);
                }
            }
        }.runTaskTimer((Plugin) plugin, 100L, 140L);
    }

    private void spawnMobPerto(final Player player) {
        Random r = new Random();
        for (int attempt = 0; attempt < 8; attempt++) {
            double angle = r.nextDouble() * 2.0 * Math.PI;
            double dist = 12.0 + r.nextDouble() * 18.0;
            int x = (int)(player.getX() + dist * Math.cos(angle));
            int z = (int)(player.getZ() + dist * Math.sin(angle));
            int y = player.getWorld().getHighestBlockYAt(x, z);
            if (y < 20 || y > 200) continue;
            Material top = player.getWorld().getBlockAt(x, y, z).getType();
            if (top == Material.AIR || top == Material.VOID_AIR || top == Material.WATER) continue;
            Location loc = new Location(player.getWorld(), x + 0.5, y + 1, z + 0.5);
            boolean ilhaElevada = y > 85;

            // 15% chance de mob especial
            if (r.nextInt(100) < 15) {
                spawnMobEspecial(player.getWorld(), loc, r, ilhaElevada);
                return;
            }

            // Evoker removido do pool normal — só aparece como mob especial montado
            int range = ilhaElevada ? 32 : 28;
            EntityType type = switch (r.nextInt(range)) {
                case 0, 1, 2  -> EntityType.WITHER_SKELETON;
                case 3, 4     -> EntityType.HUSK;
                case 5, 6     -> EntityType.STRAY;
                case 7, 8     -> EntityType.ZOMBIE;
                case 9, 10    -> EntityType.SKELETON;
                case 11       -> EntityType.PHANTOM;
                case 12, 13   -> EntityType.CREEPER;
                case 14       -> EntityType.ENDERMAN;
                case 15, 16   -> EntityType.VINDICATOR;
                case 17, 18   -> EntityType.PILLAGER;
                case 19       -> EntityType.BOGGED;
                default       -> EntityType.ZOMBIE;
            };

            LivingEntity mob = (LivingEntity) player.getWorld().spawnEntity(loc, type);
            if (mob instanceof Enderman enderman) aplicarEndermanPacifico(enderman);
            else aplicarCustomizacao(mob);
            return;
        }
    }

    private void spawnMobEspecial(final World world, final Location loc,
                                  final Random r, final boolean ilhaElevada) {
        int tipo = r.nextInt(ilhaElevada ? 8 : 6);
        switch (tipo) {

            // Cavaleiro Esqueleto (Stray em cima de SkeletonHorse + arco potente)
            case 0 -> {
                SkeletonHorse horse = (SkeletonHorse) world.spawnEntity(loc, EntityType.SKELETON_HORSE);
                horse.setAdult();
                escalionar(horse, 1.1 + r.nextDouble() * 0.2);
                reforcarHp(horse, 1.5);

                Stray rider = (Stray) world.spawnEntity(loc, EntityType.STRAY);
                aplicarCustomizacao(rider);
                EntityEquipment eq = rider.getEquipment();
                if (eq != null) {
                    ItemStack bow = new ItemStack(Material.BOW);
                    bow.addUnsafeEnchantment(Enchantment.POWER,     4 + r.nextInt(3));
                    bow.addUnsafeEnchantment(Enchantment.PUNCH,     1 + r.nextInt(3));
                    bow.addUnsafeEnchantment(Enchantment.UNBREAKING, 3);
                    eq.setItemInMainHand(bow);
                    eq.setItemInMainHandDropChance(0.18f);
                }
                horse.addPassenger(rider);
                rider.setCustomName("§bCavaleiro do Vazio");
                rider.setCustomNameVisible(true);
                marcarEspecial(rider); marcarEspecial(horse);
            }

            // Arqueiro da Tempestade (Skeleton em cima de Breeze)
            case 1 -> {
                Breeze breeze = (Breeze) world.spawnEntity(loc, EntityType.BREEZE);
                escalionar(breeze, 1.2 + r.nextDouble() * 0.15);
                reforcarHp(breeze, 1.4);

                Skeleton archer = (Skeleton) world.spawnEntity(loc, EntityType.SKELETON);
                aplicarCustomizacao(archer);
                EntityEquipment eq = archer.getEquipment();
                if (eq != null) {
                    ItemStack bow = new ItemStack(Material.BOW);
                    bow.addUnsafeEnchantment(Enchantment.POWER,     5 + r.nextInt(3));
                    bow.addUnsafeEnchantment(Enchantment.FLAME,     1);
                    bow.addUnsafeEnchantment(Enchantment.PUNCH,     2 + r.nextInt(2));
                    bow.addUnsafeEnchantment(Enchantment.UNBREAKING, 3);
                    eq.setItemInMainHand(bow);
                    eq.setItemInMainHandDropChance(0.20f);
                }
                breeze.addPassenger(archer);
                archer.setCustomName("§3Atirador da Tempestade");
                archer.setCustomNameVisible(true);
                marcarEspecial(archer); marcarEspecial(breeze);
            }

            // Lanceiro da Ruína (Zombie/Husk com Tridente encantado)
            case 2 -> {
                EntityType base = r.nextBoolean() ? EntityType.ZOMBIE : EntityType.HUSK;
                LivingEntity lanceiro = (LivingEntity) world.spawnEntity(loc, base);
                aplicarCustomizacao(lanceiro);
                EntityEquipment eq = lanceiro.getEquipment();
                if (eq != null) {
                    ItemStack trident = new ItemStack(Material.TRIDENT);
                    trident.addUnsafeEnchantment(Enchantment.IMPALING,   3 + r.nextInt(3));
                    trident.addUnsafeEnchantment(Enchantment.UNBREAKING, 3 + r.nextInt(2));
                    if (r.nextInt(4) == 0) trident.addUnsafeEnchantment(Enchantment.CHANNELING, 1);
                    if (r.nextInt(5) == 0) trident.addUnsafeEnchantment(Enchantment.LOYALTY, 1 + r.nextInt(3));
                    eq.setItemInMainHand(trident);
                    eq.setItemInMainHandDropChance(0.22f);
                    eq.setHelmet(new ItemStack(r.nextBoolean() ? Material.IRON_HELMET : Material.DIAMOND_HELMET));
                    eq.setHelmetDropChance(0.10f);
                }
                lanceiro.setCustomName("§6Lanceiro da Ruína");
                lanceiro.setCustomNameVisible(true);
                marcarEspecial(lanceiro);
            }

            // Ceifador das Sombras (WitherSkeleton grande com arco ou espada NTH)
            case 3 -> {
                WitherSkeleton wskel = (WitherSkeleton) world.spawnEntity(loc, EntityType.WITHER_SKELETON);
                aplicarCustomizacao(wskel);
                escalionar(wskel, 1.45 + r.nextDouble() * 0.2);
                EntityEquipment eq = wskel.getEquipment();
                if (eq != null) {
                    if (r.nextBoolean()) {
                        ItemStack bow = new ItemStack(Material.BOW);
                        bow.addUnsafeEnchantment(Enchantment.POWER,     4 + r.nextInt(3));
                        bow.addUnsafeEnchantment(Enchantment.PUNCH,     2 + r.nextInt(2));
                        bow.addUnsafeEnchantment(Enchantment.FLAME,     1);
                        bow.addUnsafeEnchantment(Enchantment.UNBREAKING, 3);
                        eq.setItemInMainHand(bow);
                        eq.setItemInMainHandDropChance(0.20f);
                    } else {
                        ItemStack sword = new ItemStack(Material.NETHERITE_SWORD);
                        sword.addUnsafeEnchantment(Enchantment.SHARPNESS,  4 + r.nextInt(3));
                        sword.addUnsafeEnchantment(Enchantment.FIRE_ASPECT, 1);
                        sword.addUnsafeEnchantment(Enchantment.UNBREAKING,  3);
                        eq.setItemInMainHand(sword);
                        eq.setItemInMainHandDropChance(0.22f);
                    }
                }
                wskel.setCustomName("§8Ceifador das Sombras");
                wskel.setCustomNameVisible(true);
                marcarEspecial(wskel);
            }

            // Sombra do Abismo (Phantom grande — voa alto)
            case 4 -> {
                Phantom phantom = (Phantom) world.spawnEntity(
                        loc.clone().add(0, 8 + r.nextInt(6), 0), EntityType.PHANTOM);
                phantom.setSize(3 + r.nextInt(3)); // tamanho 3-5
                reforcarHp(phantom, 1.8);
                phantom.setCustomName("§9Sombra do Abismo");
                phantom.setCustomNameVisible(true);
                marcarEspecial(phantom);
            }

            // Executor do Véu (Vindicator com machado encantado)
            case 5 -> {
                Vindicator vindicator = (Vindicator) world.spawnEntity(loc, EntityType.VINDICATOR);
                aplicarCustomizacao(vindicator);
                EntityEquipment eq = vindicator.getEquipment();
                if (eq != null) {
                    ItemStack axe = new ItemStack(r.nextInt(4) == 0 ? Material.NETHERITE_AXE : Material.DIAMOND_AXE);
                    axe.addUnsafeEnchantment(Enchantment.SHARPNESS,  4 + r.nextInt(3));
                    axe.addUnsafeEnchantment(Enchantment.EFFICIENCY, 3 + r.nextInt(3));
                    axe.addUnsafeEnchantment(Enchantment.UNBREAKING,  3);
                    if (r.nextBoolean()) axe.addUnsafeEnchantment(Enchantment.MENDING, 1);
                    eq.setItemInMainHand(axe);
                    eq.setItemInMainHandDropChance(0.25f);
                }
                vindicator.setCustomName("§cExecutor do Véu");
                vindicator.setCustomNameVisible(true);
                marcarEspecial(vindicator);
            }

            // Predador Voador (Pillager em cima de Phantom) — só ilhas altas
            case 6 -> {
                Phantom phantom = (Phantom) world.spawnEntity(
                        loc.clone().add(0, 6, 0), EntityType.PHANTOM);
                phantom.setSize(2);
                reforcarHp(phantom, 1.3);

                Pillager pillager = (Pillager) world.spawnEntity(loc, EntityType.PILLAGER);
                aplicarCustomizacao(pillager);
                EntityEquipment eq = pillager.getEquipment();
                if (eq != null) {
                    ItemStack crossbow = new ItemStack(Material.CROSSBOW);
                    crossbow.addUnsafeEnchantment(Enchantment.QUICK_CHARGE, 2 + r.nextInt(2));
                    crossbow.addUnsafeEnchantment(Enchantment.PIERCING,     3 + r.nextInt(2));
                    crossbow.addUnsafeEnchantment(Enchantment.MULTISHOT,    1);
                    crossbow.addUnsafeEnchantment(Enchantment.UNBREAKING,   3);
                    eq.setItemInMainHand(crossbow);
                    eq.setItemInMainHandDropChance(0.25f);
                }
                phantom.addPassenger(pillager);
                pillager.setCustomName("§4Predador Voador");
                pillager.setCustomNameVisible(true);
                marcarEspecial(pillager); marcarEspecial(phantom);
            }

            // Evocador Montado (Evoker em cima de SkeletonHorse) — só ilhas altas
            case 7 -> {
                SkeletonHorse horse = (SkeletonHorse) world.spawnEntity(loc, EntityType.SKELETON_HORSE);
                horse.setAdult();
                escalionar(horse, 1.2);
                reforcarHp(horse, 1.6);

                Evoker evoker = (Evoker) world.spawnEntity(loc, EntityType.EVOKER);
                reforcarHp(evoker, 1.5);
                evoker.setCustomName("§5§lEvocador Montado");
                evoker.setCustomNameVisible(true);
                horse.addPassenger(evoker);
                marcarEspecial(evoker); marcarEspecial(horse);
            }
        }
    }

    private void spawnMobPassivo(final Player player) {
        Random r = new Random();
        for (int attempt = 0; attempt < 6; attempt++) {
            double angle = r.nextDouble() * 2.0 * Math.PI;
            double dist = 10.0 + r.nextDouble() * 15.0;
            int x = (int)(player.getX() + dist * Math.cos(angle));
            int z = (int)(player.getZ() + dist * Math.sin(angle));
            int y = player.getWorld().getHighestBlockYAt(x, z);
            if (y < 20 || y > 200) continue;
            Material top = player.getWorld().getBlockAt(x, y, z).getType();
            if (top == Material.AIR || top == Material.VOID_AIR || top == Material.WATER) continue;
            Location loc = new Location(player.getWorld(), x + 0.5, y + 1, z + 0.5);

            EntityType tipo = switch (r.nextInt(20)) {
                case 0, 1, 2, 3, 4 -> EntityType.COW;
                case 5, 6, 7, 8    -> EntityType.SHEEP;
                case 9, 10, 11     -> EntityType.PIG;
                case 12, 13        -> EntityType.CHICKEN;
                case 14            -> EntityType.RABBIT;
                case 15            -> EntityType.VILLAGER;
                default            -> EntityType.COW;
            };

            LivingEntity passivo = (LivingEntity) player.getWorld().spawnEntity(loc, tipo);
            if (passivo instanceof Villager v) {
                v.setCustomName("§aHabitante Errante");
                v.setCustomNameVisible(true);
                v.setRemoveWhenFarAway(false);
            }
            return;
        }
    }

    @EventHandler
    public void onSpawn(final CreatureSpawnEvent e) {
        if (!e.getEntity().getWorld().getName().equals(WORLD)) return;
        if (e.getEntity() instanceof EnderDragon) { e.setCancelled(true); return; }
        LivingEntity entity = e.getEntity();
        if (entity instanceof Enderman enderman) { aplicarEndermanPacifico(enderman); return; }
        if (!(entity instanceof Monster) && !(entity instanceof Breeze)) return;
        aplicarCustomizacao(entity);
    }

    @EventHandler
    public void onDeath(final EntityDeathEvent e) {
        LivingEntity entity = e.getEntity();
        if (!entity.getWorld().getName().equals(WORLD)) return;

        // Enderman pacífico
        if (entity instanceof Enderman && endermanPacificos.contains(entity.getUniqueId())) {
            endermanPacificos.remove(entity.getUniqueId());
            e.getDrops().clear();
            e.setDroppedExp(0);
            e.getDrops().add(VeuItems.shard());
            if (new Random().nextInt(10) < 3) e.getDrops().add(VeuItems.shard());
            entity.getWorld().spawnParticle(Particle.PORTAL, entity.getLocation().add(0,1,0), 25, 0.5,1.0,0.5,0.15);
            entity.getWorld().playSound(entity.getLocation(), Sound.ENTITY_ENDERMAN_DEATH, 1f, 0.8f);
            return;
        }

        if (!(entity instanceof Monster) && !(entity instanceof Breeze)) return;

        Random r = new Random();
        boolean especial = mobsEspeciais.remove(entity.getUniqueId());

        // Loot base
        if (r.nextInt(100) < 40) e.getDrops().add(VeuItems.shard());
        if (r.nextInt(100) < 15) e.getDrops().add(VeuItems.shard());
        if (r.nextInt(100) <  6) e.getDrops().add(DeathInsurance.criar());
        if (r.nextInt(100) < 32) e.getDrops().add(dropComida(r));
        if (r.nextInt(100) < 28) e.getDrops().add(dropRecurso(r));
        if (r.nextInt(100) < 26) e.getDrops().add(dropColonizacao(r));
        if (r.nextInt(100) < 18) {
            ItemStack t = dropTransporte(r);
            e.getDrops().add(t);
            if (t != null && t.getType() == Material.ELYTRA && r.nextInt(10) < 4)
                e.getDrops().add(new ItemStack(Material.PHANTOM_MEMBRANE, 1 + r.nextInt(2)));
        }
        if (r.nextInt(100) < 18) e.getDrops().add(MobSack.criar());
        if (r.nextInt(100) < 10) e.getDrops().add(livroReceita());
        if (r.nextInt(100) < 20) e.getDrops().add(dropArmaEncantada(r));
        if (r.nextInt(100) <  4) e.getDrops().add(dropNetheriteEncantado(r));
        if (r.nextInt(100) <  4) e.getDrops().add(dropOvoPassivo(r));
        if (r.nextInt(100) <  5) e.getDrops().add(PurpleItems.randomDrop(r));

        // Loot BÔNUS para mobs especiais
        if (especial) {
            e.getDrops().add(VeuItems.shard());
            e.getDrops().add(VeuItems.shard());
            e.getDrops().add(dropRecurso(r));
            e.getDrops().add(dropComida(r));
            if (r.nextInt(100) < 40) e.getDrops().add(MobSack.criar());
            if (r.nextInt(100) < 30) e.getDrops().add(dropArmaEncantada(r));
            if (r.nextInt(100) < 15) e.getDrops().add(dropNetheriteEncantado(r));
            if (r.nextInt(100) < 10) e.getDrops().add(PurpleItems.randomDrop(r));
            if (r.nextInt(100) < 50) e.getDrops().add(dropColonizacao(r));
            if (r.nextInt(100) < 35) e.getDrops().add(dropColonizacao(r));
            entity.getWorld().spawnParticle(Particle.SOUL, entity.getLocation().add(0,1,0), 20, 0.5,1,0.5,0.08);
            entity.getWorld().playSound(entity.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 0.5f);
        }
    }

    // ── Utilitários ───────────────────────────────────────────────────────────

    private static void marcarEspecial(final LivingEntity mob) {
        mobsEspeciais.add(mob.getUniqueId());
    }

    static void escalionar(final LivingEntity mob, final double escala) {
        AttributeInstance scale = mob.getAttribute(Attribute.GENERIC_SCALE);
        if (scale != null) scale.setBaseValue(escala);
    }

    static void reforcarHp(final LivingEntity mob, final double mult) {
        AttributeInstance hp = mob.getAttribute(Attribute.GENERIC_MAX_HEALTH);
        if (hp != null) {
            double novo = hp.getBaseValue() * mult;
            hp.setBaseValue(novo);
            mob.setHealth(novo);
        }
    }

    private void aplicarEndermanPacifico(final Enderman enderman) {
        endermanPacificos.add(enderman.getUniqueId());
        enderman.setAware(false);
        enderman.setAI(true);
        reforcarHp(enderman, 1.2);
        enderman.setCustomName("§5Errante do Vazio");
        enderman.setCustomNameVisible(true);
        enderman.setRemoveWhenFarAway(false);
    }

    public static void aplicarCustomizacao(final LivingEntity mob) {
        Random r = new Random();
        escalionar(mob, 1.35 + r.nextDouble() * 0.15);
        reforcarHp(mob, 1.4);

        AttributeInstance dmg = mob.getAttribute(Attribute.GENERIC_ATTACK_DAMAGE);
        if (dmg != null) dmg.setBaseValue(dmg.getBaseValue() * 1.3);
        AttributeInstance spd = mob.getAttribute(Attribute.GENERIC_MOVEMENT_SPEED);
        if (spd != null) spd.setBaseValue(0.26);

        if (mob instanceof Monster && !(mob instanceof Breeze) && !(mob instanceof Creeper))
            equiparArmadura(mob, r);
    }

    private static void equiparArmadura(final LivingEntity mob, final Random r) {
        EntityEquipment eq = mob.getEquipment();
        if (eq == null) return;
        int roll = r.nextInt(100);
        int tier = (roll < 50) ? r.nextInt(4) : (roll < 82) ? 4 + r.nextInt(3) : (roll < 96) ? 7 + r.nextInt(2) : 9;
        eq.setHelmet(gerarPeca(tier, 0));
        eq.setChestplate(gerarPeca(tier, 1));
        eq.setLeggings(gerarPeca(tier, 2));
        eq.setBoots(gerarPeca(tier, 3));
        if (r.nextInt(5) < 2) eq.setItemInMainHand(gerarArma(tier, r));
        float dropBase = (tier >= 9) ? 0.35f : (tier >= 7) ? 0.14f : 0.05f;
        eq.setHelmetDropChance(dropBase);
        eq.setChestplateDropChance(dropBase * 0.7f);
        eq.setLeggingsDropChance(dropBase * 0.5f);
        eq.setBootsDropChance(dropBase * 0.5f);
        eq.setItemInMainHandDropChance(0.09f);
    }

    private static ItemStack gerarPeca(final int tier, final int slot) {
        Material mat = switch (slot) {
            case 0 -> (tier>=9)?Material.NETHERITE_HELMET:(tier>=8)?Material.DIAMOND_HELMET:(tier>=6)?Material.GOLDEN_HELMET:(tier>=4)?Material.IRON_HELMET:Material.LEATHER_HELMET;
            case 1 -> (tier>=9)?Material.NETHERITE_CHESTPLATE:(tier>=8)?Material.DIAMOND_CHESTPLATE:(tier>=6)?Material.GOLDEN_CHESTPLATE:(tier>=4)?Material.IRON_CHESTPLATE:Material.LEATHER_CHESTPLATE;
            case 2 -> (tier>=9)?Material.NETHERITE_LEGGINGS:(tier>=8)?Material.DIAMOND_LEGGINGS:(tier>=6)?Material.GOLDEN_LEGGINGS:(tier>=4)?Material.IRON_LEGGINGS:Material.LEATHER_LEGGINGS;
            default->(tier>=9)?Material.NETHERITE_BOOTS:(tier>=8)?Material.DIAMOND_BOOTS:(tier>=6)?Material.GOLDEN_BOOTS:(tier>=4)?Material.IRON_BOOTS:Material.LEATHER_BOOTS;
        };
        ItemStack item = new ItemStack(mat);
        if (tier >= 7) {
            item.addUnsafeEnchantment(Enchantment.PROTECTION, 1 + (tier - 6));
            item.addUnsafeEnchantment(Enchantment.UNBREAKING, 1 + (tier - 6));
        }
        return item;
    }

    private static ItemStack gerarArma(final int tier, final Random r) {
        if (r.nextInt(10) < 3) {
            ItemStack bow = new ItemStack(Material.BOW);
            if (tier >= 7) {
                bow.addUnsafeEnchantment(Enchantment.POWER, 1 + r.nextInt(tier - 5));
                bow.addUnsafeEnchantment(Enchantment.UNBREAKING, 1 + r.nextInt(2));
            }
            return bow;
        }
        Material mat = (tier>=9)?Material.NETHERITE_SWORD:(tier>=7)?Material.DIAMOND_SWORD:(tier>=4)?Material.IRON_SWORD:Material.STONE_SWORD;
        ItemStack sword = new ItemStack(mat);
        if (tier >= 7) {
            sword.addUnsafeEnchantment(Enchantment.SHARPNESS, 1 + r.nextInt(tier - 5));
            sword.addUnsafeEnchantment(Enchantment.UNBREAKING, 1 + r.nextInt(2));
        }
        return sword;
    }

    // ── Drop Helpers públicos (usados por MobSack) ────────────────────────────

    public static ItemStack dropComida(final Random r) {
        return switch (r.nextInt(9)) {
            case 0 -> new ItemStack(Material.BREAD, 2 + r.nextInt(5));
            case 1 -> new ItemStack(Material.COOKED_BEEF, 1 + r.nextInt(4));
            case 2 -> new ItemStack(Material.COOKED_CHICKEN, 2 + r.nextInt(4));
            case 3 -> new ItemStack(Material.APPLE, 2 + r.nextInt(5));
            case 4 -> new ItemStack(Material.CARROT, 3 + r.nextInt(6));
            case 5 -> new ItemStack(Material.BAKED_POTATO, 2 + r.nextInt(5));
            case 6 -> new ItemStack(Material.COOKED_PORKCHOP, 1 + r.nextInt(4));
            case 7 -> new ItemStack(Material.GOLDEN_APPLE);
            default -> new ItemStack(Material.COOKED_MUTTON, 2 + r.nextInt(4));
        };
    }

    public static ItemStack dropRecurso(final Random r) {
        return switch (r.nextInt(10)) {
            case 0 -> new ItemStack(Material.IRON_INGOT, 3 + r.nextInt(5));
            case 1 -> new ItemStack(Material.GOLD_INGOT, 1 + r.nextInt(4));
            case 2 -> new ItemStack(Material.ARROW, 8 + r.nextInt(16));
            case 3 -> new ItemStack(Material.GUNPOWDER, 2 + r.nextInt(5));
            case 4 -> new ItemStack(Material.BONE, 3 + r.nextInt(6));
            case 5 -> new ItemStack(Material.STRING, 3 + r.nextInt(7));
            case 6 -> new ItemStack(Material.FLINT, 3 + r.nextInt(6));
            case 7 -> new ItemStack(Material.LEATHER, 2 + r.nextInt(4));
            case 8 -> new ItemStack(Material.COAL, 4 + r.nextInt(8));
            default -> new ItemStack(Material.DIAMOND, 1 + r.nextInt(2));
        };
    }

    public static ItemStack dropColonizacao(final Random r) {
        return switch (r.nextInt(22)) {
            case 0  -> new ItemStack(Material.DIRT, 10 + r.nextInt(32));
            case 1  -> new ItemStack(Material.COARSE_DIRT, 8 + r.nextInt(20));
            case 2  -> new ItemStack(Material.GRAVEL, 6 + r.nextInt(16));
            case 3  -> new ItemStack(Material.SAND, 6 + r.nextInt(16));
            case 4  -> new ItemStack(Material.STONE, 10 + r.nextInt(32));
            case 5  -> new ItemStack(Material.COBBLESTONE, 12 + r.nextInt(40));
            case 6  -> new ItemStack(Material.OAK_LOG, 6 + r.nextInt(16));
            case 7  -> new ItemStack(Material.DARK_OAK_LOG, 4 + r.nextInt(10));
            case 8  -> new ItemStack(Material.SPRUCE_LOG, 4 + r.nextInt(12));
            case 9  -> new ItemStack(Material.BIRCH_LOG, 4 + r.nextInt(10));
            case 10 -> new ItemStack(Material.JUNGLE_LOG, 4 + r.nextInt(10));
            case 11 -> new ItemStack(Material.ACACIA_LOG, 4 + r.nextInt(10));
            case 12 -> new ItemStack(Material.WATER_BUCKET);
            case 13 -> new ItemStack(Material.LAVA_BUCKET);
            case 14 -> new ItemStack(Material.OAK_SAPLING, 3 + r.nextInt(6));
            case 15 -> new ItemStack(Material.SPRUCE_SAPLING, 3 + r.nextInt(6));
            case 16 -> new ItemStack(Material.DARK_OAK_SAPLING, 2 + r.nextInt(5));
            case 17 -> new ItemStack(Material.WHEAT_SEEDS, 5 + r.nextInt(10));
            case 18 -> new ItemStack(Material.CARROT, 4 + r.nextInt(8));
            case 19 -> new ItemStack(Material.POTATO, 4 + r.nextInt(8));
            case 20 -> new ItemStack(Material.BONE_MEAL, 6 + r.nextInt(12));
            default -> new ItemStack(Material.GRASS_BLOCK, 4 + r.nextInt(10));
        };
    }

    public static ItemStack dropTransporte(final Random r) {
        return switch (r.nextInt(7)) {
            case 0, 1 -> new ItemStack(Material.ENDER_PEARL, 1 + r.nextInt(3));
            case 2 -> {
                ItemStack p = new ItemStack(Material.POTION);
                PotionMeta m = (PotionMeta) p.getItemMeta();
                m.addCustomEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 12000, 0), true);
                m.displayName(Component.text("Poção de Queda Lenta (10min)",
                        (TextColor) NamedTextColor.WHITE).decoration(TextDecoration.ITALIC, false));
                p.setItemMeta(m); yield p;
            }
            case 3 -> {
                ItemStack p = new ItemStack(Material.POTION);
                PotionMeta m = (PotionMeta) p.getItemMeta();
                m.addCustomEffect(new PotionEffect(PotionEffectType.LEVITATION, 200, 0), true);
                m.displayName(Component.text("Poção de Levitação",
                        (TextColor) NamedTextColor.AQUA).decoration(TextDecoration.ITALIC, false));
                p.setItemMeta(m); yield p;
            }
            case 4 -> new ItemStack(Material.FIREWORK_ROCKET, 3 + r.nextInt(6));
            case 5 -> {
                if (r.nextInt(12) == 0) {
                    ItemStack elytra = new ItemStack(Material.ELYTRA);
                    Damageable dm = (Damageable) elytra.getItemMeta();
                    int maxDur = Material.ELYTRA.getMaxDurability();
                    dm.setDamage(maxDur / 2 + r.nextInt((int)(maxDur * 0.45)));
                    elytra.setItemMeta(dm); yield elytra;
                }
                yield new ItemStack(Material.ENDER_PEARL, 1 + r.nextInt(2));
            }
            default -> new ItemStack(Material.FIREWORK_ROCKET, 3 + r.nextInt(4));
        };
    }

    private static ItemStack dropArmaEncantada(final Random r) {
        int tipo = r.nextInt(3);
        ItemStack item;
        switch (tipo) {
            case 0 -> {
                Material mat = (r.nextInt(8)==0)?Material.NETHERITE_SWORD:r.nextBoolean()?Material.DIAMOND_SWORD:Material.IRON_SWORD;
                item = new ItemStack(mat);
                item.addUnsafeEnchantment(Enchantment.SHARPNESS, 3 + r.nextInt(4));
                item.addUnsafeEnchantment(Enchantment.UNBREAKING, 2 + r.nextInt(3));
                if (r.nextInt(3)==0) item.addUnsafeEnchantment(Enchantment.LOOTING, 1 + r.nextInt(3));
                if (r.nextInt(4)==0) item.addUnsafeEnchantment(Enchantment.FIRE_ASPECT, 1 + r.nextInt(2));
            }
            case 1 -> {
                item = new ItemStack(Material.BOW);
                item.addUnsafeEnchantment(Enchantment.POWER, 3 + r.nextInt(4));
                item.addUnsafeEnchantment(Enchantment.PUNCH, 1 + r.nextInt(3));
                item.addUnsafeEnchantment(Enchantment.UNBREAKING, 2 + r.nextInt(3));
                if (r.nextInt(4)==0) item.addUnsafeEnchantment(Enchantment.INFINITY, 1);
                if (r.nextInt(4)==0) item.addUnsafeEnchantment(Enchantment.FLAME, 1);
            }
            default -> {
                item = new ItemStack(Material.CROSSBOW);
                item.addUnsafeEnchantment(Enchantment.QUICK_CHARGE, 1 + r.nextInt(3));
                item.addUnsafeEnchantment(Enchantment.PIERCING, 1 + r.nextInt(4));
                item.addUnsafeEnchantment(Enchantment.UNBREAKING, 2 + r.nextInt(3));
                if (r.nextInt(5)==0) item.addUnsafeEnchantment(Enchantment.MULTISHOT, 1);
            }
        }
        if (r.nextBoolean()) item.addUnsafeEnchantment(Enchantment.MENDING, 1);
        return item;
    }

    private static ItemStack dropNetheriteEncantado(final Random r) {
        Material[] opts = {Material.NETHERITE_HELMET,Material.NETHERITE_CHESTPLATE,
                Material.NETHERITE_LEGGINGS,Material.NETHERITE_BOOTS,
                Material.NETHERITE_SWORD,Material.NETHERITE_PICKAXE};
        int idx = r.nextInt(opts.length);
        ItemStack item = new ItemStack(opts[idx]);
        if (idx <= 3) { item.addUnsafeEnchantment(Enchantment.PROTECTION,3+r.nextInt(3)); item.addUnsafeEnchantment(Enchantment.UNBREAKING,3+r.nextInt(3)); }
        else if (idx==4) { item.addUnsafeEnchantment(Enchantment.SHARPNESS,4+r.nextInt(3)); item.addUnsafeEnchantment(Enchantment.UNBREAKING,3+r.nextInt(3)); }
        else { item.addUnsafeEnchantment(Enchantment.EFFICIENCY,4+r.nextInt(3)); item.addUnsafeEnchantment(Enchantment.FORTUNE,1+r.nextInt(3)); item.addUnsafeEnchantment(Enchantment.UNBREAKING,3+r.nextInt(3)); }
        if (r.nextBoolean()) item.addUnsafeEnchantment(Enchantment.MENDING, 1);
        return item;
    }

    private static ItemStack dropOvoPassivo(final Random r) {
        if (r.nextInt(10)==0) return new ItemStack(Material.VILLAGER_SPAWN_EGG);
        return switch (r.nextInt(5)) {
            case 0 -> new ItemStack(Material.COW_SPAWN_EGG);
            case 1 -> new ItemStack(Material.SHEEP_SPAWN_EGG);
            case 2 -> new ItemStack(Material.PIG_SPAWN_EGG);
            case 3 -> new ItemStack(Material.CHICKEN_SPAWN_EGG);
            default-> new ItemStack(Material.RABBIT_SPAWN_EGG);
        };
    }

    public static ItemStack livroReceita() {
        ItemStack book = new ItemStack(Material.WRITTEN_BOOK);
        org.bukkit.inventory.meta.BookMeta meta = (org.bukkit.inventory.meta.BookMeta) book.getItemMeta();
        meta.setTitle("§5Fragmento de Memória");
        meta.setAuthor("§8Desconhecido");
        meta.addPage("§8Os habitantes\nda Ruína carregam\nfragmentos.\n\n§5Shards da Essência§8.\n\nJunte-os.\nVocê vai precisar.");
        meta.addPage("§8Para sair daqui,\nvocê precisa de\nduas coisas:\n\n§5* §fBússola do Véu\n§8  (crafting table\ndo altar)\n\n§5* §fCoração da Ruína\n§8  (drop do boss)");
        meta.addPage("§8Há outro caminho.\n\n§5Quem estabiliza\no Véu com sangue\n§8é liberto por ele.\n\n§5Duas almas ceifadas\n§8na Ruína abrem\numa passagem.");
        meta.addPage("§8Cuidado com os\n§5Errantes do Vazio§8.\n\nSão Endermen que\nnão te atacam...\n\n§8mas carregam\nfragmentos de\nessência pura.");
        book.setItemMeta(meta);
        return book;
    }
}