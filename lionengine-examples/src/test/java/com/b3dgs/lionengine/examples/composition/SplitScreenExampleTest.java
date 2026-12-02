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

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests {@link SplitScreenExample} on a {@link RecordingBackend}: two players walking, each camera following its own,
 * each view clipped to its half of the frame with its player in the middle, the other player where the world puts it
 * (REQ-MP-001, REQ-CAM-009, ADR-0149).
 */
final class SplitScreenExampleTest
{
    /** Tolerance of the positions, in meters. */
    private static final double TOLERANCE = 1.0E-9;
    /** Tolerance of the screen positions, in pixels. */
    private static final float PIXELS = 1.0E-3F;
    /** Distance walked by player 1: 35 steps at 4 m/s. */
    private static final double FIRST_WALKED = 35.0 * 4.0 / 60.0;
    /** Distance walked by player 2: 30 steps at 4 m/s, to the left. */
    private static final double SECOND_WALKED = 30.0 * 4.0 / 60.0;
    /** A frame while both players walk. */
    private static final int WALKING = 20;
    /** Middle of a view, horizontally, in pixels. */
    private static final float MIDDLE_X = 80.0F;
    /** Middle of a view, vertically, in pixels. */
    private static final float MIDDLE_Y = 90.0F;
    /** Left view. */
    private static final Viewport LEFT = new Viewport(0, 0, 160, 180);
    /** Right view. */
    private static final Viewport RIGHT = new Viewport(160, 0, 160, 180);

    /**
     * The walkers end where the script takes them, each camera on its own walker.
     */
    @Test
    void testRun()
    {
        final RecordingBackend backend = new RecordingBackend();

        final SplitScreenExample.Result result = SplitScreenExample.run(new Log(), backend);

        final double first = SplitScreenExample.FIRST_START + FIRST_WALKED;
        final double second = SplitScreenExample.SECOND_START - SECOND_WALKED;
        assertEquals(first, result.firstX(), TOLERANCE);
        assertEquals(second, result.secondX(), TOLERANCE);
        assertEquals(first, result.firstCameraX(), TOLERANCE);
        assertEquals(second, result.secondCameraX(), TOLERANCE);
        assertEquals(SplitScreenExample.STEPS, backend.getFrameCount());

        // Last frame, by layer: player 1 in each view, then player 2 in each view.
        final List<RecordedCommand> frame = backend.getLastFrame();
        assertEquals(List.of(LEFT, RIGHT, LEFT, RIGHT), frame.stream().map(RecordedCommand::getViewport).toList());
        final float gap = (float) ((first - second) * SplitScreenExample.PIXELS_PER_METER);
        assertEquals(MIDDLE_X, frame.get(0).getX(), PIXELS);
        assertEquals(MIDDLE_Y, frame.get(0).getY(), PIXELS);
        assertEquals(MIDDLE_X + gap, frame.get(1).getX(), PIXELS);
        assertEquals(MIDDLE_X - gap, frame.get(2).getX(), PIXELS);
        assertEquals(MIDDLE_X, frame.get(3).getX(), PIXELS);
        assertEquals(MIDDLE_Y, frame.get(3).getY(), PIXELS);
    }

    /**
     * While both walk, each frame interpolated half-way shows each player exactly in the middle of its view: the
     * camera and the walker are interpolated alike.
     */
    @Test
    void testInterpolatedFrame()
    {
        final RecordingBackend backend = new RecordingBackend();

        SplitScreenExample.run(new Log(), backend);

        final List<RecordedCommand> frame = backend.getFrame(WALKING);
        assertEquals(LEFT, frame.get(0).getViewport());
        assertEquals(MIDDLE_X, frame.get(0).getX(), PIXELS);
        assertEquals(RIGHT, frame.get(3).getViewport());
        assertEquals(MIDDLE_X, frame.get(3).getX(), PIXELS);
    }
}
