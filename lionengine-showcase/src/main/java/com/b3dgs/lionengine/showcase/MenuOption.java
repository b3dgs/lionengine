/*
 * Copyright (C) 2013-2026 Byron 3D Games Studio (www.b3dgs.com) Pierre-Alexandre (contact@b3dgs.com)
 * 
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package com.b3dgs.lionengine.showcase;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.ObjIntConsumer;
import java.util.function.Predicate;

/**
 * An option of the menu of a game, a row of one of its pages: a label, and either a value with its change, an action,
 * a key to choose, or a text shown beside an action (ADR-0225).
 *
 * <p>
 * Made by the static methods, one per kind, then narrowed with {@link #offeredWhen(Predicate)},
 * {@link #appliesWhen(Predicate)} and {@link #withGap()}, each returning a new option: the pages of a menu read as the
 * list of their rows. {@link ShowcaseMenu} plays them. The label is the text of a key of the strings of the game, in
 * the language of the player (ADR-0204).
 * </p>
 *
 * @param <G> The type of the game.
 * @param label The key of the text of the label shown.
 * @param key The key slot the option binds by pressing the key, {@code null} if it binds none.
 * @param value Gives the value shown, {@code null} for none.
 * @param change Changes the value by a step of {@code -1} or {@code 1}, {@code null} for an option that has none.
 * @param action What the option does when activated, {@code null} to change its value or to bind its key instead.
 * @param offered Whether the platform offers the option: a hidden widget when it does not.
 * @param applies Whether the option applies now: a disabled widget, dimmed and skipped, when it does not.
 * @param gap Whether one empty row of spacing is left above the option.
 * @since 11.0.0
 */
