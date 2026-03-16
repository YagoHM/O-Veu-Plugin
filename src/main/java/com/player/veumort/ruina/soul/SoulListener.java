package com.player.veumort.ruina.soul;

import com.player.veumort.WorldManager;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

public class SoulListener implements Listener {

    private final JavaPlugin plugin;
    private final Set<UUID> processando;
    private static final String[] MENSAGENS_CEIFA;

    public SoulListener(final JavaPlugin plugin) {
        this.processando = new HashSet<>();
        this.plugin = plugin;
        this.iniciarDisplayLoop();
    }

    private void iniciarDisplayLoop() {
        new BukkitRunnable() {
            public void run() {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    player.sendActionBar(SoulManager.buildEssenceDisplay(player));
                }
            }
        }.runTaskTimer((Plugin) plugin, 0L, 20L);
    }

    @EventHandler
    public void onJoin(final PlayerJoinEvent e) {
        SoulManager.syncOnJoin(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(final PlayerDeathEvent e) {
        final Player victim = e.getEntity();
        if (!victim.getWorld().getName().equals("ruins")) return;
        if (processando.contains(victim.getUniqueId())) return;

        final Player killer = victim.getKiller();

        if (killer != null) {
            // ── Morte PvP ─────────────────────────────────────────────────
            processando.add(victim.getUniqueId());
            e.setDeathMessage(null);
            e.setDroppedExp(0);
            e.setKeepInventory(false);

            // Devolve itens do Veu (CMD 9001-9004) a vitima, resto dropa normal
            final Iterator<ItemStack> it = e.getDrops().iterator();
            while (it.hasNext()) {
                final ItemStack item = it.next();
                if (item == null || !item.hasItemMeta()) continue;
                if (!item.getItemMeta().hasCustomModelData()) continue;
                final int cmd = item.getItemMeta().getCustomModelData();
                if (cmd < 9001 || cmd > 9004) continue;
                it.remove();
                victim.getInventory().addItem(item);
            }

            // ── Mecanica de almas ─────────────────────────────────────────
            final int corVitima = SoulManager.getHearts(victim);
            SoulManager.removeHeart(victim);

            if (corVitima > 1) {
                // addHeart no tick seguinte — Paper 1.21 nao aplica atributo durante death event
                final int novosCoracoes = SoulManager.getHearts(killer) + 1;
                Bukkit.getScheduler().runTaskLater((Plugin) plugin, () -> {
                    if (killer.isOnline()) SoulManager.addHeart(killer);
                }, 1L);
                killer.sendMessage("\u00a75[V\u00e9u] \u00a77Alma ceifada. \u00a7b+1 ess\u00eancia \u00a77(" + novosCoracoes + ")");
                killer.playSound(killer.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 0.5f);
            } else {
                killer.sendMessage("\u00a78[V\u00e9u] \u00a77A v\u00edtima n\u00e3o tinha mais ess\u00eancia para ceder.");
                killer.playSound(killer.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.8f, 0.5f);
            }

            final String weaponName = getWeaponName(killer);
            final String msg = pickCeifaMsg()
                    .replace("%killer%", killer.getName())
                    .replace("%victim%", victim.getName())
                    .replace("%weapon%", weaponName);
            Bukkit.broadcastMessage(msg);

            victim.getWorld().playSound(victim.getLocation(), Sound.ENTITY_WITHER_DEATH, 0.8f, 0.5f);
            victim.getWorld().spawnParticle(Particle.SOUL, victim.getLocation(), 30, 1.0, 2.0, 1.0, 0.1);
            victim.sendMessage("\u00a78Sua ess\u00eancia foi ceifada por \u00a75" + killer.getName() + "\u00a78...");
            victim.sendMessage("\u00a78Voc\u00ea agora tem \u00a75" + SoulManager.getHearts(victim) + " \u00a78cora\u00e7\u00e3o(\u00f5es) restante(s).");

        } else {
            // ── Morte por mob/ambiente ─────────────────────────────────────
            // Itens dropam normalmente, exceto CMD 9001-9004 (maces e itens do Veu)
            e.setKeepInventory(false);
            e.setDroppedExp(0);

            final Iterator<ItemStack> it2 = e.getDrops().iterator();
            while (it2.hasNext()) {
                final ItemStack item = it2.next();
                if (item == null || !item.hasItemMeta()) continue;
                if (!item.getItemMeta().hasCustomModelData()) continue;
                final int cmd = item.getItemMeta().getCustomModelData();
                if (cmd < 9001 || cmd > 9004) continue;
                it2.remove();
                victim.getInventory().addItem(item);
            }
        }
    }

    // ── Respawn — logica identica ao original que funcionava ─────────────────
    @EventHandler
    public void onRespawn(final PlayerRespawnEvent e) {
        final Player player = e.getPlayer();
        final UUID uuid = player.getUniqueId();

        // Igual ao original: so sai se nao esta na ruina E nao esta em processando
        if (!player.getWorld().getName().equals("ruins") && !processando.contains(uuid)) {
            return;
        }

        final World ruins = WorldManager.getOrCreate(plugin);
        if (processando.contains(uuid)) {
            processando.remove(uuid);
        }
        e.setRespawnLocation(new Location(ruins, 0.5, 65.0, 0.5));

        Bukkit.getScheduler().runTaskLater((Plugin) plugin, () -> {
            if (!player.isOnline()) return;
            SoulManager.applyMaxHealth(player, SoulManager.getHearts(player));
            player.sendTitle("\u00a78Voc\u00ea foi ceifado", "\u00a75O V\u00e9u te absorveu...", 10, 80, 20);
            player.playSound(player.getLocation(), Sound.AMBIENT_SOUL_SAND_VALLEY_MOOD, 1.0f, 0.5f);
        }, 5L);
    }

    @EventHandler
    public void onVoidDamage(final EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player player)) return;
        if (e.getCause() != EntityDamageEvent.DamageCause.VOID) return;
        if (!player.getWorld().getName().equals("world")) return;
        e.setCancelled(true);
        final World ruins = WorldManager.getOrCreate(plugin);
        player.teleport(new Location(ruins, 0.5, 65.0, 0.5));
        player.sendMessage("\u00a78O vazio te engoliu... O V\u00e9u te capturou.");
        Bukkit.broadcastMessage("\u00a78[\u00a75V\u00e9u\u00a78] \u00a77" + player.getName()
                + " \u00a78encontrou uma fissura entre os mundos e foi tragado pela \u00a75Ru\u00edna\u00a78.");
        for (Player online : Bukkit.getOnlinePlayers()) {
            online.playSound(online.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.7f, 0.3f);
        }
    }

    @EventHandler
    public void onEnderChest(final PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (e.getClickedBlock() == null) return;
        if (e.getClickedBlock().getType() != Material.ENDER_CHEST) return;
        if (!e.getPlayer().getWorld().getName().equals("ruins")) return;
        e.setCancelled(true);
        e.getPlayer().sendMessage("\u00a78O V\u00e9u bloqueia o acesso \u00e0 ender chest aqui.");
        e.getPlayer().playSound(e.getPlayer().getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1.0f, 0.5f);
    }

    private String getWeaponName(final Player killer) {
        final ItemStack hand = killer.getInventory().getItemInMainHand();
        if (hand.getType() == Material.AIR) return "m\u00e3os nuas";
        if (hand.hasItemMeta() && hand.getItemMeta().hasDisplayName()) {
            return PlainTextComponentSerializer.plainText().serialize(hand.getItemMeta().displayName());
        }
        final String name = hand.getType().name().replace("_", " ").toLowerCase();
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    private String pickCeifaMsg() {
        return MENSAGENS_CEIFA[new Random().nextInt(MENSAGENS_CEIFA.length)];
    }

    static {
        MENSAGENS_CEIFA = new String[]{
                "\u00a75[V\u00e9u] \u00a77%killer% \u00a78ceifou a ess\u00eancia de \u00a77%victim%\u00a78 com \u00a75%weapon%\u00a78.",
                "\u00a75[V\u00e9u] \u00a77%victim%\u00a78 teve sua alma colhida por \u00a77%killer%\u00a78 usando \u00a75%weapon%\u00a78.",
                "\u00a75[V\u00e9u] \u00a78A ess\u00eancia de \u00a77%victim%\u00a78 foi drenada por \u00a77%killer%\u00a78 \u2014 \u00a75%weapon%\u00a78.",
                "\u00a75[V\u00e9u] \u00a77%killer% \u00a78quebrou o fio de \u00a77%victim%\u00a78 com \u00a75%weapon%\u00a78.",
                "\u00a75[V\u00e9u] \u00a78O V\u00e9u recebeu \u00a77%victim%\u00a78 pelas m\u00e3os de \u00a77%killer%\u00a78 (\u00a75%weapon%\u00a78).",
                "\u00a75[V\u00e9u] \u00a77%victim%\u00a78 foi consumido pelo V\u00e9u. \u00a77%killer% \u00a78foi o ceifador (\u00a75%weapon%\u00a78).",
                "\u00a75[V\u00e9u] \u00a78A alma de \u00a77%victim%\u00a78 pertence agora ao \u00a77%killer%\u00a78 \u2014 \u00a75%weapon%\u00a78.",
                "\u00a75[V\u00e9u] \u00a77%killer% \u00a78rasgou o V\u00e9u e tragou \u00a77%victim%\u00a78. Arma: \u00a75%weapon%\u00a78."
        };
    }
}