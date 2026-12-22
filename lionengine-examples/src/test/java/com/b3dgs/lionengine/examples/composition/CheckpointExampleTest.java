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
package com.b3dgs.lionengine.examples.composition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.examples.level.LevelFileExample;
import com.b3dgs.lionengine.level.Transition;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Tests of {@link CheckpointExample}: the checkpoints reached in order, the farthest kept while walking back, the exit
 * entered and followed to the entry of the other level.
 */
final class CheckpointExampleTest
{
    /** Tolerance of a position. */
    private static final double EPSILON = 1.0E-12;

    /**
     * The walk reaches the post then the bridge, keeps the bridge while walking back over the post, enters the door
     * of the cave and arrives at its entry.
     */
    @Test
    void testRun()
    {
        final Resources resources = new Resources(new ClassPathProvider(CheckpointExampleTest.class.getClassLoader(),
                                                                        LevelFileExample.ROOT));

        final CheckpointExample.Result result = CheckpointExample.run(resources, new Log());

        assertEquals(List.of("post", "bridge"), result.reached());
        assertEquals(2, result.order());
        assertEquals(20.5, result.restartX(), EPSILON);
        assertEquals("cave-door", result.exit().name());
        assertEquals(new ResourceKey(CheckpointExample.CAVE_PATH), result.exit().level());
        assertEquals("from-road", result.exit().entry());
        assertSame(Transition.CUT, result.exit().transition());
        assertEquals(1.5, result.caveX(), EPSILON);
        assertEquals(1.0, result.caveY(), EPSILON);
        assertEquals(31.5, result.worldX(), EPSILON);
    }
}
