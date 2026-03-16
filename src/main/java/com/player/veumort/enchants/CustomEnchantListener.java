package com.player.veumort.enchants;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Random;

public class CustomEnchantListener implements Listener {

    private final Random random = new Random();

    // ── Encantamentos de melee ────────────────────────────────────────────────

    @EventHandler
    public void onMeleeHit(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player attacker)) return;
        if (!(e.getEntity() instanceof LivingEntity target)) return;

        ItemStack hand = attacker.getInventory().getItemInMainHand();
        if (hand == null) return;

        aplicarParalisar(hand, attacker, target);
        aplicarDrenar(hand, attacker, target, e.getFinalDamage());
        aplicarFragmentar(hand, target, e);
    }

    // ── PARALISAR: imobiliza o alvo por alguns segundos ───────────────────────

    private void aplicarParalisar(ItemStack hand, Player attacker, LivingEntity target) {
        int level = CustomEnchantManager.getLevel(hand, CustomEnchant.PARALISAR);
        if (level <= 0) return;

        // Chance: 25% nível 1, 35% nível 2, 45% nível 3
        int chance = 20 + level * 10;
        if (random.nextInt(100) >= chance) return;

        // Duração: 1.5s / 2.5s / 3.5s
        int ticks = 30 + level * 20;

        target.addPotionEffect(new PotionEffect(
                PotionEffectType.SLOWNESS, ticks, 5, false, true, true));
        target.addPotionEffect(new PotionEffect(
                PotionEffectType.MINING_FATIGUE, ticks, 2, false, false, false));

        // Feedback visual
        target.getWorld().spawnParticle(
                Particle.WITCH,
                target.getLocation().add(0, 1, 0),
                10, 0.3, 0.5, 0.3, 0.04);
        target.getWorld().playSound(
                target.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 0.5f);

        if (target instanceof Player tp) {
            tp.sendActionBar(Component.text(
                    "✦ Paralisado!", NamedTextColor.DARK_PURPLE));
        }
    }

    // ── DRENAR: rouba vida proporcionalmente ao dano causado ──────────────────

    private void aplicarDrenar(ItemStack hand, Player attacker,
                               LivingEntity target, double damage) {
        int level = CustomEnchantManager.getLevel(hand, CustomEnchant.DRENAR);
        if (level <= 0) return;

        // Chance: 30% / 45% / 60%
        int chance = 25 + level * 15;
        if (random.nextInt(100) >= chance) return;

        // Cura: 20% / 30% / 40% do dano causado
        double cura = damage * (0.15 + level * 0.10);
        double maxHp = attacker.getAttribute(Attribute.GENERIC_MAX_HEALTH).getValue();
        attacker.setHealth(Math.min(attacker.getHealth() + cura, maxHp));

        // Feedback
        attacker.getWorld().spawnParticle(
                Particle.HEART,
                attacker.getLocation().add(0, 2.2, 0),
                (int)(cura) + 1, 0.3, 0.2, 0.3, 0.02);
        attacker.getWorld().playSound(
                attacker.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 1.4f);
    }

    // ── FRAGMENTAR: dano extra baseado na armadura do alvo ───────────────────

    private void aplicarFragmentar(ItemStack hand, LivingEntity target,
                                   EntityDamageByEntityEvent e) {
        int level = CustomEnchantManager.getLevel(hand, CustomEnchant.FRAGMENTAR);
        if (level <= 0) return;

        // Chance: 30% / 50% / 70%
        int chance = 25 + level * 20;
        if (random.nextInt(100) >= chance) return;

        // Dano extra: 1.5 / 2.5 / 3.5 HP
        double bonus = 0.5 + level;
        e.setDamage(e.getDamage() + bonus);

        // Partículas de fragmentação
        target.getWorld().spawnParticle(
                Particle.CRIT,
                target.getLocation().add(0, 1, 0),
                8, 0.4, 0.4, 0.4, 0.1);
    }

    // ── ESPECTRAL: flechas ignoram parte da proteção do alvo ─────────────────

    @EventHandler
    public void onBowShoot(EntityShootBowEvent e) {
        if (!(e.getEntity() instanceof Player shooter)) return;
        ItemStack bow = e.getBow();
        if (bow == null) return;

        int level = CustomEnchantManager.getLevel(bow, CustomEnchant.ESPECTRAL);
        if (level <= 0) return;

        // Aplica Spectral Arrow effect: o projétil fica vísivel
        // e causa Glowing no alvo via listener separado de dano
        if (e.getProjectile() instanceof org.bukkit.entity.Arrow arrow) {
            // Tag o projétil com nível espectral para processar no hit
            arrow.getPersistentDataContainer().set(
                    CustomEnchantManager.keyFor(CustomEnchant.ESPECTRAL),
                    org.bukkit.persistence.PersistentDataType.INTEGER,
                    level);
        }
    }

    @EventHandler
    public void onArrowHit(org.bukkit.event.entity.EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof org.bukkit.entity.Arrow arrow)) return;
        if (!(e.getEntity() instanceof LivingEntity target)) return;

        Integer level = arrow.getPersistentDataContainer().get(
                CustomEnchantManager.keyFor(CustomEnchant.ESPECTRAL),
                org.bukkit.persistence.PersistentDataType.INTEGER);
        if (level == null || level <= 0) return;

        // Dano extra: ignora armadura virtualmente somando bônus direto
        double bonus = 1.5 * level;
        e.setDamage(e.getDamage() + bonus);

        // Aplica Glowing (revela posição) no alvo
        int duracaoGlow = 20 * (3 + level * 2); // 5s / 7s por nível
        target.addPotionEffect(new PotionEffect(
                PotionEffectType.GLOWING, duracaoGlow, 0, false, false, false));

        target.getWorld().spawnParticle(
                Particle.PORTAL,
                target.getLocation().add(0, 1, 0),
                12, 0.3, 0.5, 0.3, 0.1);
        target.getWorld().playSound(
                target.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.6f, 1.5f);
    }
}