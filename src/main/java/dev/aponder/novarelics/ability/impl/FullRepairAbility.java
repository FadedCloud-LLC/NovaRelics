package dev.aponder.novarelics.ability.impl;

import dev.aponder.novarelics.NovaRelics;
import dev.aponder.novarelics.ability.Ability;
import dev.aponder.novarelics.ability.AbilityConfig;
import dev.aponder.novarelics.ability.AbilityContext;
import dev.aponder.novarelics.util.ItemUtil;
import dev.aponder.novarelics.util.MiniMsg;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;

public class FullRepairAbility extends Ability {

    public FullRepairAbility(NovaRelics plugin) {
        super(plugin);
    }

    @Override
    public boolean prepare(AbilityConfig config, AbilityContext context) {
        PrepareAnvilEvent event = context.getEvent(PrepareAnvilEvent.class);
        if (event == null) return false;

        AnvilInventory inv = event.getInventory();
        ItemStack target = inv.getItem(0);
        if (!ItemUtil.isDamageable(target)) return false;
        if (ItemUtil.isFullyRepaired(target)) return false;
        // NR-021: optional whitelist, e.g. allowed-items: [DIAMOND_SWORD, NETHERITE_PICKAXE]; empty = all
        Object allowed = config.getParams().get("allowed-items");
        if (allowed instanceof java.util.List<?> list && !list.isEmpty()
                && list.stream().noneMatch(m -> String.valueOf(m).equalsIgnoreCase(target.getType().name()))) {
            return false;
        }

        ItemStack result = ItemUtil.fullyRepair(target);
        event.setResult(result);
        // NR-006: vanilla only lets survival players take an anvil result whose cost is > 0
        int cost = Math.max(1, config.getInt("xp-cost", 1));
        inv.setRepairCost(cost);
        reapplyCostNextTick(inv, result, cost);

        context.put("target_item", target);
        return true;
    }

    /**
     * NR-053: for item pairs vanilla cannot combine (any tool + a relic), CraftBukkit (Spigot) fires
     * PrepareAnvilEvent and then overwrites the cost slot, discarding the plugin's cost, so survival
     * players can never take the result. Paper sets the cost before the event. Re-applying the cost one
     * tick later works on both: nothing recomputes the anvil until its inputs change.
     */
    private void reapplyCostNextTick(AnvilInventory inv, ItemStack result, int cost) {
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            ItemStack shown = inv.getItem(2);
            if (shown == null || !shown.isSimilar(result)) return;   // inputs changed meanwhile
            if (inv.getViewers().isEmpty()) return;
            if (inv.getRepairCost() != cost) inv.setRepairCost(cost);
        });
    }

    @Override
    public boolean execute(AbilityConfig config, AbilityContext context) {
        // Money cost check via Vault
        // NR-005: payment happens first; any failure cancels the anvil click so the
        // repaired result cannot be taken for free.
        double moneyCost = config.getDouble("money-cost", 0.0);
        if (moneyCost > 0) {
            var vault = plugin.getHookManager().getVaultHook();
            if (!vault.isEnabled()) {
                plugin.getLogger().warning("FULL_REPAIR on relic " + context.getRelic().getId()
                        + " has money-cost " + moneyCost + " but no Vault economy is available; denying.");
                return deny(context);
            }
            if (vault.getBalance(context.getPlayer()) < moneyCost
                    || !vault.withdraw(context.getPlayer(), moneyCost)) {
                String msg = plugin.getConfigManager().getMessage("ability-full-repair-no-money",
                        "<cost>", String.valueOf(moneyCost));
                MiniMsg.send(context.getPlayer(), MiniMsg.parse(msg));
                return deny(context);
            }
        }

        // Success message. NR-052: the click runs in a new context, so the item being repaired is read
        // from the anvil; its display name is legacy (§) text and must be converted before MiniMessage
        // sees it (the raw name made MiniMessage throw on real servers, and named the wool instead).
        ItemStack target = repairedItem(context);
        String itemName = target.hasItemMeta() && target.getItemMeta().hasDisplayName()
                ? MiniMsg.fromLegacy(target.getItemMeta().getDisplayName())
                : target.getType().name();
        String msg = plugin.getConfigManager().getMessage("ability-full-repair-success",
                "<item>", itemName);
        MiniMsg.send(context.getPlayer(), MiniMsg.parse(msg));
        return true;
    }

    private static ItemStack repairedItem(AbilityContext context) {
        if (context.getOriginalEvent() instanceof org.bukkit.event.inventory.InventoryClickEvent click
                && click.getInventory() instanceof AnvilInventory anvil) {
            ItemStack first = anvil.getItem(0);
            if (first != null && !first.getType().isAir()) return first;
        }
        return context.get("target_item", context.getRelicItem());
    }

    private static boolean deny(AbilityContext context) {
        if (context.getOriginalEvent() instanceof org.bukkit.event.Cancellable click) click.setCancelled(true);
        return false;
    }

    @Override
    public String getName() { return "Full Repair"; }

    @Override
    public String getDescription() { return "Fully repairs a damaged item when used in an anvil."; }
}
