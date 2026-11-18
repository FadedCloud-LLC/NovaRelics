package dev.aponder.novarelics.util;

import dev.aponder.novarelics.NovaRelics;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.Collection;

public final class ParticleUtil {

    private ParticleUtil() {}

    // Particle names changed in 1.20.6; resolve whichever name is present at runtime.
    public static final Particle DUST_PARTICLE = resolveParticle("DUST", "REDSTONE");
    public static final Particle ENCHANT_PARTICLE = resolveParticle("ENCHANT", "ENCHANTMENT_TABLE");
    public static final Particle TOTEM_PARTICLE = resolveParticle("TOTEM_OF_UNDYING", "TOTEM");
    // Referenced by name, never as Particle.CRIT_MAGIC / Particle.SPELL_WITCH (removed in 1.20.5, NR-016)
    public static final Particle ENCHANTED_HIT_PARTICLE = resolveParticle("ENCHANTED_HIT", "CRIT_MAGIC");
    public static final Particle WITCH_PARTICLE = resolveParticle("WITCH", "SPELL_WITCH");

    /**
     * Particle names renamed in 1.20.5, mapped both ways so a config written for either
     * side of the rename works on every server version.
     */
    private static final java.util.Map<String, String> ALIASES = buildAliases();

    private static java.util.Map<String, String> buildAliases() {
        String[][] pairs = {
                {"POOF", "EXPLOSION_NORMAL"}, {"EXPLOSION", "EXPLOSION_LARGE"}, {"EXPLOSION_EMITTER", "EXPLOSION_HUGE"},
                {"FIREWORK", "FIREWORKS_SPARK"}, {"BUBBLE", "WATER_BUBBLE"}, {"SPLASH", "WATER_SPLASH"},
                {"FISHING", "WATER_WAKE"}, {"UNDERWATER", "SUSPENDED"}, {"ENCHANTED_HIT", "CRIT_MAGIC"},
                {"SMOKE", "SMOKE_NORMAL"}, {"LARGE_SMOKE", "SMOKE_LARGE"}, {"EFFECT", "SPELL"},
                {"INSTANT_EFFECT", "SPELL_INSTANT"}, {"ENTITY_EFFECT", "SPELL_MOB"}, {"WITCH", "SPELL_WITCH"},
                {"DRIPPING_WATER", "DRIP_WATER"}, {"DRIPPING_LAVA", "DRIP_LAVA"}, {"ANGRY_VILLAGER", "VILLAGER_ANGRY"},
                {"HAPPY_VILLAGER", "VILLAGER_HAPPY"}, {"MYCELIUM", "TOWN_AURA"}, {"ENCHANT", "ENCHANTMENT_TABLE"},
                {"DUST", "REDSTONE"}, {"ITEM_SNOWBALL", "SNOWBALL"}, {"ITEM_SLIME", "SLIME"},
                {"ITEM", "ITEM_CRACK"}, {"BLOCK", "BLOCK_CRACK"}, {"RAIN", "WATER_DROP"},
                {"ELDER_GUARDIAN", "MOB_APPEARANCE"}, {"TOTEM_OF_UNDYING", "TOTEM"}};
        java.util.Map<String, String> m = new java.util.HashMap<>();
        for (String[] p : pairs) { m.put(p[0], p[1]); m.put(p[1], p[0]); }
        return java.util.Collections.unmodifiableMap(m);
    }

    private static Particle resolveParticle(String... names) {
        for (String name : names) {
            try { return Particle.valueOf(name); } catch (IllegalArgumentException ignored) {}
        }
        return Particle.FLAME;
    }

    /** Resolves a config particle name (old or new spelling); unknown names fall back to ENCHANT. */
    public static Particle getParticle(String name) {
        if (name == null) return ENCHANT_PARTICLE;
        String upper = name.trim().toUpperCase(java.util.Locale.ROOT);
        try {
            return Particle.valueOf(upper);
        } catch (IllegalArgumentException e) {
            String alias = ALIASES.get(upper);
            if (alias != null) {
                try { return Particle.valueOf(alias); } catch (IllegalArgumentException ignored) { }
            }
            return ENCHANT_PARTICLE;
        }
    }

