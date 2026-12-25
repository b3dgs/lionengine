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
package com.b3dgs.lionengine.examples.tilemap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.util.List;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link RopeExample}: the box catches the upper rope, stops at its end, catches the lower rope after its
 * delay, then the edge of the ledge, climbs onto the ledge and back down from it, its last climb stopped; the second
 * box goes down the sloping rope and falls past its end, at the three step rates (REQ-STD-024, REQ-DOC-001).
 */
final class RopeExampleTest
{
    /** The tolerance on a position, in meters. */
    private static final double EPSILON = 1.0E-9;

    /**
     * Creates the test.
     */
    RopeExampleTest()
    {
        super();
    }

    /**
     * The box hangs from each line in turn with its hands on it, stops at the end of the upper rope, stands on the
     * ledge with the middle of its bottom at its hands, then climbs back down and hangs from the edge, its hands where
     * the middle of its bottom stood, and falls when its last climb is stopped; the second box follows the sloping rope
     * to its flat end and falls past the margin; the events are printed in order.
     *
     * @param rate The steps per second.
     * @throws IOException If the image cannot be written.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        30, 60, 120
    })
    void testRun(int rate) throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(RopeExample.TILES_IMAGE))
        {
            output.write(PngWriter.rgba(32, 16, new int[32 * 16]).write());
        }

        final RopeExample.Result result = RopeExample.run(new Resources(memory), new RecordingBackend(), 1.0 / rate);

        assertEquals(RopeExample.UPPER_ROPE, result.upperY(), EPSILON);
        assertEquals(6.0, result.upperEnd(), EPSILON);
        assertEquals(RopeExample.LOWER_ROPE, result.lowerY(), EPSILON);
        assertEquals(RopeExample.LEDGE_TOP, result.edgeY(), EPSILON);
        assertTrue(result.climbed());
        assertEquals(RopeExample.LEDGE_LEFT, result.endX(), EPSILON);
        assertEquals(RopeExample.LEDGE_TOP, result.endBottom(), EPSILON);
        assertTrue(result.descended());
        assertEquals(RopeExample.LEDGE_LEFT - RopeExample.HANDS_X, result.hangX(), EPSILON);
        assertEquals(RopeExample.LEDGE_TOP, result.hangTop(), EPSILON);
        assertEquals(List.of("CATCH rope from 2.00 to 6.00 at 9.00",
                             "RELEASE rope from 2.00 to 6.00 at 9.00",
                             "CATCH rope from 4.00 to 11.00 at 7.00",
                             "RELEASE rope from 4.00 to 11.00 at 7.00",
                             "CATCH edge from 11.00 to 12.00 at 4.00",
                             "CLIMB edge from 11.00 to 12.00 at 4.00",
                             "CLIMB edge from 11.00 to 12.00 at 4.00",
                             "CATCH edge from 11.00 to 12.00 at 4.00",
                             "RELEASE edge from 11.00 to 12.00 at 4.00"),
                     result.lines());
        assertTrue(result.cancelled());

        final RopeExample.Slide slide = result.slide();
        final double released = RopeExample.SLOPE_END + RopeExample.END_MARGIN;
        assertEquals(9.5, slide.startY(), EPSILON);
        assertEquals(-1.0, slide.gradient(), EPSILON);
        assertEquals(RopeExample.SLOPE_BOTTOM, slide.endY(), EPSILON);
        assertTrue(slide.endX() > released);
        assertTrue(slide.endX() <= released + RopeExample.SPEED / rate + EPSILON);
        assertEquals(List.of("CATCH slope from 12.00 to 15.00 at 9.50", "RELEASE slope from 12.00 to 15.00 at 8.00"),
                     slide.lines());
    }
}
