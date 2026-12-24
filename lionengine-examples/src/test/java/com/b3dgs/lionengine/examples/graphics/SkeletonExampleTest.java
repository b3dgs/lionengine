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
package com.b3dgs.lionengine.examples.graphics;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link SkeletonExample} on the files of {@link RobotFiles} with the recording backend of {@code test-support}
 * (REQ-DOC-001, REQ-SKEL-001 to REQ-SKEL-007).
 */
final class SkeletonExampleTest
{
    /** Precision of a position computed by hand, in pixels. */
    private static final double EPSILON = 1.0e-3;

    /**
     * After half a second the hand is where the walk and the greeting put it: the torso leans by 4 degrees, the arm is
     * at 150 degrees from it, the forearm at 40 degrees from the arm, 14, 9 and 9 pixels long, drawn twice as large and
     * mirrored about the middle of the frame. The last frame holds what is left of the robot, then the forearm alone.
     *
     * @throws IOException If a file cannot be written in memory.
     */
    @Test
    void testRun() throws IOException
    {
        final Resources resources = RobotFiles.create();
        final RecordingBackend backend = new RecordingBackend();
        final SheetGroup sheets = new SheetGroup(new ImageCache(resources, backend));

        final SkeletonExample.Result result = SkeletonExample.run(resources, sheets, backend);

        final double x = 14.0 * Math.sin(Math.toRadians(4.0))
                         + 9.0 * Math.sin(Math.toRadians(146.0))
                         + 9.0 * Math.sin(Math.toRadians(186.0));
        final double y = -24.0
                         - 14.0 * Math.cos(Math.toRadians(4.0))
                         + 9.0 * Math.cos(Math.toRadians(146.0))
                         + 9.0 * Math.cos(Math.toRadians(186.0));
        assertEquals(List.of(SkeletonExample.WALK, SkeletonExample.GREET), result.animations());
        assertEquals(0.5, result.walkTime(), 1.0e-9);
        assertEquals(80.0 - 2.0 * x, result.handX(), EPSILON);
        assertEquals(150.0 + 2.0 * y, result.handY(), EPSILON);
        assertEquals(-16.0, result.headRotation(), 1.0e-9);
        assertEquals(10, result.partsLeft());
        assertEquals(SkeletonExample.STEPS + 1, backend.getFrameCount());
        final List<RecordedCommand> last = backend.getLastFrame();
        assertEquals(result.partsLeft() + 1, last.size());
        final RecordedCommand forearm = last.get(last.size() - 1);
        assertEquals(3 * 16, forearm.getSourceX());
        assertEquals(-2.0F, forearm.getScaleX());
        assertEquals(-186.0, forearm.getRotation(), EPSILON);
        assertEquals(1, sheets.size());
        sheets.release();
    }
}
