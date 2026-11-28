package me.arcaniax.hdb.api;

import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;

/** Test stand-in for HeadDatabase's {@code new HeadDatabaseAPI().getItemHead(String)}. Test sources only. */
public class HeadDatabaseAPI {
    public static final Map<String, ItemStack> HEADS = new HashMap<>();

    public ItemStack getItemHead(String id) {
        ItemStack i = HEADS.get(id);
        return i == null ? null : i.clone();
    }
}
