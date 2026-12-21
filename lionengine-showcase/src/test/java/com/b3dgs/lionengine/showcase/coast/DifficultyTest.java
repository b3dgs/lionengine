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
package com.b3dgs.lionengine.showcase.coast;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Test {@link Difficulty}: each level is harder than the previous one and rewards more.
 */
final class DifficultyTest
{
    /**
     * Test that a harder level has less time, denser traffic and more points at the goal.
     *
     * @param easier The easier level.
     * @param harder The harder level.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "EASY, NORMAL", "NORMAL, HARD"
    })
    void testOrder(Difficulty easier, Difficulty harder)
    {
        assertTrue(harder.getStartSeconds() < easier.getStartSeconds());
        assertTrue(harder.getBonusSeconds() < easier.getBonusSeconds());
        assertTrue(harder.getTrafficGap() < easier.getTrafficGap());
        assertTrue(harder.getSecondPoints() > easier.getSecondPoints());
        assertTrue(harder.getBonusSeconds() > 0.0);
        assertTrue(easier.getSecondPoints() > 0);
    }
}
