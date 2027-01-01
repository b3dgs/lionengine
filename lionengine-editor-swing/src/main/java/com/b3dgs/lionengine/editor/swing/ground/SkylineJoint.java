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
package com.b3dgs.lionengine.editor.swing.ground;

/**
 * A column of a skyline that may be before another one.
 * 
 * @param left The index of the column at the left.
 * @param rise The rows it is higher than the one at the right, both moved.
 * @param limit The most rows up the one at the right may be moved, or the one at the left before an empty one: higher,
 *            the bottom of the map would show a part that does not join.
 * @param cost What the join costs.
 */
record SkylineJoint(int left, int rise, int limit, float cost)
{
    /** The limit of two columns that join over their whole height. */
    static final int FREE = Integer.MAX_VALUE;

    /**
     * Find how high two columns may be for what shows of them to join.
     * 
     * @param pairs The pairs seen.
     * @param left The column at the left.
     * @param right The one at the right.
     * @param rise The rows the left one is higher.
     * @return The most rows up of the right one.
     */
    static int getLimit(GroundPairs pairs, SkylineColumn left, SkylineColumn right, int rise)
    {
        final int high = right.values().length;
        for (int y = high - 1 + Math.max(0, rise); y >= Math.min(0, rise); y--)
        {
            final boolean shown = (y >= rise || left.bottom() > 0) && (y >= 0 || right.bottom() > 0);
            if (shown && pairs.getBeside(left.getValue(y, rise), right.getValue(y, 0)) > 0.0)
            {
                return -y - 1;
            }
        }
        return FREE;
    }
}
