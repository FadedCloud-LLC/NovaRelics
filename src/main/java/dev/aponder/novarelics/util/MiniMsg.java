package dev.aponder.novarelics.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.command.CommandSender;

import java.util.regex.Pattern;

public final class MiniMsg {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    /**
     * Hex-capable legacy serializer, built explicitly (NR-009). legacySection() only supports hex
     * when the platform supplies it (Paper does); built this way it works everywhere.
     */
    private static final LegacyComponentSerializer LEGACY_SECTION = LegacyComponentSerializer.builder()
            .character(LegacyComponentSerializer.SECTION_CHAR)
            .hexColors()
            .useUnusualXRepeatedCharacterHexFormat()
            .build();

    private static final Pattern LEGACY_CODE = Pattern.compile("(?i)&([0-9a-fk-or])");
    private static final java.util.Map<Character, String> LEGACY_TAGS = java.util.Map.ofEntries(
            java.util.Map.entry('0', "<black>"), java.util.Map.entry('1', "<dark_blue>"),
            java.util.Map.entry('2', "<dark_green>"), java.util.Map.entry('3', "<dark_aqua>"),
            java.util.Map.entry('4', "<dark_red>"), java.util.Map.entry('5', "<dark_purple>"),
            java.util.Map.entry('6', "<gold>"), java.util.Map.entry('7', "<gray>"),
            java.util.Map.entry('8', "<dark_gray>"), java.util.Map.entry('9', "<blue>"),
            java.util.Map.entry('a', "<green>"), java.util.Map.entry('b', "<aqua>"),
            java.util.Map.entry('c', "<red>"), java.util.Map.entry('d', "<light_purple>"),
            java.util.Map.entry('e', "<yellow>"), java.util.Map.entry('f', "<white>"),
            java.util.Map.entry('k', "<obfuscated>"), java.util.Map.entry('l', "<bold>"),
            java.util.Map.entry('m', "<strikethrough>"), java.util.Map.entry('n', "<underlined>"),
            java.util.Map.entry('o', "<italic>"), java.util.Map.entry('r', "<reset>"));
    private static final Pattern HEX_PATTERN = Pattern.compile("&#([0-9A-Fa-f]{6})");

    private MiniMsg() {}

    public static Component parse(String text) {
        if (text == null || text.isEmpty()) return Component.empty();
        text = HEX_PATTERN.matcher(text).replaceAll("<#$1>");
        if (text.indexOf('&') >= 0) {
            // NR-009: translate legacy &-codes into MiniMessage tags (previously shown literally)
            text = LEGACY_CODE.matcher(text).replaceAll(m ->
                    java.util.regex.Matcher.quoteReplacement(
                            LEGACY_TAGS.get(Character.toLowerCase(m.group(1).charAt(0)))));
        }
        return MM.deserialize(text);
    }

    public static String strip(String text) {
        if (text == null) return "";
        return MM.stripTags(text);
    }

    public static String toLegacy(String text) {
        return LEGACY_SECTION.serialize(parse(text));
    }

    /**
     * Legacy (§) text, such as {@code ItemMeta#getDisplayName()}, as MiniMessage source that keeps its
     * colours. MiniMessage refuses § codes outright, so such text must go through here before parse().
     */
    public static String fromLegacy(String legacy) {
        if (legacy == null || legacy.isEmpty()) return "";
        return MM.serialize(LEGACY_SECTION.deserialize(legacy));
    }

    public static void send(CommandSender sender, Component component) {
        sender.sendMessage(LEGACY_SECTION.serialize(component));
    }

    public static void send(CommandSender sender, String miniMessage) {
        send(sender, parse(miniMessage));
    }
}
