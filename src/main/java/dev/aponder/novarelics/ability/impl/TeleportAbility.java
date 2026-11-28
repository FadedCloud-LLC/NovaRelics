package dev.aponder.novarelics.ability.impl;

import dev.aponder.novarelics.NovaRelics;
import dev.aponder.novarelics.ability.Ability;
import dev.aponder.novarelics.ability.AbilityConfig;
import dev.aponder.novarelics.ability.AbilityContext;
import dev.aponder.novarelics.util.MiniMsg;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

import java.util.Random;

public class TeleportAbility extends Ability {

    private static final Random RNG = new Random();

    public TeleportAbility(NovaRelics plugin) {
        super(plugin);
    }

    @Override
    public boolean execute(AbilityConfig config, AbilityContext context) {
        Player player = context.getPlayer();
        String mode = config.getString("mode", "RANDOM").toUpperCase();

        Location dest = switch (mode) {
            case "COORDINATES" -> resolveCoordinates(config, player.getWorld());
            case "BED_SPAWN"   -> resolveBedSpawn(player);
            default            -> resolveRandom(config, player);
        };

        if (dest == null) {
            MiniMsg.send(player, MiniMsg.parse(
                    plugin.getConfigManager().getMessage("ability-no-target")));
            return false;
        }

        player.teleport(dest);
        MiniMsg.send(player, MiniMsg.parse(
                plugin.getConfigManager().getMessage("ability-teleport-success")));
        return true;
    }

    private Location resolveCoordinates(AbilityConfig config, World world) {
        double x = config.getDouble("x", 0);
        double y = config.getDouble("y", 64);
        double z = config.getDouble("z", 0);
        return new Location(world, x, y, z);
    }

    private Location resolveBedSpawn(Player player) {
        Location bed = player.getBedSpawnLocation();
        return bed != null ? bed : player.getWorld().getSpawnLocation();
    }

    private Location resolveRandom(AbilityConfig config, Player player) {
        double radius = config.getDouble("radius", 50);
        double minRadius = Math.min(config.getDouble("min-radius", 5), radius);
        boolean safe = config.getBoolean("safe", true);
        World world = player.getWorld();
        Location origin = player.getLocation();

        for (int attempt = 0; attempt < 10; attempt++) {
            double angle = RNG.nextDouble() * 2 * Math.PI;
            double dist = minRadius + RNG.nextDouble() * (radius - minRadius);
            double x = origin.getX() + Math.cos(angle) * dist;
            double z = origin.getZ() + Math.sin(angle) * dist;
            int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
            // NR-013: never load/generate chunks on the main thread for a random teleport
            if (!world.isChunkLoaded(bx >> 4, bz >> 4)) continue;
            Integer y = safe ? safeStandingY(world, bx, bz) : Integer.valueOf(world.getHighestBlockYAt(bx, bz) + 1);
            if (y == null) continue;
            Location candidate = new Location(world, bx + 0.5, y, bz + 0.5, origin.getYaw(), origin.getPitch());
            if (!world.getWorldBorder().isInside(candidate)) continue;
            return candidate;
        }
        return null;
    }

    /**
     * Y of a safe place to stand in column (x, z), or null.
     * In worlds with a ceiling (the Nether) the search starts below the bedrock roof and goes
     * down, so players are never put on top of the roof (NR-013). Elsewhere the highest block
     * is used.
     */
    static Integer safeStandingY(World world, int x, int z) {
        if (world.getEnvironment() == World.Environment.NETHER) {
            int top = Math.min(world.getMaxHeight(), 128) - 3; // below the bedrock roof
            for (int y = top; y > world.getMinHeight() + 1; y--) {
                if (isSafe(world, x, y, z)) return y;
            }
            return null;
        }
        int y = world.getHighestBlockYAt(x, z) + 1;
        return isSafe(world, x, y, z) ? y : null;
    }

    private static final java.util.Set<Material> HAZARDS = java.util.EnumSet.of(
            Material.LAVA, Material.MAGMA_BLOCK, Material.CACTUS, Material.FIRE, Material.SOUL_FIRE,
            Material.CAMPFIRE, Material.SOUL_CAMPFIRE, Material.SWEET_BERRY_BUSH, Material.POWDER_SNOW,
            Material.BEDROCK, Material.WITHER_ROSE, Material.POINTED_DRIPSTONE);

    static boolean isSafe(World world, int x, int y, int z) {
        if (y <= world.getMinHeight() || y + 1 >= world.getMaxHeight()) return false;
        Block feet = world.getBlockAt(x, y, z);
        Block head = world.getBlockAt(x, y + 1, z);
        Block ground = world.getBlockAt(x, y - 1, z);
        return feet.getType().isAir() && head.getType().isAir()
                && ground.getType().isSolid() && !HAZARDS.contains(ground.getType());
    }

    @Override
    public String getName() { return "Teleport"; }

    @Override
    public String getDescription() { return "Teleports the player to a random or configured location."; }
}
