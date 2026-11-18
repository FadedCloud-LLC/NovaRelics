package dev.aponder.novarelics.ability.impl;

import dev.aponder.novarelics.NovaRelics;
import dev.aponder.novarelics.ability.Ability;
import dev.aponder.novarelics.ability.AbilityConfig;
import dev.aponder.novarelics.ability.AbilityContext;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;

public class FlightAbility extends Ability {

    public FlightAbility(NovaRelics plugin) {
        super(plugin);
    }

    @Override
    public boolean execute(AbilityConfig config, AbilityContext context) {
        Player player = context.getPlayer();
        int durationSeconds = config.getInt("duration", 10);

        // NR-020: tracked so it is reverted on expiry and on plugin disable, never revokes
        // flight the player already had, and re-use extends instead of ending early.
        plugin.getTemporaryEffects().grantFlight(player, Math.max(1, durationSeconds) * 20L);

        return true;
    }

    @Override
    public String getName() { return "Flight"; }

    @Override
    public String getDescription() { return "Grants the player temporary creative flight."; }
}
