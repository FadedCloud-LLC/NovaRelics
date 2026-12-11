package dev.aponder.novarelics.storage;

import dev.aponder.novarelics.support.PluginTestBase;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class StorageManagerTest extends PluginTestBase {

    /** Restarts the plugin with storage.type MYSQL pointed at a closed local port. */
    private void restartWithUnreachableMysql() throws Exception {
        server.getPluginManager().disablePlugin(plugin);
        File cfgFile = new File(plugin.getDataFolder(), "config.yml");
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(cfgFile);
        cfg.set("storage.type", "MYSQL");
        cfg.set("storage.mysql.host", "127.0.0.1");
        cfg.set("storage.mysql.port", 1);
        cfg.set("storage.mysql.connection-timeout", 250);
        cfg.save(cfgFile);
        server.getPluginManager().enablePlugin(plugin);
    }

    @Test
    @DisplayName("An unreachable MySQL server falls back to SQLite instead of disabling the plugin")
    void mysqlFailureFallsBackToSqlite() throws Exception {
        restartWithUnreachableMysql();
        assertTrue(plugin.isEnabled());
        assertEquals("SQLite", plugin.getStorageManager().getProviderName());
        assertTrue(plugin.getStorageManager().isConnected());
    }

    @Test
    void mysqlAndSqliteBothFailingDisablesThePlugin() throws Exception {
        server.getPluginManager().disablePlugin(plugin);
        File db = new File(plugin.getDataFolder(), "data.db");
        assertTrue(db.delete());
        assertTrue(db.mkdirs());
        restartWithUnreachableMysql();
        assertFalse(plugin.isEnabled());
    }

    @Test
    @DisplayName("A failing storage task is logged and does not kill the writer thread")
    void failingTaskDoesNotStopTheWriter() {
        StorageManager sm = plugin.getStorageManager();
        sm.runAsync(() -> { throw new IllegalStateException("boom"); });
        AtomicBoolean ran = new AtomicBoolean();
        sm.runAsync(() -> ran.set(true));
        sm.flush();
        assertTrue(ran.get());
    }

    @Test
    @DisplayName("After disconnect, calls degrade gracefully instead of throwing")
    void afterDisconnect() {
        StorageManager sm = plugin.getStorageManager();
        sm.disconnect();
        assertFalse(sm.isConnected());
        UUID id = UUID.randomUUID();
        assertDoesNotThrow(() -> {
            assertNotNull(sm.getPlayer(id));
            assertTrue(sm.loadCooldowns(id).isEmpty());
            sm.flush();
            AtomicBoolean ran = new AtomicBoolean();
            sm.runAsync(() -> ran.set(true));
            assertTrue(ran.get(), "runs inline once the writer is gone");
            sm.preload(id);
            sm.disconnect();
        });
    }

    @Test
    void unloadingAnUnknownPlayerIsANoOp() {
        assertDoesNotThrow(() -> plugin.getStorageManager().unloadPlayer(UUID.randomUUID()));
    }
}
