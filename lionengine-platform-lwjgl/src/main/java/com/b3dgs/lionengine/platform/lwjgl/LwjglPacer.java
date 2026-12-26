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
package com.b3dgs.lionengine.platform.lwjgl;

/**
 * Schedule of the frames of the LWJGL platform (ADR-0124, ADR-0524).
 *
 * <p>
 * Each frame ends one period after the end planned for the previous one, not one period after its own begin: a wait of
 * the system ends late, by up to a millisecond, and this delay is not added to the next frame. While the swap waits for
 * the screen, the schedule follows the screen, whose rate is not exactly a whole number of hertz. Times are in
 * nanoseconds of {@link System#nanoTime()}.
 * </p>
 */
final class LwjglPacer
{
    /** Part of the period by which a synchronized frame may end early without a wait: the screen ended it. */
    private static final long EARLY_PART = 8L;

    /**
     * Computes the planned end of a frame. A frame late by more than one period starts a new schedule instead of
     * catching up with shorter frames.
     *
     * @param deadline The planned end of the previous frame.
     * @param period The frame period.
     * @param now The current time, once the frame is shown.
     * @param synchro {@code true} if the swap waits for the screen: a frame ended by the screen a little early moves
     *            the schedule instead of waiting, which would miss the next refresh.
     * @return The planned end of the frame, to wait for if it is not past.
     */
    static long nextDeadline(long deadline, long period, long now, boolean synchro)
    {
        final long next = deadline + period;
        final long early = next - now;
        if (early < -period || synchro && early > 0L && early <= period / EARLY_PART)
        {
            return now;
        }
        return next;
    }

    /**
     * Private constructor.
     */
    private LwjglPacer()
    {
        throw new UnsupportedOperationException();
    }
}
