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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.traits.ProjectileEnd;
import com.b3dgs.lionengine.traits.ProjectileSystem;

/**
 * Tests of {@link ProjectileExample}.
 */
final class ProjectileExampleTest
{
    /**
     * Finds the end of a shot.
     *
     * @param ends The ends.
     * @param id The shot.
     * @return Its end.
     */
    private static ProjectileExample.End endOf(List<ProjectileExample.End> ends, long id)
    {
        ProjectileExample.End found = null;
        for (final ProjectileExample.End end : ends)
        {
            if (end.id() == id)
            {
                found = end;
            }
        }
        return found;
    }

    /**
     * The aimed shot ends on the target, the straight shot on the wall, the short shot in the air, each once with its
     * effect, which the game creates; the shots are removed, the target kept.
     */
    @Test
    void testRun()
    {
        final ProjectileExample example = ProjectileExample.run(new Log());
        final List<ProjectileExample.End> ends = example.getEnds();

        assertEquals(3, ends.size());
        final ProjectileExample.End aimed = endOf(ends, example.getAimed());
        assertSame(ProjectileEnd.HIT_OBJECT, aimed.end());
        assertEquals(example.getTarget(), aimed.other());
        assertEquals(ProjectileExample.SPARK, aimed.effect());
        assertEquals(ProjectileExample.TARGET_X, aimed.x(), ProjectileExample.TARGET_SIZE);
        assertEquals(ProjectileExample.TARGET_Y, aimed.y(), ProjectileExample.TARGET_SIZE);

        final ProjectileExample.End straight = endOf(ends, example.getStraight());
        assertSame(ProjectileEnd.HIT_TILE, straight.end());
        assertEquals(ProjectileSystem.NO_OBJECT, straight.other());
        assertEquals(ProjectileExample.WALL_X - ProjectileWorld.SHOT_SIZE / 2.0, straight.x(), 1.0E-9);
        assertEquals(ProjectileExample.DUST, straight.effect());

        final ProjectileExample.End brief = endOf(ends, example.getBrief());
        assertSame(ProjectileEnd.EXPIRED, brief.end());
        assertEquals(ProjectileExample.PUFF, brief.effect());

        assertEquals(3, example.getEffects());
        assertFalse(example.isAlive(example.getAimed()));
        assertFalse(example.isAlive(example.getStraight()));
        assertFalse(example.isAlive(example.getBrief()));
        assertTrue(example.isAlive(example.getTarget()));
    }
}
