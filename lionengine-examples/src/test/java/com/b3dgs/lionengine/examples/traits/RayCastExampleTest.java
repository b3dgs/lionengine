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
package com.b3dgs.lionengine.examples.traits;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionSystem;

/**
 * Tests of {@link RayCastExample}.
 */
final class RayCastExampleTest
{
    /**
     * The touching balls are no pair; the look passes the glass and meets the target, the shot meets the glass; a ball
     * jumping into the line of sight is met from the next step, at the expected fraction, point and normal.
     */
    @Test
    void testLookAndShot()
    {
        final RayCastExample pit = new RayCastExample();

        assertEquals(CollisionSystem.NO_OBJECT, pit.look(RayCastExample.LOOK_MASK));

        pit.step();

        assertEquals(0, pit.getPairCount());
        assertEquals(pit.getTarget(), pit.look(RayCastExample.LOOK_MASK));
        assertEquals(11.5 / 12.0, pit.getHit().getFraction(), 1.0E-15);
        assertEquals(-1.0, pit.getHit().getNormalX());
        assertEquals(pit.getGlass(), pit.look(Collidable.ALL_LAYERS));
        assertEquals(8.95 / 12.0, pit.getHit().getFraction(), 1.0E-15);
        assertEquals(CollisionSystem.NO_OBJECT, pit.look(RayCastExample.GLASS_LAYER << 1));

        pit.jump(3, 6.0, RayCastExample.EYE_Y);

        assertEquals(pit.getTarget(), pit.look(RayCastExample.LOOK_MASK));

        pit.step();

        assertEquals(pit.getBall(3), pit.look(RayCastExample.LOOK_MASK));
        assertEquals(5.5 / 12.0, pit.getHit().getFraction(), 1.0E-15);
        assertEquals(5.5, pit.getHit().getX(), 1.0E-12);
        assertEquals(RayCastExample.EYE_Y, pit.getHit().getY());
    }

    /**
     * The run logs the casts and ends with the jumping ball met.
     */
    @Test
    void testRun()
    {
        final RayCastExample pit = RayCastExample.run(new Log());

        assertEquals(pit.getBall(RayCastExample.BALLS / 2), pit.look(RayCastExample.LOOK_MASK));
        assertEquals(5.5 / 12.0, pit.getHit().getFraction(), 1.0E-15);
    }
}
