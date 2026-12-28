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
package com.b3dgs.lionengine.input.replay;

import com.b3dgs.lionengine.Checks;

/**
 * The recording of a whole run: what it started with, then the inputs and the commands of each step (REQ-DET-004,
 * ADR-0560).
 *
 * <p>
 * {@link ReplayRecorder} makes it and {@link ReplayPlayback} plays it. {@link #encode()} and {@link #decode(byte[])}
 * turn it into the bytes of a file and back: a game keeps them in its save store or sends them. Immutable; may be used
 * from any thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class Replay
{
    /** The information. */
    private final ReplayInfo info;
    /** The number of steps. */
    private final int steps;
    /** The bytes of the steps. */
    private final byte[] body;

    /**
     * Reads a replay from the bytes {@link #encode()} gave. Every step is read once, so that a playback never fails.
     *
     * @param data The bytes (never {@code null}), not kept.
     * @return The replay.
     * @throws IllegalArgumentException If {@code data} is {@code null}, is not a replay, is of another version of the
     *             format, or is cut or altered.
     */
    public static Replay decode(byte[] data)
    {
        Checks.notNull(data, "Data");
        return ReplayFormat.decode(data);
    }

    /**
     * Creates a replay.
     *
     * @param info The information.
     * @param steps The number of steps.
     * @param body The bytes of the steps, not copied.
     */
    Replay(ReplayInfo info, int steps, byte[] body)
    {
        this.info = info;
        this.steps = steps;
        this.body = body;
    }

    /**
     * Returns what the run started with.
     *
     * @return The information.
     */
    public ReplayInfo getInfo()
    {
        return info;
    }

    /**
     * Returns the number of steps.
     *
     * @return The steps, {@code 0} or more; times {@link ReplayInfo#stepSeconds()}, the duration of the run in seconds.
     */
    public int getSteps()
    {
        return steps;
    }

    /**
     * Returns the replay as the bytes of a file, the same for the same recording.
     *
     * @return The bytes, a new array.
     */
    public byte[] encode()
    {
        return ReplayFormat.encode(info, steps, body);
    }

    /**
     * Creates a cursor at the first step.
     *
     * @return The cursor.
     */
    ReplayCursor open()
    {
        return new ReplayCursor(body, body.length);
    }

    /**
     * Reads every step.
     *
     * @throws IllegalArgumentException If a step is invalid, or their number is not the one written.
     */
    void check()
    {
        final ReplayPlayback playback = new ReplayPlayback(this);
        while (playback.hasNext())
        {
            playback.next();
        }
        playback.checkEnd();
    }
}
