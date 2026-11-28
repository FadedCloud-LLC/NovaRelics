package dev.aponder.novarelics.hook;

import com.nexomc.nexo.api.NexoItems;
import dev.aponder.novarelics.ability.AbilityConfig;
import dev.aponder.novarelics.ability.AbilityContext;
import dev.aponder.novarelics.relic.RelicDefinition;
import dev.aponder.novarelics.support.PluginTestBase;
import dev.aponder.novarelics.trigger.TriggerType;
import dev.lone.itemsadder.api.CustomStack;
import io.th0rgal.oraxen.api.OraxenItems;
import me.arcaniax.hdb.api.HeadDatabaseAPI;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.ServicePriority;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.plugin.PluginMock;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Integrations with the item plugins and Vault, using stand-ins for the third-party API classes
 * (test sources, same package/signatures the reflection looks up) and MockBukkit dummy plugins.
 * This verifies NovaRelics' side of the contract only; the real plugins are not on the classpath.
 */
class HookIntegrationTest extends PluginTestBase {

    private final Economy economy = mock(Economy.class);
    private final Map<OfflinePlayer, Double> balances = new HashMap<>();

    @Override
    protected void beforePluginLoad() {
        for (String name : new String[]{"ItemsAdder", "Oraxen", "Nexo", "HeadDatabase"}) MockBukkit.createMockPlugin(name);
        PluginMock vault = MockBukkit.createMockPlugin("Vault");
        when(economy.getBalance(any(OfflinePlayer.class))).thenAnswer(i -> balances.getOrDefault(i.getArgument(0), 0.0));
        when(economy.depositPlayer(any(OfflinePlayer.class), anyDouble())).thenAnswer(i -> {
            OfflinePlayer p = i.getArgument(0);
            double amt = i.getArgument(1);
            balances.merge(p, amt, Double::sum);
            return new EconomyResponse(amt, balances.get(p), EconomyResponse.ResponseType.SUCCESS, null);
        });
        when(economy.withdrawPlayer(any(OfflinePlayer.class), anyDouble())).thenAnswer(i -> {
            OfflinePlayer p = i.getArgument(0);
            double amt = i.getArgument(1);
            balances.merge(p, -amt, Double::sum);
            return new EconomyResponse(amt, balances.get(p), EconomyResponse.ResponseType.SUCCESS, null);
        });
        server.getServicesManager().register(Economy.class, economy, vault, ServicePriority.Normal);
        CustomStack.ITEMS.put("ia:ruby", new ItemStack(Material.EMERALD));
        OraxenItems.ITEMS.put("ox_ruby", new ItemStack(Material.AMETHYST_SHARD));
        NexoItems.ITEMS.put("nx_ruby", new ItemStack(Material.ECHO_SHARD));
        HeadDatabaseAPI.HEADS.put("123", new ItemStack(Material.PLAYER_HEAD));
    }

    @AfterEach
    void clearStandIns() {
        CustomStack.ITEMS.clear();
        OraxenItems.ITEMS.clear();
        NexoItems.ITEMS.clear();
        HeadDatabaseAPI.HEADS.clear();
    }

    private Material builtWith(String... yamlLines) {
        StringBuilder y = new StringBuilder("id: textured\ndisplay-name: T\nmaterial: STICK\n");
        for (String l : yamlLines) y.append(l).append('\n');
        installRelic("textured", y.toString());
        ItemStack item = relic("textured");
        assertEquals("textured", relicId(item), "the hooked item must still be tagged as the relic");
        return item.getType();
    }

    @Test
    void allHooksRegisterWhenThePluginsArePresent() {
        HookManager h = plugin.getHookManager();
        assertTrue(h.getItemsAdderHook().isEnabled());
        assertTrue(h.getOraxenHook().isEnabled());
        assertTrue(h.getNexoHook().isEnabled());
        assertTrue(h.getHeadDatabaseHook().isEnabled());
        assertTrue(h.getVaultHook().isEnabled());
    }

    @Test
    @DisplayName("Each item plugin id is used, in priority order, and falls through when unknown")
    void textureResolutionOrder() {
        assertEquals(Material.EMERALD, builtWith("itemsadder-id: ia:ruby", "oraxen-id: ox_ruby"));
        assertEquals(Material.AMETHYST_SHARD, builtWith("itemsadder-id: missing", "oraxen-id: ox_ruby"));
        assertEquals(Material.ECHO_SHARD, builtWith("oraxen-id: missing", "nexo-id: nx_ruby"));
        assertEquals(Material.PLAYER_HEAD, builtWith("nexo-id: missing", "head-database-id: '123'"));
        assertEquals(Material.STICK, builtWith("head-database-id: '999'"));
    }

    @Test
    @DisplayName("An exception inside the item plugin falls back instead of breaking the relic")
    void itemPluginExceptionFallsBack() {
        assertEquals(Material.STICK, builtWith("itemsadder-id: explode"));
    }

    @Test
    void hooksStayDisabledWhenThePluginIsNotEnabled() {
        server.getPluginManager().disablePlugin(server.getPluginManager().getPlugin("ItemsAdder"));
        server.getPluginManager().disablePlugin(server.getPluginManager().getPlugin("HeadDatabase"));
        ItemsAdderHook ia = new ItemsAdderHook();
        HeadDatabaseHook hdb = new HeadDatabaseHook();
        assertFalse(ia.register());
        assertFalse(hdb.register());
        assertNull(ia.buildItem("ia:ruby"));
        assertNull(hdb.getHead("123"));
        assertNull(new OraxenHook().buildItem("ox_ruby"), "not registered");
        assertNull(new NexoHook().buildItem("nx_ruby"), "not registered");
    }

    @Test
    void emptyIdsAreIgnored() {
        HookManager h = plugin.getHookManager();
        assertNull(h.getItemsAdderHook().buildItem(""));
        assertNull(h.getOraxenHook().buildItem(null));
        assertNull(h.getNexoHook().buildItem(""));
        assertNull(h.getHeadDatabaseHook().getHead(""));
    }

    // ---- Vault ----------------------------------------------------------------------------------

    private boolean run(PlayerMock p, String type, Object... kv) {
        Map<String, Object> params = new HashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) params.put((String) kv[i], kv[i + 1]);
        RelicDefinition def = new RelicDefinition("unit");
        return plugin.getAbilityRegistry().fire(new AbilityConfig(type, params),
                new AbilityContext(p, def, null, TriggerType.RIGHT_CLICK, null));
    }

    @Test
    void giveAndTakeMoney() {
        PlayerMock p = player();
        assertTrue(run(p, "GIVE_MONEY", "amount", 50.0));
        assertEquals(50.0, balances.get(p), 1e-9);
        assertFalse(run(p, "TAKE_MONEY", "amount", 80.0), "insufficient funds");
        assertEquals(50.0, balances.get(p), 1e-9);
        assertTrue(run(p, "TAKE_MONEY", "amount", 20.0));
        assertEquals(30.0, balances.get(p), 1e-9);
    }

    @Test
    @DisplayName("NR-042 TAKE_MONEY fails when the economy refuses the withdrawal")
    void takeMoneyRefusedByEconomy() {
        PlayerMock p = player();
        balances.put(p, 100.0);
        when(economy.withdrawPlayer(any(OfflinePlayer.class), anyDouble()))
                .thenReturn(new EconomyResponse(0, 100, EconomyResponse.ResponseType.FAILURE, "account frozen"));
        assertFalse(run(p, "TAKE_MONEY", "amount", 10.0));
    }
}
