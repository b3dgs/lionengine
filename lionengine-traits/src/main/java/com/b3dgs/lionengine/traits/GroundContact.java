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
package com.b3dgs.lionengine.traits;

/**
 * The ground under the two feet of a character, written by a {@link GroundProbe}: for each foot, whether a floor was
 * found, its height, its kind and the marks of its cell, and the feet that have ground (REQ-STD-023, ADR-0423).
 *
 * <p>
 * A foot is {@link #LEFT} or {@link #RIGHT}; {@link #getFeet()} is a mask of the feet that have ground, {@link #NONE},
 * {@link #LEFT}, {@link #RIGHT} or {@link #BOTH}. A new contact has no ground. Owned by the caller, reused from one
 * probe to the next: each probe writes it whole. Allocates nothing. Runtime thread, as the probe.
 * </p>
 *
 * @since 11.0.0
 */
public final class GroundContact
{
    /** The separator of the values of the text. */
    private static final String SEPARATOR = " ";
    /** No foot has ground. */
    public static final int NONE = 0;
    /** The left foot, at {@code x - width / 2}. */
    public static final int LEFT = 1;
    /** The right foot, at {@code x + width / 2}. */
    public static final int RIGHT = 2;
    /** Both feet have ground. */
    public static final int BOTH = LEFT | RIGHT;

    /** The height of the floor of each foot, in meters, {@link Double#NEGATIVE_INFINITY} without floor. */
    private final double[] heights =
    {
        Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY
    };
    /** The kind of the floor of each foot. */
    private final GroundKind[] kinds =
    {
        GroundKind.NONE, GroundKind.NONE
    };
    /** The marks of the cell of the floor of each foot. */
    private final int[] marks = new int[2];
    /** The feet that have ground. */
    private int feet = NONE;

    /**
     * Creates a contact without ground.
     */
    public GroundContact()
    {
        super();
    }

    /**
     * Returns the feet that have ground.
     *
     * @return {@link #NONE}, {@link #LEFT}, {@link #RIGHT} or {@link #BOTH}.
     */
    public int getFeet()
    {
        return feet;
    }

    /**
     * Tells whether a floor was found under a foot.
     *
     * @param foot {@link #LEFT} or {@link #RIGHT}.
     * @return {@code true} if the foot has ground.
     * @throws IllegalArgumentException If the foot is neither {@link #LEFT} nor {@link #RIGHT}.
     */
    public boolean isFound(int foot)
    {
        return kinds[index(foot)] != GroundKind.NONE;
    }

    /**
     * Returns the height of the floor under a foot.
     *
     * @param foot {@link #LEFT} or {@link #RIGHT}.
     * @return The height of the top of the floor, in meters, {@link Double#NEGATIVE_INFINITY} without floor.
     * @throws IllegalArgumentException If the foot is neither {@link #LEFT} nor {@link #RIGHT}.
     */
    public double getHeight(int foot)
    {
        return heights[index(foot)];
    }

    /**
     * Returns the kind of the floor under a foot.
     *
     * @param foot {@link #LEFT} or {@link #RIGHT}.
     * @return The kind, {@link GroundKind#NONE} without floor.
     * @throws IllegalArgumentException If the foot is neither {@link #LEFT} nor {@link #RIGHT}.
     */
    public GroundKind getKind(int foot)
    {
        return kinds[index(foot)];
    }

    /**
     * Returns the marks of the cell of the floor under a foot.
     *
     * @param foot {@link #LEFT} or {@link #RIGHT}.
     * @return The mask of 32 marks, the mark {@code n} the bit {@code 1 << n}; {@code 0} without floor or without mark
     *         query.
     * @throws IllegalArgumentException If the foot is neither {@link #LEFT} nor {@link #RIGHT}.
     */
    public int getMarks(int foot)
    {
        return marks[index(foot)];
    }

    /**
     * Removes the ground of both feet.
     */
    void clear()
    {
        for (int i = 0; i < kinds.length; i++)
        {
            heights[i] = Double.NEGATIVE_INFINITY;
            kinds[i] = GroundKind.NONE;
            marks[i] = 0;
        }
        feet = NONE;
    }

    /**
     * Gives a foot ground.
     *
     * @param foot {@link #LEFT} or {@link #RIGHT}.
     * @param kind The kind of the floor, not {@link GroundKind#NONE}.
     * @param height The height of the top of the floor, in meters.
     * @param cellMarks The marks of the cell of the floor.
     */
    void set(int foot, GroundKind kind, double height, int cellMarks)
    {
        final int index = index(foot);
        heights[index] = height;
        kinds[index] = kind;
        marks[index] = cellMarks;
        feet |= foot;
    }

    /**
     * Returns the index of a foot.
     *
     * @param foot {@link #LEFT} or {@link #RIGHT}.
     * @return {@code 0} for the left foot, {@code 1} for the right one.
     * @throws IllegalArgumentException If the foot is neither {@link #LEFT} nor {@link #RIGHT}.
     */
    private static int index(int foot)
    {
        if (foot != LEFT && foot != RIGHT)
        {
            throw new IllegalArgumentException("Foot is neither LEFT nor RIGHT: " + foot);
        }
        return foot - LEFT;
    }

    @Override
    public String toString()
    {
        return "GroundContact[feet="
               + feet
               + ", left="
               + kinds[0]
               + SEPARATOR
               + heights[0]
               + SEPARATOR
               + marks[0]
               + ", right="
               + kinds[1]
               + SEPARATOR
               + heights[1]
               + SEPARATOR
               + marks[1]
               + "]";
    }
}
