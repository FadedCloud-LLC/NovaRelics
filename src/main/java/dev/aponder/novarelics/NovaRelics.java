package dev.aponder.novarelics;

import dev.aponder.novarelics.ability.AbilityRegistry;
import dev.aponder.novarelics.aura.AuraManager;
import dev.aponder.novarelics.command.NovaRelicsCommand;
import dev.aponder.novarelics.config.ConfigManager;
import dev.aponder.novarelics.cooldown.CooldownManager;
import dev.aponder.novarelics.gui.ChatInputManager;
import dev.aponder.novarelics.gui.GuiManager;
import dev.aponder.novarelics.hook.HookManager;
import dev.aponder.novarelics.rarity.RarityManager;
import dev.aponder.novarelics.recipe.RecipeManager;
import dev.aponder.novarelics.relic.RelicManager;
import dev.aponder.novarelics.storage.StorageManager;
import dev.aponder.novarelics.texture.TextureManager;
import dev.aponder.novarelics.trigger.TriggerManager;
import dev.aponder.novarelics.util.MiniMsg;
import org.bstats.bukkit.Metrics;
import org.bstats.charts.SimplePie;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

// Not final: MockBukkit 4 loads plugins through a generated subclass (test-only requirement).
public class NovaRelics extends JavaPlugin {

    private static NovaRelics instance;

    private ConfigManager configManager;
    private StorageManager storageManager;
    private HookManager hookManager;
    private RarityManager rarityManager;
    private AbilityRegistry abilityRegistry;
    private CooldownManager cooldownManager;
    private TextureManager textureManager;
    private RelicManager relicManager;
    private TriggerManager triggerManager;
    private AuraManager auraManager;
    private GuiManager guiManager;
    private ChatInputManager chatInputManager;
    private RecipeManager recipeManager;
    private dev.aponder.novarelics.relic.KeptItems keptItems;
    private dev.aponder.novarelics.ability.TemporaryEffects temporaryEffects;

    /**
     * True for servers older than the supported floor (1.20). Used only for a warning: the
     * plugin no longer refuses to start based on a version list (NR-002); API differences are
     * handled at runtime (see util.Compat).
     */
    static boolean isBelowSupportedFloor(String bukkitVersion) {
        String v = bukkitVersion.split("-")[0];
        String[] parts = v.split("[.]");
        try {
            int major = Integer.parseInt(parts[0]);
            int minor = parts.length > 1 ? Integer.parseInt(parts[1]) : 0;
            return major == 1 && minor < 20;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    @Override
    public void onEnable() {
        instance = this;

        String serverVersion = Bukkit.getBukkitVersion();
        getLogger().info("Running on " + getServer().getName() + " " + serverVersion);
        if (isBelowSupportedFloor(serverVersion)) {
            getLogger().warning("Minecraft " + serverVersion.split("-")[0]
                    + " is older than the supported range (1.20+). Continuing, but this version is untested.");
        }

        long start = System.currentTimeMillis();

        // 1. Config
        configManager = new ConfigManager(this);
        configManager.reload();

        // 2. Storage
        storageManager = new StorageManager(this);
        if (!storageManager.connect()) {
            getLogger().severe("No storage backend could be started; disabling NovaRelics. "
                    + "Check storage settings in config.yml and file permissions on data.db.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        // 3. Hooks (before item building so texture hooks are ready)
        hookManager = new HookManager(this);
        hookManager.register();

        // 4. Core systems
        rarityManager = new RarityManager(this);
        abilityRegistry = new AbilityRegistry(this);
        temporaryEffects = new dev.aponder.novarelics.ability.TemporaryEffects(this);
        getServer().getPluginManager().registerEvents(temporaryEffects, this);
        cooldownManager = new CooldownManager(this);
        textureManager = new TextureManager(this);

        // 5. Relics
        relicManager = new RelicManager(this);
        relicManager.load();

        // 6. Triggers (registers event listeners)
        triggerManager = new TriggerManager(this);
        triggerManager.register();
        keptItems = new dev.aponder.novarelics.relic.KeptItems(this);
        getServer().getPluginManager().registerEvents(keptItems, this);

        // 7. Aura rendering
        auraManager = new AuraManager(this);
        auraManager.start();

        // 8. GUI
        guiManager = new GuiManager(this);
        chatInputManager = new ChatInputManager(this);

        // 9. Recipes
        recipeManager = new RecipeManager(this);
        recipeManager.register();

        // 10. Commands
        NovaRelicsCommand cmd = new NovaRelicsCommand(this);
        getCommand("novarelics").setExecutor(cmd);
        getCommand("novarelics").setTabCompleter(cmd);

        // 11. PAPI expansion
        hookManager.registerPlaceholders();

        // 12. bStats metrics
        Metrics metrics = new Metrics(this, 32075);
        metrics.addCustomChart(new SimplePie("storage_type",
                () -> storageManager.getProviderName()));

        long elapsed = System.currentTimeMillis() - start;
        console("<gradient:#AA55FF:#55FFFF><bold>NovaRelics</bold></gradient> <gray>v"
                + getDescription().getVersion() + " enabled in " + elapsed + "ms. ("
                + relicManager.getCount() + " relics loaded)");
    }

    @Override
    public void onDisable() {
        // NR-020: undo temporary flight/glow/cobwebs before their revert tasks are cancelled
        if (temporaryEffects != null) temporaryEffects.revertAll();
        if (auraManager != null) auraManager.stop();
        if (recipeManager != null) recipeManager.unregister();
        if (storageManager != null) storageManager.disconnect();
        console("<gradient:#AA55FF:#55FFFF><bold>NovaRelics</bold></gradient> <gray>disabled.");
    }

    /**
     * Hot reload — reloads configs, rarities, relics, aura system, and recipes.
     * Trigger listeners are persistent and do not need re-registration.
     */
    public void reload() {
        configManager.reload();
        rarityManager.reload();
        relicManager.reload();
        recipeManager.unregister();
        recipeManager.register();
        auraManager.stop();
        auraManager.start();
    }

    private void console(String miniMessage) {
        MiniMsg.send(Bukkit.getConsoleSender(), miniMessage);
    }

    public static NovaRelics getInstance() { return instance; }

    public ConfigManager getConfigManager() { return configManager; }
    public StorageManager getStorageManager() { return storageManager; }
    public HookManager getHookManager() { return hookManager; }
    public RarityManager getRarityManager() { return rarityManager; }
    public AbilityRegistry getAbilityRegistry() { return abilityRegistry; }
    public CooldownManager getCooldownManager() { return cooldownManager; }
    public TextureManager getTextureManager() { return textureManager; }
    public RelicManager getRelicManager() { return relicManager; }
    public TriggerManager getTriggerManager() { return triggerManager; }
    public AuraManager getAuraManager() { return auraManager; }
    public GuiManager getGuiManager() { return guiManager; }
    public ChatInputManager getChatInputManager() { return chatInputManager; }
    public RecipeManager getRecipeManager() { return recipeManager; }
    public dev.aponder.novarelics.relic.KeptItems getKeptItems() { return keptItems; }
    public dev.aponder.novarelics.ability.TemporaryEffects getTemporaryEffects() { return temporaryEffects; }
}
