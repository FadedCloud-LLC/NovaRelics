package dev.aponder.novarelics.storage;

import org.bukkit.configuration.file.FileConfiguration;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/**
 * The storage contract against a real MySQL server through {@link MySQLProvider#connect()}.
 * Runs only when {@code NR_MYSQL_HOST} is set (the CI workflow starts a MySQL service container);
 * otherwise it is reported as skipped, never as passed.
 */
@EnabledIfEnvironmentVariable(named = "NR_MYSQL_HOST", matches = ".+")
class MySqlLiveContractTest extends StorageProviderContract {
    private static String env(String k, String def) {
        String v = System.getenv(k);
        return v == null || v.isEmpty() ? def : v;
    }

    @Override
    protected StorageProvider open() throws Exception {
        FileConfiguration cfg = plugin.getConfigManager().getMainConfig();
        cfg.set("storage.mysql.host", env("NR_MYSQL_HOST", "127.0.0.1"));
        cfg.set("storage.mysql.port", Integer.parseInt(env("NR_MYSQL_PORT", "3306")));
        cfg.set("storage.mysql.database", env("NR_MYSQL_DATABASE", "novarelics"));
        cfg.set("storage.mysql.username", env("NR_MYSQL_USER", "root"));
        cfg.set("storage.mysql.password", env("NR_MYSQL_PASSWORD", ""));
        MySQLProvider p = new MySQLProvider(plugin);
        p.connect();
        try (var c = ((com.zaxxer.hikari.HikariDataSource) dataSource(p)).getConnection(); var s = c.createStatement()) {
            s.executeUpdate("DELETE FROM nr_player_data");
            s.executeUpdate("DELETE FROM nr_cooldowns");
            s.executeUpdate("DELETE FROM nr_charges");
        }
        return p;
    }

    private static Object dataSource(MySQLProvider p) throws Exception {
        var f = MySQLProvider.class.getDeclaredField("dataSource");
        f.setAccessible(true);
        return f.get(p);
    }
}
