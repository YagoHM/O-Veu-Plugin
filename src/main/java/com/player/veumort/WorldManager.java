package com.player.veumort;

import org.bukkit.*;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.Random;
import org.bukkit.entity.EnderDragon;
import com.player.veumort.ruina.RuinaGenerator;

public class WorldManager {

    public static World getOrCreate(JavaPlugin plugin) {
        World world = Bukkit.getWorld("ruins");
        if (world != null) return world;

        WorldCreator creator = new WorldCreator("ruins")
                .generator(new RuinaGenerator())
                .environment(World.Environment.NORMAL)
                .generateStructures(false);

        world = creator.createWorld();
        world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
        world.setGameRule(GameRule.DO_MOB_SPAWNING, false);
        world.setGameRule(GameRule.FALL_DAMAGE, true);
        world.setTime(18000);

        // Remove o dragão se existir
        world.getEntities().forEach(e -> {
            if (e instanceof EnderDragon) e.remove();
        });

// Impede de spawnar de novo
        world.setGameRule(GameRule.DO_MOB_SPAWNING, false);
        return world;
    }


}