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
package com.b3dgs.lionengine.showcase.hollow;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Tests of the poses of a fighter: the names of their animations (REQ-DOC-001, ADR-0183).
 */
final class PoseTest
{
    /**
     * Creates the test.
     */
    PoseTest()
    {
        super();
    }

    /**
     * A pose drawn for each side is named with its side, the fall is named once for every side.
     */
    @Test
    void testNames()
    {
        assertEquals("idle-down", Pose.IDLE.getAnimation(Facing.DOWN));
        assertEquals("walk-side", Pose.WALK.getAnimation(Facing.RIGHT));
        assertEquals("walk-left", Pose.WALK.getAnimation(Facing.LEFT));
        assertEquals("walk-down-left", Pose.WALK.getAnimation(Facing.DOWN_LEFT));
        assertEquals("attack-up-right", Pose.ATTACK.getAnimation(Facing.UP_RIGHT));
        assertEquals("attack-up", Pose.ATTACK.getAnimation(Facing.UP));
        assertEquals("hurt-down", Pose.HURT.getAnimation(Facing.DOWN));
        for (final Facing facing : Facing.values())
        {
            assertEquals("die", Pose.DIE.getAnimation(facing));
        }
    }
}
