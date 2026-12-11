package dev.aponder.novarelics.texture;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

/** Input parsing for skull textures (NR-015); no server needed. */
class SkullTextureUtilTest {

    private static final String HASH = "4f1ab9b0c39d6a8b8d0b2e3e5b7c1a0d6c0f6a7e1b2c3d4e5f60718293a4b5c6";
    private static final String URL = "https://textures.minecraft.net/texture/" + HASH;

    @Test
    void urlPassesThrough() {
        assertEquals(URL, SkullTextureUtil.toTextureUrl(URL));
    }

    @Test
    void bareHashBecomesTextureUrl() {
        assertEquals(URL, SkullTextureUtil.toTextureUrl(HASH));
        assertEquals(URL, SkullTextureUtil.toTextureUrl(HASH.toUpperCase()));
    }

    @Test
    void base64TexturesValueIsDecoded() {
        String json = "{\"textures\":{\"SKIN\":{\"url\":\"" + URL + "\"}}}";
        assertEquals(URL, SkullTextureUtil.toTextureUrl(
                Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8))));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "not a texture", "aGVsbG8="})
    void garbageGivesNull(String input) {
        assertNull(SkullTextureUtil.toTextureUrl(input));
    }
}
