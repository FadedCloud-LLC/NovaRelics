package dev.aponder.novarelics.trigger.impl;

import dev.aponder.novarelics.NovaRelics;
import dev.aponder.novarelics.relic.RelicDefinition;
import dev.aponder.novarelics.trigger.TriggerType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;

public class CommandTrigger implements Listener {

    private final NovaRelics plugin;

    public CommandTrigger(NovaRelics plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        String message = event.getMessage();

        for (ItemStack item : getAllRelicItems(player)) {
            RelicDefinition relic = plugin.getRelicManager().getRelicFromItem(item);
            if (relic == null || !relic.hasTrigger(TriggerType.COMMAND)) continue;

            // NR-018: dispatch once per relic, with only the abilities whose pattern matches
            List<dev.aponder.novarelics.ability.AbilityConfig> matching =
                    relic.getAbilitiesForTrigger(TriggerType.COMMAND).stream()
                            .filter(cfg -> matches(message, cfg.getString("command-pattern", "")))
                            .toList();
            plugin.getTriggerManager().dispatch(player, item, relic, TriggerType.COMMAND, event, matching);
        }
    }

    /**
     * True when the command is exactly {@code pattern} (case-insensitive), optionally followed by
     * arguments. "/home" matches "home" and "home bed" but not "homes" (NR-018).
     */
    static boolean matches(String message, String pattern) {
        if (pattern == null || pattern.isBlank()) return false;
        String cmd = message.startsWith("/") ? message.substring(1) : message;
        String p = pattern.trim().toLowerCase(java.util.Locale.ROOT);
        if (p.startsWith("/")) p = p.substring(1);
        String c = cmd.trim().toLowerCase(java.util.Locale.ROOT);
        return c.equals(p) || c.startsWith(p + " ");
    }

    private List<ItemStack> getAllRelicItems(Player player) {
        List<ItemStack> items = new java.util.ArrayList<>();
        ItemStack main = player.getInventory().getItemInMainHand();
        if (plugin.getRelicManager().isRelic(main)) items.add(main);
        ItemStack off = player.getInventory().getItemInOffHand();
        if (plugin.getRelicManager().isRelic(off)) items.add(off);
        for (ItemStack armor : player.getInventory().getArmorContents()) {
            if (armor != null && plugin.getRelicManager().isRelic(armor)) items.add(armor);
        }
        return items;
    }
}
