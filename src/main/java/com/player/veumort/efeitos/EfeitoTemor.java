package com.player.veumort.efeitos;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.*;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.*;

/**
 * Efeito de Temor reutilizável para todas as maças de Juramento.
 *
 * O alvo perde controle momentâneo e foge do portador.
 * A duração varia conforme o número de alvos atingidos simultaneamente
 * (mecânica do Juramento da Travessia, mas funciona para todos).
 *
 * ── Uso básico ────────────────────────────────────────────────────────────────
 *   // Temor simples em um alvo
 *   EfeitoTemor.aplicar(plugin, portador, alvo, EfeitoTemor.Intensidade.FORTE);
 *
 *   // Temor em área — intensidade calculada automaticamente pelo número de alvos
 *   EfeitoTemor.aplicarEmArea(plugin, portador, alvos, raio);
 *
 * ── Intensidades ──────────────────────────────────────────────────────────────
 *   FORTE  → 3s fuga + cegueira curta  (1 alvo)
 *   MEDIA  → 2s fuga + cegueira curta  (2 alvos)
 *   CURTA  → 1s fuga sem cegueira      (3+ alvos)
 */
public class EfeitoTemor {

    // UUIDs com temor ativo (para evitar reaplição)
    private static final Set<UUID> comTemor = new HashSet<>();

    // ─────────────────────────────────────────────────────────────────────────
    // Intensidade
    // ─────────────────────────────────────────────────────────────────────────

    public enum Intensidade {
        FORTE(60,  true),   // 3s
        MEDIA(40,  true),   // 2s
        CURTA(20,  false);  // 1s

        final int ticksDuracao;
        final boolean comCegueira;

        Intensidade(int ticks, boolean cegueira) {
            this.ticksDuracao = ticks;
            this.comCegueira  = cegueira;
        }

        /** Calcula intensidade pelo número de alvos (mecânica da Travessia). */
        public static Intensidade porQuantidade(int quantidade) {
            if (quantidade <= 1) return FORTE;
            if (quantidade == 2) return MEDIA;
            return CURTA;
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // API pública
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Aplica temor em um único alvo com intensidade explícita.
     */
    public static void aplicar(JavaPlugin plugin, Player portador,
                               LivingEntity alvo, Intensidade intensidade) {
        aplicarInterno(plugin, portador, alvo, intensidade);
    }

    /**
     * Aplica temor em área ao redor de um ponto central.
     * A intensidade é calculada automaticamente pelo total de alvos atingidos.
     *
     * @param portador    Quem causou o efeito (fica imune)
     * @param centro      Entidade central (normalmente o alvo direto do golpe)
     * @param raio        Raio em blocos para atingir entidades adicionais
     */
    public static void aplicarEmArea(JavaPlugin plugin, Player portador,
                                     LivingEntity centro, double raio) {
        List<LivingEntity> alvos = new ArrayList<>();
        alvos.add(centro);

        for (var entidade : centro.getWorld()
                .getNearbyLivingEntities(centro.getLocation(), raio)) {
            if (entidade.equals(portador)) continue;
            if (entidade.equals(centro))  continue;
            alvos.add(entidade);
        }

        Intensidade intensidade = Intensidade.porQuantidade(alvos.size());
        for (LivingEntity alvo : alvos) {
            aplicarInterno(plugin, portador, alvo, intensidade);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Lógica interna
    // ─────────────────────────────────────────────────────────────────────────

    private static void aplicarInterno(JavaPlugin plugin, Player portador,
                                       LivingEntity alvo, Intensidade intensidade) {
        if (comTemor.contains(alvo.getUniqueId())) return;
        comTemor.add(alvo.getUniqueId());

        // ── Efeitos de poção ─────────────────────────────────────────────────
        alvo.addPotionEffect(new PotionEffect(
                PotionEffectType.NAUSEA,
                intensidade.ticksDuracao,
                0, false, false, false));

        if (intensidade.comCegueira) {
            alvo.addPotionEffect(new PotionEffect(
                    PotionEffectType.BLINDNESS,
                    intensidade.ticksDuracao / 2,
                    0, false, false, false));
        }

        // ── Partículas roxas do Véu ──────────────────────────────────────────
        alvo.getWorld().spawnParticle(
                Particle.PORTAL,
                alvo.getLocation().add(0, 1, 0),
                30, 0.3, 0.5, 0.3, 0.2);

        // ── Som de temor ─────────────────────────────────────────────────────
        alvo.getWorld().playSound(alvo.getLocation(),
                Sound.ENTITY_ENDERMAN_SCREAM, 0.8f, 0.5f);

        // ── Mensagem ao alvo (só players) ────────────────────────────────────
        if (alvo instanceof Player alvoPl) {
            alvoPl.sendMessage(legacy("§5Sua mente rejeita aquilo que viu além do Véu."));
            alvoPl.showTitle(net.kyori.adventure.title.Title.title(
                    legacy("§5§l!"),
                    legacy("§7Você viu algo além do Véu."),
                    net.kyori.adventure.title.Title.Times.times(
                            java.time.Duration.ofMillis(100),
                            java.time.Duration.ofMillis(800),
                            java.time.Duration.ofMillis(300))
            ));
        }

        // ── Fuga: empurra o alvo para longe do portador ──────────────────────
        int ticks = intensidade.ticksDuracao;
        new BukkitRunnable() {
            int t = 0;
            @Override
            public void run() {
                if (t >= ticks || alvo.isDead() || !alvo.isValid()) {
                    comTemor.remove(alvo.getUniqueId());
                    cancel();
                    return;
                }
                // Recalcula direção a cada tick para que ele realmente fuja
                Vector fuga = alvo.getLocation().toVector()
                        .subtract(portador.getLocation().toVector())
                        .normalize()
                        .multiply(0.35)
                        .setY(0.05);

                // Não sobrescreve velocidade vertical de queda
                Vector vel = alvo.getVelocity();
                alvo.setVelocity(new Vector(fuga.getX(), vel.getY() + 0.05, fuga.getZ()));

                t += 2;
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }

    // ─────────────────────────────────────────────────────────────────────────

    private static Component legacy(String s) {
        return LegacyComponentSerializer.legacySection()
                .deserialize(s)
                .decoration(TextDecoration.ITALIC, false);
    }
}