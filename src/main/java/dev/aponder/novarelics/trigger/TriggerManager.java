package dev.aponder.novarelics.trigger;

import dev.aponder.novarelics.NovaRelics;
import dev.aponder.novarelics.ability.AbilityConfig;
import dev.aponder.novarelics.ability.AbilityContext;
import dev.aponder.novarelics.cooldown.CooldownManager;
import dev.aponder.novarelics.relic.RelicDefinition;
import dev.aponder.novarelics.relic.RelicManager;
import dev.aponder.novarelics.trigger.impl.*;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Map;

public class TriggerManager {

    private final NovaRelics plugin;

    public TriggerManager(NovaRelics plugin) {
        this.plugin = plugin;
    }

    public void register() {
        Listener[] listeners = {
            new ClickTrigger(plugin),
            new AnvilTrigger(plugin),
            new SmithingTableTrigger(plugin),
            new GrindstoneTrigger(plugin),
            new ConsumeTrigger(plugin),
            new BreakBlockTrigger(plugin),
            new PlaceBlockTrigger(plugin),
            new KillMobTrigger(plugin),
            new KillPlayerTrigger(plugin),
            new EntityDamageTrigger(plugin),
            new EntityDamagedTrigger(plugin),
            new PlayerDeathTrigger(plugin),
            new PlayerRespawnTrigger(plugin),
            new ProjectileHitTrigger(plugin),
            new MoveTrigger(plugin),
            new JumpTrigger(plugin),
            new SneakTrigger(plugin),
            new FishTrigger(plugin),
            new EquipTrigger(plugin),
            new JoinQuitTrigger(plugin),
            new WorldChangeTrigger(plugin),
            new CommandTrigger(plugin)
        };

        for (Listener l : listeners) {
            plugin.getServer().getPluginManager().registerEvents(l, plugin);
        }
    }

    /**
     * Central ability dispatch — called by every trigger implementation.
     * Handles cooldown checks, permission checks, and fires each ability config.
     */
    public void dispatch(Player player, ItemStack relicItem, RelicDefinition relic,
                         TriggerType triggerType, Event event) {
        dispatch(player, relicItem, relic, triggerType, event, relic.getAbilitiesForTrigger(triggerType));
    }

    /** Dispatch only {@code abilities} (a subset of the relic's abilities for {@code triggerType}). */
    public void dispatch(Player player, ItemStack relicItem, RelicDefinition relic,
                         TriggerType triggerType, Event event, List<AbilityConfig> abilities) {
        if (abilities == null || abilities.isEmpty()) return;

        // Permission check
        String perm = relic.getPermission();
        if (perm != null && !perm.isEmpty() && !player.hasPermission(perm)) return;

        // Cooldown check
        CooldownManager cooldowns = plugin.getCooldownManager();
        if (cooldowns.isOnCooldown(player, relic)) {
            cooldowns.notifyPlayer(player, relic);
            return;
        }

        // Build ability context
        AbilityContext ctx = new AbilityContext(player, relic, relicItem, triggerType, event);

        // Fire the abilities for this trigger
        boolean anySucceeded = false;
        for (AbilityConfig abilityConfig : abilities) {
            boolean ok = plugin.getAbilityRegistry().fire(abilityConfig, ctx);
            if (ok) anySucceeded = true;
        }

        // Apply cooldown only if at least one ability ran successfully
        if (anySucceeded && relic.getCooldownSeconds() > 0) {
            cooldowns.applyCooldown(player, relic);
        }
    }

    /**
     * Two-phase prepare dispatch for ANVIL and SMITHING_TABLE triggers.
     */
    public boolean dispatchPrepare(Player player, ItemStack relicItem, RelicDefinition relic,
                                    TriggerType triggerType, Event event) {
        if (!relic.hasTrigger(triggerType)) return false;
        AbilityContext ctx = new AbilityContext(player, relic, relicItem, triggerType, event);

        List<AbilityConfig> abilities = relic.getAbilitiesForTrigger(triggerType);
        boolean anySucceeded = false;
        for (AbilityConfig abilityConfig : abilities) {
            if (plugin.getAbilityRegistry().firePrepare(abilityConfig, ctx)) {
                anySucceeded = true;
            }
        }
        return anySucceeded;
    }

