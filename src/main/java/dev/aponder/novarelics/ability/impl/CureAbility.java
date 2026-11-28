package dev.aponder.novarelics.ability.impl;

import dev.aponder.novarelics.NovaRelics;
import dev.aponder.novarelics.ability.Ability;
import dev.aponder.novarelics.ability.AbilityConfig;
import dev.aponder.novarelics.ability.AbilityContext;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Set;

public class CureAbility extends Ability {

    private static final Set<PotionEffectType> NEGATIVE = buildNegativeSet();

    /** Resolved by Minecraft key so the class links on every version (NR-016). */
    private static Set<PotionEffectType> buildNegativeSet() {
        java.util.HashSet<PotionEffectType> set = new java.util.HashSet<>();
        for (String key : new String[]{"blindness", "nausea", "instant_damage", "hunger", "levitation",
                "mining_fatigue", "poison", "slowness", "unluck", "weakness", "wither", "darkness",
                "bad_omen", "infested", "oozing", "weaving", "wind_charged"}) {
            PotionEffectType type = dev.aponder.novarelics.util.Compat.potionEffect(key);
            if (type != null) set.add(type); // effects added in later versions are simply absent
        }
        return java.util.Collections.unmodifiableSet(set);
    }

    public CureAbility(NovaRelics plugin) {
        super(plugin);
    }

    @Override
    public boolean execute(AbilityConfig config, AbilityContext context) {
        Player player = context.getPlayer();
        boolean negativeOnly = config.getBoolean("negative-only", true);

        for (PotionEffect effect : player.getActivePotionEffects()) {
            if (!negativeOnly || NEGATIVE.contains(effect.getType())) {
                player.removePotionEffect(effect.getType());
            }
        }
        return true;
    }

    @Override
    public String getName() { return "Cure"; }

    @Override
    public String getDescription() { return "Removes negative (or all) potion effects from the player."; }
}
