package dev.aponder.novarelics.trigger.impl;

import dev.aponder.novarelics.NovaRelics;
import dev.aponder.novarelics.relic.RelicDefinition;
import dev.aponder.novarelics.trigger.TriggerType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.event.inventory.InventoryClickEvent;

public class EquipTrigger implements Listener {

    private final NovaRelics plugin;

    public EquipTrigger(NovaRelics plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onHeldChange(PlayerItemHeldEvent event) {
        Player player = event.getPlayer();
        ItemStack prev = player.getInventory().getItem(event.getPreviousSlot());
        ItemStack next = player.getInventory().getItem(event.getNewSlot());

        // UNEQUIP previous
        if (prev != null && plugin.getRelicManager().isRelic(prev)) {
            RelicDefinition relic = plugin.getRelicManager().getRelicFromItem(prev);
            if (relic != null && relic.hasTrigger(TriggerType.UNEQUIP)) {
                plugin.getTriggerManager().dispatch(player, prev, relic,
                        TriggerType.UNEQUIP, event);
            }
        }

        // EQUIP next
        if (next != null && plugin.getRelicManager().isRelic(next)) {
            RelicDefinition relic = plugin.getRelicManager().getRelicFromItem(next);
            if (relic != null && relic.hasTrigger(TriggerType.EQUIP)) {
                plugin.getTriggerManager().dispatch(player, next, relic,
                        TriggerType.EQUIP, event);
            }
        }
    }

    // ------------------------------------------------------------------ armor (NR-017)
    // Armor can change through many paths (click, shift-click, number keys, drag, right-click
    // equip, dispensers) and through any inventory view. Rather than guessing slot numbers per
    // view, take a snapshot of the armor relics when such an action happens and compare it one
    // tick later, after the server has applied the change.

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onArmorChange(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player player) scheduleArmorDiff(player);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onArmorDrag(org.bukkit.event.inventory.InventoryDragEvent event) {
        if (event.getWhoClicked() instanceof Player player) scheduleArmorDiff(player);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRightClickEquip(org.bukkit.event.player.PlayerInteractEvent event) {
        if (event.getItem() != null) scheduleArmorDiff(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDispenseArmor(org.bukkit.event.block.BlockDispenseArmorEvent event) {
        if (event.getTargetEntity() instanceof Player player) scheduleArmorDiff(player);
    }

    private final java.util.Set<java.util.UUID> pendingDiff = java.util.concurrent.ConcurrentHashMap.newKeySet();

    void scheduleArmorDiff(Player player) {
        if (!pendingDiff.add(player.getUniqueId())) return; // one diff per tick is enough
        String[] before = armorRelicIds(player);
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            pendingDiff.remove(player.getUniqueId());
            if (!player.isOnline()) return;
            ItemStack[] now = player.getInventory().getArmorContents();
            String[] after = armorRelicIds(player);
            for (int i = 0; i < after.length; i++) {
                if (java.util.Objects.equals(before[i], after[i])) continue;
                if (before[i] != null) {
                    RelicDefinition old = plugin.getRelicManager().getRelic(before[i]);
                    if (old != null) plugin.getTriggerManager().dispatch(player, null, old, TriggerType.UNEQUIP, null);
                }
                if (after[i] != null) {
                    RelicDefinition put = plugin.getRelicManager().getRelic(after[i]);
                    if (put != null) plugin.getTriggerManager().dispatch(player, now[i], put, TriggerType.EQUIP, null);
                }
            }
        });
    }

    private String[] armorRelicIds(Player player) {
        ItemStack[] armor = player.getInventory().getArmorContents();
        String[] ids = new String[armor.length];
        for (int i = 0; i < armor.length; i++) {
            ids[i] = dev.aponder.novarelics.relic.RelicBuilder.getRelicId(armor[i]);
        }
        return ids;
    }
}
