package dev.aponder.novarelics.storage;

/** The SQLite provider (the default backend) against the shared contract, using a fresh database file. */
class SqliteContractTest extends StorageProviderContract {
    @Override
    protected StorageProvider open() throws Exception {
        // the plugin's own provider is already connected to data.db; disconnect it so this one has the file
        plugin.getStorageManager().getProvider().disconnect();
        java.nio.file.Files.deleteIfExists(new java.io.File(plugin.getDataFolder(), "data.db").toPath());
        SQLiteProvider p = new SQLiteProvider(plugin);
        p.connect();
        return p;
    }
}
