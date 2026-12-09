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
package com.b3dgs.lionengine.showcase.bog;

import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.ObjIntConsumer;
import java.util.function.Predicate;

import com.b3dgs.lionengine.showcase.MenuRow;

/**
 * An option of the menu: a label, and either a value with its change, an action, a key to choose, or a text shown
 * beside an action (ADR-0288).
 *
 * @param label The key of the text of the label shown.
 * @param slot The key slot of the settings the option binds, negative if it binds none.
 * @param value Gives the value shown, {@code null} for none.
 * @param change Changes the value by a step of {@code -1} or {@code 1}, {@code null} for an option that has none.
 * @param action What the option does when activated, {@code null} to change its value instead.
 * @param offered Whether the platform offers the option: a hidden widget when it does not.
 * @param applies Whether the option applies now: a disabled widget when it does not.
 * @param gap Whether one empty row of spacing is left above the option.
 */
record Option(String label,
              int slot,
              Function<Game, String> value,
              ObjIntConsumer<Game> change,
              Consumer<Game> action,
              Predicate<Game> offered,
              Predicate<Game> applies,
              boolean gap)
    implements MenuRow<Game>
{
    /** No key slot. */
    private static final int NO_SLOT = -1;
    /** The slot of an option that shows a text beside its label, as a key shows its name. */
    private static final int TEXT_SLOT = -2;

    /**
     * Creates an option that shows a value and changes it.
     *
     * @param label The key of the text of the label shown.
     * @param value Gives the value shown.
     * @param change Changes the value by a step.
     * @return The option.
     */
    static Option value(String label, Function<Game, String> value, ObjIntConsumer<Game> change)
    {
        return new Option(label, NO_SLOT, value, change, null, game -> true, game -> true, false);
    }

    /**
     * Creates an option that does something when activated.
     *
     * @param label The key of the text of the label shown.
     * @param action What it does.
     * @return The option.
     */
    static Option action(String label, Consumer<Game> action)
    {
        return new Option(label, NO_SLOT, null, null, action, game -> true, game -> true, false);
    }

    /**
     * Creates an option that shows a text beside its label and acts when activated: a line typed, a game found
     * (ADR-0288).
     *
     * @param label The key of the text of the label shown.
     * @param value The text shown beside the label.
     * @param action The action.
     * @return The option.
     */
    static Option text(String label, Function<Game, String> value, Consumer<Game> action)
    {
        return new Option(label, TEXT_SLOT, value, null, action, game -> true, game -> true, false);
    }

    /**
     * Creates an option that chooses a key.
     *
     * @param label The key of the text of the label shown.
     * @param slot The key slot of the settings.
     * @return The option.
     */
    static Option key(String label, int slot)
    {
        return new Option(label, slot, null, null, null, game -> true, game -> true, false);
    }

    /**
     * Returns the same option, offered only where a condition holds.
     *
     * @param condition The condition, read at each update: the platform offers the option.
     * @return The option.
     */
    Option offeredWhen(Predicate<Game> condition)
    {
        return new Option(label, slot, value, change, action, condition, applies, gap);
    }

    /**
     * Returns the same option, applying only where a condition holds.
     *
     * @param condition The condition, read at each update: the option applies, or it is dimmed and skipped.
     * @return The option.
     */
    Option appliesWhen(Predicate<Game> condition)
    {
        return new Option(label, slot, value, change, action, offered, condition, gap);
    }

    /**
     * Returns the same option, with one empty row of spacing above it: it starts the main choices under the gameplay
     * settings.
     *
     * @return The option.
     */
    Option withGap()
    {
        return new Option(label, slot, value, change, action, offered, applies, true);
    }

    @Override
    public boolean isGapBefore()
    {
        return gap;
    }

    /**
     * Tells whether the option has a value that changes with the left and right keys.
     *
     * @return {@code true} for a value, {@code false} for an action or a key.
     */
    @Override
    public boolean hasValue()
    {
        return change != null;
    }

    /**
     * Tells whether the option chooses a key.
     *
     * @return {@code true} if it binds a key slot.
     */
    @Override
    public boolean isKey()
    {
        return slot != NO_SLOT;
    }

    @Override
    public String getLabel(Game game)
    {
        return game.getStrings().get(label);
    }

    @Override
    public String getValue(Game game)
    {
        return value == null ? game.getSettings().getKeys().getLabel(slot) : value.apply(game);
    }

    @Override
    public boolean isAvailable(Game game)
    {
        return offered.test(game);
    }

    @Override
    public boolean isActive(Game game)
    {
        return applies.test(game);
    }
}
