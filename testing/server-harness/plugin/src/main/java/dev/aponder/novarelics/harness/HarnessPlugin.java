package dev.aponder.novarelics.harness;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.profile.PlayerProfile;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * Scenario runner for one throwaway server. Results go to {@code plugins/NovaRelicsTestHarness/results.json};
 * the server is shut down when every scenario has finished or timed out.
 *
 * <p>Server-side scenarios need no player. The death (NR-007) and anvil (NR-006) scenarios need a real
 * client, so they run only when the runner starts the bot ({@code -Dnrharness.bot=true}) and are recorded
 * as SKIPPED otherwise.
 */
public final class HarnessPlugin extends JavaPlugin implements Listener {

    static final String BOT = "NRBot";
    static final String SKIN = "https://textures.minecraft.net/texture/"
            + "4b6e6e4a1f6c1c3a1f0f8c5f2d7a0d3e1b9c8a7f6e5d4c3b2a1f0e9d8c7b6a5f";

    private final List<String[]> results = new ArrayList<>();
    private Plugin nova;
    private boolean expectBot;
    private boolean finished;

    // player-scenario state
    private enum Phase { WAIT_JOIN, DEATH, ANVIL, DONE }
    private Phase phase = Phase.WAIT_JOIN;
    private Location deathLocation;
    private String deathDrops = "";
    private boolean deathKeepInventory;
    private int anvilCost = -1;
    private String anvilResult = "none";
    private String anvilClick = "no click on the result slot";
    private int levelBefore;

    @Override
    public void onEnable() {
        nova = Bukkit.getPluginManager().getPlugin("NovaRelics");
        expectBot = Boolean.getBoolean("nrharness.bot");
        Bukkit.getPluginManager().registerEvents(this, this);
        // Scheduled tasks start once the server has finished starting ("Done").
        Bukkit.getScheduler().runTaskLater(this, this::serverScenarios, 40L);
    }

    // ------------------------------------------------------------------ server-side scenarios

    private void serverScenarios() {
        if (nova == null || !nova.isEnabled()) {
            record("enable", false, "NovaRelics is not enabled");
            finish();
            return;
        }
        record("enable", true, "NovaRelics " + nova.getDescription().getVersion() + " enabled on "
                + Bukkit.getName() + " " + Bukkit.getBukkitVersion());

        check("command-registered", () -> {
            boolean ok = Bukkit.getPluginCommand("novarelics") != null
                    && Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "nr list");
            return result(ok, "/novarelics registered and '/nr list' dispatched from console");
        });

        check("bundled-relics", () -> {
            int n = (int) call(relicManager(), "getCount");
            return result(n >= 15, n + " relics loaded (15 bundled)");
        });

