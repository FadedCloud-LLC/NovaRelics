package dev.aponder.novarelics.aura;

import dev.aponder.novarelics.NovaRelics;
import dev.aponder.novarelics.util.ColorUtil;
import dev.aponder.novarelics.util.ParticleUtil;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;

public interface AuraRenderer {
    void render(Player player, Location origin, AuraDefinition aura, long tick, NovaRelics plugin);

    /**
     * Spawns one particle of the aura's configured style: a coloured DUST when {@code color} is set,
     * a DUST_COLOR_TRANSITION when {@code from-color}/{@code to-color} are set, otherwise the plain particle.
     */
    static void spawnConfigured(Location loc, Particle particle, AuraDefinition aura, double renderDist) {
        if (particle == ParticleUtil.DUST_PARTICLE && aura.getColor() != null) {
            ParticleUtil.spawnDust(loc, ColorUtil.toBukkitColor(aura.getColor()), aura.getDustSize(), 1, renderDist);
        } else if (particle != null && particle.name().equals("DUST_COLOR_TRANSITION")
                && aura.getFromColor() != null && aura.getToColor() != null) {
            ParticleUtil.spawnDustTransition(loc, ColorUtil.toBukkitColor(aura.getFromColor()),
                    ColorUtil.toBukkitColor(aura.getToColor()), aura.getDustSize(), 1, renderDist);
        } else {
            ParticleUtil.spawnForNearby(loc, particle, 1, 0, 0, 0, 0, renderDist);
        }
    }
}
