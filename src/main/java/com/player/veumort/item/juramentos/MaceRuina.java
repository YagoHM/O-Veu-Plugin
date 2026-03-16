package com.player.veumort.item.juramentos;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.*;

/**
 * ══════════════════════════════════════════════════════
 *  RUINAE MALLEUS — Mace da Ruína
 * ══════════════════════════════════════════════════════
 *
 *  Passivo (Colapso)    : Golpe forte (smash) fragmenta a realidade em área.
 *                         Players/mobs afetados flutuam brevemente.
 *                         Falling blocks do ambiente ao redor sobem e SÃO REMOVIDOS
 *                         antes de pousar — nunca chegam ao chão.
 *                         Sem efeitos de poção/visão nos alvos.
 *                         Cooldown: 20 seg por portador. Notifica quando pronto.
 *
 *  F (Fissura da Ruína) : Abre uma cicatriz na realidade no ponto do jurado.
 *                         Raio de 20 blocos, dura 20 segundos.
 *                         Players na área: Fraqueza + gravidade distorcida
 *                         (rápida ou lenta, alternando aleatoriamente) +
 *                         MUITOS falling blocks do ambiente (cobrem toda a área),
 *                         removidos antes de pousar. Dano periódico.
 *                         Cooldown: 30 min. Notifica quando pronto.
 */
public class MaceRuina extends JuramentoBase implements CooldownResettable {

    // ── Constantes ────────────────────────────────────────────────────────────
    public  static final int    CUSTOM_MODEL          = 8003;
    private static final long   CD_COLAPSO_MS         = 20_000L;
    private static final long   CD_FISSURA_MS         = 30L * 60 * 1000;
    private static final int    FISSURA_DURACAO_TICKS = 20 * 20;          // 20 seg
    private static final double RAIO_COLAPSO          = 6.0;
    private static final double RAIO_FISSURA          = 20.0;
    private static final float  FALL_DIST_SMASH       = 1.5f;
    /** Ticks de vida máximos para FallingBlocks — expiram ANTES de pousar. */
    private static final int    FB_MAX_TICKS          = 45;

    // ── Estado ────────────────────────────────────────────────────────────────
    private final Map<UUID, Long>       cooldownColapso    = new HashMap<>();
    /** Portadores com Colapso em cooldown — bloqueia re-trigger no mesmo frame. */
    private final Map<UUID, BukkitTask> colapsoNotifTask   = new HashMap<>();
    private final Map<UUID, Long>       cooldownFissura    = new HashMap<>();
    private final Map<UUID, BukkitTask> fissuraNotifTask   = new HashMap<>();
    private final Map<UUID, Location>   fissuraAtiva       = new HashMap<>();
    private final Map<UUID, BukkitTask> fissuraTasks       = new HashMap<>();
    /** FallingBlocks ativos da fissura — removidos ao encerrar. */
    private final Map<UUID, List<FallingBlock>> fissuraBlocks = new HashMap<>();
    private final Set<UUID>             naFissura          = new HashSet<>();
    /** UUIDs de FallingBlocks que pertencem ao sistema (passiva ou fissura) — nunca pousam. */
    private final Set<UUID>             fallingBlocksAtivos  = new HashSet<>();
    /** Entidades com imunidade de queda após levitação da fissura. */
    private final Set<UUID>             imunidadeQuedaFissura = new HashSet<>();

    public MaceRuina(JavaPlugin plugin) { super(plugin); }

    // ─────────────────────────────────────────────────────────────────────────
    // JuramentoBase
    // ─────────────────────────────────────────────────────────────────────────

    @Override public String getId()              { return "ruina"; }
    @Override public String getNome()            { return "Juramento da Ruína"; }
    @Override public String getComandoDeserdar() { return "deserdarJuramentoRuinae"; }

