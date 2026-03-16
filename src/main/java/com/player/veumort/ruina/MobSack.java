package com.player.veumort.ruina;

import com.player.veumort.VeuItems;
import com.player.veumort.ruina.mobs.RuinaMobs;
import com.player.veumort.ruina.soul.PurpleItems;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class MobSack implements Listener {

    public static final int CUSTOM_MODEL = 9010;

    public MobSack(final org.bukkit.plugin.java.JavaPlugin plugin) { }

    public static ItemStack criar() {
        ItemStack item = new ItemStack(Material.BUNDLE);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(
                ((TextComponent) Component.text("✦ Saco ", (TextColor) NamedTextColor.DARK_PURPLE)
                        .decoration(TextDecoration.BOLD, true))
                        .append(Component.text("de Loot", (TextColor) NamedTextColor.LIGHT_PURPLE)
                                .decoration(TextDecoration.BOLD, false))
        );
        meta.lore(List.of(
                Component.empty(),
                Component.text("Restos de quem não sobreviveu.", (TextColor) NamedTextColor.DARK_GRAY)
                        .decoration(TextDecoration.ITALIC, true),
                Component.text("O que há lá dentro?", (TextColor) NamedTextColor.DARK_GRAY)
                        .decoration(TextDecoration.ITALIC, true),
                Component.empty(),
                Component.text("✦ Use para abrir", (TextColor) NamedTextColor.DARK_PURPLE)
                        .decoration(TextDecoration.ITALIC, false),
                Component.text("Obtido de mobs da Ruína", (TextColor) NamedTextColor.DARK_GRAY)
                        .decoration(TextDecoration.ITALIC, true)
        ));
        meta.setCustomModelData(CUSTOM_MODEL);
        item.setItemMeta(meta);
        return item;
    }

    @EventHandler
    public void onUse(final PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (e.getHand() != EquipmentSlot.HAND) return;

        Player player = e.getPlayer();
        ItemStack item = player.getInventory().getItemInMainHand();
        if (!isMobSack(item)) return;

        e.setCancelled(true);

        if (item.getAmount() > 1) item.setAmount(item.getAmount() - 1);
        else player.getInventory().setItemInMainHand(new ItemStack(Material.AIR));

        List<ItemStack> loot = gerarLoot();
        for (ItemStack drop : loot) {
            Map<Integer, ItemStack> sobrou = player.getInventory().addItem(drop);
            for (ItemStack resto : sobrou.values())
                player.getWorld().dropItemNaturally(player.getLocation(), resto);
        }

        player.getWorld().spawnParticle(Particle.WITCH,
                player.getLocation().add(0, 1, 0), 25, 0.6, 0.6, 0.6, 0.08);
        player.getWorld().spawnParticle(Particle.SOUL,
                player.getLocation().add(0, 1, 0), 10, 0.4, 0.4, 0.4, 0.03);
        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.0f, 0.8f);
        player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.8f, 1.2f);
        player.sendMessage("§5[Véu] §7Saco aberto — §d" + loot.size() + " §7itens encontrados.");
    }

    private List<ItemStack> gerarLoot() {
        Random r = new Random();
        List<ItemStack> loot = new ArrayList<>();

        // ── 5 a 9 itens por saco (era 3-6) ────────────────────────────────
        int qtd = 5 + r.nextInt(5);

        // ── Pool revisada: foco em colonização + recompensas variadas ──────
        // cat: 0=comida  1=recurso  2=colonizacao  3=transporte
        //      4=equipamento  5=shard  6=purple  7=arma_encantada
        //      8=netherite  9=ovo_passivo  10=madeira_extra
        record Entry(int peso, int cat) {}
        List<Entry> pool = List.of(
                new Entry(30,  0),   // comida
                new Entry(55,  1),   // recurso
                new Entry(90,  2),   // colonização (peso alto — foco da atualização)
                new Entry(35,  3),   // transporte
                new Entry(35,  4),   // equipamento
                new Entry(40,  5),   // shard
                new Entry( 8,  6),   // purple
                new Entry(40,  7),   // arma encantada
                new Entry(15,  8),   // netherite
                new Entry(20,  9),   // ovo passivo
                new Entry(50, 10)    // madeira extra (bloco/tábua/sapling)
        );
        int totalPeso = pool.stream().mapToInt(Entry::peso).sum();

        for (int i = 0; i < qtd; i++) {
            int roll = r.nextInt(totalPeso);
            int acc  = 0;
            int cat  = 1;
            for (Entry en : pool) {
                acc += en.peso;
                if (roll < acc) { cat = en.cat; break; }
            }

            ItemStack gerado = switch (cat) {
                case 0  -> RuinaMobs.dropComida(r);
                case 1  -> RuinaMobs.dropRecurso(r);
                case 2  -> RuinaMobs.dropColonizacao(r);
                case 3  -> RuinaMobs.dropTransporte(r);
                case 4  -> gerarEquipamento(r);
                case 5  -> VeuItems.shard();
                case 6  -> PurpleItems.randomDrop(r);
                case 7  -> gerarArmaEncantada(r);
                case 8  -> gerarNetheriteEncantado(r);
                case 9  -> gerarOvoPassivo(r);
                case 10 -> gerarMadeiraExtra(r);
                default -> RuinaMobs.dropRecurso(r);
            };

            if (gerado != null && gerado.getType() != Material.AIR) loot.add(gerado);
        }

        // Chance de shard bônus — 30%
        if (r.nextInt(100) < 30) loot.add(VeuItems.shard());

        return loot;
    }

    // ── Helpers de geração ────────────────────────────────────────────────

    private ItemStack gerarEquipamento(final Random r) {
        // Inclui Netherite como possibilidade rara
        int tipo = r.nextInt(7);
        Material mat = switch (tipo) {
            case 0 -> (r.nextInt(6) == 0) ? Material.NETHERITE_HELMET    : r.nextBoolean() ? Material.DIAMOND_HELMET    : Material.IRON_HELMET;
            case 1 -> (r.nextInt(6) == 0) ? Material.NETHERITE_CHESTPLATE: r.nextBoolean() ? Material.DIAMOND_CHESTPLATE: Material.IRON_CHESTPLATE;
            case 2 -> (r.nextInt(6) == 0) ? Material.NETHERITE_LEGGINGS  : r.nextBoolean() ? Material.DIAMOND_LEGGINGS  : Material.IRON_LEGGINGS;
            case 3 -> (r.nextInt(6) == 0) ? Material.NETHERITE_BOOTS     : r.nextBoolean() ? Material.DIAMOND_BOOTS     : Material.IRON_BOOTS;
            case 4 -> (r.nextInt(6) == 0) ? Material.NETHERITE_SWORD     : r.nextBoolean() ? Material.DIAMOND_SWORD     : Material.IRON_SWORD;
            case 5 -> Material.IRON_PICKAXE;
            default-> Material.IRON_AXE;
        };
        ItemStack item = new ItemStack(mat);
        boolean isWeapon = mat.name().contains("SWORD") || mat.name().contains("AXE");
        item.addUnsafeEnchantment(
                isWeapon ? Enchantment.SHARPNESS : Enchantment.PROTECTION,
                2 + r.nextInt(4)
        );
        item.addUnsafeEnchantment(Enchantment.UNBREAKING, 2 + r.nextInt(3));
        if (r.nextBoolean()) item.addUnsafeEnchantment(Enchantment.MENDING, 1);
        return item;
    }

    private ItemStack gerarArmaEncantada(final Random r) {
        int tipo = r.nextInt(3);
        ItemStack item;
        switch (tipo) {
            case 0 -> {
                Material mat = (r.nextInt(8) == 0) ? Material.NETHERITE_SWORD
                        : r.nextBoolean()      ? Material.DIAMOND_SWORD : Material.IRON_SWORD;
                item = new ItemStack(mat);
                item.addUnsafeEnchantment(Enchantment.SHARPNESS,  3 + r.nextInt(4));
                item.addUnsafeEnchantment(Enchantment.UNBREAKING, 2 + r.nextInt(3));
                if (r.nextInt(3) == 0) item.addUnsafeEnchantment(Enchantment.LOOTING,     1 + r.nextInt(3));
                if (r.nextInt(4) == 0) item.addUnsafeEnchantment(Enchantment.FIRE_ASPECT, 1 + r.nextInt(2));
            }
            case 1 -> {
                item = new ItemStack(Material.BOW);
                item.addUnsafeEnchantment(Enchantment.POWER,     3 + r.nextInt(4));
                item.addUnsafeEnchantment(Enchantment.PUNCH,     1 + r.nextInt(3));
                item.addUnsafeEnchantment(Enchantment.UNBREAKING,2 + r.nextInt(3));
                if (r.nextInt(4) == 0) item.addUnsafeEnchantment(Enchantment.INFINITY, 1);
                if (r.nextInt(4) == 0) item.addUnsafeEnchantment(Enchantment.FLAME,    1);
            }
            default -> {
                item = new ItemStack(Material.CROSSBOW);
                item.addUnsafeEnchantment(Enchantment.QUICK_CHARGE, 1 + r.nextInt(3));
                item.addUnsafeEnchantment(Enchantment.PIERCING,     1 + r.nextInt(4));
                item.addUnsafeEnchantment(Enchantment.UNBREAKING,   2 + r.nextInt(3));
                if (r.nextInt(5) == 0) item.addUnsafeEnchantment(Enchantment.MULTISHOT, 1);
            }
        }
        if (r.nextBoolean()) item.addUnsafeEnchantment(Enchantment.MENDING, 1);
        return item;
    }

    private ItemStack gerarNetheriteEncantado(final Random r) {
        Material[] options = {
                Material.NETHERITE_HELMET, Material.NETHERITE_CHESTPLATE,
                Material.NETHERITE_LEGGINGS, Material.NETHERITE_BOOTS,
                Material.NETHERITE_SWORD, Material.NETHERITE_PICKAXE
        };
        int idx = r.nextInt(options.length);
        ItemStack item = new ItemStack(options[idx]);
        if (idx <= 3) { // armadura
            item.addUnsafeEnchantment(Enchantment.PROTECTION, 3 + r.nextInt(3));
            item.addUnsafeEnchantment(Enchantment.UNBREAKING, 3 + r.nextInt(3));
        } else if (idx == 4) { // espada
            item.addUnsafeEnchantment(Enchantment.SHARPNESS,  4 + r.nextInt(3));
            item.addUnsafeEnchantment(Enchantment.UNBREAKING, 3 + r.nextInt(3));
        } else { // picareta
            item.addUnsafeEnchantment(Enchantment.EFFICIENCY, 4 + r.nextInt(3));
            item.addUnsafeEnchantment(Enchantment.FORTUNE,    1 + r.nextInt(3));
            item.addUnsafeEnchantment(Enchantment.UNBREAKING, 3 + r.nextInt(3));
        }
        if (r.nextBoolean()) item.addUnsafeEnchantment(Enchantment.MENDING, 1);
        return item;
    }

    private ItemStack gerarOvoPassivo(final Random r) {
        if (r.nextInt(12) == 0) return new ItemStack(Material.VILLAGER_SPAWN_EGG); // ultrararo
        return switch (r.nextInt(5)) {
            case 0 -> new ItemStack(Material.COW_SPAWN_EGG);
            case 1 -> new ItemStack(Material.SHEEP_SPAWN_EGG);
            case 2 -> new ItemStack(Material.PIG_SPAWN_EGG);
            case 3 -> new ItemStack(Material.CHICKEN_SPAWN_EGG);
            default-> new ItemStack(Material.RABBIT_SPAWN_EGG);
        };
    }

    /** Pacote de madeira/tábua focado em farm e construção */
    private ItemStack gerarMadeiraExtra(final Random r) {
        return switch (r.nextInt(14)) {
            case 0  -> new ItemStack(Material.OAK_LOG,          8 + r.nextInt(24));
            case 1  -> new ItemStack(Material.SPRUCE_LOG,       6 + r.nextInt(20));
            case 2  -> new ItemStack(Material.BIRCH_LOG,        6 + r.nextInt(18));
            case 3  -> new ItemStack(Material.DARK_OAK_LOG,     5 + r.nextInt(16));
            case 4  -> new ItemStack(Material.JUNGLE_LOG,       5 + r.nextInt(16));
            case 5  -> new ItemStack(Material.ACACIA_LOG,       5 + r.nextInt(16));
            case 6  -> new ItemStack(Material.OAK_PLANKS,      16 + r.nextInt(32));
            case 7  -> new ItemStack(Material.OAK_SAPLING,      3 + r.nextInt(6));
            case 8  -> new ItemStack(Material.SPRUCE_SAPLING,   3 + r.nextInt(6));
            case 9  -> new ItemStack(Material.DARK_OAK_SAPLING, 2 + r.nextInt(5));
            case 10 -> new ItemStack(Material.BONE_MEAL,        8 + r.nextInt(16));
            case 11 -> new ItemStack(Material.BAMBOO,           8 + r.nextInt(16));
            case 12 -> new ItemStack(Material.SUGAR_CANE,       4 + r.nextInt(12));
            default -> new ItemStack(Material.COBBLESTONE,     16 + r.nextInt(40));
        };
    }

    public static boolean isMobSack(final ItemStack item) {
        if (item == null || item.getType() != Material.BUNDLE) return false;
        ItemMeta meta = item.getItemMeta();
        return meta != null && meta.hasCustomModelData() && meta.getCustomModelData() == CUSTOM_MODEL;
    }
}