    /**
     * Supplies default data for particles that require it (e.g. DUST needs DustOptions), so a
     * plain "particle: DUST" in config does not throw. Unsupported data types fall back to ENCHANT.
     */
    private static Object defaultData(Particle particle) {
        Class<?> type = particle.getDataType();
        if (type == Void.class) return null;
        if (type == Particle.DustOptions.class) return new Particle.DustOptions(org.bukkit.Color.WHITE, 1.0f);
        if (type == Particle.DustTransition.class) {
            return new Particle.DustTransition(org.bukkit.Color.WHITE, org.bukkit.Color.GRAY, 1.0f);
        }
        if (type == org.bukkit.Color.class) return org.bukkit.Color.WHITE;
        if (type == Float.class) return 1.0f;
        if (type == Integer.class) return 0;
        return UNSUPPORTED;
    }

    private static final Object UNSUPPORTED = new Object();

    public static void spawnForNearby(Location location, Particle particle,
                                       int count, double offsetX, double offsetY,
                                       double offsetZ, double speed,
                                       double renderDistance) {
        World world = location.getWorld();
        if (world == null) return;
        Object data = defaultData(particle);
        if (data == UNSUPPORTED) { particle = ENCHANT_PARTICLE; data = null; }
        double distSq = renderDistance * renderDistance;
        for (Player p : world.getPlayers()) {
            if (p.getLocation().distanceSquared(location) <= distSq) {
                if (data == null) {
                    p.spawnParticle(particle, location, count, offsetX, offsetY, offsetZ, speed);
                } else {
                    p.spawnParticle(particle, location, count, offsetX, offsetY, offsetZ, speed, data);
                }
            }
        }
    }

    public static void spawnDust(Location location, org.bukkit.Color color,
                                  float size, int count, double renderDistance) {
        World world = location.getWorld();
        if (world == null) return;
        double distSq = renderDistance * renderDistance;
        Particle.DustOptions dust = new Particle.DustOptions(color, size);
        for (Player p : world.getPlayers()) {
            if (p.getLocation().distanceSquared(location) <= distSq) {
                p.spawnParticle(DUST_PARTICLE, location, count, 0, 0, 0, 0, dust);
            }
        }
    }

    public static void spawnDustTransition(Location location,
                                            org.bukkit.Color from, org.bukkit.Color to,
                                            float size, int count, double renderDistance) {
        World world = location.getWorld();
        if (world == null) return;
        double distSq = renderDistance * renderDistance;
        try {
            Particle.DustTransition transition =
                    new Particle.DustTransition(from, to, size);
            for (Player p : world.getPlayers()) {
                if (p.getLocation().distanceSquared(location) <= distSq) {
                    p.spawnParticle(Particle.DUST_COLOR_TRANSITION,
                            location, count, 0, 0, 0, 0, transition);
                }
            }
        } catch (Exception ignored) {
            // Fallback for versions without DUST_COLOR_TRANSITION
            spawnDust(location, from, size, count, renderDistance);
        }
    }

    public static <T> void spawnForNearby(Location location, Particle particle,
                                           int count, double offsetX, double offsetY,
                                           double offsetZ, double speed,
                                           T data, double renderDistance) {
        World world = location.getWorld();
        if (world == null) return;
        double distSq = renderDistance * renderDistance;
        for (Player p : world.getPlayers()) {
            if (p.getLocation().distanceSquared(location) <= distSq) {
                p.spawnParticle(particle, location, count,
                        offsetX, offsetY, offsetZ, speed, data);
            }
        }
    }

    public static boolean isChunkLoaded(Location location) {
        if (location.getWorld() == null) return false;
        return location.getWorld().isChunkLoaded(
                location.getBlockX() >> 4,
                location.getBlockZ() >> 4);
    }

    public static double getRenderDistance() {
        return NovaRelics.getInstance().getConfigManager()
                .getMainConfig().getDouble("aura.render-distance", 32);
    }
}
