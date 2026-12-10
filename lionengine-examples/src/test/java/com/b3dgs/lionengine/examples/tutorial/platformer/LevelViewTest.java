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
package com.b3dgs.lionengine.examples.tutorial.platformer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Test {@link LevelView#getFoxFrame(boolean, double, double, double, double)}: the cell of the fox for its state.
 */
final class LevelViewTest
{
    /**
     * Creates the test.
     */
    LevelViewTest()
    {
        super();
    }

    /**
     * Rising and falling in the air, running cells by the distance, still cells by the time.
     *
     * @param grounded {@code true} if the fox stands on a floor.
     * @param velocityX The horizontal velocity.
     * @param velocityY The vertical velocity.
     * @param x The horizontal position.
     * @param time The time since the start.
     * @param expected The expected cell.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "false, 7.0, 5.0, 3.0, 0.0, 8", "false, 0.0, -5.0, 3.0, 0.0, 9", "true, 7.0, 0.0, 3.0, 0.0, 6",
        "true, 7.0, 0.0, 3.6, 0.0, 7", "true, -7.0, 0.0, 4.1, 0.0, 4", "true, 7.0, 0.0, -0.2, 0.0, 7",
        "true, 0.0, 0.0, 3.0, 0.0, 0", "true, 0.2, 0.0, 3.0, 1.6, 3", "true, 0.0, 0.0, 3.0, 2.1, 0"
    })
    void testFoxFrame(boolean grounded, double velocityX, double velocityY, double x, double time, int expected)
    {
        assertEquals(expected, LevelView.getFoxFrame(grounded, velocityX, velocityY, x, time));
    }
}
