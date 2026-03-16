package com.player.veumort.item.juramentos;

import com.player.veumort.efeitos.EfeitoTemor;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.enchantments.Enchantment;

import java.time.Duration;
import java.util.*;

/**
 * ══════════════════════════════════════════════════════
 *  TRANSITUS MALLEUS — Mace da Travessia
 * ══════════════════════════════════════════════════════
 *
 *  Passivo on-hit : Vislumbre do Véu (15 seg cooldown por alvo)
 *  F              : Abre menu de direção da Travessia (30 min cooldown)
 *
 *  Farlands: 20050 blocos em qualquer direção, altura 400.
 *  Duração máxima na Farland: 30 minutos — após isso, retorno forçado.
 *  BossBar de tempo restante visível só para o portador.
 *  Fantasmas na origem = ArmorStand invisível + cabeça do player.
 *  Primeiro dano de queda após teleporte é cancelado.
 */
public class MaceTravessia extends JuramentoBase implements CommandExecutor, CooldownResettable {

    // ── Constantes ────────────────────────────────────────────────────────────
    public  static final int    CUSTOM_MODEL       = 8002;
    private static final long   CD_TRAVESSIA_MS    = 30L * 60 * 1000;  // 30 min
    private static final long   CD_VISLUMBRE_MS    = 15_000L;           // 15 seg por alvo
    private static final long   MAX_FARLAND_TICKS  = 20L * 60 * 30;    // 30 min em ticks
    private static final double RAIO_VISLUMBRE     = 5.0;
    private static final double RAIO_GRUPO         = 6.0;
    private static final int    FARLANDS_DIST      = 20050;
    private static final int    FARLANDS_Y         = 400;

    // ── Enum de direção ───────────────────────────────────────────────────────
    public enum Direcao {
        NORTE("Norte",  0,            -FARLANDS_DIST),
        SUL  ("Sul",    0,             FARLANDS_DIST),
        LESTE("Leste",  FARLANDS_DIST, 0),
        OESTE("Oeste", -FARLANDS_DIST, 0);

        final String nome;
        final int dx, dz;
        Direcao(String nome, int dx, int dz) { this.nome = nome; this.dx = dx; this.dz = dz; }

        public static Direcao fromString(String s) {
            for (Direcao d : values()) if (d.name().equalsIgnoreCase(s)) return d;
            return null;
        }
    }

    // ── Estado ────────────────────────────────────────────────────────────────
    private final Map<UUID, Long>       cooldownTravessia  = new HashMap<>();
    /** Cooldown do Vislumbre por (atacante, alvo). */
    private final Map<String, Long>     cooldownVislumbre  = new HashMap<>();
    /**
     * Portadores cujo Vislumbre está ATUALMENTE em cooldown global.
     * Evita re-trigger no mesmo frame e guarda a task de notificação.
     */
    private final Map<UUID, BukkitTask> vislumbreNotifTask = new HashMap<>();
    /** Task de notificação de cooldown da Travessia (F) pronto. */
    private final Map<UUID, BukkitTask> travessiaNotifTask = new HashMap<>();
    /** Referência direta ao ArmorStand do eco — evita busca por UUID nos worlds. */
    private final Map<UUID, ArmorStand>  fantasmasOrigem    = new HashMap<>();
    /** UUIDs das entidades ArmorStand criadas — para remoção garantida mesmo se isValid() falhar. */
    private final Set<UUID>              standsAtivos       = new HashSet<>();
    private final Map<UUID, Location>   locaisOrigem       = new HashMap<>();
    private final Map<UUID, List<UUID>> grupoTravessia     = new HashMap<>();
    private final Map<UUID, UUID>       membroParaJurado   = new HashMap<>();
    private final Set<UUID>             imunidadeQueda     = new HashSet<>();

    /** BossBar de tempo por jurado (UUID jurado -> BossBar). */
    private final Map<UUID, BossBar>    bossBars           = new HashMap<>();
    /** Task de countdown da bossbar por jurado. */
    private final Map<UUID, BukkitTask> bossBarTasks       = new HashMap<>();
    /** Task de retorno forçado por jurado. */
    private final Map<UUID, BukkitTask> retornoForcadoTasks = new HashMap<>();

    public MaceTravessia(JavaPlugin plugin) { super(plugin); }

    // ─────────────────────────────────────────────────────────────────────────
    // JuramentoBase
    // ─────────────────────────────────────────────────────────────────────────

    @Override public String getId()   { return "travessia"; }
    @Override public String getNome() { return "Juramento da Travessia"; }

    /** Comando que o portador usa para abrir mão deste juramento. */
    @Override
    public String getComandoDeserdar() { return "deserdarJuramentoTransitus"; }

