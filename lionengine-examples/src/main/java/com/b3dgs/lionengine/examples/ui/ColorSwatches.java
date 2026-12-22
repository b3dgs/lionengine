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
package com.b3dgs.lionengine.examples.ui;

import com.b3dgs.lionengine.graphics.TextAlign;
import com.b3dgs.lionengine.ui.CustomWidget;
import com.b3dgs.lionengine.ui.Direction;
import com.b3dgs.lionengine.ui.UiTheme;
import com.b3dgs.lionengine.ui.WidgetCanvas;
import com.b3dgs.lionengine.ui.WidgetState;

/**
 * A widget made by a game: a label and a row of color squares, one of them chosen, as the engine has none (REQ-UI-005,
 * ADR-0467).
 *
 * <p>
 * It extends {@link CustomWidget} and overrides three methods: a direction across the axis of its page chooses the
 * previous or the next color and stops at the ends; the pointer chooses the color it presses, then the one it slides
 * over; the squares are drawn from the middle of the widget, as high as it, those not chosen {@value #INSET} pixels
 * smaller on each side. The focus, the tooltip and the listener are those of every widget, and an activation is told as
 * for a button, which it is by default.
 * </p>
 */
final class ColorSwatches extends CustomWidget
{
    /** Space kept around a square not chosen, in pixels. */
    static final int INSET = 3;

    /** The colors, packed {@code 0xAARRGGBB}. */
    private int[] colors = new int[0];
    /** The index of the color chosen. */
    private int chosen;

    /**
     * Creates the widget, without color.
     *
     * @param id The id, unique in the screen.
     * @param label The label.
     */
    ColorSwatches(String id, CharSequence label)
    {
        super(id, label);
    }

    /**
     * Sets the colors, the first one chosen.
     *
     * @param values The colors, packed {@code 0xAARRGGBB}, kept and not copied.
     */
    void setColors(int[] values)
    {
        colors = values;
        chosen = 0;
    }

    /**
     * Returns the index of the color chosen.
     *
     * @return The index.
     */
    int getChosen()
    {
        return chosen;
    }

    /**
     * Returns the left edge of the squares.
     *
     * @return The middle of the widget, in pixels of the frame.
     */
    private int getSquaresX()
    {
        return getX() + getWidth() / 2;
    }

    /**
     * Chooses a color.
     *
     * @param index The index, any other than one of the colors changing nothing.
     * @return {@code true} if the color chosen changed.
     */
    private boolean choose(int index)
    {
        final boolean changed = index >= 0 && index < colors.length && index != chosen;
        if (changed)
        {
            chosen = index;
        }
        return changed;
    }

    @Override
    protected boolean onShift(Direction direction, boolean pressed)
    {
        int next = chosen;
        if (direction == Direction.RIGHT)
        {
            next++;
        }
        else if (direction == Direction.LEFT)
        {
            next--;
        }
        return choose(next);
    }

    @Override
    protected boolean onDrag(double px, double py, boolean pressed)
    {
        return choose((int) Math.floor((px - getSquaresX()) / getHeight()));
    }

    @Override
    protected void draw(WidgetCanvas canvas, WidgetState state)
    {
        final UiTheme theme = canvas.getTheme();
        final int top = canvas.getTextTop(getY(), getHeight());
        canvas.drawText(getLabel(), getX() + theme.getPadding(), top, TextAlign.LEFT, theme.getTextColor(state));
        final int size = getHeight();
        for (int i = 0; i < colors.length; i++)
        {
            final int inset = i == chosen ? 0 : INSET;
            final int side = size - 2 * inset;
            canvas.fill(getSquaresX() + i * size + inset, getY() + inset, side, side, colors[i]);
        }
    }
}
