package dev.aponder.novarelics.compat;

import dev.aponder.novarelics.relic.RelicDefinition;
import dev.aponder.novarelics.support.PluginTestBase;
import dev.aponder.novarelics.util.Compat;
import dev.aponder.novarelics.util.MiniMsg;
import dev.aponder.novarelics.util.ParticleUtil;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.potion.PotionEffectType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

/** Version-independent lookups and text/skull handling (NR-009, NR-015, NR-016). */
class CompatTest extends PluginTestBase {

    // ---------------------------------------------------------------- NR-016

    @ParameterizedTest(name = "potion effect \"{0}\" -> {1}")
    @CsvSource({"SLOW,slowness", "SLOWNESS,slowness", "slowness,slowness", "minecraft:slowness,slowness",
            "CONFUSION,nausea", "NAUSEA,nausea", "HARM,instant_damage", "INSTANT_DAMAGE,instant_damage",
            "SLOW_DIGGING,mining_fatigue", "INCREASE_DAMAGE,strength", "JUMP,jump_boost", "SPEED,speed"})
    void potionEffectsResolveFromLegacyModernAndKeyNames(String name, String key) {
        PotionEffectType type = Compat.potionEffect(name);
        assertNotNull(type, name);
        assertEquals(key, type.getKey().getKey());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "NOT_AN_EFFECT", "minecraft:nope", "bad key!", "x:y:z"})
    @DisplayName("NR-049 unknown or malformed effect names are null, never an exception")
    void unknownPotionEffectIsNull(String name) {
        assertNull(assertDoesNotThrow(() -> Compat.potionEffect(name)));
        assertNull(Compat.potionEffect(null));
    }

    @Test
    void potionEffectNamesWithSpacesOrDashes() {
        assertEquals("night_vision", Compat.potionEffect("Night Vision").getKey().getKey());
        assertEquals("night_vision", Compat.potionEffect("night-vision").getKey().getKey());
    }

    @Test
    void soundResolvesByNameOrNull() {
        assertNotNull(Compat.sound("ENTITY_BLAZE_SHOOT"));
        assertNotNull(Compat.sound("entity_experience_orb_pickup"));
        assertNull(Compat.sound("custom.resourcepack.sound"));
        assertNull(Compat.sound(null));
    }

    @Test
    void maxHealthIsReadWithoutRenamedConstant() {
        assertEquals(20.0, Compat.maxHealth(player()), 1e-9);
    }

    @ParameterizedTest(name = "particle \"{0}\" resolves")
    @ValueSource(strings = {"ENCHANT", "ENCHANTMENT_TABLE", "TOTEM", "TOTEM_OF_UNDYING", "REDSTONE", "DUST",
            "SPELL_WITCH", "WITCH", "EXPLOSION_NORMAL", "POOF", "flame"})
    void particleAliasesWorkBothWays(String name) {
        Particle p = ParticleUtil.getParticle(name);
        assertNotNull(p);
        if (!name.startsWith("ENCHANT")) {
            assertNotEquals(ParticleUtil.ENCHANT_PARTICLE, p, name + " must not fall back to ENCHANT");
        }
    }

    @Test
    void particlesNeedingDataDoNotThrow() {
        var p = player();
        assertDoesNotThrow(() -> ParticleUtil.spawnForNearby(p.getLocation(), ParticleUtil.DUST_PARTICLE,
                5, 0, 0, 0, 0, 32));
        assertDoesNotThrow(() -> ParticleUtil.spawnForNearby(p.getLocation(), Particle.BLOCK,
                5, 0, 0, 0, 0, 32));
    }

    @Test
    @DisplayName("NR-016 Cure resolves negative effects by key")
    void cureKnowsRenamedEffects() {
        var p = player();
        p.addPotionEffect(new org.bukkit.potion.PotionEffect(Compat.potionEffect("slowness"), 200, 0));
        p.addPotionEffect(new org.bukkit.potion.PotionEffect(Compat.potionEffect("nausea"), 200, 0));
        var relicDef = new RelicDefinition("unit");
        plugin.getAbilityRegistry().fire(new dev.aponder.novarelics.ability.AbilityConfig("CURE", java.util.Map.of()),
                new dev.aponder.novarelics.ability.AbilityContext(p, relicDef, null,
                        dev.aponder.novarelics.trigger.TriggerType.RIGHT_CLICK, null));
        assertTrue(p.getActivePotionEffects().isEmpty());
    }

    // ---------------------------------------------------------------- NR-015

    private static final String URL = "https://textures.minecraft.net/texture/"
            + "4f1ab9b0c39d6a8b8d0b2e3e5b7c1a0d6c0f6a7e1b2c3d4e5f60718293a4b5c6";

    private ItemStack skullRelic(String texture) {
        RelicDefinition def = new RelicDefinition("head");
        def.setSkullTexture(texture);
        return plugin.getRelicManager().buildItem(def);
    }

    /**
     * MockBukkit limitation: SkullMeta#setOwnerProfile converts the profile to Paper's type and
     * drops its textures, so the skin URL itself can only be checked on a real server. Here we
     * verify input parsing (SkullTextureUtilTest) and that a deterministic profile is applied.
     */
    @ParameterizedTest(name = "NR-015 skull profile from {0}")
    @ValueSource(strings = {"url", "hash", "base64"})
    void skullProfileApplied(String form) {
        String input = switch (form) {
            case "url" -> URL;
            case "hash" -> URL.substring(URL.lastIndexOf('/') + 1);
            default -> Base64.getEncoder().encodeToString(
                    ("{\"textures\":{\"SKIN\":{\"url\":\"" + URL + "\"}}}").getBytes(StandardCharsets.UTF_8));
        };
        ItemStack head = skullRelic(input);
        assertEquals(Material.PLAYER_HEAD, head.getType());
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        assertNotNull(meta.getOwnerProfile(), "profile set");
        assertEquals(java.util.UUID.nameUUIDFromBytes(("NovaRelics:" + URL).getBytes(StandardCharsets.UTF_8)),
                meta.getOwnerProfile().getUniqueId(), "deterministic profile id derived from the texture");
    }

    @Test
    @DisplayName("NR-015 identical skull relics stack")
    void identicalSkullsAreSimilar() {
        assertTrue(skullRelic(URL).isSimilar(skullRelic(URL)));
    }

    @Test
    void invalidTextureStillGivesAHead() {
        ItemStack head = skullRelic("definitely not a texture");
        assertEquals(Material.PLAYER_HEAD, head.getType());
    }

    // ---------------------------------------------------------------- NR-009

    @ParameterizedTest(name = "legacy \"{0}\"")
    @CsvSource({"'&aGreen','§aGreen'", "'&lBold','§lBold'", "'&c&lRed bold','§c§lRed bold'"})
    void ampersandCodes(String input, String expected) {
        assertEquals(expected, MiniMsg.toLegacy(input));
    }

    @Test
    @DisplayName("NR-009 hex survives without relying on the platform serializer")
    void hexIsExplicit() {
        assertTrue(MiniMsg.toLegacy("<#FF6600>x").startsWith("§x§f§f§6§6§0§0"),
                MiniMsg.toLegacy("<#FF6600>x").replace('§', '&'));
    }

    @Test
    void plainAmpersandUntouched() {
        assertEquals("Fish & Chips", MiniMsg.toLegacy("Fish & Chips"));
    }
}
