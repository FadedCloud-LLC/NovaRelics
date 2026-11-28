package dev.aponder.novarelics.abilities;

import dev.aponder.novarelics.ability.AbilityConfig;
import dev.aponder.novarelics.ability.AbilityContext;
import dev.aponder.novarelics.relic.RelicDefinition;
import dev.aponder.novarelics.support.PluginTestBase;
import dev.aponder.novarelics.trigger.TriggerType;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Firework;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.Event;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkMeta;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Abilities not covered by {@link AbilityTest}: happy paths, edge cases and parameter validation. */
class MoreAbilityTest extends PluginTestBase {

    private PlayerMock p;
    private RelicDefinition relicDef;

    @BeforeEach
    void setUp() {
        p = player();
        p.setGameMode(GameMode.SURVIVAL);
        p.teleport(new Location(world, 0.5, 5, 0.5));
        relicDef = new RelicDefinition("unit");
        relicDef.setDisplayName("Unit Relic");
    }

    private boolean run(Player who, String type, Event event, Object... kv) {
        Map<String, Object> params = new HashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) params.put((String) kv[i], kv[i + 1]);
        AbilityContext ctx = new AbilityContext(who, relicDef, who.getInventory().getItemInMainHand(),
                TriggerType.RIGHT_CLICK, event);
        return plugin.getAbilityRegistry().fire(new AbilityConfig(type, params), ctx);
    }

    private boolean run(String type, Event event, Object... kv) {
        return run(p, type, event, kv);
    }

    private <T extends Entity> T spawn(Class<T> type, double dx) {
        return world.spawn(p.getLocation().clone().add(dx, 0, 0), type);
    }

    // ---- COMMAND -------------------------------------------------------------------------------

    @Test
    @DisplayName("COMMAND runs as the player with placeholders and a stripped leading slash")
    void commandAsPlayer() {
        PlayerMock spy = spy(p);
        assertTrue(run(spy, "COMMAND", null, "commands", List.of("/say %player% %relic% %world%"), "executor", "player"));
        verify(spy).performCommand("say " + p.getName() + " unit world");
    }

    @Test
    @DisplayName("COMMAND as console accepts a single string and can be delayed")
    void commandAsConsoleDelayed() {
        List<String> seen = new ArrayList<>();
        server.getCommandMap().register("test", new org.bukkit.command.Command("nrprobe") {
            @Override public boolean execute(org.bukkit.command.CommandSender s, String l, String[] a) {
                seen.add(s.getName() + ":" + String.join(" ", a));
                return true;
            }
        });
        assertTrue(run("COMMAND", null, "commands", "nrprobe %player%", "delay", 5));
        assertTrue(seen.isEmpty(), "delayed command ran immediately");
        server.getScheduler().performTicks(5);
        assertEquals(1, seen.size());
        assertTrue(seen.get(0).endsWith(":" + p.getName()), seen.toString());
        assertNotEquals(p.getName(), seen.get(0).split(":")[0], "should run as console, not the player");
    }

    @Test
    void commandWithoutCommandsFails() {
        assertFalse(run("COMMAND", null));
        assertFalse(run("COMMAND", null, "commands", 42));
    }

    // ---- FIREWORK / FIREBALL / SPAWN_ENTITY -----------------------------------------------------

    @Test
    @DisplayName("FIREWORK clamps power to 0..3 and falls back to BALL_LARGE for unknown shapes")
    void fireworkPowerClampedAndShapeFallback() {
        assertTrue(run("FIREWORK", null, "power", 99, "effect", "NOT_A_SHAPE", "color", "#00FF00", "trail", true));
        Firework fw = world.getEntitiesByClass(Firework.class).iterator().next();
        FireworkMeta meta = fw.getFireworkMeta();
        assertEquals(3, meta.getPower());
        assertEquals(org.bukkit.FireworkEffect.Type.BALL_LARGE, meta.getEffects().get(0).getType());
        assertEquals(0x00FF00, meta.getEffects().get(0).getColors().get(0).asRGB());
        assertTrue(meta.getEffects().get(0).hasTrail());
    }

    @Test
    void fireballLaunchesConfiguredProjectile() {
        org.bukkit.entity.Fireball fb = mock(org.bukkit.entity.Fireball.class);
        PlayerMock spy = spy(p);
        doReturn(fb).when(spy).launchProjectile(eq(org.bukkit.entity.Fireball.class), any());
        assertTrue(run(spy, "FIREBALL", null, "yield", 3.0, "fire", false));
        verify(fb).setYield(3.0f);
        verify(fb).setIsIncendiary(false);
        verify(fb).setShooter(spy);
    }

    @Test
    @DisplayName("SPAWN_ENTITY spawns the configured count and rejects unknown types")
    void spawnEntity() {
        assertTrue(run("SPAWN_ENTITY", null, "type", "zombie", "count", 3));
        assertEquals(3, world.getEntitiesByClass(Zombie.class).size());
        assertFalse(run("SPAWN_ENTITY", null, "type", "NOT_A_MOB"));
    }

    // ---- LIGHTNING / EXPLOSION (Mockito world: MockBukkit does not record strikes) --------------

    private World mockWorld;

    private Player inMockWorld(List<Entity> nearby, Block target) {
        mockWorld = mock(World.class);
        when(mockWorld.getNearbyEntities(any(Location.class), anyDouble(), anyDouble(), anyDouble(), any()))
                .thenAnswer(inv -> {
                    java.util.function.Predicate<Entity> f = inv.getArgument(4);
                    return nearby.stream().filter(f).toList();
                });
        Player m = mock(Player.class, RETURNS_DEEP_STUBS);
        Location here = new Location(mockWorld, 10, 70, 10);
        when(m.getWorld()).thenReturn(mockWorld);
        when(m.getLocation()).thenAnswer(inv -> here.clone());
        when(m.getTargetBlockExact(anyInt())).thenReturn(target);
        return m;
    }

    private static Block blockAt(World w, int x, int y, int z) {
        Block b = mock(Block.class);
        when(b.getLocation()).thenReturn(new Location(w, x, y, z));
        return b;
    }

    @Test
    void lightningAtCursorOrSelf() {
        Player spy = inMockWorld(List.of(), null);
        Block target = blockAt(mockWorld, 1, 2, 3);
        when(spy.getTargetBlockExact(anyInt())).thenReturn(target);
        assertTrue(run(spy, "LIGHTNING", null));
        verify(mockWorld).strikeLightning(new Location(mockWorld, 1, 2, 3));

        assertTrue(run(spy, "LIGHTNING", null, "target", "SELF", "damage", false));
        verify(mockWorld).strikeLightningEffect(spy.getLocation());

        when(spy.getTargetBlockExact(anyInt())).thenReturn(null);
        assertTrue(run(spy, "LIGHTNING", null));
        verify(mockWorld).strikeLightning(spy.getLocation());
    }

    @Test
    @DisplayName("LIGHTNING with a radius strikes every nearby living entity except the user")
    void lightningRadiusStrikesOthersOnly() {
        LivingEntity a = mock(LivingEntity.class), b = mock(LivingEntity.class);
        Entity item = mock(Entity.class);
        Location la = new Location(null, 1, 1, 1), lb = new Location(null, 2, 2, 2);
        when(a.getLocation()).thenReturn(la);
        when(b.getLocation()).thenReturn(lb);
        List<Entity> nearby = new ArrayList<>(List.of(a, b, item));
        Player spy = inMockWorld(nearby, null);
        nearby.add(spy);
        assertTrue(run(spy, "LIGHTNING", null, "radius", 5.0));
        verify(mockWorld).strikeLightning(la);
        verify(mockWorld).strikeLightning(lb);
        verify(mockWorld, times(2)).strikeLightning(any());
        assertTrue(run(spy, "LIGHTNING", null, "radius", 5.0, "damage", false));
        verify(mockWorld, times(2)).strikeLightningEffect(any());
    }

    @Test
    @DisplayName("NR-038 EXPLOSION is attributed to the player so protection plugins can check it")
    void explosionIsAttributedToThePlayer() {
        Player spy = inMockWorld(List.of(), null);
        assertTrue(run(spy, "EXPLOSION", null, "power", 3.0, "fire", true, "break-blocks", true));
        verify(mockWorld).createExplosion(spy.getLocation(), 3.0f, true, true, spy);

        Block cursor = blockAt(mockWorld, 4, 5, 6);
        when(spy.getTargetBlockExact(anyInt())).thenReturn(cursor);
        assertTrue(run(spy, "EXPLOSION", null, "target", "cursor"));
        verify(mockWorld).createExplosion(new Location(mockWorld, 4, 5, 6), 2.0f, false, false, spy);
    }

    // ---- LOOK_TELEPORT --------------------------------------------------------------------------

    @Test
    @DisplayName("LOOK_TELEPORT lands on top of the looked-at block, keeping the view direction")
    void lookTeleportLandsOnTopOfTarget() {
        world.getBlockAt(10, 4, 0).setType(Material.STONE);
        PlayerMock spy = spy(p);
        doReturn(world.getBlockAt(10, 4, 0)).when(spy).getTargetBlockExact(anyInt());
        assertTrue(run(spy, "LOOK_TELEPORT", null));
        verify(spy).teleport(argThat((Location l) -> l.getX() == 10.5 && l.getY() == 5 && l.getZ() == 0.5));
    }

    @Test
    void lookTeleportRefusesBlockedOrMissingTarget() {
        PlayerMock spy = spy(p);
        doReturn(null).when(spy).getTargetBlockExact(anyInt());
        assertFalse(run(spy, "LOOK_TELEPORT", null));

        world.getBlockAt(10, 4, 0).setType(Material.STONE);
        world.getBlockAt(10, 6, 0).setType(Material.STONE);   // head height blocked
        doReturn(world.getBlockAt(10, 4, 0)).when(spy).getTargetBlockExact(anyInt());
        assertFalse(run(spy, "LOOK_TELEPORT", null));
        verify(spy, never()).teleport(any(Location.class));
    }

    // ---- TELEPORT random / bed -------------------------------------------------------------------

    @Test
    @DisplayName("TELEPORT random lands within the configured ring on safe ground")
    void teleportRandomWithinRing() {
        for (int cx = -3; cx <= 3; cx++) for (int cz = -3; cz <= 3; cz++) world.loadChunk(cx, cz);
        Location start = p.getLocation().clone();
        assertTrue(run("TELEPORT", null, "mode", "RANDOM", "radius", 30, "min-radius", 10));
        double d = Math.hypot(p.getLocation().getX() - start.getX(), p.getLocation().getZ() - start.getZ());
        assertTrue(d >= 9 && d <= 31.5, "distance " + d);
        assertTrue(p.getLocation().clone().subtract(0, 1, 0).getBlock().getType().isSolid());
        assertTrue(p.getLocation().getBlock().getType().isAir());
    }

    @Test
    void teleportBedFallsBackToWorldSpawn() {
        world.setSpawnLocation(7, 5, 7);
        assertTrue(run("TELEPORT", null, "mode", "BED_SPAWN"));
        assertEquals(7, p.getLocation().getBlockX());
        assertEquals(7, p.getLocation().getBlockZ());
    }

    // ---- healing / glow / misc -------------------------------------------------------------------

    @Test
    @DisplayName("NEARBY_HEAL heals players in range, optionally excluding the user")
    void nearbyHeal() {
        PlayerMock other = player();
        other.teleport(p.getLocation().clone().add(2, 0, 0));
        other.setHealth(4);
        p.setHealth(4);
        assertTrue(run("NEARBY_HEAL", null, "amount", 6.0, "include-self", false));
        assertEquals(10, other.getHealth(), 1e-9);
        assertEquals(4, p.getHealth(), 1e-9);
        assertTrue(run("NEARBY_HEAL", null, "amount", 100.0));
        assertEquals(20, p.getHealth(), 1e-9);
    }

    @Test
    void gainHealthOnKillFlatPercentUncapped() {
        p.setHealth(10);
        assertTrue(run("GAIN_HEALTH_ON_KILL", null, "amount", 25.0, "percent", true));
        assertEquals(15, p.getHealth(), 1e-9);
        assertTrue(run("GAIN_HEALTH_ON_KILL", null, "amount", 100.0));
        assertEquals(20, p.getHealth(), 1e-9);
    }

    @Test
    @DisplayName("STEAL_HEALTH drains the nearest entity and heals by what was taken")
    void stealHealthFromNearest() {
        Zombie nearZ = spawn(Zombie.class, 2), farZ = spawn(Zombie.class, 4);
        nearZ.setHealth(3);
        p.setHealth(10);
        assertTrue(run("STEAL_HEALTH", null, "amount", 6.0, "radius", 5.0));
        assertEquals(13, p.getHealth(), 1e-9, "heals only the 3 HP the victim had");
        assertEquals(20, farZ.getHealth(), 1e-9);
    }

    @Test
    void stealHealthWithNobodyNearbyFails() {
        assertFalse(run("STEAL_HEALTH", null, "radius", 3.0));
    }

    @Test
    @DisplayName("GLOW marks nearby living entities and reverts after the duration")
    void glowRevertsAfterDuration() {
        Zombie z = spawn(Zombie.class, 2);
        assertTrue(run("GLOW", null, "duration", 1));
        assertTrue(z.isGlowing());
        assertFalse(p.isGlowing(), "user excluded by default");
        server.getScheduler().performTicks(21);
        assertFalse(z.isGlowing());
    }

    @Test
    @DisplayName("WEB_TRAP places cobwebs at nearby feet and removes them after the duration")
    void webTrapPlacesAndExpires() {
        Zombie z = spawn(Zombie.class, 2);
        Block feet = z.getLocation().getBlock();
        feet.setType(Material.AIR);
        assertTrue(run("WEB_TRAP", null, "duration", 1));
        assertEquals(Material.COBWEB, feet.getType());
        assertEquals(Material.AIR, p.getLocation().getBlock().getType(), "the user is not trapped");
        server.getScheduler().performTicks(21);
        assertEquals(Material.AIR, feet.getType());
    }

    @Test
    void webTrapWithNobodyNearbyFails() {
        assertFalse(run("WEB_TRAP", null));
    }

    @Test
    void titleIsSent() {
        PlayerMock spy = spy(p);
        assertTrue(run(spy, "TITLE", null, "title", "<red>Hi", "stay", 40));
        verify(spy).sendTitle(argThat(t -> t.contains("Hi") && t.contains("§")), eq(""), eq(10), eq(40), eq(20));
    }

    @Test
    void customRecipeUnlock() {
        PlayerMock spy = spy(p);
        assertTrue(run(spy, "CUSTOM_RECIPE_UNLOCK", null, "recipe-id", "my_recipe"));
        verify(spy).discoverRecipe(new NamespacedKey("novarelics", "my_recipe"));
        assertTrue(run(spy, "CUSTOM_RECIPE_UNLOCK", null, "recipe-id", "other:thing"));
        verify(spy).discoverRecipe(new NamespacedKey("other", "thing"));
        assertFalse(run(spy, "CUSTOM_RECIPE_UNLOCK", null));
        assertFalse(run(spy, "CUSTOM_RECIPE_UNLOCK", null, "recipe-id", "Bad Key!"), "invalid key is rejected, not thrown");
    }

    @Test
    @DisplayName("GIVE_MONEY / TAKE_MONEY fail cleanly without Vault")
    void moneyWithoutVault() {
        assertFalse(run("GIVE_MONEY", null, "amount", 10.0));
        assertFalse(run("TAKE_MONEY", null, "amount", 10.0));
    }

    // ---- AUTO_SMELT / AUTO_REPLANT (Mockito blocks: MockBukkit's getDrops is empty) -------------

    @Test
    @DisplayName("AUTO_SMELT replaces smeltable drops and leaves the rest")
    void autoSmeltConvertsDrops() {
        World w = mock(World.class);
        Block b = mock(Block.class);
        Location at = new Location(w, 0, 0, 0);
        when(b.getWorld()).thenReturn(w);
        when(b.getLocation()).thenReturn(at);
        when(b.getDrops(any())).thenReturn(List.of(new ItemStack(Material.RAW_IRON, 2), new ItemStack(Material.FLINT)));
        BlockBreakEvent e = new BlockBreakEvent(b, p);
        assertTrue(run("AUTO_SMELT", e));
        assertFalse(e.isDropItems());
        verify(w).dropItemNaturally(at, new ItemStack(Material.IRON_INGOT, 2));
        verify(w).dropItemNaturally(at, new ItemStack(Material.FLINT));

        when(b.getDrops(any())).thenReturn(List.of(new ItemStack(Material.FLINT)));
        BlockBreakEvent e2 = new BlockBreakEvent(b, p);
        assertFalse(run("AUTO_SMELT", e2), "nothing smeltable: vanilla drops untouched");
        assertTrue(e2.isDropItems());
    }

    @Test
    @DisplayName("AUTO_REPLANT replants a mature crop at age 0 after the delay")
    void autoReplantMatureCrop() {
        Block crop = world.getBlockAt(3, 5, 3);
        crop.setType(Material.WHEAT);
        Ageable age = (Ageable) crop.getBlockData();
        age.setAge(age.getMaximumAge());
        crop.setBlockData(age);
        assertTrue(run("AUTO_REPLANT", new BlockBreakEvent(crop, p), "replant-delay-ticks", 2));
        crop.setType(Material.AIR);              // the break completes
        server.getScheduler().performTicks(2);
        assertEquals(Material.WHEAT, crop.getType());
        assertEquals(0, ((Ageable) crop.getBlockData()).getAge());
    }

    @Test
    void autoReplantIgnoresUnripeAndFilteredCrops() {
        Block crop = world.getBlockAt(3, 5, 3);
        crop.setType(Material.CARROTS);
        assertFalse(run("AUTO_REPLANT", new BlockBreakEvent(crop, p)), "age 0 is not ripe");
        Ageable age = (Ageable) crop.getBlockData();
        age.setAge(age.getMaximumAge());
        crop.setBlockData(age);
        assertFalse(run("AUTO_REPLANT", new BlockBreakEvent(crop, p), "crops", List.of("WHEAT")));
        assertTrue(run("AUTO_REPLANT", new BlockBreakEvent(crop, p), "crops", List.of("carrots")));
        world.getBlockAt(4, 5, 4).setType(Material.STONE);
        assertFalse(run("AUTO_REPLANT", new BlockBreakEvent(world.getBlockAt(4, 5, 4), p)));
        assertFalse(run("AUTO_REPLANT", null));
    }
}
