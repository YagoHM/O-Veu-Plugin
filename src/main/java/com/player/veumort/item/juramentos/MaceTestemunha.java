package com.player.veumort.item.juramentos;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.*;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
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
 *  TESTIS MALLEUS — Mace da Testemunha
 * ══════════════════════════════════════════════════════
 *
 *  Passivo (Marca do Véu)  : On-hit — marca o alvo com partículas vermelhas
 *                            e impõe Slow 1 por 1.5s. Visual de "foi notado".
 *
 *  F (Olho do Julgamento)  : Projeta um Olho do Véu no ponto que o portador
 *                            está mirando (~12 blocos à frente, nivelado ao chão).
 *                            Um anel de partículas no chão delimita a área de efeito.
 *                            O anel pulsa e o olho gira por 3 segundos, então
 *                            explode: paralisia (2s) + Nausea em todos os mobs/
 *                            players dentro do raio. Cooldown: 30 seg.
 *
 *  SHIFT+F (Julgamento)    : Invoca o olhar do Véu por 5 min sobre a realidade.
 *                            Players em até 2000 blocos são marcados com trilhas
 *                            vermelhas e recebem Darkness periódico.
 *                            Mensagem global de alerta. Cooldown: 30 min.
 */
public class MaceTestemunha extends JuramentoBase implements CooldownResettable {

    // ── Constantes ────────────────────────────────────────────────────────────
    public  static final int    CUSTOM_MODEL             = 8004;

    /** Blocos projetados à frente para posicionar o Olho. */
    private static final double PROJ_OLHO_DIST           = 12.0;
    /**
     * Raio da área de explosão do Olho.
     * 7.5 = área de ~15x15. Mude para 5.0 para ~10x10.
     */
    private static final double RAIO_OLHO                = 7.5;
    /** Ticks de carregamento antes da explosão (3 seg = 60 ticks). */
    private static final int    OLHO_CARGA_TICKS         = 60;

    private static final long   CD_OLHO_MS               = 30_000L;
    private static final long   CD_JULGAMENTO_MS         = 30L * 60 * 1000;
    private static final int    JULGAMENTO_DURACAO_TICKS = 20 * 60 * 5;
    private static final double RAIO_JULGAMENTO          = 2000.0;

    // ── Estado ────────────────────────────────────────────────────────────────

    /** Task da animação do Olho ativo — impede double-cast. */
    private final Map<UUID, BukkitTask> olhoAtivoTask      = new HashMap<>();
    private final Map<UUID, Long>       cooldownOlho       = new HashMap<>();
    private final Map<UUID, BukkitTask> olhoNotifTask      = new HashMap<>();

    private final Map<UUID, Long>       cooldownJulgamento  = new HashMap<>();
    private final Map<UUID, BukkitTask> julgamentoNotifTask = new HashMap<>();
    /** Task periódica de direção (30s). */
    private final Map<UUID, BukkitTask> julgamentoScanTask  = new HashMap<>();
    /** Task periódica de Glowing (45s). */
    private final Map<UUID, BukkitTask> julgamentoGlowTask  = new HashMap<>();
    private final Map<UUID, BukkitTask> julgamentoTimerTask = new HashMap<>();

    public MaceTestemunha(JavaPlugin plugin) { super(plugin); }

    // ─────────────────────────────────────────────────────────────────────────
    // JuramentoBase
    // ─────────────────────────────────────────────────────────────────────────

    @Override public String getId()              { return "testemunha"; }
    @Override public String getNome()            { return "Juramento da Testemunha"; }
    @Override public String getComandoDeserdar() { return "deserdarJuramentoTestis"; }

