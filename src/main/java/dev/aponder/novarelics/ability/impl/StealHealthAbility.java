package dev.aponder.novarelics.ability.impl;

import dev.aponder.novarelics.NovaRelics;
import dev.aponder.novarelics.ability.Ability;
import dev.aponder.novarelics.ability.AbilityConfig;
import dev.aponder.novarelics.ability.AbilityContext;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.Comparator;
import java.util.Optional;

public class StealHealthAbility extends Ability {

    public StealHealthAbility(NovaRelics plugin) {
        super(plugin);
    }

    @Override
    public boolean execute(AbilityConfig config, AbilityContext context) {
        Player player = context.getPlayer();
        double amount = config.getDouble("amount", 4.0);
        double radius = config.getDouble("radius", 5.0);

        Optional<Entity> nearest = player.getWorld()
                .getNearbyEntities(player.getLocation(), radius, radius, radius,
                        e -> e instanceof LivingEntity && !e.equals(player))
                .stream()
                .min(Comparator.comparingDouble(e -> e.getLocation().distanceSquared(player.getLocation())));

        if (nearest.isEmpty()) return false;

        LivingEntity victim = (LivingEntity) nearest.get();
        double before = victim.getHealth();
        victim.damage(Math.min(amount, before), player);
        // NR-031: heal only by the health actually taken. If the damage was cancelled (PvP off,
        // protected region, invulnerable target) nothing is stolen.
        double stolen = victim.isDead() ? before : Math.max(0, before - victim.getHealth());
        if (stolen <= 0) return false;

        double maxHp = dev.aponder.novarelics.util.Compat.maxHealth(player);
        player.setHealth(Math.min(player.getHealth() + stolen, maxHp));
        return true;
    }

    @Override
    public String getName() { return "Steal Health"; }

    @Override
    public String getDescription() { return "Drains health from the nearest entity and gives it to the player."; }
}
