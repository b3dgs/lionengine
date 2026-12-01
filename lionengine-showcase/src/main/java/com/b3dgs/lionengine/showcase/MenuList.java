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

import com.b3dgs.lionengine.input.Action;

/**
 * The list of options of a game menu: which one is chosen, its choice with the keys or the mouse, and its drawing, the
 * label on the left, the value on the right, between markers when chosen (ADR-0104, ADR-0112).
 *
 * <p>
 * The options are read through {@link Entries}; an option that is not active is dimmed and skipped. The text is drawn
 * at scale {@code 2}, one row per option. Shared by the games of the showcase; runtime thread only, allocates nothing
 * per frame.
 * </p>
 *
 * @since 11.0.0
 */
public final class MenuList
{

    /** Color of the chosen option. */
    private static final int WHITE = 0xFFFFFFFF;
    /** Marker before the value of the chosen option. */
    private static final String BEFORE = "<";
    /** Marker after the value of the chosen option. */
    private static final String AFTER = ">";
    /** Distance from a value to its markers, per unit of text scale. */
    private static final int MARKER_GAP = 5;
    /** Scale of the text of a list that does not say otherwise. */
    private static final int DEFAULT_SCALE = 2;

    /** Text drawer. */
    private final GameText text;
    /** Top of the first row. */
    private final int top;
    /** Height of a row. */
    private final int row;
    /** Left edge of the labels. */
    private final int left;
    /** Right edge of the values. */
    private final int right;
    /** Scale of the text. */
    private final int scale;
    /** Color of the options not chosen. */
    private int normal = WHITE;
    /** Color of the options not active. */
    private int dim = WHITE;
    /** Color of the markers. */
    private int marker = WHITE;
    /** Index of the chosen option. */
    private int selected;

    /**
     * Creates the list.
     *
     * @param text The text drawer.
     * @param top The top of the first row, in logical-frame pixels.
     * @param row The height of a row.
     * @param left The left edge of the labels.
     * @param right The right edge of the values.
     */
    public MenuList(GameText text, int top, int row, int left, int right)
    {
        this(text, top, row, left, right, DEFAULT_SCALE);
    }

    /**
     * Creates the list with a text scale, for a menu with more rows than the room holds at the usual scale.
     *
     * @param text The text drawer.
     * @param top The top of the first row, in logical-frame pixels.
     * @param row The height of a row.
     * @param left The left edge of the labels.
     * @param right The right edge of the values.
     * @param scale The scale of the text, a whole factor.
     */
    public MenuList(GameText text, int top, int row, int left, int right, int scale)
    {
        this.text = text;
        this.top = top;
        this.row = row;
        this.left = left;
        this.right = right;
        this.scale = scale;
    }

    /**
     * Sets the colors; the chosen option is white.
     *
     * @param normal The color of the options not chosen.
     * @param dim The color of the options not active.
     * @param marker The color of the markers.
     */
    public void setColors(int normal, int dim, int marker)
    {
        this.normal = normal;
        this.dim = dim;
        this.marker = marker;
    }

    /**
     * Returns the chosen option.
     *
     * @return The index.
     */
    public int getSelected()
    {
        return selected;
    }

    /**
     * Chooses an option.
     *
     * @param index The index.
     */
    public void setSelected(int index)
    {
        selected = index;
    }

    /**
     * Chooses the option under the mouse pointer when the pointer moves.
     *
     * @param input The input.
     * @param entries The options.
     * @return {@code true} if the choice changed.
     */
    public boolean hover(MenuInput input, Entries entries)
    {
        final int index = getRow(input, entries);
        final boolean changed = input.hasPointerMoved() && index != selected && index >= 0 && entries.isActive(index);
        if (changed)
        {
            selected = index;
        }
        return changed;
    }

    /**
     * Tells whether the chosen option was clicked.
     *
     * @param input The input.
     * @param entries The options.
     * @param click The action of the click.
     * @return {@code true} on a click on the chosen option.
     */
    public boolean isClicked(MenuInput input, Entries entries, Action click)
    {
        return input.wasPressed(click) && getRow(input, entries) == selected;
    }

    /**
     * Returns the option row under the mouse pointer.
     *
     * @param input The input.
     * @param entries The options.
     * @return The row, {@code -1} if none.
     */
    private int getRow(MenuInput input, Entries entries)
    {
        final int index = (int) Math.floor((input.getPointerY() - top) / row);
        final boolean inside = input.getPointerX() >= left && input.getPointerX() <= right;
        return inside && index >= 0 && index < entries.size() ? index : -1;
    }

    /**
     * Chooses the next active option in a direction, wrapping around.
     *
     * @param entries The options.
     * @param step {@code 1} for the next option, {@code -1} for the previous one.
     */
    public void move(Entries entries, int step)
    {
        do
        {
            selected = Math.floorMod(selected + step, entries.size());
        }
        while (!entries.isActive(selected));
    }

    /**
     * Draws the options.
     *
     * @param entries The options.
     */
    public void render(Entries entries)
    {
        final int gap = MARKER_GAP * scale;
        for (int index = 0; index < entries.size(); index++)
        {
            final boolean chosen = index == selected;
            final int color = getColor(entries.isActive(index), chosen);
            final int y = top + index * row;
            final String value = entries.getValue(index);
            text.draw(entries.getLabel(index), left, y, scale, color);
            text.drawRight(value, right, y, scale, color);
            if (chosen)
            {
                final int before = right - text.width(value, scale) - gap - text.width(BEFORE, scale);
                text.draw(BEFORE, before, y, scale, marker);
                text.draw(AFTER, (double) right + gap, y, scale, marker);
            }
        }
    }

    /**
     * Returns the color of an option.
     *
     * @param active {@code true} if it can be chosen.
     * @param chosen {@code true} if it is the chosen one.
     * @return The color.
     */
    private int getColor(boolean active, boolean chosen)
    {
        final int color;
        if (!active)
        {
            color = dim;
        }
        else if (chosen)
        {
            color = WHITE;
        }
        else
        {
            color = normal;
        }
        return color;
    }

    /**
     * The options of a menu page.
     *
     * @since 11.0.0
     */
    public interface Entries
    {
        /**
         * Returns the number of options.
         *
         * @return The number.
         */
        int size();

        /**
         * Returns the label of an option.
         *
         * @param index The option.
         * @return The label, shown on the left.
         */
        String getLabel(int index);

        /**
         * Returns the value of an option.
         *
         * @param index The option.
         * @return The value, shown on the right, empty for an option that only acts.
         */
        String getValue(int index);

        /**
         * Tells whether an option can be chosen.
         *
         * @param index The option.
         * @return {@code true} if active.
         */
        boolean isActive(int index);
    }
}
