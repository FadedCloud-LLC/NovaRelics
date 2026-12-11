package dev.aponder.novarelics.ability;

import dev.aponder.novarelics.NovaRelics;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

/**
 * Owns every temporary world/player change made by abilities so it can be undone correctly
 * (NR-020): when it expires, when the same effect is re-applied, and when the plugin is disabled
 * (scheduled tasks are cancelled on disable, so without this the changes would become permanent).
 */
public class TemporaryEffects implements Listener {

    private final NovaRelics plugin;
    /**
     * NR-040: set on entities we made glow. The glowing flag is saved with the entity, so if its
     * chunk unloads (or the player logs out) before the timer, the revert cannot reach it; the
     * marker lets us clear it the next time the entity is loaded.
     */
    private final NamespacedKey glowMarker;

    /** Players whose flight we granted (they did not already have it) → pending revert task. */
    private final Map<UUID, BukkitTask> flight = new HashMap<>();
    /** Entities we made glow (they were not already glowing) → pending revert task. */
    private final Map<UUID, BukkitTask> glow = new HashMap<>();
    private final Map<UUID, Entity> glowEntities = new HashMap<>();
    /** Cobwebs we placed → pending removal task. */
    private final Map<Location, BukkitTask> webs = new HashMap<>();

    public TemporaryEffects(NovaRelics plugin) {
        this.plugin = plugin;
        this.glowMarker = new NamespacedKey(plugin, "temp_glow");
    }

    // ---------------------------------------------------------------- flight

    /**
     * Grants flight for {@code ticks}. If the player could already fly (creative, /fly...), nothing
     * is changed and nothing is revoked later. Re-using the ability extends the window.
     */
    public void grantFlight(Player player, long ticks) {
        UUID id = player.getUniqueId();
        BukkitTask previous = flight.remove(id);
        if (previous != null) {
            previous.cancel();
        } else if (player.getAllowFlight()) {
            player.setFlying(true);
            return; // flight was not ours to grant or revoke
        }
        player.setAllowFlight(true);
        player.setFlying(true);
        flight.put(id, plugin.getServer().getScheduler().runTaskLater(plugin, () -> revokeFlight(player), ticks));
    }

    private void revokeFlight(Player player) {
        if (flight.remove(player.getUniqueId()) == null) return;
        restoreFlight(player);
    }

    private void restoreFlight(Player player) {
        GameMode gm = player.getGameMode();
        if (gm == GameMode.SURVIVAL || gm == GameMode.ADVENTURE) {
            player.setFlying(false);
            player.setAllowFlight(false);
            player.setFallDistance(0f);
        }
    }

    public boolean hasTemporaryFlight(Player player) {
        return flight.containsKey(player.getUniqueId());
    }

    // ---------------------------------------------------------------- glow

    /** Makes the entity glow for {@code ticks}, unless it was already glowing for another reason. */
    public void glow(Entity entity, long ticks) {
        UUID id = entity.getUniqueId();
        BukkitTask previous = glow.remove(id);
        if (previous != null) {
            previous.cancel();
        } else if (entity.isGlowing()) {
            return;
        }
        entity.setGlowing(true);
        entity.getPersistentDataContainer().set(glowMarker, PersistentDataType.BYTE, (byte) 1);
        glowEntities.put(id, entity);
        glow.put(id, plugin.getServer().getScheduler().runTaskLater(plugin, () -> unglow(id), ticks));
    }

    private void unglow(UUID id) {
        glow.remove(id);
        Entity e = glowEntities.remove(id);
        // A chunk unload/reload during the timer replaces the entity object; the stored one is then
        // invalid, so look the entity up again. If it is unloaded now, onEntitiesLoad clears it later.
        if (e == null || !e.isValid()) e = plugin.getServer().getEntity(id);
        if (e != null && e.isValid()) clearGlow(e);
    }

    private void clearGlow(Entity e) {
        e.setGlowing(false);
        e.getPersistentDataContainer().remove(glowMarker);
    }

    /** NR-040: an entity that unloaded while glowing from us is cleared when it loads again. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        for (Entity e : event.getEntities()) {
            if (!glow.containsKey(e.getUniqueId()) && e.getPersistentDataContainer().has(glowMarker, PersistentDataType.BYTE)) {
                clearGlow(e);
            }
        }
    }

    /**
     * NR-041: undo temporary flight and glow when the player leaves. Otherwise the revert task
     * later finds them offline and skips them, and both flags are saved with the player.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        Player p = event.getPlayer();
        UUID id = p.getUniqueId();
        BukkitTask f = flight.remove(id);
        if (f != null) {
            f.cancel();
            restoreFlight(p);
        }
        BukkitTask g = glow.remove(id);
        if (g != null) {
            g.cancel();
            glowEntities.remove(id);
            clearGlow(p);
        }
    }

    /** NR-040: a player who logged out glowing (e.g. the server crashed) is cleared on join. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(org.bukkit.event.player.PlayerJoinEvent event) {
        Player p = event.getPlayer();
        if (p.getPersistentDataContainer().has(glowMarker, PersistentDataType.BYTE)) clearGlow(p);
    }

    // ---------------------------------------------------------------- cobwebs

    /** Removes the cobweb at {@code loc} after {@code ticks}, if it is still there. */
    public void expireWeb(Location loc, long ticks) {
        Location key = loc.getBlock().getLocation();
        BukkitTask previous = webs.remove(key);
        if (previous != null) previous.cancel();
        webs.put(key, plugin.getServer().getScheduler().runTaskLater(plugin, () -> removeWeb(key), ticks));
    }

    private void removeWeb(Location key) {
        webs.remove(key);
        if (key.getWorld() != null && key.getBlock().getType() == Material.COBWEB) {
            key.getBlock().setType(Material.AIR);
        }
    }

    // ---------------------------------------------------------------- shutdown

    /** Reverts everything still active. Called from onDisable. */
    public void revertAll() {
        for (UUID id : new ArrayList<>(flight.keySet())) {
            BukkitTask task = flight.remove(id);
            if (task != null) task.cancel();
            Player p = plugin.getServer().getPlayer(id);
            if (p != null) restoreFlight(p);
        }
        for (UUID id : new ArrayList<>(glow.keySet())) {
            glow.get(id).cancel();
            unglow(id);
        }
        for (Location loc : new ArrayList<>(webs.keySet())) {
            webs.get(loc).cancel();
            removeWeb(loc);
        }
    }
}
