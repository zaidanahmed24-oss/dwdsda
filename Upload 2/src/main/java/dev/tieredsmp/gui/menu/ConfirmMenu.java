package dev.tieredsmp.gui.menu;

import dev.tieredsmp.PluginServices;
import dev.tieredsmp.gui.Menu;
import dev.tieredsmp.message.Tags;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** Asks "are you sure?" before something that cannot be undone. */
public final class ConfirmMenu extends Menu {

    private final String question;
    private final Runnable onYes;
    private final Runnable onNo;

    /**
     * Creates the menu.
     *
     * @param services the services of the plugin
     * @param viewer   who will see the menu
     * @param question name of the menu item whose name is the question
     * @param onYes    runs after a click on yes
     * @param onNo     runs after a click on no
     */
    public ConfirmMenu(@NotNull PluginServices services, @NotNull Player viewer, @NotNull String question,
                       @NotNull Runnable onYes, @NotNull Runnable onNo) {
        super(services, viewer, "confirm");
        this.question = question;
        this.onYes = onYes;
        this.onNo = onNo;
    }

    @Override
    protected void draw() {
        drawFrame();
        icon("yes", click -> onYes.run(), Tags.raw("question", template().icon(question).name()));
        icon("no", click -> onNo.run());
    }
}