    @Override
    public ItemStack criarMace() {
        ItemStack item = new ItemStack(Material.MACE);
        ItemMeta  meta = item.getItemMeta();

        meta.displayName(legacy("§5§lTransitus Malleus"));
        meta.setCustomModelData(CUSTOM_MODEL);

        meta.lore(List.of(
                legacy(""),
                legacy("  §8§m                                    "),
                legacy(""),
                legacy("  §8✦ §7Inscrição:"),
                legacy("  §7\"Aqueles que caminharam além do mundo"),
                legacy("   §7aprendem que distância é apenas ilusão.\""),
                legacy(""),
                legacy("  §8Um fragmento que o Véu não conseguiu apagar."),
                legacy("  §8A arma recorda aquilo que o mundo esqueceu."),
                legacy("  §8Aquele que a carrega não pertence mais"),
                legacy("  §8inteiramente a este lado do Véu."),
                legacy(""),
                legacy("  §8§m                                    "),
                legacy(""),
                legacy("  §5§l⚡ §fPassivo §8§l— §7Vislumbre do Véu"),
                legacy("  §8  Ao acertar, aplica Temor em área no alvo."),
                legacy("  §8  Spawn de partículas PORTAL ao redor do alvo."),
                legacy("  §8  O grito do Enderman ecoa na posição do golpe."),
                legacy("  §8  Cooldown: §d15 seg §8por alvo."),
                legacy(""),
                legacy("  §5§lF §8§l— §7Escolher direção e iniciar Travessia"),
                legacy("  §8  Teleporta você e players próximos (raio 6) para"),
                legacy("  §8  as Farlands (±20050 blocos, y=400). Dura §d30 min§8."),
                legacy("  §8  Pressione F novamente para encerrar."),
                legacy("  §8  Cooldown: §d30 min§8."),
                legacy(""),
                legacy("  §8§m                                    "),
                legacy(""),
                legacy("  §8✦ §7Para deserdar: §d/deserdarJuramentoTransitus"),
                legacy("  §8  A mace será lançada ao chão à sua frente."),
                legacy("")
        ));

        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
        meta.addEnchant(Enchantment.BREACH,     4, true);
        meta.addEnchant(Enchantment.DENSITY,    1, true);
        meta.addEnchant(Enchantment.WIND_BURST, 2, true);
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
        // ── Remove mace antiga se existir, depois dá a nova ──────────────────
        substituirMace(player);
        animacaoAceitacao(player);
        Bukkit.broadcast(legacy(
                "§8§l[§5Véu§8§l] §7Um Juramento foi aceito. " +
                        "§5O Horizonte reconheceu um novo Jurado da Travessia§7."));
    }

    /**
     * Remove qualquer Transitus Malleus que o player já possua antes de dar uma nova.
     * Assim a mace é substituída, não acumulada.
     */
    private void substituirMace(Player player) {
        ItemStack[] conteudo = player.getInventory().getContents();

        // 1) Remove qualquer Transitus Malleus duplicada que já exista
        for (int i = 0; i < conteudo.length; i++) {
            if (ehMaceDesteJuramento(conteudo[i])) {
                player.getInventory().setItem(i, null);
            }
        }

        ItemStack novaMace = criarMace();

        // 2) Se houver uma mace VANILLA (sem CustomModelData de juramento) no inventário, substitui
        conteudo = player.getInventory().getContents(); // atualiza após remoção
        for (int i = 0; i < conteudo.length; i++) {
            ItemStack slot = conteudo[i];
            if (slot == null || slot.getType() != Material.MACE) continue;
            // Ignora maces juradas de qualquer juramento (têm CustomModelData)
            org.bukkit.inventory.meta.ItemMeta slotMeta = slot.getItemMeta();
            if (slotMeta != null && slotMeta.hasCustomModelData()) continue;
            player.getInventory().setItem(i, novaMace);
            return;
        }

        // 3) Sem mace no inventário — adiciona normalmente
        player.getInventory().addItem(novaMace);
    }

