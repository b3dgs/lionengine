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
package com.b3dgs.lionengine.dynamics;

/**
 * The contacts of the previous step, asked by key in ascending order while the contacts of the step are found
 * (REQ-DYN-003, ADR-0227, ADR-0590).
 *
 * <p>
 * When a contact existed, {@code B} is tested moved toward {@code A} by a margin along its normal, so that the contact
 * keeps its points while a gap under the margin opens (speculative contact).
 * </p>
 */
final class PreviousContacts
{
    /** The contacts of the previous step. */
    private ContactSet previous;
    /** The first contact not yet passed by the keys of the step. */
    private int cursor;
    /** The displacement for the contact found last, horizontal component. */
    private double shiftX;
    /** The displacement for the contact found last, vertical component. */
    private double shiftY;

    /**
     * Creates the reader.
     */
    PreviousContacts()
    {
        super();
    }

    /**
     * Starts a step.
     *
     * @param contacts The contacts of the previous step, in ascending key.
     */
    void begin(ContactSet contacts)
    {
        previous = contacts;
        cursor = 0;
    }

    /**
     * Finds the contact of a key, not before the key asked last.
     *
     * @param keyA The ID of {@code A}.
     * @param keyB The ID of {@code B}, {@code 0} for a tile.
     * @param centerX The tile center horizontal coordinate, {@code 0} for a body.
     * @param centerY The tile center vertical coordinate, {@code 0} for a body.
     * @param partA The part of {@code A}.
     * @param partB The part of {@code B}, the kind of a tile.
     * @param margin The margin, in meters.
     * @return The margin if the contact existed, {@code 0} otherwise.
     */
    double find(long keyA, long keyB, double centerX, double centerY, int partA, int partB, double margin)
    {
        int comparison = compare(keyA, keyB, centerX, centerY, partA, partB);
        while (comparison < 0)
        {
            cursor++;
            comparison = compare(keyA, keyB, centerX, centerY, partA, partB);
        }
        final boolean found = comparison == 0;
        final double shift = found ? margin : 0.0;
        shiftX = found ? previous.normalX[cursor] * shift : 0.0;
        shiftY = found ? previous.normalY[cursor] * shift : 0.0;
        return shift;
    }

    /**
     * Returns the displacement of {@code B} for the contact found last.
     *
     * @return How far {@code B} is moved to the left, in meters.
     */
    double getShiftX()
    {
        return shiftX;
    }

    /**
     * Returns the displacement of {@code B} for the contact found last.
     *
     * @return How far {@code B} is moved down, in meters.
     */
    double getShiftY()
    {
        return shiftY;
    }

    /**
     * Compares the contact under the cursor with a key.
     *
     * @param keyA The ID of {@code A}.
     * @param keyB The ID of {@code B}.
     * @param centerX The tile center horizontal coordinate.
     * @param centerY The tile center vertical coordinate.
     * @param partA The part of {@code A}.
     * @param partB The part of {@code B}.
     * @return A negative number, zero or a positive number as the contact comes before, with or after the key, positive
     *         past the last one.
     */
    private int compare(long keyA, long keyB, double centerX, double centerY, int partA, int partB)
    {
        int result = 1;
        if (cursor < previous.count)
        {
            result = previous.comparePair(cursor, keyA, keyB, centerX, centerY);
            if (result == 0)
            {
                result = previous.compareParts(cursor, partA, partB);
            }
        }
        return result;
    }
}