public record MenuOption<G extends ShowcaseGame>(String label,
                                                 Key<G> key,
                                                 Function<G, String> value,
                                                 ObjIntConsumer<G> change,
                                                 BiConsumer<G, ShowcaseMenu<G>> action,
                                                 Predicate<G> offered,
                                                 Predicate<G> applies,
                                                 boolean gap)
    implements MenuRow<G>
{
    /**
     * Creates an option that shows a value and changes it; activating it takes the next value.
     *
     * @param <G> The type of the game.
     * @param label The key of the text of the label shown.
     * @param value Gives the value shown.
     * @param change Changes the value by a step.
     * @return The option.
     */
    public static <G extends ShowcaseGame> MenuOption<G> value(String label,
                                                               Function<G, String> value,
                                                               ObjIntConsumer<G> change)
    {
        return of(label, null, value, change, null);
    }

    /**
     * Creates an option that does something when activated.
     *
     * @param <G> The type of the game.
     * @param label The key of the text of the label shown.
     * @param action What it does.
     * @return The option.
     */
    public static <G extends ShowcaseGame> MenuOption<G> action(String label, Consumer<G> action)
    {
        return of(label, null, null, null, (game, menu) -> action.accept(game));
    }

    /**
     * Creates an option that opens another page of the menu.
     *
     * @param <G> The type of the game.
     * @param label The key of the text of the label shown.
     * @param page The rank of the page opened.
     * @return The option.
     */
    public static <G extends ShowcaseGame> MenuOption<G> page(String label, int page)
    {
        return of(label, null, null, null, (game, menu) -> menu.open(page));
    }

    /**
     * Creates the option that goes back to the previous page, one empty row under the other options.
     *
     * @param <G> The type of the game.
     * @param label The key of the text of the label shown.
     * @return The option.
     */
    public static <G extends ShowcaseGame> MenuOption<G> back(String label)
    {
        final MenuOption<G> back = of(label, null, null, null, (game, menu) -> menu.back());
        return back.withGap();
    }

    /**
     * Creates an option that chooses a key: activated, it waits for the next key pressed and binds it.
     *
     * @param <G> The type of the game.
     * @param label The key of the text of the label shown.
     * @param keys Gives the keys of the settings of the game.
     * @param slot The key slot bound.
     * @return The option.
     */
    public static <G extends ShowcaseGame> MenuOption<G> key(String label, Function<G, KeySlots> keys, int slot)
    {
        return of(label, new Key<>(keys, slot), game -> keys.apply(game).getLabel(slot), null, null);
    }

    /**
     * Creates an option that shows a text beside its label, as a key shows its name, and acts when activated: a line
     * typed, a game found (ADR-0288).
     *
     * @param <G> The type of the game.
     * @param label The key of the text of the label shown.
     * @param value Gives the text shown beside the label.
     * @param action What it does.
     * @return The option.
     */
    public static <G extends ShowcaseGame> MenuOption<G> text(String label,
                                                              Function<G, String> value,
                                                              Consumer<G> action)
    {
        return of(label, null, value, null, (game, menu) -> action.accept(game));
    }

    /**
     * Creates an option the platform always offers, which always applies, without a gap above it.
     *
     * @param <G> The type of the game.
     * @param label The key of the text of the label shown.
     * @param key The key slot bound, {@code null} for none.
     * @param value Gives the value shown, {@code null} for none.
     * @param change Changes the value by a step, {@code null} for none.
     * @param action What the option does when activated, {@code null} for nothing.
     * @return The option.
     */
    private static <G extends ShowcaseGame> MenuOption<G> of(String label,
                                                             Key<G> key,
                                                             Function<G, String> value,
                                                             ObjIntConsumer<G> change,
                                                             BiConsumer<G, ShowcaseMenu<G>> action)
    {
        return new MenuOption<>(label, key, value, change, action, game -> true, game -> true, false);
    }

    /**
     * Returns the same option, which also does something when activated: its value still changes with the left and
     * right directions, such as a CRT row that turns the CRT on and off and opens its page.
     *
     * @param page The rank of the page opened when the option is activated.
     * @return The option.
     */
    public MenuOption<G> opening(int page)
    {
        return new MenuOption<>(label, key, value, change, (game, menu) -> menu.open(page), offered, applies, gap);
    }

    /**
     * Returns the same option, offered only where a condition holds.
     *
     * @param condition The condition, read at each update: the platform offers the option.
     * @return The option.
     */
    public MenuOption<G> offeredWhen(Predicate<G> condition)
    {
        return new MenuOption<>(label, key, value, change, action, condition, applies, gap);
    }

    /**
     * Returns the same option, applying only where a condition holds.
     *
     * @param condition The condition, read at each update: the option applies, or it is dimmed and skipped.
     * @return The option.
     */
    public MenuOption<G> appliesWhen(Predicate<G> condition)
    {
        return new MenuOption<>(label, key, value, change, action, offered, condition, gap);
    }

    /**
     * Returns the same option, with one empty row of spacing above it: it starts the main choices under the gameplay
     * settings.
     *
     * @return The option.
     */
    public MenuOption<G> withGap()
    {
        return new MenuOption<>(label, key, value, change, action, offered, applies, true);
    }

    @Override
    public boolean isGapBefore()
    {
        return gap;
    }

    @Override
    public boolean hasValue()
    {
        return change != null;
    }

    /**
     * Tells whether the option is a button that shows a value: the name of the key it binds, or its text.
     *
     * @return {@code true} for a key or a text beside an action.
     */
    @Override
    public boolean isKey()
    {
        return value != null && change == null;
    }

    @Override
    public String getLabel(G game)
    {
        return game.getStrings().get(label);
    }

    /**
     * Returns the text of the value: the value of an option that has one, the name of the key of a key option.
     *
     * @return The text, empty for an option that only acts.
     */
    @Override
    public String getValue(G game)
    {
        return value == null ? "" : value.apply(game);
    }

    @Override
    public boolean isAvailable(G game)
    {
        return offered.test(game);
    }

    @Override
    public boolean isActive(G game)
    {
        return applies.test(game);
    }

    /**
     * The key an option binds.
     *
     * @param <G> The type of the game.
     * @param keys Gives the keys of the settings of the game.
     * @param slot The key slot bound.
     * @since 11.0.0
     */
    public record Key<G>(Function<G, KeySlots> keys, int slot)
    {
        // The slot and where it is kept
    }
}