    @Override
    public ItemStack criarMace() {
        ItemStack item = new ItemStack(Material.MACE);
        ItemMeta  meta = item.getItemMeta();

        meta.displayName(legacy("§0§lRuinae Malleus"));
        meta.setCustomModelData(CUSTOM_MODEL);

        meta.lore(List.of(
                legacy(""),
                legacy("  §8§m                                    "),
                legacy(""),
                legacy("  §8✦ §7Inscrição:"),
                legacy("  §7\"Tudo que existe está apenas"),
                legacy("   §7esperando o momento de cair.\""),
                legacy(""),
                legacy("  §8Uma relíquia das partes da realidade"),
                legacy("  §8que o Véu não conseguiu salvar."),
                legacy("  §8Aquele que a carrega sente o peso"),
                legacy("  §8de tudo que um dia colapsou."),
                legacy(""),
                legacy("  §8§m                                    "),
                legacy(""),
                legacy("  §5§l⚡ §fPassivo §8§l— §7Colapso"),
                legacy("  §8  Golpe forte fragmenta a realidade em área."),
                legacy("  §8  Inimigos próximos flutuam brevemente e"),
                legacy("  §8  blocos do ambiente sobem ao redor."),
                legacy("  §8  Cooldown: §d20 seg§8."),
                legacy(""),
                legacy("  §5§lF §8§l— §7Fissura da Ruína"),
                legacy("  §8  Abre uma cicatriz na realidade no seu ponto."),
                legacy("  §8  20 blocos ao redor colapsam por §d20 seg§8."),
                legacy("  §8  Jogadores na área sofrem Fraqueza, gravidade"),
                legacy("  §8  distorcida e dano periódico."),
                legacy("  §8  Cooldown: §d30 min§8."),
                legacy(""),
                legacy("  §8§m                                    "),
                legacy(""),
                legacy("  §8✦ §7Para deserdar: §d/deserdarJuramentoRuinae"),
                legacy("  §8  A mace será lançada ao chão à sua frente."),
                legacy("")
        ));

        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
        meta.addEnchant(Enchantment.BREACH,     4, true);
        meta.addEnchant(Enchantment.DENSITY,    1, true);
        meta.addEnchant(Enchantment.WIND_BURST, 2, true);
        meta.addEnchant(Enchantment.SMITE,      1, true);
        meta.addEnchant(Enchantment.UNBREAKING, 3, true);
        meta.addEnchant(Enchantment.MENDING,    1, true);

        item.setItemMeta(meta);
        return item;
    }

