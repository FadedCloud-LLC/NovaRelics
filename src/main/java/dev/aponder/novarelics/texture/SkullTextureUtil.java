package dev.aponder.novarelics.texture;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.profile.PlayerProfile;
import org.bukkit.profile.PlayerTextures;

import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Custom player-head textures via the public PlayerProfile API (Spigot and Paper 1.18.1+), NR-015.
 *
 * <p>The previous implementation injected an authlib GameProfile into CraftMetaSkull by reflection,
 * which silently fails since 1.20.5 (the field became a ResolvableProfile) and gave every item a
 * random profile UUID, so identical relics never stacked. Profile UUIDs are now derived from the
 * texture, so the same texture always yields similar (stackable) items.
 *
 * <p>Accepted inputs: a full texture URL, a bare texture hash, or the base64 "textures" value
 * used by head sites ({"textures":{"SKIN":{"url":"..."}}}).
 */
public final class SkullTextureUtil {

    private static final String TEXTURE_HOST = "https://textures.minecraft.net/texture/";
    private static final Pattern URL_IN_JSON = Pattern.compile("\"url\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern BARE_HASH = Pattern.compile("[0-9a-fA-F]{32,128}");
    private static final Logger LOG = Logger.getLogger("NovaRelics");

    private SkullTextureUtil() {}

    public static ItemStack fromBase64(String value) {
        String url = toTextureUrl(value);
        return url == null ? new ItemStack(Material.PLAYER_HEAD) : fromUrl(url);
    }

    public static ItemStack fromUrl(String url) {
        ItemStack skull = new ItemStack(Material.PLAYER_HEAD);
        if (url == null || url.isEmpty()) return skull;
        SkullMeta meta = (SkullMeta) skull.getItemMeta();
        if (meta == null) return skull;
        try {
            UUID id = UUID.nameUUIDFromBytes(("NovaRelics:" + url).getBytes(StandardCharsets.UTF_8));
            PlayerProfile profile = Bukkit.createPlayerProfile(id, "NovaRelics");
            PlayerTextures textures = profile.getTextures();
            textures.setSkin(toUrl(url));
            profile.setTextures(textures);
            meta.setOwnerProfile(profile);
            skull.setItemMeta(meta);
        } catch (MalformedURLException | IllegalArgumentException e) {
            LOG.warning("Invalid skull texture '" + url + "': " + e.getMessage());
        }
        return skull;
    }

    /** Normalises any accepted input to a texture URL, or null if it cannot be understood. */
    static String toTextureUrl(String value) {
        if (value == null || value.isBlank()) return null;
        String v = value.trim();
        if (v.startsWith("http://") || v.startsWith("https://")) return v;
        if (BARE_HASH.matcher(v).matches()) return TEXTURE_HOST + v.toLowerCase();
        try {
            String json = new String(Base64.getDecoder().decode(v), StandardCharsets.UTF_8);
            Matcher m = URL_IN_JSON.matcher(json);
            if (m.find()) return m.group(1);
        } catch (IllegalArgumentException ignored) {
            // not base64
        }
        return null;
    }

    private static URL toUrl(String url) throws MalformedURLException {
        return URI.create(url).toURL();
    }
}
