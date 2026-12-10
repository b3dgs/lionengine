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
package com.b3dgs.lionengine.showcase.meadow;

import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.ObjIntConsumer;
import java.util.function.Predicate;

import com.b3dgs.lionengine.showcase.MenuRow;

/**
 * An option of the menu: a value changed by the left and right keys (and the next one when activated), an action, or
 * a key bound by pressing it.
 *
 * @param label The key of the text of the label shown, in the language of the player (ADR-0204).
 * @param slot The key slot of a key option, negative otherwise.
 * @param value The value shown, {@code null} for an action or a key.
 * @param change The change of the value by a step, {@code null} for an action or a key.
 * @param action The action, {@code null} for a value or a key.
 * @param offered Whether the platform offers the option: a hidden widget when it does not.
 * @param applies Whether the option applies now: a disabled widget when it does not.
 * @param gap Whether one empty row of spacing is left above the option.
 */
record Option(String label,
              int slot,
              Function<Game, String> value,
              ObjIntConsumer<Game> change,
              Consumer<MenuScene> action,
              Predicate<Game> offered,
              Predicate<Game> applies,
              boolean gap)
    implements MenuRow<Game>
{
    /** No key slot. */
    private static final int NO_SLOT = -1;

    /**
     * Creates a value option.
     *
     * @param label The key of the text of the label shown (ADR-0204).
     * @param value The value shown.
     * @param change The change of the value by a step, {@code 1} or {@code -1}.
     * @return The option.
     */
    static Option value(String label, Function<Game, String> value, ObjIntConsumer<Game> change)
    {
        return new Option(label, NO_SLOT, value, change, null, game -> true, game -> true, false);
    }

    /**
     * Creates an action option.
     *
     * @param label The key of the text of the label shown (ADR-0204).
     * @param action The action.
     * @return The option.
     */
    static Option action(String label, Consumer<MenuScene> action)
    {
        return new Option(label, NO_SLOT, null, null, action, game -> true, game -> true, false);
    }

    /**
     * Creates a key option.
     *
     * @param label The key of the text of the label shown (ADR-0204).
     * @param slot The key slot.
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
     * Tells whether the option is a key.
     *
     * @return {@code true} for a key.
     */
    @Override
    public boolean isKey()
    {
        return slot != NO_SLOT;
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

    @Override
    public String getLabel(Game game)
    {
        return game.getStrings().get(label);
    }

    @Override
    public String getValue(Game game)
    {
        return isKey() ? game.getSettings().getKeys().getLabel(slot) : value.apply(game);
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
