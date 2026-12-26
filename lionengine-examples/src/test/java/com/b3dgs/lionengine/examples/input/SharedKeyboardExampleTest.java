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
package com.b3dgs.lionengine.examples.input;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;

/**
 * Test {@link SharedKeyboardExample}: each player moves by its own keys of one keyboard (REQ-IN-016, ADR-0519).
 */
final class SharedKeyboardExampleTest
{
    /** Tolerance of the positions, in meters. */
    private static final double TOLERANCE = 1.0E-9;

    /**
     * Player 1 stops when it leaves the keyboard, player 2 goes on.
     */
    @Test
    void testRun()
    {
        final SharedKeyboardExample.Result result = SharedKeyboardExample.run(new Log());

        assertEquals(1, result.first().getJumps());
        assertEquals(0, result.second().getJumps());
        assertEquals(30.0 * PlayersExample.SPEED / 60.0, result.first().getX(), TOLERANCE);
        assertEquals(-45.0 * PlayersExample.SPEED / 60.0, result.second().getX(), TOLERANCE);
    }
}
