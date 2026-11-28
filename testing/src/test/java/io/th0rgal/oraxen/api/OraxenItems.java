package io.th0rgal.oraxen.api;

import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;

/** Test stand-in for Oraxen's {@code OraxenItems.getItemById(String).build()}. Test sources only. */
public class OraxenItems {
    public static final Map<String, ItemStack> ITEMS = new HashMap<>();

    public static ItemBuilder getItemById(String id) {
        ItemStack i = ITEMS.get(id);
        return i == null ? null : new ItemBuilder(i);
    }

    public static class ItemBuilder {
        private final ItemStack item;
        ItemBuilder(ItemStack item) { this.item = item; }
        public ItemStack build() { return item.clone(); }
    }
}
