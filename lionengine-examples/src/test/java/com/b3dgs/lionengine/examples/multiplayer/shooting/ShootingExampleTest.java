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
package com.b3dgs.lionengine.examples.multiplayer.shooting;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.network.NetworkConditions;

/**
 * Test {@link ShootingExample}: every shot aimed at the target seen hits it, although the target of the server is
 * already further (REQ-MP-018, ADR-0563).
 */
final class ShootingExampleTest
{
    /**
     * Over a slow connection, every shot hits what the player saw and none hits the target of the present.
     */
    @Test
    void testSlowConnection()
    {
        final ShootingResult result = ShootingExample.run(ShootingExample.INTERNET);
        assertTrue(result.shots() > 8, result::toString);
        assertEquals(result.shots(), result.hits(), result::toString);
        assertEquals(0, result.presentHits(), result::toString);
        assertTrue(result.rewind() > 0.16 && result.rewind() < 0.4, result::toString);
    }

    /**
     * With losses and jitter, nearly every shot hits: a press that arrives late keeps its view.
     */
    @Test
    void testLosses()
    {
        final ShootingResult result = ShootingExample.run(new NetworkConditions(0.05, 0.01, 0.1, 0.0, 0.0, 3L));
        assertTrue(result.shots() > 8, result::toString);
        assertTrue(result.hits() >= result.shots() - 1, result::toString);
    }

    /**
     * The program runs to its end.
     */
    @Test
    void testMain()
    {
        assertDoesNotThrow(() -> ShootingExample.main(new String[0]));
    }
}
