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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Integration tests of the slot of {@link HangSystem}: before the collision by default, or after it at a slot of the
 * game, where a line is caught only where the push-out left the hands (REQ-STD-024, ADR-0517).
 */
final class HangSlotTest
{
    /** The tolerance on a position, in meters. */
    private static final double EPSILON = 1.0E-9;
    /** A slot after the collision. */
    private static final int AFTER = CollisionSystem.SLOT + 1;

    /**
     * Hands stopped over a line by a floor under the feet catch it before the collision, and not after it.
     */
    @Test
    void testFloor()
    {
        assertTrue(isCaughtOverFloor(HangSystem.SLOT));
        assertFalse(isCaughtOverFloor(AFTER));
    }

    /**
     * Lets a box fall on a floor at 1 m, a line 1 cm under its hands once it stands.
     *
     * @param slot The slot of the system.
     * @return {@code true} if the line was caught.
     */
    private static boolean isCaughtOverFloor(int slot)
    {
        final HangScene scene = new HangScene(10, 10, slot, new HangKind(1, true, false, 0.99));
        scene.tiles.fill(0, 0, 10, 1);
        scene.marks.set(4, 1, 1, 1);
        scene.add(4.5, 4.5);

        scene.step(120);

        return !scene.events.isEmpty();
    }

    /**
     * After the collision as before it, a box catches a sloping rope, follows it, is stopped by a wall, climbs onto it
     * and stands.
     *
     * @param slot The slot of the system.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        HangSystem.SLOT, AFTER
    })
    void testRope(int slot)
    {
        final HangScene scene = new HangScene(20, 14, slot, HangKind.surface(1, true, true));
        scene.marks.set(5, 8, 1, 1);
        scene.slopes.set(5, 8, 1.0, 0.0);
        scene.marks.set(6, 7, 1, 1);
        scene.slopes.set(6, 7, 1.0, 0.0);
        scene.tiles.set(7, 6, true);
        final long id = scene.add(5.25, 8.76);
        assertTrue(scene.stepUntilHanging(id, 10) < 10);
        assertEquals(8.75, scene.getTop(id), EPSILON);
        scene.setVelocity(id, 1.0, 0.0);

        scene.step(30);

        assertEquals(5.75, scene.getX(id), EPSILON);
        assertEquals(8.25, scene.getTop(id), EPSILON);

        scene.step(120);

        assertTrue(scene.hanger(id).isHanging());
        assertEquals(6.75, scene.getX(id), EPSILON);
        assertEquals(7.25, scene.getTop(id), 0.02);

        assertTrue(scene.system.climb(id));
        scene.step(3);

        assertEquals(HangState.FREE, scene.hanger(id).getState());
        assertEquals(6.75, scene.getX(id), EPSILON);
        assertEquals(7.25, scene.getBottom(id), 0.02);
        assertTrue(scene.jumpables.get(id).isGrounded());
    }
}
