package dev.tieredsmp.gui.menu;

import dev.tieredsmp.PluginServices;
import dev.tieredsmp.bonus.RankBonus;
import dev.tieredsmp.bonus.RankCurve;
import dev.tieredsmp.config.settings.BonusSettings;
import dev.tieredsmp.effect.SoundCue;
import dev.tieredsmp.gui.Menu;
import dev.tieredsmp.message.Tags;
import dev.tieredsmp.rank.RankFormatter;
import dev.tieredsmp.util.Numbers;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.jetbrains.annotations.NotNull;

/** Changes the bonuses of one rank. Every click is written to {@code config.yml} and is active at once. */
public final class BonusEditMenu extends Menu {

    /**
     * One editable value.
     *
     * @param icon   name of the menu item
     * @param path   section of the config with the values per rank
     * @param curve  finds the values in the settings
     * @param value  reads the current value of a rank
     * @param text   writes the value for the menu
     * @param min    smallest allowed value
     * @param max    largest allowed value
     * @param small  step of a normal click
     * @param large  step of a click with shift
     */
    private record Field(String icon, String path, Function<BonusSettings, RankCurve> curve,
                         Function<RankBonus, Double> value, Function<RankBonus, String> text, double min, double max,
                         double small, double large) {
    }

    private static final List<Field> FIELDS = List.of(
            new Field("hearts", "bonuses.hearts.values", bonuses -> bonuses.hearts().values(), RankBonus::hearts,
                    bonus -> Numbers.trim(bonus.hearts()), RankBonus.VANILLA_HEARTS, 512.0, 0.25, 1.0),
            new Field("potion", "bonuses.potion-duration.values", bonuses -> bonuses.potionDuration().values(),
                    RankBonus::potionPercent, RankFormatter::potion, 100.0, 10_000.0, 5.0, 25.0),
            new Field("experience", "bonuses.experience.values", bonuses -> bonuses.experience().values(),
                    RankBonus::experiencePercent, RankFormatter::experience, 0.0, 10_000.0, 5.0, 25.0),
            new Field("slots", "bonuses.extra-inventory.values", bonuses -> bonuses.extraInventory().values(),
                    bonus -> (double) bonus.inventorySlots(), bonus -> Integer.toString(bonus.inventorySlots()), 0.0,
                    RankBonus.MAX_INVENTORY_SLOTS, 1.0, 9.0));

    private final int rank;
    private final int returnPage;

    /**
     * Creates the menu.
     *
     * @param services   the services of the plugin
     * @param viewer     who will see the menu
     * @param rank       the rank to edit
     * @param returnPage page of the bonus table to go back to
     */
    public BonusEditMenu(@NotNull PluginServices services, @NotNull Player viewer, int rank, int returnPage) {
        super(services, viewer, "config-rank", Tags.text("number", "#" + rank));
        this.rank = rank;
        this.returnPage = returnPage;
    }

    @Override
    protected void draw() {
        drawFrame();
        RankBonus bonus = services.settings().bonusTable().of(rank);
        for (Field field : FIELDS) {
            RankCurve curve = field.curve().apply(services.settings().bonuses());
            String source = curve.isListed(rank) ? "source-fixed"
                    : curve.valueAt(rank).isPresent() ? "source-curve" : "source-none";
            TagResolver tags = TagResolver.resolver(Tags.text("value", field.text().apply(bonus)),
                    Tags.text("small", Numbers.trim(field.small())), Tags.text("large", Numbers.trim(field.large())),
                    Tags.raw("source", template().icon(source).name()));
            place(template().icon(field.icon()).slot(),
                    services.items().create(template().icon(field.icon()).withLore(loreOf(field)), tags),
                    click -> edit(field, click));
        }
        icon("back", click -> open(BonusTableMenu.create(services, viewer, returnPage)));
    }

    /** The help lines are the same for all four values, so they are written only once in the config. */
    private List<String> loreOf(Field field) {
        List<String> lore = new ArrayList<>();
        for (String line : template().icon(field.icon()).lore()) {
            if (line.trim().equals("<change-help>")) {
                lore.addAll(template().icon("change-help").lore());
            } else {
                lore.add(line);
            }
        }
        return lore;
    }

    private void edit(Field field, ClickType click) {
        RankCurve curve = field.curve().apply(services.settings().bonuses());
        if (click == ClickType.DROP || click == ClickType.CONTROL_DROP) {
            // An empty list would bring back the default values, so the last entry has to stay.
            if (curve.isListed(rank) && curve.points().size() > 1) {
                services.effects().play(viewer, SoundCue.MENU_TOGGLE);
                services.configAdmin().remove(viewer, field.path() + '.' + rank);
            } else {
                denied();
            }
            return;
        }
        double step = click.isShiftClick() ? field.large() : field.small();
        // The value comes from the curve and not from the bonus table, which shows nothing while a bonus is off.
        double current = curve.valueAt(rank).orElse(field.min());
        double wanted = Math.clamp(current + (click.isRightClick() ? -step : step), field.min(), field.max());
        if (Math.abs(wanted - current) < 1.0e-9) {
            denied();
            return;
        }
        services.effects().play(viewer, SoundCue.MENU_TOGGLE);
        services.configAdmin().set(viewer, field.path() + '.' + rank, new BigDecimal(Numbers.trim(wanted)));
    }
}
