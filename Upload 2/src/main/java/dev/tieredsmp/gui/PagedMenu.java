package dev.tieredsmp.gui;

import dev.tieredsmp.PluginServices;
import dev.tieredsmp.message.Tags;
import java.util.List;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * A menu with a list that may need several pages. The bottom row holds the navigation.
 *
 * @param <T> type of the list entries
 */
public abstract class PagedMenu<T> extends Menu {

    private static final int ENTRIES_PER_PAGE = 45;

    private final List<T> entries;
    private final int page;
    private final int pages;

    /**
     * Creates the menu.
     *
     * @param services   the services of the plugin
     * @param viewer     who will see the menu
     * @param templateId name of the menu in the config
     * @param entries    the whole list
     * @param page       the page to show, starting at 0. Pages that do not exist are corrected.
     */
    protected PagedMenu(@NotNull PluginServices services, @NotNull Player viewer, @NotNull String templateId,
                        @NotNull List<T> entries, int page) {
        super(services, viewer, templateId, pageTags(entries.size(), page));
        this.entries = List.copyOf(entries);
        this.pages = pagesFor(entries.size());
        this.page = Math.clamp(page, 0, pages - 1);
    }

    /**
     * Draws one entry of the list.
     *
     * @param slot  where to place it
     * @param entry the entry
     */
    protected abstract void drawEntry(int slot, @NotNull T entry);

    /**
     * Creates the same menu for another page.
     *
     * @param newPage the page, starting at 0
     * @return the menu
     */
    protected abstract @NotNull Menu page(int newPage);

    /** Goes back to the menu this one was opened from. */
    protected abstract void back();

    /** Draws items of the bottom row that only this menu has, or a notice when the list is empty. */
    protected void drawExtras() {
    }

    protected final boolean hasEntries() {
        return !entries.isEmpty();
    }

    protected final int page() {
        return page;
    }

    @Override
    protected final void draw() {
        int first = page * ENTRIES_PER_PAGE;
        for (int i = 0; i < ENTRIES_PER_PAGE && first + i < entries.size(); i++) {
            drawEntry(i, entries.get(first + i));
        }
        TagResolver tags = pageTags(entries.size(), page);
        commonIcon("back", click -> back());
        commonIcon("close", click -> viewer.closeInventory());
        if (page > 0) {
            commonIcon("previous", click -> open(page(page - 1)), tags);
        }
        if (page < pages - 1) {
            commonIcon("next", click -> open(page(page + 1)), tags);
        }
        drawExtras();
    }

    private static int pagesFor(int entries) {
        return Math.max(1, (entries + ENTRIES_PER_PAGE - 1) / ENTRIES_PER_PAGE);
    }

    private static TagResolver pageTags(int entries, int page) {
        int pages = pagesFor(entries);
        return TagResolver.resolver(Tags.text("page", Math.clamp(page, 0, pages - 1) + 1), Tags.text("pages", pages));
    }
}
