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
package com.b3dgs.lionengine.showcase.rally.app;

import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.showcase.rally.Tuning;

/**
 * The trail behind the moving ball: the positions of the ball at its last update steps, drawn as fading copies of its
 * glow (ADR-0316).
 *
 * <p>
 * The positions are kept in a ring of {@value #CAPACITY} entries, so nothing is allocated while the match runs. The
 * number of copies drawn grows with the speed of the ball, from none for a ball at rest to {@value #CAPACITY} at
 * {@link Tuning#MAX_SPEED}; the older a copy, the fainter. The trail is recorded by the update steps, so a pause
 * freezes it. Runtime thread only.
 * </p>
 */
final class Trail
{
    /** Positions kept, and copies drawn at most. */
    static final int CAPACITY = 10;
    /** Opacity of the newest copy. */
    static final double OPACITY = 0.3;

    /** Positions along the court, the newest at {@link #head}. */
    private final double[] xs = new double[CAPACITY];
    /** Positions across the court, the newest at {@link #head}. */
    private final double[] ys = new double[CAPACITY];
    /** Index of the newest position. */
    private int head;
    /** Positions recorded, up to {@value #CAPACITY}. */
    private int count;

    /**
     * Creates an empty trail.
     */
    Trail()
    {
        super();
    }

    /**
     * Forgets every position, as when the ball waits for a serve.
     */
    void clear()
    {
        count = 0;
        head = 0;
    }

    /**
     * Records the position of the ball at the end of an update step; the oldest position is dropped once the ring is
     * full.
     *
     * @param x The position along the court.
     * @param y The position across the court.
     */
    void add(double x, double y)
    {
        head = (head + 1) % CAPACITY;
        xs[head] = x;
        ys[head] = y;
        count = Math.min(CAPACITY, count + 1);
    }

    /**
     * Returns the number of copies to draw for a speed: none at rest, then growing with the speed, at most the
     * positions recorded before the newest one.
     *
     * @param speed The speed of the ball, in court units per second.
     * @return The number of copies, from {@code 0} to {@value #CAPACITY} minus one.
     */
    int getLength(double speed)
    {
        if (count < 2)
        {
            return 0;
        }
        final double ratio = Math.clamp(speed / Tuning.MAX_SPEED, 0.0, 1.0);
        return Math.clamp((long) Math.ceil(ratio * CAPACITY), 0, count - 1);
    }

    /**
     * Returns the position along the court of a copy.
     *
     * @param age The age of the position in steps, {@code 0} for the last step.
     * @return The position.
     * @throws IllegalArgumentException If the age is not a recorded position.
     */
    double getX(int age)
    {
        return xs[index(age)];
    }

    /**
     * Returns the position across the court of a copy.
     *
     * @param age The age of the position in steps, {@code 0} for the last step.
     * @return The position.
     * @throws IllegalArgumentException If the age is not a recorded position.
     */
    double getY(int age)
    {
        return ys[index(age)];
    }

    /**
     * Returns the opacity of a copy.
     *
     * @param age The age of the copy in steps, from {@code 1}.
     * @param length The number of copies drawn.
     * @return The opacity, fainter for an older copy.
     */
    static double getOpacity(int age, int length)
    {
        return OPACITY * (length + 1 - age) / (length + 1);
    }

    /**
     * Draws the copies of the ball, the oldest first so that the newest lies over it.
     *
     * @param court The arena.
     * @param sheet The frames of the ball.
     * @param speed The speed of the ball, in court units per second.
     * @param layer The layer.
     */
    void render(Court court, SpriteSheet sheet, double speed, int layer)
    {
        final int length = getLength(speed);
        for (int age = length; age >= 1; age--)
        {
            court.drawGhost(sheet, getX(age), getY(age), getOpacity(age, length), layer);
        }
    }

    /**
     * Returns the index of a position in the ring.
     *
     * @param age The age of the position in steps.
     * @return The index.
     * @throws IllegalArgumentException If the age is not a recorded position.
     */
    private int index(int age)
    {
        if (age < 0 || age >= count)
        {
            throw new IllegalArgumentException("Position not recorded: " + age);
        }
        return (head - age + CAPACITY) % CAPACITY;
    }
}
