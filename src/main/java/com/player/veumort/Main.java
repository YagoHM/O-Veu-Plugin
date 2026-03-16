package com.player.veumort;

import com.player.veumort.enchants.CustomEnchantListener;
import com.player.veumort.enchants.CustomEnchantManager;
import com.player.veumort.item.juramentos.*;
import com.player.veumort.ruina.*;
import com.player.veumort.ruina.islands.BossIsland;
import com.player.veumort.ruina.mobs.RuinaBoss;
import com.player.veumort.ruina.mobs.RuinaMobs;
import com.player.veumort.ruina.soul.SoulListener;
import com.player.veumort.ruina.soul.SoulManager;
import org.bukkit.plugin.java.JavaPlugin;

public class Main extends JavaPlugin {

    @Override
    public void onEnable() {

        // ── Sistemas estáticos ────────────────────────────────────────────
        VeuItems.init(this);
        SoulManager.init(this);
        CustomEnchantManager.init(this);
        JuramentoManager.init(this);

        // ── Referências ───────────────────────────────────────────────────
        RuinaGenerator.setPlugin(this);
        RuinaStructures.setPlugin(this);
        WorldManager.getOrCreate(this);

        // ── Ruína ─────────────────────────────────────────────────────────
        RuinaBoss  ruinaBoss  = new RuinaBoss(this);
        BossIsland bossIsland = new BossIsland(this, ruinaBoss);
        RuinaMobs  ruinaMobs  = new RuinaMobs(this);

        // ── Juramentos ────────────────────────────────────────────────────
        MaceTravessia      maceTravessia  = new MaceTravessia(this);
        JuramentoManager.registerInstancia(maceTravessia);
        MaceRuina          maceRuina      = new MaceRuina(this);
        JuramentoManager.registerInstancia(maceRuina);
        MaceTestemunha     maceTestemunha = new MaceTestemunha(this);
        JuramentoManager.registerInstancia(maceTestemunha);

        JuramentoConvite       conviteSystem    = new JuramentoConvite(this);
        JuramentoPlayerListener jurPlayerListener = new JuramentoPlayerListener(this);

        getServer().getScheduler().runTaskLater(this,
                JuramentoManager::verificarMacesOnline, 1L);

        // ── SafeZone (instância guardada para registrar como executor) ────
        SafeZone safeZone = new SafeZone(this);

        // ── SpawnManager — dois contextos de spawn separados ──────────────
        SpawnManager spawnManager = new SpawnManager(this);

        // ── Eventos ───────────────────────────────────────────────────────
        getServer().getPluginManager().registerEvents(new LimboListener(this),          this);
        getServer().getPluginManager().registerEvents(ruinaMobs,                         this);
        getServer().getPluginManager().registerEvents(ruinaBoss,                         this);
        getServer().getPluginManager().registerEvents(bossIsland,                        this);
        getServer().getPluginManager().registerEvents(new RuinaCompass(this),            this);
        getServer().getPluginManager().registerEvents(new RuinaEscape(this),             this);
        getServer().getPluginManager().registerEvents(new CustomEnchantListener(),       this);
        getServer().getPluginManager().registerEvents(new VeuCraftListener(this),        this);
        getServer().getPluginManager().registerEvents(new TrialChamberListener(this),    this);
        getServer().getPluginManager().registerEvents(new EnchantRemoverListener(this),  this);
        getServer().getPluginManager().registerEvents(new SoulListener(this),            this);
        getServer().getPluginManager().registerEvents(jurPlayerListener,                  this);
        getServer().getPluginManager().registerEvents(conviteSystem,                     this);
        getServer().getPluginManager().registerEvents(maceTravessia,                     this);
        getServer().getPluginManager().registerEvents(maceRuina,                         this);
        getServer().getPluginManager().registerEvents(maceTestemunha,                    this);
        getServer().getPluginManager().registerEvents(new MobSack(this),                 this);
        getServer().getPluginManager().registerEvents(new IslandPortal(this),            this);
        getServer().getPluginManager().registerEvents(new StabilityEscape(this),         this);
        getServer().getPluginManager().registerEvents(safeZone,                          this);
        getServer().getPluginManager().registerEvents(spawnManager,                      this);

        // ── Comandos ──────────────────────────────────────────────────────
        JuramentoCommand jurCmd = new JuramentoCommand(this, conviteSystem, jurPlayerListener);
        reg("juramento",          jurCmd, jurCmd);
        reg("aceitarjuramento",   jurCmd);
        reg("verificarjuramento", jurCmd, jurCmd);
        reg("resetcooldown",      jurCmd, jurCmd);
        reg("quebrarjuramento",   jurCmd, jurCmd);

        for (JuramentoBase jur : JuramentoManager.getTodasInstancias()) {
            String cmdDeserdar = jur.getComandoDeserdar();
            if (getCommand(cmdDeserdar) != null) {
                getCommand(cmdDeserdar).setExecutor(jurCmd);
            } else {
                getLogger().warning("[Juramentos] Comando '" + cmdDeserdar +
                        "' não encontrado no plugin.yml — adicione-o!");
            }
        }

        reg("travessiadir",  maceTravessia);
        RuinaCommands ruinaCmd = new RuinaCommands(this);
        reg("ruinareset",    ruinaCmd);
        reg("ruinabaus",     ruinaCmd);
        reg("ruinatirar",    ruinaCmd);
        reg("veudarCoracao",  ruinaCmd);
        reg("veutiraCoracao", ruinaCmd);
        reg("veuessencia",    ruinaCmd);
        reg("veuanuncio",    new VeuAnnounceCommand());
        reg("safezone",      safeZone);

        // ── Outros ────────────────────────────────────────────────────────
        new RuinaAtmosphere(this).start();

        getLogger().info("Veu da Morte ativado!");
    }

    @Override
    public void onDisable() {
        JuramentoManager.salvarDados();
        getLogger().info("Veu da Morte desativado!");
    }

    // ── Helpers para registro seguro de comandos ──────────────────────────
    private void reg(String name, org.bukkit.command.CommandExecutor exec) {
        org.bukkit.command.PluginCommand cmd = getCommand(name);
        if (cmd != null) cmd.setExecutor(exec);
        else getLogger().warning("[Véu] Comando '/" + name + "' não encontrado no plugin.yml!");
    }

    private void reg(String name, org.bukkit.command.CommandExecutor exec,
                     org.bukkit.command.TabCompleter tab) {
        org.bukkit.command.PluginCommand cmd = getCommand(name);
        if (cmd != null) { cmd.setExecutor(exec); cmd.setTabCompleter(tab); }
        else getLogger().warning("[Véu] Comando '/" + name + "' não encontrado no plugin.yml!");
    }
}