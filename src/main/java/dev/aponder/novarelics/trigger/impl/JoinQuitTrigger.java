package dev.aponder.novarelics.trigger.impl;

import dev.aponder.novarelics.NovaRelics;
import dev.aponder.novarelics.trigger.TriggerType;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public class JoinQuitTrigger implements Listener {

    private final NovaRelics plugin;

    public JoinQuitTrigger(NovaRelics plugin) {
        this.plugin = plugin;
    }

    /**
     * Player data (and DATABASE-mode cooldowns) are loaded here, on the login thread, so the main
     * thread never waits for the database (NR-011).
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPreLogin(org.bukkit.event.player.AsyncPlayerPreLoginEvent event) {
        if (event.getLoginResult() != org.bukkit.event.player.AsyncPlayerPreLoginEvent.Result.ALLOWED) return;
        java.util.UUID id = event.getUniqueId();
        plugin.getStorageManager().preload(id);
        if (plugin.getCooldownManager().usesDatabase()) {
            plugin.getCooldownManager().load(id, plugin.getStorageManager().loadCooldowns(id));
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onJoin(PlayerJoinEvent event) {
        plugin.getTriggerManager().dispatchFromAllSlots(
                event.getPlayer(), TriggerType.JOIN, event);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onQuit(PlayerQuitEvent event) {
        plugin.getTriggerManager().dispatchFromAllSlots(
                event.getPlayer(), TriggerType.QUIT, event);
        plugin.getStorageManager().unloadPlayer(event.getPlayer().getUniqueId());
        plugin.getCooldownManager().pruneExpired(event.getPlayer().getUniqueId());
    }
}
