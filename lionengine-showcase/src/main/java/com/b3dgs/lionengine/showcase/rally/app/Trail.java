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

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Mesh;
import com.b3dgs.lionengine.render.WrapMode;
import com.b3dgs.lionengine.showcase.rally.Tuning;

/**
 * The trail behind the moving ball: a ribbon of light through the positions of the ball at its last update steps, as
 * wide as the ball at its head, narrow and transparent at its end (ADR-0316, ADR-0599). It is one {@link Mesh}, a pair
 * of vertices on each side of a position.
 *
 * <p>
 * The positions are kept in a ring of {@value #CAPACITY} entries, so nothing is allocated while the match runs. The
 * number of positions drawn grows with the speed of the ball, from none for a ball at rest to {@value #CAPACITY} at
 * {@link Tuning#MAX_SPEED}; the older a position, the fainter. The trail is recorded by the update steps, so a pause
 * freezes it. Runtime thread only.
 * </p>
 */
final class Trail
{
    /** Positions kept, and drawn at most. */
    static final int CAPACITY = 24;
    /** Opacity of the ribbon at the ball. */
    static final double OPACITY = 0.9;
    /** Half the width of the ribbon at the ball, in pixels. */
    private static final double HALF_WIDTH = 6.0;
    /** Place of the opacity in a color. */
    private static final int ALPHA_SHIFT = 24;
    /** Most of the opacity of a color. */
    private static final double CHANNEL = 255.0;
    /** Red, green and blue of a color. */
    private static final int RGB = 0xFFFFFF;

    /** Positions along the court, the newest at {@link #head}. */
    private final double[] xs = new double[CAPACITY];
    /** Positions across the court, the newest at {@link #head}. */
    private final double[] ys = new double[CAPACITY];
    /** Index of the newest position. */
    private int head;
    /** Positions recorded, up to {@value #CAPACITY}. */
    private int count;
    /** The ribbon of the frame drawn. */
    private final Mesh ribbon = new Mesh(2 * CAPACITY, 2 * CAPACITY);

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
     * Returns the opacity of the ribbon at a position.
     *
     * @param age The age of the position in steps, {@code 0} for the ball itself.
     * @param length The number of positions drawn behind the ball.
     * @return The opacity, fainter for an older position, none at the last one.
     */
    static double getOpacity(int age, int length)
    {
        return OPACITY * (length - age) / length;
    }

    /**
     * Draws the ribbon.
     *
     * @param commands The render commands of the frame.
     * @param court The arena, which places it.
     * @param white The white image it is filled with.
     * @param x The position of the ball drawn along the court.
     * @param y The position of the ball drawn across the court.
     * @param speed The speed of the ball, in court units per second.
     * @param layer The layer.
     */
    void render(CommandBuffer commands, Court court, Image white, double x, double y, double speed, int layer)
    {
        final int length = getLength(speed);
        if (length > 0)
        {
            ribbon.clear();
            double nextX = court.toFrameX(x, y);
            double nextY = court.toFrameY(x, y);
            double aheadX = nextX;
            double aheadY = nextY;
            for (int age = 0; age <= length; age++)
            {
                final double hereX = nextX;
                final double hereY = nextY;
                if (age < length)
                {
                    nextX = court.toFrameX(getX(age + 1), getY(age + 1));
                    nextY = court.toFrameY(getX(age + 1), getY(age + 1));
                }
                cut(white, hereX, hereY, aheadX - nextX, aheadY - nextY, age, length);
                aheadX = hereX;
                aheadY = hereY;
            }
            white.draw(commands).mesh(ribbon, WrapMode.CLAMP).blend(BlendMode.ADDITIVE).layer(layer);
        }
    }

    /**
     * Adds the two vertices of a position, on each side of the way of the ball, and joins them to the previous ones.
     *
     * @param white The white image the ribbon is filled with.
     * @param x The position in the frame, in pixels from the left.
     * @param y The position in the frame, in pixels from the top.
     * @param wayX The way of the ball there, to the right.
     * @param wayY The way of the ball there, down.
     * @param age The age of the position in steps.
     * @param length The number of positions drawn behind the ball.
     */
    private void cut(Image white, double x, double y, double wayX, double wayY, int age, int length)
    {
        final double way = Math.hypot(wayX, wayY);
        final double half = way > 0.0 ? HALF_WIDTH * (length - age) / length / way : 0.0;
        final double middleX = white.getWidth() / 2.0;
        final double middleY = white.getHeight() / 2.0;
        final int color = (int) Math.rint(getOpacity(age, length) * CHANNEL) << ALPHA_SHIFT | Palette.LAVENDER & RGB;
        final int left = ribbon.addVertex(x - wayY * half, y + wayX * half, middleX, middleY);
        final int right = ribbon.addVertex(x + wayY * half, y - wayX * half, middleX, middleY);
        ribbon.setColor(left, color);
        ribbon.setColor(right, color);
        if (age > 0)
        {
            ribbon.addTriangle(left - 2, right - 2, right);
            ribbon.addTriangle(left - 2, right, left);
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
