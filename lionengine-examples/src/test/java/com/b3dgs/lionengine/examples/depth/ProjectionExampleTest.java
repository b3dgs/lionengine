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
package com.b3dgs.lionengine.examples.depth;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Runs {@link ProjectionExample} (REQ-DOC-001, REQ-DEPTH-001).
 */
final class ProjectionExampleTest
{
    /**
     * Creates the test.
     */
    ProjectionExampleTest()
    {
        super();
    }

    /**
     * The first pillar, at half the reference depth, is drawn twice its size with its foot at {@code (64, 138)}; the
     * last one, at twice that depth, half its size at {@code (136, 102)}; both feet are on one line through the
     * vanishing point {@code (160, 90)}; the first pillar is 96 pixels tall; a tap on its top gives back
     * {@code (-3, 3)}; once the camera is one meter before it, three pillars remain and the first is hidden on the
     * vanishing point; in a frame 80 pixels wider it is drawn at the same size, 40 pixels more to the right.
     */
    @Test
    void testRun()
    {
        final ProjectionExample.Result result = ProjectionExample.run();

        assertEquals(new ProjectionExample.Foot(64.0, 138.0, 2.0), result.first());
        assertEquals(new ProjectionExample.Foot(136.0, 102.0, 0.5), result.last());
        assertEquals((result.first().y() - 90.0) / (result.first().x() - 160.0),
                     (result.last().y() - 90.0) / (result.last().x() - 160.0));
        assertEquals(96.0, result.height());
        assertEquals(ProjectionExample.PILLAR_X, result.picked().x());
        assertEquals(ProjectionExample.PILLAR_HEIGHT, result.picked().y());
        assertEquals(3, result.visible());
        assertEquals(new ProjectionExample.Foot(160.0, 90.0, 0.0), result.hidden());
        assertEquals(new ProjectionExample.Foot(104.0, 138.0, 2.0), result.wide());
    }
}
