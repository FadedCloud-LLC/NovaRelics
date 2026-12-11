package dev.aponder.novarelics.triggers;

import dev.aponder.novarelics.support.PluginTestBase;
import dev.aponder.novarelics.support.Relics;
import dev.aponder.novarelics.trigger.impl.*;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.GrindstoneInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.SmithingInventory;
import org.bukkit.inventory.meta.Damageable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Trigger listeners not covered by {@link TriggerTest}. Workstation and fishing events are
 * Mockito doubles handed straight to the listener: their constructors differ between API
 * versions, and only the accessors the listener reads matter.
 */
class MoreTriggerTest extends PluginTestBase {

    private PlayerMock p;
    private ItemStack probe;

    @BeforeEach
    void setUpProbe() {
        installRelic("probe2", Relics.probe("probe2", 0, "ANVIL", "GRINDSTONE", "SMITHING_TABLE", "FISH",
                "PROJECTILE_HIT", "PLAYER_DEATH", "KILL_PLAYER", "ENTITY_DAMAGE", "JUMP"));
        p = player();
        probe = relic("probe2");
        messages(p);
    }

    private List<String> fired() {
        return messages(p).stream().filter(m -> m.startsWith("fired ")).map(m -> m.substring(6)).toList();
    }

    private InventoryClickEvent click(org.bukkit.inventory.Inventory inv, int rawSlot) {
        InventoryClickEvent e = mock(InventoryClickEvent.class);
        when(e.getWhoClicked()).thenReturn(p);
        when(e.getInventory()).thenReturn(inv);
        when(e.getRawSlot()).thenReturn(rawSlot);
        return e;
    }

    // ---- anvil ---------------------------------------------------------------------------------

    private AnvilInventory anvil(ItemStack first, ItemStack second, ItemStack result) {
        AnvilInventory inv = mock(AnvilInventory.class);
        when(inv.getType()).thenReturn(InventoryType.ANVIL);
        when(inv.getItem(0)).thenReturn(first);
        when(inv.getItem(1)).thenReturn(second);
        when(inv.getItem(2)).thenReturn(result);
        return inv;
    }

    @Test
    @DisplayName("ANVIL fires when the result is taken with the relic in the second slot")
    void anvilResultTaken() {
        AnvilTrigger t = listener(AnvilTrigger.class);
        t.onClick(click(anvil(new ItemStack(Material.IRON_SWORD), probe, new ItemStack(Material.IRON_SWORD)), 2));
        assertEquals(List.of("ANVIL"), fired());
    }

    @Test
    void anvilIgnoresOtherSlotsEmptyResultAndNonRelics() {
        AnvilTrigger t = listener(AnvilTrigger.class);
        t.onClick(click(anvil(null, probe, new ItemStack(Material.IRON_SWORD)), 0));
        t.onClick(click(anvil(null, probe, null), 2));
        t.onClick(click(anvil(null, probe, new ItemStack(Material.AIR)), 2));
        t.onClick(click(anvil(null, new ItemStack(Material.STICK), new ItemStack(Material.IRON_SWORD)), 2));
        t.onClick(click(anvil(null, null, new ItemStack(Material.IRON_SWORD)), 2));
        AnvilInventory chest = anvil(null, probe, new ItemStack(Material.IRON_SWORD));
        when(chest.getType()).thenReturn(InventoryType.CHEST);
        t.onClick(click(chest, 2));
        assertTrue(fired().isEmpty());
    }

    @Test
    @DisplayName("Anvil prepare runs FULL_REPAIR for a relic in the second slot and sets the result")
    void anvilPrepareRepairs() {
        installRelic("mender", Relics.single("mender", "ANVIL", "FULL_REPAIR", "xp-cost: 3"));
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
        Damageable d = (Damageable) sword.getItemMeta();
        d.setDamage(500);
        sword.setItemMeta(d);
        AnvilInventory inv = anvil(sword, relic("mender"), null);
        PrepareAnvilEvent e = mock(PrepareAnvilEvent.class);
        when(e.getInventory()).thenReturn(inv);
        when(e.getViewers()).thenReturn(List.of(p));

        listener(AnvilTrigger.class).onPrepare(e);

        verify(e).setResult(argThat(r -> r != null && ((Damageable) r.getItemMeta()).getDamage() == 0));
        verify(inv).setRepairCost(3);
    }

    @Test
    void anvilPrepareWithoutViewerOrRelicDoesNothing() {
        AnvilInventory withRelic = anvil(null, probe, null), withStick = anvil(null, new ItemStack(Material.STICK), null);
        PrepareAnvilEvent e = mock(PrepareAnvilEvent.class);
        when(e.getInventory()).thenReturn(withRelic);
        when(e.getViewers()).thenReturn(List.of());
        listener(AnvilTrigger.class).onPrepare(e);
        when(e.getInventory()).thenReturn(withStick);
        when(e.getViewers()).thenReturn(List.of(p));
        listener(AnvilTrigger.class).onPrepare(e);
        verify(e, never()).setResult(any());
    }

    // ---- grindstone / smithing -----------------------------------------------------------------

    @Test
    void grindstoneFiresForRelicInEitherInputOnResultSlotOnly() {
        GrindstoneInventory inv = mock(GrindstoneInventory.class);
        when(inv.getType()).thenReturn(InventoryType.GRINDSTONE);
        when(inv.getItem(1)).thenReturn(probe);
        GrindstoneTrigger t = listener(GrindstoneTrigger.class);
        t.onClick(click(inv, 0));
        assertTrue(fired().isEmpty());
        t.onClick(click(inv, 2));
        assertEquals(List.of("GRINDSTONE"), fired());
    }

