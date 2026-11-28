package dev.aponder.novarelics.commands;

import dev.aponder.novarelics.command.sub.GiveSubCommand;
import dev.aponder.novarelics.support.PluginTestBase;
import org.bukkit.command.PluginCommand;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.io.File;
import java.lang.reflect.Field;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** What each sub-command tells the sender, checked by text (mutation testing showed these were unasserted). */
class CommandMessageTest extends PluginTestBase {

    private PlayerMock admin;
    private PluginCommand cmd;

    @BeforeEach
    void setUp() {
        admin = op();
        cmd = plugin.getCommand("novarelics");
        messages(admin);
    }

    private List<String> run(String line) {
        server.dispatchCommand(admin, line);
        return messages(admin);
    }

    private static boolean has(List<String> out, String needle) {
        return out.stream().anyMatch(m -> m.contains(needle));
    }

    @Test
    void infoShowsEveryField() {
        var r = plugin.getRelicManager().getRelic("teleport_crystal");
        List<String> out = run("nr info teleport_crystal");
        assertTrue(has(out, "Relic Info: teleport_crystal"), out.toString());
        assertTrue(has(out, "Name:"));
        assertTrue(has(out, "Rarity: " + r.getRarity()), out.toString());
        assertTrue(has(out, "Trigger:"));
        assertTrue(has(out, "Cooldown: " + r.getCooldownSeconds() + "s"));
    }

    @Test
    @DisplayName("NR-051 /nr info fills the rarity colour instead of printing <rarity_color>")
    void infoRarityColourIsFilledIn() {
        List<String> out = run("nr info teleport_crystal");
        assertFalse(has(out, "<rarity_color>"), "unfilled placeholder shown to the player: " + out);
    }

    @Test
    void infoForARelicWithoutTriggersSaysNone() {
        installRelic("bare", "id: bare\nmaterial: STICK\n");
        assertTrue(has(run("nr info bare"), "Trigger: None"));
    }

    @Test
    void listShowsHeaderCountAndEveryRelic() {
        int n = plugin.getRelicManager().getCount();
        List<String> out = run("nr list");
        assertTrue(has(out, "(" + n + ")"), out.toString());
        for (String id : plugin.getRelicManager().getRelicIds()) assertTrue(has(out, id), "missing " + id);
    }

    @Test
    void listWhenEmpty() {
        for (String id : plugin.getRelicManager().getRelicIds()) plugin.getRelicManager().delete(id);
        assertTrue(has(run("nr list"), "No relics are currently loaded"));
    }

    @Test
    void helpListsOnlyCommandsTheSenderMayRun() {
        List<String> adminHelp = run("nr help");
        assertTrue(has(adminHelp, "/nr give"));
        assertTrue(has(adminHelp, "/nr list"));
        PlayerMock p = player();
        messages(p);
        server.dispatchCommand(p, "nr");
        List<String> playerHelp = messages(p);
        assertTrue(has(playerHelp, "/nr list"));
        assertFalse(has(playerHelp, "/nr give"), "help advertised a command the player cannot run");
    }

    @Test
    void reloadConfirms() {
        assertTrue(has(run("nr reload"), "reloaded successfully"));
    }

    @Test
    void createConfirmsAndRejectsDuplicatesAndBadIds() {
        assertTrue(has(run("nr create fresh_one"), "fresh_one"));
        assertNotNull(plugin.getRelicManager().getRelic("fresh_one"));
        assertTrue(has(run("nr create fresh_one"), "already exists"));
        assertFalse(run("nr create ../escape").isEmpty());
        assertNull(plugin.getRelicManager().getRelic("../escape"));
    }

    @Test
    void deleteConfirmsAndReportsUnknown() {
        assertTrue(has(run("nr delete ore_charm"), "ore_charm"));
        assertNull(plugin.getRelicManager().getRelic("ore_charm"));
        assertTrue(has(run("nr delete ore_charm"), "was not found"));
    }

    @Test
    void editorOpensWithMessage() {
        assertTrue(has(run("nr editor"), "Opening relic editor"));
        assertTrue(has(run("nr editor teleport_crystal"), "Opening relic editor"));
    }

    @Test
    void exportConfirmsWithTheFileAndReportsFailure() {
        assertTrue(has(run("nr export teleport_crystal"), "exports/teleport_crystal.yml"));
        File blocker = new File(plugin.getDataFolder(), "exports/ore_charm.yml");
        assertTrue(new File(blocker, "keep").mkdirs(), "a non-empty directory where the export should go");
        assertTrue(has(run("nr export ore_charm"), "Export failed"));
    }

    @Test
    void giveConfirmsToBothPlayers() {
        PlayerMock target = player();
        messages(target);
        List<String> out = run("nr give " + target.getName() + " teleport_crystal 3");
        assertTrue(has(out, target.getName()), out.toString());
        assertTrue(has(out, "3"));
        assertFalse(messages(target).isEmpty(), "the receiver is told too");
    }

    @Test
    @DisplayName("give accepts exactly the maximum amount and rejects one more")
    void giveAmountBoundary() throws Exception {
        Field f = GiveSubCommand.class.getDeclaredField("MAX_AMOUNT");
        f.setAccessible(true);
        int max = f.getInt(null);
        PlayerMock target = player();
        assertFalse(has(run("nr give " + target.getName() + " teleport_crystal " + max), "Invalid amount"));
        assertTrue(has(run("nr give " + target.getName() + " teleport_crystal " + (max + 1)), "Invalid amount"));
    }

    @Test
    void takeConfirms() {
        PlayerMock target = player();
        run("nr give " + target.getName() + " teleport_crystal 1");
        assertFalse(run("nr take " + target.getName() + " teleport_crystal").isEmpty());
        assertEquals(0, count(target.getInventory(), "teleport_crystal"));
    }

    @Test
    void argumentCompletionForDeleteEditorAndGive() {
        PlayerMock other = player();
        assertEquals(List.of("teleport_crystal"), cmd.getTabCompleter().onTabComplete(admin, cmd, "nr", new String[]{"delete", "telep"}));
        assertEquals(List.of("teleport_crystal"), cmd.getTabCompleter().onTabComplete(admin, cmd, "nr", new String[]{"editor", "telep"}));
        assertTrue(cmd.getTabCompleter().onTabComplete(admin, cmd, "nr", new String[]{"delete", "a", "b"}).isEmpty());
        assertTrue(cmd.getTabCompleter().onTabComplete(admin, cmd, "nr", new String[]{"editor", "a", "b"}).isEmpty());
        assertEquals(List.of("teleport_crystal"), cmd.getTabCompleter().onTabComplete(admin, cmd, "nr", new String[]{"give", other.getName(), "telep"}));
        assertTrue(cmd.getTabCompleter().onTabComplete(admin, cmd, "nr", new String[]{"give", other.getName().toUpperCase().substring(0, 2)})
                .contains(other.getName()), "player-name completion is case-insensitive");
        assertTrue(cmd.getTabCompleter().onTabComplete(admin, cmd, "nr", new String[]{"give", "x", "y", "z"}).isEmpty());
    }
}
