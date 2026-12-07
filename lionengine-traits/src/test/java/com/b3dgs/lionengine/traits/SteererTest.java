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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Test {@link Steerer}: the reset state, the setters and their refusals (REQ-STD-019, ADR-0255).
 */
final class SteererTest
{
    /**
     * A new steerer has no acceleration limit, a wander angle and a path index of {@code 0}; the type resets an
     * instance to that state.
     */
    @Test
    void testResetState()
    {
        final Steerer steerer = Steerer.TYPE.create();
        assertTrue(Double.isInfinite(steerer.getMaxAcceleration()));
        assertEquals(0.0, steerer.getWanderAngle());
        assertEquals(0, steerer.getPathIndex());

        steerer.setMaxAcceleration(3.0);
        steerer.setWanderAngle(359.5);
        steerer.setPathIndex(7);
        assertEquals(3.0, steerer.getMaxAcceleration());
        assertEquals(359.5, steerer.getWanderAngle());
        assertEquals(7, steerer.getPathIndex());

        Steerer.TYPE.reset(steerer);
        assertTrue(Double.isInfinite(steerer.getMaxAcceleration()));
        assertEquals(0.0, steerer.getWanderAngle());
        assertEquals(0, steerer.getPathIndex());
    }

    /**
     * The setters refuse an acceleration that is not positive, an angle outside {@code [0, 360)} and a negative index,
     * and change nothing then.
     */
    @Test
    void testRefusals()
    {
        final Steerer steerer = new Steerer();

        assertThrows(IllegalArgumentException.class, () -> steerer.setMaxAcceleration(0.0));
        assertThrows(IllegalArgumentException.class, () -> steerer.setMaxAcceleration(-1.0));
        assertThrows(IllegalArgumentException.class, () -> steerer.setMaxAcceleration(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> steerer.setWanderAngle(-0.5));
        assertThrows(IllegalArgumentException.class, () -> steerer.setWanderAngle(360.0));
        assertThrows(IllegalArgumentException.class, () -> steerer.setWanderAngle(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> steerer.setPathIndex(-1));

        assertTrue(Double.isInfinite(steerer.getMaxAcceleration()));
        assertEquals(0.0, steerer.getWanderAngle());
        assertEquals(0, steerer.getPathIndex());
    }
}
