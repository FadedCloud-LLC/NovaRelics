package com.nexomc.nexo.api;

import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;

/** Test stand-in for Nexo's {@code NexoItems.itemFromId(String).build()}. Test sources only. */
public class NexoItems {
    public static final Map<String, ItemStack> ITEMS = new HashMap<>();

    public static ItemBuilder itemFromId(String id) {
        ItemStack i = ITEMS.get(id);
        return i == null ? null : new ItemBuilder(i);
    }

    public static class ItemBuilder {
        private final ItemStack item;
        ItemBuilder(ItemStack item) { this.item = item; }
        public ItemStack build() { return item.clone(); }
    }
}
