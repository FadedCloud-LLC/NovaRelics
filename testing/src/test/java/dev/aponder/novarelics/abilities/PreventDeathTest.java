package dev.aponder.novarelics.abilities;

import dev.aponder.novarelics.support.PluginTestBase;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.junit.jupiter.api.Assertions.*;

/**
 * PREVENT_DEATH acts on the lethal hit (EntityDamageEvent) so it works on Spigot as well as Paper
 * (NR-003): cancelling PlayerDeathEvent is Paper-only.
 */
class PreventDeathTest extends PluginTestBase {

    private PlayerMock p;

    private static String phoenix(int chance) {
        return """
                id: phoenix
                material: BLAZE_ROD
                triggers:
                  PLAYER_DEATH:
                    - type: PREVENT_DEATH
                      heal-to: 6
                      chance: %d
                    - type: MESSAGE
                      message: "rose from the ashes"
                cooldown:
                  type: PER_PLAYER
                  duration: 120
                  shared-key: ""
                """.formatted(chance);
    }

    @BeforeEach
    void setUp() {
        installRelic("phoenix", phoenix(100));
        p = player();
        p.setGameMode(GameMode.SURVIVAL);
        p.getInventory().setItemInMainHand(relic("phoenix"));
        p.setHealth(4);
        messages(p);
    }

    private EntityDamageEvent hit(double damage) {
        EntityDamageEvent e = new EntityDamageEvent(p, EntityDamageEvent.DamageCause.FALL,
                DamageSource.builder(DamageType.FALL).build(), damage);
        server.getPluginManager().callEvent(e);
        return e;
    }

    @Test
    @DisplayName("NR-003 lethal hit is cancelled, player healed, other abilities run, cooldown starts")
    void lethalHitIsPrevented() {
        EntityDamageEvent e = hit(10);
        assertTrue(e.isCancelled(), "lethal damage cancelled");
        assertEquals(6, p.getHealth(), 1e-9);
        assertTrue(messages(p).contains("rose from the ashes"), "remaining PLAYER_DEATH abilities ran");
        assertTrue(plugin.getCooldownManager().isOnCooldown(p, plugin.getRelicManager().getRelic("phoenix")));
    }

    @Test
    void nonLethalHitIsIgnored() {
        EntityDamageEvent e = hit(2);
        assertFalse(e.isCancelled());
        assertFalse(plugin.getCooldownManager().isOnCooldown(p, plugin.getRelicManager().getRelic("phoenix")));
    }

    @Test
    void totemOfUndyingTakesPrecedence() {
        p.getInventory().setItemInOffHand(new ItemStack(Material.TOTEM_OF_UNDYING));
        EntityDamageEvent e = hit(10);
        assertFalse(e.isCancelled(), "vanilla totem handles it");
        assertFalse(plugin.getCooldownManager().isOnCooldown(p, plugin.getRelicManager().getRelic("phoenix")));
    }

    @Test
    void onlyOncePerCooldown() {
        assertTrue(hit(10).isCancelled());
        p.setHealth(4);
        assertFalse(hit(10).isCancelled(), "second lethal hit within the cooldown is not prevented");
    }

    @Test
    void failedChanceRollDoesNotSave() {
        installRelic("phoenix", phoenix(0));
        p.getInventory().setItemInMainHand(relic("phoenix"));
        assertFalse(hit(10).isCancelled());
        assertFalse(plugin.getCooldownManager().isOnCooldown(p, plugin.getRelicManager().getRelic("phoenix")));
    }

    @Test
    void relicPermissionIsRespected() {
        installRelic("phoenix", phoenix(100).replace("material: BLAZE_ROD", "material: BLAZE_ROD\npermission: relic.phoenix"));
        p.getInventory().setItemInMainHand(relic("phoenix"));
        assertFalse(hit(10).isCancelled());
    }

    @Test
    void alreadyCancelledDamageIsIgnored() {
        EntityDamageEvent e = new EntityDamageEvent(p, EntityDamageEvent.DamageCause.FALL,
                DamageSource.builder(DamageType.FALL).build(), 10);
        e.setCancelled(true);
        server.getPluginManager().callEvent(e);
        assertFalse(plugin.getCooldownManager().isOnCooldown(p, plugin.getRelicManager().getRelic("phoenix")));
    }
}
