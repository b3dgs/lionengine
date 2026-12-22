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
package com.b3dgs.lionengine.showcase.nebula;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Tests of the places the rules tell in a step.
 */
final class MarksTest
{
    /**
     * Creates the test.
     */
    MarksTest()
    {
        super();
    }

    /**
     * The places are kept in order until the list is full, then ignored; once cleared, the list fills again.
     */
    @Test
    void testCapacity()
    {
        final Marks marks = new Marks();
        for (int i = 0; i <= Marks.CAPACITY; i++)
        {
            marks.add(i, -i, i * 2.0);
        }
        final int last = Marks.CAPACITY - 1;
        assertEquals(Marks.CAPACITY, marks.getCount());
        assertEquals(last, marks.getX(last));
        assertEquals(-last, marks.getY(last));
        assertEquals(last * 2.0, marks.getSize(last));

        marks.clear();
        assertEquals(0, marks.getCount());
        marks.add(1.0, 2.0, 3.0);
        assertEquals(1, marks.getCount());
        assertEquals(1.0, marks.getX(0));
    }
}
