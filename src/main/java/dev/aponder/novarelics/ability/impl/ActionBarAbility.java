package dev.aponder.novarelics.ability.impl;

import dev.aponder.novarelics.NovaRelics;
import dev.aponder.novarelics.ability.Ability;
import dev.aponder.novarelics.ability.AbilityConfig;
import dev.aponder.novarelics.ability.AbilityContext;
import dev.aponder.novarelics.util.MiniMsg;

public class ActionBarAbility extends Ability {

    public ActionBarAbility(NovaRelics plugin) {
        super(plugin);
    }

    @Override
    public boolean execute(AbilityConfig config, AbilityContext context) {
        String message = config.getString("message", "");
        if (message.isEmpty()) return false;
        String resolved = message
                .replace("%player%", context.getPlayer().getName())
                .replace("%relic%", context.getRelic().getDisplayName());
        // Spigot chat API: available on Spigot and Paper (Player#sendActionBar(String) is Paper-only, NR-003)
        context.getPlayer().spigot().sendMessage(net.md_5.bungee.api.ChatMessageType.ACTION_BAR,
                net.md_5.bungee.api.chat.TextComponent.fromLegacyText(MiniMsg.toLegacy(resolved)));
        return true;
    }

    @Override
    public String getName() { return "Action Bar"; }

    @Override
    public String getDescription() { return "Shows a message in the player's action bar."; }
}
