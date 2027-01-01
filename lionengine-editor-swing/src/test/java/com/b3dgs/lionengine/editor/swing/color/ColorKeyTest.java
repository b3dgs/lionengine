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
package com.b3dgs.lionengine.editor.swing.color;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Test the colors of a gradient and the digits of a color.
 */
final class ColorKeyTest
{
    /** A red. */
    private static final int RED = 0xCC0000;
    /** A blue. */
    private static final int BLUE = 0x0000CC;

    /**
     * Test that an even change of a color drawn line by line is read as its two ends.
     */
    @Test
    void testFit()
    {
        final List<ColorKey> ends = List.of(new ColorKey(0, RED), new ColorKey(100, BLUE));
        final List<ColorKey> steps = new ArrayList<>();
        for (int line = 0; line <= 100; line++)
        {
            steps.add(new ColorKey(line, ColorKey.colorAt(ends, line)));
        }

        assertEquals(ends, ColorKey.fit(steps, 4));
    }

    /**
     * Test the color of a line: before, between and after the keys.
     */
    @Test
    void testColorAt()
    {
        final List<ColorKey> keys = List.of(new ColorKey(10, 0), new ColorKey(20, 0x646464), new ColorKey(40, RED));

        assertEquals(0, ColorKey.colorAt(keys, 0));
        assertEquals(0x323232, ColorKey.colorAt(keys, 15));
        assertEquals(0x646464, ColorKey.colorAt(keys, 20));
        assertEquals(RED, ColorKey.colorAt(keys, 90));
        assertEquals(0xCC, ColorKey.distance(RED, BLUE));
    }

    /**
     * Test the digits of a color: three when they tell it all, six otherwise, read back the same.
     */
    @Test
    void testDigits()
    {
        assertEquals("c00", ColorDigits.format(RED));
        assertEquals("123456", ColorDigits.format(0x123456));
        assertEquals(RED, ColorDigits.parse("c00"));
        assertEquals(0x123456, ColorDigits.parse("123456"));
    }
}
