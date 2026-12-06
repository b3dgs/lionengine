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
package com.b3dgs.lionengine.ui;

import java.util.Arrays;

/**
 * A value widget holding one of {@code n} value texts, wrapping at both ends (REQ-UI-005, ADR-0198 decisions 6 and 7,
 * ADR-0207).
 *
 * <p>
 * Value: an index from {@code 0} to {@code n - 1}, {@code 0} at creation. The player goes to the next value with
 * {@code confirm} while it is focused, with {@link Direction#RIGHT} across the axis of its page, or with a press and a
 * release of the pointer over it, and to the previous one with {@link Direction#LEFT}; after the last value comes the
 * first, before the first the last. A held direction repeats. Each change tells the listener once
 * ({@link UiListener#onChanged(Widget)}); a choice of one value never changes. The game sets the index with
 * {@link #setIndex(int)}, which tells no listener.
 * </p>
 *
 * <p>
 * Value text: the text of the current index, given at creation (from the strings of the game), read at each frame and
 * never copied. A text set with {@link #setValueText(CharSequence)} is replaced at the next change of the value. The
 * value markers of the theme are drawn around it while the choice is focused.
 * </p>
 *
 * @since 11.0.0
 */
public final class Choice extends Widget
{
    /** The value texts, by index. */
    private final CharSequence[] values;
    /** The index of the current value. */
    private int index;

    /**
     * Creates an enabled, visible choice on its first value, at {@code (0, 0)} of size {@code 1} by {@code 1}.
     *
     * @param id The id, unique in the screen (never {@code null}, not empty).
     * @param label The label, read at each frame (never {@code null}, may be empty).
     * @param values The value texts, at least one, each read at each frame (never {@code null}, may be empty); the
     *            array is copied, not its texts.
     * @throws IllegalArgumentException If the id is {@code null} or empty, the label, the array or a text is
     *             {@code null}, or there is no value.
     */
    public Choice(String id, CharSequence label, CharSequence... values)
    {
        super(id, label);

        checkNotNull(values, "Values");
        if (values.length == 0)
        {
            throw new IllegalArgumentException("Choice without value: " + id);
        }
        for (int i = 0; i < values.length; i++)
        {
            checkNotNull(values[i], "Value");
        }
        this.values = Arrays.copyOf(values, values.length);
        setValueText(this.values[0]);
    }

    /**
     * Returns the number of values.
     *
     * @return The number of value texts, at least {@code 1}.
     */
    public int getCount()
    {
        return values.length;
    }

    /**
     * Returns the index of the current value.
     *
     * @return The index, from {@code 0} to {@link #getCount()} {@code - 1}.
     */
    public int getIndex()
    {
        return index;
    }

    /**
     * Sets the current value and its value text; the listener is not told.
     *
     * @param index The index, from {@code 0} to {@link #getCount()} {@code - 1}.
     * @throws IllegalArgumentException If the index is out of range; nothing changes then.
     */
    public void setIndex(int index)
    {
        if (index < 0 || index >= values.length)
        {
            throw new IllegalArgumentException("Index out of range: " + index + " of " + values.length);
        }
        this.index = index;
        setValueText(values[index]);
    }

    @Override
    boolean canFocus()
    {
        return true;
    }

    @Override
    void activate(UiScreen screen)
    {
        if (step(1))
        {
            screen.changed(this);
        }
    }

    @Override
    boolean shift(Direction direction, boolean pressed)
    {
        boolean changed = false;
        if (direction == Direction.RIGHT)
        {
            changed = step(1);
        }
        else if (direction == Direction.LEFT)
        {
            changed = step(-1);
        }
        return changed;
    }

    @Override
    boolean hasValueMarkers()
    {
        return true;
    }

    /**
     * Goes to the next or the previous value, wrapping.
     *
     * @param delta {@code 1} for the next value, {@code -1} for the previous one.
     * @return {@code true} if the value changed: {@code false} for a choice of one value.
     */
    private boolean step(int delta)
    {
        final int count = values.length;
        final boolean changed = count > 1;
        if (changed)
        {
            setIndex(Math.floorMod(index + delta, count));
        }
        return changed;
    }
}