    @Override
    public boolean ehMaceDesteJuramento(ItemStack item) {
        if (item == null || item.getType() != Material.MACE) return false;
        ItemMeta meta = item.getItemMeta();
        return meta != null && meta.hasCustomModelData()
                && meta.getCustomModelData() == CUSTOM_MODEL;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Ciclo de vida
    // ─────────────────────────────────────────────────────────────────────────

    @Override
    public void aoAceitar(Player player) {
        substituirMace(player);
        animacaoAceitacao(player);
        Bukkit.broadcast(legacy(
                "§8§l[§5Véu§8§l] §7Algo quebrou dentro do mundo. §5A Ruína reconheceu um Jurado§7."));
    }

    private void substituirMace(Player player) {
        ItemStack[] conteudo = player.getInventory().getContents();
        // 1) Remove duplicata deste juramento se existir
        for (int i = 0; i < conteudo.length; i++) {
            if (ehMaceDesteJuramento(conteudo[i])) player.getInventory().setItem(i, null);
        }
        ItemStack nova = criarMace();
        conteudo = player.getInventory().getContents();
        // 2) Substitui SOMENTE mace vanilla (sem CustomModelData) — nunca toca maces juradas
        for (int i = 0; i < conteudo.length; i++) {
            ItemStack slot = conteudo[i];
            if (slot == null || slot.getType() != Material.MACE) continue;
            // Checa se é mace jurada de qualquer juramento registrado
            boolean ehJurada = false;
            for (JuramentoBase jur : JuramentoManager.getTodasInstancias()) {
                if (jur.ehMaceDesteJuramento(slot)) { ehJurada = true; break; }
            }
            if (ehJurada) continue;
            player.getInventory().setItem(i, nova);
            return;
        }
        // 3) Sem mace vanilla — adiciona em slot vazio
        player.getInventory().addItem(nova);
    }

    @Override
    public void aoQuebrar(Player player) {
        encerrarFissura(player);
        cooldownFissura.remove(player.getUniqueId());
        BukkitTask t = fissuraNotifTask.remove(player.getUniqueId());
        if (t != null) t.cancel();
        BukkitTask tc = colapsoNotifTask.remove(player.getUniqueId());
        if (tc != null) tc.cancel();
        player.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 100, 0, false, false));
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_WITHER_AMBIENT, 0.6f, 0.3f);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Animação de aceitação
    // ─────────────────────────────────────────────────────────────────────────

    private void animacaoAceitacao(Player player) {
        new BukkitRunnable() {
            int fase = 0;
            @Override public void run() {
                if (!player.isOnline()) { cancel(); return; }
                switch (fase) {
                    case 0 -> {
                        player.addPotionEffect(new PotionEffect(
                                PotionEffectType.DARKNESS, 80, 0, false, false, false));
                        player.playSound(player.getLocation(),
                                Sound.ENTITY_WITHER_AMBIENT, 0.6f, 0.35f);
                    }
                    case 2 -> {
                        spawnAnel(player, 1.8, 40, Particle.SQUID_INK);
                        player.addPotionEffect(new PotionEffect(
                                PotionEffectType.NAUSEA, 60, 0, false, false, false));
                        player.playSound(player.getLocation(),
                                Sound.BLOCK_STONE_BREAK, 1f, 0.3f);
                    }
                    case 5 -> {
                        player.showTitle(net.kyori.adventure.title.Title.title(
                                legacy("§0§lRuinae Malleus"),
                                legacy("§7O peso do colapso desceu sobre você."),
                                net.kyori.adventure.title.Title.Times.times(
                                        Duration.ofMillis(200), Duration.ofMillis(2800),
                                        Duration.ofMillis(700))));
                        player.playSound(player.getLocation(),
                                Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 0.5f);
                        spawnFragmentos(player);
                    }
                    case 9 -> {
                        player.playSound(player.getLocation(), Sound.BLOCK_GRAVEL_BREAK, 1f, 0.5f);
                        spawnAnel(player, 2.5, 60, Particle.ASH);
                    }
                    case 13 -> {
                        player.showTitle(net.kyori.adventure.title.Title.title(
                                legacy(""),
                                legacy("§8\"Você aceitou o Juramento da Ruína.\""),
                                net.kyori.adventure.title.Title.Times.times(
                                        Duration.ofMillis(300), Duration.ofMillis(2500),
                                        Duration.ofMillis(600))));
                        player.playSound(player.getLocation(),
                                Sound.ENTITY_WITHER_DEATH, 0.3f, 1.5f);
                    }
                    case 18 -> {
                        player.sendMessage(legacy(""));
                        player.sendMessage(legacy("        §8§l✦ JURADO DA RUÍNA ✦"));
                        player.sendMessage(legacy(""));
                        player.sendMessage(legacy("  §8✦ §7Inscrição:"));
                        player.sendMessage(legacy("  §7\"Tudo que existe está apenas"));
                        player.sendMessage(legacy("   §7esperando o momento de cair.\""));
                        player.sendMessage(legacy(""));
                        player.sendMessage(legacy("  §8O Véu registrou seu colapso."));
                        player.sendMessage(legacy(""));
                        spawnAnel(player, 1.5, 60, Particle.SQUID_INK);
                        player.playSound(player.getLocation(),
                                Sound.ENTITY_WITHER_AMBIENT, 0.6f, 1.2f);
                        cancel();
                    }
                }
                fase++;
            }
        }.runTaskTimer(plugin, 0L, 8L);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Passivo — Colapso (smash attack)
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Detecta golpe forte (fallDistance >= 1.5).
     * Cooldown global por portador (20s) — garante que não re-dispara.
     * Entidades próximas flutuam + falling blocks do ambiente sobem e somem.
     */
    /**
     * Cancela dano de queda de entidades com imunidade pós-levitação da Fissura.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFallDamageFissura(EntityDamageEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.FALL) return;
        if (imunidadeQuedaFissura.contains(event.getEntity().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    /**
     * Cancela QUALQUER tentativa de FallingBlock do sistema pousar como bloco sólido.
     * Isso garante que os blocos nunca se tornem sólidos no mundo.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFallingBlockLand(EntityChangeBlockEvent event) {
        if (!(event.getEntity() instanceof FallingBlock)) return;
        if (fallingBlocksAtivos.contains(event.getEntity().getUniqueId())) {
            event.setCancelled(true);
            event.getEntity().remove();
            fallingBlocksAtivos.remove(event.getEntity().getUniqueId());
        }
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onHit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) return;
        if (!JuramentoManager.temJuramento(player, getId())) return;
        if (!ehMaceDesteJuramento(player.getInventory().getItemInMainHand())) return;
        if (!(event.getEntity() instanceof LivingEntity alvo)) return;
        if (player.getFallDistance() < FALL_DIST_SMASH) return;

        UUID portadorId = player.getUniqueId();

        // Cooldown global por portador — bloqueia re-trigger no mesmo frame e durante CD
        if (colapsoNotifTask.containsKey(portadorId)) return;

        long agora = System.currentTimeMillis();
        if ((agora - cooldownColapso.getOrDefault(portadorId, 0L)) < CD_COLAPSO_MS) return;
        cooldownColapso.put(portadorId, agora);

        dispararColapso(player, alvo);

        // Notifica quando o Colapso estiver pronto
        BukkitTask task = new BukkitRunnable() {
            @Override public void run() {
                colapsoNotifTask.remove(portadorId);
                Player p = Bukkit.getPlayer(portadorId);
                if (p != null && p.isOnline()) {
                    p.sendMessage(legacy("§8[Véu] §5Colapso §7pronto."));
                    p.playSound(p.getLocation(), Sound.BLOCK_STONE_BREAK, 0.6f, 1.5f);
                }
            }
        }.runTaskLater(plugin, CD_COLAPSO_MS / 50L);
        colapsoNotifTask.put(portadorId, task);
    }

    private void dispararColapso(Player portador, LivingEntity epicentroAlvo) {
        Location epicentro = epicentroAlvo.getLocation();

        // Flutua entidades na área + Darkness 2s nos players afetados
        for (LivingEntity e : epicentro.getWorld().getNearbyLivingEntities(epicentro, RAIO_COLAPSO)) {
            if (e.equals(portador)) continue;
            flutuarEntidade(e, 30);
            if (e instanceof Player p) {
                p.addPotionEffect(new PotionEffect(
                        PotionEffectType.DARKNESS, 40, 0, false, false, false));
            }
        }

        // Falling blocks do ambiente — coletados no raio do colapso
        spawnFallingBlocksColapso(epicentro);

        epicentro.getWorld().playSound(epicentro, Sound.BLOCK_STONE_BREAK,     1f,   0.3f);
        epicentro.getWorld().playSound(epicentro, Sound.ENTITY_WITHER_AMBIENT, 0.6f, 0.6f);
        portador.sendMessage(legacy("§8[Véu] §7Colapso desferido."));
    }

    /**
     * Faz a entidade flutuar sem nenhum efeito de poção.
     */
    private void flutuarEntidade(LivingEntity entidade, int duracaoTicks) {
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (t >= duracaoTicks || entidade.isDead() || !entidade.isValid()) {
                    cancel();
                    return;
                }
                Vector vel = entidade.getVelocity();
                double novoY = (t < duracaoTicks * 0.55) ? 0.22 : -0.04;
                entidade.setVelocity(new Vector(vel.getX() * 0.75, novoY, vel.getZ() * 0.75));
                t += 2;
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }

    /**
     * Coleta blocos sólidos do ambiente ao redor do epicentro e os usa como
     * FallingBlocks. Os blocos sobem com velocidade e são forçadamente removidos
     * antes de pousar — nunca chegam ao chão.
     */
    private void spawnFallingBlocksColapso(Location epicentro) {
        World  mundo = epicentro.getWorld();
        Random rng   = new Random();

        // Coleta materiais sólidos ao redor do epicentro (raio 8, altura -2 a +2)
        List<Material> matAmbiente = coletarMateriaisAmbiente(epicentro, 8, 2);

        for (int i = 0; i < 24; i++) {
            double ox = (rng.nextDouble() - 0.5) * RAIO_COLAPSO * 1.5;
            double oz = (rng.nextDouble() - 0.5) * RAIO_COLAPSO * 1.5;
            Location spawnLoc = epicentro.clone().add(ox, 0.3, oz);

            Material mat = matAmbiente.get(rng.nextInt(matAmbiente.size()));
            FallingBlock fb = mundo.spawnFallingBlock(spawnLoc, mat.createBlockData());
            fb.setDropItem(false);
            fb.setHurtEntities(false);
            fallingBlocksAtivos.add(fb.getUniqueId());

            fb.setVelocity(new Vector(
                    (rng.nextDouble() - 0.5) * 0.35,
                    0.55 + rng.nextDouble() * 0.5,
                    (rng.nextDouble() - 0.5) * 0.35
            ));

            // Remoção após FB_MAX_TICKS — nunca deixa pousar
            final FallingBlock fbFinal = fb;
            new BukkitRunnable() {
                @Override public void run() {
                    fallingBlocksAtivos.remove(fbFinal.getUniqueId());
                    if (fbFinal.isValid()) fbFinal.remove();
                }
            }.runTaskLater(plugin, FB_MAX_TICKS);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // F — Fissura da Ruína
    // ─────────────────────────────────────────────────────────────────────────

    @EventHandler(priority = EventPriority.HIGH)
    public void onSwapHand(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        if (!JuramentoManager.temJuramento(player, getId())) return;
        if (!ehMaceDesteJuramento(player.getInventory().getItemInMainHand())) return;
        event.setCancelled(true);

        if (fissuraAtiva.containsKey(player.getUniqueId())) {
            encerrarFissura(player);
            player.sendMessage(legacy("§8[Véu] §7Você fechou a Fissura antes do tempo."));
            return;
        }

        long agora = System.currentTimeMillis();
        long resto = CD_FISSURA_MS - (agora - cooldownFissura.getOrDefault(
                player.getUniqueId(), 0L));
        if (resto > 0) {
            player.sendMessage(legacy(String.format(
                    "§8[Véu] §7Fissura em recarga: §d%dm %ds§7.",
                    resto / 60_000, (resto % 60_000) / 1000)));
            return;
        }

        cooldownFissura.put(player.getUniqueId(), agora);
        ativarFissura(player);

        // Notifica quando a Fissura estiver pronta
        UUID uid = player.getUniqueId();
        BukkitTask notif = new BukkitRunnable() {
            @Override public void run() {
                fissuraNotifTask.remove(uid);
                Player p = Bukkit.getPlayer(uid);
                if (p != null && p.isOnline()) {
                    p.sendMessage(legacy("§8[Véu] §5Fissura da Ruína §7pronta."));
                    p.playSound(p.getLocation(), Sound.ENTITY_WITHER_AMBIENT, 0.5f, 1.2f);
                }
            }
        }.runTaskLater(plugin, CD_FISSURA_MS / 50L);
        fissuraNotifTask.put(uid, notif);
    }

    private void ativarFissura(Player jurado) {
        Location centro = jurado.getLocation().clone();
        fissuraAtiva.put(jurado.getUniqueId(), centro);
        fissuraBlocks.put(jurado.getUniqueId(), new ArrayList<>());

        Bukkit.broadcast(legacy(
                "§8§l[§5Véu§8§l] §7A realidade abriu uma cicatriz. §5A Fissura da Ruína §7foi invocada."));

        jurado.getWorld().playSound(centro, Sound.ENTITY_WITHER_AMBIENT,  1f,   0.3f);
        jurado.getWorld().playSound(centro, Sound.BLOCK_STONE_BREAK,      1f,   0.2f);
        jurado.getWorld().playSound(centro, Sound.ENTITY_ENDERMAN_SCREAM, 0.7f, 0.3f);

        spawnAberturaFissura(centro);

        // Coleta materiais do ambiente UMA vez para toda a duração da fissura
        List<Material> matAmbiente = coletarMateriaisAmbiente(centro, (int) RAIO_FISSURA + 4, 3);

        final int[] tick = {0};

        BukkitTask tarefa = new BukkitRunnable() {
            @Override public void run() {
                if (!fissuraAtiva.containsKey(jurado.getUniqueId())) { cancel(); return; }

                if (tick[0] >= FISSURA_DURACAO_TICKS) {
                    encerrarFissura(jurado);
                    Bukkit.broadcast(legacy(
                            "§8§l[§5Véu§8§l] §7A Fissura se fechou. §5A realidade respirou novamente§7."));
                    cancel();
                    return;
                }

                // Partículas contínuas na borda
                if (tick[0] % 4 == 0) particulasFissura(centro);

                // Muitos falling blocks cobrindo toda a área — a cada 6 ticks (~0.3s)
                if (tick[0] % 6 == 0) spawnFallingBlocksFissura(centro, matAmbiente, jurado.getUniqueId());

                // Som periódico
                if (tick[0] % 60 == 0) {
                    centro.getWorld().playSound(centro, Sound.ENTITY_WITHER_AMBIENT, 0.4f, 0.5f);
                }

                // ── Efeitos em TODAS as entidades vivas na área (nunca o jurado) ────
                for (LivingEntity entidade : jurado.getWorld()
                        .getNearbyLivingEntities(centro, RAIO_FISSURA)) {
                    if (entidade.equals(jurado)) continue;

                    // Levitação invertida breve — a cada 5 segundos (100 ticks)
                    if (tick[0] % 100 == 10 && tick[0] > 0) {
                        aplicarLevitacaoInvertida(entidade);
                    }

                    // Gravidade fluida via poções — Slowness reduz movimento,
                    // aplicadas continuamente em pulsos curtos para parecer natural
                    if (tick[0] % 4 == 0) {
                        // Slowness II — andar lento e pesado
                        entidade.addPotionEffect(new PotionEffect(
                                PotionEffectType.SLOWNESS, 10, 1, false, false, false));
                        // Jump Boost negativo (amplifier 128 = -1 efetivamente) — pulo fraco
                        entidade.addPotionEffect(new PotionEffect(
                                PotionEffectType.JUMP_BOOST, 10, 128, false, false, false));
                    }

                    // Fraqueza + dano + blindness — só players
                    if (entidade instanceof Player p) {
                        // Blindness 3s ao entrar na área pela primeira vez
                        if (!naFissura.contains(p.getUniqueId())) {
                            naFissura.add(p.getUniqueId());
                            p.addPotionEffect(new PotionEffect(
                                    PotionEffectType.BLINDNESS, 60, 0, false, false, false));
                            p.showTitle(net.kyori.adventure.title.Title.title(
                                    legacy("§8§l✦"),
                                    legacy("§7A realidade está colapsando."),
                                    net.kyori.adventure.title.Title.Times.times(
                                            Duration.ofMillis(100), Duration.ofMillis(1200),
                                            Duration.ofMillis(400))));
                            p.sendMessage(legacy("§8A realidade está colapsando."));
                        }

                        p.addPotionEffect(new PotionEffect(
                                PotionEffectType.WEAKNESS, 30, 1, false, false, false));

                        // Meio coração VERDADEIRO a cada ~4 segundos (80 ticks)
                        // NoDamageTicks = 0 garante que o iframe não bloqueie o dano
                        if (tick[0] % 80 == 0 && tick[0] > 0) {
                            p.setNoDamageTicks(0);
                            p.damage(1.0, jurado);
                            p.sendMessage(legacy("§8A Ruína corrói o que resta de você."));
                        }
                    } else {
                        // Mobs — dano verdadeiro a cada ~4 segundos
                        if (tick[0] % 80 == 0 && tick[0] > 0) {
                            entidade.setNoDamageTicks(0);
                            entidade.damage(1.0, jurado);
                        }
                    }
                }

                tick[0] += 2;
            }
        }.runTaskTimer(plugin, 0L, 2L);

        fissuraTasks.put(jurado.getUniqueId(), tarefa);
    }



    /**
     * Levitação invertida breve: lança a entidade para cima por ~1.5s
     * como se a gravidade tivesse invertido momentaneamente.
     * Garante imunidade de queda durante e após a levitação.
     */
    private void aplicarLevitacaoInvertida(LivingEntity entidade) {
        UUID eid = entidade.getUniqueId();
        if (imunidadeQuedaFissura.contains(eid)) return;
        imunidadeQuedaFissura.add(eid);

        // Impulso para cima — simula inversão de gravidade
        Vector vel = entidade.getVelocity();
        entidade.setVelocity(new Vector(vel.getX(), 0.55, vel.getZ()));

        // Mantém levitação por ~1.5s (30 ticks) segurando Y positivo
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (!entidade.isValid() || entidade.isDead()) {
                    imunidadeQuedaFissura.remove(eid);
                    cancel();
                    return;
                }
                if (t < 15) {
                    // Fase de subida — sustenta levitação
                    Vector v = entidade.getVelocity();
                    if (v.getY() < 0.1)
                        entidade.setVelocity(new Vector(v.getX(), 0.15, v.getZ()));
                }
                // Após 30 ticks (~1.5s) encerra levitação, mantém imunidade de queda
                if (t >= 30) {
                    // Imunidade de queda persiste por mais 2s após aterrissar
                    new BukkitRunnable() {
                        @Override public void run() {
                            imunidadeQuedaFissura.remove(eid);
                        }
                    }.runTaskLater(plugin, 40L);
                    cancel();
                }
                t++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    /**
     * Spawna blocos caóticos — alguns SOBEM do chão, outros CAEM de cima.
     * Mistura cria visual de realidade se fragmentando.
     * NUNCA pousam — removidos pelo EntityChangeBlockEvent ou pelo timer.
     */
    private void spawnFallingBlocksFissura(Location centro, List<Material> matAmbiente, UUID juradoId) {
        World  mundo = centro.getWorld();
        Random rng   = new Random();
        List<FallingBlock> lista = fissuraBlocks.getOrDefault(juradoId, new ArrayList<>());

        // 5-8 blocos por ciclo — mistura subindo e caindo por toda a área
        int qtd = 5 + rng.nextInt(4);
        for (int i = 0; i < qtd; i++) {
            double ang  = rng.nextDouble() * 2 * Math.PI;
            double dist = Math.sqrt(rng.nextDouble()) * RAIO_FISSURA * 0.92;
            boolean sobendo = rng.nextBoolean(); // metade sobe, metade cai

            Location spawnLoc;
            Vector vel;
            if (sobendo) {
                // Nasce no chão, sobe com deriva lateral
                spawnLoc = centro.clone().add(Math.cos(ang) * dist, 0.3, Math.sin(ang) * dist);
                vel = new Vector(
                        (rng.nextDouble() - 0.5) * 0.4,
                        0.45 + rng.nextDouble() * 0.45,
                        (rng.nextDouble() - 0.5) * 0.4
                );
            } else {
                // Nasce no alto (3-10 blocos), cai rapidamente
                double altura = 3.0 + rng.nextDouble() * 7.0;
                spawnLoc = centro.clone().add(Math.cos(ang) * dist, altura, Math.sin(ang) * dist);
                vel = new Vector(
                        (rng.nextDouble() - 0.5) * 0.35,
                        -0.4 - rng.nextDouble() * 0.5,
                        (rng.nextDouble() - 0.5) * 0.35
                );
            }

            Material mat = matAmbiente.get(rng.nextInt(matAmbiente.size()));
            FallingBlock fb = mundo.spawnFallingBlock(spawnLoc, mat.createBlockData());
            fb.setDropItem(false);
            fb.setHurtEntities(false);
            fallingBlocksAtivos.add(fb.getUniqueId());
            fb.setVelocity(vel);
            lista.add(fb);

            final FallingBlock fbFinal = fb;
            new BukkitRunnable() {
                @Override public void run() {
                    fallingBlocksAtivos.remove(fbFinal.getUniqueId());
                    if (fbFinal.isValid()) fbFinal.remove();
                }
            }.runTaskLater(plugin, FB_MAX_TICKS);
        }
        fissuraBlocks.put(juradoId, lista);
    }

    private void encerrarFissura(Player jurado) {
        fissuraAtiva.remove(jurado.getUniqueId());
        BukkitTask t = fissuraTasks.remove(jurado.getUniqueId());
        if (t != null) t.cancel();
        naFissura.clear();

        imunidadeQuedaFissura.clear();
        // Remove todos os falling blocks ainda ativos da fissura
        List<FallingBlock> blocos = fissuraBlocks.remove(jurado.getUniqueId());
        if (blocos != null) {
            for (FallingBlock fb : blocos) {
                if (fb != null && fb.isValid()) fb.remove();
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Utilitário — coleta materiais do ambiente
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Coleta materiais sólidos não-líquidos ao redor de um ponto.
     * Retorna ao menos STONE como fallback para nunca retornar lista vazia.
     */
    private List<Material> coletarMateriaisAmbiente(Location centro, int raio, int alturaRange) {
        World mundo = centro.getWorld();
        Set<Material> coletados = new LinkedHashSet<>();
        Random rng = new Random();

        int cx = centro.getBlockX();
        int cy = centro.getBlockY();
        int cz = centro.getBlockZ();

        // Amostragem aleatória — verifica ~60 posições dentro do raio
        for (int tentativa = 0; tentativa < 60; tentativa++) {
            int ox = rng.nextInt(raio * 2 + 1) - raio;
            int oy = rng.nextInt(alturaRange * 2 + 1) - alturaRange;
            int oz = rng.nextInt(raio * 2 + 1) - raio;
            Block b = mundo.getBlockAt(cx + ox, cy + oy, cz + oz);
            Material m = b.getType();
            if (m.isSolid() && !m.isAir() && m != Material.BEDROCK
                    && !m.name().contains("LIQUID") && m != Material.WATER && m != Material.LAVA) {
                coletados.add(m);
                if (coletados.size() >= 8) break; // variedade suficiente
            }
        }

        // Fallback: garante que sempre há material
        if (coletados.isEmpty()) {
            coletados.add(Material.STONE);
            coletados.add(Material.GRAVEL);
            coletados.add(Material.COBBLESTONE);
        }

        return new ArrayList<>(coletados);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Partículas / Visuais
    // ─────────────────────────────────────────────────────────────────────────

    private void spawnAberturaFissura(Location centro) {
        World mundo = centro.getWorld();
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (t >= 20) { cancel(); return; }
                double raio   = t;
                int    pontos = 32;
                for (int i = 0; i < pontos; i++) {
                    double ang = (2 * Math.PI / pontos) * i;
                    mundo.spawnParticle(Particle.SQUID_INK,
                            new Location(mundo,
                                    centro.getX() + raio * Math.cos(ang),
                                    centro.getY() + 0.1,
                                    centro.getZ() + raio * Math.sin(ang)),
                            2, 0.1, 0.1, 0.1, 0.0);
                }
                mundo.spawnParticle(Particle.ASH,
                        centro.clone().add(0, 1, 0),
                        5, raio * 0.3, 0.5, raio * 0.3, 0.05);
                t++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void particulasFissura(Location centro) {
        World  mundo = centro.getWorld();
        Random rng   = new Random();

        // Anel de borda
        int pontos = 48;
        for (int i = 0; i < pontos; i++) {
            double ang = (2 * Math.PI / pontos) * i;
            mundo.spawnParticle(Particle.SQUID_INK,
                    new Location(mundo,
                            centro.getX() + RAIO_FISSURA * Math.cos(ang),
                            centro.getY() + 0.1,
                            centro.getZ() + RAIO_FISSURA * Math.sin(ang)),
                    1, 0.05, 0.05, 0.05, 0.0);
        }

        // Fragmentos de ASH flutuando dentro
        for (int i = 0; i < 12; i++) {
            double ox = (rng.nextDouble() - 0.5) * RAIO_FISSURA * 2;
            double oz = (rng.nextDouble() - 0.5) * RAIO_FISSURA * 2;
            if (Math.sqrt(ox * ox + oz * oz) > RAIO_FISSURA) continue;
            mundo.spawnParticle(Particle.ASH,
                    centro.clone().add(ox, rng.nextDouble() * 3.0, oz),
                    2, 0.2, 0.3, 0.2, 0.01);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // CooldownResettable
    // ─────────────────────────────────────────────────────────────────────────

    @Override
    public void resetarCooldowns(Player player) {
        UUID uid = player.getUniqueId();
        cooldownFissura.remove(uid);
        cooldownColapso.remove(uid);
        BukkitTask tc = colapsoNotifTask.remove(uid);
        if (tc != null) tc.cancel();
        BukkitTask tf = fissuraNotifTask.remove(uid);
        if (tf != null) tf.cancel();
        // Notifica imediatamente
        player.sendMessage(legacy("§8[Véu] §5Colapso §7pronto."));
        player.sendMessage(legacy("§8[Véu] §5Fissura da Ruína §7pronta."));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Helpers
    // ─────────────────────────────────────────────────────────────────────────

    private void spawnAnel(Player p, double raio, int qtd, Particle tipo) {
        Location c = p.getLocation().add(0, 1, 0);
        for (int i = 0; i < qtd; i++) {
            double a = (2 * Math.PI / qtd) * i;
            p.getWorld().spawnParticle(tipo,
                    c.clone().add(Math.cos(a) * raio, 0, Math.sin(a) * raio),
                    2, 0, 0.2, 0, 0.02);
        }
    }

    private void spawnFragmentos(Player p) {
        Location base = p.getLocation();
        Random   rng  = new Random();
        for (int i = 0; i < 25; i++) {
            p.getWorld().spawnParticle(Particle.ASH,
                    base.clone().add(
                            (rng.nextDouble() - 0.5) * 2,
                            rng.nextDouble() * 2,
                            (rng.nextDouble() - 0.5) * 2),
                    1, 0, 0.5, 0, 0.03);
        }
    }

    private Component legacy(String s) {
        return LegacyComponentSerializer.legacySection()
                .deserialize(s).decoration(TextDecoration.ITALIC, false);
    }
}