        check("reload-with-new-relics", () -> {
            installHarnessRelics();
            boolean dispatched = Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "nr reload");
            Object soul = call(relicManager(), "getRelic", "hb_soulbound");
            Object skull = call(relicManager(), "getRelic", "hb_skull");
            return result(dispatched && soul != null && skull != null && nova.isEnabled(),
                    "'/nr reload' picked up hb_soulbound=" + (soul != null) + " hb_skull=" + (skull != null));
        });

        check("NR-015 skull texture", () -> {
            ItemStack a = (ItemStack) call(relicManager(), "buildItem", "hb_skull");
            ItemStack b = (ItemStack) call(relicManager(), "buildItem", "hb_skull");
            if (a == null || a.getType() != Material.PLAYER_HEAD) return result(false, "built " + a);
            SkullMeta meta = (SkullMeta) a.getItemMeta();
            PlayerProfile profile = meta.getOwnerProfile();
            URL skin = profile == null ? null : profile.getTextures().getSkin();
            boolean textured = skin != null && skin.toString().equals(SKIN);
            boolean stacks = a.isSimilar(b);
            return result(textured && stacks, "skin=" + skin + ", two builds stack=" + stacks);
        });

        check("NR-023 server-provided SQLite", () -> {
            Object storage = call(nova, "getStorageManager");
            boolean connected = (boolean) call(storage, "isConnected");
            File db = new File(nova.getDataFolder(), "data.db");
            Class<?> driver = Class.forName("org.sqlite.JDBC", false, nova.getClass().getClassLoader());
            boolean fromServer = driver.getProtectionDomain().getCodeSource() == null
                    || !driver.getProtectionDomain().getCodeSource().getLocation().toString().contains("/plugins/");
            return result(connected && db.isFile() && fromServer,
                    "connected=" + connected + ", data.db=" + db.isFile() + ", driver from "
                            + (driver.getProtectionDomain().getCodeSource() == null ? "bootstrap"
                            : driver.getProtectionDomain().getCodeSource().getLocation()));
        });

        if (!expectBot) {
            record("NR-007 keep-item on death", null, "no headless client for this version");
            record("NR-006 anvil full repair", null, "no headless client for this version");
            finish();
            return;
        }
        Player p = Bukkit.getPlayerExact(BOT);
        if (p != null) startDeath(p);
        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (phase == Phase.WAIT_JOIN) {
                record("NR-007 keep-item on death", false, "bot did not join within 120 s");
                record("NR-006 anvil full repair", false, "bot did not join within 120 s");
                finish();
            }
        }, 20L * 120);
    }

    private void installHarnessRelics() throws IOException {
        File dir = new File(nova.getDataFolder(), "relics");
        Files.writeString(new File(dir, "hb_soulbound.yml").toPath(), String.join("\n",
                "id: hb_soulbound",
                "display-name: \"Harness Soulbound\"",
                "material: STICK",
                "rarity: common",
                "triggers:",
                "  PLAYER_DEATH:",
                "    - type: KEEP_ITEM",
                "cooldown:",
                "  type: PER_PLAYER",
                "  duration: 0",
                "  shared-key: \"\"", ""), StandardCharsets.UTF_8);
        Files.writeString(new File(dir, "hb_skull.yml").toPath(), String.join("\n",
                "id: hb_skull",
                "display-name: \"Harness Skull\"",
                "material: PLAYER_HEAD",
                "rarity: common",
                "skull-texture: \"" + SKIN + "\"", ""), StandardCharsets.UTF_8);
    }

    // ------------------------------------------------------------------ NR-007: keep item on death

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        if (!e.getPlayer().getName().equals(BOT) || phase != Phase.WAIT_JOIN) return;
        Player p = e.getPlayer();
        // let the client finish logging in and the server scenarios run first
        Bukkit.getScheduler().runTaskLater(this, () -> { if (phase == Phase.WAIT_JOIN) startDeath(p); }, 60L);
    }

    private void startDeath(Player p) {
        if (finished || phase != Phase.WAIT_JOIN) return;
        if (results.size() < 6) {   // server scenarios not done yet
            Bukkit.getScheduler().runTaskLater(this, () -> startDeath(p), 20L);
            return;
        }
        phase = Phase.DEATH;
        p.setGameMode(GameMode.SURVIVAL);
        p.getInventory().clear();
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "nr give " + BOT + " hb_soulbound 1");
        Bukkit.getScheduler().runTaskLater(this, () -> {
            int before = countRelic(p.getInventory().getContents(), "hb_soulbound");
            if (before != 1) {
                record("NR-007 keep-item on death", false, "relic not given; inventory has " + before);
                startAnvil(p);
                return;
            }
            p.setHealth(0.0);
        }, 10L);
        timeout(Phase.DEATH, 30, () -> {
            record("NR-007 keep-item on death", false, "no respawn within 30 s; drops at death: " + deathDrops);
            Player again = Bukkit.getPlayerExact(BOT);
            if (again != null) startAnvil(again); else finishPlayers("bot left");
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent e) {
        if (phase != Phase.DEATH || !e.getEntity().getName().equals(BOT)) return;
        deathLocation = e.getEntity().getLocation();
        deathKeepInventory = e.getKeepInventory();
        deathDrops = String.valueOf(countRelic(e.getDrops().toArray(new ItemStack[0]), "hb_soulbound"));
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        if (phase != Phase.DEATH || !e.getPlayer().getName().equals(BOT)) return;
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (phase != Phase.DEATH) return;
            int inInventory = countRelic(p.getInventory().getContents(), "hb_soulbound");
            int onGround = 0;
            if (deathLocation != null && deathLocation.getWorld() != null) {
                for (Entity en : deathLocation.getWorld().getNearbyEntities(deathLocation, 8, 8, 8)) {
                    if (en instanceof Item item && countRelic(new ItemStack[]{item.getItemStack()}, "hb_soulbound") > 0) onGround++;
                }
            }
            record("NR-007 keep-item on death", inInventory == 1 && onGround == 0 && !deathKeepInventory,
                    "keepInventory=" + deathKeepInventory + ", relic in death drops=" + deathDrops
                            + ", in inventory after respawn=" + inInventory + ", on the ground=" + onGround);
            Bukkit.getScheduler().runTaskLater(this, () -> startAnvil(p), 40L);   // let the client settle after respawn
        }, 20L);
    }

    // ------------------------------------------------------------------ NR-006: anvil full repair

    private void startAnvil(Player p) {
        if (finished || phase == Phase.ANVIL || phase == Phase.DONE) return;
        phase = Phase.ANVIL;
        // No teleport: right after a respawn it can desync the client ("moved wrongly"), and the
        // server then rejects its clicks as out of reach. Put the anvil next to the player instead.
        Location at = p.getLocation();
        Block anvil = at.getBlock().getRelative(2, 0, 0);
        anvil.setType(Material.ANVIL);
        p.setGameMode(GameMode.SURVIVAL);
        p.getInventory().clear();
        p.setLevel(5);
        levelBefore = p.getLevel();
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
        ItemMeta meta = sword.getItemMeta();
        ((Damageable) meta).setDamage(1000);
        sword.setItemMeta(meta);
        p.getInventory().setItem(0, sword);
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "nr give " + BOT + " mending_wool 1");
        Bukkit.getScheduler().runTaskLater(this, () ->
                p.sendMessage("NRH:anvil:" + anvil.getX() + ":" + anvil.getY() + ":" + anvil.getZ()), 20L);
        timeout(Phase.ANVIL, 40, () -> evaluateAnvil(Bukkit.getPlayerExact(BOT), "timed out after 40 s"));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPrepareAnvil(PrepareAnvilEvent e) {
        if (phase != Phase.ANVIL) return;
        ItemStack r = e.getResult();
        if (r == null || r.getType().isAir()) return;   // later events (slots emptied) carry no result
        anvilResult = r.getType() + damageOf(r);
        anvilCost = e.getInventory().getRepairCost();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onAnvilClick(InventoryClickEvent e) {
        if (phase != Phase.ANVIL || e.getInventory().getType() != InventoryType.ANVIL || e.getRawSlot() != 2) return;
        anvilClick = "result-slot click " + (e.isCancelled() ? "cancelled" : "allowed by plugins");
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (phase != Phase.ANVIL || e.getInventory().getType() != InventoryType.ANVIL) return;
        if (!(e.getPlayer() instanceof Player p) || !p.getName().equals(BOT)) return;
        Bukkit.getScheduler().runTaskLater(this, () -> evaluateAnvil(p, "anvil closed by the client"), 10L);
    }

    private void evaluateAnvil(Player p, String how) {
        if (phase != Phase.ANVIL) return;
        phase = Phase.DONE;
        if (p == null) {
            record("NR-006 anvil full repair", false, "bot left; " + how);
            finishPlayers("bot left");
            return;
        }
        ItemStack sword = null;
        for (ItemStack it : p.getInventory().getContents()) {
            if (it != null && it.getType() == Material.DIAMOND_SWORD) sword = it;
        }
        ItemStack cursor = p.getItemOnCursor();
        if (sword == null && cursor != null && cursor.getType() == Material.DIAMOND_SWORD) sword = cursor;
        int damage = sword == null ? -1 : ((Damageable) sword.getItemMeta()).getDamage();
        int wool = countRelic(p.getInventory().getContents(), "mending_wool");
        int levelsSpent = levelBefore - p.getLevel();
        boolean ok = damage == 0 && wool == 0 && levelsSpent >= 1;
        record("NR-006 anvil full repair", ok, how + "; prepared result=" + anvilResult + " cost=" + anvilCost
                + ", " + anvilClick + ", sword damage now=" + damage + ", wool left=" + wool
                + ", levels spent=" + levelsSpent + ", gamemode=" + p.getGameMode());
        finishPlayers("done");
    }

    private void finishPlayers(String why) {
        phase = Phase.DONE;
        Player p = Bukkit.getPlayerExact(BOT);
        if (p != null) p.sendMessage("NRH:quit");
        Bukkit.getScheduler().runTaskLater(this, this::finish, 40L);
    }

    // ------------------------------------------------------------------ plumbing

    private interface Scenario { String[] run() throws Exception; }

    private void check(String name, Scenario s) {
        try {
            String[] r = s.run();
            results.add(new String[]{name, r[0], r[1]});
        } catch (Throwable t) {
            Throwable c = t instanceof java.lang.reflect.InvocationTargetException ite && ite.getCause() != null ? ite.getCause() : t;
            results.add(new String[]{name, "FAIL", c.getClass().getName() + ": " + c.getMessage()});
        }
        getLogger().info("[harness] " + name + ": " + results.get(results.size() - 1)[1]);
    }

    private static String[] result(boolean ok, String detail) { return new String[]{ok ? "PASS" : "FAIL", detail}; }

    private void record(String name, Boolean ok, String detail) {
        results.add(new String[]{name, ok == null ? "SKIPPED" : ok ? "PASS" : "FAIL", detail});
        getLogger().info("[harness] " + name + ": " + results.get(results.size() - 1)[1] + " - " + detail);
    }

    private void timeout(Phase expected, int seconds, Runnable onTimeout) {
        Bukkit.getScheduler().runTaskLater(this, () -> { if (phase == expected && !finished) onTimeout.run(); }, 20L * seconds);
    }

    private Object relicManager() throws Exception { return call(nova, "getRelicManager"); }

    private static Object call(Object target, String name, Object... args) throws Exception {
        for (Method m : target.getClass().getMethods()) {
            if (!m.getName().equals(name) || m.getParameterCount() != args.length) continue;
            if (args.length == 1 && !m.getParameterTypes()[0].isInstance(args[0])) continue;
            return m.invoke(target, args);
        }
        throw new NoSuchMethodException(target.getClass().getName() + "#" + name);
    }

    private int countRelic(ItemStack[] items, String id) {
        int n = 0;
        for (ItemStack it : items) {
            if (it == null || it.getType().isAir()) continue;
            try {
                Object def = call(relicManager(), "getRelicFromItem", it);
                if (def != null && id.equals(call(def, "getId"))) n += it.getAmount();
            } catch (Exception ignored) {
                // not a relic
            }
        }
        return n;
    }

    private static String damageOf(ItemStack it) {
        return it.getItemMeta() instanceof Damageable d && it.getType().getMaxDurability() > 0 ? "(damage " + d.getDamage() + ")" : "";
    }

    private void finish() {
        if (finished) return;
        finished = true;
        StringBuilder sb = new StringBuilder("{\n  \"server\": \"").append(esc(Bukkit.getName() + " " + Bukkit.getVersion()))
                .append("\",\n  \"bukkitVersion\": \"").append(esc(Bukkit.getBukkitVersion()))
                .append("\",\n  \"scenarios\": [\n");
        for (int i = 0; i < results.size(); i++) {
            String[] r = results.get(i);
            sb.append("    {\"name\": \"").append(esc(r[0])).append("\", \"status\": \"").append(r[1])
                    .append("\", \"detail\": \"").append(esc(r[2])).append("\"}").append(i + 1 < results.size() ? ",\n" : "\n");
        }
        sb.append("  ]\n}\n");
        try {
            getDataFolder().mkdirs();
            Files.writeString(new File(getDataFolder(), "results.json").toPath(), sb.toString(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            getLogger().severe("could not write results: " + ex);
        }
        getLogger().info("[harness] finished, shutting down");
        Bukkit.shutdown();
    }

    private static String esc(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "");
    }
}
