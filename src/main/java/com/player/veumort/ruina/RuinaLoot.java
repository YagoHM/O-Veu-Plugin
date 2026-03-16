package com.player.veumort.ruina;

import com.player.veumort.VeuItems;
import com.player.veumort.enchants.CustomEnchant;
import com.player.veumort.enchants.CustomEnchantManager;
import com.player.veumort.ruina.soul.PurpleItems;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class RuinaLoot {

    public enum TipoEstrutura { CASA, TORRE, ALTAR }

    public static ItemStack[] gerar(TipoEstrutura tipo, Random r) {
        List<ItemStack> loot = new ArrayList<>();

        switch (tipo) {

            case CASA -> {
                loot.add(comida(r));
                if (r.nextInt(3) == 0) loot.add(comida(r));
                if (r.nextInt(3) == 0) loot.add(utilidade(r));
                if (r.nextInt(4) == 0) loot.add(recurso(r, false));
                if (r.nextInt(3) == 0) loot.add(VeuItems.fragmento());
                if (r.nextInt(4) == 0) loot.add(VeuItems.pocao());
                if (r.nextInt(5) == 0) loot.add(VeuItems.livro());
                if (r.nextInt(6) == 0) loot.add(VeuItems.cristal());
                if (r.nextInt(5) == 0) loot.add(shard(r, 1, 2));

                int ra = r.nextInt(20);
                if (ra < 14) loot.add(armaduraFragmentada(r, Tier.IRON, false));
                else if (ra < 17) loot.add(armaduraFragmentada(r, Tier.DIAMOND, false));

                if (r.nextInt(3) == 0) loot.add(armaFragmentada(r, 0));
                if (r.nextInt(5) == 0) loot.add(pocaoMobilidade(r, false));
                if (r.nextInt(6) == 0) loot.add(pocaoUtil(r, false));
                if (r.nextInt(14) == 0) loot.add(pocaoBadOmen());
                if (r.nextInt(10) == 0) loot.add(new ItemStack(Material.MILK_BUCKET));
                if (r.nextInt(8) == 0) loot.add(armaComEnchant(r, 1, false));
                if (r.nextInt(33) == 0) loot.add(trialKey(false));
                if (r.nextInt(66) == 0) loot.add(new ItemStack(Material.NETHERITE_SCRAP));
            }

            case TORRE -> {
                if (r.nextInt(5) < 3) loot.add(comida(r));
                loot.add(recurso(r, false));
                if (r.nextInt(3) == 0) loot.add(recurso(r, true));
                if (r.nextInt(3) == 0) loot.add(utilidade(r));

                int ra = r.nextInt(10);
                if (ra < 3) loot.add(armaduraFragmentada(r, Tier.IRON, false));
                else if (ra < 8) loot.add(armaduraFragmentada(r, Tier.DIAMOND, false));
                else loot.add(armaduraFragmentada(r, Tier.DIAMOND, true));

                if (r.nextInt(3) < 2) loot.add(armaFragmentada(r, 1));
                if (r.nextInt(3) == 0) loot.add(VeuItems.cristal());
                if (r.nextInt(3) == 0) loot.add(VeuItems.fragmento());
                if (r.nextInt(4) == 0) loot.add(shard(r, 1, 4));
                if (r.nextInt(4) == 0) loot.add(armaComEnchant(r, 1 + r.nextInt(2), false));
                if (r.nextInt(4) == 0) loot.add(pocaoMobilidade(r, false));
                if (r.nextInt(3) == 0) loot.add(pocaoUtil(r, false));
                if (r.nextInt(7) == 0) loot.add(pocaoBadOmen());
                if (r.nextInt(7) == 0) loot.add(new ItemStack(Material.MILK_BUCKET));
                if (r.nextInt(12) == 0) loot.add(trialKey(false));
                if (r.nextInt(50) == 0) loot.add(trialKey(true));
                if (r.nextInt(20) == 0) loot.add(new ItemStack(Material.NETHERITE_SCRAP));
                if (r.nextInt(33) == 0) loot.add(netheriteFragmentado(r, false));
                if (r.nextInt(333) == 0) loot.add(godItem(r));
                if (r.nextInt(25) == 0) loot.add(PurpleItems.randomDrop(r));
            }

            case ALTAR -> {
                loot.add(VeuItems.shard());
                loot.add(VeuItems.fragmento());
                loot.add(shard(r, 2, 6));
                loot.add(armaduraAltar(r));
                if (r.nextInt(3) == 0) loot.add(armaduraAltar(r));
                if (r.nextInt(5) < 4) loot.add(armaFragmentada(r, 2));
                if (r.nextInt(9) < 4) loot.add(armaComEnchant(r, 1 + r.nextInt(3), true));
                if (r.nextInt(2) == 0) loot.add(new ItemStack(Material.DIAMOND, 1 + r.nextInt(3)));
                if (r.nextInt(3) == 0) loot.add(recurso(r, true));
                loot.add(pocaoUtil(r, true));
                if (r.nextInt(3) == 0) loot.add(pocaoUtil(r, false));
                if (r.nextInt(5) < 2) loot.add(pocaoMobilidade(r, true));
                if (r.nextInt(5) == 0) loot.add(pocaoBadOmen());
                if (r.nextInt(5) == 0) loot.add(new ItemStack(Material.MILK_BUCKET));
                if (r.nextInt(2) == 0) loot.add(VeuItems.cristal());
                if (r.nextInt(2) == 0) loot.add(VeuItems.livro());
                if (r.nextInt(3) == 0) loot.add(comida(r));
                if (r.nextInt(7) == 0) loot.add(trialKey(false));
                if (r.nextInt(17) == 0) loot.add(trialKey(true));
                if (r.nextInt(10) == 0) loot.add(new ItemStack(Material.NETHERITE_SCRAP, 1 + r.nextInt(2)));
                if (r.nextInt(12) == 0) loot.add(netheriteFragmentado(r, false));
                if (r.nextInt(25) == 0) loot.add(netheriteFragmentado(r, true));
                if (r.nextInt(125) == 0) loot.add(godItem(r));
                if (r.nextInt(10) == 0) loot.add(PurpleItems.randomDrop(r));
            }
        }

        loot.removeIf(i -> i == null || i.getType() == Material.AIR);
        return loot.toArray(new ItemStack[0]);
    }

    private enum Tier { IRON, DIAMOND, NETHERITE }

    // ─────────────────────────────────────────────────────────────────────────
    // ARMADURAS
    // ─────────────────────────────────────────────────────────────────────────

    private static ItemStack armaduraFragmentada(Random r, Tier tier, boolean encantada) {
        int slot = r.nextInt(4);
        Material mat;
        if (tier == Tier.NETHERITE) {
            mat = switch (slot) { case 0->Material.NETHERITE_HELMET; case 1->Material.NETHERITE_CHESTPLATE; case 2->Material.NETHERITE_LEGGINGS; default->Material.NETHERITE_BOOTS; };
        } else if (tier == Tier.DIAMOND) {
            mat = switch (slot) { case 0->Material.DIAMOND_HELMET; case 1->Material.DIAMOND_CHESTPLATE; case 2->Material.DIAMOND_LEGGINGS; default->Material.DIAMOND_BOOTS; };
        } else {
            int sub = r.nextInt(3);
            mat = sub == 0
                    ? switch (slot) { case 0->Material.IRON_HELMET; case 1->Material.IRON_CHESTPLATE; case 2->Material.IRON_LEGGINGS; default->Material.IRON_BOOTS; }
                    : sub == 1
                    ? switch (slot) { case 0->Material.CHAINMAIL_HELMET; case 1->Material.CHAINMAIL_CHESTPLATE; case 2->Material.CHAINMAIL_LEGGINGS; default->Material.CHAINMAIL_BOOTS; }
                    : switch (slot) { case 0->Material.GOLDEN_HELMET; case 1->Material.GOLDEN_CHESTPLATE; case 2->Material.GOLDEN_LEGGINGS; default->Material.GOLDEN_BOOTS; };
        }
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        int maxDur = mat.getMaxDurability();
        if (maxDur > 0) {
            double minDmg = tier==Tier.NETHERITE ? 0.40 : tier==Tier.DIAMOND ? 0.15 : 0.10;
            double maxDmg = tier==Tier.NETHERITE ? 0.90 : tier==Tier.DIAMOND ? 0.70 : 0.80;
            ((Damageable) meta).setDamage((int)(maxDur*(minDmg + r.nextDouble()*(maxDmg-minDmg))));
        }
        if (encantada) {
            int maxProt = tier==Tier.NETHERITE ? 2 : tier==Tier.DIAMOND ? 3 : 2;
            meta.addEnchant(Enchantment.PROTECTION, 1+r.nextInt(maxProt), true);
            if (r.nextInt(3)==0) meta.addEnchant(Enchantment.UNBREAKING, 1+r.nextInt(2), true);
            if (slot==3 && r.nextInt(3)==0) meta.addEnchant(Enchantment.FEATHER_FALLING, 1+r.nextInt(3), true);
            if (slot==0 && r.nextInt(4)==0) meta.addEnchant(Enchantment.RESPIRATION, 1+r.nextInt(2), true);
            if (r.nextInt(4)==0) meta.addEnchant(Enchantment.THORNS, 1+r.nextInt(2), true);
        }
        String[] lores = tier==Tier.NETHERITE
                ? new String[]{"Forjada nas profundezas. Quase destruída.","Netherite remoldurado às pressas.","Resistente. Por enquanto."}
                : new String[]{"Desgastada pelo tempo da Ruína.","Rachada, mas ainda funcional.","Pertenceu a alguém que não voltou.","Marcas de batalhas esquecidas."};
        meta.lore(List.of(Component.text(lores[r.nextInt(lores.length)], NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, true)));
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack armaduraAltar(Random r) {
        int slot = r.nextInt(4);
        int roll = r.nextInt(10);
        if (roll < 4) return armaduraFragmentada(r, Tier.DIAMOND, true);
        if (roll < 8) return switch (slot) { case 0->VeuItems.elmo(); case 1->VeuItems.peitoral(); case 2->VeuItems.calca(); default->VeuItems.bota(); };
        return switch (slot) { case 0->PurpleItems.elmoRoxo(); case 1->PurpleItems.peitoralRoxo(); case 2->PurpleItems.calcaRoxa(); default->PurpleItems.botaRoxa(); };
    }

    private static ItemStack netheriteFragmentado(Random r, boolean encantada) {
        if (r.nextBoolean()) return armaduraFragmentada(r, Tier.NETHERITE, encantada);
        Material mat = r.nextBoolean() ? Material.NETHERITE_SWORD : Material.NETHERITE_AXE;
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        int maxDur = mat.getMaxDurability();
        if (maxDur > 0) ((Damageable) meta).setDamage((int)(maxDur*(0.45 + r.nextDouble()*0.50)));
        if (encantada) {
            meta.addEnchant(Enchantment.SHARPNESS, 1+r.nextInt(2), true);
            if (r.nextInt(3)==0) meta.addEnchant(Enchantment.UNBREAKING, 1, true);
        }
        meta.lore(List.of(
                Component.text("Forjada nas profundezas. Quase destruída.", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, true),
                Component.text("Precisa de reparos antes de servir.", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, true)
        ));
        item.setItemMeta(meta);
        return item;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // ARMAS
    // ─────────────────────────────────────────────────────────────────────────

    private static ItemStack armaFragmentada(Random r, int tier) {
        int tipo = r.nextInt(5);
        Material mat = switch (tipo) {
            case 0 -> tier==0 ? (r.nextBoolean()?Material.STONE_SWORD:Material.IRON_SWORD) : tier==1 ? (r.nextBoolean()?Material.IRON_SWORD:Material.DIAMOND_SWORD) : Material.DIAMOND_SWORD;
            case 1 -> tier==0 ? (r.nextBoolean()?Material.STONE_AXE:Material.IRON_AXE) : tier==1 ? (r.nextBoolean()?Material.IRON_AXE:Material.DIAMOND_AXE) : Material.DIAMOND_AXE;
            case 2 -> Material.BOW;
            case 3 -> Material.CROSSBOW;
            default -> tier==2 ? (r.nextBoolean()?Material.DIAMOND_SWORD:Material.TRIDENT) : Material.IRON_SWORD;
        };
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        int maxDur = mat.getMaxDurability();
        if (maxDur > 0) {
            double minD = tier==0?0.35:tier==1?0.10:0.05;
            double maxD = tier==0?0.80:tier==1?0.55:0.30;
            ((Damageable) meta).setDamage((int)(maxDur*(minD + r.nextDouble()*(maxD-minD))));
        }
        if (tier >= 1) {
            boolean melee = mat.name().contains("SWORD") || mat.name().contains("AXE");
            if (melee) {
                meta.addEnchant(Enchantment.SHARPNESS, 1+r.nextInt(tier==1?3:5), true);
                if (r.nextInt(3)==0) meta.addEnchant(Enchantment.KNOCKBACK, 1+r.nextInt(2), true);
                if (r.nextInt(4)==0) meta.addEnchant(Enchantment.FIRE_ASPECT, 1+r.nextInt(2), true);
                if (tier==2 && r.nextInt(3)==0) meta.addEnchant(Enchantment.LOOTING, 1+r.nextInt(3), true);
                if (tier==2 && r.nextInt(3)==0) meta.addEnchant(Enchantment.SWEEPING_EDGE, 1+r.nextInt(3), true);
            }
            if (mat==Material.BOW) {
                meta.addEnchant(Enchantment.POWER, 1+r.nextInt(tier==1?3:5), true);
                if (r.nextInt(3)==0) meta.addEnchant(Enchantment.PUNCH, 1+r.nextInt(2), true);
                if (tier==2 && r.nextInt(3)==0) meta.addEnchant(Enchantment.FLAME, 1, true);
            }
            if (mat==Material.CROSSBOW) {
                meta.addEnchant(Enchantment.QUICK_CHARGE, 1+r.nextInt(tier+1), true);
                if (r.nextInt(3)==0) meta.addEnchant(Enchantment.PIERCING, 1+r.nextInt(3), true);
                if (r.nextInt(4)==0) meta.addEnchant(Enchantment.MULTISHOT, 1, true);
            }
            if (mat==Material.TRIDENT) {
                meta.addEnchant(Enchantment.RIPTIDE, 3, true);
                if (r.nextInt(2)==0) meta.addEnchant(Enchantment.LOYALTY, 1+r.nextInt(3), true);
                if (r.nextInt(3)==0) meta.addEnchant(Enchantment.CHANNELING, 1, true);
                if (r.nextInt(3)==0) meta.addEnchant(Enchantment.IMPALING, 1+r.nextInt(3), true);
            }
            if (r.nextInt(3)==0) meta.addEnchant(Enchantment.UNBREAKING, 1+r.nextInt(tier+1), true);
        }
        String[] lores = {"Ainda corta. Por quanto tempo?","Lâmina rachada. Golpeia com desespero.","Encontrada entre escombros.","Não há mais quem a use... até agora.","Pesada com memórias de combate.","O fio ainda é afiado. O cabo, não tanto."};
        meta.lore(List.of(Component.text(lores[r.nextInt(lores.length)], NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, true)));
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack armaComEnchant(Random r, int level, boolean podeDiamond) {
        CustomEnchant chosen = CustomEnchant.values()[r.nextInt(CustomEnchant.values().length)];
        ItemStack base;
        if (chosen == CustomEnchant.ESPECTRAL) {
            base = r.nextBoolean() ? new ItemStack(Material.BOW) : new ItemStack(Material.CROSSBOW);
            ItemMeta m = base.getItemMeta();
            int maxDur = base.getType().getMaxDurability();
            if (maxDur > 0) ((Damageable)m).setDamage((int)(maxDur*(0.1+r.nextDouble()*0.4)));
            base.setItemMeta(m);
        } else {
            base = podeDiamond
                    ? (r.nextInt(3)==0 ? armaFragmentada(r,2) : r.nextBoolean() ? VeuItems.espada() : VeuItems.machado())
                    : armaFragmentada(r, Math.max(0, level-1));
        }
        CustomEnchantManager.addEnchant(base, chosen, Math.min(level, chosen.getMaxLevel()));
        return base;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // GOD ITEM — rarissimo, enchants maximos, nome especial
    // ─────────────────────────────────────────────────────────────────────────

    private static ItemStack godItem(Random r) {
        int tipo = r.nextInt(4);
        ItemStack item = new ItemStack(
                tipo==0?Material.NETHERITE_SWORD : tipo==1?Material.NETHERITE_CHESTPLATE : tipo==2?Material.BOW : Material.NETHERITE_HELMET
        );
        ItemMeta m = item.getItemMeta();
        switch (tipo) {
            case 0 -> {
                m.addEnchant(Enchantment.SHARPNESS,5,true); m.addEnchant(Enchantment.UNBREAKING,3,true);
                m.addEnchant(Enchantment.MENDING,1,true); m.addEnchant(Enchantment.FIRE_ASPECT,2,true);
                m.addEnchant(Enchantment.LOOTING,3,true); m.addEnchant(Enchantment.SWEEPING_EDGE,3,true);
                m.addEnchant(Enchantment.KNOCKBACK,2,true);
                m.displayName(Component.text("✦ Lâmina do Fim do Véu", NamedTextColor.DARK_RED).decoration(TextDecoration.ITALIC,false));
            }
            case 1 -> {
                m.addEnchant(Enchantment.PROTECTION,4,true); m.addEnchant(Enchantment.UNBREAKING,3,true);
                m.addEnchant(Enchantment.MENDING,1,true); m.addEnchant(Enchantment.THORNS,3,true);
                m.displayName(Component.text("✦ Armadura do Silêncio", NamedTextColor.DARK_AQUA).decoration(TextDecoration.ITALIC,false));
            }
            case 2 -> {
                m.addEnchant(Enchantment.POWER,5,true); m.addEnchant(Enchantment.UNBREAKING,3,true);
                m.addEnchant(Enchantment.MENDING,1,true); m.addEnchant(Enchantment.FLAME,1,true);
                m.addEnchant(Enchantment.PUNCH,2,true); m.addEnchant(Enchantment.INFINITY,1,true);
                m.displayName(Component.text("✦ Arco do Vazio", NamedTextColor.DARK_PURPLE).decoration(TextDecoration.ITALIC,false));
            }
            default -> {
                m.addEnchant(Enchantment.PROTECTION,4,true); m.addEnchant(Enchantment.UNBREAKING,3,true);
                m.addEnchant(Enchantment.MENDING,1,true); m.addEnchant(Enchantment.RESPIRATION,3,true);
                m.addEnchant(Enchantment.AQUA_AFFINITY,1,true);
                m.displayName(Component.text("✦ Coroa da Ruína", NamedTextColor.GOLD).decoration(TextDecoration.ITALIC,false));
            }
        }
        m.lore(List.of(Component.text("Ninguém deveria ter sobrevivido para encontrá-la.", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC,true)));
        item.setItemMeta(m);
        return item;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // TRIAL KEYS
    // ─────────────────────────────────────────────────────────────────────────

    public static ItemStack trialKey(boolean ominous) {
        return new ItemStack(ominous ? Material.OMINOUS_TRIAL_KEY : Material.TRIAL_KEY);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // POCOES
    // ─────────────────────────────────────────────────────────────────────────

    private static ItemStack pocaoMobilidade(Random r, boolean forte) {
        ItemStack potion = new ItemStack(Material.POTION);
        PotionMeta meta = (PotionMeta) potion.getItemMeta();
        switch (r.nextInt(3)) {
            case 0 -> {
                meta.addCustomEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 24000, 0), true);
                meta.displayName(Component.text("Poção de Queda Lenta (20min)", NamedTextColor.WHITE).decoration(TextDecoration.ITALIC,false));
            }
            case 1 -> {
                meta.addCustomEffect(new PotionEffect(PotionEffectType.LEVITATION, forte?400:200, 0), true);
                meta.displayName(Component.text("Poção de Levitação", NamedTextColor.AQUA).decoration(TextDecoration.ITALIC,false));
                meta.lore(List.of(Component.text("Use com cuidado. A queda vai doer.", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC,true)));
            }
            default -> meta.addCustomEffect(new PotionEffect(PotionEffectType.SPEED, forte?9600:4800, forte?2:1), true);
        }
        potion.setItemMeta(meta);
        return potion;
    }

    private static ItemStack pocaoUtil(Random r, boolean forte) {
        ItemStack potion = new ItemStack(Material.POTION);
        PotionMeta meta = (PotionMeta) potion.getItemMeta();
        PotionEffectType tipo; int dur, amp;
        switch (r.nextInt(forte?5:6)) {
            case 0  -> { tipo=PotionEffectType.INSTANT_HEALTH;  dur=1;    amp=forte?1:0; }
            case 1  -> { tipo=PotionEffectType.STRENGTH;        dur=forte?9600:3600; amp=forte?1:0; }
            case 2  -> { tipo=PotionEffectType.SPEED;           dur=forte?9600:3600; amp=forte?1:0; }
            case 3  -> { tipo=PotionEffectType.REGENERATION;    dur=forte?1800:900;  amp=0; }
            case 4  -> { tipo=PotionEffectType.FIRE_RESISTANCE; dur=forte?9600:3600; amp=0; }
            default -> { tipo=PotionEffectType.NIGHT_VISION;    dur=3600; amp=0; }
        }
        meta.addCustomEffect(new PotionEffect(tipo, dur, amp), true);
        potion.setItemMeta(meta);
        return potion;
    }

    private static ItemStack pocaoBadOmen() {
        ItemStack potion = new ItemStack(Material.POTION);
        PotionMeta meta = (PotionMeta) potion.getItemMeta();
        meta.addCustomEffect(new PotionEffect(PotionEffectType.BAD_OMEN, 6000, 0), true);
        meta.setColor(org.bukkit.Color.fromRGB(10, 10, 30));
        meta.displayName(Component.text("Névoa do Véu", NamedTextColor.DARK_PURPLE).decoration(TextDecoration.ITALIC,false));
        meta.lore(List.of(
                Component.text("Uma névoa densa e escura.", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC,true),
                Component.text("Carrega o peso de um presságio.", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC,true)
        ));
        meta.setCustomModelData(9001);
        potion.setItemMeta(meta);
        return potion;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // HELPERS
    // ─────────────────────────────────────────────────────────────────────────

    private static ItemStack comida(Random r) {
        return switch (r.nextInt(10)) {
            case 0 -> new ItemStack(Material.BREAD, 2+r.nextInt(5));
            case 1 -> new ItemStack(Material.COOKED_BEEF, 1+r.nextInt(4));
            case 2 -> new ItemStack(Material.COOKED_CHICKEN, 2+r.nextInt(4));
            case 3 -> new ItemStack(Material.APPLE, 2+r.nextInt(5));
            case 4 -> new ItemStack(Material.GOLDEN_APPLE);
            case 5 -> new ItemStack(Material.CARROT, 3+r.nextInt(5));
            case 6 -> new ItemStack(Material.BAKED_POTATO, 2+r.nextInt(4));
            case 7 -> new ItemStack(Material.MUSHROOM_STEW);
            case 8 -> new ItemStack(Material.COOKED_PORKCHOP, 1+r.nextInt(3));
            default -> new ItemStack(Material.DRIED_KELP, 4+r.nextInt(8));
        };
    }

    private static ItemStack recurso(Random r, boolean bom) {
        if (bom) return switch (r.nextInt(5)) {
            case 0 -> new ItemStack(Material.IRON_INGOT, 3+r.nextInt(6));
            case 1 -> new ItemStack(Material.GOLD_INGOT, 2+r.nextInt(4));
            case 2 -> new ItemStack(Material.DIAMOND, 1+r.nextInt(2));
            case 3 -> new ItemStack(Material.OBSIDIAN, 2+r.nextInt(4));
            default -> new ItemStack(Material.ENDER_PEARL, 1+r.nextInt(3));
        };
        return switch (r.nextInt(6)) {
            case 0 -> new ItemStack(Material.IRON_INGOT, 1+r.nextInt(4));
            case 1 -> new ItemStack(Material.GOLD_INGOT, 1+r.nextInt(3));
            case 2 -> new ItemStack(Material.ARROW, 4+r.nextInt(16));
            case 3 -> new ItemStack(Material.GUNPOWDER, 1+r.nextInt(4));
            case 4 -> new ItemStack(Material.BONE, 2+r.nextInt(6));
            default -> new ItemStack(Material.STRING, 2+r.nextInt(6));
        };
    }

    private static ItemStack utilidade(Random r) {
        return switch (r.nextInt(8)) {
            case 0 -> new ItemStack(Material.TORCH, 4+r.nextInt(8));
            case 1 -> new ItemStack(Material.CRAFTING_TABLE);
            case 2 -> new ItemStack(Material.FURNACE);
            case 3 -> new ItemStack(Material.FLINT_AND_STEEL);
            case 4 -> new ItemStack(Material.FISHING_ROD);
            case 5 -> new ItemStack(Material.SADDLE);
            case 6 -> {
                ItemStack pick = new ItemStack(Material.IRON_PICKAXE);
                ItemMeta m = pick.getItemMeta();
                ((Damageable)m).setDamage(80+r.nextInt(150));
                pick.setItemMeta(m);
                yield pick;
            }
            default -> new ItemStack(Material.LEATHER, 1+r.nextInt(4));
        };
    }

    private static ItemStack shard(Random r, int min, int max) {
        return new ItemStack(Material.ECHO_SHARD, min+r.nextInt(max-min+1));
    }
}