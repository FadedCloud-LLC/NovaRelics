package dev.aponder.novarelics.ability.impl;

import dev.aponder.novarelics.NovaRelics;
import dev.aponder.novarelics.ability.Ability;
import dev.aponder.novarelics.ability.AbilityConfig;
import dev.aponder.novarelics.ability.AbilityContext;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

public class PhantomStrikeAbility extends Ability {

    public PhantomStrikeAbility(NovaRelics plugin) {
        super(plugin);
    }

    @Override
    public boolean execute(AbilityConfig config, AbilityContext context) {
        Player player = context.getPlayer();
        int distance = config.getInt("distance", 20);
        double offset = config.getDouble("offset", 1.5);

        // Bukkit ray trace (Spigot + Paper); blocks stop the ray, like Paper's getTargetEntity(d, false)
        org.bukkit.util.RayTraceResult hit = player.getWorld().rayTrace(player.getEyeLocation(),
                player.getEyeLocation().getDirection(), distance, org.bukkit.FluidCollisionMode.NEVER, true, 0.2,
                e -> e instanceof LivingEntity && !e.equals(player));
        Entity target = hit == null ? null : hit.getHitEntity();
        if (!(target instanceof LivingEntity)) return false;

        // Position directly behind the target relative to its facing, offset blocks away
        Vector behind = target.getLocation().getDirection().normalize().multiply(-offset);
        Location dest = target.getLocation().clone().add(behind).add(0, 0.1, 0);
        dest.setYaw(target.getLocation().getYaw());
        dest.setPitch(0);

        // NR-014: only teleport where there is room to stand (no phasing into walls or doors)
        if (!roomToStand(dest.getBlock().getType()) || !roomToStand(dest.clone().add(0, 1, 0).getBlock().getType())) {
            return false;
        }
        player.teleport(dest);
        return true;
    }

    /** Non-solid and not a liquid. Doors, fences and glass count as solid, so they block the strike. */
    private static boolean roomToStand(org.bukkit.Material type) {
        return !type.isSolid() && type != org.bukkit.Material.LAVA && type != org.bukkit.Material.WATER;
    }

    @Override
    public String getName() { return "Phantom Strike"; }

    @Override
    public String getDescription() { return "Teleports the player behind the entity they are looking at."; }
}
