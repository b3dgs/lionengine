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

import com.b3dgs.lionengine.audio.mixer.MixOutput;

/**
 * Pace of the mixed buffers (REQ-AUDIO-001, ADR-0464, ADR-0545): each one is given to the browser after the previous
 * one, with {@link #LEAD} in advance so that a slow frame of the game does not cut the sound. While the browser plays
 * nothing, before the first action of the player, the buffers are dropped at the speed they would have played. Plain
 * Java.
 */
final class WebOutput implements MixOutput
{
    /** Sound given in advance, in seconds. */
    static final double LEAD = 0.08;
    /** Delay of the first buffer, and of one that comes late, in seconds. */
    static final double START = 0.02;
    /** Longest time caught up when the page wakes late, in seconds. */
    private static final double LATE = 0.1;
    /** Shortest wait, in seconds: less is not worth a timer. */
    private static final double SHORTEST = 0.001;
    /** Bytes in a frame. */
    private static final int FRAME_BYTES = 4;

    /** Output of the browser. */
    private final AudioLine line;
    /** Time of the output at which the next buffer plays. */
    private double next;
    /** Time of the page until which the dropped buffers would have played. */
    private double dropped;
    /** Number of frames given to the browser. */
    private long written;
    /** Whether the output is closed. */
    private boolean closed;

    /**
     * Creates the output.
     *
     * @param line The output of the browser.
     */
    WebOutput(AudioLine line)
    {
        super();
        this.line = line;
    }

    /**
     * Gives a buffer to the browser and waits until it needs the next one.
     *
     * @param data The samples.
     * @param length The number of bytes.
     */
    private void play(byte[] data, int length)
    {
        final double now = line.getTime();
        if (next <= now)
        {
            next = now + START;
        }
        line.play(data, length, next);
        final int frames = length / FRAME_BYTES;
        next += frames / (double) line.getSampleRate();
        written += frames;
        double advance = next - now - LEAD;
        while (advance > SHORTEST && !closed && line.isRunning())
        {
            line.await(advance);
            advance = next - line.getTime() - LEAD;
        }
    }

    /**
     * Drops a buffer, for as long as it would have played.
     *
     * @param length The number of bytes.
     */
    private void drop(int length)
    {
        final double now = line.getClock();
        dropped = Math.max(dropped, now - LATE) + length / (double) (FRAME_BYTES * line.getSampleRate());
        if (dropped > now)
        {
            line.await(dropped - now);
        }
    }

    @Override
    public boolean write(byte[] data, int length)
    {
        if (!closed)
        {
            if (line.isRunning())
            {
                play(data, length);
            }
            else
            {
                drop(length);
            }
        }
        return !closed;
    }

    @Override
    public long getPlayedFrames()
    {
        final double ahead = Math.max(0.0, next - line.getTime()) * line.getSampleRate();
        return Math.max(0L, written - Math.round(ahead));
    }

    @Override
    public void close()
    {
        closed = true;
    }
}