    @Override
    public void aoQuebrar(Player player) {
        cancelarTravessia(player);
        removerBossBar(player);
        cooldownTravessia.remove(player.getUniqueId());
        imunidadeQueda.remove(player.getUniqueId());
        player.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 100, 0, false, false));
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_WITHER_AMBIENT, 0.6f, 0.3f);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Animação de aceitação
    // ─────────────────────────────────────────────────────────────────────────

    private void animacaoAceitacao(Player player) {
        World mundo = player.getWorld();

        // ── Ciclo noite → amanhecer rápido ───────────────────────────────────
        // Guarda o tempo atual para restaurar depois
        final long tempoOriginal = mundo.getFullTime();
        mundo.setTime(13000); // anoitece imediatamente

        // Amanhecer gradual: vai de 13000 até 24000 (equivale a 0) em ~3 segundos
        new BukkitRunnable() {
            long tempo = 13000;
            @Override public void run() {
                if (!player.isOnline()) { cancel(); return; }
                tempo += 250; // avança 250 ticks por execução
                mundo.setTime(tempo % 24000);
                if (tempo >= 13000 + 11000) { // chegou ao amanhecer (~24000)
                    mundo.setTime(1000);       // fixa no início do dia
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 10L, 2L); // começa após 0.5s, avança a cada 2 ticks

        // ── Animação de aceitação ─────────────────────────────────────────────
        new BukkitRunnable() {
            int fase = 0;
            @Override public void run() {
                if (!player.isOnline()) { cancel(); return; }
                switch (fase) {
                    case 0 -> {
                        player.addPotionEffect(
                                new PotionEffect(PotionEffectType.DARKNESS, 80, 0, false, false, false));
                        player.playSound(player.getLocation(), Sound.BLOCK_PORTAL_TRIGGER, 0.5f, 0.35f);
                    }
                    case 2 -> {
                        spawnAnel(player, 1.8, 40, Particle.PORTAL);
                        player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.7f, 0.5f);
                    }
                    case 5 -> {
                        player.showTitle(net.kyori.adventure.title.Title.title(
                                legacy("§5§lTransitus Malleus"),
                                legacy("§7O Horizonte reconheceu sua essência."),
                                net.kyori.adventure.title.Title.Times.times(
                                        Duration.ofMillis(200), Duration.ofMillis(2800), Duration.ofMillis(700))));
                        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 0.75f);
                        spawnAnel(player, 2.2, 50, Particle.REVERSE_PORTAL);
                    }
                    case 9 -> {
                        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 0.85f);
                        spawnVertical(player);
                    }
                    case 13 -> {
                        player.showTitle(net.kyori.adventure.title.Title.title(
                                legacy(""),
                                legacy("§8\"Você aceitou o Juramento da Travessia.\""),
                                net.kyori.adventure.title.Title.Times.times(
                                        Duration.ofMillis(300), Duration.ofMillis(2500), Duration.ofMillis(600))));
                        player.playSound(player.getLocation(), Sound.BLOCK_PORTAL_AMBIENT, 0.4f, 1.2f);
                    }
                    case 18 -> {
                        player.sendMessage(legacy(""));
                        player.sendMessage(legacy("        §5§l✦ JURADO DA TRAVESSIA ✦"));
                        player.sendMessage(legacy(""));
                        player.sendMessage(legacy("  §8✦ §7Inscrição:"));
                        player.sendMessage(legacy("  §7\"Aqueles que caminharam além do mundo"));
                        player.sendMessage(legacy("   §7aprendem que distância é apenas ilusão.\""));
                        player.sendMessage(legacy(""));
                        player.sendMessage(legacy("  §8O Véu registrou sua essência."));
                        player.sendMessage(legacy(""));
                        spawnAnel(player, 1.5, 60, Particle.PORTAL);
                        player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_DEATH, 0.4f, 1.8f);
                        cancel();
                    }
                }
                fase++;
            }
        }.runTaskTimer(plugin, 0L, 8L);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Eventos de input
    // ─────────────────────────────────────────────────────────────────────────

    /** F → abre menu de direção (ou encerra Travessia em curso). */
    @EventHandler(priority = EventPriority.HIGH)
    public void onSwapHand(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        if (!JuramentoManager.temJuramento(player, getId())) return;
        if (!ehMaceDesteJuramento(player.getInventory().getItemInMainHand())) return;
        event.setCancelled(true);

        // Se já está em Travessia → encerrar
        if (fantasmasOrigem.containsKey(player.getUniqueId())) {
            encerrarTravessia(player);
            return;
        }

        // Verifica cooldown antes de mostrar o menu
        long agora = System.currentTimeMillis();
        long resto = CD_TRAVESSIA_MS - (agora - cooldownTravessia.getOrDefault(player.getUniqueId(), 0L));
        if (resto > 0) {
            player.sendMessage(legacy(String.format(
                    "§8[Véu] §7Travessia em recarga: §d%dm %ds§7.",
                    resto / 60_000, (resto % 60_000) / 1000)));
            return;
        }

        abrirMenuDirecao(player);
    }

    /** Passivo: Vislumbre do Véu em todo golpe, com cooldown de 15 seg por portador. */
    @EventHandler(priority = EventPriority.NORMAL)
    public void onHit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) return;
        if (!JuramentoManager.temJuramento(player, getId())) return;
        if (!ehMaceDesteJuramento(player.getInventory().getItemInMainHand())) return;
        if (!(event.getEntity() instanceof LivingEntity alvo)) return;

        UUID portadorId = player.getUniqueId();

        // Cooldown global por portador — bloqueia re-trigger no mesmo frame e durante CD
        if (vislumbreNotifTask.containsKey(portadorId)) return;

        cooldownVislumbre.put(portadorId + ":" + alvo.getUniqueId(), System.currentTimeMillis());
        dispararVislumbre(player, alvo);

        // Agenda notificação de cooldown pronto
        long ticks = CD_VISLUMBRE_MS / 50L;
        BukkitTask task = new org.bukkit.scheduler.BukkitRunnable() {
            @Override public void run() {
                vislumbreNotifTask.remove(portadorId);
                Player p = Bukkit.getPlayer(portadorId);
                if (p != null && p.isOnline()) {
                    p.sendMessage(legacy("§8[Véu] §5Vislumbre §7pronto."));
                    p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.6f, 1.4f);
                }
            }
        }.runTaskLater(plugin, ticks);
        vislumbreNotifTask.put(portadorId, task);
    }

    /** Cancela o primeiro dano de queda após teleporte. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onFallDamage(EntityDamageEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.FALL) return;
        if (!(event.getEntity() instanceof Player player)) return;
        if (!imunidadeQueda.remove(player.getUniqueId())) return;
        event.setCancelled(true);
    }

    /**
     * Clique direito no ArmorStand (eco) → retorna membro ou colapsa Travessia.
     * Usar clique direito pois ArmorStands com setInvulnerable(false) ainda
     * são difíceis de acertar com ataque direto em Paper 1.21+.
     */
    @EventHandler(priority = EventPriority.NORMAL)
    public void onInteractFantasma(PlayerInteractAtEntityEvent event) {
        if (!(event.getRightClicked() instanceof ArmorStand stand)) return;
        UUID membroId = getMembroPorFantasma(stand);
        if (membroId == null) return;
        event.setCancelled(true);
        UUID juradoId = membroParaJurado.get(membroId);
        if (juradoId == null) return;
        if (membroId.equals(juradoId)) {
            Player jurado = Bukkit.getPlayer(juradoId);
            if (jurado != null) {
                Bukkit.broadcast(legacy("§8§l[§5Véu§8§l] §7O Jurado falhou. §5A Travessia colapsou§8."));
                cancelarTravessia(jurado);
            }
        } else {
            retonarMembro(membroId);
        }
    }

    /** Dano ao ArmorStand também aciona (fallback para hit direto). */
    @EventHandler(priority = EventPriority.NORMAL)
    public void onFantasmaDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof ArmorStand stand)) return;
        UUID membroId = getMembroPorFantasma(stand);
        if (membroId == null) return;
        event.setCancelled(true);
        UUID juradoId = membroParaJurado.get(membroId);
        if (juradoId == null) return;
        if (membroId.equals(juradoId)) {
            Player jurado = Bukkit.getPlayer(juradoId);
            if (jurado != null) {
                Bukkit.broadcast(legacy("§8§l[§5Véu§8§l] §7O Jurado falhou. §5A Travessia colapsou§8."));
                cancelarTravessia(jurado);
            }
        } else {
            retonarMembro(membroId);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Menu de direção
    // ─────────────────────────────────────────────────────────────────────────

    private void abrirMenuDirecao(Player player) {
        player.sendMessage(legacy(""));
        player.sendMessage(legacy("  §5§l✦ §fEscolha a direção da Travessia §5§l✦"));
        player.sendMessage(legacy("  §8Onde o Véu deve se dobrar?"));
        player.sendMessage(legacy(""));

        for (Direcao d : Direcao.values()) {
            Component opcao = Component.text("  [ " + d.nome.toUpperCase() + " ]  ")
                    .color(NamedTextColor.DARK_PURPLE)
                    .decorate(TextDecoration.BOLD)
                    .clickEvent(ClickEvent.runCommand("/travessiadir " + d.name().toLowerCase()))
                    .hoverEvent(HoverEvent.showText(
                            legacy("§7Atravessar para as Farlands do §d" + d.nome + "§7.\n" +
                                    "§8Coordenada: " + (d.dx != 0 ? "X=" + d.dx : "Z=" + d.dz))));
            player.sendMessage(opcao);
        }

        player.sendMessage(legacy(""));
        player.playSound(player.getLocation(), Sound.BLOCK_PORTAL_AMBIENT, 0.5f, 1.3f);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Comando interno /travessiadir <direcao>
    // ─────────────────────────────────────────────────────────────────────────

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!cmd.getName().equalsIgnoreCase("travessiadir")) return false;
        if (!(sender instanceof Player player)) return true;
        if (!JuramentoManager.temJuramento(player, getId())) return true;
        if (args.length < 1) return true;

        Direcao dir = Direcao.fromString(args[0]);
        if (dir == null) {
            player.sendMessage(legacy("§cDireção inválida."));
            return true;
        }

        // Verifica cooldown novamente (segurança)
        long agora = System.currentTimeMillis();
        long resto = CD_TRAVESSIA_MS - (agora - cooldownTravessia.getOrDefault(player.getUniqueId(), 0L));
        if (resto > 0) {
            player.sendMessage(legacy(String.format(
                    "§8[Véu] §7Travessia em recarga: §d%dm %ds§7.",
                    resto / 60_000, (resto % 60_000) / 1000)));
            return true;
        }

        cooldownTravessia.put(player.getUniqueId(), agora);
        iniciarTravessia(player, dir);

        // Notifica quando a Travessia estiver pronta novamente
        UUID uid = player.getUniqueId();
        BukkitTask notifTask = new org.bukkit.scheduler.BukkitRunnable() {
            @Override public void run() {
                travessiaNotifTask.remove(uid);
                Player p = Bukkit.getPlayer(uid);
                if (p != null && p.isOnline()) {
                    p.sendMessage(legacy("§8[Véu] §5Travessia §7pronta."));
                    p.playSound(p.getLocation(), Sound.BLOCK_PORTAL_AMBIENT, 0.6f, 1.3f);
                }
            }
        }.runTaskLater(plugin, CD_TRAVESSIA_MS / 50L);
        travessiaNotifTask.put(uid, notifTask);
        return true;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Vislumbre do Véu
    // ─────────────────────────────────────────────────────────────────────────

    private void dispararVislumbre(Player player, LivingEntity alvo) {
        EfeitoTemor.aplicarEmArea(plugin, player, alvo, RAIO_VISLUMBRE);
        alvo.getWorld().spawnParticle(Particle.PORTAL,
                alvo.getLocation().add(0, 1, 0), 50, 0.5, 0.5, 0.5, 0.3);
        alvo.getWorld().playSound(alvo.getLocation(),
                Sound.ENTITY_ENDERMAN_SCREAM, 1f, 0.4f);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Travessia
    // ─────────────────────────────────────────────────────────────────────────

    private void iniciarTravessia(Player player, Direcao dir) {
        World    mundo  = player.getWorld();
        Location origem = player.getLocation().clone();

        Location destino = new Location(mundo,
                dir.dx != 0 ? dir.dx : origem.getX(),
                FARLANDS_Y,
                dir.dz != 0 ? dir.dz : origem.getZ(),
                origem.getYaw(), origem.getPitch());

        // Monta grupo
        List<Player> grupo = new ArrayList<>();
        grupo.add(player);
        mundo.getNearbyEntities(origem, RAIO_GRUPO, RAIO_GRUPO, RAIO_GRUPO).forEach(e -> {
            if (e instanceof Player p && !p.equals(player)) grupo.add(p);
        });

        List<UUID> uids = grupo.stream().map(Entity::getUniqueId).toList();
        grupoTravessia.put(player.getUniqueId(), new ArrayList<>(uids));
        uids.forEach(uid -> membroParaJurado.put(uid, player.getUniqueId()));

        Bukkit.broadcast(legacy("§8§l[§5Véu§8§l] §7O Véu se dobrou para uma §5Travessia §7em direção ao §d" + dir.nome + "§7."));

        // Cria fantasmas na posição individual de cada membro + efeito de saída
        for (Player m : grupo) {
            // Cada membro retorna para SUA posição original, não a do jurado
            Location posicaoMembro = m.getUniqueId().equals(player.getUniqueId())
                    ? origem.clone()
                    : m.getLocation().clone();
            locaisOrigem.put(m.getUniqueId(), posicaoMembro);
            boolean ehJurado = m.equals(player);
            // ArmorStand spawn na posição individual do membro
            fantasmasOrigem.put(m.getUniqueId(), criarFantasmaHead(posicaoMembro, m, ehJurado));

            m.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 50, 0, false, false, false));
            m.playSound(m.getLocation(), Sound.BLOCK_PORTAL_TRIGGER, 1f, 0.5f);
            m.getWorld().spawnParticle(Particle.REVERSE_PORTAL,
                    m.getLocation().add(0, 1, 0), 60, 0.5, 1.0, 0.5, 0.2);
        }

        // Partículas de área mostrando o raio de captura do grupo
        iniciarParticulasArea(origem, player.getUniqueId());

        // Teleporte com delay
        new BukkitRunnable() {
            @Override public void run() {
                for (Player m : grupo) {
                    if (!m.isOnline()) continue;

                    imunidadeQueda.add(m.getUniqueId());

                    m.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA,  100, 0));
                    m.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 80, 0));

                    if (m.equals(player)) {
                        m.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 100, 0));
                        m.showTitle(net.kyori.adventure.title.Title.title(
                                legacy("§5§l✦"),
                                legacy("§7Você rasgou o Véu §8— §7Farlands do §d" + dir.nome),
                                net.kyori.adventure.title.Title.Times.times(
                                        Duration.ofMillis(50), Duration.ofMillis(800), Duration.ofMillis(200))));
                    }

                    m.teleport(destino);
                    m.playSound(destino, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 0.3f);
                    m.getWorld().spawnParticle(Particle.PORTAL,
                            destino.clone().add(0, 1, 0), 80, 1.0, 1.0, 1.0, 0.3);
                    m.sendMessage(legacy(
                            "§8[Véu] §7Você está nas §5Farlands do " + dir.nome +
                                    "§7. §5Pressione F para retornar§7."));
                }
                iniciarParticulasPortal(origem, player.getUniqueId());

                // ── BossBar de contagem regressiva (30 min) — só pro jurado ──
                iniciarBossBar(player);

                // ── Retorno forçado após 30 min ────────────────────────────
                BukkitTask retornoTask = new BukkitRunnable() {
                    @Override public void run() {
                        if (!grupoTravessia.containsKey(player.getUniqueId())) return; // já encerrou
                        Bukkit.broadcast(legacy(
                                "§8§l[§5Véu§8§l] §7O tempo nas Farlands esgotou. §5O Véu puxou todos de volta§8."));
                        cancelarTravessia(player);
                    }
                }.runTaskLater(plugin, MAX_FARLAND_TICKS);
                retornoForcadoTasks.put(player.getUniqueId(), retornoTask);
            }
        }.runTaskLater(plugin, 25L);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // BossBar de tempo restante
    // ─────────────────────────────────────────────────────────────────────────

    private void iniciarBossBar(Player jurado) {
        removerBossBar(jurado); // limpa qualquer bossbar anterior

        BossBar bar = BossBar.bossBar(
                legacy("§5Travessia §8— §d30:00 §8restantes"),
                1.0f,
                BossBar.Color.PURPLE,
                BossBar.Overlay.NOTCHED_10
        );
        jurado.showBossBar(bar);
        bossBars.put(jurado.getUniqueId(), bar);

        final long[] ticksRestantes = { MAX_FARLAND_TICKS };

        BukkitTask tarefa = new BukkitRunnable() {
            @Override public void run() {
                if (!jurado.isOnline() || !bossBars.containsKey(jurado.getUniqueId())) {
                    cancel(); return;
                }
                ticksRestantes[0] -= 20L; // atualiza a cada segundo (20 ticks)
                if (ticksRestantes[0] <= 0) { cancel(); return; }

                long segundosTotal = ticksRestantes[0] / 20;
                long min = segundosTotal / 60;
                long seg = segundosTotal % 60;

                float progresso = (float) ticksRestantes[0] / (float) MAX_FARLAND_TICKS;
                bar.progress(Math.max(0f, Math.min(1f, progresso)));
                bar.name(legacy(String.format("§5Travessia §8— §d%02d:%02d §8restantes", min, seg)));
            }
        }.runTaskTimer(plugin, 20L, 20L);
        bossBarTasks.put(jurado.getUniqueId(), tarefa);
    }

    private void removerBossBar(Player jurado) {
        BukkitTask t = bossBarTasks.remove(jurado.getUniqueId());
        if (t != null) t.cancel();

        BukkitTask r = retornoForcadoTasks.remove(jurado.getUniqueId());
        if (r != null) r.cancel();

        BossBar bar = bossBars.remove(jurado.getUniqueId());
        if (bar != null && jurado.isOnline()) jurado.hideBossBar(bar);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Encerrar / cancelar
    // ─────────────────────────────────────────────────────────────────────────

    private void encerrarTravessia(Player jurado) {
        List<UUID> grupo = grupoTravessia.remove(jurado.getUniqueId());
        if (grupo != null) grupo.forEach(this::retonarMembro);
        // Limpa entries residuais do jurado mesmo se grupo já foi removido
        limparEstadoJurado(jurado.getUniqueId());
        removerBossBar(jurado);
        Bukkit.broadcast(legacy("§8§l[§5Véu§8§l] §7O Jurado encerrou a Travessia. O Véu se fechou."));
    }

    public void cancelarTravessia(Player jurado) {
        List<UUID> grupo = grupoTravessia.remove(jurado.getUniqueId());
        if (grupo != null) grupo.forEach(this::retonarMembro);
        // Limpa entries residuais do jurado mesmo se grupo já foi removido
        limparEstadoJurado(jurado.getUniqueId());
        removerBossBar(jurado);
    }

    /**
     * Remove forçadamente qualquer ArmorStand, locaisOrigem e membroParaJurado
     * associados ao jurado — garante limpeza mesmo em casos de estado inconsistente.
     */
    private void limparEstadoJurado(UUID juradoId) {
        // Remove stand do próprio jurado se ainda existir
        ArmorStand stand = fantasmasOrigem.remove(juradoId);
        if (stand != null) removerFantasmaDirecto(stand);
        locaisOrigem.remove(juradoId);
        membroParaJurado.remove(juradoId);

        // Remove qualquer outro membro que referencie este jurado mas ainda esteja no mapa
        List<UUID> residuais = membroParaJurado.entrySet().stream()
                .filter(e -> e.getValue().equals(juradoId))
                .map(Map.Entry::getKey)
                .toList();
        for (UUID uid : residuais) {
            ArmorStand s = fantasmasOrigem.remove(uid);
            if (s != null) removerFantasmaDirecto(s);
            locaisOrigem.remove(uid);
            membroParaJurado.remove(uid);
        }

        // Varredura final: remove do mundo qualquer stand órfão ainda rastreado
        // (edge case: stand criado mas não inserido no fantasmasOrigem por algum erro)
        standsAtivos.removeIf(uuid -> {
            // Tenta localizar a entidade em todos os worlds
            for (org.bukkit.World w : Bukkit.getWorlds()) {
                org.bukkit.entity.Entity e = w.getEntity(uuid);
                if (e != null) { e.remove(); return true; }
            }
            return true; // remove do set mesmo se não encontrou
        });
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Retorno de membro — ECO removido corretamente antes do teleporte
    // ─────────────────────────────────────────────────────────────────────────

    private void retonarMembro(UUID uid) {
        // Remove o eco (fantasma) ANTES de fazer qualquer outra coisa
        ArmorStand stand = fantasmasOrigem.remove(uid);
        if (stand != null) removerFantasmaDirecto(stand);

        membroParaJurado.remove(uid);
        Location origem = locaisOrigem.remove(uid);
        Player m = Bukkit.getPlayer(uid);
        if (m != null && m.isOnline() && origem != null) {
            imunidadeQueda.add(m.getUniqueId());
            m.teleport(origem);
            m.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 60, 0, false, false));
            m.playSound(origem, Sound.ENTITY_ENDERMAN_TELEPORT, 0.8f, 0.6f);
            m.sendMessage(legacy("§8[Véu] §7Você retornou ao mundo original."));
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Fantasma — cabeça do player
    // ─────────────────────────────────────────────────────────────────────────

    @SuppressWarnings("deprecation")
    private ArmorStand criarFantasmaHead(Location loc, Player membro, boolean ehJurado) {
        Location spawnLoc = loc.clone().add(0, ehJurado ? 0 : 0.3, 0);

        ArmorStand stand = (ArmorStand) loc.getWorld().spawnEntity(spawnLoc, EntityType.ARMOR_STAND);
        stand.setVisible(false);
        stand.setGravity(false);
        stand.setInvulnerable(false);
        stand.setSmall(!ehJurado);
        stand.setGlowing(true);
        stand.setCustomNameVisible(true);
        stand.customName(legacy(
                ehJurado
                        ? "§5§l" + membro.getName() + " §8[Jurado]"
                        : "§7"   + membro.getName() + " §8[eco]"));

        ItemStack skull = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta skullMeta = (SkullMeta) skull.getItemMeta();
        skullMeta.setOwningPlayer(membro);
        skull.setItemMeta(skullMeta);
        stand.getEquipment().setHelmet(skull);

        // Registra UUID do stand para remoção garantida
        standsAtivos.add(stand.getUniqueId());

        // Partículas ao redor do fantasma — cancela quando removido do mapa
        new BukkitRunnable() {
            @Override public void run() {
                // Stand removido do rastreio — garante remoção física
                if (!standsAtivos.contains(stand.getUniqueId())) {
                    if (stand.isValid()) stand.remove();
                    cancel();
                    return;
                }
                if (!stand.isValid()) {
                    standsAtivos.remove(stand.getUniqueId());
                    cancel();
                    return;
                }
                stand.getWorld().spawnParticle(
                        ehJurado ? Particle.REVERSE_PORTAL : Particle.PORTAL,
                        stand.getLocation().add(0, 1, 0),
                        4, 0.2, 0.3, 0.2, 0.02);
            }
        }.runTaskTimer(plugin, 0L, 10L);

        return stand;
    }

    private void removerFantasmaDirecto(ArmorStand stand) {
        if (stand == null) return;
        // Remove do rastreio imediatamente — o task de partículas vai parar no próximo ciclo
        standsAtivos.remove(stand.getUniqueId());
        // Partículas de saída e remoção física
        if (stand.isValid()) {
            stand.getWorld().spawnParticle(Particle.PORTAL,
                    stand.getLocation().add(0, 1, 0), 40, 0.3, 0.5, 0.3, 0.12);
            stand.remove();
        }
        // Remoção garantida no próximo tick como segurança
        new BukkitRunnable() {
            @Override public void run() {
                if (stand.isValid()) stand.remove();
            }
        }.runTaskLater(plugin, 1L);
    }

    private UUID getMembroPorFantasma(ArmorStand stand) {
        return fantasmasOrigem.entrySet().stream()
                .filter(e -> e.getValue().equals(stand))
                .map(Map.Entry::getKey).findFirst().orElse(null);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Partículas do portal de origem
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Círculo duplo de partículas no chão marcando o raio do grupo.
     *
     * Anel externo: FLAME + SOUL_FIRE_FLAME alternados — fogo visível.
     * Anel interno (raio - 0.6): SOUL_FIRE_FLAME puro — aura interna mais sombria.
     * Pilares: FLAME com velocidade Y positiva em pontos do anel — chamas subindo.
     * PORTAL intercalado: reforça o visual de "portal abrindo".
     *
     * O anel gira lentamente. A cada 5 ticks emite um pulso central de REVERSE_PORTAL.
     */
    private void iniciarParticulasArea(Location centro, UUID juradoId) {
        // Y fixo nos pés do jurado — mais confiável que getHighestBlockYAt em terrenos acidentados
        final double yBase = centro.getY();

        new BukkitRunnable() {
            double rotacao = 0;
            int    tick    = 0;

            @Override public void run() {
                if (!grupoTravessia.containsKey(juradoId)) { cancel(); return; }

                World mundo = centro.getWorld();
                int pontosExternos = 64;
                int pontosInternos = 48;

                // ── Anel externo ──────────────────────────────────────────────
                for (int i = 0; i < pontosExternos; i++) {
                    double angulo = (2 * Math.PI / pontosExternos) * i + rotacao;
                    double x = centro.getX() + RAIO_GRUPO * Math.cos(angulo);
                    double z = centro.getZ() + RAIO_GRUPO * Math.sin(angulo);
                    Location pontoExterno = new Location(mundo, x, yBase, z);

                    // FLAME principal — chamas rasantes no chão
                    mundo.spawnParticle(Particle.FLAME, pontoExterno,
                            2, 0.05, 0.02, 0.05, 0.01);

                    // SOUL_FIRE_FLAME intercalado — tom roxo/azul
                    if (i % 2 == 0) {
                        mundo.spawnParticle(Particle.SOUL_FIRE_FLAME, pontoExterno,
                                1, 0.03, 0.04, 0.03, 0.01);
                    }

                    // Pilares de chama em 8 pontos cardeais — chamas sobem ~1 bloco
                    if (i % (pontosExternos / 8) == 0) {
                        mundo.spawnParticle(Particle.FLAME, pontoExterno,
                                4, 0.05, 0.15, 0.05, 0.04);
                        mundo.spawnParticle(Particle.SOUL_FIRE_FLAME, pontoExterno,
                                3, 0.04, 0.2, 0.04, 0.03);
                    }
                }

                // ── Anel interno (raio - 0.7) — aura interior ────────────────
                double raioInterno = RAIO_GRUPO - 0.7;
                for (int i = 0; i < pontosInternos; i++) {
                    double angulo = (2 * Math.PI / pontosInternos) * i - rotacao; // gira oposto
                    double x = centro.getX() + raioInterno * Math.cos(angulo);
                    double z = centro.getZ() + raioInterno * Math.sin(angulo);
                    Location pontoInterno = new Location(mundo, x, yBase, z);

                    mundo.spawnParticle(Particle.SOUL_FIRE_FLAME, pontoInterno,
                            1, 0.02, 0.03, 0.02, 0.005);

                    // PORTAL intercalado — partículas do portal flutuando
                    if (i % 4 == 0) {
                        mundo.spawnParticle(Particle.PORTAL, pontoInterno,
                                2, 0.1, 0.3, 0.1, 0.05);
                    }
                }

                // ── Pulso central a cada 5 ticks ──────────────────────────────
                if (tick % 5 == 0) {
                    mundo.spawnParticle(Particle.REVERSE_PORTAL,
                            centro.clone().add(0, 0.1, 0),
                            8, RAIO_GRUPO * 0.4, 0.1, RAIO_GRUPO * 0.4, 0.02);
                }

                rotacao += 0.04;
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 3L); // 3 ticks = ~150ms — suave e fluido
    }

    private void iniciarParticulasPortal(Location origem, UUID juradoId) {
        new BukkitRunnable() {
            @Override public void run() {
                if (!fantasmasOrigem.containsKey(juradoId)) { cancel(); return; }
                origem.getWorld().spawnParticle(Particle.PORTAL,
                        origem.clone().add(0, 1, 0), 12, 0.3, 0.6, 0.3, 0.08);
                origem.getWorld().spawnParticle(Particle.REVERSE_PORTAL,
                        origem.clone().add(0, 1.5, 0), 4, 0.2, 0.4, 0.2, 0.04);
            }
        }.runTaskTimer(plugin, 0L, 4L);
    }


    // ─────────────────────────────────────────────────────────────────────────
    // CooldownResettable
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Zera o cooldown da Travessia (F) e o cooldown do Vislumbre para este player.
     * Chamado pelo /resetcooldown.
     */
    @Override
    public void resetarCooldowns(Player player) {
        UUID uid = player.getUniqueId();
        cooldownTravessia.remove(uid);
        cooldownVislumbre.keySet().removeIf(k -> k.startsWith(uid.toString()));
        BukkitTask tv = vislumbreNotifTask.remove(uid);
        if (tv != null) tv.cancel();
        BukkitTask tt = travessiaNotifTask.remove(uid);
        if (tt != null) tt.cancel();
        // Notifica imediatamente após reset
        player.sendMessage(legacy("§8[Véu] §5Vislumbre §7pronto."));
        player.sendMessage(legacy("§8[Véu] §5Travessia §7pronta."));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Helpers de partícula
    // ─────────────────────────────────────────────────────────────────────────

    private void spawnAnel(Player p, double raio, int qtd, Particle tipo) {
        Location c = p.getLocation().add(0, 1, 0);
        for (int i = 0; i < qtd; i++) {
            double a = (2 * Math.PI / qtd) * i;
            p.getWorld().spawnParticle(tipo,
                    c.clone().add(Math.cos(a) * raio, 0, Math.sin(a) * raio),
                    2, 0, 0.2, 0, 0.05);
        }
    }

    private void spawnVertical(Player p) {
        Location base = p.getLocation();
        Random rng = new Random();
        for (int i = 0; i < 20; i++)
            p.getWorld().spawnParticle(Particle.REVERSE_PORTAL,
                    base.clone().add((rng.nextDouble() - 0.5) * 1.5, 0, (rng.nextDouble() - 0.5) * 1.5),
                    1, 0, 0.8, 0, 0.05);
    }

    private Component legacy(String s) {
        return LegacyComponentSerializer.legacySection()
                .deserialize(s).decoration(TextDecoration.ITALIC, false);
    }
}