    /**
     * Lethal damage is about to kill {@code player}: give relics whose PLAYER_DEATH trigger contains
     * PREVENT_DEATH a chance to save them. If one succeeds, the hit is cancelled, the rest of that
     * relic's PLAYER_DEATH abilities run (heal, launch, effects...) and its cooldown starts.
     * Works on Spigot and Paper (NR-003).
     *
     * @return true if a relic prevented the death
     */
    public boolean dispatchLethalDamage(Player player, org.bukkit.event.entity.EntityDamageEvent event) {
        RelicManager rm = plugin.getRelicManager();
        java.util.List<ItemStack> slots = new java.util.ArrayList<>();
        slots.add(player.getInventory().getItemInMainHand());
        slots.add(player.getInventory().getItemInOffHand());
        slots.addAll(java.util.Arrays.asList(player.getInventory().getArmorContents()));
        for (ItemStack item : slots) {
            RelicDefinition relic = rm.getRelicFromItem(item);
            if (relic == null || !relic.hasTrigger(TriggerType.PLAYER_DEATH)) continue;
            List<AbilityConfig> abilities = relic.getAbilitiesForTrigger(TriggerType.PLAYER_DEATH);
            if (abilities.stream().noneMatch(a -> "PREVENT_DEATH".equals(a.getType()))) continue;
            String perm = relic.getPermission();
            if (perm != null && !perm.isEmpty() && !player.hasPermission(perm)) continue;
            if (plugin.getCooldownManager().isOnCooldown(player, relic)) continue;

            AbilityContext ctx = new AbilityContext(player, relic, item, TriggerType.PLAYER_DEATH, event);
            boolean saved = false;
            for (AbilityConfig cfg : abilities) {
                if ("PREVENT_DEATH".equals(cfg.getType()) && plugin.getAbilityRegistry().fire(cfg, ctx)) {
                    saved = true;
                    break;
                }
            }
            if (!saved) continue;
            for (AbilityConfig cfg : abilities) {
                if (!"PREVENT_DEATH".equals(cfg.getType())) plugin.getAbilityRegistry().fire(cfg, ctx);
            }
            if (relic.getCooldownSeconds() > 0) plugin.getCooldownManager().applyCooldown(player, relic);
            return true;
        }
        return false;
    }

    /**
     * Convenience: find all relics in the player's hand and dispatch.
     */
    public void dispatchFromHand(Player player, TriggerType type, Event event) {
        ItemStack item = player.getInventory().getItemInMainHand();
        RelicDefinition relic = plugin.getRelicManager().getRelicFromItem(item);
        if (relic != null) dispatch(player, item, relic, type, event);
    }

    /**
     * Dispatch checking all held + armor slots for passive relics.
     */
    public void dispatchFromAllSlots(Player player, TriggerType type, Event event) {
        for (Map.Entry<ItemStack, RelicDefinition> e : equippedRelics(player).entrySet()) {
            dispatch(player, e.getKey(), e.getValue(), type, event);
        }
    }

    /**
     * Relics in main hand, off hand and armor, each relic definition at most once (NR-033):
     * wearing the same relic in two slots does not fire its abilities twice.
     */
    public Map<ItemStack, RelicDefinition> equippedRelics(Player player) {
        RelicManager rm = plugin.getRelicManager();
        Map<ItemStack, RelicDefinition> result = new java.util.IdentityHashMap<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        java.util.List<ItemStack> slots = new java.util.ArrayList<>();
        slots.add(player.getInventory().getItemInMainHand());
        slots.add(player.getInventory().getItemInOffHand());
        slots.addAll(java.util.Arrays.asList(player.getInventory().getArmorContents()));
        for (ItemStack item : slots) {
            if (item == null) continue;
            RelicDefinition relic = rm.getRelicFromItem(item);
            if (relic != null && seen.add(relic.getId())) result.put(item, relic);
        }
        return result;
    }
}