    @Test
    void smithingFiresForRelicInputOnResultSlotOnly() {
        SmithingInventory inv = mock(SmithingInventory.class);
        when(inv.getType()).thenReturn(InventoryType.SMITHING);
        when(inv.getItem(1)).thenReturn(probe);
        when(inv.getItem(2)).thenReturn(new ItemStack(Material.NETHERITE_INGOT));
        SmithingTableTrigger t = listener(SmithingTableTrigger.class);
        t.onClick(click(inv, 1));
        assertTrue(fired().isEmpty());
        t.onClick(click(inv, 3));
        assertEquals(List.of("SMITHING_TABLE"), fired());
    }

    // ---- fishing / projectiles / combat --------------------------------------------------------

    @ParameterizedTest
    @EnumSource(PlayerFishEvent.State.class)
    @DisplayName("FISH fires only for a catch")
    void fishOnlyOnCatch(PlayerFishEvent.State state) {
        p.getInventory().setItemInMainHand(probe);
        PlayerFishEvent e = mock(PlayerFishEvent.class);
        when(e.getPlayer()).thenReturn(p);
        when(e.getState()).thenReturn(state);
        listener(FishTrigger.class).onFish(e);
        boolean caught = state == PlayerFishEvent.State.CAUGHT_FISH || state == PlayerFishEvent.State.CAUGHT_ENTITY;
        assertEquals(caught ? List.of("FISH") : List.of(), fired());
    }

    @Test
    void projectileHitFiresForPlayerShooterOnly() {
        p.getInventory().setItemInMainHand(probe);
        Arrow arrow = mock(Arrow.class);
        ProjectileHitEvent e = mock(ProjectileHitEvent.class);
        when(e.getEntity()).thenReturn(arrow);
        when(arrow.getShooter()).thenReturn(mock(Zombie.class));
        listener(ProjectileHitTrigger.class).onHit(e);
        assertTrue(fired().isEmpty());
        when(arrow.getShooter()).thenReturn(p);
        listener(ProjectileHitTrigger.class).onHit(e);
        assertEquals(List.of("PROJECTILE_HIT"), fired());
    }

    @Test
    void playerDeathAndKillPlayer() {
        p.getInventory().setItemInMainHand(probe);
        PlayerDeathEvent death = mock(PlayerDeathEvent.class);
        when(death.getEntity()).thenReturn(p);
        listener(PlayerDeathTrigger.class).onDeath(death);
        assertEquals(List.of("PLAYER_DEATH"), fired());

        Player victim = mock(Player.class);
        EntityDeathEvent kill = mock(EntityDeathEvent.class);
        when(kill.getEntity()).thenReturn(victim);
        listener(KillPlayerTrigger.class).onPlayerDeath(kill);
        assertTrue(fired().isEmpty(), "no killer: nothing fires");
        when(victim.getKiller()).thenReturn(p);
        listener(KillPlayerTrigger.class).onPlayerDeath(kill);
        assertEquals(List.of("KILL_PLAYER"), fired());

        Zombie mob = mock(Zombie.class);
        when(kill.getEntity()).thenReturn(mob);
        listener(KillPlayerTrigger.class).onPlayerDeath(kill);
        assertTrue(fired().isEmpty(), "mob deaths are KILL_MOB, not KILL_PLAYER");
    }

    @Test
    void entityDamageFiresForPlayerDamagerHoldingTheRelic() {
        EntityDamageByEntityEvent e = mock(EntityDamageByEntityEvent.class);
        when(e.getDamager()).thenReturn(p);
        listener(EntityDamageTrigger.class).onDamageByPlayer(e);
        assertTrue(fired().isEmpty(), "relic not in hand");
        p.getInventory().setItemInMainHand(probe);
        listener(EntityDamageTrigger.class).onDamageByPlayer(e);
        assertEquals(List.of("ENTITY_DAMAGE"), fired());
        when(e.getDamager()).thenReturn(mock(Zombie.class));
        listener(EntityDamageTrigger.class).onDamageByPlayer(e);
        assertTrue(fired().isEmpty());
    }

    // ---- jump ----------------------------------------------------------------------------------

    @Test
    @DisplayName("JUMP fires on leaving the ground upwards, not on falling or walking")
    void jumpDetection() {
        p.getInventory().setItemInMainHand(probe);
        PlayerMock spy = spy(p);
        JumpTrigger t = listener(JumpTrigger.class);
        Location ground = new Location(world, 0, 5, 0), up = new Location(world, 0, 5.4, 0), down = new Location(world, 0, 4.6, 0);

        doReturn(true).when(spy).isOnGround();
        t.onMove(new PlayerMoveEvent(spy, ground, ground.clone().add(1, 0, 0)));
        doReturn(false).when(spy).isOnGround();
        t.onMove(new PlayerMoveEvent(spy, ground, down));
        assertTrue(fired().isEmpty(), "falling off a ledge is not a jump");

        doReturn(true).when(spy).isOnGround();
        t.onMove(new PlayerMoveEvent(spy, ground, ground));
        doReturn(false).when(spy).isOnGround();
        t.onMove(new PlayerMoveEvent(spy, ground, up));
        assertEquals(List.of("JUMP"), fired());
        t.onMove(new PlayerMoveEvent(spy, up, up.clone().add(0, 0.2, 0)));
        assertTrue(fired().isEmpty(), "still airborne: fires once per jump");
    }
}