    @Override
    public ItemStack criarMace() {
        ItemStack item = new ItemStack(Material.MACE);
        ItemMeta  meta = item.getItemMeta();

        meta.displayName(legacy("§4§lTestis Malleus"));
        meta.setCustomModelData(CUSTOM_MODEL);

        meta.lore(List.of(
                legacy(""),
                legacy("  §8§m                                    "),
                legacy(""),
                legacy("  §8✦ §7Inscrição:"),
                legacy("  §7\"A verdade sempre existiu."),
                legacy("   §7O problema é quem está disposto a ouvi-la.\""),
                legacy(""),
                legacy("  §8Uma relíquia ligada à memória da realidade."),
                legacy("  §8O Véu vê tudo. Mas nem tudo é lembrado."),
                legacy("  §8A Testemunha registra aquilo que outros"),
                legacy("  §8tentam esconder."),
                legacy(""),
                legacy("  §8§m                                    "),
                legacy(""),
                legacy("  §4§l⚡ §fPassivo §8§l— §7Marca do Véu"),
                legacy("  §8  On-hit: marca o alvo com partículas vermelhas"),
                legacy("  §8  e aplica Lentidão breve."),
                legacy(""),
                legacy("  §4§lF §8§l— §7Olho do Julgamento"),
                legacy("  §8  Invoca um Olho do Véu onde você está mirando."),
                legacy("  §8  Anel no chão delimita a área (~15 blocos)."),
                legacy("  §8  Após §c3 seg §8o olho explode: paralisia +"),
                legacy("  §8  visão distorcida em todos na área."),
                legacy("  §8  Cooldown: §c30 seg§8."),
                legacy(""),
                legacy("  §4§l⇧+F §8§l— §7Julgamento da Testemunha"),
                legacy("  §8  O olhar do Véu cobre §c2000 blocos §8por §c5 min§8."),
                legacy("  §8  Players são marcados com trilhas vermelhas"),
                legacy("  §8  e recebem Darkness periódico."),
                legacy("  §8  Cooldown: §c30 min§8."),
                legacy(""),
                legacy("  §8§m                                    "),
                legacy(""),
                legacy("  §8✦ §7Para deserdar: §c/deserdarJuramentoTestis"),
                legacy("  §8  A mace será lançada ao chão à sua frente."),
                legacy("")
        ));

        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
        meta.addEnchant(Enchantment.BREACH,     4, true);
        meta.addEnchant(Enchantment.DENSITY,    1, true);
        meta.addEnchant(Enchantment.WIND_BURST, 2, true);
        meta.addEnchant(Enchantment.UNBREAKING, 3, true);
        meta.addEnchant(Enchantment.MENDING,    1, true);
        meta.addEnchant(Enchantment.SMITE,      3, true);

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
                "§8§l[§5Véu§8§l] §7O Véu abriu os olhos. §4Uma Testemunha foi aceita§7."));
    }

    private void substituirMace(Player player) {
        ItemStack[] conteudo = player.getInventory().getContents();
        // 1) Remove duplicata deste juramento se existir
        for (int i = 0; i < conteudo.length; i++) {
            if (ehMaceDesteJuramento(conteudo[i])) player.getInventory().setItem(i, null);
        }
        ItemStack nova = criarMace();
        conteudo = player.getInventory().getContents();
        // 2) Substitui SOMENTE mace vanilla — nunca toca maces juradas
        for (int i = 0; i < conteudo.length; i++) {
            ItemStack slot = conteudo[i];
            if (slot == null || slot.getType() != Material.MACE) continue;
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
        UUID uid = player.getUniqueId();

        BukkitTask oa = olhoAtivoTask.remove(uid);
        if (oa != null) oa.cancel();

        encerrarJulgamento(player);

        cooldownOlho.remove(uid);
        cooldownJulgamento.remove(uid);

        BukkitTask ton = olhoNotifTask.remove(uid);
        if (ton != null) ton.cancel();
        BukkitTask tjn = julgamentoNotifTask.remove(uid);
        if (tjn != null) tjn.cancel();
        BukkitTask tgn = julgamentoGlowTask.remove(uid);
        if (tgn != null) tgn.cancel();

        player.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 100, 0, false, false));
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_DEATH, 0.6f, 0.6f);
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
                                Sound.ENTITY_ENDERMAN_AMBIENT, 0.7f, 0.35f);
                    }
                    case 2 -> {
                        spawnAnelDust(player.getLocation().add(0, 1.5, 0), player.getWorld(),
                                1.8, 32, Color.fromRGB(160, 0, 0), 1.5f);
                        player.playSound(player.getLocation(),
                                Sound.ENTITY_ENDERMAN_STARE, 0.9f, 0.5f);
                    }
                    case 5 -> {
                        player.showTitle(net.kyori.adventure.title.Title.title(
                                legacy("§4§lTestis Malleus"),
                                legacy("§7O Véu registrou seu olhar."),
                                net.kyori.adventure.title.Title.Times.times(
                                        Duration.ofMillis(200), Duration.ofMillis(2800),
                                        Duration.ofMillis(700))));
                        player.playSound(player.getLocation(),
                                Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 0.5f);
                        spawnAnelEndRod(player.getLocation().add(0, 1.5, 0),
                                player.getWorld(), 2.0, 40);
                    }
                    case 9 -> {
                        spawnAnelDust(player.getLocation().add(0, 1.5, 0), player.getWorld(),
                                2.5, 48, Color.fromRGB(180, 0, 0), 1.8f);
                        player.playSound(player.getLocation(),
                                Sound.BLOCK_BEACON_ACTIVATE, 0.6f, 0.4f);
                    }
                    case 13 -> {
                        player.showTitle(net.kyori.adventure.title.Title.title(
                                legacy(""),
                                legacy("§8\"Você aceitou o Juramento da Testemunha.\""),
                                net.kyori.adventure.title.Title.Times.times(
                                        Duration.ofMillis(300), Duration.ofMillis(2500),
                                        Duration.ofMillis(600))));
                        player.playSound(player.getLocation(),
                                Sound.ENTITY_ENDERMAN_HURT, 0.5f, 0.6f);
                    }
                    case 18 -> {
                        player.sendMessage(legacy(""));
                        player.sendMessage(legacy("        §4§l👁 JURADO DA TESTEMUNHA 👁"));
                        player.sendMessage(legacy(""));
                        player.sendMessage(legacy("  §8✦ §7\"A verdade sempre existiu."));
                        player.sendMessage(legacy("   §7O problema é quem está disposto a ouvi-la.\""));
                        player.sendMessage(legacy(""));
                        player.sendMessage(legacy("  §8O Véu registrou seu olhar."));
                        player.sendMessage(legacy(""));
                        spawnAnelEndRod(player.getLocation().add(0, 1.5, 0),
                                player.getWorld(), 1.5, 64);
                        player.playSound(player.getLocation(),
                                Sound.ENTITY_ENDERMAN_AMBIENT, 0.7f, 1.2f);
                        cancel();
                    }
                }
                fase++;
            }
        }.runTaskTimer(plugin, 0L, 8L);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Passivo — Marca do Véu (on-hit)
    // ─────────────────────────────────────────────────────────────────────────

    @EventHandler(priority = EventPriority.NORMAL)
    public void onHit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) return;
        if (!JuramentoManager.temJuramento(player, getId())) return;
        if (!ehMaceDesteJuramento(player.getInventory().getItemInMainHand())) return;
        if (!(event.getEntity() instanceof LivingEntity alvo)) return;
        if (alvo.equals(player)) return;

        Location cab  = alvo.getLocation().add(0, alvo.getHeight() * 0.85, 0);
        World    mundo = alvo.getWorld();

        mundo.spawnParticle(Particle.DUST, cab,
                14, 0.4, 0.25, 0.4, 0,
                new Particle.DustOptions(Color.fromRGB(200, 0, 0), 1.4f));
        mundo.spawnParticle(Particle.WITCH, cab,
                6, 0.25, 0.2, 0.25, 0.02);

        alvo.addPotionEffect(new PotionEffect(
                PotionEffectType.SLOWNESS, 30, 0, false, false, false));

        if (alvo instanceof Player afetado) {
            afetado.playSound(afetado.getLocation(),
                    Sound.ENTITY_ENDERMAN_STARE, 0.5f, 1.8f);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // F / SHIFT+F — roteador
    // ─────────────────────────────────────────────────────────────────────────

    @EventHandler(priority = EventPriority.HIGH)
    public void onSwapHand(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        if (!JuramentoManager.temJuramento(player, getId())) return;
        if (!ehMaceDesteJuramento(player.getInventory().getItemInMainHand())) return;
        event.setCancelled(true);

        if (player.isSneaking()) {
            handleJulgamento(player);
        } else {
            handleOlho(player);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // F — Olho do Julgamento (estilo Swain)
    // ─────────────────────────────────────────────────────────────────────────

    private void handleOlho(Player player) {
        UUID uid = player.getUniqueId();

        if (olhoAtivoTask.containsKey(uid)) {
            player.sendMessage(legacy("§8[Véu] §7O Olho ainda está aberto."));
            return;
        }

        long agora = System.currentTimeMillis();
        long resto  = CD_OLHO_MS - (agora - cooldownOlho.getOrDefault(uid, 0L));
        if (resto > 0) {
            player.sendMessage(legacy(String.format(
                    "§8[Véu] §7Olho em recarga: §c%.1fs§7.", resto / 1000.0)));
            return;
        }
        cooldownOlho.put(uid, agora);

        // ── Posição do Olho: bloco que o player está mirando (raycast) ─────────
        // getTargetBlock busca até 20 blocos de distância na mira do player
        org.bukkit.block.Block alvoBloco = player.getTargetBlock(null, 20);
        Location base;
        if (alvoBloco != null && alvoBloco.getType() != Material.AIR) {
            // Centro horizontal do bloco alvo — olho nasce exatamente onde mira
            base = alvoBloco.getLocation().clone().add(0.5, 0, 0.5);
        } else {
            // Fallback: projeta PROJ_OLHO_DIST blocos à frente horizontalmente
            Vector dirFlat = player.getEyeLocation().getDirection().clone();
            dirFlat.setY(0);
            if (dirFlat.lengthSquared() < 1e-6) dirFlat = new Vector(1, 0, 0);
            dirFlat.normalize().multiply(PROJ_OLHO_DIST);
            base = player.getLocation().clone().add(dirFlat);
            int gy = base.getWorld().getHighestBlockYAt(base);
            base.setY(gy);
        }

        // Olho flutua 6.5 blocos acima — alto para o anel de fogo no chão ficar livre
        final Location olhoPos = base.clone().add(0, 6.5, 0);
        // Anel de fogo rente ao chão do bloco alvo
        final Location chaoPos = base.clone().add(0, 1.05, 0); // +1 = topo do bloco, não dentro

        player.sendMessage(legacy("§8[Véu] §7O Olho do Véu se abre."));
        player.getWorld().playSound(olhoPos, Sound.ENTITY_ENDERMAN_AMBIENT, 1.0f, 0.45f);

        // ── Task de animação: gira o olho + pulsa anel no chão ────────────────
        BukkitTask animTask = new BukkitRunnable() {
            final Random rng = new Random();
            int tick = 0;

            @Override public void run() {
                World mundo = olhoPos.getWorld();

                if (tick >= OLHO_CARGA_TICKS) {
                    olhoAtivoTask.remove(uid);
                    explodir(player, olhoPos, chaoPos);
                    cancel();
                    return;
                }

                // ── Olho flutuante ────────────────────────────────────────────
                double yPulso  = olhoPos.getY() + Math.sin(tick * 0.22) * 0.15;
                Location centro = new Location(mundo,
                        olhoPos.getX(), yPulso, olhoPos.getZ());

                // Anel externo END_ROD girando
                int qtdExt = 22;
                for (int i = 0; i < qtdExt; i++) {
                    double ang = (2 * Math.PI / qtdExt) * i + tick * 0.20;
                    double r   = 1.0 + Math.sin(tick * 0.18) * 0.1;
                    mundo.spawnParticle(Particle.END_ROD,
                            centro.clone().add(Math.cos(ang) * r, 0, Math.sin(ang) * r),
                            1, 0, 0, 0, 0.0);
                }

                // Anel interno WITCH contra-girando
                for (int i = 0; i < 12; i++) {
                    double ang = (2 * Math.PI / 12) * i - tick * 0.14;
                    mundo.spawnParticle(Particle.WITCH,
                            centro.clone().add(Math.cos(ang) * 0.5, 0, Math.sin(ang) * 0.5),
                            1, 0.02, 0.02, 0.02, 0.0);
                }

                // Pupila vermelha pulsando
                float sz = 1.3f + (float) Math.sin(tick * 0.35) * 0.35f;
                mundo.spawnParticle(Particle.DUST, centro,
                        3, 0.06, 0.06, 0.06, 0,
                        new Particle.DustOptions(Color.fromRGB(160, 0, 0), sz));

                // ── Anel no chão — área de efeito ─────────────────────────────
                // Raio fixo desde o tick 1 — o jogador já vê o perigo imediatamente.
                // O anel pulsa levemente (±3%) para dar vida sem mudar o tamanho real.
                double progresso = (double) tick / OLHO_CARGA_TICKS;
                double pulso     = 1.0 + Math.sin(tick * 0.28) * 0.03;
                double raioChao  = RAIO_OLHO * pulso;

                // Anel de fogo no chão — sinaliza a área de perigo
                // Camada 1: FLAME rasante — chamas principais do anel (64 pontos)
                int qtdFlame = 64;
                for (int i = 0; i < qtdFlame; i++) {
                    double ang = (2 * Math.PI / qtdFlame) * i;
                    Location pf = chaoPos.clone().add(
                            Math.cos(ang) * raioChao, 0.0,
                            Math.sin(ang) * raioChao);
                    mundo.spawnParticle(Particle.FLAME, pf, 1, 0.05, 0.04, 0.05, 0.005);
                    if (i % 4 == 0) {
                        mundo.spawnParticle(Particle.FLAME, pf, 2, 0.04, 0.18, 0.04, 0.03);
                    }
                }

                // Camada 2: SOUL_FIRE_FLAME azul-arroxeado por dentro do anel
                int qtdSoul = 52;
                for (int i = 0; i < qtdSoul; i++) {
                    double ang = (2 * Math.PI / qtdSoul) * i + tick * 0.05;
                    double r   = raioChao - 0.45;
                    mundo.spawnParticle(Particle.SOUL_FIRE_FLAME,
                            chaoPos.clone().add(Math.cos(ang) * r, 0.0, Math.sin(ang) * r),
                            1, 0.03, 0.06, 0.03, 0.01);
                }

                // Camada 3: DUST vermelho escuro na borda interna — urgência crescente
                int vermelhoR = (int)(80 + 140 * progresso);
                float tamV    = 1.2f + (float) progresso * 0.9f;
                int qtdVerm   = 48;
                for (int i = 0; i < qtdVerm; i++) {
                    double ang = (2 * Math.PI / qtdVerm) * i - tick * 0.04;
                    double r   = raioChao - 0.9;
                    mundo.spawnParticle(Particle.DUST,
                            chaoPos.clone().add(Math.cos(ang) * r, 0.0, Math.sin(ang) * r),
                            1, 0, 0, 0, 0,
                            new Particle.DustOptions(Color.fromRGB(vermelhoR, 0, 0), tamV));
                }

                // Faíscas internas (aumentam no final — tensão máxima)
                int qtdFaisca = (int)(1 + 5 * progresso);
                for (int i = 0; i < qtdFaisca; i++) {
                    double ox = (rng.nextDouble() * 2 - 1) * RAIO_OLHO;
                    double oz = (rng.nextDouble() * 2 - 1) * RAIO_OLHO;
                    if (ox * ox + oz * oz > RAIO_OLHO * RAIO_OLHO) continue;
                    mundo.spawnParticle(Particle.SOUL_FIRE_FLAME,
                            chaoPos.clone().add(ox, 0.0, oz),
                            1, 0.02, 0.08, 0.02, 0.01);
                }

                // Som de "respiração" na metade
                if (tick == 30) {
                    mundo.playSound(olhoPos, Sound.BLOCK_PORTAL_TRAVEL, 0.25f, 2.0f);
                }
                // Alerta sonoro ao portador quando faltam 10 ticks
                if (tick == 50) {
                    Player p = Bukkit.getPlayer(uid);
                    if (p != null && p.isOnline()) {
                        p.playSound(olhoPos, Sound.BLOCK_NOTE_BLOCK_PLING, 0.8f, 1.8f);
                    }
                }

                tick++;
            }
        }.runTaskTimer(plugin, 0L, 1L);

        olhoAtivoTask.put(uid, animTask);

        // Notifica cooldown pronto
        BukkitTask notif = new BukkitRunnable() {
            @Override public void run() {
                olhoNotifTask.remove(uid);
                Player p = Bukkit.getPlayer(uid);
                if (p != null && p.isOnline()) {
                    p.sendMessage(legacy("§8[Véu] §4Olho do Julgamento §7pronto."));
                    p.playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_AMBIENT, 0.5f, 1.5f);
                }
            }
        }.runTaskLater(plugin, CD_OLHO_MS / 50L);
        olhoNotifTask.put(uid, notif);
    }

    /**
     * Explode o Olho: burst visual intenso + paralisia + Nausea
     * em todos os mobs e players dentro do raio.
     */
    private void explodir(Player portador, Location olhoPos, Location chaoPos) {
        World mundo = olhoPos.getWorld();

        // ── Burst de fechamento ───────────────────────────────────────────────
        mundo.spawnParticle(Particle.END_ROD,   olhoPos, 55, 1.5, 0.4, 1.5, 0.24);
        mundo.spawnParticle(Particle.WITCH,     olhoPos, 35, 1.1, 0.3, 1.1, 0.16);
        mundo.spawnParticle(Particle.DUST,      olhoPos, 28, 1.2, 0.3, 1.2, 0,
                new Particle.DustOptions(Color.fromRGB(210, 0, 0), 2.6f));

        // Flash no chão cobrindo toda a área
        mundo.spawnParticle(Particle.DUST, chaoPos, 70,
                RAIO_OLHO * 0.65, 0.08, RAIO_OLHO * 0.65, 0,
                new Particle.DustOptions(Color.fromRGB(230, 0, 0), 2.0f));

        mundo.playSound(olhoPos, Sound.ENTITY_ENDERMAN_HURT,    1.0f, 0.30f);
        mundo.playSound(olhoPos, Sound.BLOCK_BEACON_DEACTIVATE, 0.8f, 1.8f);
        mundo.playSound(olhoPos, Sound.ENTITY_GENERIC_EXPLODE,  0.4f, 1.6f);

        // ── Efeitos em área ───────────────────────────────────────────────────
        for (LivingEntity e : mundo.getNearbyLivingEntities(olhoPos, RAIO_OLHO)) {
            if (e.equals(portador)) continue;

            // Paralisia: Slowness 255 por 2 seg
            e.addPotionEffect(new PotionEffect(
                    PotionEffectType.SLOWNESS, 60, 254, false, false, false));
            // Blindness 3s — tela piscando
            e.addPotionEffect(new PotionEffect(
                    PotionEffectType.BLINDNESS, 60, 0, false, false, false));
            // Nausea 3s — visão distorcida junto
            e.addPotionEffect(new PotionEffect(
                    PotionEffectType.NAUSEA, 60, 0, false, false, false));

            // Partículas ao redor do corpo
            Location cab = e.getLocation().add(0, e.getHeight() * 0.75, 0);
            mundo.spawnParticle(Particle.DUST,    cab, 18, 0.45, 0.3, 0.45, 0,
                    new Particle.DustOptions(Color.fromRGB(210, 0, 0), 1.7f));
            mundo.spawnParticle(Particle.WITCH,   cab, 10, 0.35, 0.25, 0.35, 0.03);
            mundo.spawnParticle(Particle.END_ROD, cab,  6, 0.25, 0.15, 0.25, 0.02);

            if (e instanceof Player afetado) {
                afetado.sendMessage(legacy("§4§lVocê foi visto."));
                afetado.sendMessage(legacy("§7A verdade exige ser dita."));
                afetado.playSound(afetado.getLocation(),
                        Sound.ENTITY_ENDERMAN_STARE, 1.0f, 0.4f);
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // SHIFT+F — Julgamento da Testemunha
    // ─────────────────────────────────────────────────────────────────────────

    private void handleJulgamento(Player player) {
        UUID uid = player.getUniqueId();

        // Encerra se já ativo
        if (julgamentoScanTask.containsKey(uid)) {
            encerrarJulgamento(player);
            player.sendMessage(legacy("§8[Véu] §7Você fechou o Julgamento antes do tempo."));
            return;
        }

        long agora = System.currentTimeMillis();
        long resto  = CD_JULGAMENTO_MS - (agora - cooldownJulgamento.getOrDefault(uid, 0L));
        if (resto > 0) {
            player.sendMessage(legacy(String.format(
                    "§8[Véu] §7Julgamento em recarga: §c%dm %ds§7.",
                    resto / 60_000, (resto % 60_000) / 1000)));
            return;
        }
        cooldownJulgamento.put(uid, agora);
        ativarJulgamento(player);

        BukkitTask notif = new BukkitRunnable() {
            @Override public void run() {
                julgamentoNotifTask.remove(uid);
                Player p = Bukkit.getPlayer(uid);
                if (p != null && p.isOnline()) {
                    p.sendMessage(legacy("§8[Véu] §4Julgamento da Testemunha §7pronto."));
                    p.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.5f, 0.5f);
                }
            }
        }.runTaskLater(plugin, CD_JULGAMENTO_MS / 50L);
        julgamentoNotifTask.put(uid, notif);
    }

    private void ativarJulgamento(Player jurado) {
        UUID uid    = jurado.getUniqueId();
        World mundo = jurado.getWorld();
        Location orig = jurado.getLocation().clone();

        // Alerta global a todos no raio
        for (Player outro : Bukkit.getOnlinePlayers()) {
            if (outro.equals(jurado)) continue;
            if (!outro.getWorld().equals(mundo)) continue;
            if (orig.distance(outro.getLocation()) > RAIO_JULGAMENTO) continue;
            outro.sendMessage(legacy("§8§l[§5Véu§8§l] §4O Véu abriu os olhos."));
            outro.sendMessage(legacy("§7Uma Testemunha observa tudo que você faz."));
            outro.addPotionEffect(new PotionEffect(
                    PotionEffectType.DARKNESS, 40, 0, false, false, false));
            outro.playSound(outro.getLocation(),
                    Sound.ENTITY_ENDERMAN_STARE, 0.7f, 0.3f);
        }

        jurado.sendMessage(legacy(
                "§8[Véu] §4Julgamento da Testemunha §7ativado. §c5 minutos §7restantes."));
        jurado.playSound(jurado.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1.0f, 0.45f);
        jurado.getWorld().playSound(jurado.getLocation(),
                Sound.ENTITY_ENDERMAN_AMBIENT, 0.8f, 0.3f);
        spawnAnelEndRod(jurado.getLocation().add(0, 1.5, 0), jurado.getWorld(), 2.5, 48);
        spawnAnelDust(jurado.getLocation().add(0, 1.5, 0), jurado.getWorld(),
                1.8, 36, Color.fromRGB(180, 0, 0), 1.6f);

        // Direção: mostra trilha de 1 player aleatório a cada 30 seg (600 ticks)
        BukkitTask scanTask = new BukkitRunnable() {
            @Override public void run() {
                Player p = Bukkit.getPlayer(uid);
                if (p == null || !p.isOnline()
                        || !JuramentoManager.temJuramento(p, getId())
                        || !julgamentoScanTask.containsKey(uid)) {
                    cancel();
                    return;
                }
                mostrarDirecaoJulgamento(p);
            }
        }.runTaskTimer(plugin, 600L, 600L); // primeira vez após 30s, depois a cada 30s
        julgamentoScanTask.put(uid, scanTask);

        // Glowing: aplica Glowing (3s) em 1 player aleatório a cada 45 seg (900 ticks)
        BukkitTask glowTask = new BukkitRunnable() {
            @Override public void run() {
                Player p = Bukkit.getPlayer(uid);
                if (p == null || !p.isOnline()
                        || !JuramentoManager.temJuramento(p, getId())
                        || !julgamentoGlowTask.containsKey(uid)) {
                    cancel();
                    return;
                }
                aplicarGlowingAleatorio(p);
            }
        }.runTaskTimer(plugin, 900L, 900L); // primeira vez após 45s, depois a cada 45s
        julgamentoGlowTask.put(uid, glowTask);

        // Encerramento automático após 5 min
        BukkitTask timerTask = new BukkitRunnable() {
            @Override public void run() {
                Player p = Bukkit.getPlayer(uid);
                encerrarJulgamento(p != null ? p : jurado);
                if (p != null && p.isOnline()) {
                    p.sendMessage(legacy("§8[Véu] §7O Julgamento da Testemunha encerrou."));
                    p.playSound(p.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 0.8f, 0.5f);
                }
            }
        }.runTaskLater(plugin, JULGAMENTO_DURACAO_TICKS);
        julgamentoTimerTask.put(uid, timerTask);
    }

    /**
     * A cada 30 segundos: escolhe 1 player aleatório no raio e exibe
     * a trilha de direção por 3 segundos (re-renderiza a cada 10 ticks).
     */
    private void mostrarDirecaoJulgamento(Player jurado) {
        UUID uid   = jurado.getUniqueId();
        World mundo = jurado.getWorld();

        // Coleta todos os players válidos no raio
        List<Player> candidatos = new ArrayList<>();
        for (Player alvo : Bukkit.getOnlinePlayers()) {
            if (alvo.equals(jurado)) continue;
            if (!alvo.getWorld().equals(mundo)) continue;
            if (jurado.getLocation().distance(alvo.getLocation()) <= RAIO_JULGAMENTO) {
                candidatos.add(alvo);
            }
        }
        if (candidatos.isEmpty()) return;

        // Escolhe 1 aleatório e guarda o UUID para rastrear mesmo que saia do raio
        final UUID alvoId = candidatos.get(new Random().nextInt(candidatos.size())).getUniqueId();

        jurado.sendMessage(legacy("§8[Véu] §4» §7Direção detectada."));
        jurado.playSound(jurado.getLocation(), Sound.ENTITY_ENDERMAN_AMBIENT, 0.5f, 1.6f);

        // Renderiza a trilha por 3 segundos (6 pulsos a cada 10 ticks = 60 ticks total)
        new BukkitRunnable() {
            int pulso = 0;
            @Override public void run() {
                // Para se o julgamento foi encerrado ou o jurado saiu
                if (pulso >= 6 || !julgamentoScanTask.containsKey(uid)) {
                    cancel();
                    return;
                }
                Player j = Bukkit.getPlayer(uid);
                Player a = Bukkit.getPlayer(alvoId);
                if (j == null || !j.isOnline() || a == null || !a.isOnline()) {
                    cancel();
                    return;
                }

                Location origem  = j.getLocation().add(0, 1, 0);
                Location destino = a.getLocation().add(0, 1, 0);
                double dist      = origem.distance(destino);
                double distVis   = Math.min(dist, 25.0);
                Vector dir       = destino.toVector().subtract(origem.toVector());
                Vector unit      = dir.lengthSquared() > 1e-6 ? dir.normalize() : new Vector(1, 0, 0);

                // Trilha de DUST vermelho do jurado ao alvo
                for (double d = 3.0; d <= distVis; d += 1.6) {
                    mundo.spawnParticle(Particle.DUST,
                            origem.clone().add(unit.clone().multiply(d)),
                            2, 0.05, 0.05, 0.05, 0,
                            new Particle.DustOptions(Color.fromRGB(220, 0, 0), 1.8f));
                }

                // Marca o corpo do alvo — ele vê as partículas em volta
                mundo.spawnParticle(Particle.DUST,
                        a.getLocation().add(0, 1, 0),
                        14, 0.5, 0.6, 0.5, 0,
                        new Particle.DustOptions(Color.fromRGB(220, 0, 0), 1.6f));

                pulso++;
            }
        }.runTaskTimer(plugin, 0L, 10L); // 10 ticks entre cada pulso × 6 = 3 seg
    }

    /**
     * A cada 45 segundos: escolhe 1 player aleatório no raio e aplica
     * Glowing por 3 segundos — visível através de paredes para o jurado.
     */
    private void aplicarGlowingAleatorio(Player jurado) {
        Location origem = jurado.getLocation();
        World    mundo  = jurado.getWorld();

        List<Player> candidatos = new ArrayList<>();
        for (Player alvo : Bukkit.getOnlinePlayers()) {
            if (alvo.equals(jurado)) continue;
            if (!alvo.getWorld().equals(mundo)) continue;
            if (origem.distance(alvo.getLocation()) <= RAIO_JULGAMENTO) {
                candidatos.add(alvo);
            }
        }
        if (candidatos.isEmpty()) return;

        Player alvo = candidatos.get(new Random().nextInt(candidatos.size()));

        // Glowing 3 seg (60 ticks) — visível através de paredes
        alvo.addPotionEffect(new PotionEffect(
                PotionEffectType.GLOWING, 60, 0, false, false));

        // Darkness 1s no alvo — sente que foi detectado
        alvo.addPotionEffect(new PotionEffect(
                PotionEffectType.DARKNESS, 30, 0, false, false, false));
        alvo.sendMessage(legacy("§4§lO Véu revelou sua presença."));
        alvo.playSound(alvo.getLocation(), Sound.ENTITY_ENDERMAN_STARE, 0.8f, 0.4f);

        jurado.sendMessage(legacy("§8[Véu] §4» §7O olhar do Véu revelou alguém."));
        jurado.playSound(jurado.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.5f, 1.8f);
    }

    private void encerrarJulgamento(Player jurado) {
        if (jurado == null) return;
        UUID uid = jurado.getUniqueId();
        BukkitTask scan = julgamentoScanTask.remove(uid);
        if (scan != null) scan.cancel();
        BukkitTask glow = julgamentoGlowTask.remove(uid);
        if (glow != null) glow.cancel();
        BukkitTask timer = julgamentoTimerTask.remove(uid);
        if (timer != null) timer.cancel();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // CooldownResettable
    // ─────────────────────────────────────────────────────────────────────────

    @Override
    public void resetarCooldowns(Player player) {
        UUID uid = player.getUniqueId();
        cooldownOlho.remove(uid);
        cooldownJulgamento.remove(uid);
        BukkitTask to = olhoNotifTask.remove(uid);
        if (to != null) to.cancel();
        BukkitTask tj = julgamentoNotifTask.remove(uid);
        if (tj != null) tj.cancel();
        player.sendMessage(legacy("§8[Véu] §4Olho do Julgamento §7pronto."));
        player.sendMessage(legacy("§8[Véu] §4Julgamento da Testemunha §7pronto."));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Helpers visuais
    // ─────────────────────────────────────────────────────────────────────────

    private void spawnAnelDust(Location centro, World mundo,
                               double raio, int qtd, Color cor, float tamanho) {
        for (int i = 0; i < qtd; i++) {
            double a = (2 * Math.PI / qtd) * i;
            mundo.spawnParticle(Particle.DUST,
                    centro.clone().add(Math.cos(a) * raio, 0, Math.sin(a) * raio),
                    1, 0, 0, 0, 0,
                    new Particle.DustOptions(cor, tamanho));
        }
    }

    private void spawnAnelEndRod(Location centro, World mundo, double raio, int qtd) {
        for (int i = 0; i < qtd; i++) {
            double a = (2 * Math.PI / qtd) * i;
            mundo.spawnParticle(Particle.END_ROD,
                    centro.clone().add(Math.cos(a) * raio, 0, Math.sin(a) * raio),
                    1, 0, 0.08, 0, 0.01);
        }
    }

    private Component legacy(String s) {
        return LegacyComponentSerializer.legacySection()
                .deserialize(s).decoration(TextDecoration.ITALIC, false);
    }
}