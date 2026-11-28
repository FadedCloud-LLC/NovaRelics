package dev.aponder.novarelics.ability.impl;

import dev.aponder.novarelics.NovaRelics;
import dev.aponder.novarelics.ability.Ability;
import dev.aponder.novarelics.ability.AbilityConfig;
import dev.aponder.novarelics.ability.AbilityContext;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.List;

public class GlowAbility extends Ability {

    public GlowAbility(NovaRelics plugin) {
        super(plugin);
    }

    @Override
    public boolean execute(AbilityConfig config, AbilityContext context) {
        Player player = context.getPlayer();
        double radius = config.getDouble("radius", 10.0);
        int durationSeconds = config.getInt("duration", 5);
        boolean includePlayer = config.getBoolean("include-player", false);

        List<Entity> targets = player.getWorld().getNearbyEntities(
                player.getLocation(), radius, radius, radius,
                e -> e instanceof LivingEntity && (includePlayer || !e.equals(player))
        ).stream().toList();

        // NR-020: tracked so glow is removed on expiry and on plugin disable
        long ticks = Math.max(1, durationSeconds) * 20L;
        targets.forEach(e -> plugin.getTemporaryEffects().glow(e, ticks));

        return true;
    }

    @Override
    public String getName() { return "Glow"; }

    @Override
    public String getDescription() { return "Makes nearby entities glow (visible through walls) temporarily."; }
}
