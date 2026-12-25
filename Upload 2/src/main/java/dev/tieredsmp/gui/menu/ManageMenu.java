package dev.tieredsmp.gui.menu;

import dev.tieredsmp.PluginServices;
import dev.tieredsmp.gui.Menu;
import dev.tieredsmp.gui.PlayerFace;
import dev.tieredsmp.gui.ProfileTags;
import dev.tieredsmp.message.Message;
import dev.tieredsmp.message.Tags;
import dev.tieredsmp.player.PlayerProfile;
import dev.tieredsmp.util.Numbers;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** Shows everything about one player and lets admins change the rank. Works for offline players too. */
public final class ManageMenu extends Menu {

    private static final int ONE_STEP = 1;
    private static final int BIG_STEP = 5;
    private static final double HEALTH_PER_HEART = 2.0;

    private final UUID target;
    private final Runnable onBack;

    /**
     * Creates the menu.
     *
     * @param services the services of the plugin
     * @param viewer   who will see the menu
     * @param target   the player to manage
     * @param onBack   opens the menu this one was opened from
     */
    public ManageMenu(@NotNull PluginServices services, @NotNull Player viewer, @NotNull UUID target,
                      @NotNull Runnable onBack) {
        super(services, viewer, "manage", Tags.text("player", nameOf(services, target)));
        this.target = target;
        this.onBack = onBack;
    }

    private static String nameOf(PluginServices services, UUID target) {
        return services.profiles().cached(target).map(PlayerProfile::name).orElse("?");
    }

    /** Health, XP and playtime change while the menu is open. */
    @Override
    protected boolean isLive() {
        return true;
    }

    @Override
    protected void draw() {
        drawFrame();
        commonIcon("back", click -> onBack.run());
        commonIcon("close", click -> viewer.closeInventory());
        Optional<PlayerProfile> loaded = services.profiles().cached(target);
        if (loaded.isEmpty()) {
            return;
        }
        PlayerProfile profile = loaded.get();
        Player online = Bukkit.getPlayer(target);
        TagResolver tags = TagResolver.resolver(ProfileTags.of(services, profile), liveTags(online));

        head("head", null, PlayerFace.of(profile), tags);
        for (String id : new String[] {"rank", "playtime", "health", "experience", "extra-inventory", "bonuses",
            "statistics"}) {
            icon(id, null, tags);
        }
        icon("promote", click -> withProfile(player -> services.rankAdmin().promote(viewer, player,
                click.isShiftClick() ? BIG_STEP : ONE_STEP)));
        icon("demote", click -> withProfile(player -> services.rankAdmin().demote(viewer, player,
                click.isShiftClick() ? BIG_STEP : ONE_STEP)));
        icon("random-rank", click -> withProfile(player -> {
            if (click.isShiftClick() && target.equals(viewer.getUniqueId())) {
                // The admin's own slot machine needs the screen.
                viewer.closeInventory();
            }
            services.rankAdmin().randomize(viewer, player, click.isShiftClick());
        }));
        icon("remove-rank", click -> open(new ConfirmMenu(services, viewer, "question-remove", () -> {
            withProfile(player -> services.rankAdmin().remove(viewer, player));
            reopen();
        }, this::reopen)));
        icon("teleport", click -> withOnline(player -> {
            Player traveller = click.isShiftClick() ? player : viewer;
            Player destination = click.isShiftClick() ? viewer : player;
            viewer.closeInventory();
            traveller.teleportAsync(destination.getLocation());
        }));
        icon("open-inventory", click -> withOnline(player ->
                viewer.openInventory(click.isShiftClick() ? player.getEnderChest() : player.getInventory())));
        icon("open-extra-inventory", click -> withProfile(player -> services.inventories().openFor(viewer, player)));
    }

    private TagResolver liveTags(Player online) {
        if (online == null) {
            Component offline = services.messages().get(Message.LABEL_OFFLINE);
            return TagResolver.resolver(Tags.component("health", offline), Tags.component("level", offline));
        }
        AttributeInstance maximum = online.getAttribute(Attribute.MAX_HEALTH);
        double maxHealth = maximum == null ? online.getHealth() : maximum.getValue();
        return TagResolver.resolver(
                Tags.text("health", Numbers.trim(online.getHealth() / HEALTH_PER_HEART) + " / "
                        + Numbers.trim(maxHealth / HEALTH_PER_HEART)),
                Tags.text("level", online.getLevel() + " (" + Math.round(online.getExp() * 100) + "%)"));
    }

    private void reopen() {
        open(new ManageMenu(services, viewer, target, onBack));
    }

    private void withProfile(Consumer<PlayerProfile> action) {
        services.profiles().cached(target).ifPresentOrElse(profile -> {
            action.accept(profile);
            services.gui().redrawIfOpen(this);
        }, this::denied);
    }

    private void withOnline(Consumer<Player> action) {
        Player online = Bukkit.getPlayer(target);
        if (online == null) {
            denied();
            services.messages().send(viewer, Message.PLAYER_NOT_ONLINE, Tags.text("player", nameOf(services, target)));
        } else {
            action.accept(online);
        }
    }
}
