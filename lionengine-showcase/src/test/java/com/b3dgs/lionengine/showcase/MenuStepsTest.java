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

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ui.Choice;

/**
 * Test the options the game steps through itself (ADR-0225).
 */
final class MenuStepsTest
{
    /**
     * Creates the test.
     */
    MenuStepsTest()
    {
        super();
    }

    /**
     * The choice has three copies of the text, on the middle one, whatever the text becomes.
     */
    @Test
    void testCreate()
    {
        final StringBuilder value = new StringBuilder("A");
        final Choice choice = MenuSteps.create("id", "Label", value);

        assertEquals(3, choice.getCount());
        assertEquals(1, choice.getIndex());
        assertEquals("Label", choice.getLabel());
        assertEquals("A", choice.getValueText().toString());
        value.setLength(0);
        value.append("B");
        assertEquals("B", choice.getValueText().toString());
    }

    /**
     * The side the index moved to tells the step, and the choice goes back to its middle.
     */
    @Test
    void testTake()
    {
        final Choice choice = MenuSteps.create("id", "Label", "Value");

        choice.setIndex(2);
        assertEquals(1, MenuSteps.take(choice));
        assertEquals(1, choice.getIndex());

        choice.setIndex(0);
        assertEquals(-1, MenuSteps.take(choice));
        assertEquals(1, choice.getIndex());
    }
}
