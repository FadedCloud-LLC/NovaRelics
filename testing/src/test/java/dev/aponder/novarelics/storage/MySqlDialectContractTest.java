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

    /**
     * NR-050: MySQL refuses "TEXT DEFAULT ''" (H2 accepts it, so the contract above cannot catch it).
     * Captures the DDL MySQLProvider sends and checks it against that MySQL rule.
     */
    @org.junit.jupiter.api.Test
    @org.junit.jupiter.api.DisplayName("NR-050 no TEXT/BLOB/JSON column has a literal DEFAULT (MySQL rejects it)")
    void ddlHasNoDefaultOnTextColumns() throws Exception {
        java.util.List<String> ddl = new java.util.ArrayList<>();
        java.sql.Statement st = org.mockito.Mockito.mock(java.sql.Statement.class);
        org.mockito.Mockito.when(st.executeUpdate(org.mockito.ArgumentMatchers.anyString())).thenAnswer(i -> {
            ddl.add(i.getArgument(0));
            return 0;
        });
        java.sql.Connection conn = org.mockito.Mockito.mock(java.sql.Connection.class);
        org.mockito.Mockito.when(conn.createStatement()).thenReturn(st);
        HikariDataSource ds = org.mockito.Mockito.mock(HikariDataSource.class);
        org.mockito.Mockito.when(ds.getConnection()).thenReturn(conn);
        MySQLProvider p = new MySQLProvider(plugin);
        Field f = MySQLProvider.class.getDeclaredField("dataSource");
        f.setAccessible(true);
        f.set(p, ds);
        p.createTables();
        org.junit.jupiter.api.Assertions.assertEquals(3, ddl.size());
        java.util.regex.Pattern bad = java.util.regex.Pattern.compile("\\b(TEXT|BLOB|JSON)\\b[^,)]*\\bDEFAULT\\b",
                java.util.regex.Pattern.CASE_INSENSITIVE);
        for (String sql : ddl) {
            org.junit.jupiter.api.Assertions.assertFalse(bad.matcher(sql).find(), "MySQL would reject: " + sql);
        }
    }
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
