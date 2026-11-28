package dev.aponder.novarelics.util;

public final class ColorUtil {

    private ColorUtil() {}

    public static org.bukkit.Color toBukkitColor(String hex) {
        if (hex == null || hex.isEmpty()) return org.bukkit.Color.WHITE;
        String clean = hex.startsWith("#") ? hex.substring(1) : hex;
        try {
            int rgb = Integer.parseInt(clean, 16);
            return org.bukkit.Color.fromRGB(rgb);
        } catch (IllegalArgumentException e) {
            // NR-045: also covers values outside 0..FFFFFF (e.g. 8-digit ARGB), which fromRGB rejects
            return org.bukkit.Color.WHITE;
        }
    }
}
