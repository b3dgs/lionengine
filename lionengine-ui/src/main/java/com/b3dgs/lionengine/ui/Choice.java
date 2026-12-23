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

import com.b3dgs.lionengine.Checks;

/**
 * A value widget holding one of {@code n} value texts, wrapping at both ends (REQ-UI-005, ADR-0198 decisions 6 and 7,
 * ADR-0207, ADR-0467).
 *
 * <p>
 * Value: an index from {@code 0} to {@code n - 1}, {@code 0} at creation. The player goes to the next value with
 * {@code confirm} while it is focused, with {@link Direction#RIGHT} across the axis of its page, or with a press and a
 * release of the pointer over it, and to the previous one with {@link Direction#LEFT}; after the last value comes the
 * first, before the first the last. A held direction repeats. Each change tells the listener once, with its direction
 * ({@link UiListener#onStepped(Widget, int)}, which calls {@link UiListener#onChanged(Widget)} unless the game
 * overrides it); a choice of one value never changes. The game sets the index with {@link #setIndex(int)}, which tells
 * no listener.
 * </p>
 *
 * <p>
 * Values: fixed texts given at creation, or a {@link ChoiceValues} of the game, read at each update and frame, for
 * values that change at run time or that the game steps itself.
 * </p>
 *
 * <p>
 * Value text: the text of the current index, given at creation (from the strings of the game), read at each frame and
 * never copied. A text set with {@link #setValueText(CharSequence)} is replaced at the next change of the value, and at
 * the next reading for a choice over a source. The value markers of the theme are drawn around it while the choice is
 * focused.
 * </p>
 *
 * @since 11.0.0
 */
public final class Choice extends Widget
{
    /** Name of the values, for the messages. */
    private static final String NAME_VALUES = "Values";
    /** Characters reserved in the builder of a source: it grows once for a longer text. */
    private static final int TEXT_CAPACITY = 32;

    /** The value texts, by index, {@code null} for a choice over a source. */
    private final CharSequence[] texts;
    /** The source of the values, {@code null} for a choice of fixed texts. */
    private final ChoiceValues source;
    /** The builder the source writes the text of the current value into. */
    private final StringBuilder text;
    /** The index of the current value. */
    private int index;
    /** The direction of the last step: {@code 1} for the next value, {@code -1} for the previous one. */
    private int direction = 1;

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

        Checks.notNull(values, NAME_VALUES);
        if (values.length == 0)
        {
            throw new IllegalArgumentException("Choice without value: " + id);
        }
        for (int i = 0; i < values.length; i++)
        {
            Checks.notNull(values[i], "Value");
        }
        texts = Arrays.copyOf(values, values.length);
        source = null;
        text = null;
        setValueText(texts[0]);
    }

    /**
     * Creates an enabled, visible choice over the values of a source, on its first value, at {@code (0, 0)} of size
     * {@code 1} by {@code 1}.
     *
     * @param id The id, unique in the screen (never {@code null}, not empty).
     * @param label The label, read at each frame (never {@code null}, may be empty).
     * @param values The source of the values, read at each update and frame (never {@code null}).
     * @throws IllegalArgumentException If the id is {@code null} or empty, or the label or the source is {@code null}.
     */
    public Choice(String id, CharSequence label, ChoiceValues values)
    {
        super(id, label);

        Checks.notNull(values, NAME_VALUES);
        texts = null;
        source = values;
        text = new StringBuilder(TEXT_CAPACITY);
    }

    /**
     * Returns the number of values.
     *
     * @return The number of value texts, at least {@code 1}, or the number the source answers now, which may be
     *         {@code 0} or {@link ChoiceValues#UNCOUNTED}.
     */
    public int getCount()
    {
        final int count;
        if (source == null)
        {
            count = texts.length;
        }
        else
        {
            count = source.size();
        }
        return count;
    }

    /**
     * Returns the index of the current value, brought back into the source first.
     *
     * @return The index, from {@code 0} to {@link #getCount()} {@code - 1}; {@code 0} for a source without values or
     *         {@link ChoiceValues#UNCOUNTED}.
     */
    public int getIndex()
    {
        index = Math.clamp(index, 0, Math.max(0, getCount() - 1));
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
        final int count = getCount();
        if (index < 0 || index >= count)
        {
            throw new IllegalArgumentException("Index out of range: " + index + " of " + count);
        }
        this.index = index;
        if (source == null)
        {
            setValueText(texts[index]);
        }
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

    @Override
    void notifyChange(UiListener listener)
    {
        listener.onStepped(this, direction);
    }

    @Override
    void refreshValueText()
    {
        if (source != null)
        {
            text.setLength(0);
            if (source.size() != 0)
            {
                source.get(getIndex(), text);
            }
            setValueText(text);
        }
    }

    /**
     * Goes to the next or the previous value, wrapping; the value stays the one of the game for an uncounted source.
     *
     * @param delta {@code 1} for the next value, {@code -1} for the previous one.
     * @return {@code true} if the player stepped: {@code false} for a choice of one value or none.
     */
    private boolean step(int delta)
    {
        final int count = getCount();
        if (count > 1)
        {
            setIndex(Math.floorMod(getIndex() + delta, count));
        }
        direction = delta;
        return count > 1 || count == ChoiceValues.UNCOUNTED;
    }
}
