package dev.aponder.novarelics.trigger.impl;

import dev.aponder.novarelics.NovaRelics;
import dev.aponder.novarelics.trigger.TriggerType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;

public class EntityDamagedTrigger implements Listener {

    private final NovaRelics plugin;

    public EntityDamagedTrigger(NovaRelics plugin) {
        this.plugin = plugin;
    }

    // Player RECEIVES damage
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamaged(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        plugin.getTriggerManager().dispatchFromAllSlots(player, TriggerType.ENTITY_DAMAGED, event);
    }

    /**
     * Death prevention (PREVENT_DEATH) happens here, on the hit that would kill, after other
     * plugins had their say (HIGHEST, ignoreCancelled). A totem of undying in either hand takes
     * precedence, exactly as in vanilla.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onLethalDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (player.getHealth() - event.getFinalDamage() > 0) return;
        if (holdsTotem(player)) return;
        plugin.getTriggerManager().dispatchLethalDamage(player, event);
    }

    private static boolean holdsTotem(Player player) {
        return player.getInventory().getItemInMainHand().getType() == org.bukkit.Material.TOTEM_OF_UNDYING
                || player.getInventory().getItemInOffHand().getType() == org.bukkit.Material.TOTEM_OF_UNDYING;
    }
}
