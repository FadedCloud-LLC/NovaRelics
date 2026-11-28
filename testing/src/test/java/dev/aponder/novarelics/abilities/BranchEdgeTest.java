package dev.aponder.novarelics.abilities;

import dev.aponder.novarelics.ability.AbilityConfig;
import dev.aponder.novarelics.ability.AbilityContext;
import dev.aponder.novarelics.relic.RelicDefinition;
import dev.aponder.novarelics.support.PluginTestBase;
import dev.aponder.novarelics.support.Relics;
import dev.aponder.novarelics.trigger.TriggerType;
import dev.aponder.novarelics.trigger.impl.MoveTrigger;
import dev.aponder.novarelics.util.BlockActions;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.Event;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Remaining decision branches of abilities and their helpers. */
class BranchEdgeTest extends PluginTestBase {

    private PlayerMock p;

    @BeforeEach
    void setUp() {
        p = player();
        p.setGameMode(GameMode.SURVIVAL);
        p.teleport(new Location(world, 0.5, 5, 0.5));
        messages(p);
    }

    private boolean run(String type, Event event, Object... kv) {
        Map<String, Object> params = new HashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) params.put((String) kv[i], kv[i + 1]);
        return plugin.getAbilityRegistry().fire(new AbilityConfig(type, params),
                new AbilityContext(p, new RelicDefinition("unit"), p.getInventory().getItemInMainHand(), TriggerType.BREAK_BLOCK, event));
    }

    // ---- DOUBLE_DROPS filters -----------------------------------------------------------------

    private BlockBreakEvent breakOf(Material type, List<ItemStack> drops) {
        World w = mock(World.class);
        Block b = mock(Block.class);
        when(b.getType()).thenReturn(type);
        when(b.getWorld()).thenReturn(w);
        when(b.getLocation()).thenReturn(new Location(w, 0, 0, 0));
        when(b.getDrops(any())).thenReturn(drops);
        return new BlockBreakEvent(b, p);
    }

    @Test
    void doubleDropsBlockWhitelist() {
        assertFalse(run("DOUBLE_DROPS", breakOf(Material.COAL_ORE, List.of(new ItemStack(Material.COAL))),
                "blocks", List.of("IRON_ORE")));
        assertTrue(run("DOUBLE_DROPS", breakOf(Material.COAL_ORE, List.of(new ItemStack(Material.COAL))),
                "blocks", List.of("coal_ore")));
    }

    @Test
    void doubleDropsRequiresSilkTouchWhenConfigured() {
        assertFalse(run("DOUBLE_DROPS", breakOf(Material.COAL_ORE, List.of(new ItemStack(Material.COAL))),
                "requires-silk-touch", true));
        ItemStack pick = new ItemStack(Material.DIAMOND_PICKAXE);
        pick.addUnsafeEnchantment(Enchantment.SILK_TOUCH, 1);
        p.getInventory().setItemInMainHand(pick);
        assertTrue(run("DOUBLE_DROPS", breakOf(Material.COAL_ORE, List.of(new ItemStack(Material.COAL))),
                "requires-silk-touch", true));
    }

    @Test
    void doubleDropsSkipsNullAndAirDrops() {
        java.util.ArrayList<ItemStack> drops = new java.util.ArrayList<>();
        drops.add(null);
        drops.add(new ItemStack(Material.AIR));
        assertFalse(run("DOUBLE_DROPS", breakOf(Material.STONE, drops)));
    }

    // ---- FULL_REPAIR prepare / execute ---------------------------------------------------------

    private PrepareAnvilEvent anvil(ItemStack target) {
        AnvilInventory inv = mock(AnvilInventory.class);
        when(inv.getItem(0)).thenReturn(target);
        PrepareAnvilEvent e = mock(PrepareAnvilEvent.class);
        when(e.getInventory()).thenReturn(inv);
        return e;
    }

    private boolean prepare(PrepareAnvilEvent e) {
        return plugin.getAbilityRegistry().firePrepare(new AbilityConfig("FULL_REPAIR", new HashMap<>()),
                new AbilityContext(p, new RelicDefinition("unit"), null, TriggerType.ANVIL, e));
    }

    @Test
    void fullRepairPrepareRejectsNothingToRepair() {
        assertFalse(prepare(null), "wrong event type");
        assertFalse(prepare(anvil(new ItemStack(Material.STONE))), "not a tool");
        assertFalse(prepare(anvil(new ItemStack(Material.IRON_SWORD))), "already at full durability");
        assertFalse(prepare(anvil(null)));
    }

    @Test
    void fullRepairSuccessNamesTheItem() {
        ItemStack sword = new ItemStack(Material.IRON_SWORD);
        ItemMeta m = sword.getItemMeta();
        m.setDisplayName("Blade of Tests");
        ((Damageable) m).setDamage(40);
        sword.setItemMeta(m);
        AbilityContext ctx = new AbilityContext(p, new RelicDefinition("unit"), null, TriggerType.ANVIL, anvil(sword));
        AbilityConfig cfg = new AbilityConfig("FULL_REPAIR", new HashMap<>());
        assertTrue(plugin.getAbilityRegistry().firePrepare(cfg, ctx));
        assertTrue(plugin.getAbilityRegistry().fire(cfg, ctx));
        assertTrue(messages(p).stream().anyMatch(s -> s.contains("Blade of Tests")));
    }

    @Test
    @DisplayName("NR-052 the anvil click names the repaired item, even when the relic name has legacy colours")
    void fullRepairClickPhaseNamesTheRepairedItem() {
        // Found on a real Paper 1.21.11 server: the click runs in a fresh context, so the message used the
        // relic (Mending Wool) and fed its §-coded name to MiniMessage, which throws on legacy codes.
        ItemStack wool = plugin.getRelicManager().buildItem("mending_wool");
        assertTrue(wool.getItemMeta().getDisplayName().indexOf('§') >= 0, "precondition: built relics carry legacy names");
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
        ItemMeta m = sword.getItemMeta();
        m.setDisplayName("§6Golden §lEdge");
        ((Damageable) m).setDamage(500);
        sword.setItemMeta(m);

        AbilityConfig cfg = new AbilityConfig("FULL_REPAIR", new HashMap<>());
        RelicDefinition relic = plugin.getRelicManager().getRelic("mending_wool");
        assertTrue(plugin.getAbilityRegistry().firePrepare(cfg, new AbilityContext(p, relic, wool, TriggerType.ANVIL, anvil(sword))));

        AnvilInventory inv = mock(AnvilInventory.class);
        when(inv.getItem(0)).thenReturn(sword);
        when(inv.getItem(1)).thenReturn(wool);
        org.bukkit.event.inventory.InventoryClickEvent click = mock(org.bukkit.event.inventory.InventoryClickEvent.class);
        when(click.getInventory()).thenReturn(inv);
        assertTrue(plugin.getAbilityRegistry().fire(cfg, new AbilityContext(p, relic, wool, TriggerType.ANVIL, click)),
                "the success message must not throw");
        List<String> out = messages(p);
        assertTrue(out.stream().anyMatch(s -> s.contains("Golden Edge")), "names the sword: " + out);
        String roundTrip = dev.aponder.novarelics.util.MiniMsg.toLegacy(
                dev.aponder.novarelics.util.MiniMsg.fromLegacy("§6Golden §lEdge"));
        assertTrue(roundTrip.contains("§6") && roundTrip.contains("§l") && roundTrip.contains("Golden"),
                "legacy colours survive the conversion: " + roundTrip);
        assertEquals("", dev.aponder.novarelics.util.MiniMsg.fromLegacy(null));
        assertEquals("<lt>b>", dev.aponder.novarelics.util.MiniMsg.fromLegacy("<b>").replace("\\<", "<lt>"),
                "text that looks like a tag is escaped, not interpreted");
        assertFalse(out.stream().anyMatch(s -> s.contains("Mending Wool")), "must not name the relic: " + out);
        verify(click, never()).setCancelled(true);
    }

    /** An anvil whose cost slot reads {@code costAfterEvent} after the event, as CraftBukkit leaves it. */
    private AnvilInventory anvilAfterEvent(ItemStack sword, ItemStack shownResult, int costAfterEvent) {
        AnvilInventory inv = mock(AnvilInventory.class);
        when(inv.getItem(0)).thenReturn(sword);
        when(inv.getItem(2)).thenReturn(shownResult);
        when(inv.getRepairCost()).thenReturn(costAfterEvent);
        when(inv.getViewers()).thenReturn(List.of(p));
        return inv;
    }

    private void prepareOn(AnvilInventory inv) {
        PrepareAnvilEvent e = mock(PrepareAnvilEvent.class);
        when(e.getInventory()).thenReturn(inv);
        assertTrue(plugin.getAbilityRegistry().firePrepare(new AbilityConfig("FULL_REPAIR", new HashMap<>()),
                new AbilityContext(p, new RelicDefinition("unit"), null, TriggerType.ANVIL, e)));
    }

    @Test
    @DisplayName("NR-053 the repair cost is re-applied when the server overwrites it after the event (Spigot)")
    void repairCostSurvivesSpigotsOverwrite() {
        // Found on a real Spigot 1.20.1 server: for item pairs vanilla cannot combine, CraftBukkit fires
        // PrepareAnvilEvent and then sets the cost slot to -1, so survival players could never take the result.
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
        ItemMeta m = sword.getItemMeta();
        ((Damageable) m).setDamage(700);
        sword.setItemMeta(m);
        ItemStack repaired = dev.aponder.novarelics.util.ItemUtil.fullyRepair(sword);

        AnvilInventory spigot = anvilAfterEvent(sword, repaired, -1);
        prepareOn(spigot);
        verify(spigot, times(1)).setRepairCost(1);
        server.getScheduler().performOneTick();
        verify(spigot, times(2)).setRepairCost(1);

        AnvilInventory paper = anvilAfterEvent(sword, repaired, 1);   // cost kept: nothing to redo
        prepareOn(paper);
        server.getScheduler().performOneTick();
        verify(paper, times(1)).setRepairCost(1);

        AnvilInventory changed = anvilAfterEvent(sword, null, -1);    // inputs changed before the tick
        prepareOn(changed);
        server.getScheduler().performOneTick();
        verify(changed, times(1)).setRepairCost(1);
    }

    // ---- PHANTOM_STRIKE landing spot ------------------------------------------------------------

    private boolean strikeAt(org.bukkit.entity.Zombie z) {
        PlayerMock spy = spy(p);
        World w = spy(world);
        doReturn(w).when(spy).getWorld();
        org.bukkit.util.RayTraceResult hit = new org.bukkit.util.RayTraceResult(z.getLocation().toVector(), z);
        doReturn(hit).when(w).rayTrace(any(), any(), anyDouble(), any(), anyBoolean(), anyDouble(), any());
        return plugin.getAbilityRegistry().fire(new AbilityConfig("PHANTOM_STRIKE", new HashMap<>()),
                new AbilityContext(spy, new RelicDefinition("unit"), null, TriggerType.RIGHT_CLICK, null));
    }

    @Test
    @DisplayName("PHANTOM_STRIKE never lands the player in water or lava")
    void phantomStrikeRefusesLiquids() {
        // zombie at z=6.5 facing south (yaw 0): "behind" is 1.5 blocks north, the block at z=5
        var z = world.spawn(new Location(world, 0.5, 5, 6.5, 0, 0), org.bukkit.entity.Zombie.class);
        for (int y = 5; y <= 6; y++) world.getBlockAt(0, y, 5).setType(Material.AIR);
        assertTrue(strikeAt(z), "positive control: open air behind the target");
        for (Material liquid : new Material[]{Material.WATER, Material.LAVA}) {
            world.getBlockAt(0, 5, 5).setType(liquid);
            assertFalse(strikeAt(z), "would land in " + liquid);
            world.getBlockAt(0, 5, 5).setType(Material.AIR);
            world.getBlockAt(0, 6, 5).setType(liquid);
            assertFalse(strikeAt(z), "head would be in " + liquid);
            world.getBlockAt(0, 6, 5).setType(Material.AIR);
        }
    }

    // ---- BlockActions ----------------------------------------------------------------------------

    @Test
    @DisplayName("A cascade stops when the tool breaks or is swapped, and never recurses")
    void cascadeStopsOnToolChangeAndDoesNotRecurse() {
        p.getInventory().setItemInMainHand(new ItemStack(Material.IRON_PICKAXE));
        Block a = world.getBlockAt(10, 5, 10), b = world.getBlockAt(11, 5, 10), air = world.getBlockAt(12, 5, 10);
        a.setType(Material.STONE);
        b.setType(Material.STONE);
        air.setType(Material.AIR);
        PlayerMock spy = spy(p);
        doAnswer(inv -> {
            ((Block) inv.getArgument(0)).setType(Material.AIR);
            spy.getInventory().setItemInMainHand(null);   // the pickaxe broke on the first block
            return true;
        }).when(spy).breakBlock(any());
        assertEquals(1, BlockActions.breakAsPlayer(spy, List.of(air, a, b)));
        assertEquals(Material.STONE, b.getType());

        doAnswer(inv -> BlockActions.breakAsPlayer(spy, List.of(b)) == 0).when(spy).breakBlock(any());
        spy.getInventory().setItemInMainHand(new ItemStack(Material.IRON_PICKAXE));
        assertEquals(1, BlockActions.breakAsPlayer(spy, List.of(a.getType().isAir() ? b : a)),
                "the nested call returned 0 (no recursion), so the outer break counted once");
    }

    @Test
    void placeIsDeniedWhenAnotherPluginCancels() {
        server.getPluginManager().registerEvents(new org.bukkit.event.Listener() {
            @org.bukkit.event.EventHandler
            public void deny(org.bukkit.event.block.BlockPlaceEvent e) { e.setCancelled(true); }
        }, plugin);
        Block target = world.getBlockAt(3, 5, 3);
        target.setType(Material.AIR);
        assertFalse(BlockActions.placeAsPlayer(p, target, Material.COBWEB));
        assertEquals(Material.AIR, target.getType());
    }

    // ---- MOVE ------------------------------------------------------------------------------------

    @Test
    @DisplayName("MOVE ignores pure head rotation")
    void moveIgnoresRotation() {
        installRelic("walker", Relics.probe("walker", 0, "MOVE"));
        p.getInventory().setItemInMainHand(relic("walker"));
        messages(p);
        Location from = p.getLocation().clone();
        Location turned = from.clone();
        turned.setYaw(from.getYaw() + 90);
        listener(MoveTrigger.class).onMove(new PlayerMoveEvent(p, from, turned));
        assertTrue(messages(p).stream().noneMatch(m -> m.startsWith("fired")));
        listener(MoveTrigger.class).onMove(new PlayerMoveEvent(p, from, from.clone().add(0, 1, 0)));
        assertTrue(messages(p).stream().anyMatch(m -> m.equals("fired MOVE")));
    }
}
