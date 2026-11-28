package dev.aponder.novarelics.util;

import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.potion.PotionEffectType;

import java.lang.reflect.Method;
import java.util.Locale;
import java.util.Map;

/**
 * Version-independent lookups (NR-016).
 *
 * <p>Several Bukkit constants were renamed (1.20.5: potion effects, particles) or turned from
 * enums into registry interfaces (1.21.3: Attribute, Sound). Referencing them directly links only
 * on some versions, or relies on the server's legacy bytecode rewriting. Everything here resolves
 * by namespaced key or by name at runtime, so the same bytecode links on 1.20 → 26.x.
 */
public final class Compat {

    private Compat() { }

    // ---------------------------------------------------------------- attributes

    private static final Attribute MAX_HEALTH = resolveAttribute("max_health", "generic.max_health");

    private static Attribute resolveAttribute(String... keys) {
        for (String k : keys) {
            Attribute a = Registry.ATTRIBUTE.get(NamespacedKey.minecraft(k));
            if (a != null) return a;
        }
        return null;
    }

    /** The entity's max health, or 20 if the attribute is unavailable. */
    public static double maxHealth(LivingEntity entity) {
        if (MAX_HEALTH == null) return 20.0;
        AttributeInstance inst = entity.getAttribute(MAX_HEALTH);
        return inst != null ? inst.getValue() : 20.0;
    }

    // ---------------------------------------------------------------- potion effects

    /** Legacy Bukkit names (pre-1.20.5) → Minecraft keys. */
    private static final Map<String, String> LEGACY_EFFECTS = Map.ofEntries(
            Map.entry("SLOW", "slowness"),
            Map.entry("FAST_DIGGING", "haste"),
            Map.entry("SLOW_DIGGING", "mining_fatigue"),
            Map.entry("INCREASE_DAMAGE", "strength"),
            Map.entry("HEAL", "instant_health"),
            Map.entry("HARM", "instant_damage"),
            Map.entry("JUMP", "jump_boost"),
            Map.entry("CONFUSION", "nausea"),
            Map.entry("DAMAGE_RESISTANCE", "resistance"));

    /**
     * Resolves a potion effect from a config name: Minecraft key ("slowness", "minecraft:slowness"),
     * modern constant name ("SLOWNESS") or legacy constant name ("SLOW"). Null if unknown.
     */
    @SuppressWarnings("deprecation")
    public static PotionEffectType potionEffect(String name) {
        if (name == null || name.isBlank()) return null;
        // The name as written first: keys may legally contain '-' ("myplugin:frost-bite").
        PotionEffectType exact = byKey(name.trim().toLowerCase(Locale.ROOT));
        if (exact != null) return exact;
        // NR-049: then "Night Vision" / "night-vision" style names; anything still malformed is unknown, not an exception
        String norm = normalize(name);
        String upper = norm.toUpperCase(Locale.ROOT);
        PotionEffectType type = byKey(LEGACY_EFFECTS.getOrDefault(upper, norm));
        if (type != null) return type;
        try {
            return PotionEffectType.getByName(upper);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static PotionEffectType byKey(String key) {
        NamespacedKey nk = toKey(key);
        return nk == null ? null : PotionEffectType.getByKey(nk);
    }

    /** Lower-case, trimmed, with spaces and dashes read as underscores ("Fire Aspect" -> "fire_aspect"). */
    public static String normalize(String name) {
        return name.trim().replace(' ', '_').replace('-', '_').toLowerCase(Locale.ROOT);
    }

    /** A namespaced key from "name" or "ns:name", or null when it is not a valid key. */
    public static NamespacedKey toKey(String key) {
        try {
            return key.contains(":") ? NamespacedKey.fromString(key) : NamespacedKey.minecraft(key);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    // ---------------------------------------------------------------- sounds

    private static final Method SOUND_VALUE_OF = findSoundValueOf();

    private static Method findSoundValueOf() {
        try {
            return Sound.class.getMethod("valueOf", String.class);
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    /**
     * Resolves a Bukkit sound constant name ("ENTITY_BLAZE_SHOOT"). {@code Sound} is an enum before
     * 1.21.3 and an interface after, so {@code Sound.valueOf} is invoked reflectively: a direct call
     * would be compiled for exactly one of the two shapes. Returns null if unknown.
     */
    public static Sound sound(String name) {
        if (name == null || SOUND_VALUE_OF == null) return null;
        try {
            return (Sound) SOUND_VALUE_OF.invoke(null, name.trim().toUpperCase(Locale.ROOT));
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }
}
