package dev.lone.itemsadder.api;

import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;

/**
 * Test stand-in for ItemsAdder's API with the two members NovaRelics' reflection uses
 * ({@code static getInstance(String)}, {@code getItemStack()}). Test sources only; never shipped.
 */
public class CustomStack {
    public static final Map<String, ItemStack> ITEMS = new HashMap<>();
    private final ItemStack item;

    private CustomStack(ItemStack item) { this.item = item; }

    public static CustomStack getInstance(String id) {
        if ("explode".equals(id)) throw new IllegalStateException("ItemsAdder not loaded yet");
        ItemStack i = ITEMS.get(id);
        return i == null ? null : new CustomStack(i);
    }

    public ItemStack getItemStack() { return item.clone(); }
}
