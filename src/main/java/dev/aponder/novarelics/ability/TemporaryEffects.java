package dev.aponder.novarelics.ability;

import dev.aponder.novarelics.NovaRelics;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

/**
 * Owns every temporary world/player change made by abilities so it can be undone correctly
 * (NR-020): when it expires, when the same effect is re-applied, and when the plugin is disabled
 * (scheduled tasks are cancelled on disable, so without this the changes would become permanent).
 */
public class TemporaryEffects {

    private final NovaRelics plugin;

    /** Players whose flight we granted (they did not already have it) → pending revert task. */
    private final Map<UUID, BukkitTask> flight = new HashMap<>();
    /** Entities we made glow (they were not already glowing) → pending revert task. */
    private final Map<UUID, BukkitTask> glow = new HashMap<>();
    private final Map<UUID, Entity> glowEntities = new HashMap<>();
    /** Cobwebs we placed → pending removal task. */
    private final Map<Location, BukkitTask> webs = new HashMap<>();

    public TemporaryEffects(NovaRelics plugin) {
        this.plugin = plugin;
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
        if (!player.isOnline()) return;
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
        glowEntities.put(id, entity);
        glow.put(id, plugin.getServer().getScheduler().runTaskLater(plugin, () -> unglow(id), ticks));
    }

    private void unglow(UUID id) {
        glow.remove(id);
        Entity e = glowEntities.remove(id);
        if (e != null && e.isValid()) e.setGlowing(false);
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
