package dev.tieredsmp.config.settings;

import dev.tieredsmp.config.SectionReader;
import org.jetbrains.annotations.NotNull;

/**
 * The {@code display} section.
 *
 * @param tabList ranks in the tab list
 * @param nameTag ranks above players' heads
 * @param chat    ranks in chat
 */
public record DisplaySettings(@NotNull TabList tabList, @NotNull NameTag nameTag, @NotNull Chat chat) {

    /**
     * Ranks in the tab list.
     *
     * @param enabled    whether names in the tab list are changed
     * @param format     how a name is written
     * @param sortByRank whether the best ranks are at the top
     */
    public record TabList(boolean enabled, @NotNull String format, boolean sortByRank) {
    }

    /**
     * Ranks above players' heads.
     *
     * @param enabled          whether name tags are changed
     * @param prefix           text in front of the name
     * @param showVanillaRanks whether ranks without bonuses are shown too
     */
    public record NameTag(boolean enabled, @NotNull String prefix, boolean showVanillaRanks) {
    }

    /**
     * Ranks in chat.
     *
     * @param enabled whether the plugin formats chat messages
     * @param format  how a chat message is written
     */
    public record Chat(boolean enabled, @NotNull String format) {
    }

    static DisplaySettings read(SectionReader in) {
        SectionReader tab = in.section("tab-list");
        SectionReader tag = in.section("name-tag");
        SectionReader chat = in.section("chat");
        return new DisplaySettings(
                new TabList(tab.flag("enabled"), tab.text("format"), tab.flag("sort-by-rank")),
                new NameTag(tag.flag("enabled"), tag.text("prefix"), tag.flag("show-vanilla-ranks")),
                new Chat(chat.flag("enabled"), chat.text("format")));
    }
}
