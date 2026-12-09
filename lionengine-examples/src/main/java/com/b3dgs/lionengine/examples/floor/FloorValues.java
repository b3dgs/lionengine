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
package com.b3dgs.lionengine.examples.floor;

import com.b3dgs.lionengine.input.InputState;

/**
 * The three values that tune the view of the perspective floor example, with their limits and the text that shows
 * them: the scale of the far edge, the scale of the near edge and the speed of the near edge (REQ-FLOOR-001,
 * REQ-DOC-001, ADR-0289).
 *
 * <p>
 * Scales are in frame pixels per texel; the speed of the near edge is relative to the scroll. The far scale is kept
 * from {@link #MIN_SCALE} to the near scale and the near scale from {@link #MIN_SCALE} to {@link #MAX_SCALE}: a plane
 * never leans away from the viewer, and lowering the near scale below the far one lowers the far one too. A key held
 * changes a scale by {@link #SCALE_RATE} and the speed by {@link #NEAR_RATE} per second. The text of each value, with
 * two decimals, is written when the value changes and kept until then: drawing it allocates nothing. Not thread-safe,
 * runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class FloorValues
{
    /** Smallest scale of an edge, in frame pixels per texel. */
    public static final double MIN_SCALE = 0.5;
    /** Largest scale of an edge, in frame pixels per texel. */
    public static final double MAX_SCALE = 4.0;
    /** Slowest speed of the near edge, relative to the scroll. */
    public static final double MIN_NEAR = 0.25;
    /** Fastest speed of the near edge, relative to the scroll. */
    public static final double MAX_NEAR = 4.0;
    /** Scale of the far edge at the start, in frame pixels per texel. */
    public static final double START_TOP = 0.5;
    /** Scale of the near edge at the start, in frame pixels per texel. */
    public static final double START_BOTTOM = 2.0;
    /** Speed of the near edge at the start, relative to the scroll. */
    public static final double START_NEAR = 1.0;
    /** Change of a scale while its key is held, in frame pixels per texel per second. */
    public static final double SCALE_RATE = 1.0;
    /** Change of the speed of the near edge while its key is held, per second. */
    public static final double NEAR_RATE = 1.0;
    /** Label of the far scale. */
    public static final String TOP_LABEL = "SCALE TOP ";
    /** Label of the near scale. */
    public static final String BOTTOM_LABEL = "SCALE BOTTOM ";
    /** Label of the speed of the near edge. */
    public static final String NEAR_LABEL = "NEAR FACTOR ";

    /** Number of hundredths in a unit. */
    private static final double HUNDREDTHS = 100.0;
    /** Number of hundredths in a unit, as an integer. */
    private static final long HUNDRED = 100L;
    /** Hundredths below which a leading zero is written. */
    private static final long TEN = 10L;

    /**
     * Writes a value with two decimals.
     *
     * @param text The text, rewritten.
     * @param label The label before the value.
     * @param value The value, positive.
     */
    private static void write(StringBuilder text, String label, double value)
    {
        final long hundredths = Math.round(value * HUNDREDTHS);
        final long fraction = hundredths % HUNDRED;
        text.setLength(0);
        text.append(label).append(hundredths / HUNDRED).append('.');
        if (fraction < TEN)
        {
            text.append('0');
        }
        text.append(fraction);
    }

    /** Text of the far scale. */
    private final StringBuilder topText = new StringBuilder();
    /** Text of the near scale. */
    private final StringBuilder bottomText = new StringBuilder();
    /** Text of the speed of the near edge. */
    private final StringBuilder nearText = new StringBuilder();
    /** Scale of the far edge. */
    private double top = START_TOP;
    /** Scale of the near edge. */
    private double bottom = START_BOTTOM;
    /** Speed of the near edge. */
    private double near = START_NEAR;

    /**
     * Creates the values at their start.
     */
    public FloorValues()
    {
        super();

        write(topText, TOP_LABEL, top);
        write(bottomText, BOTTOM_LABEL, bottom);
        write(nearText, NEAR_LABEL, near);
    }

    /**
     * Returns the scale of the far edge.
     *
     * @return The scale, in frame pixels per texel, from {@link #MIN_SCALE} to the near scale.
     */
    public double getTop()
    {
        return top;
    }

    /**
     * Returns the scale of the near edge.
     *
     * @return The scale, in frame pixels per texel, from {@link #MIN_SCALE} to {@link #MAX_SCALE}.
     */
    public double getBottom()
    {
        return bottom;
    }

    /**
     * Returns the speed of the near edge.
     *
     * @return The speed relative to the scroll, from {@link #MIN_NEAR} to {@link #MAX_NEAR}.
     */
    public double getNear()
    {
        return near;
    }

    /**
     * Returns the text of the far scale, as it is drawn.
     *
     * @return The text, rewritten when the value changes: read, not kept.
     */
    public CharSequence getTopText()
    {
        return topText;
    }

    /**
     * Returns the text of the near scale, as it is drawn.
     *
     * @return The text, rewritten when the value changes: read, not kept.
     */
    public CharSequence getBottomText()
    {
        return bottomText;
    }

    /**
     * Returns the text of the speed of the near edge, as it is drawn.
     *
     * @return The text, rewritten when the value changes: read, not kept.
     */
    public CharSequence getNearText()
    {
        return nearText;
    }

    /**
     * Changes the values with the keys held for one step.
     *
     * @param input The input state, advanced by the caller for this step (never {@code null}).
     * @param stepSeconds The step, in seconds (positive).
     * @return {@code true} if a value changed, {@code false} while no key is held or a limit is reached.
     */
    public boolean update(InputState input, double stepSeconds)
    {
        final double oldTop = top;
        final double oldBottom = bottom;
        final double oldNear = near;
        bottom = Math.clamp(bottom + FloorKeys.axis(input, FloorKeys.BOTTOM_LESS, FloorKeys.BOTTOM_MORE)
                                     * SCALE_RATE * stepSeconds,
                            MIN_SCALE,
                            MAX_SCALE);
        top = Math.clamp(top + FloorKeys.axis(input, FloorKeys.TOP_LESS, FloorKeys.TOP_MORE) * SCALE_RATE
                               * stepSeconds,
                         MIN_SCALE,
                         bottom);
        near = Math.clamp(near + FloorKeys.axis(input, FloorKeys.NEAR_LESS, FloorKeys.NEAR_MORE) * NEAR_RATE
                                 * stepSeconds,
                          MIN_NEAR,
                          MAX_NEAR);
        final boolean topChanged = Double.compare(oldTop, top) != 0;
        final boolean bottomChanged = Double.compare(oldBottom, bottom) != 0;
        final boolean nearChanged = Double.compare(oldNear, near) != 0;
        if (topChanged)
        {
            write(topText, TOP_LABEL, top);
        }
        if (bottomChanged)
        {
            write(bottomText, BOTTOM_LABEL, bottom);
        }
        if (nearChanged)
        {
            write(nearText, NEAR_LABEL, near);
        }
        return topChanged || bottomChanged || nearChanged;
    }
}
