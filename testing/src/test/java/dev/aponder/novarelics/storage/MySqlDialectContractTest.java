package dev.aponder.novarelics.storage;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.lang.reflect.Field;
import java.util.UUID;

/**
 * MySQLProvider's statements (ON DUPLICATE KEY UPDATE, ENGINE/CHARSET clauses) against H2 in
 * MySQL compatibility mode. This checks the SQL and the provider's logic without Docker; it is
 * not proof of MySQL behaviour — {@link MySqlLiveContractTest} runs the same contract against a
 * real MySQL server in CI. {@code connect()} itself is only exercised by the live test.
 */
class MySqlDialectContractTest extends StorageProviderContract {
    @Override
    protected StorageProvider open() throws Exception {
        HikariConfig cfg = new HikariConfig();
        cfg.setJdbcUrl("jdbc:h2:mem:nr" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE");  // dropped when the pool closes
        cfg.setMaximumPoolSize(2);
        MySQLProvider p = new MySQLProvider(plugin);
        Field f = MySQLProvider.class.getDeclaredField("dataSource");
        f.setAccessible(true);
        f.set(p, new HikariDataSource(cfg));
        return p;
    }
}
