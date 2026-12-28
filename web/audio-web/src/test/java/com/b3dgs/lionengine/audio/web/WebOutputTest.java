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
package com.b3dgs.lionengine.audio.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Test the pace of the output on the JVM: blocks one after the other, a lead kept, and a stopped line (REQ-AUDIO-003,
 * ADR-0545).
 */
final class WebOutputTest
{
    /** Tolerance on the times. */
    private static final double EPSILON = 1.0e-9;
    /** Frames of a block, a tenth of a second. */
    private static final int FRAMES = 100;
    /** Bytes of a block. */
    private static final int LENGTH = FRAMES * 4;

    /** Line. */
    private final Line line = new Line();
    /** Output under test. */
    private final WebOutput output = new WebOutput(line);
    /** Block. */
    private final byte[] block = new byte[LENGTH];

    /**
     * Line whose time goes on when the output waits.
     */
    private static final class Line implements AudioLine
    {
        /** Times of the blocks. */
        private final List<Double> starts = new ArrayList<>();
        /** Whether the line runs. */
        private boolean running = true;
        /** Time of the line. */
        private double time;
        /** Time of the computer. */
        private double clock;

        /**
         * Creates the line.
         */
        Line()
        {
            super();
        }

        @Override
        public int getSampleRate()
        {
            return 1_000;
        }

        @Override
        public boolean isRunning()
        {
            return running;
        }

        @Override
        public double getTime()
        {
            return time;
        }

        @Override
        public double getClock()
        {
            return clock;
        }

        @Override
        public void play(byte[] data, int length, double start)
        {
            starts.add(Double.valueOf(start));
        }

        @Override
        public void await(double seconds)
        {
            clock += seconds;
            if (running)
            {
                time += seconds;
            }
        }

        @Override
        public void setHeld(boolean held)
        {
            running = !held;
        }

        @Override
        public void close()
        {
            running = false;
        }
    }

    /**
     * The blocks follow each other without a hole, and the output waits when it is ahead of the line.
     */
    @Test
    void testPace()
    {
        for (int i = 0; i < 5; i++)
        {
            assertTrue(output.write(block, LENGTH));
            assertEquals(WebOutput.START + i * 0.1, line.starts.get(i).doubleValue(), EPSILON);
        }
        assertEquals(WebOutput.START + 0.5 - WebOutput.LEAD, line.time, EPSILON);
        assertEquals(5 * FRAMES - (int) (WebOutput.LEAD * 1_000), output.getPlayedFrames());
        line.time += 1.0;
        assertEquals(5 * FRAMES, output.getPlayedFrames());
        output.write(block, LENGTH);
        assertEquals(line.starts.get(5).doubleValue(), line.time - 0.1 + WebOutput.LEAD, EPSILON);
    }

    /**
     * While the browser lets nothing be heard, the blocks are dropped at the pace of the clock: the sounds end when
     * they would.
     */
    @Test
    void testNotRunning()
    {
        line.running = false;
        line.clock = 10.0;
        for (int i = 0; i < 20; i++)
        {
            assertTrue(output.write(block, LENGTH));
        }
        assertTrue(line.starts.isEmpty());
        assertEquals(0L, output.getPlayedFrames());
        assertEquals(12.0, line.clock, 0.1 + EPSILON);
    }

    /**
     * A closed output refuses the blocks.
     */
    @Test
    void testClosed()
    {
        output.close();
        assertFalse(output.write(block, LENGTH));
        assertTrue(line.starts.isEmpty());
    }
}
