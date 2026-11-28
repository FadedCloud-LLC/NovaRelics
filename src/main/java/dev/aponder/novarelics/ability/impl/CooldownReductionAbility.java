package dev.aponder.novarelics.ability.impl;

import dev.aponder.novarelics.NovaRelics;
import dev.aponder.novarelics.ability.Ability;
import dev.aponder.novarelics.ability.AbilityConfig;
import dev.aponder.novarelics.ability.AbilityContext;
import dev.aponder.novarelics.relic.RelicDefinition;
import org.bukkit.entity.Player;

public class CooldownReductionAbility extends Ability {

    public CooldownReductionAbility(NovaRelics plugin) {
        super(plugin);
    }

    @Override
    public boolean execute(AbilityConfig config, AbilityContext context) {
        Player player = context.getPlayer();
        String targetRelicId = config.getString("target-relic", "");
        double reductionPercent = config.getDouble("reduction", 50.0);

        if (targetRelicId.isEmpty()) return false;

        RelicDefinition target = plugin.getRelicManager().getRelic(targetRelicId);
        if (target == null) return false;

        // NR-019: goes through CooldownManager, so it works for MEMORY and DATABASE storage and
        // honours shared keys and GLOBAL cooldowns.
        return plugin.getCooldownManager().reduce(player, target, reductionPercent);
    }

    @Override
    public String getName() { return "Cooldown Reduction"; }

    @Override
    public String getDescription() { return "Reduces the cooldown of another relic by a percentage."; }
}
