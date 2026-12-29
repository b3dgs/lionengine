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
package com.b3dgs.lionengine.showcase.ridge.app.stage;

import com.b3dgs.lionengine.Easing;
import com.b3dgs.lionengine.Tween;
import com.b3dgs.lionengine.showcase.GameText;

/**
 * The numbers that rise from a cart and fade: the damage in the color of its crew, a repair in green.
 */
final class Numbers
{
    /** Numbers at once. */
    static final int COUNT = 12;
    /** Time a number is shown, in seconds. */
    static final double TIME = 1.1;
    /** Style of a repair; the ones before it are those of the crews. */
    static final int REPAIR = 2;

    /** Height a number starts at over the ground of its cart, in meters. */
    private static final double START = 1.3;
    /** Way a number rises, in pixels. */
    private static final double RISE = 26.0;
    /** Pixels between two numbers of a cart shown together. */
    private static final int GAP = 16;
    /** Damage from which a number is drawn twice as large. */
    private static final int LARGE = 30;
    /** Part of the time after which a number starts to fade. */
    private static final double FADE = 0.65;
    /** Colors, by style. */
    private static final int[] COLORS =
    {
        0xFFB878, 0xC0C8FF, 0xA8F078
    };
    /** Color of the shadow. */
    private static final int SHADOW = 0x2E1A28;
    /** Largest opacity. */
    private static final double OPAQUE = 255.0;
    /** Shift of the opacity in a color. */
    private static final int ALPHA = 24;

    /** The way of each number, from {@code 0} to {@code 1}. */
    private final Tween[] ways = new Tween[COUNT];
    /** Horizontal place of each number, in meters. */
    private final double[] xs = new double[COUNT];
    /** Vertical place of each number, in meters. */
    private final double[] ys = new double[COUNT];
    /** Value of each number. */
    private final int[] values = new int[COUNT];
    /** Style of each number. */
    private final int[] styles = new int[COUNT];
    /** Row of each number over its cart. */
    private final int[] rows = new int[COUNT];
    /** Time each number has been shown for, in seconds. */
    private final double[] ages = new double[COUNT];
    /** The next number. */
    private int next;

    /**
     * Creates the numbers, none shown.
     */
    Numbers()
    {
        super();

        for (int i = 0; i < COUNT; i++)
        {
            ways[i] = new Tween(0.0, 1.0, TIME, Easing.QUAD_OUT);
        }
        start();
    }

    /**
     * Shows no number.
     */
    void start()
    {
        for (int i = 0; i < COUNT; i++)
        {
            ages[i] = TIME;
        }
    }

    /**
     * Shows a number over a cart, above the ones it still has.
     *
     * @param value The number, none for {@code 0}.
     * @param style The crew, or {@link #REPAIR}.
     * @param x The horizontal place of the cart, in meters.
     * @param y The vertical place of the cart, in meters.
     */
    void show(int value, int style, double x, double y)
    {
        if (value > 0)
        {
            int row = 0;
            for (int i = 0; i < COUNT; i++)
            {
                if (ages[i] < TIME && Math.abs(xs[i] - x) < 1.0)
                {
                    row++;
                }
            }
            ways[next].restart(0.0, 1.0, TIME, Easing.QUAD_OUT);
            values[next] = value;
            styles[next] = style;
            xs[next] = x;
            ys[next] = y;
            rows[next] = row;
            ages[next] = 0.0;
            next = (next + 1) % COUNT;
        }
    }

    /**
     * Lets the numbers rise.
     *
     * @param stepSeconds The step, in seconds.
     */
    void update(double stepSeconds)
    {
        for (int i = 0; i < COUNT; i++)
        {
            ages[i] = Math.min(TIME, ages[i] + stepSeconds);
            ways[i].update(stepSeconds);
        }
    }

    /**
     * Draws the numbers, at the size of the frame.
     *
     * @param text The text drawer.
     * @param lens Where the world is seen.
     */
    void render(GameText text, Lens lens)
    {
        for (int i = 0; i < COUNT; i++)
        {
            final double part = ages[i] / TIME;
            if (part < 1.0)
            {
                final int scale = values[i] >= LARGE ? 2 : 1;
                final double x = Math.floor(lens.toFrameX(xs[i]));
                final double rise = ways[i].getValue() * RISE + (double) rows[i] * GAP;
                final double y = Math.floor(lens.toFrameY(ys[i] + START) - rise);
                final double light = part < FADE ? 1.0 : (1.0 - part) / (1.0 - FADE);
                final int alpha = (int) Math.round(OPAQUE * light) << ALPHA;
                text.drawNumber(values[i], x + scale, y + scale, scale, SHADOW | alpha);
                text.drawNumber(values[i], x, y, scale, COLORS[styles[i]] | alpha);
            }
        }
    }

    /**
     * Returns the count of the numbers shown, for the tests.
     *
     * @return The count.
     */
    int getShown()
    {
        int shown = 0;
        for (final double age : ages)
        {
            shown += age < TIME ? 1 : 0;
        }
        return shown;
    }
}
