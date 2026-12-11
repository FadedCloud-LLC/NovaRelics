package dev.aponder.novarelics.items;

import dev.aponder.novarelics.util.ColorUtil;
import dev.aponder.novarelics.util.ItemUtil;
import dev.aponder.novarelics.util.MiniMsg;
import dev.aponder.novarelics.support.PluginTestBase;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class UtilTest extends PluginTestBase {

    private static ItemStack damaged(Material m, int damage) {
        ItemStack i = new ItemStack(m);
        Damageable d = (Damageable) i.getItemMeta();
        d.setDamage(damage);
        i.setItemMeta(d);
        return i;
    }

    private static int damage(ItemStack i) {
        return ((Damageable) i.getItemMeta()).getDamage();
    }

    @Test
    @DisplayName("NR-046 only items with durability are damageable (every CraftBukkit meta implements Damageable)")
    void damageableDetection() {
        assertTrue(ItemUtil.isDamageable(new ItemStack(Material.IRON_PICKAXE)));
        assertFalse(ItemUtil.isDamageable(new ItemStack(Material.STONE)));
        assertFalse(ItemUtil.isDamageable(new ItemStack(Material.AIR)));
        assertFalse(ItemUtil.isDamageable(null));
    }

    @Test
    void fullRepairLeavesTheOriginalUntouched() {
        ItemStack sword = damaged(Material.DIAMOND_SWORD, 900);
        assertFalse(ItemUtil.isFullyRepaired(sword));
        ItemStack fixed = ItemUtil.fullyRepair(sword);
        assertEquals(0, damage(fixed));
        assertTrue(ItemUtil.isFullyRepaired(fixed));
        assertEquals(900, damage(sword), "input must not be mutated");

        ItemStack stone = new ItemStack(Material.STONE);
        assertSame(stone, ItemUtil.fullyRepair(stone));
        assertFalse(ItemUtil.isFullyRepaired(stone), "non-damageable items are never 'repaired'");
    }

    @ParameterizedTest(name = "{0}% of 1561 max durability from damage 1000 -> {1}")
    @CsvSource({"10, 844", "50, 220", "100, 0", "0, 1000", "250, 0"})
    void repairByPercent(double percent, int expectedDamage) {
        ItemStack pick = damaged(Material.DIAMOND_PICKAXE, 1000);
        assertEquals(expectedDamage, damage(ItemUtil.repairByPercent(pick, percent)));
    }

    @Test
    void repairByPercentIgnoresNonDamageable() {
        ItemStack stone = new ItemStack(Material.STONE);
        assertSame(stone, ItemUtil.repairByPercent(stone, 50));
    }

    @ParameterizedTest
    @CsvSource({"RAW_IRON, IRON_INGOT", "RAW_GOLD, GOLD_INGOT", "RAW_COPPER, COPPER_INGOT",
            "DEEPSLATE_IRON_ORE, IRON_INGOT", "NETHER_GOLD_ORE, GOLD_INGOT", "COPPER_ORE, COPPER_INGOT",
            "SAND, GLASS", "COBBLESTONE, STONE", "CLAY_BALL, BRICK", "CLAY, TERRACOTTA",
            "NETHERRACK, NETHER_BRICK", "WET_SPONGE, SPONGE", "KELP, DRIED_KELP", "CACTUS, GREEN_DYE",
            "BEEF, COOKED_BEEF", "CHICKEN, COOKED_CHICKEN", "COD, COOKED_COD", "SALMON, COOKED_SALMON",
            "MUTTON, COOKED_MUTTON", "PORKCHOP, COOKED_PORKCHOP", "RABBIT, COOKED_RABBIT"})
    void smeltResults(Material raw, Material cooked) {
        assertEquals(cooked, ItemUtil.getSmeltResult(raw));
    }

    @Test
    void notSmeltable() {
        assertNull(ItemUtil.getSmeltResult(Material.DIAMOND));
        assertNull(ItemUtil.getSmeltResult(Material.FLINT));
    }

    @ParameterizedTest
    @CsvSource({"#FF0000, 16711680", "00FF00, 65280", "'', 16777215", "#nothex, 16777215"})
    void colourParsing(String hex, int rgb) {
        assertEquals(rgb, ColorUtil.toBukkitColor(hex).asRGB());
    }

    @ParameterizedTest
    @ValueSource(strings = {"#FFFFFFFF", "1000000", "-1", "#-00001"})
    @DisplayName("NR-045 out-of-range colours fall back to white instead of throwing")
    void outOfRangeColour(String hex) {
        assertEquals(Color.WHITE, assertDoesNotThrow(() -> ColorUtil.toBukkitColor(hex)));
    }

    @Test
    void nullColourIsWhite() {
        assertEquals(Color.WHITE, ColorUtil.toBukkitColor(null));
    }

    @Test
    void miniMessageHelpers() {
        assertEquals("", MiniMsg.strip(null));
        assertEquals("", MiniMsg.toLegacy(""));
        assertEquals("", MiniMsg.toLegacy(null));
        assertTrue(MiniMsg.toLegacy("&cRed &lbold").contains("§c"), "legacy & codes are honoured");
        assertTrue(MiniMsg.toLegacy("&#00FF00green").toLowerCase().contains("§x§0§0§f§f§0§0"), "&#hex is honoured");
    }
}
